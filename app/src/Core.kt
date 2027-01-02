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
// Phần chạy Pi, sống theo tiến trình chứ không theo màn hình nào. Main chỉ là giao diện gắn vào qua `ui`.
class Core(app:Context):ContextWrapper(app){
 @Volatile var ui:Main?=null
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
 fun emit(type:String,value:Any="")=show(obj("type" to type,"v" to value).toString())
 fun show(json:String){
  val js="window.receive("+json.replace("\u2028","\\u2028").replace("\u2029","\\u2029")+")"
  runOnUiThread{ui?.run(js)}
 }
 fun say(s:String)=emit("notice",s)
 fun state(s:String)=emit("status",s)
 fun config()=emit("config",obj("speech" to speech,"reply" to reply,"url" to url,"model" to model,"has" to key.isNotBlank(),"saved" to prefs.contains("secret"),"sid" to sid,"installed" to root.isDirectory,"partial" to partial(),"perm" to if(full)"full" else if("all" in grants)"turn" else "ask"))
 fun good(id:String)=id=="pocket"||Regex("p[0-9]{13}").matches(id)
 fun newSession(){select("p"+System.currentTimeMillis())}
 fun select(id:String){
  retire();require(good(id));sid=id;prefs.edit().putString("sid",sid).apply();config();history()
 }
 fun confirm(title:String,msg:String,fn:()->Unit){ui?.confirm(title,msg,fn)}
}
