package np.com.santoshkumaradhikari.glasshome;

import android.content.*;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Keeps the note, favourites, colours and choices the same on the owner's phones, through one file they choose, such as in their own Google Drive. There is no Glass Home server or account. */
final class Sync {
    private static final String KIND="Glass Home sync";
    private static final String[] NUMBERS={"mode","theme","tone","scene","style","look","shape","allApps","pull","effect","pace","sort","ownColour","newsLang","livePace"},WORDS={"favs","newsOff"};
    private final HomeActivity h;private volatile boolean busy;volatile String trouble="";
    Sync(HomeActivity h){this.h=h;}
    boolean on(){return !h.prefs.getString("syncFile","").isEmpty();}
    void stop(){
        try{h.getContentResolver().releasePersistableUriPermission(Uri.parse(h.prefs.getString("syncFile","")),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(SecurityException ignored){}
        h.prefs.edit().remove("syncFile").remove("syncNote").remove("syncSeen").remove("syncAt").remove("syncTime").apply();trouble="";
    }
    void start(Uri file){
        try{h.getContentResolver().takePersistableUriPermission(file,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}
        catch(SecurityException e){h.say("That place does not let apps keep a file. Try Google Drive or Downloads.");return;}
        if(on())stop();h.prefs.edit().putString("syncFile",file.toString()).apply();run(true);
    }
    /** Often called: it does nothing unless something here has changed, or two minutes have passed. */
    void soon(){
        if(!on()||busy)return;long since=System.currentTimeMillis()-h.prefs.getLong("syncTime",0);
        if(since>=0&&since<120_000&&choices().equals(h.prefs.getString("syncSeen",""))&&h.prefs.getString("note","").equals(h.prefs.getString("syncNote","")))return;
        run(false);
    }
    void run(boolean say){
        if(!on()||busy)return;busy=true;
        h.live.run(()->{String problem;try{problem=work();}catch(RuntimeException e){problem="The file could not be used";}trouble=problem;busy=false;final String p=problem;
            h.runOnUiThread(()->{if(h.isDestroyed())return;if(say)h.say(p.isEmpty()?"Synced":p);h.syncDone();});});
    }
    private String work(){
        SharedPreferences p=h.prefs;Uri at=Uri.parse(p.getString("syncFile",""));long now=System.currentTimeMillis();JSONObject there=null;
        try{
            String text=read(at);
            if(!text.trim().isEmpty()){there=new JSONObject(text);if(!KIND.equals(there.optString("kind")))return "That is not a Glass Home sync file, so it was left alone";}
        }catch(JSONException e){return "That is not a Glass Home sync file, so it was left alone";}
        catch(IOException|SecurityException e){return "Could not reach the sync file. It will be tried again.";}
        String note=p.getString("note",""),base=p.contains("syncNote")?p.getString("syncNote",""):null,mine=choices(),seen=p.getString("syncSeen",null);
        long changed=seen==null?(there==null?now:0):mine.equals(seen)?p.getLong("syncAt",0):now;
        String kept=there==null?note:Model.mergeNote(base,note,there.optString("note"));
        SharedPreferences.Editor e=p.edit();boolean take=there!=null&&there.optLong("choicesAt")>changed;
        if(take){apply(there.optJSONObject("choices"),e);changed=there.optLong("choicesAt");}
        // The note may have been written while the file was being read. Then this round leaves it for the next one.
        boolean still=p.getString("note","").equals(note);if(still&&!kept.equals(note))e.putString("note",kept);
        e.commit();
        if(there==null||!kept.equals(there.optString("note"))||changed>there.optLong("choicesAt"))try{
            write(at,new JSONObject().put("kind",KIND).put("version",1).put("note",kept).put("choicesAt",changed).put("choices",new JSONObject(choices())).toString(1));
        }catch(IOException|JSONException|SecurityException x){return "Could not write to the sync file. It will be tried again.";}
        p.edit().putString("syncNote",still?kept:note).putString("syncSeen",choices()).putLong("syncAt",changed).putLong("syncTime",now).commit();
        h.runOnUiThread(()->{if(!h.isDestroyed()){if(take)h.changed();else h.boardsChanged();}});
        return "";
    }
    private String choices(){
        SharedPreferences p=h.prefs;JSONObject o=new JSONObject();
        try{for(String k:NUMBERS)if(p.contains(k))o.put(k,p.getInt(k,0));if(p.contains("suggest"))o.put("suggest",p.getBoolean("suggest",true));for(String k:WORDS)if(p.contains(k))o.put(k,p.getString(k,""));}catch(JSONException|ClassCastException ignored){}
        return o.toString();
    }
    private void apply(JSONObject o,SharedPreferences.Editor e){
        if(o==null)return;
        for(String k:NUMBERS)if(o.opt(k) instanceof Integer)e.putInt(k,o.optInt(k));
        if(o.opt("suggest") instanceof Boolean)e.putBoolean("suggest",o.optBoolean("suggest"));
        for(String k:WORDS)if(o.opt(k) instanceof String&&o.optString(k).length()<20_000)e.putString(k,o.optString(k));
    }
    private String read(Uri at) throws IOException{
        try(InputStream in=h.getContentResolver().openInputStream(at)){
            if(in==null)throw new IOException("Nothing there");ByteArrayOutputStream all=new ByteArrayOutputStream();byte[] part=new byte[8192];int n;while((n=in.read(part))>0){all.write(part,0,n);if(all.size()>Backup.LIMIT)throw new IOException("Too large");}
            return new String(all.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private void write(Uri at,String text) throws IOException{
        try(OutputStream o=h.getContentResolver().openOutputStream(at,"wt")){if(o==null)throw new IOException("Nothing there");o.write(text.getBytes(StandardCharsets.UTF_8));}
    }
}
