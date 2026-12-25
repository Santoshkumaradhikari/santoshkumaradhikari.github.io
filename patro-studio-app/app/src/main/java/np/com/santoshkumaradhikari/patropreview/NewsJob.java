package np.com.santoshkumaradhikari.patropreview;
import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Android-controlled, periodic background checking. Never an instant-push guarantee. */
public final class NewsJob extends JobService {
 static final String CHANNEL="patro_news";
 static final int PERIODIC=7415, FIRST=7416;
 private final Map<Integer,AtomicBoolean> running=new ConcurrentHashMap<>();
 static boolean permitted(Context c){NotificationManager manager=c.getSystemService(NotificationManager.class);NotificationChannel channel=manager.getNotificationChannel(CHANNEL);return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&manager.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);}
 static void channel(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"Patro news alerts",NotificationManager.IMPORTANCE_DEFAULT));}
 static void schedule(Context c,boolean now){JobScheduler j=c.getSystemService(JobScheduler.class);j.schedule(new JobInfo.Builder(PERIODIC,new ComponentName(c,NewsJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60_000L).setPersisted(true).build());if(now)j.schedule(new JobInfo.Builder(FIRST,new ComponentName(c,NewsJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(1000).build());}
 static void cancel(Context c){JobScheduler j=c.getSystemService(JobScheduler.class);j.cancel(PERIODIC);j.cancel(FIRST);}
 @Override public boolean onStartJob(JobParameters params){
  AtomicBoolean active=new AtomicBoolean(true);running.put(params.getJobId(),active);new Thread(()->{boolean retry=false;try{check(active);}catch(Exception e){retry=true;}finally{if(running.remove(params.getJobId(),active)&&active.get())jobFinished(params,retry);}},"patro-news-check").start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){AtomicBoolean a=running.remove(p.getJobId());if(a!=null)a.set(false);return true;}
 private JSONObject download() throws Exception {
  HttpsURLConnection c=(HttpsURLConnection)new URL(NewsConfig.DATA).openConnection();c.setConnectTimeout(12_000);c.setReadTimeout(18_000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","PatroStudio/0.1");
  try{if(c.getResponseCode()!=200)throw new IOException("No feed");try(InputStream in=c.getInputStream()){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>1_000_000)throw new IOException("Feed too large");b.write(buf,0,n);}return new JSONObject(b.toString(StandardCharsets.UTF_8.name()));}}finally{c.disconnect();}
 }
 private void check(AtomicBoolean active)throws Exception {
  SharedPreferences p=getSharedPreferences(NewsConfig.PREF,MODE_PRIVATE);if("off".equals(p.getString("mode","off"))||!permitted(this))return;
  JSONObject root=download();if(root.optInt("schema")!=1)return;
  long update=Instant.parse(root.getString("updatedAt")).toEpochMilli(), now=System.currentTimeMillis();
  if(update>now+1_200_000||now-update>45*60_000L)return;
  Set<String> currentSources=new HashSet<>();JSONArray status=root.getJSONArray("sources");for(int i=0;i<status.length();i++){JSONObject s=status.getJSONObject(i);if("ok".equals(s.optString("state")))currentSources.add(s.optString("id"));}
  JSONArray items=root.getJSONArray("items");if(items.length()>2000)return;
  synchronized(NewsConfig.LOCK){
   if(!active.get()||!permitted(this))return;
   String mode=p.getString("mode","off");if("off".equals(mode))return;
   Set<String> src=new HashSet<>(p.getStringSet("sources",NewsConfig.all(NewsConfig.SOURCE_IDS))),cats=new HashSet<>(p.getStringSet("categories",NewsConfig.all(NewsConfig.CAT_IDS)));
   Set<String> old=new HashSet<>(p.getStringSet("seen",Collections.emptySet()));boolean init=p.getBoolean("baseline",false);
   List<String> ids=new ArrayList<>();List<JSONObject> alert=new ArrayList<>();Set<String> local=new HashSet<>();
   for(int i=0;i<items.length();i++){JSONObject a=items.getJSONObject(i);String id=a.optString("id"),s=a.optString("source"),cat=a.optString("category"),title=a.optString("title");
    if(!NewsConfig.id(id)||!local.add(id)||title.isEmpty()||title.length()>220||!NewsConfig.all(NewsConfig.SOURCE_IDS).contains(s))continue;
    ids.add(id);if(init&&!old.contains(id)&&currentSources.contains(s)&&NewsConfig.matches(s,cat,src,cats))alert.add(a);
   }
   if(ids.isEmpty())return;
   // Baseline on first collection and on changed subscriptions; no old-news flood.
   p.edit().putBoolean("baseline",true).putStringSet("seen",NewsConfig.remember(ids,old)).putLong("last",now).commit();
   if(!active.get()||alert.isEmpty())return;
   channel(this);if("each".equals(mode)){for(int i=0;i<Math.min(5,alert.size());i++){JSONObject a=alert.get(i);post(NewsConfig.name(a.optString("source")),a.optString("title"),a.optString("id"),a.optString("id").hashCode());}if(alert.size()>5)post("Patro · more headlines",(alert.size()-5)+" additional matching news items.",null,2042);}
   else post("Patro · "+alert.size()+" new headline"+(alert.size()==1?"":"s"),alert.get(0).optString("title"),null,2041);
  }
 }
 @android.annotation.SuppressLint("MissingPermission")
 private void post(String title,String body,String story,int key){try{if(!permitted(this))return;Intent i=new Intent(this,MainActivity.class).putExtra("news",true);if(NewsConfig.id(story))i.putExtra("story",story);PendingIntent pi=PendingIntent.getActivity(this,key,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_news).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).setOnlyAlertOnce(true).build();getSystemService(NotificationManager.class).notify(key,n);}catch(RuntimeException ignored){}}
}
