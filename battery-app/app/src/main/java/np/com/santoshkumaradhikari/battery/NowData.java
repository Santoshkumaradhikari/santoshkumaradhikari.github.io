package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.os.PowerManager;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything the Now screen shows, read and worked out before any view is touched, so it can happen away from the
 * drawing thread. The reading is new every time. The history behind it (database and usage queries) is worked out
 * again after 20 seconds, or at once when the charger, the charging state or the level changes.
 */
final class NowData {
    static final long HISTORY_MS = 20_000;

    BatteryReader.Snap s;
    Calibrator cal;
    boolean saver;
    long now, historyFull = -1;
    History h;

    static final class History {
        long at, elapsed;
        int plugged, status, level;
        CapacityModel.Result cap;
        double capacity;
        Stats.Rates rates;
        Stats.Run run;
        Stats.Window win;
        int target;
        ScientificMetrics.Estimate toTarget, toFull;
        List<Db.Sample> day;
        List<Views.Lane> lanes;
        double[] ma, temp;
        long[] times;

        boolean stillGood(BatteryReader.Snap s, long now, long elapsedNow) {
            return s.plugged == plugged && s.status == status && s.level == level
                    && now >= at && elapsedNow >= elapsed && elapsedNow - elapsed < HISTORY_MS;
        }
    }

    static NowData load(Context c, Prefs prefs, NowData before) {
        NowData d = new NowData();
        d.s = Widgets.snap(c);
        d.cal = Calibrator.load(prefs.s(Prefs.CAL, null));
        PowerManager pm = c.getSystemService(PowerManager.class);
        d.saver = pm != null && pm.isPowerSaveMode();
        d.now = System.currentTimeMillis();
        d.historyFull = d.s.isCharging() ? ForecastHistory.cachedFull(d.s) : -1;
        d.h = before != null && before.h != null && before.h.stillGood(d.s, d.now, android.os.SystemClock.elapsedRealtime())
                ? before.h : history(c, prefs, d.s, d.now);
        return d;
    }

    private static History history(Context c, Prefs prefs, BatteryReader.Snap s, long now) {
        History h = new History();
        h.at = now; h.elapsed = android.os.SystemClock.elapsedRealtime();
        h.plugged = s.plugged; h.status = s.status; h.level = s.level;
        h.cap = Stats.capacity(c);
        h.capacity = !Double.isNaN(h.cap.capacityMah) ? h.cap.capacityMah : prefs.designMah(c);
        boolean plugged = s.isPlugged(), charging = s.isCharging() && plugged;
        if (!plugged) h.rates = Stats.rates(c);

        // one query covers every part of the screen: the run since plugging in or out, the day and the last two hours
        long start = (plugged ? prefs.l("plug_ts", now - 12 * Stats.HOUR) : prefs.l(Prefs.LAST_UNPLUG_TS, now - Stats.DAY)) - 60_000;
        long earliest = now - 3 * Stats.DAY;
        long from = charging ? earliest : Math.max(earliest, Math.min(start, now - Stats.DAY));
        List<Db.Sample> all = Db.get(c).samples(from, Long.MAX_VALUE);
        h.run = Stats.run(since(all, start), plugged, start, h.capacity);
        if (!plugged) h.win = Stats.sinceUnplug(c, s, h.capacity);

        h.target = Math.max(1, Math.min(100, prefs.i(Prefs.A_CUSTOM_LVL, 80)));
        if (charging) {
            List<ScientificMetrics.Edge> edges = new ArrayList<>();
            for (Db.Sample x : all) if (x.elapsed > 0 && x.ts <= now)
                edges.add(new ScientificMetrics.Edge(x.ts, x.elapsed, x.level, x.plugged, x.status == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                        || (x.status == android.os.BatteryManager.BATTERY_STATUS_FULL && x.level == 100), x.screen, x.temp));
            h.toTarget = ScientificMetrics.curve(edges, s.level, h.target, s.plugged, s.screenOn, s.tempC);
            h.toFull = ScientificMetrics.curve(edges, s.level, 100, s.plugged, s.screenOn, s.tempC);
        }

        h.day = new ArrayList<>(since(all, now - Stats.DAY));
        h.lanes = MainActivity.lanes(c, h.day, now - Stats.DAY, now);
        List<Db.Sample> two = since(all, now - 2 * Stats.HOUR);
        int n = two.size();
        h.ma = new double[n]; h.temp = new double[n]; h.times = new long[n];
        for (int i = 0; i < n; i++) { Db.Sample x = two.get(i); h.times[i] = x.ts; h.ma[i] = x.ma; h.temp[i] = x.temp; }
        return h;
    }

    /** Samples are in time order. */
    static List<Db.Sample> since(List<Db.Sample> all, long from) {
        int i = 0;
        while (i < all.size() && all.get(i).ts < from) i++;
        return all.subList(i, all.size());
    }
}
