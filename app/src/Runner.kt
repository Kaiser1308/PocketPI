package vn.pocketpi.lab
import android.app.*
import android.content.*

// Giữ thông báo và mức ưu tiên cho app trong lúc Pi làm việc.
class Runner:Service(){
 override fun onBind(i:Intent?)=null
 override fun onCreate(){
  super.onCreate()
  getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("task","Tác vụ Pi",2))
  val open=PendingIntent.getActivity(this,1,Intent(this,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
  startForeground(21,Notification.Builder(this,"task").setSmallIcon(applicationInfo.icon).setContentTitle("PocketPi đang làm việc").setContentText("Chạm để xem hoặc dừng tác vụ").setContentIntent(open).setOngoing(true).build())
 }
 override fun onStartCommand(i:Intent?,flags:Int,id:Int)=START_NOT_STICKY
}
