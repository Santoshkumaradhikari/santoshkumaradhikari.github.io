package np.com.santoshkumaradhikari.budbridge;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * Warns once when the left bud, right bud or case runs low, and again only after it has charged back up.
 * Readings from the public adverts come in 10 % steps, so the default line is 20 %.
 */
final class LowBattery {
    static final String CH_LOW = "low_battery";
    static final String PREF_ON = "low_batt_alert", PREF_PCT = "low_batt_pct";
    private static final int ID_BASE = 40;

    private LowBattery() {}

    static void channel(Context c) {
        NotificationChannel ch = new NotificationChannel(CH_LOW, "Low earbud battery", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("When the left or right earbud, or the case, is running low.");
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    static void check(Context c, SharedPreferences p, PodState s) {
        if (!p.getBoolean(PREF_ON, true) || !ReadingPolicy.trusted(s)) return;
        int line = p.getInt(PREF_PCT, 20);
        String name = s.displayName();
        // Buds only matter while worn; the case matters whenever it is known and not stale.
        part(c, p, "left", s.leftRecent ? PodState.UNKNOWN : s.left, s.leftCharging || s.leftInCase, s.leftInEar, line, name, "Left earbud", 0);
        part(c, p, "right", s.rightRecent ? PodState.UNKNOWN : s.right, s.rightCharging || s.rightInCase, s.rightInEar, line, name, "Right earbud", 1);
        part(c, p, "case", s.caseStale || s.caseRecent ? PodState.UNKNOWN : s.caseLevel, s.caseCharging, true, line, name, "Case", 2);
    }

    /** Pure decision, for tests: returns 1 = warn now, -1 = re-arm, 0 = nothing. */
    static int decide(boolean armed, int level, boolean charging, boolean relevant, int line) {
        if (level < 0 || level > 100) return 0;
        if (!armed) return (charging || level >= line + 10) ? -1 : 0;
        return (relevant && !charging && level <= line) ? 1 : 0;
    }

    private static void part(Context c, SharedPreferences p, String key, int level, boolean charging, boolean relevant,
                             int line, String name, String label, int n) {
        String k = "low_armed_" + key;
        int d = decide(p.getBoolean(k, true), level, charging, relevant, line);
        if (d == -1) { p.edit().putBoolean(k, true).apply(); return; }
        if (d != 1) return;
        p.edit().putBoolean(k, false).apply();
        PendingIntent open = PendingIntent.getActivity(c, 40 + n, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification nb = new Notification.Builder(c, CH_LOW)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(0xFFF04A23)
                .setContentTitle(label + " battery low: " + level + " %")
                .setContentText(n == 2 ? "Charge the " + name + " case soon." : "Put it back in the case to charge.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        try { c.getSystemService(NotificationManager.class).notify(ID_BASE + n, nb); } catch (SecurityException ignored) { }
    }
}
