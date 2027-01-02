package vn.pocketpi.lab
import android.database.sqlite.*
import java.io.File
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

// GoalStore trên SQLite thật (bản native của Robolectric), ghi ra tệp thật. Không có bản sao trong RAM.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],shadows=[RealOs::class])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class TestGoals{
 val context get()=RuntimeEnvironment.getApplication()
 var clock=1000L;var hidden=listOf<String>()
 val opened=mutableListOf<GoalStore>()
 fun open()=GoalStore(context,{clock++}){hidden}.also{opened.add(it)}
 fun reopen(s:GoalStore):GoalStore{s.close();return open()}
 @After fun close()=opened.forEach{it.close()}
 val limits=GoalLimits(5,600000,20000)
 val two=listOf(Criterion("","Tệp mở được"),Criterion("","Tổng khớp"))
 fun GoalStore.make(session:String="pocket",request:String="Làm báo cáo")=create(session,GoalSpec(request,two,limits))
 fun proof(c:String,version:Int=1,v:Verdict=Verdict.PASS)=Proof(c,version,v,Judge.CHECK,"/work/a.xlsx","sha256:1","tổng 120")
 val next=Checkpoint(GoalState.READY,"Sửa công thức","Tổng sai")
 fun no(why:String,f:()->Unit){val e=runCatching(f).exceptionOrNull();assertTrue("Phải từ chối: $why, nhưng $e",e is IllegalArgumentException||e is IllegalStateException||e is SQLiteException)}
 // Mọi thứ store trả ra, để so trước và sau.
 fun GoalStore.dump(r:GoalRef)=listOf(get(r),attempts(r),evidence(r),proposals(r)).joinToString("\n")
 fun raw()=context.getDatabasePath("goals.db").parentFile!!.listFiles()!!.filter{it.name.startsWith("goals.db")}.joinToString(""){String(it.readBytes(),Charsets.UTF_8)}

 @Test fun goalReopen(){
  var s=open();val g=s.make();val r=g.ref
  s.start(r,"run1",1);s.finish(r,"run1",RunResult(Outcome.SETTLED,1500,null),next,listOf(proof("c1"),proof("c2",v=Verdict.FAIL)))
  s.start(r,"run2",1);val before=s.dump(r)
  assertTrue(String(context.getDatabasePath("goals.db").readBytes().copyOf(15))=="SQLite format 3")
  s=reopen(s);assertEquals(before,s.dump(r))
  // Mở lại không tự đổi gì: lượt dở vẫn là lượt dở, chờ người gọi kết luận.
  val now=s.get(r)!!;assertEquals(GoalState.RUNNING,now.state);assertEquals("Sửa công thức",now.next);assertEquals("Tổng sai",now.reason)
  assertEquals("run2",s.attempts(r).single{it.outcome==null}.run);assertEquals(listOf(1,2),s.attempts(r).map{it.n})
  assertEquals(Spent(2,1500,0,2),s.spent(r))
  s.finish(r,"run2",RunResult(Outcome.INTERRUPTED,10,300),Checkpoint(GoalState.PAUSED,"Kiểm tra tệp","App bị đóng"))
  s=reopen(s);assertEquals(Spent(2,1510,300,1),s.spent(r));assertEquals(GoalState.PAUSED,s.get(r)!!.state);assertEquals(Outcome.INTERRUPTED,s.attempts(r)[1].outcome)
  no("kết thúc hai lần"){s.finish(r,"run2",RunResult(Outcome.SETTLED,1,1),next)}
  s.move(r,GoalState.READY,"");no("dùng lại runId"){s.start(r,"run1",1)};assertEquals(GoalState.READY,s.get(r)!!.state)
 }
 @Test fun goalSessions(){
  var s=open();val a=s.make("pocket","Việc A");val b=s.make("p1700000000000","Việc B");val a2=s.make("pocket","Việc A2")
  val other=s.dump(b.ref)
  s.start(a.ref,"ra",1);s.finish(a.ref,"ra",RunResult(Outcome.SETTLED,5,5),next,listOf(proof("c1")));s.propose(a.ref,1,"Khác",two,"");s.edit(a.ref,1,a.spec.copy(request="Việc A sửa"))
  s=reopen(s)
  assertEquals(setOf(a.ref,a2.ref),s.list("pocket").map{it.ref}.toSet());assertEquals(listOf(b.ref),s.list("p1700000000000").map{it.ref});assertTrue(s.list("p1700000000001").isEmpty())
  assertEquals(other,s.dump(b.ref))
  // Cầm đúng id nhưng sai phiên thì không thấy và không sửa được gì.
  val cross=GoalRef("p1700000000000",a.ref.id);val mine=s.dump(a.ref)
  assertNull(s.get(cross));assertTrue(s.attempts(cross).isEmpty()&&s.evidence(cross).isEmpty()&&s.proposals(cross).isEmpty())
  no("chạy"){s.start(cross,"x",2)};no("sửa"){s.edit(cross,2,b.spec)};no("dừng"){s.move(cross,GoalState.PAUSED,"")};no("đề xuất"){s.propose(cross,2,"x",two,"")}
  s.start(b.ref,"rb",1);no("lượt của mục tiêu khác"){s.finish(a.ref,"rb",RunResult(Outcome.SETTLED,1,1),next)}
  no("bằng chứng mượn lượt khác"){s.addEvidence(a.ref,"rb",proof("c1",2))}
  assertEquals(mine,s.dump(a.ref))
 }
 // Trigger làm SQLite báo lỗi ở từng bước ghi, sau khi các bước trước đã ghi xong trong cùng giao dịch.
 @Test fun goalRollback(){
  var s=open();val r=s.make().ref
  fun broken(at:String,f:()->Unit){
   val before=s.dump(r);s.writableDatabase.execSQL("CREATE TRIGGER boom BEFORE $at BEGIN SELECT RAISE(ABORT,'đứt giữa chừng'); END")
   val e=runCatching(f).exceptionOrNull();assertTrue("$at: $e",e is SQLiteException&&"đứt giữa chừng" in e.message!!)
   s=reopen(s);assertEquals(at,before,s.dump(r));s.writableDatabase.execSQL("DROP TRIGGER boom")
  }
  broken("UPDATE ON goal"){s.start(r,"run1",1)};s.start(r,"run1",1)
  val end={s.finish(r,"run1",RunResult(Outcome.SETTLED,9,9),next,listOf(proof("c1"),proof("c2")));Unit}
  broken("UPDATE ON attempt",end)
  broken("INSERT ON evidence WHEN NEW.criterion='c2'",end) // c1 đã ghi
  broken("UPDATE ON goal",end)                             // lượt và bằng chứng đã ghi, chỉ còn checkpoint
  end();assertEquals("Sửa công thức",s.get(r)!!.next);assertEquals(2,s.evidence(r).size)
  val edit={s.edit(r,1,s.get(r)!!.spec.copy(request="Khác"));Unit}
  broken("INSERT ON goal_version",edit);broken("UPDATE ON evidence",edit);broken("UPDATE ON goal",edit)
  val p=s.propose(r,1,"Khác",two,"");broken("UPDATE ON proposal"){s.accept(r,p)}
  val n=s.list("pocket").size;s.writableDatabase.execSQL("CREATE TRIGGER boom BEFORE INSERT ON goal_version BEGIN SELECT RAISE(ABORT,'x'); END")
  no("tạo dở"){s.make()};s=reopen(s);assertEquals(n,s.list("pocket").size)
 }
 @Test fun goalEdit(){
  var s=open();val g=s.make();val r=g.ref;val (c1,c2)=g.criteria
  s.start(r,"run1",1);no("sửa khi đang chạy"){s.edit(r,1,g.spec.copy(request="x"))}
  no("bằng chứng cho tiêu chí lạ"){s.finish(r,"run1",RunResult(Outcome.SETTLED,1,1),next,listOf(proof("c9")))}
  s.finish(r,"run1",RunResult(Outcome.SETTLED,1,1),Checkpoint(GoalState.DONE,"",""),listOf(proof("c1"),proof("c2")))
  // Đổi hạn mức: bằng chứng còn nguyên
  s.edit(r,1,g.spec.copy(limits=limits.copy(rounds=9)));assertTrue(s.evidence(r).none{it.stale});assertEquals(9,s.get(r)!!.limits.rounds)
  // Nới một tiêu chí: chỉ bằng chứng của nó hết hiệu lực, và không còn là xong
  val e=s.edit(r,2,GoalSpec(g.request,listOf(c1,c2.copy(text="Tổng gần khớp")),limits))
  assertEquals(3,e.version);assertEquals(mapOf("c1" to false,"c2" to true),s.evidence(r).associate{it.criterion to it.stale})
  assertEquals(GoalState.READY,e.state);no("xong bằng bằng chứng cũ"){s.move(r,GoalState.DONE,"")}
  no("sửa trên bản cũ"){s.edit(r,2,g.spec)};no("chạy trên bản cũ"){s.start(r,"run2",2)}
  no("bằng chứng của bản cũ về muộn"){s.addEvidence(r,"run1",proof("c2",1))}
  s=reopen(s);assertEquals("Tổng khớp",s.version(r,1)!!.criteria[1].text);assertEquals("Tổng gần khớp",s.version(r,3)!!.criteria[1].text);assertNull(s.version(r,4))
  // Anh tự đánh giá phần không kiểm được
  s.addEvidence(r,"run1",Proof("c2",3,Verdict.PASS,Judge.USER,"","","Anh xem rồi"));assertEquals(GoalState.DONE,s.move(r,GoalState.DONE,"").state)
  // Chấm lại ra hỏng thì không còn là xong
  s.addEvidence(r,"run1",proof("c1",3,Verdict.FAIL));s=reopen(s);assertEquals(GoalState.READY,s.get(r)!!.state);no("xong khi vừa chấm hỏng"){s.move(r,GoalState.DONE,"")}
  val all=s.edit(r,3,s.get(r)!!.spec.copy(request="Làm báo cáo quý 4"));assertEquals("Làm báo cáo",all.original);assertEquals("Làm báo cáo quý 4",all.request);assertTrue(s.evidence(r).all{it.stale})
 }
 @Test fun goalProposal(){
  var s=open();val g=s.make();val r=g.ref
  val p=s.propose(r,1,g.request,listOf(g.criteria[0]),"Bỏ bớt cho dễ");val q=s.propose(r,1,"Khác",g.criteria,"")
  s=reopen(s);assertEquals(g,s.get(r));assertEquals("Bỏ bớt cho dễ",s.proposals(r)[0].why)
  no("phiên khác đồng ý"){s.accept(GoalRef("p1700000000000",r.id),p)}
  val e=s.accept(r,p);assertEquals(listOf("c1"),e.criteria.map{it.id});assertEquals(2,e.version);assertEquals(limits,e.limits)
  assertTrue("Đề xuất trên bản cũ không còn chờ",s.proposals(r).isEmpty());no("nhận đề xuất cũ"){s.accept(r,q)};no("nhận hai lần"){s.accept(r,p)}
  val t=s.propose(r,2,"Khác",e.criteria,"");s.reject(r,t);assertTrue(s.proposals(r).isEmpty());no("nhận cái đã bỏ"){s.accept(r,t)};assertEquals(e.spec,s.get(r)!!.spec)
 }
 // ── Chấm rồi ghi: GoalCheck với store thật và tệp thật ──
 val work by lazy{File(context.filesDir,"cham/work").canonicalFile.apply{mkdirs()}}
 fun put(name:String,s:String)=File(work,name).writeText(s)
 val judge by lazy{GoalCheck(work)}
 val settled=RunResult(Outcome.SETTLED,1,1,"Em đã làm xong hết!")
 fun real()=GoalStore(context){hidden}.also{opened.add(it)} // giờ thật, để so được với giờ của tệp
 // c1: tệp mở được, c2: tổng đúng 120
 fun plan(g:Goal)=Plan(g.spec,mapOf("c1" to listOf(Check.Opens("/work/a.csv")),"c2" to listOf(Check.Total("/work/b.csv","Tiền",Expect.Fixed(120.toBigDecimal())))))
 @Test fun goalJudge(){
  val s=real();val g=s.make();val r=g.ref;val p=plan(g)
  // Model nói xong mà chưa có gì
  s.start(r,"run1",1);val (g1,r1)=s.conclude(judge,r,"run1",settled,p,next,null);assertEquals(GoalState.READY,g1.state);assertEquals(2,r1.failed.size);assertEquals("Sửa công thức",g1.next)
  // Lượt 2 đạt c1, c2 còn sai
  s.start(r,"run2",1);put("a.csv","Tiền\n1\n");put("b.csv","Tiền\n100\n");assertEquals(GoalState.READY,s.conclude(judge,r,"run2",settled,p,next,null).first.state)
  // Lượt 3 sửa được c2 nhưng làm hỏng tệp của c1. Bằng chứng c1 của lượt 2 là của bản tệp cũ.
  s.start(r,"run3",1);put("a.csv","");put("b.csv","Tiền\n120\n")
  val old=s.evidence(r);val c2=judge.judge(g,"run3",s.attempts(r),old,p).proofs.single{it.criterion=="c2"}
  assertTrue("Luật của store không tự thấy bằng chứng cũ, nên phải chấm lại hết",s.get(r)!!.unmet(old+Evidence("c2",1,c2.verdict,c2.judge,c2.output,c2.fingerprint,c2.note,"run3",0,false)).isEmpty())
  val (g3,r3)=s.conclude(judge,r,"run3",settled,p,next,null);assertEquals(GoalState.READY,g3.state);assertEquals(listOf("c1"),r3.failed.map{it.criterion.id})
  assertEquals(listOf("run3","run3"),s.evidence(r).takeLast(2).map{it.run});no("xong khi c1 hỏng"){s.move(r,GoalState.DONE,"")}
  // Đủ cả hai trên bản hiện tại, nhưng lượt lỗi thì chưa xong
  s.start(r,"run4",1);put("a.csv","Tiền\n1\n");assertEquals(GoalState.READY,s.conclude(judge,r,"run4",RunResult(Outcome.ERROR,1,1),p,next,null).first.state)
  s.start(r,"run5",1);no("tự khai xong"){s.conclude(judge,r,"run5",settled,p,Checkpoint(GoalState.DONE,"",""),null)}
  val (g5,r5)=s.conclude(judge,r,"run5",settled,p,next,null);assertEquals(GoalState.DONE,g5.state);assertTrue(r5.done)
  assertEquals(r5.findings.map{it.fingerprint},s.evidence(r).takeLast(2).map{it.fingerprint})
  // Đã xong mà tệp bị sửa: chấm lại thì mở lại
  put("b.csv","Tiền\n7\n");assertEquals(GoalState.READY,s.confirm(judge,r,p,null).first.state)
 }
 @Test fun goalAsk(){
  val s=real();val spec=GoalSpec("Viết thư",listOf(Criterion("","Lời thư lịch sự"),Criterion("","Robot đã chạy")),limits);val g=s.create("pocket",spec);val r=g.ref
  val p=Plan(g.spec,mapOf("c1" to listOf(Check.Look(listOf("/work/thu.md"))),"c2" to listOf(Check.Observed("robot","moving"))))
  val wait=Checkpoint(GoalState.WAITING,"","Chờ anh xem")
  s.start(r,"q1",1);put("thu.md","Kính gửi");val told=Watch(System.currentTimeMillis(),listOf(Reading("robot","q1",System.currentTimeMillis()+1,"moving",false)))
  val (g1,r1)=s.conclude(judge,r,"q1",settled,p,wait,told);assertEquals(GoalState.WAITING,g1.state);assertEquals(2,r1.ask.size)
  s.answer(r,r1.ask[0],true,"Được");assertEquals(GoalState.WAITING,s.confirm(judge,r,p,told).first.state)
  // Chấm lại không được đè mất đánh giá của anh
  s.answer(r,s.confirm(judge,r,p,told).second.ask.single(),true,"Thấy chạy rồi");val (g2,r2)=s.confirm(judge,r,p,told);assertEquals(GoalState.DONE,g2.state);assertTrue(r2.findings.all{it.judge==Judge.USER})
  // Mục tiêu khác: anh xem bản này, nhưng tệp đổi trước khi chốt
  val h=s.create("pocket",spec).ref;s.start(h,"k1",1);put("thu.md","Kính gửi anh")
  val ask=s.conclude(judge,h,"k1",settled,p,wait,null).second.ask;put("thu.md","Ê");ask.forEach{s.answer(h,it,true)}
  val (h1,rep)=s.confirm(judge,h,p,null);assertEquals(GoalState.WAITING,h1.state);assertEquals(listOf("c1"),rep.ask.map{it.criterion.id})
  // Lượt mới: xác nhận cũ về robot hết giá trị, và không ghi muộn cho lượt cũ được
  s.move(h,GoalState.READY,"");s.start(h,"k2",1);no("chốt khi đang chạy"){s.confirm(judge,h,p,null)};val now=s.conclude(judge,h,"k2",settled,p,wait,null).second
  assertEquals(listOf("c1","c2"),now.ask.map{it.criterion.id});val n=s.evidence(h).size;no("đánh giá cho lượt cũ"){s.answer(h,ask[1],true)};assertEquals(n,s.evidence(h).size)
  // Đang tạm dừng thì chấm nhưng không tự chuyển sang xong
  now.ask.forEach{s.answer(h,it,true)};s.move(h,GoalState.PAUSED,"");val (h2,r3)=s.confirm(judge,h,p,null);assertTrue(r3.done);assertEquals(GoalState.PAUSED,h2.state)
  // App đọc được robot, chỉ còn chờ anh xem thư: lúc chốt phải đưa lại đúng quan sát đó
  fun seen(run:String):Pair<GoalRef,Watch>{
   val t=s.create("pocket",spec).ref;s.start(t,run,1);put("thu.md","Kính gửi");val now=System.currentTimeMillis();val x=Watch(now,listOf(Reading("robot",run,now+1,"moving",true)))
   val ask=s.conclude(judge,t,run,settled,p,wait,x).second.ask;assertEquals(listOf("c1"),ask.map{it.criterion.id});s.answer(t,ask[0],true);return t to x
  }
  val (t,x)=seen("m1");assertEquals(GoalState.DONE,s.confirm(judge,t,p,x).first.state)
  val (u,_)=seen("m2");assertEquals(GoalState.WAITING,s.confirm(judge,u,p,null).first.state)
 }
 // Anh đã chê một bản tệp thì bản đó không bao giờ tự thành xong, dù ở giữa có bản khác.
 @Test fun goalReject(){
  val s=real();val g=s.create("pocket",GoalSpec("Viết thư",listOf(Criterion("","Có thư")),limits));val r=g.ref;val p=Plan(g.spec,mapOf("c1" to listOf(Check.Opens("/work/a.md"))))
  val states=mutableListOf<GoalState>()
  fun turn(n:Int,text:String,end:Outcome=Outcome.SETTLED):GoalReport{s.start(r,"run$n",1);put("a.md",text);return s.conclude(judge,r,"run$n",RunResult(end,1,1),p,next,null).also{states.add(it.first.state)}.second}
  s.answer(r,turn(1,"bản 1",Outcome.ERROR).findings[0],false,"Sai ý");turn(2,"")
  turn(3,"bản 1");assertEquals(GoalState.READY,states.last());assertEquals(Verdict.FAIL,s.evidence(r).last().verdict);no("chốt thẳng"){s.move(r,GoalState.DONE,"")}
  // Bản khác thì xong được. Đưa bản bị chê trở lại thì mở lại.
  turn(4,"bản 2");assertEquals(GoalState.DONE,states.last());put("a.md","bản 1");assertEquals(GoalState.READY,s.confirm(judge,r,p,null).first.state)
  // Anh đổi ý được
  s.answer(r,s.confirm(judge,r,p,null).second.failed.single(),true);assertEquals(GoalState.DONE,s.confirm(judge,r,p,null).first.state)
 }
 // Anh bấm chê đúng lúc confirm đang chấm. Map này bấm hộ ở giữa, vì judge lấy phép kiểm từ đó.
 @Test fun goalRace(){
  val s=real();val g=s.create("pocket",GoalSpec("Viết thư",listOf(Criterion("","Có thư")),limits));val r=g.ref;val checks=mapOf("c1" to listOf(Check.Opens("/work/a.md")))
  s.start(r,"run1",1);put("a.md","thư");val f=s.conclude(judge,r,"run1",RunResult(Outcome.ERROR,1,1),Plan(g.spec,checks),next,null).second.findings[0]
  var once=true;val late=object:Map<String,List<Check>> by checks{override fun get(key:String):List<Check>?{if(once){once=false;s.answer(r,f,false,"Sai ý")};return checks[key]}}
  assertEquals(GoalState.READY,s.confirm(judge,r,Plan(g.spec,late),null).first.state);assertFalse(once);assertEquals(Judge.USER,s.evidence(r).last().judge)
 }
 @Test fun goalSecrets(){
  FakeKeys.install();val core=context.core;val marks=listOf("KEY-goal-77","MatKhau-xyz789","MoKhoa-456","github_pat_ABCDEFGHIJKLMNOPQRSTUV")
  core.key=marks[0]
  core.prefs.edit().putString("notesToken",core.secure(marks[3],true)).putString("servers",JSONArray().put(obj("n" to 1,"secret" to core.secure(obj("value" to marks[1],"passphrase" to marks[2]).toString(),true))).toString()).commit()
  val s=core.goals;opened.add(s);val g=s.make();val r=g.ref;val pem="-----BEGIN OPENSSH PRIVATE KEY-----\nb3BlbnNzaC1rZXk\n"
  for(m in marks+pem){
   no("yêu cầu có bí mật"){s.make(request="Dùng $m")};no("tiêu chí có bí mật"){s.edit(r,1,g.spec.copy(criteria=g.criteria+Criterion("","đăng nhập $m")))}
   val run="run"+m.hashCode().toUInt();val long="x".repeat(NOTE-5)+m+"dòng log\n".repeat(5000)
   s.propose(r,1,"Dùng $m",listOf(Criterion("","có $m")),long);s.start(r,run,1)
   s.finish(r,run,RunResult(Outcome.ERROR,1,1,long),Checkpoint(GoalState.READY,long,long),listOf(Proof("c1",1,Verdict.FAIL,Judge.CHECK,"/work/$m","sha256:1",long)))
   s.move(r,GoalState.PAUSED,long);s.move(r,GoalState.READY,long)
  }
  assertTrue(s.attempts(r).all{it.note.length<=NOTE});s.close();val disk=raw();assertTrue("Làm báo cáo" in disk)
  for(m in marks+listOf("b3BlbnNzaC1rZXk","KEY-g","MatKh","MoKho","github_"))assertFalse("Lộ $m",m in disk)
  assertFalse("Cả log vào DB","dòng log\n".repeat(200) in disk)
 }
 // Chưa có Debian. Liệt kê, tạo và sửa mục tiêu không được đụng tới Linux, và DB nằm ngoài chỗ kho ghi chú hay .pp4 đọc.
 @Test fun goalNoLinux(){
  val core=context.core;core.goals.make(core.sid);opened.add(core.goals);assertEquals(1,core.goals.list(core.sid).size)
  shadowOf(android.os.Looper.getMainLooper()).idle()
  assertFalse(core.root.exists());assertFalse(core.partial());assertFalse(File(core.filesDir,"proot.log").exists())
  assertNull(core.proc);assertNull(core.idle);assertFalse(core.busy);assertNull(shadowOf(context).nextStartedService)
  val db=context.getDatabasePath("goals.db");assertTrue(db.isFile);assertFalse(db.canonicalPath.startsWith(core.root.canonicalPath));assertTrue(db.canonicalPath.startsWith(context.dataDir.canonicalPath))
 }
}
