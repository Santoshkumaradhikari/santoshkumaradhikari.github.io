package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.content.pm.PackageManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Wakelocks (27), CPU per core (28), sensors (29). Android hides these from normal apps; this
 * class only uses what the phone actually allows and says which path the data came from:
 *   - plain app access (sysfs files that are still world-readable on some phones),
 *   - ADB-granted DUMP permission (dumpsys run as this app),
 *   - root (su), only when the user turns it on.
 */
public final class SysTools {

    public static final class Out { public String text = ""; public String source = ""; public boolean ok; }

    // ---------- 28: CPU ----------
    public static final class Core { public int id; public long curKhz = -1, maxKhz = -1, minKhz = -1; public boolean online = true; }

    public static List<Core> cores() {
        List<Core> out = new ArrayList<>();
        int n = Runtime.getRuntime().availableProcessors();
        File[] dirs = new File("/sys/devices/system/cpu").listFiles((d, name) -> name.matches("cpu\\d+"));
        if (dirs != null && dirs.length > n) n = dirs.length;
        for (int i = 0; i < n; i++) {
            Core c = new Core(); c.id = i;
            String base = "/sys/devices/system/cpu/cpu" + i + "/";
            c.curKhz = readLong(base + "cpufreq/scaling_cur_freq");
            c.maxKhz = readLong(base + "cpufreq/cpuinfo_max_freq");
            c.minKhz = readLong(base + "cpufreq/cpuinfo_min_freq");
            long on = readLong(base + "online");
            if (on == 0) c.online = false;
            out.add(c);
        }
        return out;
    }

    /** Per-core busy % from two /proc/stat reads 1 s apart; app access (blocked since Android 8) or root. */
    public static Out cpuUsage(boolean root) {
        Out o = new Out();
        String a = root ? su("cat /proc/stat") : readFile("/proc/stat");
        if (a == null || !a.contains("cpu")) {
            o.text = "Per-core usage % is not readable: Android 8+ blocks /proc/stat for apps" + (root ? ", and root access failed." : ". Turn on root mode if the phone is rooted.");
            return o;
        }
        try { Thread.sleep(1000); } catch (InterruptedException ignored) { }
        String b = root ? su("cat /proc/stat") : readFile("/proc/stat");
        if (b == null) return o;
        StringBuilder sb = new StringBuilder();
        String[] la = a.split("\n"), lb = b.split("\n");
        for (int i = 0; i < Math.min(la.length, lb.length); i++) {
            if (!la[i].startsWith("cpu")) continue;
            long[] x = nums(la[i]), y = nums(lb[i]);
            if (x.length < 4 || y.length < 4) continue;
            long tx = 0, ty = 0; for (long v : x) tx += v; for (long v : y) ty += v;
            long idle = (y[3] + (y.length > 4 ? y[4] : 0)) - (x[3] + (x.length > 4 ? x[4] : 0));
            long tot = ty - tx;
            if (tot <= 0) continue;
            sb.append(la[i].split("\\s+")[0]).append(": ").append(Math.round(100.0 * (tot - idle) / tot)).append(" %\n");
        }
        o.ok = sb.length() > 0; o.text = sb.toString(); o.source = root ? "root (/proc/stat)" : "/proc/stat";
        return o;
    }

    static long[] nums(String line) {
        String[] p = line.trim().split("\\s+");
        long[] r = new long[Math.max(0, p.length - 1)];
        for (int i = 1; i < p.length; i++) { try { r[i - 1] = Long.parseLong(p[i]); } catch (NumberFormatException e) { r[i - 1] = 0; } }
        return r;
    }

    // ---------- 27: wakelocks ----------
    public static Out wakelocks(Context c, boolean root) {
        Out o = new Out();
        String bs = null; String src = null;
        if (hasDump(c)) { bs = exec("dumpsys batterystats"); src = "dumpsys (DUMP permission granted over ADB)"; }
        if ((bs == null || !bs.contains("wake lock")) && root) { bs = su("dumpsys batterystats"); src = "root (dumpsys batterystats)"; }
        StringBuilder sb = new StringBuilder();
        if (bs != null && bs.contains("ake lock")) {
            sb.append(section(bs, "All kernel wake locks:", 25, "Kernel"));
            sb.append(section(bs, "All partial wake locks:", 25, "App (partial)"));
        }
        if (root) {
            String ws = su("cat /sys/kernel/debug/wakeup_sources 2>/dev/null || cat /d/wakeup_sources");
            if (ws != null && ws.contains("active_count")) { sb.append("\nKernel wakeup sources (total time, top 20):\n").append(topWakeupSources(ws, 20)); src = (src == null ? "" : src + " + ") + "root (wakeup_sources)"; }
        }
        if (sb.length() == 0) {
            o.text = "Android does not let normal apps read wakelocks.\n\nTo enable:\n• Over ADB (no root), run both:\n  adb shell pm grant " + c.getPackageName() + " android.permission.DUMP\n  adb shell pm grant " + c.getPackageName() + " android.permission.PACKAGE_USAGE_STATS\n• Rooted phone: turn on Root mode in Settings.";
            return o;
        }
        o.ok = true; o.text = sb.toString(); o.source = src;
        return o;
    }

    static String section(String all, String header, int max, String label) {
        int i = all.indexOf(header);
        if (i < 0) return "";
        StringBuilder sb = new StringBuilder("\n" + label + " wakelocks since last charge:\n");
        String[] lines = all.substring(i + header.length()).split("\n");
        int n = 0;
        for (String l : lines) {
            if (l.trim().isEmpty()) { if (n > 0) break; else continue; }
            if (!l.startsWith("  ")) break;
            sb.append(l.trim().replace("Kernel Wake lock ", "").replace("Wake lock ", "")).append('\n');
            if (++n >= max) break;
        }
        return n == 0 ? "" : sb.toString();
    }

    static String topWakeupSources(String ws, int max) {
        List<String[]> rows = new ArrayList<>();
        for (String l : ws.split("\n")) {
            String[] p = l.trim().split("\\s+");
            if (p.length >= 7 && !p[0].equals("name")) rows.add(p);
        }
        rows.sort((a, b) -> Long.compare(parse(b[6]), parse(a[6]))); // total_time column
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(max, rows.size()); i++)
            sb.append(rows.get(i)[0]).append(": ").append(Stats.dur(parse(rows.get(i)[6]))).append(" (").append(rows.get(i)[1]).append("×)\n");
        return sb.toString();
    }

    static long parse(String s) { try { return Long.parseLong(s); } catch (NumberFormatException e) { return 0; } }

    // ---------- 29: sensors ----------
    public static Out sensors(Context c, boolean root) {
        Out o = new Out();
        String s = null;
        if (hasDump(c)) { s = exec("dumpsys sensorservice"); o.source = "dumpsys (DUMP permission granted over ADB)"; }
        if ((s == null || !s.contains("ensor")) && root) { s = su("dumpsys sensorservice"); o.source = "root (dumpsys sensorservice)"; }
        if (s == null || !s.contains("ensor")) {
            o.text = "Android has no API for which app uses which sensor.\n\nTo enable:\n• Over ADB: adb shell pm grant " + c.getPackageName() + " android.permission.DUMP\n• Rooted phone: turn on Root mode.";
            return o;
        }
        StringBuilder sb = new StringBuilder();
        boolean in = false; int n = 0;
        for (String l : s.split("\n")) {
            String t = l.trim();
            if (t.startsWith("Active sensors:") || t.contains("active connections") || t.startsWith("Connection Number")) in = true;
            else if (t.startsWith("Previous Registrations") || t.startsWith("Socket Buffer")) in = t.startsWith("Previous Registrations");
            if (in && !t.isEmpty()) { sb.append(t).append('\n'); if (++n > 60) break; }
        }
        o.ok = true; o.text = sb.length() > 0 ? sb.toString() : "No active sensor connections right now.";
        return o;
    }

    // ---------- helpers ----------
    public static boolean hasDump(Context c) {
        return c.checkSelfPermission("android.permission.DUMP") == PackageManager.PERMISSION_GRANTED;
    }
    public static boolean hasBatteryStats(Context c) {
        return c.checkSelfPermission("android.permission.BATTERY_STATS") == PackageManager.PERMISSION_GRANTED;
    }

    static String su(String cmd) { return exec("su", "-c", cmd); }
    static String exec(String cmd) { return exec("sh", "-c", cmd); }

    static String exec(String... cmd) {
        try {
            java.lang.Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String l; int n = 0;
                while ((l = r.readLine()) != null && n++ < 20000) sb.append(l).append('\n');
            }
            if (!p.waitFor(15, TimeUnit.SECONDS)) p.destroy();
            String s = sb.toString();
            String head = s.substring(0, Math.min(400, s.length())).toLowerCase(java.util.Locale.US);
            if (s.isEmpty() || head.contains("permission denial") || head.contains("not found") || head.contains("permission denied")) return null;
            return s;
        } catch (Exception e) { return null; }
    }

    static long readLong(String path) {
        String s = readFile(path);
        if (s == null) return -1;
        try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return -1; }
    }

    static String readFile(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            return sb.toString();
        } catch (Exception e) { return null; }
    }
}
