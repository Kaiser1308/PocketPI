package vn.pocketpi.lab
import java.io.*
import java.math.BigDecimal
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.text.Normalizer
import java.util.zip.*
import javax.xml.parsers.SAXParserFactory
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
// value chỉ dùng để so, không được ghi vào đâu.
data class Reading(val source:String,val run:String,val at:Long,val value:String,val byApp:Boolean)
// spec: bản mục tiêu mà các phép kiểm được viết cho. Tiêu chí đã sửa thì phép kiểm cũ không dùng nữa.
data class Plan(val spec:GoalSpec,val checks:Map<String,List<Check>>)

// Kết quả của một tiêu chí. fingerprint null: app không đọc được tệp nên anh cũng không duyệt qua app được.
data class Finding(val criterion:Criterion,val version:Int,val run:String,val verdict:Verdict,val judge:Judge,val output:String,val fingerprint:String?,val note:String){
 val proof get()=Proof(criterion.id,version,verdict,judge,output,fingerprint?:"",note)
 // Đánh giá của anh, gắn với đúng bản tệp anh đã xem.
 fun answer(ok:Boolean,why:String=""):Proof{
  check(fingerprint!=null){"App chưa đọc được tệp này"};check(!ok||verdict!=Verdict.FAIL){"Chưa đạt: $note"}
  return proof.copy(verdict=if(ok)Verdict.PASS else Verdict.FAIL,judge=Judge.USER,note=why)
 }
}
// judge là USER: kết quả lấy từ đánh giá anh đã ghi. seen: dấu của mọi tệp đã đọc trong lần chấm này.
data class GoalReport(val findings:List<Finding>,val seen:Map<String,String?>){
 // Phần cần ghi vào store. Đánh giá còn hiệu lực của anh đã nằm trong store; ghi thêm gì sau nó là đè mất.
 val proofs get()=findings.filter{it.judge==Judge.CHECK}.map{it.proof}
 val done get()=findings.any{it.criterion.required}&&findings.all{!it.criterion.required||it.verdict==Verdict.PASS}
 val failed get()=findings.filter{it.verdict==Verdict.FAIL}
 // Chờ anh đánh giá.
 val ask get()=findings.filter{it.verdict==Verdict.UNKNOWN}
}

// parse: cỡ tệp lớn nhất app mở để kiểm. hash: lớn nhất để lấy dấu. unzip: tổng cỡ sau khi bung.
class GoalCheck(private val work:File,private val parse:Int=16_000_000,private val hash:Long=200_000_000,private val unzip:Int=32_000_000){
 private class Stop(val verdict:Verdict,m:String):Exception(m)
 private class Missing:Exception()
 private fun fail(m:String):Nothing=throw Stop(Verdict.FAIL,m)
 private fun unsure(m:String):Nothing=throw Stop(Verdict.UNKNOWN,m)
 // bad: có công thức nhưng chưa có kết quả tin được.
 private class Cell(val text:String,val num:BigDecimal?,val bad:Boolean=false)
 private class Sheet(val name:String,val rows:List<Map<Int,Cell>>)
 // Một bản chụp: dấu và nội dung lấy từ cùng những byte đã đọc.
 private class Doc(val name:String,val print:String?,val at:Long,val stop:Stop?,val sheets:List<Sheet>)

 // Dấu của tệp mẫu, lấy lúc anh chọn tệp.
 fun pin(path:String):String=load(path,false).let{d->require(d.stop==null){d.stop!!.message!!};d.print!!}

 // Chấm mọi tiêu chí trên bản tệp hiện tại, kể cả tiêu chí lượt trước đã đạt. Chỉ chấm cho lượt mới nhất.
 fun judge(g:Goal,run:String,attempts:List<Attempt>,evidence:List<Evidence>,plan:Plan,readings:List<Reading> =emptyList()):GoalReport{
  require(attempts.isNotEmpty()&&attempts.last().run==run){"Chỉ chấm được lượt mới nhất"}
  val docs=linkedMapOf<String,Doc>();val since=attempts.first().started
  val fresh=readings.filter{it.run==run&&it.at>=attempts.last().started}
  val list=g.criteria.map{c->
   val checks=if(plan.spec.request==g.request&&c in plan.spec.criteria)plan.checks[c.id].orEmpty() else emptyList()
   val f=grade(c,g.version,run,checks,since,docs,fresh)
   // Anh bổ sung được chỗ app không biết và chê được thứ app cho đạt, nhưng không lật được thứ app thấy sai.
   val user=evidence.lastOrNull{it.criterion==c.id&&!it.stale}?.takeIf{it.judge==Judge.USER&&it.fingerprint==f.fingerprint}
   if(user!=null&&(user.verdict==Verdict.FAIL||user.verdict==Verdict.PASS&&f.verdict==Verdict.UNKNOWN))f.copy(verdict=user.verdict,judge=Judge.USER,note=user.note) else f
  }
  return GoalReport(list,docs.mapValues{it.value.print})
 }
 // Gọi ngay trước khi ghi: tệp nào đổi từ lúc chấm thì không còn kết luận gì.
 fun verify(r:GoalReport):GoalReport{
  if(r.seen.all{(p,print)->load(p,false).print==print})return r
  return r.copy(findings=r.findings.map{if(it.fingerprint?.startsWith("run:")==true)it else it.copy(verdict=Verdict.UNKNOWN,judge=Judge.CHECK,note="Tệp đổi trong lúc chấm, cần chấm lại")})
 }

 private fun grade(c:Criterion,version:Int,run:String,checks:List<Check>,since:Long,docs:MutableMap<String,Doc>,readings:List<Reading>):Finding{
  val used=linkedSetOf<Doc>();val sources=linkedSetOf<String>();var mark:String?=null // mark: có phần nằm ngoài tệp, gắn với lượt này
  fun doc(path:String)=docs.getOrPut(path){load(path,true)}.also{used.add(it)}
  fun output(path:String)=doc(path).also{d->if(d.print==null||d.stop?.verdict==Verdict.FAIL)throw d.stop!!}
  val results=checks.ifEmpty{listOf(Check.Look(emptyList()))}.map{k->
   try{
    val outs=mutableListOf<Doc>()
    val note=when(k){
     is Check.Opens->{val d=output(k.path);outs.add(d);d.stop?.let{throw it};"Mở được, có nội dung"}
     is Check.Total->{val d=output(k.path);outs.add(d);total(d,k,::doc)}
     is Check.Observed->{
      sources.add("quan sát: ${k.source}");val x=readings.filter{it.source==k.source&&it.byApp}.maxByOrNull{it.at};mark=(mark?:"run:$run")+(x?.let{" at:${it.at}"}?:"")
      if(x==null)unsure(if(readings.any{it.source==k.source})"Mới có lời Pi kể lại, cần anh xác nhận" else "Lượt này chưa có quan sát độc lập, cần anh xác nhận")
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
  return Finding(c,version,run,verdict,Judge.CHECK,(used.map{it.name}+sources).joinToString(", ").take(1000),print,results.filter{it.first==verdict}.map{it.second}.distinct().joinToString(". ").take(NOTE))
 }
 // So với lúc mục tiêu bắt đầu, không phải lượt này: tệp lượt trước làm đúng thì vẫn tính.
 private fun old(docs:List<Doc>,since:Long)=docs.find{it.at<since}?.let{"${it.name} có từ trước khi bắt đầu mục tiêu"}

 // ── Tổng của một cột ──
 private class Sums(val rows:BigDecimal?,val total:BigDecimal?,val unsure:String?)
 private fun total(d:Doc,k:Check.Total,doc:(String)->Doc):String{
  val want=when(val e=k.expect){
   is Expect.Fixed->e.value
   is Expect.Source->{
    val s=doc(e.path);if(s.print!=e.fingerprint)unsure("Dữ liệu mẫu đã đổi hoặc không đọc được")
    s.stop?.let{unsure("Dữ liệu mẫu: ${it.message}")}
    val x=sums(s,e.sheet,e.column);x.unsure?.let{unsure("Dữ liệu mẫu: $it")}
    x.rows?:unsure("Dữ liệu mẫu không có số nào")
   }
  }
  d.stop?.let{throw it}
  fun off(v:BigDecimal)=(v-want).abs()>k.tolerance+v.abs().max(want.abs()).movePointLeft(15) // bỏ qua sai số của số thực 64 bit
  val x=sums(d,k.sheet,k.column)
  x.total?.let{if(off(it))fail("Dòng tổng ghi ${show(it)}, cần ${show(want)}")}
  x.unsure?.let{unsure(it)}
  x.rows?.let{if(off(it))fail("Các dòng cộng lại ${show(it)}, cần ${show(want)}")}
  if(x.rows==null&&x.total==null)unsure("Cột cần kiểm không có số nào")
  return "Tổng khớp ${show(want)}"
 }
 private fun show(v:BigDecimal)=v.stripTrailingZeros().let{if(it.precision()>30)"số quá dài" else it.toPlainString()}
 private fun key(s:String)=Normalizer.normalize(s,Normalizer.Form.NFC).replace('\u00a0',' ').trim().lowercase()
 private val totals=setOf("tổng","tổng cộng","tổng số","cộng","total","grand total","sum")
 private val almost=Regex("(tổng|cộng|total|subtotal|sub-total)([ :(].*)?")
 private fun sums(d:Doc,sheet:String?,column:String):Sums{
  val pages=d.sheets.filter{sheet==null||key(it.name)==key(sheet)};if(pages.isEmpty())unsure("Không thấy trang cần kiểm")
  val name=key(column)
  val heads=pages.mapNotNull{p->p.rows.indexOfFirst{r->r.values.any{key(it.text)==name}}.takeIf{it>=0}?.let{p to it}}
  if(heads.isEmpty())unsure("Không thấy cột cần kiểm");if(heads.size>1)unsure("Cột cần kiểm có ở nhiều trang")
  val (page,top)=heads.single();val col=page.rows[top].filter{key(it.value.text)==name}.keys.let{if(it.size>1)unsure("Có nhiều cột trùng tên");it.single()}
  var sum:BigDecimal?=null;var total:BigDecimal?=null;var count=0;var why:String?=null
  for(r in page.rows.drop(top+1)){
   val labels=r.filter{it.key!=col&&it.value.num==null}.map{key(it.value.text).trimEnd(':',' ')}
   val isTotal=labels.any{it in totals}
   if(!isTotal&&labels.any{almost.matches(it)}){why=why?:"Có dòng tổng phụ nên không cộng chắc được";continue}
   val c=r[col];if(c==null){if(isTotal)why=why?:"Dòng tổng chưa có số";continue}
   if(c.num==null){why=why?:if(c.bad)"Có công thức chưa có kết quả" else "Cột có ô không phải số hoặc không rõ dấu phân cách";continue}
   if(isTotal){count++;total=c.num} else sum=(sum?:BigDecimal.ZERO)+c.num
  }
  if(count>1)return Sums(sum,null,"Có nhiều dòng tổng")
  return Sums(sum,total,why)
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
   Files.newInputStream(f.toPath(),NOFOLLOW_LINKS).use{i->val b=ByteArray(65536);while(true){
    val k=i.read(b);if(k<0)break;n+=k;if(n>hash)unsure("Tệp quá lớn để kiểm")
    sum.update(b,0,k);if(open&&n<=parse)keep.write(b,0,k)}}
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
 private fun read(ext:String,b:ByteArray):List<Sheet>{
  val empty="Tệp không có nội dung"
  return when(ext){
   "xlsx","xlsm"->excel(unpack(b)).also{s->if(s.all{it.rows.isEmpty()})fail(empty)}
   "docx"->{var some=false;xml(unpack(b),"word/document.xml",{n,_->if(n=="drawing"||n=="pict")some=true},{_,t->if(t.isNotBlank())some=true});if(!some)fail(empty);emptyList()}
   "pptx"->{val z=unpack(b);var slides=0;xml(z,"ppt/presentation.xml",{n,_->if(n=="sldId")slides++});z.keys.filter{it.startsWith("ppt/slides/slide")}.forEach{xml(z,it)};if(slides==0)fail(empty);emptyList()}
   "csv","tsv"->listOf(Sheet("",csv(text(b),ext)))
   "txt","md"->{text(b);emptyList()}
   else->unsure("App chưa tự mở được loại tệp này")
  }
 }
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
 private fun csv(s:String,ext:String):List<Map<Int,Cell>>{
  val first=s.lineSequence().first{it.isNotBlank()}.replace(Regex("\"[^\"]*\""),"")
  val sep=if(ext=="tsv")'\t' else listOf(',',';','\t').maxByOrNull{c->first.count{it==c}}!!
  val rows=mutableListOf<Map<Int,Cell>>();var row=mutableMapOf<Int,Cell>();val cell=StringBuilder();var col=0;var quoted=false;val count=Count();var i=0
  fun end(){if(cell.isNotBlank()){count.one();row[col]=Cell(cell.toString(),number(cell.toString()))};cell.clear();col++}
  while(i<s.length){
   val c=s[i]
   when{
    quoted->if(c!='"')cell.append(c) else if(s.getOrNull(i+1)=='"'){cell.append(c);i++} else quoted=false
    c=='"'&&cell.isEmpty()->quoted=true
    c==sep->end()
    c=='\n'->{end();if(row.isNotEmpty())rows.add(row);row=mutableMapOf();col=0}
    c!='\r'->cell.append(c)
   };i++
  }
  if(quoted)unsure("Bảng thiếu dấu ngoặc kép");end();if(row.isNotEmpty())rows.add(row)
  return rows
 }
 // Bung trong RAM có giới hạn. Đọc hết mọi mục để CRC được kiểm.
 private fun unpack(b:ByteArray):Map<String,ByteArray>{
  val out=mutableMapOf<String,ByteArray>();var left=unzip;var n=0;val buf=ByteArray(65536)
  ZipInputStream(ByteArrayInputStream(b)).use{z->while(true){
   val e=z.nextEntry?:break;n++;val keep=if(e.name.endsWith(".xml")||e.name.endsWith(".rels"))ByteArrayOutputStream() else null
   while(true){val k=z.read(buf);if(k<0)break;left-=k;if(left<0)unsure("Tệp bung ra quá lớn để kiểm");keep?.write(buf,0,k)}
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
    override fun startElement(u:String,l:String,q:String,a:Attributes){at.addLast(l);start(l,a)}
    override fun endElement(u:String,l:String,q:String){at.removeLast();end(l)}
    override fun characters(c:CharArray,o:Int,n:Int)=text(at.last(),String(c,o,n))
    override fun resolveEntity(p:String?,s:String?)=InputSource(StringReader(""))
   }
   contentHandler=h;entityResolver=h;errorHandler=h
  }.parse(InputSource(ByteArrayInputStream(b)))
 }
 private fun Attributes.at(n:String)=(0 until length).firstOrNull{getLocalName(it)==n}?.let{getValue(it)}
 // Lấy giá trị gốc trong ô. Office.kt thì làm tròn và cắt bớt để hiển thị nên không dùng để chấm được.
 private fun excel(z:Map<String,ByteArray>):List<Sheet>{
  val names=mutableListOf<Pair<String,String>>();var stale=false
  xml(z,"xl/workbook.xml",{n,a->if(n=="sheet")names.add((a.at("name")?:"") to (a.at("id")?:""));if(n=="calcPr")stale=a.at("fullCalcOnLoad") in listOf("1","true")})
  val targets=mutableMapOf<String,String>()
  xml(z,"xl/_rels/workbook.xml.rels",{n,a->if(n=="Relationship")targets[a.at("Id")?:""]=(a.at("Target")?:"").let{if(it.startsWith("/"))it.drop(1) else "xl/$it"}})
  val shared=mutableListOf<String>();val s=StringBuilder();var hint=0
  if("xl/sharedStrings.xml" in z)xml(z,"xl/sharedStrings.xml",{n,_->if(n=="si")s.clear();if(n=="rPh")hint++},{n,t->if(n=="t"&&hint==0)s.append(t)},{n->if(n=="rPh")hint--;if(n=="si")shared.add(s.toString())})
  val count=Count()
  return names.map{(title,id)->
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
       type=="s"->Cell(shared.getOrNull(raw.trim().toIntOrNull()?:-1)?:fail("Tệp hỏng, không mở được"),null)
       else->Cell(raw,null)}}
     }
     "row"->if(row.isNotEmpty())rows.add(row)
    }})
   Sheet(title,rows)
  }
 }
 // Chặn số mũ khổng lồ: cộng 1E999999999 là hết bộ nhớ.
 private fun exact(s:String)=s.trim().takeIf{it.length<=40}?.toBigDecimalOrNull()?.takeIf{it.scale() in -60..400}
}
