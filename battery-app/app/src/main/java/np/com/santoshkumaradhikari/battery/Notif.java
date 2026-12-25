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

    /** The app's icon colour: emerald, as in the launcher icon. */
    static final int BRAND = 0xFF05704F;

    static final String A_TOGGLE_CS = "np.com.santoshkumaradhikari.battery.TOGGLE_CHARGING_SCREEN";

    /** Small ring gauge with the level in the middle, drawn for the notification. */
    static Bitmap ring(Context c, BatteryReader.Snap s) {
        return ring(c, s, (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES);
    }

    /** As above; night = draw for a dark background (white text, light track). */
    static Bitmap ring(Context c, BatteryReader.Snap s, boolean night) {
        int px = Math.round(60 * c.getResources().getDisplayMetrics().density);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float sw = px * 0.10f, r = px / 2f - sw / 2f - 1;
        android.graphics.RectF o = new android.graphics.RectF(px / 2f - r, px / 2f - r, px / 2f + r, px / 2f + r);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(night ? 0x33FFFFFF : 0x22000000);
        cv.drawArc(o, 135, 270, false, p);
        int col = s.isPlugged() ? Views.GREEN : Views.levelColor(s.level);
        int col2 = s.isPlugged() ? Views.TEAL : Views.alpha(col, 0xAA);
        p.setColor(0xFFFFFFFF);
        p.setShader(new android.graphics.SweepGradient(px / 2f, px / 2f, new int[]{col2, col, col2}, new float[]{0f, 0.75f, 1f}));
        android.graphics.Matrix m = new android.graphics.Matrix(); m.setRotate(135, px / 2f, px / 2f); p.getShader().setLocalMatrix(m);
        cv.drawArc(o, 135, Math.max(2, 270f * Math.max(0, s.level) / 100f), false, p);
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(night ? 0xFFFFFFFF : 0xFF111827);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(px * (s.level >= 100 ? 0.27f : 0.33f));
        Paint.FontMetrics fm = p.getFontMetrics();
        cv.drawText(s.level + "%", px / 2f, px / 2f - (fm.ascent + fm.descent) / 2, p);
        if (s.isPlugged()) {
            p.setColor(Views.GREEN); p.setTextSize(px * 0.20f); p.setTypeface(Typeface.DEFAULT);
            cv.drawText("⚡", px / 2f, px * 0.95f, p);
        }
        return b;
    }

    private static String plugShort(BatteryReader.Snap s) {
        String l = s.plugLabel();
        return l.replace(" charger", "").replace("charger", "").trim();
    }

    public static Notification live(Context c, BatteryReader.Snap s, String line2) {
        Prefs p = new Prefs(c);
        double w = s.powerW();
        boolean plugged = s.isPlugged();
        String state = plugged ? (s.isFull() ? "Full" : s.isCharging() ? "Charging" : "Plugged in") : "On battery";
        String title = (s.level < 0 ? "—" : s.level + "%") + " · " + state + (!Double.isNaN(w) ? " · " + Stats.f1(w) + " W net" : "");
        String cur = Double.isNaN(s.currentMa) ? "—" : Stats.f0(s.currentMa) + " mA";
        String temp = Double.isNaN(s.tempC) ? "—" : Stats.f1(s.tempC) + " °C";
        String volt = Double.isNaN(s.voltageMv) ? "—" : Stats.f0(s.voltageMv) + " mV";
        // line2 from the service: "Full in 52m" or "About 4h left at this rate"
        String time = line2 == null ? null : line2.replace("Full in ", "").replace("About ", "").replace(" left at this rate", "");
        String sub = (line2 != null ? line2 + " · " : "") + cur + " · " + temp;
        String plain = cur + " · " + volt + " · " + temp;

        CapacityModel.Result cap = Stats.capacity(c);
        int design = p.designMah(c);
        double health = CapacityModel.healthPct(cap.capacityMah, design);
        String healthTxt = !Double.isNaN(health) ? Stats.f0(health) + "%" : s.sohPct > 0 ? s.sohPct + "%" : BatteryReader.healthName(s.health);
        int tempCol = Double.isNaN(s.tempC) ? Views.TEAL : s.tempC >= 40 ? Views.CORAL : s.tempC >= 35 ? Views.ORANGE : s.tempC < 10 ? Views.BLUE : Views.TEAL;

        android.widget.RemoteViews small = new android.widget.RemoteViews(c.getPackageName(), R.layout.notif_small);
        android.widget.RemoteViews big = new android.widget.RemoteViews(c.getPackageName(), R.layout.notif_big);
        Bitmap rb = ring(c, s);
        for (android.widget.RemoteViews v : new android.widget.RemoteViews[]{small, big}) {
            v.setImageViewBitmap(R.id.n_ring, rb);
            v.setTextViewText(R.id.n_title, title);
            v.setTextViewText(R.id.n_sub, sub);
        }
        big.setProgressBar(R.id.n_bar, 100, Math.max(0, s.level), false);
        String[][] t = {
                {cur, "Net current"},
                {Double.isNaN(w) ? "—" : Stats.f1(w) + " W", "Net battery power"},
                {time != null ? time : s.isFull() ? "Full" : "—", plugged ? "Est. to full" : "Est. left"},
                {volt, "Voltage"},
                {temp, "Temperature"},
                {plugged ? plugShort(s) : healthTxt, plugged ? "Source (device)" : !Double.isNaN(health) ? "Capacity ratio (est.)" : "Android condition"}};
        int[] cols = {plugged ? Views.GREEN : Views.CORAL, Views.AMBER, Views.BLUE, Views.PURPLE, tempCol, plugged ? Views.CYAN : Views.PINK};
        int[] vid = {R.id.n_v1, R.id.n_v2, R.id.n_v3, R.id.n_v4, R.id.n_v5, R.id.n_v6};
        int[] tid = {R.id.n_t1, R.id.n_t2, R.id.n_t3, R.id.n_t4, R.id.n_t5, R.id.n_t6};
        int[] lid = {R.id.n_l1, R.id.n_l2, R.id.n_l3, R.id.n_l4, R.id.n_l5, R.id.n_l6};
        for (int k = 0; k < 6; k++) {
            big.setTextViewText(vid[k], t[k][0]); big.setTextColor(vid[k], cols[k]); big.setTextViewText(lid[k], t[k][1]);
            // Each tile takes a soft tint of its own colour (rounded corners kept).
            if (Build.VERSION.SDK_INT >= 31)
                big.setColorStateList(tid[k], "setBackgroundTintList", android.content.res.ColorStateList.valueOf(Views.alpha(cols[k], 0x42)));
        }
        StringBuilder foot = new StringBuilder();
        if (plugged) foot.append(!Double.isNaN(health)?"Capacity ratio estimate ":"Android condition ").append(healthTxt);
        if (s.cycleCount >= 0) foot.append(foot.length() > 0 ? " · " : "").append(s.cycleCount).append(" cycles");
        if (!Double.isNaN(cap.capacityMah)) foot.append(foot.length() > 0 ? " · " : "").append(Stats.f0(cap.capacityMah)).append(" mAh estimate (").append(cap.confidence).append(")");
        else if (design > 0) foot.append(foot.length() > 0 ? " · " : "").append(design).append(" mAh design");
        if (!s.technology.isEmpty()) foot.append(" · ").append(s.technology);
        big.setTextViewText(R.id.n_foot, foot.toString());

        boolean cs = p.b(Prefs.CHARGE_SCREEN, false);
        PendingIntent toggle = PendingIntent.getBroadcast(c, 9, new Intent(A_TOGGLE_CS).setPackage(c.getPackageName()),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(c, CH_LIVE)
                .setSmallIcon(statusIcon(c, s, p.s(Prefs.ICON_MODE, "level")))
                .setContentTitle(title)
                .setContentText(plain)
                .setCustomContentView(small)
                .setCustomBigContentView(big)
                .setStyle(new Notification.DecoratedCustomViewStyle())
                .setColor(plugged ? Views.GREEN : Views.levelColor(s.level))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(openApp(c, 0))
                .addAction(new Notification.Action.Builder(null, "Open", openApp(c, 0)).build())
                .addAction(new Notification.Action.Builder(null, cs ? "Charging screen: On" : "Charging screen: Off", toggle).build());
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    /** Button on the live notification: turn the lock-screen charging screen on or off. */
    public static final class Toggle extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Prefs p = new Prefs(c);
            boolean on = !p.b(Prefs.CHARGE_SCREEN, false);
            p.put(Prefs.CHARGE_SCREEN, on);
            ChargeTile.refresh(c);
            BatteryReader.Snap s = MonitorService.last != null ? MonitorService.last : Widgets.snap(c);
            if (s != null) c.getSystemService(NotificationManager.class).notify(ID_LIVE, live(c, s, MonitorService.lastLine2));
            android.widget.Toast.makeText(c, on ? "Charging screen on" : "Charging screen off", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    public static void alert(Context c, int id, String title, String text, boolean critical) {
        Prefs p = new Prefs(c);
        String ch = (p.inQuietHours() && !critical) ? CH_QUIET : CH_ALERT;
        post(c, id, ch, title, text, 2);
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
                .setColor(CH_REPORT.equals(ch) ? BRAND : Views.CORAL)
                .setContentIntent(openApp(c, tab))
                .build();
        nm.notify(id, n);
    }
}
