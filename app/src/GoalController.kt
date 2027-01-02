package vn.pocketpi.lab
import android.os.*
import java.util.UUID
import kotlin.concurrent.thread

// Điều phối lượt Pi cho mục tiêu, nằm ngoài vòng lặp của Pi.
// Cả mục tiêu chạy trong một job: Core được giữ suốt, lượt sau là một vòng lặp chứ không gọi lại launch,
// và Dừng bấm lúc nào cũng còn hiệu lực tới khi job kết thúc.

// Kết quả runPi trả về cho một lượt. outcome null: lượt hỏng trước khi nói chuyện được với Pi.
class GoalRun(val id:String){
 @Volatile var outcome:Outcome?=null
 @Volatile var late=false // quá 10 phút
 var tokens:Long?=null
 var probe:Probe?=null // chỉ có ở lượt khảo sát
}
// goal: mục tiêu lúc bắt đầu lượt, đang RUNNING trong kho. result.tokens null: không có thống kê, hoặc API không trả usage.
data class GoalTurn(val goal:Goal,val run:String,val n:Int,val result:RunResult)
// next: trạng thái sau lượt này, DONE chỉ được kho nhận khi proofs đủ. prompt: lời giao cho lượt kế, chỉ dùng khi next là READY.
data class GoalReview(val next:Checkpoint,val proofs:List<Proof> =emptyList(),val prompt:String?=null)
// Điểm nối cho phần nghiệm thu. Gọi ở luồng nền, chỉ sau lượt SETTLED đã có thống kê và đã dọn xong.
// Core vẫn bị giữ, nên việc dài phải tự xem cancelled(). Ném lỗi thì mục tiêu về WAITING.
fun interface GoalReviewer{fun review(t:GoalTurn,cancelled:()->Boolean):GoalReview}

class GoalController(private val core:Core){
 // Chưa có phần nghiệm thu thì mỗi lần start chạy đúng một lượt rồi chờ anh.
 @Volatile var reviewer:GoalReviewer?=null
 // Tự chạy lượt kế. Để tắt tới khi có cả nghiệm thu (GM-03) lẫn hạn mức (GM-04): ở đây không có gì chặn số lượt.
 @Volatile var auto=false
 @Volatile var statsWait=30_000L
 @Volatile var runLimit=600_000L // một lượt
 var newId:()->String={UUID.randomUUID().toString()}
 var between:()->Unit={} // test: chen vào giữa hai lượt
 var sweep:()->Boolean={core.tidy(true)}
 // Lượt đã chạy xong nhưng kho chưa ghi được, ví dụ máy đầy bộ nhớ. Giữ trong RAM và tự ghi lại; trong lúc đó mục tiêu còn RUNNING.
 private class Ending(val ref:GoalRef,val run:String,val result:RunResult,var review:GoalReview)
 @Volatile private var ending:Ending?=null
 val unsaved get()=ending?.ref
 private val timer by lazy{Handler(Looper.getMainLooper())}

 // Kết quả lượt khảo sát gần nhất, chỉ ở RAM.
 @Volatile var surveyed:Survey?=null
 // Gọi ở luồng giao diện, như send(). Ném lỗi thì chưa có gì chạy.
 fun start(ref:GoalRef,prompt:String?=null)=open(ref,prompt,null)
 // Khảo sát chỉ đọc rồi đề xuất, xem GoalSurvey.kt. Gọi từ thao tác của anh, kể cả khi mục tiêu đang chờ hoặc tạm dừng.
 // say: câu trả lời hay góp ý của anh cho lần khảo sát trước.
 fun survey(ref:GoalRef,say:String="",limits:SurveyLimits=SurveyLimits())=open(ref,say,limits)
 private fun open(ref:GoalRef,prompt:String?,limits:SurveyLimits?){
  core.free()
  check(flush()){UNSAVED}
  check(core.key.isNotBlank()){"Chưa có API key"}
  check(ref.session==core.sid){"Mục tiêu thuộc phiên khác"}
  var g=core.goals.get(ref)?:error("Không thấy mục tiêu trong phiên này")
  if(limits!=null){
   val probe=Probe(limits,g.limits,core.goals.spent(ref),runLimit,core.goals.asked(ref),prompt.orEmpty().trim())
   if(g.state==GoalState.WAITING||g.state==GoalState.PAUSED)g=core.goals.move(ref,GoalState.READY,"")
   g.start(true);surveyed=null
   core.begin(g.request.take(300))
   core.job(true){loop(g,surveyPrompt(g,probe),probe)}
   return
  }
  g.start() // kiểm luật trước, chưa ghi
  val msg=(prompt?:g.request).trim();require(msg.isNotEmpty()){"Chưa có lời giao việc"}
  core.begin(msg)
  core.job(true){loop(g,msg)}
 }

 private fun loop(first:Goal,prompt:String,probe:Probe?=null){
  var g=first;var msg=prompt
  while(true){
   if(core.cancel){
    if(g.state==GoalState.READY)core.goals.move(g.ref,GoalState.PAUSED,STOPPED)
    return
   }
   val run=GoalRun(newId());run.probe=probe
   val n=core.goals.start(g.ref,run.id,g.version,probe!=null).n
   val at=SystemClock.elapsedRealtime()
   try{core.runPi(msg,run=run)}catch(e:Throwable){core.complain(e)}
   val ms=SystemClock.elapsedRealtime()-at
   val clean=sweep()
   val outcome=run.outcome?:if(core.cancel)Outcome.CANCELLED else Outcome.ERROR
   val result=RunResult(outcome,ms,run.tokens,(if(run.late)probe?.over?:"Hết thời gian chờ" else why(outcome)).let{if(probe==null)it else listOf(SURVEY,it).filter{x->x.isNotEmpty()}.joinToString(" · ")})
   val r=when{
    core.cancel->stop(GoalState.PAUSED,STOPPED)
    outcome==Outcome.CANCELLED->stop(GoalState.PAUSED,result.note)
    outcome!=Outcome.SETTLED->stop(GoalState.WAITING,result.note)
    !clean->stop(GoalState.WAITING,"Tiến trình của lượt trước chưa dừng")
    probe!=null->survey(GoalTurn(g,run.id,n,result),probe)
    else->review(GoalTurn(g,run.id,n,result))
   }
   val end=Ending(g.ref,run.id,result,r)
   g=try{save(end)}catch(e:Throwable){
    ending=end;retry(5_000)
    if(core.cancel)core.say("Lỗi · "+UNSAVED) // complain im lặng khi đang dừng
    error(UNSAVED)
   }
   val next=r.prompt?.trim()
   between()
   if(core.cancel)continue
   if(!auto||next.isNullOrEmpty()||g.state!=GoalState.READY)return
   msg=next
   core.keepAwake();core.begin(msg);core.config()
  }
 }
 private fun save(e:Ending):Goal{
  fun put()=core.goals.finish(e.ref,e.run,e.result,e.review.next,e.review.proofs)
  return try{put()}catch(x:android.database.SQLException){throw x}catch(x:Exception){
   // Nghiệm thu báo xong khi chưa đủ bằng chứng, hoặc bằng chứng sai phiên bản: không nhận gì, nhưng lượt vẫn phải đóng.
   core.complain(x);e.review=stop(GoalState.WAITING,"Kết quả nghiệm thu không hợp lệ");put()
  }
 }
 // Ghi lại kết quả còn nợ. true: không còn nợ gì.
 @Synchronized fun flush():Boolean{
  val e=ending?:return true
  return try{
   // Có thể đã ghi được, hoặc nơi khác đã đóng lượt này.
   if(core.goals.attempts(e.ref).any{it.run==e.run&&it.ended==null})save(e)
   ending=null;core.emit("toast","Đã lưu kết quả lượt của mục tiêu");true
  }catch(x:Throwable){false}
 }
 private fun retry(wait:Long){timer.postDelayed({thread{if(!flush())retry(minOf(wait*2,300_000))}},wait)}
 private fun review(t:GoalTurn):GoalReview{
  val judge=reviewer?:return stop(GoalState.WAITING,"Chưa có phần nghiệm thu")
  core.state("Đang nghiệm thu…")
  val r=try{judge.review(t){core.cancel}}catch(e:Throwable){core.complain(e);stop(GoalState.WAITING,"Phần nghiệm thu bị lỗi")}
  // Dừng giữa lúc nghiệm thu thì kết quả có thể dở dang, không nhận.
  return if(core.cancel)stop(GoalState.PAUSED,STOPPED) else r
 }
 // Không qua reviewer và không bao giờ tự chạy tiếp: luôn chờ anh.
 private fun survey(t:GoalTurn,probe:Probe):GoalReview{
  val s=try{core.conclude(t,probe){core.cancel}}catch(e:Throwable){core.complain(e);return stop(GoalState.WAITING,"Phần khảo sát bị lỗi")}
  surveyed=s;s.error?.let{core.say("Lỗi · $it")}
  return if(core.cancel)stop(GoalState.PAUSED,STOPPED) else stop(GoalState.WAITING,if(s.error!=null)"Đề xuất sau khảo sát không hợp lệ" else if(s.proposal==null)"Cần anh trả lời để chọn hướng làm" else "Có đề xuất chờ anh duyệt")
 }
 private fun stop(to:GoalState,why:String)=GoalReview(Checkpoint(to,"",why))
 // Câu cố định: lỗi của Pi có thể kèm lệnh hoặc bí mật nên không đưa vào kho.
 private fun why(o:Outcome)=when(o){
  Outcome.SETTLED->""
  Outcome.CANCELLED->if(core.cancel)STOPPED else "Pi tự hủy lượt"
  Outcome.ERROR->"Lượt bị lỗi"
  Outcome.LOST->"Mất kết nối với Pi"
  Outcome.NOT_STARTED->"Pi không khởi chạy lượt này"
  Outcome.INTERRUPTED->"App bị đóng giữa chừng"
 }
 private companion object{const val STOPPED="Anh đã dừng";const val UNSAVED="Chưa lưu được kết quả lượt của mục tiêu. Kiểm tra dung lượng trống, app sẽ tự ghi lại."}
}
