package vn.pocketpi.lab
import java.io.File
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

// GoalController với tiến trình Pi giả và SQLite thật. So trực tiếp, không dùng mốc.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],shadows=[RealOs::class])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class TestGoalRun{
 val t=TestMain()
 val core get()=t.core
 val runs get()=core.goalRuns
 @After fun close()=core.goals.close()
 fun boot(keep:Boolean=false){
  t.boot();t.debian();t.post("ready");t.key()
  if(keep)t.post("prefs","profile" to "","keep" to true,"skills" to false,"guide" to false)
 }
 fun goal(request:String)=core.goals.create(core.sid,GoalSpec(request,listOf(Criterion("","Tệp mở được")),GoalLimits(5,600000,null))).ref
 fun go(r:GoalRef,prompt:String?=null){runs.start(r,prompt);t.settle()}
 fun log()=File(t.app.filesDir,"proot.log").let{if(it.exists())it.readLines() else emptyList()}
 fun sent(type:String)=log().filter{it.startsWith("IN ")}.map{JSONObject(it.drop(3))}.filter{it.optString("type")==type}
 fun prompts()=sent("prompt").map{it.getString("message")}
 fun last(r:GoalRef)=core.goals.attempts(r).last()
 fun state(r:GoalRef)=core.goals.get(r)!!.state
 fun answers()=t.trace.filter{it.startsWith("{\"type\":\"answer\"")}
 // Tiến trình Pi giả còn sống của riêng test này, không tính tiến trình ấm đang giữ.
 fun left()=ProcessBuilder("pgrep","-f",File(t.app.filesDir,"lib/libproot.so").path).start().inputStream.bufferedReader().readLines().size-(if(core.idle!=null)1 else 0)
 fun clean(){t.pump{left()==0};assertFalse(core.busy);assertNull(core.proc);assertTrue(core.grants.isEmpty());assertTrue(core.links.isEmpty())}
 fun pass(t:GoalTurn)=Proof("c1",t.goal.version,Verdict.PASS,Judge.CHECK,"/work/a","sha256:1","")
 fun no(f:()->Unit)=assertNotNull("Phải từ chối",runCatching(f).exceptionOrNull())

 @Test fun goalRunOutcomes(){
  boot();runs.statsWait=400;var judged=0
  runs.reviewer=GoalReviewer{_,_->judged++;GoalReview(Checkpoint(GoalState.WAITING,"",""))}
  fun check(msg:String,o:Outcome,s:GoalState,tokens:Long?,seen:Int){
   val before=judged;val r=goal(msg);go(r);val a=last(r)
   assertEquals(msg,listOf(o,s,tokens,seen),listOf(a.outcome,state(r),a.tokens,judged-before));assertNotNull(a.ended);clean()
  }
  check("chào",Outcome.SETTLED,GoalState.WAITING,12,1)
  // Lỗi mạng rồi Pi tự thử lại: agent_end đầu không kết thúc lượt, token tính cả lần hỏng.
  check("retry",Outcome.SETTLED,GoalState.WAITING,24,1);assertEquals(1,prompts().count{it=="retry"})
  check("twice",Outcome.SETTLED,GoalState.WAITING,12,1)
  check("stats error",Outcome.SETTLED,GoalState.WAITING,null,1)
  check("stats none",Outcome.LOST,GoalState.WAITING,null,0)
  check("fail",Outcome.ERROR,GoalState.WAITING,12,0)
  check("reject",Outcome.ERROR,GoalState.WAITING,null,0)
  check("die",Outcome.LOST,GoalState.WAITING,null,0)
  check("lost",Outcome.LOST,GoalState.WAITING,null,0)
  check("handled",Outcome.NOT_STARTED,GoalState.WAITING,null,0)
  check("idle",Outcome.NOT_STARTED,GoalState.WAITING,null,0)
  check("aborted",Outcome.CANCELLED,GoalState.PAUSED,12,0)
  // API không trả usage, cả lượt hoặc một phần: chưa biết, không phải 0.
  check("blind",Outcome.SETTLED,GoalState.WAITING,null,1);check("half",Outcome.SETTLED,GoalState.WAITING,null,1)
  runs.runLimit=1500;check("hang",Outcome.ERROR,GoalState.WAITING,null,0);assertEquals("Hết thời gian chờ",core.goals.list(core.sid).first().reason);runs.runLimit=600000
  // Pi chết khi app còn đang ghi key. Key dài hơn ống dẫn nên lệnh ghi chắc chắn gãy giữa chừng.
  val key=core.key;val early=File(t.app.filesDir,"dies-early").apply{writeText("")};core.key="K".repeat(300000)
  check("sớm",Outcome.LOST,GoalState.WAITING,null,0);core.key=key;early.delete()
  // Hỏng trước khi gọi Pi vẫn đóng lượt.
  File(core.root,"opt/node/bin/node").delete();check("chào",Outcome.ERROR,GoalState.WAITING,null,0)
  // Mỗi lượt một runId, đi vào mọi RPC.
  val ids=core.goals.list(core.sid).flatMap{core.goals.attempts(it.ref)}.map{it.run};assertEquals(ids.size,ids.toSet().size)
  sent("prompt").forEach{assertTrue(it.getString("id").removePrefix("run:") in ids)}
 }
 // Tiến trình ấm còn sự kiện của lượt trước trong ống: trước get_state, trước và sau khi Pi nhận prompt mới.
 @Test fun goalRunStale(){
  boot(true);val seen=mutableListOf<GoalTurn>()
  runs.reviewer=GoalReviewer{x,_->seen.add(x);GoalReview(Checkpoint(GoalState.WAITING,"",""))}
  val a=goal("twice");go(a);val b=goal("late");go(b);val c=goal("chào");go(c);val d=goal("retry");go(d)
  for((r,n) in listOf(a to 12L,b to 12L,c to 12L,d to 24L)){assertEquals(Outcome.SETTLED,last(r).outcome);assertEquals(n,last(r).tokens)}
  assertEquals(listOf(a,b,c,d),seen.map{it.goal.ref});assertEquals(1,log().count{it.startsWith("ARGS")})
  assertEquals("Không được nuốt prompt",listOf("twice","late","chào","retry"),prompts())
  assertFalse("Câu cũ lọt ra",t.trace.any{"CŨ" in it||"lỗi cũ" in it||"phản hồi cũ" in it})
  val old=sent("extension_ui_response").single();assertEquals("cu",old.getString("id"));assertFalse(old.getBoolean("confirmed"));assertNull(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog())
  val e=goal("slow");go(e);assertEquals(Outcome.SETTLED,last(e).outcome);assertEquals(12L,last(e).tokens);seen.removeAt(4)
  // Chat thường dùng lại đúng tiến trình đó, id như cũ, không đụng tới mục tiêu.
  val n=answers().size;val all=core.goals.attempts(c)
  go(goal("late"));t.post("send","msg" to "hỏi thường");assertEquals(n+2,answers().size);assertTrue(answers().last().contains("Xin chào"))
  assertEquals("run",sent("prompt").last().getString("id"));assertEquals(1,log().count{it.startsWith("ARGS")});assertEquals(all,core.goals.attempts(c));assertEquals(5,seen.size)
  t.post("release");clean()
 }
 @Test fun goalRunStop(){
  boot(true);val go=GoalReview(Checkpoint(GoalState.READY,"làm tiếp",""),prompt="lượt hai");runs.auto=true
  // Dừng trong lúc nghiệm thu, trước lượt kế: không mở lượt, không nhận bằng chứng.
  var told=false
  runs.reviewer=GoalReviewer{x,stopped->core.stopRun();told=stopped();GoalReview(Checkpoint(GoalState.DONE,"",""),listOf(pass(x)))}
  var r=goal("một");go(r);assertTrue(told);assertEquals(GoalState.PAUSED,state(r));assertEquals(Outcome.SETTLED,last(r).outcome);assertTrue(core.goals.evidence(r).isEmpty());clean();assertNull(core.idle)
  // Dừng đúng lúc mở lượt hai: lượt hai được đóng là đã hủy, Pi không nhận prompt nào.
  runs.reviewer=GoalReviewer{_,_->go};var n=0;val id=runs.newId
  runs.newId={if(++n==2)core.stopRun();id()}
  r=goal("hai");go(r);assertEquals(listOf(Outcome.SETTLED,Outcome.CANCELLED),core.goals.attempts(r).map{it.outcome});assertEquals(GoalState.PAUSED,state(r));clean()
  runs.newId=id;assertEquals(listOf("một","hai"),prompts())
  // Dừng khi lượt một đã ghi xong, lượt hai chưa mở: không có lượt hai.
  runs.between={core.stopRun()};r=goal("ba");go(r);assertEquals(listOf(Outcome.SETTLED),core.goals.attempts(r).map{it.outcome});assertEquals(GoalState.PAUSED,state(r));clean();runs.between={}
  // Dừng đúng khe đã lấy Pi ấm khỏi idle mà chưa gửi gì: awaitRetired nằm giữa khe đó.
  t.post("send","msg" to "giữ ấm");val warm=core.idle!!.p
  val gap=object:Process(){
   override fun isAlive():Boolean{if(core.idle==null&&!core.cancel)core.stopRun();return false}
   override fun getOutputStream()=null;override fun getInputStream()=null;override fun getErrorStream()=null;override fun waitFor()=0;override fun exitValue()=0;override fun destroy(){}
  }
  runs.newId={core.retiring=gap;id()};r=goal("năm");go(r);runs.newId=id
  assertFalse("năm" in prompts());assertEquals(Outcome.CANCELLED,last(r).outcome);assertEquals(GoalState.PAUSED,state(r));clean();assertFalse(warm.isAlive)
  // Dừng giữa lúc Pi làm việc.
  r=goal("hang");runs.start(r);t.pump{t.trace.any{"\"h\"" in it}};core.stopRun();t.settle()
  assertEquals(Outcome.CANCELLED,last(r).outcome);assertEquals(GoalState.PAUSED,state(r));assertEquals("Anh đã dừng",core.goals.get(r)!!.reason);clean()
  // Dừng ngay sau start, trước khi luồng nền kịp chạy.
  r=goal("sớm");runs.start(r);core.stopRun();t.settle();assertFalse("sớm" in prompts());assertTrue(state(r) in listOf(GoalState.READY,GoalState.PAUSED));assertTrue(core.goals.attempts(r).all{it.outcome==Outcome.CANCELLED});clean()
  // Không có gì tự chạy lại, kể cả khi chat thường xóa cờ dừng.
  val k=prompts().size;t.post("send","msg" to "chào");Thread.sleep(300);t.settle();assertEquals(k+1,prompts().size)
  no{runs.start(goal("x").also{core.goals.move(it,GoalState.PAUSED,"")})}
 }
 @Test fun goalRunReview(){
  boot()
  // Mặc định: không có phần nghiệm thu thì một lượt rồi chờ anh, không báo xong.
  var r=goal("một");go(r);assertEquals(GoalState.WAITING,state(r));assertEquals(1,core.goals.attempts(r).size);assertEquals("Chưa có phần nghiệm thu",core.goals.get(r)!!.reason)
  // Có nghiệm thu nhưng chưa bật tự tiếp tục: dừng ở READY.
  val more=GoalReview(Checkpoint(GoalState.READY,"làm tiếp","thiếu"),prompt="lượt sau")
  runs.reviewer=GoalReviewer{_,_->more};r=goal("một");go(r);assertEquals(GoalState.READY,state(r));assertEquals(1,core.goals.attempts(r).size);assertEquals("làm tiếp",core.goals.get(r)!!.next)
  // Báo xong mà thiếu bằng chứng, hoặc nghiệm thu hỏng: lượt vẫn đóng, chờ anh.
  runs.reviewer=GoalReviewer{_,_->GoalReview(Checkpoint(GoalState.DONE,"",""))};r=goal("một");go(r);assertEquals(GoalState.WAITING,state(r));assertEquals(Outcome.SETTLED,last(r).outcome)
  runs.reviewer=GoalReviewer{_,_->error("hỏng")};r=goal("một");go(r);assertEquals(GoalState.WAITING,state(r));assertNotNull(last(r).ended)
  runs.reviewer=GoalReviewer{_,_->throw OutOfMemoryError()};r=goal("một");go(r);assertEquals(GoalState.WAITING,state(r));assertNotNull(last(r).ended)
  // Tiến trình của lượt trước không chịu dừng: không nghiệm thu, không đi tiếp.
  val sweep=runs.sweep;var asked=0;runs.sweep={sweep();false};runs.reviewer=GoalReviewer{_,_->asked++;more};r=goal("một");go(r);assertEquals(0,asked);assertEquals(GoalState.WAITING,state(r));runs.sweep=sweep
  // Bật tự tiếp tục: ba lượt trong một lần giữ Core, mỗi lượt dọn tiến trình và quyền của lượt trước rồi mới nghiệm thu.
  runs.auto=true;val busy=mutableListOf<String>();val from=t.trace.size;val started=log().count{it.startsWith("ARGS")}
  runs.reviewer=GoalReviewer{x,_->
   assertTrue(core.busy);assertNull(core.proc);assertTrue("Quyền còn sót: ${core.grants}",core.grants.isEmpty());assertEquals(GoalState.RUNNING,core.goals.get(x.goal.ref)!!.state)
   busy.add("${x.n}");if(x.n<3)GoalReview(Checkpoint(GoalState.READY,"",""),prompt="lượt ${x.n+1}") else GoalReview(Checkpoint(GoalState.DONE,"","đạt"),listOf(pass(x)))}
  r=goal("lượt 1");core.grants.add("all");go(r)
  assertEquals(listOf("1","2","3"),busy);assertEquals(listOf("lượt 1","lượt 2","lượt 3"),prompts().takeLast(3));assertEquals(GoalState.DONE,state(r));clean()
  assertEquals(3,log().count{it.startsWith("ARGS")}-started);assertEquals(1,t.trace.drop(from).count{it=="{\"type\":\"busy\",\"v\":true}"})
  assertEquals(Spent(3,core.goals.spent(r).ms,36,0),core.goals.spent(r))
  // "Hết lượt" ở lượt đầu không duyệt giúp lượt tự động kế tiếp.
  runs.reviewer=GoalReviewer{x,_->if(x.n==1)GoalReview(Checkpoint(GoalState.READY,"",""),prompt="work") else GoalReview(Checkpoint(GoalState.WAITING,"",""))}
  r=goal("work");runs.start(r);t.dialog(android.content.DialogInterface.BUTTON_NEUTRAL);t.pump{core.goals.attempts(r).size==2&&core.ask!=null};t.dialog(false);t.settle()
  assertEquals(listOf(true,false),sent("extension_ui_response").filter{it.getString("id")=="u1"}.map{it.getBoolean("confirmed")})
 }
 // Kho không ghi được lúc đóng lượt: báo lỗi, không đi tiếp, rồi tự ghi lại khi kho lành.
 @Test fun goalRunUnsaved(){
  boot();runs.auto=true;val db=core.goals.writableDatabase
  fun fail()=db.execSQL("CREATE TRIGGER hong BEFORE UPDATE ON attempt BEGIN SELECT RAISE(ABORT,'day'); END")
  fun heal()=db.execSQL("DROP TRIGGER hong")
  fun told()=t.trace.count{"Chưa lưu được kết quả lượt" in it&&"notice" in it}
  fun saved()=t.trace.count{"Đã lưu kết quả" in it}
  runs.reviewer=GoalReviewer{x,_->GoalReview(Checkpoint(GoalState.DONE,"","đạt"),listOf(pass(x)))}
  var r=goal("một");val other=goal("khác");fail();go(r)
  assertEquals(1,told());assertEquals(0,saved());assertEquals(r,runs.unsaved);assertEquals(GoalState.RUNNING,state(r));assertNull(last(r).outcome);clean()
  no{runs.start(other)};assertFalse(core.busy);assertEquals(listOf("một"),prompts());t.post("send","msg" to "chat vẫn chạy")
  fun later(s:Long)=org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(s))
  later(6);Thread.sleep(200);assertEquals(r,runs.unsaved);heal();var n=0;while(runs.unsaved!=null&&n++<50){later(10);Thread.sleep(50)}
  t.settle();assertEquals(1,saved());assertEquals(GoalState.DONE,state(r));assertEquals(Outcome.SETTLED,last(r).outcome);assertEquals(12L,last(r).tokens);assertEquals(1,core.goals.evidence(r).size)
  // Đang dừng vẫn phải báo. Lần start kế tự ghi nợ trước rồi mới chạy, không đợi hẹn giờ.
  runs.reviewer=GoalReviewer{_,_->core.stopRun();GoalReview(Checkpoint(GoalState.READY,"",""),prompt="không được chạy")}
  r=goal("hai");fail();go(r);assertEquals(2,told());assertEquals(GoalState.RUNNING,state(r));heal()
  runs.reviewer=null;go(other);assertEquals(GoalState.PAUSED,state(r));assertEquals(Outcome.SETTLED,last(r).outcome);assertEquals(GoalState.WAITING,state(other));assertNull(runs.unsaved)
  // Nơi khác đã đóng lượt thì bỏ phần nợ, không ghi đè.
  r=goal("ba");fail();go(r);heal();core.goals.finish(r,last(r).run,RunResult(Outcome.INTERRUPTED,1,null),Checkpoint(GoalState.PAUSED,"",""));assertTrue(runs.flush());assertEquals(Outcome.INTERRUPTED,last(r).outcome);clean()
 }
 @Test fun goalRunOne(){
  boot();val r=goal("hang");val other=goal("khác");val chat=core.turn
  no{runs.start(core.goals.create("p1700000000000",core.goals.get(r)!!.spec).ref)};assertFalse(core.busy);assertSame(chat,core.turn)
  runs.start(r);val turn=core.turn
  no{runs.start(r)};no{runs.start(other)};no{core.send("chen ngang")};no{core.job{}}
  assertSame(turn,core.turn);assertFalse(core.cancel);t.pump{t.trace.any{"\"h\"" in it}}
  assertEquals(GoalState.READY,state(other));assertEquals(1,log().count{it.startsWith("ARGS")})
  core.stopRun();t.settle();assertEquals(listOf("hang"),prompts());clean()
  // Phải do anh mở lại thì mới chạy tiếp được.
  no{runs.start(r)};core.goals.move(r,GoalState.READY,"");go(r,"chào");assertEquals(listOf(Outcome.CANCELLED,Outcome.SETTLED),core.goals.attempts(r).map{it.outcome})
 }
}
