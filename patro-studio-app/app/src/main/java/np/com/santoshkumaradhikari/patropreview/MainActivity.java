package np.com.santoshkumaradhikari.patropreview;
import android.Manifest;import android.app.Activity;import android.content.*;import android.content.pm.PackageManager;import android.graphics.Color;import android.net.Uri;import android.os.Build;import android.os.Bundle;import android.webkit.*;import android.widget.*;import android.view.*;import java.util.*;

/** A separate Android preview; no JavaScript/native bridge and no account or location permissions. */
public final class MainActivity extends Activity{
 private static final String BASE="https://santoshkumaradhikari.com.np/patro/";
 private static final int NAVY=0xFF123144,RED=0xFFB72240,CREAM=0xFFF5F3EF;
 private LinearLayout root,body,nav;private WebView web;private boolean alerts;private String page="";private SharedPreferences prefs;private int dp(float x){return Math.round(getResources().getDisplayMetrics().density*x);}
 @Override protected void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences(NewsConfig.PREF,MODE_PRIVATE);NewsJob.channel(this);build();onLaunchIntent(getIntent());}
 private void build(){
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(CREAM);
  root.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(i.left,i.top,i.right,i.bottom);}else v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom());return insets;});
  TextView title=label("नेपाली पात्रो  ·  Patro Studio",20,Color.WHITE);title.setPadding(dp(16),dp(10),dp(16),dp(10));title.setBackgroundColor(NAVY);root.addView(title,new LinearLayout.LayoutParams(-1,-2));
  body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
  nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);nav.setBackgroundColor(NAVY);root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
  String[] names={"Calendar","Festivals","Culture","News","Alerts"};String[] paths={"","festivals/","culture/","news/","alerts"};
  for(int i=0;i<names.length;i++){final String target=paths[i];Button b=new Button(this);b.setText(names[i]);b.setAllCaps(false);b.setTextSize(11);b.setTextColor(Color.WHITE);b.setBackgroundColor(NAVY);b.setPadding(0,0,0,0);b.setMinimumWidth(0);b.setMinWidth(0);b.setOnClickListener(v->{if(target.equals("alerts"))showAlerts();else open(target);});nav.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));}
  web=new WebView(this);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){Uri u=req.getUrl();if(!req.isForMainFrame())return true;return route(u,req.hasGesture());}
    @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return route(Uri.parse(url),false);}
  });
  web.setWebChromeClient(new WebChromeClient());
  body.addView(web,new LinearLayout.LayoutParams(-1,-1));setContentView(root);root.requestApplyInsets();
 }
 private boolean route(Uri u,boolean gesture){if("https".equalsIgnoreCase(u.getScheme())&&"santoshkumaradhikari.com.np".equalsIgnoreCase(u.getHost())&&(u.getPath()!=null&&u.getPath().startsWith("/patro/")))return false;
  if(gesture&&"https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null){try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(RuntimeException ignored){}}
  return true;
 }
 private void onLaunchIntent(Intent i){if(i!=null&&i.getBooleanExtra("news",false)){String story=i.getStringExtra("story");open("news/"+(NewsConfig.id(story)?"?story="+story:""));}else open("");}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);onLaunchIntent(i);}
 private void open(String path){alerts=false;page=path;body.removeAllViews();if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);body.addView(web,new LinearLayout.LayoutParams(-1,-1));web.loadUrl(BASE+path);}
 private TextView label(String t,int size,int color){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);return v;}
 private void heading(LinearLayout box,String t){TextView h=label(t,19,NAVY);h.setTypeface(null,android.graphics.Typeface.BOLD);h.setPadding(0,dp(15),0,dp(5));box.addView(h);}
 private void showAlerts(){
  alerts=true;body.removeAllViews();ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(12),dp(16),dp(20));scroll.addView(box);body.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
  heading(box,"Background news alerts");box.addView(label("Choose categories and portals. Android checks the 20 publisher-feed editions about every 15 minutes when allowed; Doze, battery restrictions and publisher delays can postpone alerts. This is not instant push. Existing calendar app is unchanged. Choices stay on this phone.",14,Color.DKGRAY));
  long last=prefs.getLong("last",0);box.addView(label(last==0?"No successful check yet":"Last successful check: "+new java.text.SimpleDateFormat("dd MMM HH:mm",Locale.getDefault()).format(new Date(last)),13,Color.DKGRAY));
  RadioGroup modes=new RadioGroup(this);String[] m={"off","summary","each"},labels={"Off","Summary of matching headlines","Each new headline (5 max, then summary)"};for(int j=0;j<m.length;j++){RadioButton r=new RadioButton(this);r.setText(labels[j]);r.setId(600+j);modes.addView(r);if(m[j].equals(prefs.getString("mode","off")))modes.check(r.getId());}box.addView(modes);
  heading(box,"Alert categories");Set<String> selCats=new HashSet<>(prefs.getStringSet("categories",NewsConfig.all(NewsConfig.CAT_IDS)));Map<String,CheckBox> cats=checks(box,NewsConfig.CAT_IDS,NewsConfig.CAT_NAMES,selCats);
  heading(box,"Alert news portals");Set<String> selSources=new HashSet<>(prefs.getStringSet("sources",NewsConfig.all(NewsConfig.SOURCE_IDS)));Map<String,CheckBox> src=checks(box,NewsConfig.SOURCE_IDS,NewsConfig.SOURCE_NAMES,selSources);
  Button save=new Button(this);save.setText("Save alert preferences");save.setAllCaps(false);save.setTextColor(Color.WHITE);save.setBackgroundColor(RED);box.addView(save,new LinearLayout.LayoutParams(-1,dp(52)));
  save.setOnClickListener(v->{int j=modes.getCheckedRadioButtonId()-600;String mode=(j>=0&&j<3)?m[j]:"off";Set<String> sc=selected(cats),ss=selected(src);if(!"off".equals(mode)&&(sc.isEmpty()||ss.isEmpty())){Toast.makeText(this,"Select at least one category and portal.",Toast.LENGTH_LONG).show();return;}
   synchronized(NewsConfig.LOCK){prefs.edit().putString("mode",mode).putStringSet("categories",sc).putStringSet("sources",ss).putBoolean("baseline",false).apply();}
   if("off".equals(mode)){NewsJob.cancel(this);Toast.makeText(this,"News alerts off",Toast.LENGTH_SHORT).show();}
   else if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},42);
   else if(NewsJob.permitted(this)){NewsJob.schedule(this,true);Toast.makeText(this,"Saved. First check establishes baseline.",Toast.LENGTH_LONG).show();}
   else Toast.makeText(this,"Allow notifications in Android Settings.",Toast.LENGTH_LONG).show();});
  box.addView(label("For reading filters, open News → Personalise & alerts in the web page. These native preferences control background notifications only. They are not uploaded.",13,Color.DKGRAY));
 }
 private Map<String,CheckBox> checks(LinearLayout box,String[] ids,String[] names,Set<String> old){Map<String,CheckBox> out=new LinkedHashMap<>();LinearLayout bar=new LinearLayout(this);for(String name:new String[]{"All","None"}){Button b=new Button(this);b.setText(name);b.setOnClickListener(v->{for(CheckBox c:out.values())c.setChecked(name.equals("All"));});bar.addView(b,new LinearLayout.LayoutParams(0,dp(42),1));}box.addView(bar);for(int i=0;i<ids.length;i++){CheckBox c=new CheckBox(this);c.setText(names[i]);c.setChecked(old.contains(ids[i]));out.put(ids[i],c);box.addView(c);}return out;}
 private Set<String> selected(Map<String,CheckBox> map){Set<String> out=new HashSet<>();for(Map.Entry<String,CheckBox> e:map.entrySet())if(e.getValue().isChecked())out.add(e.getKey());return out;}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] a){super.onRequestPermissionsResult(r,p,a);if(r==42&&a.length>0&&a[0]==PackageManager.PERMISSION_GRANTED&&!"off".equals(prefs.getString("mode","off")))NewsJob.schedule(this,true);}
 @Override public void onBackPressed(){if(alerts){open("news/");return;}if(web.canGoBack())web.goBack();else super.onBackPressed();}
 @Override protected void onDestroy(){if(web!=null){web.stopLoading();web.destroy();}super.onDestroy();}
}
