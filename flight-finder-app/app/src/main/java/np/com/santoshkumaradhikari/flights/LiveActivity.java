package np.com.santoshkumaradhikari.flights;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.*;
import android.widget.*;
import android.graphics.Color;

/** Displays a provider's own public webpage. No JS bridge, no app data access, no scraping. */
public final class LiveActivity extends Activity {
 private WebView browser;private TextView status,host;private ProgressBar progress;private String first;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @Override public void onCreate(Bundle state){super.onCreate(state);first=getIntent().getStringExtra("url");if(!LiveUrls.allowed(first)){finish();return;}
 LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff102d49);root.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(b.left,b.top,b.right,b.bottom);}else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
 TextView title=new TextView(this);title.setText("✈  Live flight search");title.setTextColor(Color.WHITE);title.setTextSize(20);title.setPadding(dp(12),dp(8),dp(12),0);root.addView(title);
 host=new TextView(this);host.setTextColor(0xffbfd8e5);host.setTextSize(13);host.setPadding(dp(12),0,dp(12),dp(5));root.addView(host);
 LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);root.addView(row);button(row,"← App",v->finish());button(row,"‹ Back",v->{if(browser.canGoBack())browser.goBack();else finish();});button(row,"↻ Retry",v->{status.setText("Loading live provider…");browser.reload();});button(row,"Browser ↗",v->external(current()));
 status=new TextView(this);status.setText("Live prices from the provider · check details before booking.");status.setTextColor(Color.WHITE);status.setTextSize(12);status.setPadding(dp(12),dp(4),dp(12),dp(5));root.addView(status);progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(3)));
 browser=new WebView(this);root.addView(browser,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);WebSettings w=browser.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setAllowFileAccessFromFileURLs(false);w.setAllowUniversalAccessFromFileURLs(false);w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);w.setJavaScriptCanOpenWindowsAutomatically(false);w.setSupportMultipleWindows(false);w.setSafeBrowsingEnabled(true);w.setGeolocationEnabled(false);w.setSaveFormData(false);CookieManager.getInstance().setAcceptThirdPartyCookies(browser,false);WebView.setWebContentsDebuggingEnabled(false);
 browser.setWebChromeClient(new WebChromeClient(){@Override public void onProgressChanged(WebView v,int p){progress.setProgress(p);progress.setVisibility(p==100?View.GONE:View.VISIBLE);}@Override public void onPermissionRequest(PermissionRequest p){p.deny();}@Override public boolean onShowFileChooser(WebView v,android.webkit.ValueCallback<Uri[]> cb,FileChooserParams fp){cb.onReceiveValue(null);return true;}});
 browser.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){String u=r.getUrl().toString();if(!r.isForMainFrame())return !"https".equalsIgnoreCase(r.getUrl().getScheme());if(LiveUrls.allowed(u))return false;if(r.hasGesture()&&LiveUrls.externalHttps(u)){new AlertDialog.Builder(LiveActivity.this).setTitle("Open outside Flight Finder?").setMessage("Continue to "+r.getUrl().getHost()+" in your normal browser for sign-in, booking, or payment.").setNegativeButton("Cancel",null).setPositiveButton("Open",(d,k)->external(u)).show();}else status.setText("Provider redirected outside supported pages. Use Browser ↗ to continue.");return true;}
 @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(!LiveUrls.allowed(url)){v.stopLoading();status.setText("Unsupported page. Use Browser ↗ to continue.");return;}host.setText(Uri.parse(url).getHost()+" · Provider website");status.setText("Loading live provider…");}
 @Override public void onPageFinished(WebView v,String url){if(LiveUrls.allowed(url)&&status.getText().toString().startsWith("Loading"))status.setText("Provider page · prices may change; verify checkout details.");}
 @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())status.setText("Provider did not load. Retry, choose another provider, or use Browser ↗.");}
 @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())status.setText("Provider returned HTTP "+e.getStatusCode()+". Try another provider or Browser ↗.");}
 @Override public void onReceivedSslError(WebView v,SslErrorHandler handler,android.net.http.SslError e){handler.cancel();status.setText("Secure connection failed; no exception made.");}
 });browser.setDownloadListener((u,ua,cd,mime,len)->status.setText("Downloads disabled in live search. Use your normal browser."));browser.loadUrl(first);
 }
 private void button(LinearLayout row,String s,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(12);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(2),0,dp(2),0);b.setOnClickListener(listener);row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));}
 private String current(){String url=browser==null?null:browser.getUrl();return LiveUrls.allowed(url)?url:first;}
 private void external(String u){if(!LiveUrls.externalHttps(u))return;try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}catch(Exception e){status.setText("No external browser available.");}}
 @Override public void onBackPressed(){if(browser!=null&&browser.canGoBack())browser.goBack();else finish();}
 @Override public void onDestroy(){if(browser!=null){browser.stopLoading();browser.destroy();browser=null;}super.onDestroy();}
}
