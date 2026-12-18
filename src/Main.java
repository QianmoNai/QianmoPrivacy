package local.qianmo.privacy;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.SimpleDateFormat;
import java.io.*;

public class Main extends Activity {
 static final int bg=0xfff2f6f5,ink=0xff102d37,dim=0xff506771,teal=0xff006c5c,mint=0xff95efd3,white=Color.WHITE,amber=0xff9e4b0a;
 SharedPreferences p;Bundle b;JSONArray events;JSONObject last;LinearLayout page,bar,foot;ScrollView scroll;
 int tab;boolean current,verified;long revision;
 final SimpleDateFormat clock=new SimpleDateFormat("MM-dd HH:mm:ss",Locale.CHINA);
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 void pad(View v,int w,int h){v.setPadding(dp(w),dp(h),dp(w),dp(h));}
 GradientDrawable box(int c,int r){GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(r));g.setColor(c);return g;}
 LinearLayout stack(boolean vert){LinearLayout v=new LinearLayout(this);v.setOrientation(vert?1:0);v.setGravity(vert?Gravity.START:Gravity.CENTER_VERTICAL);return v;}
 TextView tx(String s,int size,int col,boolean bold){if(dark){if(col==dim)col=muted;else if(col==teal)col=accent;else if(col==amber)col=0xffffcb8a;}TextView v=new TextView(this);v.setForceDarkAllowed(false);v.setTextSize(size);v.setTextColor(col);
  v.setText(s);if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);return v;}
 LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}
 void gap(LinearLayout l,int n){l.addView(new View(this),-1,dp(n));}
 void space(LinearLayout l,int n){l.addView(new View(this),dp(n),1);}
 LinearLayout card(int color){
  LinearLayout v=stack(true);pad(v,15,14);v.setBackground(box(color,16));page.addView(v,-1,-2);gap(page,10);return v;
 }
 TextView button(String s,int c,int bgc,View.OnClickListener cb){
  TextView v=tx(s,14,c,true);v.setGravity(Gravity.CENTER);v.setBackground(box(bgc,12));pad(v,9,12);v.setOnClickListener(cb);return v;
 }
 TextView chip(String s,int col,int bgc){TextView t=tx(s,11,col,true);t.setBackground(box(bgc,7));pad(t,8,4);return t;}
 void section(String s){TextView t=tx(s,13,dim,true);pad(t,3,8);page.addView(t);}
 Switch toggle(String key){
  Switch v=new Switch(this);v.setChecked(b.getBoolean(key));v.setContentDescription(key);v.setShowText(false);v.setSwitchMinWidth(dp(42));v.setMinimumHeight(dp(44));
  v.setThumbTintList(ColorStateList.valueOf(v.isChecked()?accent:0xff728890));v.setTrackTintList(ColorStateList.valueOf(v.isChecked()?0xff93daca:0xffd9e2e3));
  v.setOnCheckedChangeListener((x,a)->{Spec.changed(p,p.edit().putBoolean(key,a));paint();});return v;
 }
 void divider(LinearLayout l){gap(l,6);View v=new View(this);v.setBackgroundColor(dark?0xff30444b:0xffe7eeed);l.addView(v,-1,dp(1));gap(l,6);}
 @Override protected void attachBaseContext(Context base){
  super.attachBaseContext(base);
  int appearance=Spec.prefs(base).getInt("appearance",0);
  if(appearance==0)return;
  android.content.res.Configuration config=new android.content.res.Configuration();
  config.uiMode=(base.getResources().getConfiguration().uiMode&~48)|(appearance==2?32:16);
  applyOverrideConfiguration(config);
 }
 public void onCreate(Bundle state){
  super.onCreate(state);p=Spec.prefs(this);theme();getWindow().setStatusBarColor(soft);getWindow().setNavigationBarColor(soft);
  if(state!=null)tab=state.getInt("tab");
  LinearLayout root=stack(true);root.setBackgroundColor(soft);root.setPadding(dp(16),dp(6),dp(16),dp(6));
  LinearLayout brand=stack(false);ImageView logo=new ImageView(this);logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));brand.addView(logo,dp(34),dp(34));space(brand,9);
  brand.addView(tx("阡陌隐私",22,mainText,true),flex());brand.addView(button("预设",accent,soft,v->profiles()));brand.addView(button("更多",accent,soft,v->menu()));root.addView(brand,-1,-2);
  bar=stack(false);pad(bar,0,7);root.addView(bar,-1,-2);
  scroll=new ScrollView(this);page=stack(true);scroll.addView(page);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  foot=stack(true);root.addView(foot,-1,-2);setContentView(root);
 }
 protected void onSaveInstanceState(Bundle s){s.putInt("tab",tab);super.onSaveInstanceState(s);}
 protected void onResume(){super.onResume();paint();}
 public void onBackPressed(){if(tab!=0){tab=0;paint();scroll.scrollTo(0,0);}else super.onBackPressed();}
 String val(int k){return last==null?"":last.optString("r"+k);}
 int match(int i){
  if(!current||!Spec.on(b,i))return 0;
  if(i==3)return last.optBoolean("idMatch")?1:-1;
  if(i==6&&last.optBoolean("fine")&&(!last.optBoolean("ssid")||!last.optBoolean("bssid")))return -1;
  
  for(int k=0;k<Spec.READ.length;k++)if(Spec.GROUP[k]==i&&(val(k).startsWith("—")||val(k).isEmpty()))return -2;
  if(i==7&&!last.optBoolean("listMatch"))return -1;
  for(int k=0;k<Spec.READ.length;k++)if(Spec.GROUP[k]==i&&!Spec.expect(b,k).equals(val(k)))return -1;
  return 1;
 }
 void paint(){
  b=Spec.config(this);revision=b.getLong("rev");verified=Spec.trusted(this);
  try{events=new JSONArray(p.getString("history","[]"));}catch(Exception e){events=new JSONArray();}
  last=events.optJSONObject(0);current=last!=null&&last.optLong("rev")==revision&&last.optLong("time")>=p.getLong("probeStart",0);
  bar.removeAllViews();page.removeAllViews();foot.removeAllViews();
  String[] title={"设置","实测","一致性","日志"};
  for(int i=0;i<4;i++){final int j=i;if(i>0)space(bar,4);
   bar.addView(button(title[i],i==tab?white:muted,i==tab?teal:soft,v->{tab=j;paint();scroll.scrollTo(0,0);}),flex());}
  gap(page,5);
  if(tab==0)home();else if(tab==1)details();else if(tab==2)audit();else history();
  gap(foot,6);LinearLayout row=stack(false);
  TextView nativeBtn=button(verified?"原生检测":"检查测试应用",white,teal,v->launch());
  TextView webBtn=button("网页 JS",white,0xff225469,v->startActivity(new Intent(this,WebLab.class)));
  row.addView(nativeBtn,new LinearLayout.LayoutParams(0,dp(49),1));space(row,8);
  row.addView(webBtn,new LinearLayout.LayoutParams(0,dp(49),1));foot.addView(row,-1,-2);
 }
 void hero(){
  LinearLayout v=card(story),r=stack(false);
  int total=0,ok=0,skip=0;for(int i=0;i<Spec.KEYS.length;i++){if(Spec.on(b,i))total++;if(match(i)==1)ok++;if(match(i)==-2)skip++;}
  r.addView(tx("原生设备检测",14,mint,true),flex());r.addView(chip(current?"上次 · API "+last.optInt("api"):"待实测",mint,0xff214752));v.addView(r,-1,-2);gap(v,8);
  String message=!verified?"未找到配套测试应用":!current?"等待本次配置检测":total==0?"原始读数模式":ok+" 组符合预期"+(skip>0?" · "+skip+" 组待测":"")+(total>ok+skip?" · "+(total-ok-skip)+" 组差异":"");
  v.addView(tx(message,22,white,true));gap(v,5);
  v.addView(tx(current?clock.format(new Date(last.optLong("time")))+"   ·   "+(last.optBoolean("fine")?"采样时已授权定位":"采样时未授权定位"):last==null?"在 LSPosed 启用模块，勾选「原生设备检测」后打开测试应用。":"请重新打开检测应用，再返回查看本次配置的结果。",12,0xffc9dde4,false));
 }
 void home(){
  hero();
  LinearLayout block=card(surface),master=stack(false),legend=stack(true);
  legend.addView(tx("启用测试配置",16,mainText,true));legend.addView(tx("LSPosed 作用域内的应用进程",12,dim,false));
  master.addView(legend,flex());master.addView(toggle("master"));block.addView(master,-1,-2);
  if(current){divider(block);networkSummary(block);}
  networkCard();
  LinearLayout location=stack(false);
  location.addView(tx(b.getString("region")+"  ·  "+b.getString("country"),14,muted,true),flex());
  location.addView(button("编辑参数  ›",accent,soft,x->editor()));page.addView(location,-1,-2);
  LinearLayout body=card(surface);
  for(int i=0;i<Spec.KEYS.length;i++){final int j=i;if(i>0)divider(body);
   LinearLayout line=stack(false),label=stack(true);label.addView(tx(Spec.NAMES[i]+(i==8||i<3||(i==3&&!b.getBoolean("snapshot"))?"   ›":""),16,mainText,true));
   label.addView(tx(Spec.desc(b,i),13,dim,false));pad(label,0,6);
   if(i==8||i<3||(i==3&&!b.getBoolean("snapshot")))label.setOnClickListener(v->pick(j));line.addView(label,flex());
   int m=match(i);if(m!=0){line.addView(chip(m>0?(i==3?"摘要匹配":i==6&&!last.optBoolean("fine")?"频率匹配":"匹配"):m==-2?"待测":"有差异",m>0?teal:amber,m>0?good:warn));space(line,8);}
   Switch sw=toggle(Spec.KEYS[i]);sw.setEnabled(b.getBoolean("master"));line.addView(sw);body.addView(line,-1,-2);
  }
  TextView tip=tx("点机型、时区或语言可以改选。本地网页共用这三项及模拟坐标，修改后请重新打开目标应用或检测。预设不会随 Opusetta 自动更新。",12,dim,false);pad(tip,3,4);page.addView(tip);
 }
 void pick(int i){
  if(i==8){editor();return;}
  if(i==3){
   dialog().setTitle("更换 Android ID 测试值？").setMessage("为配套测试应用生成新的随机值，系统原值保持不变。只在本机保存，配置导出不含此值。").setPositiveButton("重新生成",(d,w)->{Spec.changed(p,p.edit().putString("testId",Spec.randomId()));paint();}).setNegativeButton("取消",null).show();return;
  }
  dialog().setTitle(Spec.NAMES[i]).setSingleChoiceItems(Spec.CHOICES[i],Arrays.asList(Spec.CHOICES[i]).indexOf(Spec.desc(b,i)),(d,w)->{
   d.dismiss();
   try{JSONObject j=Profile.export(b);j.put("choice"+i,Spec.CHOICES[i][w]);
    if(i==0)for(int k=0;k<5;k++)j.put(Profile.FIELDS[k],Spec.MODELS[w][k]);
    Profile.apply(p,j);paint();
   }catch(Exception ex){notice("选项不可用");}
  }).setNegativeButton("取消",null).show();
 }
 void networkCard(){
   LinearLayout box=card(surface);
   box.addView(tx("网络净化",16,mainText,true));
   gap(box,4);
   box.addView(tx("在 LSPosed 作用域内的应用进程中生效，不改变系统真实路由。",12,dim,false));
   for(int i=0;i<Spec.NET_KEYS.length;i++){
    divider(box);
    LinearLayout line=stack(false),label=stack(true);
    label.addView(tx(Spec.NET_NAMES[i],16,mainText,true));
    label.addView(tx(Spec.NET_DESCS[i],13,dim,false));
    pad(label,0,6);
    line.addView(label,flex());
    Switch sw=toggle(Spec.NET_KEYS[i]);sw.setEnabled(b.getBoolean("master"));
    line.addView(sw);box.addView(line,-1,-2);
   }
  }
 void networkSummary(LinearLayout box){
  if(last.optString("网络场景").isEmpty()){
   box.addView(tx("需使用原生设备检测 1.2 重新采样。",13,muted,false));return;
  }
  box.addView(tx("测试   "+last.optString("场景网络")+"   ·   VPN "+last.optString("场景 VPN"),14,accent,true));
  gap(box,4);
  box.addView(tx("系统   "+last.optString("活动网络")+"   ·   VPN "+last.optString("系统 VPN"),13,muted,false));
 }
 void details(){
  hero();if(last==null)return;
  if(!current)page.addView(tx("以下是历史读数，尚未收到新结果。",13,amber,true));
  section("本地网络场景  ·  "+last.optString("网络场景","未采样"));
  LinearLayout network=card(surface);networkSummary(network);gap(network,6);
  network.addView(tx("网络净化开关只在 LSPosed 作用域内的应用进程中生效，不改变系统真实路由、网站出口与连接状态。",12,muted,false));
  for(int i=0;i<Spec.KEYS.length;i++){
   section(Spec.NAMES[i]);LinearLayout v=card(surface);boolean add=false;
   for(int k=0;k<Spec.READ.length;k++)if(Spec.GROUP[k]==i){
    if(add)divider(v);add=true;
    LinearLayout r=stack(false);r.addView(tx(Spec.API[k],13,dim,true),flex());
    boolean absent=val(k).startsWith("—")||val(k).isEmpty(),enabled=current&&Spec.on(b,i),pass=enabled&&Spec.expect(b,k).equals(val(k));
    r.addView(chip(!enabled?"读数":absent?"待测":pass?"匹配":"有差异",!enabled?dim:pass?teal:amber,!enabled?soft:pass?good:warn));v.addView(r,-1,-2);
    v.addView(tx(val(k).isEmpty()?"未返回":val(k),16,mainText,true));
    if(enabled&&!pass)v.addView(tx("预期  "+Spec.expect(b,k),13,amber,false));
   }
   if((i==6||i==7)&&current&&Spec.on(b,i)){
    gap(v,6);boolean checked=last.optBoolean("fine");
    String msg=i==6?"SSID "+(last.optBoolean("ssid")?"匹配":"未确认")+" · BSSID "+(last.optBoolean("bssid")?"匹配":"未确认"):last.optBoolean("listMatch")?"6 个热点的名称、地址和频率摘要全部匹配":"热点摘要未确认";
    v.addView(tx(checked?msg:"检测时没有定位权限，暂未核对热点摘要。",13,dim,false));}
   if(i==8&&current&&Spec.on(b,8)&&!last.optBoolean("fine"))v.addView(tx("可在原生检测的「权限与说明」中单独申请定位权限后重测。",13,dim,false));
   if(i==3){v.addView(tx("Settings.Secure.getString",13,dim,true));
    v.addView(tx(last.optBoolean("idMatch")?"检测结果与预设摘要一致":last.optBoolean("hit")?"已返回测试值，摘要未确认":"未观察到测试值返回",16,mainText,true));
    v.addView(tx("不记录标识符原文，可在检测应用内对照本机摘要。",12,dim,false));}
  }
  if(!last.optString("error").isEmpty())page.addView(tx(last.optString("error"),14,amber,true));
 }
 void history(){
  section("最近 "+events.length()+" 次检测   ·   最多保留 20 次");
  if(events.length()==0)card(surface).addView(tx("暂无记录，请先打开检测应用。",15,dim,false));
  for(int i=0;i<events.length();i++){
   JSONObject o=events.optJSONObject(i);LinearLayout c=card(surface);
   c.addView(tx(clock.format(new Date(o.optLong("time")))+"    ·    配置 "+o.optLong("rev"),15,mainText,true));gap(c,4);
   c.addView(tx(o.optString("r0")+"   /   "+o.optString("r5")+"   /   "+o.optString("r8"),13,dim,false));
   c.addView(tx("PID "+o.optInt("pid")+"   ·   API "+o.optInt("api")+"   ·   ID "+(o.optBoolean("hit")?"已替换":"未替换"),12,teal,false));
   if(!o.optString("网络场景").isEmpty()){
    gap(c,5);c.addView(tx(o.optString("网络场景")+" · 系统 VPN "+o.optString("系统 VPN"),13,muted,false));
   }
   JSONArray log=o.optJSONArray("accesses");
   if(log!=null&&o.optBoolean("fine")){
    gap(c,5);c.addView(tx("热点摘要"+(o.optBoolean("listMatch")?"匹配":"未确认")+" · "+o.optString("r26"),13,muted,false));
   }
   if(log!=null){
    int calls=0,denied=0;
    for(int idx=0;idx<log.length();idx++){
     String state=log.optJSONArray(idx).optString(2);if(!state.equals("跳过"))calls++;if(state.equals("权限受限"))denied++;
    }
    gap(c,8);c.addView(button(calls+" 次访问  ·  "+denied+" 次受限     查看明细  ›",accent,soft,v->access(o)),-1,-2);
   }
   if(!o.optString("error").isEmpty())c.addView(tx(o.optString("error"),13,amber,false));
  }
 }
 void launch(){
  if(!Spec.trusted(this)){notice("请安装随附的原生设备检测 APK。包名和签名都需要匹配。");return;}
  try{p.edit().putLong("probeStart",System.currentTimeMillis()).commit();startActivity(new Intent().setClassName(Spec.TARGET,Spec.TARGET+".Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));}
  catch(Exception e){notice("无法打开检测应用，请检查安装状态。");}
 }
 AlertDialog.Builder dialog(){return dark?new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert):new AlertDialog.Builder(this);}
 void notice(String msg){dialog().setTitle("阡陌隐私").setMessage(msg).setPositiveButton("知道了",null).show();}
 void menu(){
  dialog().setTitle("本地配置").setItems(new String[]{"导出当前配置（含测试坐标）","导入配置","清空运行日志","导出本次结果（脱敏）","界面外观","关于与使用说明"},(dialog,i)->{
   if(i==0||i==1){
    Intent t=new Intent(i==0?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
    if(i==0)t.putExtra(Intent.EXTRA_TITLE,"QianmoPrivacy.json");try{startActivityForResult(t,i+10);}catch(Exception e){notice("系统没有可用的文件选择器。");}
   }else if(i==2){
    dialog().setTitle("清空所有检测记录？").setMessage("保留选项和测试标识符。").setPositiveButton("清空",(d,n)->{p.edit().remove("history").commit();paint();}).setNegativeButton("取消",null).show();
   }else if(i==3)exportResult();else if(i==4)appearance();else notice("0.8.0   ·   LSPosed API 102\n\n作用域可在 LSPosed 中管理。设备模拟作用于作用域内的应用进程（隔离进程除外），并在应用启动时读取当前配置。\n\n整机模式：在 LSPosed 中勾选全部应用，并安装配套的 QianmoGlobal Magisk 模块。该模块从本应用设置同步产品型号字段和时区到系统属性；默认机型预设为 Pixel 4，作用域内还会同步伪装 Build 指纹、主板、硬件、构建号、显示版本和补丁级别；Google Play 服务在作用域内时，Chrome 的定位也可通过本模块返回预设坐标。\n\n浏览器原生 UA-CH 机型和 Intl 时区由系统属性决定，不在网页脚本内修改。网页 JS 只在内置测试页模拟机型、时区、语言和坐标。热点和定位需要目标应用已有定位权限。请避免在同一进程同时启用其他修改设备信息的模块。\n\n修改配置后需结束并重新打开目标应用。关闭总开关后，QianmoGlobal 会在下一次同步恢复系统属性和时区。完全停用请停用本模块与 QianmoGlobal 并重启。");
  }).show();
 }
 protected void onActivityResult(int code,int res,Intent data){
  super.onActivityResult(code,res,data);
  if(code==12){
   try{
    if(res!=RESULT_OK||data==null||data.getData()==null)return;
    try(InputStream input=openFileInput("export.tmp");OutputStream output=getContentResolver().openOutputStream(data.getData(),"wt")){
     byte[] part=new byte[4096];int n;while((n=input.read(part))!=-1)output.write(part,0,n);
    }
    Toast.makeText(this,"已导出检测结果",Toast.LENGTH_SHORT).show();
   }catch(Exception e){notice("检测结果导出失败。");}finally{deleteFile("export.tmp");}
   return;
  }
  if(res!=RESULT_OK||data==null||data.getData()==null)return;
  try{
   if(code==10){try(OutputStream s=getContentResolver().openOutputStream(data.getData(),"wt")){s.write(Spec.exportConfig(this).getBytes("UTF-8"));}}
   else if(code==11){try(InputStream s=getContentResolver().openInputStream(data.getData())){
    ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] part=new byte[1024];int n;
    while((n=s.read(part))>0){if(bytes.size()+n>8192)throw new Exception();bytes.write(part,0,n);}Spec.importConfig(this,bytes.toString("UTF-8"));
   }}else return;
   paint();Toast.makeText(this,code==10?"已导出":"已导入，请重新检测",Toast.LENGTH_SHORT).show();
  }catch(Exception e){notice("无法处理配置，请检查文件内容和存储权限。");}
 }
int surface,soft,good,warn,mainText,muted,accent,story;
 boolean dark;
 void theme(){
  int mode=p.getInt("appearance",0);
  dark=mode==2||(mode==0&&(getResources().getConfiguration().uiMode&48)==32);
  surface=dark?0xff192b32:white;soft=dark?0xff101e24:bg;
  mainText=dark?0xffeef7f5:ink;muted=dark?0xffb2c7cd:dim;accent=dark?mint:teal;
  good=dark?0xff16483d:0xffdef5eb;warn=dark?0xff543918:0xfffff1df;story=dark?0xff17414c:ink;
  if(Build.VERSION.SDK_INT>=29)getWindow().getDecorView().setForceDarkAllowed(false);
  getWindow().getDecorView().setSystemUiVisibility(dark?0:0x2010);
 }
 void appearance(){
  dialog().setTitle("界面外观").setSingleChoiceItems(new String[]{"跟随系统","浅色","深色"},p.getInt("appearance",0),(d,w)->{
   p.edit().putInt("appearance",w).commit();d.dismiss();recreate();
  }).show();
 }
 void audit(){
  if(!current){card(surface).addView(tx("请用当前配置完成一次原生检测。",15,mainText,true));return;}
  java.util.List<String[]> rules=Audit.rules(b,last);int ok=0,review=0;
  for(String[] row:rules){if(row[1].equals("一致"))ok++;if(row[1].equals("需核对"))review++;}
  LinearLayout header=card(story);
  header.addView(tx("设备信息一致性",14,mint,true));gap(header,6);
  header.addView(tx(review+" 项需核对 · "+ok+" 项一致",21,white,true));gap(header,5);
  header.addView(tx("仅核对本次接口读数。语言和地区差异也可能来自个人偏好。",12,0xffcee5e6,false));
  for(String[] row:rules){
   LinearLayout c=card(surface),line=stack(false);line.addView(tx(row[0],15,mainText,true),flex());
   boolean pass=row[1].equals("一致"),ref=row[1].equals("仅参考");
   line.addView(chip(row[1],pass?accent:ref?muted:dark?0xffffcb8a:amber,pass?good:ref?soft:warn));c.addView(line,-1,-2);
   gap(c,5);c.addView(tx(row[2],13,muted,false));
  }
  page.addView(button("导出本次检测结果",white,teal,v->exportResult()),-1,-2);
 }
 void exportResult(){
  if(!current){notice("当前设置还没有新结果，请先打开原生检测。");return;}
  try{
   int[] scores=new int[Spec.KEYS.length];for(int i=0;i<scores.length;i++)scores[i]=match(i);
   String report=Audit.export(b,last,scores);
   try(FileOutputStream f=openFileOutput("export.tmp",MODE_PRIVATE)){f.write(report.getBytes("UTF-8"));}
   startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"Qianmo-report-"+last.optLong("time")+".json"),12);
  }catch(Exception ex){deleteFile("export.tmp");notice("无法生成文件，请检查系统文件选择器。");}
 }
 void access(JSONObject o){
  JSONArray log=o.optJSONArray("accesses");
  if(log==null){notice("旧版记录没有接口明细。");return;}
  StringBuilder lines=new StringBuilder("原生设备检测 · 仅本次采样\n");
  SimpleDateFormat ts=new SimpleDateFormat("HH:mm:ss.SSS",Locale.CHINA);
  for(int i=0;i<log.length();i++){
   JSONArray row=log.optJSONArray(i);if(row==null)continue;
   lines.append("\n").append(ts.format(new Date(row.optLong(0)))).append("   ").append(row.optString(2)).append("\n").append(row.optString(1)).append("\n");
  }
  dialog().setTitle("接口访问明细").setMessage(lines).setPositiveButton("关闭",null).show();
 }
 void profiles(){
  JSONArray a=Profile.saved(p);
  ArrayList<String> labels=new ArrayList<>();
  labels.add("编辑机型、地区与坐标");labels.add("把当前设置另存为预设");
  for(int i=0;i<a.length();i++)labels.add("启用 · "+a.optJSONObject(i).optString("name"));
  labels.add("纽约  /  en-US");labels.add("东京  /  ja-JP");labels.add("伦敦  /  en-GB");
  if(a.length()>0)labels.add("删除本地预设…");
  dialog().setTitle("预设管理").setItems(labels.toArray(new String[0]),(d,w)->{
   if(w==0){editor();return;}if(w==1){saveProfile();return;}
   if(w==a.length()+5){removeProfile(a);return;}
   try{
    JSONObject j=w<2+a.length()?a.getJSONObject(w-2).getJSONObject("value"):Profile.builtin(b,w-2-a.length());
    Profile.apply(p,j);updated();
   }catch(Exception ex){notice("预设无法加载，已保留原设置。");}
  }).show();
 }
 void updated(){tab=0;paint();scroll.scrollTo(0,0);Toast.makeText(this,"已应用，请重新检测",Toast.LENGTH_SHORT).show();}
 void removeProfile(JSONArray a){
  String[] list=new String[a.length()];for(int i=0;i<list.length;i++)list[i]=a.optJSONObject(i).optString("name");
  dialog().setTitle("选择要删除的预设").setItems(list,(d,w)->{
   dialog().setTitle("删除「"+list[w]+"」？").setMessage("当前生效的设置保持不变。").setPositiveButton("删除",(x,n)->{
    a.remove(w);p.edit().putString("profiles",a.toString()).commit();profiles();
   }).setNegativeButton("取消",null).show();
  }).show();
 }
 EditText field(String value){
  EditText e=new EditText(this);e.setForceDarkAllowed(false);e.setSingleLine(true);e.setText(value);e.setTextSize(15);e.setTextColor(mainText);e.setHintTextColor(muted);return e;
 }
 void saveProfile(){
  LinearLayout body=stack(true);body.setBackgroundColor(surface);pad(body,18,14);
  EditText name=field("");name.setHint("如  纽约 · 英语");body.addView(name,-1,-2);
  body.addView(tx("保存当前开关及设备、地区和坐标设置。标识符和热点沿用本机数据。",13,muted,false));
  AlertDialog a=dialog().setTitle("另存为预设").setView(body).setNegativeButton("取消",null).setPositiveButton("保存",null).show();
  a.getButton(-1).setOnClickListener(v->{
   try{Profile.save(p,name.getText().toString().trim(),b);a.dismiss();profiles();}catch(Exception e){name.setError(e.getMessage());}
  });
 }
 void editor(){
  ScrollView list=new ScrollView(this);LinearLayout body=stack(true);body.setBackgroundColor(surface);pad(body,20,12);list.addView(body);
  EditText[] inputs=new EditText[Profile.FIELDS.length];
  for(int i=0;i<inputs.length;i++){
   if(i==0||i==5||i==11){gap(body,8);body.addView(tx(i==0?"设备信息":i==5?"地区与定位":"模拟运营商",17,accent,true));gap(body,8);}
   body.addView(tx(Profile.TITLES[i],13,muted,true));inputs[i]=field(b.getString(Profile.FIELDS[i]));body.addView(inputs[i],-1,-2);gap(body,5);
  }
  body.addView(tx("请填写测试坐标。启用定位时，坐标会随本地测试页传递。配置文件也含坐标。",12,muted,false));
  AlertDialog a=dialog().setTitle("自定义测试配置").setView(list).setPositiveButton("应用",null).setNegativeButton("取消",null).show();
  a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  a.getButton(-1).setOnClickListener(v->{
   try{
    JSONObject j=Profile.export(b);
    for(int i=0;i<inputs.length;i++)j.put(Profile.FIELDS[i],inputs[i].getText().toString().trim());
    Profile.apply(p,j);a.dismiss();updated();
   }catch(Exception e){notice(e.getMessage()==null?"请检查输入值":e.getMessage());}
  });
 }

}



