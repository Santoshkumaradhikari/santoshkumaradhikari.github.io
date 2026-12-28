package np.com.santoshkumaradhikari.radio;

import java.net.URI;

/** Which addresses may use the app's own page, and what a page may hand to the app. No Android code, so it is tested on a computer. */
public final class SitePolicy {
    static final String HOST = "santoshkumaradhikari.com.np";
    static final int MAX_STATION_CHARS = 20000, MAX_LIST_CHARS = 1000000;
    private SitePolicy() { }

    static URI parse(String url) {
        if (url == null || url.length() > 8192) return null;
        try { return URI.create(url); } catch (IllegalArgumentException e) { return null; }
    }

    public static boolean https(String url) {
        URI u = parse(url);
        return u != null && "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null && u.getRawUserInfo() == null;
    }

    /** Servers of stations that offer no https stream. Sound only: the app's pages are always https. */
    private static final java.util.Set<String> HTTP_RADIO = new java.util.HashSet<String>(java.util.Arrays.asList(
            "216.55.141.189",
            "centova1.toofancom.com",
            "chaudandigadhi.online.org.np",
            "kalika-stream.softnep.com",
            "live.itech.host",
            "live.itechnepal.com",
            "stream.orangictech.com.np",
            "streaming.softnep.net"));

    /** A station's sound: https, or http from one of the servers above. */
    public static boolean stream(String url) {
        if (https(url)) return true;
        URI u = parse(url);
        return u != null && "http".equalsIgnoreCase(u.getScheme()) && u.getHost() != null && u.getRawUserInfo() == null
                && HTTP_RADIO.contains(u.getHost().toLowerCase(java.util.Locale.ROOT));
    }

    /** The website itself, over https: the only pages that open inside the app. A look-alike such as evil+HOST is not. */
    public static boolean own(String url) {
        URI u = parse(url);
        return https(url) && HOST.equalsIgnoreCase(u.getHost()) && (u.getPort() == -1 || u.getPort() == 443);
    }

    /** The https address for http:// or www. forms of the website, or null when it is another site. */
    public static String upgraded(String url) {
        URI u = parse(url);
        if (u == null || u.getHost() == null || u.getScheme() == null || u.getRawUserInfo() != null || own(url)) return null;
        if (!"http".equalsIgnoreCase(u.getScheme()) && !"https".equalsIgnoreCase(u.getScheme())) return null;
        if (u.getPort() != -1 && u.getPort() != 80 && u.getPort() != 443) return null;
        if (!HOST.equalsIgnoreCase(u.getHost()) && !("www." + HOST).equalsIgnoreCase(u.getHost())) return null;
        return "https://" + HOST + (u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath())
                + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery()) + (u.getRawFragment() == null ? "" : "#" + u.getRawFragment());
    }

    /** Links that may be handed to another app. */
    public static boolean outside(String url) {
        if (url == null) return false;
        String s = url.toLowerCase(java.util.Locale.ROOT);
        return s.startsWith("https://") || s.startsWith("http://") || s.startsWith("mailto:") || s.startsWith("tel:");
    }

    public static boolean preference(String key) {
        return "bg_play".equals(key) || "date_notif".equals(key) || "nepal_time".equals(key)
                || "morning_notif".equals(key) || "morning_np".equals(key);
    }

    public static boolean stationLine(String line) {
        if (line == null || line.length() == 0 || line.length() > MAX_STATION_CHARS || line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0) return false;
        String[] f = line.split("\t", -1);
        if (f.length < 7 || f[0].isEmpty() || f[0].length() > 160 || f[1].isEmpty() || f[1].length() > 300) return false;
        String[] links = f[6].split("\u001f", -1);
        if (links.length > 100) return false;
        for (String l : links) if (!stream(l)) return false;
        return true;
    }

    /** The good lines of a station list. One bad line does not cost the person the whole list. */
    public static String stationList(String text) {
        if (text == null || text.length() > MAX_LIST_CHARS) return "";
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (String l : text.split("\n", -1)) if (n < 1000 && stationLine(l)) { b.append(n++ > 0 ? "\n" : "").append(l); }
        return b.toString();
    }
}
