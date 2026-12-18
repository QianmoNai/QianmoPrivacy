package local.qianmo.privacy;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Bundle;
import java.security.SecureRandom;
import org.json.*;
import java.util.*;
final class Spec {
 static final String TARGET="local.qianmo.nativecheck";
 static final String CERT="b5c24780425aec3a70d7a38bd29eb0cda1a101386a06c50d483b6a17cff06bd0";
 static final Uri URI=Uri.parse("content://local.qianmo.privacy.profiles");
 static final String[] NAMES={"设备型号","时区","语言","Android ID","运营商","非计费网络","Wi-Fi 信息","附近热点","模拟定位"};
 static final String[] KEYS={"model","zone","lang","id","cell","free","wifi","nearby","geo"};
 static final String[] NET_KEYS={"ipv6","wapi","proxy","plainNetwork"};
 static final String[] NET_NAMES={"IPv6 链路净化","WAPI 隔离","系统代理隐藏","隐藏 VPN"};
 static final String[] NET_DESCS={"过滤 IPv6 地址、AAAA 记录与 IPv6 路由/链路信息","隐藏 WAPI 支持开关与 Wi-Fi 扫描结果中的 WAPI 协议","隐藏系统 HTTP 代理、代理选择器与代理属性","隐藏 VPN 传输标记、虚拟网卡与 TUN 链路信息"};
 static final String[] ID_KEYS={"fingerprint","board","hardware","buildId","displayId","incremental","securityPatch"};
 static final String[] ID_BUILD_FIELDS={"FINGERPRINT","BOARD","HARDWARE","ID","DISPLAY"};
 static final String[] ID_VERSION_FIELDS={"INCREMENTAL","SECURITY_PATCH"};
 static final String[][] MODELS={
  {"Pixel 4","Google","google","flame","flame","google/flame/flame:11/RQ3A.211001.001/7641976:user/release-keys","flame","flame","RQ3A.211001.001","RQ3A.211001.001","7641976","2021-10-05"},
  {"Qianmo Lab One","Qianmo","qianmo","lab_one","lab_one","qianmo/lab_one/lab_one:11/LAB1.211001.001/1:user/release-keys","lab_one","qcom","LAB1.211001.001","LAB1.211001.001","1","2021-10-05"},
  {"Qianmo Lab Mini","Qianmo","qianmo","lab_mini","lab_mini","qianmo/lab_mini/lab_mini:11/LAB2.211001.001/2:user/release-keys","lab_mini","qcom","LAB2.211001.001","LAB2.211001.001","2","2021-10-05"},
  {"Qianmo Lab Pad","Qianmo","qianmo","lab_pad","lab_pad","qianmo/lab_pad/lab_pad:11/LAB3.211001.001/3:user/release-keys","lab_pad","qcom","LAB3.211001.001","LAB3.211001.001","3","2021-10-05"}
 };
 static final String[] ZONES={"America/New_York","Asia/Tokyo","Asia/Shanghai","Europe/London","UTC"};
 static final String[] LANGS={"en-US","zh-CN","en-GB","ja-JP","de-DE"};
 static final String[] READ={"型号","制造商","品牌","设备代号","产品代号","默认时区","Java 时间库","ICU 时区","默认语言","系统语言列表","应用资源语言","SIM 国家","SIM 运营商","SIM 网络代码","网络国家","网络运营商","网络代码","按流量计费","非计费标志","连接频率","附近热点数","gps 缓存位置","network 缓存位置","passive 缓存位置","fused 缓存位置","前台定位","定位漂移"};
 static final String[] API={"Build.MODEL","Build.MANUFACTURER","Build.BRAND","Build.DEVICE","Build.PRODUCT","TimeZone","ZoneId","ICU","Locale","LocaleList","Configuration","SIM 国家","SIM 运营商","SIM 网络代码","网络国家","网络运营商","网络代码","按流量计费","非计费标志","Wi-Fi 频率","附近热点数","GPS 缓存","网络缓存","被动定位缓存","融合定位缓存","前台定位","定位漂移"};
 static final String[] NETWORK={"活动网络","系统 VPN","网络场景","场景网络","场景 VPN"};
 static final String[] FIELDS={"MODEL","MANUFACTURER","BRAND","DEVICE","PRODUCT"};
 static final int[] GROUP={0,0,0,0,0,1,1,1,2,2,2,4,4,4,4,4,4,5,5,6,7,8,8,8,8,8,8};
 static final String[][] CHOICES={{MODELS[0][0],MODELS[1][0],MODELS[2][0],MODELS[3][0]},ZONES,LANGS};
 static boolean trusted(Context c){
  try{
   byte[] sig=new byte[32];for(int i=0;i<32;i++)sig[i]=(byte)Integer.parseInt(CERT.substring(2*i,2*i+2),16);
   return c.getPackageManager().hasSigningCertificate(TARGET,sig,PackageManager.CERT_INPUT_SHA256);
  }catch(Throwable e){return false;}
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("lab",0);}
 static String randomId(){return String.format(Locale.US,"%016x",new SecureRandom().nextLong());}
 private static volatile JSONObject snapshot;
 private static synchronized JSONObject snapshot(Context c){
  if(snapshot==null){
   try(java.io.InputStream in=new java.io.FileInputStream(new java.io.File(c.getDataDir(),"preview.json"))){
    java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
    byte[] bytes=new byte[512];int n;
    while((n=in.read(bytes))>0){if(data.size()+n>8192)throw new java.io.IOException();data.write(bytes,0,n);}
    JSONObject j=new JSONObject(data.toString("UTF-8"));
    if(j.getString("testId").matches("[0-9a-f]{16}")&&j.getJSONArray("aps").length()==6&&j.getInt("mhz")>0)snapshot=j;
   }catch(Exception ignored){}
   if(snapshot==null)snapshot=new JSONObject();
  }
  return snapshot;
 }
 private static void migrate(SharedPreferences p){
  if("Pixel 9 Pro".equals(p.getString("choice0",null))){
   SharedPreferences.Editor e=p.edit();
   e.putString("choice0",MODELS[0][0]);
   for(int i=1;i<5;i++)e.putString(Profile.FIELDS[i],MODELS[0][i]);
   e.putInt("v0",0);
   e.commit();
  }
 }
 static synchronized Bundle config(Context c){
  SharedPreferences p=prefs(c);migrate(p);Bundle b=new Bundle();
  b.putBoolean("master",p.getBoolean("master",true));
  for(String k:NET_KEYS)b.putBoolean(k,p.getBoolean(k,true));
  for(int i=0;i<KEYS.length;i++){
   b.putBoolean(KEYS[i],p.getBoolean(KEYS[i],true));
   if(i<3)b.putInt("v"+i,p.getInt("v"+i,0));
  }
  Profile.fill(p,b);
  JSONObject profile=snapshot(c);boolean has=profile.has("testId");
  b.putBoolean("snapshot",has);
  String id=profile.optString("testId",null);
  if(id==null){id=p.getString("testId",null);if(id==null){id=randomId();p.edit().putString("testId",id).commit();}}
  b.putString("testId",id);
  b.putInt("mhz",profile.optInt("mhz",5180));
  b.putString("aps",profile.optString("aps","[]"));
  b.putLong("rev",p.getLong("rev",1)+4);return b;
 }
 static boolean on(Bundle b,int i){return b.getBoolean("master")&&b.getBoolean(KEYS[i]);}
 static String desc(Bundle b,int i){
  if(i<3)return b.getString("choice"+i,CHOICES[i][b.getInt("v"+i)]);
  switch(i){
   case 3:return b.getBoolean("snapshot")?"Opusetta 预览值 · 已遮蔽":"本机随机测试值";
   case 4:return b.getString("carrier")+" · "+b.getString("code");
   case 5:return "非计费 · 保留连接类型";
   case 6:return b.getInt("mhz")+" MHz · "+(b.getBoolean("snapshot")?"本机预设":"测试网络");
   case 7:return "6 个 · 需定位权限";
   default:return "每 3 秒漂移 · 5 米内";
  }
 }
 static String expect(Bundle b,int k){
  if(k<5)return Profile.model(b)[k];
  if(k<11)return desc(b,GROUP[k]);
  if(k<17)return new String[]{b.getString("country").toLowerCase(Locale.ROOT),b.getString("carrier"),b.getString("code")}[(k-11)%3];
  if(k<19)return k==17?"否":"是";
  if(k==19)return b.getInt("mhz")+" MHz";
  return k==20?"6 个":k==26?"5 米内有漂移":"距预设中心 5 米内";
 }
 static void changed(SharedPreferences p,SharedPreferences.Editor e){e.putLong("rev",p.getLong("rev",1)+1).commit();}
 static String exportConfig(Context c)throws Exception{return Profile.export(config(c)).toString(2);}
 static void importConfig(Context c,String text)throws Exception{Profile.apply(prefs(c),new JSONObject(text));}
}
