package np.com.santoshkumaradhikari.flights;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.widget.Toast;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
 private static final String START="file:///android_asset/index.html", CHANNEL="local_quote_matches", FARES="https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/flight-fares-data/latest.json";
 private final java.util.concurrent.atomic.AtomicBoolean ignavBusy=new java.util.concurrent.atomic.AtomicBoolean();
 private WebView web; private String exportPayload; private long lastAlert; private final java.util.concurrent.atomic.AtomicBoolean loadingFares=new java.util.concurrent.atomic.AtomicBoolean();
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  FrameLayout root=new FrameLayout(this);root.setBackgroundColor(0xff102d49);
  root.setOnApplyWindowInsetsListener((view,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets p=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(p.left,p.top,p.right,p.bottom);}else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
  web=new WebView(this);root.addView(web,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
  android.webkit.WebSettings settings=web.getSettings();
  settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setBlockNetworkLoads(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);settings.setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setJavaScriptCanOpenWindowsAutomatically(false);
  WebView.setWebContentsDebuggingEnabled(false);
  web.setWebChromeClient(new WebChromeClient());
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){Uri uri=request.getUrl();if(request.isForMainFrame()&&request.hasGesture()&&safe(uri.toString())){open(uri.toString());}return true;}
   @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap favicon){if(!START.equals(url)){view.stopLoading();}}
  });
  web.addJavascriptInterface(new LocalBridge(),"NepalFlightAndroid");web.loadUrl(START);
  NotificationManager manager=getSystemService(NotificationManager.class);if(manager!=null)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Saved quote matches",NotificationManager.IMPORTANCE_DEFAULT));
 }
 private static boolean safe(String s){try{Uri u=Uri.parse(s);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&s.length()<4096;}catch(RuntimeException e){return false;}}
 private void open(String link){if(!safe(link))return;try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));}catch(ActivityNotFoundException e){Toast.makeText(this,"No web browser available",Toast.LENGTH_SHORT).show();}}
 private final class LocalBridge {
  // The page itself has no network access; it can only ask for this one fixed public file.
  @JavascriptInterface public void ignavRequest(String kind,String payload,int nonce){
   if(!("search".equals(kind)||"links".equals(kind))||payload==null||payload.length()>2048||nonce<0)return;
   if(!ignavBusy.compareAndSet(false,true)){ignavResult(nonce,"{\"error\":\"A live request is already running.\"}");return;}
   new Thread(()->fetchIgnav(kind,payload,nonce),"live-fares").start();
  }
  @JavascriptInterface public void loadFares(){if(loadingFares.compareAndSet(false,true))new Thread(MainActivity.this::downloadFares,"fares").start();}
  @JavascriptInterface public void importFares(){runOnUiThread(()->{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(intent,33);}catch(ActivityNotFoundException e){importError("No document picker available.");}});}
  @JavascriptInterface public void copySearch(String value){if(value==null||value.length()>500)return;runOnUiThread(()->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm!=null){cm.setPrimaryClip(android.content.ClipData.newPlainText("Flight search",value));Toast.makeText(MainActivity.this,"Search copied",Toast.LENGTH_SHORT).show();}});}
  @JavascriptInterface public void openLiveComparison(String raw,int slot){if(raw==null||raw.length()>20000)return;try{org.json.JSONArray a=new org.json.JSONArray(raw);if(a.length()!=8||slot<0||slot>=a.length())return;String[] urls=new String[8];for(int i=0;i<8;i++){urls[i]=a.getString(i);if(!LiveUrls.allowed(urls[i]))return;}runOnUiThread(()->{if(!isFinishing())startActivity(new Intent(MainActivity.this,LiveActivity.class).putExtra("url",urls[slot]).putExtra("comparison",urls).putExtra("slot",slot));});}catch(Exception ignored){}}
  @JavascriptInterface public void openSelectedComparison(String raw,int slot){
   if(raw==null||raw.length()>20000||slot<0||slot>=8)return;
   try{org.json.JSONArray a=new org.json.JSONArray(raw);if(a.length()!=8)return;String[] urls=new String[8];for(int i=0;i<8;i++){if(a.isNull(i))continue;String u=a.getString(i);if(!LiveUrls.allowed(u))return;urls[i]=u;}if(urls[slot]==null)return;
   runOnUiThread(()->{if(!isFinishing())startActivity(new Intent(MainActivity.this,LiveActivity.class).putExtra("url",urls[slot]).putExtra("comparison",urls).putExtra("slot",slot));});}catch(Exception ignored){}
  }
  @JavascriptInterface public void openLiveSearch(String url){if(LiveUrls.allowed(url))runOnUiThread(()->{if(!isFinishing())startActivity(new Intent(MainActivity.this,LiveActivity.class).putExtra("url",url));});}
  @JavascriptInterface public void openProvider(String url){if(url!=null&&safe(url))runOnUiThread(()->{if(LiveUrls.allowed(url)&&!isFinishing())startActivity(new Intent(MainActivity.this,LiveActivity.class).putExtra("url",url));else open(url);});}
  @JavascriptInterface public String getCachedWatch(){return FareWatchJob.watch(MainActivity.this);}
  @JavascriptInterface public String getCachedWatchStatus(){return FareWatchJob.status(MainActivity.this);}
  @JavascriptInterface public void enableCachedWatch(String config){if(config==null||config.length()>1500)return;runOnUiThread(()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},34);boolean ok=FareWatchJob.configure(MainActivity.this,config);Toast.makeText(MainActivity.this,ok?"Cached fare watch scheduled; allow notifications":"Could not schedule a valid fare watch",Toast.LENGTH_LONG).show();if(web!=null)web.evaluateJavascript("window.NFFWatchRefresh&&window.NFFWatchRefresh()",null);});}
  @JavascriptInterface public void disableCachedWatch(){runOnUiThread(()->{FareWatchJob.disable(MainActivity.this);if(web!=null)web.evaluateJavascript("window.NFFWatchRefresh&&window.NFFWatchRefresh()",null);});}
  @JavascriptInterface public void requestAlerts(){runOnUiThread(()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},31);else Toast.makeText(MainActivity.this,"Local quote match notifications enabled if permitted by Android",Toast.LENGTH_LONG).show();});}
  @JavascriptInterface public void notifyMatch(String title,String body){if(title==null||body==null||title.length()>100||body.length()>260)return;runOnUiThread(()->postAlert(title,body));}
  @JavascriptInterface public void exportRecords(String json){if(json==null||json.length()>1000000)return;runOnUiThread(()->{exportPayload=json;Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"flight-finder-records.json");try{startActivityForResult(intent,32);}catch(ActivityNotFoundException e){exportPayload=null;Toast.makeText(MainActivity.this,"No document picker available",Toast.LENGTH_SHORT).show();}});}
 }
 @android.annotation.SuppressLint("MissingPermission")
 private void postAlert(String title,String body){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;NotificationManager mgr=getSystemService(NotificationManager.class);long now=android.os.SystemClock.elapsedRealtime();if(mgr==null||!mgr.areNotificationsEnabled()||(lastAlert>0&&now-lastAlert<1500))return;lastAlert=now;PendingIntent tap=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);mgr.notify((int)(System.currentTimeMillis()&0x7fffffff),new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(tap).setAutoCancel(true).build());}
 @Override protected void onActivityResult(int request,int result,Intent intent){super.onActivityResult(request,result,intent);if(request==33){if(result==RESULT_OK&&intent!=null&&intent.getData()!=null)readFarePack(intent.getData());return;}if(request!=32)return;String payload=exportPayload;exportPayload=null;if(result!=RESULT_OK||intent==null||intent.getData()==null||payload==null)return;try(OutputStream out=getContentResolver().openOutputStream(intent.getData(),"w")){if(out==null)throw new java.io.IOException("No output");out.write(payload.getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Records exported",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Export failed",Toast.LENGTH_SHORT).show();}}
 private void ignavResult(int nonce,String value){runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window.NFFIgnavResult&&window.NFFIgnavResult("+nonce+","+JSONObject.quote(value)+")",null);});}
 private void fetchIgnav(String kind,String payload,int nonce){
  String out="{\"error\":\"Live search unavailable. Try the other providers.\"}";javax.net.ssl.HttpsURLConnection c=null;
  try{c=(javax.net.ssl.HttpsURLConnection)new java.net.URL("https://nepal-flight-fare-gateway.iridescentpigeon8.chatgpt.site/"+kind).openConnection();c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(48000);c.setInstanceFollowRedirects(false);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");
   try(OutputStream stream=c.getOutputStream()){stream.write(payload.getBytes(StandardCharsets.UTF_8));}
   int code=c.getResponseCode();InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
   if(stream!=null)try(InputStream in=stream;ByteArrayOutputStream data=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(data.size()+n>4000000)throw new java.io.IOException("Response too big");data.write(buf,0,n);}String body=data.toString("UTF-8");new JSONObject(body);out=body;}
  }catch(Exception ignored){}finally{if(c!=null)c.disconnect();ignavBusy.set(false);}ignavResult(nonce,out);
 }
 private void downloadFares(){
  String text=null;javax.net.ssl.HttpsURLConnection c=null;
  try{c=(javax.net.ssl.HttpsURLConnection)new java.net.URL(FARES).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");
   if(c.getResponseCode()==200)try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2000000)throw new java.io.IOException("Feed too big");out.write(buf,0,n);}text=new String(out.toByteArray(),StandardCharsets.UTF_8);}
  }catch(Exception e){text=null;}finally{if(c!=null)c.disconnect();loadingFares.set(false);}
  final String result=text;runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window.NFFFares&&window.NFFFares("+(result==null?"null":JSONObject.quote(result))+")",null);});
 }
 private void importError(String message){if(web!=null)web.evaluateJavascript("window.NepalFlightImportError("+JSONObject.quote(message)+")",null);}
 private void readFarePack(Uri uri){new Thread(()->{try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
 if(in==null)throw new java.io.IOException("No input");byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1000000)throw new java.io.IOException("File too big");out.write(buf,0,n);}String text=new String(out.toByteArray(),StandardCharsets.UTF_8);runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window.NepalFlightImport("+JSONObject.quote(text)+")",null);});
 }catch(Exception e){runOnUiThread(()->importError("Could not read JSON fare pack (maximum 1 MB)."));}}).start();}
 @Override public void onBackPressed(){finish();}
 @Override protected void onDestroy(){if(web!=null){web.removeJavascriptInterface("NepalFlightAndroid");web.destroy();web=null;}super.onDestroy();}
}


