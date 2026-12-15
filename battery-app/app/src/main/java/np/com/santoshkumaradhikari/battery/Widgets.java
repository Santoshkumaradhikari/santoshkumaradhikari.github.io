package np.com.santoshkumaradhikari.battery;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen widgets (39): small (level), stats (level + current + temp), detail (all live values + health). */
public final class Widgets {
    public static class Small extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { MonitorService.start(c); updateAll(c, snap(c)); }
    }
    public static class Stat extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { MonitorService.start(c); updateAll(c, snap(c)); }
    }
    public static class Detail extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { MonitorService.start(c); updateAll(c, snap(c)); }
    }

    static BatteryReader.Snap snap(Context c) {
        BatteryReader.Snap s = MonitorService.last;
        return s != null ? s : BatteryReader.read(c, Calibrator.load(new Prefs(c).s(Prefs.CAL, null)));
    }

    public static void updateAll(Context c, BatteryReader.Snap s) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        String state = s.isPlugged() ? (s.isFull() ? "Full" : "Charging") : "On battery";
        String cur = Double.isNaN(s.currentMa) ? "— mA" : Stats.f0(s.currentMa) + " mA";
        String temp = Stats.f1(s.tempC) + " °C";
        double w = s.powerW();

        int[] ids = m.getAppWidgetIds(new ComponentName(c, Small.class));
        if (ids.length > 0) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_small);
            v.setTextViewText(R.id.w_level, s.level + "%");
            v.setTextViewText(R.id.w_state, s.isPlugged() ? "⚡" : "");
            v.setProgressBar(R.id.w_bar, 100, Math.max(0, s.level), false);
            v.setOnClickPendingIntent(R.id.w_root, open);
            m.updateAppWidget(ids, v);
        }
        ids = m.getAppWidgetIds(new ComponentName(c, Stat.class));
        if (ids.length > 0) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_stats);
            v.setTextViewText(R.id.w_level, s.level + "%");
            v.setTextViewText(R.id.w_line1, cur + (Double.isNaN(w) ? "" : " · " + Stats.f1(Math.abs(w)) + " W"));
            v.setTextViewText(R.id.w_line2, temp + " · " + state);
            v.setOnClickPendingIntent(R.id.w_root, open);
            m.updateAppWidget(ids, v);
        }
        ids = m.getAppWidgetIds(new ComponentName(c, Detail.class));
        if (ids.length > 0) {
            Stats.Health h = Stats.health(c, s);
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_detail);
            v.setTextViewText(R.id.w_level, s.level + "%");
            v.setTextViewText(R.id.w_line1, state + " · " + cur + (Double.isNaN(w) ? "" : " · " + Stats.f1(Math.abs(w)) + " W"));
            v.setTextViewText(R.id.w_line2, Stats.f0(s.voltageMv) + " mV · " + temp + " · " + BatteryReader.healthName(s.health));
            v.setTextViewText(R.id.w_line3, "Capacity " + Stats.f0(h.cap.capacityMah) + " mAh (" + h.cap.confidence + ")"
                    + (Double.isNaN(h.healthPct) ? "" : " · Health " + Stats.f0(h.healthPct) + " %"));
            v.setProgressBar(R.id.w_bar, 100, Math.max(0, s.level), false);
            v.setOnClickPendingIntent(R.id.w_root, open);
            m.updateAppWidget(ids, v);
        }
    }
}
