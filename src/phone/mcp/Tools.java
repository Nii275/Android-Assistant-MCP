package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
import android.telecom.*;
import android.provider.*;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import java.net.ServerSocket;
public class Tools {
 static final Map<String,String> specs=new LinkedHashMap<>();
 static void add(String names,String args){for(String n:names.split(" "))specs.put(n,args);}
 static {
  add("datetime_now datetime_tomorrow","");
  add("datetime_offset","days ?date");
  add("datetime_weekday datetime_lunar","?date");
  add("calendar_list","date ?days ?keyword");
  add("calendar_create","title start end ?location ?notes");
  add("calendar_open","date");
  add("calendar_edit","event_id");
  add("weather_search","city");
  add("weather_current","?city ?latitude ?longitude");
  add("weather_forecast","?city ?latitude ?longitude ?days");
  add("navigation_search","destination ?provider");
  add("navigation_route","destination ?origin ?mode ?provider");
  add("device_status alarm_list alarm_get_next timer_list sim_list phone_get_call_status","");
  add("contacts_search","contact");
  add("phone_call_contact","contact ?sim");
  add("phone_dial","number");add("phone_call","number ?sim");
  add("phone_answer phone_reject phone_hangup phone_mute phone_unmute phone_speaker_on phone_speaker_off phone_hold phone_resume","");
  add("phone_send_dtmf","digit");
  String options=" ?date ?repeat ?holidays ?workdays ?voice ?label ?phone ?wechat";
  add("alarm_create","time"+options);
  add("alarm_update","id ?time"+options);
  add("timer_create","seconds ?label ?voice");
  add("system_alarm_create","time ?label");
  add("system_timer_create","seconds ?label");
  add("alarm_get alarm_skip_next alarm_delete alarm_enable alarm_disable alarm_stop alarm_snooze timer_pause timer_resume timer_cancel","id");
 }
 static String type(String k){return k.equals("voice")?"boolean":(k.equals("seconds")||k.equals("days"))?"integer":"string";}
 static JSONObject schema(String n)throws Exception{
  JSONObject props=new JSONObject();JSONArray req=new JSONArray();
  for(String f:specs.get(n).split(" ")){
   if(f.isEmpty())continue;
   String k=f.replace("?","");if(f.equals(k))req.put(k);
   JSONObject prop=new JSONObject().put("type",type(k));
   if(k.equals("repeat"))prop.put("enum",new JSONArray(Arrays.asList("once","daily","weekly","workday","weekend")));
   if(k.equals("time"))prop.put("description","HH:mm 手机本地时间");
   if(k.equals("sim"))prop.put("description","sim_list 返回的账户序号");
   if(k.equals("date"))prop.put("description","YYYY-MM-DD；weekly 必填起始日");
   if(k.equals("holidays")||k.equals("workdays"))prop.put("description","逗号分隔的 YYYY-MM-DD 调休例外");
   if(k.equals("days"))prop.put("minimum",1).put("maximum",n.startsWith("weather")?7:31);
   if(k.equals("start")||k.equals("end"))prop.put("description","手机本地时间 YYYY-MM-DDTHH:mm");
   if(k.equals("provider"))prop.put("enum",new JSONArray(Arrays.asList("amap","baidu","google","system")));
   if(k.equals("mode"))prop.put("enum",new JSONArray(Arrays.asList("driving","walking","transit","bicycling")));
   if(k.equals("date")&&n.startsWith("calendar"))prop.put("description","YYYY-MM-DD 手机本地日期");
   if(n.startsWith("datetime_")&&k.equals("days"))prop.put("minimum",-365000).put("maximum",365000).put("description","偏移自然日数，可为负数或零");
   if(n.startsWith("datetime_")&&k.equals("date"))prop.put("description","YYYY-MM-DD，默认手机今天");
   props.put(k,prop);
  }
  return new JSONObject().put("type","object").put("properties",props).put("required",req).put("additionalProperties",false);
 }
 static void list(JSONArray out)throws Exception{
  for(String n:specs.keySet())out.put(new JSONObject().put("name",n).put("inputSchema",schema(n))
    .put("description",n.startsWith("datetime_")?Dates.description(n):Extras.description(n)));
 }
 static JSONArray contacts(Context c,String q,boolean exact)throws Exception{
  JSONArray rows=new JSONArray();
  try(Cursor cur=c.getContentResolver().query(Phone.CONTENT_URI,new String[]{Phone.DISPLAY_NAME,Phone.NUMBER},Phone.DISPLAY_NAME+(exact?" = ?":" LIKE ?"),new String[]{exact?q:"%"+q+"%"},null)){
   if(cur!=null)while(cur.moveToNext()&&rows.length()<20)rows.put(new JSONObject().put("name",cur.getString(0)).put("number",cur.getString(1)));
  }return rows;
 }
 static String run(Hub h,ServerSocket ss,String n,JSONObject a)throws Exception{
  if(!specs.containsKey(n))throw new Exception("未知工具");
  JSONObject sc=schema(n);JSONArray required=sc.getJSONArray("required");
  for(int j=0;j<required.length();j++)a.get(required.getString(j));
  for(Iterator<String> it=a.keys();it.hasNext();){String k=it.next();
   if(!sc.getJSONObject("properties").has(k))throw new Exception("未知参数 "+k);
   Object v=a.get(k);
   if(type(k).equals("boolean")?!(v instanceof Boolean):type(k).equals("integer")?!(v instanceof Integer):!(v instanceof String)||v.toString().trim().isEmpty()||v.toString().length()>1024)throw new Exception("参数格式错误 "+k);
  }
  if(n.startsWith("datetime_"))return Dates.run(n,a);
  TelecomManager tel=h.getSystemService(TelecomManager.class);
  boolean phone=h.getPackageManager().hasSystemFeature("android.hardware.telephony");
  if(n.equals("device_status"))return new JSONObject().put("api",Build.VERSION.SDK_INT).put("telephony",phone).put("wechat_access",Bridge.instance!=null)
   .put("exact_alarm",Clocks.exact(h)).put("notifications",h.getSystemService(NotificationManager.class).areNotificationsEnabled())
   .put("default_dialer",tel!=null&&h.getPackageName().equals(tel.getDefaultDialerPackage())).put("zone",ZoneId.systemDefault().toString()).toString();
  if(n.startsWith("phone_")&&!phone)throw new Exception("未检测到蜂窝电话硬件");
  Call target=null;
  if(n.startsWith("phone_")&&!Arrays.asList("phone_call","phone_call_contact","phone_dial","phone_get_call_status").contains(n)){
   target=Calls.only();a.put("call",String.valueOf(target.getDetails().getHandle()));
  }
  if(a.has("phone")&&!a.getString("phone").matches("[+]?[0-9]{5,18}"))throw new Exception("提醒号码不正确");
  if(a.has("phone")&&a.has("wechat"))throw new Exception("每次提醒选一种渠道");
  if(Extras.handles(n))return Extras.run(h,ss,n,a);
  Review.ask(h,ss,n,a);
  if(target!=null)return Calls.control(n.substring(6),target,a.optString("digit"));
  if(n.equals("phone_get_call_status"))return new JSONObject().put("inCall",tel.isInCall()).put("managed",Calls.list.size()).toString();
  if(n.equals("contacts_search"))return contacts(h,a.getString("contact"),false).toString();
  if(n.equals("sim_list")){
   JSONArray out=new JSONArray();int idx=0;
   for(PhoneAccountHandle handle:tel.getCallCapablePhoneAccounts())out.put(new JSONObject().put("sim",""+(++idx)).put("label",tel.getPhoneAccount(handle).getLabel().toString()));
   return out.toString();
  }
  if(n.startsWith("phone_")){
   String number=a.optString("number");
   if(n.equals("phone_call_contact")){
    JSONArray arr=contacts(h,a.getString("contact"),true);
    if(arr.length()!=1)throw new Exception("号码不唯一或未找到，请使用 contacts_search");
    number=android.telephony.PhoneNumberUtils.normalizeNumber(arr.getJSONObject(0).getString("number"));
   }
   if(!number.matches("[+]?[0-9]{5,18}")||h.getSystemService(android.telephony.TelephonyManager.class).isEmergencyNumber(number))throw new Exception("拒绝紧急号码、短号或非标准号码");
   Uri uri=Uri.fromParts("tel",number,null);
   if(n.equals("phone_dial")){
    h.startActivity(new Intent(Intent.ACTION_DIAL,uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return "已请求打开拨号器，未拨出";
   }
   Bundle extras=new Bundle();JSONObject details=new JSONObject().put("number",number);
   if(a.has("sim")){
    PhoneAccountHandle handle=tel.getCallCapablePhoneAccounts().get(a.getInt("sim")-1);
    details.put("sim",tel.getPhoneAccount(handle).getLabel().toString());extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE,handle);
   }
   Review.ask(h,ss,"确认拨出电话（可能收费）",details);
   tel.placeCall(uri,extras);return "已请求系统拨号，未验证接通";
  }
  if(n.startsWith("system_")){
   Intent i;
   if(n.contains("timer")){
    int t=a.getInt("seconds");if(t<1||t>86400)throw new Exception("秒数超限");
    i=new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,t);
   }else{
    LocalTime t=LocalTime.parse(a.getString("time"));
    i=new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,t.getHour()).putExtra(AlarmClock.EXTRA_MINUTES,t.getMinute());
   }
   h.startActivity(i.putExtra(AlarmClock.EXTRA_MESSAGE,a.optString("label")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return "已请求系统时钟，请在手机核对";
  }
  return Clocks.run(h,n,a);
 }
}

