// Copied from browser-app/src/.../Store.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Bookmarks and history, kept on the phone only, as lines: url TAB title TAB time. */
public final class Store {
    public static final int MAX_HISTORY = 500;
    private static long historyGeneration;

    static synchronized long historyGeneration() { return historyGeneration; }

    static synchronized void addHistory(Context context, long generation, String url, String title) {
        if (generation == historyGeneration) add(context, "history.txt", url, title, MAX_HISTORY);
    }

    public static synchronized List<String[]> load(Context c, String name) {
        List<String[]> out = new ArrayList<String[]>();
        try {
            String t = Shields.text(new FileInputStream(new File(c.getFilesDir(), name)));
            for (String l : t.split("\n")) {
                String[] f = l.split("\t");
                if (f.length >= 3 && f[0].length() > 0) out.add(f);
            }
        } catch (Exception ignored) { }
        return out;
    }

    public static synchronized void save(Context c, String name, List<String[]> rows) {
        StringBuilder b = new StringBuilder();
        for (String[] r : rows) b.append(clean(r[0])).append('\t').append(clean(r[1])).append('\t').append(r[2]).append('\n');
        // Written to a new file first, then swapped in: a list is never left half-written
        File dest = new File(c.getFilesDir(), name), tmp = new File(c.getFilesDir(), name + ".tmp");
        try {
            FileOutputStream o = new FileOutputStream(tmp);
            try { o.write(b.toString().getBytes("UTF-8")); } finally { o.close(); }
            if (!tmp.renameTo(dest)) tmp.delete();
        } catch (Exception ignored) { tmp.delete(); }
    }

    static String clean(String s) { return s == null ? "" : s.replace('\t', ' ').replace('\n', ' '); }

    /** Newest first; the same address is kept only once. */
    public static synchronized void add(Context c, String name, String url, String title, int max) {
        List<String[]> rows = load(c, name);
        for (int i = rows.size() - 1; i >= 0; i--) if (rows.get(i)[0].equals(url)) rows.remove(i);
        rows.add(0, new String[]{url, title == null || title.length() == 0 ? url : title, String.valueOf(System.currentTimeMillis())});
        while (rows.size() > max) rows.remove(rows.size() - 1);
        save(c, name, rows);
    }

    public static synchronized void remove(Context c, String name, String url) {
        List<String[]> rows = load(c, name);
        for (int i = rows.size() - 1; i >= 0; i--) if (rows.get(i)[0].equals(url)) rows.remove(i);
        save(c, name, rows);
    }

    public static synchronized boolean has(Context c, String name, String url) {
        for (String[] r : load(c, name)) if (r[0].equals(url)) return true;
        return false;
    }

    public static synchronized boolean clear(Context c, String name) {
        if ("history.txt".equals(name)) historyGeneration++;
        File file = new File(c.getFilesDir(), name);
        return !file.exists() || file.delete();
    }

    // ---------- tiny JSON writer for the panel ----------

    public static String q(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder(s.length() + 8);
        quote(b, s);
        return b.toString();
    }

    /** Adds s to b as a JavaScript/JSON string in double quotes. */
    public static void quote(StringBuilder b, String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 0x20 || c == 0x2028 || c == 0x2029 || c == '<') {
                String h = Integer.toHexString(c);
                b.append("\\u");
                for (int k = h.length(); k < 4; k++) b.append('0');
                b.append(h);
            } else b.append(c);
        }
        b.append('"');
    }

    public static String rows(List<String[]> rows) {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (i > 0) b.append(',');
            b.append("{\"url\":").append(q(r[0])).append(",\"title\":").append(q(r[1])).append(",\"t\":").append(r[2].matches("\\d+") ? r[2] : "0").append('}');
        }
        return b.append(']').toString();
    }
}
