package np.com.santoshkumaradhikari.battery;

/** Pure chart math. Unknown readings are gaps, not zero. */
final class ChartScale {
    final double min, max;
    private ChartScale(double min, double max) { this.min = min; this.max = max; }

    static ChartScale of(double[] values, boolean zeroBaseline) {
        double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
        for (double x : values) if (Double.isFinite(x)) { lo = Math.min(lo, x); hi = Math.max(hi, x); }
        if (!Double.isFinite(lo)) return null;
        if (zeroBaseline) { lo = Math.min(lo, 0); hi = Math.max(hi, 0); }
        if (hi - lo < 1e-9) {
            if (zeroBaseline) hi = lo + 1;
            else { double pad = Math.max(.5, Math.abs(lo) * .02); lo -= pad; hi += pad; }
        }
        return new ChartScale(lo, hi);
    }

    double fraction(double value) { return (value - min) / (max - min); }

    static double timeFraction(long when, long start, long end) {
        if (end <= start) return Double.NaN;
        return ((double) when - start) / ((double) end - start);
    }

    static boolean canConnect(long a, long b) { return b > a && b - a <= 150_000; }
}
