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
            for (int i = 0; i < a.length(); i++) entries.add(Entry.from(a.getJSONObject(i)));
        } catch (Exception ignored) { }
    }

    static synchronized List<Entry> all(Context c) {
        load(c);
        List<Entry> copy = new ArrayList<>();
        for (Entry e : entries) {
            Entry x = new Entry();
            x.id = e.id; x.done = e.done; x.total = e.total; x.when = e.when; x.state = e.state;
            x.title = e.title; x.type = e.type; x.uri = e.uri; x.error = e.error; x.hold = e.hold; x.steady = e.steady; x.canResume = e.part != null;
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
        save(c);
    }

    /** A broken connection keeps the part; a cancelled, changed or refused file does not. */
    static boolean keepsPart(Entry e, Throwable why) {
        return e.part != null && !e.cancel && e.done > 0 && why instanceof java.io.IOException && !(why instanceof HeldBody.Gone);
    }

    private static void dropPart(Context c, Entry e) {
        JSONObject kept = e.part;
        if (kept == null || e.state != DownloadManager.STATUS_FAILED) return;
        e.part = null;
        discard(c, android.net.Uri.parse(kept.optString("file")));
    }

    /** Deletes an unfinished file: a plain ".part" on Android 8 and 9, an entry of the media store after that. */
    static void discard(Context c, android.net.Uri file) {
        if ("file".equals(file.getScheme())) { PartFile.drop(file.getPath()); return; }
        try { c.getContentResolver().delete(file, null, null); } catch (RuntimeException ignored) { }
    }

    static String detail(Entry e) {
        return !e.hold.isEmpty() ? e.hold : "Cancelled".equals(e.error) ? "Download cancelled" : e.part != null ? "Interrupted · resume in Downloads" : "Download failed";
    }

    static synchronized void finish(Context c, Entry e) {
        e.steady = null; e.hold = "";
        e.when = System.currentTimeMillis();
        save(c);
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

    private static void save(Context c) {
        JSONArray a = new JSONArray();
        int start = Math.max(0, entries.size() - 300);
        try { for (int i = start; i < entries.size(); i++) a.put(entries.get(i).json()); } catch (Exception ignored) { }
        prefs(c).edit().putString("list", a.toString()).apply();
    }
}
