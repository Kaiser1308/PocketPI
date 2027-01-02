package vn.pocketpi.lab

// Hai đường duy nhất nên dùng để đưa mục tiêu tới DONE. Cả hai chấm lại mọi tiêu chí trên bản hiện tại rồi mới ghi,
// vì store chỉ nhìn kết quả ghi sau cùng, không biết bằng chứng cũ thuộc bản tệp nào.
// Đọc và băm tệp nên đừng gọi trên luồng giao diện.

// Kết thúc lượt đang chạy. next dùng khi chưa xong; có xong hay không do bộ chấm quyết định.
fun GoalStore.conclude(c:GoalCheck,r:GoalRef,run:String,result:RunResult,plan:Plan,next:Checkpoint,readings:List<Reading> =emptyList()):Pair<Goal,GoalReport>{
 require(next.state!=GoalState.DONE){"DONE do bộ chấm quyết định"}
 val g=get(r)?:error("Không thấy mục tiêu trong phiên này")
 val report=c.verify(c.judge(g,run,attempts(r),evidence(r),plan,readings))
 val end=if(report.done&&result.outcome==Outcome.SETTLED)Checkpoint(GoalState.DONE,"","Mọi tiêu chí bắt buộc đã đạt") else next
 return finish(r,run,result,end,report.proofs) to report
}
// Chấm lại khi không có lượt nào chạy, ví dụ sau khi anh đánh giá xong hoặc tệp bị sửa.
// readings: đúng những quan sát của lượt này mà anh đã xem. Thiếu thì tiêu chí dựa vào quan sát về lại chưa đủ bằng chứng;
// đọc mới thì đánh giá của anh cho tiêu chí đó phải hỏi lại.
fun GoalStore.confirm(c:GoalCheck,r:GoalRef,plan:Plan,readings:List<Reading>):Pair<Goal,GoalReport>{
 val g=get(r)?:error("Không thấy mục tiêu trong phiên này");check(g.state!=GoalState.RUNNING){"Lượt đang chạy thì dùng conclude"}
 val tries=attempts(r);val run=tries.lastOrNull()?.run?:error("Chưa có lượt nào để chấm")
 val report=c.verify(c.judge(g,run,tries,evidence(r),plan,readings))
 report.proofs.forEach{addEvidence(r,run,it)}
 val now=get(r)!!
 return (if(report.done&&now.state in listOf(GoalState.READY,GoalState.WAITING))move(r,GoalState.DONE,"Mọi tiêu chí bắt buộc đã đạt") else now) to report
}
// Chỉ gọi từ thao tác của anh, với đúng kết quả anh đang nhìn thấy. Ghi xong thì gọi confirm để chốt.
fun GoalStore.answer(r:GoalRef,f:Finding,ok:Boolean,why:String=""):Goal{
 check(attempts(r).lastOrNull()?.run==f.run){"Đã có lượt mới hơn, xem lại kết quả mới"}
 return addEvidence(r,f.run,f.answer(ok,why))
}
