package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import java.util.Calendar;
import java.util.List;

/** Unplug summary (13), overnight drain report (25) and the weekly summary text (38). */
public final class Reports {

    public static void unplugSummary(Context c, Db.Session d) {
        StringBuilder b = new StringBuilder();
        b.append(d.startLevel).append(" → ").append(d.endLevel).append(" % in ").append(Stats.dur(d.endTs - d.startTs))
                .append(" · ").append(Stats.f0(d.mah)).append(" mAh in\n")
                .append("Peak charging power ").append(Stats.f1(d.peakPowerMw / 1000)).append(" W, mean ").append(Stats.f1(d.avgPowerMw / 1000)).append(" W\n")
                .append("Peak temperature ").append(Stats.f1(d.peakTemp)).append(" °C");
        if(Double.isFinite(d.energyWh))b.append("\nObserved net energy: ").append(Stats.f2(d.energyWh)).append(" Wh (").append(Stats.f0(d.powerCoverage*100)).append("% power coverage)");
        if (!Double.isNaN(d.capCoulomb)) b.append("\nCapacity estimate for this session: ").append(Stats.f0(d.capCoulomb)).append(" mAh");
        Notif.report(c, Notif.ID_REPORT + 1, "Charge summary · " + (d.charger == null ? "" : d.charger), b.toString(), 3);
    }

    /** Posts last night's drain once, at the first sample after the night window ends. */
    public static void maybeOvernight(Context c, BatteryReader.Snap s) {
        Prefs p = new Prefs(c);
        if (!p.b(Prefs.OVERNIGHT, true)) return;
        Calendar now = Calendar.getInstance();
        int toH = p.i(Prefs.NIGHT_TO, 7);
        if (now.get(Calendar.HOUR_OF_DAY) < toH) return;
        int day = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
        if (p.i("overnight_day", 0) == day) return;
        p.put("overnight_day", day);
        CapacityModel.Result r = Stats.capacity(c);
        double cap = !Double.isNaN(r.capacityMah) ? r.capacityMah : p.designMah(c);
        Stats.Window w = Stats.lastNight(c, cap);
        if (w == null) return;
        Notif.report(c, Notif.ID_REPORT + 2, "Overnight: −" + (w.startLevel - w.endLevel) + " %", overnightText(w), 1);
    }

    public static String overnightText(Stats.Window w) {
        StringBuilder b = new StringBuilder();
        b.append(w.startLevel).append(" → ").append(w.endLevel).append(" % over ").append(Stats.dur(w.durationMs))
                .append(" (").append(Stats.f2(w.pctPerHour())).append(" %/h)");
        if (!Double.isNaN(w.mahUsed)) b.append("\n").append(Stats.f0(w.mahUsed)).append(" mAh, ").append(Stats.f0(w.avgMa())).append(" mA average (").append(w.mahSource).append(")");
        if (w.deepSleepMs >= 0) b.append("\nDeep sleep ").append(Stats.f0(100.0 * w.deepSleepMs / w.durationMs)).append(" %");
        b.append("\nScreen on ").append(Stats.dur(w.screenOnMs));
        return b.toString();
    }

    public static String weeklyText(Context c) {
        long now = System.currentTimeMillis(), from = now - 7 * Stats.DAY;
        List<Db.Session> ss = Db.get(c).sessions(null, from);
        int charges = 0; double mahIn = 0, peakT = -100; long chargeMs = 0;
        for (Db.Session s : ss) if (s.charge()) { charges++; if(Double.isFinite(s.mah))mahIn += s.mah; if(Double.isFinite(s.peakTemp))peakT = Math.max(peakT, s.peakTemp); chargeMs += s.endTs - s.startTs; }
        List<long[]> on = Stats.screenOnIntervals(c, from, now, null);
        long onMs = 0; for (long[] x : on) onMs += x[1] - x[0];
        Stats.Health h = Stats.health(c, MonitorService.last);
        Stats.Rates r = Stats.rates(c);
        StringBuilder b = new StringBuilder();
        b.append(charges).append(" charges, ").append(Stats.f0(mahIn)).append(" mAh in, ").append(Stats.dur(chargeMs)).append(" on charger\n");
        b.append("Screen on ").append(Stats.dur(onMs)).append(" (").append(Stats.dur(onMs / 7)).append("/day)\n");
        b.append("Drain: ").append(Stats.f1(r.onPctH)).append(" %/h screen on, ").append(Stats.f2(r.offPctH)).append(" %/h screen off\n");
        if (peakT > -100) b.append("Hottest while charging: ").append(Stats.f1(peakT)).append(" °C\n");
        b.append("Capacity: ").append(Stats.f0(h.cap.capacityMah)).append(" mAh (").append(h.cap.confidence).append(")");
        if (!Double.isNaN(h.healthPct)) b.append(", estimated capacity ratio ").append(Stats.f0(h.healthPct)).append(" %");
        return b.toString();
    }
}
