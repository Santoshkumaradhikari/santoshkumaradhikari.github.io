package np.com.santoshkumaradhikari.battery;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MainActivity extends Activity {
    static final String[] TABS = {"Now", "Health", "Usage", "History", "System", "Settings"};
    static final int RQ_CSV = 1, RQ_PDF = 2, RQ_BACKUP = 3, RQ_RESTORE = 4, RQ_SYNC_OWN = 5, RQ_SYNC_PEER = 6;

    int bg, card, fg, sub, accent, good, warn, bad;
    Prefs prefs;
    LinearLayout content, tabBar;
    ScrollView scroll;
    int tab;
    final Handler h = new Handler(Looper.getMainLooper());
    char[] pendingPassword;

    final Runnable refresh = new Runnable() {
        @Override public void run() { if (tab == 0) { int y = scroll.getScrollY(); show(0); scroll.setScrollY(y); } h.postDelayed(this, 3000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        palette();
        Notif.channels(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 9);
        MonitorService.start(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);
        scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(8), dp(12), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        tabBar = new LinearLayout(this);
        tabBar.setBackgroundColor(card);
        root.addView(tabBar, new LinearLayout.LayoutParams(-1, dp(52)));
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            TextView tv = new TextView(this);
            tv.setText(TABS[i]); tv.setGravity(Gravity.CENTER); tv.setTextSize(12);
            tv.setOnClickListener(v -> { show(t); scroll.scrollTo(0, 0); });
            tabBar.addView(tv, new LinearLayout.LayoutParams(0, -1, 1));
        }
        setContentView(root);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(card);
        show(getIntent().getIntExtra("tab", 0));
    }

    @Override protected void onResume() { super.onResume(); h.removeCallbacks(refresh); h.postDelayed(refresh, 3000); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(refresh); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); show(i.getIntExtra("tab", tab)); }

    void palette() {
        String t = prefs.s(Prefs.THEME, "system");
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = t.equals("dark") || t.equals("amoled") || (t.equals("system") && night);
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        if (t.equals("amoled")) { bg = Color.BLACK; card = 0xFF0B0B0B; fg = 0xFFEDEDED; sub = 0xFF9A9A9A; }
        else if (dark) { bg = 0xFF121417; card = 0xFF1D2025; fg = 0xFFE8EAED; sub = 0xFF9AA0A6; }
        else { bg = 0xFFF3F4F6; card = Color.WHITE; fg = 0xFF111827; sub = 0xFF6B7280; }
        accent = 0xFF16A34A; good = 0xFF16A34A; warn = 0xFFD97706; bad = 0xFFDC2626;
    }

    // ---------------- UI helpers ----------------
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(dp(14)); c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(10);
        content.addView(c, lp);
        if (title != null) { TextView t = text(title, 15, fg); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, 0, 0, dp(6)); c.addView(t); }
        return c;
    }

    TextView text(String s, float sp, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); return t;
    }

    void row(LinearLayout c, String label, String value) { row(c, label, value, null); }

    /** label … value [badge]. badge colours: Measured/Works green, Estimated amber, other grey. */
    void row(LinearLayout c, String label, String value, String badge) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, dp(3), 0, dp(3));
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = text(label, 14, sub);
        r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = text(value, 14, fg); v.setGravity(Gravity.END);
        r.addView(v, new LinearLayout.LayoutParams(0, -2, 1.3f));
        if (badge != null) r.addView(badge(badge));
        c.addView(r);
    }

    TextView badge(String b) {
        TextView t = text(b, 10, Color.WHITE);
        int col = b.equals(Features.WORKS) || b.equals("Measured") || b.equals(CapacityModel.VERIFIED) || b.equals("System") ? good
                : b.equals(Features.EST) || b.equals(CapacityModel.ESTIMATED) || b.equals("Model") ? warn
                : b.equals(Features.NO) || b.equals(Features.LIMITED) ? 0xFF6B7280 : 0xFF2563EB;
        GradientDrawable g = new GradientDrawable(); g.setColor(col); g.setCornerRadius(dp(8)); t.setBackground(g);
        t.setPadding(dp(6), dp(1), dp(6), dp(1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(6); t.setLayoutParams(lp);
        return t;
    }

    void note(LinearLayout c, String s) { TextView t = text(s, 12, sub); t.setPadding(0, dp(4), 0, dp(2)); c.addView(t); }

    Button button(LinearLayout c, String label, View.OnClickListener l) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setOnClickListener(l);
        c.addView(b, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }

    void toggle(LinearLayout c, String label, String key, boolean def, Runnable after) {
        Switch s = new Switch(this);
        s.setText(label); s.setTextColor(fg); s.setTextSize(14); s.setChecked(prefs.b(key, def));
        s.setPadding(0, dp(4), 0, dp(4));
        s.setOnCheckedChangeListener((v, on) -> { prefs.put(key, on); if (after != null) after.run(); });
        c.addView(s);
    }

    void number(LinearLayout c, String label, String key, int def, String unit) {
        TextView t = text(label + ": " + prefs.i(key, def) + (unit.startsWith(":") ? "" : " ") + unit, 14, accent);
        t.setPadding(0, dp(6), 0, dp(6));
        t.setOnClickListener(v -> ask(label, String.valueOf(prefs.i(key, def)), true, s -> {
            try { prefs.put(key, Integer.parseInt(s.trim())); } catch (NumberFormatException ignored) { }
            show(tab);
        }));
        c.addView(t);
    }

    interface Str { void got(String s); }

    void ask(String title, String init, boolean numeric, Str cb) {
        EditText e = new EditText(this);
        e.setText(init);
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        new AlertDialog.Builder(this).setTitle(title).setView(e)
                .setPositiveButton("OK", (d, w) -> cb.got(e.getText().toString()))
                .setNegativeButton("Cancel", null).show();
    }

    void askPassword(String title, Str cb) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setHint("Password (at least 8 characters)");
        new AlertDialog.Builder(this).setTitle(title).setView(e)
                .setPositiveButton("OK", (d, w) -> cb.got(e.getText().toString()))
                .setNegativeButton("Cancel", null).show();
    }

    BatteryReader.Snap snap() { return Widgets.snap(this); }

    double capOrDesign(CapacityModel.Result r) { return !Double.isNaN(r.capacityMah) ? r.capacityMah : prefs.designMah(this); }

    void show(int t) {
        tab = t;
        content.removeAllViews();
        for (int i = 0; i < tabBar.getChildCount(); i++) {
            TextView tv = (TextView) tabBar.getChildAt(i);
            tv.setTextColor(i == t ? accent : sub);
            tv.setTypeface(i == t ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        try {
            switch (t) {
                case 0: now(); break;
                case 1: health(); break;
                case 2: usage(); break;
                case 3: history(); break;
                case 4: system(); break;
                default: settings();
            }
        } catch (RuntimeException e) {
            android.util.Log.e("battery", "tab " + t, e);
            note(card("Something went wrong"), String.valueOf(e));
        }
    }

    // ================= NOW =================
    void now() {
        BatteryReader.Snap s = snap();
        Calibrator cal = Calibrator.load(prefs.s(Prefs.CAL, null));
        CapacityModel.Result cap = Stats.capacity(this);
        LinearLayout top = card(null);
        TextView big = text(s.level + "%", 56, fg); big.setTypeface(Typeface.DEFAULT_BOLD); top.addView(big);
        double w = s.powerW();
        String state = s.isPlugged() ? (s.isFull() ? "Full · " : "Charging · ") + s.plugLabel() : "On battery";
        top.addView(text(state + (s.isPlugged() && !Double.isNaN(w) ? " · " + CapacityModel.speedLabel(w) : ""), 16, s.isPlugged() ? good : sub));

        LinearLayout live = card("Live");
        boolean cur = !Double.isNaN(s.currentMa);
        row(live, s.isPlugged() ? "Current into battery" : "Current drawn", cur ? Stats.f0(Math.abs(s.currentMa)) + " mA" : "not reported", cur ? (cal.confident() ? "Measured" : "Learning") : Features.NO);
        row(live, "Power", Double.isNaN(w) ? "—" : Stats.f2(Math.abs(w)) + " W", cur ? "Measured" : null);
        row(live, "Voltage", Stats.f0(s.voltageMv) + " mV", "Measured");
        row(live, "Temperature", Stats.f1(s.tempC) + " °C", "Measured");
        if (s.counterUah != BatteryReader.NONE) row(live, "Charge in battery (fuel gauge)", Stats.f0(s.counterUah / 1000.0) + " mAh", "System");
        if (s.energyNwh != BatteryReader.NONE) row(live, "Energy counter", Stats.f2(s.energyNwh / 1e9) + " Wh", "System");
        if (s.maxChargeCurrentUa != BatteryReader.NONE && s.isPlugged())
            row(live, "Charger offers (reported)", Stats.f1(s.maxChargeCurrentUa / 1e6) + " A" + (s.maxChargeVoltageUv != BatteryReader.NONE ? " @ " + Stats.f1(s.maxChargeVoltageUv / 1e6) + " V" : ""), "System");
        note(live, "Current unit: " + cal.unitLabel() + ". Sign: " + cal.signLabel() + ". Power is what goes into (or out of) the battery, not what the charger draws from the wall.");

        LinearLayout time = card(s.isPlugged() ? "Time to full" : "Time remaining");
        if (s.isPlugged()) {
            if (s.chargeTimeRemainingMs > 0) row(time, "Android's estimate", Stats.dur(s.chargeTimeRemainingMs), "System");
            long own = CapacityModel.timeToFullMs(s.level, capOrDesign(cap), s.currentMa);
            row(time, "From current + capacity", own > 0 ? Stats.dur(own) : "—", "Estimated");
            note(time, "Above 80 % phones slow the current down (constant-voltage phase); the estimate includes that taper.");
        } else {
            double c = capOrDesign(cap);
            if (cur && s.currentMa < -5 && c > 0) row(time, "At the current drain", Stats.dur((long) (s.level / 100.0 * c / -s.currentMa * Stats.HOUR)), "Estimated");
            double hh = Stats.hoursLeftFromHistory(Stats.rates(this), s.level);
            row(time, "From your 14-day average", Double.isNaN(hh) ? "needs more history" : Stats.dur((long) (hh * Stats.HOUR)), Double.isNaN(hh) ? null : "Estimated");
        }

        LinearLayout ch = card("Charger / cable");
        row(ch, "Name in use", prefs.s(Prefs.CHARGER, "(not named)"));
        button(ch, "Name this charger or cable", v -> ask("Charger / cable name", prefs.s(Prefs.CHARGER, ""), false, n -> { prefs.put(Prefs.CHARGER, n.trim().isEmpty() ? null : n.trim()); show(0); }));
        button(ch, "Run 60-second benchmark", v -> benchmark());
        note(ch, "For a fair comparison: same battery level range (20–60 % is best), screen on, same apps open. Results are on the History tab.");

        LinearLayout chart = card("Last 2 hours");
        List<Db.Sample> ss = Db.get(this).samples(System.currentTimeMillis() - 2 * Stats.HOUR, Long.MAX_VALUE);
        double[] ma = new double[ss.size()], tc = new double[ss.size()];
        for (int i = 0; i < ss.size(); i++) { ma[i] = ss.get(i).ma; tc[i] = ss.get(i).temp; }
        chart.addView(text("Current (mA, + = charging)", 12, sub));
        chart.addView(new ChartView(this, accent, sub).set(ma, null, false, "mA"));
        chart.addView(text("Temperature (°C)", 12, sub));
        chart.addView(new ChartView(this, warn, sub).set(tc, null, false, "°C"));
    }

    void benchmark() {
        BatteryReader.Snap s0 = snap();
        if (!s0.isPlugged()) { Toast.makeText(this, "Plug in the charger first.", Toast.LENGTH_LONG).show(); return; }
        TextView status = text("Measuring… keep the phone as it is for 60 s.", 14, fg);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Charger benchmark").setView(status).setCancelable(false).show();
        String label = prefs.s(Prefs.CHARGER, BatteryReader.plugName(s0.plugged));
        new Thread(() -> {
            Calibrator cal = Calibrator.load(prefs.s(Prefs.CAL, null));
            double sumMa = 0, sumMw = 0, peak = 0, sumT = 0; int n = 0; boolean unplugged = false;
            for (int i = 0; i < 60; i++) {
                BatteryReader.Snap s = BatteryReader.read(this, cal);
                if (!s.isPlugged()) { unplugged = true; break; }
                if (!Double.isNaN(s.currentMa)) {
                    sumMa += s.currentMa; double mw = s.currentMa * s.voltageMv / 1000; sumMw += mw; peak = Math.max(peak, mw); sumT += s.tempC; n++;
                }
                final int left = 59 - i;
                runOnUiThread(() -> status.setText("Measuring… " + left + " s left\nLive: " + Stats.f0(s.currentMa) + " mA"));
                try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
            }
            final String msg;
            if (unplugged) msg = "Unplugged during the test — nothing saved.";
            else if (n < 30) msg = "This phone did not report current often enough to benchmark.";
            else {
                double am = sumMa / n, aw = sumMw / n;
                Db.get(this).addBenchmark(label, s0.plugged, s0.level, am, aw, peak, sumT / n, 60);
                String verdict = "";
                if (s0.plugged == android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS)
                    verdict = "\nWireless: " + (aw / 1000 < 3 ? "below Qi BPP (5 W) class — check alignment / pad" : aw / 1000 < 7 ? "Qi BPP class (~5 W)" : aw / 1000 < 12 ? "between BPP and EPP" : "Qi EPP / fast wireless class (≥ 12 W into battery)");
                msg = label + " at " + s0.level + " %:\n" + Stats.f0(am) + " mA average, " + Stats.f2(aw / 1000) + " W average, " + Stats.f2(peak / 1000) + " W peak, " + Stats.f1(sumT / n) + " °C" + verdict;
            }
            runOnUiThread(() -> { status.setText(msg); d.setCancelable(true); d.setButton(AlertDialog.BUTTON_POSITIVE, "OK", (x, y) -> { }); d.dismiss();
                new AlertDialog.Builder(this).setTitle("Benchmark result").setMessage(msg).setPositiveButton("OK", null).show(); });
        }).start();
    }

    // ================= HEALTH =================
    void health() {
        BatteryReader.Snap s = snap();
        Stats.Health hh = Stats.health(this, s);
        LinearLayout c = card("Capacity");
        row(c, "Measured full capacity", Double.isNaN(hh.cap.capacityMah) ? "learning" : Stats.f0(hh.cap.capacityMah) + " mAh", hh.cap.confidence);
        if (!Double.isNaN(hh.cap.counterMah)) row(c, "Fuel gauge says", Stats.f0(hh.cap.counterMah) + " mAh", "System");
        if (!Double.isNaN(hh.cap.spreadPct)) row(c, "Spread between sessions", Stats.f1(hh.cap.spreadPct) + " %");
        row(c, "Valid sessions", "" + hh.cap.sessions);
        note(c, hh.cap.why);
        note(c, "How it is measured: current is added up (coulomb counting) from the moment the % first changes to the last % change, so the % span is exact. The phone's own charge counter is compared over the same span. Sessions under 15 % span, with gaps, or before the current unit/sign is learned are not used.");

        LinearLayout hl = card("Health");
        row(hl, "Design capacity", hh.design > 0 ? hh.design + " mAh" : "unknown", hh.design > 0 ? (hh.designFromSystem ? "System" : "You") : null);
        row(hl, "Health (measured ÷ design)", Double.isNaN(hh.healthPct) ? "—" : Stats.f0(hh.healthPct) + " %", Double.isNaN(hh.healthPct) ? null : hh.cap.confidence);
        if (hh.sohPct > 0) row(hl, "Android's own health", hh.sohPct + " %", "System");
        row(hl, "Cycles", Stats.f1(hh.cycles), hh.cyclesFromSystem ? "System" : "Estimated");
        note(hl, hh.cyclesFromSystem ? "Cycle count reported by Android." : "This phone does not report cycles; counted by this app from charge put in since install, so older cycles are missing.");
        row(hl, "Android health flag", BatteryReader.healthName(s.health), "System");
        row(hl, "Technology", s.technology);
        if (hh.designFromSystem && hh.design > 0) note(hl, "Design capacity comes from the phone's power profile, which some makers leave at a placeholder. Check it against the spec sheet; you can set it in Settings.");
        if (hh.design <= 0) button(hl, "Enter design capacity", v -> ask("Design capacity (mAh, from the spec sheet)", "", true, x -> { try { prefs.put(Prefs.DESIGN_MAH, Integer.parseInt(x.trim())); } catch (NumberFormatException ignored) { } show(1); }));
        if (Build.VERSION.SDK_INT >= 34 && hh.sohPct <= 0 && !SysTools.hasBatteryStats(this))
            note(hl, "Android 14+ can report its own health % to apps granted BATTERY_STATS over ADB:\nadb shell pm grant " + getPackageName() + " android.permission.BATTERY_STATS");

        LinearLayout sc = card("Health score");
        row(sc, "Score", hh.score < 0 ? "needs a measured capacity" : hh.score + " / 100", hh.score < 0 ? null : "Model");
        row(sc, "Time above 40 °C (30 days)", Double.isNaN(hh.hotFraction) ? "—" : Stats.f1(hh.hotFraction * 100) + " %");
        note(sc, "Score = 60 % × capacity health + 20 % × thermal (100 − 4 × % of time above 40 °C) + 20 % × cycles (100 − cycles ÷ 8). A summary model, not a lab test.");

        LinearLayout we = card("Wear per charge (latest 10)");
        List<Db.Session> ss = Db.get(this).sessions(null, 0);
        int n = 0; double total = 0;
        for (int i = ss.size() - 1; i >= 0 && n < 10; i--) {
            Db.Session x = ss.get(i);
            if (!x.charge()) continue;
            n++; if (!Double.isNaN(x.wear)) total += x.wear;
            row(we, new SimpleDateFormat("d MMM HH:mm", Locale.US).format(new Date(x.startTs)) + "  " + x.startLevel + "→" + x.endLevel + "%",
                    Double.isNaN(x.wear) ? "—" : Stats.f2(x.wear * 1000) + " ‰", "Model");
        }
        if (n == 0) note(we, "No charge sessions yet.");
        else note(we, "Estimated capacity loss per charge, in per-mille (‰). Model: equivalent cycles × stress (avg temp > 35 °C ×1.5, > 40 °C ×2, ending at 100 % ×1.2) × 0.02 % per cycle. Last " + n + ": " + Stats.f2(total) + " % in total.");
    }

    // ================= USAGE =================
    void usage() {
        BatteryReader.Snap s = snap();
        CapacityModel.Result cap = Stats.capacity(this);
        double c = capOrDesign(cap);
        LinearLayout u = card(prefs.b("unplug_seen", false) ? "Since last charge" : "Since monitoring started");
        Stats.Window w = Stats.sinceUnplug(this, s, c);
        if (w == null) note(u, s.isPlugged() ? "Charging now. Figures start when you unplug." : "Waiting for the first unplug.");
        else {
            row(u, "Unplugged", Stats.dur(w.durationMs) + " ago");
            row(u, "Used", (w.startLevel - w.endLevel) + " %" + (Double.isNaN(w.mahUsed) ? "" : " · " + Stats.f0(w.mahUsed) + " mAh"), Double.isNaN(w.mahUsed) ? null : w.mahSource.startsWith("fuel") ? "Measured" : "Estimated");
            row(u, "Average drain", Double.isNaN(w.avgMa()) ? Stats.f2(w.pctPerHour()) + " %/h" : Stats.f0(w.avgMa()) + " mA · " + Stats.f2(w.pctPerHour()) + " %/h");
            row(u, "Screen on", Stats.dur(w.screenOnMs), "Measured");
            row(u, "Screen off", Stats.dur(w.screenOffMs), "Measured");
            row(u, "Deep sleep", w.deepSleepMs < 0 ? "— (rebooted)" : Stats.f0(100.0 * w.deepSleepMs / Math.max(1, w.durationMs)) + " % · " + Stats.dur(w.deepSleepMs), w.deepSleepMs < 0 ? null : "Measured");
            note(u, "Deep sleep = time passed minus time the CPU was awake (Android's elapsed vs uptime clocks). Exact.");
        }
        if (!s.isPlugged() && !Double.isNaN(s.currentMa)) {
            LinearLayout d = card("Discharge rate now");
            row(d, "Drawn from battery", Stats.f0(Math.abs(s.currentMa)) + " mA", "Measured");
        }
        Stats.Rates r = Stats.rates(this);
        LinearLayout hr = card("Your usual drain (14 days)");
        row(hr, "Screen on", Double.isNaN(r.onPctH) ? "needs ≥ 1 h" : Stats.f1(r.onPctH) + " %/h", Double.isNaN(r.onPctH) ? null : "Measured");
        row(hr, "Screen off", Double.isNaN(r.offPctH) ? "needs ≥ 2 h" : Stats.f2(r.offPctH) + " %/h", Double.isNaN(r.offPctH) ? null : "Measured");
        double left = Stats.hoursLeftFromHistory(r, s.level);
        row(hr, "Time left at your usual mix", Double.isNaN(left) ? "—" : Stats.dur((long) (left * Stats.HOUR)), Double.isNaN(left) ? null : "Estimated");
        Stats.Window night = Stats.lastNight(this, c);
        LinearLayout nc = card("Last night");
        if (night == null) note(nc, "No full night unplugged in the window (" + prefs.i(Prefs.NIGHT_FROM, 0) + ":00–" + prefs.i(Prefs.NIGHT_TO, 7) + ":00) yet.");
        else note(nc, Reports.overnightText(night));

        // screen time
        long now = System.currentTimeMillis(), today = Stats.startOfDay(now);
        boolean[] sys = new boolean[1];
        List<long[]> iv = Stats.screenOnIntervals(this, today - 6 * Stats.DAY, now, sys);
        LinearLayout st = card("Screen time");
        double[] hours = Stats.bucketMinutes(iv, today, Stats.HOUR, 24);
        double tot = 0; for (double x : hours) tot += x;
        row(st, "Today", Stats.dur((long) (tot * 60_000)), "Measured");
        String[] hl = new String[24]; for (int i = 0; i < 24; i++) hl[i] = i + "";
        st.addView(text("Minutes per hour, today", 12, sub));
        st.addView(new ChartView(this, accent, sub).set(hours, hl, true, "min"));
        double[] days = Stats.bucketMinutes(iv, today - 6 * Stats.DAY, Stats.DAY, 7);
        String[] dl = new String[7]; SimpleDateFormat f = new SimpleDateFormat("EEE", Locale.US);
        for (int i = 0; i < 7; i++) { dl[i] = f.format(new Date(today - (6 - i) * Stats.DAY)); days[i] /= 60; }
        st.addView(text("Hours per day, last 7 days", 12, sub));
        st.addView(new ChartView(this, accent, sub).set(days, dl, true, "h"));
        note(st, sys[0] ? "From Android's usage events." : "From this app's own screen log (only since install). Allow usage access for full history.");

        // per app
        LinearLayout pa = card("Apps since last charge");
        if (!Stats.hasUsageAccess(this)) {
            note(pa, "Needs usage access (Android setting) to list app screen time.");
            button(pa, "Allow usage access", v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        } else {
            TextView loading = text("Loading…", 13, sub); pa.addView(loading);
            long from = s.isPlugged() ? now - Stats.DAY : prefs.l(Prefs.LAST_UNPLUG_TS, now - Stats.DAY);
            new Thread(() -> {
                List<Stats.AppUse> apps = Stats.perApp(this, from, now);
                runOnUiThread(() -> {
                    if (tab != 2) return;
                    pa.removeView(loading);
                    int k = 0;
                    for (Stats.AppUse a : apps) {
                        if (k++ >= 15) break;
                        row(pa, a.label, Stats.dur(a.fgMs) + (Double.isNaN(a.mah) ? "" : " · " + Stats.f0(a.mah) + " mAh"));
                    }
                    if (apps.isEmpty()) note(pa, "No app use recorded yet.");
                    note(pa, "mAh = whole-phone drain measured while that app was on screen (includes the display). Android does not give normal apps each app's own share; for Android's own per-app estimate use the button below.");
                });
            }).start();
        }
        button(pa, "Open Android battery usage", v -> {
            try { startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); }
            catch (RuntimeException e) { Toast.makeText(this, "Not available on this phone", Toast.LENGTH_SHORT).show(); }
        });
    }

    // ================= HISTORY =================
    void history() {
        LinearLayout ex = card("Export & backup");
        button(ex, "Export PDF report", v -> create("application/pdf", "battery-report.pdf", RQ_PDF));
        button(ex, "Export CSV", v -> create("text/csv", "battery-history.csv", RQ_CSV));
        button(ex, "Encrypted backup", v -> askPassword("Backup password", pw -> {
            if (pw.length() < 8) { Toast.makeText(this, "Use at least 8 characters.", Toast.LENGTH_LONG).show(); return; }
            pendingPassword = pw.toCharArray(); create("application/octet-stream", "battery-backup.nbmb", RQ_BACKUP);
        }));
        button(ex, "Restore / import from another phone", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            startActivityForResult(i, RQ_RESTORE);
        });
        note(ex, "A backup from this phone restores it. A backup from another phone is added under \"Other phones\" — that is how sync works without any account or server.");

        List<Db.Session> ss = Db.get(this).sessions(null, 0);
        // charger comparison
        Map<String, double[]> by = new LinkedHashMap<>(); // name -> [n, sumAvgMw, best peak, sumTemp]
        for (Db.Session x : ss) if (x.charge() && x.endLevel - x.startLevel >= 5) {
            String k = (x.charger == null ? BatteryReader.plugName(x.plug) : x.charger);
            double[] a = by.computeIfAbsent(k, z -> new double[4]);
            a[0]++; a[1] += x.avgPowerMw; a[2] = Math.max(a[2], x.peakPowerMw); a[3] += x.peakTemp;
        }
        LinearLayout cc = card("Chargers compared");
        if (by.isEmpty()) note(cc, "Charge a few times (name the charger on the Now tab) to compare.");
        for (Map.Entry<String, double[]> e : by.entrySet()) {
            double[] a = e.getValue();
            row(cc, e.getKey() + " (" + (int) a[0] + ")", Stats.f1(a[1] / a[0] / 1000) + " W avg · " + Stats.f1(a[2] / 1000) + " W peak · " + Stats.f0(a[3] / a[0]) + " °C");
        }
        try (Cursor b = Db.get(this).benchmarks()) {
            if (b.getCount() > 0) {
                LinearLayout bc = card("Benchmarks (60 s)");
                SimpleDateFormat f = new SimpleDateFormat("d MMM", Locale.US);
                while (b.moveToNext())
                    row(bc, b.getString(1) + " · " + f.format(new Date(b.getLong(0))) + " · " + b.getInt(3) + " %", Stats.f2(b.getDouble(5) / 1000) + " W · " + Stats.f0(b.getDouble(4)) + " mA");
            }
        }
        LinearLayout hs = card("Sessions");
        if (ss.isEmpty()) note(hs, "No finished sessions yet. A session ends when you plug in or unplug.");
        SimpleDateFormat f = new SimpleDateFormat("d MMM HH:mm", Locale.US);
        int n = 0;
        for (int i = ss.size() - 1; i >= 0 && n < 60; i--, n++) {
            Db.Session x = ss.get(i);
            double cap = Double.isNaN(x.capCoulomb) ? x.capCounter : x.capCoulomb;
            String head = (x.charge() ? "⚡ " : "▼ ") + f.format(new Date(x.startTs)) + " · " + Stats.dur(x.endTs - x.startTs);
            String val = x.startLevel + "→" + x.endLevel + "% · " + Stats.f0(x.mah) + " mAh";
            row(hs, head, val, x.charge() ? x.score + "" : null);
            String det = x.charge()
                    ? Stats.f1(x.avgPowerMw / 1000) + " W avg, " + Stats.f1(x.peakPowerMw / 1000) + " W peak, " + Stats.f1(x.peakTemp) + " °C max, " + (x.charger == null ? BatteryReader.plugName(x.plug) : x.charger)
                    : "screen on " + Stats.dur(x.screenOnMs) + ", off " + Stats.dur(x.screenOffMs) + (x.deepSleepMs >= 0 && x.screenOffMs > 0 ? ", deep sleep " + Stats.f0(100.0 * x.deepSleepMs / (x.endTs - x.startTs)) + " %" : "");
            if (!Double.isNaN(cap)) det += " · capacity " + Stats.f0(cap) + " mAh";
            note(hs, det);
        }
        List<String> others = Db.get(this).otherDevices();
        if (!others.isEmpty()) {
            LinearLayout op = card("Other phones");
            for (String d : others) {
                List<Db.Session> os = Db.get(this).sessions(d, 0);
                List<CapacityModel.Point> pts = new ArrayList<>();
                long last = 0;
                for (Db.Session x : os) { last = Math.max(last, x.endTs); if (!Double.isNaN(x.capCoulomb) || !Double.isNaN(x.capCounter)) pts.add(new CapacityModel.Point(x.capCoulomb, x.capCounter, x.span)); }
                CapacityModel.Result r = CapacityModel.combine(pts);
                row(op, d, os.size() + " sessions · " + Stats.f0(r.capacityMah) + " mAh", r.confidence);
                note(op, "Latest data " + f.format(new Date(last)));
                button(op, "Remove " + d, v -> { Db.get(this).deleteDevice(d); show(3); });
            }
        }
    }

    void create(String mime, String name, int rq) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(i, rq);
    }

    @Override protected void onActivityResult(int rq, int res, Intent data) {
        super.onActivityResult(rq, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) { pendingPassword = null; return; }
        Uri uri = data.getData();
        if (rq == RQ_SYNC_OWN || rq == RQ_SYNC_PEER) {
            try {
                if (rq == RQ_SYNC_OWN) CloudSync.setOwn(this, uri); else CloudSync.addPeer(this, uri);
            } catch (RuntimeException e) {
                new AlertDialog.Builder(this).setMessage("This storage does not allow lasting access (" + e.getMessage() + "). Pick a file in another cloud app or folder.").setPositiveButton("OK", null).show();
                return;
            }
            if (CloudSync.hasPassword(this)) runIo(() -> CloudSync.syncNow(this)); else show(5);
            return;
        }
        if (rq == RQ_RESTORE) { askPassword("Backup password", pw -> runIo(() -> Exporter.restore(this, uri, pw.toCharArray()))); return; }
        char[] pw = pendingPassword; pendingPassword = null;
        runIo(() -> {
            if (rq == RQ_CSV) { Exporter.csv(this, uri); return "CSV saved."; }
            if (rq == RQ_PDF) { Exporter.pdf(this, uri); return "PDF saved."; }
            Exporter.backup(this, uri, pw); java.util.Arrays.fill(pw, '\0'); return "Encrypted backup saved. Keep the password: it cannot be recovered.";
        });
    }

    interface Io { String run() throws Exception; }
    void runIo(Io io) {
        new Thread(() -> {
            String m;
            try { m = io.run(); } catch (Exception e) { m = "Failed: " + e.getMessage(); android.util.Log.e("battery", "io", e); }
            final String msg = m;
            runOnUiThread(() -> { new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show(); show(tab); });
        }).start();
    }

    // ================= SYSTEM =================
    void system() {
        boolean root = prefs.b(Prefs.USE_ROOT, false);
        LinearLayout cpu = card("CPU per core");
        boolean any = false;
        for (SysTools.Core k : SysTools.cores()) {
            if (k.curKhz > 0) any = true;
            row(cpu, "Core " + k.id, !k.online ? "offline" : k.curKhz > 0 ? mhz(k.curKhz) + (k.maxKhz > 0 ? " (max " + mhz(k.maxKhz) + ")" : "") : "blocked");
        }
        note(cpu, any ? "Frequencies read from /sys (allowed on this phone)." : "This phone blocks CPU frequency files for apps.");
        TextView usage = text(root ? "Reading usage…" : "Usage % per core needs root (Android 8+ blocks /proc/stat).", 13, sub);
        cpu.addView(usage);
        LinearLayout wl = card("Wakelocks");
        TextView wlt = text("Reading…", 12, fg); wlt.setTypeface(Typeface.MONOSPACE); wl.addView(wlt);
        LinearLayout se = card("Sensors in use");
        TextView set = text("Reading…", 12, fg); set.setTypeface(Typeface.MONOSPACE); se.addView(set);
        new Thread(() -> {
            SysTools.Out u = root ? SysTools.cpuUsage(true) : null;
            SysTools.Out w = SysTools.wakelocks(this, root), s = SysTools.sensors(this, root);
            runOnUiThread(() -> {
                if (tab != 4) return;
                if (u != null) usage.setText(u.ok ? u.text + "(" + u.source + ")" : u.text);
                wlt.setText(w.text + (w.ok ? "\nSource: " + w.source : ""));
                set.setText(s.text + (s.ok ? "\nSource: " + s.source : ""));
            });
        }).start();
        LinearLayout ad = card("Unlock more with ADB (no root)");
        note(ad, "From a computer with USB debugging on, run once:\n\nadb shell pm grant " + getPackageName() + " android.permission.DUMP\nadb shell pm grant " + getPackageName() + " android.permission.PACKAGE_USAGE_STATS\nadb shell pm grant " + getPackageName() + " android.permission.BATTERY_STATS\n\nDUMP + PACKAGE_USAGE_STATS: wakelocks. DUMP: sensors. BATTERY_STATS: Android 14+'s own health %. Status: DUMP "
                + (SysTools.hasDump(this) ? "granted" : "not granted") + ", BATTERY_STATS " + (SysTools.hasBatteryStats(this) ? "granted" : "not granted") + ".");
    }

    void syncCard() {
        LinearLayout sy = card("Cloud sync between phones");
        note(sy, "Uses your own cloud drive (Google Drive, OneDrive, Dropbox, Nextcloud…). Each phone keeps one end-to-end encrypted file there; the cloud only sees scrambled data. Use the same sync password on every phone.");
        boolean pw = CloudSync.hasPassword(this);
        Uri own = CloudSync.own(this);
        row(sy, "1. Sync password", pw ? "set" : "not set", pw ? "Works" : null);
        button(sy, pw ? "Change sync password" : "Set sync password", v -> askPassword("Sync password (same on all phones)", s -> {
            if (s.length() < 8) { Toast.makeText(this, "Use at least 8 characters.", Toast.LENGTH_LONG).show(); return; }
            try { CloudSync.setPassword(this, s.toCharArray()); CloudSync.markDirty(this); } catch (Exception e) { Toast.makeText(this, "Failed: " + e, Toast.LENGTH_LONG).show(); }
            show(5);
        }));
        row(sy, "2. This phone's sync file", own == null ? "not chosen" : name(own), own == null ? null : "Works");
        button(sy, own == null ? "Choose where to save it (pick your cloud drive)" : "Move it", v -> {
            String nm = "battery-sync-" + Build.MODEL.replaceAll("[^A-Za-z0-9]+", "-") + ".nbmb";
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream")
                    .putExtra(Intent.EXTRA_TITLE, nm).addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, RQ_SYNC_OWN);
        });
        List<Uri> peers = CloudSync.peers(this);
        row(sy, "3. Other phones' files", peers.size() + "");
        for (Uri u : peers) {
            row(sy, "   " + name(u), "");
            button(sy, "Stop reading " + name(u), v -> { CloudSync.removePeer(this, u); show(5); });
        }
        button(sy, "Add another phone's sync file", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, RQ_SYNC_PEER);
        });
        if (CloudSync.enabled(this) || !peers.isEmpty()) {
            long last = CloudSync.last(this);
            row(sy, "Last sync", last == 0 ? "never" : Stats.dur(System.currentTimeMillis() - last) + " ago");
            note(sy, CloudSync.status(this));
            button(sy, "Sync now", v -> runIo(() -> CloudSync.syncNow(this)));
            button(sy, "Turn off cloud sync", v -> new AlertDialog.Builder(this).setMessage("Stop syncing on this phone? Files already in your cloud drive are left there; delete them yourself if you want.")
                    .setPositiveButton("Turn off", (x, y) -> { CloudSync.stop(this); show(5); }).setNegativeButton("Cancel", null).show());
        }
        note(sy, "Syncs every 6 hours and after each charge or unplug. On each other phone, add this phone's file with \"Add another phone's sync file\". Manual one-off transfer still works with Encrypted backup / Restore on the History tab.");
    }

    String name(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (RuntimeException ignored) { }
        String s = u.getLastPathSegment();
        return s == null ? u.toString() : s;
    }

    static String mhz(long khz) { return khz >= 1000 ? (khz / 1000) + " MHz" : khz + " kHz"; }

    // ================= SETTINGS =================
    void settings() {
        LinearLayout a = card("Alarms");
        toggle(a, "Full charge", Prefs.A_FULL, true, null);
        toggle(a, "Custom level while charging", Prefs.A_CUSTOM, true, null);
        number(a, "Custom level", Prefs.A_CUSTOM_LVL, 80, "%");
        toggle(a, "Low battery", Prefs.A_LOW, true, null);
        number(a, "Low level", Prefs.A_LOW_LVL, 15, "%");
        toggle(a, "High temperature", Prefs.A_HOT, true, null);
        number(a, "High temperature", Prefs.A_HOT_C, 42, "°C");
        toggle(a, "Low temperature", Prefs.A_COLD, true, null);
        number(a, "Low temperature", Prefs.A_COLD_C, 5, "°C");
        toggle(a, "Health failure", Prefs.A_HEALTH, true, null);
        number(a, "Alarm when measured health below", Prefs.A_HEALTH_PCT, 80, "%");
        toggle(a, "Unusual drain alert", Prefs.ANOMALY, true, null);
        LinearLayout q = card("Quiet hours & reports");
        toggle(q, "Quiet hours (alarms silent)", Prefs.QUIET, false, null);
        number(q, "Quiet from (hour)", Prefs.QUIET_FROM, 22, ":00");
        number(q, "Quiet until (hour)", Prefs.QUIET_TO, 7, ":00");
        toggle(q, "Unplug summary", Prefs.UNPLUG_SUMMARY, true, null);
        toggle(q, "Overnight drain report", Prefs.OVERNIGHT, true, null);
        number(q, "Night from (hour)", Prefs.NIGHT_FROM, 0, ":00");
        number(q, "Night until (hour)", Prefs.NIGHT_TO, 7, ":00");
        toggle(q, "Weekly summary (Sunday evening)", Prefs.WEEKLY, true, null);
        button(q, "Show this week's summary now", v -> new AlertDialog.Builder(this).setTitle("Your battery week").setMessage(Reports.weeklyText(this)).setPositiveButton("OK", null).show());

        LinearLayout d = card("Display");
        String mode = prefs.s(Prefs.ICON_MODE, "level");
        row(d, "Status-bar icon", mode.equals("temp") ? "Temperature" : mode.equals("plain") ? "Plain icon" : "Battery %");
        button(d, "Change status-bar icon", v -> new AlertDialog.Builder(this).setItems(new String[]{"Battery %", "Temperature", "Plain icon"},
                (x, w) -> { prefs.put(Prefs.ICON_MODE, w == 0 ? "level" : w == 1 ? "temp" : "plain"); show(5); }).show());
        toggle(d, "Floating stats overlay", Prefs.OVERLAY, false, () -> {
            if (prefs.b(Prefs.OVERLAY, false) && !Settings.canDrawOverlays(this))
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        });
        toggle(d, "Charging screen when plugged in with screen off", Prefs.CHARGE_SCREEN, false, () -> {
            if (prefs.b(Prefs.CHARGE_SCREEN, false) && Build.VERSION.SDK_INT >= 34
                    && !getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent())
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
        });
        note(d, "Widgets: long-press the home screen → Widgets → Battery Monitor (small, stats, detail). DashClock users: the extension appears in DashClock's list.");
        String th = prefs.s(Prefs.THEME, "system");
        row(d, "Theme", th.equals("amoled") ? "AMOLED black" : th.substring(0, 1).toUpperCase(Locale.US) + th.substring(1));
        button(d, "Change theme", v -> new AlertDialog.Builder(this).setItems(new String[]{"System", "Light", "Dark", "AMOLED black"},
                (x, w) -> { prefs.put(Prefs.THEME, new String[]{"system", "light", "dark", "amoled"}[w]); recreate(); }).show());

        LinearLayout m = card("Measurement");
        int design = prefs.designMah(this);
        row(m, "Design capacity", design > 0 ? design + " mAh (" + (prefs.designFromSystem() ? "system" : "yours") + ")" : "unknown");
        button(m, "Set design capacity", v -> ask("Design capacity in mAh (0 = use system value)", "" + prefs.i(Prefs.DESIGN_MAH, 0), true, x -> {
            try { prefs.put(Prefs.DESIGN_MAH, Integer.parseInt(x.trim())); } catch (NumberFormatException ignored) { } show(5); }));
        toggle(m, "Keep CPU awake while charging (gap-free measurement)", Prefs.WAKE_CHARGING, true, null);
        toggle(m, "Root mode (rooted phones only)", Prefs.USE_ROOT, false, null);
        Calibrator cal = Calibrator.load(prefs.s(Prefs.CAL, null));
        note(m, "Current unit: " + cal.unitLabel() + "\nSign: " + cal.signLabel() + "\nSamples seen: " + cal.samples);
        button(m, "Reset learned unit/sign", v -> new AlertDialog.Builder(this).setMessage("Forget the learned current unit and sign? They are re-learned automatically.")
                .setPositiveButton("Reset", (x, y) -> { prefs.put(Prefs.CAL, null); Toast.makeText(this, "Reset. Restart the app.", Toast.LENGTH_SHORT).show(); })
                .setNegativeButton("Cancel", null).show());
        if (!Stats.hasUsageAccess(this)) button(m, "Allow usage access (screen time, apps)", v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));

        syncCard();

        LinearLayout fs = card("Feature status (all 50)");
        for (Features.F f : Features.list(this)) {
            row(fs, f.n + ". " + f.name, "", f.status);
            if (!f.why.isEmpty()) note(fs, f.why);
        }
        LinearLayout ab = card("About");
        note(ab, "Nepal Battery Monitor " + BuildConfig.VERSION_NAME + ". All data stays on this phone unless you export it.");
    }
}
