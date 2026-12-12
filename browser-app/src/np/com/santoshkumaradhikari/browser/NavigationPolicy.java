package np.com.santoshkumaradhikari.browser;

import java.io.File;
import java.io.IOException;

final class NavigationPolicy {
    // WebViewClient.ERROR_CONNECT. TLS failures, redirects and timeouts must never trigger a downgrade.
    static boolean allowFallback(String original, String failed, int error) {
        if (error != -6 || original == null || !original.startsWith("http://")) return false;
        return ("https://" + original.substring(7)).equals(failed);
    }

    // Only direct HTTPS watch links. Keep raw playlist, timestamp and fragment encoding.
    static String watchAddress(String address, boolean desktop) {
        if (address == null || !address.startsWith("https://")) return address;
        int path = address.indexOf('/',8);
        if (path < 0 || !address.startsWith("/watch?",path)) return address;
        String host = address.substring(8,path);
        if (!host.equalsIgnoreCase("www.youtube.com") && !host.equalsIgnoreCase("youtube.com")
                && !host.equalsIgnoreCase("m.youtube.com")) return address;
        return (desktop ? "https://www.youtube.com" : "https://m.youtube.com") + address.substring(path);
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
