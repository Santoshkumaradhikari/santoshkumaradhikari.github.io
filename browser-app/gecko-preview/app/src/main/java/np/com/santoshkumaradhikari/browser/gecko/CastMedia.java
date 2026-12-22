package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * "Cast to TV" for whatever is playing (0.3.43). Pure Java, tested on a computer.
 *
 * A Chromecast cannot see the phone's screen or cookies: it must fetch the media itself from an address. This decides,
 * for the page that is open, which address (if any) the TV can play, and what kind of media it is:
 *  - the player's own file address (MP4, WebM, MP3...), when the page plays a plain file;
 *  - otherwise a stream playlist the page loaded (HLS .m3u8 or DASH .mpd), newest first;
 *  - YouTube goes to the YouTube app, which casts by itself;
 *  - copy-protected (DRM) players and the big subscription services cannot be cast by anyone but their own apps;
 *  - services that keep their videos to their own player (Vimeo, Twitch, Facebook...) have their own Cast icon;
 *  - anything else (players that build the video from pieces with no address) needs screen mirroring.
 */
final class CastMedia {
    private CastMedia() { }

    static final int DIRECT = 1, YOUTUBE = 2, DRM = 3, NONE = 4, OWN = 5;

    static final String[] YOUTUBE_SITES = {"youtube.com", "youtu.be", "youtube-nocookie.com"};
    static final String[] DRM_SITES = {"netflix.com", "nflxvideo.net", "primevideo.com", "disneyplus.com", "hotstar.com",
            "jiohotstar.com", "jiocinema.com", "hulu.com", "max.com", "hbomax.com", "tv.apple.com", "spotify.com",
            "sonyliv.com", "zee5.com", "peacocktv.com", "paramountplus.com", "crunchyroll.com"};

    /** What the page's player reported (page.js castInfo: seven lines). */
    static final class Info {
        String url = "", kind = "video", title = "";
        boolean blob, drm, live;
        long ms;
    }

    static final class Pick {
        final int kind;
        final String url, mime, label;
        final long ms;
        Pick(int kind, String url, String mime, String label, long ms) { this.kind = kind; this.url = url; this.mime = mime; this.label = label; this.ms = ms; }
    }

    static Info info(String raw) {
        Info i = new Info();
        if (raw == null || raw.isEmpty()) return i;
        String[] p = raw.split("\n", 7);
        if (p.length < 7) return i;
        i.url = p[0].length() <= 8192 ? p[0] : "";
        i.blob = "1".equals(p[1]);
        i.drm = "1".equals(p[2]);
        try { i.ms = Math.max(0, Long.parseLong(p[3])); } catch (NumberFormatException e) { i.ms = 0; }
        i.kind = "audio".equals(p[4]) ? "audio" : "video";
        i.live = "1".equals(p[5]);
        i.title = p[6].length() > 200 ? p[6].substring(0, 200) : p[6];
        return i;
    }

    static boolean site(String host, String[] list) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        for (String d : list) if (h.equals(d) || h.endsWith("." + d)) return true;
        return false;
    }

    /** An address a TV on the same network can open by itself. */
    static boolean castable(String url) {
        if (url == null || url.isEmpty() || url.length() > 8192) return false;
        try {
            URI u = URI.create(url);
            String s = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            String h = u.getHost();
            if (!("https".equals(s) || "http".equals(s)) || h == null || u.getRawUserInfo() != null) return false;
            h = h.toLowerCase(Locale.ROOT);
            // "localhost" on the TV is the TV itself, not this phone.
            if (h.equals("localhost") || h.endsWith(".localhost") || h.startsWith("127.") || h.equals("[::1]") || h.equals("0.0.0.0")) return false;
            return !site(h, DRM_SITES) && !site(h, YOUTUBE_SITES);
        } catch (RuntimeException e) { return false; }
    }

    /** The content type Google Cast's media receiver understands, or null when it is not media it can play. */
    static String mime(String url, String reported, boolean hls) {
        if (url == null) return null;
        String path;
        try { path = URI.create(url).getRawPath(); } catch (RuntimeException e) { return null; }
        path = path == null ? "" : path.toLowerCase(Locale.ROOT);
        String type = reported == null ? "" : reported.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if (hls || path.endsWith(".m3u8") || type.contains("mpegurl")) return "application/x-mpegURL";
        if (path.endsWith(".mpd") || type.contains("dash+xml")) return "application/dash+xml";
        if (path.endsWith(".mp4") || path.endsWith(".m4v") || path.endsWith(".mov")) return "video/mp4";
        if (path.endsWith(".webm")) return "video/webm";
        if (path.endsWith(".ogv")) return "video/ogg";
        if (path.endsWith(".mp3")) return "audio/mpeg";
        if (path.endsWith(".m4a") || path.endsWith(".aac")) return "audio/mp4";
        if (path.endsWith(".ogg") || path.endsWith(".oga") || path.endsWith(".opus")) return "audio/ogg";
        if (path.endsWith(".flac")) return "audio/flac";
        if (path.endsWith(".wav")) return "audio/wav";
        if (type.matches("(video|audio)/[a-z0-9.+-]{1,40}") && !type.equals("video/mp2t") && !type.equals("video/x-matroska")) return type;
        return null;
    }

    static String label(String mime) {
        if (mime == null) return "";
        if (mime.toLowerCase(Locale.ROOT).contains("mpegurl")) return "Stream (HLS)";
        if (mime.contains("dash")) return "Stream (DASH)";
        if (mime.startsWith("audio/")) return "Audio file";
        return "Video file";
    }

    static String host(String url) {
        try { String h = URI.create(url).getHost(); return h == null ? null : h.toLowerCase(Locale.ROOT); }
        catch (RuntimeException e) { return null; }
    }

    /**
     * ownCast: sites (page or media server) whose videos stay in their own player.
     * found: what the page loaded, newest first, as {url, reported mime, "1" when HLS, size in bytes or -1}.
     */
    static Pick choose(String pageHost, Predicate<String> ownCast, Info info, List<String[]> found) {
        if (site(pageHost, YOUTUBE_SITES)) return new Pick(YOUTUBE, null, null, "YouTube", info.ms);
        if (info.drm || site(pageHost, DRM_SITES)) return new Pick(DRM, null, null, "Protected", 0);
        if (ownCast.test(pageHost)) return new Pick(OWN, null, null, "Own player", 0);
        long at = info.live ? 0 : info.ms;
        if (castable(info.url) && !ownCast.test(host(info.url))) {
            String m = mime(info.url, null, false);
            if (m != null) return new Pick(DIRECT, info.url, m, label(m), at);
        }
        if (found != null) for (String[] f : found) {
            if (f == null || f.length < 4 || !castable(f[0]) || ownCast.test(host(f[0]))) continue;
            boolean hls = "1".equals(f[2]);
            long size;
            try { size = Long.parseLong(f[3]); } catch (NumberFormatException e) { size = -1; }
            String m = mime(f[0], f[1], hls);
            if (m == null) continue;
            boolean stream = m.toLowerCase(Locale.ROOT).contains("mpegurl") || m.contains("dash");
            if (!stream && size >= 0 && size < 300 * 1024) continue;              // previews and short advert clips
            if (!stream && "audio".equals(info.kind) != m.startsWith("audio/")) continue; // the kind that is playing
            return new Pick(DIRECT, f[0], m, label(m), at);
        }
        return new Pick(NONE, null, null, info.blob ? "Built in the page" : "No address", 0);
    }

    /** The YouTube video id of a watch, Shorts, live or youtu.be page, or null. */
    static String youtubeId(String address) {
        if (address == null || address.length() > 4096) return null;
        try {
            URI u = URI.create(address);
            String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            String path = u.getRawPath() == null ? "" : u.getRawPath();
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getRawUserInfo() != null) return null;
            String id = null;
            if (h.equals("youtu.be")) id = path.length() > 1 ? path.substring(1) : null;
            else if (h.equals("youtube.com") || h.endsWith(".youtube.com")) {
                if ("/watch".equals(path) && u.getRawQuery() != null) {
                    for (String kv : u.getRawQuery().split("&")) if (kv.startsWith("v=")) { id = kv.substring(2); break; }
                } else if (path.startsWith("/shorts/") || path.startsWith("/live/") || path.startsWith("/embed/")) {
                    id = path.substring(path.indexOf('/', 1) + 1);
                }
            } else if (h.equals("youtube-nocookie.com") || h.endsWith(".youtube-nocookie.com")) {
                if (path.startsWith("/embed/")) id = path.substring(7);
            }
            if (id != null && id.contains("/")) id = id.substring(0, id.indexOf('/'));
            return id != null && id.matches("[A-Za-z0-9_-]{11}") ? id : null;
        } catch (RuntimeException e) { return null; }
    }

    static String youtubeLink(String id, long ms) {
        long s = Math.max(0, ms / 1000);
        return "https://www.youtube.com/watch?v=" + id + (s > 0 ? "&t=" + s + "s" : "");
    }
}
