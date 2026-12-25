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
    public long powerMs, tempMs, counterCoveredMs;
    public double energyWh, peakChargeMw, peakDischargeMw;
    private double lastMw = Double.NaN, lastTemp = Double.NaN;
    private int counterFirstLevel = -1, counterOpenSpan, counterClosedSpan;
    private long counterFirst = Long.MIN_VALUE, counterOpen, counterClosed;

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
                closeSegment(); closeCounter(); lastCounter = Long.MIN_VALUE; lastMw = lastTemp = Double.NaN;
            }
            return;
        }
        if (startTs < 0) { startTs = ts; startLevel = level; }
        double flow = Double.isFinite(ma) ? (charging ? ma : -ma) : Double.NaN; // positive in session direction
        boolean gap = false;
        double mw = Double.isFinite(ma) && Double.isFinite(voltageMv) ? ma * voltageMv / 1000.0 : Double.NaN;
        if (lastTs >= 0) {
            long dt = ts - lastTs;
            if (dt <= 0) return;
            if (dt > MAX_GAP_MS || counterUah == Long.MIN_VALUE || lastCounter == Long.MIN_VALUE || (charging?counterUah-lastCounter:lastCounter-counterUah)<0) closeCounter();
            else {
                counterCoveredMs += dt;
                if (level != lastLevel) {
                    boolean rightWay = charging ? level > lastLevel : level < lastLevel;
                    if (rightWay && Math.abs(level-lastLevel)==1 && level<100 && lastLevel<100) counterEdge(level,counterUah);
                    else closeCounter();
                }
            }
            if (dt <= MAX_GAP_MS && Double.isFinite(lastMw) && Double.isFinite(mw)) {
                double avg = (lastMw+mw)/2;
                sumPowerMwMs += (charging ? avg : -avg)*dt;
                powerMs += dt; energyWh += avg*dt/3_600_000_000.0;
            }
            if (dt <= MAX_GAP_MS && Double.isFinite(lastTemp) && Double.isFinite(tempC)) {
                tempMs += dt; sumTempMs += (lastTemp+tempC)/2*dt;
            }
            if (dt > MAX_GAP_MS || Double.isNaN(flow) || Double.isNaN(lastCur)) {
                gapMs += dt;
                gap = true;
                closeSegment();
            } else {
                double mah = ((lastCur + flow) / 2.0) * dt / 3_600_000.0;
                segMah += mah;
                totalMah += mah;
                coveredMs += dt;

                sumCurMs += flow * dt;
                sumCur2Ms += flow * flow * dt;
            }
        }
        if (Double.isFinite(mw)) {
            peakChargeMw = Math.max(peakChargeMw,mw); peakDischargeMw = Math.max(peakDischargeMw,-mw);
            peakPowerMw = charging ? peakChargeMw : peakDischargeMw;
        }
        if (Double.isFinite(tempC)) peakTempC = Math.max(peakTempC, tempC);

        // level edge? (not across a gap: we would not know when it happened)
        if (!gap && lastLevel >= 0 && level != lastLevel && level < 100 && lastLevel < 100) {
            boolean rightWay = charging ? level > lastLevel : level < lastLevel;
            if (rightWay && Math.abs(level - lastLevel) == 1) onEdge(level, counterUah);
            else closeSegment(); // ambiguous jump/reversal: do not interpolate a missing edge
        }
        lastTs = ts; lastLevel = level; lastCur = flow; lastCounter = counterUah; lastMw = mw; lastTemp = tempC;
    }

    private void counterEdge(int level,long counter) {
        if(counterFirstLevel<0){counterFirstLevel=level;counterFirst=counter;return;}
        long delta=charging?counter-counterFirst:counterFirst-counter;
        counterOpen=delta>0?delta:0;counterOpenSpan=delta>0?Math.abs(level-counterFirstLevel):0;
    }
    private void closeCounter(){
        counterClosed+=counterOpen;counterClosedSpan+=counterOpenSpan;
        counterOpen=0;counterOpenSpan=0;counterFirstLevel=-1;counterFirst=Long.MIN_VALUE;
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
                openEdgeMah, openEdgeSpan, openCounterUah, openCounterSpan, powerMs,tempMs,counterCoveredMs,energyWh,peakChargeMw,peakDischargeMw,lastMw,lastTemp,counterFirstLevel,counterFirst,counterOpen,counterOpenSpan,counterClosed,counterClosedSpan };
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
            if(p.length>i){m.powerMs=Long.parseLong(p[i++]);m.tempMs=Long.parseLong(p[i++]);m.counterCoveredMs=Long.parseLong(p[i++]);m.energyWh=d(p[i++]);m.peakChargeMw=d(p[i++]);m.peakDischargeMw=d(p[i++]);m.lastMw=d(p[i++]);m.lastTemp=d(p[i++]);m.counterFirstLevel=Integer.parseInt(p[i++]);m.counterFirst=Long.parseLong(p[i++]);m.counterOpen=Long.parseLong(p[i++]);m.counterOpenSpan=Integer.parseInt(p[i++]);m.counterClosed=Long.parseLong(p[i++]);m.counterClosedSpan=Integer.parseInt(p[i++]);}
            return m;
        } catch (RuntimeException e) { return null; }
    }

    private static double d(String s) { return Double.parseDouble(s); }

    public double spanMah() { return edgeMah + openEdgeMah; }
    public int span() { return edgeSpan + openEdgeSpan; }
    public long counterUah() { return counterClosed + counterOpen; }
    public int counterSpanPct() { return counterClosedSpan + counterOpenSpan; }

    /** Full capacity from the coulomb count, or NaN when the span is too short or implausible. */
    public double capacityCoulomb() {
        int s = span();
        if (s < MIN_SPAN_PCT || s > 100) return Double.NaN;
        double c = spanMah() * 100.0 / s;
        return plausible(c) ? c : Double.NaN;
    }

    /** Full capacity from CHARGE_COUNTER deltas, or NaN. */
    public double capacityCounter() {
        int s = counterSpanPct();
        if (s < MIN_SPAN_PCT || s > 100) return Double.NaN;
        double c = counterUah() / 1000.0 * 100.0 / s;
        return plausible(c) ? c : Double.NaN;
    }

    static boolean plausible(double c) { return c >= MIN_PLAUSIBLE_MAH && c <= MAX_PLAUSIBLE_MAH; }

    public long durationMs() { return startTs < 0 ? 0 : lastTs - startTs; }
    public double avgPowerMw() { return powerMs > 0 ? sumPowerMwMs / powerMs : Double.NaN; }
    public double avgTempC() { return tempMs > 0 ? sumTempMs / tempMs : peakTempC > -100 ? peakTempC : Double.NaN; }
    public double avgCurrentMa() { return coveredMs > 0 ? sumCurMs / coveredMs : Double.NaN; }
    /** Coefficient of variation of the current (0 = perfectly steady). */
    public double currentCv() {
        if (coveredMs <= 0) return 0;
        double m = sumCurMs / coveredMs, v = sumCur2Ms / coveredMs - m * m;
        return m == 0 ? 0 : Math.sqrt(Math.max(0, v)) / Math.abs(m);
    }
    public double coverage() { long d = durationMs(); return d <= 0 ? 0 : (double) coveredMs / d; }
}
