package vn.pocketpi.lab
import java.io.*
import java.nio.file.Files
fun main(){
 val tmp=Files.createTempDirectory("pi-test").toFile()
 val root=File(tmp,"debian")
 val stage=File(tmp,"stage")
 val src={File("app/assets/base.gz").inputStream()}
 try{
  check(runCatching{Debian.install(root,src,{false},{},{10})}.exceptionOrNull()?.message?.contains("Thiếu dung lượng")==true)
  var stop=false
  val node=File(stage,"opt/node/bin/node")
  fun pause(){
   stop=false
   check(runCatching{Debian.install(root,src,{stop},{if(node.length()>30000000 && node.inputStream().use{it.read()}==127)stop=true})}.exceptionOrNull() is InterruptedIOException)
   check(!root.exists() && node.length() in 30000000..119000000)
  }
  pause()
  val len=node.length()
  RandomAccessFile(node,"rw").use{it.writeBytes("BAD")}
  pause()
  check(node.readBytes().first().toInt()==127)
  val n=Debian.install(root,src,{false},{})
  check(n<448788546-len && !stage.exists() && Debian.missing(root).isEmpty())
  val keep=File(root,"work/test");keep.writeText("ok")
  check(Debian.install(root,{error("reinstall")},{false},{})==0L && keep.readText()=="ok")
  File(root,"opt/node/bin/node").delete()
  check("opt/node/bin/node" in Debian.missing(root))
  println("PASS low disk, repeated stop, repair, resume, existing data, missing Node. partial=$len written=$n")
 }finally{Files.walk(tmp.toPath()).use{paths->paths.sorted(Comparator.reverseOrder()).forEach{Files.delete(it)}}}
}
