package np.com.santoshkumaradhikari.budbridge;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** Holds the live state, merges BLE and AAP data, and sends commands. One per process. */
public final class Hub {
    public interface Channel { boolean send(byte[] p); }

    public interface Listener { void onChanged(PodState s); }

    private static Hub instance;

    public static synchronized Hub get(Context c) {
        if (instance == null) instance = new Hub(c.getApplicationContext());
        return instance;
    }

    public final Context app;
    public final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Reactions reactions;

    private PodState state = new PodState();
    private volatile Channel channel;
    public volatile String channelStatus = "Not tried yet";
    public volatile String channelRoute = null;
    public volatile boolean simulated;
    private int pendingEar = -1;
    private volatile String audioAddress;
    private String audioName;

    // ---- control-channel commands: sent off the UI thread, confirmed by the earbuds' echo
    private final Handler sender;
    private final Map<Integer, Integer> pendingToken = new HashMap<>();   // control id -> latest request
    private final Map<Integer, int[]> confirmed = new HashMap<>();        // control id -> last values the earbuds reported
    private int tokens;
    static final long CONFIRM_MS = 1200, GIVE_UP_MS = 3000;
    private boolean notifyQueued;
    private long lastNotify;

    private Hub(Context app) {
        this.app = app;
        this.prefs = app.getSharedPreferences("budbridge", Context.MODE_PRIVATE);
        this.reactions = new Reactions(this);
        android.os.HandlerThread t = new android.os.HandlerThread("aap-send");
        t.start();
        this.sender = new Handler(t.getLooper());
        restoreRemembered();
    }

    public synchronized PodState snapshot() { return state.clone(); }

    public boolean hasChannel() { return channel != null; }

    private byte[] irkCache; private String irkCacheSrc;
    /** The stored address key of our earbuds, or null before the control channel ever worked. */
    public byte[] irk() {
        String v = prefs.getString("irk", null);
        String owner = prefs.getString("irk_addr", null);
        if (v == null || owner == null || (audioAddress != null && !owner.equals(audioAddress))) return null;
        if (!v.equals(irkCacheSrc)) {
            try { irkCache = android.util.Base64.decode(v, android.util.Base64.NO_WRAP); } catch (Exception e) { irkCache = null; }
            irkCacheSrc = v;
        }
        return irkCache;
    }

    public void addListener(Listener l) { listeners.add(l); }

    public void removeListener(Listener l) { listeners.remove(l); }

    // ---------------------------------------------------------------- input

    /** A BLE advert that passed the nearby filter. */
    public void onBle(PodState ble) {
        PodState before, after;
        synchronized (this) {
            before = state.clone();
            PodState s = state;
            // Metadata from the active control link may only be supplemented by a verified advert.
            if (s.aapConnected) {
                if (!simulated && !ble.ours) return;
                s.lid = ble.lid; s.ours = ble.ours;
                s.rssi = ble.rssi;
                s.lastSeen = ble.lastSeen;
                s.leftPrimary = ble.leftPrimary;
                if (s.model == Models.UNKNOWN_MODEL) s.model = ble.model;
            } else {
                boolean same = simulated || ReadingPolicy.sameAdvert(s, ble);
                if (!same) pendingEar = -1;
                int ear = (ble.leftInEar ? 1 : 0) | (ble.rightInEar ? 2 : 0);
                int cur = (s.leftInEar ? 1 : 0) | (s.rightInEar ? 2 : 0);
                if (same && ear != cur && !simulated && ear != pendingEar) {
                    pendingEar = ear;
                    ble.leftInEar = s.leftInEar; ble.rightInEar = s.rightInEar;
                } else pendingEar = -1;
                ble.source = simulated ? PodState.Source.SIMULATED : PodState.Source.BLE;
                // The connected classic device and a nearby broadcast need not be the same device.
                ble.address = ble.ours || simulated ? audioAddress : null;
                ble.name = ble.ours || simulated ? audioName : null;
                long now = SystemClock.elapsedRealtime();
                ble.batterySeen = now;
                if (ble.caseLevel >= 0) ble.caseSeen = now;
                if (same) keepCase(s, ble, now);
                state = ble;
            }
            after = state.clone();
        }
        react(before, after, null);
        notifyListeners();
    }

    /** Reactions run on the main thread, whichever thread the data came in on. */
    private void react(PodState before, PodState after, Aap.Event e) {
        main.post(() -> reactions.onStateChange(before, after, e));
    }

    public void onAapPacket(byte[] p) {
        if (Aap.opcode(p) == Aap.OP_KEYS) {
            if (simulated || audioAddress == null) return;
            byte[] irk = Aap.irkFrom(p);
            if (irk != null) {
                prefs.edit().putString("irk", android.util.Base64.encodeToString(irk, android.util.Base64.NO_WRAP))
                        .putString("irk_addr", audioAddress).apply();
                reactions.note("Got the earbuds' address key: the pop-up now knows your own earbuds");
            }
            return;
        }
        // Several control settings can arrive in one read (for example right after connecting).
        if (Aap.opcode(p) == Aap.OP_CONTROL && p.length > Aap.CONTROL_LEN + 5 && Aap.opcode(java.util.Arrays.copyOfRange(p, Aap.CONTROL_LEN, p.length)) >= 0) {
            onAapPacket(java.util.Arrays.copyOfRange(p, 0, Aap.CONTROL_LEN));
            onAapPacket(java.util.Arrays.copyOfRange(p, Aap.CONTROL_LEN, p.length));
            return;
        }
        PodState before, after;
        Aap.Event e;
        synchronized (this) {
            before = state.clone();
            PodState prior = state.clone();
            e = Aap.apply(p, state);
            if (e == null) return;
            if (e.battery) {
                long now = SystemClock.elapsedRealtime();
                state.batterySeen = now;
                state.caseSeen = state.caseLevel >= 0 ? now : 0;
                state.caseStale = false;
                keepCase(prior, state, now);
            }
            state.address = audioAddress;
            if (state.name == null) state.name = audioName;
            state.aapConnected = true;
            state.source = simulated ? PodState.Source.SIMULATED : PodState.Source.AAP;
            state.lastSeen = System.currentTimeMillis();
            if (e.info) state.model = Models.byModelNumber(state.modelNumber, state.model);
            if (e.control && p.length >= 9) {
                confirmed.put(e.controlId, new int[]{p[7] & 0xFF, p[8] & 0xFF});
                pendingToken.remove(e.controlId); // the earbuds answered: their value is the truth
            }
            after = state.clone();
        }
        remember(after);
        react(before, after, e);
        notifyListeners();
    }

    public void setChannel(Channel c, String route) {
        channel = c;
        channelRoute = route;
        synchronized (this) {
            state.aapConnected = c != null; pendingToken.clear(); confirmed.clear();
            if (c != null && !simulated) {
                // Do not relabel somebody else's nearby battery as the new control connection.
                if (!state.ours) state = new PodState();
                state.aapConnected = true;
                state.address = audioAddress;
                state.name = audioName;
            }
        }
        if (c != null) {
            channelStatus = "Connected (" + route + ")";
            // Earbuds sometimes ignore the first greeting (LibrePods repeats it too). Say hello
            // again, then restore saved settings once they have sent their current ones, and ask
            // for a full refresh a little later.
            sender.postDelayed(() -> { if (channel == c) { c.send(Aap.handshake()); c.send(Aap.featureFlags()); c.send(Aap.requestNotifications()); c.send(Aap.requestKeys()); } }, 400);
            sender.postDelayed(() -> { if (channel == c) reapplySaved(); }, 1400);
            sender.postDelayed(() -> { if (channel == c) c.send(Aap.requestNotifications()); }, 5000);
        }
        notifyListeners();
    }

    public void channelFailed(String why) {
        channel = null;
        synchronized (this) { pendingToken.clear(); }
        channelStatus = why;
        synchronized (this) {
            if (!simulated && state.source == PodState.Source.AAP) state = new PodState();
            state.aapConnected = false; state.exactBattery = false;
        }
        main.post(reactions::channelLost);
        notifyListeners();
    }

    public void setConnectedDevice(String address, String name) {
        synchronized (this) {
            boolean changed = !java.util.Objects.equals(audioAddress, address);
            audioAddress = address; audioName = name;
            if (changed && state.source == PodState.Source.AAP && !simulated) state = new PodState();
            if (state.ours || state.aapConnected || simulated) {
                state.address = address;
                if (name != null && (state.name == null || !state.aapConnected)) state.name = name;
            } else state.address = null;
        }
        notifyListeners();
    }

    public void clear() {
        synchronized (this) { state = new PodState(); audioAddress = audioName = null; pendingToken.clear(); confirmed.clear(); }
        channel = null;
        main.post(reactions::channelLost);
        notifyListeners();
    }

    // ---------------------------------------------------------------- commands

    /** Queues a packet for the earbuds. Writing never happens on the UI thread. */
    public boolean send(byte[] p) {
        Channel c = channel;
        if (c == null) return false;
        sender.post(() -> { if (channel == c) c.send(p); });
        return true;
    }

    public boolean setListeningMode(int mode) {
        if (mode < Aap.MODE_OFF || mode > Aap.MODE_ADAPTIVE) return false;
        if (channel == null) return false;
        if (mode == Aap.MODE_OFF && snapshot().offAllowed != 1) {
            // "Off" is refused unless the earbuds allow it; allow it first and give them a moment.
            confirmedSend(Aap.C_ALLOW_OFF, Aap.allowOff(true), s -> s.offAllowed = 1, 0);
            return confirmedSend(Aap.C_LISTENING_MODE, Aap.listeningMode(mode), s -> s.listeningMode = mode, 150);
        }
        return confirmedSend(Aap.C_LISTENING_MODE, Aap.listeningMode(mode), s -> s.listeningMode = mode, 0);
    }

    public boolean setConversationalAwareness(boolean on) {
        if (channel == null) return false;
        if (!on) main.post(reactions::restoreVolume);
        return confirmedSend(Aap.C_CONVO, Aap.conversationalAwareness(on), s -> s.caEnabled = on ? 1 : 0, 0);
    }

    public boolean setAdaptiveLevel(int level) {
        int v = Math.max(0, Math.min(100, level));
        return confirmedSend(Aap.C_ADAPTIVE_LEVEL, Aap.adaptiveLevel(v), s -> s.adaptiveLevel = v, 0);
    }

    public boolean setHold(boolean left, int action) {
        PodState s0 = snapshot();
        int l = left ? action : (s0.holdLeft > 0 ? s0.holdLeft : Aap.HOLD_NOISE);
        int r = left ? (s0.holdRight > 0 ? s0.holdRight : Aap.HOLD_NOISE) : action;
        if (!confirmedSend(Aap.C_HOLD_MODE, Aap.holdMode(r, l), s -> { s.holdLeft = l; s.holdRight = r; }, 0)) return false;
        prefs.edit().putInt("hold_l", l).putInt("hold_r", r).apply();
        return true;
    }

    public boolean setCycle(int mask) {
        if (Integer.bitCount(mask & 0x0F) < 2) return false;
        if ((mask & Aap.CYCLE_OFF) != 0 && snapshot().offAllowed != 1)
            confirmedSend(Aap.C_ALLOW_OFF, Aap.allowOff(true), s -> s.offAllowed = 1, 0);
        if (!confirmedSend(Aap.C_CYCLE, Aap.cycleModes(mask), s -> s.cycleMask = mask, 100)) return false;
        prefs.edit().putInt("cycle", mask).apply();
        return true;
    }

    public boolean rename(String name) {
        if (name == null || name.trim().isEmpty() || name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 127) return false;
        if (!send(Aap.rename(name))) return false;
        prefs.edit().putString("last_name", name).apply();
        synchronized (this) { state.name = name; }
        notifyListeners();
        return true;
    }

    interface Edit { void apply(PodState s); }

    /**
     * Shows the new value at once, then makes sure it is true: the earbuds echo every setting they
     * accept. No echo within {@link #CONFIRM_MS}: send it once more and ask for all settings.
     * Still nothing by {@link #GIVE_UP_MS}: go back to the last value the earbuds reported, so the
     * screen never shows a mode the earbuds are not in.
     */
    private boolean confirmedSend(int id, byte[] packet, Edit edit, long delay) {
        Channel c = channel;
        if (c == null) return false;
        final int token;
        synchronized (this) { token = ++tokens; pendingToken.put(id, token); edit.apply(state); }
        notifyListeners();
        sender.postDelayed(() -> { if (channel == c) c.send(packet); }, delay);
        sender.postDelayed(() -> {
            if (channel != c || !isPending(id, token)) return;
            c.send(packet);
            c.send(Aap.requestNotifications());
        }, delay + CONFIRM_MS);
        sender.postDelayed(() -> {
            if (channel != c || !isPending(id, token)) return;
            int[] v;
            synchronized (this) {
                pendingToken.remove(id);
                v = confirmed.get(id);
                if (v != null) Aap.apply(Aap.control(id, v[0], v[1]), state);
            }
            reactions.note("Earbuds did not confirm setting 0x" + Integer.toHexString(id) + (v != null ? "; showing their real value" : ""));
            main.post(() -> android.widget.Toast.makeText(app, "The earbuds didn't accept that change. Put at least one in your ear and try again.", android.widget.Toast.LENGTH_SHORT).show());
            notifyListeners();
        }, delay + GIVE_UP_MS);
        return true;
    }

    private synchronized boolean isPending(int id, int token) {
        Integer t = pendingToken.get(id);
        return t != null && t == token;
    }

    /** True while a change of this setting waits for the earbuds' answer (the UI may show it). */
    public synchronized boolean isPending(int id) { return pendingToken.containsKey(id); }

    /** The earbuds forget press-and-hold settings made by non-Apple hosts; send ours again. */
    private void reapplySaved() {
        int l = prefs.getInt("hold_l", -1), r = prefs.getInt("hold_r", -1), cyc = prefs.getInt("cycle", -1);
        PodState s = snapshot();
        if (l > 0 && r > 0 && (s.holdLeft != l || s.holdRight != r)) send(Aap.holdMode(r, l));
        if (cyc > 0 && s.cycleMask != cyc) {
            if ((cyc & Aap.CYCLE_OFF) != 0 && s.offAllowed != 1) send(Aap.allowOff(true));
            send(Aap.cycleModes(cyc));
        }
    }

    private void remember(PodState s) {
        SharedPreferences.Editor e = prefs.edit();
        if (s.name != null) e.putString("last_name", s.name);
        if (s.modelNumber != null) e.putString("last_model_no", s.modelNumber);
        if (s.firmware != null) e.putString("last_fw", s.firmware);
        e.apply();
    }

    private void restoreRemembered() {
        state.name = prefs.getString("last_name", null);
    }

    /** Case history is briefly kept for the same device only, with its original time. */
    private static void keepCase(PodState from, PodState to, long now) {
        long ttl = to.source == PodState.Source.BLE ? ReadingPolicy.BLE_TTL_MS : ReadingPolicy.CONTROL_TTL_MS;
        if (to.caseLevel < 0 && from.caseLevel >= 0 && from.caseSeen > 0 && now - from.caseSeen < ttl) {
            to.caseLevel = from.caseLevel; to.caseSeen = from.caseSeen;
            to.caseStale = true; to.caseCharging = false;
        }
    }

    public synchronized String connectedAddress() { return audioAddress; }

    void expireReadings(long now) {
        synchronized (this) {
            if (!ReadingPolicy.shouldExpire(state, now)) return;
            if (state.source == PodState.Source.BLE) { state = new PodState(); pendingEar = -1; }
            else ReadingPolicy.clearBattery(state);
        }
        notifyListeners();
    }

    // ---------------------------------------------------------------- listeners

    /** At most ~8 UI updates a second, so a busy BLE scan never makes the UI stutter. */
    void notifyListeners() {
        main.post(() -> {
            if (notifyQueued) return;
            long wait = Math.max(0, 120 - (SystemClock.uptimeMillis() - lastNotify));
            notifyQueued = true;
            main.postDelayed(() -> {
                notifyQueued = false;
                lastNotify = SystemClock.uptimeMillis();
                PodState s = snapshot();
                for (Listener l : listeners) l.onChanged(s);
            }, wait);
        });
    }

    public Reactions reactions() { return reactions; }
}
