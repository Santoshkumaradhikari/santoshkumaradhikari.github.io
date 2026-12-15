// Copied from browser-app/src/.../NavigationPolicy.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.io.File;
import java.io.IOException;

final class NavigationPolicy {
    // WebViewClient.ERROR_CONNECT. TLS failures, redirects and timeouts must never trigger a downgrade.
    static boolean allowFallback(String original, String failed, int error) {
        if (error != -6 || original == null || !original.startsWith("http://")) return false;
        return ("https://" + original.substring(7)).equals(failed);
    }

    // Only direct HTTPS watch links. Keep raw playlist, timestamp and fragment encoding.
    // YouTube's own app= setting wins over the host and the user agent, and YouTube remembers app=desktop, so a
    // shared ...?app=desktop link (or one visit) put the desktop page into a phone-sized tab: cut off and too wide.
    // A phone tab therefore asks for app=m; a desktop tab drops any app= setting and gets the desktop page.
    static String watchAddress(String address, boolean desktop) {
        if (address == null || !address.startsWith("https://")) return address;
        int path = address.indexOf('/',8);
        if (path < 0 || !address.startsWith("/watch?",path)) return address;
        String host = address.substring(8,path);
        if (!host.equalsIgnoreCase("www.youtube.com") && !host.equalsIgnoreCase("youtube.com")
                && !host.equalsIgnoreCase("m.youtube.com")) return address;
        String rest = address.substring(path + 7), fragment = "";
        int hash = rest.indexOf('#');
        if (hash >= 0) { fragment = rest.substring(hash); rest = rest.substring(0, hash); }
        StringBuilder query = new StringBuilder(desktop ? "" : "app=m");
        for (String part : rest.split("&", -1)) {
            if (part.isEmpty() || part.equals("app") || part.startsWith("app=")) continue;
            if (query.length() > 0) query.append('&');
            query.append(part);
        }
        return (desktop ? "https://www.youtube.com" : "https://m.youtube.com") + "/watch?" + query + fragment;
    }

    static boolean pageZoom(String host, boolean allowYouTube) {
        if (host == null || allowYouTube) return true;
        String h = host.toLowerCase(java.util.Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0,h.length()-1);
        return !(h.equals("youtube.com") || h.endsWith(".youtube.com")
                || h.equals("youtube-nocookie.com") || h.endsWith(".youtube-nocookie.com")
                || h.equals("youtu.be"));
    }

    static boolean localHost(String host) {
        String name = host.toLowerCase(java.util.Locale.ROOT);
        if (name.equals("localhost") || name.endsWith(".local") || name.equals("::1") || name.equals("[::1]"))
            return true;
        if (!name.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] parts = name.split("\\.");
        for (String part : parts) if (Integer.parseInt(part) > 255) return false;
        int first = Integer.parseInt(parts[0]);
        int second = Integer.parseInt(parts[1]);
        return first == 10 || first == 127 || (first == 192 && second == 168)
                || (first == 172 && second >= 16 && second <= 31);
    }

    static boolean webDownload(String url) {
        if (url == null) return false;
        try {
            java.net.URI uri = new java.net.URI(url);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getRawUserInfo() == null
                    && uri.getPort() != 0 && uri.getPort() <= 65535;
        } catch (java.net.URISyntaxException invalid) { return false; }
    }

    static String filename(String name) {
        if (name == null) return "download";
        String clean = name.replaceAll("[\\\\/\\p{Cc}\\p{Cf}]", "_").trim();
        return clean.isEmpty() || clean.equals(".") || clean.equals("..") ? "download" : clean;
    }

    static boolean userNavigation(boolean main, boolean gesture, boolean selected) {
        return main && gesture && selected;
    }

    static boolean external(String scheme) {
        if (scheme == null) return false;
        return scheme.equalsIgnoreCase("tel") || scheme.equalsIgnoreCase("mailto")
                || scheme.equalsIgnoreCase("sms") || scheme.equalsIgnoreCase("geo")
                || scheme.equalsIgnoreCase("market");
    }

    static File archive(File directory, String url) {
        if (url == null || !url.startsWith("file:///")) return null;
        try {
            File candidate = new File(url.substring(7));
            if (!candidate.getName().matches("[0-9]+\\.mht")) return null;
            File canonical = candidate.getCanonicalFile();
            if (!directory.getCanonicalFile().equals(canonical.getParentFile())) return null;
            return canonical;
        } catch (IOException invalid) {
            return null;
        }
    }
}
