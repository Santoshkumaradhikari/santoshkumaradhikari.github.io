package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.UUID;

/** All settings and small persistent state in one place. */
public final class Prefs {
    public final SharedPreferences p;
    public Prefs(Context c) { p = c.getSharedPreferences("battery", Context.MODE_PRIVATE); }

    public boolean b(String k, boolean d) { return p.getBoolean(k, d); }
    public int i(String k, int d) { return p.getInt(k, d); }
    public long l(String k, long d) { return p.getLong(k, d); }
    public String s(String k, String d) { return p.getString(k, d); }
    public float f(String k, float d) { return p.getFloat(k, d); }
    public void put(String k, Object v) {
        SharedPreferences.Editor e = p.edit();
        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Float) e.putFloat(k, (Float) v);
        else if (v == null) e.remove(k);
        else e.putString(k, v.toString());
        e.apply();
    }

    // keys and defaults
    public static final String THEME = "theme";             // system | light | dark | amoled
    public static final String DESIGN_MAH = "design_mah";   // user override, 0 = use system
    public static final String CHARGER = "charger_label";   // label of the charger/cable in use
    public static final String A_FULL = "a_full", A_CUSTOM = "a_custom", A_CUSTOM_LVL = "a_custom_lvl",
            A_LOW = "a_low", A_LOW_LVL = "a_low_lvl", A_HOT = "a_hot", A_HOT_C = "a_hot_c", A_COLD = "a_cold",
            A_COLD_C = "a_cold_c", A_HEALTH = "a_health", A_HEALTH_PCT = "a_health_pct", QUIET = "quiet",
            QUIET_FROM = "quiet_from", QUIET_TO = "quiet_to", WEEKLY = "weekly", ANOMALY = "anomaly",
            OVERNIGHT = "overnight", NIGHT_FROM = "night_from", NIGHT_TO = "night_to", UNPLUG_SUMMARY = "unplug_summary",
            ICON_MODE = "icon_mode", OVERLAY = "overlay", CHARGE_SCREEN = "charge_screen", CHARGE_SCREEN_ON_OFF = "aod_on_off", CHARGE_SCREEN_KEEP = "aod_keep", WAKE_CHARGING = "wake_charging",
            CAL = "calibrator", METER = "meter", METER_START_ELAPSED = "meter_el", METER_START_UPTIME = "meter_up",
            METER_SCREEN_ON = "meter_son", METER_SCREEN_OFF = "meter_soff", METER_PLUG = "meter_plug",
            LAST_UNPLUG_TS = "last_unplug", LAST_UNPLUG_LEVEL = "last_unplug_lvl", MAH_TOTAL = "mah_total",
            BASE_IDLE_MA = "base_idle_ma", USE_ROOT = "use_root";

    public int designMah(Context c) {
        int u = i(DESIGN_MAH, 0);
        if (u > 0) return u;
        double sys = BatteryReader.designCapacityFromSystem(c);
        return sys > 0 ? (int) Math.round(sys) : 0;
    }

    /** True when the design capacity comes from the system profile, not the user. */
    public boolean designFromSystem() { return i(DESIGN_MAH, 0) <= 0; }

    public String deviceId() {
        String id = s("device_id", null);
        if (id == null) { id = UUID.randomUUID().toString(); put("device_id", id); }
        return id;
    }

    public String deviceName() { return s("device_name", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL); }

    public boolean inQuietHours() {
        if (!b(QUIET, false)) return false;
        int from = i(QUIET_FROM, 22), to = i(QUIET_TO, 7);
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return from <= to ? (h >= from && h < to) : (h >= from || h < to);
    }
}
