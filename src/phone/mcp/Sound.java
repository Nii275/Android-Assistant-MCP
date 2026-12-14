package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
import android.media.*;
import android.speech.tts.TextToSpeech;
public class Sound extends Service {
 static volatile String active;
 Ringtone tone;TextToSpeech speech;Handler handler=new Handler(Looper.getMainLooper());
 public IBinder onBind(Intent i){return null;}
 static void stop(Context c,String id){if(id.equals(active))c.stopService(new Intent(c,Sound.class));}
 public int onStartCommand(Intent i,int flags,int start){
  try{
   JSONObject a=new JSONObject(i.getStringExtra("item"));String label=a.optString("label","时间到了");
   active=a.getString("id");
   NotificationManager n=getSystemService(NotificationManager.class);
   NotificationChannel ch=new NotificationChannel("alarm","闹钟响铃",4);ch.setSound(null,null);ch.enableVibration(true);n.createNotificationChannel(ch);
   PendingIntent open=PendingIntent.getActivity(this,60,new Intent(this,Ringing.class).putExtra("item",a.toString()),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   startForeground(60,new Notification.Builder(this,"alarm").setCategory(Notification.CATEGORY_ALARM)
    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(label).setContentText("停止或稍后提醒").setContentIntent(open)
    .setFullScreenIntent(open,true).setOngoing(true).build());
   clear();handler.postDelayed(()->stopSelf(start),180000);
   if(a.optBoolean("voice"))speech=new TextToSpeech(this,r->{if(r==0&&speech!=null)speech.speak(label,TextToSpeech.QUEUE_FLUSH,null,"alarm");});
   handler.postDelayed(()->{
    tone=RingtoneManager.getRingtone(this,RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
    if(tone!=null){tone.setLooping(true);tone.play();}
   },a.optBoolean("voice")?3500:0);
  }catch(Exception e){stopSelf();}
  return START_NOT_STICKY;
 }
 void clear(){handler.removeCallbacksAndMessages(null);if(tone!=null)tone.stop();if(speech!=null){speech.shutdown();speech=null;}}
 public void onDestroy(){clear();active=null;super.onDestroy();}
}
