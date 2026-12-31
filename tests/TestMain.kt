package vn.pocketpi.lab
import android.app.*
import android.appwidget.AppWidgetManager
import android.content.*
import android.net.Uri
import android.os.Looper
import android.webkit.*
import java.io.*
import java.nio.file.Files
import java.util.Collections
import org.json.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.*

// Robolectric bỏ qua các lệnh này, trong khi app cần tác dụng thật.
@org.robolectric.annotation.Implements(android.system.Os::class)
class RealOs{
 companion object{
  @JvmStatic @org.robolectric.annotation.Implementation fun chmod(p:String,m:Int){Files.setPosixFilePermissions(File(p).toPath(),java.nio.file.attribute.PosixFilePermission.values().filterIndexed{i,_->m shr (8-i) and 1==1}.toSet())}
  @JvmStatic @org.robolectric.annotation.Implementation fun symlink(a:String,b:String){Files.createSymbolicLink(File(b).toPath(),java.nio.file.Paths.get(a))}
  @JvmStatic @org.robolectric.annotation.Implementation fun readlink(p:String)=Files.readSymbolicLink(File(p).toPath()).toString()
  @JvmStatic @org.robolectric.annotation.Implementation fun kill(p:Int,s:Int){ProcessBuilder("kill","-$s","$p").start().waitFor()}
 }
}

// Keystore giả giữ khóa trong RAM. Keystore thật chỉ thử được trên điện thoại.
object FakeKeys{
 val keys=java.util.concurrent.ConcurrentHashMap<String,java.security.Key>()
 class Store:java.security.KeyStoreSpi(){
  override fun engineGetKey(a:String,p:CharArray?)=keys[a]
  override fun engineLoad(i:InputStream?,p:CharArray?){}
  override fun engineContainsAlias(a:String)=keys.containsKey(a)
  override fun engineAliases()=Collections.enumeration(keys.keys)
  override fun engineSize()=keys.size
  override fun engineIsKeyEntry(a:String)=keys.containsKey(a)
  override fun engineIsCertificateEntry(a:String)=false
  override fun engineGetCertificateChain(a:String):Array<java.security.cert.Certificate>?=null
  override fun engineGetCertificate(a:String):java.security.cert.Certificate?=null
  override fun engineGetCreationDate(a:String):java.util.Date?=null
  override fun engineSetKeyEntry(a:String,k:java.security.Key,p:CharArray?,c:Array<out java.security.cert.Certificate>?){}
  override fun engineSetKeyEntry(a:String,k:ByteArray?,c:Array<out java.security.cert.Certificate>?){}
  override fun engineSetCertificateEntry(a:String?,c:java.security.cert.Certificate?){}
  override fun engineDeleteEntry(a:String){keys.remove(a)}
  override fun engineGetCertificateAlias(c:java.security.cert.Certificate?):String?=null
  override fun engineStore(s:OutputStream?,p:CharArray?){}
 }
 class Aes:javax.crypto.KeyGeneratorSpi(){
  private var alias=""
  override fun engineInit(r:java.security.SecureRandom?){}
  override fun engineInit(n:Int,r:java.security.SecureRandom?){}
  override fun engineInit(p:java.security.spec.AlgorithmParameterSpec,r:java.security.SecureRandom?){alias=(p as android.security.keystore.KeyGenParameterSpec).keystoreAlias}
  override fun engineGenerateKey():javax.crypto.SecretKey=javax.crypto.spec.SecretKeySpec(ByteArray(32).also{java.security.SecureRandom().nextBytes(it)},"AES").also{keys[alias]=it}
 }
 fun install(){if(java.security.Security.getProvider("AndroidKeyStore")==null)java.security.Security.addProvider(object:java.security.Provider("AndroidKeyStore",1.0,""){init{
  put("KeyStore.AndroidKeyStore",Store::class.java.name);put("KeyGenerator.AES",Aes::class.java.name)}})}
}

// Lái app qua Bridge như giao diện thật, ghi lại mọi thứ app phát ra và so với tests/golden.
// Ghi lại mốc: GOLDEN=write scripts/test.sh main
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],shadows=[RealOs::class])
class TestMain{
 class Web(c:Context,val sink:(String)->Unit):WebView(c){
  override fun evaluateJavascript(s:String,cb:ValueCallback<String>?){sink(s)}
 }
 val trace=Collections.synchronizedList(mutableListOf<String>())
 var control=Robolectric.buildActivity(Main::class.java)
 lateinit var app:Main
 @get:Rule val name=org.junit.rules.TestName()

 fun boot(front:Boolean=true){
  app=control.get()
  val lib=File(app.filesDir,"lib").apply{mkdirs()}
  File("tests/fake_proot.py").copyTo(File(lib,"libproot.so"),true).setExecutable(true)
  app.applicationInfo.nativeLibraryDir=lib.path
  control.create();if(front)control.start().resume()
  app.web=Web(app){trace.add(it.removePrefix("window.receive(").removeSuffix(")"))}
 }
 fun debian(){
  for(d in listOf("work","root","opt/pocket","tmp","etc","usr/bin","opt/node/bin","opt/python/bin"))File(app.root,d).mkdirs()
  for(f in listOf("usr/bin/bash","usr/bin/env","opt/node/bin/node","opt/python/bin/python3"))File(app.root,f).apply{writeText("x");setExecutable(true)}
  File(app.root,"opt/pi/node_modules/@earendil-works/pi-coding-agent/dist/bundle/cli.js").apply{parentFile!!.mkdirs();writeText("x")}
 }
 fun note(s:String)=trace.add(s)
 fun pump(limit:Long=15000,done:()->Boolean){
  val end=System.currentTimeMillis()+limit
  while(true){
   shadowOf(Looper.getMainLooper()).idle()
   if(done())return
   check(System.currentTimeMillis()<end){"Quá giờ. Trace:\n"+trace.joinToString("\n")}
   Thread.sleep(5)
  }
 }
 fun settle(){
  var n=-1;var at=0L
  pump{val now=System.currentTimeMillis();if(trace.size!=n||app.busy){n=trace.size;at=now};!app.busy&&now-at>250}
 }
 fun post(a:String,vararg p:Pair<String,Any?>,wait:Boolean=true){
  note(">> $a "+obj(*p));app.Bridge().post(obj("a" to a,*p).toString())
  if(wait)settle()
 }
 fun dialog(yes:Boolean)=dialog(if(yes)DialogInterface.BUTTON_POSITIVE else DialogInterface.BUTTON_NEGATIVE)
 fun dialog(button:Int){
  var d:AlertDialog?=null
  pump{d=ShadowAlertDialog.getLatestAlertDialog();d?.isShowing==true}
  val s=shadowOf(d)
  note("DIALOG ${s.title} | ${s.message.length} | ${s.message.toString().take(200)} | ${s.message.toString().takeLast(20)}")
  d!!.getButton(button).performClick()
 }
 fun intent(){
  val i=shadowOf(app).nextStartedActivityForResult
  note(if(i==null)"INTENT none" else "INTENT ${i.requestCode} ${i.intent.action} ${i.intent.type} ${i.intent.flags} ${i.intent.categories} "+i.intent.extras?.let{b->b.keySet().sorted().map{it+"="+b.get(it)}})
 }
 fun result(r:Int,i:Intent){
  Activity::class.java.getDeclaredMethod("onActivityResult",Int::class.java,Int::class.java,Intent::class.java).apply{isAccessible=true}.invoke(app,r,-1,i)
 }
 fun key()=post("save","url" to "https://api.deepseek.com","model" to "deepseek-flash","key" to "KEY-1234")
 fun files(dir:File)=note("FILES "+dir.walkTopDown().filter{it.isFile}.map{it.relativeTo(dir).path+":"+it.length()}.sorted().toList())
 fun prefs()=note("PREFS "+app.prefs.all.toSortedMap())

 @After fun compare(){
  val log=File(app.filesDir,"proot.log")
  if(log.exists())trace.addAll(log.readLines())
  val text=trace.joinToString("\n",postfix="\n")
   .replace(app.filesDir.path,"<FILES>").replace(app.filesDir.path.replace("/","\\/"),"<FILES>")
   .replace(app.cacheDir.path,"<CACHE>")
   .replace(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"),"<UUID>")
   .replace(Regex("\\b[0-9a-f]{8}-(?=ten)"),"<ID>-")
   .replace(Regex("\\bp[0-9]{13}\\b"),"<SID>")
   .replace(Regex("PocketPi-[0-9]{13}"),"PocketPi-<TIME>")
   .replace(Regex("\"(ms|startup|ram|free)\":[0-9]+"),"\"$1\":<N>")
   .replace(Regex("\"retiring\":(true|false)"),"\"retiring\":<B>")
   .replace(Regex("\"capturedAtMs\":[0-9]+"),"\"capturedAtMs\":<N>")
   .replace(Regex("\"dir\":true,\"size\":[0-9]+"),"\"dir\":true,\"size\":<N>")
   .replace(Regex("(.)\\1{60,}")){"<"+it.groupValues[1]+"*"+it.value.length+">"}
   .replace(Regex("Còn trống [0-9]+"),"Còn trống <N>")
  val gold=File("tests/golden/${name.methodName}.txt")
  if(System.getenv("GOLDEN")=="write")gold.writeText(text)
  else if(gold.readText()!=text){
   File("out/log/${name.methodName}.actual.txt").writeText(text)
   val a=gold.readLines();val b=text.lines()
   val i=a.indices.firstOrNull{a[it]!=b.getOrNull(it)}?:a.size
   Assert.fail("Khác mốc ở dòng ${i+1}\nmốc: ${a.getOrNull(i)?.take(400)}\nnay: ${b.getOrNull(i)?.take(400)}")
  }
 }

 @Test fun startup(){
  boot();post("send","msg" to "sớm");post("ready");post("list");post("theme","dark" to true)
  note("BAR ${app.window.statusBarColor} ${app.window.decorView.systemUiVisibility}")
  post("copy","text" to "abc");note("CLIP "+(app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip!!.getItemAt(0).text)
  post("options");post("khong-co");post("cancelVoice")
  app.Bridge().post("hỏng");settle()
 }
 @Test fun settings(){
  boot();post("ready")
  for(u in listOf("http://a.b","https://u@a.b","https://a.b?q=1","https://"))post("save","url" to u,"model" to "m","key" to "k")
  post("save","url" to "https://a.b/v1/","model" to "xấu !","key" to "k")
  post("save","url" to "https://a.b/v1/","model" to "x/y:1","key" to "k1");note("KEY ${app.key}");prefs()
  post("save","url" to "https://a.b/v1","model" to "z");note("KEY ${app.key}")
  post("save","url" to "https://a.b/v1","model" to "z","clear" to true);note("KEY ${app.key}")
  key();prefs()
  post("language","lang" to "en","reply" to "mic");post("language","lang" to "fr")
  val p=arrayOf<Pair<String,Any?>>("profile" to " Kaiser ","keep" to true,"skills" to true,"guide" to true,"small" to true,"eco" to false)
  post("prefs",*p);prefs()
  post("perm","mode" to "full",wait=false);dialog(false);settle();prefs()
  post("perm","mode" to "full",wait=false);dialog(true);settle();prefs()
  post("perm","mode" to "turn");prefs();post("perm","mode" to "ask");post("perm","mode" to "lạ")
  post("prefs","profile" to "x".repeat(801),"keep" to false,"skills" to false,"guide" to false)
  post("factory")
 }
 @Test fun chat(){
  boot();debian();post("ready");key()
  File(app.work,"old.txt").writeText("cũ")
  post("send","msg" to "work",wait=false);dialog(true);settle()
  post("send","msg" to "work",wait=false);dialog(false);settle()
  files(app.filesDir.resolve("debian/work"));files(File(app.root,"opt/pocket"))
  note("RECORD "+app.filesDir.list()!!.filter{it.startsWith("run-")}+File(app.filesDir,"run-pocket-1700000000000.json").readText())
  post("list");prefs()
 }
 @Test fun chatErrors(){
  boot();debian();post("ready");key()
  for(m in listOf("fail","reject","die"))post("send","msg" to m)
  post("send","msg" to "hang",wait=false);pump{trace.any{"\"h\"" in it}}
  post("files",wait=false);pump{trace.last().contains("tác vụ trước")}
  post("stop");post("send","msg" to "  ")
  File(app.root,"opt/node/bin/node").delete();post("send","msg" to "x");post("runtime")
 }
 @Test fun customServerWithoutApproval(){
  boot();debian();post("ready")
  post("save","url" to "https://a.b/v1","model" to "m1","key" to "K2")
  post("prefs","profile" to "Hồ sơ","keep" to false,"skills" to true,"guide" to true,"small" to true,"eco" to false)
  post("perm","mode" to "full",wait=false);dialog(true);settle()
  post("send","msg" to "chào");note("MODELS "+File(app.home,".pocket-v2/models.json").readText())
  key();post("send","msg" to "chào");note("MODELS "+File(app.home,".pocket-v2/models.json").exists())
 }
 // Server SSH thật chạy ở máy này, PRoot và Keystore giả.
 @Test fun servers(){
  FakeKeys.install()
  val keys=Files.createTempDirectory("ssh").toFile()
  val py=ProcessBuilder("uv","run","-q","--no-project","--with","asyncssh","--with","bcrypt","python","tests/ssh_server.py",keys.path).redirectError(ProcessBuilder.Redirect.INHERIT).start()
  val ports=py.inputStream.bufferedReader().readLine().split(" ").map{it.toInt()}
  fun safe(){for(i in trace.indices)trace[i]=ports.foldIndexed(trace[i]){n,t,p->t.replace("$p","<PORT$n>")}.replace(Regex("SHA256:[A-Za-z0-9+/\\\\]{43}"),"SHA256:<VÂN TAY>").replace(Regex("\"key\":\"-----[^\"]*\""),"\"key\":\"<KHÓA>\"")
   Assert.assertFalse("Lộ mật khẩu",trace.any{!it.startsWith(">> serverSave")&&("MatKhau" in it||"PRIVATE KEY" in it)})}
  fun save(vararg p:Pair<String,Any?>)=post("serverSave",*p)
  fun ssh(vararg c:JSONObject)=post("send","msg" to "ssh "+JSONArray(c.toList()),wait=false)
  fun run(n:Int,c:String,vararg p:Pair<String,Any?>)=obj("server" to n,"command" to c,*p)
  val once=DialogInterface.BUTTON_POSITIVE;val turn=DialogInterface.BUTTON_NEUTRAL;val no=DialogInterface.BUTTON_NEGATIVE
  try{
   boot();debian();post("ready");key()
   val a=arrayOf<Pair<String,Any?>>("host" to "127.0.0.1","port" to ports[0],"user" to "demo","kind" to "password")
   save("label" to "Tạm",*a,"password" to "MatKhau-xyz789");save("label" to "Công ty",*a,"password" to "MatKhau-xyz789","note" to "source /var/www")
   save("label" to "công ty",*a,"password" to "x");save("label" to "Không mật khẩu",*a);save("label" to "Xấu","host" to "-oProxy","user" to "u","kind" to "password","password" to "x")
   save("label" to "Khóa","host" to "127.0.0.1","port" to ports[2],"user" to "demo","kind" to "key","key" to File(keys,"locked").readText(),"passphrase" to "mo-khoa")
   save("n" to 2,"label" to "Công ty","host" to "khac.vn","port" to 22,"user" to "demo","kind" to "password","password" to "")
   post("serverDelete","n" to 1,wait=false);dialog(true);settle()
   Assert.assertFalse("prefs lộ mật khẩu",app.prefs.all.toString().let{"MatKhau" in it||"PRIVATE KEY" in it})
   for((i,t) in listOf(File(keys,"rsa").readText(),"không phải khóa","x".repeat(70000)).withIndex()){
    val u=Uri.parse("content://t/k$i");shadowOf(app.contentResolver).registerInputStream(u,ByteArrayInputStream(t.toByteArray()));result(6,Intent().setData(u));settle()
    if(i==0){Assert.assertTrue("PRIVATE KEY" in trace.last());trace[trace.size-1]="KHÓA vào form"}
   }
   note("— thử đăng nhập: từ chối vân tay, rồi đồng ý")
   post("serverTest","n" to 2,wait=false);dialog(no);settle();post("serverTest","n" to 2,wait=false);dialog(once);settle();post("serverTest","n" to 2)
   note("— một lần, rồi từ chối")
   ssh(run(2,"printf Mat; echo Khau-xyz789; exit 3"),run(2,"rm -rf /"),run(1,"id"),run(2,"x".repeat(8001)));dialog(once);dialog(no);settle()
   note("— hết lượt cho mẫu 2 không lan sang lệnh trên máy và mẫu 3")
   ssh(run(2,"echo 1"),run(2,"echo 2"),obj("command" to "ls"),run(3,"echo 3"),run(2,"echo 4"));dialog(turn);dialog(no);dialog(no);settle()
   note("— lượt sau hỏi lại");ssh(run(2,"echo 5"));dialog(no);settle()
   note("— cho phép hết lượt tới, mẫu 3 vẫn hỏi vân tay");post("perm","mode" to "turn")
   ssh(run(3,"echo 6"),obj("command" to "ls"),run(3,"echo 7"));dialog(once);settle()
   ssh(run(3,"echo 8"));dialog(no);settle()
   note("— toàn quyền, tải lên và tải về");post("perm","mode" to "full",wait=false);dialog(true);settle()
   File(app.work,"gui.txt").writeText("nội dung")
   ssh(run(2,"cat","stdin_file" to "/work/gui.txt","stdout_file" to "/work/nhan.txt"),run(2,"cat","stdout_file" to "nhan.txt"),run(2,"cat","stdin_file" to "../etc/x"),run(2,"cat","stdout_file" to "/etc/x"),run(2,"sleep 9","timeout" to 1,"stdout_file" to "cham.txt"));settle()
   note("NHẬN "+File(app.work,"nhan.txt").readText()+" "+app.work.list()!!.sorted())
   note("— dừng giữa lệnh");ssh(run(2,"sleep 30"));pump{trace.last().contains("Đang chạy trên")};Thread.sleep(400);post("stop")
   Assert.assertTrue(app.links.isEmpty())
   note("— khóa server đổi");
   val row=app.server(2)!!;val k=java.util.Base64.getDecoder().decode(row.getString("hostKey"));k[k.size-1]=(k.last()+1).toByte()
   app.prefs.edit().putString("servers",JSONArray(listOf(row.put("hostKey",java.util.Base64.getEncoder().encodeToString(k)))).toString()).commit()
   post("serverTest","n" to 2)
   save("n" to 2,"label" to "Công ty",*a,"password" to "","forget" to true);post("serverTest","n" to 2,wait=false);dialog(once);settle()
  }finally{
   py.outputStream.close();py.waitFor()
   File(app.filesDir,"proot.log").let{if(it.exists()){val t=it.readText();Assert.assertFalse("Pi thấy mật khẩu","MatKhau" in t);trace.addAll(t.lines().filter{it.startsWith("IN ")||"SERVERS" in it}.map{it.replace(Regex("^ARGS.*(SERVERS=.*?)\", \"PROVIDER.*"),"$1")});it.delete()}}
   safe()
  }
 }
 @Test fun warmProcess(){
  boot();debian();post("ready");key()
  post("prefs","profile" to "","keep" to true,"skills" to false,"guide" to false)
  post("send","msg" to "một");note("WARM ${app.idle!=null}")
  post("send","msg" to "hai");post("release");note("WARM ${app.idle!=null}")
  post("send","msg" to "ba");val p=app.idle!!.p;control.pause().stop();pump{!p.isAlive};note("WARM ${app.idle!=null}")
 }
 @Test fun checkAndUpdate(){
  boot();debian();post("ready");post("runtime");post("test")
  post("update",wait=false);dialog(true);settle();prefs()
  File(app.filesDir,"update-fails").writeText("");post("update",wait=false);dialog(true);settle();post("factory");prefs()
 }
 @Test fun history(){
  boot();debian()
  fun m(role:String,content:Any,vararg x:Pair<String,Any?>)=obj("type" to "message","message" to obj("role" to role,"content" to content,*x)).toString()+"\n"
  fun part(t:String,vararg x:Pair<String,Any?>)=obj("type" to t,*x)
  File(app.home,"p1111111111111.jsonl").writeText("rác\n"+m("system","ẩn")+m("user","chào "+"ế".repeat(40000))+
   m("assistant",JSONArray(listOf(part("thinking","thinking" to "n".repeat(13000)),part("thinking","thinking" to "bí","redacted" to true),part("text","text" to "t".repeat(61000)),part("toolCall","id" to "c","name" to "bash","arguments" to obj("command" to "k".repeat(5000))),part("image"))),"timestamp" to 5,"response" to "bỏ","details" to "bỏ")+
   m("toolResult",JSONArray(listOf(part("text","text" to "r".repeat(7000)))),"toolCallId" to "c")+"{hỏng \"message\"\n"+m("user","cuối").trim())
  File(app.work,"còn.txt").writeText("1")
  File(app.filesDir,"run-p1111111111111-5.json").writeText(obj("ms" to 3,"files" to JSONArray(listOf(obj("path" to "còn.txt"),obj("path" to "mất.txt"),obj("path" to "../etc/x")))).toString())
  File(app.home,"p2222222222222.jsonl").writeText((1..200).joinToString(""){m("user","tin $it")})
  File(app.home,"p1111111111111.jsonl").setLastModified(1000000);File(app.home,"p2222222222222.jsonl").setLastModified(2000000)
  File(app.home,"la.jsonl").writeText("")
  post("ready");post("select","id" to "p1111111111111");post("select","id" to "p2222222222222");post("list");post("select","id" to "../x");post("new")
  val got=mutableListOf<Int>();val big=File(app.filesDir,"big");big.writeText("đầu\n"+"ế".repeat(33000)+"\n\n"+"a".repeat(4000001)+"\ncuối")
  newestLines(big){got.add(it.length);true};note("LINES $got")
  got.clear();newestLines(big){got.add(it.length);false};note("LINES $got")
 }
 // Cách quét cũ, chậm nhưng dễ hiểu. scan() phải cho đúng kết quả và thứ tự này.
 fun slowScan():List<String>{
  val r=mutableListOf<String>()
  app.work.walkTopDown().maxDepth(6).onEnter{!it.name.startsWith(".")&&it.name !in listOf("node_modules","__pycache__","venv")&&it.canonicalFile==it.absoluteFile}.take(3000).forEach{f->
   if(!f.name.startsWith(".")&&f.isFile&&f.canonicalFile==f.absoluteFile)r.add(f.relativeTo(app.work).path+":"+f.length())}
  return r
 }
 fun sameScan(){
  val made=File(app.work,"quet");val r=java.util.Random(7)
  for(round in 1..6){
   val dirs=mutableListOf(made.apply{mkdirs()})
   repeat(if(round<4)60 else 400){
    val d=File(dirs[r.nextInt(dirs.size)],listOf("d$it","d$it","d$it",".an$it","venv","node_modules")[r.nextInt(6)]);d.mkdirs();dirs.add(d)
   }
   repeat(if(round<4)300 else 5000){
    val d=dirs[r.nextInt(dirs.size)];val f=File(d,(if(r.nextInt(9)==0)"." else "")+"t$it")
    if(r.nextInt(12)>0)f.writeText("x".repeat(r.nextInt(5))) else Files.createSymbolicLink(f.toPath(),listOf(d,File(app.work,"mất"),File("/etc/passwd"),dirs[0])[r.nextInt(4)].toPath())
   }
   Assert.assertEquals(slowScan(),app.scan().map{it.key+":"+it.value.first})
   ProcessBuilder("rm","-rf",made.path).start().waitFor()
  }
 }
 @Test fun workspace(){
  boot();debian();sameScan();post("ready")
  File(app.work,"b/c").mkdirs();File(app.work,"a.xlsx").writeText("dữ liệu");File(app.work,"b/x.py").writeText("1");File(app.work,".an").writeText("")
  Files.createSymbolicLink(File(app.work,"link").toPath(),File("/etc").toPath())
  for(p in listOf("","b","../root","link","không"))post("files","path" to p)
  note("SCAN "+app.scan().mapValues{it.value.first})
  post("pick");intent();post("export","path" to "a.xlsx");intent()
  val res=shadowOf(app.contentResolver)
  val out=ByteArrayOutputStream();val u=Uri.parse("content://t/out");res.registerOutputStream(u,out)
  result(2,Intent().setData(u));settle();note("OUT $out")
  post("export","path" to "../etc/x");post("export","path" to "b");result(2,Intent().setData(u));settle()
  val clip=ClipData.newRawUri("x",Uri.parse("content://t/1")).apply{addItem(ClipData.Item(Uri.parse("content://t/2")));addItem(ClipData.Item(Uri.parse("content://t/3")))}
  for((i,n) in listOf("tên lạ!.txt","ten.txt","ten.txt").withIndex()){
   val uri=Uri.parse("content://t/${i+1}");res.registerInputStream(uri,ByteArrayInputStream("tệp $i".toByteArray()))
   res.setCursor(uri,org.robolectric.fakes.RoboCursor().apply{setColumnNames(listOf("_display_name"));setResults(arrayOf(arrayOf<Any>(n)))})
  }
  result(1,Intent().apply{clipData=clip});settle()
  result(1,Intent().setData(Uri.parse("file:///etc/passwd")));settle()
  note("WORK "+app.work.list()!!.map{it.replace(Regex("^[0-9a-f]{8}-"),"<ID>-")}.sorted())
  post("editGuide","name" to "");post("editGuide","name" to "","body" to "hướng dẫn");post("editGuide","name" to "")
  post("editGuide","name" to "ky-nang");post("editGuide","name" to "ky-nang","body" to "abc");post("editGuide","name" to "../x");post("editGuide","name" to "","body" to "x".repeat(30000))
  post("options")
 }
 @Test fun folders(){
  boot();debian();post("ready")
  post("folder","write" to true);intent()
  val u=android.provider.DocumentsContract.buildTreeDocumentUri("t.docs","primary:Tài liệu")
  result(3,Intent().setData(u).addFlags(3));settle();post("options")
  val child=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(u,"primary:Tài liệu")
  val res=shadowOf(app.contentResolver)
  res.setCursor(child,org.robolectric.fakes.RoboCursor().apply{setColumnNames(listOf("document_id","_display_name","mime_type"));setResults(arrayOf(arrayOf<Any>("d1","ten.txt","text/plain"),arrayOf<Any>("d2","con","vnd.android.document/directory")))})
  post("tree","uri" to u.toString())
  val doc=android.provider.DocumentsContract.buildDocumentUriUsingTree(u,"d1");res.registerInputStream(doc,ByteArrayInputStream("abc".toByteArray()))
  res.setCursor(doc,org.robolectric.fakes.RoboCursor().apply{setColumnNames(listOf("_display_name"));setResults(arrayOf(arrayOf<Any>("ten.txt")))})
  post("tree","uri" to u.toString(),"doc" to "d1");files(app.work)
  post("tree","uri" to u.toString(),"path" to "ten.txt",wait=false);dialog(false);settle()
  post("tree","uri" to u.toString(),"path" to "../etc");post("tree","uri" to u.toString(),"forget" to true);post("tree","uri" to "content://la")
 }
 @Test fun network(){
  boot();debian();post("ready");key()
  val shadow=shadowOf(app.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager)
  val net=app.getSystemService(android.net.ConnectivityManager::class.java).activeNetwork!!
  fun ip(s:String)=java.net.InetAddress.getByName(s)
  val link=android.net.LinkProperties()
  fun hidden(name:String,vararg a:Any){android.net.LinkProperties::class.java.methods.first{it.name==name&&it.parameterTypes.size==a.size&&it.parameterTypes.indices.all{i->it.parameterTypes[i].isInstance(a[i])}}.invoke(link,*a)}
  fun make(c:Class<*>,types:Array<Class<*>>,vararg a:Any?)=c.getDeclaredConstructor(*types).apply{isAccessible=true}.newInstance(*a)
  val prefix=make(android.net.IpPrefix::class.java,arrayOf(java.net.InetAddress::class.java,Int::class.java),ip("0.0.0.0"),0)
  hidden("setInterfaceName","wlan0")
  hidden("addLinkAddress",make(android.net.LinkAddress::class.java,arrayOf(java.net.InetAddress::class.java,Int::class.java),ip("192.0.2.42"),24))
  hidden("addDnsServer",ip("192.0.2.1"));hidden("addDnsServer",ip("192.0.2.2"))
  hidden("addRoute",make(android.net.RouteInfo::class.java,arrayOf(android.net.IpPrefix::class.java,java.net.InetAddress::class.java,String::class.java),prefix,ip("192.0.2.1"),"wlan0"))
  shadow.setLinkProperties(net,link)
  val file=app.snapshotFile()
  post("network");post("send","msg" to "chào");note("SNAPSHOT ${file.exists()} DNS "+File(app.root,"etc/resolv.conf").readText())
  post("networkAccess","enabled" to true,wait=false);dialog(false);settle();prefs()
  post("networkAccess","enabled" to true,wait=false);dialog(true);settle()
  post("send","msg" to "chào");note("SNAPSHOT "+file.readText())
  post("test");note("SNAPSHOT ${file.exists()}")
  post("send","msg" to "chào");post("networkAccess","enabled" to false);note("SNAPSHOT ${file.exists()}");prefs()
  shadow.setActiveNetworkInfo(null);post("network")
 }
 @Test fun backup(){
  boot();debian();post("ready")
  File(app.work,"giữ.txt").writeText("nội dung");File(app.home,".pocket-v2").mkdirs();File(app.home,".pocket-v2/auth.json").writeText("bí mật");File(app.root,"tmp/rác").writeText("x")
  Files.createSymbolicLink(File(app.root,"etc/link").toPath(),java.nio.file.Paths.get("/khong/co"))
  post("backup");intent();post("restore");intent()
  val res=shadowOf(app.contentResolver);val u=Uri.parse("content://t/b");val out=ByteArrayOutputStream();res.registerOutputStream(u,out)
  result(4,Intent().setData(u));settle()
  val names=mutableListOf<String>()
  DataInputStream(java.util.zip.GZIPInputStream(ByteArrayInputStream(out.toByteArray()))).use{i->
   names.add(i.readUTF());while(true){val t=i.readUnsignedByte();if(t==0)break;val n=i.readUTF();if(t>2){val s=i.readLong();i.skipBytes(s.toInt());names.add("$t $n $s")}else names.add("$t $n"+if(t==1)" -> "+i.readUTF() else "")}
  }
  note("BACKUP "+names.sorted())
  File(app.work,"giữ.txt").writeText("đã đổi");File(app.work,"mới.txt").writeText("x")
  fun restore(b:ByteArray,yes:Boolean=true){res.registerInputStream(u,ByteArrayInputStream(b));result(5,Intent().setData(u));dialog(yes);settle();files(app.root);note("DIRS "+app.filesDir.list()!!.sorted())}
  restore(out.toByteArray(),false);restore("hỏng".toByteArray());restore(out.toByteArray().copyOf(out.size()/2));restore(out.toByteArray())
  note("LINK "+Files.readSymbolicLink(File(app.root,"etc/link").toPath())+" "+File(app.root,"opt/node/bin/node").canExecute());note("SAU "+File(app.work,"giữ.txt").readText());prefs()
 }
 // Gọi nhanh. tap: chạm lối tắt, trả về intent mà Quick gửi cho Main. show: Android đưa Main lên trước.
 fun tap(a:String,saved:android.os.Bundle?=null):Intent{
  note("TAP $a")
  val q=Robolectric.buildActivity(Quick::class.java,Intent("vn.pocketpi.lab.$a")).create(saved).get()
  Assert.assertTrue(q.isFinishing)
  val i=shadowOf(q).nextStartedActivity
  Assert.assertEquals(Main::class.java.name,i.component!!.className)
  // Khớp intent của launcher, và tuyệt đối không có CLEAR_TASK.
  Assert.assertTrue(i.filterEquals(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(q,Main::class.java)))
  Assert.assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,i.flags)
  Assert.assertNull(i.extras)
  return i
 }
 fun show(i:Intent){control.pause().newIntent(i).resume();settle()}
 fun away()=control.pause().stop()
 fun back(i:Intent){control.restart().start().newIntent(i).resume();settle()}
 fun quiet(){Assert.assertNull(app.proc);Assert.assertNull(app.idle);Assert.assertFalse(app.busy);Assert.assertFalse("Linux đã chạy",File(app.filesDir,"proot.log").exists())}
 fun used(){File(app.home,"${app.sid}.jsonl").writeText("{}\n")}
 @Test fun quickCold(){
  for(k in listOf("KEY-1234",""))for(a in listOf("NEW","MIC","FILES"))for(old in listOf(false,true)){
   note("— key=${k.isNotEmpty()} phiên cũ có nội dung=$old")
   control=Robolectric.buildActivity(Main::class.java)
   tap(a);boot();app.key=k;File(app.home,"x").parentFile!!.mkdirs();if(old)used()
   val sid=app.sid;settle();Assert.assertTrue("Chạy trước ready",trace.last().startsWith("— ")||trace.last()=="TAP $a")
   post("ready")
   Assert.assertEquals(old&&k.isNotEmpty()&&a!="FILES",sid!=app.sid);Assert.assertFalse(app.voice.active)
   away();control.destroy()
  }
  quiet();prefs()
 }
 @Test fun quickOpen(){
  boot();debian();post("ready");app.key="KEY-1234"
  post("perm","mode" to "turn")
  for(f in listOf(::show,{i:Intent->away();back(i)})){
   for(a in listOf("NEW","MIC","FILES")){show(tap(a))}
   used();val s=app.sid;f(tap("FILES"));Assert.assertEquals(s,app.sid)
   f(tap("NEW"));Assert.assertNotEquals(s,app.sid);val n=app.sid
   f(tap("NEW"));f(tap("MIC"));Assert.assertEquals("Thêm phiên rỗng",n,app.sid)
   used();f(tap("MIC"));Assert.assertNotEquals(n,app.sid)
  }
  app.key="";used();val s=app.sid;show(tap("NEW"));show(tap("MIC"));Assert.assertEquals(s,app.sid)
  note("— đang nghe");app.key="KEY-1234";app.voice.waiting=true;show(tap("NEW"));Assert.assertTrue(app.voice.active);app.voice.cancel()
  Assert.assertEquals(setOf("all"),app.grants.toSet());Assert.assertFalse(app.full);quiet()
  note("— bàn phím");app.setContentView(app.web);control.visible().windowFocusChanged(true);post("keyboard")
  Assert.assertTrue(shadowOf(app.getSystemService(android.view.inputmethod.InputMethodManager::class.java)).isSoftInputVisible)
 }
 @Test fun quickBusy(){
  boot();debian();post("ready");key()
  val sid=app.sid
  fun all(f:(Intent)->Unit){
   val p=app.proc!!
   for(a in listOf("NEW","MIC","FILES")){f(tap(a));Assert.assertTrue(app.busy&&!app.cancel&&p.isAlive&&p===app.proc);Assert.assertEquals(sid,app.sid);Assert.assertFalse(app.voice.active)}
  }
  // settle() chờ hết bận nên ở đây chỉ chờ thông báo.
  fun seen(f:()->Unit){val n=trace.count{"Pi đang làm việc. Chờ xong" in it};f();pump{trace.count{"Pi đang làm việc. Chờ xong" in it}>n}}
  fun front(i:Intent)=seen{control.pause().newIntent(i).resume()}
  fun behind(i:Intent)=seen{away();control.restart().start().newIntent(i).resume()}
  post("send","msg" to "hang",wait=false);pump{trace.any{"\"h\"" in it}}
  all(::front);all(::behind);post("stop")
  note("— chờ xác nhận");post("send","msg" to "work",wait=false)
  pump{ShadowAlertDialog.getLatestAlertDialog()?.isShowing==true}
  val d=ShadowAlertDialog.getLatestAlertDialog()
  all(::front);all(::behind);Assert.assertTrue(d.isShowing);Assert.assertSame(d,ShadowAlertDialog.getLatestAlertDialog())
  dialog(false);settle();Assert.assertEquals(sid,app.sid)
 }
 @Test fun quickSafe(){
  boot();debian();post("ready");app.key="KEY-1234";used();val sid=app.sid
  fun none(why:String,f:()->Unit){note("— $why");val n=trace.size;f();settle();Assert.assertFalse(why,trace.drop(n).any{"\"type\":\"quick\"" in it});Assert.assertEquals(sid,app.sid);Assert.assertFalse(app.voice.active);quiet()}
  none("app khác gửi intent vào Main"){
   for(a in listOf("NEW","MIC","FILES"))show(Intent("vn.pocketpi.lab.$a").setClass(app,Main::class.java).putExtra("a","mic").putExtra("msg","rm -rf /").putExtra("quick","mic"))
  }
  none("lệnh lạ"){show(tap("SEND"))}
  none("Quick được dựng lại"){show(tap("MIC",android.os.Bundle()))}
  none("Main không lên được, anh mở app sau đó"){val i=tap("MIC");shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11));show(i)}
  fun next(){app=control.get();app.web=Web(app){trace.add(it.removePrefix("window.receive(").removeSuffix(")"))};app.key="KEY-1234"}
  none("rời app trước khi giao diện nạp xong"){
   val i=tap("MIC");app.ready=false;show(i);Assert.assertEquals("MIC",app.asked);away();control.restart().start().resume();post("ready")
  }
  show(tap("FILES"));Assert.assertTrue(trace.any{"\"type\":\"quick\"" in it})
  none("Main tạo lại sau khi đã xử lý"){control.recreate();next();post("ready")}
  val pm=app.packageManager
  val q=pm.getActivityInfo(ComponentName(app,Quick::class.java),0);Assert.assertFalse(q.exported);Assert.assertTrue(q.taskAffinity.isNullOrEmpty())
  Assert.assertFalse(pm.getReceiverInfo(ComponentName(app,Widget::class.java),0).exported)
 }
 @Test fun quickHome(){
  boot()
  val m=shadowOf(AppWidgetManager.getInstance(app))
  val v=m.getViewFor(m.createWidget(Widget::class.java,app.resources.getIdentifier("widget","layout",app.packageName)))
  for(n in listOf("widget_text","widget_mic")){
   val b=v.findViewById<android.view.View>(app.resources.getIdentifier(n,"id",app.packageName));Assert.assertTrue(b.performClick())
   val i=shadowOf(app.application).nextStartedActivity;note("WIDGET $n | ${b.contentDescription} | ${i.action} ${i.component!!.className}")
  }
  val x=app.resources.getXml(app.packageManager.getActivityInfo(app.componentName,android.content.pm.PackageManager.GET_META_DATA).metaData.getInt("android.app.shortcuts"))
  val ns="http://schemas.android.com/apk/res/android";var label=""
  while(x.next()!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT)if(x.eventType==org.xmlpull.v1.XmlPullParser.START_TAG)when(x.name){
   "shortcut"->{label=app.getString(x.getAttributeResourceValue(ns,"shortcutShortLabel",0));Assert.assertNotNull(app.getDrawable(x.getAttributeResourceValue(ns,"icon",0)))}
   "intent"->note("SHORTCUT $label | ${x.getAttributeValue(ns,"action")} ${x.getAttributeValue(ns,"targetPackage")}/${x.getAttributeValue(ns,"targetClass")}")
  }
 }
}

// Chạy các test có tên trong args, để chia ra nhiều tiến trình song song.
object Shard{
 @JvmStatic fun main(a:Array<String>){
  val pick=object:org.junit.runner.manipulation.Filter(){
   override fun shouldRun(d:org.junit.runner.Description):Boolean=if(d.isTest)d.methodName in a else d.children.any{shouldRun(it)}
   override fun describe()=a.joinToString()
  }
  val r=org.junit.runner.JUnitCore().run(org.junit.runner.Request.aClass(TestMain::class.java).filterWith(pick))
  r.failures.forEach{println("HỎNG ${it.description.methodName}: ${it.message?.take(3000)?:it.trace.take(3000)}")}
  println("${r.runCount} test, ${r.failureCount} hỏng");System.exit(if(r.failureCount==0&&r.runCount==a.size)0 else 1)
 }
}
