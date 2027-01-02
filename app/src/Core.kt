package vn.pocketpi.lab
import android.app.Application
import android.content.*
import android.os.Handler
import android.os.Looper
import java.io.*
import org.json.*

class App:Application(){val core by lazy{Core(this)}}
val Context.core get()=(applicationContext as App).core
fun obj(vararg a:Pair<String,Any?>)=JSONObject().apply{a.forEach{put(it.first,it.second)}}
// Mở app giữa lúc Pi làm việc thì vẽ lại từ đây: tệp phiên tới `from` là chuyện cũ, còn lại là lượt này.
class Turn(val msg:String,val from:Long,val quiet:Boolean){
 val rows=mutableListOf<Pair<String,Any>>()
 fun keep(type:String,value:Any){
  val last=rows.lastOrNull()
  when(type){
   "delta"->if(last?.first=="delta")(last.second as StringBuilder).append(value) else rows.add(type to StringBuilder(value.toString()))
   "answer"->{if(last?.first=="delta")rows.removeAt(rows.size-1);rows.add(type to value)}
   "status"->{rows.removeAll{it.first=="status"};rows.add(type to value)}
   "notice","tool","result","run"->rows.add(type to value)
  }
 }
 fun answer()=rows.filter{it.first=="answer"}.map{(it.second as JSONObject).optString("text")}.lastOrNull{it.isNotBlank()}?:""
 fun notices()=rows.filter{it.first=="notice"}.joinToString("\n"){it.second.toString().trim()}
}
// Câu Pi đang chờ anh duyệt. 0: từ chối, 1: đồng ý một lần, 2: đồng ý hết lượt.
class Ask(val title:String,val text:String,val turn:Boolean){val answer=java.util.concurrent.ArrayBlockingQueue<Int>(1)}
// Phần chạy Pi, sống theo tiến trình chứ không theo màn hình nào. Main chỉ là giao diện gắn vào qua `ui`.
class Core(app:Context):ContextWrapper(app){
 @Volatile var ui:Main?=null
 var talk:Talk?=null
 // Lượt chat đang chạy, chỉ đụng tới ở luồng giao diện.
 var turn:Turn?=null
 @Volatile var ask:Ask?=null
 val prefs by lazy{getSharedPreferences("pocket2",0)}
 val root by lazy{File(filesDir,"debian")}
 val work by lazy{File(root,"work")}
 val home by lazy{File(root,"root")}
 val endpoint="https://api.deepseek.com"
 init{prefs.getString("rollback",null)?.let{if(!root.exists())File(filesDir,it).renameTo(root)}}
 var sid=prefs.getString("sid","pocket")!!
 val session get()=File(home,"$sid.jsonl")
 var key=runCatching{prefs.getString("secret",null)?.let{secure(it,false)}?:""}.getOrDefault("")
 @Volatile var busy=false
 @Volatile var cancel=false
 @Volatile var proc:Process?=null
 var export:File?=null
 @Volatile var seq=0
 var optionsSeq=0
 var notesApi="https://api.github.com"
 @Volatile var notesTicket=0
 @Volatile var notesLink:java.net.HttpURLConnection?=null
 val notesLock=Any()
 val goals by lazy{GoalStore(this){secrets()}}
 val goalRuns by lazy{GoalController(this)}
 // Quyền chỉ có hiệu lực trong một lượt: "all", "local" hoặc "ssh<số>".
 val grants:MutableSet<String> =java.util.concurrent.ConcurrentHashMap.newKeySet()
 val links=mutableMapOf<Int,Pair<SshLink,String>>()
 @Volatile var idle:Warm?=null
 @Volatile var retiring:Process?=null
 val idleTimer=Handler(Looper.getMainLooper())
 // Tách khỏi idleTimer, vì hẹn giờ kia bị xóa sạch mỗi lần retire().
 private val main=Handler(Looper.getMainLooper())
 // Anh đang nhìn thấy app và giao diện đã sẵn sàng.
 val front get()=ui?.let{it.ready&&it.appInFront&&!it.isFinishing&&!it.isDestroyed}==true
 fun runOnUiThread(f:()->Unit){if(Looper.myLooper()==Looper.getMainLooper())f() else main.post(f)}
 // Đóng gói JSON ở luồng gọi, luồng giao diện chỉ còn việc gửi.
 fun emit(type:String,value:Any="")=show(obj("type" to type,"v" to value).toString(),type,value)
 fun show(json:String,type:String="",value:Any=""){
  val js="window.receive("+json.replace("\u2028","\\u2028").replace("\u2029","\\u2029")+")"
  runOnUiThread{turn?.keep(type,value);ui?.run(js);if(type=="busy")talk?.state()}
 }
 // Vẽ lại sự kiện cũ, không ghi vào lượt thêm lần nữa.
 fun push(type:String,value:Any)=show(obj("type" to type,"v" to value.let{if(it is StringBuilder)it.toString() else it}).toString())
 // quiet: gửi từ bảng nói, không mở app.
 fun send(msg:String,quiet:Boolean=false){
  require(msg.isNotEmpty()&&key.isNotBlank());free()
  begin(msg,quiet)
  launch(msg)
 }
 fun free()=check(!busy){"Chờ hoặc dừng tác vụ trước"}
 // Mở lượt mới trên giao diện. Gọi trước khi Pi ghi vào tệp phiên.
 fun begin(msg:String,quiet:Boolean=false){
  if(!prefs.contains(sid)&&!session.exists())prefs.edit().putString(sid,msg.take(55)).apply()
  val t=Turn(msg,session.length(),quiet)
  runOnUiThread{seq++;turn=t;untell(DONE)}
 }
 fun say(s:String)=emit("notice",s)
 fun state(s:String)=emit("status",s)
 fun config()=emit("config",obj("speech" to speech,"reply" to reply,"url" to url,"model" to model,"has" to key.isNotBlank(),"saved" to prefs.contains("secret"),"sid" to sid,"installed" to root.isDirectory,"partial" to partial(),"ears" to if(googleEars)"google" else null,"mute" to if(spoken)null else true,"perm" to if(full)"full" else if("all" in grants)"turn" else "ask"))
 fun good(id:String)=id=="pocket"||Regex("p[0-9]{13}").matches(id)
 fun newSession(){select("p"+System.currentTimeMillis())}
 fun select(id:String){
  retire();require(good(id));sid=id;prefs.edit().putString("sid",sid).apply();config();history()
 }
 fun confirm(title:String,msg:String,fn:()->Unit){ui?.confirm(title,msg,fn)}
}
