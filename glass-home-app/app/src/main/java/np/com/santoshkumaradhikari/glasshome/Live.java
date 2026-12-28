package np.com.santoshkumaradhikari.glasshome;

import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** The only part of Glass Home that uses the internet, and only after the owner turns it on: headlines and Nepal Rastra Bank's exchange rates. It sends nothing about the owner or the phone. */
final class Live {
    /** Headlines the owner's website has already collected from the publishers. */
    private static final String COLLECTED="https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/patro-news-data/latest.json",
        RATES="https://santoshkumaradhikari.com.np/patro/forex.json",AGENT="GlassHome/1 (+https://santoshkumaradhikari.com.np/patro/news/)";
    static final String[] PACES={"Every 20 minutes","Every hour","Only when I tap"};
    private static final long[] GAPS={20*60_000L,60*60_000L,Long.MAX_VALUE};
    static final class Rate{final String iso,name;final int unit;final double buy,sell,before;Rate(String i,String n,int u,double b,double s,double p){iso=i;name=n;unit=u;buy=b;sell=s;before=p;}}

    private final HomeActivity h;private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService pool=Executors.newFixedThreadPool(5);
    volatile List<Feeds.Story> stories=Collections.emptyList();volatile List<Rate> rates=Collections.emptyList();
    volatile String ratesDay="",trouble="";volatile long storiesAt,ratesAt;volatile boolean busy;volatile int version;
    Live(HomeActivity h){this.h=h;run(this::recall);}
    void run(Runnable r){try{pool.execute(r);}catch(RejectedExecutionException ignored){}}
    void end(){pool.shutdownNow();ui.removeCallbacksAndMessages(null);}
    boolean on(){return h.prefs.getBoolean("live",false);}
    int pace(){return Math.max(0,Math.min(PACES.length-1,h.prefs.getInt("livePace",0)));}

    /** Called when Glass Home comes into view and once a minute while it stays there. */
    void tick(){
        if(!on()||busy||!h.board.uses("news")&&!h.board.uses("rates"))return;
        long gap=GAPS[pace()],since=System.currentTimeMillis()-h.prefs.getLong("liveTried",0);if(gap==Long.MAX_VALUE||since>=0&&since<gap)return;
        refresh();
    }
    void refresh(){
        if(!on()||busy)return;busy=true;h.prefs.edit().putLong("liveTried",System.currentTimeMillis()).apply();h.board.cards.paint();run(this::work);
    }
    private void tell(){version++;ui.post(()->{if(!h.isDestroyed()){h.board.cards.arrived();h.boardsChanged();}});}
    private void work(){
        boolean any=false;
        try{
            long now=System.currentTimeMillis(),made=0;
            try{
                JSONObject in=new JSONObject(new String(get(COLLECTED,null),StandardCharsets.UTF_8));List<Feeds.Story> got=new ArrayList<>();made=time(in.optString("updatedAt"));
                JSONArray items=in.getJSONArray("items");
                for(int i=0;i<items.length()&&i<1200;i++){Feeds.Story s=story(items.optJSONObject(i),now);if(s!=null)got.add(s);}
                if(!got.isEmpty()){stories=Feeds.merge(now,stories,got);storiesAt=Math.max(storiesAt,made);any=true;tell();}
            }catch(IOException|JSONException|RuntimeException ignored){}
            // The website's list can be hours old. Then the publishers are asked directly, so the news is live either way.
            if(now-made>40*60_000L){
                // Known by now from the website's list too, so a headline without a time keeps the time it was first seen.
                Map<String,Feeds.Story> known=new HashMap<>();for(Feeds.Story s:stories)known.put(s.url,s);
                Set<String> off=new HashSet<>(h.saved("newsOff"));int lang=h.prefs.getInt("newsLang",0);List<Future<List<Feeds.Story>>> asked=new ArrayList<>();
                for(Feeds.Source s:Feeds.SOURCES)if(!off.contains(s.id)&&(lang==0||s.lang.equals(lang==1?"ne":"en")))asked.add(pool.submit(()->Feeds.rss(get(s.feed,s),s,now,known)));
                List<Feeds.Story> got=new ArrayList<>();long until=SystemClock.elapsedRealtime()+40_000;int good=0;
                for(Future<List<Feeds.Story>> f:asked)try{List<Feeds.Story> l=f.get(Math.max(1,until-SystemClock.elapsedRealtime()),TimeUnit.MILLISECONDS);if(!l.isEmpty()){got.addAll(l);good++;}}catch(ExecutionException|TimeoutException e){f.cancel(true);}
                if(good>0){stories=Feeds.merge(now,stories,got);storiesAt=now;any=true;}
            }
            if(any)keep("news",newsJson());
            if(now-ratesAt>2*3600_000L)try{byte[] b=get(RATES,null);if(readRates(new String(b,StandardCharsets.UTF_8))){ratesAt=now;any=true;keep("rates",new String(b,StandardCharsets.UTF_8));}}catch(IOException|JSONException|RuntimeException ignored){}
            trouble=any?"":"Could not get online. Showing what was saved.";
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        finally{busy=false;tell();}
    }
    /** Downloads a small file over a secure connection. A publisher's feed may only lead to that publisher's own site. */
    private static byte[] get(String from,Feeds.Source theirs) throws IOException{
        String at=from;
        for(int hop=0;hop<4;hop++){
            URL u=new URL(at);if(!"https".equals(u.getProtocol()))throw new IOException("Not secure");
            HttpsURLConnection c=(HttpsURLConnection)u.openConnection();
            try{
                c.setConnectTimeout(9000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setRequestProperty("User-Agent",AGENT);c.setRequestProperty("Accept",theirs==null?"application/json":"application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9");
                int code=c.getResponseCode();
                if(code>=300&&code<400){
                    String to=c.getHeaderField("Location");if(to==null)throw new IOException("Lost");at=new URL(u,to).toString();
                    if(theirs!=null?!Feeds.theirs(at,theirs):!new URL(at).getHost().equals(u.getHost()))throw new IOException("Led elsewhere");
                    continue;
                }
                if(code!=200)throw new IOException("Answer "+code);
                try(InputStream in=c.getInputStream()){ByteArrayOutputStream all=new ByteArrayOutputStream();byte[] part=new byte[16384];int n;while((n=in.read(part))>0){all.write(part,0,n);if(all.size()>Feeds.MAX_BYTES)throw new IOException("Too large");}return all.toByteArray();}
            }finally{c.disconnect();}
        }
        throw new IOException("Too many steps");
    }

    // ---------------------------------------------------------------- reading and keeping
    private static long time(String iso){try{return java.time.Instant.parse(iso).toEpochMilli();}catch(java.time.DateTimeException e){return 0;}}
    private static Feeds.Story story(JSONObject o,long now){
        if(o==null)return null;Feeds.Source s=Feeds.source(o.optString("source"));if(s==null)return null;
        String url=Feeds.safe(o.optString("url"),s),title=Feeds.plain(o.optString("title"),220),topic=o.optString("category");if(url==null||title.isEmpty())return null;
        long t=o.isNull("published")?0:time(o.optString("published"));boolean dated=t>0&&t<=now+20*60_000L;if(!dated)t=Math.min(now,time(o.optString("firstSeen")));
        return new Feeds.Story(s.id,title,url,s.lang,Arrays.asList(Feeds.TOPICS).contains(topic)?topic:"general",t,dated);
    }
    private boolean readRates(String text) throws JSONException{
        JSONObject in=new JSONObject(text);JSONArray all=in.getJSONArray("rates");List<Rate> out=new ArrayList<>();
        for(int i=0;i<all.length()&&i<60;i++){JSONObject r=all.getJSONObject(i);double buy=r.getDouble("buy"),sell=r.getDouble("sell");String iso=r.getString("iso3");if(buy>0&&sell>0&&iso.matches("[A-Z]{3}"))out.add(new Rate(iso,Feeds.plain(r.optString("name"),40),Math.max(1,r.optInt("unit",1)),buy,sell,r.optDouble("prevBuy",buy)));}
        if(out.isEmpty())return false;rates=out;ratesDay=Feeds.plain(in.optString("date"),12);return true;
    }
    private String newsJson() throws RuntimeException{
        JSONArray a=new JSONArray();int n=0;
        try{
            for(Feeds.Story s:stories){if(n++>=400)break;JSONObject o=new JSONObject().put("source",s.source).put("title",s.title).put("url",s.url).put("category",s.topic);String t=java.time.Instant.ofEpochMilli(s.time).toString();a.put(s.dated?o.put("published",t):o.put("firstSeen",t));}
            return new JSONObject().put("at",storiesAt).put("items",a).toString();
        }catch(JSONException e){return "";}
    }
    private File file(String name){return new File(h.getFilesDir(),"live-"+name+".json");}
    private void keep(String name,String text){try(OutputStream o=new FileOutputStream(file(name))){o.write(text.getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}}
    private String kept(String name) throws IOException{try(InputStream in=new FileInputStream(file(name))){ByteArrayOutputStream all=new ByteArrayOutputStream();byte[] p=new byte[16384];int n;while((n=in.read(p))>0)all.write(p,0,n);return new String(all.toByteArray(),StandardCharsets.UTF_8);}}
    private void recall(){
        long now=System.currentTimeMillis();boolean any=false;
        try{JSONObject in=new JSONObject(kept("news"));JSONArray a=in.getJSONArray("items");List<Feeds.Story> got=new ArrayList<>();for(int i=0;i<a.length();i++){Feeds.Story s=story(a.optJSONObject(i),now);if(s!=null)got.add(s);}stories=Feeds.merge(now,got);storiesAt=in.optLong("at");any=true;}catch(IOException|JSONException|RuntimeException ignored){}
        try{if(readRates(kept("rates"))){ratesAt=file("rates").lastModified();any=true;}}catch(IOException|JSONException|RuntimeException ignored){}
        if(any)tell();
    }
    /** Turning it off also clears what was saved. */
    void off(){h.prefs.edit().putBoolean("live",false).remove("liveTried").apply();stories=Collections.emptyList();rates=Collections.emptyList();storiesAt=ratesAt=0;trouble="";if(!file("news").delete()|!file("rates").delete())version++;version++;h.boardsChanged();}
    void turnOn(){h.prefs.edit().putBoolean("live",true).apply();refresh();h.boardsChanged();}
}
