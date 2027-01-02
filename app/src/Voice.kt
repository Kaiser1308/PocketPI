package vn.pocketpi.lab
import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.util.Base64
import java.io.*
import java.util.zip.GZIPInputStream
import org.json.JSONObject
import kotlin.concurrent.thread

// front: màn hình đang mở mic còn hiện. Rời màn hình là phải dừng ghi.
class Voice(private val app:Core,private val out:(JSONObject)->Unit,private val front:()->Boolean,private val levels:Boolean=false,private val ask:()->Unit){
 @Volatile private var session=0
 @Volatile private var running=false
 @Volatile private var recording=false
 private var stream:InputStream?=null
 private var asset=-1
 private var audio:ByteArray?=null
 private var language="vi"
 var waiting=false
 val active get()=running||waiting
 private val buffer=ByteArray(196608)
 private val names=arrayOf("tinyasr.wasm","vi.tzf.gz","vad.gz")
 private var ears:Ears?=null
 private fun tell(event:String,n:Int=0,text:String?=null){
  out(obj("event" to event,"n" to n,"lang" to language,"id" to session,"text" to text))
 }
 fun begin(){
  if(active||!front()||app.busy){tell("reset");return}
  if(app.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
   waiting=true
   ask();return
  }
  app.retire();hush() // đừng thu luôn câu xác nhận đang đọc
  language=app.speech
  names[1]=if(language=="en")"en-ru-uk.tzf.gz" else "vi.tzf.gz"
  val token=++session
  if(app.googleEars){
   val service=app.googleEar()
   if(service==null){tell("noears");return}
   running=true
   ears=Ears(app,service,language){event,n,text->if(token==session&&(event!="level"||levels)){tell(event,n,text);if(event in listOf("text","net","noears","short","error"))cancel()}}
   return
  }
  running=true;recording=true
  thread(name="PocketPi microphone"){
   var mic:AudioRecord?=null
   try{
    val min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
    require(min>0)
    val rec=AudioRecord(MediaRecorder.AudioSource.MIC,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min*2,16000))
    mic=rec
    check(rec.state==AudioRecord.STATE_INITIALIZED)
    if(token!=session||!recording)return@thread
    rec.startRecording();check(rec.recordingState==AudioRecord.RECORDSTATE_RECORDING)
    if(token!=session)return@thread
    tell("listen")
    val bytes=ByteArray(16000*2*45+16000)
    var off=6400
    var last=0
    while(recording&&token==session&&off<bytes.size-9600){
     val n=rec.read(bytes,off,minOf(3200,bytes.size-9600-off),AudioRecord.READ_BLOCKING)
     check(n>0);off+=n
     if(levels&&token==session)tell("level",loud(bytes,off-n,n))
     val sec=(off-6400)/32000
     if(sec!=last&&token==session){last=sec;tell("tick",sec)}
    }
    rec.stop();rec.release();mic=null
    synchronized(this){
     if(token==session){
      recording=false
      if(off<12800){tell("short");cancel()}
      else{audio=bytes.copyOf(off+9600);tell("audio",off+9600)}
     }
    }
    bytes.fill(0)
   }catch(e:Exception){
    if(token==session){tell("error");cancel()}
   }finally{runCatching{mic?.release()}}
  }
 }
 // 0 đến 100, theo thang dB vì tai nghe độ to theo thang đó.
 private fun loud(b:ByteArray,from:Int,n:Int):Int{
  var sum=0.0
  for(i in from until from+n-1 step 2){val v=((b[i+1].toInt() shl 8) or (b[i].toInt() and 255)).toDouble();sum+=v*v}
  return ((20*Math.log10(Math.sqrt(sum/(n/2))+1)-35)*2.2).toInt().coerceIn(0,100)
 }
 fun permission(granted:Boolean){
  if(!waiting)return
  waiting=false
  if(granted)begin() else tell("denied")
 }
 fun stop(){recording=false;ears?.stop()}
 @Synchronized fun cancel(){
  waiting=false;session++;running=false;recording=false
  ears?.close();ears=null
  runCatching{stream?.close()};stream=null;asset=-1
  audio?.fill(0);audio=null;buffer.fill(0)
 }
 @Synchronized fun chunk(id:Int,i:Int):String{
  if(!running||id!=session||i !in 0..3)return ""
  return try{
   if(asset!=i){
    stream?.close()
    stream=if(i==3)ByteArrayInputStream(checkNotNull(audio)) else{
     val raw=app.assets.open("voice/"+names[i])
     if(i==0)raw else GZIPInputStream(raw,65536)
    }
    asset=i
   }
   var off=0
   while(off<buffer.size){
    val n=stream!!.read(buffer,off,buffer.size-off)
    if(n<1)break
    off+=n
   }
   Base64.encodeToString(buffer,0,off,Base64.NO_WRAP)
  }catch(_:Exception){""}
 }
}
