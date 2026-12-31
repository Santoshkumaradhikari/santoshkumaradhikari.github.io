package np.com.santoshkumaradhikari.budbridge;

/** Selects one fresh case and keeps its state separate from battery/AAP updates. */
final class CasePopupPolicy {
    static final int IGNORE = 0, SHOW = 1, UPDATE = 2, DISMISS = 3;
    private PopupGate gate = new PopupGate();
    private String source;
    private long lastOpen = -1;
    private boolean active;

    int feed(PodState reading, boolean ownOnly, boolean demo, long time, int cutoff) {
        if (!demo && ownOnly && !reading.ours) return IGNORE;
        String id = demo ? "demo" : reading.ours ? "verified" : reading.advertAddress;
        if (id == null || reading.lid == PodState.Lid.UNKNOWN) return IGNORE;
        if (!id.equals(source)) {
            if (reading.lid != PodState.Lid.OPEN) return IGNORE;
            if (!demo && !reading.ours && !("demo".equals(source)) && source != null &&
                    lastOpen >= 0 && time - lastOpen <= PopupGate.REARM_GAP_MS) return IGNORE;
            source = id;
            gate = new PopupGate();
            active = false;
        }
        boolean show = gate.feed(reading.lid, reading.rssi, reading.ours, demo, time, cutoff);
        if (reading.lid == PodState.Lid.OPEN) {
            lastOpen = time;
            if (show) { active = true; return SHOW; }
            return active ? UPDATE : IGNORE;
        }
        lastOpen = -1;
        boolean had = active;
        active = false;
        return had ? DISMISS : IGNORE;
    }

    void reset() { source = null; lastOpen = -1; active = false; gate = new PopupGate(); }
}
