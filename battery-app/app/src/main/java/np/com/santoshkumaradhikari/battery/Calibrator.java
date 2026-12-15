package np.com.santoshkumaradhikari.battery;

/**
 * Learns, per phone, how BATTERY_PROPERTY_CURRENT_NOW is reported, so every reading can be
 * turned into milliamps with "+ = into the battery, - = out of the battery".
 *
 * Android documents microamps with positive = charging, but phones differ:
 *  - unit: most report µA, some report mA;
 *  - sign: some flip it (negative while charging), some always report a positive magnitude.
 *
 * Unit evidence, strongest first:
 *  1. a CHARGE_COUNTER rate measured over the same minutes (ratio ≈ 1 → µA, ≈ 0.001 → mA);
 *  2. magnitude: any |raw| above 30 000 cannot be mA on a phone (30 A), so it is µA;
 *  3. after many samples with nothing above 30 000 while charging or in use, mA is likely.
 * Sign evidence: majority sign of readings while charging vs while unplugged.
 *
 * Pure Java so it can be unit tested; state is saved by the caller.
 */
public final class Calibrator {
    public static final int UNIT_UNKNOWN = 0, UNIT_MICRO = 1, UNIT_MILLI = 2;
    public static final int SIGN_UNKNOWN = 0, SIGN_NORMAL = 1, SIGN_FLIPPED = 2, SIGN_ABS_POS = 3, SIGN_ABS_NEG = 4;

    /** How the unit was decided, for the confidence label. */
    public static final int BY_NONE = 0, BY_MAGNITUDE = 1, BY_COUNTER = 2, BY_HEURISTIC = 3;

    public int unit = UNIT_UNKNOWN;
    public int unitBy = BY_NONE;
    public long samples;          // samples with a non-zero reading
    public long bigSamples;       // |raw| > 30 000
    // sign evidence
    public long chargePos, chargeNeg, dischPos, dischNeg;

    static final long MICRO_ONLY = 30_000;

    /** Feed one raw reading. charging = status CHARGING and plugged; discharging = unplugged. */
    public void observe(long raw, boolean charging, boolean discharging) {
        if (raw == 0 || raw == Long.MIN_VALUE || raw == Integer.MIN_VALUE) return;
        samples++;
        long a = Math.abs(raw);
        if (a > MICRO_ONLY) {
            bigSamples++;
            if (unitBy != BY_COUNTER) { unit = UNIT_MICRO; unitBy = BY_MAGNITUDE; }
        }
        // Only count clearly non-trivial currents as sign evidence (5 mA either unit guess).
        if (a >= 5) {
            if (charging) { if (raw > 0) chargePos++; else chargeNeg++; }
            else if (discharging) { if (raw > 0) dischPos++; else dischNeg++; }
        }
        if (unit == UNIT_UNKNOWN && samples >= 200 && bigSamples == 0 && chargePos + chargeNeg >= 30) {
            // Charged for a while and never above 30 000: a µA phone would have shown ≥ 30 mA·1000.
            unit = UNIT_MILLI; unitBy = BY_HEURISTIC;
        }
    }

    /**
     * Cross-check with the fuel gauge: average |raw| over a window vs |Δcharge counter| / Δt (µA).
     * Only call with windows of at least a few minutes and a counter change of ≥ 2 mAh.
     */
    public void observeCounterRate(double avgAbsRaw, double counterRateMicroAmps) {
        if (counterRateMicroAmps <= 0 || avgAbsRaw <= 0) return;
        double ratio = avgAbsRaw / counterRateMicroAmps;
        if (ratio > 0.5 && ratio < 2.0) { unit = UNIT_MICRO; unitBy = BY_COUNTER; }
        else if (ratio > 0.0005 && ratio < 0.002) { unit = UNIT_MILLI; unitBy = BY_COUNTER; }
    }

    public int sign() {
        long c = chargePos + chargeNeg, d = dischPos + dischNeg;
        boolean cKnown = c >= 10, dKnown = d >= 10;
        Boolean cPos = cKnown ? (chargePos > chargeNeg * 3 ? Boolean.TRUE : chargeNeg > chargePos * 3 ? Boolean.FALSE : null) : null;
        Boolean dPos = dKnown ? (dischPos > dischNeg * 3 ? Boolean.TRUE : dischNeg > dischPos * 3 ? Boolean.FALSE : null) : null;
        if (cPos != null && dPos != null) {
            if (cPos && !dPos) return SIGN_NORMAL;
            if (!cPos && dPos) return SIGN_FLIPPED;
            return cPos ? SIGN_ABS_POS : SIGN_ABS_NEG;
        }
        // One side only: assume the documented convention unless that side contradicts it.
        if (dPos != null) return dPos ? SIGN_FLIPPED : SIGN_NORMAL;
        if (cPos != null) return cPos ? SIGN_NORMAL : SIGN_FLIPPED;
        return SIGN_UNKNOWN;
    }

    /** Unit to use now: learned, else a best guess by magnitude of this reading. */
    public int unitOr(long raw) {
        if (unit != UNIT_UNKNOWN) return unit;
        return UNIT_MICRO; // Android's documented unit
    }

    /**
     * Raw reading → mA, + = into battery. pluggedCharging tells the direction for phones that
     * only report a magnitude.
     */
    public double toMilliAmps(long raw, boolean pluggedCharging) { return toMilliAmps(raw, pluggedCharging, pluggedCharging); }

    /** With the charger unplugged current can only flow out of the battery, whatever the phone's sign. */
    public double toMilliAmps(long raw, boolean plugged, boolean pluggedCharging) {
        if (raw == Long.MIN_VALUE || raw == Integer.MIN_VALUE) return Double.NaN;
        double ma = unitOr(raw) == UNIT_MILLI ? raw : raw / 1000.0;
        if (!plugged) return -Math.abs(ma);
        // Until charging itself has been seen enough, trust the charger state for the direction.
        if (pluggedCharging && chargePos + chargeNeg < 10) return Math.abs(ma);
        switch (sign()) {
            case SIGN_FLIPPED: return -ma;
            case SIGN_ABS_POS: case SIGN_ABS_NEG: return pluggedCharging ? Math.abs(ma) : -Math.abs(ma);
            default: return ma;
        }
    }

    public String unitLabel() {
        String u = unit == UNIT_MICRO ? "µA" : unit == UNIT_MILLI ? "mA" : "not yet known (guessing µA)";
        String by = unitBy == BY_COUNTER ? " — confirmed against the charge counter"
                : unitBy == BY_MAGNITUDE ? " — from reading size" : unitBy == BY_HEURISTIC ? " — probable" : "";
        return u + by;
    }

    public String signLabel() {
        switch (sign()) {
            case SIGN_NORMAL: return "standard (+ while charging)";
            case SIGN_FLIPPED: return "flipped by this phone — corrected";
            case SIGN_ABS_POS: case SIGN_ABS_NEG: return "phone gives size only — direction taken from charger state";
            default: return "learning (needs a few minutes charging and unplugged)";
        }
    }

    /** Unit settled and the sign seen both while charging and while unplugged. */
    public boolean confident() {
        return unit != UNIT_UNKNOWN && chargePos + chargeNeg >= 10 && dischPos + dischNeg >= 10 && sign() != SIGN_UNKNOWN;
    }

    // --- persistence as a compact string ---
    public String save() {
        return unit + "," + unitBy + "," + samples + "," + bigSamples + "," + chargePos + "," + chargeNeg + "," + dischPos + "," + dischNeg;
    }

    public static Calibrator load(String s) {
        Calibrator c = new Calibrator();
        if (s == null) return c;
        try {
            String[] p = s.split(",");
            c.unit = Integer.parseInt(p[0]); c.unitBy = Integer.parseInt(p[1]);
            c.samples = Long.parseLong(p[2]); c.bigSamples = Long.parseLong(p[3]);
            c.chargePos = Long.parseLong(p[4]); c.chargeNeg = Long.parseLong(p[5]);
            c.dischPos = Long.parseLong(p[6]); c.dischNeg = Long.parseLong(p[7]);
        } catch (RuntimeException ignored) { return new Calibrator(); }
        return c;
    }
}
