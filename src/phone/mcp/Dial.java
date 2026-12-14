package phone.mcp;
import android.app.*;import android.content.*;import android.os.*;import android.widget.*;import android.net.Uri;import org.json.*;import java.util.*;import java.time.*;
import android.telecom.*;
public class Dial extends Activity{
 Handler h=new Handler(Looper.getMainLooper());LinearLayout rows;EditText num;
 public void onCreate(Bundle b){
  super.onCreate(b);setShowWhenLocked(!Calls.list.isEmpty());setTurnScreenOn(true);
  ScrollView scroll=new ScrollView(this);setContentView(scroll);
  LinearLayout v=new LinearLayout(this);v.setOrientation(1);v.setPadding(48,120,48,100);scroll.addView(v);
  num=new EditText(this);num.setHint("电话号码");num.setInputType(3);v.addView(num);
  if(getIntent().getData()!=null&&"tel".equals(getIntent().getScheme()))num.setText(getIntent().getData().getSchemeSpecificPart());
  Button go=new Button(this);go.setText("拨打");v.addView(go);go.setOnClickListener(x->{
   try{String n=num.getText().toString();if(!n.matches("[+]?[0-9]{1,20}"))throw new Exception("号码格式错误");
    getSystemService(TelecomManager.class).placeCall(Uri.fromParts("tel",n,null),new Bundle());
   }catch(Exception e){Toast.makeText(this,e.toString(),1).show();}
  });
  rows=new LinearLayout(this);rows.setOrientation(1);v.addView(rows);
 }
 String last="";
 public void onResume(){super.onResume();refresh();}
 public void onPause(){h.removeCallbacksAndMessages(null);super.onPause();}
 void refresh(){
  String key="";for(Call call:Calls.list)key+=call.hashCode()+":"+call.getState();
  if(!key.equals(last)){
   last=key;rows.removeAllViews();
   if(key.isEmpty()){finish();return;}
   for(Call call:Calls.list){
    TextView info=new TextView(this);info.setTextSize(22);info.setText(String.valueOf(call.getDetails().getHandle())+" · "+(call.getState()==Call.STATE_RINGING?"来电":call.getState()==Call.STATE_ACTIVE?"通话中":"状态 "+call.getState()));rows.addView(info);
    for(String pair:new String[]{"answer 接听","reject 拒接","hangup 挂断","speaker_on 免提","speaker_off 听筒","mute 静音","unmute 恢复声音","hold 保持","resume 恢复"}){
     Button b=new Button(this);b.setText(pair.split(" ")[1]);rows.addView(b);
     b.setOnClickListener(v->{try{Calls.control(pair.split(" ")[0],call,"");}catch(Exception e){Toast.makeText(this,e.toString(),1).show();}});
    }
   }
  }
  h.postDelayed(this::refresh,750);
 }
}

