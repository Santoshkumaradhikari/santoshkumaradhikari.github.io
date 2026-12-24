package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.util.Locale;

/** Conservative local additions for the separate Lab preview. No remote queries or page content capture. */
final class LabPrivacy {
    private LabPrivacy() {}

    static boolean defaultBoolean(String key, boolean fallback) {
        switch (key) {
            case "https_only": case "block_location": case "block_camera": case "block_mic":
            case "secure_regular": case "fp_farble_strict":
                return true;
            case "allow_fb": case "allow_x": case "allow_linkedin":
                return false;
            default: return fallback;
        }
    }

    /**
     * Engine protections that are separate from the block lists. Bounce tracking: sites that pass you through a tracking
     * address on the way to another page have their stored data cleared. Email trackers: also blocked in private tabs.
     * Called by name, so an engine without one of them keeps its own behaviour.
     */
    static String engineTracking(Object settings, boolean on) {
        StringBuilder done = new StringBuilder();
        done.append(call(settings, "setBounceTrackingProtectionMode", int.class, on ? 1 : 0) ? "bounce " : "");
        done.append(call(settings, "setEmailTrackerBlockingPrivateBrowsing", boolean.class, on) ? "email" : "");
        return done.toString().trim();
    }
    private static boolean call(Object target, String name, Class<?> type, Object value) {
        try { target.getClass().getMethod(name, type).invoke(target, value); return true; }
        catch (ReflectiveOperationException | RuntimeException unavailable) { return false; }
    }

    static long refreshMillis(String id) {
        return ("uboquick".equals(id) || "bravefp".equals(id) || "ubounbreak".equals(id) || "braveunbreak".equals(id))
                ? 24L * 60 * 60 * 1000 : 7L * 24 * 60 * 60 * 1000;
    }
    static boolean safeListRedirect(String source, String destination) {
        try {
            URI a = URI.create(source), b = URI.create(destination);
            if (!"https".equalsIgnoreCase(a.getScheme()) || !"https".equalsIgnoreCase(b.getScheme())
                    || a.getHost() == null || b.getHost() == null || b.getUserInfo() != null
                    || (b.getPort() != -1 && b.getPort() != 443)) return false;
            String x = a.getHost().toLowerCase(Locale.ROOT), y = b.getHost().toLowerCase(Locale.ROOT);
            return x.equals(y) || (x.equals("github.com") && (y.equals("release-assets.githubusercontent.com") || y.equals("objects.githubusercontent.com")));
        } catch (IllegalArgumentException e) { return false; }
    }

    /** Offline, exact-marker cosmetic fallback, not an in-stream ad remover.
     * Facebook CTA marker is based on the public Brave first-party list (MPL-2.0);
     * no general word matching or hiding an ordinary video player.
     */
    static String[] socialSelectors(String url) {
        try {
            URI u = URI.create(url);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null) return new String[0];
            String h = u.getHost().toLowerCase(Locale.ROOT);
            if (h.equals("facebook.com") || h.equals("www.facebook.com") || h.equals("m.facebook.com") || h.equals("web.facebook.com"))
                return new String[]{"div[data-virtualized]:has([data-ad-rendering-role^=\"cta\"])", ".RectangleAd"};
            if (h.equals("instagram.com") || h.equals("www.instagram.com"))
                return new String[]{"article:has([aria-label=\"Sponsored\"]):has(a[href^=\"/ads/about/\"])"};
        } catch (IllegalArgumentException ignored) { }
        return new String[0];
    }

    private static boolean path(String p, String root) {
        return p.equals(root) || p.startsWith(root + "/");
    }
    /** Exact tracking endpoints only: never block a social platform's entire API, CDN, video, login or navigation. */
    static boolean beacon(String url, String kind) {
        if (!("image".equals(kind) || "imageset".equals(kind) || "xmlhttprequest".equals(kind)
                || "ping".equals(kind) || "beacon".equals(kind) || "other".equals(kind))) return false;
        try {
            URI u = URI.create(url);
            if (!"https".equalsIgnoreCase(u.getScheme()) && !"http".equalsIgnoreCase(u.getScheme())) return false;
            if (u.getHost() == null || u.getUserInfo() != null) return false;
            String h = u.getHost().toLowerCase(Locale.ROOT), p = u.getPath();
            if (p == null) return false;
            if (h.equals("www.facebook.com") || h.equals("facebook.com") || h.equals("m.facebook.com"))
                return path(p, "/tr");
            if (h.equals("www.google-analytics.com") || h.equals("analytics.google.com")
                    || h.equals("region1.google-analytics.com") || h.equals("stats.g.doubleclick.net"))
                return path(p, "/collect") || path(p, "/g/collect") || path(p, "/j/collect");
            if (h.equals("analytics.tiktok.com")) return path(p, "/api/v2/pixel");
            if (h.equals("px.ads.linkedin.com")) return path(p, "/collect");
            if (h.equals("ct.pinterest.com")) return path(p, "/v3");
            if (h.equals("www.googleadservices.com")) return path(p, "/pagead/conversion") || path(p, "/pagead/1p-conversion");
        } catch (IllegalArgumentException ignored) { }
        return false;
    }
}
