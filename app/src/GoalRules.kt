package vn.pocketpi.lab

// Luật của mục tiêu: dữ liệu và chuyển trạng thái. Kotlin thuần, không Android, không ghi đĩa.
// Lưu trữ nằm ở GoalStore.kt, mọi thay đổi ở đó đều đi qua các hàm dưới đây.

// READY: chạy được lượt tiếp. WAITING: chờ anh quyết định. CANCELLED là hết, DONE chỉ mở lại khi anh sửa mục tiêu.
enum class GoalState{READY,RUNNING,WAITING,PAUSED,DONE,CANCELLED}
// Lượt kết thúc thế nào. LOST: mất pipe. NOT_STARTED: Pi nhận prompt nhưng không chạy. INTERRUPTED: app bị đóng giữa chừng.
enum class Outcome{SETTLED,CANCELLED,ERROR,LOST,NOT_STARTED,INTERRUPTED}
enum class Verdict{PASS,FAIL,UNKNOWN}
// Ai chấm: phép kiểm tra của app hoặc anh. Cố ý không có lựa chọn cho model.
enum class Judge{CHECK,USER}

const val NOTE=500
private val ID=Regex("[A-Za-z0-9_-]{1,64}")
fun goodId(s:String)=ID.matches(s)

// Mục tiêu thuộc về một phiên Pi. Sai phiên thì coi như không có.
data class GoalRef(val session:String,val id:String)
// id trống: tiêu chí mới, app tự đánh số. Số đã dùng không dùng lại.
data class Criterion(val id:String,val text:String,val required:Boolean=true)
// tokens null: không giới hạn token.
data class GoalLimits(val rounds:Int,val ms:Long,val tokens:Long?)
// Phần chỉ anh được đổi. Mỗi lần đổi là một phiên bản.
data class GoalSpec(val request:String,val criteria:List<Criterion>,val limits:GoalLimits)
data class Goal(val ref:GoalRef,val original:String,val spec:GoalSpec,val version:Int,val lastId:Int,val state:GoalState,val next:String,val reason:String,val created:Long,val updated:Long){
 val request get()=spec.request
 val criteria get()=spec.criteria
 val limits get()=spec.limits
}
// Chỗ để làm tiếp, ghi cùng lúc với kết quả lượt.
data class Checkpoint(val state:GoalState,val next:String,val reason:String)
// tokens null: chưa biết, khác với 0.
data class RunResult(val outcome:Outcome,val ms:Long,val tokens:Long?,val note:String="")
data class Attempt(val run:String,val n:Int,val version:Int,val started:Long,val ended:Long?,val outcome:Outcome?,val ms:Long?,val tokens:Long?,val note:String)
// unknown: số lượt chưa có thống kê token, kể cả lượt đang chạy.
data class Spent(val rounds:Int,val ms:Long,val tokens:Long,val unknown:Int)
// version: phiên bản mục tiêu lúc chấm. fingerprint: dấu của đúng tệp đã kiểm. Không đưa lệnh, log hay kết quả SSH vào note.
data class Proof(val criterion:String,val version:Int,val verdict:Verdict,val judge:Judge,val output:String,val fingerprint:String,val note:String)
data class Evidence(val criterion:String,val version:Int,val verdict:Verdict,val judge:Judge,val output:String,val fingerprint:String,val note:String,val run:String,val at:Long,val stale:Boolean)
data class Proposal(val id:Long,val version:Int,val request:String,val criteria:List<Criterion>,val why:String,val at:Long)

// Kiểm và đánh số tiêu chí. Trả về phần đã chuẩn hóa và số lớn nhất đã dùng.
private fun settle(s:GoalSpec,known:Set<String>,lastId:Int):Pair<GoalSpec,Int>{
 val request=s.request.trim();require(request.length in 1..8000){"Mục tiêu cần 1 tới 8000 ký tự"}
 require(s.criteria.size<=50){"Nhiều nhất 50 tiêu chí"}
 require(s.limits.rounds>0&&s.limits.ms>0&&(s.limits.tokens?:1)>0){"Hạn mức phải lớn hơn 0"}
 var n=lastId
 val list=s.criteria.map{c->
  val text=c.text.trim();require(text.length in 1..1000){"Tiêu chí cần 1 tới 1000 ký tự"}
  require(c.id.isEmpty()||c.id in known){"Không có tiêu chí ${c.id}"}
  c.copy(id=c.id.ifEmpty{"c${++n}"},text=text)
 }
 require(list.map{it.id}.distinct().size==list.size){"Trùng ID tiêu chí"}
 return GoalSpec(request,list,s.limits) to n
}
fun newGoal(ref:GoalRef,s:GoalSpec,now:Long):Goal{
 require(goodId(ref.session)&&goodId(ref.id)){"Sai phiên hoặc mã mục tiêu"}
 val (spec,n)=settle(s,emptySet(),0)
 return Goal(ref,spec.request,spec,1,n,GoalState.READY,"","",now,now)
}
// Chỉ gọi cho thao tác của anh. Model chỉ được đề xuất.
fun Goal.edit(s:GoalSpec,now:Long):Goal{
 check(state!=GoalState.RUNNING){"Dừng lượt đang chạy trước khi sửa"}
 check(state!=GoalState.CANCELLED){"Mục tiêu đã hủy"}
 val (spec,n)=settle(s,criteria.map{it.id}.toSet(),lastId)
 require(spec!=this.spec){"Chưa có gì thay đổi"}
 return copy(spec=spec,version=version+1,lastId=n,state=if(state==GoalState.DONE)GoalState.READY else state,updated=now)
}
// Tiêu chí có bằng chứng hết hiệu lực: đổi yêu cầu thì tất cả, không thì chỉ tiêu chí bị đổi hoặc bị bỏ.
fun staleAfter(old:Goal,new:Goal)=old.criteria.filter{old.request!=new.request||it !in new.criteria}.map{it.id}.toSet()
// Tiêu chí bắt buộc chưa đạt. Kết quả chấm sau cùng được tính, nên evidence phải theo thứ tự ghi.
fun Goal.unmet(evidence:List<Evidence>)=criteria.filter{c->c.required&&evidence.lastOrNull{it.criterion==c.id&&!it.stale}?.verdict!=Verdict.PASS}
// survey: lượt khảo sát chạy được khi chưa có tiêu chí, vì nó là nơi sinh ra đề xuất. Lượt làm việc thì không.
fun Goal.start(survey:Boolean=false):Goal{
 check(state==GoalState.READY){"Mục tiêu chưa sẵn sàng chạy: $state"}
 check(survey||criteria.any{it.required}){"Cần ít nhất một tiêu chí bắt buộc"}
 return copy(state=GoalState.RUNNING)
}
private fun Goal.enter(to:GoalState,evidence:List<Evidence>){
 if(to!=GoalState.DONE)return
 check(criteria.any{it.required}){"Cần ít nhất một tiêu chí bắt buộc"}
 val left=unmet(evidence);check(left.isEmpty()){"Chưa đạt: "+left.joinToString{it.id}}
}
// evidence gồm cả phần vừa chấm trong lượt này.
fun Goal.finish(outcome:Outcome,c:Checkpoint,evidence:List<Evidence>):Goal{
 check(state==GoalState.RUNNING){"Không có lượt đang chạy"}
 require(c.state!=GoalState.RUNNING){"Lượt đã kết thúc thì không còn RUNNING"}
 check(c.state!=GoalState.DONE||outcome==Outcome.SETTLED){"Lượt chưa xong trọn vẹn"}
 enter(c.state,evidence)
 return copy(state=c.state,next=c.next,reason=c.reason)
}
// Chấm lại sau khi đã xong mà không còn đạt thì mở lại.
fun Goal.recheck(evidence:List<Evidence>)=if(state==GoalState.DONE&&unmet(evidence).isNotEmpty())copy(state=GoalState.READY,reason="Chấm lại chưa đạt") else this
// Đổi trạng thái khi không có lượt nào chạy. Vào và ra RUNNING chỉ qua start và finish.
fun Goal.move(to:GoalState,why:String,evidence:List<Evidence>):Goal{
 val ok=when(state){
  GoalState.READY,GoalState.WAITING->to!=GoalState.RUNNING&&to!=state
  GoalState.PAUSED->to==GoalState.READY||to==GoalState.CANCELLED
  else->false
 }
 check(ok){"Không chuyển được từ $state sang $to"}
 enter(to,evidence)
 return copy(state=to,reason=why)
}

// Chữ không được vào DB: bí mật app đang giữ, khóa riêng và vài dạng token dễ nhận.
private val tokens=Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?(-----END [A-Z ]*PRIVATE KEY-----|\\z)|\\bBearer [A-Za-z0-9._~+/=-]{16,}|\\bgithub_pat_[A-Za-z0-9_]{16,}|\\bgh[a-z]_[A-Za-z0-9]{16,}|\\bsk-[A-Za-z0-9_-]{16,}")
fun scrub(s:String,secrets:List<String>)=tokens.replace(secrets.sortedByDescending{it.length}.fold(s){t,x->if(x.isEmpty())t else t.replace(x,"***")},"***")
// Che trước rồi mới cắt, không thì nửa đầu của khóa còn lại ở chỗ cắt.
fun brief(s:String,secrets:List<String>)=scrub(s,secrets).trim().take(NOTE)
