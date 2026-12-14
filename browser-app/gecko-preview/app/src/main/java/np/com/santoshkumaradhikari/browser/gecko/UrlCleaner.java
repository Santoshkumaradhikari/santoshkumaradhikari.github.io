package np.com.santoshkumaradhikari.browser.gecko;

import android.net.Uri;

import java.util.Locale;

/**
 * "Remove tracking tags from links": drops well-known tracking parameters from top-level navigations.
 * Keeps everything else (including video timestamps) and skips links that look signed.
 */
final class UrlCleaner {
    private static final String[] EXACT = {
            "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid", "li_fat_id",
            "mc_cid", "mc_eid", "igshid", "igsh", "_hsenc", "_hsmi", "mkt_tok", "oly_anon_id", "oly_enc_id",
            "vero_id", "vero_conv", "__s", "_openstat", "rb_clickid", "s_cid", "wickedid", "ref_src", "ref_url"};

    private UrlCleaner() { }

    /** Returns the cleaned address, or null when nothing needs to change. */
    static String clean(String url) {
        if (url == null || url.indexOf('?') < 0) return null;
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("signature=") || lower.contains("sig=") || lower.contains("x-amz-") || lower.contains("token=")
                || lower.contains("hmac") || lower.contains("expires=")) return null;
        Uri u;
        try { u = Uri.parse(url); } catch (Exception e) { return null; }
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
        String query = u.getEncodedQuery();
        if (query == null || query.isEmpty()) return null;
        StringBuilder kept = new StringBuilder();
        boolean changed = false;
        for (String part : query.split("&")) {
            if (part.isEmpty()) continue;
            int eq = part.indexOf('=');
            String key = Uri.decode(eq < 0 ? part : part.substring(0, eq)).toLowerCase(Locale.ROOT);
            if (tracking(key, host)) { changed = true; continue; }
            if (kept.length() > 0) kept.append('&');
            kept.append(part);
        }
        if (!changed) return null;
        Uri.Builder b = u.buildUpon().encodedQuery(kept.length() == 0 ? null : kept.toString());
        return b.build().toString();
    }

    private static boolean tracking(String key, String host) {
        if (key.startsWith("utm_")) return true;
        for (String k : EXACT) if (k.equals(key)) return true;
        // YouTube and Spotify share IDs identify who shared a link.
        if (key.equals("si") && (host.endsWith("youtube.com") || host.equals("youtu.be") || host.endsWith("spotify.com"))) return true;
        if (key.equals("pp") && host.endsWith("youtube.com")) return true;
        return false;
    }
}
