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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Shields: blocks requests to ad and tracker domains, in three levels.
 *  0 Off · 1 Standard (other companies' trackers only; the site's own files always load)
 *  2 Aggressive (also the site's own tracker sub-domains, hides ad boxes and cookie pop-ups).
 * Lists: our built-in list (assets/blocklist.txt) plus optional free lists the person can download on the phone:
 *  Steven Black "Unified hosts" (MIT), OISD small (GPL-3.0), anudeepND AdServers (MIT). They are not shipped in the app.
 */
public final class Shields {
    /** id, name, URL, licence */
    public static final String[][] LISTS = {
            {"steven", "Steven Black Unified hosts", "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts", "MIT"},
            {"oisd", "OISD small", "https://raw.githubusercontent.com/sjhgvr/oisd/main/domainswild2_small.txt", "GPL-3.0"},
            {"anudeep", "AdServers by anudeepND", "https://raw.githubusercontent.com/anudeepND/blacklist/master/adservers.txt", "MIT"},
    };

    static final Set<String> blocked = new HashSet<String>();
    static final Set<String> allow = new HashSet<String>();   // sites where Shields are off
    static final Map<String, Integer> sizes = new HashMap<String, Integer>();
    static volatile boolean loaded = false;
    static int builtIn = 0;

    /** CSS that hides common ad boxes (cosmetic filtering). */
    public static final String CSS = "ins.adsbygoogle,[id^='google_ads_'],[id^='div-gpt-ad'],[data-google-query-id],.adsbygoogle,"
            + "iframe[src*='doubleclick.net'],iframe[src*='googlesyndication'],[class^='ad-slot'],[class*=' ad-slot'],"
            + ".ad-banner,.ad-container,.ad-wrapper,.advertisement,.sponsored-ad,.trc_rbox_container,.OUTBRAIN,"
            + "[id^='taboola-'],[id*='-taboola'],.taboola,[data-ad-slot],[data-ad-unit],amp-ad,amp-embed[type='taboola']"
            + "{display:none!important}";

    /** CSS that hides common cookie-consent pop-ups (Aggressive level). Hiding one is the same as not accepting. */
    public static final String COOKIE_CSS = "#onetrust-banner-sdk,#onetrust-consent-sdk,.onetrust-pc-dark-filter,#CybotCookiebotDialog,"
            + "#CybotCookiebotDialogBodyUnderlay,.qc-cmp2-container,#qc-cmp2-container,.cc-window,.cc-banner,#cookie-law-info-bar,"
            + "#cookie-notice,.cmplz-cookiebanner,#usercentrics-root,.fc-consent-root,[id^='sp_message_container'],"
            + "#didomi-host,.didomi-popup-open .didomi-popup-backdrop,#truste-consent-track,.osano-cm-dialog,#cookiescript_injected"
            + "{display:none!important}";

    /** Script for the Aggressive level: if a cookie pop-up was hidden, let the page scroll again. */
    public static final String COOKIE_JS = "(function(){try{var q='#onetrust-banner-sdk,#CybotCookiebotDialog,.qc-cmp2-container,#usercentrics-root,"
            + ".fc-consent-root,[id^=\"sp_message_container\"],#didomi-host';if(document.querySelector(q)){"
            + "document.documentElement.style.setProperty('overflow','auto','important');"
            + "if(document.body){document.body.style.setProperty('overflow','auto','important');"
            + "document.body.classList.remove('didomi-popup-open');}}}catch(e){}})()";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nb", 0); }

    /** 0 Off, 1 Standard, 2 Aggressive. Version 1.0 had an on/off switch called "shields". */
    public static int level(Context c) {
        SharedPreferences p = prefs(c);
        return p.getInt("level", p.getBoolean("shields", true) ? 1 : 0);
    }

    public static synchronized void load(Context c) {
        if (loaded) return;
        synchronized (blocked) { blocked.clear(); }
        sizes.clear();
        try { builtIn = read(c.getAssets().open("blocklist.txt")); } catch (Exception ignored) { }
        File old = new File(c.getFilesDir(), "hosts.txt");                 // 1.0 kept Steven Black's list here
        if (old.exists()) old.renameTo(file(c, "steven"));
        for (String[] l : LISTS) {
            File f = file(c, l[0]);
            if (!f.exists()) continue;
            try { sizes.put(l[0], read(new FileInputStream(f))); } catch (Exception ignored) { }
        }
        String a = prefs(c).getString("allow", "");
        for (String s : a.split(",")) if (s.length() > 0) allow.add(s);
        loaded = true;
    }

    static File file(Context c, String id) { return new File(c.getFilesDir(), "list_" + id + ".txt"); }

    /**
     * Reads any common list format: plain domains, hosts files ("0.0.0.0 domain"), wildcard ("*.domain")
     * and adblock-style domain rules ("||domain^"). Returns how many new domains were added.
     */
    static int read(InputStream in) throws Exception {
        String t = text(in);
        int n = 0;
        for (String line : t.split("\n")) {
            line = line.trim();
            if (line.length() == 0) continue;
            char c0 = line.charAt(0);
            if (c0 == '#' || c0 == '!' || c0 == '[') continue;
            int h = line.indexOf('#');
            if (h > 0) line = line.substring(0, h).trim();
            String[] p = line.split("\\s+");
            String d = p.length >= 2 && (p[0].equals("0.0.0.0") || p[0].equals("127.0.0.1") || p[0].equals("::")) ? p[1] : p[0];
            if (d.startsWith("||")) d = d.substring(2);
            if (d.endsWith("^")) d = d.substring(0, d.length() - 1);
            if (d.startsWith("*.")) d = d.substring(2);
            if (d.startsWith(".")) d = d.substring(1);
            d = d.toLowerCase();
            if (d.indexOf('.') < 1 || !d.matches("[a-z0-9.-]+") || d.equals("0.0.0.0") || d.endsWith(".localdomain")) continue;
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

    /** True when this host or one of its parent domains is on a list (never matches a bare "com" or "np"). */
    public static boolean isBlocked(String host) { return isBlocked(host, null); }

    /** Same, but stops before reaching stopAt (used to block only a site's own tracker sub-domains). */
    public static boolean isBlocked(String host, String stopAt) {
        if (host == null) return false;
        host = host.toLowerCase();
        synchronized (blocked) {
            while (true) {
                if (stopAt != null && host.equals(stopAt)) return false;
                if (blocked.contains(host)) return true;
                int dot = host.indexOf('.');
                if (dot < 0 || dot == host.length() - 1) return false;
                host = host.substring(dot + 1);
                if (host.indexOf('.') < 0) return false;
            }
        }
    }

    public static String site(String host) {
        if (host == null) return "";
        host = host.toLowerCase();
        if (host.startsWith("www.")) host = host.substring(4);
        return host;
    }

    public static boolean onFor(Context c, String host) {
        if (level(c) == 0) return false;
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

    public static String[] list(String id) {
        for (String[] l : LISTS) if (l[0].equals(id)) return l;
        return null;
    }

    /** Downloads one optional list (background thread). Returns the new total, or -1. */
    public static int download(Context c, String id) {
        String[] l = list(id);
        if (l == null) return -1;
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(l[2]).openConnection();
            con.setConnectTimeout(15000);
            con.setReadTimeout(40000);
            if (con.getResponseCode() != 200) return -1;
            String t = text(con.getInputStream());
            if (t.length() < 5000) return -1;
            FileOutputStream o = new FileOutputStream(file(c, id));
            o.write(t.getBytes("UTF-8"));
            o.close();
            prefs(c).edit().putLong("at_" + id, System.currentTimeMillis()).apply();
            reload(c);
            return count();
        } catch (Exception e) {
            return -1;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    public static void remove(Context c, String id) {
        if (list(id) == null) return;
        file(c, id).delete();
        reload(c);
    }

    static synchronized void reload(Context c) {
        loaded = false;
        load(c);
    }

    public static boolean has(Context c, String id) { return file(c, id).exists(); }

    public static int size(String id) { Integer n = sizes.get(id); return n == null ? 0 : n; }

    // ---------- removing tracking tags from links ----------

    static final Set<String> TRACK = new HashSet<String>(java.util.Arrays.asList(
            "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "mc_eid", "mc_cid", "yclid", "igshid", "igsh",
            "twclid", "ttclid", "li_fat_id", "_hsenc", "_hsmi", "mkt_tok", "oly_anon_id", "oly_enc_id", "vero_id", "vero_conv",
            "s_kwcid", "ef_id", "_openstat", "srsltid"));

    /** Removes click-tracking tags (utm_*, fbclid, gclid ...) from a web address. Returns the same text if nothing changes. */
    public static String clean(String url) {
        if (url == null) return null;
        int q = url.indexOf('?');
        if (q < 0) return url;
        int hash = url.indexOf('#', q);
        String base = url.substring(0, q);
        String query = hash < 0 ? url.substring(q + 1) : url.substring(q + 1, hash);
        String frag = hash < 0 ? "" : url.substring(hash);
        StringBuilder keep = new StringBuilder();
        boolean changed = false;
        for (String part : query.split("&")) {
            if (part.length() == 0) continue;
            int eq = part.indexOf('=');
            String key = (eq < 0 ? part : part.substring(0, eq)).toLowerCase();
            if (key.startsWith("utm_") || TRACK.contains(key)) { changed = true; continue; }
            if (keep.length() > 0) keep.append('&');
            keep.append(part);
        }
        if (!changed) return url;
        return base + (keep.length() > 0 ? "?" + keep : "") + frag;
    }
}
