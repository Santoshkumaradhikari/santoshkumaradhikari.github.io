package np.com.santoshkumaradhikari.browser.gecko;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Runs SteadyBody against a real local HTTP server that cuts connections, changes files and misbehaves. */
public final class SteadyBodyChecks {
    static int n;
    static void ok(boolean c, String what) { if (!c) throw new AssertionError(what); n++; }

    /** One plan per connection: how many body bytes to send, and how to answer a range. */
    static final class Server implements Closeable {
        final ServerSocket s = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        final byte[] file; final List<String> asked = Collections.synchronizedList(new ArrayList<>());
        final Deque<Integer> cuts = new ArrayDeque<>(); volatile String mode = "", etag = "\"v1\""; volatile int slow;
        Server(byte[] f, Integer... c) throws IOException {
            file = f; cuts.addAll(Arrays.asList(c));
            Thread t = new Thread(() -> { while (true) try { Socket k = s.accept(); new Thread(() -> serve(k)).start(); } catch (IOException e) { return; } });
            t.setDaemon(true); t.start();
        }
        URL url() throws Exception { return new URL("http://127.0.0.1:" + s.getLocalPort() + "/f"); }
        void serve(Socket k) {
            try (Socket c = k) {
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.ISO_8859_1));
                String range = null, cond = null;
                for (String l; (l = r.readLine()) != null && !l.isEmpty(); ) {
                    if (l.toLowerCase().startsWith("range:")) range = l.substring(6).trim();
                    if (l.toLowerCase().startsWith("if-range:")) cond = l.substring(9).trim();
                }
                asked.add(String.valueOf(range));
                OutputStream o = c.getOutputStream();
                if (range != null && mode.startsWith("status")) { int code = Integer.parseInt(mode.substring(6)); if (code >= 500) mode = ""; o.write(("HTTP/1.1 " + code + " X\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes()); return; }
                int from = 0, last = file.length - 1;
                if (range != null) { String[] q = range.replace("bytes=", "").split("-"); from = Integer.parseInt(q[0]); if (q.length > 1) last = Integer.parseInt(q[1]); }
                boolean part = range != null && etag.equals(cond) && !mode.equals("ignore");
                if (!part) { from = 0; last = file.length - 1; }
                int said = mode.equals("shift") && part ? from - 1 : from, size = mode.equals("size") && part ? file.length + 5 : file.length;
                o.write(("HTTP/1.1 " + (part ? "206 P" : "200 OK") + "\r\nETag: " + etag + "\r\nContent-Length: " + (last + 1 - from)
                        + (part ? "\r\nContent-Range: bytes " + said + "-" + (mode.equals("size") ? size - 1 : last) + "/" + size : "") + "\r\nConnection: close\r\n\r\n").getBytes());
                Integer cut; synchronized (cuts) { cut = cuts.poll(); }
                int end = cut == null ? last + 1 : Math.min(last + 1, from + cut);
                for (int i = from; i < end; i += 4096) { o.write(file, i, Math.min(4096, end - i)); o.flush(); if (slow > 0) Thread.sleep(slow); }
            } catch (Exception ignored) { }
        }
        public void close() throws IOException { s.close(); }
    }

    static SteadyBody.Part ask(URL u, long from, long to, String v) throws IOException {
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setConnectTimeout(3000); c.setReadTimeout(5000);
        if (from >= 0) { c.setRequestProperty("Range", SteadyBody.range(from, to)); c.setRequestProperty("If-Range", v); }
        int code = c.getResponseCode();
        return new SteadyBody.Part(code, c.getHeaderField("Content-Range"), code < 400 ? c.getInputStream() : null);
    }
    static SteadyBody open(Server s, boolean recover, long[] waits, AtomicBoolean stop, List<Integer> seen) throws Exception {
        URL u = s.url(); SteadyBody[] me = new SteadyBody[1];
        me[0] = new SteadyBody(ask(u, -1, -1, null).body, 0, s.file.length, "\"v1\"", (f, l, v) -> ask(u, f, l, v), recover, waits);
        me[0].attach(stop::get, () -> seen.add(me[0].state()));
        return me[0];
    }
    static InputStream one(byte[] b) { return new ByteArrayInputStream(b); }
    static byte[] all(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536]; for (int k; (k = in.read(b)) != -1; ) o.write(b, 0, k); return o.toByteArray(); }
    static String sha(byte[] b) throws Exception { return new java.math.BigInteger(1, MessageDigest.getInstance("SHA-256").digest(b)).toString(16); }
    static String fails(SteadyBody b) { try { all(b); return null; } catch (IOException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); } }

    public static void main(String[] x) throws Exception {
        byte[] file = new byte[3000017]; new Random(5).nextBytes(file);
        long[] quick = {20, 20, 20};
        AtomicBoolean no = new AtomicBoolean();

        try (Server s = new Server(file)) { ok(sha(all(open(s, true, quick, no, new ArrayList<>()))).equals(sha(file)), "whole file"); ok(s.asked.size() == 1, "no extra request for a good connection"); }
        try (Server s = new Server(file, 100000, 1, 0, 777777, 4096)) {
            List<Integer> seen = new ArrayList<>();
            ok(sha(all(open(s, true, quick, no, seen))).equals(sha(file)), "five cuts, same bytes");
            ok(s.asked.size() == 6 && s.asked.get(1).startsWith("bytes="), "one range request per cut: " + s.asked);
            ok(seen.contains(SteadyBody.RECONNECTING) && seen.get(seen.size() - 1) == SteadyBody.GOING, "shows reconnecting, then going");
        }
        Random r = new Random(9);
        for (int i = 0; i < 40; i++) {
            Integer[] cuts = new Integer[r.nextInt(12)]; for (int k = 0; k < cuts.length; k++) cuts[k] = 1 + r.nextInt(600000);
            try (Server s = new Server(file, cuts)) { ok(sha(all(open(s, true, quick, no, new ArrayList<>()))).equals(sha(file)), "random cuts " + Arrays.toString(cuts)); }
        }
        try (Server s = new Server(file, 50000)) { s.mode = "status503"; ok(sha(all(open(s, true, quick, no, new ArrayList<>()))).equals(sha(file)), "a busy server is asked again"); }
        for (String m : new String[]{"ignore", "shift", "size", "status403", "status404", "status416"})
            try (Server s = new Server(file, 50000)) { s.mode = m; String e = fails(open(s, true, quick, no, new ArrayList<>())); ok(e != null && e.startsWith("Gone") && s.asked.size() == 2, m + " stops at once: " + e); }
        try (Server s = new Server(file, 50000)) { SteadyBody b = open(s, true, quick, no, new ArrayList<>()); s.etag = "\"v2\""; ok(fails(b).startsWith("Gone"), "a changed file is never joined"); }
        try (Server s = new Server(file, 50000)) { String e = fails(open(s, false, quick, no, new ArrayList<>())); ok(e != null && s.asked.size() == 1, "switch off: a cut file fails, it is not saved as complete: " + e); }

        // Pause: nothing more is fetched, then the rest arrives.
        try (Server s = new Server(file)) {
            s.slow = 2; List<Integer> seen = Collections.synchronizedList(new ArrayList<>()); SteadyBody b = open(s, true, quick, no, seen);
            byte[][] got = new byte[1][]; Thread t = new Thread(() -> { try { got[0] = all(b); } catch (IOException e) { } }); t.start();
            Thread.sleep(150); b.pause(); Thread.sleep(500);
            ok(b.state() == SteadyBody.PAUSED && t.isAlive() && s.asked.size() == 1, "paused, no traffic");
            Thread.sleep(300); ok(s.asked.size() == 1, "still paused"); b.resume(); t.join(20000);
            ok(got[0] != null && sha(got[0]).equals(sha(file)) && s.asked.size() == 2, "resumed to the same bytes");
        }
        // No network for longer than all attempts: stalls and keeps the data, then continues on resume.
        try (Server s = new Server(file, 60000, 0, 0, 0)) {
            SteadyBody b = open(s, true, quick, no, new ArrayList<>());
            byte[][] got = new byte[1][]; Thread t = new Thread(() -> { try { got[0] = all(b); } catch (IOException e) { } }); t.start();
            for (int i = 0; i < 100 && b.state() != SteadyBody.STALLED; i++) Thread.sleep(50);
            ok(b.state() == SteadyBody.STALLED && t.isAlive(), "stalls instead of deleting"); b.resume(); t.join(20000);
            ok(got[0] != null && sha(got[0]).equals(sha(file)), "continues after a stall");
        }
        // A site that announces too small a length: the whole answer is kept, as before.
        ok(all(new SteadyBody(new ByteArrayInputStream(file), 0, 1000, "\"v1\"", (f, l, v) -> { throw new IOException(); }, true, quick)).length == file.length, "a wrong length does not cut the file");
        // The app was closed: a new body continues at the size of the kept file.
        for (int have : new int[]{0, 1, 777777, file.length - 1}) try (Server s = new Server(file, 50000, 90000)) {
            URL u = s.url(); byte[] rest = all(new SteadyBody(null, have, file.length, "\"v1\"", (f, l, v) -> ask(u, f, l, v), true, quick));
            ok(Arrays.equals(rest, Arrays.copyOfRange(file, have, file.length)), "continues a kept file at " + have);
        }
        // Several connections: same bytes, really several, and every kind of trouble still ends in the same bytes.
        byte[] big = new byte[23 * 1024 * 1024 + 321]; new Random(8).nextBytes(big);
        for (String how : new String[]{"good", "cuts", "ignore", "late", "pause"}) try (Server s = new Server(big)) {
            if (how.equals("cuts")) synchronized (s.cuts) { for (int i = 0; i < 9; i++) s.cuts.add(i == 0 ? big.length : i % 3 == 0 ? 500000 : 9000000); }
            if (how.equals("ignore")) s.mode = "ignore";
            if (!how.equals("cuts")) s.slow = 1;     // a local server is otherwise done before the others have answered
            URL u = s.url(); InputStream one = ask(u, -1, -1, null).body;
            SteadyBody.Source src = (f, l, v) -> { if (how.equals("late") && l > 0) try { Thread.sleep(6000); } catch (InterruptedException e) { } return ask(u, f, l, v); };
            InputStream lanes = FastBody.around(one, big.length, "\"v1\"", src);
            ok(lanes instanceof FastBody, "large enough");
            SteadyBody b = new SteadyBody(lanes, 0, big.length, "\"v1\"", src, true, quick);
            if (how.equals("pause")) new Thread(() -> { try { while (!((FastBody) lanes).parallel()) Thread.sleep(20); b.pause(); Thread.sleep(700); b.resume(); } catch (InterruptedException e) { } }).start();
            ok(Arrays.equals(all(b), big), "parallel, " + how);
            boolean used = ((FastBody) lanes).parallel();
            ok(how.equals("cuts") || used == (how.equals("good") || how.equals("pause")), "parallel used: " + how + " " + used + " " + s.asked.size());
            if (how.equals("good")) ok(s.asked.size() == 1 + 10, "one request per piece: " + s.asked.size());
            b.close();
        }
        ok(FastBody.around(one(file), file.length, "\"v1\"", null) instanceof ByteArrayInputStream, "a small file uses one connection");
        // Streams: a piece that breaks is fetched again; pause waits; nothing is lost or doubled.
        List<String> names = new ArrayList<>(); for (int i = 0; i < 30; i++) names.add("p" + i);
        int[] tries = new int[30]; ByteArrayOutputStream want = new ByteArrayOutputStream();
        for (int i = 0; i < 30; i++) want.write(file, i * 90000, 90000);
        HlsStream.Pieces p = a -> { int i = Integer.parseInt(a.substring(1)); byte[] q = Arrays.copyOfRange(file, i * 90000, (i + 1) * 90000);
            if (tries[i]++ == 0 && i % 4 == 1) return new SequenceInputStream(new ByteArrayInputStream(q, 0, 40000), new InputStream() { public int read() throws IOException { throw new IOException("cut"); } });
            if (tries[i] <= 2 && i % 7 == 3) throw new IOException("no answer");
            try { Thread.sleep(10); } catch (InterruptedException e) { } return new ByteArrayInputStream(q); };
        HlsStream.Body hls = new HlsStream.Body(names, p, true, quick);
        new Thread(() -> { try { Thread.sleep(120); hls.pause(); Thread.sleep(500); ok(hls.state() == HeldBody.PAUSED, "stream paused"); hls.resume(); } catch (InterruptedException e) { } }).start();
        ok(Arrays.equals(all(hls), want.toByteArray()), "stream pieces, broken and paused, same bytes");
        String refused = null; try { all(new HlsStream.Body(names, a -> { throw new HlsStream.Refused("no"); }, true, quick)); } catch (IOException e) { refused = e.getMessage(); }
        ok("no".equals(refused), "a refusal is not repeated");
        String off = null; try { all(new HlsStream.Body(names, a -> { throw new IOException("x"); }, false, quick)); } catch (IOException e) { off = e.getMessage(); }
        ok(off != null && off.startsWith("Piece 1 of 30"), "switch off: a broken stream fails");
        // Cancel while paused ends the wait.
        try (Server s = new Server(file)) {
            s.slow = 2; AtomicBoolean stop = new AtomicBoolean(); SteadyBody b = open(s, true, quick, stop, new ArrayList<>());
            String[] e = new String[1]; Thread t = new Thread(() -> e[0] = fails(b)); t.start();
            Thread.sleep(100); b.pause(); Thread.sleep(300); stop.set(true); t.join(3000);
            ok(!t.isAlive() && e[0].contains("Cancelled"), "cancel works while paused");
        }
        ok("\"a\"".equals(SteadyBody.validator(200, 9, null, "bytes", "\"a\"", null)), "strong ETag");
        ok("Tue, 29 Dec 2026 22:00:00 GMT".equals(SteadyBody.validator(200, 9, "identity", null, "W/\"a\"", "Tue, 29 Dec 2026 22:00:00 GMT")), "weak ETag: the date");
        ok(SteadyBody.validator(200, 9, null, null, "W/\"a\"", null) == null, "weak ETag alone");
        ok(SteadyBody.validator(200, 9, "gzip", null, "\"a\"", null) == null, "compressed");
        ok(SteadyBody.validator(200, -1, null, null, "\"a\"", null) == null, "unknown length");
        ok(SteadyBody.validator(200, 9, null, "none", "\"a\"", null) == null, "ranges refused");
        ok(SteadyBody.validator(200, 9, null, null, "\"a\r\nX: y\"", null) == null, "no header injection");
        // Android 8 and 9: parts and finished names.
        java.io.File dir = new java.io.File(java.nio.file.Files.createTempDirectory("part").toFile(), "Nepal Browser");
        java.io.File one = PartFile.begin(dir, "film.mp4"), two = PartFile.begin(dir, "film.mp4");
        ok(one.getName().equals("film.mp4.part") && two.getName().equals("film (1).mp4.part"), "two parts of the same name: " + one + two);
        java.nio.file.Files.write(one.toPath(), new byte[]{1}); java.nio.file.Files.write(two.toPath(), new byte[]{2, 2});
        java.io.File other = new java.io.File(dir, "film.mp4"); java.nio.file.Files.write(other.toPath(), new byte[]{9, 9, 9});
        java.io.File whole = PartFile.finish(one);
        ok(whole.getName().equals("film (1).mp4") && whole.length() == 1 && other.length() == 3 && !one.exists(), "a finished file never replaces another: " + whole);
        ok(PartFile.finish(two).getName().equals("film (1) (1).mp4"), "a taken name gets a number");
        ok(PartFile.begin(dir, "film.mp4").getName().equals("film (2).mp4.part"), "a new part avoids finished names");
        ok(PartFile.begin(dir, "README").getName().equals("README.part"), "no ending");
        PartFile.drop(other.getPath()); ok(other.exists(), "only parts are deleted");
        PartFile.drop(new java.io.File(dir, "README.part").getPath()); ok(!new java.io.File(dir, "README.part").exists(), "a dropped part is gone");
        String wrong = null; try { PartFile.finish(other); } catch (IOException e) { wrong = e.getMessage(); } ok(wrong != null && other.exists(), "not a part");
        System.out.println("SteadyBody: " + n + " checks passed");
        System.exit(0);
    }
}
