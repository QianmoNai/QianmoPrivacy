package local.qianmo.nativecheck;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.net.wifi.*;
import android.os.*;
import android.location.*;
import android.telephony.*;
import android.provider.Settings;
import android.util.*;
import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
final class Probe {
 final Context c;
 final JSONObject values=new JSONObject(), groups=new JSONObject(),methods=new JSONObject();
 final ArrayList<String> keys=new ArrayList<>();
 final String salt;
 // Only the signed, local test module supplies a reference point.
 private boolean centered;
 private double lat,lng;
 void reference(double latitude,double longitude){lat=latitude;lng=longitude;centered=true;}
 final JSONArray accesses=new JSONArray();
 private final ArrayList<String> scanIds=new ArrayList<>();
 private Location firstGps;
 private float radius(Location l){
  float[] dist=new float[1];Location.distanceBetween(l.getLatitude(),l.getLongitude(),lat,lng,dist);return dist[0];
 }
 private String drift(LocationManager lm)throws Exception{
  if(!centered||firstGps==null||!permitted("android.permission.ACCESS_FINE_LOCATION"))return "— 未进行定位复测";
  Thread.sleep(3150);
  Location next=lm.getLastKnownLocation("gps");
  if(next==null)return "— 无定位结果";
  if(radius(firstGps)>5||radius(next)>5)return "超出 5 米";
  return firstGps.distanceTo(next)>0.05f?"5 米内有漂移":"未观察到漂移";
 }
 String section;
 interface Read {Object get() throws Exception;}
 Probe(Context c,String salt){this.c=c;this.salt=salt;}
 void row(String label,String method,Read r){
  long when=System.currentTimeMillis();String v;
  try{Object o=r.get();v=o==null?"":o.toString().trim();if(v.isEmpty()||v.equalsIgnoreCase("unknown"))v="— 未返回";}
  catch(SecurityException e){v="— 权限受限";}
  catch(Throwable e){v="— "+e.getClass().getSimpleName();}
  if(section.startsWith("定位")||section.startsWith("网络")||section.startsWith("电话")||section.startsWith("标识符")){
   String state=v.contains("未授权")||v.contains("未进行")||v.contains("已关闭")?"跳过":v.contains("权限受限")?"权限受限":v.startsWith("—")?"无结果":"已返回";
   accesses.put(new JSONArray().put(when).put(method).put(state));
  }
  try{keys.add(label);values.put(label,v);methods.put(label,method);groups.put(label,section);}catch(Exception ignored){}
 }
 static String yn(boolean b){return b?"是":"否";}
 String hidden(String value)throws Exception{
  if(value==null||value.isEmpty()||value.equals("<unknown ssid>")||value.equals("02:00:00:00:00:00")||value.equalsIgnoreCase("unknown"))return null;
  byte[] d=MessageDigest.getInstance("SHA-256").digest((salt+value).getBytes(StandardCharsets.UTF_8));
  return "#"+android.util.Base64.encodeToString(d,android.util.Base64.NO_WRAP);
 }
 String area(Location l){
  if(l==null)return "— 无定位结果";
  if(centered)return radius(l)<=5?"距预设中心 5 米内":"超出 5 米";
  float[] a=new float[1];
  Location.distanceBetween(l.getLatitude(),l.getLongitude(),40.7128,-74.0060,a);
  return a[0]<50000?"纽约市中心 50 km 内":"纽约市中心 50 km 外";
 }
 // A fixture for this application's own network-dependent UI. It never mutates Android network objects.
 private boolean plainNetwork;
 void plainNetworkScenario(boolean enabled){plainNetwork=enabled;}
 static final class NetworkSample {
  final boolean wifi,mobile,ethernet,vpn;
  NetworkSample(boolean w,boolean m,boolean e,boolean v){wifi=w;mobile=m;ethernet=e;vpn=v;}
  static NetworkSample system(NetworkCapabilities caps){
   if(caps==null)return null;
   return new NetworkSample(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),
    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
  }
  NetworkSample test(boolean plain){return plain?new NetworkSample(wifi,mobile,ethernet,false):this;}
  String state(){return vpn?"已开启":"未开启";}
  String display(){
   StringJoiner s=new StringJoiner(" / ");
   if(wifi)s.add("Wi-Fi");if(mobile)s.add("移动网络");if(ethernet)s.add("以太网");if(vpn)s.add("VPN");
   return s.length()==0?"其他网络":s.toString();
  }
 }
 String sim(int i){
  switch(i){case 1:return "无卡";case 5:return "就绪";case 0:return null;default:return "状态码 "+i;}
 }
 Probe collect(){
  section="机型与系统";
  row("型号","Build.MODEL",()->Build.MODEL);
  row("制造商","Build.MANUFACTURER",()->Build.MANUFACTURER);
  row("品牌","Build.BRAND",()->Build.BRAND);
  row("设备代号","Build.DEVICE",()->Build.DEVICE);
  row("产品代号","Build.PRODUCT",()->Build.PRODUCT);
  row("主板","Build.BOARD",()->Build.BOARD);
  row("硬件平台","Build.HARDWARE",()->Build.HARDWARE);
  row("Android 版本","Build.VERSION.RELEASE / SDK_INT",()->Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT);
  row("安全补丁","Build.VERSION.SECURITY_PATCH",()->Build.VERSION.SECURITY_PATCH);
  row("系统构建 ID","Build.ID",()->Build.ID);
  row("显示版本","Build.DISPLAY",()->Build.DISPLAY);
  row("增量版本","Build.VERSION.INCREMENTAL",()->Build.VERSION.INCREMENTAL);
  row("构建指纹","Build.FINGERPRINT",()->Build.FINGERPRINT);
  row("基带","Build.getRadioVersion()",Build::getRadioVersion);
  row("引导程序","Build.BOOTLOADER",()->Build.BOOTLOADER);
  row("ABI","Build.SUPPORTED_ABIS",()->String.join(", ",Build.SUPPORTED_ABIS));
  row("构建类型","Build.TYPE / TAGS",()->Build.TYPE+" / "+Build.TAGS);
  row("构建时间 UTC","Build.TIME",()->java.time.Instant.ofEpochMilli(Build.TIME).toString());
  section="地区与时钟";
  row("默认语言","Locale.getDefault()",()->Locale.getDefault().toLanguageTag());
  row("系统语言列表","LocaleList.getDefault()",()->LocaleList.getDefault().toLanguageTags());
  row("应用资源语言","Configuration.getLocales()",()->c.getResources().getConfiguration().getLocales().toLanguageTags());
  row("默认时区","TimeZone.getDefault()",()->TimeZone.getDefault().getID());
  row("Java 时间库","ZoneId.systemDefault()",()->java.time.ZoneId.systemDefault().getId());
  row("ICU 时区","android.icu.util.TimeZone.getDefault()",()->android.icu.util.TimeZone.getDefault().getID());
  row("UTC 偏移","TimeZone.getOffset()",()->TimeZone.getDefault().getOffset(System.currentTimeMillis())/60000+" 分钟");
  row("24 小时制","DateFormat.is24HourFormat()",()->yn(android.text.format.DateFormat.is24HourFormat(c)));
  section="电话与运营商";
  TelephonyManager t=c.getSystemService(TelephonyManager.class);
  row("SIM 国家","getSimCountryIso()",t::getSimCountryIso);
  row("SIM 运营商","getSimOperatorName()",t::getSimOperatorName);
  row("SIM 网络代码","getSimOperator()",t::getSimOperator);
  row("网络国家","getNetworkCountryIso()",t::getNetworkCountryIso);
  row("网络运营商","getNetworkOperatorName()",t::getNetworkOperatorName);
  row("网络代码","getNetworkOperator()",t::getNetworkOperator);
  row("SIM 状态","getSimState()",()->sim(t.getSimState()));
  row("漫游","isNetworkRoaming()",()->yn(t.isNetworkRoaming()));
  row("移动数据开关","isDataEnabled()",()->yn(t.isDataEnabled()));
  row("数据网络类型","getDataNetworkType()",()->{int n=t.getDataNetworkType();return n==0?null:n==13?"LTE":n==20?"NR":"类型 "+n;});
  row("信号级别","getSignalStrength().getLevel()",()->{SignalStrength a=t.getSignalStrength();return a==null?null:a.getLevel()+" / 4";});
  section="标识符 · 仅比较";
  row("Android ID","Settings.Secure.ANDROID_ID",()->hidden(Settings.Secure.getString(c.getContentResolver(),Settings.Secure.ANDROID_ID)));
  row("IMEI","TelephonyManager.getImei()",()->hidden(t.getImei()));
  row("设备序列号","Build.getSerial()",()->hidden(Build.getSerial()));
  row("SIM 序列号","getSimSerialNumber()",()->hidden(t.getSimSerialNumber()));
  section="网络与 Wi-Fi";
  ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
  WifiManager w=c.getApplicationContext().getSystemService(WifiManager.class);
  NetworkSample captured=null;
  try{captured=NetworkSample.system(cm.getNetworkCapabilities(cm.getActiveNetwork()));}catch(RuntimeException ignored){}
  final NetworkSample raw=captured,local=raw==null?null:raw.test(plainNetwork);
  row("活动网络","NetworkCapabilities.hasTransport()",()->raw==null?null:raw.display());
  section="本地网络场景";
  row("系统 VPN","Android · 活动网络",()->raw==null?null:raw.state());
  row("网络场景","NativeCheck · 模式",()->plainNetwork?"模拟未开启 VPN":"跟随系统");
  row("场景网络","NativeCheck · 连接类型",()->local==null?null:local.display());
  row("场景 VPN","NativeCheck · VPN 状态",()->local==null?null:local.state());
  section="网络与 Wi-Fi";
  row("按流量计费","isActiveNetworkMetered()",()->yn(cm.isActiveNetworkMetered()));
  row("非计费标志","NET_CAPABILITY_NOT_METERED",()->{NetworkCapabilities a=cm.getNetworkCapabilities(cm.getActiveNetwork());return a==null?null:yn(a.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED));});
  row("Wi-Fi 开关","isWifiEnabled()",()->yn(w.isWifiEnabled()));
  row("SSID","WifiInfo.getSSID()",()->hidden(w.getConnectionInfo().getSSID()));
  row("BSSID","WifiInfo.getBSSID()",()->hidden(w.getConnectionInfo().getBSSID()));
  row("附近热点数","WifiManager.getScanResults()",()->{if(!permitted("android.permission.ACCESS_FINE_LOCATION"))return "— 未授权定位";List<ScanResult> s=w.getScanResults();if(s!=null)for(ScanResult ap:s)scanIds.add(hidden(ap.SSID+"|"+ap.BSSID+"|"+ap.frequency));return s==null?null:s.size()+" 个";});
  row("连接频率","WifiInfo.getFrequency()",()->w.getConnectionInfo().getFrequency()+" MHz");
  section="定位 · 仅判定范围";
  LocationManager lm=c.getSystemService(LocationManager.class);
  row("定位开关","LocationManager.isLocationEnabled()",()->yn(lm.isLocationEnabled()));
  for(String name:new String[]{"gps","network","passive","fused"}){
   row(name+" 缓存位置","getLastKnownLocation("+name+")",()->{Location fix=lm.getLastKnownLocation(name);if(name.equals("gps"))firstGps=fix;return area(fix);});
  }
  row("前台定位","LocationManager.requestLocationUpdates()",()->live(lm));
  row("定位漂移","getLastKnownLocation(gps) · 3 秒复测",()->drift(lm));
  section="屏幕与处理器";
  row("显示区域","DisplayMetrics",()->{DisplayMetrics d=c.getResources().getDisplayMetrics();return d.widthPixels+" × "+d.heightPixels+" px";});
  row("屏幕密度","DisplayMetrics.densityDpi",()->c.getResources().getDisplayMetrics().densityDpi+" dpi");
  row("可用处理器","Runtime.availableProcessors()",()->Runtime.getRuntime().availableProcessors());
  return this;
 }
 boolean permitted(String p){return c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
 String live(LocationManager lm)throws Exception{
  if(!permitted("android.permission.ACCESS_FINE_LOCATION"))return "— 未授权定位";
  if(!lm.isLocationEnabled())return "— 定位已关闭";
  java.util.concurrent.CountDownLatch got=new java.util.concurrent.CountDownLatch(1);
  String[] result={"— 6 秒内无结果"};
  LocationListener li=new LocationListener(){
   public void onLocationChanged(Location l){if(l!=null){result[0]=area(l);got.countDown();}}
   public void onProviderDisabled(String p){}
   public void onProviderEnabled(String p){}
   public void onStatusChanged(String p,int s,Bundle b){}
  };
  int n=0;
  try{
   for(String provider:new String[]{"network","gps"})try{
    if(lm.isProviderEnabled(provider)){lm.requestLocationUpdates(provider,1000,0,li,Looper.getMainLooper());n++;}
   }catch(Exception ignored){}
   if(n==0)return "— 无可用定位源";
   got.await(6,java.util.concurrent.TimeUnit.SECONDS);
   return result[0];
  }finally{try{lm.removeUpdates(li);}catch(Exception ignored){}}
 }
}
