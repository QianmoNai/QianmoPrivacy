package local.qianmo.privacy;
import org.json.*;
import android.os.Bundle;
import java.util.*;
final class Audit {
 static List<String[]> rules(Bundle b,JSONObject r){
  ArrayList<String[]> rows=new ArrayList<>();
  if(r==null)return rows;
  String model=r.optString("r0"),brand=r.optString("r2"),build=r.optString("构建品牌"),version=r.optString("Android 版本");
  boolean pixel=model.equals("Pixel 9 Pro");
  add(rows,"构建品牌",build.isEmpty()?0:brand.equalsIgnoreCase(build)?1:-1,brand+"  /  "+build);
  add(rows,"Android 版本",!pixel||version.isEmpty()?0:version.matches("^(?:[1-9]|1[0-3])\\b.*")?-1:1,version+(pixel?" · Pixel 9 Pro 出厂为 Android 14":" · 无最低版本规则"));
  String board=r.optString("主板"),hardware=r.optString("硬件平台");
  add(rows,"主板与硬件平台",pixel&&(board.equals("raphael")||hardware.equals("qcom"))?-1:0,board+" / "+hardware+(pixel?" · Pixel 9 Pro 使用 Tensor G4":""));
  add(rows,"语言接口",same(r,8,10),r.optString("r8")+" / "+r.optString("r9")+" / "+r.optString("r10"));
  add(rows,"时区接口",same(r,5,7),r.optString("r5")+" / "+r.optString("r6")+" / "+r.optString("r7"));
  String country=b.getString("country");
  String region=Locale.forLanguageTag(r.optString("r8")).getCountry();
  add(rows,"语言与地区",region.isEmpty()?0:region.equals(country)?1:-1,"语言地区 "+region+" · 预设 "+country+"。多语言环境可不同。");
  String zone=r.optString("r5");
  String iso="";
  try{iso=android.icu.util.TimeZone.getRegion(zone);}catch(Exception ignored){}
  add(rows,"时区与地区",iso.isEmpty()||"001".equals(iso)?0:country.equals(iso)?1:-1,zone+" · 预设 "+country);
  add(rows,"运营商与地区",r.optString("r11").equalsIgnoreCase(country)&&r.optString("r14").equalsIgnoreCase(country)?1:
   r.optString("r14").startsWith("—")?0:-1,"SIM "+r.optString("r11")+" · 网络 "+r.optString("r14")+" · 预设 "+country);
  return rows;
 }
 static int same(JSONObject r,int start,int end){
  for(int i=start;i<=end;i++){
   String s=r.optString("r"+i);
   if(s.isEmpty()||s.startsWith("—"))return 0;
   if(!s.equals(r.optString("r"+start)))return -1;
  }
  return 1;
 }
 static void add(List<String[]> a,String name,int ok,String info){a.add(new String[]{name,ok<0?"需核对":ok==0?"仅参考":"一致",info});}
 static String export(Bundle b,JSONObject last,int[] groups)throws Exception{
  JSONObject o=new JSONObject().put("version","0.8.0").put("sampleTime",last.getLong("time")).put("config",last.getLong("rev"));
  JSONObject result=new JSONObject(),read=new JSONObject();
  for(int i=0;i<groups.length;i++)result.put(Spec.NAMES[i],groups[i]==0?"未启用":groups[i]==1?"匹配":groups[i]==-2?"待测":"差异");
  for(int k=0;k<Spec.READ.length;k++)read.put(Spec.READ[k],last.optString("r"+k));
  JSONObject network=new JSONObject();
  for(String k:Spec.NETWORK)network.put(k,last.optString(k));
  o.put("本地网络场景",network);
  JSONArray rules=new JSONArray();
  for(String[] row:rules(b,last))rules.put(new JSONObject().put("项目",row[0]).put("结论",row[1]).put("依据",row[2]));
  o.put("分组",result).put("读数",read).put("一致性",rules).put("访问记录",last.optJSONArray("accesses"));
  for(String k:new String[]{"ssid","bssid","listMatch","idMatch"})o.put(k,last.optBoolean(k));
  return o.toString(2);
 }
}
