package vn.pocketpi.lab
import android.content.*
import android.os.*
import android.speech.*

// Bộ nghe của Google, chỉ dùng khi anh bật: nghe tiếng Việt chuẩn hơn TinyASR và ra chữ ngay lúc đang nói,
// đổi lại âm thanh đi qua dịch vụ của Google. Mọi hàm chạy ở luồng giao diện.
val Core.googleEars get()=prefs.getString("ears","")=="google"
fun Core.useGoogle(on:Boolean)=prefs.edit().apply{if(on)putString("ears","google") else remove("ears")}.apply()
// Chọn đích danh Google: máy có thể đặt bộ nghe khác làm mặc định, hoặc bỏ trống khi PocketPi là trợ lý.
fun Context.googleEar():ComponentName?=packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE),0).map{it.serviceInfo}
 .filter{it.packageName.startsWith("com.google.android.")}.sortedBy{it.packageName!="com.google.android.googlequicksearchbox"}.firstOrNull()?.let{ComponentName(it.packageName,it.name)}

class Ears(context:Context,service:ComponentName,private val lang:String,private val tell:(String,Int,String)->Unit):RecognitionListener{
 private val recognizer=SpeechRecognizer.createSpeechRecognizer(context,service)
 private val clock=Handler(Looper.getMainLooper())
 private var said="";private var now="";private var seconds=0;private var fails=0
 private var heard=false;private var stopping=false;private var closed=false
 private val tick=object:Runnable{override fun run(){if(++seconds>=45)stop() else{tell("tick",seconds,"");clock.postDelayed(this,1000)}}}
 init{recognizer.setRecognitionListener(this);listen()}
 private fun listen(){
  now=""
  recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE,if(lang=="en")"en-US" else "vi-VN").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
   .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,4000))
 }
 private fun all()=(said+" "+now).trim()
 private fun best(b:Bundle?)=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?:""
 // Google tự kết thúc khi anh ngừng vài giây. Chưa bảo dừng thì nghe tiếp và nối vào.
 private fun next(){said=all();now="";if(stopping)finish() else listen()}
 private fun finish(){if(closed)return;val t=all();close();tell("text",0,t)}
 fun stop(){if(closed||stopping)return;stopping=true;recognizer.stopListening();clock.postDelayed({finish()},5000)}
 fun close(){if(closed)return;closed=true;clock.removeCallbacksAndMessages(null);runCatching{recognizer.cancel()};runCatching{recognizer.destroy()}}
 override fun onReadyForSpeech(b:Bundle?){if(!closed&&!heard){heard=true;tell("listen",0,"");clock.postDelayed(tick,1000)}}
 override fun onRmsChanged(db:Float){if(!closed)tell("level",((db+2)*8.3f).toInt().coerceIn(0,100),"")}
 override fun onPartialResults(b:Bundle?){if(closed)return;val t=best(b);if(t.isNotEmpty()){now=t;fails=0;tell("partial",0,all())}}
 override fun onResults(b:Bundle?){if(closed)return;best(b).let{if(it.isNotEmpty())now=it};next()}
 override fun onError(code:Int){
  if(closed)return
  val quiet=code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT
  when{
   stopping->finish()
   quiet&&++fails<8->next()
   else->{close();tell(when(code){SpeechRecognizer.ERROR_NETWORK,SpeechRecognizer.ERROR_NETWORK_TIMEOUT,SpeechRecognizer.ERROR_SERVER->"net";SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS->"noears";else->if(quiet)"short" else "error"},0,"")}
  }
 }
 override fun onBeginningOfSpeech(){}
 override fun onBufferReceived(b:ByteArray?){}
 override fun onEndOfSpeech(){}
 override fun onEvent(t:Int,b:Bundle?){}
}
