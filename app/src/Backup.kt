package vn.pocketpi.lab
import android.net.*
import android.system.Os
import java.io.*
import java.util.UUID
import java.util.zip.GZIPInputStream

// Sao lưu và phục hồi toàn bộ Debian bằng tệp .pp4.
fun Core.archive(uri:Uri,restore:Boolean)=job{
 if(!restore){
  // Mức nén 4: bớt gần nửa CPU so với mặc định, tệp chỉ to thêm 3%.
  install();state("Sao lưu Debian và dữ liệu…")
  DataOutputStream(BufferedOutputStream(object:java.util.zip.GZIPOutputStream(contentResolver.openOutputStream(uri)!!,65536){init{def.setLevel(4)}})).use{out->
   out.writeUTF("PocketPi4")
   fun writeFolder(dir:File){
    for(f in checkNotNull(dir.listFiles())){
     check(!cancel)
     val rel=f.relativeTo(root).path
     if(rel.startsWith("root/.cache/pocket-node")||rel=="root/.pocket-v2/auth.json"||rel.startsWith("tmp/"))continue
     if(java.nio.file.Files.isSymbolicLink(f.toPath())){out.writeByte(1);out.writeUTF(rel);out.writeUTF(Os.readlink(f.path))}
     else if(f.isDirectory){out.writeByte(2);out.writeUTF(rel);writeFolder(f)}
     else if(f.isFile){out.writeByte(if(f.canExecute())3 else 4);out.writeUTF(rel);val n=f.length();out.writeLong(n);f.inputStream().use{check(it.copyTo(out,65536)==n)}}
    }
   }
   writeFolder(root)
   out.writeByte(0)
  }
  emit("toast","Đã sao lưu môi trường")
 }else{
  state("Kiểm tra và khôi phục…")
  val stage=File(filesDir,"restore-"+UUID.randomUUID());check(stage.mkdir())
  try{
   DataInputStream(BufferedInputStream(GZIPInputStream(contentResolver.openInputStream(uri)!!,65536))).use{input->
    require(input.readUTF()=="PocketPi4")
    val buf=ByteArray(65536)
    val links=mutableListOf<Pair<File,String>>()
    while(true){
     check(!cancel);val t=input.readUnsignedByte();if(t==0)break
     val name=input.readUTF();require(name.isNotBlank()&&name.split('/').none{it==""||it==".."||it=="."})
     val f=File(stage,name);require(f.canonicalFile==f.absoluteFile&&f.path.startsWith(stage.path+"/")&&!f.exists()&&f.parentFile!!.isDirectory)
     when(t){
      1->links.add(f to input.readUTF())
      2->check(f.mkdir())
      3,4->{var n=input.readLong();require(n>=0&&n<stage.usableSpace-50000000)
       f.outputStream().use{out->while(n>0){check(!cancel);val len=minOf(n,65536L).toInt();input.readFully(buf,0,len);out.write(buf,0,len);n-=len}}
       if(t==3)Os.chmod(f.path,448)}
      else->error("Sai định dạng")
     }
    }
    require(input.read()==-1)
    for((f,dest) in links){require(f.parentFile!!.canonicalFile==f.parentFile!!.absoluteFile);Os.symlink(dest,f.path)}
   }
   for(n in listOf("root","work","opt","etc","opt/pocket","tmp"))require(File(stage,n).let{it.isDirectory&&it.absoluteFile==it.canonicalFile})
   require(File(stage,"opt/node/bin/node").canExecute())
   check(!cancel)
   val old=File(filesDir,"previous-"+UUID.randomUUID())
   check(prefs.edit().putString("rollback",old.name).commit())
   if(root.exists())check(root.renameTo(old))
   if(!stage.renameTo(root)){old.renameTo(root);error("Không kích hoạt được bản sao")}
   prefs.edit().remove("engine").remove("rollback").apply()
   runOnUiThread{select("pocket");emit("toast","Đã phục hồi. Bản cũ còn trong bộ nhớ riêng.")}
  }finally{if(stage.exists())removeStage(stage)}
 }
}
fun Core.removeStage(f:File){if(!java.nio.file.Files.isSymbolicLink(f.toPath())&&f.isDirectory)f.listFiles()?.forEach{removeStage(it)};check(f.delete())}
// Mỗi lần phục hồi để lại môi trường trước đó. Chỉ xóa khi anh bấm.
fun Core.oldRoots()=filesDir.listFiles().orEmpty().filter{it.name.startsWith("previous-")&&it.name!=prefs.getString("rollback",null)}
fun Core.cleanOldRoots()=job{state("Đang xóa bản Debian cũ…");oldRoots().forEach(::removeStage);emit("toast","Đã xóa bản Debian cũ")}
