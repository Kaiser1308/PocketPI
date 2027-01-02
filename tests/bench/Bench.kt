package vn.pocketpi.lab
import java.io.*
import org.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

// Đo các đoạn Kotlin nặng, JSON và lớp Android lấy từ Robolectric. Chạy bằng tests/bench/app.sh.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class Bench{
 val app:Main=Robolectric.buildActivity(Main::class.java).create().get()
 fun report(name:String,n:Int=25,fn:()->Unit){
  repeat(n){fn()}
  val t=(1..n).map{val a=System.nanoTime();fn();(System.nanoTime()-a)/1e6}.sorted()
  println("BENCH %-34s trung vị %8.2f ms  (%.2f–%.2f)".format(name,t[n/2],t[n/10],t[n*9/10]))
 }
 @Test fun all(){
  File(app.root,"root").mkdirs()
  repeat(2500){File(app.work,"du-an/m${it/250}/k${it%5}").apply{mkdirs()}.resolve("tep$it.txt").writeText("x")}
  report("scan 2.500 tệp"){check(app.scan().size==2500)}
  // Phiên 3 MB: tin nhắn, lệnh và kết quả xen kẽ.
  val f=app.session;f.bufferedWriter().use{w->repeat(400){i->
   w.write(obj("type" to "message","message" to obj("role" to "user","content" to "việc $i")).toString()+"\n")
   w.write(obj("type" to "message","message" to obj("role" to "assistant","timestamp" to i,"content" to JSONArray(listOf(obj("type" to "text","text" to "trả lời ế ".repeat(150)),obj("type" to "toolCall","id" to "c$i","name" to "bash","arguments" to obj("command" to "ls")))))).toString()+"\n")
   w.write(obj("type" to "message","message" to obj("role" to "toolResult","toolCallId" to "c$i","content" to JSONArray(listOf(obj("type" to "text","text" to "dòng kết quả\n".repeat(350)))))).toString()+"\n")
  }}
  // Robolectric chạy runOnUiThread ngay khi đang ở luồng chính, nên đo riêng tổng việc và phần luồng giao diện.
  var bytes=0
  app.ready=true;app.web=object:android.webkit.WebView(app){override fun evaluateJavascript(s:String,c:android.webkit.ValueCallback<String>?){bytes=s.length}}
  val main=org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
  var ui=0.0
  val total=mutableListOf<Double>();val screen=mutableListOf<Double>()
  repeat(40){
   main.idle();val a=System.nanoTime();val before=Thread.getAllStackTraces().keys.toSet();app.history()
   (Thread.getAllStackTraces().keys-before).filter{it.name.startsWith("Thread-")}.forEach{it.join()}
   val b=System.nanoTime();main.idle();ui=(System.nanoTime()-b)/1e6
   if(it>=15){total.add((System.nanoTime()-a)/1e6);screen.add(ui)}
  }
  println("BENCH %-34s trung vị %8.2f ms, riêng luồng giao diện %.2f ms, %d KB".format("mở lịch sử 3 MB",total.sorted()[12],screen.sorted()[12],bytes/1024))
  repeat(300){File(app.home,"p%013d.jsonl".format(it)).writeText("")}
  report("danh sách 300 phiên"){app.sessions()}
  val big=obj("type" to "agent_end","messages" to JSONArray((1..60).map{obj("role" to "toolResult","content" to JSONArray(listOf(obj("type" to "text","text" to "dòng kết quả\n".repeat(700)))))})).toString()
  report("phân tích agent_end ${big.length/1024} KB"){JSONObject(big)}
  // Process.waitFor(timeout) của Android, chép từ libcore, so với chờ thật.
  fun Process.poll(ms:Long){val end=System.nanoTime()+ms*1000000;while(true){try{exitValue();return}catch(_:IllegalThreadStateException){};val rem=(end-System.nanoTime())/1000000;if(rem<=0)return;Thread.sleep(minOf(rem+1,100))}}
  fun late(wait:(Process)->Unit)=(0 until 24).map{val s=30+it*9;val a=System.nanoTime();val p=ProcessBuilder("sleep","%.3f".format(java.util.Locale.ROOT,s/1000.0)).start();wait(p);(System.nanoTime()-a)/1e6-s}.sorted()[12]
  println("BENCH %-34s trung vị %8.2f ms".format("chờ thừa, kiểu Android",late{it.poll(5000)}))
  runCatching{Class.forName("vn.pocketpi.lab.PiProcessKt").getMethod("exits",Process::class.java,Long::class.java)}.getOrNull()?.let{m->println("BENCH %-34s trung vị %8.2f ms".format("chờ thừa, exits()",late{m.invoke(null,it,5000L)}))}
 }
}
