package np.com.santoshkumaradhikari.browser.gecko;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One file that carries on after a dropped connection, a pause or a restart of the app. It asks the server for the
 * rest of the same file ("Range" with "If-Range") and accepts only an answer that starts at the exact missing byte of
 * a file of the same length, so two versions of a file are never joined.
 */
final class SteadyBody extends HeldBody {
    /** Asks for the bytes from an offset to an end (-1: the end of the file), if the file still has this validator. */
    interface Source { Part open(long from, long to, String validator) throws IOException; }

    static final class Part {
        final int status; final String range; final InputStream body;
        Part(int status, String range, InputStream body) { this.status = status; this.range = range; this.body = body; }
    }

    private static final Pattern RANGE = Pattern.compile("(?i)\\s*bytes\\s+(\\d{1,18})-(\\d{1,18})/(\\d{1,18})\\s*");

    final Source source;
    final String validator;
    final long total;
    private InputStream in;
    private long at;

    /** What a later start of the app needs to continue this file; null when it cannot. */
    String address, referer;
    boolean byEngine;

    SteadyBody(InputStream first, long at, long total, String validator, Source source, boolean recover, long[] waits) {
        super(recover, waits);
        this.in = first; this.at = at; this.total = total; this.validator = validator; this.source = source;
    }

    /**
     * What proves that a later answer is the same file: a strong ETag, else the date. Null when the file cannot be
     * continued: unknown length, a compressed answer (offsets would not match) or a server that refuses ranges.
     */
    static String validator(int status, long total, String encoding, String ranges, String etag, String modified) {
        if (status != 200 || total <= 0 || !plain(encoding)) return null;
        if (ranges != null && ranges.trim().equalsIgnoreCase("none")) return null;
        if (etag != null && etag.trim().matches("\"[^\"\\p{Cntrl}]+\"")) return etag.trim();
        return modified != null && modified.trim().matches("[A-Za-z]{3}, [0-9A-Za-z: -]{10,40}") ? modified.trim() : null;
    }

    static boolean plain(String encoding) {
        return encoding == null || encoding.trim().isEmpty() || encoding.trim().toLowerCase(Locale.ROOT).equals("identity");
    }

    /** The "Range" value for a request. */
    static String range(long from, long to) { return "bytes=" + from + "-" + (to < 0 ? "" : String.valueOf(to)); }

    @Override public int read(byte[] b, int off, int len) throws IOException {
        if (len == 0) return 0;
        while (true) {
            check();
            if (held() && at < total) waitWhileHeld();
            if (in == null) {
                if (at >= total) return -1;
                try { in = take(source.open(at, -1, validator), at, total - 1, total); }
                catch (IOException e) { failed(e); continue; }
            }
            int n;
            try { n = in.read(b, off, len); }
            catch (IOException e) {
                check();
                if (at > total) throw e;                      // the announced length was wrong: nothing to compare with
                if (at == total) { drop(); return -1; }       // every byte is here: a rude goodbye does not matter
                failed(e);
                continue;
            }
            if (n > 0) { at += n; moved(); return n; }
            if (n < 0) {
                if (at >= total) return -1;
                failed(new IOException("The connection closed before the file was complete"));
            }
        }
    }

    /** The body of an answer that is exactly the wanted part; anything else is closed and refused. */
    static InputStream take(Part p, long from, long to, long total) throws IOException {
        boolean kept = false;
        try {
            if (p.status == 408 || p.status == 425 || p.status == 429 || p.status >= 500) throw new IOException("The server answered " + p.status);
            if (p.status == 200 || p.status == 412 || p.status == 416) throw new Gone("The file changed on the site or cannot be continued. Download it again");
            if (p.status != 206) throw new Gone("The site no longer offers this file (" + p.status + ")");
            Matcher m = RANGE.matcher(p.range == null ? "" : p.range);
            if (p.body == null || !m.matches() || Long.parseLong(m.group(1)) != from || Long.parseLong(m.group(2)) != to
                    || Long.parseLong(m.group(3)) != total) throw new Gone("The site sent the wrong part of the file. Download it again");
            kept = true;
            return p.body;
        } finally { if (!kept) quiet(p.body); }
    }

    @Override void drop() { InputStream old = in; in = null; quiet(old); }
}
