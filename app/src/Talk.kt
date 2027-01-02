package vn.pocketpi.lab
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.webkit.*
import org.json.*

// Bảng nói nổi trên màn hình đang mở: giữ quả cầu, vuốt vào nút, nói, thả tay, chữ hiện ra rồi gửi cho Pi mà không mở app.
// Exported vì Android gọi nó bằng ASSIST khi giữ nút nguồn. App khác cũng mở được, nên bảng không đọc gì từ intent:
// tự nghe ngay chỉ khi lệnh đi qua Quick, còn lại phải có tay anh bấm.
class Talk:Activity(){
 lateinit var web:WebView
 private var shown=false
 private var ready=false
 private var asking=false
 private var auto:String?=null
 private var blurListener:java.util.function.Consumer<Boolean>?=null
 val voice by lazy{Voice(core,{if(it.optString("event")=="listen")runOnUiThread{web.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)};emit("voice",it)},{shown},true){askMic()}}
 private fun mic()=checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
 // Xin quyền lúc mở bảng, không phải lúc nhấn: hộp hỏi quyền cắt ngang ngón tay đang giữ.
 private fun askMic(){asking=true;requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),67)}
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults);asking=false;voice.cancel()
  if(grantResults.isNotEmpty())state() // rỗng là chưa trả lời, onResume sẽ xem lại
 }
 private fun emit(type:String,v:Any){
  val js="window.receive("+obj("type" to type,"v" to v).toString().replace("\u2028","\\u2028").replace("\u2029","\\u2029")+")"
  runOnUiThread{if(ready&&!isDestroyed)web.evaluateJavascript(js,null)}
 }
 // Gọi rõ c.…: Core cũng có emit và send, nhưng đó là của Main.
 fun state(){
  val c=core
  val used=c.prefs.contains(c.sid)||c.session.exists()
  emit("state",obj("busy" to c.busy,"has" to c.key.isNotBlank(),"installed" to c.root.isDirectory,"mic" to mic(),"notify" to getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
   "title" to if(used)c.prefs.getString(c.sid,"")!! else "","auto" to (auto?:""),"ears" to if(c.googleEars)"google" else if(googleEar()!=null)"can" else null))
  if(ready&&mic())auto=null
 }
 inner class Bridge{
  @JavascriptInterface fun voiceData(id:Int,index:Int):String=voice.chunk(id,index)
  @JavascriptInterface fun post(json:String){runOnUiThread{runCatching{
   val o=JSONObject(json)
   when(o.getString("a")){
    "ready"->{ready=true;if(mic())state() else{emit("state",obj("wait" to true));askMic()}}
    "listen"->voice.begin()
    "ears"->{core.useGoogle(o.getBoolean("google"));state()}
    "stopVoice"->voice.stop()
    "cancelVoice"->voice.cancel()
    "send"->send(o.getString("msg").trim(),o.getBoolean("fresh"))
    "open"->{startActivity(mainIntent());finish()}
    "close"->finish()
   }
  }}}
 }
 private fun send(msg:String,fresh:Boolean){
  val c=core
  if(!shown||voice.active)return
  if(c.busy||c.key.isBlank()||msg.isEmpty()){state();return}
  if(fresh&&(c.prefs.contains(c.sid)||c.session.exists()))c.newSession()
  c.talk=null // đã gửi xong, đừng báo bận lên bảng đang đóng
  c.send(msg,true);c.cue(Cue.SENT)
  if(c.ui?.ready==true)c.history()
  finish()
 }
 private fun applyBlur(on:Boolean){
  if(android.os.Build.VERSION.SDK_INT<31)return
  if(on)window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
  else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
  window.attributes=window.attributes.apply{blurBehindRadius=if(on)70 else 0}
 }
 private fun wanted()=Quick.take(true)?.takeIf{it!=Quick.TALK}
 override fun onCreate(b:Bundle?){
  super.onCreate(b)
  // Tắt hiệu ứng mở/đóng mặc định của cửa sổ trống; talk.css tự hiện nền và quả cầu đồng bộ.
  if(android.os.Build.VERSION.SDK_INT>=34){
   overrideActivityTransition(OVERRIDE_TRANSITION_OPEN,0,0)
   overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE,0,0)
  }else @Suppress("DEPRECATION") overridePendingTransition(0,0)
  window.statusBarColor=0;window.navigationBarColor=0
  if(b==null)auto=wanted()
  core.talk=this;core.ui?.dropVoice()
  web=WebView(this)
  web.setBackgroundColor(0)
  web.overScrollMode=android.view.View.OVER_SCROLL_NEVER
  web.isVerticalScrollBarEnabled=false;web.isHorizontalScrollBarEnabled=false
  web.settings.apply{javaScriptEnabled=true;domStorageEnabled=true;allowFileAccess=false;allowContentAccess=false;blockNetworkLoads=true}
  web.webViewClient=object:WebViewClient(){
   override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=true
  }
  web.addJavascriptInterface(Bridge(),"Native")
  // Làm mờ app phía sau khi hệ thống cho phép blur; tắt tự động nếu máy tắt cross-window blur (tiết kiệm pin).
  if(android.os.Build.VERSION.SDK_INT>=31){
   applyBlur(windowManager.isCrossWindowBlurEnabled)
   val l=java.util.function.Consumer<Boolean>{on->runOnUiThread{if(!isDestroyed)applyBlur(on)}}
   blurListener=l;windowManager.addCrossWindowBlurEnabledListener(l)
  }
  setContentView(web);web.loadUrl("file:///android_asset/ui/talk.html")
 }
 override fun finish(){
  super.finish()
  if(android.os.Build.VERSION.SDK_INT<34)@Suppress("DEPRECATION") overridePendingTransition(0,0)
 }
 override fun onNewIntent(i:Intent?){super.onNewIntent(i);auto=wanted();if(!voice.active)state()}
 override fun onStart(){super.onStart();shown=true}
 override fun onResume(){super.onResume();web.onResume();if(ready&&!asking&&!voice.active)state()}
 // Rời bảng lúc đang nói hoặc đang đếm ngược là bỏ, không gửi.
 override fun onStop(){shown=false;voice.cancel();web.onPause();if(!asking)finish();super.onStop()}
 override fun onDestroy(){
  ready=false;voice.cancel()
  if(android.os.Build.VERSION.SDK_INT>=31)blurListener?.let{runCatching{windowManager.removeCrossWindowBlurEnabledListener(it)}}
  blurListener=null
  if(core.talk===this)core.talk=null;web.destroy();super.onDestroy()
 }
}
