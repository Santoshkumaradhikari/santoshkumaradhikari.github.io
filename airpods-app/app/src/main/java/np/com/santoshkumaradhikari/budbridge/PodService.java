package np.com.santoshkumaradhikari.budbridge;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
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
    public static final String ACTION_INJECT = "np.com.santoshkumaradhikari.budbridge.INJECT";
    public static final String ACTION_RETRY = "np.com.santoshkumaradhikari.budbridge.RETRY";
    private static final int NOTIF_ID = 1;
    public static volatile boolean uiVisible;
    public static volatile String scanStatus = "Not started";

    private Hub hub;
    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private boolean scanning, scanFast;
    private final AapLink link = new AapLink();
    private Handler worker;
    private String bestAddr; private int bestRssi = -200; private long bestAt;
    private PhoneStateListener phoneListener;
    private String lastNotifText;

    private static PodService running;

    /** Starts the service, or asks the running one to re-check scanning and the connection. */
    public static void poke(Context c) {
        if (running != null) running.refresh(); else start(c);
    }

    public static void start(Context c) {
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
        goForeground(text(hub.snapshot()));
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        adapter = bm != null ? bm.getAdapter() : null;
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(ACTION_RETRY);
        f.addAction(ACTION_INJECT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rx, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(rx, f);
        hub.addListener(this);
        listenCalls();
        refresh();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        refresh();
        return START_STICKY;
    }

    /** Re-evaluates scanning and connection; called on start, permission change, UI visibility. */
    public void refresh() {
        listenCalls();
        if (Build.VERSION.SDK_INT < 31) goForeground(text(hub.snapshot()));
        if (hub.simulated) { stopScan(); scanStatus = "Paused (simulator is on)"; hub.notifyListeners(); return; }
        startScan();
        hub.notifyListeners();
        worker.post(this::checkConnected);
    }

    // ------------------------------------------------------------------ BLE

    @SuppressLint("MissingPermission")
    private void startScan() {
        if (adapter == null) { scanStatus = "This phone has no Bluetooth"; return; }
        if (!adapter.isEnabled()) { scanStatus = "Bluetooth is off"; stopScan(); return; }
        if (!Perms.canScan(this)) { scanStatus = "Needs the Nearby devices permission"; return; }
        boolean fast = uiVisible;
        if (scanning && fast == scanFast) return;
        stopScan();
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { scanStatus = "Scanner unavailable"; return; }
        ScanFilter filter = new ScanFilter.Builder()
                .setManufacturerData(Proximity.APPLE, new byte[]{Proximity.TYPE_PROXIMITY, Proximity.LEN}, new byte[]{(byte) 0xFF, (byte) 0xFF})
                .build();
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(fast ? ScanSettings.SCAN_MODE_LOW_LATENCY : ScanSettings.SCAN_MODE_LOW_POWER)
                .build();
        try {
            scanner.startScan(Collections.singletonList(filter), settings, scanCb);
            scanning = true; scanFast = fast;
            scanStatus = fast ? "Scanning (fast)" : "Scanning (battery saver)";
        } catch (Exception e) {
            scanStatus = "Scan failed: " + e.getMessage();
        }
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
        if (hub.simulated || r.getScanRecord() == null) return;
        byte[] data = r.getScanRecord().getManufacturerSpecificData(Proximity.APPLE);
        long now = System.currentTimeMillis();
        PodState s = Proximity.parse(data, r.getRssi(), now);
        if (s == null) return;
        int min = hub.prefs.getInt("min_rssi", -70);
        if (r.getRssi() < min) return;
        // Many people nearby may own earbuds; follow the strongest signal, switching only when
        // the current one has been quiet for a few seconds.
        String addr = r.getDevice().getAddress();
        if (bestAddr == null || addr.equals(bestAddr) || r.getRssi() > bestRssi + 8 || now - bestAt > 5000) {
            bestAddr = addr; bestRssi = r.getRssi(); bestAt = now;
            hub.onBle(s);
        }
    }

    // ------------------------------------------------------------------ classic connection + AAP

    @SuppressLint("MissingPermission")
    private void checkConnected() {
        if (adapter == null || !Perms.canConnect(this) || hub.simulated) return;
        adapter.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int profile, BluetoothProfile proxy) {
                try {
                    for (BluetoothDevice d : proxy.getConnectedDevices()) if (isApple(d)) { onAppleConnected(d); break; }
                } catch (SecurityException ignored) {}
                adapter.closeProfileProxy(profile, proxy);
            }
            @Override public void onServiceDisconnected(int profile) {}
        }, BluetoothProfile.A2DP);
    }

    @SuppressLint("MissingPermission")
    static boolean isApple(BluetoothDevice d) {
        try {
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
        hub.setConnectedDevice(d.getAddress(), name);
        if (link.isOpen() || !hub.prefs.getBoolean("try_aap", true)) return;
        worker.post(() -> {
            hub.channelStatus = "Trying the control channel…";
            hub.notifyListeners();
            AapLink.Result res = link.open(adapter, d, new AapLink.Listener() {
                @Override public void onPacket(byte[] p) { hub.onAapPacket(p); }
                @Override public void onClosed(String reason) { hub.channelFailed("Closed: " + reason); }
            });
            hub.prefs.edit().putString("last_aap_result", (res.ok ? "OK via " + res.route : res.detail))
                    .putLong("last_aap_time", System.currentTimeMillis()).apply();
            if (res.ok) hub.setChannel(link::send, res.route);
            else hub.channelFailed("Not available on this phone without root. " + res.detail);
        });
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
                case BluetoothDevice.ACTION_ACL_DISCONNECTED: {
                    BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                    PodState s = hub.snapshot();
                    if (d != null && d.getAddress().equals(s.address)) { link.close(); hub.channelFailed("Earbuds disconnected"); hub.setConnectedDevice(null, null); }
                    break;
                }
                case BluetoothAdapter.ACTION_STATE_CHANGED: refresh(); break;
                case ACTION_RETRY: link.close(); worker.post(PodService.this::checkConnected); break;
                case ACTION_INJECT: inject(i); break;
            }
        }
    };

    /** Debug hook: feed recorded bytes. Only honoured while the simulator is on. */
    private void inject(Intent i) {
        if (!hub.simulated) return;
        String ble = i.getStringExtra("ble"), aap = i.getStringExtra("aap");
        try {
            if (ble != null) {
                PodState s = Proximity.parse(Aap.hex(ble), i.getIntExtra("rssi", -45), System.currentTimeMillis());
                hub.reactions().note("Injected advert: " + (s == null ? "not understood" : "parsed"));
                if (s != null) hub.onBle(s);
            }
            if (aap != null) hub.onAapPacket(Aap.hex(aap));
        } catch (Exception e) { hub.reactions().note("Inject failed: " + e.getMessage()); }
    }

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
        String t = text(s);
        if (t.equals(lastNotifText)) return;
        lastNotifText = t;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.notify(NOTIF_ID, build(t, s));
    }

    static String text(PodState s) {
        if (s.source == PodState.Source.NONE) return "Looking for your earbuds";
        StringBuilder b = new StringBuilder();
        b.append("L ").append(pct(s.left, s.leftCharging)).append("  ·  R ").append(pct(s.right, s.rightCharging));
        if (s.model.has(Models.CASE)) b.append("  ·  Case ").append(pct(s.caseLevel, s.caseCharging));
        return b.toString();
    }

    static String pct(int v, boolean ch) { return (v < 0 ? "—" : v + "%") + (ch ? " ⚡" : ""); }

    private Notification build(String text, PodState s) {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = s.source == PodState.Source.NONE ? "BudBridge" : s.displayName();
        return new Notification.Builder(this, CH_STATUS)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .build();
    }

    private void goForeground(String text) {
        Notification n = build(text, hub.snapshot());
        if (Build.VERSION.SDK_INT >= 29) {
            int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
            // Android 10-11: BLE scans are location access, allowed in the background only for a location-type service.
            if (Build.VERSION.SDK_INT < 31 && Perms.canScan(this)) type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
            try { startForeground(NOTIF_ID, n, type); }
            catch (Exception e) { startForeground(NOTIF_ID, n); }
        } else startForeground(NOTIF_ID, n);
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel st = new NotificationChannel(CH_STATUS, "Battery status", NotificationManager.IMPORTANCE_LOW);
        st.setShowBadge(false);
        nm.createNotificationChannel(st);
        nm.createNotificationChannel(new NotificationChannel(CH_POPUP, "Case opened pop-up", NotificationManager.IMPORTANCE_HIGH));
    }

    @Override public void onDestroy() {
        running = null;
        stopScan();
        link.close();
        hub.removeListener(this);
        try { unregisterReceiver(rx); } catch (Exception ignored) {}
        if (phoneListener != null) {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            tm.listen(phoneListener, PhoneStateListener.LISTEN_NONE);
        }
        worker.getLooper().quit();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
