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

    static final class Plan {
        final List<String> parts = new ArrayList<>();
        String ext = "ts", mime = "video/mp2t";
        double seconds;
        int height;
        boolean separateAudio;           // the picture's sound is in another playlist: the file may be silent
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

    static Plan plan(String url, String referer, String agent) throws IOException {
        String text = fetchText(url, referer, agent);
        if (text.contains("#EXT-X-STREAM-INF")) {
            String best = null; long bestRate = -1; int bestHeight = 0; boolean bestSplit = true;
            List<String> audioGroups = new ArrayList<>();
            String[] lines = text.split("\r?\n");
            for (String l : lines)
                if (l.startsWith("#EXT-X-MEDIA:") && "AUDIO".equals(attr(l, "TYPE")) && attr(l, "URI") != null)
                    audioGroups.add(attr(l, "GROUP-ID"));
            for (int i = 0; i < lines.length; i++) {
                if (!lines[i].startsWith("#EXT-X-STREAM-INF:")) continue;
                String inf = lines[i];
                String next = null;
                for (int k = i + 1; k < lines.length; k++) {
                    String c = lines[k].trim();
                    if (c.isEmpty() || c.startsWith("#")) continue;
                    next = c; break;
                }
                if (next == null) continue;
                long rate = num(attr(inf, "BANDWIDTH"));
                String res = attr(inf, "RESOLUTION");
                int h = res != null && res.contains("x") ? (int) num(res.substring(res.indexOf('x') + 1)) : 0;
                boolean split = attr(inf, "AUDIO") != null && audioGroups.contains(attr(inf, "AUDIO"));
                // Prefer a picture that carries its own sound, then the sharpest one.
                boolean better = best == null || (bestSplit && !split) || (bestSplit == split && rate > bestRate);
                if (better) { best = resolve(url, next); bestRate = rate; bestHeight = h; bestSplit = split; }
            }
            if (best == null) throw new Refused("This video stream lists no playable versions");
            Plan media = mediaPlan(best, fetchText(best, referer, agent));
            media.height = bestHeight;
            media.separateAudio = bestSplit;
            return media;
        }
        return mediaPlan(url, text);
    }

    private static Plan mediaPlan(String base, String text) throws IOException {
        Plan p = new Plan();
        boolean ended = false, fmp4 = false;
        for (String raw : text.split("\r?\n")) {
            String l = raw.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("#EXT-X-STREAM-INF")) throw new Refused("This video stream could not be read");
            if (l.startsWith("#EXT-X-KEY:") || l.startsWith("#EXT-X-SESSION-KEY:")) {
                String m = attr(l, "METHOD");
                if (m != null && !"NONE".equalsIgnoreCase(m))
                    throw new Refused("This video is encrypted (protected by the site), so it cannot be saved");
            } else if (l.startsWith("#EXT-X-BYTERANGE")) {
                throw new Refused("This video stream uses a layout the downloader does not support yet");
            } else if (l.startsWith("#EXT-X-MAP:")) {
                String u = attr(l, "URI");
                if (u == null || attr(l, "BYTERANGE") != null) throw new Refused("This video stream uses a layout the downloader does not support yet");
                if (!fmp4) { p.parts.add(resolve(base, u)); fmp4 = true; }
            } else if (l.startsWith("#EXTINF:")) {
                String d = l.substring(8);
                int c = d.indexOf(',');
                try { p.seconds += Double.parseDouble(c >= 0 ? d.substring(0, c) : d); } catch (NumberFormatException ignored) { }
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

    /** All the pieces as one stream, fetched one after another (each piece is tried three times). */
    static InputStream open(Plan p, String referer, String agent) {
        return new InputStream() {
            int next; InputStream in; boolean closed;
            private boolean advance() throws IOException {
                if (in != null) { in.close(); in = null; }
                if (closed || next >= p.parts.size()) return false;
                String u = p.parts.get(next++);
                IOException last = null;
                for (int attempt = 0; attempt < 3; attempt++) {
                    try { in = connect(u, referer, agent).getInputStream(); return true; }
                    catch (IOException e) { last = e; try { Thread.sleep(800L * (attempt + 1)); } catch (InterruptedException x) { throw new IOException("Cancelled"); } }
                }
                throw new IOException("Piece " + next + " of " + p.parts.size() + " failed: " + (last == null ? "" : last.getMessage()));
            }
            @Override public int read() throws IOException { byte[] b = new byte[1]; int n = read(b, 0, 1); return n < 0 ? -1 : b[0] & 255; }
            @Override public int read(byte[] b, int off, int len) throws IOException {
                while (true) {
                    if (in == null && !advance()) return -1;
                    int n = in.read(b, off, len);
                    if (n >= 0) return n;
                    in.close(); in = null;
                }
            }
            @Override public void close() throws IOException { closed = true; if (in != null) in.close(); in = null; }
        };
    }

    /** One request with the page as referrer; follows up to five redirects, also between http and https. */
    static HttpURLConnection connect(String url, String referer, String agent) throws IOException {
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
            int code = c.getResponseCode();
            if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                u = resolve(u, c.getHeaderField("Location"));
                c.disconnect();
                continue;
            }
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
