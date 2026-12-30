package np.com.santoshkumaradhikari.browser.gecko;

import java.io.IOException;
import java.io.InputStream;
import java.util.function.BooleanSupplier;

/**
 * A download body that can be held: paused by the person, waiting between two attempts, or stopped after the last one
 * with everything received so far kept. One thread reads; pause and resume may come from any thread.
 * No Android classes, so it is tested alone (SteadyBodyChecks).
 */
abstract class HeldBody extends InputStream {
    /** The site cannot continue this file: asking again would not help. */
    static final class Gone extends IOException { private static final long serialVersionUID = 1L; Gone(String m) { super(m); } }

    static final int GOING = 0, PAUSED = 1, RECONNECTING = 2, STALLED = 3;
    static final long[] WAITS = {1000, 2000, 4000, 8000, 15000, 30000, 30000, 30000};

    private final Object lock = new Object();
    private final boolean recover;
    private final long[] waits;
    private volatile BooleanSupplier cancelled = () -> false;
    private volatile Runnable changed;
    private int failures;
    private boolean paused, wake, closed;
    private volatile int state = GOING;

    HeldBody(boolean recover, long[] waits) { this.recover = recover; this.waits = waits; }

    /** Before the first read: who may cancel, and who shows the state. */
    final void attach(BooleanSupplier cancelled, Runnable changed) { this.cancelled = cancelled; this.changed = changed; }

    final int state() { return state; }
    final void pause() { synchronized (lock) { paused = true; lock.notifyAll(); } }
    /** Goes on after a pause or a stall, and ends a wait between two attempts. */
    final void resume() { synchronized (lock) { paused = false; wake = true; lock.notifyAll(); } }

    /** Lets go of the connection in use. */
    abstract void drop();

    final boolean held() { synchronized (lock) { return paused; } }
    final void waitWhileHeld() throws IOException { drop(); await(PAUSED, 0); }
    final void moved() { failures = 0; show(GOING); }

    final void check() throws IOException {
        if (cancelled.getAsBoolean()) throw new IOException("Cancelled");
        synchronized (lock) { if (closed) throw new IOException("Closed"); }
    }

    /** After a broken connection: waits before the next attempt, or holds when there have been too many. */
    final void failed(IOException e) throws IOException {
        drop();
        check();
        if (!recover || e instanceof Gone) throw e;
        if (failures < waits.length) { await(RECONNECTING, waits[failures++]); return; }
        // Out of attempts: keep what is already saved and let the person decide.
        synchronized (lock) { paused = true; }
        await(STALLED, 0);
        failures = 0;
    }

    /** Waits: for a time (ms), or with 0 until the pause ends. */
    private void await(int why, long ms) throws IOException {
        show(why);
        long end = System.nanoTime() + ms * 1000000L;
        synchronized (lock) {
            wake = false;
            while (ms == 0 ? paused : !wake && !paused) {
                long left = ms == 0 ? 250 : (end - System.nanoTime()) / 1000000L;
                if (left <= 0) break;
                try { lock.wait(Math.min(250, left)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Cancelled"); }
                if (closed || cancelled.getAsBoolean()) throw new IOException("Cancelled");
            }
        }
    }

    private void show(int s) {
        if (state == s) return;
        state = s;
        Runnable r = changed;
        if (r != null) r.run();
    }

    static void quiet(InputStream s) { try { if (s != null) s.close(); } catch (Exception ignored) { } }

    @Override public final int read() throws IOException {
        byte[] one = new byte[1];
        int n = read(one, 0, 1);
        return n < 0 ? -1 : one[0] & 255;
    }

    @Override public void close() {
        synchronized (lock) { closed = true; lock.notifyAll(); }
        drop();
    }
}
