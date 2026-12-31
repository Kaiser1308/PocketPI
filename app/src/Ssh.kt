package vn.pocketpi.lab
import com.jcraft.jsch.*
import java.io.*
import java.security.MessageDigest
import java.util.Base64

// Kết nối SSH bằng JSch. Không phụ thuộc Android để test được với server thật trên máy tính.
class SshAccount(val host:String,val port:Int,val user:String,val password:String?,val key:String?,val passphrase:String?,val hostKey:String?)
class SshResult(val exit:Int,val out:String)
// Giữ phần đầu và phần cuối của đầu ra dài.
class Clip(val head:Int=20000,val tail:Int=8000):OutputStream(){
 private val a=ByteArrayOutputStream();private val ring=ByteArray(tail);private var n=0L
 override fun write(b:Int){write(byteArrayOf(b.toByte()),0,1)}
 @Synchronized override fun write(b:ByteArray,off:Int,len:Int){
  val k=minOf(len,head-a.size());a.write(b,off,k)
  for(i in off+k until off+len)ring[(n++%tail).toInt()]=b[i]
 }
 @Synchronized fun text():String{
  if(n<=tail)return String(a.toByteArray()+ring.copyOf(n.toInt()))
  val s=(n%tail).toInt()
  return String(a.toByteArray())+"\n… bỏ ${n-tail} byte …\n"+String(ring.copyOfRange(s,tail)+ring.copyOf(s))
 }
}
class SshLink(private val a:SshAccount,private val stopped:()->Boolean,private val trust:(kind:String,print:String,entry:String)->Boolean):Closeable{
 private var session:Session?=null
 private var refused:String?=null
 private inner class Hosts:HostKeyRepository{
  override fun check(host:String,key:ByteArray):Int{
   val entry=Base64.getEncoder().encodeToString(key)
   if(a.hostKey!=null){
    if(a.hostKey==entry)return HostKeyRepository.OK
    refused="Khóa của server đã đổi so với lần trước nên không kết nối. Nếu đúng là server vừa cài lại, sửa mẫu và chọn Quên khóa server.";return HostKeyRepository.CHANGED
   }
   val print="SHA256:"+Base64.getEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(key))
   val kind=DataInputStream(key.inputStream()).run{String(ByteArray(readInt()).also{readFully(it)})}
   if(trust(kind,print,entry))return HostKeyRepository.OK
   refused="Chưa tin server này nên không kết nối.";return HostKeyRepository.NOT_INCLUDED
  }
  override fun getHostKey():Array<HostKey> =getHostKey(null,null)
  // Nhờ vậy JSch xin đúng loại khóa đã lưu.
  override fun getHostKey(h:String?,type:String?):Array<HostKey> =if(a.hostKey==null)emptyArray() else arrayOf(HostKey(h?:a.host,Base64.getDecoder().decode(a.hostKey))).filter{type==null||it.type==type}.toTypedArray()
  override fun add(k:HostKey?,u:UserInfo?){}
  override fun remove(h:String?,t:String?){}
  override fun remove(h:String?,t:String?,k:ByteArray?){}
  override fun getKnownHostsRepositoryID()="PocketPi"
 }
 // Chỉ trả lời một câu hỏi mật khẩu, một lần.
 private inner class Answer:UserInfo,UIKeyboardInteractive{
  private var used=false
  override fun promptKeyboardInteractive(d:String?,n:String?,i:String?,prompt:Array<String>,echo:BooleanArray):Array<String>?{
   if(prompt.isEmpty())return emptyArray()
   if(used||a.password==null||prompt.size!=1||echo[0])return null
   used=true;return arrayOf(a.password)
  }
  override fun getPassword()=a.password
  override fun getPassphrase():String?=null
  override fun promptPassword(m:String?)=false
  override fun promptPassphrase(m:String?)=false
  override fun promptYesNo(m:String?)=false
  override fun showMessage(m:String?){}
 }
 private fun open():Session{
  session?.let{if(it.isConnected)return it}
  val j=JSch();j.hostKeyRepository=Hosts()
  if(a.key!=null)try{j.addIdentity("key",a.key.toByteArray(),null,a.passphrase?.toByteArray())}
   catch(e:JSchException){throw IOException("Không đọc được khóa SSH. Kiểm tra lại nội dung khóa và mật khẩu của khóa.")}
  val s=j.getSession(a.user,a.host,a.port);session=s
  s.setConfig("StrictHostKeyChecking","yes")
  s.setConfig("PreferredAuthentications",if(a.key!=null)"publickey" else "password,keyboard-interactive")
  s.setConfig("NumberOfPasswordPrompts","1")
  if(a.password!=null)s.setPassword(a.password)
  s.userInfo=Answer()
  s.serverAliveInterval=15000
  try{s.connect(20000)}catch(e:JSchException){
   s.disconnect();session=null
   val m=e.message.orEmpty()
   throw IOException(refused?:when{
    m.startsWith("Auth fail")||m.startsWith("Auth cancel")||m.startsWith("Too many auth")||"USERAUTH fail" in m -> "Server từ chối đăng nhập. Kiểm tra tài khoản và "+if(a.key!=null)"khóa." else "mật khẩu."
    e.cause is java.net.UnknownHostException -> "Không tìm thấy địa chỉ ${a.host}."
    e.cause is java.net.ConnectException -> "Server không nhận kết nối ở cổng ${a.port}."
    "timeout" in m.lowercase()||"timed out" in m.lowercase() -> "Server không trả lời."
    else -> "Không kết nối được: "+m.take(300)
   })
  }
  return s
 }
 fun check(){guard{open()}}
 // Chạy ở luồng riêng để bấm Dừng ngắt được cả lúc đang kết nối.
 private fun <T> guard(until:Long=Long.MAX_VALUE,fn:()->T):T{
  var value:Result<T>?=null
  val t=Thread{value=runCatching(fn)};t.isDaemon=true;t.start()
  while(t.isAlive){
   t.join(100)
   if(t.isAlive&&(stopped()||System.currentTimeMillis()>until)){
    close();t.join(2000)
    throw IOException(if(stopped())"Đã dừng." else "Quá thời gian. Lệnh có thể vẫn chạy trên server.")
   }
  }
  return value!!.getOrThrow()
 }
 fun run(command:String,seconds:Int=60,input:InputStream?=null,output:OutputStream?=null):SshResult{
  guard{open()}
  return guard(System.currentTimeMillis()+seconds*1000L){
   val c=session!!.openChannel("exec") as ChannelExec
   val text=Clip()
   try{
    c.setCommand(command.toByteArray())
    c.setInputStream(input?:ByteArrayInputStream(ByteArray(0)))
    c.setErrStream(text)
    val from=c.inputStream
    c.connect(20000)
    from.copyTo(output?:text,32768)
    while(!c.isClosed)Thread.sleep(20)
    SshResult(c.exitStatus,text.text())
   }finally{c.disconnect()}
  }
 }
 override fun close(){session?.disconnect();session=null}
}
