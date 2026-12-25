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
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
 private static final String START="file:///android_asset/index.html", CHANNEL="local_quote_matches";
 private WebView web; private String exportPayload; private long lastAlert;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  FrameLayout root=new FrameLayout(this);root.setBackgroundColor(0xff102d49);
  root.setOnApplyWindowInsetsListener((view,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets p=insets.getInsets(WindowInsets.Type.systemBars());view.setPadding(p.left,p.top,p.right,p.bottom);}else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
  web=new WebView(this);root.addView(web,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
  android.webkit.WebSettings settings=web.getSettings();
  settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);settings.setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setJavaScriptCanOpenWindowsAutomatically(false);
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
  @JavascriptInterface public void copySearch(String value){if(value==null||value.length()>500)return;runOnUiThread(()->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm!=null){cm.setPrimaryClip(android.content.ClipData.newPlainText("Flight search",value));Toast.makeText(MainActivity.this,"Search copied",Toast.LENGTH_SHORT).show();}});}
  @JavascriptInterface public void openProvider(String url){if(url!=null&&safe(url))runOnUiThread(()->open(url));}
  @JavascriptInterface public void requestAlerts(){runOnUiThread(()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},31);else Toast.makeText(MainActivity.this,"Local quote match notifications enabled if permitted by Android",Toast.LENGTH_LONG).show();});}
  @JavascriptInterface public void notifyMatch(String title,String body){if(title==null||body==null||title.length()>100||body.length()>260)return;runOnUiThread(()->postAlert(title,body));}
  @JavascriptInterface public void exportRecords(String json){if(json==null||json.length()>1000000)return;runOnUiThread(()->{exportPayload=json;Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"flight-finder-records.json");try{startActivityForResult(intent,32);}catch(ActivityNotFoundException e){exportPayload=null;Toast.makeText(MainActivity.this,"No document picker available",Toast.LENGTH_SHORT).show();}});}
 }
 @android.annotation.SuppressLint("MissingPermission")
 private void postAlert(String title,String body){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;NotificationManager mgr=getSystemService(NotificationManager.class);long now=android.os.SystemClock.elapsedRealtime();if(mgr==null||!mgr.areNotificationsEnabled()||(lastAlert>0&&now-lastAlert<1500))return;lastAlert=now;PendingIntent tap=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);mgr.notify((int)(System.currentTimeMillis()&0x7fffffff),new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(tap).setAutoCancel(true).build());}
 @Override protected void onActivityResult(int request,int result,Intent intent){super.onActivityResult(request,result,intent);if(request!=32)return;String payload=exportPayload;exportPayload=null;if(result!=RESULT_OK||intent==null||intent.getData()==null||payload==null)return;try(OutputStream out=getContentResolver().openOutputStream(intent.getData(),"w")){if(out==null)throw new java.io.IOException("No output");out.write(payload.getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Records exported",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Export failed",Toast.LENGTH_SHORT).show();}}
 @Override public void onBackPressed(){finish();}
 @Override protected void onDestroy(){if(web!=null){web.removeJavascriptInterface("NepalFlightAndroid");web.destroy();web=null;}super.onDestroy();}
}
