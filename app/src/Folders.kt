package vn.pocketpi.lab
import android.app.*
import android.content.*
import kotlin.concurrent.thread
import org.json.*

// Thư mục Android mà người dùng đã cấp quyền.
val Core.folders get()=contentResolver.persistedUriPermissions.filter{it.isReadPermission&&android.provider.DocumentsContract.isTreeUri(it.uri)}
fun Core.tree(o:JSONObject){
 val ref=folders.first{it.uri.toString()==o.getString("uri")}
 val u=ref.uri
 val id=android.provider.DocumentsContract.getTreeDocumentId(u)
 val target=android.provider.DocumentsContract.buildDocumentUriUsingTree(u,id)
 if(o.optBoolean("forget")){
  contentResolver.releasePersistableUriPermission(u,if(ref.isWritePermission)3 else 1);options();return
 }
 if(o.has("path")){
  val f=local(o.getString("path"));require(f.isFile&&ref.isWritePermission)
  confirm("Xuất bản sao?",f.name+" → "+id){job{
   val out=android.provider.DocumentsContract.createDocument(contentResolver,target,"application/octet-stream",f.name)!!
   f.inputStream().use{input->contentResolver.openOutputStream(out)!!.use{copyChecked(input,it)}};emit("toast","Đã lưu bản sao")
  }};return
 }
 val items=JSONArray()
 val child=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(u,id)
 if(o.has("doc")){
  val doc=android.provider.DocumentsContract.buildDocumentUriUsingTree(u,o.getString("doc"))
  ui?.deliver(1,Activity.RESULT_OK,Intent().setData(doc));return
 }
 thread{
  runCatching{
   contentResolver.query(child,arrayOf("document_id","_display_name","mime_type"),null,null,null)?.use{c->
    while(c.moveToNext()&&items.length()<500)if(c.getString(2)!="vnd.android.document/directory")items.put(obj("doc" to c.getString(0),"name" to c.getString(1)))
   }
   emit("tree",obj("uri" to u.toString(),"name" to id,"items" to items))
  }.onFailure{emit("toast","Không đọc được thư mục")}
 }
}
