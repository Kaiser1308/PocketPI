package vn.pocketpi.lab
import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.os.*
import android.webkit.*
import java.io.*
import java.net.URLDecoder
import java.util.Base64
import org.json.*

// Xem tệp trong app. Tệp có thể do người khác tạo: đọc có giới hạn, không chạy gì trong WebView chính.
private val IMAGES=setOf("png","jpg","jpeg","gif","webp","bmp","heic","heif")
private const val TEXT_MAX=300_000
fun Core.view(path:String){
 val f=local(path);require(f.isFile){"Tệp không còn trong /work"}
 val o=obj("path" to path,"size" to f.length());val ext=f.extension.lowercase()
 try{when{
  ext in IMAGES->o.put("image",picture(f))
  ext=="svg"&&f.length()<2_000_000->o.put("image","data:image/svg+xml;base64,"+Base64.getEncoder().encodeToString(f.readBytes()))
  ext=="pdf"->pdf(f){r->
   val ratio=if(r.pageCount>0)r.openPage(0).use{it.height.toDouble()/it.width} else 1.4
   o.put("pages",r.pageCount).put("ratio",ratio)
  }
  ext in listOf("xlsx","xlsm")->o.put("sheets",Office.sheets(f))
  ext=="docx"->o.put("blocks",Office.word(f))
  ext=="pptx"->o.put("blocks",Office.slides(f))
  ext=="zip"->o.put("entries",Office.entries(f))
  else->{
   val b=f.inputStream().use{i->val a=ByteArray(TEXT_MAX);var n=0;while(n<a.size){val k=i.read(a,n,a.size-n);if(k<0)break;n+=k};a.copyOf(n)}
   if(b.none{it==0.toByte()})o.put("text",String(b)).put("cut",f.length()>TEXT_MAX)
   if(ext in listOf("html","htm"))o.put("html",true)
  }
 }}catch(e:Exception){o.put("error",when(e){is SecurityException->"Tệp có mật khẩu nên không xem trong app được.";is Office.TooBig->e.message;else->"Không đọc được tệp này, có thể tệp hỏng."})}
 catch(e:OutOfMemoryError){o.put("error","Tệp quá lớn để xem trong app.")}
 emit("view",o)
 if(o.optBoolean("html"))openPage(path)
}
private fun webp(b:Bitmap):String=ByteArrayOutputStream().let{b.compress(Bitmap.CompressFormat.WEBP,88,it);"data:image/webp;base64,"+Base64.getEncoder().encodeToString(it.toByteArray())}
private fun picture(f:File):String{
 val b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)){d,info,_->
  d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
  val w=info.size.width;val h=info.size.height;val k=2048.0/maxOf(w,h)
  if(k<1)d.setTargetSize(maxOf(1,(w*k).toInt()),maxOf(1,(h*k).toInt()))
 }
 return try{webp(b)}finally{b.recycle()}
}
// PdfRenderer chỉ cho mở một trang một lúc.
private val pdfLock=Any()
private fun pdf(f:File,use:(android.graphics.pdf.PdfRenderer)->Unit)=synchronized(pdfLock){ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY).use{fd->android.graphics.pdf.PdfRenderer(fd).use(use)}}
fun Core.pdfPage(path:String,n:Int)=pdf(local(path)){r->
 require(n in 0 until r.pageCount)
 r.openPage(n).use{p->
  val w=1400;val h=(w.toDouble()*p.height/p.width).toInt().coerceIn(1,5000)
  val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  try{b.eraseColor(Color.WHITE);p.render(b,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);emit("page",obj("path" to path,"n" to n,"src" to webp(b)))}finally{b.recycle()}
 }
}
fun Core.openPage(path:String)=runOnUiThread{ui?.let{if(it.appInFront&&!it.isDestroyed)it.startActivity(Intent(it,Page::class.java).putExtra("path",path))}}

// Trang HTML chạy ở màn hình riêng: có JavaScript nhưng không có cầu nối Native. Tải trang và gọi mạng thông thường
// đều bị chặn; chỉ dùng được ảnh, CSS, script cùng thư mục, fetch thì không.
class Page:Activity(){
 lateinit var web:WebView
 private val host="work.pocketpi.invalid"
 private var warned=false
 override fun onCreate(b:Bundle?){
  super.onCreate(b)
  val work=File(filesDir,"debian/work");val path=intent.getStringExtra("path")?:return finish()
  val page=File(work,path);val dir=page.parentFile!!
  if(page.canonicalFile!=page.absoluteFile||!page.path.startsWith(work.path+"/"))return finish()
  web=WebView(this)
  web.settings.apply{javaScriptEnabled=true;domStorageEnabled=true;allowFileAccess=false;allowContentAccess=false;useWideViewPort=true;loadWithOverviewMode=true;builtInZoomControls=true;displayZoomControls=false}
  web.webChromeClient=WebChromeClient() // cho alert, confirm
  web.webViewClient=object:WebViewClient(){
   override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest)=r.url.host!=host
   // Luôn tự trả lời, không chuyển yêu cầu nào ra mạng.
   override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse{
    val u=r.url
    if(u.host!=host){if(!warned){warned=true;runOnUiThread{android.widget.Toast.makeText(this@Page,"Trang này cần tải thêm từ mạng, app đã chặn.",android.widget.Toast.LENGTH_LONG).show()}};return deny()}
    val f=File(work,u.path.orEmpty().trimStart('/'))
    if(f.canonicalFile!=f.absoluteFile||!f.path.startsWith(dir.path+"/")||!f.isFile)return deny()
    val type=when(f.extension.lowercase()){"html","htm"->"text/html";"js","mjs"->"text/javascript";"css"->"text/css";"svg"->"image/svg+xml";else->MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())?:"application/octet-stream"}
    return WebResourceResponse(type,if(type.startsWith("text/"))"utf-8" else null,200,"OK",mapOf("Content-Security-Policy" to POLICY,"X-Content-Type-Options" to "nosniff"),f.inputStream())
   }
  }
  setContentView(web)
  web.loadUrl(android.net.Uri.Builder().scheme("https").authority(host).path(path).build().toString())
 }
 private fun deny()=WebResourceResponse("text/plain","utf-8",403,"Blocked",mapOf(),ByteArrayInputStream(ByteArray(0)))
 override fun onDestroy(){if(::web.isInitialized)web.destroy();super.onDestroy()}
 companion object{const val POLICY="default-src 'none'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; media-src 'self' data: blob:; connect-src 'none'; frame-src 'none'; worker-src 'none'; form-action 'none'; base-uri 'none'"}
}
