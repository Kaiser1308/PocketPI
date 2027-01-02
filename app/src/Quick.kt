package vn.pocketpi.lab
import android.app.*
import android.appwidget.*
import android.content.*
import android.os.Bundle
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import android.widget.RemoteViews

// Gọi nhanh từ màn hình chính: widget và lối tắt khi nhấn giữ icon.
// Main phải exported nên app khác gửi intent nào vào cũng được, vì vậy Main không đọc lệnh từ intent.
// Lệnh chỉ đi qua Quick (không exported), nằm trong RAM và dùng đúng một lần.
// Android tự gắn CLEAR_TASK cho lối tắt tĩnh: trỏ thẳng vào Main là Main bị hủy và tác vụ đang chạy dừng.
// Quick có taskAffinity rỗng nên chỉ task của chính nó bị xóa.
class Quick:Activity(){
 override fun onCreate(b:Bundle?){
  super.onCreate(b)
  val a=intent.action?.removePrefix("vn.pocketpi.lab.")
  if(b==null&&(a in toMain||a in toTalk))asked=a!! to SystemClock.elapsedRealtime()
  startActivity(if(a in toTalk)Intent(this,Talk::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else mainIntent())
  finish()
 }
 companion object{
  const val CHAT="CHAT";const val FILES="FILES"
  // TALK chỉ mở bảng nói; MIC và NEW nghe luôn, cho phiên đang dùng và cho việc mới.
  const val TALK="TALK";const val MIC="MIC";const val NEW="NEW"
  private val toMain=listOf(CHAT,FILES);private val toTalk=listOf(TALK,MIC,NEW)
  private var asked:Pair<String,Long>?=null
  // Màn hình đích không mở được ngay thì bỏ, tránh bật mic khi anh mở app vào lúc khác.
  fun take(talk:Boolean):String?{
   val v=asked?:return null
   if(v.first !in if(talk)toTalk else toMain)return null
   asked=null;return v.first.takeIf{SystemClock.elapsedRealtime()-v.second<10000}
  }
 }
}
class Widget:AppWidgetProvider(){
 override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){
  fun id(type:String,name:String)=c.resources.getIdentifier(name,type,c.packageName)
  fun open(a:String)=PendingIntent.getActivity(c,0,Intent("vn.pocketpi.lab.$a").setClass(c,Quick::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  val v=RemoteViews(c.packageName,id("layout","widget"))
  v.setOnClickPendingIntent(id("id","widget_text"),open(Quick.CHAT))
  v.setOnClickPendingIntent(id("id","widget_mic"),open(Quick.TALK))
  m.updateAppWidget(ids,v)
 }
}
// Gọi khi màn hình hiện lên và khi giao diện nạp xong; cái nào tới sau thì chạy.
fun Main.quick(){
 if(!ready||!appInFront)return
 val a=asked?:return;asked=null
 with(core){when{
  busy->emit("toast","Pi đang làm việc. Chờ xong hoặc dừng rồi thử lại nhé.")
  voice.active->emit("toast","Mic đang dùng, anh dừng mic trước")
  a==Quick.FILES->emit("quick","files")
  key.isBlank()->emit("quick","settings")
  else->emit("quick","chat")
 }}
}
// WebView không tự mở bàn phím khi focus bằng code, và chỉ mở được khi cửa sổ đã nhận focus.
fun Main.keyboard(tries:Int=20){
 if(!appInFront||isDestroyed)return
 web.requestFocus()
 val shown=web.hasWindowFocus()&&getSystemService(InputMethodManager::class.java).showSoftInput(web,0)
 if(!shown&&tries>0)web.postDelayed({keyboard(tries-1)},100)
}
