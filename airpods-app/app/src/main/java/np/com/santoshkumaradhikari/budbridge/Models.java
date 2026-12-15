package np.com.santoshkumaradhikari.budbridge;

import java.util.HashMap;
import java.util.Map;

/**
 * Model codes found in Apple's proximity advertisement (two bytes after the 0x01 prefix).
 * The table follows public community research (CAPod, OpenPods, LibrePods notes).
 * Device names are used only to say which product the user owns.
 */
public final class Models {
    public static final int ANC = 1, ADAPTIVE = 2, CONVO = 4, HEAD_GESTURES = 8, CASE = 16, SINGLE = 32, STEM = 64;

    public static final class Model {
        public final int code; public final String name; public final int caps;
        Model(int code, String name, int caps) { this.code = code; this.name = name; this.caps = caps; }
        public boolean has(int cap) { return (caps & cap) != 0; }
    }

    public static final Model UNKNOWN_MODEL = new Model(0, "Apple earbuds", CASE);
    private static final Map<Integer, Model> BY_CODE = new HashMap<>();

    private static void add(int code, String name, int caps) { BY_CODE.put(code, new Model(code, name, caps)); }

    static {
        int buds = CASE | STEM;
        add(0x0220, "AirPods (1st gen)", buds);
        add(0x0F20, "AirPods (2nd gen)", buds);
        add(0x1320, "AirPods (3rd gen)", buds);
        add(0x1920, "AirPods 4", buds | HEAD_GESTURES);
        add(0x1B20, "AirPods 4 (ANC)", buds | ANC | ADAPTIVE | CONVO | HEAD_GESTURES);
        add(0x0E20, "AirPods Pro", buds | ANC);
        add(0x1420, "AirPods Pro 2", buds | ANC | ADAPTIVE | CONVO | HEAD_GESTURES);
        add(0x2420, "AirPods Pro 2 (USB-C)", buds | ANC | ADAPTIVE | CONVO | HEAD_GESTURES);
        add(0x2720, "AirPods Pro 3", buds | ANC | ADAPTIVE | CONVO | HEAD_GESTURES);
        add(0x0A20, "AirPods Max", SINGLE | ANC);
        add(0x1F20, "AirPods Max (USB-C)", SINGLE | ANC);
        add(0x2D20, "AirPods Max 2", SINGLE | ANC | ADAPTIVE | CONVO);
        add(0x0B20, "Powerbeats Pro", CASE);
        add(0x1D20, "Powerbeats Pro 2", CASE | ANC);
        add(0x1120, "Beats Studio Buds", CASE | ANC);
        add(0x1620, "Beats Studio Buds +", CASE | ANC);
        add(0x1220, "Beats Fit Pro", CASE | ANC);
        add(0x2620, "Beats Solo Buds", CASE);
        add(0x0620, "Beats Solo3", SINGLE);
        add(0x2520, "Beats Solo 4", SINGLE);
        add(0x0C20, "Beats Solo Pro", SINGLE | ANC);
        add(0x1720, "Beats Studio Pro", SINGLE | ANC);
        add(0x0520, "BeatsX", SINGLE);
        add(0x1020, "Beats Flex", SINGLE);
        add(0x0320, "Powerbeats3", SINGLE);
        add(0x0D20, "Powerbeats4", SINGLE);
    }

    public static Model byCode(int code) {
        Model m = BY_CODE.get(code);
        return m != null ? m : new Model(code, String.format("Apple audio (0x%04X)", code), CASE);
    }

    /** AAP device info sends model numbers like "A3048"; map the common ones to names. */
    public static Model byModelNumber(String number, Model fallback) {
        if (number == null) return fallback;
        switch (number) {
            case "A2084": case "A2083": return byCode(0x0E20);
            case "A2698": case "A2699": case "A2931": return byCode(0x1420);
            case "A3047": case "A3048": case "A3049": return byCode(0x2420);
            default: return fallback;
        }
    }

    private Models() {}
}
