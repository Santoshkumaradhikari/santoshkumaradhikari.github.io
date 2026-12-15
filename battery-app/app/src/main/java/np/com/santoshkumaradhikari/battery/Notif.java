package np.com.santoshkumaradhikari.battery;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Build;

/** Notification channels, the live ongoing notification, its status-bar icon, and alerts. */
public final class Notif {
    public static final String CH_LIVE = "live", CH_ALERT = "alerts", CH_QUIET = "quiet", CH_REPORT = "reports", CH_CHARGE_SCREEN = "charge_screen";
    public static final int ID_LIVE = 1, ID_REPORT = 50, ID_CHARGE_SCREEN = 60;

    public static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH_LIVE, "Live battery stats", NotificationManager.IMPORTANCE_LOW));
        NotificationChannel a = new NotificationChannel(CH_ALERT, "Battery alarms", NotificationManager.IMPORTANCE_HIGH);
        a.enableVibration(true);
        nm.createNotificationChannel(a);
        NotificationChannel q = new NotificationChannel(CH_QUIET, "Battery alarms during quiet hours", NotificationManager.IMPORTANCE_LOW);
        q.setSound(null, null);
        nm.createNotificationChannel(q);
        nm.createNotificationChannel(new NotificationChannel(CH_REPORT, "Reports and summaries", NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_CHARGE_SCREEN, "Charging screen", NotificationManager.IMPORTANCE_HIGH));
    }

    static PendingIntent openApp(Context c, int tab) {
        Intent i = new Intent(c, MainActivity.class).putExtra("tab", tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 100 + tab, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Text drawn into the status-bar icon: the level, the temperature, or nothing (plain icon). */
    static Icon statusIcon(Context c, BatteryReader.Snap s, String mode) {
        if ("plain".equals(mode) || s.level < 0) return Icon.createWithResource(c, R.drawable.ic_stat_battery);
        String t = "temp".equals(mode) && !Double.isNaN(s.tempC) ? Math.round(s.tempC) + "°" : String.valueOf(s.level);
        int px = Math.round(24 * c.getResources().getDisplayMetrics().density);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        float size = px * (t.length() >= 3 ? 0.62f : 0.82f);
        p.setTextSize(size);
        while (p.measureText(t) > px && size > 4) { size -= 1; p.setTextSize(size); }
        Paint.FontMetrics fm = p.getFontMetrics();
        cv.drawText(t, px / 2f, px / 2f - (fm.ascent + fm.descent) / 2, p);
        return Icon.createWithBitmap(b);
    }

    public static Notification live(Context c, BatteryReader.Snap s, String line2) {
        Prefs p = new Prefs(c);
        String title;
        double w = s.powerW();
        if (s.isPlugged()) {
            title = s.level + "% · " + (s.isFull() ? "Full" : "Charging") + (Double.isNaN(w) ? "" : " · " + Stats.f1(Math.abs(w)) + " W " + CapacityModel.speedLabel(w));
        } else {
            title = s.level + "% · " + (Double.isNaN(s.currentMa) ? "Discharging" : Stats.f0(-s.currentMa) + " mA used");
        }
        String text = (Double.isNaN(s.currentMa) ? "" : Stats.f0(s.currentMa) + " mA · ") + Stats.f0(s.voltageMv) + " mV · " + Stats.f1(s.tempC) + " °C";
        Notification.Builder b = new Notification.Builder(c, CH_LIVE)
                .setSmallIcon(statusIcon(c, s, p.s(Prefs.ICON_MODE, "level")))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text + (line2 == null ? "" : "\n" + line2)))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(openApp(c, 0));
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    public static void alert(Context c, int id, String title, String text, boolean critical) {
        Prefs p = new Prefs(c);
        String ch = (p.inQuietHours() && !critical) ? CH_QUIET : CH_ALERT;
        post(c, id, ch, title, text, 1);
    }

    public static void report(Context c, int id, String title, String text, int tab) {
        post(c, id, CH_REPORT, title, text, tab);
    }

    static void post(Context c, int id, String ch, String title, String text, int tab) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 33 && !nm.areNotificationsEnabled()) return;
        Notification n = new Notification.Builder(c, ch)
                .setSmallIcon(R.drawable.ic_stat_battery)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(openApp(c, tab))
                .build();
        nm.notify(id, n);
    }
}
