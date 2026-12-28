package np.com.santoshkumaradhikari.glasshome;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

/** Saves the layout and choices to a file, and reads them back. The file is treated as untrusted: only known names and types are used. */
final class Backup {
    static final int LIMIT=2_000_000;
    private static final String KIND="Glass Home layout";
    private static final Set<String> NUMBERS=new HashSet<>(Arrays.asList("layout","tone","scene","theme","style","look","shape","size","allApps","pull","grid","rows","effect","pace","twice","nameSize","sort","canonSkip","mode","ownColour","newsLang","livePace"));
    private static final Set<String> SWITCHES=new HashSet<>(Arrays.asList("names","suggest","arranged","locked","autoAdd","dots","bar","hiddenLock","liveOffered"));
    private static final Set<String> WORDS=new HashSet<>(Arrays.asList("pins","desk","hidden","board1","pack","note","favs","newsOff"));

    static String write(SharedPreferences main,SharedPreferences edits) throws JSONException{
        JSONObject out=new JSONObject().put("kind",KIND).put("version",1),a=new JSONObject(),b=new JSONObject();
        for(Map.Entry<String,?> e:main.getAll().entrySet()){
            String k=e.getKey();Object v=e.getValue();
            if(NUMBERS.contains(k)||SWITCHES.contains(k))a.put(k,v);
            else if(WORDS.contains(k)&&v instanceof String)a.put(k,k.equals("desk")||k.equals("board1")?withoutWidgets((String)v):v);
        }
        for(Map.Entry<String,?> e:edits.getAll().entrySet())if(e.getValue() instanceof String)b.put(e.getKey(),e.getValue());
        return out.put("choices",a).put("apps",b).toString(1);
    }
    /** Widgets from other apps belong to this installation only, so they cannot be carried over. */
    static String withoutWidgets(String lines){
        StringBuilder out=new StringBuilder();
        for(String l:lines.split("\n")){String what=l.substring(l.indexOf(' ')+1);if(what.startsWith(Desk.WIDGET))continue;if(out.length()>0)out.append('\n');out.append(l);}
        return out.toString();
    }
    static boolean read(String text,SharedPreferences main,SharedPreferences edits){
        try{
            JSONObject in=new JSONObject(text);if(!KIND.equals(in.optString("kind")))return false;
            JSONObject a=in.getJSONObject("choices"),b=in.optJSONObject("apps");
            SharedPreferences.Editor m=main.edit();
            for(Iterator<String> i=a.keys();i.hasNext();){
                String k=i.next();Object v=a.get(k);
                if(NUMBERS.contains(k)&&v instanceof Integer)m.putInt(k,(Integer)v);
                else if(SWITCHES.contains(k)&&v instanceof Boolean)m.putBoolean(k,(Boolean)v);
                else if(WORDS.contains(k)&&v instanceof String)m.putString(k,k.equals("desk")||k.equals("board1")?withoutWidgets((String)v):(String)v);
            }
            if(!a.has("liveOffered"))m.remove("liveOffered");      // a file from before there were live cards
            m.commit();
            SharedPreferences.Editor n=edits.edit().clear();
            if(b!=null)for(Iterator<String> i=b.keys();i.hasNext();){String k=i.next();Object v=b.get(k);if(v instanceof String&&(k.startsWith("name:")||k.startsWith("icon:")))n.putString(k,(String)v);}
            n.commit();return true;
        }catch(JSONException|RuntimeException e){return false;}
    }
    private Backup(){}
}
