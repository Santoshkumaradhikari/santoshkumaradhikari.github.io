package np.com.santoshkumaradhikari.flights;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class FareWatchJob extends JobService {
 private static final int JOB=8019, NOW=8020;private static final String CHANNEL="cached_fare_watch", PREF="fare_watch", DATA="https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/flight-fares-data/latest.json";
 private volatile JobParameters active;
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,MODE_PRIVATE);}
 static String watch(Context c){return prefs(c).getString("watch","");}
 static String status(Context c){return prefs(c).getString("status","Not enabled");}
 static boolean configure(Context c,String raw){
  try{JSONObject w=new JSONObject(raw);String o=w.getString("origin"),d=w.getString("dest"),out=w.getString("depart"),back=w.getString("back"),market=w.getString("market");int flex=w.getInt("flex"),stops=w.getInt("stops"),minutes=w.getInt("minutes");double cap=w.getDouble("cap");
   if(!("default".equals(market)||"us".equals(market))||!FareWatchRules.valid(o,d,out,back,flex,stops,minutes,cap,LocalDate.now(ZoneOffset.UTC)))return false;
   JSONObject safe=new JSONObject().put("origin",o).put("dest",d).put("depart",out).put("back",back).put("market",market).put("flex",flex).put("stops",stops).put("minutes",minutes).put("cap",cap);
   prefs(c).edit().putString("watch",safe.toString()).remove("alerted").putString("status","Waiting for next cached fare check").apply();
   JobScheduler js=c.getSystemService(JobScheduler.class);if(js==null)return false;ComponentName component=new ComponentName(c,FareWatchJob.class);
   int periodic=js.schedule(new JobInfo.Builder(JOB,component).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6*60*60*1000L).setPersisted(true).build());
   if(periodic!=JobScheduler.RESULT_SUCCESS){disable(c);return false;}
   js.schedule(new JobInfo.Builder(NOW,component).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(1000).build());return true;
  }catch(Exception e){disable(c);return false;}
 }
 static void disable(Context c){JobScheduler js=c.getSystemService(JobScheduler.class);if(js!=null){js.cancel(JOB);js.cancel(NOW);}prefs(c).edit().clear().apply();}
 @Override public synchronized boolean onStartJob(JobParameters j){if(active!=null)return false;active=j;new Thread(()->{try{check(j);}finally{finish(j);}},"cached-fare-watch").start();return true;}
 private synchronized void finish(JobParameters j){if(active==j){active=null;jobFinished(j,false);}}
 @Override public synchronized boolean onStopJob(JobParameters j){if(active==j)active=null;return true;}
 private void state(JobParameters j,String config,String msg){if(active==j&&config.equals(watch(this)))prefs(this).edit().putString("status",msg).apply();}
 private void check(JobParameters j){String config=watch(this);if(config.isEmpty())return;try{
  JSONObject w=new JSONObject(config);String o=w.getString("origin"),d=w.getString("dest"),out=w.getString("depart"),back=w.getString("back"),market=w.getString("market");int flex=w.getInt("flex"),stops=w.getInt("stops"),minutes=w.getInt("minutes");double cap=w.getDouble("cap");LocalDate today=LocalDate.now(ZoneOffset.UTC);
  if(!FareWatchRules.valid(o,d,out,back,flex,stops,minutes,cap,today)){state(j,config,"Watch expired or invalid. Set a new journey.");return;}
  HttpsURLConnection c=(HttpsURLConnection)new URL(DATA).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");String body;
  try{if(c.getResponseCode()!=200)throw new java.io.IOException("Feed unavailable");try(InputStream in=c.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(buf.size()+n>2000000)throw new java.io.IOException("Feed too large");buf.write(b,0,n);}body=new String(buf.toByteArray(),StandardCharsets.UTF_8);}}finally{c.disconnect();}
  JSONObject data=new JSONObject(body);if(data.optInt("schema")!=1||!"cached".equals(data.optString("kind"))||!"GBP".equals(data.optString("currency"))||!FareWatchRules.fresh(data.optString("updatedAt"),System.currentTimeMillis())){state(j,config,"Latest feed unavailable or over 24 hours old. No alert sent.");return;}
  JSONArray offers=data.getJSONArray("offers");double best=Double.POSITIVE_INFINITY;String when="";
  for(int i=0;i<Math.min(3000,offers.length());i++){JSONObject f=offers.optJSONObject(i);if(f==null||!market.equals(f.optString("market","default")))continue;Object p=f.opt("p");if(!(p instanceof Number))continue;double price=((Number)p).doubleValue();String dep=f.optString("dep"),ret=f.isNull("ret")?"":f.optString("ret","");if(FareWatchRules.matches(o,d,out,back,flex,stops,minutes,cap,f.optString("o"),f.optString("d"),dep,ret,num(f,"s"),num(f,"sb"),num(f,"t"),num(f,"tb"),price,today)&&price<best){best=price;when=FareWatchRules.dep(dep).toString()+(ret.isEmpty()?"":" / "+FareWatchRules.dep(ret));}}
  if(!Double.isFinite(best)){state(j,config,"No recent cached fare meets your target. Check live prices anytime. Feed "+data.optString("updatedAt"));return;}
  String amount=String.format(java.util.Locale.UK,"£%.2f",best);
  state(j,config,"Cached match "+amount+" per adult · "+when+" · "+data.optString("updatedAt"));
  if(active!=j||!config.equals(watch(this)))return;
  double last=Double.longBitsToDouble(prefs(this).getLong("alerted",Double.doubleToLongBits(Double.POSITIVE_INFINITY)));
  if(best<last&&notifyFare(o+" → "+d+" "+amount,when+" · recently seen per adult, not live. Bags and protected connections unknown."))prefs(this).edit().putLong("alerted",Double.doubleToLongBits(best)).apply();
 }catch(Exception e){state(j,config,"Could not refresh cached fares. The next scheduled check can retry.");}}
 private static int num(JSONObject f,String k){Object v=f.opt(k);if(!(v instanceof Number))return -1;double x=((Number)v).doubleValue();return Double.isFinite(x)&&x>=0&&x<=6000&&Math.rint(x)==x?(int)x:-1;}
 @android.annotation.SuppressLint("MissingPermission") private boolean notifyFare(String title,String message){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;NotificationManager nm=getSystemService(NotificationManager.class);if(nm==null||!nm.areNotificationsEnabled())return false;nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Recently seen fare alerts",NotificationManager.IMPORTANCE_DEFAULT));if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)return false;PendingIntent tap=PendingIntent.getActivity(this,19,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);nm.notify(19,new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setAutoCancel(true).setContentIntent(tap).build());return true;}
}
