package local.qianmo.privacy;
import android.content.*;
import android.os.Bundle;
import java.util.*;
import org.json.*;

/** Only simulated settings are serialised. No device IDs or access logs. */
final class Profile {
 static final String[] KEYS={"region","country","latitude","longitude","carrier","code","maker","brand","device","product"};
 static final String[] DEFAULT={"美国 · 纽约","US","40.7128","-74.0060","T-Mobile","310260","Google","google","caiman","caiman"};
 static final String[] LABELS={"地区名称","国家或地区代码（两位字母）","纬度（−90 到 90）","经度（−180 到 180）","运营商","运营商代码（5 或 6 位数字）","制造商","品牌","设备代号","产品代号"};
 static final String[] FIELDS={"choice0","maker","brand","device","product","region","country","choice2","choice1","latitude","longitude","carrier","code"};
 static final String[] TITLES={"设备型号","制造商","品牌","设备代号","产品代号","地区名称","国家或地区代码（如 US）","语言标签（如 en-US）","时区（如 America/New_York）","纬度（−90 到 90）","经度（−180 到 180）","运营商","运营商代码（5 或 6 位数字）"};
 static void fill(SharedPreferences p,Bundle b){
  for(int i=0;i<KEYS.length;i++)b.putString(KEYS[i],p.getString(KEYS[i],i<6?DEFAULT[i]:Spec.MODELS[b.getInt("v0")][i-5]));
  for(int i=0;i<3;i++)b.putString("choice"+i,p.getString("choice"+i,Spec.CHOICES[i][b.getInt("v"+i)]));
  int row=b.getInt("v0");
  if(row<0||row>=Spec.MODELS.length)row=0;
  for(int i=0;i<Spec.ID_KEYS.length;i++)b.putString(Spec.ID_KEYS[i],Spec.MODELS[row][Spec.FIELDS.length+i]);
 }
 static String[] model(Bundle b){return new String[]{b.getString("choice0"),b.getString("maker"),b.getString("brand"),b.getString("device"),b.getString("product")};}
 static double lat(Bundle b){return Double.parseDouble(b.getString("latitude"));}
 static double lon(Bundle b){return Double.parseDouble(b.getString("longitude"));}
 static JSONObject export(Bundle b)throws JSONException{
  JSONObject o=new JSONObject().put("schema",3).put("master",b.getBoolean("master"));
  for(String k:Spec.NET_KEYS)o.put(k,b.getBoolean(k));
  for(String k:Spec.KEYS)o.put(k,b.getBoolean(k));
  for(String k:FIELDS)o.put(k,b.getString(k));
  return o;
 }
 static void require(boolean ok,String msg){if(!ok)throw new IllegalArgumentException(msg);}
 static void apply(SharedPreferences p,JSONObject j)throws Exception{
  int schema=j.getInt("schema");
  require(schema==2||schema==3,"不支持该配置版本");
  SharedPreferences.Editor ed=p.edit();
  ed.putBoolean("master",j.getBoolean("master"));
  for(String k:Spec.NET_KEYS)ed.putBoolean(k,j.optBoolean(k,true));
  for(String k:Spec.KEYS)ed.putBoolean(k,j.getBoolean(k));
  for(int i=0;i<3;i++){
   int index=Arrays.asList(Spec.CHOICES[i]).indexOf(j.getString("choice"+i));
   if(schema==2)require(index>=0,"旧配置中的选项不可用");
   ed.putInt("v"+i,Math.max(index,0));
  }
  if(schema==2){for(String k:FIELDS)ed.remove(k);}
  else for(int i=0;i<FIELDS.length;i++){
   String k=FIELDS[i],s=j.getString(k).trim(),msg="请检查"+TITLES[i];
   require(!s.isEmpty()&&s.length()<=56&&!s.matches("(?s).*[\\p{Cntrl}<>].*"),msg);
   if(k.equals("country")){
    s=s.toUpperCase(Locale.ROOT);
    require(Arrays.asList(Locale.getISOCountries()).contains(s),msg);
   }else if(k.equals("code"))require(s.matches("[0-9]{5,6}"),msg);
   else if(k.equals("choice1"))require(Arrays.asList(TimeZone.getAvailableIDs()).contains(s),msg);
   else if(k.equals("choice2")){
    try{
     Locale lang=new Locale.Builder().setLanguageTag(s.replace('_','-')).build();
     require(!lang.getLanguage().isEmpty(),msg);
     s=lang.toLanguageTag();
    }catch(IllformedLocaleException bad){throw new IllegalArgumentException(msg);}
   }else if(k.equals("latitude")||k.equals("longitude")){
    require(s.matches("[+-]?(?:[0-9]{1,3}(?:\\.[0-9]{1,9})?|\\.[0-9]{1,9})"),msg);
    require(Math.abs(Double.parseDouble(s))<=(k.equals("latitude")?90:180),msg);
   }
   ed.putString(k,s);
  }
  Spec.changed(p,ed);
 }
 static JSONObject builtin(Bundle b,int i)throws Exception{
  JSONObject j=export(b);
  String[][] city={{"美国 · 纽约","US","40.7128","-74.0060","T-Mobile","310260","America/New_York","en-US"},
   {"日本 · 东京","JP","35.6812","139.7671","NTT DOCOMO","44010","Asia/Tokyo","ja-JP"},
   {"英国 · 伦敦","GB","51.5074","-0.1278","EE","23430","Europe/London","en-GB"}};
  for(int k=0;k<6;k++)j.put(KEYS[k],city[i][k]);
  for(int k=0;k<5;k++)j.put(FIELDS[k],Spec.MODELS[0][k]);
  return j.put("choice1",city[i][6]).put("choice2",city[i][7]);
 }
 static JSONArray saved(SharedPreferences p){
  try{return new JSONArray(p.getString("profiles","[]"));}catch(Exception ex){return new JSONArray();}
 }
 static void save(SharedPreferences p,String name,Bundle b)throws Exception{
  JSONArray a=saved(p);
  require(!name.isEmpty()&&name.length()<=32,"名称需要 1 到 32 个字符");
  require(a.length()<24,"本机最多保留 24 套预设");
  for(int i=0;i<a.length();i++)require(!name.equals(a.getJSONObject(i).getString("name")),"名称已存在，请换一个名称");
  a.put(new JSONObject().put("name",name).put("value",export(b)));
  p.edit().putString("profiles",a.toString()).commit();
 }
}
