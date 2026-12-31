package np.com.santoshkumaradhikari.budbridge;

import android.os.Handler;
import android.os.Looper;

/**
 * Simulated earbuds for phones and emulators without real ones. Everything goes through the same
 * code as real data: BLE frames are built as bytes and parsed by {@link Proximity}; control-channel
 * packets are bytes parsed by {@link Aap}. So the simulator tests parsing, the reactions and the UI.
 */
public final class Sim implements Hub.Channel {
    /** Frames in the documented formats, kept as raw bytes so the parser is checked on literals. */
    public static final String[][] SAMPLES = {
            {"Advert: AirPods Pro 2, both in ears, L 90 % R 80 %", "07 19 01 14 20 2A 89 0F 31 00 00 5C 1A 9E 4D 01 77 B2 C8 3F 60 11 E4 2D 9A 05 BB"},
            {"Advert: both in case, lid open, case 50 % charging", "07 19 01 14 20 44 AA 35 31 00 00 E1 03 7F 92 4C 18 D5 6B 20 A9 3E 77 C0 14 8B 52"},
            {"Advert: left in ear, right charging in case, lid closed", "07 19 01 24 20 32 67 28 39 00 00 0B 9C 44 E7 21 6D 83 1F B5 70 2A C9 58 E3 06 9D"},
            {"Control channel: battery L 99 % charging, R 100 %, case 17 %", "04 00 04 00 04 00 03 02 01 64 02 01 04 01 63 01 01 08 01 11 02 01"},
            {"Control channel: device info", "04 00 04 00 1D 00 02 D5 00 04 00 41 69 72 50 6F 64 73 20 50 72 6F 00 41 33 30 34 38 00 41 70 70 6C 65 20 49 6E 63 2E 00 51 58 4E 52 48 48 59 58 50 36 00 36 31 2E 31 38 36 38 00 00"},
            {"Control channel: noise cancellation on", "04 00 04 00 09 00 0D 02 00 00 00"},
            {"Control channel: you started speaking", "04 00 04 00 4B 00 02 00 01 01"},
            {"Control channel: you stopped speaking", "04 00 04 00 4B 00 02 00 01 09"},
    };

    private final Hub hub;
    private final Handler h = new Handler(Looper.getMainLooper());
    public boolean withChannel = true;

    // simulated physical state
    int code = 0x2420;
    boolean lidOpen, lIn = true, rIn = true, lEar, rEar, caseCharging;
    int l = 100, r = 100, c = 72;
    int mode = Aap.MODE_ANC, adaptive = 50, holdL = Aap.HOLD_NOISE, holdR = Aap.HOLD_NOISE, cycle = Aap.CYCLE_ANC | Aap.CYCLE_TRANSPARENCY;
    boolean ca = true, offAllowed = false;
    /** Test: the earbuds ignore the next setting (as real ones do when no bud is worn). */
    public int refuse;
    String name = "My earbuds";

    public Sim(Hub hub) { this.hub = hub; }

    public void start(boolean channel) {
        withChannel = channel;
        h.removeCallbacksAndMessages(null);
        hub.simulated = true;
        hub.clear();
        hub.channelStatus = channel ? "Simulated control channel" : "Simulated: no control channel (like a phone without root)";
        lidOpen = false; lIn = rIn = true; lEar = rEar = false;
        advert();
        if (channel) connect();
        else hub.channelFailed(hub.channelStatus);
    }

    public void stop() {
        h.removeCallbacksAndMessages(null);
        hub.simulated = false;
        hub.clear();
        hub.channelStatus = "Not tried yet";
    }

    private void connect() {
        hub.setChannel(this, "simulator");
        hub.setConnectedDevice("00:00:5E:00:53:01", name);
        h.postDelayed(() -> {
            hub.onAapPacket(info());
            dumpSettings();
            battery();
        }, 300);
    }

    /** What earbuds send after "request notifications": every current setting. */
    private void dumpSettings() {
        push(Aap.control(Aap.C_LISTENING_MODE, mode));
        push(Aap.control(Aap.C_ALLOW_OFF, offAllowed ? 1 : 2));
        push(Aap.control(Aap.C_CONVO, ca ? 1 : 2));
        push(Aap.control(Aap.C_ADAPTIVE_LEVEL, adaptive));
        push(Aap.control(Aap.C_HOLD_MODE, holdR, holdL));
        push(Aap.control(Aap.C_CYCLE, cycle));
    }

    private byte[] info() {
        byte[] n = String.join("\u0000", name, "A3048", "Apple Inc.", "SIM0000001", "7E93", "").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] p = new byte[11 + n.length];
        p[0] = 4; p[2] = 4; p[4] = Aap.OP_INFO; p[6] = 2; p[7] = (byte) 0xD5; p[9] = 4;
        System.arraycopy(n, 0, p, 11, n.length);
        return p;
    }

    // ---------------------------------------------------------------- actions (buttons + demo)

    public void openCase() { lidOpen = true; advert(); }
    public void closeCase() { lidOpen = false; advert(); }
    public void wear() { lIn = rIn = false; lEar = rEar = true; lidOpen = false; update(); }
    public void removeLeft() { lEar = false; update(); }
    public void removeRight() { rEar = false; update(); }
    public void putBack() { lEar = rEar = true; lIn = rIn = false; update(); }
    public void intoCase() { lEar = rEar = false; lIn = rIn = true; update(); }
    public void chargeCase() { caseCharging = !caseCharging; update(); }
    public void drain() { l = Math.max(0, l - 10); r = Math.max(0, r - 10); update(); }
    public void speak(boolean start) { if (withChannel) push(Aap.hex(start ? SAMPLES[6][1] : SAMPLES[7][1])); }

    public void nod() { gesture(true); }
    public void shake() { gesture(false); }

    private void gesture(boolean nod) {
        if (!withChannel) return;
        hub.reactions().startTracking("simulator");
        int base = 1200;
        for (int i = 0; i < 8; i++) { final int k = i; h.postDelayed(() -> push(HeadGestures.packet(0, base, base)), 30L * k); }
        int[] swings = {0, 2600, 0, -2600, 0, 2600, 0};
        for (int i = 0; i < swings.length; i++) {
            final int v = swings[i];
            h.postDelayed(() -> push(nod ? HeadGestures.packet(0, base + v, base + v) : HeadGestures.packet(0, base + v, base - v)),
                    300 + 160L * i);
        }
        h.postDelayed(() -> { if (!hub.prefs.getBoolean("tracking_test", false)) hub.reactions().stopTracking(); }, 1800);
    }

    public void replaySamples() {
        for (int i = 0; i < SAMPLES.length; i++) {
            final String[] s = SAMPLES[i];
            h.postDelayed(() -> {
                byte[] b = Aap.hex(s[1]);
                if (s[0].startsWith("Advert")) {
                    PodState p = Proximity.parse(b, -48, System.currentTimeMillis());
                    hub.reactions().note("Replay: " + s[0] + (p == null ? " → not understood" : " → OK"));
                    if (p != null) hub.onBle(p);
                } else if (withChannel) {
                    hub.reactions().note("Replay: " + s[0]);
                    hub.onAapPacket(b);
                }
            }, 1200L * i);
        }
    }

    /** About 14 seconds: open case, wear, take one out and back, talk. */
    public void demo() {
        h.removeCallbacksAndMessages(null);
        intoCase(); closeCase();
        h.postDelayed(this::openCase, 800);
        h.postDelayed(this::wear, 3500);
        h.postDelayed(this::removeRight, 6000);
        h.postDelayed(this::putBack, 8000);
        h.postDelayed(() -> speak(true), 10000);
        h.postDelayed(() -> speak(false), 12500);
    }

    private void update() { advert(); if (withChannel) { battery(); ear(); } }

    private void advert() {
        byte[] f = Proximity.build(code, true, l, r, (lIn || rIn) ? c : -1, lIn && l < 100, rIn && r < 100, caseCharging,
                lEar, rEar, lIn, rIn, lidOpen);
        PodState s = Proximity.parse(f, -45, System.currentTimeMillis());
        if (s != null) hub.onBle(s);
    }

    private void battery() {
        int cs = caseCharging ? 1 : 2;
        push(Aap.packet(Aap.OP_BATTERY, 3,
                4, 1, l, lIn ? 1 : 2, 1,
                2, 1, r, rIn ? 1 : 2, 1,
                8, 1, c, (lIn || rIn || caseCharging) ? cs : 4, 1));
    }

    private void ear() {
        int ls = lEar ? 0 : lIn ? 2 : 1, rs = rEar ? 0 : rIn ? 2 : 1;
        push(Aap.packet(Aap.OP_EAR, ls, rs));
    }

    private void push(byte[] p) { if (p != null) h.post(() -> { if (hub.acceptsSimulator(this)) hub.onAapPacket(p); }); }

    /** The "earbuds" answer every setting with the same packet, as the real ones do. */
    @Override public boolean send(byte[] p) {
        int op = Aap.opcode(p);
        if (op == Aap.OP_NOTIFY) { h.post(this::dumpSettings); return true; }
        if (op == Aap.OP_CONTROL) {
            int id = p[6] & 0xFF;
            if (refuse > 0 && id != Aap.C_ALLOW_OFF) { refuse--; hub.reactions().note("Simulated earbuds ignored setting 0x" + Integer.toHexString(id)); return true; }
            if (id == Aap.C_ALLOW_OFF) offAllowed = p[7] == 1;
            if (id == Aap.C_LISTENING_MODE) {
                if (p[7] == Aap.MODE_OFF && !offAllowed) { hub.reactions().note("Simulated earbuds refused Off (not allowed yet)"); return true; }
                mode = p[7];
            }
            if (id == Aap.C_CONVO) ca = p[7] == 1;
            if (id == Aap.C_ADAPTIVE_LEVEL) adaptive = p[7] & 0xFF;
            if (id == Aap.C_HOLD_MODE) { holdR = p[7]; holdL = p[8]; }
            if (id == Aap.C_CYCLE) cycle = p[7];
            h.postDelayed(() -> {if(hub.acceptsSimulator(this)) hub.onAapPacket(p.clone());},80);
        } else if (op == Aap.OP_RENAME) {
            int len = p[7] & 0xFF;
            name = new String(p, 9, len, java.nio.charset.StandardCharsets.UTF_8);
            h.postDelayed(() -> {if(hub.acceptsSimulator(this)) hub.onAapPacket(info());},120);
        }
        return true;
    }
}
