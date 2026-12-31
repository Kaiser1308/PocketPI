package vn.pocketpi.lab

import java.io.*
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Paths
import java.util.zip.GZIPInputStream

object Debian {
    fun missing(base:File):List<String> {
        val bad=mutableListOf<String>()
        for(name in listOf("work","root","opt/pocket","tmp","etc"))
            if(!File(base,name).isDirectory) bad.add(name)
        for(name in listOf("usr/bin/bash","usr/bin/env","opt/node/bin/node","opt/python/bin/python3"))
            if(!File(base,name).let{it.isFile && it.length()>0 && it.canExecute()}) bad.add(name)
        val cli="opt/pi/node_modules/@earendil-works/pi-coding-agent/dist/bundle/cli.js"
        if(File(base,cli).length()==0L) bad.add("Pi CLI")
        return bad
    }

    // The compressed asset is sequential. Compare existing blocks before writing.
    @Synchronized fun install(root:File, source:()->InputStream, stop:()->Boolean,
                              status:(String)->Unit, free:()->Long={root.parentFile!!.usableSpace}):Long {
        if(root.isDirectory) return 0
        val stage=File(root.parentFile,"stage")
        val resume=stage.isDirectory
        check(!Files.isSymbolicLink(stage.toPath()) && (resume || stage.mkdir())){"Không mở được thư mục cài tạm"}
        fun space(need:Long){
            val available=free()
            if(available<need) throw IOException("Thiếu dung lượng. Cần giải phóng thêm khoảng ${(need-available+999999)/1000000} MB rồi chọn Tiếp tục cài Debian.")
        }
        if(!resume || stage.list()?.isEmpty()==true) space(900000000)
        val buf=ByteArray(65536)
        val old=ByteArray(buf.size)
        var done=0L
        var written=0L
        var next=0L
        fun active(){if(stop())throw InterruptedIOException("Đã tạm dừng cài Debian")}
        fun report(){
            if(done<next)return
            space(90000000)
            next=done+4000000
            val pct=minOf(99, (done*100/448788546).toInt())
            val label=if(resume)"Kiểm tra và cài tiếp" else "Cài Debian"
            status("$label · $pct% · đã ghi ${written/1000000} MB")
        }
        report()
        DataInputStream(BufferedInputStream(GZIPInputStream(source(),65536),65536)).use{input->
            while(true){
                active()
                val type=input.readUnsignedByte()
                if(type==0)break
                val name=String(ByteArray(input.readUnsignedShort()).also{input.readFully(it)},Charsets.UTF_8)
                require(name.split('/').none{it=="" || it==".." || it=="."})
                val f=File(stage,name)
                val path=f.toPath()
                val n=input.readInt()
                require(n>=0)
                // Entries in the signed asset are ordered parent first.
                when(type){
                    1->{
                        require(n in 1..8192)
                        val target=String(ByteArray(n).also{input.readFully(it)},Charsets.UTF_8)
                        if(!Files.isSymbolicLink(path)||Files.readSymbolicLink(path).toString()!=target){
                            Files.deleteIfExists(path)
                            Files.createSymbolicLink(path,Paths.get(target))
                        }
                    }
                    2->{
                        require(n==0)
                        if(Files.isSymbolicLink(path))Files.delete(path)
                        check(f.isDirectory||f.mkdir()){"Không tạo được thư mục $name"}
                    }
                    3,4->{
                        if(Files.isSymbolicLink(path))Files.delete(path)
                        check(!f.exists()||Files.isRegularFile(path,NOFOLLOW_LINKS))
                        RandomAccessFile(f,"rw").use{out->
                            val size=out.length()
                            var pos=0
                            while(pos<n){
                                active()
                                val k=minOf(n-pos,buf.size)
                                input.readFully(buf,0,k)
                                val same=if(size>=pos+k){
                                    out.readFully(old,0,k)
                                    var i=0
                                    while(i<k && buf[i]==old[i])i++
                                    i==k
                                }else false
                                if(!same){
                                    out.seek(pos.toLong())
                                    out.write(buf,0,k)
                                    written+=k
                                }
                                pos+=k
                                done+=k
                                report()
                            }
                            if(size>n)out.setLength(n.toLong())
                        }
                        if(type==3)check(f.setExecutable(true,true)){"Không cấp được quyền chạy $name"}
                    }
                    else->error("Gói Debian không đúng định dạng")
                }
            }
            check(input.read()==-1){"Dữ liệu Debian thừa"}
        }
        active()
        status("Kiểm tra Debian, Python, Node và Pi…")
        val bad=missing(stage)
        check(bad.isEmpty()){"Thiếu thành phần Debian: ${bad.joinToString()}"}
        active()
        check(!root.exists() && stage.renameTo(root)){"Không kích hoạt được Debian. Dữ liệu tạm vẫn còn."}
        return written
    }
}
