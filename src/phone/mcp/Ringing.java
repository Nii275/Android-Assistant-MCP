package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
public class Ringing extends Activity{
 public void onCreate(Bundle b){super.onCreate(b);
  try{
   JSONObject o=new JSONObject(getIntent().getStringExtra("item"));String id=o.getString("id");
   if(!id.equals(Sound.active)){finish();return;}
   LinearLayout v=new LinearLayout(this);v.setOrientation(1);v.setGravity(17);setContentView(v);
   TextView t=new TextView(this);t.setTextSize(32);t.setText(o.optString("label","时间到了"));v.addView(t);
   if(o.has("phone")||o.has("wechat")){
    Button action=new Button(this);action.setText(o.has("phone")?"打开拨号盘":"打开微信 · 请手选 "+o.optString("wechat"));v.addView(action);
    action.setOnClickListener(x->{
     try{
      if(getSystemService(KeyguardManager.class).isKeyguardLocked())throw new Exception("请先解锁手机");
      Intent intent=o.has("phone")?new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",o.optString("phone"),null)):getPackageManager().getLaunchIntentForPackage("com.tencent.mm");
      if(intent==null)throw new Exception("未安装微信");
      startActivity(intent);Sound.stop(this,id);finish();
     }catch(Exception e){Toast.makeText(this,e.toString(),1).show();}
    });
   }
   for(String a:new String[]{"停止","5 分钟后再响"}){
    Button btn=new Button(this);btn.setText(a);v.addView(btn);
    btn.setOnClickListener(x->{try{
     if(id.equals(Sound.active)){
      if(a.equals("停止"))Sound.stop(this,id);else Clocks.run(this,"alarm_snooze",o);
     }finish();
    }catch(Exception e){Toast.makeText(this,e.toString(),1).show();}});
   }
  }catch(Exception e){finish();}
 }
}
