package np.com.santoshkumaradhikari.battery;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

/** Weekly summary notification (38) and restart after boot / app update. */
public final class Weekly extends BroadcastReceiver {
    static final String ACTION = "np.com.santoshkumaradhikari.battery.WEEKLY";

    public static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, Weekly.class).setAction(ACTION), PendingIntent.FLAG_IMMUTABLE);
        Calendar k = Calendar.getInstance();
        k.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY); k.set(Calendar.HOUR_OF_DAY, 19); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= System.currentTimeMillis()) k.add(Calendar.WEEK_OF_YEAR, 1);
        am.set(AlarmManager.RTC, k.getTimeInMillis(), pi); // one local-time event: DST can change a week's duration
    }

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (ACTION.equals(a)) {
            if (new Prefs(c).b(Prefs.WEEKLY, true)) Notif.report(c, Notif.ID_REPORT + 3, "Your battery week", Reports.weeklyText(c), 1);
            schedule(c);
        } else if (Intent.ACTION_TIMEZONE_CHANGED.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a)) {
            schedule(c);
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            Notif.channels(c);
            MonitorService.start(c);
            schedule(c);
        }
    }
}
