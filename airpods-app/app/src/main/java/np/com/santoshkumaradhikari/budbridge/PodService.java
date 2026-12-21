package np.com.santoshkumaradhikari.budbridge;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.ParcelUuid;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;

import java.util.Collections;
import java.util.List;

/** Keeps scanning and the control channel alive while the app is closed. */
public class PodService extends Service implements Hub.Listener {
    public static final String CH_STATUS = "status", CH_POPUP = "popup";
    private static final int NOTIF_ID = 1;
    public static volatile boolean uiVisible;
    public static volatile String scanStatus = "Not started";

    private Hub hub;
    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private boolean scanning; private int scanMode = -1;
    private final java.util.ArrayDeque<Long> scanStarts = new java.util.ArrayDeque<>();
    private final java.util.HashMap<String, Boolean> oursCache = new java.util.HashMap<>();
    private byte[] oursCacheKey;
    private boolean screenOn = true;
    private final AapLink link = new AapLink();
    private Handler worker;
    private String bestAddr; private int bestRssi = -200; private long bestAt; private boolean bestOurs;
    private PhoneStateListener phoneListener;
    private String lastNotifText;
    private volatile boolean opening;
    private int reconnects;

    private static volatile PodService running;
    private final Handler main = new Handler(android.os.Looper.getMainLooper());
    private final Runnable freshness = new Runnable() {
        @Override public void run() {
            if (running != PodService.this) return;
            hub.expireReadings(android.os.SystemClock.elapsedRealtime());
            main.postDelayed(this, 5_000);
        }
    };

    /** Starts the service, or asks the running one to re-check scanning and the connection. */
    public static void poke(Context c) {
        if (running != null) running.refresh(); else start(c);
    }

    /** Try the control channel again now (from the "What works" screen). */
    public static void retry() {
        PodService s = running;
        if (s == null) return;
        s.reconnects = 0;
        s.worker.post(() -> {
            s.link.close();
            if (!s.hub.simulated) s.hub.channelFailed("Trying again…");
            s.checkConnected();
            // The profile check answers within a moment; if it found no earbuds, say so.
            s.worker.postDelayed(() -> {
                if (!s.hub.simulated && !s.link.isOpen() && !s.opening && s.hub.connectedAddress() == null)
                    s.hub.channelFailed("No earbuds are connected for audio. Connect them in Bluetooth settings, then try again.");
            }, 2500);
        });
    }

    /** Test hook: feed recorded bytes. Only honoured while the simulator is on. */
    public static void inject(Context c, String ble, String aap, int rssi) {
        Hub hub = Hub.get(c);
        if (!BuildConfig.DEBUG || !hub.simulated) return;
        try {
            if (ble != null) {
                PodState s = Proximity.parse(Aap.hex(ble), rssi, System.currentTimeMillis());
                hub.reactions().note("Injected advert: " + (s == null ? "not understood" : "parsed"));
                if (s != null) hub.onBle(s);
            }
            if (aap != null) hub.onAapPacket(Aap.hex(aap));
        } catch (Exception e) { hub.reactions().note("Inject failed: " + e.getMessage()); }
    }

    public static void start(Context c) {
        // Android 14+ refuses (and crashes) a "connected device" service without a Bluetooth permission.
        if (Build.VERSION.SDK_INT >= 31 && !Perms.canScan(c) && !Perms.canConnect(c)) return;
        Intent i = new Intent(c, PodService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception ignored) { /* not allowed right now (background start); the UI retries */ }
    }

    @Override public void onCreate() {
        super.onCreate();
        running = this;
        hub = Hub.get(this);
        channels(this);
        HandlerThread t = new HandlerThread("bud-worker"); t.start();
        worker = new Handler(t.getLooper());
        if (!goForeground(text(hub.snapshot()))) { running = null; stopSelf(); return; }
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        adapter = bm != null ? bm.getAdapter() : null;
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        screenOn = pm == null || pm.isInteractive();
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(LocationManager.PROVIDERS_CHANGED_ACTION);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        // Only system broadcasts; nothing other apps can send us.
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rx, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(rx, f);
        hub.addListener(this);
        main.postDelayed(freshness, 5_000);
        listenCalls();
        refresh();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (running == null) { stopSelf(); return START_NOT_STICKY; }
        refresh();
        return START_STICKY;
    }

    /** Re-evaluates scanning and connection; called on start, permission change, UI visibility. */
    public void refresh() {
        if (running != this) return;
        listenCalls();
        if (Build.VERSION.SDK_INT < 31) goForeground(text(hub.snapshot()));
        if (hub.simulated) {
            stopScan(); worker.post(link::close);
            scanStatus = "Paused (simulator is on)"; hub.notifyListeners(); return;
        }
        startScan();
        hub.notifyListeners();
        worker.post(this::checkConnected);
    }

    // ------------------------------------------------------------------ BLE

    @SuppressLint("MissingPermission")
    private void startScan() {
        if (adapter == null) { scanStatus = "This phone has no Bluetooth"; return; }
        if (!adapter.isEnabled()) { scanStatus = "Bluetooth is off"; stopScan(); return; }
        if (!Perms.canScan(this)) { scanStatus = Build.VERSION.SDK_INT >= 31 ? "Needs the Nearby devices permission" : "Needs the Location permission"; stopScan(); return; }
        if (Build.VERSION.SDK_INT < 31 && !locationOn()) { scanStatus = "Turn on Location: Android 10-11 need it to scan for Bluetooth"; stopScan(); return; }
        // Screen on: listen all the time so the pop-up appears within about a second of opening
        // the case (the search is done by the Bluetooth chip, which only wakes us for earbud
        // adverts). Screen off: listen part of the time to save battery.
        boolean fastPopup = hub.prefs.getBoolean("fast_popup", true);
        int mode = uiVisible || (screenOn && fastPopup) ? ScanSettings.SCAN_MODE_LOW_LATENCY
                : screenOn || fastPopup ? ScanSettings.SCAN_MODE_BALANCED : ScanSettings.SCAN_MODE_LOW_POWER;
        if (scanning && mode == scanMode) return;
        // Android silently ignores a 6th scan start within 30 seconds; never hit that limit.
        long now = android.os.SystemClock.elapsedRealtime();
        while (!scanStarts.isEmpty() && now - scanStarts.peekFirst() > 30_000) scanStarts.removeFirst();
        if (scanStarts.size() >= 4) {
            worker.removeCallbacks(restartScan);
            worker.postDelayed(restartScan, 30_000 - (now - scanStarts.peekFirst()) + 500);
            return;
        }
        stopScan();
        try { scanner = adapter.getBluetoothLeScanner(); }
        catch (SecurityException ex) { scanStatus = "Bluetooth scan permission unavailable"; return; }
        if (scanner == null) { scanStatus = "Scanner unavailable"; return; }
        ScanFilter filter = new ScanFilter.Builder()
                .setManufacturerData(Proximity.APPLE, new byte[]{Proximity.TYPE_PROXIMITY, Proximity.LEN}, new byte[]{(byte) 0xFF, (byte) 0xFF})
                .build();
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(mode)
                .build();
        try {
            scanner.startScan(Collections.singletonList(filter), settings, scanCb);
            scanning = true; scanMode = mode;
            scanStarts.addLast(now);
            scanStatus = mode == ScanSettings.SCAN_MODE_LOW_LATENCY ? "Scanning (fast)" : mode == ScanSettings.SCAN_MODE_BALANCED ? "Scanning (balanced)" : "Scanning (battery saver)";
        } catch (Exception e) {
            scanStatus = "Scan failed: " + e.getMessage();
        }
    }

    private final Runnable restartScan = () -> new Handler(android.os.Looper.getMainLooper()).post(this::startScan);

    private boolean locationOn() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) return true;
        try { return Build.VERSION.SDK_INT >= 28 ? lm.isLocationEnabled() : lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER); }
        catch (Exception e) { return true; }
    }

    @SuppressLint("MissingPermission")
    private void stopScan() {
        if (scanning && scanner != null) try { scanner.stopScan(scanCb); } catch (Exception ignored) {}
        scanning = false;
    }

    private final ScanCallback scanCb = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) { handle(r); }
        @Override public void onBatchScanResults(List<ScanResult> list) { for (ScanResult r : list) handle(r); }
        @Override public void onScanFailed(int code) { scanStatus = "Scan failed (code " + code + ")"; scanning = false; hub.notifyListeners(); }
    };

    private void handle(ScanResult r) {
        if (running != this || !scanning || hub.simulated || r == null || r.getScanRecord() == null || r.getDevice() == null) return;
        byte[] data = r.getScanRecord().getManufacturerSpecificData(Proximity.APPLE);
        long now = android.os.SystemClock.elapsedRealtime();
        PodState s = Proximity.parse(data, r.getRssi(), System.currentTimeMillis());
        if (s == null) return;
        String addr = r.getDevice().getAddress();
        s.advertAddress = addr;
        s.ours = isOurs(addr);
        int min = hub.prefs.getInt("min_rssi", -75);
        if (r.getRssi() < (s.ours ? -95 : min)) return;
        // Several independently owned devices may be nearby. Our own (recognised by their key) always win;
        // otherwise follow the strongest signal, switching only when the current one has gone
        // quiet for a few seconds.
        boolean bestFresh = now - bestAt <= 5000;
        if (bestOurs && bestFresh && !s.ours) return;
        if (s.ours || bestAddr == null || addr.equals(bestAddr) || r.getRssi() > bestRssi + 8 || !bestFresh) {
            bestAddr = addr; bestRssi = r.getRssi(); bestAt = now; bestOurs = s.ours;
            hub.onBle(s);
        }
    }

    /** True if this address was made with our earbuds' key (known once the control channel worked). */
    private boolean isOurs(String addr) {
        byte[] irk = hub.irk();
        if (irk == null) return false;
        if (irk != oursCacheKey) { oursCache.clear(); oursCacheKey = irk; }
        Boolean v = oursCache.get(addr);
        if (v == null) {
            v = Rpa.matches(addr, irk);
            if (oursCache.size() > 500) oursCache.clear();
            oursCache.put(addr, v);
        }
        return v;
    }

    // ------------------------------------------------------------------ classic connection + AAP

    @SuppressLint("MissingPermission")
    private void checkConnected() {
        if (adapter == null || !adapter.isEnabled() || !Perms.canConnect(this) || hub.simulated) return;
        // Earbuds connect for music (A2DP) and calls (headset); either one is enough.
        for (int profile : new int[]{BluetoothProfile.A2DP, BluetoothProfile.HEADSET}) {
            try {
                adapter.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
                    @Override public void onServiceConnected(int pr, BluetoothProfile proxy) {
                        try {
                            for (BluetoothDevice d : proxy.getConnectedDevices()) if (isApple(d)) { onAppleConnected(d); break; }
                        } catch (SecurityException ignored) {}
                        adapter.closeProfileProxy(pr, proxy);
                    }
                    @Override public void onServiceDisconnected(int pr) {}
                }, profile);
            } catch (Exception ignored) {}
        }
    }

    @SuppressLint("MissingPermission")
    boolean isApple(BluetoothDevice d) {
        try {
            // Earbuds we already talked to, even after a rename (their name and UUIDs may not be loaded yet).
            if (d.getAddress().equals(hub.prefs.getString("aap_addr", null))) return true;
            ParcelUuid[] u = d.getUuids();
            if (u != null) for (ParcelUuid x : u) if (x.toString().equalsIgnoreCase(Aap.SERVICE_UUID)) return true;
            String n = d.getName();
            return n != null && (n.contains("AirPods") || n.contains("Beats"));
        } catch (SecurityException e) { return false; }
    }

    @SuppressLint("MissingPermission")
    private void onAppleConnected(BluetoothDevice d) {
        String name = null;
        try { name = d.getName(); } catch (SecurityException ignored) {}
        final String deviceName = name;
        // Runs on the single worker thread; do not swap the displayed device while another link is open.
        worker.post(() -> {
            if (running != this || link.isOpen() || opening || hub.simulated || !Perms.canConnect(this)) return;
            hub.setConnectedDevice(d.getAddress(), deviceName);
            if (!hub.prefs.getBoolean("try_aap", true)) return;
            opening = true;
            try {
                hub.channelStatus = "Trying the control channel…";
                hub.notifyListeners();
                AapLink.Result res = link.open(adapter, d, new AapLink.Listener() {
                    @Override public void onPacket(byte[] p) {
                        if (running == PodService.this && !hub.simulated
                                && d.getAddress().equals(hub.connectedAddress())) hub.onAapPacket(p);
                    }
                    @Override public void onClosed(String reason) { onChannelClosed(d, reason); }
                });
                hub.prefs.edit().putString("last_aap_result", (res.ok ? "OK via " + res.route : res.detail))
                        .putLong("last_aap_time", System.currentTimeMillis()).apply();
                if (running != this || hub.simulated || !d.getAddress().equals(hub.connectedAddress())) {
                    link.close();
                    return;
                }
                if (res.ok) {
                    reconnects = 0;
                    hub.prefs.edit().putString("aap_addr", d.getAddress()).apply();
                    hub.setChannel(link::send, res.route);
                } else hub.channelFailed("The control channel did not open. " + res.detail);
            } finally { opening = false; }
        });
    }

    /** The channel dropped. If the earbuds are still connected for audio, try again a few times. */
    private void onChannelClosed(BluetoothDevice d, String reason) {
        if (running != this || hub.simulated || !d.getAddress().equals(hub.connectedAddress())) return;
        hub.channelFailed("Closed: " + reason);
        if (running == this && d.getAddress().equals(hub.connectedAddress()) && reconnects < 3) {
            reconnects++;
            worker.postDelayed(() -> { if (d.getAddress().equals(hub.connectedAddress())) onAppleConnected(d); }, 2000L * reconnects);
        }
    }

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (a == null) return;
            switch (a) {
                case BluetoothDevice.ACTION_ACL_CONNECTED: {
                    BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                    if (d != null && isApple(d)) worker.postDelayed(() -> onAppleConnected(d), 1500);
                    break;
                }
                case BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED:
                case BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED: {
                    // Names and UUIDs are known by now, so this catches earbuds ACL_CONNECTED missed.
                    if (i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_CONNECTED)
                        worker.postDelayed(PodService.this::checkConnected, 800);
                    break;
                }
                case BluetoothDevice.ACTION_ACL_DISCONNECTED: {
                    BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                    if (d != null && d.getAddress().equals(hub.connectedAddress()) && !hub.simulated) {
                        hub.setConnectedDevice(null, null);
                        worker.post(link::close);
                        hub.channelFailed("Earbuds disconnected");
                    }
                    break;
                }
                case BluetoothAdapter.ACTION_STATE_CHANGED:
                    if (i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_OFF && !hub.simulated) {
                        worker.post(link::close);
                        hub.setConnectedDevice(null, null);
                        hub.channelFailed("Bluetooth is off");
                    }
                    refresh();
                    break;
                case LocationManager.PROVIDERS_CHANGED_ACTION: refresh(); break;
                case Intent.ACTION_SCREEN_ON: screenOn = true; startScan(); break;
                case Intent.ACTION_SCREEN_OFF: screenOn = false; startScan(); break;
            }
        }
    };

    // ------------------------------------------------------------------ calls

    @SuppressWarnings("deprecation")
    private void listenCalls() {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return;
        TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
        if (tm == null || phoneListener != null) return;
        phoneListener = new PhoneStateListener() {
            @Override public void onCallStateChanged(int state, String number) {
                hub.reactions().setRinging(state == TelephonyManager.CALL_STATE_RINGING);
            }
        };
        try { tm.listen(phoneListener, PhoneStateListener.LISTEN_CALL_STATE); } catch (SecurityException ignored) {}
    }

    // ------------------------------------------------------------------ notification

    @Override public void onChanged(PodState s) {
        if (!hub.simulated) LowBattery.check(this, hub.prefs, s);
        PodWidget.update(this, s);
        String t = text(s);
        // Rebuild only when something shown changes (the pictures cost a little to draw).
        String key = t + "|" + status(s) + "|" + detail(s) + "|" + s.leftInEar + s.rightInEar + s.leftInCase + s.rightInCase + s.lid + s.caseStale;
        if (key.equals(lastNotifText)) return;
        lastNotifText = key;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.notify(NOTIF_ID, build(t, s));
    }

    /** Light/dark mode or font size changed: draw the notification again. */
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        lastNotifText = null;
        if (hub != null) onChanged(hub.snapshot());
    }

    static String modeName(int m) {
        switch (m) {
            case Aap.MODE_OFF: return "Noise control off";
            case Aap.MODE_ANC: return "Noise Cancellation";
            case Aap.MODE_TRANSPARENCY: return "Transparency";
            case Aap.MODE_ADAPTIVE: return "Adaptive";
            default: return null;
        }
    }

    /** One line under the name: how we know, and the noise mode. */
    static String status(PodState s) {
        if (s.source == PodState.Source.NONE) return "Looking for your earbuds";
        String how = s.aapConnected ? "Connected" : s.ours ? "Your earbuds, nearby" : "Nearby · identity not verified";
        String m = s.aapConnected ? modeName(s.listeningMode) : null;
        return m != null ? how + "  ·  " + m : how;
    }

    /** The small print at the bottom of the expanded notification. */
    static String detail(PodState s) {
        if (s.source == PodState.Source.NONE) return "Open the case near the phone, or connect the earbuds in Bluetooth settings.";
        StringBuilder b = new StringBuilder();
        if (s.aapConnected) {
            if (s.caEnabled >= 0) b.append("Conversational Awareness ").append(s.caEnabled == 1 ? "on" : "off");
            if (s.firmware != null) b.append(b.length() > 0 ? "  ·  " : "").append("Firmware ").append(s.firmware);
            if (b.length() == 0) b.append(s.exactBattery ? "Battery reported by the earbuds" : "No recent earbud battery reading");
        } else {
            b.append("Battery in steps of 10 %, from the earbuds' broadcast");
        }
        if (s.rssi != 0 && s.source != PodState.Source.SIMULATED) b.append("  ·  Signal ").append(s.rssi).append(" dBm");
        return b.toString();
    }

    static String text(PodState s) {
        if (s.source == PodState.Source.NONE) return "Looking for your earbuds";
        StringBuilder b = new StringBuilder();
        b.append("L ").append(pct(s.left, s.leftCharging)).append("  ·  R ").append(pct(s.right, s.rightCharging));
        if (s.model.has(Models.CASE)) b.append("  ·  Case ").append(pct(s.caseLevel, s.caseCharging));
        return b.toString();
    }

    static String pct(int v, boolean ch) { return (v < 0 ? "—" : v + "%") + (ch ? " ⚡" : ""); }

    /** The app's icon colour: violet, as in the launcher icon. */
    static final int BRAND = 0xFF5B2BC4;

    private Notification build(String text, PodState s) {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = s.source == PodState.Source.NONE ? "BudBridge" : s.displayName();
        Notification.Builder nb = new Notification.Builder(this, CH_STATUS)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(s.source == PodState.Source.NONE ? null : status(s))
                .setContentIntent(pi)
                .setOngoing(true)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setColor(BRAND)
                .setCategory(Notification.CATEGORY_STATUS);
        if (s.source != PodState.Source.NONE) {
            try {
                NotifArt.Item[] items = NotifArt.items(s);
                android.widget.RemoteViews small = new android.widget.RemoteViews(getPackageName(), R.layout.notif_small);
                android.widget.RemoteViews big = new android.widget.RemoteViews(getPackageName(), R.layout.notif_big);
                small.setTextViewText(R.id.n_title, title);
                big.setTextViewText(R.id.n_title, title);
                int[] pill = {R.id.p1, R.id.p2, R.id.p3}, pLabel = {R.id.p1_label, R.id.p2_label, R.id.p3_label},
                        pBat = {R.id.p1_bat, R.id.p2_bat, R.id.p3_bat}, pPct = {R.id.p1_pct, R.id.p2_pct, R.id.p3_pct};
                int[] col = {R.id.c1, R.id.c2, R.id.c3}, cRing = {R.id.c1_ring, R.id.c2_ring, R.id.c3_ring},
                        cPct = {R.id.c1_pct, R.id.c2_pct, R.id.c3_pct}, cLabel = {R.id.c1_label, R.id.c2_label, R.id.c3_label},
                        cStatus = {R.id.c1_status, R.id.c2_status, R.id.c3_status};
                for (int i = 0; i < 3; i++) {
                    boolean on = i < items.length;
                    small.setViewVisibility(pill[i], on ? android.view.View.VISIBLE : android.view.View.GONE);
                    big.setViewVisibility(col[i], on ? android.view.View.VISIBLE : android.view.View.GONE);
                    if (!on) continue;
                    NotifArt.Item x = items[i];
                    String pct = x.level < 0 ? "—" : x.level + "%";
                    String shortLabel = x.label.equals("Left") ? "L" : x.label.equals("Right") ? "R" : x.label;
                    small.setTextViewText(pLabel[i], shortLabel);
                    small.setImageViewBitmap(pBat[i], NotifArt.battery(this, x.level, x.charging));
                    small.setTextViewText(pPct[i], pct);
                    small.setContentDescription(pill[i], x.label + " " + pct + (x.charging ? ", charging" : ""));
                    big.setImageViewBitmap(cRing[i], NotifArt.ring(this, x.level, x.charging));
                    big.setTextViewText(cPct[i], pct);
                    big.setViewPadding(cPct[i], 0, 0, 0, x.charging ? Math.round(9 * getResources().getDisplayMetrics().density) : 0);
                    big.setTextViewText(cLabel[i], x.label);
                    big.setTextViewText(cStatus[i], x.status.isEmpty() ? " " : x.status);
                }
                big.setTextViewText(R.id.n_detail, detail(s));
                nb.setStyle(new Notification.DecoratedCustomViewStyle())
                        .setCustomContentView(small)
                        .setCustomBigContentView(big);
            } catch (Throwable t) {
                android.util.Log.w("BudBridge", "custom notification failed; using plain text", t);
            }
            // Quick noise control, as in Control Centre, when the earbuds can do it.
            if (s.aapConnected && s.model.has(Models.ANC)) {
                int[] modes = s.model.has(Models.ADAPTIVE)
                        ? new int[]{Aap.MODE_ANC, Aap.MODE_TRANSPARENCY, Aap.MODE_ADAPTIVE}
                        : new int[]{Aap.MODE_ANC, Aap.MODE_TRANSPARENCY, Aap.MODE_OFF};
                for (int m : modes) {
                    String name = m == Aap.MODE_ANC ? "Noise Cancel" : m == Aap.MODE_TRANSPARENCY ? "Transparency" : m == Aap.MODE_ADAPTIVE ? "Adaptive" : "Off";
                    Intent i = new Intent(this, NotifActions.class).setAction(NotifActions.SET_MODE).putExtra("mode", m);
                    PendingIntent api = PendingIntent.getBroadcast(this, 10 + m, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                    nb.addAction(new Notification.Action.Builder(null, (s.listeningMode == m ? "✓ " : "") + name, api).build());
                }
            }
        }
        return nb.build();
    }

    /** @return false if Android refused, in which case the service must stop. */
    private boolean goForeground(String text) {
        Notification n = build(text, hub.snapshot());
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
                // Android 10-11: BLE scans are location access, allowed in the background only for a location-type service.
                if (Build.VERSION.SDK_INT < 31 && Perms.canScan(this)) type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
                startForeground(NOTIF_ID, n, type);
            } else startForeground(NOTIF_ID, n);
            return true;
        } catch (Exception e) {
            android.util.Log.w("BudBridge", "startForeground refused", e);
            return false;
        }
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel st = new NotificationChannel(CH_STATUS, "Battery status", NotificationManager.IMPORTANCE_LOW);
        st.setShowBadge(false);
        nm.createNotificationChannel(st);
        nm.createNotificationChannel(new NotificationChannel(CH_POPUP, "Case opened pop-up", NotificationManager.IMPORTANCE_HIGH));        LowBattery.channel(c);
    }

    @Override public void onDestroy() {
        if (running == this) running = null;
        main.removeCallbacks(freshness);
        if (worker != null) worker.removeCallbacksAndMessages(null);
        stopScan();
        link.close();
        if (hub != null) { hub.removeListener(this); if (!hub.simulated) hub.channelFailed("Stopped"); }
        try { unregisterReceiver(rx); } catch (Exception ignored) {}
        if (phoneListener != null) {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (tm != null) try { tm.listen(phoneListener, PhoneStateListener.LISTEN_NONE); } catch (Exception ignored) {}
        }
        if (worker != null) worker.getLooper().quitSafely();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
