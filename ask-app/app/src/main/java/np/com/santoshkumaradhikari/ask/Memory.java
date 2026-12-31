package np.com.santoshkumaradhikari.ask;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Every answer found online is also kept on the phone (the last 400), so the same question can be answered
 * again later without internet. Saved answers are shown with their date, as they may be out of date.
 */
final class Memory {
    private static final int MAX = 400;
    private final File file;

    private JSONArray items = new JSONArray();

    Memory(File dir) {
        file = new File(dir, "answers.json");
        try (FileInputStream in = new FileInputStream(file)) { items = new JSONArray(Net.read(in)); } catch (Exception ignored) {}
    }

    static final class Saved { final String text, source; final long at; Saved(String t, String s, long a) { text = t; source = s; at = a; } }

    synchronized void put(String q, String text, String source) {
        try {
            String key = same(q);
            if (key.isEmpty() || text.isEmpty() || key.length()>16000 || text.length()>64000) return;
            for (int i = items.length() - 1; i >= 0; i--) if (key.equals(same(items.getJSONObject(i).optString("k2")))) items.remove(i);
            items.put(new JSONObject().put("k2", key).put("t", text).put("s", source).put("at", System.currentTimeMillis()));
            while (items.length() > MAX) items.remove(0);
            byte[] encoded=items.toString().getBytes(StandardCharsets.UTF_8);
            while(encoded.length>16*1024*1024&&items.length()>1){items.remove(0);encoded=items.toString().getBytes(StandardCharsets.UTF_8);}
            File temp=new File(file.getPath()+".tmp");
            try {
                try(FileOutputStream o=new FileOutputStream(temp)){o.write(encoded);o.getFD().sync();}
                Files.move(temp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{temp.delete();}
        } catch (Exception ignored) {}
    }

    /** The same words, ignoring capital letters, extra spaces and a closing mark. */
    static String same(String q) { return q.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ").replaceAll("[ ?!.।]+$", ""); }

    /** The saved answer to the same question. Similar amounts or a "not" are never mixed up.
     * Answers saved before 0.3.2 lost their punctuation, so they are used only for questions without digits. */
    synchronized Saved find(String q) {
        String key=same(q), old=Knowledge.norm(q);
        boolean digits=false;
        for(int i=0;i<q.length();i++)digits|=Character.isDigit(q.charAt(i));
        for(int i=items.length()-1;i>=0;i--){
            JSONObject o=items.optJSONObject(i);
            if(o==null)continue;
            if(o.has("k2")?!key.isEmpty()&&key.equals(same(o.optString("k2"))):!digits&&!old.isEmpty()&&old.equals(o.optString("k")))
                return new Saved(o.optString("t"),o.optString("s"),o.optLong("at"));
        }
        return null;
    }
    synchronized void clear(){items=new JSONArray();file.delete();new File(file.getPath()+".tmp").delete();}

    synchronized int size() { return items.length(); }
}
