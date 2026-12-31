package vn.pocketpi.lab
import android.app.*
import android.os.Bundle
import android.widget.*
import android.view.*
import android.content.*
import android.net.*
import android.system.Os
import java.io.*
import java.util.zip.GZIPInputStream
import kotlin.concurrent.thread
import org.json.*
import android.webkit.*
import android.security.keystore.*
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore
import android.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

fun obj(vararg a:Pair<String,Any?>)=JSONObject().apply{a.forEach{put(it.first,it.second)}}
class Runner:Service(){
 override fun onBind(i:Intent?)=null
 override fun onCreate(){
  super.onCreate()
  getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("task","Tác vụ Pi",2))
  val open=PendingIntent.getActivity(this,1,Intent(this,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
  startForeground(21,Notification.Builder(this,"task").setSmallIcon(applicationInfo.icon).setContentTitle("PocketPi đang làm việc").setContentText("Chạm để xem hoặc dừng tác vụ").setContentIntent(open).setOngoing(true).build())
 }
 override fun onStartCommand(i:Intent?,flags:Int,id:Int)=START_NOT_STICKY
}
class Main:Activity(){
 lateinit var web:WebView
 val prefs by lazy{getSharedPreferences("pocket2",0)}
 val root by lazy{File(filesDir,"debian")}
 val work by lazy{File(root,"work")}
 val home by lazy{File(root,"root")}
 val voice by lazy{Voice(this)}
 val speech get()=prefs.getString("speech","vi")!!
 val reply get()=prefs.getString("reply","vi")!!
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==66)voice.permission(grantResults.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED)
 }
 val endpoint="https://api.deepseek.com"
 val url get()=prefs.getString("url",endpoint)!!
 val model get()=prefs.getString("model","deepseek-flash")!!
 var sid="pocket"
 val session get()=File(home,"$sid.jsonl")
 var key=""
 @Volatile var busy=false
 @Volatile var appInFront=false
 @Volatile var cancel=false
 @Volatile var proc:Process?=null
 var export:File?=null
 @Volatile var ready=false
 @Volatile var seq=0
 fun emit(type:String,value:Any="")=runOnUiThread{
  if(ready&&!isDestroyed)web.evaluateJavascript("window.receive("+obj("type" to type,"v" to value).toString().replace("\u2028","\\u2028").replace("\u2029","\\u2029")+")",null)
 }
 fun say(s:String)=emit("notice",s)
 fun state(s:String)=emit("status",s)
 fun config()=emit("config",obj("speech" to speech,"reply" to reply,"url" to url,"model" to model,"has" to key.isNotBlank(),"saved" to prefs.contains("secret"),"sid" to sid,"installed" to root.isDirectory,"partial" to partial()))
 fun good(id:String)=id=="pocket"||Regex("p[0-9]{13}").matches(id)
 fun newSession(){select("p"+System.currentTimeMillis())}
 fun select(id:String){
  retire();require(good(id));sid=id;prefs.edit().putString("sid",sid).apply();config();history()
 }
 fun recordFile(id:String,at:Long)=File(filesDir,"run-$id-$at.json")
 fun scan():Map<String,Pair<Long,Long>>{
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
 fun thinking(a:JSONArray)=buildString{
  for(i in 0 until a.length()){
   val c=a.optJSONObject(i)?:continue
   if(c.optString("type")=="thinking"&&!c.optBoolean("redacted"))append(c.optString("thinking","").take(12000))
  }
 }.take(12000)
 fun history(){
  val current=sid
  val f=session
  val ticket=++seq
  emit("history",JSONArray())
  thread{
   val items=java.util.ArrayDeque<JSONObject>()
   var n=0
   runCatching{
    if(f.isFile&&f.canonicalFile==f.absoluteFile)newestLines(f){line->
     if(line.length<4000000&&line.contains("\"message\"")&&!line.contains("\"message\":{\"role\":\"system\"")){
      val m=runCatching{JSONObject(line).optJSONObject("message")}.getOrNull()
      if(m!=null&&m.optString("role") in listOf("user","assistant","toolResult")){
       val content=m.optJSONArray("content")
       if(m.optString("role")=="assistant"){
        val record=recordFile(current,m.optLong("timestamp"))
        if(record.isFile)runCatching{
         val data=JSONObject(record.readText())
         val outputs=data.optJSONArray("files")?:JSONArray()
         for(j in outputs.length()-1 downTo 0){
          val path=outputs.getJSONObject(j).getString("path")
          if(!runCatching{local(path).isFile}.getOrDefault(false))outputs.remove(j)
         }
         m.put("run",data)
        }
        if(content!=null)m.put("thought",thinking(content))
       }
       if(content!=null)for(i in content.length()-1 downTo 0){
        val c=content.optJSONObject(i)?:continue
        when(c.optString("type")){
         "text"->c.put("text",c.optString("text").take(if(m.optString("role")=="toolResult")6000 else 60000))
         "toolCall"->c.put("arguments",(c.opt("arguments")?.toString()?:"").take(4000))
         else->content.remove(i)
        }
       }
       m.remove("response");m.remove("details")
       val length=m.toString().length
       if(length+n>700000)return@newestLines false
       items.addFirst(m);n+=length
      }
     }
     ticket==seq&&items.size<160&&n<700000
    }
   }.onFailure{say("Không đọc được lịch sử")}
   runOnUiThread{if(ticket==seq&&current==sid&&!busy)emit("history",JSONArray(items))}
  }
 }
 fun sessions(){
  val ids=home.listFiles().orEmpty().filter{it.extension=="jsonl"&&good(it.nameWithoutExtension)}.sortedByDescending{it.lastModified()}.map{it.nameWithoutExtension}
  emit("sessions",JSONArray((listOf(sid)+ids).distinct().map{obj("id" to it,"title" to prefs.getString(it,if(it=="pocket")"Hội thoại v0.1" else "Cuộc trò chuyện mới")!!)}))
 }
 fun secure(raw:String,save:Boolean):String{
  val name="pi-v2"
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  val k=(ks.getKey(name,null) as? SecretKey)?:KeyGenerator.getInstance("AES","AndroidKeyStore").apply{
   init(KeyGenParameterSpec.Builder(name,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
  }.generateKey()
  val c=Cipher.getInstance("AES/GCM/NoPadding")
  if(save){c.init(Cipher.ENCRYPT_MODE,k);return Base64.encodeToString(c.iv+c.doFinal(raw.toByteArray()),2)}
  val a=Base64.decode(raw,2);c.init(Cipher.DECRYPT_MODE,k,GCMParameterSpec(128,a,0,12));return String(c.doFinal(a,12,a.size-12))
 }
 fun settings(o:JSONObject){
  retire()
  val u=o.getString("url").trim().trimEnd('/')
  val uri=java.net.URI(u)
  require(uri.scheme=="https"&&!uri.host.isNullOrEmpty()&&uri.userInfo==null&&uri.query==null&&uri.fragment==null){"Cần địa chỉ HTTPS hợp lệ"}
  val m=o.getString("model").trim()
  require(m.matches(Regex("[a-zA-Z0-9_./:-]{1,160}"))){"Tên model không hợp lệ"}
  val k=o.optString("key").trim().ifEmpty{if(url==u&&!o.optBoolean("clear"))key else ""}
  require(!k.contains('\n')&&!k.contains('\r'))
  val p=prefs.edit().putString("url",u).putString("model",m).remove("secret")
  if(o.optBoolean("save")&&k.isNotEmpty())p.putString("secret",secure(k,true))
  val switched=u!=url
  p.apply();key=k
  if(switched)newSession() else config()
  emit("saved")
 }
 val ask get()=prefs.getBoolean("ask",true)
 val keep get()=prefs.getBoolean("keep",false)
 val profile get()=prefs.getString("profile","")!!
 val engine get()=prefs.getString("engine","")!!
 val folders get()=contentResolver.persistedUriPermissions.filter{it.isReadPermission&&android.provider.DocumentsContract.isTreeUri(it.uri)}
 val skillsDir get()=File(home,".pocket-v2/skills")
 fun options(){
  val mem=ActivityManager.MemoryInfo()
  getSystemService(ActivityManager::class.java).getMemoryInfo(mem)
  val skillNames=skillsDir.listFiles().orEmpty().filter{it.name.matches(Regex("[a-z0-9-]{1,48}"))&&File(it,"SKILL.md").isFile}.map{it.name}
  emit("options",obj("profile" to profile,"small" to prefs.getBoolean("small",false),"eco" to prefs.getBoolean("eco",true),"ask" to ask,"keep" to keep,"guide" to prefs.getBoolean("guide",false),"skills" to prefs.getBoolean("skills",false),"list" to JSONArray(skillNames),"engine" to engine,"warm" to (idle?.p?.isAlive==true),"ram" to android.os.Debug.getPss()/1024,"free" to mem.availMem/1048576,"trees" to JSONArray(folders.map{obj("uri" to it.uri.toString(),"name" to android.provider.DocumentsContract.getTreeDocumentId(it.uri),"write" to it.isWritePermission)})))
 }
 fun confirm(title:String,msg:String,fn:()->Unit){
  AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("Hủy",null).setPositiveButton("Đồng ý"){_,_->if(!busy)runCatching{fn()}.onFailure{emit("toast",it.message?:"Lỗi")}}.show()
 }
 fun approve(o:JSONObject):Boolean{
  val result=java.util.concurrent.ArrayBlockingQueue<Boolean>(1)
  var dialog:AlertDialog?=null
  runOnUiThread{
   if(!isDestroyed&&!isFinishing&&!cancel){
    val text=o.optString("message")
    dialog=AlertDialog.Builder(this).setTitle("Cho phép "+o.optString("title").lowercase()+"?").setMessage(text.take(12000)+if(text.length>12000)"\n… Đã rút gọn" else "")
      .setNegativeButton("Từ chối"){_,_->result.offer(false)}.setPositiveButton("Một lần"){_,_->result.offer(true)}.setOnCancelListener{result.offer(false)}.show()
   }
  }
  state("Chờ anh xác nhận…")
  try{
   val until=android.os.SystemClock.elapsedRealtime()+120000
   while(!cancel&&proc?.isAlive==true&&android.os.SystemClock.elapsedRealtime()<until){
    val r=result.poll(300,TimeUnit.MILLISECONDS);if(r!=null)return r
   }
   return false
  }finally{runOnUiThread{dialog?.dismiss()};state("Pi đang làm việc…")}
 }
 fun editGuide(o:JSONObject){
  val name=o.optString("name")
  require(name.isEmpty()||name.matches(Regex("[a-z0-9-]{1,48}")))
  val file=if(name.isEmpty())File(work,"AGENTS.md") else File(skillsDir,"$name/SKILL.md")
  require(file.canonicalFile==file.absoluteFile)
  if(!o.has("body")){
   require(file.length()<100000)
   emit("editor",obj("name" to name,"body" to if(file.exists())file.readText() else if(name.isEmpty())"" else "---\nname: $name\ndescription: Mô tả khi nào dùng kỹ năng này\n---\n"))
  }else job{
   install();require(file.canonicalFile==file.absoluteFile)
   val body=o.getString("body");require(body.length<30000)
   file.parentFile!!.mkdirs()
   val t=File.createTempFile("edit",".tmp",file.parentFile);t.writeText(body);check(t.renameTo(file))
   emit("toast","Đã lưu. Bật tính năng trong Hệ thống để áp dụng.")
  }
 }
 fun tree(o:JSONObject){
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
   onActivityResult(1,RESULT_OK,Intent().setData(doc));return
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
 fun archive(uri:Uri,restore:Boolean)=job{
  if(!restore){
   install();state("Sao lưu Debian và dữ liệu…")
   DataOutputStream(BufferedOutputStream(java.util.zip.GZIPOutputStream(contentResolver.openOutputStream(uri)!!,65536))).use{out->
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
 data class Warm(val p:Process,val w:BufferedWriter,val r:BufferedReader,val id:String)
 @Volatile var idle:Warm?=null
 val idleTimer=android.os.Handler(android.os.Looper.getMainLooper())
 @Synchronized fun retire(){
  val old=idle?:return;idle=null;idleTimer.removeCallbacksAndMessages(null)
  thread{runCatching{old.w.close();if(!old.p.waitFor(3,TimeUnit.SECONDS))kill(old.p)}}
 }
 inner class Bridge{
  @JavascriptInterface fun voiceData(id:Int,index:Int):String=voice.chunk(id,index)
  @JavascriptInterface fun post(json:String){runOnUiThread{
   var pending=false
   try{
    val o=JSONObject(json)
    val a=o.getString("a");pending=a=="send"
    if(a=="cancelVoice"){voice.cancel();return@runOnUiThread}
    if(a=="stopVoice"){voice.stop();return@runOnUiThread}
    if(voice.active&&a !in listOf("copy","theme")){emit("toast","Dừng mic trước");return@runOnUiThread}
    if(busy&&a !in listOf("stop","copy","theme")){emit("toast","Chờ hoặc dừng tác vụ trước");return@runOnUiThread}
    when(a){
     "listen"->voice.begin()
     "language"->{
      val lang=o.getString("lang");val response=o.optString("reply",reply)
      require(lang in listOf("vi","en")&&response in listOf("vi","en","mic"))
      if(response!=reply||response=="mic"&&lang!=speech)retire()
      prefs.edit().putString("speech",lang).putString("reply",response).apply()
      config()
     }
     "options"->options()
     "prefs"->{
      val p=o.getString("profile").trim();require(p.length<=800)
      val change={retire();prefs.edit().putString("profile",p).putBoolean("small",o.optBoolean("small")).putBoolean("eco",o.optBoolean("eco",true)).putBoolean("ask",o.getBoolean("ask")).putBoolean("keep",o.getBoolean("keep")).putBoolean("skills",o.getBoolean("skills")).putBoolean("guide",o.getBoolean("guide")).apply();emit("saved")}
      if(ask&&!o.getBoolean("ask"))confirm("Tắt xác nhận?","Pi có thể chạy lệnh và sửa dữ liệu mà không hỏi.",change) else change()
     }
     "editGuide"->editGuide(o)
     "folder"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(65 or if(o.optBoolean("write"))2 else 0).putExtra("readOnly",!o.optBoolean("write")).also{prefs.edit().putBoolean("writeTree",o.optBoolean("write")).apply()},3)
     "tree"->tree(o)
     "release"->{retire();options()}
     "update"->confirm("Cập nhật Pi từ npm?","Tải @earendil-works/pi-coding-agent từ registry.npmjs.org. Môi trường gốc được giữ lại."){emit("saved");launch(null,true)}
     "factory"->{retire();prefs.edit().remove("engine").apply();options()}
     "backup"->startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"PocketPi-"+System.currentTimeMillis()+".pp4"),4)
     "restore"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),5)
     "ready"->{ready=true;config();history()}
     "theme"->{val dark=o.optBoolean("dark");val c=if(dark)0xff171819.toInt() else -1;window.statusBarColor=c;window.navigationBarColor=c;window.decorView.systemUiVisibility=if(dark)0 else 8208}
     "save"->settings(o)
     "list"->sessions()
     "new"->newSession()
     "select"->select(o.getString("id"))
     "send"->{val msg=o.getString("msg").trim();require(msg.isNotEmpty()&&key.isNotBlank())
      seq++
      if(!prefs.contains(sid)&&!session.exists())prefs.edit().putString(sid,msg.take(55)).apply()
      launch(msg)}
     "runtime"->job{
      install();check(!cancel);inspectRuntime()
      say("✓ Có đủ tệp chính của Debian, Bash, Python, Node và Pi. Còn trống "+filesDir.usableSpace/1000000+" MB. Chọn Kiểm tra ngoại tuyến để thử chạy.")
     }
     "test"->launch(null)
     "stop"->stopRun()
     "files"->{val path=o.optString("path");thread{runCatching{files(path)}.onFailure{emit("toast","Không mở được thư mục")}}}
     "pick"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addCategory(Intent.CATEGORY_OPENABLE),1)
     "export"->{val f=local(o.getString("path"));require(f.isFile){"Tệp không còn trong /work"};export=f
      startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())?:"application/octet-stream").putExtra(Intent.EXTRA_TITLE,f.name),2)}
     "copy"->{(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pi",o.getString("text")));emit("toast","Đã sao chép")}
    }
   }catch(e:Exception){emit(if(pending)"rejected" else "toast",e.message?:"Có lỗi xảy ra")}
  }}
 }
 fun copyChecked(input:InputStream,out:OutputStream){
  val buffer=ByteArray(65536)
  while(true){check(!cancel);val n=input.read(buffer);if(n<0)return;out.write(buffer,0,n)}
 }
 fun local(path:String):File{
  val f=if(path.isEmpty())work else File(work,path)
  require(f.canonicalFile==f.absoluteFile&&(f==work||f.path.startsWith(work.path+"/"))){"Đường dẫn không hợp lệ"}
  return f
 }
 fun files(path:String){
  val dir=local(path)
  val rows=dir.listFiles().orEmpty().filter{!java.nio.file.Files.isSymbolicLink(it.toPath())&&(it.isFile||it.isDirectory)}.sortedWith(compareBy<File>{!it.isDirectory}.thenBy{it.name}).take(500)
  emit("files",obj("path" to path,"items" to JSONArray(rows.map{obj("name" to it.name,"dir" to it.isDirectory,"size" to it.length())})))
 }
 override fun onActivityResult(r:Int,c:Int,data:Intent?){
  super.onActivityResult(r,c,data);if(data==null||c!=RESULT_OK||busy)return
  val u=data.data
  if(r==3&&u!=null){
   runCatching{contentResolver.takePersistableUriPermission(u, data.flags and (if(prefs.getBoolean("writeTree",false))3 else 1));options()}.onFailure{emit("toast","Không lưu được quyền")}
   return
  }
  if(r==4&&u!=null){emit("saved");archive(u,false);return}
  if(r==5&&u!=null){confirm("Phục hồi toàn bộ môi trường?","Chỉ dùng bản sao chính anh đã tạo. Mã trong bản sao có thể chạy và đọc key. Debian, file và phiên hiện tại sẽ được thay bằng bản sao."){emit("saved");archive(u,true)};return}
  job{
   if(r==1){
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
   }else{
    val f=export?:error("Hãy chọn lại tệp");export=null;require(f.isFile&&f.canonicalFile==f.absoluteFile)
    f.inputStream().use{a->contentResolver.openOutputStream(data.data!!,"wt")!!.use{copyChecked(a,it)}};emit("toast","Đã xuất "+f.name)
   }
  }
 }
 override fun onCreate(b:Bundle?){
  super.onCreate(b)
  prefs.getString("rollback",null)?.let{if(!root.exists())File(filesDir,it).renameTo(root)}
  sid=prefs.getString("sid","pocket")!!
  key=runCatching{prefs.getString("secret",null)?.let{secure(it,false)}?:""}.getOrDefault("")
  web=WebView(this)
  web.settings.apply{javaScriptEnabled=true;domStorageEnabled=true;allowFileAccess=false;allowContentAccess=false;blockNetworkLoads=true}
  web.webViewClient=object:WebViewClient(){
   override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=true
  }
  web.addJavascriptInterface(Bridge(),"Native")
  setContentView(web);web.loadUrl("file:///android_asset/ui/index.html")
 }
 override fun onBackPressed(){web.evaluateJavascript("window.back ? back() : false"){if(it!="true")moveTaskToBack(true)}}
 fun job(chat:Boolean=false,fn:()->Unit){
  if(!chat)retire()
  busy=true;cancel=false;emit("busy",true)
  runCatching{startService(Intent(this,Runner::class.java))}.onFailure{emit("toast","Giữ app mở trong lúc chạy")}
  thread{
   try{fn()}catch(e:Throwable){if(!cancel)say("Lỗi · "+e.toString().let{if(key.isBlank())it else it.replace(key,"***")})}
   finally{
    runCatching{proc?.let{kill(it)}};proc=null
    runOnUiThread{stopService(Intent(this,Runner::class.java));busy=false;if(cancel)say(if(partial())"Đã tạm dừng. Mở Cài đặt → Tiếp tục cài Debian." else "Đã dừng");emit("busy",false);config()}
   }
  }
 }
 fun stopRun(){cancel=true;state("Đang dừng…");proc?.let{thread{kill(it)}}}
 fun kill(p:Process){
  if(!p.isAlive)return
  try{val pid=Regex("pid=(\\d+)").find(p.toString())?.groupValues?.get(1)?.toInt();if(pid!=null&&p.isAlive)Os.kill(pid,3)}catch(_:Exception){}
  if(!p.waitFor(1500,java.util.concurrent.TimeUnit.MILLISECONDS))p.destroyForcibly()
 }
 override fun onStart(){super.onStart();appInFront=true}
 override fun onStop(){appInFront=false;if(voice.active){voice.cancel();emit("voice",obj("event" to "reset"))};retire();super.onStop()}
 override fun onTrimMemory(level:Int){
  super.onTrimMemory(level)
  if(level>=10)retire()
 }
 override fun onDestroy(){ready=false;voice.cancel();retire();stopRun();web.destroy();super.onDestroy()}
 fun removeStage(f:File){if(!java.nio.file.Files.isSymbolicLink(f.toPath())&&f.isDirectory)f.listFiles()?.forEach{removeStage(it)};check(f.delete())}
 fun partial()=!root.exists() && File(filesDir,"stage").isDirectory
 fun install(){
  if(root.isDirectory)return
  try{
   Debian.install(root,{assets.open("base.gz",android.content.res.AssetManager.ACCESS_STREAMING)},{cancel},{state(it)})
  }catch(e:Exception){
   val detail=when{
    e is EOFException || e is java.util.zip.ZipException -> "Gói Debian bị lỗi. Hãy cập nhật lại APK cùng chữ ký, giữ nguyên dữ liệu."
    e.message?.contains("ENOSPC")==true -> "Bộ nhớ đầy. Giải phóng dung lượng rồi thử tiếp."
    else -> e.message ?: "Không đọc được gói cài đặt."
   }
   throw IOException("Chưa cài xong Debian. $detail",e)
  }
  say("✓ Đã cài và kiểm tra Debian ARM64")
 }
 fun inspectRuntime(){
  val bad=Debian.missing(root)
  check(bad.isEmpty()){"Thiếu hoặc không chạy được: "+bad.joinToString()+". Hãy xuất tệp quan trọng và khôi phục bản sao tốt. Không xóa dữ liệu ứng dụng."}
 }
 fun launch(msg:String?,update:Boolean=false)=job(msg!=null){
  install();check(!cancel)
  inspectRuntime()
  val test=msg==null
  val started=android.os.SystemClock.elapsedRealtime()
  var before:Map<String,Pair<Long,Long>>?=null
  var changed=false
  var startup=0L
  fun snapshot(){if(before==null)before=runCatching{scan()}.getOrDefault(emptyMap())}
  if(!test&&!ask)snapshot()
  var lastAt=0L
  var context:JSONObject?=null
  if(test&&!update)say("Kiểm tra offline · Debian ARM64")
  val selected=if(test)"deepseek-flash" else model
  val provider=if(test||url==endpoint&&selected in listOf("deepseek-flash","deepseek-v4-pro"))"deepseek" else "pocketcustom"
  for(name in listOf("start","guard2.cjs","approve.mjs")){
   val f=File(root,"opt/pocket/"+if(name=="start")"start2" else name)
   require(f.canonicalFile==f.absoluteFile)
   val bytes=assets.open("ui/$name").use{it.readBytes()}
   if(f.length()!=bytes.size.toLong()||!f.readBytes().contentEquals(bytes)){
    val t=File.createTempFile("boot",".tmp",f.parentFile);t.writeBytes(bytes);check(t.renameTo(f))
   }
  }
  val agent=File(home,".pocket-v2");agent.mkdirs()
  val settings=File(agent,"models.json")
  require(settings.canonicalFile==settings.absoluteFile)
  if(provider=="pocketcustom"){
   val p=obj("baseUrl" to url,"api" to "openai-completions","apiKey" to "POCKET_KEY","models" to JSONArray().put(obj("id" to selected)))
   val config=obj("providers" to obj("pocketcustom" to p)).toString()
   if(!settings.exists()||settings.length()>65536||settings.readText()!=config)settings.writeText(config)
  }else if(settings.exists())settings.delete()
  state(if(update)"Chuẩn bị cập nhật…" else "Đang khởi động Pi…")
  val lib=applicationInfo.nativeLibraryDir
  val net=getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
  val dns=net.getLinkProperties(net.activeNetwork)?.dnsServers?.mapNotNull{it.hostAddress?.substringBefore('%')}?.take(3).orEmpty()
  if(dns.isNotEmpty()){
   val f=File(root,"etc/resolv.conf")
   val content=dns.joinToString(""){"nameserver $it\n"}
   if(f.canonicalFile==f.absoluteFile&&(!f.exists()||f.length()>4096||f.readText()!=content))f.writeText(content)
  }
  val tmp=File(cacheDir,"proot");tmp.mkdirs()
  val args=mutableListOf("$lib/libproot.so","--kill-on-exit","--link2symlink","--sysvipc","-L","-0","--rootfs=$root","--cwd=/work")
  for(v in listOf("/dev","/proc","/sys","/dev/urandom:/dev/random","/proc/self/fd:/dev/fd","$root/var/lib/pocket/shm:/dev/shm","$root/var/lib/pocket/empty:/sys/fs/selinux","/system","/apex")){args.add("-b");args.add(v)}
  args.addAll(listOf("/usr/bin/env","-i","HOME=/root","SHELL=/bin/bash","UV_USE_IO_URING=0","USER=root","LANG=C.UTF-8","TERM=dumb","TMPDIR=/tmp","PI_SKIP_VERSION_CHECK=1","PI_CODING_AGENT_DIR=/root/.pocket-v2","PATH=/opt/node/bin:/opt/python/bin:/usr/local/bin:/usr/bin:/bin","NODE_OPTIONS=--dns-result-order=ipv4first","SMALL="+if(prefs.getBoolean("small",false))"1" else "0","ECONOMY="+if(prefs.getBoolean("eco",true))"1" else "0","REPLY="+(if(reply=="mic")speech else reply),"PROFILE=$profile","ASK="+if(ask)"1" else "0","UPDATED="+if(engine.isNotEmpty())"1" else "0","SKILLS="+if(prefs.getBoolean("skills",false))"1" else "0","USEGUIDE="+if(prefs.getBoolean("guide",false))"1" else "0","PROVIDER=$provider","MODEL=$selected","/bin/bash","/opt/pocket/start2",if(update)"update" else if(test)"test" else "chat",sid))
  val pb=ProcessBuilder(args).directory(filesDir)
  pb.environment().apply{clear();put("LD_LIBRARY_PATH",lib);put("PROOT_LOADER","$lib/libproot-loader.so");put("PROOT_TMP_DIR",tmp.path);put("PROOT_L2S_DIR","$root/root/.l2s");put("PROOT_NO_SECCOMP","1");put("PATH","/system/bin")}
  check(!cancel)
  val warm=synchronized(this){val old=idle;idle=null;idleTimer.removeCallbacksAndMessages(null);old?.takeIf{it.id==sid&&it.p.isAlive&&!test}}
  val p=warm?.p?:pb.start();proc=p;check(!cancel)
  val err=StringBuffer()
  val gate=java.util.concurrent.CountDownLatch(if(warm==null&&ask&&!update)1 else 0)
  if(warm==null)thread{try{p.errorStream.bufferedReader().forEachLine{if(it=="POCKET_GATE_READY")gate.countDown() else if(err.length<3000)err.append(it+"\n")}}catch(_:IOException){}}
  val deadline=thread(isDaemon=true){try{if(!p.waitFor(if(test&&!update)120L else 600L,TimeUnit.SECONDS)&&p===proc){say("Hết thời gian chờ.");kill(p)}}catch(_:InterruptedException){}}
  if(update){
   state("Đang tải và kiểm tra Pi…")
   var ver=""
   p.inputStream.bufferedReader().forEachLine{if(it.startsWith("UPDATED="))ver=it.substringAfter("=")}
   check(p.waitFor()==0&&ver.isNotBlank()){"Cập nhật thất bại. "+err.toString().takeLast(600)}
   prefs.edit().putString("engine",ver).apply();say("Đã cập nhật Pi "+ver);return@job
  }
  val w=warm?.w?:p.outputStream.bufferedWriter()
  fun command(o:JSONObject){w.write(o.toString()+"\n");w.flush()}
  var done=false;var failed=false
  try{
   if(!test&&warm==null){w.write(key+"\n");w.flush()}
   command(JSONObject().put("type","get_state").put("id","check"))
   val reader=warm?.r?:p.inputStream.bufferedReader()
   val partial=StringBuilder()
   var lastFlush=0L
   fun flushText(){
    if(partial.isEmpty())return
    emit("delta",partial.toString());partial.clear();lastFlush=android.os.SystemClock.elapsedRealtime()
   }
   while(!cancel){
    val s=reader.readLine()?:break
    if(!s.startsWith("{")){if(test)say(s+"\n");continue}
    val o=JSONObject(s)
    if(o.optString("type")!="message_update")flushText()
    when(o.optString("type")){
     "extension_ui_request"->{
      val permit=o.optString("method")=="confirm"&&approve(o)
      if(permit){snapshot();changed=true}
      command(obj("type" to "extension_ui_response","id" to o.getString("id"),"confirmed" to permit,"cancelled" to !permit))
     }
     "response"->{
      if(o.optString("id")=="final-stats"){
       context=o.optJSONObject("data")?.optJSONObject("contextUsage")
       done=true
       break
      }
      if(!o.optBoolean("success"))error(o.optString("error"))
      if(o.optString("id")=="check"){
       require(o.optJSONObject("data")?.optJSONObject("model")?.optString("id")==selected){"Pi chưa nhận đúng model"};if(test){done=true;break}
       check(gate.await(3,TimeUnit.SECONDS)){"Không tải được bước xác nhận. Hãy quay về Pi gốc."}
       startup=android.os.SystemClock.elapsedRealtime()-started
       state("Pi đang làm việc…")
       command(JSONObject().put("id","run").put("type","prompt").put("message",msg))
      }
     }
     "tool_execution_start"->{if(o.optString("toolName")!="read")changed=true;emit("tool",obj("name" to o.optString("toolName"),"id" to o.optString("toolCallId"),"args" to (o.opt("args")?.toString()?:"").take(4000)))}
     "tool_execution_end"->emit("result",obj("id" to o.optString("toolCallId"),"failed" to o.optBoolean("isError"),"out" to (o.optJSONObject("result")?.optJSONArray("content")?.optJSONObject(0)?.optString("text")?:"").take(6000)))
     "message_update"->{val v=o.optJSONObject("assistantMessageEvent");if(v?.optString("type")=="text_delta"){partial.append(v.optString("delta"));if(partial.length>=512||android.os.SystemClock.elapsedRealtime()-lastFlush>=60)flushText()}}
     "message_end"->{val m=o.optJSONObject("message")
      if(m?.optString("role")=="assistant"){
       val a=m.optJSONArray("content")?:JSONArray()
       val text=buildString{for(i in 0 until a.length())a.optJSONObject(i)?.let{if(it.optString("type")=="text")append(it.optString("text"))}}
       lastAt=m.optLong("timestamp")
       emit("answer",obj("text" to text,"thought" to thinking(a),"usage" to m.optJSONObject("usage")))
       if(m.optString("stopReason")=="error"){failed=true;say(m.optString("errorMessage","Lỗi model").replace(key,"***"))}
      }
     }
     "agent_settled"->command(obj("type" to "get_session_stats","id" to "final-stats"))
    }
   }
   deadline.interrupt()
   if(done&&!cancel&&!failed&&keep&&!test&&p.isAlive&&ready&&appInFront&&!isFinishing&&!isDestroyed){
    val cache=Warm(p,w,reader,sid)
    synchronized(this){
     if(appInFront&&ready&&!cancel){
      idle=cache;proc=null
      idleTimer.postDelayed({synchronized(this){if(idle===cache)retire()}},60000L)
     }
    }
    if(proc===p){w.close();p.waitFor(3,TimeUnit.SECONDS)}
   }else{
    w.close()
    if(!p.waitFor(5,TimeUnit.SECONDS))kill(p)
   }
   check(done){"Pi đã thoát trước khi hoàn tất"}
   if(!test&&!cancel){
    val files=JSONArray()
    if(changed&&before!=null)runCatching{val prior=before!!;scan().filter{prior[it.key]!=it.value}.entries.sortedByDescending{it.value.second}.take(12).forEach{
     files.put(obj("path" to it.key,"size" to it.value.first,"updated" to prior.containsKey(it.key)))
    }}
    val run=obj("startup" to startup,"warm" to (warm!=null),"files" to files,"ms" to (android.os.SystemClock.elapsedRealtime()-started),"ctx" to context,"custom" to (provider=="pocketcustom"))
    if(lastAt>0)runCatching{recordFile(sid,lastAt).writeText(run.toString())}
    emit("run",run)
   }
   check(!failed){"Kiểm tra mạng, key và hạn mức API"}
   if(test){check(File(work,"PocketPi-demo.xlsx").length()>0);say("✓ Pi RPC · DeepSeek Flash\n✓ Excel sẵn sàng. Mở /work để tải xuống.\n")}
  }finally{deadline.interrupt();if(!done&&!cancel&&err.isNotEmpty())say("\n"+(if(key.isBlank())err.toString() else err.toString().replace(key,"***")))}
 }
}

// Read backwards by block, joining split UTF-8 lines before decoding.
fun newestLines(f:File, accept:(String)->Boolean){
 RandomAccessFile(f,"r").use{r->
  var pos=r.length()
  val buf=ByteArray(32768)
  val parts=java.util.ArrayDeque<ByteArray>()
  var size=0L
  fun segment(from:Int,to:Int){
   size+=to-from
   if(size<=4000000L&&to>from)parts.addFirst(buf.copyOfRange(from,to))
  }
  fun finish():Boolean{
   val ok=if(size in 1..4000000L){
    val line=if(parts.size==1)parts.first else ByteArray(size.toInt()).also{b->
     var i=0;for(p in parts){p.copyInto(b,i);i+=p.size}
    }
    accept(String(line,Charsets.UTF_8))
   }else true
   parts.clear();size=0;return ok
  }
  while(pos>0){
   var end=minOf(buf.size.toLong(),pos).toInt()
   pos-=end;r.seek(pos);r.readFully(buf,0,end)
   for(i in end-1 downTo 0)if(buf[i]==10.toByte()){
    segment(i+1,end);if(!finish())return;end=i
   }
   segment(0,end)
  }
  finish()
 }
}
