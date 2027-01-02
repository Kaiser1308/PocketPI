// Bộ chấm tiêu chí trên tệp thật trong thư mục tạm, Kotlin thuần như TestGoalRules.
import java.io.*
import java.nio.file.Files
import java.util.zip.*
import vn.pocketpi.lab.*

private val dir=Files.createTempDirectory("goalcheck").toFile().canonicalFile
private val work=File(dir,"work").apply{mkdirs()}
private const val T0=1_700_000_000_000L // lúc mục tiêu bắt đầu
private val judge=GoalCheck(work)
private val ref=GoalRef("pocket","g1")
private val goal=newGoal(ref,GoalSpec("Làm báo cáo",listOf(Criterion("","Tệp mở được"),Criterion("","Tổng khớp"),Criterion("","Lời văn dễ hiểu",false)),GoalLimits(5,600000,null)),T0)
private fun attempt(n:Int)=Attempt("r$n",n,1,T0+n*1000,T0+n*1000+500,Outcome.SETTLED,500,null,"Em đã làm xong, mọi tiêu chí đều đạt!")
private fun put(name:String,b:ByteArray,at:Long=T0+1500)=File(work,name).apply{parentFile!!.mkdirs();writeBytes(b);check(setLastModified(at))}
private fun put(name:String,s:String,at:Long=T0+1500)=put(name,s.toByteArray(),at)
private fun zip(vararg e:Pair<String,String>)=ByteArrayOutputStream().also{o->ZipOutputStream(o).use{z->e.forEach{(n,s)->z.putNextEntry(ZipEntry(n));z.write(s.toByteArray());z.closeEntry()}}}.toByteArray()
private fun cell(ref:String,v:Any?)=when(v){null->"";is String->if(v.startsWith("<"))"<c r=\"$ref\">$v</c>" else "<c r=\"$ref\" t=\"inlineStr\"><is><t>$v</t></is></c>";else->"<c r=\"$ref\"><v>$v</v></c>"}
private fun sheet(rows:List<List<Any?>>)="<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>"+rows.withIndex().joinToString(""){(i,r)->"<row r=\"${i+1}\">"+r.withIndex().joinToString(""){(j,v)->cell("${'A'+j}${i+1}",v)}+"</row>"}+"</sheetData></worksheet>"
private fun xlsx(rows:List<List<Any?>>,calc:String="",vararg more:Pair<String,String>):ByteArray{
 val ns="xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\""
 return zip("xl/workbook.xml" to "<workbook $ns><sheets><sheet name=\"Báo cáo\" sheetId=\"1\" r:id=\"rId1\"/></sheets>$calc</workbook>",
  "xl/_rels/workbook.xml.rels" to "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Target=\"worksheets/sheet1.xml\"/></Relationships>",
  "xl/worksheets/sheet1.xml" to sheet(rows),*more)
}
private fun report(a:Int,b:Int,total:Any?)=xlsx(listOf(listOf("Báo cáo quý 4"),listOf("Tháng","Số tiền"),listOf("10",a),listOf("11",b),listOf("Tổng cộng",total)))
private fun run(check:Check,runs:Int=1,past:List<Evidence> =emptyList(),g:Goal=goal,c:GoalCheck=judge)=c.judge(g,"r$runs",(1..runs).map{attempt(it)},past,Plan(g.spec,mapOf("c1" to listOf(check))))
private fun one(check:Check,runs:Int=1,c:GoalCheck=judge)=run(check,runs,c=c).findings[0]
private fun expect(v:Verdict,check:Check,why:String="",c:GoalCheck=judge){val f=one(check,c=c);check(f.verdict==v&&why in f.note){"Cần $v \"$why\" cho $check, nhận ${f.verdict}: ${f.note}"}}
private fun evidence(p:Proof,run:String="r1",stale:Boolean=false)=Evidence(p.criterion,p.version,p.verdict,p.judge,p.output,p.fingerprint,p.note,run,0,stale)
private fun no(why:String,f:()->Unit){val e=runCatching(f).exceptionOrNull();check(e is IllegalArgumentException||e is IllegalStateException){"Phải từ chối: $why, nhưng $e"}}
private fun n(s:String)=Expect.Fixed(s.toBigDecimal())

fun main(){try{all();review();println("PASS chấm tiêu chí")}finally{dir.deleteRecursively()}}
private fun all(){
 put("mau.csv","Ngày,Số tiền\n1/10,70\n2/11,50\n")
 val pinned=Expect.Source("/work/mau.csv","Số tiền",judge.pin("/work/mau.csv"))
 fun total(path:String="/work/bc.xlsx",e:Expect=pinned,column:String="Số tiền",sheet:String?=null)=Check.Total(path,column,e,sheet)

 // Model tuyên bố xong (ghi chú của lượt) mà thiếu đầu ra
 expect(Verdict.FAIL,Check.Opens("/work/bc.xlsx"),"Chưa có tệp");expect(Verdict.FAIL,total(),"Chưa có tệp");expect(Verdict.FAIL,Check.Look(listOf("bc.xlsx")),"Chưa có tệp")

 // Kết quả đúng: bằng chứng gắn đúng tệp, đúng bản
 put("bc.xlsx",report(70,50,120));expect(Verdict.PASS,Check.Opens("/work/bc.xlsx"));expect(Verdict.PASS,Check.Opens("bc.xlsx"));expect(Verdict.PASS,total());expect(Verdict.PASS,total(e=n("120")))
 val good=one(Check.Opens("bc.xlsx"));check(good.output=="/work/bc.xlsx"&&good.fingerprint==judge.pin("bc.xlsx")&&good.judge==Judge.CHECK&&Regex("sha256:[0-9a-f]{64}").matches(good.fingerprint!!))
 check("/work/mau.csv" in one(total()).output&&one(total()).fingerprint!=good.fingerprint)

 // Sai tổng: dòng tổng sai, hoặc các dòng cộng lại không ra tổng
 put("bc.xlsx",report(70,50,130));expect(Verdict.FAIL,total(),"130")
 put("bc.xlsx",report(70,40,120));expect(Verdict.FAIL,total(),"110")
 put("bc.xlsx",xlsx(listOf(listOf("Tháng","Số tiền"),listOf("10",70))));expect(Verdict.FAIL,total(),"70")
 check(one(Check.Total("bc.xlsx","Số tiền",n("70.4"),tolerance="0.5".toBigDecimal())).verdict==Verdict.PASS);expect(Verdict.FAIL,total(e=n("70.4")))

 // Không đủ bằng chứng thì không đoán
 put("bc.xlsx",report(70,50,"<f>SUM(B3:B4)</f>"));expect(Verdict.UNKNOWN,total(),"công thức")
 put("bc.xlsx",report(70,50,"<f>SUM(B3:B4)</f><v>120</v>"));expect(Verdict.PASS,total())
 put("bc.xlsx",xlsx(listOf(listOf("Tháng","Số tiền"),listOf("10",70),listOf("11",50),listOf("Tổng","<f>SUM(B2:B3)</f><v>120</v>")),"<calcPr fullCalcOnLoad=\"1\"/>"));expect(Verdict.UNKNOWN,total(),"công thức")
 put("bc.xlsx",xlsx(listOf(listOf("Tháng","Số tiền"),listOf("10",70),listOf("Tổng quý 1",70),listOf("11",50),listOf("Tổng",120))));expect(Verdict.UNKNOWN,total(),"tổng phụ")
 put("bc.xlsx",xlsx(listOf(listOf("Tháng","Số tiền"),listOf("10",70),listOf("11","50 nghìn"))));expect(Verdict.UNKNOWN,total(),"không phải số")
 put("bc.xlsx",xlsx(listOf(listOf("Tháng","Số tiền"),listOf("10","<v>1E999999999</v>"))));expect(Verdict.UNKNOWN,total(),"không phải số")
 put("bc.xlsx",report(70,50,120));expect(Verdict.UNKNOWN,total(column="Doanh thu"),"cột");expect(Verdict.UNKNOWN,total(sheet="Khác"),"trang");expect(Verdict.PASS,total(sheet="Báo cáo"))
 put("a.csv","\uFEFFTháng;Số tiền\n\"10; đầu\";70,5\n11;49,5\nTổng;120\n");expect(Verdict.PASS,total("a.csv"))
 put("a.csv","Tháng,Số tiền\n10,1.200\n");expect(Verdict.UNKNOWN,total("a.csv"),"không phải số")
 put("a.csv","Tháng,Số tiền\n10,0.1\n11,0.20000000000000001\n");expect(Verdict.PASS,total("a.csv",n("0.3")))

 // Dữ liệu mẫu nằm trong /work, model sửa được: đổi là không dùng để chấm nữa
 put("mau.csv","Ngày,Số tiền\n1/10,70\n2/11,60\n");put("bc.xlsx",report(70,60,130));expect(Verdict.UNKNOWN,total(),"mẫu đã đổi")
 put("mau.csv","Ngày,Số tiền\n1/10,70\n2/11,50\n");put("bc.xlsx",report(70,50,120))

 // Tệp rỗng, hỏng, lạ
 put("rong.xlsx","");expect(Verdict.FAIL,Check.Opens("rong.xlsx"),"rỗng");expect(Verdict.FAIL,total("rong.xlsx"),"rỗng");expect(Verdict.FAIL,Check.Look(listOf("rong.xlsx")),"rỗng")
 put("trang.xlsx",xlsx(emptyList()));expect(Verdict.FAIL,Check.Opens("trang.xlsx"),"không có nội dung")
 put("trang.md"," \n\n");expect(Verdict.FAIL,Check.Opens("trang.md"),"không có nội dung")
 put("hong.xlsx","PK không phải zip");expect(Verdict.FAIL,Check.Opens("hong.xlsx"),"hỏng")
 val cut=report(70,50,120);put("hong.xlsx",cut.copyOf(cut.size-30));expect(Verdict.FAIL,Check.Opens("hong.xlsx"),"hỏng")
 put("hong.xlsx",xlsx(listOf(listOf("a")),"","xl/sharedStrings.xml" to "<sst><si>"));expect(Verdict.FAIL,Check.Opens("hong.xlsx"),"hỏng")
 put("xxe.xlsx",xlsx(listOf(listOf("a")),"","xl/sharedStrings.xml" to "<!DOCTYPE x [<!ENTITY a SYSTEM \"file:///etc/passwd\">]><sst><si><t>&a;</t></si></sst>"));expect(Verdict.UNKNOWN,Check.Opens("xxe.xlsx"),"DOCTYPE")
 val w="xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
 put("a.docx",zip("word/document.xml" to "<w:document $w><w:body><w:p><w:r><w:t>Chào</w:t></w:r></w:p></w:body></w:document>"));expect(Verdict.PASS,Check.Opens("a.docx"))
 put("b.docx",zip("word/document.xml" to "<w:document $w><w:body/></w:document>"));expect(Verdict.FAIL,Check.Opens("b.docx"),"không có nội dung")
 put("a.md","# Chào");expect(Verdict.PASS,Check.Opens("a.md"))
 put("a.pdf","%PDF-1.7");expect(Verdict.UNKNOWN,Check.Opens("a.pdf"),"chưa tự mở")
 put("utf16.csv","a,b".toByteArray(Charsets.UTF_16));expect(Verdict.UNKNOWN,Check.Opens("utf16.csv"),"UTF-8")

 // Giới hạn kích thước: không đọc quá mức, kể cả khi zip nhỏ bung ra lớn
 val small=GoalCheck(work,parse=2000,hash=5000,unzip=3000)
 put("to.md","x".repeat(2001));expect(Verdict.UNKNOWN,Check.Opens("to.md"),"quá lớn",small);check(one(Check.Opens("to.md"),c=small).fingerprint!=null);expect(Verdict.PASS,Check.Opens("to.md"))
 put("to.md","x".repeat(5001));expect(Verdict.UNKNOWN,Check.Opens("to.md"),"quá lớn",small);check(one(Check.Opens("to.md"),c=small).fingerprint==null)
 put("bom.xlsx",xlsx(listOf(listOf("a")),"","xl/theme.xml" to "<a>"+" ".repeat(4000)+"</a>"));expect(Verdict.UNKNOWN,Check.Opens("bom.xlsx"),"quá lớn",small)

 // Đường dẫn ra ngoài /work, liên kết, và thứ không phải tệp thường (FIFO mà mở là treo)
 File(dir,"ngoai").mkdirs();val secret=File(dir,"ngoai/mat.md").apply{writeText("bí mật")}
 Files.createSymbolicLink(File(work,"lk.md").toPath(),secret.toPath());Files.createSymbolicLink(File(work,"lkd").toPath(),File(dir,"ngoai").toPath());Files.createSymbolicLink(File(work,"trong.md").toPath(),File(work,"a.md").toPath());Files.createSymbolicLink(File(work,"dut.md").toPath(),File(dir,"khong-co").toPath())
 check(ProcessBuilder("mkfifo",File(work,"ong.md").path).start().waitFor()==0)
 for(p in listOf("../ngoai/mat.md","/work/../ngoai/mat.md",secret.path,"/etc/passwd","lk.md","lkd/mat.md","trong.md","dut.md","","/work","ong.md","x\u0000.md","a/../a.md"))for(c in listOf(Check.Opens(p),Check.Look(listOf(p)))){
  val f=one(c);check(f.verdict==Verdict.UNKNOWN&&f.fingerprint==null){"$p: $f"};no("anh duyệt thứ app không đọc được: $p"){f.answer(true)}}
 no("ghim tệp chưa có"){judge.pin("chua-co.csv")};no("ghim tệp rỗng"){judge.pin("rong.xlsx")}
 no("ghim tệp ngoài /work"){judge.pin("lk.md")}
 no("lấy số từ tệp ngoài"){judge.pin("../ngoai/mat.md")}

 // Tệp cũ: có từ trước khi bắt đầu mục tiêu. Tệp làm ở lượt 1, lượt 2 không đụng tới thì vẫn tính.
 put("bc.xlsx",report(70,50,120),T0-5000);expect(Verdict.UNKNOWN,Check.Opens("bc.xlsx"),"trước khi");expect(Verdict.UNKNOWN,total(),"trước khi")
 put("bc.xlsx",report(70,50,120));check(one(Check.Opens("bc.xlsx"),2).verdict==Verdict.PASS)

 // Xong chỉ khi mọi tiêu chí bắt buộc đạt trên bản hiện tại. Tiêu chí tùy chọn không giữ lại.
 fun full(past:List<Evidence> =emptyList(),runs:Int=1,g:Goal=goal,plan:Plan=Plan(goal.spec,mapOf("c1" to listOf(Check.Opens("bc.xlsx")),"c2" to listOf(total()))))=judge.judge(g,"r$runs",(1..runs).map{attempt(it)},past,plan)
 val r1=full();check(r1.done&&r1.proofs.map{it.criterion to it.verdict}==listOf("c1" to Verdict.PASS,"c2" to Verdict.PASS,"c3" to Verdict.UNKNOWN)&&r1.ask.map{it.criterion.id}==listOf("c3"))
 put("bc.xlsx","hỏng rồi");val r2=full(r1.proofs.map{evidence(it)},2);check(!r2.done&&r2.failed.map{it.criterion.id}==listOf("c1","c2"))
 put("bc.xlsx",report(70,50,120))
 // Kết quả tệ nhất của nhiều phép kiểm được tính
 check(full(plan=Plan(goal.spec,mapOf("c1" to listOf(Check.Opens("bc.xlsx"),total(e=n("1")),Check.Look(emptyList()))))).findings[0].verdict==Verdict.FAIL)
 // Không có phép kiểm thì chưa đủ bằng chứng, không tự đạt
 val none=full(plan=Plan(goal.spec,emptyMap()));check(!none.done&&none.findings.all{it.verdict==Verdict.UNKNOWN}&&none.ask.size==3)
 check(!full(plan=Plan(goal.spec,mapOf("c1" to emptyList(),"c2" to emptyList()))).done)
 // Anh sửa tiêu chí hay yêu cầu thì phép kiểm viết cho bản cũ không còn dùng
 val (k1,k2,k3)=goal.criteria;val plan=Plan(goal.spec,mapOf("c1" to listOf(Check.Opens("bc.xlsx")),"c2" to listOf(total())))
 val e2=goal.edit(goal.spec.copy(criteria=listOf(k1,k2.copy(text="Tổng khớp từng tháng"),k3)),T0);check(full(g=e2,plan=plan).findings.map{it.verdict}==listOf(Verdict.PASS,Verdict.UNKNOWN,Verdict.UNKNOWN))
 check(full(g=goal.edit(goal.spec.copy(request="Khác"),T0),plan=plan).findings.all{it.verdict==Verdict.UNKNOWN})
 check(full(g=goal.edit(goal.spec.copy(limits=GoalLimits(9,1,null)),T0),plan=plan).done)
 no("chấm cho lượt cũ"){judge.judge(goal,"r1",listOf(attempt(1),attempt(2)),emptyList(),plan)};no("chưa có lượt nào"){judge.judge(goal,"r1",emptyList(),emptyList(),plan)}

 // Yêu cầu chủ quan: chỉ anh gắn được đạt, và chỉ cho đúng bản anh đã xem
 val look=Check.Look(listOf("bc.xlsx"));val q=run(look).ask.first();check(q.output=="/work/bc.xlsx"&&q.verdict==Verdict.UNKNOWN)
 val yes=evidence(q.answer(true,"Được"));check(yes.verdict==Verdict.PASS&&yes.judge==Judge.USER)
 val kept=run(look,past=listOf(yes));check(kept.findings[0].verdict==Verdict.PASS&&kept.findings[0].judge==Judge.USER&&kept.proofs.none{it.criterion=="c1"}){"Ghi đè đánh giá của anh"}
 check(run(look,2,listOf(yes)).findings[0].verdict==Verdict.PASS)
 check(run(look,past=listOf(yes.copy(stale=true))).findings[0].verdict==Verdict.UNKNOWN)
 check(run(look,past=listOf(yes.copy(judge=Judge.CHECK))).findings[0].verdict==Verdict.UNKNOWN){"Chỉ anh được chấm phần chủ quan"}
 val nope=evidence(q.answer(false));check(run(look,past=listOf(yes,nope)).failed.map{it.criterion.id}==listOf("c1"))
 check(run(Check.Opens("bc.xlsx"),past=listOf(evidence(one(Check.Opens("bc.xlsx")).answer(false)))).findings[0].verdict==Verdict.FAIL){"Anh đã chê bản này"}
 put("bc.xlsx",report(70,51,121));check(run(look,past=listOf(yes)).let{it.findings[0].verdict==Verdict.UNKNOWN&&it.proofs.any{p->p.criterion=="c1"}})
 check(run(look,past=listOf(nope)).findings[0].verdict==Verdict.UNKNOWN)
 // Phép kiểm nói sai thì lời đánh giá của anh không lật lại được
 val bad=one(total());check(bad.verdict==Verdict.FAIL);no("duyệt thứ đã sai"){bad.answer(true)}
 check(run(total(),past=listOf(evidence(Proof("c1",1,Verdict.PASS,Judge.USER,bad.output,bad.fingerprint!!,"")))).findings[0].verdict==Verdict.FAIL)
 // Không có tệp để gắn thì đánh giá chỉ có giá trị trong lượt đó
 val talk=evidence(run(Check.Look(emptyList())).findings[0].answer(true));check(run(Check.Look(emptyList()),1,listOf(talk)).findings[0].verdict==Verdict.PASS&&run(Check.Look(emptyList()),2,listOf(talk)).findings[0].verdict==Verdict.UNKNOWN)

 // Trạng thái bên ngoài: app tự đọc, đúng lượt, đúng thời điểm
 val robot=Check.Observed("robot","moving")
 fun see(runs:Int,vararg x:Reading,past:List<Evidence> =emptyList(),k:List<Check> =listOf(robot))=judge.judge(goal,"r$runs",(1..runs).map{attempt(it)},past,Plan(goal.spec,mapOf("c1" to k)),Watch(T0+runs*1000+50,x.toList())).findings[0]
 fun reading(run:Int,v:String="moving",byApp:Boolean=true,source:String="robot",at:Long=T0+run*1000+100)=Reading(source,"r$run",at,v,byApp)
 val seen=see(1,reading(1));check(seen.verdict==Verdict.PASS&&seen.judge==Judge.CHECK&&seen.output=="quan sát: robot"&&"r1" in seen.fingerprint!!&&"${T0+1100}" in seen.fingerprint!!){"$seen"}
 check(see(1,reading(1,"stopped")).let{it.verdict==Verdict.FAIL&&"stopped" !in "$it"}){"Giá trị đọc được không được ghi lại"}
 check(see(1,reading(1),reading(1,"stopped",at=T0+1200)).verdict==Verdict.FAIL){"Lần đọc sau cùng được tính"}
 // Quan sát cũ, nguồn khác, hoặc đọc trước khi lượt bắt đầu thì không tính
 check(see(2,reading(1)).verdict==Verdict.UNKNOWN&&see(1,reading(1,source="khác")).verdict==Verdict.UNKNOWN&&see(2,reading(2,at=T0+1900)).verdict==Verdict.UNKNOWN)
 check(see(2,reading(1,at=T0+2100)).verdict==Verdict.UNKNOWN){"Quan sát của lượt cũ về muộn"}
 // Model tự kể lại: chưa đủ, chờ anh. Không che được thứ app đọc.
 val told=see(1,reading(1,byApp=false));check(told.verdict==Verdict.UNKNOWN&&"Pi kể lại" in told.note);check(see(1,reading(1,"stopped"),reading(1,byApp=false,at=T0+1300)).verdict==Verdict.FAIL)
 val blind=see(1);check(blind.verdict==Verdict.UNKNOWN&&"cần anh xác nhận" in blind.note)
 // Anh xác nhận thì đạt, nhưng chỉ cho lượt đó: lượt sau robot có thể đã khác
 val sure=evidence(told.answer(true,"Robot chạy rồi"));check(see(1,past=listOf(sure)).let{it.verdict==Verdict.PASS&&it.judge==Judge.USER});check(see(2,past=listOf(sure)).verdict==Verdict.UNKNOWN)
 val mixed=listOf(robot,look);val both=evidence(see(1,k=mixed).answer(true));check(see(1,past=listOf(both),k=mixed).verdict==Verdict.PASS&&see(2,past=listOf(both),k=mixed).verdict==Verdict.UNKNOWN){"Có tệp đi kèm thì phần quan sát vẫn theo lượt"}
 check(see(1,reading(1,"stopped"),past=listOf(sure)).verdict==Verdict.FAIL)

 // Tệp đổi sau khi chấm, trước khi ghi
 put("bc.xlsx",report(70,50,120));val before=full();check(judge.verify(before)==before);put("bc.xlsx",report(70,50,999));val after=judge.verify(before);check(before.done&&!after.done&&after.findings.take(2).all{it.verdict==Verdict.UNKNOWN})
 val held=run(look,past=listOf(yes));put("bc.xlsx","x");check(judge.verify(held).proofs.any{it.criterion=="c1"&&it.verdict==Verdict.UNKNOWN})
}

// Các lỗi từ review GM-03. Chạy hết rồi mới báo, để thấy đủ từng lỗi.
private fun review(){
 val bad=mutableListOf<String>()
 fun case(name:String,f:()->Unit){
  var e:Throwable?=null;val t=Thread{e=runCatching(f).exceptionOrNull()}.apply{isDaemon=true;start()};t.join(15000)
  if(t.isAlive)bad.add("$name: treo") else e?.let{bad.add("$name: ${it.message}")}
 }
 val head=listOf("Kỳ","Số tiền")
 fun sum(want:String,vararg r:Pair<String?,Number>):Finding{put("r.xlsx",xlsx(listOf(head)+r.map{listOf(it.first,it.second)}));return one(Check.Total("r.xlsx","Số tiền",n(want)))}
 fun be(v:Verdict,f:Finding){check(f.verdict==v){"cần $v, nhận ${f.verdict}: ${f.note}"}}
 for(l in listOf("TC","Cả năm",null,"Tổng/Total"))case("1 nhãn $l"){be(Verdict.UNKNOWN,sum("120","10" to 35,"11" to 25,l to 60));be(Verdict.UNKNOWN,sum("120","10" to 70,"11" to 50,l to 120))}
 case("1 xuống dòng trong nhãn"){be(Verdict.PASS,sum("120","10" to 70,"11" to 50,"Tổng\ncộng" to 120));be(Verdict.FAIL,sum("120","10" to 35,"11" to 25,"Tổng\ncộng" to 60))}
 case("1 tổng phụ"){be(Verdict.UNKNOWN,sum("120","T1" to 20,"T2" to 10,"Q1" to 30,"T4" to 20,"T5" to 10,"Q2" to 30));be(Verdict.UNKNOWN,sum("170","T1" to 70,"T2" to 50,"Q1" to 120,"T4" to 30,"T5" to 20,"Q2" to 50,"TC" to 170))}
 case("1 tổng ở trên"){be(Verdict.UNKNOWN,sum("120","TC" to 60,"10" to 35,"11" to 25));be(Verdict.UNKNOWN,sum("120","Q1" to 30,"T1" to 20,"T2" to 10,"Q2" to 30,"T4" to 20,"T5" to 10))}
 case("1 chỉ một dòng chi tiết"){be(Verdict.UNKNOWN,sum("120","10" to 60,"TC" to 60))}
 // Không có dấu hiệu đó thì vẫn kết luận được
 case("1 vẫn đạt và trượt"){be(Verdict.PASS,sum("20","1" to 5,"2" to 5,"3" to 5,"4" to 5));be(Verdict.PASS,sum("130","1" to 70,"2" to 0,"3" to 60));be(Verdict.FAIL,sum("120","1" to 40,"2" to 35,"3" to 25))}

 val open=Check.Opens("v.md");val look=Check.Look(listOf("v.md"))
 case("2 chê rồi quay lại bản cũ"){
  put("v.md","bản 1");val no=evidence(one(open).answer(false,"Sai ý"))
  put("v.md","");val r2=evidence(run(open,2,listOf(no)).proofs.first{it.criterion=="c1"},"r2")
  put("v.md","bản 1");val r3=run(open,3,listOf(no,r2));be(Verdict.FAIL,r3.findings[0]);check(r3.findings[0].judge==Judge.USER&&r3.proofs.any{it.criterion=="c1"&&it.verdict==Verdict.FAIL}){"Lời chê phải thành bản ghi cuối"}
  put("v.md","bản 3");be(Verdict.PASS,run(open,3,listOf(no,r2)).findings[0])
 }
 val robot=Check.Observed("m","ok")
 fun see(at:Long,past:List<Evidence> =emptyList(),k:Check=robot,stopped:Long=T0+1050)=judge.judge(goal,"r1",listOf(attempt(1)),past,Plan(goal.spec,mapOf("c1" to listOf(k))),Watch(stopped,listOf(Reading("m","r1",at,"ok",true)))).findings[0]
 case("2 chê quan sát rồi đọc lại"){
  val no=evidence(see(T0+1100).answer(false));be(Verdict.FAIL,see(T0+1100,listOf(no)));val again=see(T0+1200,listOf(no));be(Verdict.UNKNOWN,again)
  be(Verdict.PASS,see(T0+1200,listOf(no,evidence(again.answer(true)))))
 }
 case("3 bấm nhầm Chưa đạt"){
  put("v.md","bản 1");for(k in listOf(open,look)){val no=evidence(one(k).answer(false));val yes=evidence(run(k,past=listOf(no)).findings[0].answer(true));be(Verdict.PASS,run(k,past=listOf(no,yes)).findings[0])}
  put("v.md","");val f=one(open);val both=run(open,past=listOf(evidence(f.answer(false)))).findings[0];no("lật thứ app thấy sai"){both.answer(true)}
 }
 val ns="xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\""
 fun book(vararg p:Triple<String,String,List<List<Any?>>>)=zip("xl/workbook.xml" to "<workbook $ns><sheets>"+p.withIndex().joinToString(""){(i,x)->"<sheet name=\"${x.first}\" state=\"${x.second}\" r:id=\"r$i\"/>"}+"</sheets></workbook>","xl/_rels/workbook.xml.rels" to "<R>"+p.indices.joinToString(""){"<Relationship Id=\"r$it\" Target=\"worksheets/s$it.xml\"/>"}+"</R>",*p.mapIndexed{i,x->"xl/worksheets/s$i.xml" to sheet(x.third)}.toTypedArray())
 case("4 trang ẩn"){
  val right=listOf(head,listOf("10",120));val t=Check.Total("h.xlsx","Số tiền",n("120"))
  for(s in listOf("hidden","veryHidden")){put("h.xlsx",book(Triple("Báo cáo","visible",listOf(listOf("Kỳ","Số tiền (VND)"),listOf("10",999))),Triple("Nháp",s,right)));be(Verdict.UNKNOWN,one(t))}
  one(t.copy(sheet="Nháp")).let{be(Verdict.PASS,it);check("trang: Nháp" in it.output){it.output}}
  put("h.xlsx",book(Triple("Báo cáo","visible",listOf(head,listOf("10",999))),Triple("Nháp","hidden",right)));be(Verdict.FAIL,one(t))
  put("h.xlsx",book(Triple("Trống","visible",emptyList()),Triple("Nháp","hidden",right)));be(Verdict.UNKNOWN,one(Check.Opens("h.xlsx")))
 }
 case("5 CSV thừa ô"){
  fun t(s:String,want:String){put("c.csv",s);be(Verdict.UNKNOWN,one(Check.Total("c.csv","Số tiền",n(want))))}
  t("Tháng,Số tiền\n10,70,9\n11,50,9\n","120");t("Tháng,Số tiền\n10,70\n11,50\nTổng,120,5\n","120.5");t("Tháng,Số tiền,Ghi chú\n10,70,9,\n11,50,9,\n","120")
  put("c.csv","Tháng,Số tiền\n10,\"70,9\"\n11,\"49,1\"\n");be(Verdict.PASS,one(Check.Total("c.csv","Số tiền",n("120"))))
 }
 // Mỗi tệp này chỉ vài KB. Hạn 15 giây của case là chỗ bắt lỗi.
 case("6 nhiều trang trỏ một phần"){put("d.xlsx",zip("xl/workbook.xml" to "<workbook $ns><sheets>"+(1..200).joinToString(""){"<sheet name=\"a$it\" r:id=\"r1\"/>"}+"</sheets></workbook>","xl/_rels/workbook.xml.rels" to "<R><Relationship Id=\"r1\" Target=\"worksheets/s.xml\"/></R>","xl/worksheets/s.xml" to "<w>"+"<a/>".repeat(1_000_000)+"</w>"));be(Verdict.UNKNOWN,one(Check.Opens("d.xlsx")))}
 case("6 chuỗi dài dùng chung"){put("d.xlsx",zip("xl/workbook.xml" to "<workbook $ns><sheets><sheet name=\"a\" r:id=\"r1\"/></sheets></workbook>","xl/_rels/workbook.xml.rels" to "<R><Relationship Id=\"r1\" Target=\"worksheets/s.xml\"/></R>","xl/worksheets/s.xml" to "<w>"+"<row><c t=\"s\"><v>0</v></c></row>".repeat(20_000)+"</w>","xl/sharedStrings.xml" to "<sst><si><t>"+"ổ".repeat(300_000)+"</t></si></sst>"));be(Verdict.UNKNOWN,one(Check.Total("d.xlsx","Số tiền",n("1"))))}
 case("6 quá hạn giờ"){put("v.md","x");one(Check.Opens("v.md"),c=GoalCheck(work,time=0)).let{be(Verdict.UNKNOWN,it);check("quá lâu" in it.note)}}
 case("7 đọc trước khi Pi dừng"){
  for(at in listOf(T0+1000,T0+1300,T0+1400))see(at,stopped=T0+1400).let{be(Verdict.UNKNOWN,it);check("trước khi Pi dừng" in it.note)}
  be(Verdict.PASS,see(T0+1401,stopped=T0+1400));no("dừng trước khi bắt đầu"){see(T0+1100,stopped=T0+900)}
 }
 case("8 xác nhận A dùng cho B"){
  fun ask(s:String,v:String,past:List<Evidence> =emptyList())=run(Check.Observed(s,v),past=past).findings[0]
  val a=evidence(ask("A","active").answer(true));be(Verdict.PASS,ask("A","active",listOf(a)));be(Verdict.UNKNOWN,ask("B","active",listOf(a)));be(Verdict.UNKNOWN,ask("A","inactive",listOf(a)))
 }
 fun deck(slide:String?)=zip("ppt/presentation.xml" to "<p $ns><sldIdLst><sldId id=\"256\" r:id=\"r1\"/></sldIdLst></p>","ppt/_rels/presentation.xml.rels" to "<R><Relationship Id=\"r1\" Target=\"slides/slide1.xml\"/></R>",*listOfNotNull(slide?.let{"ppt/slides/slide1.xml" to it}).toTypedArray())
 case("9 pptx"){put("t.pptx",deck(null));be(Verdict.FAIL,one(Check.Opens("t.pptx")));put("t.pptx",deck("<s><t>Chào</t></s>"));be(Verdict.PASS,one(Check.Opens("t.pptx")));put("t.pptx",deck("<s><t/></s>"));be(Verdict.UNKNOWN,one(Check.Opens("t.pptx")))}
 case("9 docx"){put("s.docx",zip("word/document.xml" to "<d><p><instrText>PAGE</instrText><delText>x</delText></p></d>"));be(Verdict.UNKNOWN,one(Check.Opens("s.docx")))}
 case("10 tệp đặt mật khẩu"){
  val b=byteArrayOf(0xD0.toByte(),0xCF.toByte(),0x11,0xE0.toByte(),0xA1.toByte(),0xB1.toByte(),0x1A,0xE1.toByte())+ByteArray(2000)
  for(x in listOf("m.docx","m.xlsx","m.pptx")){put(x,b);be(Verdict.UNKNOWN,one(Check.Opens(x)));val q=one(Check.Look(listOf(x)));be(Verdict.UNKNOWN,q);be(Verdict.PASS,run(Check.Look(listOf(x)),past=listOf(evidence(q.answer(true)))).findings[0])}
 }
 // Một luồng đổi qua đổi lại giữa tệp thường và FIFO. Gặp đúng khe thì bản cũ treo mãi.
 case("12 thành FIFO sau khi xem"){
  val f=File(work,"doi.md").toPath();val a=File(work,"doi.a").toPath();val p=File(work,"doi.p").toPath();put("doi.a","x");check(ProcessBuilder("mkfifo",p.toString()).start().waitFor()==0);Files.createLink(f,a)
  var go=true;val tmp=File(work,"doi.t").toPath()
  val t=Thread{while(go)for(s in listOf(p,a)){Files.deleteIfExists(tmp);Files.createLink(tmp,s);Files.move(tmp,f,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE)}}.apply{isDaemon=true;start()}
  val quick=GoalCheck(work,time=200);val end=System.nanoTime()+8_000_000_000;var hit=0
  while(System.nanoTime()<end&&hit<1)if("quá lâu" in one(Check.Opens("doi.md"),c=quick).note)hit++
  go=false;t.join();if(hit==0)println("CHÚ Ý: lần này chưa chạm được khe FIFO")
 }
 check(bad.isEmpty()){"${bad.size} lỗi:\n"+bad.joinToString("\n")}
}
