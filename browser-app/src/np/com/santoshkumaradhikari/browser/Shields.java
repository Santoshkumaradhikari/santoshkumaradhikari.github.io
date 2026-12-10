package np.com.santoshkumaradhikari.browser;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

/**
 * Shields: blocks requests to ad and tracker domains.
 * Lists: the built-in list (assets/blocklist.txt) and, if the person downloads it in Settings,
 * the "Unified hosts" list by Steven Black (MIT licence).
 */
public final class Shields {
    public static final String BIG_LIST_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts";

    static final Set<String> blocked = new HashSet<String>();
    static final Set<String> allow = new HashSet<String>();   // sites where Shields are off
    static volatile boolean loaded = false;
    static int builtIn = 0, big = 0;

    /** CSS that hides common ad boxes after a page loads (cosmetic filtering). */
    public static final String CSS = "ins.adsbygoogle,[id^='google_ads_'],[id^='div-gpt-ad'],[data-google-query-id],.adsbygoogle,"
            + "iframe[src*='doubleclick.net'],iframe[src*='googlesyndication'],[class^='ad-slot'],[class*=' ad-slot'],"
            + ".ad-banner,.ad-container,.ad-wrapper,.advertisement,.sponsored-ad,.trc_rbox_container,.OUTBRAIN,"
            + "[id^='taboola-'],[id*='-taboola'],.taboola,[data-ad-slot],[data-ad-unit],amp-ad,amp-embed[type='taboola']"
            + "{display:none!important}";

    public static synchronized void load(Context c) {
        if (loaded) return;
        try {
            builtIn = read(c.getAssets().open("blocklist.txt"), false);
        } catch (Exception ignored) { }
        try {
            File f = new File(c.getFilesDir(), "hosts.txt");
            if (f.exists()) big = read(new FileInputStream(f), true);
        } catch (Exception ignored) { }
        String a = prefs(c).getString("allow", "");
        for (String s : a.split(",")) if (s.length() > 0) allow.add(s);
        loaded = true;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nb", 0); }

    /** Reads "domain" lines, or hosts-file lines like "0.0.0.0 domain". Returns how many were added. */
    static int read(InputStream in, boolean hosts) throws Exception {
        String t = text(in);
        int n = 0;
        for (String line : t.split("\n")) {
            line = line.trim();
            if (line.length() == 0 || line.charAt(0) == '#') continue;
            int h = line.indexOf('#');
            if (h > 0) line = line.substring(0, h).trim();
            String d = line;
            if (hosts) {
                String[] p = line.split("\\s+");
                if (p.length < 2) continue;
                if (!p[0].equals("0.0.0.0") && !p[0].equals("127.0.0.1")) continue;
                d = p[1];
                if (d.equals("0.0.0.0") || d.equals("localhost") || d.endsWith(".localdomain") || d.equals("local")) continue;
            }
            d = d.toLowerCase();
            synchronized (blocked) { if (blocked.add(d)) n++; }
        }
        return n;
    }

    static String text(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    /** True when this host or one of its parent domains is on a list. */
    public static boolean isBlocked(String host) {
        if (host == null) return false;
        host = host.toLowerCase();
        synchronized (blocked) {
            while (true) {
                if (blocked.contains(host)) return true;
                int dot = host.indexOf('.');
                if (dot < 0 || dot == host.length() - 1) return false;
                host = host.substring(dot + 1);
                if (host.indexOf('.') < 0) return false;    // stop at "com", "np" ...
            }
        }
    }

    /** "www.example.com" -> "example.com" style key for the per-site switch. */
    public static String site(String host) {
        if (host == null) return "";
        host = host.toLowerCase();
        if (host.startsWith("www.")) host = host.substring(4);
        return host;
    }

    public static boolean onFor(Context c, String host) {
        if (!prefs(c).getBoolean("shields", true)) return false;
        return !allow.contains(site(host));
    }

    public static void setSite(Context c, String host, boolean on) {
        String s = site(host);
        if (s.length() == 0) return;
        if (on) allow.remove(s); else allow.add(s);
        StringBuilder b = new StringBuilder();
        for (String x : allow) { if (b.length() > 0) b.append(','); b.append(x); }
        prefs(c).edit().putString("allow", b.toString()).apply();
    }

    public static int count() { synchronized (blocked) { return blocked.size(); } }

    /** Downloads the bigger list (run on a background thread). Returns the number of domains, or -1. */
    public static int downloadBig(Context c) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(BIG_LIST_URL).openConnection();
            con.setConnectTimeout(15000);
            con.setReadTimeout(30000);
            if (con.getResponseCode() != 200) return -1;
            String t = text(con.getInputStream());
            if (t.length() < 10000) return -1;
            FileOutputStream o = new FileOutputStream(new File(c.getFilesDir(), "hosts.txt"));
            o.write(t.getBytes("UTF-8"));
            o.close();
            big = read(new java.io.ByteArrayInputStream(t.getBytes("UTF-8")), true);
            prefs(c).edit().putLong("big_at", System.currentTimeMillis()).apply();
            return count();
        } catch (Exception e) {
            return -1;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    public static void removeBig(Context c) {
        new File(c.getFilesDir(), "hosts.txt").delete();
        synchronized (blocked) { blocked.clear(); }
        loaded = false;
        big = 0;
        load(c);
    }

    public static boolean hasBig(Context c) { return new File(c.getFilesDir(), "hosts.txt").exists(); }
}
