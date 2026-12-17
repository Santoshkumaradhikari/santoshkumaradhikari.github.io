package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only explicit, plain public HTTPS media links; no browser state is forwarded. */
final class DirectCastUrl {
    private static final Pattern DOMAIN = Pattern.compile(
        "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");
    private static final Pattern PRIVATE_HOST = Pattern.compile(
        "(?:^|\\.)(?:localhost|local|internal|intranet|lan|home|test|invalid|onion|example)$");
    private static boolean site(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    static String mime(String value) {
        if (value == null || value.length() > 2048) return null;
        try {
            URI u = URI.create(value);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null
                    || u.getRawUserInfo() != null || u.getRawQuery() != null || u.getRawFragment() != null
                    || (u.getPort() != -1 && u.getPort() != 443)) return null;
            String host = u.getHost().toLowerCase(Locale.ROOT);
            if (!DOMAIN.matcher(host).matches() || PRIVATE_HOST.matcher(host).find()) return null;
            for (String blocked : new String[] {"youtube.com", "youtu.be", "googlevideo.com", "youtube-nocookie.com",
                    "netflix.com", "nflxvideo.net", "nflxso.net", "nflximg.net", "nflxext.com"})
                if (site(host, blocked)) return null;
            String path = u.getRawPath();
            if (path == null) return null;
            String lower = path.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".mp4")) return "video/mp4";
            if (lower.endsWith(".webm")) return "video/webm";
            if (lower.endsWith(".mp3")) return "audio/mpeg";
        } catch (IllegalArgumentException ignored) {}
        return null;
    }
}
