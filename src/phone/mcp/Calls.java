package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
import android.telecom.*;
public class Calls extends InCallService{
 static volatile Calls current;
 static final List<Call> list=new java.util.concurrent.CopyOnWriteArrayList<>();
 static Call only()throws Exception{if(list.size()!=1)throw new Exception("需要唯一通话");return list.get(0);}
 final Call.Callback monitor=new Call.Callback(){public void onStateChanged(Call c,int s){show();}};
 public void onCallAdded(Call c){current=this;list.add(c);c.registerCallback(monitor);show();}
 public void onCallRemoved(Call c){c.unregisterCallback(monitor);list.remove(c);show();}
 public void onDestroy(){list.clear();current=null;super.onDestroy();}
 void show(){
  NotificationManager nm=getSystemService(NotificationManager.class);
  if(list.isEmpty()){nm.cancel(70);return;}
  nm.createNotificationChannel(new NotificationChannel("calls","电话",4));
  PendingIntent open=PendingIntent.getActivity(this,70,new Intent(this,Dial.class),PendingIntent.FLAG_IMMUTABLE);
  nm.notify(70,new Notification.Builder(this,"calls").setCategory(Notification.CATEGORY_CALL)
    .setSmallIcon(android.R.drawable.sym_action_call).setContentTitle("电话 · 点按进入通话控制")
    .setContentIntent(open).setFullScreenIntent(open,true).setOngoing(true).build());
 }
 static String control(String name,Call call,String digits)throws Exception{
  if(current==null||!list.contains(call))throw new Exception("通话已变化");
  switch(name){
   case "answer":if(call.getState()!=Call.STATE_RINGING)throw new Exception("非来电");call.answer(VideoProfile.STATE_AUDIO_ONLY);break;
   case "reject":if(call.getState()!=Call.STATE_RINGING)throw new Exception("非来电");call.reject(false,null);break;
   case "hangup":call.disconnect();break;
   case "mute":case "unmute":current.setMuted(name.equals("mute"));break;
   case "speaker_on":case "speaker_off":current.setAudioRoute(name.endsWith("_on")?CallAudioState.ROUTE_SPEAKER:CallAudioState.ROUTE_WIRED_OR_EARPIECE);break;
   case "hold":call.hold();break;
   case "resume":call.unhold();break;
   case "send_dtmf":
    if(!digits.matches("[0-9*#]"))throw new Exception("每次一个按键");
    call.playDtmfTone(digits.charAt(0));new Handler(Looper.getMainLooper()).postDelayed(call::stopDtmfTone,180);break;
   default:throw new Exception("未知电话操作");
  }
  return "已向系统提交："+name;
 }
}
