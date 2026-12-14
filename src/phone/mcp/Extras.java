package phone.mcp;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Instances;
import org.json.*;
import java.io.*;
import java.net.*;
import java.time.*;
import javax.net.ssl.HttpsURLConnection;

class Extras {
 static boolean handles(String n){return n.startsWith("weather_")||n.startsWith("calendar_")||n.startsWith("navigation_");}
 static String description(String n){
  switch(n){
   case "calendar_list":return "查询系统可见日历，默认一天，可按标题筛选";
   case "calendar_create":return "打开系统日历新建页，需手动保存";
   case "calendar_edit":return "打开日程编辑页，使用 calendar_list 的 event_id，需手动保存";
   case "calendar_open":return "打开指定日期的系统日历";
   case "weather_search":return "将城市名发送到 Open-Meteo 搜索坐标";
   case "weather_current":return "Open-Meteo 当前天气：传 city 或经纬度字符串";
   case "weather_forecast":return "Open-Meteo 未来 1–7 天：传 city 或经纬度字符串";
   case "navigation_route":return "将起终点交给地图规划路线，默认高德驾车，需手动开始";
   case "navigation_search":return "向地图应用提交地点查询，默认系统地图";
   default:return n.replace('_',' ')+(n.startsWith("system")?" 使用系统时钟，需手机确认":" 手机本地操作");
  }
 }
 static String run(Hub h,ServerSocket ss,String n,JSONObject a)throws Exception{
  if(n.startsWith("weather_")){
   Review.ask(h,ss,description(n),a);
   return weather(n,a).put("source","Open-Meteo (https://open-meteo.com/)").toString();
  }
  ZoneId zone=ZoneId.systemDefault();
  Intent i;
  switch(n){
   case "calendar_list":{
    long[] r=Rules.range(a.getString("date"),a.optInt("days",1),zone);
    Rules.require(h.checkSelfPermission("android.permission.READ_CALENDAR")==0,"请在助手中允许查询日历");
    Review.ask(h,ss,description(n),a);
    return events(h,r,a.optString("keyword"),zone);
   }
   case "calendar_open":
    long t=Rules.range(a.getString("date"),1,zone)[0];
    i=new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+t));break;
   case "calendar_create":{
    long start=Rules.event(a.getString("start"),zone),end=Rules.event(a.getString("end"),zone);
    Rules.require(end>start,"结束时间必须晚于开始");
    i=new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
     .putExtra(CalendarContract.Events.TITLE,a.getString("title"))
     .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,end)
     .putExtra(CalendarContract.Events.EVENT_LOCATION,a.optString("location"))
     .putExtra(CalendarContract.Events.DESCRIPTION,a.optString("notes"));break;
   }
   case "calendar_edit":
    long id=Long.parseLong(a.getString("event_id"));Rules.require(id>0,"无效日程 ID");
    i=new Intent(Intent.ACTION_EDIT,ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI,id));break;
   default:
    boolean route=n.equals("navigation_route");
    String url=Rules.map(route,a.getString("destination"),a.optString("origin"),a.optString("mode","driving"),a.optString("provider",route?"amap":"system"));
    i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
    if(url.startsWith("androidamap:"))i.setPackage("com.autonavi.minimap");
  }
  Review.ask(h,ss,description(n),a,i);
  return "已请求打开外部应用，请核对后手动保存或启动；未验证最终结果";
 }
 static String events(Context c,long[] r,String key,ZoneId zone)throws Exception{
  Uri.Builder u=Instances.CONTENT_URI.buildUpon();
  ContentUris.appendId(u,r[0]);ContentUris.appendId(u,r[1]);
  JSONArray results=new JSONArray();boolean more=false;
  try(Cursor rows=c.getContentResolver().query(u.build(),new String[]{Instances.EVENT_ID,Instances.TITLE,Instances.BEGIN,Instances.END,Instances.ALL_DAY,Instances.EVENT_LOCATION},Instances.VISIBLE+"=1",null,Instances.BEGIN+" ASC")){
   if(rows==null)throw new IOException("系统日历不可用");
   while(rows.moveToNext()){
    String title=rows.isNull(1)?"":rows.getString(1);
    if(!title.contains(key))continue;
    if(results.length()>=100){more=true;break;}
    boolean all=rows.getInt(4)!=0;
    results.put(new JSONObject().put("event_id",rows.getString(0)).put("title",title).put("all_day",all)
      .put("start",stamp(rows.getLong(2),all,zone)).put("end",stamp(rows.getLong(3),all,zone)).put("location",rows.getString(5)));
   }
  }
  return new JSONObject().put("events",results).put("truncated",more).put("zone",zone.toString()).toString();
 }
 static String stamp(long ms,boolean all,ZoneId z){
  Instant t=Instant.ofEpochMilli(ms);
  return all?t.atZone(ZoneOffset.UTC).toLocalDate().toString():t.atZone(z).toOffsetDateTime().toString();
 }
 static JSONObject get(String url)throws Exception{
  HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(4500);c.setReadTimeout(6000);
  try{
   int status=c.getResponseCode();if(status!=200)throw new IOException("Open-Meteo HTTP "+status);
   try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buf=new byte[4096];int len;
    while((len=in.read(buf))!=-1){if(out.size()+len>262144)throw new IOException("响应超限");out.write(buf,0,len);}
    return new JSONObject(out.toString("UTF-8"));
   }
  }finally{c.disconnect();}
 }
 static JSONObject weather(String n,JSONObject a)throws Exception{
  double lat,lon;JSONObject result=new JSONObject();
  int days=a.optInt("days",3);Rules.require(days>0&&days<=7,"days: 1–7");
  if(a.has("city")){
   Rules.require(!a.has("latitude")&&!a.has("longitude"),"城市与坐标二选一");
   JSONArray cities=get("https://geocoding-api.open-meteo.com/v1/search?language=zh&count=5&name="+Rules.q(a.getString("city").trim())).optJSONArray("results");
   Rules.require(cities!=null&&cities.length()>0,"未匹配城市，请尝试拼音或坐标");
   if(n.equals("weather_search")||cities.length()>1)return result.put("candidates",cities).put("next","请核对城市后传 latitude 和 longitude 字符串");
   JSONObject place=cities.getJSONObject(0);result.put("place",place);
   lat=place.getDouble("latitude");lon=place.getDouble("longitude");
  }else{
   Rules.require(a.has("latitude")&&a.has("longitude"),"请提供 city 或 latitude 和 longitude");
   lat=Double.parseDouble(a.getString("latitude"));lon=Double.parseDouble(a.getString("longitude"));
  }
  Rules.coords(lat,lon);
  String query=n.equals("weather_current")?"current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,precipitation":
   "daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset&forecast_days="+days;
  return result.put("data",get("https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+"&timezone=auto&"+query));
 }
}
