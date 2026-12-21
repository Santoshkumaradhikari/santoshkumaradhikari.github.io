package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded, dependency-free parsing of Android Sharesheet text. Never performs navigation. */
final class SharedText {
    private static final int MAX_TEXT = 4096;
    private static final Pattern WEB = Pattern.compile("(?i)(?<![\\p{L}\\p{N}_+.-])https?://[^\\s<>\"']+");
    private static final Pattern DISALLOWED = Pattern.compile("(?i)(?:^|[\\s(<])(?:javascript|vbscript|about|data|file|content|intent|blob|chrome|android-app|market|mailto|tel|sms|geo)\\s*:");
    private static final Pattern EXTERNAL_URI = Pattern.compile("(?i)(?:^|[\\s(<])[a-z][a-z0-9+.-]*://");
    private static final Pattern OTHER_EXTERNAL_URI = Pattern.compile("(?i)(?:^|[\\s(<])(?!https?://)[a-z][a-z0-9+.-]*://");
    final boolean link;
    final String value;

    private SharedText(boolean link, String value) { this.link = link; this.value = value; }

    static SharedText parse(CharSequence shared) {
        if (shared == null || shared.length() > MAX_TEXT) return null;
        String text = shared.toString();
        if (text.length() > MAX_TEXT) return null;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if ((Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t')
                    || ch == 0x061c || ch == 0x200e || ch == 0x200f || ch >= 0x202a && ch <= 0x202e
                    || ch >= 0x2066 && ch <= 0x2069) return null;
        }
        text = text.trim();
        if (text.isEmpty() || DISALLOWED.matcher(text).find() || OTHER_EXTERNAL_URI.matcher(text).find()) return null;
        Matcher match = WEB.matcher(text);
        String url = null;
        while (match.find()) {
            String found = match.group();
            if (match.start() > 0 && text.charAt(match.start() - 1) == '(' && found.endsWith(")")) {
                found = found.substring(0, found.length() - 1);
            }
            if (!safeWebUrl(found) || url != null && !url.equals(found)) return null;
            url = found;
        }
        if (url != null) return new SharedText(true, url);
        if (EXTERNAL_URI.matcher(text).find()) return null;
        return new SharedText(false, text);
    }

    private static boolean safeWebUrl(String value) {
        try {
            URI u = new URI(value);
            String scheme = u.getScheme();
            return ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    && u.getHost() != null && u.getRawUserInfo() == null && u.getPort() <= 65535;
        } catch (java.net.URISyntaxException ignored) { return false; }
    }
}
