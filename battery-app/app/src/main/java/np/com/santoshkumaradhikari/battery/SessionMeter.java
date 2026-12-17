package np.com.santoshkumaradhikari.battery;

/**
 * Coulomb counter for one charge or discharge session.
 *
 * Capacity is measured edge-to-edge: integration starts the moment the reported level first
 * changes and stops at the last level change. Polling, gauge rounding and lag still add uncertainty.
 * (A reading of "41 %" can mean anything from 41.0 to 41.99 %.)
 *
 * Two signals per session, potentially from the same fuel gauge:
 *  - coulomb: trapezoid integral of the normalised current over time;
 *  - counter: change of the fuel gauge's CHARGE_COUNTER between the same two edges.
 *
 * A gap in sampling longer than MAX_GAP_MS (service killed, phone asleep while discharging)
 * closes the current segment; segments are added up, each one still edge-to-edge.
 * Transitions into 100 % are ignored, because phones often hold or jump the top percent.
 *
 * Pure Java, unit tested in SessionMeterTest.
 */
public final class SessionMeter {
    public static final long MAX_GAP_MS = 120_000;
    public static final int MIN_SPAN_PCT = 15;
    public static final double MIN_PLAUSIBLE_MAH = 300, MAX_PLAUSIBLE_MAH = 30_000;

    public final boolean charging;
    // totals for the whole session (all samples, not edge-limited)
    public double totalMah;           // charge moved, positive number
    public long startTs = -1, lastTs = -1;
    public int startLevel = -1, lastLevel = -1;
    public double peakPowerMw, sumPowerMwMs, peakTempC = -100, sumTempMs, sumCurMs, sumCur2Ms;
    public long coveredMs;            // time between samples that were integrated
    public long gapMs;

    // edge-to-edge accumulation
    double segMahAtEdge = Double.NaN; // integral at the segment's first edge
    long segCounterAtEdge = Long.MIN_VALUE;
    int segFirstEdgeLevel = -1;
    double segMah;                    // integral since the segment started
    double lastCur = Double.NaN;
    long lastCounter = Long.MIN_VALUE;
    // closed + current segment results
    public double edgeMah;            // sum over segments of mAh between first and last edge
    public int edgeSpan;              // sum over segments of the % between those edges
    public long counterDeltaUah;      // same edges, from CHARGE_COUNTER
    public int counterSpan;
    // live (open segment) last-edge values
    double openEdgeMah; int openEdgeSpan; long openCounterUah; int openCounterSpan;

    public SessionMeter(boolean charging) { this.charging = charging; }

    /**
     * @param ma normalised current, + into battery
     * @param counterUah CHARGE_COUNTER in µAh or Long.MIN_VALUE if unsupported
     */
    public void add(long ts, int level, double ma, long counterUah, double voltageMv, double tempC) {
        if (level < 0 || level > 100) {
            if (lastTs >= 0 && ts > lastTs) {
                gapMs += ts - lastTs; lastTs = ts; lastCur = Double.NaN;
                closeSegment();
            }
            return;
        }
        if (startTs < 0) { startTs = ts; startLevel = level; }
        double flow = Double.isNaN(ma) ? Double.NaN : (charging ? ma : -ma); // positive in session direction
        boolean gap = false;
        if (lastTs >= 0) {
            long dt = ts - lastTs;
            if (dt <= 0) return;
            if (dt > MAX_GAP_MS || Double.isNaN(flow) || Double.isNaN(lastCur)) {
                gapMs += dt;
                gap = true;
                closeSegment();
            } else {
                double mah = ((lastCur + flow) / 2.0) * dt / 3_600_000.0;
                segMah += mah;
                totalMah += mah;
                coveredMs += dt;
                double p = flow * voltageMv / 1000.0; // net battery-side mW in session direction
                sumPowerMwMs += p * dt;
                sumTempMs += tempC * dt;
                sumCurMs += flow * dt;
                sumCur2Ms += flow * flow * dt;
            }
        }
        if (!Double.isNaN(ma)) peakPowerMw = Math.max(peakPowerMw, Math.abs(ma) * voltageMv / 1000.0);
        peakTempC = Math.max(peakTempC, tempC);

        // level edge? (not across a gap: we would not know when it happened)
        if (!gap && lastLevel >= 0 && level != lastLevel && level < 100 && lastLevel < 100) {
            boolean rightWay = charging ? level > lastLevel : level < lastLevel;
            if (rightWay && Math.abs(level - lastLevel) == 1) onEdge(level, counterUah);
            else closeSegment(); // ambiguous jump/reversal: do not interpolate a missing edge
        }
        lastTs = ts; lastLevel = level; lastCur = flow; lastCounter = counterUah;
    }

    private void onEdge(int level, long counterUah) {
        if (segFirstEdgeLevel < 0) {
            segFirstEdgeLevel = level;
            segMahAtEdge = segMah;
            segCounterAtEdge = counterUah;
            openEdgeMah = 0; openEdgeSpan = 0; openCounterUah = 0; openCounterSpan = 0;
            return;
        }
        openEdgeMah = segMah - segMahAtEdge;
        openEdgeSpan = Math.abs(level - segFirstEdgeLevel);
        openCounterUah = 0; openCounterSpan = 0;
        if (counterUah != Long.MIN_VALUE && segCounterAtEdge != Long.MIN_VALUE) {
            long delta = charging ? counterUah - segCounterAtEdge : segCounterAtEdge - counterUah;
            if (delta > 0) { openCounterUah = delta; openCounterSpan = openEdgeSpan; }
        }
    }

    private void closeSegment() {
        edgeMah += openEdgeMah; edgeSpan += openEdgeSpan;
        counterDeltaUah += openCounterUah; counterSpan += openCounterSpan;
        openEdgeMah = 0; openEdgeSpan = 0; openCounterUah = 0; openCounterSpan = 0;
        segFirstEdgeLevel = -1; segMah = 0; segMahAtEdge = Double.NaN; segCounterAtEdge = Long.MIN_VALUE;
    }

    // --- persistence (service can be restarted mid-session) ---
    public String save() {
        Object[] v = { charging ? 1 : 0, totalMah, startTs, lastTs, startLevel, lastLevel, peakPowerMw, sumPowerMwMs,
                peakTempC, sumTempMs, sumCurMs, sumCur2Ms, coveredMs, gapMs, segMahAtEdge, segCounterAtEdge,
                segFirstEdgeLevel, segMah, lastCur, lastCounter, edgeMah, edgeSpan, counterDeltaUah, counterSpan,
                openEdgeMah, openEdgeSpan, openCounterUah, openCounterSpan };
        StringBuilder b = new StringBuilder();
        for (Object o : v) { if (b.length() > 0) b.append(';'); b.append(o); }
        return b.toString();
    }

    public static SessionMeter load(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            String[] p = s.split(";");
            int i = 0;
            SessionMeter m = new SessionMeter(p[i++].equals("1"));
            m.totalMah = d(p[i++]); m.startTs = Long.parseLong(p[i++]); m.lastTs = Long.parseLong(p[i++]);
            m.startLevel = Integer.parseInt(p[i++]); m.lastLevel = Integer.parseInt(p[i++]);
            m.peakPowerMw = d(p[i++]); m.sumPowerMwMs = d(p[i++]); m.peakTempC = d(p[i++]); m.sumTempMs = d(p[i++]);
            m.sumCurMs = d(p[i++]); m.sumCur2Ms = d(p[i++]); m.coveredMs = Long.parseLong(p[i++]); m.gapMs = Long.parseLong(p[i++]);
            m.segMahAtEdge = d(p[i++]); m.segCounterAtEdge = Long.parseLong(p[i++]); m.segFirstEdgeLevel = Integer.parseInt(p[i++]);
            m.segMah = d(p[i++]); m.lastCur = d(p[i++]); m.lastCounter = Long.parseLong(p[i++]);
            m.edgeMah = d(p[i++]); m.edgeSpan = Integer.parseInt(p[i++]); m.counterDeltaUah = Long.parseLong(p[i++]);
            m.counterSpan = Integer.parseInt(p[i++]); m.openEdgeMah = d(p[i++]); m.openEdgeSpan = Integer.parseInt(p[i++]);
            m.openCounterUah = Long.parseLong(p[i++]); m.openCounterSpan = Integer.parseInt(p[i++]);
            return m;
        } catch (RuntimeException e) { return null; }
    }

    private static double d(String s) { return Double.parseDouble(s); }

    public double spanMah() { return edgeMah + openEdgeMah; }
    public int span() { return edgeSpan + openEdgeSpan; }
    public long counterUah() { return counterDeltaUah + openCounterUah; }
    public int counterSpanPct() { return counterSpan + openCounterSpan; }

    /** Full capacity from the coulomb count, or NaN when the span is too short or implausible. */
    public double capacityCoulomb() {
        int s = span();
        if (s < MIN_SPAN_PCT) return Double.NaN;
        double c = spanMah() * 100.0 / s;
        return plausible(c) ? c : Double.NaN;
    }

    /** Full capacity from CHARGE_COUNTER deltas, or NaN. */
    public double capacityCounter() {
        int s = counterSpanPct();
        if (s < MIN_SPAN_PCT) return Double.NaN;
        double c = counterUah() / 1000.0 * 100.0 / s;
        return plausible(c) ? c : Double.NaN;
    }

    static boolean plausible(double c) { return c >= MIN_PLAUSIBLE_MAH && c <= MAX_PLAUSIBLE_MAH; }

    public long durationMs() { return startTs < 0 ? 0 : lastTs - startTs; }
    public double avgPowerMw() { return coveredMs > 0 ? sumPowerMwMs / coveredMs : 0; }
    public double avgTempC() { return coveredMs > 0 ? sumTempMs / coveredMs : peakTempC; }
    public double avgCurrentMa() { return coveredMs > 0 ? sumCurMs / coveredMs : 0; }
    /** Coefficient of variation of the current (0 = perfectly steady). */
    public double currentCv() {
        if (coveredMs <= 0) return 0;
        double m = sumCurMs / coveredMs, v = sumCur2Ms / coveredMs - m * m;
        return m == 0 ? 0 : Math.sqrt(Math.max(0, v)) / Math.abs(m);
    }
    public double coverage() { long d = durationMs(); return d <= 0 ? 0 : (double) coveredMs / d; }
}
