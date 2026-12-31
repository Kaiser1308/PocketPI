package vn.pocketpi.lab
import java.io.*
import java.math.*
import java.util.zip.*
import org.json.*
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParser.*

// Đọc nhanh Excel, Word, PowerPoint: chỉ lấy chữ, số và bảng. Tệp Office là zip chứa XML.
object Office{
 class TooBig(m:String="Tệp quá lớn để xem trong app."):IOException(m)
 private const val ROWS=500;private const val COLS=50;private const val SHEETS=20;private const val CHARS=600_000
 // Chặn zip nhỏ nhưng bung ra rất lớn.
 private class Capped(i:InputStream,var left:Long=80_000_000):FilterInputStream(i){
  private fun took(n:Int):Int{if(n>0){left-=n;if(left<0)throw TooBig()};return n}
  override fun read():Int{val v=super.read();if(v>=0)took(1);return v}
  override fun read(b:ByteArray,o:Int,n:Int)=took(super.read(b,o,n))
 }
 private fun ZipFile.xml(name:String,step:(XmlPullParser,Int)->Boolean):Boolean{
  val e=getEntry(name.trimStart('/'))?:return false
  Capped(getInputStream(e)).use{i->val x=android.util.Xml.newPullParser();x.setInput(i,null);while(true){val t=x.next();if(t==END_DOCUMENT||!step(x,t))break}}
  return true
 }
 private fun XmlPullParser.at(n:String):String?{for(i in 0 until attributeCount)if(getAttributeName(i)==n)return getAttributeValue(i);return null}

 fun entries(f:File)=ZipFile(f).use{z->val a=JSONArray();for(e in z.entries()){if(a.length()>=500)break;if(!e.isDirectory)a.put(obj("name" to e.name.take(300),"size" to e.size))};a}

 // --- Excel
 private val builtin=mapOf(1 to "0",2 to "0.00",3 to "#,##0",4 to "#,##0.00",9 to "0%",10 to "0.00%",14 to "d/m/y",15 to "d/m/y",16 to "d/m",17 to "m/y",18 to "h:mm",19 to "h:mm",20 to "h:mm",21 to "h:mm",22 to "d/m/y h:mm",37 to "#,##0",38 to "#,##0",39 to "#,##0.00",40 to "#,##0.00",41 to "#,##0",42 to "#,##0",43 to "#,##0.00",44 to "#,##0.00",45 to "h:mm",46 to "h:mm",47 to "h:mm")
 // Hiện số theo kiểu Việt Nam: 3.500.000 và 12,5%.
 fun number(raw:String,code:String?):String{
  val v=raw.toBigDecimalOrNull()?:return raw
  fun plain(d:BigDecimal)=d.round(MathContext(15)).stripTrailingZeros().toPlainString().replace('.',',')
  if(code==null||code.equals("General",true)||code=="@")return plain(v)
  var before="";var after="";val mask=StringBuilder();var i=0
  val part=code.substringBefore(';')
  while(i<part.length){
   var lit=""
   when(part[i]){
    '"'->{val e=part.indexOf('"',i+1).let{if(it<0)part.length else it};lit=part.substring(i+1,e);i=e}
    '['->{val e=part.indexOf(']',i).let{if(it<0)part.length else it};val s=part.substring(i+1,e);if(s.startsWith("$"))lit=s.drop(1).substringBefore('-');i=e}
    '\\'->{i++;lit=part.getOrNull(i)?.toString()?:""}
    '_','*'->i++
    '$'->lit="$"
    else->mask.append(part[i])
   }
   if(mask.none{it=='0'||it=='#'})before+=lit else after+=lit
   i++
  }
  val m=mask.toString().lowercase()
  if('#' !in m&&m.any{it in "ymdhs"}){
   val time=java.time.LocalDateTime.of(1899,12,30,0,0).plusSeconds(v.multiply(BigDecimal(86400)).setScale(0,RoundingMode.HALF_UP).toLong())
   val day=if('d' in m)"dd/MM/yyyy" else if('y' in m)"MM/yyyy" else ""
   return time.format(java.time.format.DateTimeFormatter.ofPattern(listOf(day,if('h' in m||'s' in m)"HH:mm" else "").filter{it.isNotEmpty()}.joinToString(" ").ifEmpty{"dd/MM/yyyy"}))
  }
  // Kiểu hiếm (phân số, chia nghìn, số mũ): hiện số gốc, thà thô còn hơn sai.
  if(m.none{it=='0'||it=='#'}||m.any{it in "e?/"}||Regex(",(?![#0])").containsMatchIn(m))return plain(v)
  val n=if('%' in m)v.movePointRight(2) else v
  val digits=m.substringAfter('.',"").count{it=='0'||it=='#'}
  val s=java.text.DecimalFormat(if(',' in m.substringBefore('.'))"#,##0" else "0",java.text.DecimalFormatSymbols(java.util.Locale.ROOT).apply{groupingSeparator='.';decimalSeparator=','})
  s.minimumFractionDigits=digits;s.maximumFractionDigits=digits;s.roundingMode=RoundingMode.HALF_UP
  return before+s.format(n)+(if('%' in m)"%" else "")+after
 }
 private fun column(ref:String):Int{var n=0;for(c in ref){if(c !in 'A'..'Z')break;n=n*26+(c-'A'+1)};return n-1}
 fun sheets(f:File):JSONArray=ZipFile(f).use{z->
  val names=mutableListOf<Pair<String,String>>();var stale=false
  z.xml("xl/workbook.xml"){x,t->if(t==START_TAG){if(x.name=="sheet")names.add((x.at("name")?:"") to (x.at("id")?:""));if(x.name=="calcPr")stale=x.at("fullCalcOnLoad") in listOf("1","true")};true}
  val targets=mutableMapOf<String,String>()
  z.xml("xl/_rels/workbook.xml.rels"){x,t->if(t==START_TAG&&x.name=="Relationship")targets[x.at("Id")?:""]=(x.at("Target")?:"").let{if(it.startsWith("/"))it.drop(1) else "xl/$it"};true}
  val custom=mutableMapOf<Int,String>();val styles=mutableListOf<String?>();var inside=false
  z.xml("xl/styles.xml"){x,t->
   if(x.name=="cellXfs")inside=t==START_TAG
   if(t==START_TAG&&x.name=="numFmt")x.at("numFmtId")?.toIntOrNull()?.let{custom[it]=x.at("formatCode")?:"General"}
   if(t==START_TAG&&inside&&x.name=="xf")styles.add(x.at("numFmtId")?.toIntOrNull()?.let{custom[it]?:builtin[it]})
   true}
  val shared=mutableListOf<String>();var item:StringBuilder?=null;var on=false;var chars=0;var phonetic=false
  z.xml("xl/sharedStrings.xml"){x,t->
   when(t){
    START_TAG->when(x.name){"si"->item=StringBuilder();"t"->on=true;"rPh"->phonetic=true}
    TEXT->if(on&&!phonetic)item?.append(x.text)
    END_TAG->when(x.name){"t"->on=false;"rPh"->phonetic=false;"si"->{shared.add(item.toString().take(2000));chars+=item!!.length;if(chars>20_000_000)throw TooBig()}}
   };true}
  var total=0
  JSONArray(names.take(SHEETS).map{(title,id)->
   val rows=mutableListOf<Array<String?>>();var cut=false;var formulas=false
   var row=-1;var col=-1;var type="";var style=0;var value:StringBuilder?=null;var formula:StringBuilder?=null;var into:StringBuilder?=null
   z.xml(targets[id]?:""){x,t->
    when(t){
     START_TAG->when(x.name){
      "row"->{row=x.at("r")?.toIntOrNull()?.minus(1)?:row+1;col=-1;if(row>=ROWS){cut=true;return@xml false}}
      "c"->{col=x.at("r")?.let{column(it)}?:col+1;type=x.at("t")?:"n";style=x.at("s")?.toIntOrNull()?:0;value=null;formula=null}
      "v","t"->{if(value==null)value=StringBuilder();into=value}
      "f"->{formula=StringBuilder();into=formula}
     }
     TEXT->into?.append(x.text)
     END_TAG->{
      if(x.name in listOf("v","t","f"))into=null
      if(x.name=="c"&&row>=0){
       if(col !in 0 until COLS){cut=true;return@xml true}
       val v=value?.toString();val fx=formula?.toString()
       // Tệp do script tạo thường chưa có kết quả công thức, số 0 ghi sẵn trong đó là giả.
       val shown=if(fx!=null&&(stale||v.isNullOrEmpty())){formulas=true;if(fx.isEmpty())"=…" else "=$fx"} else when(type){
        "s"->shared.getOrNull(v?.toIntOrNull()?:-1)
        "b"->if(v=="1")"TRUE" else "FALSE"
        "n"->v?.let{number(it,styles.getOrNull(style))}
        else->v
       }?.take(2000)
       if(!shown.isNullOrEmpty()){
        total+=shown.length;if(total>CHARS){cut=true;return@xml false}
        while(rows.size<=row)rows.add(arrayOfNulls(COLS));rows[row][col]=shown
       }
      }
     }
    };true}
   val width=(rows.maxOfOrNull{r->r.indexOfLast{it!=null}}?:-1)+1
   obj("name" to title,"rows" to JSONArray(rows.map{r->JSONArray(r.take(width).map{it?:""})}),"cut" to cut,"formulas" to formulas)
  })
 }

 // --- Word, PowerPoint: danh sách khối {t: h|p|li|table}
 private class Blocks{
  val out=JSONArray();var chars=0
  fun add(t:String,s:String,n:Int=0):Boolean{if(s.isNotBlank()){chars+=s.length;out.put(obj("t" to t,"s" to s.trim('\n'),"n" to n))};return room()}
  fun room():Boolean{if(chars<CHARS&&out.length()<4000)return true;out.put(obj("t" to "cut"));return false}
 }
 fun word(f:File):JSONArray=ZipFile(f).use{z->
  val b=Blocks();val p=StringBuilder();var kind="p";var level=0;var on=false;var old=0;var depth=0;var stops=false
  var table=JSONArray();var row=JSONArray();val cell=StringBuilder()
  val found=z.xml("word/document.xml"){x,t->
   if(x.name=="Fallback")old+=if(t==START_TAG)1 else if(t==END_TAG)-1 else 0
   if(old>0)return@xml true
   when(t){
    START_TAG->when(x.name){
     "p"->if(depth==0){p.clear();kind="p";level=0}
     "pStyle"->x.at("val")?.let{s->if(s.equals("Title",true)){kind="h";level=1} else Regex("(?i)heading([1-6])").matchEntire(s)?.let{kind="h";level=it.groupValues[1].toInt()};if(s.startsWith("List",true)&&kind=="p")kind="li"}
     "numPr"->if(kind=="p")kind="li"
     "t"->on=true
     "tabs"->stops=true
     "tab"->if(!stops)(if(depth>0)cell else p).append("\t")
     "br","cr"->(if(depth>0)cell else p).append("\n")
     "tbl"->{if(depth==0)table=JSONArray();depth++}
     "tr"->if(depth==1)row=JSONArray()
     "tc"->if(depth==1)cell.clear()
    }
    TEXT->if(on)(if(depth>0)cell else p).append(x.text)
    END_TAG->when(x.name){
     "t"->on=false
     "tabs"->stops=false
     "p"->if(depth>0)cell.append("\n") else return@xml b.add(kind,p.toString(),level)
     "tc"->if(depth==1){row.put(cell.toString().trim());b.chars+=cell.length}
     "tr"->if(depth==1&&table.length()<ROWS)table.put(row)
     "tbl"->{depth--;if(depth==0){if(table.length()>0)b.out.put(obj("t" to "table","rows" to table));return@xml b.room()}}
    }
   };true}
  if(!found)throw IOException()
  b.out
 }
 fun slides(f:File):JSONArray=ZipFile(f).use{z->
  val order=mutableListOf<String>();val targets=mutableMapOf<String,String>()
  if(!z.xml("ppt/presentation.xml"){x,t->if(t==START_TAG&&x.name=="sldId")(0 until x.attributeCount).firstOrNull{x.getAttributeName(it)=="id"&&!x.getAttributeNamespace(it).isNullOrEmpty()}?.let{order.add(x.getAttributeValue(it))};true})throw IOException()
  z.xml("ppt/_rels/presentation.xml.rels"){x,t->if(t==START_TAG&&x.name=="Relationship")targets[x.at("Id")?:""]=(x.at("Target")?:"").let{if(it.startsWith("/"))it.drop(1) else "ppt/$it"};true}
  val b=Blocks()
  for((i,id) in order.withIndex()){
   if(!b.add("h","Trang ${i+1}",2))break
   val p=StringBuilder();var on=false;var title=false;var go=true
   z.xml(targets[id]?:""){x,t->
    when(t){
     START_TAG->when(x.name){"sp"->title=false;"ph"->title=x.at("type") in listOf("title","ctrTitle");"p"->p.clear();"t"->on=true;"br"->p.append("\n")}
     TEXT->if(on)p.append(x.text)
     END_TAG->when(x.name){"t"->on=false;"p"->{go=b.add(if(title)"h" else "p",p.toString(),3);p.clear()}}
    };go}
   if(!go)break
  }
  b.out
 }
}
