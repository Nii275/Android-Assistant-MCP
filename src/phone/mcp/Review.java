package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
import java.util.concurrent.*;
public class Review extends Activity {
 static volatile CompletableFuture<Boolean> pending;
 static volatile String current;
 static void cancel(Context c){
  CompletableFuture<Boolean> f=pending;if(f!=null)f.complete(false);
  c.getSystemService(NotificationManager.class).cancel(52);
 }
 static void ask(Hub h,java.net.ServerSocket ss,String title,JSONObject args)throws Exception{
  ask(h,ss,title,args,null);
 }
 static void ask(Hub h,java.net.ServerSocket ss,String title,JSONObject args,Intent launch)throws Exception{
  NotificationManager m=h.getSystemService(NotificationManager.class);
  if(!m.areNotificationsEnabled())throw new Exception("请开启通知权限");
  CompletableFuture<Boolean> f=new CompletableFuture<>();
  String nonce=UUID.randomUUID().toString();
  current=nonce;pending=f;
  Intent i=new Intent(h,Review.class).setAction(nonce).putExtra("title",title).putExtra("body",args.toString(2));
  if(launch!=null)i.putExtra("launch",launch);
  PendingIntent pi=PendingIntent.getActivity(h,52,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
  try{
   m.notify(52,new Notification.Builder(h,"approve").setSmallIcon(android.R.drawable.ic_dialog_alert)
    .setContentTitle("MCP 请求 · "+title).setContentText("点按核对参数，45 秒有效").setContentIntent(pi).build());
   if(!f.get(45,TimeUnit.SECONDS)||ss!=h.server||h.getSystemService(KeyguardManager.class).isKeyguardLocked())throw new Exception("请求已拒绝或失效");
  }finally{f.complete(false);pi.cancel();if(pending==f){pending=null;m.cancel(52);}}
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);
  CompletableFuture<Boolean> f=pending;Intent i=getIntent();
  if(f==null||f.isDone()||!i.getAction().equals(current)){finish();return;}
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
  f.thenRun(()->runOnUiThread(this::finish));
  new AlertDialog.Builder(this).setTitle(i.getStringExtra("title")).setMessage(i.getStringExtra("body"))
   .setNegativeButton("拒绝",(d,w)->f.complete(false)).setPositiveButton("仅允许本次",(d,w)->{
    if(f.isDone()||f!=pending||Hub.self==null||Hub.self.server==null||getSystemService(KeyguardManager.class).isKeyguardLocked()){f.complete(false);return;}
    try{
     Intent launch=i.getParcelableExtra("launch");
     if(launch!=null)startActivity(launch);
     f.complete(true);
    }catch(Exception e){f.completeExceptionally(e);}
   })
   .setOnCancelListener(d->f.complete(false)).show();
 }
}
