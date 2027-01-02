// Luật của mục tiêu, Kotlin thuần: biên dịch không có android.jar nên lỡ dùng Android là hỏng ngay.
import vn.pocketpi.lab.*
private val ref=GoalRef("pocket","g1")
private val limits=GoalLimits(5,600000,20000)
private fun spec(vararg c:Criterion,request:String="Làm báo cáo",l:GoalLimits=limits)=GoalSpec(request,c.toList(),l)
private fun proof(c:String,v:Verdict=Verdict.PASS,stale:Boolean=false)=Evidence(c,1,v,Judge.CHECK,"/work/a.xlsx","sha256:1","",  "r1",0,stale)
private fun no(why:String,f:()->Unit){val e=runCatching(f).exceptionOrNull();check(e is IllegalArgumentException||e is IllegalStateException){"Phải từ chối: $why, nhưng $e"}}
fun main(){
 val a=Criterion("","Tệp mở được");val b=Criterion("","Tổng khớp");val c=Criterion("","Đẹp",false)
 val g=newGoal(ref,spec(a,b,c),10)
 check(g.version==1&&g.state==GoalState.READY&&g.criteria.map{it.id}==listOf("c1","c2","c3"))
 no("yêu cầu trống"){newGoal(ref,spec(a,request=" "),0)}
 no("yêu cầu quá dài"){newGoal(ref,spec(a,request="x".repeat(8001)),0)}
 no("tiêu chí trống"){newGoal(ref,spec(Criterion("","")),0)}
 no("tự đặt ID"){newGoal(ref,spec(Criterion("c9","x")),0)}
 no("hạn mức 0"){newGoal(ref,spec(a,l=GoalLimits(0,1,null)),0)}
 no("phiên lạ"){newGoal(GoalRef("../x","g"),spec(a),0)}

 // Sửa: ID giữ nguyên, ID đã bỏ không dùng lại, yêu cầu gốc không mất
 val (c1,c2,c3)=g.criteria
 val e=g.edit(spec(c1,c2.copy(text="Tổng khớp tới đồng"),request="Làm báo cáo"),20)
 check(e.version==2&&e.criteria.map{it.id}==listOf("c1","c2")&&staleAfter(g,e)==setOf("c2","c3"))
 val f=e.edit(spec(c1,Criterion("","Mới")),30);check(f.criteria.last().id=="c4"&&f.version==3)
 val r=g.edit(spec(c1,c2,c3,request="Làm báo cáo quý 4"),20);check(r.original=="Làm báo cáo"&&staleAfter(g,r)==setOf("c1","c2","c3"))
 check(staleAfter(g,g.edit(spec(c1,c2,c3,l=limits.copy(rounds=9)),20)).isEmpty())
 no("ID đã bỏ"){f.edit(spec(c1,c2),40)}
 no("trùng ID"){g.edit(spec(c1,c1),40)}
 no("không đổi gì"){g.edit(g.spec,40)}

 // Chuyển trạng thái
 val run=g.start();check(run.state==GoalState.RUNNING)
 no("chạy hai lần"){run.start()}
 no("sửa khi đang chạy"){run.edit(spec(c1),40)}
 no("bỏ qua finish"){run.move(GoalState.PAUSED,"",emptyList())}
 no("vào RUNNING bằng move"){g.move(GoalState.RUNNING,"",emptyList())}
 no("không có tiêu chí bắt buộc"){newGoal(ref,spec(c),0).start()}
 val pause=g.move(GoalState.PAUSED,"anh bấm",emptyList());check(pause.reason=="anh bấm")
 no("tạm dừng mà chạy"){pause.start()};check(pause.move(GoalState.READY,"",emptyList()).start().state==GoalState.RUNNING)
 val dead=g.move(GoalState.CANCELLED,"",emptyList())
 no("hủy rồi mở lại"){dead.move(GoalState.READY,"",emptyList())};no("hủy rồi sửa"){dead.edit(spec(c1),40)}

 // Xong: đủ bằng chứng còn hiệu lực cho mọi tiêu chí bắt buộc, lấy kết quả mới nhất
 val ok=listOf(proof("c1"),proof("c2"))
 check(g.unmet(ok).isEmpty()&&g.unmet(ok+proof("c2",Verdict.FAIL)).map{it.id}==listOf("c2"))
 check(g.unmet(listOf(proof("c1"),proof("c2",stale=true))).map{it.id}==listOf("c2")&&g.unmet(listOf(proof("c1"),proof("c2",Verdict.UNKNOWN))).size==1)
 val done=Checkpoint(GoalState.DONE,"","")
 check(run.finish(Outcome.SETTLED,done,ok).state==GoalState.DONE)
 no("thiếu bằng chứng"){run.finish(Outcome.SETTLED,done,ok.take(1))}
 no("lượt lỗi mà xong"){run.finish(Outcome.ERROR,done,ok)}
 no("còn RUNNING sau lượt"){run.finish(Outcome.SETTLED,Checkpoint(GoalState.RUNNING,"",""),ok)}
 no("kết thúc lượt chưa mở"){g.finish(Outcome.SETTLED,done,ok)}
 val finished=run.finish(Outcome.SETTLED,done,ok);no("xong rồi chạy lại"){finished.start()}
 check(finished.edit(spec(c1,c2.copy(text="Khác")),50).state==GoalState.READY)

 check(finished.recheck(ok)==finished&&finished.recheck(ok+proof("c1",Verdict.UNKNOWN)).state==GoalState.READY&&pause.recheck(emptyList())==pause)

 // Che bí mật trước rồi mới cắt
 check(scrub("dùng KEY-1234 nhé",listOf("KEY-1234"))=="dùng *** nhé")
 check("MII" !in scrub("a -----BEGIN RSA PRIVATE KEY-----\nMIIabc\nMIIdef",emptyList()))
 check("abcdefghijklmnop" !in scrub("Bearer abcdefghijklmnop1234 github_pat_abcdefghijklmnop1234 sk-abcdefghijklmnop1234",emptyList()))
 check(scrub("task-abcdefghijklmnopqrstuv",emptyList())=="task-abcdefghijklmnopqrstuv")
 val cut=brief("x".repeat(NOTE-4)+"SECRET-123456",listOf("SECRET-123456"));check("SEC" !in cut&&cut.length<=NOTE)
 println("PASS luật mục tiêu")
}
