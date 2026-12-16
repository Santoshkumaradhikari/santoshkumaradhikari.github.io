package np.com.santoshkumaradhikari.ask;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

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
            String key = Knowledge.norm(q);
            if (key.isEmpty() || text.isEmpty()) return;
            for (int i = items.length() - 1; i >= 0; i--) if (key.equals(items.getJSONObject(i).optString("k"))) items.remove(i);
            items.put(new JSONObject().put("k", key).put("t", text).put("s", source).put("at", System.currentTimeMillis()));
            while (items.length() > MAX) items.remove(0);
            File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(items.toString().getBytes(StandardCharsets.UTF_8)); }
            tmp.renameTo(file);
        } catch (Exception ignored) {}
    }

    /** The saved answer to the same question, or to one worded almost the same way. */
    synchronized Saved find(String q) {
        String key = Knowledge.norm(q);
        Set<String> want = Knowledge.tokens(q);
        Saved best = null; double bestScore = 0;
        for (int i = items.length() - 1; i >= 0; i--) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            double score;
            if (key.equals(o.optString("k"))) score = 1;
            else {
                Set<String> have = Knowledge.tokens(o.optString("k"));
                if (want.size() < 2 || have.size() < 2) continue;
                int both = 0;
                for (String w : want) if (have.contains(w)) both++;
                score = both / (double) (want.size() + have.size() - both);
            }
            if (score > bestScore) { bestScore = score; best = new Saved(o.optString("t"), o.optString("s"), o.optLong("at")); }
        }
        return bestScore >= 0.8 ? best : null;
    }

    synchronized void clear() { items = new JSONArray(); file.delete(); }

    synchronized int size() { return items.length(); }
}
