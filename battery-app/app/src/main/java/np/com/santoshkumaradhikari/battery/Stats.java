package np.com.santoshkumaradhikari.battery;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Process;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Everything the screens, notifications and widgets derive from the stored history. */
public final class Stats {
    static final long DAY = 86_400_000L, HOUR = 3_600_000L;

    // ---------- capacity / health ----------
    private static CapacityModel.Result capCache; private static long capVersion = -1;
    public static volatile long sessionsVersion;
    public static synchronized CapacityModel.Result capacity(Context c) {
        if (capCache != null && capVersion == sessionsVersion) return capCache;
        capCache = computeCapacity(c); capVersion = sessionsVersion;
        return capCache;
    }

    static final String METHOD_START = "capacity_method_20261225_start";

    static CapacityModel.Result computeCapacity(Context c) {
        List<CapacityModel.Point> pts = new ArrayList<>();
        long start = new Prefs(c).l(METHOD_START, Long.MAX_VALUE);
        for (Db.Session s : Db.get(c).sessions(null, start)) {
            if (!s.charge()) continue;
            if (!Double.isNaN(s.capCoulomb) || !Double.isNaN(s.capCounter)) pts.add(new CapacityModel.Point(s.capCoulomb, s.capCounter, s.span));
        }
        return CapacityModel.combine(pts);
    }

    public static final class Health {
        public CapacityModel.Result cap; public int design; public boolean designFromSystem;
        public double healthPct = Double.NaN, cycles = Double.NaN, hotFraction = Double.NaN;
        public boolean cyclesFromSystem; public int score = -1, sohPct = -1;
    }

    public static Health health(Context c, BatteryReader.Snap snap) {
        Prefs p = new Prefs(c);
        Health h = new Health();
        h.cap = capacity(c);
        h.design = p.designMah(c);
        h.designFromSystem = p.designFromSystem();
        h.healthPct = CapacityModel.healthPct(h.cap.capacityMah, h.design);
        h.sohPct = snap != null ? snap.sohPct : -1;
        if (snap != null && snap.cycleCount >= 0) { h.cycles = snap.cycleCount; h.cyclesFromSystem = true; }
        else {
            double capRef = !Double.isNaN(h.cap.capacityMah) ? h.cap.capacityMah : h.design;
            h.cycles = CapacityModel.cycles(p.f(Prefs.MAH_TOTAL, 0), capRef);
        }
        h.hotFraction = Db.get(c).hotFraction(System.currentTimeMillis() - 30 * DAY, 40);
        h.score = -1; // no device-independent health score
        return h;
    }

    // ---------- since last charge ----------
    public static final class Window {
        public long from, to, durationMs, screenOnMs, screenOffMs, deepSleepMs = -1;
        public double coverage;
        public int startLevel = -1, endLevel = -1;
        public double mahUsed = Double.NaN; public String mahSource = "";
        public double avgMa() { return durationMs > 0 && !Double.isNaN(mahUsed) ? mahUsed / (durationMs / (double) HOUR) : Double.NaN; }
        public double pctPerHour() { return durationMs > 0 && startLevel >= 0 && endLevel>=0 ? (startLevel - endLevel) / (durationMs / (double) HOUR) : Double.NaN; }
    }

    /** Discharge facts over [from, to] from samples and screen events. */
    public static Window window(Context c, long from, long to, double capacityMah) {
        Window w = new Window();
        w.from = from; w.to = to; w.durationMs = to - from;
        List<Db.Sample> ss = Db.get(c).samples(from, to);
        if (ss.isEmpty()) return w;
        Db.Sample a = ss.get(0), z = ss.get(ss.size() - 1);
        w.startLevel = a.level; w.endLevel = z.level;
        long covered=0;
        for(int k=1;k<ss.size();k++){Db.Sample p=ss.get(k-1),q=ss.get(k);long dt=q.ts-p.ts;if(dt>0&&dt<=SessionMeter.MAX_GAP_MS&&p.plugged==0&&q.plugged==0&&p.level>=0&&q.level>=0&&Math.abs(q.elapsed-p.elapsed-dt)<=2000)covered+=dt;}
        w.coverage=w.durationMs>0?Math.min(1,(double)covered/w.durationMs):0;
        if(w.coverage<.9||a.level<0||z.level<0){w.startLevel=-1;w.endLevel=-1;return w;}
        // deep sleep: elapsed (counts sleep) minus uptime (does not); same boot only
        long dEl = z.elapsed - a.elapsed, dUp = z.uptime - a.uptime, dTs = z.ts - a.ts;
        if (dEl > 0 && dUp >= 0 && Math.abs(dEl - dTs) < 120_000) w.deepSleepMs = Math.max(0, dEl - dUp);
        // charge used: fuel gauge counter if it moves, else integrated current, else % × capacity
        if (a.counterUah != BatteryReader.NONE && z.counterUah != BatteryReader.NONE && a.counterUah - z.counterUah > 0) {
            w.mahUsed = (a.counterUah - z.counterUah) / 1000.0; w.mahSource = "fuel gauge (charge counter)";
        } else if (capacityMah > 0 && w.startLevel > w.endLevel) {
            w.mahUsed = (w.startLevel - w.endLevel) / 100.0 * capacityMah; w.mahSource = "% drop × capacity";
        }
        // screen on/off
        List<long[]> ev = Db.get(c).screenEvents(from, to);
        long on = 0; long last = from; boolean state = !ev.isEmpty() && ev.get(0)[1] == 1;
        for (long[] e : ev) {
            if (e[0] > last && state) on += e[0] - last;
            last = Math.max(last, e[0]); state = e[1] == 1;
        }
        if (state) on += to - last;
        w.screenOnMs = Math.min(on, w.durationMs); w.screenOffMs = w.durationMs - w.screenOnMs;
        return w;
    }

    public static Window sinceUnplug(Context c, BatteryReader.Snap snap, double capacityMah) {
        Prefs p = new Prefs(c);
        long from = p.l(Prefs.LAST_UNPLUG_TS, 0);
        if (from <= 0 || snap.isPlugged()) return null;
        Window w = window(c, from, snap.ts, capacityMah);
        if (w.startLevel < 0) return null;
        return w; // preserve sampled endpoints; do not mix a fresh level with old counter delta
    }

    // ---------- history averages (item 30) ----------
    public static final class Rates { public double onPctH = Double.NaN, offPctH = Double.NaN, onShare = Double.NaN; public long onMs, offMs; }

    /** Average %/hour while unplugged, split by screen on/off, from the last 14 days of samples. */
    private static Rates ratesCache; private static long ratesAt;
    public static synchronized Rates rates(Context c) {
        long now = System.currentTimeMillis();
        if (ratesCache != null && now - ratesAt < 10 * 60_000) return ratesCache;
        ratesCache = computeRates(c); ratesAt = now;
        return ratesCache;
    }

    static Rates computeRates(Context c) {
        Rates r = new Rates();
        List<Db.Sample> ss = Db.get(c).samples(System.currentTimeMillis() - 14 * DAY, Long.MAX_VALUE);
        double onDrop = 0, offDrop = 0;
        for (int i = 1; i < ss.size(); i++) {
            Db.Sample a = ss.get(i - 1), b = ss.get(i);
            if (a.plugged != 0 || b.plugged != 0) continue;
            long dt = b.ts - a.ts;
            if (dt <= 0 || dt > SessionMeter.MAX_GAP_MS || a.level<0 || b.level<0 || a.screen!=b.screen || Math.abs((b.elapsed-a.elapsed)-dt)>2000) continue;
            int drop = a.level - b.level;
            if (drop < 0) continue;
            if (a.screen) { r.onMs += dt; onDrop += drop; } else { r.offMs += dt; offDrop += drop; }
        }
        if (r.onMs > HOUR) r.onPctH = onDrop / (r.onMs / (double) HOUR);
        if (r.offMs > 2 * HOUR) r.offPctH = offDrop / (r.offMs / (double) HOUR);
        if (r.onMs + r.offMs > 0) r.onShare = r.onMs / (double) (r.onMs + r.offMs);
        return r;
    }

    /** Hours left from history at the user's usual on/off mix, or NaN. */
    public static double hoursLeftFromHistory(Rates r, int level) {
        if (level<0 || level>100 || !Double.isFinite(r.onPctH) || !Double.isFinite(r.offPctH)) return Double.NaN;
        double rate = r.onShare * r.onPctH + (1 - r.onShare) * r.offPctH;
        return rate > 0.05 ? level / rate : Double.NaN;
    }

    // ---------- overnight (item 25) ----------
    public static Window lastNight(Context c, double capacityMah) {
        Prefs p = new Prefs(c);
        int fromH = p.i(Prefs.NIGHT_FROM, 0), toH = p.i(Prefs.NIGHT_TO, 7);
        Calendar end = Calendar.getInstance();
        if (end.get(Calendar.HOUR_OF_DAY) < toH) end.add(Calendar.DAY_OF_YEAR, -1);
        end.set(Calendar.HOUR_OF_DAY, toH); end.set(Calendar.MINUTE, 0); end.set(Calendar.SECOND, 0); end.set(Calendar.MILLISECOND, 0);
        Calendar start = (Calendar) end.clone();
        start.set(Calendar.HOUR_OF_DAY, fromH);
        if (fromH >= toH) start.add(Calendar.DAY_OF_YEAR, -1);
        long f = start.getTimeInMillis(), t = end.getTimeInMillis();
        // only if unplugged all night
        for (Db.Sample s : Db.get(c).samples(f, t)) if (s.plugged != 0) return null;
        Window w = window(c, f, t, capacityMah);
        return w.startLevel < 0 ? null : w;
    }

    // ---------- usage access ----------
    public static boolean hasUsageAccess(Context c) {
        AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int mode = Build.VERSION.SDK_INT >= 29
                ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    // ---------- screen time (items 19, 20, 23) ----------
    /** Screen-on intervals [start,end] in [from,to]; from Android's usage events when allowed, else own log. */
    public static List<long[]> screenOnIntervals(Context c, long from, long to, boolean[] fromSystem) {
        List<long[]> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 28 && hasUsageAccess(c)) {
            UsageStatsManager um = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = um.queryEvents(from - DAY, to);
            UsageEvents.Event e = new UsageEvents.Event();
            long onAt = -1; boolean any = false;
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.SCREEN_INTERACTIVE) { onAt = e.getTimeStamp(); any = true; }
                else if (e.getEventType() == UsageEvents.Event.SCREEN_NON_INTERACTIVE && onAt >= 0) {
                    addClipped(out, onAt, e.getTimeStamp(), from, to); onAt = -1; any = true;
                }
            }
            if (onAt >= 0) addClipped(out, onAt, to, from, to);
            if (any) { if (fromSystem != null) fromSystem[0] = true; return out; }
        }
        if (fromSystem != null) fromSystem[0] = false;
        List<long[]> ev = Db.get(c).screenEvents(from, to);
        long onAt = -1;
        for (long[] e : ev) {
            if (e[1] == 1 && onAt < 0) onAt = e[0];
            else if (e[1] == 0 && onAt >= 0) { addClipped(out, onAt, e[0], from, to); onAt = -1; }
        }
        if (onAt >= 0) addClipped(out, onAt, Math.min(to, System.currentTimeMillis()), from, to);
        return out;
    }

    static void addClipped(List<long[]> out, long a, long b, long from, long to) {
        a = Math.max(a, from); b = Math.min(b, to);
        if (b > a) out.add(new long[]{a, b});
    }

    /** Minutes of screen-on per bucket. */
    public static double[] bucketMinutes(List<long[]> iv, long from, long bucketMs, int n) {
        double[] m = new double[n];
        for (long[] x : iv) {
            for (int i = 0; i < n; i++) {
                long bs = from + i * bucketMs, be = bs + bucketMs;
                long o = Math.min(be, x[1]) - Math.max(bs, x[0]);
                if (o > 0) m[i] += o / 60_000.0;
            }
        }
        return m;
    }

    public static long startOfDay(long t) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    // ---------- per-app (item 18) ----------
    public static final class AppUse { public String pkg, label; public long fgMs; public double mah = Double.NaN; }

    /**
     * Per-app foreground time since `from` (UsageStatsManager) and the whole-phone drain measured by
     * this app while each app was on screen. Android gives normal apps no per-app mAh; this is
     * measured phone drain during that app's screen time, not the app's own share.
     */
    public static List<AppUse> perApp(Context c, long from, long to) {
        List<AppUse> list = new ArrayList<>();
        if (!hasUsageAccess(c)) return list;
        UsageStatsManager um = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents ev = um.queryEvents(from, to);
        UsageEvents.Event e = new UsageEvents.Event();
        Map<String, Long> openAt = new HashMap<>();
        Map<String, List<long[]>> iv = new HashMap<>();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            int t = e.getEventType();
            String pk = e.getPackageName();
            if (t == 1) openAt.put(pk, e.getTimeStamp());              // ACTIVITY_RESUMED / MOVE_TO_FOREGROUND
            else if (t == 2 || t == 23) {                              // ACTIVITY_PAUSED / ACTIVITY_STOPPED
                Long a = openAt.remove(pk);
                if (a != null) iv.computeIfAbsent(pk, k -> new ArrayList<>()).add(new long[]{a, e.getTimeStamp()});
            }
        }
        for (Map.Entry<String, Long> o : openAt.entrySet())
            iv.computeIfAbsent(o.getKey(), k -> new ArrayList<>()).add(new long[]{o.getValue(), to});
        List<Db.Sample> ss = Db.get(c).samples(from, to);
        long methodStart=new Prefs(c).l(METHOD_START,Long.MAX_VALUE);
        PackageManager pm = c.getPackageManager();
        for (Map.Entry<String, List<long[]>> en : iv.entrySet()) {
            AppUse u = new AppUse();
            u.pkg = en.getKey();
            try {
                ApplicationInfo ai = pm.getApplicationInfo(u.pkg, 0);
                u.label = pm.getApplicationLabel(ai).toString();
            } catch (PackageManager.NameNotFoundException x) { u.label = u.pkg; }
            double mah = 0; long covered = 0;
            for (long[] x : en.getValue()) {
                u.fgMs += x[1] - x[0];
                for (int i = 1; i < ss.size(); i++) {
                    Db.Sample a = ss.get(i - 1), b = ss.get(i);
                    if (a.plugged != 0 || b.plugged != 0 || !Double.isFinite(a.ma) || !Double.isFinite(b.ma)) continue;
                    long dt = b.ts - a.ts;
                    if (a.ts<methodStart) continue;
                    if (dt <= 0 || dt > SessionMeter.MAX_GAP_MS || Math.abs((b.elapsed-a.elapsed)-dt)>2000) continue;
                    long o = Math.min(b.ts, x[1]) - Math.max(a.ts, x[0]);
                    if (o <= 0) continue;
                    mah += Math.max(0, -(a.ma + b.ma) / 2) * o / (double) HOUR;
                    covered += o;
                }
            }
            if (covered >= u.fgMs*.9 && covered > 60_000) u.mah = mah;
            if (u.fgMs >= 30_000) list.add(u);
        }
        Collections.sort(list, (x, y) -> Long.compare(y.fgMs, x.fgMs));
        return list;
    }

    // ---------- formatting ----------
    public static String dur(long ms) {
        if (ms < 0) return "—";
        long m = ms / 60_000, h = m / 60, d = h / 24;
        if (d > 0) return d + "d " + (h % 24) + "h";
        if (h > 0) return h + "h " + (m % 60) + "m";
        return m + "m";
    }
    public static String f0(double v) { return !Double.isFinite(v) ? "—" : String.format(Locale.US, "%.0f", v); }
    public static String f1(double v) { return !Double.isFinite(v) ? "—" : String.format(Locale.US, "%.1f", v); }
    public static String f2(double v) { return !Double.isFinite(v) ? "—" : String.format(Locale.US, "%.2f", v); }

    // ---------- one charge or discharge run, split by screen state ----------
    public static final class Run {
        public long startTs, endTs, onMs, offMs; public int startLevel = -1, endLevel = -1;
        public double onPct, offPct, onMah, offMah; public boolean fromCounter = true;
        public long ms() { return endTs - startTs; }
        public int pct() { return endLevel - startLevel; }
        public double mah() { return onMah + offMah; }
        public static double perH(double v, long ms) { return ms < 60_000 ? Double.NaN : v / (ms / (double) HOUR); }
    }

    /** Samples since `from` that share the current plug state. mAh from the fuel gauge where it exists, else % × capacity. */
    public static Run run(List<Db.Sample> all, boolean charging, long from, double capacityMah) {
        Run r = new Run();
        int start = all.size();
        for (int i = all.size() - 1; i >= 0; i--) {
            Db.Sample x = all.get(i);
            if (x.ts < from || (x.plugged > 0) != charging) break;
            start = i;
        }
        if (start >= all.size()) return r;
        Db.Sample a0 = all.get(start), last = all.get(all.size() - 1);
        r.startTs = a0.ts; r.endTs = last.ts; r.startLevel = a0.level; r.endLevel = last.level;
        double[] onC = new double[1], offC = new double[1], onP = new double[1], offP = new double[1];
        boolean counter = true;
        for (int i = start + 1; i < all.size(); i++) {
            Db.Sample p = all.get(i - 1), q = all.get(i);
            long dt = q.ts - p.ts;
            if (dt <= 0 || dt > SessionMeter.MAX_GAP_MS || p.level<0 || q.level<0 || p.screen!=q.screen || Math.abs((q.elapsed-p.elapsed)-dt)>2000) continue;
            double dl = (q.level - p.level) * (charging ? 1 : -1);
            double dp = capacityMah > 0 ? dl / 100.0 * capacityMah : Double.NaN, dc = Double.NaN;
            if (p.counterUah != BatteryReader.NONE && q.counterUah != BatteryReader.NONE) dc = (q.counterUah - p.counterUah) / 1000.0 * (charging ? 1 : -1);
            else counter = false;
            if (p.screen) { r.onMs += dt; r.onPct += dl; onC[0] += dc; onP[0] += dp; } else { r.offMs += dt; r.offPct += dl; offC[0] += dc; offP[0] += dp; }
        }
        // trust the fuel gauge only when it actually moves with the level (some phones report a frozen value)
        double tc = onC[0] + offC[0], tp = onP[0] + offP[0];
        if (counter && !Double.isNaN(tc) && (Double.isNaN(tp) || Math.abs(tp) < 1 || Math.abs(tc) >= 0.5 * Math.abs(tp))) { r.onMah = onC[0]; r.offMah = offC[0]; r.fromCounter = true; }
        else { r.onMah = onP[0]; r.offMah = offP[0]; r.fromCounter = false; }
        return r;
    }
}
