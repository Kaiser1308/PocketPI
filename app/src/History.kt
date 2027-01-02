package vn.pocketpi.lab
import java.io.*
import kotlin.concurrent.thread
import org.json.*

// Danh sách phiên và nội dung hội thoại đọc từ tệp JSONL của Pi.
fun Core.recordFile(id:String,at:Long)=File(filesDir,"run-$id-$at.json")
fun Core.thinking(a:JSONArray)=buildString{
 for(i in 0 until a.length()){
  val c=a.optJSONObject(i)?:continue
  if(c.optString("type")=="thinking"&&!c.optBoolean("redacted"))append(c.optString("thinking","").take(12000))
 }
}.take(12000)
// Đang chạy một lượt thì tệp phiên chỉ đọc tới đầu lượt đó, phần sau lấy từ `turn`.
// attach: Main vừa mở, giao diện chưa biết gì.
fun Core.history(attach:Boolean=false){
 val current=sid
 val f=session
 val ticket=++seq
 val now=turn
 val end=now?.from?:f.length()
 emit("history",JSONArray())
 thread{
  val items=java.util.ArrayDeque<String>()
  var n=0
  runCatching{
   if(f.isFile&&f.canonicalFile==f.absoluteFile)newestLines(f,end){line->
    if(line.length<4000000&&line.contains("\"message\"")&&!line.contains("\"message\":{\"role\":\"system\"")){
     val m=runCatching{JSONObject(line).optJSONObject("message")}.getOrNull()
     if(m!=null&&m.optString("role") in listOf("user","assistant","toolResult")){
      val content=m.optJSONArray("content")
      if(m.optString("role")=="assistant"){
       val record=recordFile(current,m.optLong("timestamp"))
       if(record.isFile)runCatching{
        val data=JSONObject(record.readText())
        val outputs=data.optJSONArray("files")?:JSONArray()
        for(j in outputs.length()-1 downTo 0){
         val path=outputs.getJSONObject(j).getString("path")
         if(!runCatching{local(path).isFile}.getOrDefault(false))outputs.remove(j)
        }
        m.put("run",data)
       }
       if(content!=null)m.put("thought",thinking(content))
      }
      if(content!=null)for(i in content.length()-1 downTo 0){
       val c=content.optJSONObject(i)?:continue
       when(c.optString("type")){
        "text"->c.put("text",c.optString("text").take(if(m.optString("role")=="toolResult")6000 else 60000))
        "toolCall"->c.put("arguments",(c.opt("arguments")?.toString()?:"").take(4000))
        else->content.remove(i)
       }
      }
      m.remove("response");m.remove("details")
      val row=m.toString()
      if(row.length+n>700000)return@newestLines false
      items.addFirst(row);n+=row.length
     }
    }
    ticket==seq&&items.size<160&&n<700000
   }
  }.onFailure{say("Không đọc được lịch sử")}
  val json=items.joinToString(",","{\"type\":\"history\",\"v\":[","]}")
  runOnUiThread{when{
   ticket!=seq||current!=sid->{}
   now!==turn->history(attach)
   now!=null->{show(json);emit("user",now.msg);emit("busy",true);now.rows.toList().forEach{(t,v)->push(t,v)}}
   !busy->show(json)
   attach->{show(json);emit("busy",true)}
  }}
 }
}
fun Core.sessions(){
 val ids=home.listFiles().orEmpty().filter{it.extension=="jsonl"&&good(it.nameWithoutExtension)}.map{it.nameWithoutExtension to it.lastModified()}.sortedByDescending{it.second}.map{it.first}
 emit("sessions",JSONArray((listOf(sid)+ids).distinct().map{obj("id" to it,"title" to prefs.getString(it,if(it=="pocket")"Hội thoại v0.1" else "Cuộc trò chuyện mới")!!)}))
}

// Read backwards by block, joining split UTF-8 lines before decoding.
fun newestLines(f:File, upTo:Long=f.length(), accept:(String)->Boolean){
 RandomAccessFile(f,"r").use{r->
  var pos=minOf(upTo,r.length())
  val buf=ByteArray(32768)
  val parts=java.util.ArrayDeque<ByteArray>()
  var size=0L
  fun segment(from:Int,to:Int){
   size+=to-from
   if(size<=4000000L&&to>from)parts.addFirst(buf.copyOfRange(from,to))
  }
  fun finish():Boolean{
   val ok=if(size in 1..4000000L){
    val line=if(parts.size==1)parts.first else ByteArray(size.toInt()).also{b->
     var i=0;for(p in parts){p.copyInto(b,i);i+=p.size}
    }
    accept(String(line,Charsets.UTF_8))
   }else true
   parts.clear();size=0;return ok
  }
  while(pos>0){
   var end=minOf(buf.size.toLong(),pos).toInt()
   pos-=end;r.seek(pos);r.readFully(buf,0,end)
   for(i in end-1 downTo 0)if(buf[i]==10.toByte()){
    segment(i+1,end);if(!finish())return;end=i
   }
   segment(0,end)
  }
  finish()
 }
}
