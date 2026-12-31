package np.com.santoshkumaradhikari.budbridge;

import java.util.Map;
import java.util.TreeMap;

/** Counts packet kinds in this session so a problem can be diagnosed. Never keeps names, serials or keys. */
final class PacketLog {
    private static final class Kind { int seen, understood; String last = ""; }
    private final Map<String, Kind> kinds = new TreeMap<>();

    synchronized void add(byte[] p, boolean understood) {
        int op = Aap.opcode(p);
        String key;
        if (op < 0) key = "not a control packet";
        else if (op == Aap.OP_CONTROL && p.length > 6) key = String.format("op 09 setting %02X", p[6] & 0xFF);
        else key = String.format("op %02X", op);
        Kind k = kinds.get(key);
        if (k == null) { if (kinds.size() >= 80) return; kinds.put(key, k = new Kind()); }
        k.seen++;
        if (understood) k.understood++;
        // Only these kinds are known to hold plain settings and levels.
        boolean plain = op == Aap.OP_BATTERY || op == Aap.OP_EAR || op == Aap.OP_CONTROL;
        k.last = plain && p.length <= 40 ? Aap.toHex(java.util.Arrays.copyOfRange(p, 6, p.length)) : p.length + " bytes, content not kept";
    }

    synchronized int seen(int controlId) { Kind k = kinds.get(String.format("op 09 setting %02X", controlId)); return k == null ? 0 : k.seen; }

    synchronized int seenOp(int op) { Kind k = kinds.get(String.format("op %02X", op)); return k == null ? 0 : k.seen; }

    synchronized void clear() { kinds.clear(); }

    @Override public synchronized String toString() {
        if (kinds.isEmpty()) return "none\n";
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Kind> e : kinds.entrySet())
            b.append(e.getKey()).append(": seen ").append(e.getValue().seen).append(", understood ").append(e.getValue().understood)
                    .append(", last ").append(e.getValue().last).append('\n');
        return b.toString();
    }
}
