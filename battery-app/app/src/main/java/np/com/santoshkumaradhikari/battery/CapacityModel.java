package np.com.santoshkumaradhikari.battery;

import java.util.List;

/**
 * Combines per-session capacity measurements into one number with an honest confidence label,
 * plus the formulas for health, cycles, wear and scores. Pure Java (unit tested).
 */
public final class CapacityModel {
    public static final String LEARNING = "Learning", ESTIMATED = "Estimated", VERIFIED = "Verified";

    /** One session's measurement. counter may be NaN. */
    public static final class Point {
        public final double coulomb, counter; public final int span;
        public Point(double coulomb, double counter, int span) { this.coulomb = coulomb; this.counter = counter; this.span = span; }
    }

    public static final class Result {
        public double capacityMah = Double.NaN;  // best estimate
        public double spreadPct = Double.NaN;    // weighted relative std dev between sessions
        public double counterMah = Double.NaN;   // fuel-gauge (counter) mean
        public double agreementPct = Double.NaN; // |coulomb - counter| / coulomb
        public int sessions;
        public String confidence = LEARNING;
        public String why = "Charge from below 70 % to above 90 % (or use it from 90 % down) at least once to measure.";
    }

    /** Most recent first is not required; uses the latest 10 valid points. */
    public static Result combine(List<Point> pts) {
        Result r = new Result();
        double sw = 0, s = 0, s2 = 0, cw = 0, cs = 0;
        int n = 0, nc = 0;
        int start = Math.max(0, pts.size() - 10);
        for (int i = start; i < pts.size(); i++) {
            Point p = pts.get(i);
            if (!Double.isNaN(p.coulomb)) {
                double w = p.span; sw += w; s += w * p.coulomb; s2 += w * p.coulomb * p.coulomb; n++;
            }
            if (!Double.isNaN(p.counter)) { cw += p.span; cs += p.span * p.counter; nc++; }
        }
        r.sessions = n;
        if (nc > 0) r.counterMah = cs / cw;
        if (n == 0) {
            if (nc > 0) {
                r.capacityMah = r.counterMah; r.confidence = ESTIMATED;
                r.why = "From the phone's fuel gauge only (" + nc + " session" + (nc > 1 ? "s" : "") + "); current readings were not usable for a cross-check.";
            }
            return r;
        }
        double mean = s / sw;
        double var = Math.max(0, s2 / sw - mean * mean);
        r.capacityMah = mean;
        r.spreadPct = n > 1 ? Math.sqrt(var) / mean * 100 : Double.NaN;
        if (nc > 0) r.agreementPct = Math.abs(mean - r.counterMah) / mean * 100;

        boolean steady = n >= 3 && r.spreadPct < 4;
        boolean agrees = nc > 0 && r.agreementPct < 4;
        if (steady && (agrees || (nc == 0 && n >= 5 && r.spreadPct < 3))) {
            r.confidence = VERIFIED;
            r.why = n + " sessions agree within " + fmt1(r.spreadPct) + " %"
                    + (agrees ? " and the fuel gauge agrees within " + fmt1(r.agreementPct) + " %." : ".");
        } else {
            r.confidence = ESTIMATED;
            StringBuilder b = new StringBuilder();
            b.append(n).append(" session").append(n > 1 ? "s" : "");
            if (n < 3) b.append("; needs 3 for Verified");
            else if (!steady) b.append("; sessions differ by ").append(fmt1(r.spreadPct)).append(" % (needs < 4 %)");
            if (nc > 0 && !agrees) b.append("; fuel gauge differs by ").append(fmt1(r.agreementPct)).append(" %");
            if (nc == 0) b.append("; this phone gives no charge counter to cross-check");
            r.why = b.append('.').toString();
        }
        return r;
    }

    public static double healthPct(double measured, double design) {
        if (Double.isNaN(measured) || design <= 0) return Double.NaN;
        return measured / design * 100;
    }

    /** Equivalent full cycles from charge moved (mAh) and capacity. */
    public static double cycles(double mahMoved, double capacity) {
        return capacity > 0 ? mahMoved / capacity : Double.NaN;
    }

    /**
     * Wear model for one charge session (clearly an estimate): equivalent cycles × stress.
     * Stress: average temperature over 35 °C ×1.5, over 40 °C ×2; finishing at 100 % ×1.2.
     * Returns estimated capacity loss in % assuming 0.02 % per weighted cycle
     * (≈ 20 % loss after 1000 gentle cycles, a typical Li-ion rating).
     */
    public static double wearPct(double mah, double capacity, double avgTempC, int endLevel) {
        if (capacity <= 0) return Double.NaN;
        double stress = avgTempC > 40 ? 2.0 : avgTempC > 35 ? 1.5 : 1.0;
        if (endLevel >= 100) stress *= 1.2;
        return mah / capacity * stress * 0.02;
    }

    /** Composite health score: 60 % capacity health, 20 % thermal history, 20 % cycles. */
    public static int healthScore(double healthPct, double hotFraction, double cycles) {
        double cap = Double.isNaN(healthPct) ? Double.NaN : clamp(healthPct, 0, 100);
        double thermal = Double.isNaN(hotFraction) ? 100 : clamp(100 - hotFraction * 400, 0, 100);
        double cyc = Double.isNaN(cycles) ? Double.NaN : clamp(100 - cycles / 8.0, 0, 100);
        double w = 0, s = 0;
        if (!Double.isNaN(cap)) { s += 0.6 * cap; w += 0.6; }
        s += 0.2 * thermal; w += 0.2;
        if (!Double.isNaN(cyc)) { s += 0.2 * cyc; w += 0.2; }
        if (w < 0.6) return -1; // not enough to say anything
        return (int) Math.round(s / w);
    }

    /**
     * Charge session score 0–100: speed 50 (vs the best average power this charger type reached),
     * temperature 30 (full below 38 °C, zero at 45 °C), steadiness 20 (current variation).
     */
    public static int sessionScore(double avgPowerMw, double bestPowerMw, double peakTempC, double cv) {
        double speed = bestPowerMw > 0 ? 50 * Math.min(1, avgPowerMw / bestPowerMw) : 50;
        double temp = peakTempC <= 38 ? 30 : peakTempC >= 45 ? 0 : 30 * (45 - peakTempC) / 7.0;
        double steady = 20 * clamp(1 - cv, 0, 1);
        return (int) Math.round(speed + temp + steady);
    }

    public static String speedLabel(double watts) {
        if (watts <= 0.1) return "Not charging";
        if (watts < 5) return "Slow";
        if (watts < 10) return "Normal";
        if (watts < 20) return "Fast";
        if (watts < 45) return "Super fast";
        return "Ultra fast";
    }

    /**
     * Time to full in ms from current, with taper: above 80 % phones switch to constant voltage
     * and current falls roughly linearly to ~10 % of the CC value, so the last 20 % take about
     * twice as long. Returns -1 if not computable.
     */
    public static long timeToFullMs(int level, double capacityMah, double currentMa) {
        if (capacityMah <= 0 || currentMa <= 5 || level >= 100) return -1;
        double hours = 0;
        int ccEnd = 80;
        if (level < ccEnd) {
            hours += (ccEnd - level) / 100.0 * capacityMah / currentMa;
            hours += 0.20 * capacityMah / (currentMa * 0.55);
        } else {
            // already tapering: current now is roughly the taper current at this level
            hours += (100 - level) / 100.0 * capacityMah / (currentMa * 0.75);
        }
        return (long) (hours * 3_600_000);
    }

    static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    static String fmt1(double v) { return String.format(java.util.Locale.US, "%.1f", v); }
}
