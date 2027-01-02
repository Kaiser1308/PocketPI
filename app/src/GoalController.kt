package vn.pocketpi.lab
import android.os.SystemClock
import java.util.UUID

// Điều phối lượt Pi cho mục tiêu, nằm ngoài vòng lặp của Pi.
// Cả mục tiêu chạy trong một job: Core được giữ suốt, lượt sau là một vòng lặp chứ không gọi lại launch,
// và Dừng bấm lúc nào cũng còn hiệu lực tới khi job kết thúc.

// Kết quả runPi trả về cho một lượt. outcome null: lượt hỏng trước khi nói chuyện được với Pi.
class GoalRun(val id:String){
 @Volatile var outcome:Outcome?=null
 @Volatile var late=false // quá 10 phút
 var tokens:Long?=null
}
// goal: mục tiêu lúc bắt đầu lượt, đang RUNNING trong kho. result.tokens null: Pi không cho thống kê.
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
 var newId:()->String={UUID.randomUUID().toString()}
 var between:()->Unit={} // test: chen vào giữa hai lượt

 // Gọi ở luồng giao diện, như send(). Ném lỗi thì chưa có gì chạy.
 fun start(ref:GoalRef,prompt:String?=null){
  core.free()
  check(core.key.isNotBlank()){"Chưa có API key"}
  check(ref.session==core.sid){"Mục tiêu thuộc phiên khác"}
  val g=core.goals.get(ref)?:error("Không thấy mục tiêu trong phiên này")
  g.start() // kiểm luật trước, chưa ghi
  val msg=(prompt?:g.request).trim();require(msg.isNotEmpty()){"Chưa có lời giao việc"}
  core.begin(msg)
  core.job(true){loop(g,msg)}
 }

 private fun loop(first:Goal,prompt:String){
  var g=first;var msg=prompt
  while(true){
   if(core.cancel){
    if(g.state==GoalState.READY)core.goals.move(g.ref,GoalState.PAUSED,STOPPED)
    return
   }
   val run=GoalRun(newId())
   val n=core.goals.start(g.ref,run.id,g.version).n
   val at=SystemClock.elapsedRealtime()
   try{core.runPi(msg,run=run)}catch(e:Throwable){core.complain(e)}
   val ms=SystemClock.elapsedRealtime()-at
   val clean=core.tidy(true)
   val outcome=run.outcome?:if(core.cancel)Outcome.CANCELLED else Outcome.ERROR
   val result=RunResult(outcome,ms,run.tokens,if(run.late)"Hết thời gian chờ" else why(outcome))
   val r=when{
    core.cancel->stop(GoalState.PAUSED,STOPPED)
    outcome==Outcome.CANCELLED->stop(GoalState.PAUSED,result.note)
    outcome!=Outcome.SETTLED->stop(GoalState.WAITING,result.note)
    !clean->stop(GoalState.WAITING,"Tiến trình của lượt trước chưa dừng")
    else->review(GoalTurn(g,run.id,n,result))
   }
   g=try{core.goals.finish(g.ref,run.id,result,r.next,r.proofs)}catch(e:Exception){
    // Nghiệm thu báo xong khi chưa đủ bằng chứng, hoặc bằng chứng sai phiên bản: không nhận gì, nhưng lượt vẫn phải đóng.
    core.complain(e);core.goals.finish(g.ref,run.id,result,stop(GoalState.WAITING,"Kết quả nghiệm thu không hợp lệ").next)
   }
   val next=r.prompt?.trim()
   between()
   if(core.cancel)continue
   if(!auto||next.isNullOrEmpty()||g.state!=GoalState.READY)return
   msg=next
   core.keepAwake();core.begin(msg);core.config()
  }
 }
 private fun review(t:GoalTurn):GoalReview{
  val judge=reviewer?:return stop(GoalState.WAITING,"Chưa có phần nghiệm thu")
  core.state("Đang nghiệm thu…")
  val r=try{judge.review(t){core.cancel}}catch(e:Throwable){core.complain(e);stop(GoalState.WAITING,"Phần nghiệm thu bị lỗi")}
  // Dừng giữa lúc nghiệm thu thì kết quả có thể dở dang, không nhận.
  return if(core.cancel)stop(GoalState.PAUSED,STOPPED) else r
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
 private companion object{const val STOPPED="Anh đã dừng"}
}
