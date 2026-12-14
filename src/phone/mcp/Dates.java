package phone.mcp;
import android.icu.util.ChineseCalendar;
import android.icu.util.Calendar;
import android.icu.util.TimeZone;
import java.time.*;
import java.time.format.*;
import java.util.Locale;
import org.json.JSONObject;

final class Dates {
 static String description(String n){
  switch(n){
   case "datetime_now": return "读取手机本地当前日期、时间、星期和时区";
   case "datetime_tomorrow":return "读取手机当地明天的日期和星期";
   case "datetime_offset":return "按自然日计算日期偏移，支持正负天数";
   case "datetime_weekday":return "查询公历日期是星期几";
   case "datetime_lunar":return "将公历日期换算为中国农历、生肖及干支年";
   default:throw new IllegalArgumentException("未知日期工具");
  }
 }
 static String run(String n,JSONObject a)throws Exception{
  ZonedDateTime now=ZonedDateTime.now();
  LocalDate d=now.toLocalDate();
  if(a.has("date")){
   String date=a.getString("date");
   if(!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new IllegalArgumentException("请使用 YYYY-MM-DD");
   d=LocalDate.parse(date);
  }
  int days=n.equals("datetime_offset")?a.getInt("days"):n.equals("datetime_tomorrow")?1:0;
  if(days < -365000 || days > 365000)throw new IllegalArgumentException("偏移天数超限");
  d=d.plusDays(days);
  if(d.getYear()<1||d.getYear()>9999)throw new IllegalArgumentException("日期越界");
  int w=d.getDayOfWeek().getValue();
  JSONObject r=new JSONObject().put("date",d.toString()).put("weekday","星期"+"一二三四五六日".charAt(w-1))
   .put("iso_weekday",w).put("zone",now.getZone().getId());
  if(n.equals("datetime_now"))r.put("time",now.format(DateTimeFormatter.ofPattern("HH:mm:ss",Locale.ROOT)))
   .put("utc_offset",now.getOffset().toString()).put("epoch_ms",now.toInstant().toEpochMilli());
  if(n.equals("datetime_lunar")){
   if(d.getYear()<1901||d.getYear()>2099)throw new IllegalArgumentException("农历支持 1901–2099");
   ChineseCalendar cal=new ChineseCalendar(TimeZone.getTimeZone("Asia/Shanghai"));
   cal.setTimeInMillis(d.atTime(12,0).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli());
   int m=cal.get(Calendar.MONTH)+1,day=cal.get(Calendar.DAY_OF_MONTH);
   int y=d.getYear()-(d.getMonthValue()<=2&&m>=11?1:0);
   boolean leap=cal.get(Calendar.IS_LEAP_MONTH)!=0;
   String digits="一二三四五六七八九十";
   String lunarDay=day==10?"初十":day==20?"二十":day==30?"三十":""+"初十廿".charAt(day/10)+digits.charAt(day%10-1);
   String stem=""+"甲乙丙丁戊己庚辛壬癸".charAt((y-4)%10)+"子丑寅卯辰巳午未申酉戌亥".charAt((y-4)%12);
   r.put("lunar_year",y).put("lunar_month",m).put("lunar_day",day).put("leap_month",leap)
    .put("zodiac",""+"鼠牛虎兔龙蛇马羊猴鸡狗猪".charAt((y-4)%12)).put("ganzhi",stem)
    .put("lunar",stem+"年"+(leap?"闰":"")+"正二三四五六七八九十冬腊".charAt(m-1)+"月"+lunarDay);
  }
  return r.toString();
 }
}
