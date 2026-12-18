package local.qianmo.privacy;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import org.json.JSONObject;

/** A local LSPosed preference mirror for launches without a running settings UI. */
public final class Manager extends Application implements XposedServiceHelper.OnServiceListener, SharedPreferences.OnSharedPreferenceChangeListener {
 private volatile XposedService service;
 @Override public void onCreate(){
  super.onCreate();
  Spec.prefs(this).registerOnSharedPreferenceChangeListener(this);
  XposedServiceHelper.registerListener(this);
 }
 public void onServiceBind(XposedService instance){service=instance;sync();}
 public void onServiceDied(XposedService instance){if(service==instance)service=null;}
 public void onSharedPreferenceChanged(SharedPreferences p,String key){if("rev".equals(key))sync();}
 private synchronized void sync(){
  XposedService s=service;if(s==null)return;
  try{
   Bundle b=Spec.config(this);
   JSONObject j=new JSONObject();
   for(String k:b.keySet())j.put(k,b.get(k));
   if(!s.getRemotePreferences("nativecheck").edit().putString("preset",j.toString()).commit())
    Log.w("QianmoLab","配置同步未完成");
  }catch(Throwable t){Log.w("QianmoLab","配置同步 "+t.getClass().getSimpleName());}
 }
}
