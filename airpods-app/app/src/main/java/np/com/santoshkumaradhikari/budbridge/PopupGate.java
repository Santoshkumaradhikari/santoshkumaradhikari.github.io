package np.com.santoshkumaradhikari.budbridge;

import java.util.ArrayDeque;

/**
 * Decides when the case-opened pop-up should appear. Plain Java so it can be unit tested.
 *
 * Earbuds only broadcast while the case is open (or a bud is out), so a closed case usually
 * just goes quiet: we may never see a "lid closed" advert. The pop-up therefore re-arms when
 * the lid is seen closed / the buds leave the case, or when the open case has not been heard
 * for a while (it was closed and opened again).
 */
final class PopupGate {
    /** No open-case advert for this long means the case was closed in between. */
    static final long REARM_GAP_MS = 6_000;
    /** Never show two pop-ups closer than this (adverts can flicker). */
    static final long MIN_INTERVAL_MS = 4_000;
    /** Signal strength is judged by the best value in this window (single readings are noisy). */
    static final long RSSI_WINDOW_MS = 3_000;
    /** Your own earbuds (identified by their key) may be this much weaker than the threshold. */
    static final int OURS_BONUS_DB = 12;

    private boolean armed = true;
    private long lastOpen = -1, lastShown = -1_000_000;
    private final ArrayDeque<long[]> recent = new ArrayDeque<>();

    /** True when the pop-up should be shown now. */
    boolean feed(PodState.Lid lid, int rssi, boolean ours, boolean anyDistance, long now, int threshold) {
        if (lid == PodState.Lid.CLOSED || lid == PodState.Lid.NOT_IN_CASE) { armed = true; recent.clear(); lastOpen = -1; return false; }
        if (lid != PodState.Lid.OPEN) return false; // UNKNOWN: one bud is out; neither opens nor closes
        if (lastOpen >= 0 && now - lastOpen > REARM_GAP_MS) { armed = true; recent.clear(); }
        lastOpen = now;
        recent.addLast(new long[]{now, rssi});
        while (recent.size() > 64) recent.removeFirst();
        while (!recent.isEmpty() && now - recent.peekFirst()[0] > RSSI_WINDOW_MS) recent.removeFirst();
        int peak = Integer.MIN_VALUE;
        for (long[] r : recent) peak = Math.max(peak, (int) r[1]);
        if (!armed) return false;
        boolean close = anyDistance || peak >= (ours ? threshold - OURS_BONUS_DB : threshold);
        if (!close) return false; // stay armed: bringing the case closer shows it
        if (now - lastShown < MIN_INTERVAL_MS) return false;
        armed = false;
        lastShown = now;
        return true;
    }

    /** The pop-up for this opening was dismissed; don't show it again until the case closes. */
    void consumed() { armed = false; }
}
