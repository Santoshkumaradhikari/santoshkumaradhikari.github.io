package np.com.santoshkumaradhikari.patropreview;
import android.content.Context;
import android.net.Uri;
import android.util.AtomicFile;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
/** Shared collector first, bounded direct publisher fallback, private atomic cache. */
final class NativeNewsFeed {
 static final long FRESH=45*60_000L, FALLBACK_INTERVAL=15*60_000L;
 static final int MAX=2_000_000, HISTORY=85;
 private static final Object LOCK=new Object(), CACHE_LOCK=new Object();
 private static final ExecutorService ASYNC=Executors.newSingleThreadExecutor();
 private static final java.util.concurrent.atomic.AtomicBoolean scheduled=new java.util.concurrent.atomic.AtomicBoolean();
 private static long checked;
 static boolean isSharedFeed(Uri u){
  return u!=null&&"https".equals(u.getScheme())&&"raw.githubusercontent.com".equals(u.getHost())&&u.getPort()==-1&&u.getUserInfo()==null&&"/Santoshkumaradhikari/santoshkumaradhikari.github.io/patro-news-data/latest.json".equals(u.getPath());
 }
 static void refreshAsync(Context c){
  Context app=c.getApplicationContext();if(!scheduled.compareAndSet(false,true))return;
  ASYNC.execute(()->{try{refresh(app);}catch(Exception ignored){}finally{scheduled.set(false);}});
 }
 private static AtomicFile file(Context c){return new AtomicFile(new File(c.getFilesDir(),"patro-news-cache.json"));}
 static byte[] cachedBytes(Context c){synchronized(CACHE_LOCK){try(InputStream in=file(c).openRead()){return bytes(in,MAX);}catch(IOException e){return null;}}}
 static JSONObject cached(Context c){try{byte[] b=cachedBytes(c);return b==null?null:new JSONObject(new String(b,StandardCharsets.UTF_8));}catch(JSONException e){return null;}}
 private static void write(Context c,JSONObject root)throws IOException{
  byte[] data=root.toString().getBytes(StandardCharsets.UTF_8);if(data.length>MAX)throw new IOException("Cache size limit");
  synchronized(CACHE_LOCK){AtomicFile f=file(c);FileOutputStream out=f.startWrite();try{out.write(data);f.finishWrite(out);}catch(IOException e){f.failWrite(out);throw e;}}
 }
 private static byte[] bytes(InputStream in,int limit)throws IOException{
  ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>limit)throw new IOException("Response too large");b.write(buf,0,n);}return b.toByteArray();
 }
 private static String iso(long t){return Instant.ofEpochMilli(t).toString();}
 static long date(String t){try{return Instant.parse(t).toEpochMilli();}catch(RuntimeException e){return 0;}}
 static boolean recent(long t,long now){return t>0&&t<=now+1_200_000&&now-t<=FRESH;}
 private static byte[] get(String address,PublisherFeeds.Source source)throws IOException{
  String at=address;for(int hop=0;hop<4;hop++){URL u=new URL(at);if(!"https".equals(u.getProtocol())||(source!=null&&!PublisherFeeds.theirs(at,source))||(source==null&&!isSharedFeed(Uri.parse(at))))throw new IOException("Unapproved source");
   HttpsURLConnection c=(HttpsURLConnection)u.openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(5500);c.setReadTimeout(8000);c.setUseCaches(false);c.setRequestProperty("User-Agent","NepalPatro/0.2 (+https://santoshkumaradhikari.com.np/patro/news/)");c.setRequestProperty("Accept",source==null?"application/json":"application/rss+xml, application/atom+xml, application/xml");
    int status=c.getResponseCode();if(status>=300&&status<400){String next=c.getHeaderField("Location");if(next==null||source==null)throw new IOException("Redirect refused");at=new URL(u,next).toString();continue;}
    if(status!=200)throw new IOException("Publisher unavailable: "+status);try(InputStream in=c.getInputStream()){return bytes(in,source==null?MAX:PublisherFeeds.MAX_BYTES);}
   }finally{c.disconnect();}
  }throw new IOException("Too many redirects");
 }
 private static JSONObject shared()throws Exception{
  JSONObject j=new JSONObject(new String(get(NewsConfig.DATA+"?t="+System.currentTimeMillis()/60_000L,null),StandardCharsets.UTF_8));
  if(j.optInt("schema")!=1||j.optJSONArray("items")==null||j.optJSONArray("sources")==null||j.getJSONArray("items").length()>2000)throw new IOException("Invalid shared feed");
  return j;
 }
 static String identity(String source,String url){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest((source+"|"+url).getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(int i=0;i<12;i++)out.append(String.format(Locale.ROOT,"%02x",digest[i]&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 private static Map<String,JSONObject> states(JSONObject root){Map<String,JSONObject> out=new HashMap<>();if(root!=null){JSONArray a=root.optJSONArray("sources");if(a!=null)for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&PublisherFeeds.source(o.optString("id"))!=null)out.put(o.optString("id"),o);}}return out;}
 private static void merge(JSONObject root,Map<String,LinkedHashMap<String,JSONObject>> rows,long now){
  if(root==null)return;JSONArray a=root.optJSONArray("items");if(a==null)return;
  for(int i=0;i<Math.min(2000,a.length());i++)try{JSONObject o=a.optJSONObject(i);if(o==null)continue;PublisherFeeds.Source s=PublisherFeeds.source(o.optString("source"));if(s==null)continue;String url=PublisherFeeds.safe(o.optString("url"),s),title=o.optString("title"),id=o.optString("id");long first=date(o.optString("firstSeen"));
   if(url==null||title.isEmpty()||title.length()>220||!NewsConfig.id(id)||first<now-PublisherFeeds.AGE||first>now+1_200_000)continue;
   LinkedHashMap<String,JSONObject> map=rows.computeIfAbsent(s.id,k->new LinkedHashMap<>());JSONObject prior=map.get(url);JSONObject copy=new JSONObject(o.toString());copy.put("url",url);
   // Keep identity and first observation across publisher fallback and server recovery.
   if(prior!=null){copy.put("id",prior.optString("id",id));copy.put("firstSeen",iso(Math.min(first,date(prior.optString("firstSeen")))));}
   map.put(url,copy);
  }catch(JSONException ignored){}
 }
 static JSONObject refresh(Context c)throws Exception{
  synchronized(LOCK){long now=System.currentTimeMillis();JSONObject old=cached(c);if(old!=null&&now-checked>=0&&now-checked<45_000L)return old;checked=now;
   JSONObject server=null;try{server=shared();if(date(server.optString("updatedAt"))>now+1_200_000)server=null;}catch(Exception ignored){}
   Map<String,LinkedHashMap<String,JSONObject>> rows=new HashMap<>();merge(old,rows,now);merge(server,rows,now);
   Map<String,JSONObject> last=states(old),up=states(server);
   ExecutorService pool=Executors.newFixedThreadPool(6);Map<String,Future<List<PublisherFeeds.Story>>> calls=new LinkedHashMap<>();
   android.content.SharedPreferences throttle=c.getSharedPreferences("news_fallback",Context.MODE_PRIVATE);
   try{
    for(PublisherFeeds.Source s:PublisherFeeds.SOURCES){
     JSONObject incoming=up.get(s.id),prior=last.get(s.id);
     if(incoming!=null&&(prior==null||date(incoming.optString("lastSuccess"))>=date(prior.optString("lastSuccess"))))last.put(s.id,incoming);
     JSONObject status=last.get(s.id);long success=status==null?0:date(status.optString("lastSuccess"));long tried=throttle.getLong(s.id,0);
     if(status!=null&&"ok".equals(status.optString("state"))&&recent(success,now)&&now-success<20*60_000L)continue;
     if(tried>0&&now>=tried&&now-tried<FALLBACK_INTERVAL)continue;
     throttle.edit().putLong(s.id,now).apply();
     calls.put(s.id,pool.submit(()->PublisherFeeds.rss(get(s.feed,s),s,now,Collections.emptyMap())));
    }
    long deadline=android.os.SystemClock.elapsedRealtime()+27_000L;
    for(PublisherFeeds.Source s:PublisherFeeds.SOURCES){Future<List<PublisherFeeds.Story>> f=calls.get(s.id);if(f==null)continue;
     try{List<PublisherFeeds.Story> got=f.get(Math.max(1,deadline-android.os.SystemClock.elapsedRealtime()),TimeUnit.MILLISECONDS);if(got.isEmpty())continue;
      LinkedHashMap<String,JSONObject> map=rows.computeIfAbsent(s.id,k->new LinkedHashMap<>());
      for(PublisherFeeds.Story a:got){JSONObject before=map.get(a.url);String id=before==null?identity(s.id,a.url):before.optString("id");String first=before==null?iso(now):before.optString("firstSeen");map.put(a.url,new JSONObject().put("id",id).put("source",s.id).put("title",a.title).put("url",a.url).put("lang",s.lang).put("category",a.topic).put("published",a.dated?iso(a.time):JSONObject.NULL).put("firstSeen",first));}
      last.put(s.id,new JSONObject().put("id",s.id).put("state","ok").put("checkedAt",iso(now)).put("lastSuccess",iso(now)).put("delivery","direct"));
     }catch(Exception e){f.cancel(true);}
    }
   }finally{pool.shutdownNow();}
   JSONArray statuses=new JSONArray();List<JSONObject> all=new ArrayList<>();long newest=0;
   for(PublisherFeeds.Source s:PublisherFeeds.SOURCES){JSONObject state=last.get(s.id);long success=state==null?0:date(state.optString("lastSuccess"));newest=Math.max(newest,success);
    List<JSONObject> history=new ArrayList<>(rows.getOrDefault(s.id,new LinkedHashMap<>()).values());history.sort((a,b)->Long.compare(date(b.optString("firstSeen")),date(a.optString("firstSeen"))));if(history.size()>HISTORY)history=history.subList(0,HISTORY);all.addAll(history);
    boolean good=state!=null&&"ok".equals(state.optString("state"))&&recent(success,now);
    statuses.put(new JSONObject().put("id",s.id).put("state",good?"ok":history.isEmpty()?"unavailable":"stale").put("lastSuccess",success==0?JSONObject.NULL:iso(success)).put("checkedAt",iso(now)).put("count",history.size()).put("delivery",state==null?"none":state.optString("delivery","shared")));
   }
   all.sort((a,b)->Long.compare(Math.max(date(b.optString("published")),date(b.optString("firstSeen"))),Math.max(date(a.optString("published")),date(a.optString("firstSeen")))));
   JSONObject result=new JSONObject().put("schema",1).put("updatedAt",iso(newest)).put("sources",statuses).put("items",new JSONArray(all));
   if(newest==0&&old!=null)return old;if(newest==0)throw new IOException("No source available");write(c,result);return result;
  }
 }
 private NativeNewsFeed(){}
}
