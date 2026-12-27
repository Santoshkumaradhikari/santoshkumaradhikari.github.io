// Copied from browser-app/src/.../CrashLog.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Crash report kept on the phone only. If the browser closes because of an error, the error is written to
 * a small file; the next time the browser opens, it offers to copy the report so the person can send it
 * to the developer. Nothing is sent anywhere by the app. The report holds no web addresses or history,
 * only the error, the app and Android versions and the phone model.
 */
final class CrashLog {
    static final int MAX = 24000;                 // keep the file small
    static File file(Context c) { return new File(c.getFilesDir(), "crash.txt"); }

    static boolean installed;
    static synchronized void install(final Context app) {
        if (installed) return;
        if (!boot(app).getBoolean("sanitized_041",false)) {
            clear(app); new File(app.getFilesDir(),"crash-old.txt").delete();
            boot(app).edit().putBoolean("sanitized_041",true).commit();
        }
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread th, Throwable e) {
                try {
                    write(app, "CRASH in thread \"redacted\"\n" + safeThrowable(e));
                } catch (Throwable ignored) { }
                if (prev != null) prev.uncaughtException(th, e);
            }
        });
        installed = true;
    }

    /** Adds a line about a problem that did not close the app (for example the page engine restarting). */
    static void note(Context c, String what) {
        try { write(c, "NOTE: " + what + "\n"); } catch (Throwable ignored) { }
    }

    static String safeThrowable(Throwable e) {
        StringBuilder b = new StringBuilder();
        for (int cause=0; e!=null && cause<4; cause++, e=e.getCause()) {
            b.append(e.getClass().getName()).append('\n');
            StackTraceElement[] frames=e.getStackTrace();
            for(int i=0;i<Math.min(frames.length,18);i++){
                StackTraceElement f=frames[i];
                String name=f.getClassName()+"."+f.getMethodName();
                if(name.matches("[A-Za-z0-9_.$<>]+")) b.append("at ").append(name).append(":").append(f.getLineNumber()).append('\n');
            }
        }
        return b.toString();
    }

    static synchronized void write(Context c, String body) throws Exception {
        File f = file(c);
        String old = "";
        if (f.exists()) try { old = read(f); } catch (Exception ignored) { }
        String head = "---- " + new java.util.Date() + " · Nepal Browser " + GeckoBrowserActivity.VERSION
                + " · Android API " + Build.VERSION.SDK_INT + " · " + Build.MANUFACTURER + " " + Build.MODEL + "\n";
        String all = old + head + body + "\n";
        if (all.length() > MAX) all = all.substring(all.length() - MAX);
        FileOutputStream o = new FileOutputStream(f);
        try { o.write(all.getBytes("UTF-8")); } finally { o.close(); }
    }

    /** The saved report, or null when there is none (or it only has notes). */
    static String report(Context c) {
        File f = file(c);
        if (!f.exists()) return null;
        try {
            String t = read(f);
            return t.contains("CRASH") ? t : null;
        } catch (Exception e) { return null; }
    }

    static void clear(Context c) { file(c).delete(); }

    /**
     * The report to offer when the app opens, or null. It is offered only once (Later = do not ask again for
     * this crash; a new crash asks again). A crash from an older version is put aside, because updating the app
     * was the fix; it stays in crash-old.txt on the phone.
     */
    static String fresh(Context c, String version) {
        String r = report(c);
        if (r == null) return null;
        try {
            int i = r.lastIndexOf("CRASH in thread");
            int h = i < 0 ? -1 : r.lastIndexOf("---- ", i);
            int e = h < 0 ? -1 : r.indexOf('\n', h);
            String head = h < 0 ? "" : r.substring(h, e < 0 ? i : e);
            if (head.length() > 0 && !head.contains(" " + version + " · Android")) {
                File old = new File(c.getFilesDir(), "crash-old.txt");
                old.delete();
                if (!file(c).renameTo(old)) clear(c);
                return null;
            }
            if (boot(c).getInt("shown_len", -1) == r.length()) return null;
        } catch (Throwable ignored) { }
        return r;
    }

    /** The report was shown: do not show the same one again by itself. */
    static void shown(Context c, String r) {
        try { boot(c).edit().putInt("shown_len", r == null ? -1 : r.length()).apply(); } catch (Throwable ignored) { }
    }

    /** The important lines of the last crash: what went wrong and where in our code (for a screenshot). */
    static String summary(String report) {
        if (report == null) return "";
        int i = report.lastIndexOf("CRASH in thread");
        int h = i < 0 ? -1 : report.lastIndexOf("---- ", i);
        String block = i < 0 ? report : report.substring(i);
        StringBuilder b = new StringBuilder();
        if (h >= 0) { int e = report.indexOf('\n', h); b.append(report.substring(h + 5, e < 0 ? i : e).trim()).append('\n'); }
        int ours = 0, lines = 0;
        for (String l : block.split("\n")) {
            String t = l.trim();
            if (t.length() == 0) continue;
            boolean head = !t.startsWith("at ") && !t.startsWith("...");
            boolean mine = t.contains("santoshkumaradhikari");
            if (head || (mine && ours < 6) || lines < 3) {
                b.append(t.length() > 160 ? t.substring(0, 160) : t).append('\n');
                if (mine) ours++;
                if (++lines > 24) break;
            }
        }
        return b.toString().trim();
    }

    static String read(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int r;
            while ((r = in.read(b)) > 0) bo.write(b, 0, r);
            return new String(bo.toByteArray(), "UTF-8");
        } finally { in.close(); }
    }

    // ---------------- safe start ----------------
    // If the app closed during its last start (before it was on screen for 2 seconds), the next start is a
    // "safe start": the crash report is offered first and optional start-up work is skipped, so the app can open.

    static android.content.SharedPreferences boot(Context c) { return c.getSharedPreferences("crashlog", 0); }

    /** Call first in onCreate. Returns true when the previous start did not finish. */
    static boolean starting(Context c) {
        try {
            android.content.SharedPreferences p = boot(c);
            boolean bad = p.getBoolean("starting", false);
            p.edit().putBoolean("starting", true).commit();
            return bad;
        } catch (Throwable e) { return false; }
    }

    /** Call when the app has been on screen for a moment: this start worked. */
    static void started(Context c) {
        try { boot(c).edit().putBoolean("starting", false).apply(); } catch (Throwable ignored) { }
    }
}
