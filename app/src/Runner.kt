package vn.pocketpi.lab
import android.app.*
import android.content.*

// Giữ thông báo và mức ưu tiên cho app trong lúc Pi làm việc.
class Runner:Service(){
 // Thông báo giữ app sống nhưng không giữ CPU thức: tắt màn hình là Pi có thể đứng giữa chừng.
 private val awake by lazy{getSystemService(android.os.PowerManager::class.java).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,"PocketPi:run").apply{setReferenceCounted(false)}}
 override fun onBind(i:Intent?)=null
 override fun onCreate(){
  super.onCreate()
  awake.acquire(11*60_000L) // lượt chat tối đa 10 phút
  getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("task","Tác vụ Pi",2))
  val open=PendingIntent.getActivity(this,1,mainIntent(),PendingIntent.FLAG_IMMUTABLE)
  startForeground(21,Notification.Builder(this,"task").setSmallIcon(applicationInfo.icon).setContentTitle("PocketPi đang làm việc").setContentText("Chạm để xem hoặc dừng tác vụ").setContentIntent(open).setOngoing(true).build())
 }
 override fun onDestroy(){if(awake.isHeld)awake.release();super.onDestroy()}
 // Việc mới có thể tới khi Runner còn ở lại đọc câu xác nhận của việc trước.
 override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{awake.acquire(11*60_000L);return START_NOT_STICKY}
}
