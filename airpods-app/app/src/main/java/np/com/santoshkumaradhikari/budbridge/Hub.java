package np.com.santoshkumaradhikari.budbridge;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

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
    private PodState nearby = new PodState(); // separate evidence, never relabel as connected
    public synchronized PodState batterySnapshot() {
        return BatteryDisplay.choose(state, nearby, SystemClock.elapsedRealtime());
    }
    private volatile Channel channel;
    public volatile String channelStatus = "Not tried yet";
    public volatile String channelRoute = null;
    public volatile boolean simulated;
    private int pendingEar = -1;
    private volatile String audioAddress;
    private String audioName;

    // ---- control-channel commands: sent off the UI thread, confirmed by the earbuds' echo
    private final Handler sender;
    final ControlLedger ledger = new ControlLedger();
    private volatile long lastReportElapsed;
    private volatile int reportCount;
    private volatile long lastRefresh;
    private volatile boolean refreshQueued;
    private int unansweredRefreshes,lastRefreshReports=-1;
    private volatile long connectedAt, firstReportMs=-1;
    private volatile int batteryReports;
    public long firstReportMs(){return firstReportMs;}
    public int batteryReports(){return batteryReports;}
    private volatile int modeIntent;
    private long connectionSequence;
    public int reportCount() { return reportCount; }
    public long reportAgeSeconds() {
        long t=lastReportElapsed;
        return t<=0 ? -1 : Math.max(0,(SystemClock.elapsedRealtime()-t)/1000);
    }
    boolean acceptsSimulator(Channel candidate) { return simulated && channel == candidate; }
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

    /** For widget and notification: control state, with gaps filled only from our own earbuds' broadcast. */
    synchronized PodState displaySnapshot() {
        return BatteryDisplay.choose(state, nearby, SystemClock.elapsedRealtime());
    }

    // ---- what the phone has heard, for the diagnostics screen
    final PacketLog packets = new PacketLog();
    volatile int adverts, caseAdverts, ownAdverts;
    private volatile String keyRequest = "not asked";
    private int lastLeft = -1, lastRight = -1; private long lastLeftAt, lastRightAt; private String lastBudsOwner;

    synchronized NextStep.Facts facts() {
        NextStep.Facts f = new NextStep.Facts();
        long now = SystemClock.elapsedRealtime();
        f.demo = simulated; f.control = hasReportedControl() && !simulated; f.bluetoothConnected = audioAddress != null;
        f.adverts = adverts; f.caseAdverts = caseAdverts; f.ownAdverts = ownAdverts; f.keyKnown = irk() != null;
        f.earPackets = packets.seenOp(Aap.OP_EAR); f.holdPackets = packets.seen(Aap.C_HOLD_MODE);
        if (lastBudsOwner != null && lastBudsOwner.equals(audioAddress)) {
            f.lastLeft = lastLeft; f.lastRight = lastRight;
            f.lastLeftAge = lastLeft < 0 ? -1 : (now - lastLeftAt) / 1000; f.lastRightAge = lastRight < 0 ? -1 : (now - lastRightAt) / 1000;
        }
        return f;
    }

    /** Text the user can choose to copy. No name, address, serial number or key. */
    String diagnostics() {
        PodState s = snapshot();
        return "BudBridge " + BuildConfig.VERSION_NAME + "\nPhone: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
                + ", Android " + android.os.Build.VERSION.RELEASE + " (" + android.os.Build.DISPLAY + ")\nEarbuds: " + s.model.name + ", firmware " + s.firmware
                + "\nControl: " + channelStatus + "\nReports: " + reportCount + ", battery reports " + batteryReports + ", first report after socket " + firstReportMs + "ms\nScan: " + PodService.scanStatus
                + "\nBroadcasts heard: Apple " + adverts + ", AirPods " + caseAdverts + ", yours " + ownAdverts
                + "\nIdentity key: " + (irk() != null ? "received" : keyRequest) + "\nPackets this session:\n" + packets;
    }

    public boolean hasChannel() { return channel != null; }
    private volatile boolean reportedControl;
    public boolean hasReportedControl() { return reportedControl && channel != null && lastReportElapsed>0 && SystemClock.elapsedRealtime()-lastReportElapsed<LiveCadence.CONTROL_SILENCE_MS; }
    synchronized boolean silentControl(long now) {
        return reportedControl && channel!=null && lastReportElapsed>0 && LiveCadence.silent(now-lastReportElapsed,unansweredRefreshes);
    }

    private byte[] irkCache; private String irkCacheSrc;
    /** The stored address key of our earbuds, or null before the control channel ever worked. */
    public synchronized byte[] irk() {
        String owner=prefs.getString("irk_addr",null);
        if(owner==null||(audioAddress!=null&&!owner.equals(audioAddress)))return null;
        String selected=prefs.getString("selected_bond",null);
        if(selected!=null&&!owner.equals(selected))return null;
        String encoded=prefs.getString("irk_secure",null);
        String legacy=prefs.getString("irk",null);
        if(encoded==null&&legacy!=null){
            try {
                byte[] raw=android.util.Base64.decode(legacy,android.util.Base64.NO_WRAP);
                if(raw.length!=16)return null;
                saveIrk(raw,owner);encoded=prefs.getString("irk_secure",null);
            }catch(Exception ignored){return null;}
        }
        if(encoded==null)return null;
        if(!encoded.equals(irkCacheSrc)){
            try{irkCache=IdentityKey.decrypt(encoded);}catch(Exception ignored){irkCache=null;}
            irkCacheSrc=encoded;
        }
        return irkCache;
    }
    synchronized void saveIrk(byte[] raw,String owner) throws Exception {
        if(raw.length!=16||owner==null)return;
        String enc=IdentityKey.encrypt(raw);
        if(!prefs.edit().putString("irk_secure",enc).putString("irk_addr",owner).remove("irk").commit())
            throw new java.io.IOException("Identity storage unavailable");
        irkCache=raw.clone();irkCacheSrc=enc;
    }
    synchronized void forgetIdentity() {
        prefs.edit().remove("irk_secure").remove("irk").remove("irk_addr").remove("aap_addr").remove("selected_bond").apply();
        irkCache=null;irkCacheSrc=null;ownAdverts=0;nearby=new PodState();state=new PodState();
        connectionSequence++;reportedControl=false;
    }
    synchronized void selectBond(String address){
        prefs.edit().putString("selected_bond",address).apply();
        nearby=new PodState();state=new PodState();ownAdverts=0;
        connectionSequence++;reportedControl=false;
    }

    public void addListener(Listener l) { listeners.add(l); }

    public void removeListener(Listener l) { listeners.remove(l); }

    // ---------------------------------------------------------------- input

    /** The case UI sees fresh raw BLE only; this must not promote battery/control trust. */
    void onPopupBle(PodState advert) {
        PodState copy = advert.clone();
        // Only insist on our own key once it has really matched a broadcast.
        boolean ownOnly = irk() != null && ownAdverts > 0;
        main.post(() -> {
            if (!simulated) reactions.onCaseAdvert(copy, ownOnly, false);
        });
    }

    /** A BLE advert that passed the nearby filter. */
    public void onBle(PodState ble) {
        PodState before, after;
        synchronized (this) {
            before = state.clone();
            if (!simulated) {
                PodState fresh = ble.clone();
                fresh.batterySeen = ble.batterySeen > 0 ? ble.batterySeen : SystemClock.elapsedRealtime();
                fresh.leftSeen=fresh.rightSeen=fresh.batterySeen;
                if (fresh.caseLevel >= 0) fresh.caseSeen = fresh.batterySeen;
                fresh.address=fresh.ours ? audioAddress : null;
                fresh.name=fresh.ours ? audioName : null;
                if (ReadingPolicy.sameAdvert(nearby, fresh)) {
                    if(fresh.batterySeen<nearby.batterySeen)return;
                    keepCase(nearby, fresh, fresh.batterySeen);
                }
                nearby = fresh;
            }
            PodState s = state;
            // Metadata from the active control link may only be supplemented by a verified advert.
            if (s.aapConnected) {
                if (!simulated && !ble.ours) { notifyListeners(); return; }
                s.lid = ble.lid; s.ours = ble.ours;
                s.rssi = ble.rssi;
                s.lastSeen = ble.lastSeen;
                s.leftPrimary = ble.leftPrimary; s.primaryKnown = true;
                // Starting position, so the first earbud taken out is seen as a change. Not counted as a sensor report.
                if (!simulated && !s.confirmedEarReport) { s.leftInEar = ble.leftInEar; s.rightInEar = ble.rightInEar; s.leftInCase = ble.leftInCase; s.rightInCase = ble.rightInCase; }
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
                ble.batterySeen = ble.batterySeen>0?ble.batterySeen:now;
                ble.leftSeen=ble.rightSeen=ble.batterySeen;
                if (ble.caseLevel >= 0) ble.caseSeen = ble.batterySeen;
                if (same) keepCase(s, ble, now);
                state = ble;
            }
            after = state.clone();
        }
        react(before, after, null);
        if (after.source == PodState.Source.SIMULATED) {
            main.post(() -> { if (simulated) reactions.onCaseAdvert(after, false, true); });
        }
        notifyListeners();
    }

    /** Reactions run on the main thread, whichever thread the data came in on. */
    private void react(PodState before, PodState after, Aap.Event e) {
        main.post(() -> reactions.onStateChange(before, after, e));
    }

    public void onAapPacket(byte[] read) {
        // Several reports can arrive in one read, for example right after connecting.
        for (byte[] p : Aap.split(read)) onOnePacket(p);
    }

    private void onOnePacket(byte[] p) {
        String chosen=prefs.getString("selected_bond",null);
        if (!simulated && (channel == null || audioAddress == null || (chosen!=null&&!chosen.equals(audioAddress)))) return;
        if (Aap.opcode(p) == Aap.OP_KEYS) {
            if (simulated || audioAddress == null) return;
            byte[] irk = Aap.irkFrom(p);
            packets.add(p, irk != null);
            if (irk != null) {
                try { saveIrk(irk,audioAddress); reactions.note("Earbuds identity key securely saved"); }
                catch(Exception ignored){reactions.note("Identity key could not be securely stored; own-case detection unavailable");}
            }
            return;
        }
        PodState before, after;
        Aap.Event e;
        synchronized (this) {
            before = state.clone();
            PodState prior = state.clone();
            e = Aap.apply(p, state);
            if (!simulated) packets.add(p, e != null);
            if (e == null) return;
            if (!simulated && (channel == null || audioAddress == null)) { state=prior; return; }
            if (!simulated) { reportCount++; lastReportElapsed=SystemClock.elapsedRealtime(); if(firstReportMs<0 && connectedAt>0) firstReportMs=lastReportElapsed-connectedAt; }
            if (!simulated && channel != null && !reportedControl) {
                reportedControl = true;
                channelStatus = "AirPods data received (" + channelRoute + ")";
                if (audioAddress != null) prefs.edit().putString("aap_addr", audioAddress).apply();
            }
            if (e.ear) state.confirmedEarReport = true;
            if (e.head) state.confirmedHeadReport = true;
            if (e.battery) {
                long now = SystemClock.elapsedRealtime();
                state.batterySeen = now;
                if(!simulated)batteryReports++;
                if ((e.components & 4) != 0) {state.leftDelta=BatteryDisplay.delta(prior.left,state.left,prior.leftSeen,now);state.leftSeen=now;}
                if ((e.components & 2) != 0) {state.rightDelta=BatteryDisplay.delta(prior.right,state.right,prior.rightSeen,now);state.rightSeen=now;}
                ReadingPolicy.ageParts(state, now);
                if ((e.components & 8) != 0) { state.caseDelta=BatteryDisplay.delta(prior.caseStale?-1:prior.caseLevel,state.caseLevel,prior.caseSeen,now); state.caseSeen = state.caseLevel >= 0 ? now : 0; state.caseStale = false; }
                // Omission in a partial packet is not evidence the case stopped reporting.
                if (!simulated) {
                    if (!java.util.Objects.equals(lastBudsOwner, audioAddress)) { lastBudsOwner = audioAddress; lastLeft = lastRight = -1; }
                    if ((e.components & 4) != 0 && state.left >= 0) { lastLeft = state.left; lastLeftAt = now; }
                    if ((e.components & 2) != 0 && state.right >= 0) { lastRight = state.right; lastRightAt = now; }
                }
                // Explicit unavailable case reports retain the old reading only as history.
                if ((e.components & 8)!=0 && state.caseLevel<0) keepCase(prior,state,now);
            }
            state.connectionSequence=connectionSequence;
            state.address = audioAddress;
            if (state.name == null) state.name = audioName;
            state.aapConnected = true;
            state.source = simulated ? PodState.Source.SIMULATED : PodState.Source.AAP;
            state.lastSeen = System.currentTimeMillis();
            if (e.info) state.model = Models.byModelNumber(state.modelNumber, state.model);
            if (e.control && p.length >= 9) {
                boolean matched=ledger.report(e.controlId,p[7]&0xFF,p[8]&0xFF);
                if(matched&&!simulated) reactions.note("Matching setting report received: 0x"+Integer.toHexString(e.controlId));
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
        reportedControl = false; reportCount=0; lastReportElapsed=0; lastRefresh=0; batteryReports=0; firstReportMs=-1; connectedAt=SystemClock.elapsedRealtime(); refreshQueued=false; unansweredRefreshes=0; lastRefreshReports=-1;
        synchronized (this) {
            connectionSequence++; packets.clear();
            state.aapConnected = c != null; ledger.clear();
            if (c != null && !simulated) {
                // Do not relabel somebody else's nearby battery as the new control connection.
                state = new PodState();
                state.aapConnected = true;
                state.address = audioAddress;
                state.name = audioName;
            }
        }
        if (c != null) {
            channelStatus = "Socket opened (" + route + "); waiting for AirPods reports.";
            // Earbuds sometimes ignore the first greeting (LibrePods repeats it too). Say hello
            // again, then restore saved settings once they have sent their current ones, and ask
            // for a full refresh a little later.
            sender.postDelayed(() -> { if (channel == c) { if(!hasReportedControl()){c.send(Aap.handshake()); c.send(Aap.featureFlags()); c.send(Aap.requestNotifications());} if(irk()==null)c.send(Aap.requestKeys()); } }, 180);
            // Ask for the identity key again in the widely used form if the narrow request got no answer.
            keyRequest = "asked, no answer yet";
            sender.postDelayed(() -> { if (channel == c && !simulated && irk() == null) { keyRequest = "asked twice, no answer yet"; c.send(Aap.requestKeysCombined()); } }, 3500);
            // No reapply from old unverified requests; settings are changed only by explicit user action.
            sender.postDelayed(() -> { if (channel == c) c.send(Aap.requestNotifications()); }, 5000);
        }
        notifyListeners();
    }

    public void channelFailed(String why) {
        reportedControl = false;
        channel = null;
        reportCount=0; lastReportElapsed=0; lastRefresh=0; batteryReports=0; firstReportMs=-1; connectedAt=0; refreshQueued=false; ledger.clear();
        channelStatus = why;
        synchronized (this) {
            connectionSequence++;
            if (!simulated) state = new PodState();
            state.aapConnected = false; state.exactBattery = false;
        }
        main.post(reactions::channelLost);
        notifyListeners();
    }

    public void setConnectedDevice(String address, String name) {
        synchronized (this) {
            boolean changed = !java.util.Objects.equals(audioAddress, address);
            audioAddress = address; audioName = name;
            if (changed && !simulated) {
                connectionSequence++; state = new PodState(); ledger.clear(); reportedControl=false; reportCount=0; lastReportElapsed=0;
                if (nearby.ours) {
                    if(address!=null && address.equals(prefs.getString("irk_addr",null))){nearby.address=address;nearby.name=name;}
                    else nearby = new PodState();
                }
            }
            if (state.ours || state.aapConnected || simulated) {
                state.address = address;
                if (name != null && (state.name == null || !state.aapConnected)) state.name = name;
            } else state.address = null;
        }
        notifyListeners();
    }

    public void clear() {
        synchronized (this) { connectionSequence++; state = new PodState(); audioAddress = audioName = null; ledger.clear(); reportedControl=false; reportCount=0; lastReportElapsed=0; lastRefresh=0; }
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
        if (!canControl() || !(snapshot().model.has(Models.ANC)||snapshot().listeningMode>=Aap.MODE_OFF)) return false;
        final int intent=++modeIntent;
        if (mode == Aap.MODE_OFF && snapshot().offAllowed != 1) {
            // User requested Off: enable it first, only issue mode request after actual readback.
            if (!confirmedSend(Aap.C_ALLOW_OFF,Aap.allowOff(true),0)) return false;
            Channel c=channel;
            sender.postDelayed(() -> { if(channel==c && modeIntent==intent && snapshot().offAllowed==1) confirmedSend(Aap.C_LISTENING_MODE,Aap.listeningMode(mode),0); }, CONFIRM_MS+150);
            return true;
        }
        return confirmedSend(Aap.C_LISTENING_MODE, Aap.listeningMode(mode),0);
    }

    public boolean setConversationalAwareness(boolean on) {
        if (!canControl() || !(snapshot().model.has(Models.CONVO)||snapshot().caEnabled>=0)) return false;
        if (!on) main.post(reactions::restoreVolume);
        return confirmedSend(Aap.C_CONVO, Aap.conversationalAwareness(on),0);
    }

    public boolean setAdaptiveLevel(int level) {
        if(!canControl() || !(snapshot().model.has(Models.ADAPTIVE)||snapshot().adaptiveLevel>=0))return false;
        int v = Math.max(0, Math.min(100, level));
        return confirmedSend(Aap.C_ADAPTIVE_LEVEL, Aap.adaptiveLevel(v),0);
    }

    public boolean setHold(boolean left, int action) {
        PodState s0 = snapshot();
        if (!canControl() || !Aap.validHold(action) || !(s0.model.has(Models.ANC) || Aap.validHold(s0.holdLeft))) return false;
        // One packet sets both stems. If the other one is unknown, both get the chosen action (the screen says so).
        boolean known = Aap.validHold(s0.holdLeft) && Aap.validHold(s0.holdRight);
        int l = left || !known ? action : s0.holdLeft;
        int r = left && known ? s0.holdRight : action;
        if (!confirmedSend(Aap.C_HOLD_MODE, Aap.holdMode(r, l),0)) return false;
        return true;
    }

    public boolean setCycle(int mask) {
        if (!canControl() || (mask & ~15) != 0 || Integer.bitCount(mask) < 2) return false;
        if ((mask & Aap.CYCLE_OFF) != 0 && snapshot().offAllowed != 1) return false;
        if (!confirmedSend(Aap.C_CYCLE, Aap.cycleModes(mask),100)) return false;
        return true;
    }

    public boolean rename(String name) {
        if (!canControl() || name == null || name.trim().isEmpty() || name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 127) return false;
        // Sending the request is not proof of an accepted new name.
        return send(Aap.rename(name));
    }

    public boolean canControl() { return channel != null && (simulated || hasReportedControl()); }

    public synchronized boolean requestRefresh() {
        Channel c=channel; long now=SystemClock.elapsedRealtime();
        if(c==null || refreshQueued || (lastRefresh>0 && now-lastRefresh<3000))return false;
        lastRefresh=now; refreshQueued=true;
        sender.post(() -> { try {if(channel==c)c.send(Aap.requestNotifications());} finally {synchronized(Hub.this){if(channel==c)refreshQueued=false;}} });
        return true;
    }
    synchronized void automaticRefresh(boolean foreground, long now) {
        if(simulated||!hasChannel())return;
        if(batteryReports!=lastRefreshReports) unansweredRefreshes=0;
        long cadence=LiveCadence.refreshInterval(foreground,unansweredRefreshes);
        if(lastRefresh>0 && now-lastRefresh<cadence)return;
        if(requestRefresh()){
            unansweredRefreshes=batteryReports==lastRefreshReports?Math.min(3,unansweredRefreshes+1):0;
            lastRefreshReports=batteryReports;
        }
    }

    /** Requested settings never mutate the displayed state. Only parsed reports do. */
    private boolean confirmedSend(int id,byte[] packet,long delay) {
        Channel c=channel;
        if(!canControl() || packet.length!=Aap.CONTROL_LEN)return false;
        int token=ledger.request(id,packet[7]&0xff,packet[8]&0xff);
        notifyListeners();
        sender.postDelayed(() -> {
            if(channel!=c||!ledger.pending(id,token))return;
            if(!c.send(packet)){ledger.writeFailed(id,token);notifyListeners();}else ledger.wrote(id,token);
        },delay);
        sender.postDelayed(() -> {
            if(channel!=c||!ledger.pending(id,token))return;
            if(!c.send(packet)){ledger.writeFailed(id,token);notifyListeners();return;}
            ledger.wrote(id,token); c.send(Aap.requestNotifications());
        },delay+CONFIRM_MS);
        sender.postDelayed(() -> {
            if(channel!=c||!ledger.timeout(id,token))return;
            reactions.note("Setting not confirmed: 0x"+Integer.toHexString(id)+" ("+ledger.status(id)+")");
            main.post(() -> android.widget.Toast.makeText(app,"Earbuds did not confirm the requested setting. Check the reported value.",android.widget.Toast.LENGTH_SHORT).show());
            notifyListeners();
        },delay+GIVE_UP_MS);
        return true;
    }
    public boolean isPending(int id) { return ledger.pending(id); }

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
            if (ReadingPolicy.shouldExpire(nearby, now)) { nearby = new PodState(); notifyListeners(); }
            if(state.source==PodState.Source.AAP) ReadingPolicy.ageParts(state,now);
            if (!ReadingPolicy.shouldExpire(state, now)) {notifyListeners();return;}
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
