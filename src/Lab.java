package local.qianmo.privacy;
import android.app.*;
import android.location.*;
import android.content.*;
import android.content.res.*;
import android.net.ConnectivityManager;
import android.net.IpPrefix;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import io.github.libxposed.api.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

/** Applies the local profile to every scoped app and to the signed NativeCheck probe. */
public class Lab extends XposedModule {
 private volatile Context context;
 private volatile Bundle active;
 private String[] originals;
 private String[] identityOriginals;
 private LocaleList originalLanguages;
 private Locale originalLocale;
 private TimeZone originalTime;
 private volatile boolean generic;
 private boolean genericHooked;

 private volatile String replacement;
 private boolean installed;
 private final AtomicInteger hits=new AtomicInteger();
 private String error="";
 private void note(String item,Throwable e){
  String s=item+" "+e;
  error=error.isEmpty()?s:error+" · "+s;
  Log.w("QianmoLab",s,e);
 }
 @Override public void onPackageLoaded(PackageLoadedParam p){
  if(Spec.TARGET.equals(p.getPackageName())||Spec.TARGET.equals(Application.getProcessName()))return;
  if("local.qianmo.privacy".equals(p.getPackageName()))return;
  if(genericHooked||android.os.Process.isIsolated())return;
  genericHooked=true;
  // LSPosed only loads this module in scoped apps. Set the values before the app
  // constructs its application, then hook application startup for the contextual parts.
  preset();
  try{
   hook(ContextWrapper.class.getDeclaredMethod("attachBaseContext",Context.class)).intercept(chain->{
    preset();
    Object result=chain.proceed();
    Object self=chain.getThisObject();
    if(self instanceof Application)try{apply((Application)self,false);}catch(Throwable e){note("配置",e);}
    return result;
   });
  }catch(Throwable e){note("加载",e);}
 }
 @Override public void onPackageReady(PackageReadyParam p){
  if(!Spec.TARGET.equals(p.getPackageName()))return;
  if(!p.isFirstPackage()||!Spec.TARGET.equals(Application.getProcessName()))return;
  try{
   Class<?> main=p.getClassLoader().loadClass(Spec.TARGET+".Main");
   Class<?> probe=p.getClassLoader().loadClass(Spec.TARGET+".Probe");
   // Read the completed probe without replacing the collector or changing its result.
   hook(probe.getDeclaredMethod("collect")).intercept(chain->{
    int before=hits.get();Object measured;
    Bundle applied=active;
    Object instance=chain.getThisObject();
    if(applied!=null&&Spec.on(applied,8)&&fine())try{
     Method ref=probe.getDeclaredMethod("reference",double.class,double.class);ref.setAccessible(true);
     ref.invoke(instance,Profile.lat(applied),Profile.lon(applied));
    }catch(Throwable e){note("定位参照",e);}
    if(applied!=null)try{
     Method scenario=probe.getDeclaredMethod("plainNetworkScenario",boolean.class);
     scenario.setAccessible(true);
     scenario.invoke(instance,applied.getBoolean("master")&&applied.getBoolean("plainNetwork"));
    }catch(Throwable e){note("请升级 NativeCheck 1.2",e);}
    reading.set(applied);
    try{measured=chain.proceed();if(Log.isLoggable("QianmoNetTest",Log.DEBUG))netSelfTest();}finally{reading.remove();}
    if(applied!=null&&applied==active&&measured!=null)try{
     Field f=probe.getDeclaredField("values");f.setAccessible(true);
     JSONObject values=(JSONObject)f.get(measured);
     Bundle b=new Bundle();b.putLong("rev",active.getLong("rev"));b.putInt("api",getApiVersion());
     boolean requested=hits.get()!=before;
     b.putBoolean("hit",requested);
     if(requested&&replacement!=null)try{
      Method hidden=probe.getDeclaredMethod("hidden",String.class);
      hidden.setAccessible(true);
      // Use NativeCheck's own in-memory digest. Neither input nor digest is logged.
      Object expected=hidden.invoke(measured,replacement);
      b.putBoolean("idMatch",expected!=null&&expected.equals(values.optString("Android ID")));
     }catch(Throwable e){note("标识符比对",e);}
     for(String label:new String[]{"主板","硬件平台","Android 版本","安全补丁"})b.putString(label,values.optString(label));
     b.putString("构建品牌",values.optString("构建指纹").split("/",2)[0]);
     b.putBoolean("fine",fine());
     try{
      Field log=probe.getDeclaredField("accesses");log.setAccessible(true);
      b.putString("accesses",log.get(measured).toString());
      if(fine()&&(Spec.on(applied,6)||Spec.on(applied,7))){
       Method hash=probe.getDeclaredMethod("hidden",String.class);hash.setAccessible(true);
       ArrayList<android.net.wifi.ScanResult> expected=points(applied);
       android.net.wifi.ScanResult ap=expected.get(0);
       if(Spec.on(applied,6)){
        b.putBoolean("ssid",values.optString("SSID").equals(hash.invoke(measured,"\""+ap.SSID+"\"")));
        b.putBoolean("bssid",values.optString("BSSID").equals(hash.invoke(measured,ap.BSSID)));
       }
       if(Spec.on(applied,7)){
        Field actual=probe.getDeclaredField("scanIds");actual.setAccessible(true);
        List<Object> digests=new ArrayList<>();
        for(android.net.wifi.ScanResult x:expected)digests.add(hash.invoke(measured,x.SSID+"|"+x.BSSID+"|"+x.frequency));
        b.putBoolean("listMatch",digests.equals(actual.get(measured)));
       }
      }
     }catch(Throwable e){note("检测应用版本",e);}
     for(String k:Spec.NETWORK)b.putString(k,values.optString(k,""));
     b.putString("error",error);
     for(int k=0;k<Spec.READ.length;k++)b.putString("r"+k,values.optString(Spec.READ[k],""));
     context.getContentResolver().call(Spec.URI,"result",null,b);
    }catch(Throwable ex){Log.i("QianmoLab","设置页未运行，实测报告保留在检测应用");}
    return measured;
   });
   hook(main.getDeclaredMethod("onCreate",Bundle.class)).intercept(chain->{
    Activity a=(Activity)chain.getThisObject();
    if(Spec.TARGET.equals(a.getPackageName())&&Spec.trusted(a)){
     try{apply(a,true);}catch(Throwable ex){note("配置",ex);}
    }
    return chain.proceed();
   });
  }catch(Throwable e){note("加载",e);}
 }
 private Bundle mirrored(){
  try{
   String data=getRemotePreferences("nativecheck").getString("preset",null);
   if(data==null)return null;
   JSONObject j=new JSONObject(data);
   Bundle b=new Bundle();b.putLong("rev",j.getLong("rev"));
   b.putBoolean("master",j.getBoolean("master"));
   for(String k:Spec.NET_KEYS)b.putBoolean(k,j.optBoolean(k,true));
   for(String k:Spec.KEYS)b.putBoolean(k,j.getBoolean(k));
   for(int i=0;i<3;i++)b.putInt("v"+i,j.getInt("v"+i));
   for(String k:Profile.FIELDS)b.putString(k,j.getString(k));
   for(String k:Spec.ID_KEYS)if(j.has(k))b.putString(k,j.getString(k));
   b.putString("testId",j.getString("testId"));b.putString("aps",j.getString("aps"));b.putInt("mhz",j.getInt("mhz"));
   return b;
  }catch(Throwable t){return null;}
 }
 private Bundle loadConfig(Context a,boolean companion){
  Bundle b=null;
  if(companion)try{b=a.getContentResolver().call(Spec.URI,"config",null,null);}catch(Throwable ignored){}
  if(b==null)b=mirrored();
  return b;
 }
 private void preset(){
  Bundle b=mirrored();
  if(b==null)return;
  generic=true;active=b;
  values(b);
 }
 private void values(Bundle b){
  if(originals==null){
   originals=new String[]{Build.MODEL,Build.MANUFACTURER,Build.BRAND,Build.DEVICE,Build.PRODUCT};
   identityOriginals=new String[Spec.ID_KEYS.length];
   for(int i=0;i<Spec.ID_BUILD_FIELDS.length;i++)try{
    Field f=Build.class.getField(Spec.ID_BUILD_FIELDS[i]);f.setAccessible(true);identityOriginals[i]=(String)f.get(null);
   }catch(Throwable e){note(Spec.ID_BUILD_FIELDS[i],e);}
   for(int i=0;i<Spec.ID_VERSION_FIELDS.length;i++)try{
    Field f=Build.VERSION.class.getField(Spec.ID_VERSION_FIELDS[i]);f.setAccessible(true);identityOriginals[Spec.ID_BUILD_FIELDS.length+i]=(String)f.get(null);
   }catch(Throwable e){note(Spec.ID_VERSION_FIELDS[i],e);}
   originalLanguages=LocaleList.getDefault();originalLocale=Locale.getDefault();originalTime=TimeZone.getDefault();
  }
  String[] names=Spec.on(b,0)?Profile.model(b):originals;
  for(int i=0;i<5;i++)try{
   Field f=Build.class.getField(Spec.FIELDS[i]);f.setAccessible(true);
   if(!names[i].equals(f.get(null)))f.set(null,names[i]);
  }catch(Throwable e){note(Spec.FIELDS[i],e);}
  boolean on=Spec.on(b,0);
  for(int i=0;i<Spec.ID_KEYS.length;i++){
   String val=identityOriginals[i];
   if(on){String wanted=b.getString(Spec.ID_KEYS[i],null);if(wanted!=null&&!wanted.isEmpty())val=wanted;}
   if(val==null||val.equals(identityOriginals[i]))continue;
   try{
    Field f;
    if(i<Spec.ID_BUILD_FIELDS.length)f=Build.class.getField(Spec.ID_BUILD_FIELDS[i]);
    else f=Build.VERSION.class.getField(Spec.ID_VERSION_FIELDS[i-Spec.ID_BUILD_FIELDS.length]);
    f.setAccessible(true);
    if(!val.equals(f.get(null)))f.set(null,val);
   }catch(Throwable e){note(Spec.ID_KEYS[i],e);}
  }
  try{
   String id=Spec.desc(b,1);
   TimeZone.setDefault(Spec.on(b,1)?TimeZone.getTimeZone(id):originalTime);
  }catch(Throwable e){note("时区",e);}
  try{
   LocaleList list=Spec.on(b,2)?LocaleList.forLanguageTags(Spec.desc(b,2)):originalLanguages;
   LocaleList.setDefault(list);Locale.setDefault(Spec.on(b,2)?Locale.forLanguageTag(Spec.desc(b,2)):originalLocale);
  }catch(Throwable e){note("语言",e);}
 }
 private void apply(Context a,boolean companion)throws Exception{
  error="";context=a.getApplicationContext();if(context==null)context=a;
  generic=!companion;
  Bundle b=loadConfig(a,companion);
  boolean offline=b==null;
  if(offline){note("管理端不可用",new IllegalStateException());b=new Bundle();}
  active=b;
  values(b);
  try{
   LocaleList list=Spec.on(b,2)?LocaleList.forLanguageTags(Spec.desc(b,2)):originalLanguages;
   Resources r=a.getResources();Configuration cfg=new Configuration(r.getConfiguration());cfg.setLocales(list);
   r.updateConfiguration(cfg,r.getDisplayMetrics());
  }catch(Throwable e){note("语言",e);}
  attach();
  replacement=Spec.on(b,3)?b.getString("testId"):null;
  if(!installed&&replacement!=null)try{
   hook(Settings.Secure.class.getMethod("getString",ContentResolver.class,String.class)).intercept(chain->{
    String v=replacement;
    if(v!=null&&use(3)&&Settings.Secure.ANDROID_ID.equals(chain.getArg(1))){hits.incrementAndGet();return v;}
    return chain.proceed();
   });
   installed=true;
  }catch(Throwable e){note("Android ID",e);}
  if(Log.isLoggable("QianmoNetTest",Log.DEBUG)&&"com.android.chrome".equals(a.getPackageName()))new Thread(()->{try{Thread.sleep(800);netSelfTest();}catch(Throwable ignored){}},"QianmoNetTest").start();
 }
private final ThreadLocal<Bundle> reading=new ThreadLocal<>();
 private Bundle current(){
  return generic?active:reading.get();
 }
 private boolean use(int index){
  Bundle b=current();
  return b!=null&&Spec.on(b,index);
 }
 private boolean fine(){
  return context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
 }
 private boolean extra;
 private static final ThreadLocal<Boolean> rawNet=new ThreadLocal<>();
 private static final ThreadLocal<Boolean> dnsGuard=new ThreadLocal<>();
 private static final ProxySelector DIRECT=new ProxySelector(){
  @Override public java.util.List<Proxy> select(URI uri){return java.util.Collections.singletonList(Proxy.NO_PROXY);}
  @Override public void connectFailed(URI uri,SocketAddress a,IOException e){}
 };
 private static final String[] PROXY_PROPS={"http.proxyHost","http.proxyPort","https.proxyHost","https.proxyPort","ftp.proxyHost","ftp.proxyPort","http.nonProxyHosts","https.nonProxyHosts","ftp.nonProxyHosts","socksProxyHost","socksProxyPort"};
 private static final String[] PROXY_SETTINGS={"http_proxy","global_http_proxy_host","global_http_proxy_port","global_http_proxy_exclusion_list","global_http_proxy_pac_url","global_proxy_pac_url"};
 private void attach(){
  if(extra)return;
  extra=true;
  String[] names={"getSimCountryIso","getSimOperatorName","getSimOperator","getNetworkCountryIso","getNetworkOperatorName","getNetworkOperator"};
  for(int i=0;i<names.length;i++)try{
   final int key=11+i;
   hook(android.telephony.TelephonyManager.class.getMethod(names[i])).intercept(chain->use(4)?Spec.expect(current(),key):chain.proceed());
  }catch(Throwable e){note(names[i],e);}
  try{
   hook(android.net.ConnectivityManager.class.getMethod("isActiveNetworkMetered")).intercept(chain->use(5)?Boolean.FALSE:chain.proceed());
   hook(android.net.NetworkCapabilities.class.getMethod("hasCapability",int.class)).intercept(chain->{
    int cap=((Integer)chain.getArg(0)).intValue();
    if(use(5)&&cap==android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)return Boolean.TRUE;
    if(useKey("plainNetwork")&&cap==android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)return Boolean.TRUE;
    return chain.proceed();
   });
  }catch(Throwable e){note("计费",e);}
  String[] info={"getSSID","getBSSID","getFrequency"};
  for(int i=0;i<3;i++)try{
   final int n=i;
   hook(android.net.wifi.WifiInfo.class.getMethod(info[i])).intercept(chain->{
    if(!use(6))return chain.proceed();
    if(n==2)return current().getInt("mhz");
    if(!fine())return chain.proceed();
    android.net.wifi.ScanResult ap=points(current()).get(0);
    return n==0?"\""+ap.SSID+"\"":ap.BSSID;
   });
  }catch(Throwable e){note(info[i],e);}
  try{
   hook(android.net.wifi.WifiManager.class.getMethod("getScanResults")).intercept(chain->{
    if(use(7)&&fine())return points(current());
    Object result=chain.proceed();
    return useKey("wapi")?sanitizeScans(result):result;
   });
  }catch(Throwable e){note("热点",e);}
  try{
   hook(LocationManager.class.getMethod("getLastKnownLocation",String.class)).intercept(chain->{
    if(!use(8)||!fine()||!((LocationManager)chain.getThisObject()).isLocationEnabled())return chain.proceed();
    return point((String)chain.getArg(0));
   });
  }catch(Throwable e){note("定位",e);}
  locationUpdates();
  try{hook(android.net.NetworkCapabilities.class.getMethod("hasTransport",int.class)).intercept(chain->{
   if(useKey("plainNetwork")&&Integer.valueOf(android.net.NetworkCapabilities.TRANSPORT_VPN).equals(chain.getArg(0)))return Boolean.FALSE;
   return chain.proceed();
  });}catch(Throwable e){note("VPN 传输",e);}
  try{hook(android.net.NetworkCapabilities.class.getMethod("getOwnerUid")).intercept(chain->useKey("plainNetwork")?Integer.valueOf(1000):chain.proceed());}catch(Throwable ignored){}
  networkHooks();
 }
 private void locationUpdates(){
  for(Method m:LocationManager.class.getMethods()){
   String name=m.getName();
   if(!name.equals("requestLocationUpdates")&&!name.equals("requestSingleUpdate")&&!name.equals("getCurrentLocation"))continue;
   Class<?>[] types=m.getParameterTypes();
   int li=-1,lo=-1,ex=-1,pi=-1,co=-1,si=-1;
   for(int i=0;i<types.length;i++){
    if(LocationListener.class.isAssignableFrom(types[i]))li=i;
    else if(types[i]==Looper.class)lo=i;
    else if(types[i].getName().equals("java.util.concurrent.Executor"))ex=i;
    else if(types[i]==PendingIntent.class)pi=i;
    else if(types[i].getName().equals("java.util.function.Consumer"))co=i;
    else if(types[i]==String.class&&si<0)si=i;
   }
   if(li<0&&pi<0&&co<0)continue;
   final int l=li,lp=lo,e=ex,p=pi,c=co,s=si;
   try{
    hook(m).intercept(chain->{
     if(!use(8)||!fine()||!((LocationManager)chain.getThisObject()).isLocationEnabled())return chain.proceed();
     String source=s>=0?(String)chain.getArg(s):"gps";
     Location loc=point(source);
     if(c>=0){
      Object target=chain.getArg(c);
      Runnable run=()->{try{((java.util.function.Consumer<Location>)target).accept(loc);}catch(Throwable ignored){}};
      if(e>=0)((java.util.concurrent.Executor)chain.getArg(e)).execute(run);
      else new Handler(Looper.getMainLooper()).post(run);
     }else if(p>=0){
      PendingIntent fill=(PendingIntent)chain.getArg(p);
      try{fill.send(context,0,new Intent().putExtra(LocationManager.KEY_LOCATION_CHANGED,loc));}catch(Throwable ignored){}
     }else{
      LocationListener listener=(LocationListener)chain.getArg(l);
      Runnable run=()->listener.onLocationChanged(loc);
      if(e>=0)((java.util.concurrent.Executor)chain.getArg(e)).execute(run);
      else new Handler(lp>=0?(Looper)chain.getArg(lp):Looper.getMainLooper()).post(run);
     }
     return null;
    });
   }catch(Throwable err){note("定位更新",err);}
  }
 }
 private Location point(String source){
  Bundle b=current();
  long now=SystemClock.elapsedRealtime();
  double angle=(now/3000L)*2.4;
  Location point=new Location(source);
  double lat=Profile.lat(b),lon=Profile.lon(b);
  double dy=Math.sin(angle)*4.8/111320;
  double dx=Math.cos(angle)*4.8/(111320*Math.max(0.0001,Math.cos(Math.toRadians(lat))));
  point.setLatitude(Math.max(-90,Math.min(90,lat+dy)));
  point.setLongitude((lon+dx+540)%360-180);
  point.setAccuracy(5f);point.setTime(System.currentTimeMillis());point.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
  return point;
 }
 private static ArrayList<android.net.wifi.ScanResult> points(Bundle b)throws Exception{
  org.json.JSONArray rows=new org.json.JSONArray(b.getString("aps"));
  ArrayList<android.net.wifi.ScanResult> list=new ArrayList<>();
  for(int i=0;i<6;i++){
   org.json.JSONArray row=rows.optJSONArray(i);
   android.net.wifi.ScanResult ap=new android.net.wifi.ScanResult();
   ap.SSID=row==null?"Lab-"+(i+1):row.getString(0);
   ap.BSSID=row==null?"02:00:00:01:00:0"+i:row.getString(1);
   ap.frequency=row==null?5180:row.getInt(2);ap.level=row==null?-45-i*6:row.getInt(3);
   ap.capabilities="[WPA2-PSK-CCMP][RSN-PSK"+(row!=null&&row.getBoolean(4)?"+SAE":"")+"-CCMP][ESS]";
   ap.timestamp=SystemClock.elapsedRealtimeNanos()/1000;list.add(ap);
  }
  return list;
 }
 private boolean rawNetMode(){return Boolean.TRUE.equals(rawNet.get());}
 private boolean useKey(String key){
  Bundle b=current();
  return b!=null&&b.getBoolean("master")&&b.getBoolean(key,true);
 }
 private boolean netOn(String key){return !rawNetMode()&&useKey(key);}
 private static boolean isVpnInterface(String name){
  if(name==null)return false;
  String s=name.toLowerCase(Locale.ROOT);
  return s.startsWith("tun")||s.startsWith("ppp")||s.startsWith("wg")||s.startsWith("utun")||s.startsWith("tailscale")||s.startsWith("ipsec")||s.startsWith("xfrm");
 }
 private static boolean isIpv6Tunnel(String name){
  if(name==null)return false;
  String s=name.toLowerCase(Locale.ROOT);
  return s.startsWith("ip6")||s.startsWith("sit");
 }
 private static boolean isFakeVpn(InetAddress a){
  if(!(a instanceof Inet4Address))return false;
  byte[] b=a.getAddress();
  return b!=null&&b.length==4&&(b[0]&0xff)==198&&((b[1]&0xff)==18||(b[1]&0xff)==19);
 }
 private static boolean hasIpv4(NetworkInterface ni){
  try{
   Enumeration<InetAddress> e=ni.getInetAddresses();
   while(e.hasMoreElements())if(e.nextElement() instanceof Inet4Address)return true;
  }catch(Throwable ignored){}
  return false;
 }
 private static boolean isProxySetting(String key){
  if(key==null)return false;
  for(String s:PROXY_SETTINGS)if(key.equalsIgnoreCase(s))return true;
  return false;
 }
 private static boolean isProxyProperty(String key){
  if(key==null)return false;
  for(String s:PROXY_PROPS)if(key.equalsIgnoreCase(s))return true;
  return false;
 }
 private static Object sanitizeScans(Object o){
  if(!(o instanceof List))return o;
  try{
   for(Object x:(List<?>)o){
    if(x instanceof android.net.wifi.ScanResult){
     android.net.wifi.ScanResult s=(android.net.wifi.ScanResult)x;
     if(s.capabilities!=null&&s.capabilities.toUpperCase(Locale.ROOT).contains("WAPI"))
      s.capabilities=s.capabilities.replaceAll("(?i)WAPI","WPA");
    }
   }
  }catch(Throwable ignored){}
  return o;
 }
 private String physicalInterfaceName(){
  if(rawNetMode())return null;
  rawNet.set(Boolean.TRUE);
  try{
   ConnectivityManager cm=context==null?null:(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
   if(cm!=null){
    Network[] ns=cm.getAllNetworks();
    String fallback=null;
    if(ns!=null)for(Network n:ns){
     LinkProperties lp=cm.getLinkProperties(n);
     if(lp==null)continue;
     String nm=lp.getInterfaceName();
     if(nm==null||isVpnInterface(nm))continue;
     if(nm.startsWith("wlan")||nm.startsWith("eth")||nm.startsWith("en")||nm.startsWith("rmnet"))return nm;
     if(fallback==null)fallback=nm;
    }
    if(fallback!=null)return fallback;
   }
   Enumeration<NetworkInterface> e=NetworkInterface.getNetworkInterfaces();
   while(e!=null&&e.hasMoreElements()){
    String nm=e.nextElement().getName();
    if(!isVpnInterface(nm)&&(nm.startsWith("wlan")||nm.startsWith("eth")||nm.startsWith("rmnet")))return nm;
   }
  }catch(Throwable ignored){}
  finally{rawNet.remove();}
  return "wlan0";
 }
 private void networkHooks(){
  networkIpHooks();
  networkInterfaceHooks();
  networkLinkHooks();
  networkProxyHooks();
  networkWapiHooks();
 }
 private void networkIpHooks(){
  try{hook(InetAddress.class.getMethod("getAllByName",String.class)).intercept(chain->{
   Object out=chain.proceed();
   if(!netOn("ipv6")||!(out instanceof InetAddress[]))return out;
   ArrayList<InetAddress> keep=new ArrayList<>();
   for(InetAddress a:(InetAddress[])out)if(!(a instanceof Inet6Address))keep.add(a);
   if(keep.isEmpty())throw new UnknownHostException(String.valueOf(chain.getArg(0)));
   return keep.toArray(new InetAddress[0]);
  });}catch(Throwable e){note("IPv6 DNS",e);}
  try{hook(InetAddress.class.getMethod("getByName",String.class)).intercept(chain->{
   Object out=chain.proceed();
   if(!netOn("ipv6")||!(out instanceof Inet6Address))return out;
   if(Boolean.TRUE.equals(dnsGuard.get()))return out;
   dnsGuard.set(Boolean.TRUE);
   try{
    InetAddress[] all=InetAddress.getAllByName(String.valueOf(chain.getArg(0)));
    for(InetAddress a:all)if(a instanceof Inet4Address)return a;
    throw new UnknownHostException(String.valueOf(chain.getArg(0)));
   }finally{dnsGuard.remove();}
  });}catch(Throwable e){note("IPv6 解析",e);}
 }
 private void networkInterfaceHooks(){
  try{hook(NetworkInterface.class.getMethod("getNetworkInterfaces")).intercept(chain->{
   if(rawNetMode())return chain.proceed();
   boolean v6=useKey("ipv6"),vpn=useKey("plainNetwork");
   if(!v6&&!vpn)return chain.proceed();
   Object out=chain.proceed();
   if(!(out instanceof Enumeration))return out;
   ArrayList<NetworkInterface> keep=new ArrayList<>();
   Enumeration<?> en=(Enumeration<?>)out;
   while(en.hasMoreElements()){
    NetworkInterface ni=(NetworkInterface)en.nextElement();
    String nm=ni.getName();
    if(vpn&&isVpnInterface(nm))continue;
    if(v6){
     if(isIpv6Tunnel(nm))continue;
     if(!hasIpv4(ni))continue;
    }
    keep.add(ni);
   }
   return Collections.enumeration(keep);
  });}catch(Throwable e){note("网卡列表",e);}
  try{hook(NetworkInterface.class.getMethod("getInetAddresses")).intercept(chain->{
   if(rawNetMode())return chain.proceed();
   boolean v6=useKey("ipv6"),vpn=useKey("plainNetwork");
   if(!v6&&!vpn)return chain.proceed();
   Object self=chain.getThisObject();
   if(vpn&&self instanceof NetworkInterface&&isVpnInterface(((NetworkInterface)self).getName()))return Collections.enumeration(new ArrayList<InetAddress>());
   if(!v6)return chain.proceed();
   Object out=chain.proceed();
   if(!(out instanceof Enumeration))return out;
   ArrayList<InetAddress> keep=new ArrayList<>();
   Enumeration<?> en=(Enumeration<?>)out;
   while(en.hasMoreElements()){
    Object x=en.nextElement();
    if(x instanceof InetAddress&&!(x instanceof Inet6Address))keep.add((InetAddress)x);
   }
   return Collections.enumeration(keep);
  });}catch(Throwable e){note("网卡地址",e);}
  try{hook(NetworkInterface.class.getMethod("getInterfaceAddresses")).intercept(chain->{
   if(rawNetMode())return chain.proceed();
   boolean v6=useKey("ipv6"),vpn=useKey("plainNetwork");
   if(!v6&&!vpn)return chain.proceed();
   Object self=chain.getThisObject();
   if(vpn&&self instanceof NetworkInterface&&isVpnInterface(((NetworkInterface)self).getName()))return new ArrayList<InterfaceAddress>();
   if(!v6)return chain.proceed();
   Object out=chain.proceed();
   if(!(out instanceof List))return out;
   ArrayList<InterfaceAddress> keep=new ArrayList<>();
   for(Object x:(List<?>)out)if(x instanceof InterfaceAddress&&!(((InterfaceAddress)x).getAddress() instanceof Inet6Address))keep.add((InterfaceAddress)x);
   return keep;
  });}catch(Throwable e){note("网卡接口地址",e);}
  try{hook(NetworkInterface.class.getMethod("getByName",String.class)).intercept(chain->{
   if(rawNetMode())return chain.proceed();
   String nm=(String)chain.getArg(0);
   if(useKey("plainNetwork")&&isVpnInterface(nm))return null;
   if(useKey("ipv6")&&isIpv6Tunnel(nm))return null;
   Object out=chain.proceed();
   if(useKey("ipv6")&&out instanceof NetworkInterface&&!hasIpv4((NetworkInterface)out))return null;
   return out;
  });}catch(Throwable e){note("网卡查找",e);}
  try{hook(NetworkInterface.class.getMethod("getByInetAddress",InetAddress.class)).intercept(chain->{
   if(rawNetMode())return chain.proceed();
   Object arg=chain.getArg(0);
   if(useKey("ipv6")&&arg instanceof Inet6Address)return null;
   if(useKey("plainNetwork")&&arg instanceof InetAddress&&isFakeVpn((InetAddress)arg))return null;
   return chain.proceed();
  });}catch(Throwable ignored){}
 }
 private void networkLinkHooks(){
  try{hook(LinkProperties.class.getMethod("getInterfaceName")).intercept(chain->{
   if(rawNetMode())return chain.proceed();
   Object out=chain.proceed();
   if(useKey("plainNetwork")&&out instanceof String&&isVpnInterface((String)out)){
    String phys=physicalInterfaceName();
    if(phys!=null)return phys;
   }
   return out;
  });}catch(Throwable e){note("链路接口",e);}
  try{hook(LinkProperties.class.getMethod("getDnsServers")).intercept(chain->{
   boolean v6=netOn("ipv6"),vpn=netOn("plainNetwork");
   if(!v6&&!vpn)return chain.proceed();
   Object out=chain.proceed();
   if(!(out instanceof List))return out;
   ArrayList<InetAddress> keep=new ArrayList<>();
   for(Object x:(List<?>)out){
    if(!(x instanceof InetAddress))continue;
    InetAddress a=(InetAddress)x;
    if(v6&&a instanceof Inet6Address)continue;
    if(vpn&&isFakeVpn(a))continue;
    keep.add(a);
   }
   return keep;
  });}catch(Throwable e){note("链路 DNS",e);}
  try{hook(LinkProperties.class.getMethod("getLinkAddresses")).intercept(chain->{
   boolean v6=netOn("ipv6"),vpn=netOn("plainNetwork");
   if(!v6&&!vpn)return chain.proceed();
   Object out=chain.proceed();
   if(!(out instanceof List))return out;
   ArrayList<LinkAddress> keep=new ArrayList<>();
   for(Object x:(List<?>)out){
    if(!(x instanceof LinkAddress))continue;
    LinkAddress a=(LinkAddress)x;
    InetAddress ad=a.getAddress();
    if(v6&&ad instanceof Inet6Address)continue;
    if(vpn&&isFakeVpn(ad))continue;
    keep.add(a);
   }
   return keep;
  });}catch(Throwable e){note("链路地址",e);}
  try{hook(LinkProperties.class.getMethod("getRoutes")).intercept(chain->{
   boolean v6=netOn("ipv6"),vpn=netOn("plainNetwork");
   if(!v6&&!vpn)return chain.proceed();
   Object out=chain.proceed();
   if(!(out instanceof List))return out;
   ArrayList<RouteInfo> keep=new ArrayList<>();
   for(Object x:(List<?>)out){
    if(!(x instanceof RouteInfo))continue;
    RouteInfo r=(RouteInfo)x;
    if(vpn&&isVpnInterface(r.getInterface()))continue;
    if(v6){IpPrefix p=r.getDestination();if(p!=null&&p.getAddress() instanceof Inet6Address)continue;}
    keep.add(r);
   }
   return keep;
  });}catch(Throwable e){note("链路路由",e);}
  try{hook(LinkProperties.class.getMethod("getHttpProxy")).intercept(chain->useKey("proxy")?null:chain.proceed());}catch(Throwable ignored){}
 }
 private void networkProxyHooks(){
  try{hook(ProxySelector.class.getMethod("getDefault")).intercept(chain->useKey("proxy")?DIRECT:chain.proceed());}catch(Throwable e){note("代理选择器",e);}
  try{hook(ConnectivityManager.class.getMethod("getDefaultProxy")).intercept(chain->useKey("proxy")?null:chain.proceed());}catch(Throwable e){note("默认代理",e);}
  try{hook(Settings.Global.class.getMethod("getString",ContentResolver.class,String.class)).intercept(chain->{
   if(useKey("proxy")&&isProxySetting((String)chain.getArg(1)))return null;
   return chain.proceed();
  });}catch(Throwable e){note("代理设置",e);}
  try{hook(Settings.System.class.getMethod("getString",ContentResolver.class,String.class)).intercept(chain->{
   if(useKey("proxy")&&isProxySetting((String)chain.getArg(1)))return null;
   return chain.proceed();
  });}catch(Throwable ignored){}
  try{hook(System.class.getMethod("getProperty",String.class)).intercept(chain->{
   if(useKey("proxy")&&isProxyProperty((String)chain.getArg(0)))return null;
   return chain.proceed();
  });}catch(Throwable e){note("代理属性",e);}
  try{hook(System.class.getMethod("getProperty",String.class,String.class)).intercept(chain->{
   if(useKey("proxy")&&isProxyProperty((String)chain.getArg(0)))return null;
   return chain.proceed();
  });}catch(Throwable ignored){}
  try{
   Class<?> pc=Class.forName("android.net.Proxy");
   Method host=pc.getDeclaredMethod("getDefaultHost");host.setAccessible(true);
   hook(host).intercept(chain->useKey("proxy")?null:chain.proceed());
   Method port=pc.getDeclaredMethod("getDefaultPort");port.setAccessible(true);
   hook(port).intercept(chain->useKey("proxy")?Integer.valueOf(0):chain.proceed());
  }catch(Throwable ignored){}
 }
 private void networkWapiHooks(){
  try{hook(android.net.wifi.WifiManager.class.getMethod("isWapiSupported")).intercept(chain->useKey("wapi")?Boolean.FALSE:chain.proceed());}catch(Throwable e){note("WAPI",e);}
 }
 private void netSelfTest(){
  try{
   int ifn=0,v6=0;
   Enumeration<NetworkInterface> en=NetworkInterface.getNetworkInterfaces();
   while(en!=null&&en.hasMoreElements()){
    NetworkInterface ni=en.nextElement();ifn++;
    Enumeration<InetAddress> aa=ni.getInetAddresses();
    while(aa.hasMoreElements())if(aa.nextElement() instanceof Inet6Address)v6++;
   }
   boolean localV6=false;
   for(InetAddress a:InetAddress.getAllByName("localhost"))if(a instanceof Inet6Address)localV6=true;
   boolean wapi=false;
   try{
    android.net.wifi.WifiManager wm=(android.net.wifi.WifiManager)context.getSystemService(Context.WIFI_SERVICE);
    if(wm!=null)wapi=wm.isWapiSupported();
   }catch(Throwable ignored){}
   ConnectivityManager cm=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
   Network n=cm==null?null:cm.getActiveNetwork();
   NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
   LinkProperties lp=n==null?null:cm.getLinkProperties(n);
   boolean vpn=c!=null&&c.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
   boolean notVpn=c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
   int owner=c==null?-1:c.getOwnerUid();
   String iface=lp==null?null:lp.getInterfaceName();
   boolean proxyDirect=true;
   try{
    List<Proxy> ps=ProxySelector.getDefault().select(URI.create("https://example.com"));
    proxyDirect=ps==null||ps.isEmpty()||ps.get(0).type()==Proxy.Type.DIRECT;
   }catch(Throwable ignored){}
   boolean defaultProxy=cm!=null&&cm.getDefaultProxy()!=null;
   String httpProxy=Settings.Global.getString(context.getContentResolver(),"http_proxy");
   Log.d("QianmoNetTest","ifaces="+ifn+" v6addrs="+v6+" localV6="+localV6+" wapi="+wapi+" vpnTransport="+vpn+" notVpn="+notVpn+" owner="+owner+" iface="+iface+" proxyDirect="+proxyDirect+" defaultProxy="+defaultProxy+" http_proxy="+(httpProxy==null?"null":"set"));
  }catch(Throwable t){Log.d("QianmoNetTest","selftest error "+t);}
 }
}
