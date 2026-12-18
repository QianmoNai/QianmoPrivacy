package local.qianmo.nativecheck;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
public class Main extends Activity{
 static int ink=0xff132c47,bg=0xfff2f5f9,muted=0xff52667b,teal=0xff006c54,blue=0xff184672;
 LinearLayout page,head,body,actions;ScrollView sc;TextView title,desc,stat;SharedPreferences prefs;
 JSONObject base; Probe data; boolean busy=false;int filter=0; Thread job;
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 LinearLayout group(boolean v){LinearLayout l=new LinearLayout(this);l.setOrientation(v?1:0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
 GradientDrawable box(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
 TextView txt(String s,int sp,int c,boolean b){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(c);if(b)t.setTypeface(Typeface.DEFAULT_BOLD);return t;}
 LinearLayout.LayoutParams grow(){return new LinearLayout.LayoutParams(0,-2,1);}
 TextView action(String s,boolean selected,View.OnClickListener cb){
  TextView t=txt(s,13,selected?Color.WHITE:blue,true);t.setBackground(box(selected?blue:Color.WHITE,11));pad(t,5,12);t.setGravity(Gravity.CENTER);t.setOnClickListener(cb);return t;
 }
 void add(LinearLayout bar,TextView t){LinearLayout.LayoutParams p=grow();if(bar.getChildCount()!=0)p.leftMargin=dp(6);bar.addView(t,p);}
 public void onCreate(Bundle b){
  super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(0x2010);
  prefs=getSharedPreferences("private",0);
  try{base=new JSONObject(prefs.getString("base","{}"));}catch(Exception e){base=new JSONObject();}
  page=group(true);page.setGravity(Gravity.TOP);page.setBackgroundColor(bg);page.setPadding(dp(14),dp(12),dp(14),0);
  LinearLayout top=group(false);top.addView(txt("原生设备检测",24,ink,true),grow());
  TextView info=txt("权限与说明",13,blue,true);pad(info,4,13);info.setOnClickListener(v->info());top.addView(info);page.addView(top,-1,-2);
  head=group(true);head.setBackground(box(ink,16));pad(head,16,14);
  title=txt("正在读取 Android 接口…",18,Color.WHITE,true);head.addView(title);
  desc=txt("只在本机比较，定位回调最多等待 6 秒，漂移复测约 3 秒。",12,0xffb8d6ef,false);desc.setPadding(0,dp(6),0,0);head.addView(desc);
  page.addView(head,-1,-2);
  actions=group(false);pad(actions,0,9);page.addView(actions,-1,-2);
  sc=new ScrollView(this);body=group(true);sc.addView(body);page.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout foot=group(false);pad(foot,0,9);
  add(foot,action("保存为基准",false,v->save()));add(foot,action("重新检测",true,v->scan()));page.addView(foot,-1,-2);
  setContentView(page);scan();
 }
 void info(){
  new AlertDialog.Builder(this).setTitle("同一应用前后对比").setMessage("先在作用域外保存基准，再加入作用域并冷启动。变化可能来自系统状态，不代表通过检测。\n\n无联网权限。位置只显示与预设中心的距离范围，不保存坐标。设备标识与 Wi-Fi 名称只在应用私有目录保存加盐摘要。\n\n可单独申请定位，用于模拟位置和热点的核对。授权后可重新检测，Android 仍可能限制部分接口。").setNegativeButton("关闭",null).setPositiveButton("仅申请定位",(d,w)->requestPermissions(new String[]{"android.permission.ACCESS_COARSE_LOCATION","android.permission.ACCESS_FINE_LOCATION"},1)).show();
 }
 public void onRequestPermissionsResult(int code,String[] n,int[] r){super.onRequestPermissionsResult(code,n,r);if(!busy)scan();}
 void save(){
  if(busy||data==null)return;
  new AlertDialog.Builder(this).setTitle(base.length()>0?"替换已有基准？":"保存当前读数？").setMessage("将本次读数作为后续比较的基准。").setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{
    base=data.values;prefs.edit().putString("base",base.toString()).commit();filter=0;render();
  }).show();
 }
 void scan(){
  if(busy)return;busy=true;title.setText("正在读取 Android 接口…");desc.setText("只在本机比较，定位回调最多等待 6 秒，漂移复测约 3 秒。");
  String salt=prefs.getString("salt",UUID.randomUUID().toString());prefs.edit().putString("salt",salt).apply();
  job=new Thread(()->{
   try{
    Probe p=new Probe(this,salt).collect();
    runOnUiThread(()->{if(isDestroyed())return;data=p;busy=false;render();});
   }catch(Throwable x){runOnUiThread(()->{title.setText("本次读取中断");desc.setText(x.getClass().getSimpleName());busy=false;});}
  });job.start();
 }
 protected void onDestroy(){if(job!=null)job.interrupt();super.onDestroy();}
 String safe(String v){return v.startsWith("#")?"已读取 · 已遮蔽":v;}
 int state(String key){
  String v=data.values.optString(key),b=base.optString(key);
  if(v.startsWith("—"))return 3;
  if(b.isEmpty())return 0;
  if(b.startsWith("—"))return 4;
  return v.equals(b)?2:1;
 }
 String[] st={"已读取","有变化","相同","无结果","新增读数"};
 void render(){
  int[] counts=new int[5];JSONArray report=new JSONArray();
  for(String key:data.keys){
   int s=state(key);counts[s]++;
   try{report.put(new JSONObject().put("label",key).put("group",data.groups.getString(key)).put("api",data.methods.getString(key)).put("before",safe(base.optString(key))).put("now",safe(data.values.getString(key))).put("result",st[s]));}catch(Exception ignored){}
  }
  try(OutputStream o=openFileOutput("report.json",MODE_PRIVATE)){o.write(report.toString().getBytes("UTF-8"));}catch(Exception ignored){}
  title.setText(base.length()==0?"已读取 "+(data.keys.size()-counts[3])+" 项   /   共 "+data.keys.size()+" 项":counts[1]+" 项变化  ·  "+counts[2]+" 项相同  ·  "+counts[4]+" 项新增");
  desc.setText(base.length()==0?"首次使用请在作用域外保存基准。":"另有 "+counts[3]+" 项无结果。变化只说明读数不同。");
  actions.removeAllViews();
  String[] labels={"全部","有变化","相同","无结果"};
  for(int j=0;j<4;j++){final int i=j;add(actions,action(labels[j],filter==j,v->{filter=i;render();}));}
  body.removeAllViews();String prev="";
  if(filter==0&&data.values.has("网络场景")){
   LinearLayout network=group(true);network.setBackground(box(Color.WHITE,13));pad(network,14,11);
   network.addView(txt("本地网络场景   ·   "+data.values.optString("网络场景"),14,ink,true));
   TextView result=txt("测试    "+data.values.optString("场景网络")+"   ·   VPN "+data.values.optString("场景 VPN"),16,teal,true);
   result.setPadding(0,dp(5),0,dp(4));network.addView(result);
   network.addView(txt("系统    "+data.values.optString("活动网络")+"   ·   VPN "+data.values.optString("系统 VPN"),13,muted,false));
   body.addView(network,-1,-2);
  }
  for(String k:data.keys){
   int s=state(k);if(filter!=0&&s!=filter&&!(s==4&&filter==1))continue;
   String g=data.groups.optString(k);
   if(!g.equals(prev)){TextView t=txt(g,14,muted,true);pad(t,3,9);body.addView(t);prev=g;}
   LinearLayout item=group(true);item.setBackground(box(Color.WHITE,13));pad(item,13,11);
   LinearLayout top=group(false);top.addView(txt(k,15,ink,true),grow());
   TextView badge=txt(st[s],11,(s==1||s==4)?teal:s==3?0xff865000:muted,true);
   badge.setBackground(box((s==1||s==4)?0xffdcf7ef:s==3?0xfffff0d7:0xffedf2f8,7));pad(badge,8,3);top.addView(badge);item.addView(top,-1,-2);
   item.addView(txt(data.methods.optString(k),11,muted,false));
   String prevV=safe(base.optString(k)),now=safe(data.values.optString(k));
   if(now.startsWith("已读取")&&s==1)now="摘要已变化";
   if(now.startsWith("已读取")&&s==2)now="摘要相同";
   TextView val=txt(now,16,(s==1||s==4)?teal:ink,false);val.setPadding(0,dp(4),0,0);item.addView(val);
   if(!prevV.isEmpty()&&s!=2&&(!prevV.equals(now))){TextView old=txt("基准  "+prevV,12,muted,false);old.setPadding(0,dp(3),0,0);item.addView(old);}
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(6);body.addView(item,p);
  }
  if(body.getChildCount()==0)body.addView(txt("该类别暂无数据",15,muted,false));
  sc.scrollTo(0,0);
 }
}
