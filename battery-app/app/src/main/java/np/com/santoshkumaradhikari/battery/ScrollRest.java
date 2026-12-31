package np.com.santoshkumaradhikari.battery;

/** Tells whether a page is being moved, by a finger or by its own momentum. Times are in milliseconds. */
final class ScrollRest {
    /** A moving page reports a new position every frame. No news for this long means it has stopped. */
    static final long QUIET_MS = 250;

    private boolean finger;
    private long lastMove = Long.MIN_VALUE / 2;

    void finger(boolean down, long now) { finger = down; if (!down) lastMove = Math.max(lastMove, now - QUIET_MS / 2); }
    void moved(long now) { lastMove = now; }
    void reset() { finger = false; lastMove = Long.MIN_VALUE / 2; }
    boolean busy(long now) { return finger || now - lastMove < QUIET_MS; }
}
