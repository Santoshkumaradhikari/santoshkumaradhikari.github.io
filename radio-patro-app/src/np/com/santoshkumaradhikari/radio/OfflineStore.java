package np.com.santoshkumaradhikari.radio;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes the app work without internet.
 * The app shell, the radio page (station list) and the whole Nepali Patro (with all festival pages) are kept
 * on the phone: a copy is built into the app, and a newer copy is saved whenever the phone is online.
 * Pages open from the phone copy straight away (fast, and they work offline); the copy is refreshed
 * in the background, so changes on the website show from the next time the app opens.
 * Only the radio sound itself needs internet.
 */
public final class OfflineStore {
    static final String HOST = "santoshkumaradhikari.com.np";
    static final String SITE = "https://" + HOST;
    static List<String> files;              // site paths kept on the phone, e.g. "radio/index.html"
    static volatile boolean refreshing = false;

    static synchronized List<String> files(Context c) {
        if (files != null) return files;
        files = new ArrayList<String>();
        try {
            for (String l : Patro.read(c.getAssets().open("site/files.txt")).split("\n")) {
                l = l.trim();
                if (l.length() > 0) files.add(l);
            }
        } catch (Exception ignored) { }
        return files;
    }

    public static boolean online(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    /** "/patro/festival/dashain/?x=1" -> "patro/festival/dashain/index.html" */
    static String rel(String path) {
        if (path == null || path.length() == 0) path = "/";
        String p = path.substring(1);
        if (p.length() == 0 || p.endsWith("/")) p += "index.html";
        else if (p.lastIndexOf('.') < p.lastIndexOf('/') + 1) p += "/index.html";
        return p;
    }

    static String mime(String rel) {
        String r = rel.toLowerCase();
        if (r.endsWith(".html")) return "text/html";
        if (r.endsWith(".js")) return "application/javascript";
        if (r.endsWith(".css")) return "text/css";
        if (r.endsWith(".json") || r.endsWith(".webmanifest")) return "application/json";
        if (r.endsWith(".png")) return "image/png";
        if (r.endsWith(".svg")) return "image/svg+xml";
        if (r.endsWith(".txt")) return "text/plain";
        return "application/octet-stream";
    }

    static InputStream open(Context c, String rel) {
        try {
            File f = new File(c.getFilesDir(), "site-v16/" + rel);
            if (f.exists() && f.length() > 0) return new FileInputStream(f);
        } catch (Exception ignored) { }
        try { return c.getAssets().open("site/" + rel); } catch (Exception e) { return null; }
    }

    /** Called for every request the pages make. Returns the phone copy, or null to use the internet as normal. */
    public static WebResourceResponse intercept(Context c, Uri u, boolean main) {
        if (u == null) return null;
        String host = u.getHost();
        if (host == null) return null;
        boolean on = online(c);
        if (host.equals(HOST) || host.equals("www." + HOST)) {
            String rel = rel(u.getPath());
            if (files(c).contains(rel)) {
                InputStream in = open(c, rel);
                if (in != null) {
                    String m = mime(rel);
                    return new WebResourceResponse(m, m.startsWith("text/") || m.contains("javascript") || m.contains("json") ? "utf-8" : null, in);
                }
            }
            if (!on && rel.endsWith(".html")) return notSaved(u.toString());
            return null;
        }
        if (!on && (host.endsWith("googleapis.com") || host.endsWith("gstatic.com") || host.equals("gc.zgo.at"))) {
            // fonts and visitor counting: answer at once instead of waiting for a time-out
            return new WebResourceResponse(host.endsWith("googleapis.com") ? "text/css" : "application/javascript", "utf-8", new ByteArrayInputStream(new byte[0]));
        }
        return null;
    }

    /** Pages that are not kept on the phone (for example Investor's Canon) when there is no internet. */
    static WebResourceResponse notSaved(String url) {
        String html = "<!doctype html><html><head><meta name=viewport content='width=device-width,initial-scale=1'><style>"
                + ":root{color-scheme:light dark}body{margin:0;font:16px/1.55 system-ui,sans-serif;background:#f4f5f9;color:#141824;display:flex;min-height:90vh;align-items:center;justify-content:center;text-align:center}"
                + "@media(prefers-color-scheme:dark){body{background:#0e1117;color:#f2f4f8}}div{padding:26px;max-width:420px}h1{font-size:1.3rem;margin:8px 0}p{opacity:.8}"
                + "a{display:inline-block;margin:8px 4px 0;padding:11px 18px;border-radius:999px;background:#c8102e;color:#fff;text-decoration:none;font-weight:700}a.b{background:#1d4ed8}"
                + "</style></head><body><div><div style='font-size:42px'>📶</div><h1>This page needs internet</h1>"
                + "<p>You are offline. The radio station list and the Nepali Patro still work.</p><p lang=ne>इन्टरनेट छैन। रेडियो सूची र नेपाली पात्रो चल्छन्।</p>"
                + "<a href='/patro/?source=app'>Nepali Patro</a><a class=b href='/radio/?source=app'>Radio list</a></div></body></html>";
        try { return new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(html.getBytes("UTF-8"))); }
        catch (Exception e) { return null; }
    }

    /** Saves newer copies of the pages from the website (background thread). Unchanged files cost almost no data. */
    public static void refresh(final Context ctx) {
        final Context c = ctx.getApplicationContext();
        final SharedPreferences sp = Patro.prefs(c);
        if (refreshing || !online(c)) return;
        if (System.currentTimeMillis() - sp.getLong("site_checked_v14", 0) < 30 * 60000L) return;
        refreshing = true;
        new Thread(new Runnable() { public void run() {
            int ok = 0;
            try {
                for (String rel : files(c)) {
                    if (!online(c)) break;
                    if (fetch(c, sp, rel)) ok++;
                }
                sp.edit().putLong("site_checked_v14", System.currentTimeMillis()).apply();
            } finally {
                refreshing = false;
            }
        } }).start();
    }

    static boolean fetch(Context c, SharedPreferences sp, String rel) {
        HttpURLConnection con = null;
        try {
            String path = "/" + (rel.endsWith("index.html") ? rel.substring(0, rel.length() - 10) : rel);
            con = (HttpURLConnection) new URL(SITE + path).openConnection();
            con.setConnectTimeout(10000);
            con.setReadTimeout(20000);
            con.setUseCaches(false);
            con.setInstanceFollowRedirects(false);          // only the website itself fills the phone copy
            File dest = new File(c.getFilesDir(), "site-v16/" + rel);
            String tag = sp.getString("etag_v14_" + rel, null);
            if (tag != null && dest.exists()) con.setRequestProperty("If-None-Match", tag);
            int code = con.getResponseCode();
            if (code == 304) return true;
            if (code != 200) return false;
            dest.getParentFile().mkdirs();
            File tmp = new File(dest.getPath() + ".part");
            InputStream in = con.getInputStream();
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int r;
            long total = 0;
            while ((r = in.read(buf)) > 0) { total += r; if (total > 8L * 1024 * 1024) { out.close(); tmp.delete(); return false; } out.write(buf, 0, r); }
            out.close();
            in.close();
            long want = con.getContentLength();
            if (total == 0 || (want > 0 && total != want)) { tmp.delete(); return false; }   // cut off: keep the old copy
            if (!tmp.renameTo(dest)) { tmp.delete(); return false; }
            String et = con.getHeaderField("ETag");
            if (et != null) sp.edit().putString("etag_v14_" + rel, et).apply();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
