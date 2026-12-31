package np.com.santoshkumaradhikari.budbridge;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Build;
import android.os.ParcelUuid;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * The AAP control channel: a classic Bluetooth L2CAP socket to PSM 0x1001.
 *
 * Android has no general public API for classic (BR/EDR) L2CAP client sockets, and on most phones
 * the stock Bluetooth stack also fails to talk to the earbuds on this channel (Google issue
 * 371713238, fixed for Android 17; LibrePods reports Pixel on Android 16 QPR3 and ColorOS /
 * OxygenOS 16 / realme UI 7 already work). So we try, in order:
 *   1. BluetoothSocket's own constructors through reflection, after exempting the Bluetooth
 *      classes from Android's hidden-API rules (the shapes differ per Android version);
 *   2. the public BluetoothSocketSettings API (Android 16+), which so far rejects classic L2CAP;
 * and if both fail we stay in BLE-only mode. Nothing here needs root.
 */
public final class AapLink {
    private static final String TAG = "BudBridge.AAP";

    public interface Listener {
        void onPacket(byte[] packet);
        void onClosed(String reason);
    }

    public static final class Result {
        public final boolean ok; public final String route, detail;
        Result(boolean ok, String route, String detail) { this.ok = ok; this.route = route; this.detail = detail; }
    }

    private volatile BluetoothSocket socket;
    private volatile OutputStream out;
    private Thread reader;
    private InputStream pendingReader;
    private volatile BluetoothSocket connecting;
    private volatile boolean cancelled;
    private static final java.util.concurrent.ScheduledExecutorService DEADLINES =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "bud-socket-timeout"); t.setDaemon(true); return t;
            });

    /** Android documents that closing a BluetoothSocket aborts a blocked connect. */
    private void connectWithDeadline(BluetoothSocket attempt) throws IOException {
        connecting = attempt;
        if (cancelled) { closeQuietly(attempt); throw new IOException("Attempt cancelled"); }
        java.util.concurrent.atomic.AtomicBoolean expired = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.ScheduledFuture<?> timer = DEADLINES.schedule(() -> {
            expired.set(true);
            closeQuietly(attempt);
        }, 4, java.util.concurrent.TimeUnit.SECONDS);
        try {
            attempt.connect();
            if (expired.get() || cancelled) throw new IOException("Socket timed out or was cancelled");
        } catch (IOException e) {
            if (expired.get()) throw new IOException("Socket connect timed out");
            throw e;
        } finally {
            timer.cancel(false);
        }
    }

    /** Cancels pending I/O without waiting for the writer monitor. One link per attempt. */
    void cancelTransport() {
        cancelled = true;
        closeQuietly(connecting);
        closeQuietly(socket);
    }

    synchronized void startReading(Listener listener) {
        if (cancelled || reader != null || pendingReader == null) return;
        InputStream in = pendingReader;
        pendingReader = null;
        final int gen = generation;
        reader = new Thread(() -> readLoop(in, listener, gen), "aap-reader");
        reader.start();
    }
    private volatile int generation; // bumps on every open/close, so an old reader never reports on a new socket

    public boolean isOpen() { return socket != null && out != null; }

    /** Blocking; call from a worker thread. */
    @SuppressLint("MissingPermission")
    public Result open(BluetoothAdapter adapter, BluetoothDevice device) {
        StringBuilder why = new StringBuilder();
        BluetoothSocket s = null;
        String route = null;
        String exempt = exemptBluetoothClasses();

        // 1. BluetoothSocket's own L2CAP constructor (the route LibrePods uses on Android 17).
        //    The earbuds sometimes refuse the first try right after they connect, so try 3 times.
        for (int attempt = 1; attempt <= 3 && s == null && !cancelled; attempt++) {
            try {
                s = viaReflection(adapter, device);
                route = "Bluetooth L2CAP socket";
                connectWithDeadline(s);
            } catch (Throwable t) {
                closeQuietly(s); s = null;
                if (attempt == 3 || t instanceof NoSuchMethodException) {
                    why.append("L2CAP socket: ").append(shortErr(t)).append(". ");
                    if (t instanceof NoSuchMethodException) { why.append(exempt).append(' ').append(constructorList()).append(". "); break; }
                } else sleep(350);
            }
        }

        // 2. The public BluetoothSocketSettings API (Android 16+). Today it only accepts RFCOMM and
        //    LE sockets, but a future Android may add classic L2CAP, so it costs nothing to try.
        if (s == null && !cancelled && Build.VERSION.SDK_INT >= 36) {
            try {
                s = viaSocketSettings(device);
                route = "Android public socket API";
                connectWithDeadline(s);
            } catch (IllegalArgumentException e) {
                why.append("Public API: no classic L2CAP on this Android yet.");
                closeQuietly(s); s = null;
            } catch (Throwable t) {
                why.append("Public API: ").append(shortErr(t)).append('.');
                closeQuietly(s); s = null;
            }
        }

        if (s == null) return new Result(false, null, why.toString().trim());

        final BluetoothSocket connected = s;
        java.util.concurrent.ScheduledFuture<?> hello = DEADLINES.schedule(
                () -> closeQuietly(connected), 3, java.util.concurrent.TimeUnit.SECONDS);
        try {
            synchronized (this) {
                if (cancelled) throw new IOException("Attempt cancelled");
                socket = s;
                out = s.getOutputStream();
                pendingReader = s.getInputStream();
                ++generation;
            }
            if (!send(Aap.handshake())) throw new IOException("Handshake write failed");
            sleep(150);
            if (!send(Aap.featureFlags())) throw new IOException("Feature request failed");
            sleep(80);
            if (!send(Aap.requestNotifications())) throw new IOException("Report request failed");
            return new Result(!cancelled, route, cancelled ? "Attempt cancelled" : "Socket open; waiting for reports");
        } catch (IOException e) {
            close();
            return new Result(false, route, "Opened, then failed: " + shortErr(e));
        } finally {
            hello.cancel(false);
            connecting = null;
        }
    }

    private void readLoop(InputStream in, Listener l, int gen) {
        byte[] buf = new byte[4096];
        String reason = "closed";
        try {
            while (true) {
                int n = in.read(buf); // L2CAP keeps packet boundaries: one read = one packet
                if (n < 0) break;
                if (n == 0) continue;
                byte[] p = new byte[n];
                System.arraycopy(buf, 0, p, 0, n);
                if (gen != generation) return; // replaced by a newer connection
                try { l.onPacket(p); } catch (RuntimeException ex) { Log.w(TAG, "Ignored an invalid control packet"); }
            }
        } catch (IOException e) {
            reason = shortErr(e);
        }
        synchronized (this) {
            if (gen != generation) return; // closed on purpose, a newer connection owns the link now
            close();
        }
        l.onClosed(reason);
    }

    public synchronized boolean send(byte[] p) {
        OutputStream o = out;
        if (o == null) return false;
        BluetoothSocket current=socket;
        if(current==null||cancelled)return false;
        java.util.concurrent.atomic.AtomicBoolean expired=new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.ScheduledFuture<?> deadline=DEADLINES.schedule(() -> {expired.set(true);closeQuietly(current);},3,java.util.concurrent.TimeUnit.SECONDS);
        try { o.write(p); o.flush(); return !expired.get()&&!cancelled; }
        catch (IOException e) { Log.w(TAG, "write failed", e); return false; }
        finally {deadline.cancel(false);}
    }

    public synchronized void close() {
        if (socket != null) generation++;
        closeQuietly(socket);
        socket = null; out = null;
    }


    private static volatile boolean exempted;

    /**
     * Android hides BluetoothSocket's constructors from apps ("hidden API" rules), which is why a
     * plain reflection call finds nothing. Like LibrePods does on Android 17, we ask the runtime to
     * exempt just these two classes; LSPosed's HiddenApiBypass (Apache-2.0) does that from Java,
     * without root.
     */
    static synchronized String exemptBluetoothClasses() {
        if (exempted || Build.VERSION.SDK_INT < 28) return "";
        try {
            exempted = org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions(
                    "Landroid/bluetooth/BluetoothSocket;", "Landroid/bluetooth/BluetoothDevice;");
            return exempted ? "" : "(Exemption refused.)";
        } catch (Throwable t) {
            Log.w(TAG, "exemption failed", t);
            return "(Exemption failed: " + t.getClass().getSimpleName() + ".)";
        }
    }

    /** For the "What works" screen: can the app see BluetoothSocket's constructors now? */
    @SuppressLint("MissingPermission")
    static String[] socketAccess(BluetoothAdapter adapter) {
        String ex = exemptBluetoothClasses();
        if (adapter != null) {
            BluetoothSocket s = null;
            try {
                // Only builds the socket object for a made-up address; nothing is sent.
                s = viaReflection(adapter, adapter.getRemoteDevice("00:11:22:33:44:55"));
                return new String[]{"Allowed", "The app can create the Bluetooth L2CAP socket the earbuds use."};
            } catch (Throwable t) {
                return new String[]{"Blocked", shortErr(t) + ". " + (ex.isEmpty() ? "" : ex + " ") + constructorList()};
            } finally { closeQuietly(s); }
        }
        try {
            for (Constructor<?> c : BluetoothSocket.class.getDeclaredConstructors())
                for (Class<?> t : c.getParameterTypes())
                    if (t == ParcelUuid.class) return new String[]{"Allowed", "The L2CAP socket is visible to the app (no Bluetooth adapter to fully check)."};
            return new String[]{"Blocked", (ex.isEmpty() ? "" : ex + " ") + constructorList()};
        } catch (Throwable t) {
            return new String[]{"Blocked", shortErr(t)};
        }
    }

    /** The constructors Android really has, so a screenshot tells us what to try next. */
    private static String constructorList() {
        StringBuilder b = new StringBuilder("Constructors seen: ");
        try {
            java.util.List<?> all = Build.VERSION.SDK_INT >= 28
                    ? org.lsposed.hiddenapibypass.HiddenApiBypass.getDeclaredMethods(BluetoothSocket.class)
                    : java.util.Arrays.asList(BluetoothSocket.class.getDeclaredConstructors());
            int n = 0;
            for (Object o : all) {
                if (!(o instanceof Constructor)) continue;
                if (n++ > 0) b.append("; ");
                b.append('(');
                Class<?>[] ps = ((Constructor<?>) o).getParameterTypes();
                for (int i = 0; i < ps.length; i++) b.append(i > 0 ? "," : "").append(ps[i].getSimpleName());
                b.append(')');
            }
            if (n == 0) b.append("none");
        } catch (Throwable t) { b.append(t.getClass().getSimpleName()); }
        return b.toString();
    }

    private static BluetoothSocket viaSocketSettings(BluetoothDevice device) throws Exception {
        Class<?> b = Class.forName("android.bluetooth.BluetoothSocketSettings$Builder");
        Object builder = b.getConstructor().newInstance();
        b.getMethod("setSocketType", int.class).invoke(builder, 3 /* BluetoothSocket.TYPE_L2CAP */);
        b.getMethod("setL2capPsm", int.class).invoke(builder, Aap.PSM);
        b.getMethod("setEncryptionRequired", boolean.class).invoke(builder, true);
        b.getMethod("setAuthenticationRequired", boolean.class).invoke(builder, true);
        Object settings = b.getMethod("build").invoke(builder);
        Method m = BluetoothDevice.class.getMethod("createUsingSocketSettings",
                Class.forName("android.bluetooth.BluetoothSocketSettings"));
        return (BluetoothSocket) unwrap(() -> m.invoke(device, settings));
    }

    /** Tries the constructor shapes BluetoothSocket has had across Android versions. */
    private static BluetoothSocket viaReflection(BluetoothAdapter adapter, BluetoothDevice device) throws Exception {
        ParcelUuid uuid = ParcelUuid.fromString(Aap.SERVICE_UUID);
        int type = 3; // L2CAP
        Object[][] shapes = {
                {adapter, device, type, true, true, Aap.PSM, uuid},
                {device, type, true, true, Aap.PSM, uuid},
                {device, type, 1, true, true, Aap.PSM, uuid},
                {type, 1, true, true, device, Aap.PSM, uuid},
                {type, true, true, device, Aap.PSM, uuid},
        };
        Exception last = null;
        for (Object[] args : shapes) {
            Class<?>[] types = new Class<?>[args.length];
            for (int i = 0; i < args.length; i++) types[i] = prim(args[i]);
            try {
                Constructor<BluetoothSocket> c = BluetoothSocket.class.getDeclaredConstructor(types);
                c.setAccessible(true);
                return c.newInstance(args);
            } catch (java.lang.reflect.InvocationTargetException e) {
                last = e; // the constructor exists but refused these values
            } catch (Exception e) {
                if (last == null || last instanceof NoSuchMethodException) last = e;
            }
        }
        throw last != null ? last : new IllegalStateException("no constructor");
    }

    private static Class<?> prim(Object o) {
        if (o instanceof Integer) return int.class;
        if (o instanceof Boolean) return boolean.class;
        if (o instanceof BluetoothAdapter) return BluetoothAdapter.class;
        if (o instanceof BluetoothDevice) return BluetoothDevice.class;
        if (o instanceof ParcelUuid) return ParcelUuid.class;
        return o.getClass();
    }

    interface Call { Object run() throws Exception; }

    private static Object unwrap(Call c) throws Exception {
        try { return c.run(); }
        catch (java.lang.reflect.InvocationTargetException e) {
            Throwable t = e.getCause();
            if (t instanceof Exception) throw (Exception) t;
            throw e;
        }
    }

    static String shortErr(Throwable t) {
        if (t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null) t = t.getCause();
        if (t instanceof NoSuchMethodException) return "blocked or missing on this Android version";
        String m = t.getMessage();
        return t.getClass().getSimpleName() + (m != null ? " (" + (m.length() > 80 ? m.substring(0, 80) : m) + ")" : "");
    }

    private static void closeQuietly(BluetoothSocket s) {
        if (s != null) try { s.close(); } catch (IOException ignored) {}
    }

    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) {} }
}
