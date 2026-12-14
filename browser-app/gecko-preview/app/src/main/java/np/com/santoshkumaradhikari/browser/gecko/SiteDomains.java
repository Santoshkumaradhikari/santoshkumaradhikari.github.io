// Copied from browser-app/src/.../SiteDomains.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.io.*;
import java.net.IDN;
import java.util.*;

final class SiteDomains {
    private static volatile Set<String> rules = Collections.emptySet();

    static String ascii(String name) {
        return IDN.toASCII(name).toLowerCase(Locale.ROOT);
    }

    static void load(InputStream stream) throws IOException {
        Set<String> next = new HashSet<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(stream,"UTF-8"))) {
            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("//")) continue;
                String prefix = line.startsWith("!") ? "!" : line.startsWith("*.") ? "*." : "";
                try { next.add(prefix + ascii(line.substring(prefix.length()))); }
                catch (IllegalArgumentException ignored) { /* Unknown IDN on this platform. */ }
            }
        }
        if (next.size() < 5000) throw new IOException("Incomplete suffix data");
        rules = next;
    }

    static String canonical(String input) {
        if (input == null || input.isEmpty()) return "";
        String h = input.endsWith(".") ? input.substring(0,input.length()-1) : input;
        h = h.toLowerCase(Locale.ROOT);
        for (int i=0; i<h.length(); i++) if (h.charAt(i)>127) {
            try { return ascii(h); } catch (IllegalArgumentException bad) { return ""; }
        }
        return h;
    }

    static String base(String input) {
        if (input == null) return "";
        String h = canonical(input);
        if (h.indexOf(':') >= 0 || h.isEmpty()) return h;
        boolean numeric = true;
        for (int i=0; i<h.length(); i++) {
            char c = h.charAt(i);
            if (c != '.' && (c<'0' || c>'9')) { numeric = false; break; }
        }
        if (numeric) return h;
        Set<String> list = rules;
        if (list.isEmpty()) return h;
        String previous = h, suffix = h;
        while (true) {
            if (list.contains("!" + suffix)) return suffix;
            int dot = suffix.indexOf('.');
            if (dot < 0 || list.contains(suffix) || list.contains("*." + suffix.substring(dot+1))) return previous;
            previous = suffix;
            suffix = suffix.substring(dot+1);
        }
    }
}
