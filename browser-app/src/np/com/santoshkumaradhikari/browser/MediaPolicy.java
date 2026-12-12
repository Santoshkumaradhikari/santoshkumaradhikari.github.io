package np.com.santoshkumaradhikari.browser;

import java.net.URI;

final class MediaPolicy {
    static boolean autoPip(boolean page, boolean current, boolean playing, boolean video) {
        return page && current && playing && video;
    }

    static boolean confirmed(String result, float requested) {
        try { return Float.parseFloat(result) == requested; }
        catch (RuntimeException invalid) { return false; }
    }

    static float speed(String value) {
        try {
            float rate = Float.parseFloat(value);
            if (rate > 0 && rate <= 16) return rate;
        } catch (RuntimeException ignored) { }
        return 1f;
    }

    static boolean videoUrl(String value) {
        try {
            URI u = URI.create(value);
            return ("https".equals(u.getScheme()) || "http".equals(u.getScheme()))
                && u.getHost() != null && u.getUserInfo() == null
                && u.getRawPath().matches("(?i).+\\.(mp4|webm|m4v|ogv|mov)");
        } catch (RuntimeException e) { return false; }
    }

    static String referrer(String page, String target) {
        if (page == null) return null;
        try {
            URI from = URI.create(page);
            URI to = URI.create(target);
            if (!"https".equals(to.getScheme()) || !"https".equals(from.getScheme())
                    || from.getHost() == null || !from.getHost().equalsIgnoreCase(to.getHost())
                    || from.getPort() != to.getPort()) return null;
            return new URI("https", null, from.getHost(), from.getPort(), "/", null, null).toASCIIString();
        } catch (Exception invalid) { return null; }
    }
}
