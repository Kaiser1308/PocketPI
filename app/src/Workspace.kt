package vn.pocketpi.lab
import android.content.*
import java.io.*
import java.nio.file.*
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import org.json.*

// Tệp trong /work: duyệt, tìm tệp thay đổi, nhập và xuất bản sao.
// Mỗi mục chỉ hỏi hệ thống một lần. Thư mục cha đã là đường dẫn thật nên chỉ cần loại liên kết.
fun Main.scan():Map<String,Pair<Long,Long>>{
 val results=linkedMapOf<String,Pair<Long,Long>>()
 if(!work.isDirectory||work.canonicalFile!=work.absoluteFile)return results
 var left=2999
 fun walk(dir:File,prefix:String,level:Int){
  for(f in dir.listFiles().orEmpty()){
   if(cancel||left<1)return
   val name=f.name
   val a=runCatching{Files.readAttributes(f.toPath(),BasicFileAttributes::class.java,LinkOption.NOFOLLOW_LINKS)}.getOrNull()
   val folder=a!=null&&(a.isDirectory||a.isSymbolicLink&&f.isDirectory)
   if(folder&&level<6){
    if(a!!.isDirectory&&!name.startsWith(".")&&name !in listOf("node_modules","__pycache__","venv")){left--;walk(f,"$prefix$name/",level+1)}
    continue
   }
   left--
   if(a!=null&&a.isRegularFile&&!name.startsWith("."))results[prefix+name]=Pair(a.size(),a.lastModifiedTime().toMillis())
  }
 }
 walk(work,"",1)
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
// Mở để đọc trong app. Chỉ nhận chữ; tệp dài thì đọc phần đầu.
fun Main.view(path:String){
 val f=local(path);require(f.isFile){"Tệp không còn trong /work"}
 val max=300_000
 val b=f.inputStream().use{i->val a=ByteArray(max);var n=0;while(n<max){val k=i.read(a,n,max-n);if(k<0)break;n+=k};a.copyOf(n)}
 val text=if(b.any{it==0.toByte()})null else String(b)
 emit("view",obj("path" to path,"size" to f.length(),"text" to text,"cut" to (f.length()>max)))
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
