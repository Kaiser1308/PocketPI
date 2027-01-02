package vn.pocketpi.lab
import java.io.*
import org.json.*

// Server SSH đã lưu. Pi chỉ biết số, tên, địa chỉ, tài khoản và ghi chú; mật khẩu và khóa ở lại trong app.
fun Core.servers():JSONArray=JSONArray(prefs.getString("servers","[]"))
private fun JSONArray.items()=(0 until length()).map{getJSONObject(it)}
fun Core.server(n:Int)=servers().items().firstOrNull{it.getInt("n")==n}
private fun Core.putServer(n:Int,v:JSONObject?){
 val rest=servers().items().filter{it.getInt("n")!=n}
 prefs.edit().putString("servers",JSONArray((rest+listOfNotNull(v)).sortedBy{it.getInt("n")}).toString()).commit()
}
// Những gì được phép đưa cho Pi.
fun Core.serversForPi()=JSONArray(servers().items().map{s->obj("n" to s.getInt("n"),"label" to s.getString("label"),"address" to s.getString("user")+"@"+s.getString("host")+":"+s.getInt("port"),"note" to s.optString("note"))})
fun Core.showServers()=emit("servers",JSONArray(servers().items().map{s->JSONObject(s.toString()).apply{remove("secret");put("trusted",s.has("hostKey"));remove("hostKey")}}))
fun Core.saveServer(o:JSONObject){
 val old=if(o.has("n"))server(o.getInt("n"))?:error("Mẫu này không còn") else null
 val label=o.getString("label").trim();val host=o.getString("host").trim();val user=o.getString("user").trim();val note=o.optString("note").trim()
 val port=o.optString("port").trim().ifEmpty{"22"}.toIntOrNull()?:0
 require(label.length in 1..60&&!label.contains('\n')){"Đặt tên cho mẫu, tối đa 60 ký tự"}
 require(host.matches(Regex("[a-zA-Z0-9._:%-]{1,253}"))&&!host.startsWith("-")){"Địa chỉ server không hợp lệ"}
 require(user.matches(Regex("[a-zA-Z0-9._@\\\\$-]{1,64}"))&&!user.startsWith("-")){"Tên tài khoản không hợp lệ"}
 require(port in 1..65535){"Cổng không hợp lệ"}
 require(note.length<=500){"Ghi chú tối đa 500 ký tự"}
 require(servers().items().none{it!=old&&it.getInt("n")!=old?.getInt("n")&&it.getString("label").equals(label,true)}){"Đã có mẫu tên này"}
 val kind=o.getString("kind");require(kind=="password"||kind=="key")
 val typed=o.optString(kind);val phrase=o.optString("passphrase")
 require(typed.length<=65536)
 // Bỏ trống thì giữ bí mật cũ, trừ khi đổi nơi nhận nó.
 val same=old!=null&&old.getString("kind")==kind&&old.getString("host")==host&&old.getInt("port")==port&&old.getString("user")==user
 require(typed.isNotEmpty()||same){if(kind=="key")"Dán khóa SSH riêng" else "Nhập mật khẩu"}
 val secret=if(typed.isEmpty())old!!.getString("secret").let{if(phrase.isEmpty())it else secure(JSONObject(secure(it,false)).put("passphrase",phrase).toString(),true)} else secure(obj("value" to typed,"passphrase" to phrase).toString(),true)
 val n=old?.getInt("n")?:prefs.getInt("serverNext",1)
 val v=obj("n" to n,"label" to label,"host" to host,"port" to port,"user" to user,"note" to note,"kind" to kind,"secret" to secret)
 if(old!=null&&old.has("hostKey")&&old.getString("host")==host&&old.getInt("port")==port&&!o.optBoolean("forget"))v.put("hostKey",old.getString("hostKey"))
 // Số không dùng lại: xóa mẫu 1 thì mẫu 2 vẫn là mẫu 2.
 if(old==null)prefs.edit().putInt("serverNext",n+1).commit()
 retire();putServer(n,v);showServers();emit("toast","Đã lưu mẫu $n")
}
fun Core.deleteServer(n:Int){retire();putServer(n,null);showServers()}
private fun Core.link(s:JSONObject,secret:JSONObject):SshLink{
 val n=s.getInt("n");val key=s.getString("kind")=="key";val value=secret.getString("value")
 return SshLink(SshAccount(s.getString("host"),s.getInt("port"),s.getString("user"),if(key)null else value,if(key)value.trim()+"\n" else null,secret.optString("passphrase").ifEmpty{null},s.optString("hostKey").ifEmpty{null}),{cancel}){kind,print,entry->
  // Luôn hỏi, kể cả khi toàn quyền: đồng ý nhầm là gửi mật khẩu cho máy lạ.
  val yes=question("Kết nối lần đầu tới mẫu $n?",s.getString("label")+"\n"+s.getString("host")+":"+s.getInt("port")+"\n\nVân tay $kind\n$print\n\nChỉ đồng ý khi đúng là server của anh.",false)!=0
  if(yes)server(n)?.let{putServer(n,it.put("hostKey",entry))}
  yes
 }
}
fun Core.testServer(n:Int){
 val s=server(n)?:error("Mẫu này không còn")
 job{
  state("Đang kết nối "+s.getString("label")+"…")
  link(s,JSONObject(secure(s.getString("secret"),false))).use{it.check()}
  emit("toast","✓ Đăng nhập được "+s.getString("label"))
 }
}
fun Core.closeLinks(){synchronized(links){links.values.forEach{runCatching{it.first.close()}};links.clear()}}
// Pi gọi công cụ ssh. Trả về chữ cho Pi đọc, không ném lỗi ra ngoài.
fun Core.sshCall(raw:String,probe:Probe?=null,touch:()->Unit):JSONObject=try{
 if(probe?.step()==true)throw IOException(ENOUGH) // đếm cả lời gọi sai tham số
 val o=JSONObject(raw)
 val s=server(o.getInt("server"))?:throw IOException("Không có mẫu số "+o.getInt("server")+".")
 val n=s.getInt("n")
 val command=o.getString("command");require(command.isNotBlank()){"Thiếu lệnh."}
 // Hộp xác nhận phải hiện trọn lệnh.
 require(command.length<=8000){"Lệnh quá dài. Ghi script vào /work rồi gửi bằng stdin_file."}
 val from=o.optString("stdin_file").ifEmpty{null}?.let{workFile(it).also{f->require(f.isFile){"Không thấy tệp "+it}}}
 val to=o.optString("stdout_file").ifEmpty{null}?.let{workFile(it).also{f->require(!f.exists()){"Đã có tệp $it. Chọn tên khác."};require(f.parentFile!!.isDirectory){"Chưa có thư mục chứa $it"}}}
 val seconds by lazy{o.optInt("timeout",60).coerceIn(1,300).let{if(probe==null)it else minOf(it,probe.left())}} // tính sau khi anh duyệt
 val about=s.getString("label")+"\n"+s.getString("user")+"@"+s.getString("host")+":"+s.getInt("port")+"\n\n"+command+
  (from?.let{"\n\nGửi lên: /work/"+it.relativeTo(work).path+" (${it.length()} byte)"}?:"")+(to?.let{"\n\nTải về: /work/"+it.relativeTo(work).path}?:"")
 val title="Chạy lệnh trên mẫu $n?"
 if(probe==null){if(!approve(title,about,"ssh$n"))throw IOException("Người dùng không cho phép. Dừng thao tác này.")}
 else survey(probe,title,about,"ssh$n",command.takeIf{from==null&&to==null})?.let{throw IOException(it)}
 val secret=JSONObject(secure(s.getString("secret"),false))
 val l=synchronized(links){links[n]?.takeIf{it.second==s.getString("secret")}?.first}?:link(s,secret).also{synchronized(links){links[n]=Pair(it,s.getString("secret"))}}
 state("Đang chạy trên "+s.getString("label")+"…")
 if(to!=null)touch()
 val part=to?.let{File.createTempFile(".ssh",".part",it.parentFile)}
 val r=try{
  val r=if(from==null&&part==null)l.run(command,seconds) else {
   val input=from?.inputStream()
   try{(part?.let{Limited(it.outputStream(),minOf(500_000_000L,filesDir.usableSpace-100_000_000L))}).let{out->try{l.run(command,seconds,input,out)}finally{out?.close()}}}finally{input?.close()}
  }
  // Đứt mạng giữa lệnh thì JSch không báo lỗi, chỉ thiếu mã thoát. Chat thường vẫn thấy [exit -1] như cũ.
  if(probe!=null&&r.exit==-1)throw IOException("Kết nối bị ngắt giữa chừng nên chưa đọc được hết.")
  if(part!=null)check(part.renameTo(to)){"Không ghi được tệp"}
  r
 }catch(e:Exception){probe?.lost(n);throw e}finally{part?.delete()}
 probe?.reached(n,answered(command,r.exit),r.out)
 var text=r.out
 for(k in listOf("value","passphrase"))secret.optString(k).let{if(it.length>=4)text=text.replace(it,"***")}
 obj("text" to text+(if(to!=null)"\nĐã lưu ${to.length()} byte vào /work/"+to.relativeTo(work).path else "")+"\n[exit ${r.exit}]","failed" to (r.exit!=0))
}catch(e:Exception){obj("text" to (e.message?:"Lỗi SSH"),"failed" to true)}finally{state("Pi đang làm việc…")}
private fun Core.workFile(path:String)=local(path.removePrefix("/work/").also{require(!it.startsWith("/")&&it.isNotBlank()){"Tệp phải nằm trong /work"}})
private class Limited(val o:OutputStream,var left:Long):OutputStream(){
 override fun write(b:Int)=write(byteArrayOf(b.toByte()),0,1)
 override fun write(b:ByteArray,off:Int,len:Int){left-=len;if(left<0)throw IOException("Tệp quá lớn, tối đa 500 MB hoặc hết chỗ trống.");o.write(b,off,len)}
 override fun close()=o.close()
}
// Mọi bí mật app đang giữ. Kho ghi chú và mục tiêu dùng để không lỡ lưu hay gửi đi.
fun Core.secrets(token:String?=null):List<String>{
 val list=mutableListOf(key,token?:runCatching{secure(prefs.getString("notesToken","")!!,false)}.getOrDefault(""));val rows=servers()
 for(i in 0 until rows.length())runCatching{JSONObject(secure(rows.getJSONObject(i).getString("secret"),false)).let{list.add(it.optString("value"));list.add(it.optString("passphrase"))}}
 return list.map{it.trim()}.filter{it.length>=6}
}
