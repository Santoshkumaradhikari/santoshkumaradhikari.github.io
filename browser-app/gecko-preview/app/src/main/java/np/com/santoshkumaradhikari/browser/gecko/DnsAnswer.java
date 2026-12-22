package np.com.santoshkumaradhikari.browser.gecko;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The CNAME part of a raw DNS answer (RFC 1035), for CnameUncloak. Pure Java, tested on a computer. */
final class DnsAnswer {
    private DnsAnswer() { }

    /**
     * Reads a raw DNS answer (RFC 1035) and follows qname's CNAME records to their end. Returns null when there is
     * no alias. Pure Java: tested on a computer with real-looking packets.
     */
    static String chain(byte[] msg, String qname) {
        try {
            if (msg == null || msg.length < 12) return null;
            int qd = u16(msg, 4), an = u16(msg, 6);
            int[] pos = {12};
            for (int i = 0; i < qd; i++) { name(msg, pos); pos[0] += 4; }
            Map<String, String> alias = new HashMap<>();
            for (int i = 0; i < an && pos[0] < msg.length; i++) {
                String owner = name(msg, pos);
                int type = u16(msg, pos[0]), len = u16(msg, pos[0] + 8);
                pos[0] += 10;
                if (pos[0] + len > msg.length) return null;
                if (type == 5) { int[] p = {pos[0]}; alias.put(owner, name(msg, p)); }
                pos[0] += len;
            }
            String at = qname.toLowerCase(Locale.ROOT).replaceAll("\\.$", ""), last = null;
            for (int hops = 0; hops < 10 && alias.containsKey(at); hops++) { at = alias.get(at); last = at; }
            return last;
        } catch (RuntimeException e) { return null; }
    }

    private static int u16(byte[] b, int i) { return ((b[i] & 255) << 8) | (b[i + 1] & 255); }

    private static String name(byte[] msg, int[] pos) {
        StringBuilder b = new StringBuilder();
        int p = pos[0], jumps = 0;
        boolean jumped = false;
        while (true) {
            int len = msg[p] & 255;
            if (len == 0) { p++; break; }
            if ((len & 0xC0) == 0xC0) {
                int to = ((len & 0x3F) << 8) | (msg[p + 1] & 255);
                if (!jumped) pos[0] = p + 2;
                jumped = true;
                if (++jumps > 20 || to >= msg.length) throw new IllegalStateException("loop");
                p = to;
                continue;
            }
            p++;
            if (b.length() > 0) b.append('.');
            for (int i = 0; i < len; i++) b.append((char) (msg[p + i] & 255));
            p += len;
            if (b.length() > 255) throw new IllegalStateException("long");
        }
        if (!jumped) pos[0] = p;
        return b.toString().toLowerCase(Locale.ROOT);
    }
}
