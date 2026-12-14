// Copied from browser-app/src/.../PipPlayback.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

/** Keeps playback intent independent of the order of WebView and Android PiP callbacks. */
final class PipPlayback<T> {
    private T candidate;
    private long expires;
    private T owner;
    private boolean wanted;
    private boolean explicitlyPaused;
    private boolean unexpectedPause;
    private int slot;

    // Android may move the floating window without any app layout callback.
    // A player API may do nothing without rejecting. Keep a short fallback window
    // for the same pause, without resetting the session-wide rolling budget.
    private long retryAfter, retryUntil;
    void interrupted(T tab) { unexpectedPause = wants(tab); }

    boolean tryRecover(T tab, long now) {
        if (!wants(tab)) return false;
        if (!unexpectedPause && !recent(now) && (now < retryAfter || now >= retryUntil)) return false;
        if (unexpectedPause) retryUntil = now + 3200;
        retryAfter = now + 700;
        unexpectedPause = false;
        return tryResume(tab,now);
    }
    private final long[] next = new long[3];
    private long transitionUntil;

    void transition(long now) { transitionUntil = now + 3500; }
    boolean recent(long now) { return now < transitionUntil; }

    void prepare(T tab, long now) {
        if (owner != null || explicitlyPaused) return;
        candidate = tab;
        expires = now + 3000;
    }

    void cancelEntry() {
        candidate = null;
        expires = 0;
    }

    boolean entering(T tab, long now) {
        return tab != null && tab == candidate && now < expires;
    }

    boolean eligible(T tab, boolean playing, long now) {
        return !explicitlyPaused && (playing || entering(tab, now));
    }

    void enter(T tab, boolean playing, long now) {
        if (tab == owner) {
            if (playing && !explicitlyPaused) { wanted = true; retryUntil = 0; unexpectedPause = false; }
            return;
        }
        // A new PiP session gets its own budget. Resizes and repeated reports do not reset it.
        java.util.Arrays.fill(next, 0L);
        slot = 0;
        transition(now);
        wanted = eligible(tab, playing, now);
        owner = tab;
        candidate = null;
    }

    void command(boolean play) {
        unexpectedPause = false;
        retryUntil = 0;
        candidate = null;
        explicitlyPaused = !play;
        wanted = play && owner != null;
    }

    void clear() {
        unexpectedPause = false;
        candidate = null;
        retryUntil = 0;
        owner = null;
        explicitlyPaused = false;
        wanted = false;
    }

    boolean wants(T tab) {
        return tab != null && owner == tab && wanted;
    }

    /** Keep the active renderer important while PiP still owns playback, even during a transient pause. */
    boolean shouldKeepRendererImportant(T tab, boolean playing, boolean backgroundAllowed, boolean inPip) {
        if (inPip && owner == tab) return wants(tab);
        return playing && backgroundAllowed;
    }

    boolean tryResume(T tab, long now) {
        if (!wants(tab)) return false;
        if (now < next[slot]) return false;
        next[slot] = now + 60000;
        slot = (slot + 1) % next.length;
        return true;
    }
}
