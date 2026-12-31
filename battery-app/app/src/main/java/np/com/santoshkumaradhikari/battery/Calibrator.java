package np.com.santoshkumaradhikari.battery;

/**
 * Learns, per phone, how BATTERY_PROPERTY_CURRENT_NOW is reported, so every reading can be
 * turned into milliamps with "+ = into the battery, - = out of the battery".
 *
 * Android documents microamps and a signed current. Nonstandard unit correction requires
 * three matching counter windows; magnitude alone cannot establish mA. Nonstandard
 * direction is inferred only from both signed charging and discharging observations.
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
    private int candidateUnit, candidateCount;
    public long samples;          // samples with a non-zero reading
    public long bigSamples;       // |raw| > 30 000
    // sign evidence
    public long chargePos, chargeNeg, dischPos, dischNeg;

    static final long MICRO_ONLY = 30_000;

    /** Feed one raw reading. charging = status CHARGING and plugged; discharging = unplugged. */
    public void observe(long raw, boolean charging, boolean discharging) {
        if (raw == 0 || raw == Long.MIN_VALUE || raw == Integer.MIN_VALUE || Math.abs(raw) > 12_000_000L) return;
        samples++;
        long a = Math.abs(raw);
        if (a > MICRO_ONLY) {
            bigSamples++;
            if (unitBy != BY_COUNTER) { unit = UNIT_MICRO; unitBy = BY_MAGNITUDE; }
        }
        // Only count clearly non-trivial currents as sign evidence (5 mA either unit guess).
        if (a >= (unitOr(raw)==UNIT_MILLI ? 5 : 5_000)) {
            if (charging) { if (raw > 0) chargePos++; else chargeNeg++; }
            else if (discharging) { if (raw > 0) dischPos++; else dischNeg++; }
        }
        // Magnitude alone cannot establish milliamps.
    }

    /**
     * Cross-check with the fuel gauge: average |raw| over a window vs |Δcharge counter| / Δt (µA).
     * Only call with windows of at least a few minutes and a counter change of ≥ 2 mAh.
     */
    public void observeCounterRate(double avgAbsRaw, double counterRateMicroAmps) {
        if (counterRateMicroAmps <= 0 || avgAbsRaw <= 0) return;
        double ratio = avgAbsRaw / counterRateMicroAmps;
        int next = ratio >= .8 && ratio <= 1.2 ? UNIT_MICRO : ratio >= .0008 && ratio <= .0012 ? UNIT_MILLI : UNIT_UNKNOWN;
        if (next == UNIT_UNKNOWN) { candidateCount = 0; candidateUnit = 0; return; }
        if (next != candidateUnit) { candidateUnit = next; candidateCount = 0; }
        if (++candidateCount >= 3) {
            if(unitOr(0)!=next){chargePos=chargeNeg=dischPos=dischNeg=0;}
            unit = next; unitBy = BY_COUNTER;
        }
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
        if (dPos != null && !dPos || cPos != null && cPos) return SIGN_NORMAL;
        return SIGN_UNKNOWN;
    }

    /** Unit to use now: learned, else a best guess by magnitude of this reading. */
    public int unitOr(long raw) {
        if (unit != UNIT_UNKNOWN && unitBy != BY_HEURISTIC) return unit;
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
        if (!Double.isFinite(ma) || Math.abs(ma) > 12000) return Double.NaN;
        if (ma == 0) return 0;
        if (!plugged) {
            if (sign() == SIGN_FLIPPED) return ma > 0 ? -ma : Double.NaN;
            if (sign() == SIGN_ABS_POS) return ma > 0 ? -ma : Double.NaN;
            if (sign() == SIGN_ABS_NEG || ma < 0) return ma;
            return Double.NaN; // conflicting reported sign until evidence
        }
        // Until charging itself has been seen enough, trust the charger state for the direction.
        if (pluggedCharging && chargePos + chargeNeg < 10) return ma >= 0 ? ma : Double.NaN;
        switch (sign()) {
            case SIGN_FLIPPED: return -ma;
            case SIGN_NORMAL: return ma;
            case SIGN_ABS_POS: case SIGN_ABS_NEG: return pluggedCharging ? Math.abs(ma) : Double.NaN;
            default: return pluggedCharging && ma<0 ? Double.NaN : ma;
        }
    }

    public String unitLabel() {
        String u = unit == UNIT_MICRO ? "µA" : unit == UNIT_MILLI ? "mA" : "µA (documented default)";
        String by = unitBy == BY_COUNTER ? " — agrees with charge counter (not calibrated)"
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
        return unit != UNIT_UNKNOWN && unitBy != BY_HEURISTIC && chargePos + chargeNeg >= 10 && dischPos + dischNeg >= 10
                && (chargePos>chargeNeg*3||chargeNeg>chargePos*3) && (dischPos>dischNeg*3||dischNeg>dischPos*3) && sign()!=SIGN_UNKNOWN;
    }

    // --- persistence as a compact string ---
    public String save() {
        return unit + "," + unitBy + "," + samples + "," + bigSamples + "," + chargePos + "," + chargeNeg + "," + dischPos + "," + dischNeg + "," + candidateUnit + "," + candidateCount;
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
            if (p.length >= 10) { c.candidateUnit = Integer.parseInt(p[8]); c.candidateCount = Integer.parseInt(p[9]); }
            if (c.unitBy == BY_HEURISTIC) { c.unit = UNIT_UNKNOWN; c.unitBy = BY_NONE; }
        } catch (RuntimeException ignored) { return new Calibrator(); }
        return c;
    }
}
