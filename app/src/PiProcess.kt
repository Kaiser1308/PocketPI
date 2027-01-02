package vn.pocketpi.lab
import android.app.*
import android.content.*
import android.net.*
import android.system.Os
import java.io.*
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.json.*

// Vòng đời tiến trình Pi: chuẩn bị, chạy một lượt, xác nhận, giữ lại, dừng.
data class Warm(val p:Process,val w:BufferedWriter,val r:BufferedReader,val id:String)
// Process.waitFor(timeout) của Android thăm dò mỗi 100 ms. Hàm này chờ đúng lúc tiến trình thoát.
fun Process.exits(ms:Long):Boolean{
 if(!isAlive)return true
 val gone=java.util.concurrent.CountDownLatch(1)
 val t=thread(isDaemon=true){try{waitFor();gone.countDown()}catch(_:InterruptedException){}}
 try{return gone.await(ms,TimeUnit.MILLISECONDS)||!isAlive}finally{t.interrupt()}
}
// Sự kiện lớn mà app không dùng: khỏi phân tích JSON.
private val unused=listOf("tool_execution_update","turn_end","agent_end").map{"{\"type\":\"$it\""}
fun Core.partial()=!root.exists() && File(filesDir,"stage").isDirectory
fun Core.install(){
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
fun Core.inspectRuntime(){
 val bad=Debian.missing(root)
 check(bad.isEmpty()){"Thiếu hoặc không chạy được: "+bad.joinToString()+". Hãy xuất tệp quan trọng và khôi phục bản sao tốt. Không xóa dữ liệu ứng dụng."}
}
// Dọn sau một lượt: tiến trình, kết nối SSH, quyền của lượt. Trả về false nếu tiến trình vẫn chưa chịu dừng.
fun Core.tidy(chat:Boolean):Boolean{
 val p=proc
 runCatching{p?.let{kill(it)}};proc=null
 closeLinks();if(chat)grants.clear()
 return p?.isAlive!=true
}
fun Core.complain(e:Throwable){if(!cancel)say("Lỗi · "+e.toString().let{if(key.isBlank())it else it.replace(key,"***")})}
fun Core.keepAwake(){runCatching{startService(Intent(this,Runner::class.java))}.onFailure{emit("toast","Giữ app mở trong lúc chạy")}}
// Mỗi lúc chỉ một job giữ Core. cancel chỉ được xóa ở đây, nên job nhiều lượt không đánh rơi lệnh dừng giữa hai lượt.
fun Core.job(chat:Boolean=false,fn:()->Unit){
 synchronized(this){free();busy=true}
 if(!chat)retire()
 cancel=false;emit("busy",true)
 keepAwake()
 thread{
  var bad=false
  try{awaitRetired();check(!cancel);fn()}catch(e:Throwable){bad=true;complain(e)}
  finally{
   tidy(chat)
   runOnUiThread{busy=false;if(cancel)say(if(partial())"Đã tạm dừng. Mở Cài đặt → Tiếp tục cài Debian." else "Đã dừng");val t=turn;if(chat)turn=null;emit("busy",false);config()
    if(t!=null&&t.quiet&&!cancel&&!front){cue(if(bad)Cue.FAILED else Cue.DONE);tell(DONE,if(bad)"Pi chưa làm xong" else "Pi làm xong",(if(bad)t.notices().replace(Regex("Lỗi · [A-Za-z.]+: "),"Lỗi · ") else t.answer().replace(Regex("[*`#]+"),"")).ifBlank{t.msg}.take(1500))}
    rest()}
  }
 }
}
fun Core.stopRun(){cancel=true;stopNotes();grants.clear();state("Đang dừng…");retire();proc?.let{thread{kill(it)}}}
// Phải dùng SIGABRT (6) để PRoot dọn hết tiến trình con. PRoot bỏ qua SIGTERM, SIGQUIT bị máy ảo Java chặn
// và tiến trình con thừa hưởng, còn SIGKILL thì bỏ lại Node chạy ngầm.
fun Core.kill(p:Process){
 if(!p.isAlive)return
 try{val pid=Regex("pid=(\\d+)").find(p.toString())?.groupValues?.get(1)?.toInt();if(pid!=null&&p.isAlive)Os.kill(pid,6)}catch(_:Exception){}
 if(!p.exits(1500)){
  p.destroyForcibly();p.exits(1500)
 }
}
// Khóa trên Core, cùng khóa với launch().
fun Core.retire(){synchronized(this){
 val old=idle?:return;idle=null;idleTimer.removeCallbacksAndMessages(null)
 retiring=old.p
 thread{
  try{runCatching{old.w.close()};if(!old.p.exits(3000))kill(old.p)}
  finally{if(!old.p.isAlive)synchronized(this){if(retiring===old.p)retiring=null}}
 }
}}
// Tiến trình cũ phải thoát hẳn rồi mới chạy việc mới, tránh hai Pi cùng ghi một phiên.
fun Core.awaitRetired(){
 val old=retiring?:return
 if(!old.exits(6000))kill(old)
 check(!old.isAlive){"Tiến trình trước chưa dừng; thử lại sau."}
 synchronized(this){if(retiring===old)retiring=null}
}
// scope: "local" cho lệnh trên điện thoại, "ssh<số>" cho từng server.
fun Core.approve(title:String,text:String,scope:String):Boolean{
 if(full||"all" in grants||scope in grants)return !cancel
 val r=question(title,text,true)
 if(r==2)grants.add(scope)
 return r!=0
}
// Trả về như Ask. App không ở trước mặt thì gọi anh bằng thông báo và chờ lâu hơn.
fun Core.question(title:String,text:String,turn:Boolean):Int{
 val a=Ask(title,text,turn)
 val owner=proc
 val seen=front
 runOnUiThread{if(!cancel){ask=a;ui?.showAsk();if(!front){if(this.turn?.quiet==true)cue(Cue.ASK);tell(ASK,"Pi cần anh duyệt",title+"\n"+text.take(300))}}}
 state("Chờ anh xác nhận…")
 try{
  val until=android.os.SystemClock.elapsedRealtime()+if(seen)120000 else 300000
  while(!cancel&&(owner==null||owner.isAlive)&&android.os.SystemClock.elapsedRealtime()<until){
   val r=a.answer.poll(300,TimeUnit.MILLISECONDS);if(r!=null)return r
  }
  return 0
 }finally{runOnUiThread{if(ask===a)ask=null;ui?.closeAsk();untell(ASK)};state("Pi đang làm việc…")}
}
// Chép script khởi động từ APK vào Debian nếu khác bản đang có.
fun Core.copyBootFiles(){
 for(name in listOf("start","guard2.cjs","approve.mjs","ssh.mjs","pocket-install")){
  val f=File(root,"opt/pocket/"+if(name=="start")"start2" else name)
  require(f.canonicalFile==f.absoluteFile)
  val bytes=assets.open("ui/$name").use{it.readBytes()}
  if(f.length()!=bytes.size.toLong()||!f.readBytes().contentEquals(bytes)){
   val t=File.createTempFile("boot",".tmp",f.parentFile);t.writeBytes(bytes);check(t.renameTo(f))
  }
 }
}
fun Core.writeModels(provider:String,selected:String){
 val agent=File(home,".pocket-v2");agent.mkdirs()
 val settings=File(agent,"models.json")
 require(settings.canonicalFile==settings.absoluteFile)
 if(provider=="pocketcustom"){
  val p=obj("baseUrl" to url,"api" to "openai-completions","apiKey" to "\$POCKET_KEY","models" to JSONArray().put(obj("id" to selected)))
  val config=obj("providers" to obj("pocketcustom" to p)).toString()
  if(!settings.exists()||settings.length()>65536||settings.readText()!=config)settings.writeText(config)
 }else if(settings.exists())settings.delete()
}
// PRoot không thấy DNS của Android nên phải ghi lại trước mỗi lần chạy.
fun Core.writeDns(network:JSONObject){
 val rows=network.optJSONArray("dns")?:JSONArray()
 val dns=(0 until minOf(rows.length(),3)).map{rows.getString(it).substringBefore('%')}.filter{it.isNotBlank()}
 if(dns.isNotEmpty()){
  val f=File(root,"etc/resolv.conf")
  val content=dns.joinToString(""){"nameserver $it\n"}
  if(f.canonicalFile==f.absoluteFile&&(!f.exists()||f.length()>4096||f.readText()!=content))f.writeText(content)
 }
}
// action: chat, test hoặc update.
fun Core.prootCommand(action:String,provider:String,selected:String):ProcessBuilder{
 val lib=applicationInfo.nativeLibraryDir
 val tmp=File(cacheDir,"proot");tmp.mkdirs()
 val args=mutableListOf("$lib/libproot.so","--kill-on-exit","--link2symlink","--sysvipc","-L","-0","--rootfs=$root","--cwd=/work")
 for(v in listOf("/dev","/proc","/sys","/dev/urandom:/dev/random","/proc/self/fd:/dev/fd","$root/var/lib/pocket/shm:/dev/shm","$root/var/lib/pocket/empty:/sys/fs/selinux","/system","/apex")){args.add("-b");args.add(v)}
 args.addAll(listOf("/usr/bin/env","-i","HOME=/root","SHELL=/bin/bash","UV_USE_IO_URING=0","USER=root","LANG=C.UTF-8","TERM=dumb","TMPDIR=/tmp","PI_SKIP_VERSION_CHECK=1","PI_CODING_AGENT_DIR=/root/.pocket-v2","PATH=/opt/node/bin:/opt/python/bin:/usr/local/bin:/usr/bin:/bin","NODE_OPTIONS=--dns-result-order=ipv4first","SMALL="+if(prefs.getBoolean("small",false))"1" else "0","ECONOMY="+if(prefs.getBoolean("eco",true))"1" else "0","REPLY="+(if(reply=="mic")speech else reply),"PROFILE=$profile","UPDATED="+if(engine.isNotEmpty())"1" else "0","SKILLS="+if(prefs.getBoolean("skills",false))"1" else "0","USEGUIDE="+if(prefs.getBoolean("guide",false))"1" else "0","NETWORK_BRIDGE="+if(shareNetwork&&action=="chat")"1" else "0","SERVERS="+(if(action=="chat")serversForPi().let{if(it.length()==0)"" else it.toString()} else ""),"PROVIDER=$provider","MODEL=$selected"))
 if(notesOn&&action=="chat")args.add("NOTES=1")
 args.addAll(listOf("/bin/bash","/opt/pocket/start2",action,sid))
 val pb=ProcessBuilder(args).directory(filesDir)
 pb.environment().apply{clear();put("LD_LIBRARY_PATH",lib);put("PROOT_LOADER","$lib/libproot-loader.so");put("PROOT_TMP_DIR",tmp.path);put("PROOT_L2S_DIR","$root/root/.l2s");if(!fast)put("PROOT_NO_SECCOMP","1");put("PATH","/system/bin")}
 return pb
}
fun Core.launch(msg:String?,update:Boolean=false)=job(msg!=null){runPi(msg,update)}
// Một lượt Pi, chạy trong job. run chỉ có ở lượt của mục tiêu: nhận kết quả lượt và gắn runId vào mọi RPC.
fun Core.runPi(msg:String?,update:Boolean=false,run:GoalRun?=null){
 install();check(!cancel)
 inspectRuntime()
 val test=msg==null
 val started=android.os.SystemClock.elapsedRealtime()
 var before:Map<String,Pair<Long,Long>>?=null
 var changed=false
 var startup=0L
 fun snapshot(){if(before==null)before=runCatching{scan()}.getOrDefault(emptyMap())}
 val files by lazy{JSONArray().also{list->
  if(changed&&before!=null)runCatching{val prior=before!!;scan().filter{prior[it.key]!=it.value}.entries.sortedByDescending{it.value.second}.take(12).forEach{
   list.put(obj("path" to it.key,"size" to it.value.first,"updated" to prior.containsKey(it.key)))
  }}
 }}
 var lastAt=0L
 var context:JSONObject?=null
 if(test&&!update)say("Kiểm tra offline · Debian ARM64")
 val selected=if(test)"deepseek-flash" else model
 val provider=if(test||url==endpoint&&selected in listOf("deepseek-flash","deepseek-v4-pro"))"deepseek" else "pocketcustom"
 val notes=if(test)null else pullNotes()
 copyBootFiles()
 writeModels(provider,selected)
 state(if(update)"Chuẩn bị cập nhật…" else "Đang khởi động Pi…")
 val network=PocketNetwork.snapshot(this)
 if(shareNetwork&&!test)writeNetworkSnapshot(network) else clearNetworkSnapshot()
 writeDns(network)
 val pb=prootCommand(if(update)"update" else if(test)"test" else "chat",provider,selected)
 check(!cancel)
 val warm=synchronized(this){
  val old=idle
  if(old!=null&&old.id==sid&&old.p.isAlive&&!test){
   // Gán proc ngay trong khóa: lấy khỏi idle mà chưa vào proc thì stopRun và tidy không thấy tiến trình này.
   idle=null;idleTimer.removeCallbacksAndMessages(null);proc=old.p;old
  }else{retire();null}
 }
 awaitRetired()
 check(!cancel)
 val p=warm?.p?:pb.start();proc=p;check(!cancel)
 val err=StringBuffer()
 val gate=java.util.concurrent.CountDownLatch(if(warm==null&&!update)1 else 0)
 if(warm==null)thread{try{p.errorStream.bufferedReader().forEachLine{if(it=="POCKET_GATE_READY")gate.countDown() else if(err.length<3000)err.append(it+"\n")}}catch(_:IOException){}}
 val probe=run?.probe;probe?.begin()
 val deadline=thread(isDaemon=true){try{if(!p.exits(if(test&&!update)120000L else if(run!=null)run.probe?.ms?:goalRuns.runLimit else 600000L)&&p===proc){say("Hết thời gian chờ.");run?.late=true;kill(p)}}catch(_:InterruptedException){}}
 if(update){
  state("Đang tải và kiểm tra Pi…")
  var ver=""
  p.inputStream.bufferedReader().forEachLine{if(it.startsWith("UPDATED="))ver=it.substringAfter("=")}
  check(p.waitFor()==0&&ver.isNotBlank()){"Cập nhật thất bại. "+err.toString().takeLast(600)}
  prefs.edit().putString("engine",ver).apply();say("Đã cập nhật Pi "+ver);return
 }
 val w=warm?.w?:p.outputStream.bufferedWriter()
 var eof=false
 fun line(s:String){try{w.write(s+"\n");w.flush()}catch(e:IOException){eof=true;throw e}}
 fun command(o:JSONObject)=line(o.toString())
 var done=false;var failed=false
 // Tiến trình ấm có thể còn sự kiện của lượt trước trong ống. accepted: Pi đã nhận prompt của lượt này.
 // active: đã thấy Pi làm việc. early: lần hỏi thống kê gần nhất là do một agent_settled tới trước khi Pi làm gì.
 var accepted=false;var active=false;var asked=false;var early=false;var asks=0;var idleRun=false;var aborted=false
 // blind: có câu trả lời mà API không cho biết usage. Pi cộng nó là 0, nên tổng không còn đúng.
 var tokens:Long?=null;var blind=false;var watch:Thread?=null
 fun tag(s:String)=if(run==null)s else s+":"+run.id
 fun statsId()=tag("final-stats")+if(run==null)"" else ":$asks"
 fun total(o:JSONObject)=o.optJSONObject("data")?.optJSONObject("tokens")?.let{if(it.has("total"))it.optLong("total") else null}
 fun conclude(){if(run!=null&&run.outcome==null)run.outcome=when{
  cancel||aborted->Outcome.CANCELLED
  run.late->Outcome.ERROR
  idleRun->Outcome.NOT_STARTED
  done->if(failed)Outcome.ERROR else Outcome.SETTLED
  eof->Outcome.LOST
  else->Outcome.ERROR
 }}
 try{
  if(!test&&warm==null)line(key)
  command(JSONObject().put("type","get_state").put("id",tag("check")))
  val reader=warm?.r?:p.inputStream.bufferedReader()
  val partial=StringBuilder()
  var lastFlush=0L
  fun flushText(){
   if(partial.isEmpty())return
   emit("delta",partial.toString());partial.clear();lastFlush=android.os.SystemClock.elapsedRealtime()
  }
  fun prompt(){
   check(gate.await(3,TimeUnit.SECONDS)){"Không tải được bước xác nhận. Hãy quay về Pi gốc."}
   awaitNotes(notes);if(cancel)return
   startup=android.os.SystemClock.elapsedRealtime()-started
   state("Pi đang làm việc…")
   command(JSONObject().put("id",tag("run")).put("type","prompt").put("message",msg))
  }
  while(!cancel){
   val s=try{reader.readLine()}catch(e:IOException){eof=true;throw e}
   if(s==null){eof=true;break}
   if(!s.startsWith("{")){if(test)say(s+"\n");continue}
   if(unused.any{s.startsWith(it)}){flushText();continue}
   val o=JSONObject(s)
   val type=o.optString("type")
   if(type!="message_update")flushText()
   if(!accepted&&type!="response"){
    // Của lượt trước, hoặc chưa tới lượt: không hiện, không duyệt.
    if(type=="extension_ui_request")command(obj("type" to "extension_ui_response","id" to o.optString("id"),"confirmed" to false,"cancelled" to true))
    continue
   }
   if(type=="agent_start"||type.startsWith("message_")||type.startsWith("tool_execution_"))active=true
   // Quá hạn mức khảo sát mà Pi vẫn gọi công cụ.
   if(probe?.over!=null){say("${probe.over}.");run.late=true;kill(p);eof=true;break}
   when(type){
    "extension_ui_request"->{
     if(o.optString("method")=="input"&&o.optString("title")=="pocket-ssh"){
      val answer=sshCall(o.optString("placeholder"),probe){snapshot();changed=true}
      if(!cancel)command(obj("type" to "extension_ui_response","id" to o.getString("id"),"value" to answer.toString()))
      continue
     }
     val ask="Cho phép "+o.optString("title").lowercase()+"?";val text=o.optString("message")
     val permit=o.optString("method")=="confirm"&&if(probe==null)approve(ask,text,"local") else !probe.step()&&survey(probe,ask,text,"local",text.takeIf{o.optString("title")=="Chạy lệnh"})==null
     if(permit){snapshot();changed=true}
     command(obj("type" to "extension_ui_response","id" to o.getString("id"),"confirmed" to permit,"cancelled" to !permit))
    }
    "response"->when(o.optString("id")){
     statsId()->if(asked){
      if(run!=null&&early){
       if(active){asked=false;watch?.interrupt();continue} // agent_settled đó là của lượt trước
       idleRun=true;break
      }
      context=o.optJSONObject("data")?.optJSONObject("contextUsage")
      val end=total(o);val from=tokens
      run?.tokens=if(blind||end==null||from==null||end<=from)null else end-from
      done=true
      break
     }
     // Thống kê của Pi cộng dồn cả phiên, nên phải có mốc trước lượt.
     tag("start-stats")->if(run!=null&&!accepted){tokens=total(o);prompt()}
     // Không có id: Pi không đọc được lệnh vừa gửi. id khác: phản hồi của lượt khác, bỏ qua.
     tag("check"),tag("run"),""->{
      if(!o.optBoolean("success"))error(o.optString("error"))
      if(o.optString("id")==tag("check")){
       require(o.optJSONObject("data")?.optJSONObject("model")?.optString("id")==selected){"Pi chưa nhận đúng model"};if(test){done=true;break}
       if(run==null)prompt() else command(obj("type" to "get_session_stats","id" to tag("start-stats")))
      }else if(o.optString("id")==tag("run")){
       // Nhận prompt chưa phải kết quả. "handled": Pi nuốt prompt, sẽ không có agent_settled.
       if(o.optJSONObject("data")?.optString("disposition")=="handled"){idleRun=true;break}
       accepted=true
      }
     }
    }
    "tool_execution_start"->{probe?.tool(o.optString("toolCallId"),o.optString("toolName"),o.optJSONObject("args")?.optString("command")?:"");if(o.optString("toolName") !in listOf("read","ssh"))changed=true;emit("tool",obj("name" to o.optString("toolName"),"id" to o.optString("toolCallId"),"args" to (o.opt("args")?.toString()?:"").take(4000)))}
    "tool_execution_end"->{probe?.result(o.optString("toolCallId"),o.optBoolean("isError"),o.optJSONObject("result")?.optJSONArray("content")?.optJSONObject(0)?.optString("text")?:"");emit("result",obj("id" to o.optString("toolCallId"),"failed" to o.optBoolean("isError"),"out" to (o.optJSONObject("result")?.optJSONArray("content")?.optJSONObject(0)?.optString("text")?:"").take(6000)))}
    "message_update"->{val v=o.optJSONObject("assistantMessageEvent");if(v?.optString("type")=="text_delta"){partial.append(v.optString("delta"));if(partial.length>=512||android.os.SystemClock.elapsedRealtime()-lastFlush>=60)flushText()}}
    "message_end"->{val m=o.optJSONObject("message")
     if(m?.optString("role")=="assistant"){
      val a=m.optJSONArray("content")?:JSONArray()
      val text=buildString{for(i in 0 until a.length())a.optJSONObject(i)?.let{if(it.optString("type")=="text")append(it.optString("text"))}}
      lastAt=m.optLong("timestamp")
      emit("answer",obj("text" to text,"thought" to thinking(a),"usage" to m.optJSONObject("usage")))
      // Pi tự thử lại khi mạng chập chờn, nên chỉ câu trả lời cuối mới quyết định lượt này hỏng hay không.
      failed=m.optString("stopReason")=="error"
      if(!failed&&(m.optJSONObject("usage")?.optLong("totalTokens")?:0)<=0)blind=true
      probe?.reply(text,m.optString("stopReason"),m.optJSONObject("usage")?.optLong("totalTokens")?:0)
      if(failed){say(m.optString("errorMessage","Lỗi model").replace(key,"***"))}
     }
    }
    // agent_end còn có thể thử lại nên không dùng. Chỉ hỏi thống kê một lần cho một lượt.
    "agent_settled"->if(!asked||run!=null&&early&&active){
     asked=true;early=!active;asks++;aborted=run!=null&&!early&&o.optBoolean("aborted")
     command(obj("type" to "get_session_stats","id" to statsId()))
     watch?.interrupt()
     if(run!=null)watch=thread(isDaemon=true){try{if(!p.exits(goalRuns.statsWait)&&run.outcome==null&&!Thread.interrupted())kill(p)}catch(_:InterruptedException){}}
    }
   }
  }
  conclude()
  deadline.interrupt();watch?.interrupt()
  if(done&&!cancel&&!failed&&!aborted&&keep&&!test&&p.isAlive&&front){
   val cache=Warm(p,w,reader,sid)
   synchronized(this){
    if(front&&!cancel){
     idle=cache;proc=null
     idleTimer.postDelayed({synchronized(this){if(idle===cache)retire()}},60000L)
    }
   }
   if(proc===p){w.close();p.exits(3000)}
  }else{
   w.close()
   if(done&&!test&&!cancel)files // quét trong lúc chờ Pi thoát
   if(!p.exits(5000))kill(p)
  }
  check(!idleRun||cancel){"Pi không khởi chạy lượt này"}
  check(done){"Pi đã thoát trước khi hoàn tất"}
  if(!test&&!cancel){
   val stats=obj("startup" to startup,"warm" to (warm!=null),"files" to files,"ms" to (android.os.SystemClock.elapsedRealtime()-started),"ctx" to context,"custom" to (provider=="pocketcustom"))
   if(lastAt>0)runCatching{recordFile(sid,lastAt).writeText(stats.toString())}
   emit("run",stats)
   if(!failed)pushNotes()
  }
  check(!failed){"Kiểm tra mạng, key và hạn mức API"}
  if(test){check(File(work,"PocketPi-demo.xlsx").length()>0);say("✓ Pi RPC · DeepSeek Flash\n✓ Excel sẵn sàng. Mở /work để tải xuống.\n")}
 }finally{conclude();deadline.interrupt();watch?.interrupt();if(notes?.isAlive==true)stopNotes();if(!done&&!cancel&&err.isNotEmpty())say("\n"+(if(key.isBlank())err.toString() else err.toString().replace(key,"***")))}
}
