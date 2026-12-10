package np.com.santoshkumaradhikari.browser;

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

    static void install(final Context app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread th, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    write(app, "CRASH in thread \"" + th.getName() + "\"\n" + sw);
                } catch (Throwable ignored) { }
                if (prev != null) prev.uncaughtException(th, e);
            }
        });
    }

    /** Adds a line about a problem that did not close the app (for example the page engine restarting). */
    static void note(Context c, String what) {
        try { write(c, "NOTE: " + what + "\n"); } catch (Throwable ignored) { }
    }

    static synchronized void write(Context c, String body) throws Exception {
        File f = file(c);
        String old = "";
        if (f.exists()) try { old = Shields.text(new java.io.FileInputStream(f)); } catch (Exception ignored) { }
        String head = "---- " + new java.util.Date() + " · Nepal Browser " + BrowserActivity.VERSION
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
            String t = Shields.text(new java.io.FileInputStream(f));
            return t.contains("CRASH") ? t : null;
        } catch (Exception e) { return null; }
    }

    static void clear(Context c) { file(c).delete(); }
}
