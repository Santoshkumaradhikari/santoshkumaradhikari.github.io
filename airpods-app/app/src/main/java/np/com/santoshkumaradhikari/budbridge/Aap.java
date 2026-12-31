package np.com.santoshkumaradhikari.budbridge;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Apple Accessory Protocol (AAP / AACP) packets, sent over a classic Bluetooth L2CAP channel on
 * PSM 0x1001. Packet formats are from the LibrePods project's public protocol notes
 * (github.com/librepods-org/librepods, docs/). This file is our own implementation of them.
 */
public final class Aap {
    public static final int PSM = 0x1001;
    /** Every control packet is 11 bytes: header 4, opcode 2, id 1, data 4. */
    public static final int CONTROL_LEN = 11;
    public static final String SERVICE_UUID = "74ec2172-0bad-4d01-8f77-997b2be0722a";

    // Listening modes (control 0x0D)
    public static final int MODE_OFF = 1, MODE_ANC = 2, MODE_TRANSPARENCY = 3, MODE_ADAPTIVE = 4;
    // Press-and-hold action (control 0x16)
    public static final int HOLD_NOISE = 0x01, HOLD_ASSISTANT = 0x05;
    // Which modes press-and-hold cycles through (control 0x1A)
    public static final int CYCLE_OFF = 0x01, CYCLE_ANC = 0x02, CYCLE_TRANSPARENCY = 0x04, CYCLE_ADAPTIVE = 0x08;

    // Control command identifiers (opcode 0x09)
    public static final int C_LISTENING_MODE = 0x0D, C_EAR_DETECTION = 0x0A, C_HOLD_MODE = 0x16,
            C_CYCLE = 0x1A, C_ONE_BUD_ANC = 0x1B, C_CONVO = 0x28, C_ADAPTIVE_LEVEL = 0x2E, C_ALLOW_OFF = 0x34;

    // Opcodes
    public static final int OP_BATTERY = 0x04, OP_EAR = 0x06, OP_CONTROL = 0x09, OP_NOTIFY = 0x0F,
            OP_HEAD = 0x17, OP_STEM = 0x19, OP_RENAME = 0x1A, OP_INFO = 0x1D, OP_CONVO_LEVEL = 0x4B, OP_FEATURES = 0x4D,
            OP_KEYS_REQ = 0x30, OP_KEYS = 0x31;
    /** Key types in a key request/answer: the address key (IRK) and the advert key. */
    public static final int KEY_IRK = 0x01, KEY_ENC = 0x04;

    public static byte[] handshake() {
        return new byte[]{0x00, 0x00, 0x04, 0x00, 0x01, 0x00, 0x02, 0x00, 0, 0, 0, 0, 0, 0, 0, 0};
    }

    /** Unlocks Conversational Awareness during playback and Adaptive mode (per LibrePods notes). */
    public static byte[] featureFlags() { return packet(OP_FEATURES, 0xD7, 0, 0, 0, 0, 0, 0, 0); }

    public static byte[] requestNotifications() { return packet(OP_NOTIFY, 0xFF, 0xFF, 0xFF, 0xFF); }

    /** Asks the earbuds for the key that lets us recognise their changing Bluetooth address. */
    public static byte[] requestKeys() { return packet(OP_KEYS_REQ, KEY_IRK, 0); }

    /** The request other projects are known to use. Only the address key in the answer is ever read. */
    public static byte[] requestKeysCombined() { return packet(OP_KEYS_REQ, KEY_IRK | KEY_ENC, 0); }

    /**
     * Reads a key answer: header, 31 00, count, then for each key: type, 00, length, 00, bytes.
     * @return the 16-byte address key (IRK), or null if the packet has none.
     */
    public static byte[] irkFrom(byte[] p) {
        if (opcode(p) != OP_KEYS || p.length < 7) return null;
        int count = p[6] & 0xFF, o = 7;
        for (int i = 0; i < count && o + 4 <= p.length; i++) {
            int type = p[o] & 0xFF, len = p[o + 2] & 0xFF;
            o += 4;
            if (o + len > p.length) return null;
            if (type == KEY_IRK && len == 16) return java.util.Arrays.copyOfRange(p, o, o + 16);
            o += len;
        }
        return null;
    }

    public static byte[] control(int id, int d1) { return control(id, d1, 0); }

    public static byte[] control(int id, int d1, int d2) { return packet(OP_CONTROL, id, d1, d2, 0, 0); }

    public static byte[] listeningMode(int mode) { return control(C_LISTENING_MODE, mode); }

    public static byte[] conversationalAwareness(boolean on) { return control(C_CONVO, on ? 1 : 2); }

    public static byte[] adaptiveLevel(int level) { return control(C_ADAPTIVE_LEVEL, Math.max(0, Math.min(100, level))); }

    /** First data byte is the right bud, second the left bud. */
    public static byte[] holdMode(int right, int left) { return control(C_HOLD_MODE, right, left); }

    public static byte[] cycleModes(int mask) { return control(C_CYCLE, mask); }

    public static byte[] allowOff(boolean on) { return control(C_ALLOW_OFF, on ? 1 : 2); }

    public static byte[] oneBudAnc(boolean on) { return control(C_ONE_BUD_ANC, on ? 1 : 2); }

    public static byte[] rename(String name) {
        byte[] n = name.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(4); o.write(0); o.write(4); o.write(0);
        o.write(OP_RENAME); o.write(0); o.write(1); o.write(n.length); o.write(0);
        o.write(n, 0, n.length);
        return o.toByteArray();
    }

    public static byte[] startHeadTracking() {
        return hex("04 00 04 00 17 00 00 00 10 00 10 00 08 A1 02 42 0B 08 0E 10 02 1A 05 01 40 9C 00 00");
    }

    public static byte[] stopHeadTracking() {
        return hex("04 00 04 00 17 00 00 00 10 00 11 00 08 7E 10 02 42 0B 08 4E 10 02 1A 05 01 00 00 00 00");
    }

    static byte[] packet(int opcode, int... data) {
        byte[] b = new byte[6 + data.length];
        b[0] = 4; b[2] = 4; b[4] = (byte) opcode; b[5] = (byte) (opcode >> 8);
        for (int i = 0; i < data.length; i++) b[6 + i] = (byte) data[i];
        return b;
    }

    public static int opcode(byte[] p) {
        if (p == null || p.length < 6 || p[0] != 4 || p[1] != 0 || p[2] != 4 || p[3] != 0) return -1;
        return (p[4] & 0xFF) | ((p[5] & 0xFF) << 8);
    }

    /** What a received packet changed; lets the service react (pause music, duck volume, ...). */
    public static final class Event {
        public boolean battery, ear, control, convoLevel, info, head;
        public int controlId = -1;
        public int components;    // battery entries present in this report (4 left, 2 right, 8 case)
        public int[] head3; // raw orientation values
    }

    /** One read can hold several packets. Splits only where a known-length packet is followed by a full header. */
    public static List<byte[]> split(byte[] p) {
        List<byte[]> out = new ArrayList<>();
        int from = 0;
        while (from < p.length) {
            byte[] rest = java.util.Arrays.copyOfRange(p, from, p.length);
            int op = opcode(rest), len = rest.length;
            if (op == OP_CONTROL) len = CONTROL_LEN;
            else if (op == OP_EAR) len = 8;
            else if (op == OP_BATTERY && rest.length > 6) len = 7 + 5 * (rest[6] & 0xFF);
            if (len >= rest.length || opcode(java.util.Arrays.copyOfRange(rest, len, rest.length)) < 0) { out.add(rest); break; }
            out.add(java.util.Arrays.copyOf(rest, len));
            from += len;
        }
        return out;
    }

    /** Applies a received packet to the state. Returns null if the packet was not understood. */
    public static Event apply(byte[] p, PodState s) {
        int op = opcode(p);
        if (op < 0) return null;
        Event e = new Event();
        switch (op) {
            case OP_BATTERY: {
                if (p.length < 7) return null;
                int n = p[6] & 0xFF;
                if (n == 0 || p.length < 7 + 5 * n) return null;
                int components = 0;
                for (int k = 0; k < n; k++) {
                    int component = p[7 + k * 5] & 0xFF;
                    if (component != 4 && component != 2 && component != 8) continue;
                    if ((components & component) != 0) return null;
                    components |= component;
                }
                if (components == 0) return null;
                for (int k = 0; k < n; k++) {
                    int o = 7 + k * 5;
                    int comp = p[o] & 0xFF, lvl = p[o + 2] & 0xFF, st = p[o + 3] & 0xFF;
                    int level = (st == 1 || st == 2) && lvl <= 100 ? lvl : PodState.UNKNOWN;
                    boolean ch = level >= 0 && st == 1;
                    if (comp == 4) { s.left = level; s.leftCharging = ch; s.leftAway = st == 4; }
                    else if (comp == 2) { s.right = level; s.rightCharging = ch; s.rightAway = st == 4; }
                    else if (comp == 8) { s.caseLevel = level; s.caseCharging = ch; }
                }
                s.exactBattery = s.left >= 0 || s.right >= 0 || s.caseLevel >= 0;
                e.battery = true; e.components = components;
                return e;
            }
            case OP_EAR: {
                if (p.length < 8) return null;
                int a = p[6] & 0xFF, b = p[7] & 0xFF;
                if (a > 2 || b > 2) return null;
                int l = s.leftPrimary ? a : b, r = s.leftPrimary ? b : a;
                s.leftInEar = l == 0; s.rightInEar = r == 0;
                s.leftInCase = l == 2; s.rightInCase = r == 2;
                e.ear = true;
                return e;
            }
            case OP_CONTROL: {
                if (p.length != CONTROL_LEN) return null;
                int id = p[6] & 0xFF, d1 = p[7] & 0xFF, d2 = p[8] & 0xFF;
                e.control = true; e.controlId = id;
                switch (id) {
                    case C_LISTENING_MODE: if (d1 < MODE_OFF || d1 > MODE_ADAPTIVE) return null; s.listeningMode = d1; break;
                    case C_CONVO: if (d1 != 1 && d1 != 2) return null; s.caEnabled = d1 == 1 ? 1 : 0; break;
                    case C_ADAPTIVE_LEVEL: if (d1 > 100) return null; s.adaptiveLevel = d1; break;
                    case C_HOLD_MODE: if (!validHold(d1) || !validHold(d2)) return null; s.holdRight = d1; s.holdLeft = d2; break;
                    case C_CYCLE: if ((d1 & ~15) != 0 || Integer.bitCount(d1) < 2) return null; s.cycleMask = d1; break;
                    case C_ALLOW_OFF: if (d1 != 1 && d1 != 2) return null; s.offAllowed = d1 == 1 ? 1 : 0; break;
                    case C_ONE_BUD_ANC: if (d1 != 1 && d1 != 2) return null; s.oneBudAnc = d1 == 1 ? 1 : 0; break;
                    default: return null;
                }
                return e;
            }
            case OP_CONVO_LEVEL: {
                if (p.length < 10) return null;
                int level = p[9] & 0xFF;
                if (level < 1 || level > 9) return null;
                s.caVolumeLevel = level;
                e.convoLevel = true;
                return e;
            }
            case OP_INFO: {
                List<String> parts = strings(p, 6);
                if (parts.isEmpty()) return null;
                s.name = parts.get(0);
                if (parts.size() > 1) s.modelNumber = parts.get(1);
                if (parts.size() > 3) s.serial = parts.get(3);
                if (parts.size() > 4) s.firmware = parts.get(4);
                e.info = true;
                return e;
            }
            case OP_HEAD: {
                if (p.length < 55) return null;
                e.head = true;
                e.head3 = new int[]{le16(p, 43), le16(p, 45), le16(p, 47)};
                return e;
            }
            default:
                return null;
        }
    }

    static boolean validHold(int v) { return v == HOLD_NOISE || v == HOLD_ASSISTANT; }

    static int le16(byte[] p, int o) { return (short) ((p[o] & 0xFF) | (p[o + 1] << 8)); }

    /** Null-separated printable strings, skipping the short binary header in front of them. */
    static List<String> strings(byte[] p, int from) {
        List<String> out = new ArrayList<>();
        int start = from;
        boolean started = false;
        for (int i = from; i <= p.length; i++) {
            if (i == p.length || p[i] == 0) {
                if (i > start) {
                    String t = new String(p, start, i - start, StandardCharsets.UTF_8);
                    if (printable(t) && (started || t.length() >= 2)) { out.add(t); started = true; }
                    else if (started && !printable(t)) break; // reached the encrypted tail
                }
                start = i + 1;
            }
        }
        return out;
    }

    private static boolean printable(String t) {
        for (int i = 0; i < t.length(); i++) { char c = t.charAt(i); if (c < 0x20 || c == 0xFFFD) return false; }
        return !t.isEmpty();
    }

    /** "04 00 0A", "04000A" and "04:00:0a" all work. */
    public static byte[] hex(String h) {
        String t = h.replaceAll("[^0-9A-Fa-f]", "");
        if (t.length() % 2 != 0) throw new IllegalArgumentException("odd number of hex digits");
        byte[] b = new byte[t.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(t.substring(2 * i, 2 * i + 2), 16);
        return b;
    }

    public static String toHex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02X ", x & 0xFF));
        return sb.toString().trim();
    }

    private Aap() {}
}
