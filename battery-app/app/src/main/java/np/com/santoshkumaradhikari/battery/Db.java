package np.com.santoshkumaradhikari.battery;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/** Local history. Nothing leaves the phone unless the user exports it. */
public final class Db extends SQLiteOpenHelper {
    private static Db inst;
    public static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }
    private Db(Context c) { super(c, "battery.db", null, 3); }

    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE samples(ts INTEGER, elapsed INTEGER, uptime INTEGER, level INTEGER, current_ma REAL," +
                " voltage_mv REAL, temp_c REAL, plugged INTEGER, status INTEGER, screen INTEGER, counter_uah INTEGER)");
        d.execSQL("CREATE INDEX samples_ts ON samples(ts)");
        d.execSQL("CREATE TABLE sessions(id INTEGER PRIMARY KEY AUTOINCREMENT, device TEXT, kind TEXT, start_ts INTEGER," +
                " end_ts INTEGER, start_level INTEGER, end_level INTEGER, plug INTEGER, charger TEXT, mah REAL," +
                " cap_coulomb REAL, cap_counter REAL, span INTEGER, avg_power_mw REAL, peak_power_mw REAL, peak_temp REAL," +
                " avg_temp REAL, avg_current REAL, screen_on_ms INTEGER, screen_off_ms INTEGER, deep_sleep_ms INTEGER," +
                " score INTEGER, wear REAL, coverage REAL, energy_wh REAL, power_coverage REAL, temp_coverage REAL)");
        d.execSQL("CREATE TABLE screen(ts INTEGER, on_ INTEGER)");
        d.execSQL("CREATE TABLE benchmarks(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, charger TEXT, plug INTEGER," +
                " level INTEGER, avg_ma REAL, avg_mw REAL, peak_mw REAL, avg_temp REAL, seconds INTEGER)");
        events(d);
    }
    @Override public void onUpgrade(SQLiteDatabase d, int o, int n) { if (o < 2) events(d); if(o<3){d.execSQL("ALTER TABLE sessions ADD COLUMN energy_wh REAL");d.execSQL("ALTER TABLE sessions ADD COLUMN power_coverage REAL");d.execSQL("ALTER TABLE sessions ADD COLUMN temp_coverage REAL");} }
    @Override public void onOpen(SQLiteDatabase d) { super.onOpen(d); }
    private static void events(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS events(ts INTEGER, level INTEGER, plugged INTEGER, kind TEXT, detail TEXT)");
        d.execSQL("CREATE INDEX IF NOT EXISTS events_ts ON events(ts)");
    }

    // ---------- device log: charger, screen, level, alarms, doze, battery saver ----------
    public static final String E_LEVEL = "level", E_PLUG = "plug", E_UNPLUG = "unplug", E_SCREEN_ON = "screen_on",
            E_SCREEN_OFF = "screen_off", E_ALARM = "alarm", E_DOZE_ON = "doze_on", E_DOZE_OFF = "doze_off",
            E_SAVER_ON = "saver_on", E_SAVER_OFF = "saver_off", E_FULL = "full";
    public static final class Event { public long ts; public int level, plugged; public String kind, detail; }

    public void addEvent(int level, int plugged, String kind, String detail) {
        ContentValues v = new ContentValues();
        v.put("ts", System.currentTimeMillis()); v.put("level", level); v.put("plugged", plugged); v.put("kind", kind); v.put("detail", detail);
        try { getWritableDatabase().insert("events", null, v); } catch (RuntimeException ignored) { }
    }

    /** Newest first. kinds = null for all. */
    public List<Event> events(long from, int limit, String... kinds) {
        List<Event> out = new ArrayList<>();
        StringBuilder w = new StringBuilder("ts>=?");
        List<String> a = new ArrayList<>(); a.add("" + from);
        if (kinds != null && kinds.length > 0) {
            w.append(" AND kind IN ("); for (int i = 0; i < kinds.length; i++) { w.append(i == 0 ? "?" : ",?"); a.add(kinds[i]); } w.append(")");
        }
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ts,level,plugged,kind,detail FROM events WHERE " + w + " ORDER BY ts DESC LIMIT " + limit, a.toArray(new String[0]))) {
            while (c.moveToNext()) {
                Event e = new Event(); e.ts = c.getLong(0); e.level = c.getInt(1); e.plugged = c.getInt(2); e.kind = c.getString(3); e.detail = c.getString(4);
                out.add(e);
            }
        }
        return out;
    }

    public static final class Sample {
        public long ts, elapsed, uptime, counterUah; public int level, plugged, status; public boolean screen;
        public double ma, mv, temp;
    }

    public void addSample(BatteryReader.Snap s) { addSample(s,false); }
    public void addSample(BatteryReader.Snap s,boolean calibrated) {
        ContentValues v = new ContentValues();
        v.put("ts", s.ts); v.put("elapsed", s.elapsed); v.put("uptime", s.uptime); v.put("level", s.level);
        v.put("current_ma", !calibrated || !Double.isFinite(s.currentMa) ? null : s.currentMa);
        v.put("voltage_mv", Double.isNaN(s.voltageMv) ? null : s.voltageMv);
        v.put("temp_c", Double.isNaN(s.tempC) ? null : s.tempC);
        v.put("plugged", s.plugged); v.put("status", s.status); v.put("screen", s.screenOn ? 1 : 0);
        v.put("counter_uah", s.counterUah == BatteryReader.NONE ? null : s.counterUah);
        getWritableDatabase().insert("samples", null, v);
    }

    public List<Sample> samples(long from, long to) {
        List<Sample> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ts,elapsed,uptime,level,current_ma,voltage_mv,temp_c,plugged,status,screen,counter_uah" +
                " FROM samples WHERE ts>=? AND ts<=? ORDER BY ts", new String[]{"" + from, "" + to})) {
            while (c.moveToNext()) {
                Sample s = new Sample();
                s.ts = c.getLong(0); s.elapsed = c.getLong(1); s.uptime = c.getLong(2); s.level = c.getInt(3);
                s.ma = c.isNull(4) ? Double.NaN : c.getDouble(4); s.mv = c.isNull(5) ? Double.NaN : c.getDouble(5);
                s.temp = c.isNull(6) ? Double.NaN : c.getDouble(6); s.plugged = c.getInt(7); s.status = c.getInt(8);
                s.screen = c.getInt(9) == 1; s.counterUah = c.isNull(10) ? BatteryReader.NONE : c.getLong(10);
                out.add(s);
            }
        }
        return out;
    }

    public void prune(long keepAfter) {
        getWritableDatabase().delete("samples", "ts<?", new String[]{"" + keepAfter});
        getWritableDatabase().delete("screen", "ts<?", new String[]{"" + keepAfter});
        getWritableDatabase().delete("events", "ts<?", new String[]{"" + keepAfter});
    }

    public void addScreen(long ts, boolean on) {
        ContentValues v = new ContentValues(); v.put("ts", ts); v.put("on_", on ? 1 : 0);
        getWritableDatabase().insert("screen", null, v);
    }

    /** [ts, on] pairs since from, plus the last state before from as the first entry. */
    public List<long[]> screenEvents(long from, long to) {
        List<long[]> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ts,on_ FROM screen WHERE ts<? ORDER BY ts DESC LIMIT 1", new String[]{"" + from})) {
            if (c.moveToNext()) out.add(new long[]{from, c.getLong(1)});
        }
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ts,on_ FROM screen WHERE ts>=? AND ts<=? ORDER BY ts", new String[]{"" + from, "" + to})) {
            while (c.moveToNext()) out.add(new long[]{c.getLong(0), c.getLong(1)});
        }
        return out;
    }

    public static final class Session {
        public long id, startTs, endTs, screenOnMs, screenOffMs, deepSleepMs;
        public String device, kind, charger;
        public int startLevel, endLevel, plug, span, score;
        public double energyWh=Double.NaN,powerCoverage=Double.NaN,tempCoverage=Double.NaN;
        public double mah, capCoulomb, capCounter, avgPowerMw, peakPowerMw, peakTemp, avgTemp, avgCurrent, wear, coverage;
        public boolean charge() { return "charge".equals(kind); }
    }

    public long addSession(Session s) {
        ContentValues v = new ContentValues();
        v.put("device", s.device); v.put("kind", s.kind); v.put("start_ts", s.startTs); v.put("end_ts", s.endTs);
        v.put("start_level", s.startLevel); v.put("end_level", s.endLevel); v.put("plug", s.plug); v.put("charger", s.charger);
        putD(v,"mah",s.mah); putD(v, "cap_coulomb", s.capCoulomb); putD(v, "cap_counter", s.capCounter); v.put("span", s.span);
        putD(v,"avg_power_mw",s.avgPowerMw); putD(v,"peak_power_mw",s.peakPowerMw); putD(v,"peak_temp",s.peakTemp);
        putD(v,"avg_temp",s.avgTemp); putD(v,"avg_current",s.avgCurrent); v.put("screen_on_ms", s.screenOnMs);
        v.put("screen_off_ms", s.screenOffMs); v.put("deep_sleep_ms", s.deepSleepMs); v.put("score", s.score);
        putD(v, "wear", s.wear); v.put("coverage", s.coverage); putD(v,"energy_wh",s.energyWh);putD(v,"power_coverage",s.powerCoverage);putD(v,"temp_coverage",s.tempCoverage);
        long id = getWritableDatabase().insert("sessions", null, v);
        Stats.sessionsVersion++;
        return id;
    }

    static void putD(ContentValues v, String k, double d) { if (!Double.isFinite(d)) v.putNull(k); else v.put(k, d); }

    /** Sessions of one device (null = this phone), oldest first. */
    public List<Session> sessions(String device, long since) {
        List<Session> out = new ArrayList<>();
        String where = device == null ? "device IS NULL" : "device=?";
        String[] args = device == null ? new String[]{"" + since} : new String[]{device, "" + since};
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,device,kind,start_ts,end_ts,start_level,end_level,plug,charger,mah," +
                "cap_coulomb,cap_counter,span,avg_power_mw,peak_power_mw,peak_temp,avg_temp,avg_current,screen_on_ms,screen_off_ms," +
                "deep_sleep_ms,score,wear,coverage,energy_wh,power_coverage,temp_coverage FROM sessions WHERE " + where + " AND start_ts>=? ORDER BY start_ts", args)) {
            while (c.moveToNext()) {
                Session s = new Session();
                s.id = c.getLong(0); s.device = c.getString(1); s.kind = c.getString(2); s.startTs = c.getLong(3); s.endTs = c.getLong(4);
                s.startLevel = c.getInt(5); s.endLevel = c.getInt(6); s.plug = c.getInt(7); s.charger = c.getString(8);
                s.mah = c.isNull(9)?Double.NaN:c.getDouble(9); s.capCoulomb = c.isNull(10) ? Double.NaN : c.getDouble(10);
                s.capCounter = c.isNull(11) ? Double.NaN : c.getDouble(11); s.span = c.getInt(12);
                s.avgPowerMw = cell(c,13); s.peakPowerMw=cell(c,14);s.peakTemp=cell(c,15);s.avgTemp=cell(c,16);
                s.avgCurrent = cell(c,17); s.screenOnMs = c.getLong(18); s.screenOffMs = c.getLong(19); s.deepSleepMs = c.getLong(20);
                s.score = c.getInt(21); s.wear = c.isNull(22) ? Double.NaN : c.getDouble(22); s.coverage = c.getDouble(23);s.energyWh=cell(c,24);s.powerCoverage=cell(c,25);s.tempCoverage=cell(c,26);
                out.add(s);
            }
        }
        return out;
    }

    private static double cell(Cursor c,int i){return c.isNull(i)?Double.NaN:c.getDouble(i);}
    public List<String> otherDevices() {
        List<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT DISTINCT device FROM sessions WHERE device IS NOT NULL", null)) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }

    public void deleteDevice(String device) { getWritableDatabase().delete("sessions", "device=?", new String[]{device}); Stats.sessionsVersion++; }

    public void addBenchmark(String charger, int plug, int level, double avgMa, double avgMw, double peakMw, double avgTemp, int seconds) {
        ContentValues v = new ContentValues();
        v.put("ts", System.currentTimeMillis()); v.put("charger", charger); v.put("plug", plug); v.put("level", level);
        v.put("avg_ma", avgMa); v.put("avg_mw", avgMw); v.put("peak_mw", peakMw); v.put("avg_temp", avgTemp); v.put("seconds", seconds);
        getWritableDatabase().insert("benchmarks", null, v);
    }

    public Cursor benchmarks() {
        return getReadableDatabase().rawQuery("SELECT ts,charger,plug,level,avg_ma,avg_mw,peak_mw,avg_temp,seconds FROM benchmarks ORDER BY ts DESC LIMIT 50", null);
    }

    /** Fraction of samples in the window at or above tempC (sample statistic, not a time fraction). */
    public double hotFraction(long since, double tempC) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*), SUM(CASE WHEN temp_c>=? THEN 1 ELSE 0 END) FROM samples WHERE ts>=? AND temp_c IS NOT NULL",
                new String[]{"" + tempC, "" + since})) {
            if (c.moveToNext() && c.getLong(0) > 50) return c.getDouble(1) / c.getLong(0);
        }
        return Double.NaN;
    }
}
