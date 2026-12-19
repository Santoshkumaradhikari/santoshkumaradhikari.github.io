package np.com.santoshkumaradhikari.browser.gecko;

/** Engine-owned session adoption: never manually open a session awaiting Gecko's new-window result. */
final class WindowHandoff {
    static final long TIMEOUT_MS = 5000;
    enum Decision { WAIT, READY, DISCARD }
    private final long start;
    private boolean cancelled, finished;
    WindowHandoff(long start) { this.start = start; }
    void cancel() { cancelled = true; }
    Decision step(boolean openedByEngine, boolean openerValid, long now) {
        if (finished) return Decision.DISCARD;
        if (!openerValid) cancelled = true;
        // Even if cancelled, wait for adoption before releasing the opener/session.
        if (openedByEngine) {
            finished = true;
            return cancelled ? Decision.DISCARD : Decision.READY;
        }
        if (now - start >= TIMEOUT_MS) {
            finished = true;
            return Decision.DISCARD;
        }
        return Decision.WAIT;
    }
}
