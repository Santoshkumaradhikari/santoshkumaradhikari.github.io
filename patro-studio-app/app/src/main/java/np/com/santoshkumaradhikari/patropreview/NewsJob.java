package np.com.santoshkumaradhikari.patropreview;
import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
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

/** Best-effort Android background polling, plus a durable local alert queue. */
public final class NewsJob extends JobService {
 static final String CHANNEL="patro_news", QUEUE="pending_v2", SEEN="seen_v2";
 static final int PERIODIC=7415, FIRST=7416, DRAIN=7417;
 private final Map<Integer,AtomicBoolean> running=new ConcurrentHashMap<>();
 static boolean permitted(Context c){NotificationManager manager=c.getSystemService(NotificationManager.class);NotificationChannel channel=manager.getNotificationChannel(CHANNEL);return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&manager.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);}
 static void channel(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"Patro news alerts",NotificationManager.IMPORTANCE_DEFAULT));}
 static void schedule(Context c,boolean now){
  JobScheduler j=c.getSystemService(JobScheduler.class);
  if(j.getPendingJob(PERIODIC)==null)j.schedule(new JobInfo.Builder(PERIODIC,new ComponentName(c,NewsJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60_000L).setPersisted(true).build());
  if(now&&j.getPendingJob(FIRST)==null)j.schedule(new JobInfo.Builder(FIRST,new ComponentName(c,NewsJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(1000).build());
 }
 static void cancel(Context c){JobScheduler j=c.getSystemService(JobScheduler.class);j.cancel(PERIODIC);j.cancel(FIRST);j.cancel(DRAIN);}
 private void scheduleDrain(){
  synchronized(NewsConfig.LOCK){
   SharedPreferences p=getSharedPreferences(NewsConfig.PREF,MODE_PRIVATE);
   if("off".equals(p.getString("mode","off"))||!permitted(this)||read(p).pending.isEmpty())return;
   JobScheduler j=getSystemService(JobScheduler.class);
   if(j.getPendingJob(DRAIN)==null)j.schedule(new JobInfo.Builder(DRAIN,new ComponentName(this,NewsJob.class)).setMinimumLatency(30_000L).setPersisted(true).build());
  }
 }
 @Override public boolean onStartJob(JobParameters params){
  AtomicBoolean active=new AtomicBoolean(true);running.put(params.getJobId(),active);
  new Thread(()->{boolean retry=false;try{if(params.getJobId()!=DRAIN)check(active);else drain(active);}catch(Exception e){retry=params.getJobId()!=PERIODIC;}
   finally{if(running.remove(params.getJobId(),active)&&active.get()){jobFinished(params,retry);scheduleDrain();}}},"patro-news-check").start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){AtomicBoolean a=running.remove(p.getJobId());if(a!=null)a.set(false);return true;}
 private JSONObject download() throws Exception {return NativeNewsFeed.refresh(this);}
 static AlertQueue.Article article(JSONObject a){return new AlertQueue.Article(a.optString("id"),a.optString("source"),a.optString("category","general"),a.optString("title"));}
 static AlertQueue read(SharedPreferences p){
  List<String> seen=new ArrayList<>();List<AlertQueue.Article> pending=new ArrayList<>();
  if(!p.contains(SEEN))seen.addAll(p.getStringSet("seen",Collections.emptySet()));
  try{JSONArray ids=new JSONArray(p.getString(SEEN,"[]"));for(int i=0;i<ids.length()&&i<AlertQueue.MAX_SEEN;i++)seen.add(ids.optString(i));}catch(JSONException ignored){}
  try{JSONArray a=new JSONArray(p.getString(QUEUE,"[]"));for(int i=0;i<a.length()&&i<AlertQueue.MAX_PENDING;i++){JSONObject x=a.optJSONObject(i);if(x!=null)pending.add(article(x));}}catch(JSONException ignored){}
  AlertQueue q=new AlertQueue(p.getBoolean("baseline",false),seen,pending);q.deferred=p.getInt("deferred",0);return q;
 }
 private static boolean persist(SharedPreferences p,AlertQueue q){
  try{JSONArray a=new JSONArray();for(AlertQueue.Article x:q.pending.values())a.put(new JSONObject().put("id",x.id).put("source",x.source).put("category",x.category).put("title",x.title));
   return p.edit().putBoolean("baseline",q.baseline).putString(SEEN,new JSONArray(q.seen).toString()).putString(QUEUE,a.toString()).putInt("deferred",q.deferred).commit();
  }catch(JSONException e){return false;}
 }
 private void check(AtomicBoolean active)throws Exception{
  SharedPreferences p=getSharedPreferences(NewsConfig.PREF,MODE_PRIVATE);
  if("off".equals(p.getString("mode","off"))||!permitted(this))return;
  // Existing notices must survive a stale or unavailable feed.
  try{
   JSONObject root=download();if(root.optInt("schema")!=1)throw new IOException("Invalid feed");
   long update=Instant.parse(root.getString("updatedAt")).toEpochMilli(),now=System.currentTimeMillis();
   boolean fresh=update<=now+1_200_000&&now-update<=45*60_000L;
   Set<String> healthy=new HashSet<>();JSONArray status=root.getJSONArray("sources");
   for(int i=0;i<status.length();i++){JSONObject s=status.getJSONObject(i);if("ok".equals(s.optString("state")))healthy.add(s.optString("id"));}
   JSONArray items=root.getJSONArray("items");if(items.length()>2000)throw new IOException("Feed limit");
   List<AlertQueue.Article> rows=new ArrayList<>();for(int i=0;i<items.length();i++){JSONObject a=items.optJSONObject(i);if(a!=null)rows.add(article(a));}
   synchronized(NewsConfig.LOCK){
    if(!active.get()||!permitted(this)||"off".equals(p.getString("mode","off")))return;
    AlertQueue q=read(p);
    Set<String> src=new HashSet<>(p.getStringSet("sources",NewsConfig.all(NewsConfig.SOURCE_IDS))),cats=new HashSet<>(p.getStringSet("categories",NewsConfig.all(NewsConfig.CAT_IDS)));
    // Not seen until either nonmatching, baseline or safely queued in the same transaction.
    q.ingest(rows,healthy,src,cats,fresh);
    if(fresh&&!healthy.isEmpty()&&!persist(p,q))throw new IOException("Queue write failed");
    p.edit().putLong("lastFeed",update).putString("health",fresh?(healthy.size()+"/20 feeds responding"):"Waiting for fresh feed").putLong("lastAttempt",now).apply();
    if(fresh&&!healthy.isEmpty())p.edit().putLong("last",now).apply();
   }
  }catch(Exception e){p.edit().putString("health","Feed unavailable; queued alerts retained").putLong("lastAttempt",System.currentTimeMillis()).apply();}
  drain(active);
 }
 private void drain(AtomicBoolean active){
  SharedPreferences p=getSharedPreferences(NewsConfig.PREF,MODE_PRIVATE);
  synchronized(NewsConfig.LOCK){
   if(!active.get()||!permitted(this))return;String mode=p.getString("mode","off");if("off".equals(mode))return;
   AlertQueue q=read(p);if(q.pending.isEmpty())return;
   Set<String> src=p.getStringSet("sources",NewsConfig.all(NewsConfig.SOURCE_IDS)),cats=p.getStringSet("categories",NewsConfig.all(NewsConfig.CAT_IDS));
   // Discard explicitly deselected topics, never mark a failed dispatch as delivered.
   q.pending.values().removeIf(a->!NewsConfig.matches(a.source,a.category,src,cats));
   if(!persist(p,q)||q.pending.isEmpty())return;
   boolean summary="summary".equals(mode);List<AlertQueue.Article> batch=q.next(summary);
   if(summary){
    if(active.get()&&post("Patro · "+batch.size()+" new headlines",batch.get(0).title,null)){q.acknowledged(batch);persist(p,q);}
   }else for(AlertQueue.Article a:batch){
    if(!active.get()||!permitted(this)||!post(NewsConfig.name(a.source),a.title,a.id))break;
    q.acknowledged(Collections.singletonList(a));if(!persist(p,q))break;
   }
  }
 }
 @android.annotation.SuppressLint("MissingPermission")
 private boolean post(String title,String body,String story){
  try{if(!permitted(this))return false;channel(this);String tag=NewsConfig.id(story)?"patro-"+story:"patro-summary";
   Intent i=new Intent(this,MainActivity.class).setData(Uri.parse("patro://news/"+tag)).putExtra("news",true);if(NewsConfig.id(story))i.putExtra("story",story);
   PendingIntent pi=PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_news).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).setOnlyAlertOnce(true).build();
   getSystemService(NotificationManager.class).notify(tag,2041,n);return true;
  }catch(RuntimeException ignored){return false;}
 }
}
