package phone.mcp;
import android.accessibilityservice.*;
import android.view.accessibility.*;
import android.view.*;
import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Hub extends Service {
 static volatile Hub self;
 static volatile String status="未启动";
 volatile ServerSocket server;
 volatile Socket client;
 final Handler main=new Handler(Looper.getMainLooper());
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  self=this;
  SharedPreferences cfg=getSharedPreferences("cfg",0);
  String ip=cfg.getString("ip","127.0.0.1"),key=cfg.getString("key",null);
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("hub","MCP 服务",NotificationManager.IMPORTANCE_LOW));
  nm.createNotificationChannel(new NotificationChannel("approve","操作确认",NotificationManager.IMPORTANCE_HIGH));
  startForeground(51,new Notification.Builder(this,"hub").setSmallIcon(android.R.drawable.stat_notify_sync)
    .setContentTitle("安卓助手 · MCP").setContentText(ip+":8765/mcp · 点按管理")
    .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE)).build());
  if(key==null||!cfg.getBoolean("running",false)){stopSelf();return START_NOT_STICKY;}
  startServer(ip,key);return START_STICKY;
 }
 public void onDestroy(){String before=status;closeListener();if(before.contains("Exception"))status=before;self=null;super.onDestroy();}
 static final String[] names=Bridge.names,desc=Bridge.desc;
 void closeListener(){
  ServerSocket old=server;server=null;
  try{if(old!=null)old.close();}catch(Exception ignored){}
  try{if(client!=null)client.close();}catch(Exception ignored){}
  Review.cancel(this);
  status="已停止";
 }
 void startServer(String ip,String key){
  closeListener();
  try{
   if(!ip.matches("[0-9]+(\\.[0-9]+){3}")||ip.equals("0.0.0.0"))throw new IOException("请输入单个本机 IPv4");
   if(!"127.0.0.1".equals(ip)){
    android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
    boolean vpn=false;
    for(android.net.Network net:cm.getAllNetworks()){
     android.net.NetworkCapabilities caps=cm.getNetworkCapabilities(net);
     android.net.LinkProperties l=cm.getLinkProperties(net);
     if(caps!=null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)&&l!=null)
      for(android.net.LinkAddress addr:l.getLinkAddresses())if(ip.equals(addr.getAddress().getHostAddress()))vpn=true;
    }
    if(!vpn)throw new IOException("只允许 127.0.0.1 或已连接的 VPN 地址");
   }
   ServerSocket ss=new ServerSocket(8765,4,InetAddress.getByName(ip));
   server=ss;status="运行中 http://"+ip+":8765/mcp";
   getSharedPreferences("cfg",0).edit().putString("ip",ip).putBoolean("resume","127.0.0.1".equals(ip)).commit();
   new Thread(()->{
    while(ss==server){
     try(Socket c=ss.accept()){
      if(ss!=server)return;
      client=c;c.setSoTimeout(5000);serve(c,key,ss);
     }catch(Exception ignored){}
    }
   }).start();
  }catch(Exception e){stopSelf();status=e.toString();}
 }
 void reply(Socket c,int code,String body)throws Exception{
  byte[] bytes=body.getBytes(UTF_8);
  OutputStream out=c.getOutputStream();
  out.write(("HTTP/1.1 "+code+" "+(code==200?"OK":code==202?"Accepted":"Error")+"\r\nContent-Type: application/json\r\nConnection: close\r\nContent-Length: "+bytes.length+"\r\n\r\n").getBytes(UTF_8));
  out.write(bytes);out.flush();
 }
 void serve(Socket c,String key,ServerSocket ss)throws Exception{
  InputStream in=new BufferedInputStream(c.getInputStream());
  StringBuilder h=new StringBuilder();int last=0;
  while(last!=0x0d0a0d0a){
   int b=in.read();if(b<0||h.length()>8192)return;
   last=(last<<8)|b;h.append((char)b);
  }
  String[] lines=h.toString().split("\r\n");
  if(!lines[0].startsWith("POST /mcp HTTP/1.")){reply(c,405,"");return;}
  Map<String,String> hdr=new HashMap<>();
  for(String line:lines){int k=line.indexOf(':');if(k>0)hdr.put(line.substring(0,k).toLowerCase(Locale.ROOT),line.substring(k+1).trim());}
  if(hdr.containsKey("origin")||!("Bearer "+key).equals(hdr.get("authorization"))){reply(c,403,"");return;}
  int n=Integer.parseInt(hdr.getOrDefault("content-length","-1"));
  if(n<1||n>65536){reply(c,400,"");return;}
  byte[] buf=new byte[n];new DataInputStream(in).readFully(buf);
  JSONObject q=new JSONObject(new String(buf,UTF_8));
  if(!q.has("id")){reply(c,202,"");return;}
  JSONObject r=new JSONObject().put("jsonrpc","2.0").put("id",q.get("id"));
  JSONObject p=q.optJSONObject("params");if(p==null)p=new JSONObject();
  JSONObject result=new JSONObject();
  switch(q.optString("method")){
   case "initialize":
    String ver=p.optString("protocolVersion");
    result.put("protocolVersion",Arrays.asList("2025-03-26","2025-06-18","2025-11-25").contains(ver)?ver:"2025-06-18")
     .put("serverInfo",new JSONObject().put("name","android-assistant").put("version","0.5"))
     .put("capabilities",new JSONObject().put("tools",new JSONObject()));break;
   case "ping":break;
   case "tools/list":
    JSONArray tools=new JSONArray();
    for(int i=0;i<names.length;i++){
     JSONObject props=new JSONObject();JSONArray req=new JSONArray();
     for(String f:fields(i)){
      props.put(f,new JSONObject().put("type","string").put("minLength",1));req.put(f);
     }
     tools.put(new JSONObject().put("name","wechat_"+names[i]).put("description",desc[i])
      .put("inputSchema",new JSONObject().put("type","object").put("properties",props).put("required",req).put("additionalProperties",false)));
    }
    Tools.list(tools);result.put("tools",tools);break;
   case "tools/call":
    String value;
    try{
     String name=p.getString("name");
     JSONObject a=p.optJSONObject("arguments");if(a==null)a=new JSONObject();
     if(server!=ss)throw new IOException("服务已停止");
     if(name.startsWith("wechat_")){
      int i=Arrays.asList(names).indexOf(name.substring(7));
      if(i<0)throw new IOException("未知工具");
      for(String f:fields(i))if(!(a.get(f) instanceof String)||a.getString(f).trim().isEmpty())throw new IOException("参数缺失 "+f);
      Bridge b=Bridge.instance;
      if(b==null)throw new IOException("请开启微信无障碍服务");
      b.confirm(ss,desc[i],a);
      value=b.execute(i,a,ss);
     }else value=Tools.run(this,ss,name,a);
    }catch(Exception e){result.put("isError",true);value=e.toString();}
    result.put("content",new JSONArray().put(new JSONObject().put("type","text").put("text",value)));break;
   default:r.put("error",new JSONObject().put("code",-32601).put("message","Method not found"));
  }
  if(!r.has("error"))r.put("result",result);reply(c,200,r.toString());
 }
 String[] fields(int i){
  if(i==2||i==8)return new String[]{"contact","message"};
  if(i==15||i==1||i==9||i==10)return new String[]{"contact"};
  if(i==3||i==4)return new String[]{"uri"};
  return new String[0];
 }
}
