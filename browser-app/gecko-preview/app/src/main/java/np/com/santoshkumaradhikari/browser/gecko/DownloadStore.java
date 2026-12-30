package np.com.santoshkumaradhikari.browser.gecko;

import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Records of files GeckoView handed to the app. GeckoView streams a download to the app
 * (onExternalResponse), so Android's DownloadManager never sees it; this list is what the
 * Downloads screen shows. States reuse DownloadManager's status numbers.
 */
final class DownloadStore {
    static final class Entry {
        long id, when;
        volatile long done, total;          // written by the download thread, read by the Downloads screen
        volatile int state = DownloadManager.STATUS_RUNNING;
        String title = "download", type = "", uri = "", error = "";
        volatile boolean cancel;
        volatile HeldBody steady;           // set while this transfer can be paused
        volatile String hold = "";          // why it is not moving now
        volatile JSONObject part;           // what is needed to continue this file after the app was closed
        volatile boolean canResume;         // only in copies for the screen

        JSONObject json() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("done", done); o.put("total", total); o.put("when", when);
            o.put("state", state); o.put("title", title); o.put("type", type); o.put("uri", uri); o.put("error", error);
            JSONObject kept = part;
            if (kept != null) o.put("part", kept);
            return o;
        }

        static Entry from(JSONObject o) {
            Entry e = new Entry();
            e.id = o.optLong("id"); e.done = o.optLong("done"); e.total = o.optLong("total", -1); e.when = o.optLong("when");
            e.state = o.optInt("state", DownloadManager.STATUS_FAILED); e.title = o.optString("title", "download");
            e.type = o.optString("type", ""); e.uri = o.optString("uri", ""); e.error = o.optString("error", ""); e.part = o.optJSONObject("part");
            // A transfer cannot survive the app being closed: show it as failed instead of stuck.
            if (e.state == DownloadManager.STATUS_RUNNING || e.state == DownloadManager.STATUS_PENDING || e.state == DownloadManager.STATUS_PAUSED) {
                e.state = DownloadManager.STATUS_FAILED; e.error = "Interrupted";
            }
            return e;
        }
    }

    private static final List<Entry> entries = new ArrayList<>();
    private static boolean loaded;

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("nepal_gecko_downloads", Context.MODE_PRIVATE);
    }

    static synchronized void load(Context c) {
        if (loaded) return;
        loaded = true;
        try {
            JSONArray a = new JSONArray(prefs(c).getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) {
                Entry e = Entry.from(a.getJSONObject(i));
                if (PrivateDownloadParts.isPrivate(e.part)) {
                    try { e.done = PrivateDownloadParts.checkedFile(c,e).length(); }
                    catch (java.io.IOException ignored) { }
                }
                entries.add(e);
            }
        } catch (Exception ignored) { }
    }

    static synchronized List<Entry> all(Context c) {
        load(c);
        List<Entry> copy = new ArrayList<>();
        for (Entry e : entries) {
            Entry x = new Entry();
            x.id = e.id; x.done = e.done; x.total = e.total; x.when = e.when; x.state = e.state;
            x.title = e.title; x.type = e.type; x.uri = e.uri; x.error = e.error; x.hold = e.hold; x.steady = e.steady; x.canResume = PrivateDownloadParts.canResume(e.part);
            copy.add(x);
        }
        return copy;
    }

    static synchronized Entry start(Context c, String title, String type, long total) {
        load(c);
        Entry e = new Entry();
        e.id = System.currentTimeMillis();
        for (Entry x : entries) if (x.id >= e.id) e.id = x.id + 1;
        e.title = title; e.type = type == null ? "" : type; e.total = total; e.when = System.currentTimeMillis();
        entries.add(e);
        save(c);
        return e;
    }

    static synchronized Entry live(long id) {
        for (Entry e : entries) if (e.id == id) return e;
        return null;
    }

    /** Connects a transfer that can be paused with its record (before the first read). */
    static void follow(Entry e, java.io.InputStream body) {
        if (!(body instanceof HeldBody)) return;
        final HeldBody s = (HeldBody) body;
        s.attach(() -> e.cancel, () -> {
            int now = s.state();
            e.hold = now == HeldBody.PAUSED ? "Paused" : now == HeldBody.RECONNECTING ? "Reconnecting…"
                    : now == HeldBody.STALLED ? "No connection · Resume in Downloads" : "";
            e.state = now == HeldBody.GOING ? DownloadManager.STATUS_RUNNING : DownloadManager.STATUS_PAUSED;
        });
        e.steady = s;
    }

    /** Saves where the file comes from and where its part is, so that it can go on after the app was closed. */
    static synchronized void keep(Context c, Entry e, SteadyBody from, android.net.Uri file) {
        if (from.address == null) return;
        try {
            e.part = new JSONObject().put("address", from.address).put("referer", from.referer).put("engine", from.byEngine)
                    .put("validator", from.validator).put("total", from.total).put("file", file.toString());
        } catch (Exception x) { e.part = null; }
        save(c, true);
    }

    /** Private file journal must be durable before the first byte is consumed. */
    static synchronized void keepPrivate(Context c, Entry e, java.io.InputStream body, java.io.File file)
            throws java.io.IOException {
        try {
            JSONObject p = new JSONObject().put("private_part", true).put("ready", false)
                    .put("file", android.net.Uri.fromFile(file).toString()).put("total", e.total);
            if (body instanceof SteadyBody && ((SteadyBody) body).address != null) {
                SteadyBody from = (SteadyBody) body;
                p.put("resumable", true).put("address", from.address).put("referer", from.referer)
                        .put("engine", from.byEngine).put("validator", from.validator).put("total", from.total);
            } else p.put("resumable", false);
            e.part = p;
            if (!save(c, true)) { e.part=null; throw new java.io.IOException("Could not keep the private download journal"); }
        } catch (org.json.JSONException err) { throw new java.io.IOException("Invalid download journal", err); }
    }

    /** Record complete private bytes before touching MediaStore. */
    static synchronized void markReady(Context c, Entry e, long length) throws java.io.IOException {
        if (!PrivateDownloadParts.isPrivate(e.part)) throw new java.io.IOException("Missing private download journal");
        JSONObject old = e.part;
        try {
            e.part = new JSONObject(old.toString()).put("ready", true).put("total", length);
            e.done = length; e.total = length;
            if (!save(c, true)) throw new java.io.IOException("Could not keep completed download journal");
        } catch (org.json.JSONException err) { e.part=old; throw new java.io.IOException("Invalid completed download", err); }
    }

    static synchronized void journalPublish(Context c, Entry e, android.net.Uri uri) throws java.io.IOException {
        if (!PrivateDownloadParts.isPrivate(e.part)) throw new java.io.IOException("Missing private download journal");
        JSONObject old = e.part;
        try {
            e.part = new JSONObject(old.toString()).put("publish_uri", uri.toString());
            if (!save(c, true)) { e.part=old; throw new java.io.IOException("Could not keep pending destination"); }
        } catch (org.json.JSONException err) { e.part=old; throw new java.io.IOException("Invalid pending destination", err); }
    }

    /** A committed visible destination is never replaced if journal persistence fails. */
    static synchronized void finishPublished(Context c, Entry e, android.net.Uri uri, String name, long bytes)
            throws java.io.IOException {
        JSONObject old = e.part;
        String oldTitle=e.title, oldUri=e.uri;
        int oldState=e.state; long oldWhen=e.when;
        e.part=null; e.uri=uri.toString(); if(name!=null&&!name.isEmpty())e.title=name;
        e.done=bytes; e.total=bytes; e.state=DownloadManager.STATUS_SUCCESSFUL; e.error="";
        e.steady=null; e.hold="";e.when=System.currentTimeMillis();
        if (!save(c, true)) {
            e.part=old;e.title=oldTitle;e.uri=oldUri;e.state=oldState;e.when=oldWhen;
            throw new java.io.IOException("Could not save completed download record; the private copy is kept");
        }
    }

    /** A broken connection keeps the part; a cancelled, changed or refused file does not. */
    static boolean keepsPart(Entry e, Throwable why) {
        if (e.part == null || e.cancel || why instanceof HeldBody.Gone) return false;
        if (PrivateDownloadParts.isPrivate(e.part)) return PrivateDownloadParts.canResume(e.part);
        return why instanceof java.io.IOException;
    }

    private static void dropPart(Context c, Entry e) {
        JSONObject kept = e.part;
        if (kept == null || e.state != DownloadManager.STATUS_FAILED) return;
        if (PrivateDownloadParts.isPrivate(kept)) PrivateDownloadParts.discard(c,e);
        else discard(c, android.net.Uri.parse(kept.optString("file")));
        e.part = null;
    }

    /** Deletes an unfinished file: a plain ".part" on Android 8 and 9, an entry of the media store after that. */
    static void discard(Context c, android.net.Uri file) {
        try {
            if ("file".equals(file.getScheme())) { PartFile.drop(PrivateDownloadParts.verifyLegacyFile(file).getPath()); return; }
            if (android.os.Build.VERSION.SDK_INT >= 29) c.getContentResolver().delete(PrivateDownloadParts.verifyLegacyMedia(c,file), null, null);
        } catch (java.io.IOException | RuntimeException ignored) { }
    }

    static String detail(Entry e) {
        return !e.hold.isEmpty() ? e.hold : "Cancelled".equals(e.error) ? "Download cancelled" : e.part != null ? "Interrupted · resume in Downloads" : "Download failed";
    }

    static synchronized void finish(Context c, Entry e) {
        e.steady = null; e.hold = "";
        e.when = System.currentTimeMillis();
        save(c, PrivateDownloadParts.isPrivate(e.part));
    }

    static synchronized void remove(Context c, long id) {
        load(c);
        for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).id == id) dropPart(c, entries.remove(i));
        save(c);
    }

    static synchronized void clear(Context c) {
        load(c);
        for (Entry e : entries) dropPart(c, e);
        entries.clear();
        save(c);
    }

    private static void save(Context c) { save(c, false); }
    private static boolean save(Context c, boolean durable) {
        JSONArray a = new JSONArray();
        int start = Math.max(0, entries.size() - 300);
        try {
            for (int i = 0; i < entries.size(); i++) {
                Entry e=entries.get(i);
                if (i >= start || e.part != null || e.state == DownloadManager.STATUS_RUNNING || e.state == DownloadManager.STATUS_PAUSED)
                    a.put(e.json());
            }
        } catch (Exception err) { return false; }
        SharedPreferences.Editor ed=prefs(c).edit().putString("list", a.toString());
        if(durable)return ed.commit();
        ed.apply();return true;
    }
}
