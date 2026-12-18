package local.qianmo.privacy;

import android.app.Activity;
import android.content.*;
import android.database.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.TimeZone;

/** Offline test document. No JS bridge, user URLs or requests to external sites. */
public final class WebLab extends Activity {
 private static final Uri PAGE=Uri.parse("content://local.qianmo.privacy.web/check.html");
 private WebView view;
 private LinearLayout layout;
 private long revision=-1;
 static byte[] page(Context c)throws Exception{
  Bundle b=Spec.config(c);
  JSONObject j=new JSONObject();
  for(int k=0;k<3;k++)if(Spec.on(b,k))j.put(Spec.KEYS[k],Spec.desc(b,k));
  if(Spec.on(b,8))j.put("geo",new JSONArray().put(Profile.lat(b)).put(Profile.lon(b)));
  if(Spec.on(b,1)){
   TimeZone tz=TimeZone.getTimeZone(Spec.desc(b,1));
   j.put("jan",-tz.getOffset(1768478400000L)/60000);
   j.put("jul",-tz.getOffset(1784116800000L)/60000);
  }
  try(InputStream in=c.getAssets().open("check.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buf=new byte[4096];int n;
   while((n=in.read(buf))!=-1)out.write(buf,0,n);
   return out.toString("UTF-8").replace("__QIANMO_PROFILE__",j.toString().replace("<","\\u003c")).getBytes(StandardCharsets.UTF_8);
  }
 }
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView item(String label,int color){
  TextView t=new TextView(this);t.setText(label);t.setTextSize(15);t.setTextColor(color);t.setGravity(Gravity.CENTER);
  t.setPadding(dp(12),dp(14),dp(12),dp(14));return t;
 }
 public void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(Main.ink);getWindow().setNavigationBarColor(Main.ink);
  layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(Main.ink);
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
  TextView back=item("‹  返回",Main.mint);back.setOnClickListener(v->finish());top.addView(back);
  top.addView(item("网页 JavaScript",Color.WHITE),new LinearLayout.LayoutParams(0,-2,1));
  TextView chrome=item("Chrome ↗",Main.mint);
  chrome.setOnClickListener(v->{
   try{
    Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(PAGE,"text/html").setPackage("com.android.chrome");
    startActivity(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
   }catch(Exception ex){Toast.makeText(this,"无法在 Chrome 中打开本地页",Toast.LENGTH_SHORT).show();}
  });
  top.addView(chrome);layout.addView(top,-1,-2);setContentView(layout);
 }
 protected void onResume(){
  super.onResume();long rev=Spec.config(this).getLong("rev");
  if(revision==rev&&view!=null)return;
  release();revision=rev;
  try{
   String html=new String(page(this),StandardCharsets.UTF_8);
   view=new WebView(this);view.setBackgroundColor(Main.ink);
   WebSettings s=view.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);
   s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setGeolocationEnabled(false);
   s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setDomStorageEnabled(false);
   view.setWebViewClient(new WebViewClient(){
    public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){return true;}
   });
   layout.addView(view,new LinearLayout.LayoutParams(-1,0,1));
   view.loadDataWithBaseURL("https://qianmo.invalid/check.html",html,"text/html","UTF-8",null);
  }catch(Exception ex){release();layout.addView(item("本机 WebView 不可用，可点右上角用 Chrome 打开。",Color.WHITE));}
 }
 private void release(){if(view!=null){layout.removeView(view);view.destroy();view=null;}}
 protected void onDestroy(){release();super.onDestroy();}

 /** Only this fixed, read-only generated document can be granted to Chrome. */
 public static final class LocalPage extends ContentProvider {
  public boolean onCreate(){return true;}
  public String getType(Uri u){return PAGE.equals(u)?"text/html":null;}
  private byte[] bytes(Uri u)throws FileNotFoundException{
   if(!PAGE.equals(u))throw new FileNotFoundException();
   try{return page(getContext());}catch(Exception e){throw new FileNotFoundException();}
  }
  public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
   if(!"r".equals(mode))throw new FileNotFoundException();
   byte[] data=bytes(u);
   File tmp=null;
   try{
    tmp=File.createTempFile("lab",".html",getContext().getCacheDir());
    try(FileOutputStream f=new FileOutputStream(tmp)){f.write(data);}
    return ParcelFileDescriptor.open(tmp,ParcelFileDescriptor.MODE_READ_ONLY);
   }catch(IOException ex){throw new FileNotFoundException();}
   finally{if(tmp!=null)tmp.delete();}
  }
  public Cursor query(Uri u,String[] projection,String sel,String[] args,String order){
   if(!PAGE.equals(u))return null;
   if(projection==null)projection=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
   MatrixCursor cursor=new MatrixCursor(projection);
   MatrixCursor.RowBuilder row=cursor.newRow();
   for(String key:projection){
    Object val=null;
    if(OpenableColumns.DISPLAY_NAME.equals(key))val="check.html";
    if(OpenableColumns.SIZE.equals(key))try{val=bytes(u).length;}catch(Exception ignored){}
    row.add(val);
   }
   return cursor;
  }
  public int update(Uri u,ContentValues v,String a,String[] b){throw new SecurityException();}
  public int delete(Uri u,String a,String[] b){throw new SecurityException();}
  public Uri insert(Uri u,ContentValues v){throw new SecurityException();}
 }
}

