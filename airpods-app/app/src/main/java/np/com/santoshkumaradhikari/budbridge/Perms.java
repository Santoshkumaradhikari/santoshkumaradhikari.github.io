package np.com.santoshkumaradhikari.budbridge;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

final class Perms {
    static boolean has(Context c, String p) { return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    static boolean canScan(Context c) {
        if (Build.VERSION.SDK_INT >= 31) return has(c, Manifest.permission.BLUETOOTH_SCAN);
        return has(c, Manifest.permission.ACCESS_FINE_LOCATION); // Android 10-11 need location to scan
    }

    static boolean canConnect(Context c) {
        return Build.VERSION.SDK_INT < 31 || has(c, Manifest.permission.BLUETOOTH_CONNECT);
    }

    /** The permissions the main features need, not yet granted. */
    static String[] missingCore(Context c) {
        List<String> l = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) {
            if (!has(c, Manifest.permission.BLUETOOTH_SCAN)) l.add(Manifest.permission.BLUETOOTH_SCAN);
            if (!has(c, Manifest.permission.BLUETOOTH_CONNECT)) l.add(Manifest.permission.BLUETOOTH_CONNECT);
        } else if (!has(c, Manifest.permission.ACCESS_FINE_LOCATION)) l.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (Build.VERSION.SDK_INT >= 33 && !has(c, Manifest.permission.POST_NOTIFICATIONS)) l.add(Manifest.permission.POST_NOTIFICATIONS);
        return l.toArray(new String[0]);
    }

    static String[] phone() {
        return new String[]{Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS};
    }

    static boolean hasPhone(Context c) {
        return has(c, Manifest.permission.READ_PHONE_STATE) && has(c, Manifest.permission.ANSWER_PHONE_CALLS);
    }

    private Perms() {}
}
