package np.com.santoshkumaradhikari.browser;

/** Keeps playback intent independent of the order of WebView and Android PiP callbacks. */
final class PipPlayback<T> {
    private T candidate;
    private long expires;
    private T owner;
    private boolean wanted;
    private boolean explicitlyPaused;
    private int attempts;
    private long windowStart;

    void prepare(T tab, long now) {
        if (owner != null || explicitlyPaused) return;
        candidate = tab;
        expires = now + 3000;
    }

    boolean entering(T tab, long now) {
        return tab != null && tab == candidate && now < expires;
    }

    void enter(T tab, boolean playing, long now) {
        if (tab == owner) return;
        wanted = !explicitlyPaused && (playing || entering(tab, now));
        owner = tab;
        candidate = null;
        attempts = 0;
        windowStart = now;
    }

    void command(boolean play) {
        candidate = null;
        explicitlyPaused = !play;
        wanted = play && owner != null;
        attempts = 0;
    }

    void clear() {
        candidate = null;
        owner = null;
        explicitlyPaused = false;
        wanted = false;
    }

    boolean wants(T tab) {
        return tab != null && owner == tab && wanted;
    }

    boolean tryResume(T tab, long now) {
        if (!wants(tab)) return false;
        if (now - windowStart >= 60000) {
            windowStart = now;
            attempts = 0;
        }
        if (attempts >= 3) return false;
        attempts++;
        return true;
    }
}
