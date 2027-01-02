package vn.pocketpi.lab
import android.app.*
import android.security.keystore.*
import android.util.Base64
import java.io.*
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.thread
import org.json.*

// Tùy chọn của app, API key, hồ sơ và tệp hướng dẫn cho Pi.
val Core.speech get()=prefs.getString("speech","vi")!!
val Core.reply get()=prefs.getString("reply","vi")!!
val Core.url get()=prefs.getString("url",endpoint)!!
val Core.model get()=prefs.getString("model","deepseek-flash")!!
// ask: hỏi từng lệnh. full: không hỏi. "Hết lượt" chỉ nằm trong grants.
val Core.full get()=prefs.getString("perm","ask")=="full"
// PRoot chỉ chặn lệnh hệ thống cần đổi (seccomp) thay vì chặn tất cả. Đo trên máy thật nhanh gấp đôi, xem docs/hieu-nang.md.
val Core.fast get()=prefs.getBoolean("fast",false)
val Core.keep get()=prefs.getBoolean("keep",false)
val Core.profile get()=prefs.getString("profile","")!!
val Core.engine get()=prefs.getString("engine","")!!
val Core.skillsDir get()=File(home,".pocket-v2/skills")
fun Core.secure(raw:String,save:Boolean):String{
 val name="pi-v2"
 val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
 val k=(ks.getKey(name,null) as? SecretKey)?:KeyGenerator.getInstance("AES","AndroidKeyStore").apply{
  init(KeyGenParameterSpec.Builder(name,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
 }.generateKey()
 val c=Cipher.getInstance("AES/GCM/NoPadding")
 if(save){c.init(Cipher.ENCRYPT_MODE,k);return Base64.encodeToString(c.iv+c.doFinal(raw.toByteArray()),2)}
 val a=Base64.decode(raw,2);c.init(Cipher.DECRYPT_MODE,k,GCMParameterSpec(128,a,0,12));return String(c.doFinal(a,12,a.size-12))
}
fun Core.settings(o:JSONObject){
 retire()
 val u=o.getString("url").trim().trimEnd('/')
 val uri=java.net.URI(u)
 require(uri.scheme=="https"&&!uri.host.isNullOrEmpty()&&uri.userInfo==null&&uri.query==null&&uri.fragment==null){"Cần địa chỉ HTTPS hợp lệ"}
 val m=o.getString("model").trim()
 require(m.matches(Regex("[a-zA-Z0-9_./:-]{1,160}"))){"Tên model không hợp lệ"}
 val k=o.optString("key").trim().ifEmpty{if(url==u&&!o.optBoolean("clear"))key else ""}
 require(!k.contains('\n')&&!k.contains('\r'))
 val p=prefs.edit().putString("url",u).putString("model",m).remove("secret")
 if(o.optBoolean("save")&&k.isNotEmpty())p.putString("secret",secure(k,true))
 val switched=u!=url
 p.apply();key=k
 if(switched)newSession() else config()
 emit("saved")
}
fun Core.options(){
 val mem=ActivityManager.MemoryInfo()
 getSystemService(ActivityManager::class.java).getMemoryInfo(mem)
 val skillNames=skillsDir.listFiles().orEmpty().filter{it.name.matches(Regex("[a-z0-9-]{1,48}"))&&File(it,"SKILL.md").isFile}.map{it.name}
 val o=obj("profile" to profile,"small" to prefs.getBoolean("small",false),"eco" to prefs.getBoolean("eco",true),"keep" to keep,"fast" to if(fast)true else null,"old" to oldRoots().size.takeIf{it>0},"guide" to prefs.getBoolean("guide",false),"skills" to prefs.getBoolean("skills",false),"list" to JSONArray(skillNames),"engine" to engine,"warm" to (idle?.p?.isAlive==true),"retiring" to (retiring?.isAlive==true),"shareNetwork" to shareNetwork,"ram" to 0,"free" to mem.availMem/1048576,"trees" to JSONArray(folders.map{obj("uri" to it.uri.toString(),"name" to android.provider.DocumentsContract.getTreeDocumentId(it.uri),"write" to it.isWritePermission)}))
 // Đo PSS bắt nhân duyệt hết bộ nhớ của app nên không làm ở luồng giao diện.
 // Bật tắt nhanh thì chỉ gửi bản mới nhất, bản cũ về sau không được đè lên.
 val ticket=++optionsSeq
 thread{val json=obj("type" to "options","v" to o.put("ram",android.os.Debug.getPss()/1024)).toString();runOnUiThread{if(ticket==optionsSeq)show(json)}}
}
fun Core.editGuide(o:JSONObject){
 val name=o.optString("name")
 require(name.isEmpty()||name.matches(Regex("[a-z0-9-]{1,48}")))
 val file=if(name.isEmpty())File(work,"AGENTS.md") else File(skillsDir,"$name/SKILL.md")
 require(file.canonicalFile==file.absoluteFile)
 if(!o.has("body")){
  require(file.length()<100000)
  emit("editor",obj("name" to name,"body" to if(file.exists())file.readText() else if(name.isEmpty())"" else "---\nname: $name\ndescription: Mô tả khi nào dùng kỹ năng này\n---\n"))
 }else job{
  install();require(file.canonicalFile==file.absoluteFile)
  val body=o.getString("body");require(body.length<30000)
  file.parentFile!!.mkdirs()
  val t=File.createTempFile("edit",".tmp",file.parentFile);t.writeText(body);check(t.renameTo(file))
  emit("toast","Đã lưu. Bật tính năng trong Hệ thống để áp dụng.")
 }
}
