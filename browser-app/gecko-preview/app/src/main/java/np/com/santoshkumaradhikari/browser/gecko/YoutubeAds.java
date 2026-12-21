package np.com.santoshkumaradhikari.browser.gecko;

import java.util.Locale;

/** GeckoView preview only (Shields.java is synced from the release, so this stays apart).
 *  Layer 2 of YouTube ad blocking: YouTube's own ad and ad-measurement requests, checked only on YouTube pages
 *  and at every Shields level. The video player, its streams (googlevideo.com) and sign-in are never matched. */
final class YoutubeAds {
    private YoutubeAds() { }

    static boolean site(String host) {
        String h = SiteDomains.canonical(host);
        return h.equals("youtube.com") || h.endsWith(".youtube.com")
                || h.equals("youtube-nocookie.com") || h.endsWith(".youtube-nocookie.com");
    }

    private static boolean under(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    static boolean blocked(String page, String requestHost, String address) {
        if (!site(page)) return false;
        String host = SiteDomains.canonical(requestHost);
        if (under(host, "doubleclick.net") || under(host, "googlesyndication.com")
                || under(host, "googleadservices.com") || host.equals("imasdk.googleapis.com")) return true;
        if (!site(host)) return false;
        String url = address.toLowerCase(Locale.ROOT);
        int start = url.indexOf("://");
        int slash = start < 0 ? -1 : url.indexOf('/', start + 3);
        if (slash < 0) return false;
        int end = url.length();
        int q = url.indexOf('?', slash), f = url.indexOf('#', slash);
        if (q >= 0) end = Math.min(end, q);
        if (f >= 0) end = Math.min(end, f);
        String path = url.substring(slash, end);
        return path.startsWith("/pagead/") || path.startsWith("/api/stats/ads") || path.startsWith("/ptracking")
                || path.startsWith("/get_midroll_info") || path.startsWith("/pcs/activeview")
                || path.startsWith("/youtubei/v1/player/ad_break");
    }
}
