package phone.mcp;
import java.time.*;
import java.util.*;
import java.net.URLEncoder;
public class Rules {
 static void require(boolean ok,String message){
  if(!ok)throw new IllegalArgumentException(message);
 }
 static long[] range(String date,int days,ZoneId zone){
  require(days>=1&&days<=31,"days: 1–31");
  LocalDate d=LocalDate.parse(date);
  return new long[]{d.atStartOfDay(zone).toInstant().toEpochMilli(),d.plusDays(days).atStartOfDay(zone).toInstant().toEpochMilli()};
 }
 static long event(String value,ZoneId zone){
  LocalDateTime t=LocalDateTime.parse(value);
  require(zone.getRules().getValidOffsets(t).size()==1,"时间处于夏令时跳跃或重叠区间");
  return t.atZone(zone).toInstant().toEpochMilli();
 }
 static void coords(double lat,double lon){
  require(Math.abs(lat)<=90&&Math.abs(lon)<=180,"坐标越界");
 }
 static String q(String value)throws Exception{return URLEncoder.encode(value,"UTF-8").replace("+","%20");}
 static String map(boolean route,String dest,String start,String mode,String app)throws Exception{
  require(Arrays.asList("driving","walking","transit","bicycling").contains(mode),"未知交通方式");
  String d=q(dest),o=q(start);
  switch(app){
   case "system":
    require(!route,"路线请指定 amap、baidu 或 google");
    return "geo:0,0?q="+d;
   case "amap":
    if(!route)return "https://uri.amap.com/search?keyword="+d+"&src=Assistant&callnative=1";
    require(!mode.equals("bicycling"),"高德此入口不支持骑行，请选择 google");
    return "androidamap://route?sourceApplication=Assistant&dname="+d+(o.isEmpty()?"":"&sname="+o)+"&dev=0&t="+(mode.equals("transit")?"1":mode.equals("walking")?"2":"0");
   case "baidu":
    if(!route)return "https://api.map.baidu.com/place/search?query="+d+"&region="+q("全国")+"&output=html&src=phone.mcp";
    require(!mode.equals("bicycling"),"百度此入口不支持骑行，请选择 google");
    return "https://api.map.baidu.com/direction?origin="+(o.isEmpty()?q("我的位置"):o)+"&destination="+d+"&mode="+mode+"&output=html&src=phone.mcp";
   case "google":
    return "https://www.google.com/maps/"+(route?"dir/?api=1&destination="+d+(o.isEmpty()?"":"&origin="+o)+"&travelmode="+mode:"search/?api=1&query="+d);
   default:throw new IllegalArgumentException("未知地图");
  }
 }
}

