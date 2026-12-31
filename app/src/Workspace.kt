package vn.pocketpi.lab
import android.content.*
import java.io.*
import java.util.UUID
import org.json.*

// Tệp trong /work: duyệt, tìm tệp thay đổi, nhập và xuất bản sao.
fun Main.scan():Map<String,Pair<Long,Long>>{
 val results=linkedMapOf<String,Pair<Long,Long>>()
 if(!work.isDirectory||work.canonicalFile!=work.absoluteFile)return results
 work.walkTopDown().maxDepth(6).onEnter{
  !cancel&&!it.name.startsWith(".")&&it.name !in listOf("node_modules","__pycache__","venv")&&it.canonicalFile==it.absoluteFile
 }.take(3000).forEach{f->
  if(!cancel&&!f.name.startsWith(".")&&f.isFile&&f.canonicalFile==f.absoluteFile)
   results[f.relativeTo(work).path]=Pair(f.length(),f.lastModified())
 }
 return results
}
fun Main.copyChecked(input:InputStream,out:OutputStream){
 val buffer=ByteArray(65536)
 while(true){check(!cancel);val n=input.read(buffer);if(n<0)return;out.write(buffer,0,n)}
}
fun Main.local(path:String):File{
 val f=if(path.isEmpty())work else File(work,path)
 require(f.canonicalFile==f.absoluteFile&&(f==work||f.path.startsWith(work.path+"/"))){"Đường dẫn không hợp lệ"}
 return f
}
fun Main.files(path:String){
 val dir=local(path)
 val rows=dir.listFiles().orEmpty().filter{!java.nio.file.Files.isSymbolicLink(it.toPath())&&(it.isFile||it.isDirectory)}.sortedWith(compareBy<File>{!it.isDirectory}.thenBy{it.name}).take(500)
 emit("files",obj("path" to path,"items" to JSONArray(rows.map{obj("name" to it.name,"dir" to it.isDirectory,"size" to it.length())})))
}
fun Main.importFiles(data:Intent){
 install();val clips=data.clipData
 val uris=if(clips==null)listOfNotNull(data.data) else (0 until clips.itemCount).mapNotNull{clips.getItemAt(it).uri}
 for(uri in uris){
  check(!cancel);require(uri.scheme=="content")
  val n=contentResolver.query(uri,arrayOf("_display_name"),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"input"
  val name=n.replace(Regex("[^a-zA-Z0-9_.-]"),"_").takeLast(100).trimStart('.').ifBlank{"input"}
  var f=local(name);if(f.exists())f=local(UUID.randomUUID().toString().take(8)+"-"+name)
  require(f.createNewFile())
  try{contentResolver.openInputStream(uri)!!.use{a->f.outputStream().use{copyChecked(a,it)}}}catch(e:Exception){f.delete();throw e}
  emit("attach",f.name)
 }
}
fun Main.exportFile(data:Intent){
 val f=export?:error("Hãy chọn lại tệp");export=null;require(f.isFile&&f.canonicalFile==f.absoluteFile)
 f.inputStream().use{a->contentResolver.openOutputStream(data.data!!,"wt")!!.use{copyChecked(a,it)}};emit("toast","Đã xuất "+f.name)
}
