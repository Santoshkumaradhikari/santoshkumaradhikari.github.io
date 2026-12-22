package np.com.santoshkumaradhikari.browser.gecko;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Host checks for the 0.3.43 Cast button (CastMedia). Run: java CastChecks */
public final class CastChecks {
    static int pass, fail;
    static void ok(boolean c, String what) { if (c) pass++; else { fail++; System.out.println("FAIL " + what); } }
    static void eq(Object a, Object b, String what) { ok(a == null ? b == null : a.equals(b), what + " (got " + a + ", want " + b + ")"); }

    static final Predicate<String> OWN = h -> h != null && (h.endsWith("vimeo.com") || h.endsWith("vimeocdn.com") || h.endsWith("twitch.tv")
            || h.endsWith("youtube.com") || h.endsWith("googlevideo.com"));

    static CastMedia.Info info(String url, boolean blob, boolean drm, long ms, String kind, boolean live) {
        return CastMedia.info(url + "\n" + (blob ? 1 : 0) + "\n" + (drm ? 1 : 0) + "\n" + ms + "\n" + kind + "\n" + (live ? 1 : 0) + "\nA title");
    }
    static List<String[]> seen(String[]... rows) { List<String[]> l = new ArrayList<>(); for (String[] r : rows) l.add(r); return l; }

    public static void main(String[] a) {
        // the page's report
        CastMedia.Info i = info("https://cdn.example.org/v/movie.mp4", false, false, 61500, "video", false);
        eq(i.url, "https://cdn.example.org/v/movie.mp4", "info url");
        eq(i.ms, 61500L, "info ms");
        eq(i.title, "A title", "info title");
        eq(CastMedia.info(null).url, "", "empty info");
        eq(CastMedia.info("x\n1").url, "", "short info");
        eq(CastMedia.info("u\n0\n0\nNaN\nvideo\n0\nt").ms, 0L, "bad position");
        eq(CastMedia.info("u\n0\n0\n-5\naudio\n0\nt").ms, 0L, "negative position");
        eq(CastMedia.info("u\n0\n0\n5\naudio\n0\nt").kind, "audio", "audio kind");
        eq(CastMedia.info("u\n0\n0\n5\nzzz\n0\nt").kind, "video", "unknown kind");

        // what a TV can open
        ok(CastMedia.castable("https://cdn.example.org/a.mp4"), "https file");
        ok(CastMedia.castable("http://radio.example.net/live.mp3"), "http file");
        ok(!CastMedia.castable("blob:https://example.org/1234"), "blob");
        ok(!CastMedia.castable("data:video/mp4;base64,AAAA"), "data");
        ok(!CastMedia.castable("https://user:pw@example.org/a.mp4"), "user info");
        ok(!CastMedia.castable("https://localhost/a.mp4"), "localhost");
        ok(!CastMedia.castable("http://127.0.0.1:8080/a.mp4"), "loopback");
        ok(!CastMedia.castable("ftp://example.org/a.mp4"), "ftp");
        ok(!CastMedia.castable("https://www.netflix.com/watch/1"), "netflix");
        ok(!CastMedia.castable("https://www.youtube.com/watch?v=abc"), "youtube page");
        ok(!CastMedia.castable("https://e.org/" + "a".repeat(8200)), "too long");
        ok(!CastMedia.castable(null), "null");

        // content types
        eq(CastMedia.mime("https://e.org/s/master.m3u8?t=1", null, false), "application/x-mpegURL", "hls path");
        eq(CastMedia.mime("https://e.org/s/play", "application/vnd.apple.mpegurl", false), "application/x-mpegURL", "hls type");
        eq(CastMedia.mime("https://e.org/s/play", null, true), "application/x-mpegURL", "hls flag");
        eq(CastMedia.mime("https://e.org/s/manifest.mpd", null, false), "application/dash+xml", "dash path");
        eq(CastMedia.mime("https://e.org/s/m", "application/dash+xml", false), "application/dash+xml", "dash type");
        eq(CastMedia.mime("https://e.org/a.MP4", null, false), "video/mp4", "mp4 upper");
        eq(CastMedia.mime("https://e.org/a.m4v", null, false), "video/mp4", "m4v");
        eq(CastMedia.mime("https://e.org/a.webm", null, false), "video/webm", "webm");
        eq(CastMedia.mime("https://e.org/a.mp3", null, false), "audio/mpeg", "mp3");
        eq(CastMedia.mime("https://e.org/a.m4a", null, false), "audio/mp4", "m4a");
        eq(CastMedia.mime("https://e.org/a.opus", null, false), "audio/ogg", "opus");
        eq(CastMedia.mime("https://e.org/a.flac", null, false), "audio/flac", "flac");
        eq(CastMedia.mime("https://e.org/a.wav", null, false), "audio/wav", "wav");
        eq(CastMedia.mime("https://e.org/stream", "audio/aacp; charset=x", false), "audio/aacp", "reported audio type");
        eq(CastMedia.mime("https://e.org/seg", "video/mp2t", false), null, "ts piece");
        eq(CastMedia.mime("https://e.org/page.html", "text/html", false), null, "html");
        eq(CastMedia.mime("https://e.org/x", "video/x-matroska", false), null, "mkv");

        // choosing
        CastMedia.Pick p = CastMedia.choose("example.org", OWN, info("https://cdn.example.org/v/movie.mp4", false, false, 61500, "video", false), seen());
        eq(p.kind, CastMedia.DIRECT, "plain file kind");
        eq(p.url, "https://cdn.example.org/v/movie.mp4", "plain file url");
        eq(p.mime, "video/mp4", "plain file mime");
        eq(p.ms, 61500L, "plain file position");
        eq(p.label, "Video file", "plain file label");

        p = CastMedia.choose("example.org", OWN, info("", true, false, 9000, "video", false),
                seen(new String[]{"https://cdn.example.org/hls/master.m3u8", "application/vnd.apple.mpegurl", "1", "-1"},
                     new String[]{"https://cdn.example.org/old.mp4", "video/mp4", "0", "9999999"}));
        eq(p.kind, CastMedia.DIRECT, "blob player uses stream");
        eq(p.url, "https://cdn.example.org/hls/master.m3u8", "newest first");
        eq(p.mime, "application/x-mpegURL", "stream mime");
        eq(p.label, "Stream (HLS)", "stream label");
        eq(p.ms, 9000L, "stream position");

        p = CastMedia.choose("example.org", OWN, info("", true, false, 9000, "video", true),
                seen(new String[]{"https://cdn.example.org/live/index.mpd", "application/dash+xml", "0", "-1"}));
        eq(p.mime, "application/dash+xml", "dash stream");
        eq(p.ms, 0L, "live starts at the live edge");

        p = CastMedia.choose("example.org", OWN, info("", true, false, 0, "video", false),
                seen(new String[]{"https://ads.example.org/preroll.mp4", "video/mp4", "0", "120000"}));
        eq(p.kind, CastMedia.NONE, "short clip skipped");
        eq(p.label, "Built in the page", "built label");

        p = CastMedia.choose("radio.example", OWN, info("", true, false, 0, "audio", false),
                seen(new String[]{"https://radio.example/v.mp4", "video/mp4", "0", "9000000"},
                     new String[]{"https://radio.example/song.mp3", "audio/mpeg", "0", "4000000"}));
        eq(p.url, "https://radio.example/song.mp3", "music player picks the music file");
        eq(p.label, "Audio file", "audio label");

        p = CastMedia.choose("radio.example", OWN, info("https://radio.example/ep1.mp3", false, false, 1000, "audio", false), seen());
        eq(p.mime, "audio/mpeg", "audio element file");

        p = CastMedia.choose("example.org", OWN, info("https://cdn.example.org/a.mp4", false, true, 0, "video", false), seen());
        eq(p.kind, CastMedia.DRM, "protected player");
        p = CastMedia.choose("www.netflix.com", OWN, info("", true, false, 0, "video", false), seen());
        eq(p.kind, CastMedia.DRM, "netflix");
        p = CastMedia.choose("m.youtube.com", OWN, info("", true, false, 5000, "video", false), seen());
        eq(p.kind, CastMedia.YOUTUBE, "youtube");
        p = CastMedia.choose("vimeo.com", OWN, info("", true, false, 0, "video", false),
                seen(new String[]{"https://x.vimeocdn.com/a.m3u8", "", "1", "-1"}));
        eq(p.kind, CastMedia.OWN, "own player site");
        p = CastMedia.choose("blog.example", OWN, info("", true, false, 0, "video", false),
                seen(new String[]{"https://x.vimeocdn.com/a.m3u8", "", "1", "-1"}));
        eq(p.kind, CastMedia.NONE, "embedded own-player stream not sent");
        p = CastMedia.choose("blog.example", OWN, info("https://user:p@cdn.blog.example/a.mp4", false, false, 0, "video", false), seen());
        eq(p.kind, CastMedia.NONE, "user info never sent");
        p = CastMedia.choose("blog.example", OWN, info("", false, false, 0, "video", false), seen());
        eq(p.label, "No address", "nothing");

        // YouTube hand-off
        eq(CastMedia.youtubeId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=x"), "dQw4w9WgXcQ", "watch id");
        eq(CastMedia.youtubeId("https://m.youtube.com/watch?feature=share&v=dQw4w9WgXcQ"), "dQw4w9WgXcQ", "mobile watch id");
        eq(CastMedia.youtubeId("https://www.youtube.com/shorts/abcdefghijk"), "abcdefghijk", "shorts id");
        eq(CastMedia.youtubeId("https://www.youtube.com/live/abcdefghijk?si=1"), "abcdefghijk", "live id");
        eq(CastMedia.youtubeId("https://youtu.be/abcdefghijk"), "abcdefghijk", "short link");
        eq(CastMedia.youtubeId("https://www.youtube-nocookie.com/embed/abcdefghijk"), "abcdefghijk", "nocookie embed");
        eq(CastMedia.youtubeId("https://www.youtube.com/"), null, "home");
        eq(CastMedia.youtubeId("https://www.youtube.com/watch?v=short"), null, "bad id");
        eq(CastMedia.youtubeId("https://evil.example/watch?v=dQw4w9WgXcQ"), null, "other site");
        eq(CastMedia.youtubeId("https://www.youtube.com.evil.example/watch?v=dQw4w9WgXcQ"), null, "look-alike");
        eq(CastMedia.youtubeId("http://www.youtube.com/watch?v=dQw4w9WgXcQ"), null, "plain http");
        eq(CastMedia.youtubeLink("dQw4w9WgXcQ", 83999), "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=83s", "link with time");
        eq(CastMedia.youtubeLink("dQw4w9WgXcQ", 0), "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "link from start");

        System.out.println("CastChecks: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
