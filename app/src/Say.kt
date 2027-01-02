package vn.pocketpi.lab
import android.app.NotificationManager
import android.content.Intent
import android.media.*
import android.os.*
import android.speech.tts.*
import java.util.Locale

// Câu xác nhận ngắn cho việc giao bằng bảng nói, đọc bằng giọng có sẵn của Android. Chỉ có các câu cố định dưới đây:
// nội dung chat không bao giờ tới bộ đọc. Mọi hàm chạy ở luồng giao diện.
// Không đặt dấu phẩy trước "sir": bộ đọc sẽ ngắt rồi nhấn mạnh chữ đó.
enum class Cue(val vi:String,val en:String){
 SENT("Vâng, em làm đây.","On it sir."),
 DONE("Xong rồi anh.","All done sir."),
 FAILED("Em chưa làm xong, anh xem lại nhé.","I couldn't finish sir. Please take a look."),
 ASK("Em cần anh duyệt.","I need your approval sir.")
}
val Core.spoken get()=prefs.getBoolean("spoken",true)
private var current:Utter?=null
fun hush(){current?.close()}
// Android 17 tắt tiếng app ở nền nếu không có dịch vụ đang chạy, mà không báo lỗi. Nên Runner ở lại tới khi đọc xong.
fun Core.rest(){if(!busy&&current==null)stopService(Intent(this,Runner::class.java))}
fun Core.cue(c:Cue){
 val old=current;current=null
 val audio=getSystemService(AudioManager::class.java)
 // Im khi máy để im lặng hoặc rung, đang gọi điện, hay đang bật Không làm phiền.
 if(!spoken||audio.ringerMode!=AudioManager.RINGER_MODE_NORMAL||audio.mode!=AudioManager.MODE_NORMAL||
  getSystemService(NotificationManager::class.java).currentInterruptionFilter>NotificationManager.INTERRUPTION_FILTER_ALL){old?.close();return}
 current=Utter(this,c,(if(reply=="mic")speech else reply)=="en",audio);old?.close()
}
private class Utter(private val core:Core,private val cue:Cue,private val english:Boolean,private val audio:AudioManager){
 private val clock=Handler(Looper.getMainLooper())
 private val style=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
 // Nhạc đang phát thì nhỏ lại trong lúc đọc.
 private val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(style).build()
 // Pi xong là Runner nhả CPU, nên tự giữ vài giây để đọc được lúc tắt màn hình. Quá giờ thì thôi, không đọc muộn.
 private val awake=core.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"PocketPi:say").apply{setReferenceCounted(false);acquire(12000)}
 private var closed=false
 private val engine:TextToSpeech=TextToSpeech(core){ok->clock.post{if(ok==TextToSpeech.SUCCESS)start() else close()}}
 init{clock.postDelayed({close()},10000)}
 private fun start(){
  if(closed)return
  // Máy chưa có giọng tiếng Việt thì nói câu tiếng Anh; không có cả hai thì im.
  // Tiếng Anh ưu tiên giọng Anh-Anh, thiếu thì giọng Mỹ.
  fun has(l:Locale)=engine.setLanguage(l)>=TextToSpeech.LANG_AVAILABLE
  val en=listOf(english,!english).firstOrNull{if(it)has(Locale.UK)||has(Locale.US) else has(Locale("vi","VN"))}?:return close()
  engine.setAudioAttributes(style)
  engine.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
   override fun onStart(id:String?){}
   override fun onDone(id:String?){clock.post{close()}}
   override fun onError(id:String?){clock.post{close()}}
  })
  // Chừa chỗ cho tiếng chuông của thông báo.
  clock.postDelayed({if(!closed){audio.requestAudioFocus(focus);if(engine.speak(if(en)cue.en else cue.vi,TextToSpeech.QUEUE_FLUSH,null,"cue")!=TextToSpeech.SUCCESS)close()}},if(cue==Cue.SENT)0 else 900)
 }
 fun close(){
  if(closed)return
  closed=true;clock.removeCallbacksAndMessages(null);runCatching{engine.shutdown()};audio.abandonAudioFocusRequest(focus);if(awake.isHeld)awake.release()
  if(current===this){current=null;core.rest()}
 }
}
