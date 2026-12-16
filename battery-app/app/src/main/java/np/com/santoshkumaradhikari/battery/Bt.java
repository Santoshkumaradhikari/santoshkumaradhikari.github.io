package np.com.santoshkumaradhikari.battery;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Battery level of paired Bluetooth devices, where the device and Android report it. */
public final class Bt {
    // Android's own broadcast (hidden constant, sent to apps holding BLUETOOTH_CONNECT).
    static final String ACTION_LEVEL = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    static final String EXTRA_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL";

    public static final class Dev { public String name, address, kind; public boolean connected; public int level = -1; public long levelTs; public String source; }

    static SharedPreferences cache(Context c) { return c.getSharedPreferences("bt", Context.MODE_PRIVATE); }

    public static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    static void onBroadcast(Context c, Intent i) {
        try {
            BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            int lvl = i.getIntExtra(EXTRA_LEVEL, -1);
            if (d == null || lvl < 0 || lvl > 100) return;
            cache(c).edit().putString(d.getAddress(), lvl + "|" + System.currentTimeMillis()).apply();
        } catch (RuntimeException ignored) { }
    }

    /** Paired devices, or null when the permission is missing or Bluetooth is unavailable. */
    @SuppressWarnings("MissingPermission")
    public static List<Dev> list(Context c) {
        if (!allowed(c)) return null;
        BluetoothManager m = c.getSystemService(BluetoothManager.class);
        if (m == null || m.getAdapter() == null) return null;
        List<Dev> out = new ArrayList<>();
        Set<BluetoothDevice> bonded;
        try { bonded = m.getAdapter().getBondedDevices(); } catch (RuntimeException e) { return null; }
        if (bonded == null) return out;
        for (BluetoothDevice d : bonded) {
            Dev x = new Dev();
            try { x.name = d.getName(); } catch (RuntimeException e) { x.name = null; }
            if (x.name == null) x.name = d.getAddress();
            x.address = d.getAddress();
            try {
                int cl = d.getBluetoothClass() == null ? 0 : d.getBluetoothClass().getMajorDeviceClass();
                x.kind = cl == 0x0400 ? "Audio" : cl == 0x0700 ? "Watch / wearable" : cl == 0x0500 ? "Keyboard / mouse" : cl == 0x0200 ? "Phone" : cl == 0x0100 ? "Computer" : "Device";
            } catch (RuntimeException e) { x.kind = "Device"; }
            try { x.connected = (Boolean) BluetoothDevice.class.getMethod("isConnected").invoke(d); } catch (Exception ignored) { }
            try {
                int l = (Integer) BluetoothDevice.class.getMethod("getBatteryLevel").invoke(d);
                if (l >= 0 && l <= 100) { x.level = l; x.levelTs = System.currentTimeMillis(); x.source = "Android"; }
            } catch (Exception ignored) { }
            if (x.level < 0) {
                String v = cache(c).getString(x.address, null);
                if (v != null) {
                    String[] p = v.split("\\|");
                    try { x.level = Integer.parseInt(p[0]); x.levelTs = Long.parseLong(p[1]); x.source = "last report"; } catch (RuntimeException ignored) { }
                }
            }
            out.add(x);
        }
        out.sort((a, b) -> a.connected != b.connected ? (a.connected ? -1 : 1) : a.name.compareToIgnoreCase(b.name));
        return out;
    }
}
