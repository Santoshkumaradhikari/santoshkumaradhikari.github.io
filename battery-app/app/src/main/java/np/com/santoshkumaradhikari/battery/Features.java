package np.com.santoshkumaradhikari.battery;

import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * The 50 requested features with a live, honest status on this phone. Shown in Settings → Feature status.
 */
public final class Features {
    public static final String WORKS = "Works", EST = "Estimated", PERM = "Needs permission", ROOT = "Needs ADB/root",
            LIMITED = "Limited by Android", NO = "Not on this phone", ASK = "Waiting for your choice";

    public static final class F { public final int n; public final String name, status, why;
        F(int n, String name, String status, String why) { this.n = n; this.name = name; this.status = status; this.why = why; } }

    public static List<F> list(Context c) {
        BatteryReader.Snap s = Widgets.snap(c);
        Prefs p = new Prefs(c);
        Calibrator cal = Calibrator.load(p.s(Prefs.CAL, null));
        CapacityModel.Result cap = Stats.capacity(c);
        boolean cur = s.rawCurrent != BatteryReader.NONE && s.rawCurrent != 0;
        boolean counter = s.counterUah != BatteryReader.NONE;
        boolean usage = Stats.hasUsageAccess(c);
        boolean dump = SysTools.hasDump(c), root = p.b(Prefs.USE_ROOT, false);
        boolean overlay = Settings.canDrawOverlays(c);
        boolean fsi = Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
        int design = p.designMah(c);
        List<SysTools.Core> cores = SysTools.cores();
        boolean freq = false; for (SysTools.Core k : cores) if (k.curKhz > 0) freq = true;
        String capStatus = cap.confidence.equals(CapacityModel.LEARNING) ? "Learning" : EST;
        String noCur = "This phone does not report live current (CURRENT_NOW), so anything built on it is unavailable.";

        List<F> l = new ArrayList<>();
        l.add(new F(1, "Capacity estimate (mAh) from charging", cur || counter ? capStatus : NO,
                cur || counter ? "Coulomb counting edge-to-edge between % changes, cross-checked with the fuel gauge counter. " + cap.why : noCur));
        l.add(new F(2, "Health % vs design", design <= 0 ? PERM : cap.confidence.equals(CapacityModel.LEARNING) ? "Learning" : capStatus,
                design <= 0 ? "Android gives no design capacity on this phone — enter it in Settings (from the spec sheet)." : "Design " + design + " mAh from " + (p.designFromSystem() ? "the system power profile (check it matches the spec sheet)" : "your entry") + "."));
        l.add(new F(3, "Cycle count", s.cycleCount >= 0 ? WORKS : EST, s.cycleCount >= 0 ? "Reported by Android 14+ (EXTRA_CYCLE_COUNT)." : "Not reported by this phone; counted by this app from charge put in since install ÷ capacity."));
        l.add(new F(4, "Battery ageing", LIMITED, "This app cannot measure the capacity loss caused by an individual session."));
        l.add(new F(5, "Battery diagnostics", LIMITED, "The capacity estimate and Android's battery flag are separate. This is not a safety or failure test."));
        l.add(new F(6, "Confidence label", WORKS, "Learning → Estimated → Repeated estimate (at least 3 paired comparisons and low relative spread). No laboratory verification."));
        l.add(new F(7, "Live current (mA)", cur ? WORKS : NO, cur ? "Unit: " + cal.unitLabel() + ". Sign: " + cal.signLabel() + "." : noCur));
        l.add(new F(8, "Live power (W)", cur && Double.isFinite(s.voltageMv) ? WORKS : NO, "Battery-side current × battery voltage (power into the battery, not from the wall)."));
        l.add(new F(9, "Live voltage (mV)", Double.isNaN(s.voltageMv) ? NO : WORKS, "From the battery broadcast."));
        l.add(new F(10, "Charging speed label + charger type", cur ? WORKS : LIMITED, "Battery-side power calculated from current and voltage; type reported by Android. PD/QC protocol and USB input watts are not measured."));
        l.add(new F(11, "Time to full", Build.VERSION.SDK_INT >= 28 ? WORKS : EST, "Android's own estimate when available; otherwise a constant-current projection, not a promise."));
        l.add(new F(12, "Charge session data quality", WORKS, "Coverage and observations, not a composite score or safety diagnosis."));
        l.add(new F(13, "Unplug summary", WORKS, "Notification when you unplug: % gained, mAh, peak/avg W, observed Wh, peak °C, coverage."));
        l.add(new F(14, "Charger/cable comparison + benchmark", cur ? WORKS : NO, "Name the charger on the Now tab; sessions and 60-second benchmarks are grouped by name."));
        l.add(new F(15, "Wireless charging speed check", cur ? WORKS : NO, "Benchmark on a wireless pad; battery-side power cannot identify the charger or Qi power class."));
        l.add(new F(16, "Charging source (USB/AC/wireless)", WORKS, "EXTRA_PLUGGED."));
        l.add(new F(17, "Discharge rate (mA)", cur ? WORKS : EST, cur ? "Live current while unplugged." : "From % drop × capacity only."));
        l.add(new F(18, "Per-app battery use", usage ? EST : PERM, "Android blocks per-app mAh for normal apps (BATTERY_STATS is system-only). Shown: each app's screen time and the whole-phone drain measured while it was on screen. Button opens Android's own battery usage."));
        l.add(new F(19, "Screen-on time", WORKS, usage ? "From Android's usage events." : "From this app's screen on/off log (grant usage access for history from before install)."));
        l.add(new F(20, "Screen-off / standby time", WORKS, "Same source as screen-on."));
        l.add(new F(21, "Deep sleep %", WORKS, "Based on elapsed time minus uptime; only retained sample intervals are covered."));
        l.add(new F(22, "Remaining use time", cur ? WORKS : EST, "Remaining mAh ÷ current drain. An estimate by nature: future use is unknown."));
        l.add(new F(23, "Screen time tracker (hourly, weekly)", WORKS, "Hourly today and 7 days, on the Usage tab."));
        l.add(new F(24, "Usage since last charge", WORKS, "Time, % used, mAh (fuel gauge or % × capacity), screen on/off, deep sleep."));
        l.add(new F(25, "Overnight drain report", WORKS, "Notification each morning for the night window (Settings)."));
        l.add(new F(26, "Drain anomaly alert", counter || cur ? WORKS : EST, "Screen-off drain over 30 min vs your learned usual rate (alerts at 2.5× and +60 mA)."));
        l.add(new F(27, "Wakelocks (app + kernel)", dump || root ? WORKS : ROOT, "Android hides wakelocks from apps. Works after granting DUMP and PACKAGE_USAGE_STATS over ADB (commands on the System tab) or with root."));
        l.add(new F(28, "CPU per-core", freq ? (root ? WORKS : LIMITED) : (root ? WORKS : NO), freq ? "Per-core frequency readable. Usage % needs root (Android 8+ blocks /proc/stat)." : "This phone blocks CPU files for apps; root needed."));
        l.add(new F(29, "Sensor use per app", dump || root ? WORKS : ROOT, "No Android API. Works with ADB-granted DUMP or root (dumpsys sensorservice)."));
        l.add(new F(30, "Time remaining from history", WORKS, "Your average %/h screen on and off over 14 days, at your usual on/off mix."));
        l.add(new F(31, "Full charge alarm", WORKS, ""));
        l.add(new F(32, "Custom level alarm", WORKS, ""));
        l.add(new F(33, "Low battery alarm", WORKS, ""));
        l.add(new F(34, "High temperature alarm", WORKS, ""));
        l.add(new F(35, "Low temperature alarm", WORKS, ""));
        l.add(new F(36, "Health failure alarm", WORKS, "Android condition flag and a repeated estimated capacity ratio under your threshold."));
        l.add(new F(37, "Quiet hours", WORKS, "Non-critical alarms respect quiet hours; Android condition warnings and critical low battery may still sound. Not a safety control."));
        l.add(new F(38, "Weekly summary notification", WORKS, "Sundays 19:00 (inexact, Android may shift it)."));
        l.add(new F(39, "Home-screen widgets", WORKS, "Five styles: ring, live strip, dashboard, health and 24-hour history."));
        l.add(new F(40, "Status-bar icon with % or temp", WORKS, "Number drawn into the notification icon."));
        l.add(new F(41, "Ongoing notification with live stats", WORKS, ""));
        l.add(new F(42, "Floating stats overlay", overlay ? WORKS : PERM, "Needs 'Display over other apps'. Drag to move."));
        l.add(new F(43, "DashClock widget", LIMITED, "Extension included; DashClock itself left the Play Store, so only useful if you still have it."));
        l.add(new F(44, "Charging screen on the lock screen", overlay || fsi ? WORKS : PERM, overlay || fsi ? "Shows over the lock screen when you plug in locked, and when the screen turns off during a charge. On/off in Tools, the Now tab and a Quick Settings tile." : "Needs 'Display over other apps' or (Android 14+) 'Full-screen notifications' allowed for this app."));
        l.add(new F(45, "Session history", WORKS, ""));
        l.add(new F(46, "PDF report export", WORKS, ""));
        l.add(new F(47, "CSV export", WORKS, ""));
        l.add(new F(48, "Encrypted backup", WORKS, "AES-256-GCM, key from your password (PBKDF2, 210 000 rounds). Password is never stored."));
        boolean sync = CloudSync.enabled(c);
        l.add(new F(49, "Multi-device sync", sync ? WORKS : "Set up in Settings", "Through your own cloud drive (Google Drive, OneDrive, Dropbox…): each phone keeps an end-to-end encrypted sync file there and reads the others' every 6 h and after each charge. No account or server of ours; the cloud only sees ciphertext." + (sync ? " Last: " + CloudSync.status(c) : "")));
        l.add(new F(50, "AMOLED / dark theme", WORKS, ""));
        return l;
    }
}
