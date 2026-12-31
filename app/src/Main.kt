package vn.pocketpi.lab
import android.app.*
import android.content.*
import android.os.Bundle
import android.webkit.*
import java.io.*
import kotlin.concurrent.thread
import org.json.*

fun obj(vararg a:Pair<String,Any?>)=JSONObject().apply{a.forEach{put(it.first,it.second)}}
class Main:Activity(){
 lateinit var web:WebView
 val prefs by lazy{getSharedPreferences("pocket2",0)}
 val root by lazy{File(filesDir,"debian")}
 val work by lazy{File(root,"work")}
 val home by lazy{File(root,"root")}
 val voice by lazy{Voice(this)}
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==66)voice.permission(grantResults.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED)
 }
 val endpoint="https://api.deepseek.com"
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
 var asked:String?=null
 var optionsSeq=0
 var notesApi="https://api.github.com"
 @Volatile var notesTicket=0
 @Volatile var notesLink:java.net.HttpURLConnection?=null
 val notesLock=Any()
 // Đóng gói JSON ở luồng gọi, luồng giao diện chỉ còn việc gửi.
 fun emit(type:String,value:Any="")=show(obj("type" to type,"v" to value).toString())
 fun show(json:String){
  val js="window.receive("+json.replace("\u2028","\\u2028").replace("\u2029","\\u2029")+")"
  runOnUiThread{if(ready&&!isDestroyed)web.evaluateJavascript(js,null)}
 }
 fun say(s:String)=emit("notice",s)
 fun state(s:String)=emit("status",s)
 fun config()=emit("config",obj("speech" to speech,"reply" to reply,"url" to url,"model" to model,"has" to key.isNotBlank(),"saved" to prefs.contains("secret"),"sid" to sid,"installed" to root.isDirectory,"partial" to partial(),"perm" to if(full)"full" else if("all" in grants)"turn" else "ask"))
 fun good(id:String)=id=="pocket"||Regex("p[0-9]{13}").matches(id)
 fun newSession(){select("p"+System.currentTimeMillis())}
 fun select(id:String){
  retire();require(good(id));sid=id;prefs.edit().putString("sid",sid).apply();config();history()
 }
 fun confirm(title:String,msg:String,fn:()->Unit){
  AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("Hủy",null).setPositiveButton("Đồng ý"){_,_->if(!busy)runCatching{fn()}.onFailure{emit("toast",it.message?:"Lỗi")}}.show()
 }
 // Quyền chỉ có hiệu lực trong một lượt: "all", "local" hoặc "ssh<số>".
 val grants:MutableSet<String> =java.util.concurrent.ConcurrentHashMap.newKeySet()
 val links=mutableMapOf<Int,Pair<SshLink,String>>()
 @Volatile var idle:Warm?=null
 @Volatile var retiring:Process?=null
 val idleTimer=android.os.Handler(android.os.Looper.getMainLooper())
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
     "network"->showNetwork()
     "networkAccess"->networkAccess(o.getBoolean("enabled"))
     "prefs"->{
      val p=o.getString("profile").trim();require(p.length<=800)
      val change={retire();prefs.edit().putString("profile",p).putBoolean("small",o.optBoolean("small")).putBoolean("eco",o.optBoolean("eco",true)).putBoolean("keep",o.getBoolean("keep")).putBoolean("skills",o.getBoolean("skills")).putBoolean("guide",o.getBoolean("guide")).apply();emit("saved")}
      change()
     }
     "perm"->{
      val mode=o.getString("mode");require(mode in listOf("ask","turn","full"))
      val change={grants.clear();if(mode=="turn")grants.add("all");prefs.edit().putString("perm",if(mode=="full")"full" else "ask").apply();config()}
      if(mode=="full"&&!full)confirm("Bật toàn quyền?","Pi sẽ chạy lệnh, sửa và xóa mà không hỏi, trên điện thoại và trên mọi server đã lưu. Quyền này giữ tới khi anh tắt.",change) else change()
     }
     "servers"->showServers()
     "serverSave"->saveServer(o)
     "serverTest"->testServer(o.getInt("n"))
     "serverDelete"->{val s=server(o.getInt("n"))?:error("Mẫu này không còn");confirm("Xóa mẫu "+s.getInt("n")+"?",s.getString("label")+"\nMật khẩu hoặc khóa đã lưu cũng bị xóa."){deleteServer(s.getInt("n"))}}
     "notes"->showNotes()
     "notesSave"->saveNotes(o)
     "notesSync"->{require(notesOn){"Chưa nối kho ghi chú"};job{notesNow()}}
     "notesForget"->confirm("Ngắt kho ghi chú?","Xóa token khỏi máy. Ghi chú trong /work/kho và trên GitHub vẫn còn."){forgetNotes()}
     "keyFile"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),6)
     "editGuide"->editGuide(o)
     "folder"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(65 or if(o.optBoolean("write"))2 else 0).putExtra("readOnly",!o.optBoolean("write")).also{prefs.edit().putBoolean("writeTree",o.optBoolean("write")).apply()},3)
     "tree"->tree(o)
     "release"->{retire();options()}
     "update"->confirm("Cập nhật Pi từ npm?","Tải @earendil-works/pi-coding-agent từ registry.npmjs.org. Môi trường gốc được giữ lại."){emit("saved");launch(null,true)}
     "factory"->{retire();prefs.edit().remove("engine").apply();options()}
     "backup"->startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"PocketPi-"+System.currentTimeMillis()+".pp4"),4)
     "restore"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),5)
     "ready"->{ready=true;config();history();quick()}
     "keyboard"->keyboard()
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
     "view"->{val path=o.getString("path");thread{runCatching{view(path)}.onFailure{emit("toast",if(it is IllegalArgumentException)it.message!! else "Không mở được tệp")}}}
     "page"->{val path=o.getString("path");val n=o.getInt("n");thread{runCatching{pdfPage(path,n)}}}
     "openPage"->openPage(o.getString("path"))
     "pick"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addCategory(Intent.CATEGORY_OPENABLE),1)
     "export"->{val f=local(o.getString("path"));require(f.isFile){"Tệp không còn trong /work"};export=f
      startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())?:"application/octet-stream").putExtra(Intent.EXTRA_TITLE,f.name),2)}
     "copy"->{(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pi",o.getString("text")));emit("toast","Đã sao chép")}
    }
   }catch(e:Exception){emit(if(pending)"rejected" else "toast",e.message?:"Có lỗi xảy ra")}
  }}
 }
 fun deliver(r:Int,c:Int,data:Intent?)=onActivityResult(r,c,data)
 override fun onActivityResult(r:Int,c:Int,data:Intent?){
  super.onActivityResult(r,c,data);if(data==null||c!=RESULT_OK||busy)return
  val u=data.data
  if(r==3&&u!=null){
   runCatching{contentResolver.takePersistableUriPermission(u, data.flags and (if(prefs.getBoolean("writeTree",false))3 else 1));options()}.onFailure{emit("toast","Không lưu được quyền")}
   return
  }
  if(r==4&&u!=null){emit("saved");archive(u,false);return}
  if(r==5&&u!=null){confirm("Phục hồi toàn bộ môi trường?","Chỉ dùng bản sao chính anh đã tạo. Mã trong bản sao có thể chạy và đọc key. Debian, file và phiên hiện tại sẽ được thay bằng bản sao."){emit("saved");archive(u,true)};return}
  if(r==6&&u!=null){
   runCatching{
    val b=contentResolver.openInputStream(u)!!.use{val a=ByteArray(65537);var n=0;while(n<a.size){val k=it.read(a,n,a.size-n);if(k<0)break;n+=k};require(n<a.size){"Tệp quá lớn"};String(a,0,n)}
    require("PRIVATE KEY" in b||b.startsWith("PuTTY")){"Đây không phải khóa SSH riêng"};emit("keyFile",b)
   }.onFailure{emit("toast",it.message?:"Không đọc được tệp")}
   return
  }
  job{
   if(r==1)importFiles(data) else exportFile(data)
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
 override fun onStart(){super.onStart();appInFront=true}
 override fun onResume(){super.onResume();Quick.take()?.let{asked=it};quick()}
 override fun onStop(){appInFront=false;asked=null;if(voice.active){voice.cancel();emit("voice",obj("event" to "reset"))};retire();super.onStop()}
 override fun onTrimMemory(level:Int){
  super.onTrimMemory(level)
  if(level>=10)retire()
 }
 override fun onDestroy(){ready=false;voice.cancel();retire();stopRun();web.destroy();super.onDestroy()}
}
