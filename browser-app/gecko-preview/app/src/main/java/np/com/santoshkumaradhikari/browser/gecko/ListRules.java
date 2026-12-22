package np.com.santoshkumaradhikari.browser.gecko;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** The pure checks behind ListGuard: counting rules, fingerprinting a list, the shrink rule. Tested on a computer. */
final class ListRules {
    private ListRules() { }

    static final double MIN_KEEP = 0.40;
    static final int MIN_RULES_FOR_GUARD = 1000;

    /** Rules in a list file: lines that are not empty and not comments. Pure Java. */
    static int rules(InputStream in) throws Exception {
        int n = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8), 65536)) {
            String s;
            while ((s = r.readLine()) != null) {
                s = s.trim();
                if (s.isEmpty() || s.startsWith("!") || s.startsWith("#") && !s.startsWith("##") && !s.startsWith("#@#") && !s.startsWith("#?#") || s.startsWith("[")) continue;
                n++;
            }
        }
        return n;
    }

    static String sha256(InputStream in) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        try (InputStream s = in) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = s.read(buf)) > 0) d.update(buf, 0, n);
        }
        StringBuilder b = new StringBuilder();
        for (byte x : d.digest()) b.append(String.format("%02x", x & 255));
        return b.toString();
    }

    /** Pure decision: should an update from before to after rules be refused? */
    static boolean shrankTooMuch(int before, int after) {
        return before >= MIN_RULES_FOR_GUARD && after < before * MIN_KEEP;
    }
}
