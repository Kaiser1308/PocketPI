package vn.pocketpi.lab
import android.app.*
import android.content.*

// Báo cho anh khi app không ở trước mặt. Màn hình khóa chỉ hiện tiêu đề, không hiện nội dung.
const val DONE=22
const val ASK=23
// Giống hệt intent của launcher, nếu không lần mở bằng icon sau đó có thể tạo thêm một Main.
fun Context.mainIntent():Intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(this,Main::class.java)
 .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
fun Core.tell(id:Int,title:String,text:String){
 val m=getSystemService(NotificationManager::class.java)
 val channel=if(id==ASK)"ask" else "done"
 m.createNotificationChannel(NotificationChannel(channel,if(id==ASK)"Pi cần anh duyệt" else "Pi làm xong",NotificationManager.IMPORTANCE_HIGH))
 fun make()=Notification.Builder(this,channel).setSmallIcon(applicationInfo.icon).setContentTitle(title)
 m.notify(id,make().setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(make().build())
  .setAutoCancel(true).setContentIntent(PendingIntent.getActivity(this,id,mainIntent(),PendingIntent.FLAG_IMMUTABLE)).build())
}
fun Core.untell(id:Int)=getSystemService(NotificationManager::class.java).cancel(id)
