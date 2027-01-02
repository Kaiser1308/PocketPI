package vn.pocketpi.lab
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.*
import java.util.UUID
import org.json.*

// Mục tiêu, lần thử, bằng chứng và đề xuất, lưu trong databases/goals.db: ngoài Debian nên không vào kho ghi chú hay .pp4.
// Không có gì ở đây khởi động Linux. Mở lại không tự đổi trạng thái: lượt dở còn RUNNING tới khi có người gọi finish.
// create, edit, accept, reject chỉ dành cho thao tác của anh. Thứ model viết ra chỉ được đi qua propose.
// Chỉ dùng SQL có từ SQLite 3.22 (Android 9).
class GoalStore(c:Context,private val now:()->Long=System::currentTimeMillis,private val secrets:()->List<String>):SQLiteOpenHelper(c,"goals.db",null,1){
 override fun onConfigure(db:SQLiteDatabase)=db.setForeignKeyConstraintsEnabled(true)
 override fun onCreate(db:SQLiteDatabase)=listOf(
  "CREATE TABLE goal(id TEXT PRIMARY KEY,session TEXT NOT NULL,version INTEGER NOT NULL,last_id INTEGER NOT NULL,state TEXT NOT NULL,next TEXT NOT NULL,reason TEXT NOT NULL,created INTEGER NOT NULL,updated INTEGER NOT NULL)",
  "CREATE INDEX goal_session ON goal(session,updated)",
  "CREATE TABLE goal_version(goal TEXT NOT NULL REFERENCES goal(id),version INTEGER NOT NULL,request TEXT NOT NULL,criteria TEXT NOT NULL,rounds INTEGER NOT NULL,ms INTEGER NOT NULL,tokens INTEGER,at INTEGER NOT NULL,PRIMARY KEY(goal,version))",
  "CREATE TABLE attempt(run TEXT PRIMARY KEY,goal TEXT NOT NULL,n INTEGER NOT NULL,version INTEGER NOT NULL,started INTEGER NOT NULL,ended INTEGER,outcome TEXT,ms INTEGER,tokens INTEGER,note TEXT NOT NULL DEFAULT '',UNIQUE(goal,n),FOREIGN KEY(goal,version) REFERENCES goal_version(goal,version))",
  "CREATE UNIQUE INDEX one_open ON attempt(goal) WHERE ended IS NULL",
  "CREATE TABLE evidence(id INTEGER PRIMARY KEY,goal TEXT NOT NULL,run TEXT NOT NULL REFERENCES attempt(run),criterion TEXT NOT NULL,version INTEGER NOT NULL,verdict TEXT NOT NULL,judge TEXT NOT NULL,output TEXT NOT NULL,fingerprint TEXT NOT NULL,note TEXT NOT NULL,at INTEGER NOT NULL,stale INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(goal,version) REFERENCES goal_version(goal,version))",
  "CREATE INDEX evidence_goal ON evidence(goal)",
  "CREATE TABLE proposal(id INTEGER PRIMARY KEY,goal TEXT NOT NULL,version INTEGER NOT NULL,request TEXT NOT NULL,criteria TEXT NOT NULL,why TEXT NOT NULL,at INTEGER NOT NULL,status TEXT NOT NULL,FOREIGN KEY(goal,version) REFERENCES goal_version(goal,version))",
  "CREATE INDEX proposal_goal ON proposal(goal)").forEach(db::execSQL)
 override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int)=error("Chưa có bước nâng cấp từ bản $old")

 // Đọc nhiều bảng cũng đi qua đây để thấy cùng một thời điểm.
 private fun <T> tx(f:SQLiteDatabase.()->T):T{
  val db=writableDatabase;db.beginTransaction()
  try{return db.f().also{db.setTransactionSuccessful()}}finally{db.endTransaction()}
 }

 // ── Đọc ──
 fun list(session:String):List<Goal> =tx{rows("SELECT id FROM goal WHERE session=? ORDER BY updated DESC,rowid DESC",session){it.getString(0)}.map{need(GoalRef(session,it))}}
 fun get(r:GoalRef):Goal?=tx{find(r)}
 fun version(r:GoalRef,n:Int):GoalSpec?=tx{find(r)?.let{spec(r.id,n)}}
 fun attempts(r:GoalRef):List<Attempt> =tx{if(find(r)==null)emptyList() else rows("SELECT run,n,version,started,ended,outcome,ms,tokens,note FROM attempt WHERE goal=? ORDER BY n",r.id){
  Attempt(it.getString(0),it.getInt(1),it.getInt(2),it.getLong(3),it.long(4),if(it.isNull(5))null else Outcome.valueOf(it.getString(5)),it.long(6),it.long(7),it.getString(8))}}
 // Theo thứ tự ghi, gồm cả phần đã hết hiệu lực.
 fun evidence(r:GoalRef):List<Evidence> =tx{if(find(r)==null)emptyList() else proofs(r)}
 // Đề xuất còn chờ anh. Đề xuất viết cho bản cũ tự rơi khỏi danh sách.
 fun proposals(r:GoalRef):List<Proposal> =tx{find(r)?.let{g->rows("SELECT id,version,request,criteria,why,at FROM proposal WHERE goal=? AND version=? AND status='PENDING' ORDER BY id",r.id,"${g.version}"){
  Proposal(it.getLong(0),it.getInt(1),it.getString(2),criteria(it.getString(3)),it.getString(4),it.getLong(5))}}?:emptyList()}
 // Cộng dồn mọi lượt, kể cả qua các lần mở lại app.
 fun spent(r:GoalRef):Spent=tx{need(r);rows("SELECT COUNT(*),IFNULL(SUM(ms),0),IFNULL(SUM(tokens),0),COUNT(*)-COUNT(tokens) FROM attempt WHERE goal=?",r.id){Spent(it.getInt(0),it.getLong(1),it.getLong(2),it.getInt(3))}.single()}

 // Yêu cầu của anh trước khi được nối thêm phần đề xuất, lần theo các bản đã lưu chứ không dò chữ. Bản anh tự sửa thì là nguyên bản đó.
 fun asked(r:GoalRef):String=tx{
  val g=need(r);var v=g.version;var s=g.request
  while(true){
   v=rows("SELECT MAX(version) FROM proposal WHERE goal=? AND version<? AND request=? AND status<>'REJECTED'",r.id,"$v",s){if(it.isNull(0))null else it.getInt(0)}.single()?:break
   s=spec(r.id,v)!!.request
  }
  s
 }

 // ── Chỉ dành cho thao tác của anh ──
 fun create(session:String,s:GoalSpec):Goal{
  typed(s)
  return tx{
   val at=now();val g=newGoal(GoalRef(session,UUID.randomUUID().toString()),s,at)
   insertOrThrow("goal",null,values("id" to g.ref.id,"session" to session,"created" to at,*head(g)))
   addVersion(g,at);g
  }
 }
 // base: phiên bản anh đang nhìn thấy lúc sửa.
 fun edit(r:GoalRef,base:Int,s:GoalSpec):Goal{typed(s);return tx{change(need(r,base),s)}}
 // Nhận đề xuất là một lần sửa của anh. Hạn mức giữ nguyên vì đề xuất không đụng tới được.
 fun accept(r:GoalRef,proposal:Long):Goal=tx{
  val g=need(r);val p=proposals(r).find{it.id==proposal}?:error("Đề xuất không còn hiệu lực")
  decide(p.id,"ACCEPTED");change(g,GoalSpec(p.request,p.criteria,g.limits))
 }
 fun reject(r:GoalRef,proposal:Long)=tx{check(proposals(r).any{it.id==proposal}){"Đề xuất không còn hiệu lực"};decide(proposal,"REJECTED")}

 // ── App gọi khi điều phối ──
 // Thứ model viết ra. Không đổi mục tiêu, chỉ nằm chờ anh.
 // replace: đề xuất này thay mọi đề xuất đang chờ, để anh không duyệt nhầm bản cũ.
 fun propose(r:GoalRef,base:Int,request:String,criteria:List<Criterion>,why:String,replace:Boolean=false):Long{
  val hide=secrets()
  return tx{
   val g=need(r,base);val s=GoalSpec(scrub(request,hide),criteria.map{it.copy(text=scrub(it.text,hide))},g.limits)
   checkSpec(g,s)
   if(replace)update("proposal",values("status" to "REPLACED"),"goal=? AND status='PENDING'",arrayOf(r.id))
   insertOrThrow("proposal",null,values("goal" to r.id,"version" to base,"request" to s.request,"criteria" to json(s.criteria),"why" to brief(why,hide),"at" to now(),"status" to "PENDING"))
  }
 }
 // Ghi trước khi gọi Pi, để app bị đóng giữa chừng thì vẫn biết có lượt dở. runId không dùng lại được.
 fun start(r:GoalRef,run:String,version:Int,survey:Boolean=false):Attempt{
  require(goodId(run)){"Sai runId"}
  return tx{
   val g=need(r,version).start(survey);val at=now();val n=rows("SELECT IFNULL(MAX(n),0)+1 FROM attempt WHERE goal=?",r.id){it.getInt(0)}.single()
   insertOrThrow("attempt",null,values("run" to run,"goal" to r.id,"n" to n,"version" to version,"started" to at))
   save(g.copy(updated=at));Attempt(run,n,version,at,null,null,null,null,"")
  }
 }
 // Kết quả lượt, bằng chứng và checkpoint: được cả hoặc không gì cả.
 fun finish(r:GoalRef,run:String,result:RunResult,next:Checkpoint,proofs:List<Proof> =emptyList()):Goal{
  val hide=secrets();require(result.ms>=0&&(result.tokens?:0)>=0){"Sai thống kê lượt"}
  return tx{
   val g=need(r);val at=now()
   val n=update("attempt",values("ended" to at,"outcome" to result.outcome.name,"ms" to result.ms,"tokens" to result.tokens,"note" to brief(result.note,hide)),"run=? AND goal=? AND ended IS NULL",arrayOf(run,r.id))
   check(n==1){"Lượt này không còn chạy"}
   proofs.forEach{addProof(g,run,it,at,hide)}
   g.finish(result.outcome,next.copy(next=brief(next.next,hide),reason=brief(next.reason,hide)),proofs(r)).copy(updated=at).also{save(it)}
  }
 }
 // Chấm lại khi không có lượt nào chạy: anh tự đánh giá, hoặc kiểm tra đầu ra của lượt bị ngắt. run là lượt đã tạo ra đầu ra.
 fun addEvidence(r:GoalRef,run:String,p:Proof):Goal{
  val hide=secrets()
  return tx{
   val g=need(r);check(g.state!=GoalState.RUNNING){"Lượt đang chạy thì chấm trong finish"}
   val at=now();addProof(g,run,p,at,hide);g.recheck(proofs(r)).copy(updated=at).also{save(it)}
  }
 }
 // Tạm dừng, tiếp tục, hủy, chờ anh, hoặc xong khi đủ bằng chứng.
 fun move(r:GoalRef,to:GoalState,why:String):Goal{
  val hide=secrets();return tx{need(r).move(to,brief(why,hide),proofs(r)).copy(updated=now()).also{save(it)}}
 }

 // ── Bên trong giao dịch ──
 private fun typed(s:GoalSpec){val hide=secrets();require((s.criteria.map{it.text}+s.request).all{scrub(it,hide)==it}){"Có key hoặc mật khẩu trong mục tiêu. Bỏ ra rồi lưu lại."}}
 // Đề xuất phải nhận được: kiểm luôn lúc ghi, kể cả khi mục tiêu đang chạy.
 private fun checkSpec(g:Goal,s:GoalSpec){g.copy(state=if(g.state==GoalState.RUNNING)GoalState.READY else g.state).edit(s,0)}
 private fun SQLiteDatabase.change(g:Goal,s:GoalSpec):Goal{
  val at=now();val e=g.edit(s,at);addVersion(e,at)
  staleAfter(g,e).forEach{update("evidence",values("stale" to 1),"goal=? AND criterion=? AND stale=0",arrayOf(g.ref.id,it))}
  save(e);return e
 }
 private fun SQLiteDatabase.decide(id:Long,status:String){check(update("proposal",values("status" to status),"id=? AND status='PENDING'",arrayOf("$id"))==1)}
 private fun SQLiteDatabase.addProof(g:Goal,run:String,p:Proof,at:Long,hide:List<String>){
  require(p.version==g.version){"Bằng chứng của phiên bản ${p.version}, mục tiêu đang ở ${g.version}"}
  require(g.criteria.any{it.id==p.criterion}){"Không có tiêu chí ${p.criterion}"}
  require(rows("SELECT 1 FROM attempt WHERE run=? AND goal=?",run,g.ref.id){1}.isNotEmpty()){"Lượt không thuộc mục tiêu này"}
  val output=scrub(p.output,hide);require(output.length<=1000&&p.fingerprint.length<=200){"Đường dẫn hoặc dấu tệp quá dài"}
  insertOrThrow("evidence",null,values("goal" to g.ref.id,"run" to run,"criterion" to p.criterion,"version" to p.version,"verdict" to p.verdict.name,"judge" to p.judge.name,"output" to output,"fingerprint" to scrub(p.fingerprint,hide),"note" to brief(p.note,hide),"at" to at))
 }
 private fun SQLiteDatabase.addVersion(g:Goal,at:Long)=insertOrThrow("goal_version",null,values("goal" to g.ref.id,"version" to g.version,"request" to g.request,"criteria" to json(g.criteria),"rounds" to g.limits.rounds,"ms" to g.limits.ms,"tokens" to g.limits.tokens,"at" to at))
 private fun head(g:Goal)=arrayOf<Pair<String,Any?>>("version" to g.version,"last_id" to g.lastId,"state" to g.state.name,"next" to g.next,"reason" to g.reason,"updated" to g.updated)
 private fun SQLiteDatabase.save(g:Goal)=check(update("goal",values(*head(g)),"id=? AND session=?",arrayOf(g.ref.id,g.ref.session))==1)
 private fun SQLiteDatabase.find(r:GoalRef):Goal?=rows("SELECT version,last_id,state,next,reason,created,updated FROM goal WHERE id=? AND session=?",r.id,r.session){
  val v=it.getInt(0);Goal(r,spec(r.id,1)!!.request,spec(r.id,v)!!,v,it.getInt(1),GoalState.valueOf(it.getString(2)),it.getString(3),it.getString(4),it.getLong(5),it.getLong(6))}.singleOrNull()
 private fun SQLiteDatabase.need(r:GoalRef,version:Int?=null):Goal{
  val g=find(r)?:error("Không thấy mục tiêu trong phiên này")
  check(version==null||version==g.version){"Mục tiêu đã đổi sang phiên bản ${g.version}. Xem lại rồi thử tiếp."}
  return g
 }
 private fun SQLiteDatabase.spec(id:String,n:Int)=rows("SELECT request,criteria,rounds,ms,tokens FROM goal_version WHERE goal=? AND version=?",id,"$n"){GoalSpec(it.getString(0),criteria(it.getString(1)),GoalLimits(it.getInt(2),it.getLong(3),it.long(4)))}.singleOrNull()
 private fun SQLiteDatabase.proofs(r:GoalRef)=rows("SELECT criterion,version,verdict,judge,output,fingerprint,note,run,at,stale FROM evidence WHERE goal=? ORDER BY id",r.id){
  Evidence(it.getString(0),it.getInt(1),Verdict.valueOf(it.getString(2)),Judge.valueOf(it.getString(3)),it.getString(4),it.getString(5),it.getString(6),it.getString(7),it.getLong(8),it.getInt(9)==1)}
 private fun <T> SQLiteDatabase.rows(sql:String,vararg a:String,f:(Cursor)->T):List<T> =rawQuery(sql,a).use{c->buildList{while(c.moveToNext())add(f(c))}}
 private fun Cursor.long(i:Int)=if(isNull(i))null else getLong(i)
 private fun json(l:List<Criterion>)=JSONArray(l.map{obj("id" to it.id,"text" to it.text,"required" to it.required)}).toString()
 private fun criteria(s:String)=JSONArray(s).let{a->List(a.length()){i->a.getJSONObject(i).let{Criterion(it.getString("id"),it.getString("text"),it.getBoolean("required"))}}}
 private fun values(vararg p:Pair<String,Any?>)=ContentValues().apply{p.forEach{(k,v)->when(v){null->putNull(k);is Int->put(k,v);is Long->put(k,v);else->put(k,v as String)}}}
}
