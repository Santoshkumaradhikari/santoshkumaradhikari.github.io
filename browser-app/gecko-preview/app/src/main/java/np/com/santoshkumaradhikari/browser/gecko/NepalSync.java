package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.HttpsURLConnection;

/**
 * Nepal Browser sync (0.3.42): bookmarks and quick links, settings and (if you turn it on) history, end-to-end
 * encrypted between your own phones.
 *
 * How it works:
 *  - The first phone makes a random 256-bit sync key (SyncCrypto). It is kept in Android Keystore-sealed storage and
 *    shown to you as a sync code; another phone joins by typing that code. It never goes to any server.
 *  - Each kind of data is one sealed record (AES-256-GCM) in the Supabase table nb_sync, which row-level security
 *    lets only your own account read or write. The server sees encrypted bytes, their size and when they changed.
 *  - Syncing downloads the records, decrypts them, merges them with this phone's data (SyncMerge: newest change wins,
 *    deletions are remembered), saves the result here and uploads it again if anything changed.
 *  - While sync is on, the account's refresh token is kept (sealed) so the phone stays signed in; turning sync off
 *    or signing out deletes it and the key from this phone.
 */
final class NepalSync {
    private NepalSync() { }

    static final String REST = AccountPilotRules.AUTH.replace("/auth/v1", "/rest/v1/") + "nb_sync";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final java.util.concurrent.ScheduledExecutorService LATER = Executors.newSingleThreadScheduledExecutor();
    static final int HISTORY_MAX = 1000;

    /** Settings that follow you between phones. Device-specific ones (hardware, screen, camera…) stay on each phone. */
    static final String[] BOOLS = {"strip_tracking", "cosmetic", "https_first", "block_3p", "block_popups", "gpc", "save_history", "dark_pages",
            "js", "no_autoplay", "bar_bottom", "sleep_tabs", "no_images", "safe_browsing", "bg_play", "dl_button", "gestures", "zoom_all",
            "yt_header", "pinch_video", "yt_cards", "yt_sponsors", "strict_windows", "yt_skip", "netflix_mute", "yt_mute", "yt_ads_enabled",
            "https_only", "fingerprint_guard", "strict_privacy", "amp_redirect", "debounce", "allow_fb", "allow_x", "allow_linkedin",
            "adblock_only", "yt_hide_shorts", "yt_hide_recs", "yt_hide_comments", "yt_hide_thumbs", "fp_farble", "fp_farble_strict", "cname_uncloak"};
    static final String[] INTS = {"level", "text_zoom"};
    static final String[] STRINGS = {"engine"};

    private static volatile boolean busy;
    private static volatile String status = "", lastError = "";
    private static volatile long debounceAt;
    /** What the app runs after synced changes arrived (set by the app once). */
    static volatile Runnable pendingApplied;

    static SharedPreferences prefs(Context c) { return Shields.prefs(c); }
    static boolean on(Context c) { return prefs(c).getBoolean("sync_on", false); }
    static boolean kind(Context c, String k) { return prefs(c).getBoolean("sync_" + k, !"hist".equals(k)); }

    // ---------- change tracking (called by the app) ----------

    /** A setting changed on this phone: its time decides which phone wins. */
    static void settingChanged(Context c, String key) {
        try {
            SharedPreferences p = prefs(c);
            JSONObject t = new JSONObject(p.getString("sync_t", "{}"));
            t.put(key, System.currentTimeMillis());
            p.edit().putString("sync_t", t.toString()).apply();
        } catch (Exception ignored) { }
        changed(c);
    }

    /** Something was deleted on this phone: remembered so other phones delete it too. */
    static void removed(Context c, String list, String url) {
        if (url == null || url.isEmpty()) return;
        try {
            SharedPreferences p = prefs(c);
            JSONObject g = new JSONObject(p.getString("sync_gone_" + list, "{}"));
            g.put(url, System.currentTimeMillis());
            p.edit().putString("sync_gone_" + list, g.toString()).apply();
        } catch (Exception ignored) { }
        changed(c);
    }

    /** Many deletions at once (clearing history): one write. */
    static void removedAll(Context c, String list, java.util.Collection<String> urls) {
        if (urls.isEmpty()) return;
        try {
            SharedPreferences p = prefs(c);
            JSONObject g = new JSONObject(p.getString("sync_gone_" + list, "{}"));
            long now = System.currentTimeMillis();
            for (String u : urls) if (u != null && !u.isEmpty()) g.put(u, now);
            p.edit().putString("sync_gone_" + list, g.toString()).apply();
        } catch (Exception ignored) { }
        changed(c);
    }

    /** Sync again shortly after local changes (one upload for a burst of edits). */
    static void changed(Context c) {
        if (!on(c)) return;
        final Context app = c.getApplicationContext();
        long at = System.currentTimeMillis();
        debounceAt = at;
        LATER.schedule(() -> { if (debounceAt == at) IO.execute(() -> syncBlocking(app, pendingApplied)); }, 15, java.util.concurrent.TimeUnit.SECONDS);
    }

    // ---------- turning sync on and off ----------

    interface Done { void done(String message, boolean ok); }

    static void start(Context c, Runnable applied, Done done) {
        final Context app = c.getApplicationContext();
        IO.execute(() -> {
            try {
                String access = AccountPilotActivity.accessToken();
                if (access == null) { done.done("Sign in with Google first.", false); return; }
                if (meta(access) != null) {
                    done.done("Your account already has synced data. Join with the sync code from your other phone, or delete the synced data to start again.", false);
                    return;
                }
                byte[] key = SyncCrypto.newKey();
                stampAllSettings(app);
                enable(app, key);
                String r = syncBlocking(app, applied);
                done.done(r == null ? "Sync is on. Write down your sync code to add another phone." : r, r == null);
            } catch (Exception e) { done.done("Could not start sync. Check the connection and try again.", false); }
        });
    }

    static void join(Context c, String code, Runnable applied, Done done) {
        final Context app = c.getApplicationContext();
        IO.execute(() -> {
            try {
                byte[] key = SyncCrypto.parseCode(code);
                if (key == null) { done.done("That sync code is not right. Check it for typos.", false); return; }
                String access = AccountPilotActivity.accessToken();
                if (access == null) { done.done("Sign in with Google first, with the same account as your other phone.", false); return; }
                JSONObject m = meta(access);
                if (m == null) { done.done("No synced data on this account yet. Start sync on your other phone first.", false); return; }
                if (!SyncCrypto.CHECK.equals(SyncCrypto.open(key, "meta", m.optString("ciphertext")))) {
                    done.done("This sync code does not belong to this account's synced data.", false);
                    return;
                }
                enable(app, key);
                String r = syncBlocking(app, applied);
                done.done(r == null ? "This phone joined sync." : r, r == null);
            } catch (Exception e) { done.done("Could not join sync. Check the connection and try again.", false); }
        });
    }

    private static void enable(Context app, byte[] key) {
        SharedPreferences p = prefs(app);
        SecureStore.put(p, "sync_key_w", android.util.Base64.encodeToString(key, android.util.Base64.NO_WRAP));
        String rt = AccountPilotActivity.refreshToken();
        if (rt != null) SecureStore.put(p, "sync_rt_w", rt);
        p.edit().putBoolean("sync_on", true).putString("sync_key_id", SyncCrypto.keyId(key)).commit();
    }

    /** Sync off on this phone: the key and the sign-in are deleted here. Synced data stays for your other phones. */
    static void off(Context c) {
        SharedPreferences p = prefs(c);
        SecureStore.forget(p, "sync_key_w", "sync_rt_w");
        p.edit().putBoolean("sync_on", false).remove("sync_key_id").apply();
        status = "Sync is off on this phone.";
        lastError = "";
    }

    /** Deletes every synced record of this account from the server, then turns sync off here. */
    static void deleteServer(Context c, Done done) {
        final Context app = c.getApplicationContext();
        IO.execute(() -> {
            try {
                String access = ensureAccess(app);
                String uid = AccountPilotActivity.userId();
                if (access == null || uid == null) { done.done("Sign in with Google first.", false); return; }
                http("DELETE", "?user_id=eq." + uid, null, access, "return=minimal");
                off(app);
                done.done("Synced data deleted from the server. Sync is off on this phone.", true);
            } catch (Exception e) { done.done("Could not delete the synced data. Check the connection and try again.", false); }
        });
    }

    /** The sync code for adding another phone, or null when sync is off. */
    static String code(Context c) {
        byte[] k = key(c);
        return k == null ? null : SyncCrypto.code(k);
    }

    static void syncNow(Context c, Runnable applied, Done done) {
        final Context app = c.getApplicationContext();
        IO.execute(() -> {
            String r = syncBlocking(app, applied);
            if (done != null) done.done(r == null ? "Synced." : r, r == null);
        });
    }

    /** A new sign-in while sync is on: keep its refresh token instead of the old one. */
    static void signedIn(Context c, String refresh) {
        if (on(c) && refresh != null) SecureStore.put(prefs(c), "sync_rt_w", refresh);
    }

    // ---------- the sync itself (on the IO thread) ----------

    private static byte[] key(Context c) {
        String b = SecureStore.get(prefs(c), "sync_key_w");
        try { return b == null ? null : android.util.Base64.decode(b, android.util.Base64.NO_WRAP); } catch (Exception e) { return null; }
    }

    private static String ensureAccess(Context c) {
        String a = AccountPilotActivity.accessToken();
        if (a != null) return a;
        String rt = SecureStore.get(prefs(c), "sync_rt_w");
        if (rt == null) return null;
        String next = AccountPilotActivity.refreshWith(rt);
        if (next != null) SecureStore.put(prefs(c), "sync_rt_w", next);
        return AccountPilotActivity.accessToken();
    }

    /** Returns null when everything synced, otherwise a message for the account page. */
    static synchronized String syncBlocking(Context c, Runnable applied) {
        if (!on(c)) return "Sync is off.";
        busy = true;
        try {
            byte[] key = key(c);
            if (key == null) { off(c); return fail("The sync key on this phone was lost. Join again with your sync code."); }
            String access = ensureAccess(c);
            if (access == null) return fail("Sign in with Google again to keep syncing.");
            JSONArray rows = new JSONArray(http("GET", "?select=kind,item_id,ciphertext,updated_at", null, access, null));
            Map<String, String> remote = new LinkedHashMap<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject o = rows.optJSONObject(i);
                if (o != null && "all".equals(o.optString("item_id"))) remote.put(o.optString("kind"), o.optString("ciphertext"));
            }
            if (remote.containsKey("meta")) {
                if (!SyncCrypto.CHECK.equals(SyncCrypto.open(key, "meta", remote.get("meta"))))
                    return fail("This phone's sync code no longer matches your account's synced data. Turn sync off and join again.");
            } else upload(access, "meta", SyncCrypto.seal(key, "meta", SyncCrypto.CHECK));
            long now = System.currentTimeMillis();
            boolean changedHere = false;
            StringBuilder counts = new StringBuilder();
            String[][] kinds = {{"bm", "bookmarks"}, {"bm", "quick"}, {"set", "settings"}, {"hist", "history"}};
            for (String[] k : kinds) {
                if (!kind(c, k[0])) continue;
                Map<String, SyncMerge.Item> theirs = new LinkedHashMap<>();
                if (remote.containsKey(k[1])) {
                    String plain = SyncCrypto.open(key, k[1], remote.get(k[1]));
                    if (plain == null) return fail("Synced " + k[1] + " could not be decrypted. Nothing was changed.");
                    theirs = decode(plain);
                }
                Map<String, SyncMerge.Item> mine = local(c, k[1]);
                Map<String, SyncMerge.Item> merged = trim(SyncMerge.merge(mine, theirs, now), k[1]);
                if (!SyncMerge.equal(merged, mine)) { applyLocal(c, k[1], merged); changedHere = true; }
                if (!SyncMerge.equal(merged, theirs)) upload(access, k[1], SyncCrypto.seal(key, k[1], encode(merged)));
                int alive = 0;
                for (SyncMerge.Item x : merged.values()) if (!x.gone) alive++;
                counts.append(counts.length() > 0 ? ", " : "").append(alive).append(' ').append(k[1]);
            }
            prefs(c).edit().putLong("sync_last", now).putString("sync_counts", counts.toString()).apply();
            status = "Synced · " + counts;
            lastError = "";
            if (changedHere && applied != null) applied.run();
            return null;
        } catch (Exception e) {
            return fail("Sync did not finish (" + e.getClass().getSimpleName() + "). It will try again.");
        } finally { busy = false; }
    }

    private static String fail(String m) { lastError = m; status = m; return m; }

    private static JSONObject meta(String access) throws Exception {
        JSONArray a = new JSONArray(http("GET", "?select=ciphertext&kind=eq.meta&item_id=eq.all", null, access, null));
        return a.length() > 0 ? a.optJSONObject(0) : null;
    }

    private static void upload(String access, String kind, String sealed) throws Exception {
        if (sealed.length() > 400000) throw new IOException("too large");
        JSONArray body = new JSONArray().put(new JSONObject().put("kind", kind).put("item_id", "all").put("ciphertext", sealed));
        http("POST", "?on_conflict=user_id,kind,item_id", body.toString(), access, "resolution=merge-duplicates,return=minimal");
    }

    // ---------- this phone's data as sync items ----------

    private static Map<String, SyncMerge.Item> local(Context c, String kind) throws Exception {
        SharedPreferences p = prefs(c);
        Map<String, SyncMerge.Item> m = new LinkedHashMap<>();
        if ("settings".equals(kind)) {
            JSONObject times = new JSONObject(p.getString("sync_t", "{}"));
            Map<String, ?> all = p.getAll();
            for (String k : BOOLS) if (all.get(k) instanceof Boolean) m.put(k, new SyncMerge.Item(k, "b:" + all.get(k), times.optLong(k, 0), false));
            for (String k : INTS) if (all.get(k) instanceof Integer) m.put(k, new SyncMerge.Item(k, "i:" + all.get(k), times.optLong(k, 0), false));
            for (String k : STRINGS) if (all.get(k) instanceof String) m.put(k, new SyncMerge.Item(k, "s:" + all.get(k), times.optLong(k, 0), false));
            return m;
        }
        JSONArray rows = new JSONArray(p.getString(kind, "[]"));
        for (int i = 0; i < rows.length(); i++) {
            JSONObject o = rows.optJSONObject(i);
            if (o == null) continue;
            String url = o.optString("url");
            if (!(url.startsWith("http://") || url.startsWith("https://")) || m.containsKey(url)) continue;
            m.put(url, new SyncMerge.Item(url, o.optString("title", url), o.optLong("t", 0), false));
        }
        JSONObject gone = new JSONObject(p.getString("sync_gone_" + kind, "{}"));
        for (java.util.Iterator<String> it = gone.keys(); it.hasNext(); ) {
            String url = it.next();
            long t = gone.optLong(url, 0);
            SyncMerge.Item x = m.get(url);
            if (x == null || x.t < t) m.put(url, new SyncMerge.Item(url, "", t, true));
        }
        return m;
    }

    private static void applyLocal(Context c, String kind, Map<String, SyncMerge.Item> merged) throws Exception {
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor e = p.edit();
        if ("settings".equals(kind)) {
            JSONObject times = new JSONObject(p.getString("sync_t", "{}"));
            for (SyncMerge.Item x : merged.values()) {
                if (x.gone || x.value.length() < 2) continue;
                String v = x.value.substring(2);
                if (x.value.startsWith("b:") && contains(BOOLS, x.key)) e.putBoolean(x.key, Boolean.parseBoolean(v));
                else if (x.value.startsWith("i:") && contains(INTS, x.key)) {
                    int n = Integer.parseInt(v);
                    if ("level".equals(x.key)) n = Math.max(0, Math.min(Shields.PRO, n));
                    if ("text_zoom".equals(x.key)) n = Math.max(50, Math.min(200, n));
                    e.putInt(x.key, n);
                } else if (x.value.startsWith("s:") && contains(STRINGS, x.key) && v.matches("[a-z0-9_-]{1,32}")) e.putString(x.key, v);
                else continue;
                times.put(x.key, x.t);
            }
            e.putString("sync_t", times.toString()).commit();
            return;
        }
        JSONArray rows = new JSONArray();
        for (SyncMerge.Item x : SyncMerge.alive(merged, "history".equals(kind) ? HISTORY_MAX : 5000))
            rows.put(new JSONObject().put("title", x.value.isEmpty() ? x.key : x.value).put("url", x.key).put("t", x.t));
        JSONObject gone = new JSONObject();
        for (SyncMerge.Item x : merged.values()) if (x.gone) gone.put(x.key, x.t);
        e.putString(kind, rows.toString()).putString("sync_gone_" + kind, gone.toString()).commit();
    }

    private static Map<String, SyncMerge.Item> trim(Map<String, SyncMerge.Item> m, String kind) {
        if (!"history".equals(kind)) return m;
        Map<String, SyncMerge.Item> out = new LinkedHashMap<>();
        for (SyncMerge.Item x : SyncMerge.alive(m, HISTORY_MAX)) out.put(x.key, x);
        for (SyncMerge.Item x : m.values()) if (x.gone) out.put(x.key, x);
        return out;
    }

    private static boolean contains(String[] a, String k) { for (String x : a) if (x.equals(k)) return true; return false; }

    private static void stampAllSettings(Context c) throws Exception {
        SharedPreferences p = prefs(c);
        JSONObject t = new JSONObject(p.getString("sync_t", "{}"));
        long now = System.currentTimeMillis();
        Map<String, ?> all = p.getAll();
        for (String[] group : new String[][]{BOOLS, INTS, STRINGS}) for (String k : group) if (all.containsKey(k) && t.optLong(k, 0) == 0) t.put(k, now);
        p.edit().putString("sync_t", t.toString()).commit();
    }

    static String encode(Map<String, SyncMerge.Item> m) throws Exception {
        JSONArray items = new JSONArray();
        for (SyncMerge.Item x : m.values()) items.put(new JSONArray().put(x.key).put(x.value).put(x.t).put(x.gone ? 1 : 0));
        return new JSONObject().put("v", 1).put("items", items).toString();
    }

    static Map<String, SyncMerge.Item> decode(String s) throws Exception {
        Map<String, SyncMerge.Item> m = new LinkedHashMap<>();
        JSONArray items = new JSONObject(s).optJSONArray("items");
        if (items == null) return m;
        for (int i = 0; i < items.length() && i < 20000; i++) {
            JSONArray a = items.optJSONArray(i);
            if (a == null || a.length() < 4) continue;
            String k = a.optString(0);
            if (k.isEmpty() || k.length() > 4096) continue;
            m.put(k, new SyncMerge.Item(k, a.optString(1).length() > 1000 ? a.optString(1).substring(0, 1000) : a.optString(1), a.optLong(2), a.optInt(3) == 1));
        }
        return m;
    }

    // ---------- Supabase REST ----------

    private static String http(String method, String query, String body, String access, String prefer) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection) new URL(REST + query).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setUseCaches(false);
            c.setRequestMethod(method);
            c.setRequestProperty("apikey", BuildConfig.ACCOUNT_PUBLISHABLE_KEY);
            c.setRequestProperty("Authorization", "Bearer " + access);
            c.setRequestProperty("Accept", "application/json");
            if (prefer != null) c.setRequestProperty("Prefer", prefer);
            if (body != null) {
                byte[] b = body.getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(b.length);
                try (java.io.OutputStream o = c.getOutputStream()) { o.write(b); }
            }
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            if (code == 204) return "[]";
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (out.size() + n > 8 * 1024 * 1024) throw new IOException("too large");
                    out.write(buf, 0, n);
                }
                String s = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
                return s.isEmpty() ? "[]" : s;
            }
        } finally { c.disconnect(); }
    }

    // ---------- for the account page ----------

    static String statusJson(Context c) {
        SharedPreferences p = prefs(c);
        try {
            return new JSONObject().put("on", on(c)).put("busy", busy)
                    .put("signedIn", AccountPilotActivity.accessToken() != null || (on(c) && p.contains("sync_rt_w")))
                    .put("bm", kind(c, "bm")).put("set", kind(c, "set")).put("hist", kind(c, "hist"))
                    .put("last", p.getLong("sync_last", 0)).put("counts", p.getString("sync_counts", ""))
                    .put("status", status).put("error", !lastError.isEmpty()).put("keyId", p.getString("sync_key_id", "")).toString();
        } catch (Exception e) { return "{}"; }
    }

    static void setKind(Context c, String k, boolean v) {
        if (!"bm".equals(k) && !"set".equals(k) && !"hist".equals(k)) return;
        prefs(c).edit().putBoolean("sync_" + k, v).apply();
        if (v) changed(c);
    }
}
