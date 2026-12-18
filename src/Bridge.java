package local.qianmo.privacy;
import android.content.*;
import android.os.*;
import android.database.Cursor;
import android.net.Uri;
import org.json.*;
public class Bridge extends ContentProvider {
 public boolean onCreate(){return true;}
 public synchronized Bundle call(String method,String arg,Bundle b){
  Context c=getContext();
  if(!Spec.TARGET.equals(getCallingPackage())||!Spec.trusted(c))throw new SecurityException();
  if(method.equals("config"))return Spec.config(c);
  if(method.equals("result")&&b!=null){
   try{
    JSONObject r=new JSONObject();
    r.put("time",System.currentTimeMillis());r.put("rev",b.getLong("rev"));r.put("pid",Binder.getCallingPid());
    r.put("api",b.getInt("api"));r.put("hit",b.getBoolean("hit"));r.put("idMatch",b.getBoolean("idMatch"));r.put("error",clean(b.getString("error",""),200));
    for(int k=0;k<Spec.READ.length;k++)r.put("r"+k,clean(b.getString("r"+k,""),70));
    for(String k:new String[]{"主板","硬件平台","Android 版本","安全补丁","构建品牌"})r.put(k,clean(b.getString(k,""),70));
    for(String k:new String[]{"fine","ssid","bssid","listMatch"})r.put(k,b.getBoolean(k));
    JSONArray log=new JSONArray(b.getString("accesses","[]")),out=new JSONArray();
    for(int i=0;i<Math.min(64,log.length());i++){
     JSONArray row=log.getJSONArray(i);
     out.put(new JSONArray().put(row.getLong(0)).put(clean(row.getString(1),96)).put(clean(row.getString(2),16)));
    }
    for(String k:Spec.NETWORK)r.put(k,clean(b.getString(k,""),64));
    r.put("accesses",out);
    SharedPreferences p=Spec.prefs(c);JSONArray old=new JSONArray(p.getString("history","[]"));
    JSONArray a=new JSONArray();a.put(r);for(int i=0;i<Math.min(old.length(),19);i++)a.put(old.get(i));
    p.edit().putString("history",a.toString()).commit();
   }catch(Exception ignored){}
  }
  return Bundle.EMPTY;
 }
 String clean(String v,int n){return v.substring(0,Math.min(v.length(),n)).replaceAll("[\\p{Cntrl}]"," ");}
 public int update(Uri u,ContentValues v,String a,String[] b){throw new SecurityException();}
 public int delete(Uri u,String a,String[] b){throw new SecurityException();}
 public Uri insert(Uri u,ContentValues v){throw new SecurityException();}
 public Cursor query(Uri u,String[] a,String b,String[] c,String d){throw new SecurityException();}
 public String getType(Uri u){return null;}
}
