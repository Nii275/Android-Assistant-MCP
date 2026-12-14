package phone.mcp;
import java.time.*;
class RulesTest{
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  ZoneId z=ZoneId.of("America/New_York");
  long[] range=Rules.range("2026-03-08",1,z);
  ok(range[1]-range[0]==23*3600000L);
  try{Rules.event("2026-03-08T02:30",z);throw new AssertionError();}catch(IllegalArgumentException good){}
  try{Rules.range("2026-12-01",32,z);throw new AssertionError();}catch(IllegalArgumentException good){}
  Rules.coords(90,-180);
  for(double d:new double[]{91,Double.NaN,Double.POSITIVE_INFINITY})try{Rules.coords(d,0);throw new AssertionError();}catch(IllegalArgumentException good){}
  for(String app:new String[]{"amap","baidu","google","system"}){
   String u=Rules.map(!app.equals("system"),"火车站 &a=b","起点","walking",app);
   ok(u.contains("%26a%3Db")&&!u.contains("火车站"));
  }
  try{Rules.map(true,"test","","walking","system");throw new AssertionError();}catch(IllegalArgumentException good){}
  System.out.println("calendar 3 / coordinates 4 / map 5 OK");
 }
}
