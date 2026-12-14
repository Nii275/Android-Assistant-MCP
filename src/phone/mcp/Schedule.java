package phone.mcp;
import java.time.*;import java.util.*;
public final class Schedule {
 public static ZonedDateTime next(ZonedDateTime now,String time,String repeat,String date,String off,String work){
  if(!time.matches("[0-9]{2}:[0-9]{2}"))throw new IllegalArgumentException("HH:mm");
  LocalTime t=LocalTime.parse(time);
  if(!Arrays.asList("once","daily","weekly","workday","weekend").contains(repeat))throw new IllegalArgumentException("repeat");
  for(int i=0;i<370;i++){
   LocalDate d=now.toLocalDate().plusDays(i);
   if(!date.isEmpty()&&d.isBefore(LocalDate.parse(date)))continue;
   if(repeat.equals("once")&&!date.isEmpty()&&!d.toString().equals(date))break;
   int dow=d.getDayOfWeek().getValue();
   if(repeat.equals("weekly")&&(date.isEmpty()||dow!=LocalDate.parse(date).getDayOfWeek().getValue()))continue;
   boolean wd=work.contains(d.toString())||dow<=5&&!off.contains(d.toString());
   if(repeat.equals("workday")&&!wd||repeat.equals("weekend")&&wd)continue;
   ZonedDateTime z=d.atTime(t).atZone(now.getZone());
   if(z.isAfter(now))return z;
  }
  throw new IllegalArgumentException("请填写未来日期；weekly 需要起始日期，最远 369 天");
 }
}