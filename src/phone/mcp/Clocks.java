package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
public class Clocks extends BroadcastReceiver {
 static SharedPreferences db(Context c){return c.getSharedPreferences("alarms",0);}
 static long next(JSONObject a,long after){
  return Schedule.next(Instant.ofEpochMilli(after).atZone(ZoneId.systemDefault()),a.optString("time"),a.optString("repeat","once"),a.optString("date"),a.optString("holidays"),a.optString("workdays")).toInstant().toEpochMilli();
 }
 static PendingIntent pending(Context c,String id){
  return PendingIntent.getBroadcast(c,0,new Intent(c,Clocks.class).setAction("fire").setData(Uri.parse("alarm:"+id)),PendingIntent.FLAG_IMMUTABLE);
 }
 static boolean exact(Context c){return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
 static void save(Context c,String id,JSONObject a)throws Exception{
  AlarmManager m=c.getSystemService(AlarmManager.class);
  PendingIntent pi=pending(c,id);
  if(a.optBoolean("enabled")){
   if(!exact(c)||!c.getSystemService(NotificationManager.class).areNotificationsEnabled())throw new Exception("请允许精确闹钟和通知");
   m.setAlarmClock(new AlarmManager.AlarmClockInfo(a.getLong("at"),PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE)),pi);
  }else m.cancel(pi);
  db(c).edit().putString(id,a.put("id",id).toString()).commit();
 }
 static synchronized String run(Context c,String op,JSONObject a)throws Exception{
  SharedPreferences p=db(c);long now=System.currentTimeMillis();
  String id=a.optString("id");
  if(op.equals("alarm_list")||op.equals("timer_list")||op.equals("alarm_get_next")){
   JSONArray arr=new JSONArray();JSONObject soon=null;
   for(String k:p.getAll().keySet()){
    JSONObject o=new JSONObject(p.getString(k,"{}"));
    if(op.equals("timer_list")&&!o.has("seconds"))continue;
    arr.put(o);if(o.optBoolean("enabled")&&(soon==null||o.getLong("at")<soon.getLong("at")))soon=o;
   }
   return op.equals("alarm_get_next")?String.valueOf(soon):arr.toString();
  }
  if(op.equals("alarm_create")||op.equals("timer_create")){
   if(p.getAll().size()>=100)throw new Exception("最多保存100项");
   id=UUID.randomUUID().toString();
   long at;
   if(op.startsWith("timer")){
    int sec=a.getInt("seconds");if(sec<1||sec>31536000)throw new Exception("倒计时范围 1–31536000 秒");
    at=now+sec*1000L;
   }else at=next(a,now);
   a.put("enabled",true).put("at",at);save(c,id,a);return a.toString();
  }
  if(!p.contains(id))throw new Exception("不存在的 id");
  JSONObject o=new JSONObject(p.getString(id,"{}"));
  if(op.startsWith("timer")&&!o.has("seconds"))throw new Exception("非倒计时");
  switch(op){
   case "alarm_get":return o.toString();
   case "alarm_delete":case "timer_cancel":
    c.getSystemService(AlarmManager.class).cancel(pending(c,id));p.edit().remove(id).commit();Sound.stop(c,id);return "已删除";
   case "alarm_stop":Sound.stop(c,id);return "已请求停止当前响铃";
   case "alarm_snooze":o.put("at",now+300000).put("enabled",true);break;
   case "alarm_update":
    if(o.has("seconds"))throw new Exception("请重建倒计时");
    for(Iterator<String> it=a.keys();it.hasNext();){String k=it.next();o.put(k,a.get(k));}
    o.put("at",next(o,now));break;
   case "alarm_skip_next":
    if(o.has("seconds")||!o.optBoolean("enabled"))throw new Exception("仅支持启用的时钟");
    if("once".equals(o.optString("repeat","once")))o.put("enabled",false);
    else o.put("at",next(o,o.getLong("at")));break;
   case "timer_pause":
    if(!o.optBoolean("enabled"))throw new Exception("未运行");
    o.put("left",Math.max(1000,o.getLong("at")-now));o.put("enabled",false);break;
   case "timer_resume":
    if(!o.has("left")||o.optBoolean("enabled"))throw new Exception("未暂停");
    o.put("at",now+o.getLong("left")).put("enabled",true);o.remove("left");break;
   case "alarm_enable":o.put("enabled",true).put("at",o.has("seconds")?now+1000L*o.getInt("seconds"):next(o,now));break;
   case "alarm_disable":o.put("enabled",false);break;
   default:throw new Exception("不支持的操作");
  }
  save(c,id,o);if(op.equals("alarm_snooze")||op.equals("alarm_disable"))Sound.stop(c,id);
  return o.toString();
 }
 public void onReceive(Context c,Intent i){
  synchronized(Clocks.class){
   SharedPreferences p=db(c);long now=System.currentTimeMillis();
   boolean fire="fire".equals(i.getAction());
   for(String id:p.getAll().keySet())try{
    if(fire&&!id.equals(i.getData().getSchemeSpecificPart()))continue;
    JSONObject a=new JSONObject(p.getString(id,"{}"));if(!a.optBoolean("enabled"))continue;
    long at=a.getLong("at");
    if(fire&&at>now+1000)continue;
    if(at<=now||(fire&&at<=now+1000)){
     if(fire&&now-at<60000)c.startForegroundService(new Intent(c,Sound.class).putExtra("item",a.toString()));
     if(a.has("seconds")||"once".equals(a.optString("repeat","once")))a.put("enabled",false);
     else a.put("at",next(a,Math.max(now,at)));
    }else if(Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())&&!a.has("seconds"))a.put("at",next(a,now));
    save(c,id,a);
   }catch(Exception e){android.util.Log.w("Clock","Reschedule failed: "+e.getClass().getSimpleName());}
  }
 }
}

