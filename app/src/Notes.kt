package vn.pocketpi.lab
import java.io.*
import java.net.*
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Base64
import kotlin.concurrent.thread
import org.json.*

// Kho ghi chú: /work/kho khớp với một repo GitHub riêng tư. App giữ token và lo đồng bộ, Pi chỉ đọc ghi tệp.
private const val FILE_MAX=5_000_000L
private const val BATCH=8_000_000L
private const val MASS=5
class NotesError(m:String,val stale:Boolean=false):IOException(m){override fun toString()=message!!}
val Core.notesRepo get()=prefs.getString("notesRepo","")!!
val Core.notesOn get()=notesRepo.isNotEmpty()&&prefs.contains("notesToken")
private val Core.notesDir get()=File(work,"kho")
// Nằm trong Debian để bản sao .pp4 lưu và phục hồi cùng với ghi chú. Để ngoài thì ghi chú cũ vừa phục hồi trông như vừa sửa và đè lên bản mới.
private val Core.notesBase get()=File(home,".pocket-v2/kho.json")
fun Core.showNotes()=emit("notes",obj("repo" to notesRepo,"on" to notesOn,"at" to prefs.getLong("notesAt",0),"error" to prefs.getString("notesError","")))

private class GitHub(val app:Core,val repo:String,val token:String,val alive:()->Boolean){
 fun call(path:String,body:JSONObject?=null,raw:Boolean=false):ByteArray{
  if(!alive())throw NotesError("Đã dừng")
  val c=URL(app.notesApi+path).openConnection() as HttpURLConnection
  app.notesLink=c
  try{
   c.connectTimeout=6000;c.readTimeout=15000;c.instanceFollowRedirects=false
   c.setRequestProperty("Authorization","Bearer $token");c.setRequestProperty("User-Agent","PocketPi")
   c.setRequestProperty("Accept",if(raw)"application/vnd.github.raw+json" else "application/vnd.github+json")
   if(body!=null){c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toString().toByteArray())}}
   val code=c.responseCode
   if(code!=200)throw NotesError(when(code){
    401->"Token GitHub sai hoặc đã hết hạn"
    403,429->"GitHub từ chối: token thiếu quyền Contents đọc và ghi, hoặc gọi quá nhiều"
    301,302,307,404->"Không thấy repo $repo. Kiểm tra tên và xem token đã chọn đúng repo này chưa"
    409->"Repo còn trống. Tạo README trên GitHub trước"
    else->"GitHub báo lỗi $code"})
   return c.inputStream.use{i->val o=ByteArrayOutputStream();val b=ByteArray(65536)
    while(true){if(!alive())throw NotesError("Đã dừng");val n=i.read(b);if(n<0)break;o.write(b,0,n);if(o.size()>2*BATCH)throw NotesError("GitHub trả về quá nhiều dữ liệu")}
    o.toByteArray()}
  }catch(e:NotesError){throw e}catch(e:IOException){throw NotesError(if(alive())"Không kết nối được GitHub" else "Đã dừng")}
  finally{app.notesLink=null;c.disconnect()}
 }
 fun json(path:String,body:JSONObject?=null)=JSONObject(String(call(path,body)))
 fun branch():String{
  val o=json("/repos/$repo")
  if(!o.optBoolean("private"))throw NotesError("Repo này công khai. Kho ghi chú chỉ dùng repo riêng tư")
  return o.getString("default_branch")
 }
 fun head(branch:String)=json("/repos/$repo/git/ref/heads/$branch").getJSONObject("object").getString("sha")
 // Ghi một commit, chỉ khi nhánh vẫn ở đúng head. Có ai vừa sửa thì GitHub từ chối, không ghi đè.
 fun commit(branch:String,head:String,title:String,add:Map<String,ByteArray>,del:List<String>):String{
  val changes=obj("additions" to JSONArray(add.map{obj("path" to it.key,"contents" to Base64.getEncoder().encodeToString(it.value))}),"deletions" to JSONArray(del.map{obj("path" to it)}))
  val input=obj("branch" to obj("repositoryNameWithOwner" to repo,"branchName" to branch),"expectedHeadOid" to head,"message" to obj("headline" to title),"fileChanges" to changes)
  val o=json("/graphql",obj("query" to "mutation(\$i:CreateCommitOnBranchInput!){createCommitOnBranch(input:\$i){commit{oid}}}","variables" to obj("i" to input)))
  o.optJSONArray("errors")?.optJSONObject(0)?.let{
   if(it.optString("type")=="STALE_DATA")throw NotesError("Repo vừa có thay đổi, thử lại sau",true)
   throw NotesError("GitHub không nhận: "+it.optString("message").replace(token,"***").take(200))
  }
  return o.getJSONObject("data").getJSONObject("createCommitOnBranch").getJSONObject("commit").getString("oid")
 }
}

private fun blob(b:ByteArray)=MessageDigest.getInstance("SHA-1").run{update("blob ${b.size}\u0000".toByteArray());digest(b)}.joinToString(""){"%02x".format(it)}
private fun safe(p:String)=p.length in 1..200&&p.none{it<' '||it=='\\'}&&p.split("/").let{s->s.size<=6&&s.none{it.isEmpty()||it=="."||it==".."||it.equals(".git",true)}}
// skip: thứ không đồng bộ (liên kết, tệp quá lớn, tên lạ). Không được coi là đã xóa. Tên thư mục kết thúc bằng "/".
private class Tree(val files:MutableMap<String,String> =sortedMapOf(),val skip:MutableSet<String> =mutableSetOf(),val big:MutableList<String> =mutableListOf()){
 fun skips(p:String)=p in skip||skip.any{it.endsWith("/")&&p.startsWith(it)}
}
private fun Core.localNotes():Tree{
 val t=Tree();val top=local("kho")
 fun walk(dir:File,prefix:String){
  for(f in dir.listFiles()?:return){
   val p=prefix+f.name
   if(Files.isSymbolicLink(f.toPath())){t.skip.add(p);t.skip.add("$p/");continue}
   if(!safe(p)){t.skip.add(if(f.isDirectory)"$p/" else p);continue}
   if(f.isDirectory)walk(f,"$p/")
   else if(!f.isFile||f.length()>FILE_MAX){t.skip.add(p);if(f.isFile)t.big.add(p)}
   else t.files[p]=blob(f.readBytes())
   if(t.files.size>3000)throw NotesError("Kho có quá 3000 tệp")
  }
 }
 walk(top,"");return t
}
private fun Core.readBase():MutableMap<String,String>{
 val m=sortedMapOf<String,String>()
 runCatching{
  val f=notesBase;require(f.canonicalFile==f.absoluteFile&&f.length()<2_000_000)
  val o=JSONObject(f.readText())
  if(o.getString("repo")==notesRepo)o.getJSONObject("files").let{v->for(k in v.keys())if(safe(k))m[k]=v.getString(k)}
 }
 return m
}
private fun Core.place(f:File,b:ByteArray){
 require(f.canonicalFile==f.absoluteFile);f.parentFile!!.mkdirs()
 val t=File.createTempFile("kho",".part",cacheDir)
 try{t.writeBytes(b);if(!t.renameTo(f))throw NotesError("Không ghi được ${f.name}")}finally{t.delete()}
}
// Chữ không được rời máy, dù Pi có lỡ ghi vào ghi chú.
private fun Core.notesSecrets(token:String):List<String>{
 val list=mutableListOf(key,token);val rows=servers()
 for(i in 0 until rows.length())runCatching{JSONObject(secure(rows.getJSONObject(i).getString("secret"),false)).let{list.add(it.optString("value"));list.add(it.optString("passphrase"))}}
 return list.map{it.trim()}.filter{it.length>=6}
}
private class Report{var up=0;var down=0;val notes=mutableListOf<String>()
 fun text()=(listOf(listOfNotNull(if(up>0)"đã lưu $up thay đổi lên GitHub" else null,if(down>0)"đã lấy $down thay đổi về" else null).joinToString(", "))+notes.distinct()).filter{it.isNotEmpty()}.joinToString(". ")}

// So ba bản: lần đồng bộ trước (base), trên máy, trên GitHub. Bên nào đổi thì lấy bên đó, cả hai cùng đổi thì giữ cả hai.
private fun Core.syncOnce(git:GitHub,r:Report){
 val branch=git.branch();var head=git.head(branch)
 val rows=git.json("/repos/${git.repo}/git/trees/$head?recursive=1")
 if(rows.optBoolean("truncated"))throw NotesError("Repo quá lớn để đồng bộ")
 val far=Tree();val list=rows.getJSONArray("tree")
 for(i in 0 until list.length())list.getJSONObject(i).let{o->
  val p=o.getString("path");val type=o.getString("type")
  if(type=="tree")return@let
  if(type=="blob"&&o.getString("mode").startsWith("100")&&o.optLong("size")<=FILE_MAX&&safe(p))far.files[p]=o.getString("sha") else far.skip.add(p)
 }
 val near=localNotes();val base=readBase();val add=sortedMapOf<String,ByteArray>();val del=mutableListOf<String>()
 val top=notesDir
 fun file(p:String)=local("kho/$p")
 // Pi hoặc anh vừa sửa tệp trong lúc đang tải thì để lượt sau.
 fun still(p:String){if(!git.alive())throw NotesError("Đã dừng");val f=file(p);if((if(f.isFile)blob(f.readBytes()) else null)!=near.files[p])throw NotesError("Ghi chú vừa đổi, lượt sau đồng bộ lại")}
 fun fetch(p:String,sha:String)=git.call("/repos/${git.repo}/git/blobs/$sha",raw=true).also{if(blob(it)!=sha)throw NotesError("Tải $p bị lỗi")}
 fun take(p:String,sha:String,b:ByteArray=fetch(p,sha)){still(p);place(file(p),b);base[p]=sha;r.down++}
 near.big.forEach{r.notes.add("Bỏ qua $it vì trên 5 MB")}
 val secrets=notesSecrets(git.token)
 fun give(p:String,b:ByteArray){
  val s=String(b)
  if("PRIVATE KEY-----" in s||secrets.any{it in s})r.notes.add("Không gửi $p vì có key hoặc mật khẩu") else add[p]=b
 }
 try{
  val paths=(near.files.keys+far.files.keys+base.keys).toSortedSet().filter{!near.skips(it)&&!far.skips(it)}
  val gone=paths.filter{base[it]!=null&&near.files[it]==null&&far.files[it]==base[it]}
  // Mất cả loạt thường là nhầm (rm -rf, Debian cài lại): lấy lại từ GitHub thay vì xóa trên đó.
  val restore=gone.isNotEmpty()&&(gone.size>MASS||near.files.isEmpty())
  if(restore)r.notes.add("Thấy mất ${gone.size} tệp cùng lúc nên lấy lại từ GitHub")
  for(p in paths){
   val l=near.files[p];val f=far.files[p];val b=base[p]
   when{
    l==f->if(l==null)base.remove(p) else base[p]=l
    l==b||l==null&&(f!=b||restore)->if(f!=null)take(p,f) else{still(p);if(!file(p).delete())throw NotesError("Không xóa được $p");base.remove(p);r.down++}
    f==b||f==null->if(l==null)del.add(p) else give(p,file(p).readBytes())
    else->{
     val mine=file(p).readBytes();val dot=p.lastIndexOf('.').takeIf{it>p.lastIndexOf('/')+1}?:p.length
     val copy=p.substring(0,dot)+".phone-"+java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.ROOT).format(java.util.Date())+p.substring(dot)
     if(!safe(copy)||file(copy).exists())throw NotesError("Không lưu được bản thứ hai của $p")
     val theirs=fetch(p,f) // tải xong mới tạo bản thứ hai, mất mạng giữa chừng thì không để lại bản thừa
     still(p);place(file(copy),mine);take(p,f,theirs)
     give(copy,mine);r.notes.add("$p bị sửa ở cả hai nơi, bản trên máy lưu thành $copy")
    }
   }
  }
  // base lấy từ đúng những gì đã gửi, không đọc lại đĩa.
  while(add.isNotEmpty()||del.isNotEmpty()){
   val part=linkedMapOf<String,ByteArray>();var n=0L
   for((p,b) in add){if(part.isNotEmpty()&&n+b.size>BATCH)break;part[p]=b;n+=b.size}
   val names=(part.keys+del).toList()
   head=git.commit(branch,head,"Điện thoại: "+names.take(3).joinToString(", ")+(if(names.size>3)" và ${names.size-3} tệp khác" else ""),part,del.toList())
   for((p,b) in part){base[p]=blob(b);add.remove(p)}
   del.forEach{base.remove(it)};r.up+=names.size;del.clear()
  }
 }finally{
  top.mkdirs();place(notesBase,obj("repo" to git.repo,"files" to JSONObject(base as Map<*,*>)).toString().toByteArray())
 }
}
// Chạy ở luồng nền. Trả về câu tóm tắt, rỗng nếu không có gì đổi.
fun Core.syncNotes(repo:String=notesRepo,token:String?=null):String=synchronized(notesLock){
 val ticket=++notesTicket
 try{
  if(!root.isDirectory)throw NotesError("Cài Debian trước")
  prefs.edit().putLong("notesTry",System.currentTimeMillis()).apply()
  val git=GitHub(this,repo,token?:secure(prefs.getString("notesToken","")!!,false)){ticket==notesTicket}
  val r=Report()
  try{syncOnce(git,r)}catch(e:NotesError){if(!e.stale)throw e;syncOnce(git,r)}
  prefs.edit().putLong("notesAt",System.currentTimeMillis()).remove("notesError").apply()
  r.text()
 }catch(e:Exception){
  val m=(e as? NotesError)?.message?:"Lỗi "+e.javaClass.simpleName
  prefs.edit().putString("notesError",m).apply();throw NotesError(m)
 }
}
// Ngắt ngay lần đồng bộ đang chạy, sau đó nó không ghi thêm gì vào /work/kho.
fun Core.stopNotes(){notesTicket++;val c=notesLink;if(c!=null)thread{runCatching{c.disconnect()}}}
// Đầu lượt: lấy bản mới trong lúc Pi khởi động, nhiều nhất mỗi giờ một lần.
fun Core.pullNotes():Thread?=if(!notesOn||System.currentTimeMillis()-prefs.getLong("notesTry",0) in 0..3_600_000)null else thread{runCatching{syncNotes()}}
fun Core.awaitNotes(t:Thread?){if(t!=null){t.join(6000);if(t.isAlive){stopNotes();t.join(500)}}}
// Cuối lượt: chỉ gọi mạng khi ghi chú có thay đổi.
fun Core.pushNotes(){
 if(!notesOn)return
 try{
  val near=localNotes();val base=readBase()
  if(near.files==base.filterKeys{!near.skips(it)})return
  state("Đang lưu kho ghi chú…")
  syncNotes().let{if(it.isNotEmpty()&&!cancel)say("Kho ghi chú: $it.")}
 }catch(e:Exception){if(!cancel)say("Kho ghi chú chưa đồng bộ: "+((e as? NotesError)?.message?:"không đọc được /work/kho")+". Ghi chú vẫn còn trên máy.")}
}
fun Core.saveNotes(o:JSONObject){
 val repo=o.getString("repo").trim().removePrefix("https://github.com/").removeSuffix("/").removeSuffix(".git")
 require(repo.matches(Regex("[A-Za-z0-9-]{1,39}/[A-Za-z0-9._-]{1,100}"))&&!repo.endsWith("/..")&&!repo.endsWith("/.")){"Ghi repo dạng tên/repo"}
 val typed=o.optString("token").trim()
 require(typed.isNotEmpty()||repo==notesRepo&&notesOn){"Dán token GitHub"}
 // Token kiểu cũ mở được mọi repo của tài khoản.
 require(typed.isEmpty()||typed.matches(Regex("github_pat_[A-Za-z0-9_]{20,250}"))){"Cần Fine-grained token, bắt đầu bằng github_pat_"}
 val token=typed.ifEmpty{secure(prefs.getString("notesToken","")!!,false)}
 job{
  if(!root.isDirectory)throw NotesError("Cài Debian trước")
  state("Đang kiểm tra repo…")
  val ticket=++notesTicket;GitHub(this,repo,token){ticket==notesTicket}.run{head(branch())}
  prefs.edit().putString("notesRepo",repo).putString("notesToken",secure(token,true)).remove("notesAt").commit()
  notesNow()
 }
}
fun Core.notesNow(){state("Đang đồng bộ kho ghi chú…");val m=syncNotes();say("✓ Kho ghi chú: "+m.ifEmpty{"không có gì mới"}+".")}
fun Core.forgetNotes(){retire();prefs.edit().remove("notesToken").remove("notesAt").remove("notesTry").remove("notesError").apply();showNotes()}
