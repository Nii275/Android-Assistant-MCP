package phone.mcp;
import java.time.*;
public class ScheduleTest {
 static void check(String kind,String start,String off,String work,String expected){
  ZonedDateTime now=ZonedDateTime.parse("2026-12-18T09:00:00+08:00[Asia/Shanghai]");
  String actual=Schedule.next(now,"07:00",kind,start,off,work).toLocalDate().toString();
  if(!expected.equals(actual))throw new AssertionError(actual);
  System.out.println(kind+" "+actual+" OK");
 }
 public static void main(String[] args){
  check("once","","","","2026-12-19");
  check("daily","","","","2026-12-19");
  check("weekly","2026-12-18","","","2026-12-25");
  check("weekend","","","","2026-12-19");
  check("workday","","","","2026-12-21");
  check("workday","","2026-12-21","","2026-12-22");
  check("workday","","","2026-12-19","2026-12-19");
  check("once","2027-01-01","","","2027-01-01");
  try{check("once","2026-12-18","","","");throw new AssertionError();}catch(IllegalArgumentException ok){System.out.println("past date rejected OK");}
 }
}
