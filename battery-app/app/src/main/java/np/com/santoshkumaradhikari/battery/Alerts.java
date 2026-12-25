package np.com.santoshkumaradhikari.battery;

import android.content.Context;

/**
 * Alarms 31–37 and the drain anomaly alert (26). Each alarm fires once when its threshold is
 * crossed and re-arms only after the value moves back past a small margin (hysteresis), so a
 * reading hovering at the line does not spam.
 */
public final class Alerts {
    static final int ID_FULL = 10, ID_CUSTOM = 11, ID_LOW = 12, ID_HOT = 13, ID_COLD = 14, ID_HEALTH = 15, ID_ANOMALY = 16;

    public static void check(Context c, BatteryReader.Snap s) {
        Prefs p = new Prefs(c);
        if (s.level < 0 || !s.present) return;
        // 31 full charge
        latch(c, p, "l_full", p.b(Prefs.A_FULL, true) && s.isPlugged() && (s.isFull() || s.level >= 100),
                !s.isPlugged() || s.level < 97, ID_FULL, "Battery full", "Android reports full or 100 %.", false);
        // 32 custom level while charging
        int cl = p.i(Prefs.A_CUSTOM_LVL, 80);
        latch(c, p, "l_custom", p.b(Prefs.A_CUSTOM, true) && s.isPlugged() && s.level >= cl,
                !s.isPlugged() || s.level < cl - 3, ID_CUSTOM, "Reached " + cl + " %", "Battery is at " + s.level + " %. Unplug now to stop at " + cl + " %.", false);
        // 33 low
        int ll = p.i(Prefs.A_LOW_LVL, 15);
        latch(c, p, "l_low", p.b(Prefs.A_LOW, true) && !s.isPlugged() && s.level <= ll,
                s.isPlugged() || s.level > ll + 3, ID_LOW, "Battery low: " + s.level + " %", "Plug in soon.", s.level <= 5);
        if (!Double.isNaN(s.tempC)) {
            // 34 high temperature
            int hot = p.i(Prefs.A_HOT_C, 42);
            latch(c, p, "l_hot", p.b(Prefs.A_HOT, true) && s.tempC >= hot, s.tempC < hot - 2, ID_HOT,
                    "High temperature alert: " + Stats.f1(s.tempC) + " °C", "Reached your " + hot + " °C alert setting. Follow your phone maker’s guidance and any Android warning.", false);
            // 35 low temperature
            int cold = p.i(Prefs.A_COLD_C, 5);
            latch(c, p, "l_cold", p.b(Prefs.A_COLD, true) && s.tempC <= cold, s.tempC > cold + 2, ID_COLD,
                    "Low temperature alert: " + Stats.f1(s.tempC) + " °C", "Reached your " + cold + " °C alert setting. Follow your phone maker’s charging guidance.", false);
        }
        // 36 health failure: Android's health flag, or measured health below the user's threshold
        boolean failFlag = BatteryReader.healthFailed(s.health);
        latch(c, p, "l_healthflag", p.b(Prefs.A_HEALTH, true) && failFlag, !failFlag, ID_HEALTH,
                "Android battery condition: " + BatteryReader.healthName(s.health), "Android reports a battery problem (" + BatteryReader.healthName(s.health) + ").", true);
    }

    /** Called after a new capacity measurement. */
    public static void checkMeasuredHealth(Context c, Stats.Health h) {
        Prefs p = new Prefs(c);
        int th = p.i(Prefs.A_HEALTH_PCT, 80);
        boolean bad = !Double.isNaN(h.healthPct) && CapacityModel.VERIFIED.equals(h.cap.confidence) && h.healthPct < th;
        latch(c, p, "l_healthpct", p.b(Prefs.A_HEALTH, true) && bad, !bad, ID_HEALTH + 100,
                "Capacity ratio estimate " + Stats.f0(h.healthPct) + " %",
                "Estimated capacity " + Stats.f0(h.cap.capacityMah) + " mAh of " + h.design + " mAh design (" + h.cap.confidence + "). Below your " + th + " % alarm.", false);
    }

    /** 26: screen-off drain far above this phone's usual rate. Uses fuel-gauge counter or current. */
    public static void checkAnomaly(Context c, double screenOffMa) {
        Prefs p = new Prefs(c);
        if (Double.isNaN(screenOffMa) || screenOffMa <= 0) return;
        float base = p.f(Prefs.BASE_IDLE_MA, -1);
        long now = System.currentTimeMillis();
        if (base > 0 && p.b(Prefs.ANOMALY, true) && screenOffMa > Math.max(2.5 * base, base + 60)
                && now - p.l("anomaly_ts", 0) > 3 * Stats.HOUR) {
            p.put("anomaly_ts", now);
            BatteryReader.Snap ls = MonitorService.last;
            Db.get(c).addEvent(ls == null ? -1 : ls.level, ls == null ? 0 : ls.plugged, Db.E_ALARM, "Unusual drain with screen off");
            Notif.alert(c, ID_ANOMALY, "Unusual drain with screen off",
                    Stats.f0(screenOffMa) + " mA over the last 30 min vs your usual " + Stats.f0(base) + " mA. An app may be keeping the phone awake — see Usage.", false);
        }
        // learn the baseline slowly (EMA), ignoring spikes
        if (base <= 0) p.put(Prefs.BASE_IDLE_MA, (float) screenOffMa);
        else if (screenOffMa < 2 * base) p.put(Prefs.BASE_IDLE_MA, (float) (base * 0.9 + screenOffMa * 0.1));
    }

    static void latch(Context c, Prefs p, String key, boolean fire, boolean rearm, int id, String title, String text, boolean critical) {
        boolean armed = p.b(key, true);
        if (fire && armed) {
            Notif.alert(c, id, title, text, critical); p.put(key, false);
            BatteryReader.Snap s = MonitorService.last;
            Db.get(c).addEvent(s == null ? -1 : s.level, s == null ? 0 : s.plugged, Db.E_ALARM, title);
        }
        else if (!armed && rearm) p.put(key, true);
    }
}
