package phone.mcp;
import android.app.*;
import android.os.*;
import android.widget.*;
import android.content.*;
import android.view.*;
public class Main extends Activity {
 TextView file;
 protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req==5&&result==RESULT_OK&&data!=null&&data.getData()!=null){
   android.net.Uri u=data.getData();
   try{
    getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
    file.setText(u.toString());
   }catch(Exception e){file.setText(e.toString());}
  }
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView s=new ScrollView(this);
  LinearLayout v=new LinearLayout(this); v.setOrientation(1);v.setPadding(40,80,40,100);s.addView(v);setContentView(s);
  SharedPreferences p=getSharedPreferences("cfg",0);
  String token=p.getString("key",java.util.UUID.randomUUID().toString());
  p.edit().putString("key",token).commit();

  v.setBackgroundColor(0xfff1f6fa);
  section(v,"安卓智能助手   /   0.5");
  TextView status=section(v,Hub.status);
  if(!p.contains("running") && p.getBoolean("resume",false) && "127.0.0.1".equals(p.getString("ip",""))){
   p.edit().putBoolean("running",true).commit();
   startForegroundService(new Intent(this,Hub.class));status.postDelayed(()->status.setText(Hub.status),700);
  }
  EditText ip=new EditText(this);ip.setText(p.getString("ip","127.0.0.1"));v.addView(ip);
  section(v,"端口 8765 · /mcp\n仅允许本机或 VPN。敏感操作需在手机确认。");
  button(v,"通知权限",()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},10);else startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE",getPackageName()));});
  button(v,"启动 MCP 服务",()->{
   p.edit().putString("ip",ip.getText().toString().trim()).putBoolean("running",true).commit();
   startForegroundService(new Intent(this,Hub.class));
   status.postDelayed(()->status.setText(Hub.status),600);
  });
  button(v,"停止 MCP 服务",()->{stopHub(p);status.setText("已请求停止");});
  button(v,"查看密钥",()->{TextView key=new TextView(this);key.setTextIsSelectable(true);key.setText(token);key.setPadding(36,36,36,36);
   AlertDialog d=new AlertDialog.Builder(this).setTitle("仅提供给可信客户端").setView(key).setPositiveButton("关闭",null).create();
   d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();});
  button(v,"更换密钥并停止",()->{stopHub(p);p.edit().remove("key").commit();recreate();});
  button(v,"刷新状态",this::recreate);
  section(v,"日期时间 · 手机本地时区\n今天、明天、日期推算、星期及农历 · 离线可用");
  section(v,"日历 · 系统日程");
  button(v,"允许查询日历",()->requestPermissions(new String[]{"android.permission.READ_CALENDAR"},16));
  button(v,"打开今日日历",()->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis()))));
  section(v,"天气 · Open-Meteo\n按城市或坐标联网查询，不读取设备定位。");
  section(v,"导航 · 地图应用\n支持地点搜索和路线规划，出发前请核对目的地。");
  section(v,"闹钟  ·  离线运行");
  button(v,"精确闹钟授权",()->{if(Build.VERSION.SDK_INT>=31&&!Clocks.exact(this))startActivity(new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM",android.net.Uri.parse("package:"+getPackageName())));else say("已允许");});
  button(v,"新建闹钟",()->new TimePickerDialog(this,(picker,h,m)->{
    try{Clocks.run(this,"alarm_create",new org.json.JSONObject().put("time",String.format(java.util.Locale.ROOT,"%02d:%02d",h,m)));recreate();}catch(Exception e){say(e.toString());}
   },7,0,true).show());
  button(v,"新建倒计时",()->{
   EditText t=new EditText(this);t.setInputType(2);t.setHint("秒数");
   new AlertDialog.Builder(this).setView(t).setPositiveButton("开始",(d,w)->{
    try{Clocks.run(this,"timer_create",new org.json.JSONObject().put("seconds",Integer.parseInt(t.getText().toString())));recreate();}catch(Exception e){say(e.toString());}
   }).show();
  });
  for(String id:Clocks.db(this).getAll().keySet())try{
   org.json.JSONObject o=new org.json.JSONObject(Clocks.db(this).getString(id,"{}"));
   String title=o.optString("label",o.has("seconds")?"倒计时":"闹钟")+" · "+android.text.format.DateFormat.format("MM-dd HH:mm:ss",o.optLong("at"));
   button(v,title+(o.optBoolean("enabled")?"":" 已关闭"),()->{
    new AlertDialog.Builder(this).setTitle(title).setItems(new String[]{"启用","停用","删除"},(d,w)->{
     try{Clocks.run(this,new String[]{"alarm_enable","alarm_disable","alarm_delete"}[w],o);recreate();}catch(Exception e){say(e.toString());}
    }).show();
   });
  }catch(Exception ignored){}
  section(v,"电话  ·  "+(getPackageManager().hasSystemFeature("android.hardware.telephony")?"检测到蜂窝硬件":"未检测到蜂窝电话硬件"));
  button(v,"允许读取通讯录",()->requestPermissions(new String[]{"android.permission.READ_CONTACTS"},11));
  if(getPackageManager().hasSystemFeature("android.hardware.telephony")){
   button(v,"电话权限",()->requestPermissions(new String[]{"android.permission.READ_PHONE_STATE","android.permission.CALL_PHONE"},12));
   button(v,"拨号盘",()->startActivity(new Intent(this,Dial.class)));
   button(v,"实验性默认电话角色",()->{
    android.app.role.RoleManager rm=getSystemService(android.app.role.RoleManager.class);
    if(rm.isRoleAvailable("android.app.role.DIALER"))new AlertDialog.Builder(this).setMessage("未通过蜂窝网络真机验收，仅限测试机。可能错过来电。可在系统默认应用中切回原拨号器。").setPositiveButton("继续",(d,w)->startActivityForResult(rm.createRequestRoleIntent("android.app.role.DIALER"),13)).setNegativeButton("取消",null).show();
   });
  }
  section(v,"微信  ·  无障碍可读取界面和点击，确认后内容会交给客户端。");
  button(v,"微信无障碍设置",()->startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));
  Button pick=new Button(this);pick.setText("授权图片或文件");
  pick.setOnClickListener(a->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),5));
  v.addView(pick);file=new TextView(this);file.setTextIsSelectable(true);v.addView(file);
 }

 void say(String t){Toast.makeText(this,t,1).show();}
 void stopHub(SharedPreferences p){p.edit().putBoolean("running",false).commit();stopService(new Intent(this,Hub.class));}
 TextView section(LinearLayout v,String t){TextView x=new TextView(this);x.setText(t);x.setTextSize(18);x.setTextColor(0xff163a50);x.setPadding(12,34,12,20);v.addView(x);return x;}
 void button(LinearLayout v,String t,Runnable r){Button b=new Button(this);b.setText(t);b.setTextColor(0xffffffff);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff146966));b.setOnClickListener(a->{try{r.run();}catch(Exception e){say(e.toString());}});v.addView(b);}
}
