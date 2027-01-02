package vn.pocketpi.lab
import java.io.*
import java.math.BigDecimal
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.text.Normalizer
import java.util.concurrent.*
import java.util.zip.*
import javax.xml.parsers.SAXParserFactory
import kotlin.concurrent.thread
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

// Chấm từng tiêu chí của mục tiêu bằng tệp thật, quan sát do app tự đọc, hoặc xác nhận của anh. Kotlin thuần, chỉ đọc, không chạy lệnh nào.
// Cố ý không có chỗ nhận câu trả lời của model hay mã thoát của lệnh: những thứ đó không phải bằng chứng.

// Phép kiểm do app hoặc anh chọn, không lấy từ chữ của model. Đường dẫn là /work/... hoặc tính từ /work.
sealed class Check{
 // Mở được và có nội dung.
 data class Opens(val path:String):Check()
 // Cột có tổng đúng: cả dòng tổng (nếu có) lẫn các dòng cộng lại. sheet trống: cột chỉ được có ở một trang.
 data class Total(val path:String,val column:String,val expect:Expect,val sheet:String?=null,val tolerance:BigDecimal=BigDecimal.ZERO):Check()
 // Trạng thái bên ngoài, ví dụ một máy chủ: app đọc được từ nguồn source và giá trị đúng bằng expect.
 data class Observed(val source:String,val expect:String):Check()
 // Chỉ anh đánh giá được. paths: các tệp anh cần xem; trống là thứ không nằm trong tệp, nên chỉ có giá trị trong lượt đó.
 data class Look(val paths:List<String>):Check()
}
sealed class Expect{
 data class Fixed(val value:BigDecimal):Expect()
 // Dữ liệu mẫu nằm trong /work nên model sửa được, vì vậy phải ghim bằng GoalCheck.pin lúc anh chọn.
 data class Source(val path:String,val column:String,val fingerprint:String,val sheet:String?=null):Expect()
}
// Một lần quan sát. byApp: app tự chọn đọc gì và tự đọc. Lời model kể lại, và kết quả của lệnh do model chọn (kể cả
// lệnh SSH chạy qua app), đều là false và không bao giờ đủ để đạt: model chỉ cần echo ra chữ đúng.
// at: lúc bắt đầu đọc. value chỉ dùng để so, không được ghi vào đâu.
data class Reading(val source:String,val run:String,val at:Long,val value:String,val byApp:Boolean)
// Quan sát của lượt vừa xong. stopped: lúc Pi dừng hẳn trong lượt đó. Chỉ tính lần đọc bắt đầu SAU lúc này: đọc giữa lượt
// thì sau đó Pi còn đổi được trạng thái. Giữ nguyên đối tượng này cho tới lúc gọi confirm.
data class Watch(val stopped:Long,val readings:List<Reading>)
// spec: bản mục tiêu mà các phép kiểm được viết cho. Tiêu chí đã sửa thì phép kiểm cũ không dùng nữa.
data class Plan(val spec:GoalSpec,val checks:Map<String,List<Check>>)

// Kết quả của một tiêu chí. fingerprint null: app không đọc được tệp nên anh cũng không duyệt qua app được.
data class Finding(val criterion:Criterion,val version:Int,val run:String,val verdict:Verdict,val judge:Judge,val output:String,val fingerprint:String?,val note:String,
 // app: kết quả app tự chấm, còn nguyên khi verdict lấy từ đánh giá của anh. live: có phần không nằm trong tệp. kept: đánh giá của anh đang là bản ghi cuối trong store.
 val app:Verdict=verdict,val live:Boolean=false,val kept:Boolean=false){
 val proof get()=Proof(criterion.id,version,verdict,judge,output,fingerprint?:"",note)
 // Đánh giá của anh, gắn với đúng bản tệp anh đã xem.
 fun answer(ok:Boolean,why:String=""):Proof{
  check(fingerprint!=null){"App chưa đọc được tệp này"};check(!ok||app!=Verdict.FAIL){"App thấy chưa đạt nên không duyệt đè được"}
  return proof.copy(verdict=if(ok)Verdict.PASS else Verdict.FAIL,judge=Judge.USER,note=why)
 }
}
// judge là USER: kết quả lấy từ đánh giá anh đã ghi. seen: dấu của mọi tệp đã đọc trong lần chấm này.
data class GoalReport(val findings:List<Finding>,val seen:Map<String,String?>){
 // Phần cần ghi vào store. Đánh giá còn hiệu lực của anh đã nằm cuối trong store; ghi thêm gì sau nó là đè mất.
 val proofs get()=findings.filter{!it.kept}.map{it.proof}
 val done get()=findings.any{it.criterion.required}&&findings.all{!it.criterion.required||it.verdict==Verdict.PASS}
 val failed get()=findings.filter{it.verdict==Verdict.FAIL}
 // Chờ anh đánh giá.
 val ask get()=findings.filter{it.verdict==Verdict.UNKNOWN}
}

// parse: cỡ tệp lớn nhất app mở để kiểm. hash: lớn nhất để lấy dấu. unzip: tổng cỡ sau khi bung. time: hạn cho một lần chấm, mili giây.
class GoalCheck(private val work:File,private val parse:Int=16_000_000,private val hash:Long=200_000_000,private val unzip:Int=32_000_000,private val time:Long=30_000){
 private var until=0L
 private fun clock(){until=System.nanoTime()+time*1_000_000}
 private fun left()=(until-System.nanoTime())/1_000_000
 private fun tick(){if(left()<=0)unsure("Kiểm quá lâu nên đã dừng")}
 private class Stop(val verdict:Verdict,m:String):Exception(m)
 private class Missing:Exception()
 private fun fail(m:String):Nothing=throw Stop(Verdict.FAIL,m)
 private fun unsure(m:String):Nothing=throw Stop(Verdict.UNKNOWN,m)
 // bad: có công thức nhưng chưa có kết quả tin được.
 private class Cell(s:String,val num:BigDecimal?,val bad:Boolean=false){val key by lazy{key(s.take(300))}} // chữ dài hơn không thể là nhãn hay tên cột
 // wide: số ô của từng dòng CSV, kể cả ô trống.
 private class Sheet(val name:String,val rows:List<Map<Int,Cell>>,val hidden:Boolean=false,val wide:List<Int>?=null)
 // Một bản chụp: dấu và nội dung lấy từ cùng những byte đã đọc.
 private class Doc(val name:String,val print:String?,val at:Long,val stop:Stop?,val sheets:List<Sheet>)

 // Dấu của tệp mẫu, lấy lúc anh chọn tệp.
 @Synchronized fun pin(path:String):String=clock().let{load(path,false).let{d->require(d.stop==null){d.stop!!.message!!};d.print!!}}

 // Chấm mọi tiêu chí trên bản tệp hiện tại, kể cả tiêu chí lượt trước đã đạt. Chỉ chấm cho lượt mới nhất.
 @Synchronized fun judge(g:Goal,run:String,attempts:List<Attempt>,evidence:List<Evidence>,plan:Plan,watch:Watch?=null):GoalReport{
  clock()
  require(attempts.isNotEmpty()&&attempts.last().run==run){"Chỉ chấm được lượt mới nhất"}
  val docs=linkedMapOf<String,Doc>();val since=attempts.first().started
  require(watch==null||watch.stopped>=attempts.last().started){"Lúc Pi dừng phải sau lúc lượt bắt đầu"}
  val list=g.criteria.map{c->
   val checks=if(plan.spec.request==g.request&&c in plan.spec.criteria)plan.checks[c.id].orEmpty() else emptyList()
   val f=grade(c,g.version,run,checks,since,docs,watch)
   // Anh bổ sung được chỗ app không biết và chê được thứ app cho đạt, nhưng không lật được thứ app thấy sai.
   val past=evidence.filter{it.criterion==c.id&&!it.stale};val last=past.lastOrNull()
   val user=past.lastOrNull{it.judge==Judge.USER&&it.fingerprint==f.fingerprint}
   val spoke=past.lastOrNull{it.judge==Judge.USER&&it.run==run}
   when{
    // Lời chê đi theo đúng bản đó mãi, kể cả khi ở giữa có bản khác. Nếu không còn là bản ghi cuối thì ghi lại.
    user?.verdict==Verdict.FAIL->f.copy(verdict=Verdict.FAIL,judge=Judge.USER,note=user.note,kept=user===last)
    // Lời duyệt chỉ dùng khi sau nó chưa có gì khác.
    user?.verdict==Verdict.PASS&&user===last&&f.verdict==Verdict.UNKNOWN->f.copy(verdict=Verdict.PASS,judge=Judge.USER,note=user.note,kept=true)
    // Đọc lại trong cùng lượt ra giá trị đúng thì chưa xóa được lời chê: lần trước app cũng đọc ra đúng.
    f.live&&f.verdict==Verdict.PASS&&spoke?.verdict==Verdict.FAIL->f.copy(verdict=Verdict.UNKNOWN,note="Anh đã chê trong lượt này, cần anh xem lại",app=Verdict.UNKNOWN)
    else->f
   }
  }
  return GoalReport(list,docs.mapValues{it.value.print})
 }
 // Gọi ngay trước khi ghi: tệp nào đổi từ lúc chấm thì không còn kết luận gì.
 @Synchronized fun verify(r:GoalReport):GoalReport{
  clock()
  if(r.seen.all{(p,print)->load(p,false).print==print})return r
  return r.copy(findings=r.findings.map{if(it.fingerprint?.startsWith("run:")==true)it else it.copy(verdict=Verdict.UNKNOWN,judge=Judge.CHECK,kept=false,note="Tệp đổi trong lúc chấm, cần chấm lại")})
 }

 private fun grade(c:Criterion,version:Int,run:String,checks:List<Check>,since:Long,docs:MutableMap<String,Doc>,watch:Watch?):Finding{
  val used=linkedSetOf<Doc>();val sources=linkedSetOf<String>();var mark:String?=null // mark: có phần nằm ngoài tệp, gắn với lượt này, đúng nguồn và đúng giá trị cần
  fun doc(path:String)=docs.getOrPut(path){load(path,true)}.also{used.add(it)}
  fun output(path:String)=doc(path).also{d->if(d.print==null||d.stop?.verdict==Verdict.FAIL)throw d.stop!!}
  val results=checks.ifEmpty{listOf(Check.Look(emptyList()))}.map{k->
   try{
    val outs=mutableListOf<Doc>()
    val note=when(k){
     is Check.Opens->{val d=output(k.path);outs.add(d);d.stop?.let{throw it};"Mở được, có nội dung"}
     is Check.Total->{val d=output(k.path);outs.add(d);total(d,k,::doc){sources.add("trang: $it")}}
     is Check.Observed->{
      sources.add("quan sát: ${k.source}");val mine=watch?.readings.orEmpty().filter{it.source==k.source&&it.run==run}
      val x=mine.filter{it.byApp&&it.at>watch!!.stopped}.maxByOrNull{it.at};mark=(mark?:"run:$run")+" "+sha("${k.source}\n${k.expect}".toByteArray()).substring(7,23)+(x?.let{" at:${it.at}"}?:"")
      if(x==null)unsure(if(mine.any{it.byApp})"Mới có quan sát từ trước khi Pi dừng, cần đọc lại hoặc anh xác nhận" else if(mine.isNotEmpty())"Mới có lời Pi kể lại, cần anh xác nhận" else "Lượt này chưa có quan sát độc lập, cần anh xác nhận")
      if(x.value!=k.expect)fail("Quan sát được trạng thái khác với yêu cầu");"Quan sát đúng yêu cầu"
     }
     is Check.Look->{if(k.paths.isEmpty())mark=mark?:"run:$run";k.paths.forEach{outs.add(output(it))};unsure(old(outs,since)?:"Cần anh đánh giá")}
    }
    old(outs,since)?.let{unsure(it)}
    Verdict.PASS to note
   }catch(e:Stop){e.verdict to e.message!!}
  }
  val verdict=listOf(Verdict.FAIL,Verdict.UNKNOWN,Verdict.PASS).first{v->results.any{it.first==v}}
  val print=when{used.any{it.print==null}->null;used.isEmpty()->mark?.let{if(it.length>200)"run:"+sha(it.toByteArray()) else it};used.size==1&&mark==null->used.single().print;else->sha((used.map{"${it.name} ${it.print}"}+listOfNotNull(mark)).joinToString("\n").toByteArray())}
  return Finding(c,version,run,verdict,Judge.CHECK,(used.map{it.name}+sources).joinToString(", ").take(1000),print,results.filter{it.first==verdict}.map{it.second}.distinct().joinToString(". ").take(NOTE),live=mark!=null)
 }
 // So với lúc mục tiêu bắt đầu, không phải lượt này: tệp lượt trước làm đúng thì vẫn tính.
 private fun old(docs:List<Doc>,since:Long)=docs.find{it.at<since}?.let{"${it.name} có từ trước khi bắt đầu mục tiêu"}

 // ── Tổng của một cột ──
 private class Sums(val page:String,val rows:BigDecimal?,val total:BigDecimal?,val unsure:String?)
 private fun total(d:Doc,k:Check.Total,doc:(String)->Doc,page:(String)->Unit):String{
  val want=when(val e=k.expect){
   is Expect.Fixed->e.value
   is Expect.Source->{
    val s=doc(e.path);if(s.print!=e.fingerprint)unsure("Dữ liệu mẫu đã đổi hoặc không đọc được")
    s.stop?.let{unsure("Dữ liệu mẫu: ${it.message}")}
    val x=sums(s,e.sheet,e.column);page(x.page);x.unsure?.let{unsure("Dữ liệu mẫu: $it")}
    x.rows?:unsure("Dữ liệu mẫu không có số nào")
   }
  }
  d.stop?.let{throw it}
  fun off(v:BigDecimal)=(v-want).abs()>k.tolerance+v.abs().max(want.abs()).movePointLeft(15) // bỏ qua sai số của số thực 64 bit
  val x=sums(d,k.sheet,k.column);page(x.page)
  x.total?.let{if(off(it))fail("Dòng tổng ghi ${show(it)}, cần ${show(want)}")}
  x.unsure?.let{unsure(it)}
  x.rows?.let{if(off(it))fail("Các dòng cộng lại ${show(it)}, cần ${show(want)}")}
  if(x.rows==null&&x.total==null)unsure("Cột cần kiểm không có số nào")
  return "Tổng khớp ${show(want)}"
 }
 private fun show(v:BigDecimal)=v.stripTrailingZeros().let{if(it.precision()>30)"số quá dài" else it.toPlainString()}
 private val totals=setOf("tổng","tổng cộng","tổng số","cộng","total","grand total","sum")
 private val almost=Regex("(tổng|cộng|total|subtotal|sub-total)([^\\p{L}].*)?")
 private fun sums(d:Doc,sheet:String?,column:String):Sums{
  val pages=d.sheets.filter{sheet==null||key(it.name)==key(sheet)};if(pages.isEmpty())unsure("Không thấy trang cần kiểm")
  val name=key(column)
  val heads=pages.mapNotNull{p->p.rows.indexOfFirst{r->tick();r.values.any{it.key==name}}.takeIf{it>=0}?.let{p to it}}
  if(heads.isEmpty())unsure("Không thấy cột cần kiểm")
  // Không chỉ rõ trang thì chỉ tính trang anh nhìn thấy.
  val open=if(sheet==null)heads.filter{!it.first.hidden} else heads
  if(open.isEmpty())unsure("Cột cần kiểm chỉ có ở trang ẩn");if(open.size>1)unsure("Cột cần kiểm có ở nhiều trang")
  val (page,top)=open.single();val col=page.rows[top].filter{it.value.key==name}.keys.let{if(it.size>1)unsure("Có nhiều cột trùng tên");it.single()}
  val nums=mutableListOf<BigDecimal>();var total:BigDecimal?=null;var count=0;var why:String?=null
  page.wide?.let{w->if((top+1 until w.size).any{w[it]>w[top]})unsure("Có dòng nhiều ô hơn dòng tiêu đề nên không rõ cột")}
  for(r in page.rows.drop(top+1)){
   tick()
   val labels=r.filter{it.key!=col&&it.value.num==null}.map{it.value.key.trimEnd(':',' ')}
   val isTotal=labels.any{it in totals}
   if(!isTotal&&labels.any{almost.matches(it)}){why=why?:"Có dòng tổng phụ nên không cộng chắc được";continue}
   val c=r[col];if(c==null){if(isTotal)why=why?:"Dòng tổng chưa có số";continue}
   if(c.num==null){why=why?:if(c.bad)"Có công thức chưa có kết quả" else "Cột có ô không phải số hoặc không rõ dấu phân cách";continue}
   if(isTotal){count++;total=c.num} else nums.add(c.num)
  }
  val sum=if(nums.isEmpty())null else nums.fold(BigDecimal.ZERO){a,b->a+b};val where=page.name.take(100)
  if(count>1)return Sums(where,sum,null,"Có nhiều dòng tổng")
  return Sums(where,sum,total,why?:if(sum!=null&&folded(nums,sum))"Có dòng giống dòng tổng nhưng không rõ nhãn" else null)
 }
 // Có dòng nào trông như tổng của các dòng khác không, bất kể nhãn: bằng mọi dòng còn lại cộng lại, hoặc bằng cả khối từ hai dòng
 // liền từ đầu bảng (tổng nằm dưới) hay từ cuối bảng (tổng nằm trên). Cộng cả nó là tính hai lần, bỏ nó là đoán.
 private fun folded(all:List<BigDecimal>,sum:BigDecimal):Boolean{
  val l=all.filter{it.signum()!=0}
  fun same(a:BigDecimal,b:BigDecimal)=(a-b).abs()<=a.abs().max(b.abs()).movePointLeft(15)
  fun edge(l:List<BigDecimal>):Boolean{var s=BigDecimal.ZERO;l.forEachIndexed{i,v->if(i>=2&&same(v,s))return true;s+=v};return false}
  return l.size>1&&l.any{same(it+it,sum)}||edge(l)||edge(l.asReversed())
 }

 // ── Đọc tệp ──
 private fun sha(b:ByteArray)="sha256:"+hex(MessageDigest.getInstance("SHA-256").digest(b))
 private fun hex(b:ByteArray)=b.joinToString(""){"%02x".format(it)}
 // Cùng quy tắc với Core.local: không "..", không liên kết ở bất kỳ đoạn nào, chỉ tệp thường (mở FIFO là treo).
 private fun find(path:String):Pair<File,BasicFileAttributes>{
  val f=File(work,path.removePrefix("/work/"))
  if(path.isEmpty()||'\u0000' in path||f.canonicalFile!=f.absoluteFile||!f.path.startsWith(work.path+"/"))unsure("Đường dẫn không hợp lệ")
  if(path.startsWith("/")&&!path.startsWith("/work/"))unsure("Đường dẫn không hợp lệ")
  // Liên kết đứt đã bị canonicalFile loại ở trên.
  if(!Files.exists(f.toPath(),NOFOLLOW_LINKS))throw Missing()
  val a=Files.readAttributes(f.toPath(),BasicFileAttributes::class.java,NOFOLLOW_LINKS)
  if(!a.isRegularFile)unsure("Đường dẫn không phải tệp")
  return f to a
 }
 private fun load(path:String,open:Boolean):Doc{
  val name="/work/"+path.removePrefix("/work/").filter{it>=' '}.take(300);var print:String?=null;var at=Long.MAX_VALUE
  fun stopped(e:Stop)=Doc(name,print,at,e,emptyList())
  return try{
   val (f,a)=find(path);at=a.lastModifiedTime().toMillis()
   val sum=MessageDigest.getInstance("SHA-256");val keep=ByteArrayOutputStream();var n=0L
   // Tệp có thể bị thay bằng FIFO sau khi find xem, lúc đó mở hay đọc đều treo. Nên đọc ở luồng riêng có hạn giờ.
   limited{Files.newInputStream(f.toPath(),NOFOLLOW_LINKS).use{i->val b=ByteArray(65536);while(true){
    val k=i.read(b);if(k<0)break;n+=k;if(n>hash)unsure("Tệp quá lớn để kiểm");tick()
    sum.update(b,0,k);if(open&&n<=parse)keep.write(b,0,k)}}}
   print="sha256:"+hex(sum.digest())
   if(n==0L)fail("Tệp rỗng")
   if(!open)Doc(name,print,at,null,emptyList()) else if(n>parse)unsure("Tệp quá lớn để app tự mở") else Doc(name,print,at,null,read(f.extension.lowercase(),keep.toByteArray()))
  }catch(e:Stop){stopped(e)}
  catch(e:Missing){print="missing";stopped(Stop(Verdict.FAIL,"Chưa có tệp này"))}
  catch(e:SAXException){stopped(Stop(Verdict.FAIL,"Tệp hỏng, không mở được"))}
  catch(e:ZipException){stopped(Stop(Verdict.FAIL,"Tệp hỏng, không mở được"))}
  catch(e:EOFException){stopped(Stop(Verdict.FAIL,"Tệp hỏng, không mở được"))}
  catch(e:OutOfMemoryError){stopped(Stop(Verdict.UNKNOWN,"Tệp quá lớn để app tự mở"))}
  catch(e:Exception){stopped(Stop(Verdict.UNKNOWN,"Không đọc được tệp"))} // không đưa chữ của lỗi vào: có thể chứa nội dung tệp
 }
 private fun limited(f:()->Unit){
  val t=FutureTask{f()};thread(isDaemon=true){t.run()}
  try{t.get(maxOf(left(),0),TimeUnit.MILLISECONDS)}catch(e:TimeoutException){t.cancel(true);unsure("Kiểm quá lâu nên đã dừng")}catch(e:ExecutionException){throw e.cause!!}
 }
 private val cfb=intArrayOf(0xD0,0xCF,0x11,0xE0,0xA1,0xB1,0x1A,0xE1)
 private fun read(ext:String,b:ByteArray):List<Sheet>{
  val empty="Tệp không có nội dung";val odd="Chưa thấy chữ hay hình trong tệp"
  if(ext in listOf("xlsx","xlsm","docx","pptx")&&b.size>8&&cfb.indices.all{b[it]==cfb[it].toByte()})unsure("Tệp đặt mật khẩu hoặc theo kiểu Office cũ, app không mở được")
  return when(ext){
   "xlsx","xlsm"->excel(unpack(b)).also{s->if(s.all{it.rows.isEmpty()})fail(empty);if(s.all{it.hidden||it.rows.isEmpty()})unsure("Nội dung chỉ có ở trang ẩn")}
   // Chữ đã xóa (delText) và mã trường (instrText) không phải thứ anh nhìn thấy.
   "docx"->{var some=false;var other=false;xml(unpack(b),"word/document.xml",{n,_->if(n in pictures)some=true},{n,t->if(t.isNotBlank()){if(n=="t")some=true else other=true}});if(!some)(if(other)unsure(odd) else fail(empty));emptyList()}
   "pptx"->{
    val z=unpack(b);val ids=mutableListOf<String>();var some=false
    xml(z,"ppt/presentation.xml",{n,a->if(n=="sldId")ids.add((0 until a.length).firstOrNull{a.getLocalName(it)=="id"&&a.getURI(it).isNotEmpty()}?.let{a.getValue(it)}?:"")})
    if(ids.isEmpty())fail(empty);if(ids.size>1000)unsure("Tệp có quá nhiều trang để app tự kiểm")
    val to=rels(z,"ppt/_rels/presentation.xml.rels","ppt/")
    ids.map{to[it]?:fail("Tệp hỏng, không mở được")}.distinct().forEach{xml(z,it,{n,_->if(n in pictures)some=true},{n,t->if(n=="t"&&t.isNotBlank())some=true})}
    if(!some)unsure(odd);emptyList()
   }
   "csv","tsv"->listOf(csv(text(b),ext))
   "txt","md"->{text(b);emptyList()}
   else->unsure("App chưa tự mở được loại tệp này")
  }
 }
 private val pictures=setOf("drawing","pict","object","pic","graphicFrame")
 private fun text(b:ByteArray):String{
  val s=runCatching{Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString()}.getOrNull()?.takeIf{'\u0000' !in it}?:unsure("Tệp không phải chữ UTF-8")
  return s.removePrefix("\uFEFF").also{if(it.isBlank())fail("Tệp không có nội dung")}
 }
 // Một dấu phân cách rồi đúng ba chữ số thì không biết là phần nghìn hay phần lẻ: không đoán.
 private fun number(s:String):BigDecimal?{
  val t=s.trim();if(t.length>40||!Regex("[+-]?\\d+([.,]\\d+)?").matches(t))return null
  if(Regex("[+-]?[1-9]\\d{0,2}[.,]\\d{3}").matches(t))return null
  return t.replace(',','.').toBigDecimal()
 }
 private class Count(var n:Int=0)
 private fun Count.one(){if(++n>200_000)unsure("Bảng quá lớn để app tự kiểm")}
 private fun csv(s:String,ext:String):Sheet{
  val first=s.lineSequence().first{it.isNotBlank()}.replace(Regex("\"[^\"]*\""),"")
  val sep=if(ext=="tsv")'\t' else listOf(',',';','\t').maxByOrNull{c->first.count{it==c}}!!
  val rows=mutableListOf<Map<Int,Cell>>();val wide=mutableListOf<Int>();var row=mutableMapOf<Int,Cell>();val cell=StringBuilder();var col=0;var quoted=false;val count=Count();var i=0
  fun end(){if(cell.isNotBlank()){count.one();row[col]=Cell(cell.toString(),number(cell.toString()))};cell.clear();col++}
  fun line(){end();if(row.isNotEmpty()){tick();rows.add(row);wide.add(col)};row=mutableMapOf();col=0}
  while(i<s.length){
   val c=s[i]
   when{
    quoted->if(c!='"')cell.append(c) else if(s.getOrNull(i+1)=='"'){cell.append(c);i++} else quoted=false
    c=='"'&&cell.isEmpty()->quoted=true
    c==sep->end()
    c=='\n'->line()
    c!='\r'->cell.append(c)
   };i++
  }
  if(quoted)unsure("Bảng thiếu dấu ngoặc kép");line()
  return Sheet("",rows,wide=wide)
 }
 // Bung trong RAM có giới hạn. Đọc hết mọi mục để CRC được kiểm.
 private fun unpack(b:ByteArray):Map<String,ByteArray>{
  val out=mutableMapOf<String,ByteArray>();var left=unzip;var n=0;val buf=ByteArray(65536)
  ZipInputStream(ByteArrayInputStream(b)).use{z->while(true){
   val e=z.nextEntry?:break;n++;val keep=if(e.name.endsWith(".xml")||e.name.endsWith(".rels"))ByteArrayOutputStream() else null
   while(true){val k=z.read(buf);if(k<0)break;tick();left-=k;if(left<0)unsure("Tệp bung ra quá lớn để kiểm");keep?.write(buf,0,k)}
   if(keep!=null)out[e.name]=keep.toByteArray()
  }}
  // ZipInputStream đọc được cả zip cụt đuôi, còn Excel thì không: cần có mục lục cuối tệp, đủ số mục.
  val end=(b.size-22 downTo maxOf(0,b.size-65557)).firstOrNull{b[it]==80.toByte()&&b[it+1]==75.toByte()&&b[it+2]==5.toByte()&&b[it+3]==6.toByte()}
  if(n==0||end==null||(b[end+10].toInt() and 255)+(b[end+11].toInt() and 255)*256!=n)fail("Tệp hỏng, không mở được")
  return out
 }
 private val doctype="<!DOCTYPE".toByteArray()
 private fun xml(z:Map<String,ByteArray>,name:String,start:(String,Attributes)->Unit={_,_->},text:(String,String)->Unit={_,_->},end:(String)->Unit={}){
  val b=z[name]?:fail("Tệp hỏng, không mở được")
  // Không cần DTD trong tệp Office; có thì là thứ lạ. UTF-16 có byte 0 nên cũng bị loại, khỏi giấu được DOCTYPE.
  if(b.any{it==0.toByte()}||b.indices.any{i->i+doctype.size<=b.size&&doctype.indices.all{b[i+it]==doctype[it]}})unsure("Tệp có DOCTYPE hoặc mã chữ lạ")
  val f=SAXParserFactory.newInstance();f.isNamespaceAware=true;val at=ArrayDeque<String>()
  f.newSAXParser().xmlReader.apply{
   val h=object:DefaultHandler(){
    override fun startElement(u:String,l:String,q:String,a:Attributes){tick();at.addLast(l);start(l,a)}
    override fun endElement(u:String,l:String,q:String){at.removeLast();end(l)}
    override fun characters(c:CharArray,o:Int,n:Int)=text(at.last(),String(c,o,n))
    override fun resolveEntity(p:String?,s:String?)=InputSource(StringReader(""))
   }
   contentHandler=h;entityResolver=h;errorHandler=h
  }.parse(InputSource(ByteArrayInputStream(b)))
 }
 private fun rels(z:Map<String,ByteArray>,name:String,base:String):Map<String,String>{
  val to=mutableMapOf<String,String>()
  xml(z,name,{n,a->if(n=="Relationship")to[a.at("Id")?:""]=(a.at("Target")?:"").let{if(it.startsWith("/"))it.drop(1) else base+it}})
  return to
 }
 private fun Attributes.at(n:String)=(0 until length).firstOrNull{getLocalName(it)==n}?.let{getValue(it)}
 // Lấy giá trị gốc trong ô. Office.kt thì làm tròn và cắt bớt để hiển thị nên không dùng để chấm được.
 private fun excel(z:Map<String,ByteArray>):List<Sheet>{
  val names=mutableListOf<Triple<String,String,Boolean>>();var stale=false
  xml(z,"xl/workbook.xml",{n,a->if(n=="sheet")names.add(Triple(a.at("name")?:"",a.at("id")?:"",a.at("state") in listOf("hidden","veryHidden")));if(n=="calcPr")stale=a.at("fullCalcOnLoad") in listOf("1","true")})
  val targets=rels(z,"xl/_rels/workbook.xml.rels","xl/")
  // Nhiều trang cùng trỏ một phần thì tệp vài KB cũng bắt app đọc mãi.
  if(names.size>1000||names.map{targets[it.second]}.let{it.distinct().size<it.size})unsure("Tệp có cấu trúc trang lạ")
  val shared=mutableListOf<Cell>();val s=StringBuilder();var hint=0
  if("xl/sharedStrings.xml" in z)xml(z,"xl/sharedStrings.xml",{n,_->if(n=="si")s.clear();if(n=="rPh")hint++},{n,t->if(n=="t"&&hint==0)s.append(t)},{n->if(n=="rPh")hint--;if(n=="si")shared.add(Cell(s.toString(),null))})
  val count=Count()
  return names.map{(title,id,hidden)->
   val rows=mutableListOf<Map<Int,Cell>>();var row=mutableMapOf<Int,Cell>();var col=-1;var type="";val v=StringBuilder();var formula=false
   val part=targets[id]?:fail("Tệp hỏng, không mở được")
   if(part.startsWith("xl/worksheets/"))xml(z,part,{n,a->when(n){
     "row"->{row=mutableMapOf();col=-1}
     "c"->{col=a.at("r")?.takeWhile{it in 'A'..'Z'}?.take(3)?.fold(0){x,c->x*26+(c-'A'+1)}?.minus(1)?:col+1;type=a.at("t")?:"n";v.clear();formula=false}
     "f"->formula=true
     "rPh"->hint++
    }},{n,t->if((n=="v"||n=="t")&&hint==0)v.append(t)},{n->when(n){
     "rPh"->hint--
     "c"->{
      val raw=v.toString();val bad=formula&&(stale||raw.isEmpty())||type=="e"
      if(bad||raw.isNotBlank()){count.one();row[col]=when{
       bad->Cell("",null,true)
       type=="n"->Cell(raw,exact(raw))
       type=="s"->shared.getOrNull(raw.trim().toIntOrNull()?:-1)?:fail("Tệp hỏng, không mở được")
       else->Cell(raw,null)}}
     }
     "row"->if(row.isNotEmpty())rows.add(row)
    }})
   Sheet(title,rows,hidden)
  }
 }
 // Chặn số mũ khổng lồ: cộng 1E999999999 là hết bộ nhớ.
 private fun exact(s:String)=s.trim().takeIf{it.length<=40}?.toBigDecimalOrNull()?.takeIf{it.scale() in -60..400}
}
// Gộp mọi khoảng trắng, kể cả xuống dòng trong ô.
private val spaces=Regex("[\\s\\p{Z}]+")
private fun key(s:String)=spaces.replace(Normalizer.normalize(s,Normalizer.Form.NFC)," ").trim().lowercase()
