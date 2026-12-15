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
    private static final Map<String, Integer> BY_NUMBER = new HashMap<>();

    /** @param numbers Apple model numbers of the earbuds/headphones (as AAP device info reports them). */
    private static void add(int code, String name, int caps, String... numbers) {
        BY_CODE.put(code, new Model(code, name, caps));
        for (String n : numbers) BY_NUMBER.put(n, code);
    }

    static {
        int buds = CASE | STEM;
        int full = buds | ANC | ADAPTIVE | CONVO | HEAD_GESTURES;
        add(0x0220, "AirPods (1st gen)", buds, "A1523", "A1722");
        add(0x0F20, "AirPods (2nd gen)", buds, "A2031", "A2032");
        add(0x1320, "AirPods (3rd gen)", buds, "A2564", "A2565");
        add(0x1920, "AirPods 4", buds | HEAD_GESTURES, "A3050", "A3053", "A3054");
        add(0x1B20, "AirPods 4 (ANC)", full, "A3055", "A3056", "A3057");
        add(0x3620, "AirPods (5th gen)", full);
        add(0x3020, "AirPods (5th gen, wireless case)", full);
        add(0x0E20, "AirPods Pro", buds | ANC, "A2083", "A2084");
        add(0x1420, "AirPods Pro 2", full, "A2698", "A2699", "A2931");
        add(0x2420, "AirPods Pro 2 (USB-C)", full, "A3047", "A3048", "A3049");
        add(0x2720, "AirPods Pro 3", full, "A3063", "A3064", "A3065");
        add(0x0A20, "AirPods Max", SINGLE | ANC, "A2096");
        add(0x1F20, "AirPods Max (USB-C)", SINGLE | ANC, "A3184");
        add(0x2D20, "AirPods Max 2", SINGLE | ANC | ADAPTIVE | CONVO | HEAD_GESTURES, "A3454");
        add(0x0B20, "Powerbeats Pro", CASE, "A2047", "A2048", "A2453", "A2454");
        add(0x1D20, "Powerbeats Pro 2", CASE | ANC | HEAD_GESTURES, "A3157", "A3158", "A3159");
        add(0x1120, "Beats Studio Buds", CASE | ANC, "A2512", "A2513", "A2514");
        add(0x1620, "Beats Studio Buds +", CASE | ANC, "A2871", "A2872", "A2952");
        add(0x1220, "Beats Fit Pro", CASE | ANC, "A2576", "A2577", "A2578");
        add(0x2620, "Beats Solo Buds", CASE, "A3150", "A3151", "A3153");
        add(0x0620, "Beats Solo3", SINGLE, "A1796");
        add(0x2520, "Beats Solo 4", SINGLE, "A3140");
        add(0x0C20, "Beats Solo Pro", SINGLE | ANC, "A1881");
        add(0x0920, "Beats Studio3", SINGLE | ANC, "A1914");
        add(0x1720, "Beats Studio Pro", SINGLE | ANC, "A2924");
        add(0x3820, "Beats 360", SINGLE | ANC, "A3577");
        add(0x0520, "BeatsX", SINGLE, "A1763");
        add(0x1020, "Beats Flex", SINGLE, "A2295");
        add(0x0320, "Powerbeats3", SINGLE, "A1747");
        add(0x0D20, "Powerbeats4", SINGLE, "A2015");
    }

    public static Model byCode(int code) {
        Model m = BY_CODE.get(code);
        return m != null ? m : new Model(code, String.format("Apple audio (0x%04X)", code), CASE);
    }

    /** AAP device info sends model numbers like "A3048"; map them to the product. */
    public static Model byModelNumber(String number, Model fallback) {
        if (number == null) return fallback;
        Integer code = BY_NUMBER.get(number.trim().toUpperCase(java.util.Locale.ROOT));
        return code != null ? byCode(code) : fallback;
    }

    private Models() {}
}
