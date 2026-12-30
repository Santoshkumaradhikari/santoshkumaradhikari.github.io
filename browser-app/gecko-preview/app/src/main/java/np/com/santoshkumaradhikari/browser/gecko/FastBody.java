package np.com.santoshkumaradhikari.browser.gecko;

import java.io.IOException;
import java.io.InputStream;

/**
 * Several connections for one large file (setting "Parallel downloads"). The connection that is already open delivers
 * the start of the file while up to three more fetch the pieces after it; they are handed over in order, so the file
 * is still written from beginning to end. If the site does not answer the extra requests properly in time, the first
 * connection simply goes on alone. A piece that fails later ends this body, and SteadyBody continues with one.
 */
final class FastBody extends InputStream {
    static final int PIECE = 2 * 1024 * 1024, LANES = 3, AHEAD = 4;
    static final long WORTH = 16L * 1024 * 1024;

    private final InputStream first;
    private final long total, from;
    private final String validator;
    private final SteadyBody.Source source;
    private final Object lock = new Object();
    private final byte[][] ready;
    private final int count;
    private int next, deliver, inPiece;
    private long at;
    private volatile boolean fast;
    private boolean started;
    private boolean closed, proven;
    private IOException broken;
    private final InputStream[] open = new InputStream[LANES];

    static InputStream around(InputStream first, long total, String validator, SteadyBody.Source source) {
        return total < WORTH ? first : new FastBody(first, total, validator, source, 2L * PIECE);
    }

    FastBody(InputStream first, long total, String validator, SteadyBody.Source source, long from) {
        this.first = first; this.total = total; this.validator = validator; this.source = source; this.from = from;
        count = (int) ((total - from + PIECE - 1) / PIECE);
        ready = new byte[count][];
    }

    /** The extra connections start with the first read: until then the person may still say no to the download. */
    private void start() {
        started = true;
        for (int i = 0; i < LANES; i++) {
            final int lane = i;
            Thread t = new Thread(() -> work(lane), "download-lane");
            t.setDaemon(true);
            t.start();
        }
    }

    private void work(int lane) {
        while (true) {
            int piece;
            synchronized (lock) {
                while (!closed && broken == null && next < count && next >= deliver + AHEAD) {
                    try { lock.wait(); } catch (InterruptedException e) { return; }
                }
                if (closed || broken != null || next >= count) return;
                piece = next++;
            }
            try {
                byte[] got = null;
                for (int attempt = 0; got == null; attempt++) {
                    try { got = fetch(piece, lane); }
                    catch (IOException e) {
                        // One broken connection is asked again twice; a refusal is not.
                        synchronized (lock) {
                            if (closed || broken != null || attempt == 2 || e instanceof HeldBody.Gone) throw e;
                            try { lock.wait(400L * (attempt + 1)); } catch (InterruptedException x) { throw e; }
                        }
                    }
                }
                synchronized (lock) { ready[piece] = got; lock.notifyAll(); }
            } catch (IOException | RuntimeException e) {
                synchronized (lock) { if (broken == null) broken = e instanceof IOException ? (IOException) e : new IOException("A piece could not be read"); lock.notifyAll(); }
                return;
            }
        }
    }

    private byte[] fetch(int piece, int lane) throws IOException {
        long a = from + (long) piece * PIECE, b = Math.min(total, a + PIECE) - 1;
        InputStream in = SteadyBody.take(source.open(a, b, validator), a, b, total);
        synchronized (lock) {
            if (closed) { HeldBody.quiet(in); throw new IOException("Closed"); }
            open[lane] = in;
            if (piece == 0) proven = true;
        }
        try {
            byte[] data = new byte[(int) (b - a + 1)];
            for (int n = 0; n < data.length; ) {
                int k = in.read(data, n, data.length - n);
                if (k < 0) throw new IOException("The connection closed before the file was complete");
                n += k;
                synchronized (lock) { if (closed) throw new IOException("Closed"); }
            }
            return data;
        } finally { synchronized (lock) { open[lane] = null; } HeldBody.quiet(in); }
    }

    boolean parallel() { return fast; }

    @Override public int read() throws IOException { byte[] one = new byte[1]; int n = read(one, 0, 1); return n < 0 ? -1 : one[0] & 255; }

    @Override public int read(byte[] b, int off, int len) throws IOException {
        if (!started) start();
        if (!fast) {
            if (at == from) {
                synchronized (lock) { fast = proven && broken == null && !closed; }
                if (fast) HeldBody.quiet(first); else stopLanes();
            }
            if (!fast) {
                int n = first.read(b, off, at < from ? (int) Math.min(len, from - at) : len);
                if (n > 0) at += n;
                return n;
            }
        }
        if (at >= total) return -1;
        byte[] piece;
        synchronized (lock) {
            while (ready[deliver] == null && broken == null && !closed) {
                try { lock.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Cancelled"); }
            }
            if (closed) throw new IOException("Closed");
            if (ready[deliver] == null) throw broken instanceof HeldBody.Gone ? new IOException(broken.getMessage()) : broken;
            piece = ready[deliver];
        }
        int n = Math.min(len, piece.length - inPiece);
        System.arraycopy(piece, inPiece, b, off, n);
        inPiece += n; at += n;
        if (inPiece == piece.length) synchronized (lock) { ready[deliver] = null; deliver++; inPiece = 0; lock.notifyAll(); }
        return n;
    }

    private void stopLanes() {
        InputStream[] old = new InputStream[LANES];
        synchronized (lock) {
            closed = true;
            for (int i = 0; i < LANES; i++) { old[i] = open[i]; open[i] = null; }
            java.util.Arrays.fill(ready, null);
            lock.notifyAll();
        }
        for (InputStream s : old) HeldBody.quiet(s);
    }

    @Override public void close() { stopLanes(); HeldBody.quiet(first); }
}
