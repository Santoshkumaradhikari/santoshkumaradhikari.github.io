package np.com.santoshkumaradhikari.battery;

import java.util.List;

/**
 * Combines per-session capacity measurements into one number with an honest confidence label,
 * plus the formulas for capacity retention, equivalent cycles and projection. Pure Java (unit tested).
 */
public final class CapacityModel {
    public static final String LEARNING = "Learning", ESTIMATED = "Estimated", VERIFIED = "Repeated estimate";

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
        public int counterSessions, pairedSessions;
        public double observedMin=Double.NaN, observedMax=Double.NaN;
        public double roundingLow=Double.NaN, roundingHigh=Double.NaN;
        public String confidence = LEARNING;
        public String why = "Keep using and charging normally. A sufficiently long monitored change can produce a capacity estimate.";
    }

    /** Most recent first is not required; uses the latest 10 valid points. */
    public static Result combine(List<Point> pts) {
        Result r = new Result();
        double sw = 0, s = 0, s2 = 0, cw = 0, cs = 0;
        int n = 0, nc = 0, paired = 0;
        double maxPairDifference = 0;
        int start = Math.max(0, pts.size() - 10);
        for (int i = start; i < pts.size(); i++) {
            Point p = pts.get(i);
            if (p.span < SessionMeter.MIN_SPAN_PCT || p.span > 100) continue;
            double primary=SessionMeter.plausible(p.coulomb)?p.coulomb:p.counter;
            if(SessionMeter.plausible(primary)){
                r.observedMin=Double.isNaN(r.observedMin)?primary:Math.min(r.observedMin,primary);
                r.observedMax=Double.isNaN(r.observedMax)?primary:Math.max(r.observedMax,primary);
                double lo=primary*p.span/(p.span+1.0), hi=primary*p.span/(p.span-1.0);
                r.roundingLow=Double.isNaN(r.roundingLow)?lo:Math.min(r.roundingLow,lo);
                r.roundingHigh=Double.isNaN(r.roundingHigh)?hi:Math.max(r.roundingHigh,hi);
            }
            if (SessionMeter.plausible(p.coulomb)) {
                double w = p.span; sw += w; s += w * p.coulomb; s2 += w * p.coulomb * p.coulomb; n++;
            }
            if (SessionMeter.plausible(p.counter)) {
                cw += p.span; cs += p.span * p.counter; nc++;
                if (SessionMeter.plausible(p.coulomb)) {
                    paired++;
                    maxPairDifference = Math.max(maxPairDifference, Math.abs(p.counter - p.coulomb) / p.coulomb * 100);
                }
            }
        }
        r.sessions = n; r.counterSessions=nc; r.pairedSessions=paired;
        if (nc > 0) r.counterMah = cs / cw;
        if (n == 0) {
            if (nc > 0) {
                r.capacityMah = r.counterMah; r.confidence = ESTIMATED; r.sessions=nc;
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
        boolean agrees = paired >= 3 && maxPairDifference < 4;
        if (steady && agrees) {
            r.confidence = VERIFIED;
            r.why = n + " sessions have a " + fmt1(r.spreadPct) + " % relative spread. " + paired
                    + " paired gauge comparisons differ by less than 4 %. This is repeatability, not lab validation.";
        } else {
            r.confidence = ESTIMATED;
            StringBuilder b = new StringBuilder();
            b.append(n).append(" session").append(n > 1 ? "s" : "");
            if (n < 3) b.append("; needs at least 3 suitable paired sessions");
            else if (!steady) b.append("; sessions differ by ").append(fmt1(r.spreadPct)).append(" % (needs < 4 %)");
            if (nc > 0 && !agrees) b.append("; not enough matching fuel-gauge comparisons");
            if (nc == 0) b.append("; this phone gives no charge counter to cross-check");
            r.why = b.append('.').toString();
        }
        return r;
    }

    public static double healthPct(double measured, double design) {
        if (!SessionMeter.plausible(measured) || !SessionMeter.plausible(design)) return Double.NaN;
        return measured / design * 100;
    }

    /** Equivalent full cycles from charge moved (mAh) and capacity. */
    public static double cycles(double mahMoved, double capacity) {
        return SessionMeter.plausible(capacity) && Double.isFinite(mahMoved) && mahMoved > 0 ? mahMoved / capacity : Double.NaN;
    }

    /** Constant-current projection, not a forecast; actual current and charging limits can change. */
    public static long timeToFullMs(int level, double capacityMah, double currentMa) {
        if (level < 0 || level >= 100 || !SessionMeter.plausible(capacityMah)
                || !Double.isFinite(currentMa) || currentMa <= 5) return -1;
        double h = (100 - level) / 100.0 * capacityMah / currentMa;
        return h > 0 && h <= 72 ? (long) (h * 3_600_000) : -1;
    }

    static String fmt1(double v) { return String.format(java.util.Locale.US, "%.1f", v); }
}
