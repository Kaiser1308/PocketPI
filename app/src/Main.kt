package vn.pocketpi.lab
import android.app.*
import android.content.*
import android.os.Bundle
import android.webkit.*
import java.io.*
import kotlin.concurrent.thread
import org.json.*

class Main:Activity(){
 lateinit var web:WebView
 val voice by lazy{Voice(core,{emit("voice",it)},{appInFront}){requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO),66)}}
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==66)voice.permission(grantResults.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED)
 }
 @Volatile var appInFront=false
 @Volatile var ready=false
 var asked:String?=null
 fun dropVoice(){if(voice.active){voice.cancel();emit("voice",obj("event" to "reset"))}}
 // Câu đang chờ duyệt nằm ở Core. Main tạo lại thì hỏi lại, đóng Main không tính là trả lời.
 private var asking:Pair<Ask,AlertDialog>?=null
 fun showAsk(){
  val a=core.ask?:return
  if(asking?.first===a||isDestroyed||isFinishing)return
  val b=AlertDialog.Builder(this).setTitle(a.title).setMessage(a.text.take(12000)+if(a.text.length>12000)"\n… Đã rút gọn" else "")
   .setNegativeButton("Từ chối"){_,_->a.answer.offer(0)}.setPositiveButton(if(a.turn)"Một lần" else "Đồng ý"){_,_->a.answer.offer(1)}.setOnCancelListener{a.answer.offer(0)}
  if(a.turn)b.setNeutralButton("Hết lượt này"){_,_->a.answer.offer(2)}
  asking=a to b.show()
 }
 fun closeAsk(){asking?.second?.dismiss();asking=null}
 fun run(js:String){if(ready&&!isDestroyed)web.evaluateJavascript(js,null)}
 fun emit(type:String,value:Any="")=core.emit(type,value)
 fun confirm(title:String,msg:String,fn:()->Unit){
  AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("Hủy",null).setPositiveButton("Đồng ý"){_,_->if(!core.busy)runCatching{fn()}.onFailure{emit("toast",it.message?:"Lỗi")}}.show()
 }
 inner class Bridge{
  @JavascriptInterface fun voiceData(id:Int,index:Int):String=voice.chunk(id,index)
  @JavascriptInterface fun post(json:String){runOnUiThread{with(core){
   var pending=false
   try{
    val o=JSONObject(json)
    val a=o.getString("a");pending=a=="send"
    if(a=="cancelVoice"){voice.cancel();return@with}
    if(a=="stopVoice"){voice.stop();return@with}
    if(voice.active&&a !in listOf("copy","theme")){emit("toast","Dừng mic trước");return@with}
    if(busy&&a !in listOf("stop","copy","theme","ready")){emit("toast","Chờ hoặc dừng tác vụ trước");return@with}
    when(a){
     "listen"->voice.begin()
     "ears"->{useGoogle(o.getBoolean("google"));config()}
     "spoken"->{prefs.edit().putBoolean("spoken",o.getBoolean("on")).apply();if(!spoken)hush();config()}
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
      val change={retire();prefs.edit().putString("profile",p).putBoolean("small",o.optBoolean("small")).putBoolean("eco",o.optBoolean("eco",true)).putBoolean("keep",o.getBoolean("keep")).putBoolean("fast",o.optBoolean("fast")).putBoolean("skills",o.getBoolean("skills")).putBoolean("guide",o.getBoolean("guide")).apply();emit("saved")}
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
     "cleanOld"->confirm("Xóa bản Debian cũ?","Đây là môi trường trước lần phục hồi gần đây, gồm cả tệp và hội thoại khi đó. Xóa rồi không lấy lại được. Môi trường đang dùng không bị ảnh hưởng."){cleanOldRoots()}
     "backup"->startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"PocketPi-"+System.currentTimeMillis()+".pp4"),4)
     "restore"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),5)
     "ready"->{ready=true;config();history(true);quick()}
     "keyboard"->keyboard()
     // Tên màn hình chọn trợ lý khác nhau giữa các hãng, không có thì mở Cài đặt chung.
     "assist"->runCatching{startActivity(Intent("android.settings.VOICE_INPUT_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}.onFailure{startActivity(Intent("android.settings.SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
     "theme"->{val dark=o.optBoolean("dark");val c=if(dark)0xff171819.toInt() else -1;window.statusBarColor=c;window.navigationBarColor=c;window.decorView.systemUiVisibility=if(dark)0 else 8208}
     "save"->settings(o)
     "list"->sessions()
     "new"->newSession()
     "select"->select(o.getString("id"))
     "send"->send(o.getString("msg").trim())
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
  }}}
 }
 fun deliver(r:Int,c:Int,data:Intent?)=onActivityResult(r,c,data)
 override fun onActivityResult(r:Int,c:Int,data:Intent?){
  super.onActivityResult(r,c,data);if(data!=null&&c==RESULT_OK&&!core.busy)core.picked(r,data)
 }
 private fun Core.picked(r:Int,data:Intent){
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
  web=WebView(this)
  web.settings.apply{javaScriptEnabled=true;domStorageEnabled=true;allowFileAccess=false;allowContentAccess=false;blockNetworkLoads=true}
  web.webViewClient=object:WebViewClient(){
   override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=true
  }
  web.addJavascriptInterface(Bridge(),"Native")
  core.ui=this
  setContentView(web);web.loadUrl("file:///android_asset/ui/index.html")
 }
 override fun onBackPressed(){web.evaluateJavascript("window.back ? back() : false"){if(it!="true")moveTaskToBack(true)}}
 override fun onStart(){super.onStart();appInFront=true}
 override fun onResume(){super.onResume();core.untell(DONE);showAsk();Quick.take(false)?.let{asked=it};quick()}
 override fun onStop(){appInFront=false;asked=null;dropVoice();core.retire();super.onStop()}
 override fun onTrimMemory(level:Int){
  super.onTrimMemory(level)
  if(level>=10)core.retire()
 }
 // Main mới có thể lên trước khi Main cũ bị hủy.
 override fun onDestroy(){ready=false;voice.cancel();asking?.second?.dismiss()
  // Việc gửi từ bảng nói thì chạy tiếp, việc gửi trong app thì dừng theo app.
  if(core.ui===this){core.retire();if(core.turn?.quiet!=true)core.stopRun();core.ui=null};web.destroy();super.onDestroy()}
}
