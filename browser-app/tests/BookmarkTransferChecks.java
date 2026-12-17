package np.com.santoshkumaradhikari.browser;

import org.json.JSONArray;
import org.json.JSONObject;

public final class BookmarkTransferChecks {
    private static JSONObject row(String url, String title) throws Exception {
        return new JSONObject().put("url", url).put("title", title).put("t", 42);
    }
    private static void check(boolean pass) {
        if (!pass) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        JSONArray input = new JSONArray().put(row("https://example.org/news#today", "नेपाली\nपात्रो"))
                .put(row("https://example.org/news#today", "duplicate"))
                .put(row("javascript:alert(1)", "script"))
                .put(row("file:///etc/passwd", "file"))
                .put(row("https://user:password@example.org/", "credentials"))
                .put(row("https:///missing-host", "hostless"))
                .put(row("https://else.example/guide?q=abc", "guide"));
        JSONArray accepted = BookmarkTransfer.validRows(new JSONArray(input.toString()));
        check(accepted.length() == 3);
        check(accepted.getJSONObject(0).getString("title").equals("नेपाली पात्रो"));
        check(accepted.getJSONObject(0).getLong("t") == 42);
        check(accepted.getJSONObject(0).getString("url").endsWith("#today"));
        JSONArray current = new JSONArray().put(row("https://else.example/guide?q=abc", "my label"));
        JSONArray merged = BookmarkTransfer.merge(current, accepted);
        check(current.length() == 1);
        check(merged.length() == 2);
        check(merged.getJSONObject(0).getString("title").equals("my label"));
        check(BookmarkTransfer.merge(merged, accepted).length() == merged.length());
        JSONArray full = new JSONArray();
        for (int i = 0; i < BookmarkTransfer.LIMIT; i++) full.put(row("https://example.org/" + i, "item"));
        check(BookmarkTransfer.merge(full, accepted).length() == BookmarkTransfer.LIMIT);
        try { BookmarkTransfer.validRows(full.put(row("https://extra.example", ""))); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { }
        System.out.println("Bookmark transfer checks passed: 10");
    }
}
