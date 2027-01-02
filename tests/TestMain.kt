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
import org.robolectric.annotation.GraphicsMode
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
 val core get()=app.core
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
  for(d in listOf("work","root","opt/pocket","tmp","etc","usr/bin","opt/node/bin","opt/python/bin"))File(core.root,d).mkdirs()
  for(f in listOf("usr/bin/bash","usr/bin/env","opt/node/bin/node","opt/python/bin/python3"))File(core.root,f).apply{writeText("x");setExecutable(true)}
  File(core.root,"opt/pi/node_modules/@earendil-works/pi-coding-agent/dist/bundle/cli.js").apply{parentFile!!.mkdirs();writeText("x")}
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
  pump{val now=System.currentTimeMillis();if(trace.size!=n||core.busy){n=trace.size;at=now};!core.busy&&now-at>250}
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
 fun prefs()=note("PREFS "+core.prefs.all.toSortedMap())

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
  post("save","url" to "https://a.b/v1/","model" to "x/y:1","key" to "k1");note("KEY ${core.key}");prefs()
  post("save","url" to "https://a.b/v1","model" to "z");note("KEY ${core.key}")
  post("save","url" to "https://a.b/v1","model" to "z","clear" to true);note("KEY ${core.key}")
  key();prefs()
  post("language","lang" to "en","reply" to "mic");post("language","lang" to "fr")
  val p=arrayOf<Pair<String,Any?>>("profile" to " Kaiser ","keep" to true,"skills" to true,"guide" to true,"small" to true,"eco" to false)
  post("prefs",*p);prefs()
  fun slow()=core.prootCommand("chat","deepseek","m").environment()["PROOT_NO_SECCOMP"]
  Assert.assertEquals("1",slow());post("prefs",*p,"fast" to true);Assert.assertNull(slow());post("prefs",*p);Assert.assertEquals("1",slow())
  post("perm","mode" to "full",wait=false);dialog(false);settle();prefs()
  post("perm","mode" to "full",wait=false);dialog(true);settle();prefs()
  post("perm","mode" to "turn");prefs();post("perm","mode" to "ask");post("perm","mode" to "lạ")
  post("prefs","profile" to "x".repeat(801),"keep" to false,"skills" to false,"guide" to false)
  post("factory")
 }
 @Test fun chat(){
  boot();debian();post("ready");key()
  File(core.work,"old.txt").writeText("cũ")
  post("send","msg" to "work",wait=false);dialog(true);settle()
  post("send","msg" to "work",wait=false);dialog(false);settle()
  files(app.filesDir.resolve("debian/work"));files(File(core.root,"opt/pocket"))
  note("RECORD "+app.filesDir.list()!!.filter{it.startsWith("run-")}+File(app.filesDir,"run-pocket-1700000000000.json").readText())
  post("list");prefs()
 }
 @Test fun chatErrors(){
  boot();debian();post("ready");key()
  for(m in listOf("fail","reject","die"))post("send","msg" to m)
  post("send","msg" to "hang",wait=false);pump{trace.any{"\"h\"" in it}}
  post("files",wait=false);pump{trace.last().contains("tác vụ trước")}
  post("stop");post("send","msg" to "  ")
  File(core.root,"opt/node/bin/node").delete();post("send","msg" to "x");post("runtime")
 }
 @Test fun customServerWithoutApproval(){
  boot();debian();post("ready")
  post("save","url" to "https://a.b/v1","model" to "m1","key" to "K2")
  post("prefs","profile" to "Hồ sơ","keep" to false,"skills" to true,"guide" to true,"small" to true,"eco" to false)
  post("perm","mode" to "full",wait=false);dialog(true);settle()
  post("send","msg" to "chào");note("MODELS "+File(core.home,".pocket-v2/models.json").readText())
  key();post("send","msg" to "chào");note("MODELS "+File(core.home,".pocket-v2/models.json").exists())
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
   Assert.assertFalse("prefs lộ mật khẩu",core.prefs.all.toString().let{"MatKhau" in it||"PRIVATE KEY" in it})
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
   File(core.work,"gui.txt").writeText("nội dung")
   ssh(run(2,"cat","stdin_file" to "/work/gui.txt","stdout_file" to "/work/nhan.txt"),run(2,"cat","stdout_file" to "nhan.txt"),run(2,"cat","stdin_file" to "../etc/x"),run(2,"cat","stdout_file" to "/etc/x"),run(2,"sleep 9","timeout" to 1,"stdout_file" to "cham.txt"));settle()
   note("NHẬN "+File(core.work,"nhan.txt").readText()+" "+core.work.list()!!.sorted())
   note("— dừng giữa lệnh");ssh(run(2,"sleep 30"));pump{trace.last().contains("Đang chạy trên")};Thread.sleep(400);post("stop")
   Assert.assertTrue(core.links.isEmpty())
   note("— khóa server đổi");
   val row=core.server(2)!!;val k=java.util.Base64.getDecoder().decode(row.getString("hostKey"));k[k.size-1]=(k.last()+1).toByte()
   core.prefs.edit().putString("servers",JSONArray(listOf(row.put("hostKey",java.util.Base64.getEncoder().encodeToString(k)))).toString()).commit()
   post("serverTest","n" to 2)
   save("n" to 2,"label" to "Công ty",*a,"password" to "","forget" to true);post("serverTest","n" to 2,wait=false);dialog(once);settle()
  }finally{
   py.outputStream.close();py.waitFor()
   File(app.filesDir,"proot.log").let{if(it.exists()){val t=it.readText();Assert.assertFalse("Pi thấy mật khẩu","MatKhau" in t);trace.addAll(t.lines().filter{it.startsWith("IN ")||"SERVERS" in it}.map{it.replace(Regex("^ARGS.*(SERVERS=.*?)\", \"PROVIDER.*"),"$1")});it.delete()}}
   safe()
  }
 }
 // GitHub giả: một nhánh, giữ tệp trong RAM. Hình dạng trả lời chép từ API thật.
 class FakeGitHub(val token:String){
  val files=java.util.TreeMap<String,ByteArray>();val log=Collections.synchronizedList(mutableListOf<String>())
  @Volatile var head=1;@Volatile var public=false;@Volatile var truncated=false;@Volatile var slow=false;@Volatile var code=0
  @Volatile var before:(()->Unit)?=null;@Volatile var lose=false;var odd=listOf<JSONObject>()
  fun sha(b:ByteArray)=java.security.MessageDigest.getInstance("SHA-1").run{update("blob ${b.size}\u0000".toByteArray());digest(b)}.joinToString(""){"%02x".format(it)}
  fun put(p:String,s:String?){if(s==null)files.remove(p) else files[p]=s.toByteArray();head++}
  fun text()=files.map{it.key+"="+String(it.value)}
  val web=com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1",0),0).apply{
   executor=java.util.concurrent.Executors.newCachedThreadPool{Thread(it).apply{isDaemon=true}}
   createContext("/"){x->
    val path=x.requestURI.path;val body=String(x.requestBody.readBytes());var status=200
    if(slow)Thread.sleep(20000)
    val out:ByteArray=synchronized(this@FakeGitHub){when{
     x.requestHeaders.getFirst("Authorization")!="Bearer $token"->{status=401;ByteArray(0)}
     code!=0->{status=code;ByteArray(0)}
     path=="/repos/u/kho"->obj("private" to !public,"default_branch" to "main").toString().toByteArray()
     path=="/repos/u/kho/git/ref/heads/main"->obj("object" to obj("sha" to "h$head")).toString().toByteArray()
     path=="/repos/u/kho/git/trees/h$head"->obj("truncated" to truncated,"tree" to JSONArray(files.map{obj("path" to it.key,"mode" to "100644","type" to "blob","sha" to sha(it.value),"size" to it.value.size)}+odd)).toString().toByteArray()
     path.startsWith("/repos/u/kho/git/blobs/")->files.values.first{sha(it)==path.substringAfterLast('/')}
     path=="/graphql"->{
      before?.let{before=null;it()}
      val i=JSONObject(body).getJSONObject("variables").getJSONObject("i")
      if(i.getString("expectedHeadOid")!="h$head")obj("data" to obj("createCommitOnBranch" to JSONObject.NULL),"errors" to JSONArray().put(obj("type" to "STALE_DATA","message" to "Expected branch…"))).toString().toByteArray()
      else{
       val c=i.getJSONObject("fileChanges");val a=c.getJSONArray("additions");val d=c.getJSONArray("deletions")
       for(n in 0 until a.length())a.getJSONObject(n).let{files[it.getString("path")]=java.util.Base64.getDecoder().decode(it.getString("contents"))}
       for(n in 0 until d.length())files.remove(d.getJSONObject(n).getString("path"))
       head++;log.add("COMMIT "+i.getJSONObject("message").getString("headline"));if(lose){lose=false;status=502}
       obj("data" to obj("createCommitOnBranch" to obj("commit" to obj("oid" to "h$head")))).toString().toByteArray()
      }}
     else->{status=404;ByteArray(0)}
    }}
    log.add("$status "+x.requestMethod+" "+path.replace(Regex("h[0-9]+$"),"<HEAD>"))
    runCatching{x.sendResponseHeaders(status,if(out.isEmpty())-1L else out.size.toLong());x.responseBody.use{it.write(out)}}
   };start()}
 }
 @Test fun notes(){
  FakeKeys.install()
  val token="github_pat_"+"T0kenBiMat".repeat(3);val hub=FakeGitHub(token)
  boot();debian();core.notesApi="http://127.0.0.1:${hub.web.address.port}";post("ready");key()
  val dir=File(core.work,"kho");val base=File(core.home,".pocket-v2/kho.json")
  fun disk()=dir.walkTopDown().filter{Files.isRegularFile(it.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS)}.map{it.relativeTo(dir).path+"="+it.readText()}.sorted().toList()
  fun both(why:String){note("— $why");note("MÁY    "+disk());note("GITHUB "+hub.text());synchronized(hub.log){note("GỌI "+hub.log.filter{"GET" !in it});hub.log.clear()}}
  fun sync(why:String){post("notesSync");both(why)}
  fun same(){Assert.assertEquals(hub.text(),disk())}
  fun pi(vararg p:Pair<String,Any?>)=post("send","msg" to "kho "+obj(*p))
  hub.put("AGENTS.md","quy tắc");hub.put("INDEX.md","mục lục");hub.put("research/.gitkeep","")
  try{
   post("notes");post("notesSync")
   for((r,t) in listOf("xấu" to token,"u/kho" to "","u/kho" to "ghp_"+"a".repeat(36),"u/khac" to token,"u/kho" to "github_pat_"+"x".repeat(30)))post("notesSave","repo" to r,"token" to t)
   hub.public=true;post("notesSave","repo" to "u/kho","token" to token);hub.public=false
   Assert.assertFalse(core.notesOn);both("cấu hình sai thì không lưu")
   post("notesSave","repo" to "https://github.com/u/kho.git","token" to token);both("lần đầu tải về");same();post("notes")
   sync("không có gì mới")
   pi("research/a.md" to "ghi chú a","INDEX.md" to "mục lục, a");both("Pi ghi, cuối lượt tự đẩy");same()
   post("send","msg" to "chào");both("lượt không đụng kho thì không gọi mạng");Assert.assertFalse(trace.last{it.startsWith("GỌI")}!="GỌI []")
   hub.put("research/b.md","từ máy tính");core.prefs.edit().remove("notesTry").commit();post("send","msg" to "chào");both("đầu lượt lấy bản mới");same()
   hub.put("research/a.md","a sửa trên máy tính");pi("research/a.md" to "a sửa trên điện thoại");both("sửa hai nơi, giữ cả hai");same()
   Assert.assertEquals(2,hub.text().count{"a sửa trên" in it})
   hub.before={hub.put("docs/c.md","chen ngang")};pi("research/d.md" to "d");both("repo đổi đúng lúc ghi");same()
   hub.lose=true;pi("research/e.md" to "e");both("GitHub ghi xong nhưng mất phản hồi");sync("lần sau không ghi trùng");same()
   pi("research/e.md" to JSONObject.NULL);both("Pi xóa một tệp");same();Assert.assertFalse(hub.text().any{"e.md" in it})
   note("— xóa cả kho thì lấy lại, không xóa trên GitHub");val all=hub.text();dir.deleteRecursively();sync("lấy lại");Assert.assertEquals(all,hub.text());same()
   for(i in 1..6)hub.put("inbox/$i.md","$i");sync("thêm 6 tệp");for(i in 1..6)File(dir,"inbox/$i.md").delete();sync("mất 6 tệp cùng lúc");same()
   for(i in 1..6)hub.put("inbox/$i.md",null);sync("xóa trên GitHub thì máy xóa theo");same()
   note("— phục hồi bản cũ: ghi chú và mốc cùng quay lại, bản mới trên GitHub thắng")
   val old=createTempDir();dir.copyRecursively(File(old,"kho"));base.copyTo(File(old,"base"))
   pi("research/d.md" to "d mới");dir.deleteRecursively();File(old,"kho").copyRecursively(dir);File(old,"base").copyTo(base,true);sync("sau phục hồi");same()
   Assert.assertTrue("research/d.md=d mới" in hub.text())
   note("— mất mốc: giữ cả hai");base.delete();File(dir,"research/d.md").writeText("d riêng");sync("mất mốc");same()
   val secret=File(app.filesDir,"bi-mat").apply{writeText("RIENG-CUA-APP")};val out=File(app.filesDir,"ngoai").apply{mkdirs()};File(out,"x.md").writeText("RIENG-CUA-APP")
   Files.createSymbolicLink(File(dir,"link.md").toPath(),secret.toPath());Files.createSymbolicLink(File(dir,"noi").toPath(),out.toPath())
   File(dir,"research/b.md").delete();Files.createSymbolicLink(File(dir,"research/b.md").toPath(),secret.toPath())
   hub.put("noi/y.md","ghi ra ngoài");hub.odd=listOf(obj("path" to "../thoat.md","mode" to "100644","type" to "blob","sha" to "0","size" to 1),obj("path" to ".git/config","mode" to "100644","type" to "blob","sha" to "0","size" to 1),obj("path" to "lien-ket","mode" to "120000","type" to "blob","sha" to "0","size" to 1),obj("path" to "to.bin","mode" to "100644","type" to "blob","sha" to "0","size" to 9000000))
   sync("liên kết và đường dẫn lạ bị bỏ qua");Assert.assertEquals(listOf("x.md"),out.list()!!.toList());Assert.assertFalse(File(core.work,"thoat.md").exists())
   Assert.assertFalse(hub.text().any{"RIENG" in it});Assert.assertTrue("research/b.md=từ máy tính" in hub.text())
   dir.listFiles()!!.filter{Files.isSymbolicLink(it.toPath())}.forEach{it.delete()};File(dir,"research/b.md").delete();hub.put("noi/y.md",null);hub.odd=listOf();base.delete();sync("dọn")
   pi("inbox/key.md" to "key là KEY-1234","inbox/ssh.md" to "-----BEGIN OPENSSH PRIVATE KEY-----","inbox/tot.md" to "ổn");both("không gửi key")
   Assert.assertFalse(hub.text().any{"KEY-1234" in it||"PRIVATE" in it});Assert.assertTrue(hub.text().any{"tot.md" in it})
   for(n in listOf("key","ssh"))File(dir,"inbox/$n.md").delete()
   File(dir,"inbox/to.bin").writeBytes(ByteArray(5_000_001));post("notesSync");Assert.assertFalse(hub.text().any{"to.bin" in it});File(dir,"inbox/to.bin").delete()
   val kept=hub.text()
   hub.truncated=true;sync("cây bị cắt");hub.truncated=false
   for(c in listOf(401,403,404,500)){hub.code=c;post("notesSync")};hub.code=0;both("GitHub báo lỗi")
   note("— mất mạng: câu trả lời vẫn xong");val api=core.notesApi;core.notesApi="http://127.0.0.1:1";pi("inbox/sau.md" to "để sau");post("notes");core.notesApi=api
   Assert.assertEquals(kept,hub.text());post("send","msg" to "chào");both("có mạng lại thì đẩy nốt");same()
   note("— bấm Dừng giữa lúc đồng bộ");hub.slow=true;val t=System.currentTimeMillis();post("notesSync",wait=false);Thread.sleep(300);post("stop");Assert.assertTrue("Dừng quá lâu",System.currentTimeMillis()-t<4000)
   core.prefs.edit().remove("notesTry").commit();note("— GitHub chậm không giữ chân Pi quá lâu");val u=System.currentTimeMillis();post("send","msg" to "chào");Assert.assertTrue("Chờ quá lâu",System.currentTimeMillis()-u<10000);hub.slow=false
   Assert.assertFalse("prefs lộ token","T0ken" in core.prefs.all.toString())
   post("notesForget",wait=false);dialog(true);settle();Assert.assertFalse(core.prefs.contains("notesToken"));Assert.assertTrue(File(dir,"INDEX.md").isFile)
   Assert.assertFalse("token vào Debian",core.root.walkTopDown().filter{it.isFile&&it.length()<100000}.any{"T0ken" in it.readText()})
  }finally{
   hub.web.stop(0)
   File(app.filesDir,"proot.log").let{val t=it.readText();Assert.assertFalse("Pi thấy token","T0ken" in t);Assert.assertTrue("NOTES=1" in t);it.delete()}
   for(i in trace.indices)trace[i]=trace[i].replace(Regex("phone-[0-9]{8}-[0-9]{6}"),"phone-<GIỜ>").replace(Regex("\"at\":[1-9][0-9]*"),"\"at\":<N>")
   Assert.assertFalse("Lộ token",trace.any{!it.startsWith(">> notesSave")&&"T0ken" in it})
  }
 }
 @Test fun warmProcess(){
  boot();debian();post("ready");key()
  post("prefs","profile" to "","keep" to true,"skills" to false,"guide" to false)
  post("send","msg" to "một");note("WARM ${core.idle!=null}")
  post("send","msg" to "hai");post("release");note("WARM ${core.idle!=null}")
  post("send","msg" to "ba");val p=core.idle!!.p;control.pause().stop();pump{!p.isAlive};note("WARM ${core.idle!=null}")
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
  File(core.home,"p1111111111111.jsonl").writeText("rác\n"+m("system","ẩn")+m("user","chào "+"ế".repeat(40000))+
   m("assistant",JSONArray(listOf(part("thinking","thinking" to "n".repeat(13000)),part("thinking","thinking" to "bí","redacted" to true),part("text","text" to "t".repeat(61000)),part("toolCall","id" to "c","name" to "bash","arguments" to obj("command" to "k".repeat(5000))),part("image"))),"timestamp" to 5,"response" to "bỏ","details" to "bỏ")+
   m("toolResult",JSONArray(listOf(part("text","text" to "r".repeat(7000)))),"toolCallId" to "c")+"{hỏng \"message\"\n"+m("user","cuối").trim())
  File(core.work,"còn.txt").writeText("1")
  File(app.filesDir,"run-p1111111111111-5.json").writeText(obj("ms" to 3,"files" to JSONArray(listOf(obj("path" to "còn.txt"),obj("path" to "mất.txt"),obj("path" to "../etc/x")))).toString())
  File(core.home,"p2222222222222.jsonl").writeText((1..200).joinToString(""){m("user","tin $it")})
  File(core.home,"p1111111111111.jsonl").setLastModified(1000000);File(core.home,"p2222222222222.jsonl").setLastModified(2000000)
  File(core.home,"la.jsonl").writeText("")
  post("ready");post("select","id" to "p1111111111111");post("select","id" to "p2222222222222");post("list");post("select","id" to "../x");post("new")
  val got=mutableListOf<Int>();val big=File(app.filesDir,"big");big.writeText("đầu\n"+"ế".repeat(33000)+"\n\n"+"a".repeat(4000001)+"\ncuối")
  newestLines(big){got.add(it.length);true};note("LINES $got")
  got.clear();newestLines(big){got.add(it.length);false};note("LINES $got")
 }
 // Cách quét cũ, chậm nhưng dễ hiểu. scan() phải cho đúng kết quả và thứ tự này.
 fun slowScan():List<String>{
  val r=mutableListOf<String>()
  core.work.walkTopDown().maxDepth(6).onEnter{!it.name.startsWith(".")&&it.name !in listOf("node_modules","__pycache__","venv")&&it.canonicalFile==it.absoluteFile}.take(3000).forEach{f->
   if(!f.name.startsWith(".")&&f.isFile&&f.canonicalFile==f.absoluteFile)r.add(f.relativeTo(core.work).path+":"+f.length())}
  return r
 }
 fun sameScan(){
  val made=File(core.work,"quet");val r=java.util.Random(7)
  for(round in 1..6){
   val dirs=mutableListOf(made.apply{mkdirs()})
   repeat(if(round<4)60 else 400){
    val d=File(dirs[r.nextInt(dirs.size)],listOf("d$it","d$it","d$it",".an$it","venv","node_modules")[r.nextInt(6)]);d.mkdirs();dirs.add(d)
   }
   repeat(if(round<4)300 else 5000){
    val d=dirs[r.nextInt(dirs.size)];val f=File(d,(if(r.nextInt(9)==0)"." else "")+"t$it")
    if(r.nextInt(12)>0)f.writeText("x".repeat(r.nextInt(5))) else Files.createSymbolicLink(f.toPath(),listOf(d,File(core.work,"mất"),File("/etc/passwd"),dirs[0])[r.nextInt(4)].toPath())
   }
   Assert.assertEquals(slowScan(),core.scan().map{it.key+":"+it.value.first})
   ProcessBuilder("rm","-rf",made.path).start().waitFor()
  }
 }
 @Test fun workspace(){
  boot();debian();sameScan();post("ready")
  File(core.work,"b/c").mkdirs();File(core.work,"a.xlsx").writeText("dữ liệu");File(core.work,"b/x.py").writeText("1");File(core.work,".an").writeText("")
  Files.createSymbolicLink(File(core.work,"link").toPath(),File("/etc").toPath())
  for(p in listOf("","b","../root","link","không"))post("files","path" to p)
  note("SCAN "+core.scan().mapValues{it.value.first})
  File(core.work,"to.txt").writeText("ă".repeat(200000));File(core.work,"nhi").writeBytes(byteArrayOf(1,0,2))
  for(p in listOf("a.xlsx","b/x.py","nhi","to.txt","b","link/passwd","../root/x","mất"))post("view","path" to p)
  File(core.work,"to.txt").delete();File(core.work,"nhi").delete()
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
  note("WORK "+core.work.list()!!.map{it.replace(Regex("^[0-9a-f]{8}-"),"<ID>-")}.sorted())
  post("editGuide","name" to "");post("editGuide","name" to "","body" to "hướng dẫn");post("editGuide","name" to "")
  post("editGuide","name" to "ky-nang");post("editGuide","name" to "ky-nang","body" to "abc");post("editGuide","name" to "../x");post("editGuide","name" to "","body" to "x".repeat(30000))
  post("options")
 }
 // PdfRenderer không chạy được trong Robolectric, chỉ thử được trên điện thoại.
 @GraphicsMode(GraphicsMode.Mode.NATIVE)
 @Test fun viewer(){
  boot();debian();post("ready")
  Assert.assertEquals(0,ProcessBuilder("uv","run","-q","--no-project","--with","openpyxl","--with","xlsxwriter","--with","python-docx","--with","python-pptx","--with","pillow","python","tests/office_files.py",core.work.path).inheritIO().start().waitFor())
  for(f in listOf("openpyxl.xlsx","writer.xlsx","a.docx","a.pptx","a.zip","bom.xlsx","hong.docx","gia.xlsx","xxe.svg")){post("view","path" to f,wait=false);pump{"\"view\"" in trace.last()&&f in trace.last()&&!trace.last().startsWith(">>")}}
  for((f,w,h) in listOf(Triple("to.png",2048,1024),Triple("nho.webp",10,20))){
   val n=trace.size;post("view","path" to f,wait=false);pump{trace.size==n+2};val src=JSONObject(trace.last()).getJSONObject("v").getString("image")
   Assert.assertTrue(src.startsWith("data:image/webp;base64,"));val b=java.util.Base64.getDecoder().decode(src.substringAfter(','))
   val o=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeByteArray(b,0,b.size,o)
   Assert.assertEquals(w to h,o.outWidth to o.outHeight);while(trace.size>n+1)trace.removeAt(trace.size-1);note("ẢNH $f ${o.outWidth}x${o.outHeight}")
  }
  for((v,c) in listOf("1234567.891" to "#,##0.00","0.5" to "0%","46387" to "yyyy-mm-dd","46387.75" to "dd/mm/yyyy hh:mm","0.25" to "h:mm AM/PM","1500" to "[\$₫-42A]#,##0","-5" to "#,##0;[Red]-#,##0","12" to "General","x" to "0","0.1" to null,"1E+3" to "0.00E+00","46387" to "\"Ngày\" d","8934567890123" to "General","8934567890123" to "0","3500000" to "#,##0 VND","1500000" to "#,##0,\"K\"","0.5" to "# ?/?"))note("SỐ $v | $c | "+Office.number(v,c))
  // Tệp mẫu ghi giờ tạo bên trong nên kích thước mỗi lần một khác.
  for(i in trace.indices)trace[i]=trace[i].replace(Regex("(\"path\":\"[^\"]+\\.(?:xlsx|docx|pptx|zip)\",\"size\":)[0-9]+"),"$1<N>")
  note("— HTML mở ở màn hình riêng")
  File(core.work,"web/con").mkdirs();File(core.work,"web/a b.html").writeText("<h1>chào</h1>");File(core.work,"web/con/x.js").writeText("1");File(core.work,"bi-mat.txt").writeText("x")
  Files.createSymbolicLink(File(core.work,"web/noi.txt").toPath(),File(core.work,"bi-mat.txt").toPath())
  post("view","path" to "web/a b.html");val i=shadowOf(app).nextStartedActivity;Assert.assertEquals(Page::class.java.name,i.component!!.className)
  val c=Robolectric.buildActivity(Page::class.java,i).create();val page=c.get();val w=shadowOf(page.web);note("URL "+w.lastLoadedUrl)
  Assert.assertNull("Có cầu nối",w.getJavascriptInterface("Native"));Assert.assertFalse(page.web.settings.allowFileAccess);Assert.assertTrue(page.web.settings.domStorageEnabled);Assert.assertNotNull(w.webChromeClient)
  for(u in listOf(w.lastLoadedUrl,"https://work.pocketpi.invalid/web/con/x.js","https://work.pocketpi.invalid/bi-mat.txt","https://work.pocketpi.invalid/web/../bi-mat.txt","https://work.pocketpi.invalid/web/%2e%2e/bi-mat.txt","https://work.pocketpi.invalid/web/noi.txt","https://cdn.vn/x.js","file:///etc/passwd")){
   val q=object:WebResourceRequest{override fun getUrl()=Uri.parse(u);override fun isForMainFrame()=false;override fun isRedirect()=false;override fun hasGesture()=false;override fun getMethod()="GET";override fun getRequestHeaders()=mapOf<String,String>()}
   val a=w.webViewClient.shouldInterceptRequest(page.web,q)!!;note("TẢI $u -> ${a.statusCode} ${a.mimeType} ${a.data.readBytes().size} csp=${a.responseHeaders.containsKey("Content-Security-Policy")} rời=${w.webViewClient.shouldOverrideUrlLoading(page.web,q)}")
  }
  c.destroy()
  for(p in listOf("../root/x.html","link.html",""))Assert.assertTrue(Robolectric.buildActivity(Page::class.java,Intent().putExtra("path",p)).create().get().isFinishing||p=="link.html")
  Assert.assertFalse(app.packageManager.getActivityInfo(ComponentName(app,Page::class.java),0).exported)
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
  post("tree","uri" to u.toString(),"doc" to "d1");files(core.work)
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
  val file=core.snapshotFile()
  post("network");post("send","msg" to "chào");note("SNAPSHOT ${file.exists()} DNS "+File(core.root,"etc/resolv.conf").readText())
  post("networkAccess","enabled" to true,wait=false);dialog(false);settle();prefs()
  post("networkAccess","enabled" to true,wait=false);dialog(true);settle()
  post("send","msg" to "chào");note("SNAPSHOT "+file.readText())
  post("test");note("SNAPSHOT ${file.exists()}")
  post("send","msg" to "chào");post("networkAccess","enabled" to false);note("SNAPSHOT ${file.exists()}");prefs()
  shadow.setActiveNetworkInfo(null);post("network")
 }
 @Test fun backup(){
  boot();debian();post("ready")
  File(core.work,"giữ.txt").writeText("nội dung");File(core.home,".pocket-v2").mkdirs();File(core.home,".pocket-v2/auth.json").writeText("bí mật");File(core.root,"tmp/rác").writeText("x")
  Files.createSymbolicLink(File(core.root,"etc/link").toPath(),java.nio.file.Paths.get("/khong/co"))
  post("backup");intent();post("restore");intent()
  val res=shadowOf(app.contentResolver);val u=Uri.parse("content://t/b");val out=ByteArrayOutputStream();res.registerOutputStream(u,out)
  result(4,Intent().setData(u));settle()
  val names=mutableListOf<String>()
  DataInputStream(java.util.zip.GZIPInputStream(ByteArrayInputStream(out.toByteArray()))).use{i->
   names.add(i.readUTF());while(true){val t=i.readUnsignedByte();if(t==0)break;val n=i.readUTF();if(t>2){val s=i.readLong();i.skipBytes(s.toInt());names.add("$t $n $s")}else names.add("$t $n"+if(t==1)" -> "+i.readUTF() else "")}
  }
  note("BACKUP "+names.sorted())
  File(core.work,"giữ.txt").writeText("đã đổi");File(core.work,"mới.txt").writeText("x")
  fun restore(b:ByteArray,yes:Boolean=true){res.registerInputStream(u,ByteArrayInputStream(b));result(5,Intent().setData(u));dialog(yes);settle();files(core.root);note("DIRS "+app.filesDir.list()!!.sorted())}
  restore(out.toByteArray(),false);restore("hỏng".toByteArray());restore(out.toByteArray().copyOf(out.size()/2));restore(out.toByteArray())
  note("LINK "+Files.readSymbolicLink(File(core.root,"etc/link").toPath())+" "+File(core.root,"opt/node/bin/node").canExecute());note("SAU "+File(core.work,"giữ.txt").readText());prefs()
  fun old()=app.filesDir.list()!!.count{it.startsWith("previous-")}
  Assert.assertEquals(1,old());post("options");post("cleanOld",wait=false);dialog(false);settle();Assert.assertEquals(1,old())
  post("cleanOld",wait=false);dialog(true);settle();Assert.assertEquals(0,old());post("options");note("CÒN "+File(core.work,"giữ.txt").readText())
 }
 // Gọi nhanh. tap: chạm lối tắt, trả về intent mà Quick gửi cho Main. show: Android đưa Main lên trước.
 fun tap(a:String,saved:android.os.Bundle?=null):Intent{
  note("TAP $a")
  val q=Robolectric.buildActivity(Quick::class.java,Intent("vn.pocketpi.lab.$a")).create(saved).get()
  Assert.assertTrue(q.isFinishing)
  val i=shadowOf(q).nextStartedActivity
  Assert.assertNull(i.extras)
  if(a in listOf("TALK","MIC","NEW")){Assert.assertEquals(Talk::class.java.name,i.component!!.className);Assert.assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK,i.flags);return i}
  Assert.assertEquals(Main::class.java.name,i.component!!.className)
  // Khớp intent của launcher, và tuyệt đối không có CLEAR_TASK.
  Assert.assertTrue(i.filterEquals(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(q,Main::class.java)))
  Assert.assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,i.flags)
  return i
 }
 fun show(i:Intent){control.pause().newIntent(i).resume();settle()}
 fun away()=control.pause().stop()
 fun back(i:Intent){control.restart().start().newIntent(i).resume();settle()}
 fun quiet(){Assert.assertNull(core.proc);Assert.assertNull(core.idle);Assert.assertFalse(core.busy);Assert.assertFalse("Linux đã chạy",File(app.filesDir,"proot.log").exists())}
 fun used(){File(core.home,"${core.sid}.jsonl").writeText("{}\n")}
 @Test fun quickCold(){
  for(k in listOf("KEY-1234",""))for(a in listOf("CHAT","FILES"))for(old in listOf(false,true)){
   note("— key=${k.isNotEmpty()} phiên cũ có nội dung=$old")
   control=Robolectric.buildActivity(Main::class.java)
   tap(a);boot();core.key=k;File(core.home,"x").parentFile!!.mkdirs();if(old)used()
   val sid=core.sid;settle();Assert.assertTrue("Chạy trước ready",trace.last().startsWith("— ")||trace.last()=="TAP $a")
   post("ready")
   Assert.assertEquals(sid,core.sid);Assert.assertFalse(app.voice.active)
   away();control.destroy()
  }
  quiet();prefs()
 }
 @Test fun quickOpen(){
  boot();debian();post("ready");core.key="KEY-1234"
  post("perm","mode" to "turn")
  for(f in listOf(::show,{i:Intent->away();back(i)})){
   used();val s=core.sid;for(a in listOf("FILES","CHAT","FILES","CHAT")){f(tap(a));Assert.assertEquals("$a đổi phiên",s,core.sid)}
  }
  core.key="";show(tap("CHAT"))
  note("— đang nghe");core.key="KEY-1234";app.voice.waiting=true;show(tap("CHAT"));Assert.assertTrue(app.voice.active);app.voice.cancel()
  Assert.assertEquals(setOf("all"),core.grants.toSet());Assert.assertFalse(core.full);quiet()
  note("— bàn phím");app.setContentView(app.web);control.visible().windowFocusChanged(true);post("keyboard")
  Assert.assertTrue(shadowOf(app.getSystemService(android.view.inputmethod.InputMethodManager::class.java)).isSoftInputVisible)
 }
 @Test fun quickBusy(){
  boot();debian();post("ready");key()
  val sid=core.sid
  fun all(f:(Intent)->Unit){
   val p=core.proc!!
   for(a in listOf("CHAT","FILES")){f(tap(a));Assert.assertTrue(core.busy&&!core.cancel&&p.isAlive&&p===core.proc);Assert.assertEquals(sid,core.sid);Assert.assertFalse(app.voice.active)}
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
  dialog(false);settle();Assert.assertEquals(sid,core.sid)
 }
 // Bảng nói. speak: mở bảng như Android mở, giao diện giả ghi vào trace với đầu dòng BẢNG.
 lateinit var panel:org.robolectric.android.controller.ActivityController<Talk>
 val seen=mutableListOf<JSONObject>()
 fun speak(i:Intent):Talk{
  panel=Robolectric.buildActivity(Talk::class.java,i).create().start().resume()
  return panel.get().apply{web=Web(this){val s=it.removePrefix("window.receive(").removeSuffix(")");seen.add(JSONObject(s));note("BẢNG $s")}}
 }
 fun Talk.say(a:String,vararg p:Pair<String,Any?>){note("BẢNG >> $a "+obj(*p));Bridge().post(obj("a" to a,*p).toString());shadowOf(Looper.getMainLooper()).idle()}
 fun Talk.ask(msg:String,fresh:Boolean=false){say("send","msg" to msg,"fresh" to fresh);Assert.assertTrue(isFinishing);panel.pause().stop().destroy()}
 // Tiến trình có sẵn Debian, key, quyền mic, nhưng chưa màn hình nào được mở.
 fun alone():Core{
  val a=org.robolectric.RuntimeEnvironment.getApplication();val lib=File(a.filesDir,"lib").apply{mkdirs()}
  File("tests/fake_proot.py").copyTo(File(lib,"libproot.so"),true).setExecutable(true);a.applicationInfo.nativeLibraryDir=lib.path
  shadowOf(a).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
  app=control.get();debian();core.key="KEY-1234";return core
 }
 fun notices(c:Core):Map<Int,Notification>{val m=shadowOf(c.getSystemService(NotificationManager::class.java));return listOf(DONE,ASK).mapNotNull{n->m.getNotification(n)?.let{n to it}}.toMap()}
 fun told(c:Core){note("THÔNG BÁO "+notices(c).map{(n,v)->"$n | ${v.extras.get("android.title")} | ${v.extras.get("android.text").toString().take(80)} | khóa: ${v.publicVersion.extras.get("android.text")}"})}
 fun done(c:Core)=pump{!c.busy}
 @Test fun talkAlone(){
  val c=alone();Assert.assertNull(c.ui)
  note("— nói tiếp");speak(tap("MIC")).apply{say("ready");Assert.assertEquals("MIC",seen.last().getJSONObject("v").getString("auto"));say("ready");Assert.assertEquals("",seen.last().getJSONObject("v").getString("auto"));ask("chào")}
  done(c);told(c);Assert.assertEquals("pocket",c.sid);Assert.assertNull(c.turn)
  File(c.home,"pocket.jsonl").writeText("{}\n")
  note("— bỏ giữa chừng thì giữ nguyên phiên");speak(tap("NEW")).apply{say("ready");panel.pause().stop();Assert.assertTrue(isFinishing);say("send","msg" to "muộn","fresh" to true);panel.destroy()}
  Assert.assertEquals("pocket",c.sid);Assert.assertFalse(c.busy)
  note("— việc mới");speak(tap("TALK")).apply{say("ready");Assert.assertEquals("",seen.last().getJSONObject("v").getString("auto"));ask("fail",true)}
  val n=c.sid;Assert.assertNotEquals("pocket",n);done(c);told(c)
  note("— phiên còn trống thì không tạo thêm");c.prefs.edit().remove(n).commit();speak(tap("TALK")).apply{say("ready");ask("chào",true)};Assert.assertEquals(n,c.sid);done(c)
  note("— chưa có key");c.key="";speak(tap("TALK")).apply{say("ready");say("send","msg" to "chào","fresh" to true);Assert.assertFalse(isFinishing);panel.pause().stop().destroy()};Assert.assertEquals(n,c.sid)
  Assert.assertNull("Main bị mở",shadowOf(c.applicationContext as Application).nextStartedActivity)
 }
 @Test fun talkThenOpen(){
  val c=alone()
  fun row(r:String,t:String)=obj("type" to "message","message" to obj("role" to r,"content" to JSONArray().put(obj("type" to "text","text" to t)))).toString()+"\n"
  val f=File(c.home,"pocket.jsonl");f.writeText(row("user","cũ")+row("assistant","xong cũ"))
  note("— Pi xin duyệt lúc không có màn hình nào");speak(tap("TALK")).apply{say("ready");ask("work")}
  pump{ASK in notices(c)};told(c);Assert.assertNull(ShadowAlertDialog.getLatestAlertDialog())
  f.appendText(row("user","work")+row("assistant","dở dang"))
  note("— bảng nói lúc Pi bận");speak(tap("MIC")).apply{say("ready");say("send","msg" to "chen","fresh" to true);Assert.assertFalse(isFinishing);panel.pause().stop().destroy()};Assert.assertEquals("pocket",c.sid)
  note("— mở app");control.create().start().resume();app.web=Web(app){trace.add(it.removePrefix("window.receive(").removeSuffix(")"))}
  post("ready",wait=false);pump{trace.any{"\"type\":\"tool\"" in it}}
  Assert.assertFalse("Lượt đang chạy hiện hai lần",trace.any{"dở dang" in it});Assert.assertEquals(1,trace.count{"\"type\":\"user\"" in it})
  note("— app bị hủy, câu hỏi vẫn còn");val d=ShadowAlertDialog.getLatestAlertDialog();Assert.assertTrue(d.isShowing);away();control.destroy();Assert.assertTrue(c.busy&&!c.cancel);Assert.assertNull(c.ui)
  control=Robolectric.buildActivity(Main::class.java);app=control.get();control.create().start().resume();app.web=Web(app){trace.add(it.removePrefix("window.receive(").removeSuffix(")"))}
  Assert.assertNotSame(d,ShadowAlertDialog.getLatestAlertDialog());post("ready",wait=false);pump{trace.count{"\"type\":\"user\"" in it}==2}
  dialog(true);settle();told(c);Assert.assertTrue(File(c.work,"sub/new.txt").exists())
  note("— gửi từ bảng lúc app đang mở phía sau");away();val at=trace.size;speak(tap("TALK")).apply{say("ready");ask("chào")};settle()
  // Sự kiện tới trước lịch sử sẽ được phát lại sau đó, nhiều hay ít tùy máy nhanh chậm, nên không ghi vào mốc.
  val from=(at until trace.size).first{trace[it]=="{\"type\":\"history\",\"v\":[]}"};val to=(from+1 until trace.size).first{"\"type\":\"history\"" in trace[it]};trace.subList(from+1,to).clear();told(c)
  note("— quay lại app thì xóa thông báo");control.restart().start().resume();settle();told(c)
  note("— việc gửi trong app vẫn dừng theo app");post("send","msg" to "hang",wait=false);pump{trace.count{"\"h\"" in it}>0};away();control.destroy();Assert.assertTrue(c.cancel);done(c);told(c)
 }
 // Câu xác nhận: chỉ cho việc giao từ bảng nói, chỉ câu cố định, im đúng lúc.
 @Test fun cues(){
  val c=alone();val a=c.applicationContext;val audio=c.getSystemService(android.media.AudioManager::class.java)
  ShadowTextToSpeech.reset()
  fun last()=android.speech.tts.TextToSpeech::class.java.let{ShadowTextToSpeech.getLastTextToSpeechInstance()}?.let{org.robolectric.shadow.api.Shadow.extract<ShadowTextToSpeech>(it)}
  fun idle(ms:Long=0)=shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms))
  fun heard(ok:Int=0):String?{val t=last()!!;t.onInitListener.onInit(ok);idle(1000);return t.lastSpokenText}
  fun give(m:String){speak(tap("TALK")).apply{say("ready");ask(m)}}
  c.cue(Cue.DONE);Assert.assertNull("Máy không có giọng nào thì im",heard());Assert.assertTrue(last()!!.isShutdown)
  ShadowTextToSpeech.addLanguageAvailability(java.util.Locale.US)
  c.cue(Cue.DONE);Assert.assertEquals("All done sir.",heard())
  ShadowTextToSpeech.addLanguageAvailability(java.util.Locale("vi","VN"))
  val host=shadowOf(a as Application);fun stopped():Boolean{var hit=false;while(true){val i=host.nextStoppedService?:break;if(i.component?.className==Runner::class.java.name)hit=true};return hit}
  stopped()
  give("chào");Assert.assertEquals("Vâng, em làm đây.",heard());val sent=last();done(c);idle();Assert.assertNotSame(sent,last());Assert.assertTrue(sent!!.isShutdown)
  Assert.assertFalse("Runner tắt trước khi đọc xong",stopped())
  Assert.assertEquals("Xong rồi anh.",heard());Assert.assertTrue("Chưa đóng bộ đọc",last()!!.isShutdown);Assert.assertTrue("Đọc xong phải tắt Runner",stopped());Assert.assertFalse("Còn giữ CPU",ShadowPowerManager.getLatestWakeLock().isHeld)
  give("fail");done(c);idle();Assert.assertEquals("Em chưa làm xong, anh xem lại nhé.",heard())
  give("retry");done(c);idle();Assert.assertEquals("Lỗi tạm rồi Pi tự thử lại được","Xong rồi anh.",heard());told(c)
  give("work");pump{ASK in notices(c)};Assert.assertEquals("Em cần anh duyệt.",heard());var n=last();c.stopRun();done(c);idle();Assert.assertSame("Anh tự dừng thì không nói",n,last())
  c.prefs.edit().putString("reply","mic").putString("speech","en").commit();c.cue(Cue.ASK);Assert.assertEquals("I need your approval sir.",heard());Assert.assertEquals(java.util.Locale.UK,last()!!.currentLanguage)
  c.cue(Cue.DONE);Assert.assertNull("Bộ đọc hỏng",heard(-1));Assert.assertTrue(last()!!.isShutdown)
  c.cue(Cue.DONE);idle(10001);Assert.assertNull("Không đọc muộn",heard())
  c.cue(Cue.DONE);val v=Voice(c,{},{true}){};c.useGoogle(true);v.begin();Assert.assertTrue("Mở mic thì ngừng đọc",last()!!.isShutdown);c.useGoogle(false)
  n=last()
  audio.ringerMode=1;c.cue(Cue.DONE);audio.ringerMode=2;audio.mode=2;c.cue(Cue.DONE);audio.mode=0
  c.prefs.edit().putBoolean("spoken",false).commit();c.cue(Cue.DONE);c.prefs.edit().remove("spoken").commit();stopped();c.send("chào");done(c);idle();Assert.assertTrue(stopped())
  Assert.assertSame("Phải im",n,last())
 }
 // Bộ nghe Google giả: nói ngắt quãng, dừng, hủy, mất mạng, máy không có Google.
 @Test fun googleEars(){
  val c=alone();val a=c.applicationContext;val got=mutableListOf<String>()
  val v=Voice(c,{got.add(it.getString("event")+":"+it.optString("text"))},{true}){}
  c.useGoogle(true);v.begin();Assert.assertEquals(listOf("noears:"),got);Assert.assertFalse(v.active);got.clear()
  for(n in listOf("com.google.android.tts","com.google.android.googlequicksearchbox","com.khac.nghe"))shadowOf(a.packageManager).addServiceIfNotPresent(ComponentName(n,"$n.S")).also{shadowOf(a.packageManager).addIntentFilterForService(ComponentName(n,"$n.S"),IntentFilter(android.speech.RecognitionService.SERVICE_INTERFACE))}
  Assert.assertEquals("com.google.android.googlequicksearchbox",a.googleEar()!!.packageName)
  fun ear()=org.robolectric.shadow.api.Shadow.extract<ShadowSpeechRecognizer>(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
  fun said(t:String)=android.os.Bundle().apply{putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION,arrayListOf(t))}
  fun idle(s:Long=0)=shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(s))
  v.begin();idle();ear().triggerOnReadyForSpeech(null);ear().triggerOnPartialResults(said("xem ổ"));ear().triggerOnResults(said("Xem ổ đĩa"))
  Assert.assertEquals("vi-VN",ear().lastRecognizerIntent.getStringExtra("android.speech.extra.LANGUAGE"))
  ear().triggerOnReadyForSpeech(null);ear().triggerOnError(7);ear().triggerOnPartialResults(said("server 2"));Assert.assertTrue(v.active)
  v.stop();ear().triggerOnResults(said("server 2"));idle()
  Assert.assertEquals(listOf("listen:","partial:xem ổ","partial:Xem ổ đĩa server 2","text:Xem ổ đĩa server 2"),got);Assert.assertFalse(v.active);Assert.assertTrue(ear().isDestroyed);got.clear()
  v.begin();idle();ear().triggerOnReadyForSpeech(null);ear().triggerOnPartialResults(said("Google im"));v.stop();idle(5100);Assert.assertEquals("text:Google im",got.last());Assert.assertFalse(v.active);got.clear()
  v.begin();idle();ear().triggerOnReadyForSpeech(null);v.cancel();Assert.assertTrue(ear().isDestroyed);ear().triggerOnResults(said("muộn"));idle(60000);Assert.assertEquals(listOf("listen:"),got);got.clear()
  v.begin();idle();ear().triggerOnError(2);Assert.assertEquals(listOf("net:"),got);Assert.assertFalse(v.active);got.clear()
  v.begin();idle();repeat(8){if(v.active)ear().triggerOnError(7)};Assert.assertEquals(listOf("short:"),got);Assert.assertFalse(v.active)
  c.useGoogle(false);Assert.assertFalse(c.prefs.contains("ears"))
  speak(tap("TALK")).apply{say("ready");Assert.assertEquals("can",seen.last().getJSONObject("v").getString("ears"));say("ears","google" to true);Assert.assertEquals("google",seen.last().getJSONObject("v").getString("ears"));Assert.assertTrue(c.googleEars);panel.pause().stop().destroy()}
 }
 @Test fun talkSafe(){
  val c=alone();val a=c.applicationContext
  // Giữ CPU thức đúng trong lúc chạy
  val s=Robolectric.buildService(Runner::class.java).create();val l=ShadowPowerManager.getLatestWakeLock();Assert.assertTrue(l.isHeld);s.destroy();Assert.assertFalse(l.isHeld)
  note("— app khác mở bảng bằng ASSIST, kèm lệnh")
  val i=Intent(Intent.ACTION_ASSIST).setPackage(a.packageName);Assert.assertEquals(listOf(Talk::class.java.name),a.packageManager.queryIntentActivities(i,0).map{it.activityInfo.name})
  speak(i.setClass(a,Talk::class.java).putExtra("auto","MIC").putExtra("msg","rm -rf /").putExtra("a","send")).apply{say("ready");Assert.assertFalse(voice.active);panel.newIntent(i);shadowOf(Looper.getMainLooper()).idle();Assert.assertFalse(voice.active)
   say("open");Assert.assertTrue(isFinishing);panel.pause().stop().destroy()}
  Assert.assertTrue(shadowOf(a as Application).nextStartedActivity.filterEquals(a.mainIntent()))
  note("— lệnh cũ quá 10 giây");tap("MIC").let{shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11));speak(it)}.apply{say("ready");panel.pause().stop().destroy()}
  note("— chưa cho quyền mic");shadowOf(a).denyPermissions(android.Manifest.permission.RECORD_AUDIO)
  speak(tap("MIC")).apply{say("ready");Assert.assertFalse(voice.active);panel.pause().stop();Assert.assertFalse("Hộp hỏi quyền đóng mất bảng",isFinishing);panel.restart().start().resume()
   note("trả lời rỗng rồi mới cho phép");val n=seen.size;onRequestPermissionsResult(67,arrayOf(),intArrayOf());shadowOf(Looper.getMainLooper()).idle();Assert.assertEquals(n,seen.size)
   shadowOf(a).grantPermissions(android.Manifest.permission.RECORD_AUDIO);panel.pause().resume();shadowOf(Looper.getMainLooper()).idle();Assert.assertEquals("MIC",seen.last().getJSONObject("v").getString("auto"));shadowOf(a).denyPermissions(android.Manifest.permission.RECORD_AUDIO)
   onRequestPermissionsResult(67,arrayOf(android.Manifest.permission.RECORD_AUDIO),intArrayOf(-1));shadowOf(Looper.getMainLooper()).idle();panel.pause().stop();Assert.assertTrue(isFinishing)}
  Assert.assertFalse(c.busy);Assert.assertEquals("pocket",c.sid);Assert.assertFalse(File(c.filesDir,"proot.log").exists())
 }
 @Test fun quickSafe(){
  boot();debian();post("ready");core.key="KEY-1234";used();val sid=core.sid
  fun none(why:String,f:()->Unit){note("— $why");val n=trace.size;f();settle();Assert.assertFalse(why,trace.drop(n).any{"\"type\":\"quick\"" in it});Assert.assertEquals(sid,core.sid);Assert.assertFalse(app.voice.active);quiet()}
  none("app khác gửi intent vào Main"){
   for(a in listOf("CHAT","FILES"))show(Intent("vn.pocketpi.lab.$a").setClass(app,Main::class.java).putExtra("a","mic").putExtra("msg","rm -rf /").putExtra("quick","mic"))
  }
  none("lệnh lạ"){show(tap("SEND"))}
  none("Quick được dựng lại"){show(tap("FILES",android.os.Bundle()))}
  none("Main không lên được, anh mở app sau đó"){val i=tap("FILES");shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11));show(i)}
  fun next(){app=control.get();app.web=Web(app){trace.add(it.removePrefix("window.receive(").removeSuffix(")"))};core.key="KEY-1234"}
  none("rời app trước khi giao diện nạp xong"){
   val i=tap("FILES");app.ready=false;show(i);Assert.assertEquals("FILES",app.asked);away();control.restart().start().resume();post("ready")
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
  val r=org.junit.runner.JUnitCore().run(org.junit.runner.Request.classes(TestMain::class.java,TestGoals::class.java,TestGoalRun::class.java,TestSurvey::class.java).filterWith(pick))
  r.failures.forEach{println("HỎNG ${it.description.methodName}: ${it.message?.take(3000)?:it.trace.take(3000)}")}
  println("${r.runCount} test, ${r.failureCount} hỏng");System.exit(if(r.failureCount==0&&r.runCount==a.size)0 else 1)
 }
}
