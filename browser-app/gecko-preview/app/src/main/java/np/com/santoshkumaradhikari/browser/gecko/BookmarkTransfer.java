// Copied from browser-app/src/.../BookmarkTransfer.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

final class BookmarkTransfer {
    static final int IMPORT = 4921, EXPORT = 4922, LIMIT = 1000;
    private static final int MAX_BYTES = 16 * 1024 * 1024;

    interface Shelf {
        JSONArray read() throws Exception;
        boolean save(JSONArray rows) throws Exception;
    }

    static boolean pick(Activity activity, boolean export) {
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
        if (export) intent.putExtra(Intent.EXTRA_TITLE, "nepal-browser-bookmarks.json");
        try { activity.startActivityForResult(intent, export ? EXPORT : IMPORT); return true; }
        catch (RuntimeException e) { toast(activity, "No Android file picker is available"); return false; }
    }

    static void finish(Activity activity, int request, int result, Intent data, Shelf shelf, Runnable refresh) {
        if (result != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null || !"content".equals(uri.getScheme())) {
            toast(activity, "Choose a file using Android Files");
            return;
        }
        new Thread(() -> {
            if (request == EXPORT) {
                try {
                    JSONObject document = new JSONObject().put("format", "nepal-browser-bookmarks-v1")
                            .put("bookmarks", validRows(shelf.read()));
                    byte[] encoded = document.toString().getBytes(StandardCharsets.UTF_8);
                    if (encoded.length > MAX_BYTES) throw new IllegalArgumentException();
                    try (OutputStream out = activity.getContentResolver().openOutputStream(uri, "wt")) {
                        if (out == null) throw new IllegalStateException();
                        out.write(encoded);
                    }
                    activity.runOnUiThread(() -> toast(activity, "Bookmark backup saved"));
                } catch (Exception failed) {
                    activity.runOnUiThread(() -> toast(activity, "Could not save bookmark backup"));
                }
                return;
            }
            try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IllegalStateException();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (bytes.size() + n > MAX_BYTES) throw new IllegalArgumentException();
                    bytes.write(buffer, 0, n);
                }
                JSONObject doc = new JSONObject(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString());
                if (!"nepal-browser-bookmarks-v1".equals(doc.getString("format"))) throw new IllegalArgumentException();
                JSONArray imported = validRows(doc.getJSONArray("bookmarks"));
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    try {
                        JSONArray current = shelf.read();
                        JSONArray merged = merge(current, imported);
                        int added = merged.length() - current.length();
                        if (added > 0 && !shelf.save(merged)) throw new IllegalStateException();
                        toast(activity, added > 0 ? "Imported " + added + " bookmark" + (added == 1 ? "" : "s")
                                : "No new bookmarks imported (duplicates, invalid links or limit reached)");
                        refresh.run();
                    } catch (Exception failed) { toast(activity, "Could not save imported bookmarks"); }
                });
            } catch (Exception failed) {
                activity.runOnUiThread(() -> toast(activity, "Could not open a Nepal Browser bookmark backup"));
            }
        }, "bookmark-transfer").start();
    }

    static JSONArray validRows(JSONArray rows) throws Exception {
        if (rows.length() > LIMIT) throw new IllegalArgumentException();
        JSONArray accepted = new JSONArray();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject entry = rows.optJSONObject(i);
            if (entry == null) continue;
            String url = entry.optString("url", "");
            if (url.length() > 4096) continue;
            try {
                URI parsed = new URI(url);
                if (!("https".equalsIgnoreCase(parsed.getScheme()) || "http".equalsIgnoreCase(parsed.getScheme()))
                        || parsed.getHost() == null || parsed.getUserInfo() != null) continue;
            } catch (Exception invalid) { continue; }
            String title = entry.optString("title", "").replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
            if (title.length() > 512) title = title.substring(0, 512);
            accepted.put(new JSONObject().put("url", url).put("title", title.isEmpty() ? url : title)
                    .put("t", Math.max(0, entry.optLong("t", 0))));
        }
        return accepted;
    }

    static JSONArray merge(JSONArray current, JSONArray imported) throws Exception {
        JSONArray merged = new JSONArray();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < current.length(); i++) {
            JSONObject row = current.getJSONObject(i);
            merged.put(row);
            seen.add(row.getString("url"));
        }
        for (int i = 0; i < imported.length() && merged.length() < LIMIT; i++) {
            JSONObject row = imported.getJSONObject(i);
            if (seen.add(row.getString("url"))) merged.put(row);
        }
        return merged;
    }

    private static void toast(Activity activity, String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }
}
