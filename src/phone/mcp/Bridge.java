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

public class Bridge extends AccessibilityService {
 static volatile Bridge instance;
 AlertDialog dialog;
 static final String WX="com.tencent.mm";
 static final String[] names=("open search_contact send_message send_image send_file read_messages list_chats get_unread send_group_message voice_call video_call answer_call hangup_call get_call_status inspect_ui open_chat").split(" ");
 static final String[] desc=("打开微信 搜索联系人 在目标聊天发送文字 分享已授权图片并手选收件人 分享已授权文件并手选收件人 读取当前聊天可见文本 读取当前会话页可见文本 提取可见未读提示 在目标群发送文字 发起语音呼叫 发起视频呼叫 接听当前微信来电 挂断当前微信通话 查询当前界面的通话提示 仅统计微信可见节点及常用按钮，不返回聊天内容" + " 搜索并打开唯一精确匹配的会话").split(" ");
 protected void onServiceConnected(){instance=this;}
 public void onDestroy(){if(instance==this)instance=null;super.onDestroy();}
 public void onAccessibilityEvent(AccessibilityEvent e){}
 public void onInterrupt(){}
 boolean live(ServerSocket ss){return Hub.self!=null && Hub.self.server==ss && instance==this;}
 void check(ServerSocket ss)throws IOException{
  if(!live(ss)||getSystemService(KeyguardManager.class).isKeyguardLocked())throw new IOException("服务停止或手机锁定");
 }
 void confirm(ServerSocket ss,String title,JSONObject args)throws Exception{
  check(ss);
  CompletableFuture<Boolean> ok=new CompletableFuture<>();
  Handler main=new Handler(getMainLooper());
  main.post(()->{
   if(!live(ss)||ok.isDone())return;
   try{
    AlertDialog d=new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
     .setTitle("MCP · "+title).setMessage(args.toString()+"\n请先核对微信当前页面、对方身份及参数，再允许本次操作。")
     .setNegativeButton("拒绝",(x,y)->ok.complete(false)).setPositiveButton("允许一次",(x,y)->ok.complete(true))
     .setOnCancelListener(x->ok.complete(false)).create();
    dialog=d;d.getWindow().setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
    d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();
    main.postDelayed(()->{if(d.isShowing())d.cancel();},30000);
   }catch(Exception e){ok.completeExceptionally(e);}
  });
  if(!ok.get(31,TimeUnit.SECONDS))throw new IOException("已拒绝或超时");
  Thread.sleep(350);check(ss);
 }

 String label(AccessibilityNodeInfo n){
  CharSequence t=n.getText();if(t==null)t=n.getContentDescription();
  return t==null?"":t.toString().trim();
 }
 List<AccessibilityNodeInfo> nodes(ServerSocket ss)throws IOException{
  check(ss);AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null||!WX.contentEquals(String.valueOf(root.getPackageName())))throw new IOException("请先将微信置于前台");
  List<AccessibilityNodeInfo> all=new ArrayList<>();all.add(root);
  for(int i=0;i<all.size()&&all.size()<1500;i++){
   AccessibilityNodeInfo n=all.get(i);
   for(int j=0;j<n.getChildCount();j++){AccessibilityNodeInfo child=n.getChild(j);if(child!=null)all.add(child);}
  }
  all.removeIf(n->!n.isVisibleToUser()||n.isPassword());return all;
 }
 AccessibilityNodeInfo find(ServerSocket ss,String... keys)throws Exception{
  for(int tries=0;tries<8;tries++){
   List<AccessibilityNodeInfo> ns=nodes(ss);
   for(String k:keys){
    AccessibilityNodeInfo hit=null;
    for(AccessibilityNodeInfo n:ns)if(k.equals("#edit")?n.isEditable():!n.isEditable()&&label(n).equals(k)){
     if(hit!=null)throw new IOException("多个匹配项："+k);hit=n;
    }
    if(hit!=null)return hit;
   }
   Thread.sleep(250);
  }
  throw new IOException("未找到控件 "+Arrays.toString(keys));
 }
 void click(ServerSocket ss,String... keys)throws Exception{
  AccessibilityNodeInfo n=find(ss,keys);
  for(int i=0;i<4&&n!=null;i++,n=n.getParent()){
   if(n.isClickable()&&n.isEnabled()){
    check(ss);if(n.performAction(AccessibilityNodeInfo.ACTION_CLICK)){Thread.sleep(500);return;}
    break;
   }
  }
  throw new IOException("无法点击");
 }
 void type(ServerSocket ss,String text)throws Exception{
  AccessibilityNodeInfo n=find(ss,"#edit");
  if(n.getText()!=null&&n.getText().length()>0&&!n.isShowingHintText())throw new IOException("请清空已有输入");
  Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);
  check(ss);if(!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b))throw new IOException("输入失败");
  Thread.sleep(450);
 }
 void chat(ServerSocket ss,String name)throws Exception{
  for(AccessibilityNodeInfo n:nodes(ss)){
   android.graphics.Rect box=new android.graphics.Rect();n.getBoundsInScreen(box);
   String t=label(n);
   if(!n.isEditable()&&box.centerY()<getResources().getDisplayMetrics().heightPixels*0.16
     &&(t.equals(name)||t.matches(java.util.regex.Pattern.quote(name)+" *[(（][0-9]+[)）]")))return;
  }
  throw new IOException("请手动打开目标聊天并确认标题："+name);
 }
 boolean profileCall(ServerSocket ss,String who)throws Exception{
  List<AccessibilityNodeInfo> ns=nodes(ss);
  boolean message=false,call=false;
  for(AccessibilityNodeInfo n:ns){
   message|="发消息".equals(label(n));
   call|="音视频通话".equals(label(n));
  }
  if(!message||!call)return false;
  AccessibilityNodeInfo name=find(ss,who);
  android.graphics.Rect box=new android.graphics.Rect();name.getBoundsInScreen(box);
  if(box.centerY()>getResources().getDisplayMetrics().heightPixels*0.25)
   throw new IOException("无法核对资料页姓名");
  click(ss,"音视频通话");
  return true;
 }
 String inspect(ServerSocket ss)throws Exception{
  List<AccessibilityNodeInfo> ns=nodes(ss);
  JSONObject flags=new JSONObject();
  int clickable=0,editable=0;
  for(AccessibilityNodeInfo n:ns){
   if(n.isClickable())clickable++;
   if(n.isEditable())editable++;
   String t=label(n);
   if(Arrays.asList("搜索","通讯录","发消息","音视频通话","视频通话","语音通话","接听","挂断").contains(t))flags.put(t,true);
  }
  return new JSONObject().put("visible",ns.size()).put("clickable",clickable)
   .put("editable",editable).put("controls",flags).toString();
 }
 String execute(int i,JSONObject a,ServerSocket ss)throws Exception{
  check(ss);String who=a.optString("contact");
  if(i==0){
   Intent intent=getPackageManager().getLaunchIntentForPackage(WX);
   if(intent==null)throw new IOException("未找到微信");
   startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return "已请求启动";
  }
  if(i==3||i==4){
   Uri uri=Uri.parse(a.getString("uri"));
   boolean allowed=false;
   for(UriPermission grant:getContentResolver().getPersistedUriPermissions())if(grant.isReadPermission()&&grant.getUri().equals(uri))allowed=true;
   if(!allowed)throw new IOException("请先在助手中选择文件");
   String mime=getContentResolver().getType(uri);
   if(i==3&&(mime==null||!mime.startsWith("image/")))throw new IOException("非图片");
   startActivity(new Intent(Intent.ACTION_SEND).setPackage(WX).setType(mime==null?"*/*":mime)
    .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION));
   return "已请求微信分享，请手选接收人并发送";
  }
  switch(i){
   case 15:
    click(ss,"搜索");type(ss,who);Thread.sleep(600);
    find(ss,who);confirm(ss,"请核对唯一搜索结果，打开聊天",a);
    click(ss,who);chat(ss,who);return "标题已匹配";
   case 1:click(ss,"搜索");type(ss,who);break;
   case 2:case 8:chat(ss,who);type(ss,a.getString("message"));chat(ss,who);click(ss,"发送");break;
   case 14:return inspect(ss);
   case 9:case 10:
    if(!profileCall(ss,who)){
    chat(ss,who);click(ss,"更多功能按钮，已折叠","更多功能按钮,已折叠","更多功能","加号","+");
    chat(ss,who);click(ss,"视频通话","音视频通话");
    }
    find(ss,"语音通话");find(ss,"视频通话");
    confirm(ss,i==9?"确认拨打语音电话":"确认拨打视频电话",a);
    find(ss,"语音通话");find(ss,"视频通话");
    click(ss,i==9?"语音通话":"视频通话");break;
   case 11:click(ss,"接听","接通");break;
   case 12:click(ss,"挂断","结束通话");break;
   default:
    JSONArray out=new JSONArray();
    for(AccessibilityNodeInfo n:nodes(ss)){
     String t=label(n);if(t.isEmpty())continue;
     if(i==7&&!t.contains("未读")&&!t.matches("[0-9]+[+]?"))continue;
     if(i==13&&!t.matches(".*(接听|挂断|通话中|等待对方|邀请你|已结束|[0-9]+:[0-9]+).*"))continue;
     out.put(t);
    }
    return new JSONObject().put("visibleHints",out).put("verified",false).toString();
  }
  return "已执行界面操作，最终结果请在微信确认";
 }
}
