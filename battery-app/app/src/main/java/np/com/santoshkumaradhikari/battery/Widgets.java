package np.com.santoshkumaradhikari.battery;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

/**
 * Home-screen widgets (39). Five designs:
 * Small = battery ring (2×2), Stat = live strip (4×1), Detail = dashboard (4×2),
 * Health = health ring (2×2), History = 24-hour level chart (4×2).
 * The first three keep their old class names so widgets already on a home screen upgrade in place.
 */
public final class Widgets {
    public static class Small extends Base { }
    public static class Stat extends Base { }
    public static class Detail extends Base { }
    public static class Health extends Base { }
    public static class History extends Base { }

    public static class Base extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { MonitorService.start(c); histTs = 0; updateAll(c, snap(c)); }
        @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { histTs = 0; updateAll(c, snap(c)); }
    }

    static final Class<?>[] ALL = {Small.class, Stat.class, Detail.class, Health.class, History.class};
    private static long histTs;

    static BatteryReader.Snap snap(Context c) {
        BatteryReader.Snap s = MonitorService.last;
        return s != null && android.os.SystemClock.elapsedRealtime()>=s.elapsed && android.os.SystemClock.elapsedRealtime()-s.elapsed<=75_000 ? s : BatteryReader.read(c, Calibrator.load(new Prefs(c).s(Prefs.CAL, null)));
    }

    private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** Draws a custom view into a bitmap of the given size (pixels). */
    static Bitmap draw(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    /** "Full in 52m" / "About 4h 10m left" — the same estimate as the notification. */
    static String timeLine(Context c, BatteryReader.Snap s) {
        if (MonitorService.last == s && android.os.SystemClock.elapsedRealtime()-s.elapsed<=75_000 && MonitorService.lastLine2 != null) return MonitorService.lastLine2;
        Prefs p = new Prefs(c);
        CapacityModel.Result r = Stats.capacity(c);
        double cap = !Double.isNaN(r.capacityMah) ? r.capacityMah : p.designMah(c);
        if (s.isPlugged()) {
            if (s.isFull()) return "Full";
            if (!s.isCharging()) return "Plugged in · not charging";
            if (s.chargeTimeRemainingMs >= 60_000) return "About " + Stats.dur(s.chargeTimeRemainingMs) + " to full";
            long t = Calibrator.load(p.s(Prefs.CAL, null)).confident() ? CapacityModel.timeToFullMs(s.level, cap, s.currentMa) : -1;
            return t > 0 ? Stats.dur(t) + " at this rate" : "Charging";
        }
        if (!Double.isNaN(s.currentMa) && s.currentMa < -5 && cap > 0 && s.level >= 0 && Calibrator.load(p.s(Prefs.CAL, null)).confident()) return "About " + Stats.dur((long) (s.level / 100.0 * cap / -s.currentMa * Stats.HOUR)) + " left";
        return "On battery";
    }

    public static void updateAll(Context c, BatteryReader.Snap s) {
        try { update(c, s); } catch (RuntimeException e) { android.util.Log.w("battery", "widget update failed: " + e); }
    }

    private static void update(Context c, BatteryReader.Snap s) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        long now = System.currentTimeMillis();
        boolean chartDue = now - histTs > 120_000;
        for (int kind = 0; kind < ALL.length; kind++) {
            int[] ids = m.getAppWidgetIds(new ComponentName(c, ALL[kind]));
            if (ids.length == 0) continue;
            if (kind == 4) {
                if (!chartDue) continue; // the chart is redrawn at most every 2 minutes
                histTs = now;
                for (int id : ids) {
                    Bundle o = m.getAppWidgetOptions(id);
                    m.updateAppWidget(id, view(c, s, 4, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 170)));
                }
            } else m.updateAppWidget(ids, view(c, s, kind, 0, 0));
        }
    }

    /** Builds widget `kind` (index in ALL). wDp/hDp: the widget's size, used by the chart. */
    static RemoteViews view(Context c, BatteryReader.Snap s, int kind, int wDp, int hDp) {
        boolean plugged = s.isPlugged();
        String reading = s.level >= 0 ? s.level + "%" : "—";
        String state = plugged ? (s.isFull() ? "Full" : s.isCharging() ? "Charging" : "Plugged in") : "On battery";
        String cur = Double.isNaN(s.currentMa) ? "—" : (s.currentMa > 0 ? "+" : "") + Stats.f0(s.currentMa) + " mA";
        String temp = Double.isNaN(s.tempC) ? "—" : Stats.f1(s.tempC) + " °C";
        String volt = Double.isNaN(s.voltageMv) ? "—" : Stats.f0(s.voltageMv) + " mV";
        double w = s.powerW();
        String watts = Double.isNaN(w) ? "—" : (w > 0 ? "+" : "") + Stats.f1(w) + " W";
        String time = timeLine(c, s);
        String timeShort = time.replace("Full in ", "").replace("About ", "").replace(" left", "");
        int tempCol = Double.isNaN(s.tempC) ? Views.TEAL : s.tempC >= 40 ? Views.CORAL : s.tempC >= 35 ? Views.ORANGE : s.tempC < 10 ? Views.BLUE : Views.TEAL;
        switch (kind) {
            case 0: { // battery ring
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_small);
                Views.Ring r = new Views.Ring(c).style(0x33FFFFFF, 0xFFFFFFFF, 0xFFCBD5E1, false, 150)
                        .set(s.level, s.isCharging(), -1, reading, state.toUpperCase(java.util.Locale.ROOT), null);
                v.setImageViewBitmap(R.id.w_ring, draw(r, dp(c, 150), dp(c, 150)));
                v.setTextViewText(R.id.w_line1, time);
                v.setOnClickPendingIntent(R.id.w_root, Notif.openApp(c, 0));
                return v;
            }
            case 1: { // live strip
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_stats);
                v.setImageViewBitmap(R.id.w_ring, Notif.ring(c, s, true));
                v.setTextViewText(R.id.w_level, reading + " · " + state);
                String[] t = {(plugged ? "⚡ " : "↓ ") + cur, watts, "🌡 " + temp, "⏱ " + timeShort};
                int[] col = {0xFFFFFFFF, 0xFFFDE68A, 0xFFFFFFFF, 0xFFBFDBFE};
                int[] id = {R.id.w_c1, R.id.w_c2, R.id.w_c3, R.id.w_c4};
                for (int k = 0; k < 4; k++) { v.setTextViewText(id[k], t[k]); v.setTextColor(id[k], col[k]); }
                v.setOnClickPendingIntent(R.id.w_root, Notif.openApp(c, 0));
                return v;
            }
            case 2: { // dashboard
                Stats.Health h = Stats.health(c, s);
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_detail);
                v.setImageViewBitmap(R.id.w_ring, Notif.ring(c, s, true));
                v.setTextViewText(R.id.w_level, reading + " · " + state);
                v.setTextViewText(R.id.w_line1, time + " · " + s.plugLabel());
                v.setProgressBar(R.id.w_bar, 100, Math.max(0, s.level), false);
                String health = !Double.isNaN(h.healthPct) ? Stats.f0(h.healthPct) + "%" : h.sohPct > 0 ? h.sohPct + "%" : BatteryReader.healthName(s.health);
                String[][] t = {{cur, "Net current"}, {watts, "Net power"}, {timeShort, "Time estimate"},
                        {volt, "Voltage"}, {temp, "Temperature"}, {health, !Double.isNaN(h.healthPct) ? "Capacity / design" : h.sohPct > 0 ? "Android health" : "Android condition"}};
                int[] cols = {plugged ? Views.GREEN : Views.CORAL, Views.AMBER, Views.BLUE, Views.PURPLE, tempCol, Views.PINK};
                int[] vid = {R.id.w_v1, R.id.w_v2, R.id.w_v3, R.id.w_v4, R.id.w_v5, R.id.w_v6};
                int[] lid = {R.id.w_l1, R.id.w_l2, R.id.w_l3, R.id.w_l4, R.id.w_l5, R.id.w_l6};
                for (int k = 0; k < 6; k++) { v.setTextViewText(vid[k], t[k][0]); v.setTextColor(vid[k], cols[k]); v.setTextViewText(lid[k], t[k][1]); }
                v.setOnClickPendingIntent(R.id.w_root, Notif.openApp(c, 0));
                return v;
            }
            case 3: { // health
                Stats.Health h = Stats.health(c, s);
                double hp = !Double.isNaN(h.healthPct) ? h.healthPct : h.sohPct > 0 ? h.sohPct : Double.NaN;
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_health);
                Views.Ring r = new Views.Ring(c).style(0x33FFFFFF, 0xFFFFFFFF, 0xFFF5D0FE, false, 150).colors(Views.PINK, Views.PURPLE, Views.CYAN)
                        .set(Double.isNaN(hp) ? 0 : (int) Math.round(Math.min(100, hp)), false, -1, Double.isNaN(hp) ? "—" : Stats.f0(hp) + "%",
                                Double.isNaN(hp) ? "LEARNING" : !Double.isNaN(h.healthPct) ? "CAPACITY / DESIGN" : "ANDROID HEALTH", null);
                v.setImageViewBitmap(R.id.w_ring, draw(r, dp(c, 150), dp(c, 150)));
                v.setTextViewText(R.id.w_line1, !Double.isNaN(h.cap.capacityMah) ? Stats.f0(h.cap.capacityMah) + " of " + h.design + " mAh"
                        : h.design > 0 ? "Design " + h.design + " mAh" : "Battery health");
                String cyc = Double.isNaN(h.cycles) ? "" : Stats.f0(h.cycles) + " cycles" + (h.cyclesFromSystem ? "" : " (est.)");
                v.setTextViewText(R.id.w_line2, cyc + (cyc.isEmpty() ? "" : " · ") + h.cap.confidence);
                v.setOnClickPendingIntent(R.id.w_root, Notif.openApp(c, 2));
                return v;
            }
            default: { // 24-hour history
                long now = System.currentTimeMillis();
                List<Db.Sample> ss = Db.get(c).samples(now - Stats.DAY, Long.MAX_VALUE);
                long on = 0;
                for (long[] iv : Stats.screenOnIntervals(c, startOfDay(now), now, null)) on += iv[1] - iv[0];
                SpannableStringBuilder leg = new SpannableStringBuilder();
                legend(leg, "Charging", Views.GREEN); legend(leg, "Screen on", Views.BLUE); legend(leg, "Screen off", Views.PURPLE);
                leg.append(" · Screen today ").append(Stats.dur(on));
                int cw = dp(c, Math.max(200, wDp) - 24), ch = dp(c, Math.max(90, hDp - 24 - 40));
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_history);
                v.setImageViewBitmap(R.id.w_chart, draw(new Views.LevelBars(c, 0xFF94A3B8).set(ss, now - Stats.DAY, now, 36), cw, ch));
                v.setTextViewText(R.id.w_level, reading + " · " + state);
                v.setTextColor(R.id.w_level, plugged ? Views.GREEN : Views.levelColor(s.level));
                v.setTextViewText(R.id.w_line1, leg);
                v.setOnClickPendingIntent(R.id.w_root, Notif.openApp(c, 1));
                return v;
            }
        }
    }

    private static void legend(SpannableStringBuilder b, String name, int col) {
        if (b.length() > 0) b.append("  ");
        int a = b.length(); b.append("● "); b.setSpan(new ForegroundColorSpan(col), a, b.length(), 0);
        b.append(name);
    }

    private static long startOfDay(long t) {
        java.util.Calendar k = java.util.Calendar.getInstance(); k.setTimeInMillis(t);
        k.set(java.util.Calendar.HOUR_OF_DAY, 0); k.set(java.util.Calendar.MINUTE, 0); k.set(java.util.Calendar.SECOND, 0); k.set(java.util.Calendar.MILLISECOND, 0);
        return k.getTimeInMillis();
    }
}
