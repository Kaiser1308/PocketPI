import vn.pocketpi.lab.*
import java.io.*

// Ssh.kt với server thật ở máy này. Tham số: thư mục khóa, rồi cổng: mật khẩu, hỏi đáp, khóa.
fun main(a:Array<String>){
 val (pass,ask,pub)=a.drop(1).map{it.toInt()}
 val seen=mutableListOf<String>()
 fun link(port:Int,password:String?="MatKhau-xyz789",key:String?=null,phrase:String?=null,host:String?=null,trust:Boolean=true,stop:()->Boolean={false},name:String="127.0.0.1")=
  SshLink(SshAccount(name,port,"demo",password,key?.let{File(a[0],it).readText()},phrase,host),stop){_,p,e->check(p.startsWith("SHA256:"));seen.add(e);trust}
 fun fails(what:String,l:SshLink,fn:(SshLink)->Unit={it.check()}){
  val m=try{l.use(fn);null}catch(e:IOException){e.message};check(m!=null&&what in m){"cần '$what', nhận '$m'"}
 }
 for(p in listOf(pass,ask))link(p).use{
  val r=it.run("echo chào; echo lỗi >&2; exit 7");check(r.exit==7&&"chào" in r.out&&"lỗi" in r.out){r.out}
  check(it.run("cat").exit==0){"stdin phải đóng"}
 }
 check(seen.size==2){"dùng lại kết nối thì chỉ hỏi vân tay một lần"}
 for((k,p) in listOf("ed25519" to null,"rsa" to null,"ecdsa" to null,"pem" to null,"locked" to "mo-khoa"))
  link(pub,null,k,p).use{check(it.run("echo $k").out.trim()==k)}
 println("Đăng nhập OK")
 fails("mật khẩu",link(pass,"sai"));fails("mật khẩu",link(ask,"sai"));fails("Không đọc được khóa",link(pub,null,"locked","sai"))
 fails("Không đọc được khóa",link(pub,null,"auth"))
 fails("cổng 1",link(1));fails("Không tìm thấy",link(pass,name="khong-co.invalid"))
 val good=seen[0];val other=seen[1];val n=seen.size
 link(pass,host=good).use{it.check()};check(seen.size==n){"server đã biết thì không hỏi lại"}
 fails("đã đổi",link(pass,host=other));check(seen.size==n){"khóa đổi thì không được hỏi, phải chặn"}
 fails("Chưa tin",link(pass,trust=false))
 println("Từ chối OK")
 link(pass).use{
  val r=it.run("seq 1 200000");check(r.out.startsWith("1\n2\n")&&r.out.trimEnd().endsWith("200000")&&"… bỏ" in r.out&&r.out.length<29000){r.out.length}
  val b=ByteArray(3000000){i->(i*31).toByte()};val o=ByteArrayOutputStream()
  check(it.run("cat",30,b.inputStream(),o).exit==0&&o.toByteArray().contentEquals(b))
  val err=it.run("echo xin; echo hỏng >&2",10,null,o).out;check(err.trim()=="hỏng"){"stdout vào tệp, stderr trả về: $err"}
 }
 var t=System.currentTimeMillis()
 fails("Quá thời gian",link(pass)){it.run("sleep 30",1)};check(System.currentTimeMillis()-t<6000)
 t=System.currentTimeMillis();fails("Đã dừng",link(pass,stop={System.currentTimeMillis()-t>700})){it.run("sleep 30",30)};check(System.currentTimeMillis()-t<6000)
 // Server nhận kết nối rồi im lặng: vẫn phải dừng được lúc đang kết nối.
 java.net.ServerSocket(0).use{q->t=System.currentTimeMillis();fails("Đã dừng",link(q.localPort,stop={System.currentTimeMillis()-t>500}));check(System.currentTimeMillis()-t<4000)}
 println("Đầu ra, tệp, dừng OK")
}
