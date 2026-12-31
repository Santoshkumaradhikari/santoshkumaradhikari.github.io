package np.com.santoshkumaradhikari.battery;

import java.util.Locale;

/** Display-only conversions. Do not use average or placeholder values in energy integration. */
final class ChargeDisplayValues {
    static final long MAX_AGE_MS = 12_000;
    static boolean fresh(long now, long sample) { return sample >= 0 && now >= sample && now - sample <= MAX_AGE_MS; }
    static String watts(double w) {
        if (!Double.isFinite(w)) return "Unavailable";
        if (w == 0) return "0 W (reported)";
        if (Math.abs(w) < .1) return String.format(Locale.US, "%+.1f mW", w * 1000);
        return String.format(Locale.US, "%+.2f W", w);
    }
    static String current(double ma) {
        if (!Double.isFinite(ma)) return "Unavailable";
        if (ma == 0) return "0 mA (reported)";
        return String.format(Locale.US, "%+.1f mA", ma);
    }
    static double avgMa(long raw, Calibrator c, boolean plugged, boolean charging) {
        if (c == null || raw == Long.MIN_VALUE || raw == Integer.MIN_VALUE) return Double.NaN;
        return c.toMilliAmps(raw, plugged, charging);
    }
    static boolean inconsistentZero(double immediate, double average) {
        return immediate == 0 && Double.isFinite(average) && Math.abs(average) >= 5;
    }
}
