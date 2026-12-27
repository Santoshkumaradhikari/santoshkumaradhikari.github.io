package np.com.santoshkumaradhikari.canon;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;

/**
 * Answers the app's requests for book pages without the internet where it can.
 *
 * The APK carries the whole book. A page asked for with a fingerprint (?h=...) comes from the APK or from an
 * earlier download when that fingerprint matches; only a changed page is fetched, checked against its
 * fingerprint and kept. With no internet, the newest copy on the phone is used.
 *
 * No Android classes here, so test/SiteTest.java can run it on a computer.
 */
final class Site {
    static final String BASE = "/investors-canon/";
    static final String APP = BASE + "app/";

    interface Bundle { InputStream open(String path) throws IOException; }

    static final class Answer {
        final String type; final InputStream body;
        Answer(String type, InputStream body) { this.type = type; this.body = body; }
    }

    private final Bundle bundle;
    private final File dir;
    private final String origin;
    private final Map<String, String> built = new HashMap<String, String>();

    Site(Bundle bundle, File dir, String origin, String build) throws IOException {
        this.bundle = bundle; this.dir = dir; this.origin = origin;
        BufferedReader r = new BufferedReader(new InputStreamReader(bundle.open("files.txt"), "UTF-8"));
        for (String line; (line = r.readLine()) != null; ) {
            int s = line.indexOf(' ');
            if (s > 0) built.put(line.substring(s + 1), line.substring(0, s));
        }
        r.close();
        // a newer APK carries a newer book, so downloads made by the old one are out of date
        File stamp = new File(dir, "build-" + build);
        if (!stamp.exists()) {
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) f.delete();
            dir.mkdirs();
            new FileOutputStream(stamp).close();
        }
    }

    /** null means: not ours, let the web view fetch it. */
    Answer answer(String path, String query) {
        if (path.contains("..") || path.contains("//")) return null;
        if (path.equals(APP) || path.equals(APP + "index.html")) return packed(APP + "index.html");
        if (path.equals(APP + "book.json") || path.equals(APP + "find.json")) {
            if (query != null && query.contains("fresh")) {
                byte[] b = fetch(path + "?t=" + System.currentTimeMillis());
                if (b != null && b.length > 1000 && b[0] == '{') { keep(path, "list", b); return give(path, b); }
                return null;
            }
            return newest(path);
        }
        if (path.startsWith(APP)) return packed(path);
        if (!built.containsKey(path) && !path.startsWith(BASE + "chapters/")) return null;

        String mark = mark(query);
        if (mark == null) return newest(path);
        File f = file(path, mark);
        if (f.exists()) return open(path, f);
        if (mark.equals(built.get(path))) return packed(path);
        byte[] b = fetch(path + "?h=" + mark);
        if (b != null) {
            if (mark.equals(print(b))) keep(path, mark, b);
            return give(path, b);
        }
        return newest(path);
    }

    /** Which of these "fingerprint path" lines are not on the phone yet. */
    String missing(String lines) {
        StringBuilder out = new StringBuilder();
        for (String line : lines.split("\n")) {
            int s = line.indexOf(' ');
            if (s < 1) continue;
            String mark = line.substring(0, s), path = line.substring(s + 1);
            if (!mark.matches("[0-9a-f]{6,64}")) continue;
            if (!mark.equals(built.get(path)) && !file(path, mark).exists()) out.append(path).append('\n');
        }
        return out.toString();
    }

    static String mark(String query) {
        if (query == null) return null;
        for (String q : query.split("&")) if (q.matches("h=[0-9a-f]{6,64}")) return q.substring(2);
        return null;
    }

    private Answer newest(String path) {
        File[] all = dir.listFiles();
        String start = name(path) + "@";
        if (all != null) for (File f : all) if (f.getName().startsWith(start)) { Answer a = open(path, f); if (a != null) return a; }
        return packed(path);
    }

    private Answer packed(String path) {
        try { return new Answer(type(path), bundle.open("site" + path)); } catch (IOException e) { return null; }
    }

    private Answer open(String path, File f) {
        try { return new Answer(type(path), new FileInputStream(f)); } catch (IOException e) { return null; }
    }

    private Answer give(String path, byte[] b) { return new Answer(type(path), new ByteArrayInputStream(b)); }

    private static String name(String path) { return path.substring(1).replace('/', '!').replaceAll("[^A-Za-z0-9._!-]", "_"); }

    private File file(String path, String mark) { return new File(dir, name(path) + "@" + mark); }

    private synchronized void keep(String path, String mark, byte[] b) {
        File to = file(path, mark), part = new File(dir, "part-" + to.getName());
        try {
            FileOutputStream o = new FileOutputStream(part);
            try { o.write(b); } finally { o.close(); }
            if (!part.renameTo(to)) { part.delete(); return; }
        } catch (IOException e) { part.delete(); return; }
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) if (f.getName().startsWith(name(path) + "@") && !f.equals(to)) f.delete();
    }

    private byte[] fetch(String pathAndQuery) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(origin + pathAndQuery).openConnection();
            c.setConnectTimeout(6000); c.setReadTimeout(15000); c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);        // only this website may supply the book
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) { o.write(buf, 0, n); if (o.size() > 20000000) return null; }
            in.close();
            return o.toByteArray();
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {   // some phones throw these for a dropped connection
            return null;
        } finally { if (c != null) c.disconnect(); }
    }

    static String print(byte[] b) {
        try {
            StringBuilder s = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) {
                s.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
            }
            return s.substring(0, 10);
        } catch (java.security.NoSuchAlgorithmException e) { return ""; }
    }

    static String type(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".js")) return "text/javascript";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".webmanifest")) return "application/manifest+json";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }
}
