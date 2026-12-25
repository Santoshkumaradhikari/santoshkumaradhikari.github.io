package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

/** Reads every battery value Android exposes to normal apps, with units normalised. */
public final class BatteryReader {
    public static final long NONE = Long.MIN_VALUE;
    // Android 14 constants (BatteryManager): system-only unless BATTERY_STATS is granted over ADB.
    static final int PROP_STATE_OF_HEALTH = 10;
    static final String EXTRA_CYCLE_COUNT = "android.os.extra.CYCLE_COUNT";

    public static final class Snap {
        public long ts, elapsed, uptime;
        public int level = -1, scale = 100, status, plugged, health, cycleCount = -1, sohPct = -1;
        public boolean present = true, screenOn, batteryLow;
        public double tempC = Double.NaN, voltageMv = Double.NaN;
        public long rawCurrent = NONE, rawCurrentAvg = NONE, counterUah = NONE, energyNwh = NONE;
        public long maxChargeCurrentUa = NONE, maxChargeVoltageUv = NONE, chargeTimeRemainingMs = -1;
        public double currentMa = Double.NaN; // normalised, + into battery
        public String technology = "";

        public boolean isPlugged() { return plugged != 0; }
        public boolean isCharging() { return status == BatteryManager.BATTERY_STATUS_CHARGING; }
        public boolean isFull() { return status == BatteryManager.BATTERY_STATUS_FULL; }
        public double powerW() { return ScientificMetrics.watts(currentMa,voltageMv); }
        public String plugLabel() { return plugName(plugged); }
    }

    public static String plugName(int p) {
        switch (p) {
            case BatteryManager.BATTERY_PLUGGED_AC: return "AC charger";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB port";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "Wireless";
            case 8: return "Dock";
            case 0: return "Unplugged";
            default: return "Other (" + p + ")";
        }
    }

    public static String healthName(int h) {
        switch (h) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Good";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Overheat";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Dead";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Over voltage";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "Failure";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Cold";
            default: return "Unknown";
        }
    }

    public static boolean healthFailed(int h) {
        return h == BatteryManager.BATTERY_HEALTH_DEAD || h == BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE
                || h == BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE || h == BatteryManager.BATTERY_HEALTH_OVERHEAT
                || h == BatteryManager.BATTERY_HEALTH_COLD;
    }

    public static Snap read(Context c, Calibrator cal) { return read(c,cal,true); }
    static Snap readView(Context c, Calibrator cal) { return read(c,cal,false); }
    private static Snap read(Context c, Calibrator cal, boolean learn) {
        Snap s = new Snap();
        s.ts = System.currentTimeMillis();
        s.elapsed = SystemClock.elapsedRealtime();
        s.uptime = SystemClock.uptimeMillis();
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null) {
            s.level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            s.scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (s.scale <= 0 || s.level < 0 || s.level > s.scale) s.level = -1;
            else if (s.scale != 100) s.level = Math.round(s.level * 100f / s.scale);
            s.status = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
            s.plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            s.health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0);
            s.present = i.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true);
            String tech = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
            s.technology = tech == null ? "" : tech;
            int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (t >= -400 && t <= 1000) s.tempC = t / 10.0; // range gate, not a safety threshold
            int v = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            if (v >= 1_000 && v <= 20_000) s.voltageMv = v; // documented millivolts; omit implausible values
            if (Build.VERSION.SDK_INT >= 28) s.batteryLow = i.getBooleanExtra(BatteryManager.EXTRA_BATTERY_LOW, false);
            int cyc = i.getIntExtra(EXTRA_CYCLE_COUNT, -1);
            if (cyc >= 0) s.cycleCount = cyc;
            // Not public API but present in the sticky intent on most phones.
            int mc = i.getIntExtra("max_charging_current", -1);
            if (mc > 0) s.maxChargeCurrentUa = mc;
            int mv = i.getIntExtra("max_charging_voltage", -1);
            if (mv > 0) s.maxChargeVoltageUv = mv;
        }
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            s.rawCurrent = prop(bm, BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            s.rawCurrentAvg = prop(bm, BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE);
            long cc = prop(bm, BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            if (cc >= 0 && cc <= 30_000_000L) s.counterUah = cc; // documented µAh; never rescale using charge %
            long en = prop(bm, BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER);
            if (en != NONE && en >= 0 && en <= 500_000_000_000L) s.energyNwh = en;
            if (Build.VERSION.SDK_INT >= 28) { try { s.chargeTimeRemainingMs = bm.computeChargeTimeRemaining(); } catch (RuntimeException ignored) { s.chargeTimeRemainingMs = -1; } }
            if (Build.VERSION.SDK_INT >= 34) {
                try {
                    int soh = bm.getIntProperty(PROP_STATE_OF_HEALTH);
                    if (soh > 0 && soh <= 100) s.sohPct = soh;
                } catch (RuntimeException ignored) { /* needs BATTERY_STATS */ }
            }
        }
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        s.screenOn = pm != null && pm.isInteractive();
        if (cal != null && s.rawCurrent != NONE && s.rawCurrent != 0) {
            boolean charging = s.isPlugged() && s.isCharging();
            if (learn) cal.observe(s.rawCurrent, charging, !s.isPlugged());
            s.currentMa = cal.toMilliAmps(s.rawCurrent, s.isPlugged(), charging);
        } else if (s.rawCurrent == 0 && s.present) {
            s.currentMa = 0;
        }
        if (!s.present) { s.currentMa = Double.NaN; s.counterUah = NONE; s.energyNwh = NONE; s.voltageMv = Double.NaN; s.tempC = Double.NaN; s.level = -1; }
        return s;
    }

    static long prop(BatteryManager bm, int id) {
        try {
            long v = bm.getLongProperty(id);
            if (v == Long.MIN_VALUE || v == Integer.MIN_VALUE) return NONE;
            return v;
        } catch (RuntimeException e) { return NONE; }
    }

    /** Design capacity from the system power profile, or -1. Hidden API; works on many phones. */
    private static volatile double designCache = Double.NaN;
    public static double designCapacityFromSystem(Context c) {
        if (!Double.isNaN(designCache)) return designCache;
        return designCache = readDesign(c);
    }
    private static double readDesign(Context c) {
        try {
            Class<?> pp = Class.forName("com.android.internal.os.PowerProfile");
            Object o = pp.getConstructor(Context.class).newInstance(c);
            double v = (double) pp.getMethod("getBatteryCapacity").invoke(o);
            return v > 0 ? v : -1;
        } catch (Throwable t) { return -1; }
    }
}
