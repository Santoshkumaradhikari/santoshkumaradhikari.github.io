package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Nepal Shield: Brave's adblock-rust engine (MPL-2.0, used unmodified as a library) inside the app as native code
 * (libnepal_adblock.so). It reads the same filter list files the Java Shields engine downloads, at the same levels
 * and with the same Adblock-only choice, and answers with a structured decision: block, important, exception,
 * a stand-in file for $redirect rules, and a cleaned address for $removeparam rules. It also gives element hiding
 * for every frame.
 *
 * Whenever the library is missing, fails to build or the phone is short of memory, it stays off and Shields.decide
 * decides alone, exactly as before. Nothing here goes to the network.
 */
final class NepalShield {
    private NepalShield() { }

    /** Changes whenever the saved engine format or the inputs it is built from change meaning. */
    static final String ENGINE = "adblock-rust 0.14.0 · nepal_adblock 0.1.1";
    private static final String DAT = "nepal_shield.dat", KEY = "nepal_shield.key", STATS = "nepal_shield.json";

    private static boolean triedLib, haveLib;
    private static long handle;                          // guarded by lock
    private static final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private static volatile String signature = "", wanted = "", stats = "{}", error = "", from = "";
    private static volatile boolean building, lowMemory;
    private static volatile long checkedAt, readyAt, loadMs;
    static volatile long decisions, blocks, redirects, rewrites, exceptions, cosmeticAsks;

    private static native long nBuild(String[] ids, String[] paths);
    private static native long nLoad(byte[] data, String stats);
    private static native byte[] nSave(long h);
    private static native String nStats(long h);
    private static native String nCheck(long h, String url, String source, String kind, String method);
    private static native String nCosmetic(long h, String url);
    private static native String nHidden(long h, String[] classes, String[] ids, String[] exceptions);
    private static native void nFree(long h);

    static synchronized boolean library() {
        if (!triedLib) {
            triedLib = true;
            try { System.loadLibrary("nepal_adblock"); haveLib = true; }
            catch (Throwable e) { haveLib = false; error = "native library unavailable on this phone"; }
        }
        return haveLib;
    }

    static boolean ready() {
        lock.readLock().lock();
        try { return handle != 0; } finally { lock.readLock().unlock(); }
    }

    /** The filter lists the engine is built from: the same choice as Shields.load (ABP-format lists only). */
    private static ArrayList<String[]> inputs(Context c, int level, boolean adblockOnly) {
        ArrayList<String[]> out = new ArrayList<>();
        for (String[] l : Shields.LISTS) {
            if (!"abp".equals(l[4])) continue;
            if (adblockOnly && Shields.PRIVACY_ONLY.contains(l[0])) continue;
            if (Shields.tier(l) >= Shields.EXTREME && Shields.tier(l) > level) continue;
            File f = Shields.file(c, l[0]);
            if (f.isFile() && f.length() > 0) out.add(new String[]{l[0], f.getAbsolutePath(), f.length() + ":" + f.lastModified()});
        }
        return out;
    }

    private static String signatureOf(ArrayList<String[]> in) {
        StringBuilder b = new StringBuilder(ENGINE);
        for (String[] x : in) b.append('|').append(x[0]).append('=').append(x[2]);
        return b.toString();
    }

    /** The next ensure() looks again at once (after a level, list or Adblock-only change). */
    static void recheck() { checkedAt = 0; }

    /**
     * Cheap and called often: at most every 15 seconds it looks whether the lists, level or Adblock-only choice
     * changed, and if so builds the engine again on its own thread. Pages keep the old engine until the new one is in.
     */
    static void ensure(Context c, int level, boolean adblockOnly, boolean lowMemoryPhone) {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 15000 && !wanted.isEmpty()) return;
        checkedAt = now;
        lowMemory = lowMemoryPhone;
        if (level < Shields.MAXIMUM || lowMemoryPhone || !library()) {
            if (lowMemoryPhone) error = "off on phones with little memory";
            wanted = "off";
            if (ready()) swap(0, "{}", "");
            return;
        }
        final Context app = c.getApplicationContext();
        final ArrayList<String[]> in = inputs(app, level, adblockOnly);
        final String sig = signatureOf(in);
        wanted = sig;
        if (sig.equals(signature) || building) return;
        if (in.isEmpty()) { error = "no filter lists downloaded yet"; return; }
        building = true;
        Thread t = new Thread(() -> {
            try { prepare(app, in, sig); }
            catch (Throwable e) { error = "engine failed: " + e.getClass().getSimpleName(); CrashLog.note(app, "Nepal Shield: " + e); }
            finally { building = false; }
        }, "nepal-shield");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static void prepare(Context c, ArrayList<String[]> in, String sig) throws Exception {
        long t0 = System.currentTimeMillis();
        File dat = new File(c.getFilesDir(), DAT), key = new File(c.getFilesDir(), KEY), st = new File(c.getFilesDir(), STATS);
        long h = 0;
        String how = "";
        if (dat.isFile() && key.isFile() && sig.equals(text(key))) {
            byte[] data = bytes(dat);
            if (data != null) h = nLoad(data, st.isFile() ? text(st) : "{}");
            how = "saved engine";
        }
        if (h == 0) {
            String[] ids = new String[in.size()], paths = new String[in.size()];
            for (int i = 0; i < in.size(); i++) { ids[i] = in.get(i)[0]; paths[i] = in.get(i)[1]; }
            h = nBuild(ids, paths);
            if (h == 0) {
                // New lists the engine cannot use are rolled back to the copies that last worked (ListGuard).
                java.util.List<String> rolled = ListGuard.engineFailed(c, Shields.prefs(c).getString("ns_good", ""), in);
                error = rolled.isEmpty() ? "engine could not be built" : "engine could not use updated lists; restored " + rolled;
                if (!rolled.isEmpty()) recheck();
                return;
            }
            how = "built from lists";
            // Saved for a fast start next time; written beside and then renamed, so a crash never leaves half a file.
            try {
                write(new File(c.getFilesDir(), DAT + ".new"), nSave(h), dat);
                write(new File(c.getFilesDir(), STATS + ".new"), nStats(h).getBytes("UTF-8"), st);
                write(new File(c.getFilesDir(), KEY + ".new"), sig.getBytes("UTF-8"), key);
            } catch (Exception e) { CrashLog.note(c, "Nepal Shield: could not save engine"); }
        }
        loadMs = System.currentTimeMillis() - t0;
        if (!sig.equals(wanted)) { nFree(h); return; }    // turned off or changed again meanwhile
        swap(h, nStats(h), how);
        Shields.prefs(c).edit().putString("ns_good", sig).apply();
        signature = sig;
        error = "";
    }

    private static void swap(long h, String s, String how) {
        long old;
        lock.writeLock().lock();
        try { old = handle; handle = h; stats = s == null ? "{}" : s; from = how; readyAt = h != 0 ? System.currentTimeMillis() : 0; }
        finally { lock.writeLock().unlock(); }
        if (h == 0) signature = "";
        if (old != 0) nFree(old);                        // no reader holds it: they all hold the read lock
    }

    /** YouTube's own hosts are never blocked wholesale by a list; only clear ad and ad-tracking addresses are. */
    static boolean youtubeCore(String host) {
        String h = host == null ? "" : host.toLowerCase(Locale.ROOT);
        return h.equals("youtube.com") || h.endsWith(".youtube.com") || h.equals("googlevideo.com") || h.endsWith(".googlevideo.com")
                || h.equals("ytimg.com") || h.endsWith(".ytimg.com") || h.equals("youtubei.googleapis.com") || h.equals("youtube-nocookie.com")
                || h.endsWith(".youtube-nocookie.com");
    }
    static boolean youtubeAdPath(String url) {
        String u = url == null ? "" : url.toLowerCase(Locale.ROOT);
        return u.contains("/pagead/") || u.contains("/ptracking") || u.contains("/api/stats/ads") || u.contains("get_midroll")
                || u.contains("/ad_break") || u.contains("/adview") || u.contains("ad_status");
    }

    /** The structured decision for one request, or null when the engine is off (then Shields.decide decides). */
    static JSONObject check(String url, String source, String kind, String method, String host) {
        String r;
        lock.readLock().lock();
        try {
            if (handle == 0) return null;
            r = nCheck(handle, url, source == null ? "" : source, kind == null ? "" : kind, method == null ? "GET" : method.toUpperCase(Locale.ROOT));
        } catch (Throwable e) { return null; }
        finally { lock.readLock().unlock(); }
        try {
            JSONObject o = new JSONObject(r == null ? "{}" : r);
            decisions++;
            if (youtubeCore(host) && !youtubeAdPath(url)) { o.remove("b"); o.remove("r"); o.remove("u"); }
            if (o.optBoolean("b")) blocks++;
            if (o.has("r")) redirects++;
            if (o.has("u")) rewrites++;
            if (o.optBoolean("x")) exceptions++;
            return o;
        } catch (Exception e) { return null; }
    }

    static String cosmetic(String url) {
        lock.readLock().lock();
        try { cosmeticAsks++; return handle == 0 ? "" : nCosmetic(handle, url); }
        catch (Throwable e) { return ""; }
        finally { lock.readLock().unlock(); }
    }

    static String hidden(JSONArray classes, JSONArray ids, JSONArray exceptions) {
        lock.readLock().lock();
        try { return handle == 0 ? "[]" : nHidden(handle, arr(classes, 4000), arr(ids, 4000), arr(exceptions, 4000)); }
        catch (Throwable e) { return "[]"; }
        finally { lock.readLock().unlock(); }
    }

    /** For Shields › Engine in the panel. */
    static String statusJson() {
        StringBuilder b = new StringBuilder("{\"engine\":").append(JSONObject.quote(ENGINE));
        b.append(",\"native\":").append(ready()).append(",\"library\":").append(haveLib || !triedLib);
        b.append(",\"building\":").append(building).append(",\"lowMemory\":").append(lowMemory);
        b.append(",\"from\":").append(JSONObject.quote(from)).append(",\"error\":").append(JSONObject.quote(error));
        b.append(",\"ms\":").append(loadMs).append(",\"since\":").append(readyAt);
        b.append(",\"decisions\":").append(decisions).append(",\"blocks\":").append(blocks).append(",\"redirects\":").append(redirects)
                .append(",\"rewrites\":").append(rewrites).append(",\"exceptions\":").append(exceptions).append(",\"cosmetic\":").append(cosmeticAsks);
        String s = stats;
        b.append(",\"stats\":").append(s != null && s.startsWith("{") ? s : "{}").append('}');
        return b.toString();
    }

    private static String[] arr(JSONArray a, int max) {
        int n = a == null ? 0 : Math.min(a.length(), max);
        String[] out = new String[n];
        for (int i = 0; i < n; i++) { String v = a.optString(i, ""); out[i] = v.length() > 200 ? v.substring(0, 200) : v; }
        return out;
    }
    private static byte[] bytes(File f) {
        if (f.length() > 256L * 1024 * 1024) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0, n;
            while (off < b.length && (n = in.read(b, off, b.length - off)) > 0) off += n;
            return off == b.length ? b : null;
        } catch (Exception e) { return null; }
    }
    private static String text(File f) {
        byte[] b = bytes(f);
        try { return b == null ? "" : new String(b, "UTF-8"); } catch (Exception e) { return ""; }
    }
    private static void write(File tmp, byte[] data, File dest) throws Exception {
        try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(data); o.getFD().sync(); }
        if (!tmp.renameTo(dest)) { dest.delete(); if (!tmp.renameTo(dest)) throw new java.io.IOException("rename"); }
    }
}
