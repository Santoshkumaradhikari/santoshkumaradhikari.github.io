package np.com.santoshkumaradhikari.browser.gecko;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Saves an HLS video (an .m3u8 playlist of short pieces, what most video sites stream instead of one .mp4 file)
 * as one file: the pieces are joined in order, which gives a playable .ts file (MPEG-TS pieces) or .mp4 file
 * (fragmented MP4 pieces with an EXT-X-MAP header). Nothing is decrypted: encrypted and DRM streams are refused,
 * and so are live streams, which never end.
 */
final class HlsStream {
    /** Why a stream cannot be saved, in words for the person. */
    static final class Refused extends IOException { Refused(String m) { super(m); } }
    private static final String PROTECTED = "This stream is protected. You can watch it here, but Nepal Browser can’t save a copy.";

    static final class Variant {
        final String url;
        final int width, height;
        final long average, peak;
        final boolean separateAudio;
        Variant(String url, int width, int height, long average, long peak, boolean separateAudio) {
            this.url = url; this.width = width; this.height = height; this.average = average;
            this.peak = peak; this.separateAudio = separateAudio;
        }
        long rate() { return average > 0 ? average : peak; }
        long estimate(double seconds) {
            // A peak advertised rate is not a reliable average or an exact file size.
            if (average <= 0 || !Double.isFinite(seconds) || seconds <= 0) return -1;
            double bytes = seconds * (average / 8.0);
            return bytes >= Long.MAX_VALUE || bytes < 1 ? -1 : Math.round(bytes);
        }
        String quality() {
            if (width > 0 && height > 0) return height + "p (" + width + " × " + height + ")";
            return height > 0 ? height + "p" : "Original quality";
        }
    }
    static final class Choices {
        final List<Variant> variants;
        final Plan firstPlan;
        Choices(List<Variant> variants, Plan firstPlan) { this.variants = variants; this.firstPlan = firstPlan; }
    }

    static final class Plan {
        final List<String> parts = new ArrayList<>();
        String ext = "ts", mime = "video/mp2t";
        double seconds;
        int height;
    }

    private static final int MAX_PLAYLIST = 4 << 20, MAX_PARTS = 40000;
    private static final Pattern ATTR = Pattern.compile("([A-Z0-9-]+)=(\"[^\"]*\"|[^,]*)");

    private HlsStream() { }

    static boolean web(String u) {
        try {
            URI x = URI.create(u);
            String s = x.getScheme() == null ? "" : x.getScheme().toLowerCase(Locale.ROOT);
            // Home servers (a NAS, Jellyfin) are allowed: only addresses the page itself already loaded get here.
            return ("https".equals(s) || "http".equals(s)) && x.getHost() != null && x.getUserInfo() == null;
        } catch (RuntimeException e) { return false; }
    }

    static Choices inspect(String url, String referer, String agent) throws IOException {
        String text = fetchText(url, referer, agent);
        List<Variant> versions = variants(url, text);
        if (versions.isEmpty()) {
            Variant original = new Variant(url, 0, 0, 0, 0, false);
            return new Choices(java.util.Collections.singletonList(original), mediaPlan(url, text));
        }
        // Validate one ordinary version before showing choices. Never try other variants as a
        // fallback after a refusal. The selected variant is separately validated before saving.
        Variant first = null;
        for (Variant v : versions) if (!v.separateAudio) { first = v; break; }
        if (first == null) throw new Refused("This stream keeps video and audio separate. It can be watched, but the downloader can’t save them together.");
        return new Choices(versions, selected(first, referer, agent));
    }

    static Plan selected(Variant variant, String referer, String agent) throws IOException {
        if (variant.separateAudio) throw new Refused("Separate audio isn’t supported for downloads.");
        Plan result = mediaPlan(variant.url, fetchText(variant.url, referer, agent));
        result.height = variant.height;
        return result;
    }

    private static void refuseProtection(String text) throws Refused {
        for (String line : text.split("\r?\n")) {
            String l = line.trim();
            if (l.equals("#EXT-X-SESSION-KEY") || l.startsWith("#EXT-X-SESSION-KEY:")) throw new Refused(PROTECTED);
            if (l.equals("#EXT-X-KEY") || (l.startsWith("#EXT-X-KEY:") && !"NONE".equals(attr(l, "METHOD")))) throw new Refused(PROTECTED);
        }
    }

    static List<Variant> variants(String url, String text) throws IOException {
        refuseProtection(text);
        List<Variant> versions = new ArrayList<>();
        if (!text.contains("#EXT-X-STREAM-INF")) return versions;
        java.util.Set<String> audioGroups = new java.util.HashSet<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        String[] lines = text.split("\r?\n");
        for (String raw : lines) {
            String l = raw.trim();
            if (l.startsWith("#EXT-X-MEDIA:") && "AUDIO".equals(attr(l, "TYPE")) && attr(l, "URI") != null) {
                String group = attr(l, "GROUP-ID");
                if (group != null) audioGroups.add(group);
            }
        }
        for (int i = 0; i < lines.length; i++) {
            String inf = lines[i].trim();
            if (!inf.startsWith("#EXT-X-STREAM-INF:")) continue;
            String next = null;
            for (int k = i + 1; k < lines.length; k++) {
                String l = lines[k].trim();
                if (l.startsWith("#EXT")) break;
                if (l.isEmpty() || l.startsWith("#")) continue;
                next = resolve(url, l); break;
            }
            if (next == null || !web(next) || !seen.add(next)) continue;
            if (versions.size() >= 128) throw new Refused("Too many download qualities to list safely.");
            String res = attr(inf, "RESOLUTION");
            int w = 0, h = 0;
            if (res != null && res.matches("[0-9]{1,5}x[0-9]{1,5}")) {
                int x = res.indexOf('x');
                w = Integer.parseInt(res.substring(0, x)); h = Integer.parseInt(res.substring(x + 1));
            }
            String audio = attr(inf, "AUDIO");
            versions.add(new Variant(next, w, h, num(attr(inf, "AVERAGE-BANDWIDTH")),
                    num(attr(inf, "BANDWIDTH")), audio != null && audioGroups.contains(audio)));
        }
        if (versions.isEmpty()) throw new Refused("This video stream lists no downloadable versions.");
        versions.sort(java.util.Comparator.comparingInt((Variant v) -> v.height)
                .thenComparingLong(Variant::rate).reversed());
        return versions;
    }

    static Plan mediaPlan(String base, String text) throws IOException {
        refuseProtection(text);
        Plan p = new Plan();
        boolean ended = false, fmp4 = false;
        for (String raw : text.split("\r?\n")) {
            String l = raw.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("#EXT-X-STREAM-INF")) throw new Refused("This video stream could not be read");
            if (l.startsWith("#EXT-X-BYTERANGE")) {
                throw new Refused("This video stream uses a layout the downloader does not support yet");
            } else if (l.startsWith("#EXT-X-MAP:")) {
                String u = attr(l, "URI");
                if (u == null || attr(l, "BYTERANGE") != null) throw new Refused("This video stream uses a layout the downloader does not support yet");
                if (!fmp4) { p.parts.add(resolve(base, u)); fmp4 = true; }
            } else if (l.startsWith("#EXTINF:")) {
                String d = l.substring(8);
                int c = d.indexOf(',');
                try { double n = Double.parseDouble(c >= 0 ? d.substring(0, c) : d); if (Double.isFinite(n) && n > 0) p.seconds += n; } catch (NumberFormatException ignored) { }
            } else if (l.startsWith("#EXT-X-ENDLIST")) {
                ended = true;
            } else if (!l.startsWith("#")) {
                if (p.parts.size() >= MAX_PARTS) throw new Refused("This video is too long to save");
                p.parts.add(resolve(base, l));
            }
        }
        if (!ended) throw new Refused("This is a live stream, so there is no finished video to save");
        if (p.parts.size() <= (fmp4 ? 1 : 0)) throw new Refused("This video stream is empty");
        for (String u : p.parts) if (!web(u)) throw new Refused("This video stream points outside the web");
        if (fmp4) { p.ext = "mp4"; p.mime = "video/mp4"; }
        else {
            String first = p.parts.get(0).toLowerCase(Locale.ROOT);
            if (first.matches("[^?#]+\\.(aac|mp3)([?#].*)?")) { p.ext = first.contains(".mp3") ? "mp3" : "aac"; p.mime = "mp3".equals(p.ext) ? "audio/mpeg" : "audio/aac"; }
        }
        return p;
    }

    interface Pieces { InputStream open(String address) throws IOException; }

    /** All the pieces as one stream, fetched one after another. */
    static InputStream open(Plan p, String referer, String agent, boolean recover) {
        return new Body(p.parts, u -> connect(u, referer, agent).getInputStream(), recover, HeldBody.WAITS);
    }

    /**
     * The pieces of a stream, one after another. Each piece is complete in memory before any of it is handed on, so a
     * piece whose connection broke is simply fetched again, and a pause waits between two pieces.
     */
    static final class Body extends HeldBody {
        static final int MAX_PIECE = 96 * 1024 * 1024;
        private final List<String> parts;
        private final Pieces pieces;
        private int next, at;
        private byte[] now;
        private InputStream in;

        Body(List<String> parts, Pieces pieces, boolean recover, long[] waits) {
            super(recover, waits);
            this.parts = parts; this.pieces = pieces;
        }

        @Override public int read(byte[] b, int off, int len) throws IOException {
            if (len == 0) return 0;
            while (now == null || at >= now.length) {
                check();
                if (next >= parts.size()) return -1;
                if (held()) waitWhileHeld();
                try { now = whole(parts.get(next)); at = 0; next++; moved(); }
                catch (Refused e) { throw e; }
                catch (IOException e) { failed(new IOException("Piece " + (next + 1) + " of " + parts.size() + " failed: " + e.getMessage())); }
            }
            int n = Math.min(len, now.length - at);
            System.arraycopy(now, at, b, off, n);
            at += n;
            return n;
        }

        private byte[] whole(String address) throws IOException {
            in = pieces.open(address);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
                byte[] b = new byte[65536]; int n;
                while ((n = in.read(b)) != -1) {
                    check();
                    out.write(b, 0, n);
                    if (out.size() > MAX_PIECE) throw new Refused("A piece of this video is too large to save");
                }
                return out.toByteArray();
            } finally { drop(); }
        }

        @Override void drop() { InputStream old = in; in = null; quiet(old); }
    }

    /** One request with the page as referrer; follows up to five redirects, also between http and https. */
    static HttpURLConnection connect(String url, String referer, String agent) throws IOException {
        return connect(url, referer, agent, -1, -1, null);
    }

    /** With an offset: asks only for the rest of a file, and leaves it to the caller to judge the answer. */
    static HttpURLConnection connect(String url, String referer, String agent, long from, long to, String validator) throws IOException {
        String u = url;
        for (int hop = 0; hop < 6; hop++) {
            if (!web(u)) throw new IOException("Blocked address");
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000); c.setReadTimeout(30000);
            if (agent != null) c.setRequestProperty("User-Agent", agent);
            String ref = MediaPolicy.referrer(referer, u);
            if (ref == null && referer != null && referer.startsWith("https://") && u.startsWith("https://")) ref = origin(referer);
            if (ref != null) c.setRequestProperty("Referer", ref);
            if (from >= 0) {
                c.setRequestProperty("Range", SteadyBody.range(from, to));
                c.setRequestProperty("If-Range", validator);
                c.setRequestProperty("Accept-Encoding", "identity");
            }
            int code = c.getResponseCode();
            if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                u = resolve(u, c.getHeaderField("Location"));
                c.disconnect();
                continue;
            }
            if (from >= 0) return c;
            if (code == 401 || code == 403) { c.disconnect(); throw new Refused("The site refused the download (it allows this video only inside its own player)"); }
            if (code / 100 != 2) { c.disconnect(); throw new IOException("The server answered " + code); }
            return c;
        }
        throw new IOException("Too many redirects");
    }

    /** Only the site part of the page (https://example.com/), as browsers send to other sites. */
    static String origin(String page) {
        try { URI x = URI.create(page); return x.getScheme() + "://" + x.getRawAuthority() + "/"; } catch (RuntimeException e) { return null; }
    }

    private static String fetchText(String url, String referer, String agent) throws IOException {
        HttpURLConnection c = connect(url, referer, agent);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384]; int n;
            while ((n = in.read(b)) != -1) { out.write(b, 0, n); if (out.size() > MAX_PLAYLIST) throw new Refused("This video stream list is too large"); }
            String s = new String(out.toByteArray(), StandardCharsets.UTF_8);
            if (s.startsWith("\uFEFF")) s = s.substring(1);
            if (!s.trim().startsWith("#EXTM3U")) throw new Refused("This is not a video stream list");
            return s;
        } finally { c.disconnect(); }
    }

    static String resolve(String base, String ref) {
        try { return URI.create(base).resolve(ref.trim().replace(" ", "%20")).toString(); }
        catch (RuntimeException e) { return ref; }
    }

    static String attr(String line, String name) {
        int colon = line.indexOf(':');
        Matcher m = ATTR.matcher(colon >= 0 ? line.substring(colon + 1) : line);
        while (m.find()) if (m.group(1).equals(name)) {
            String v = m.group(2);
            return v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"") ? v.substring(1, v.length() - 1) : v;
        }
        return null;
    }

    private static long num(String s) {
        if (s == null) return 0;
        try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return 0; }
    }
}
