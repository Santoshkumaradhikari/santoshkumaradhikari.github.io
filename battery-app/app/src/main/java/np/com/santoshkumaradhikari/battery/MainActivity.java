package np.com.santoshkumaradhikari.battery;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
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
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MainActivity extends Activity {
    static final String[] TABS = {"Now", "Usage", "Health", "History", "Tools", "Settings"};
    static final String[] ICONS = {"⚡", "📉", "❤️", "🕘", "🧰", "⚙️"};
    static final int[][] GRAD = {{0xFF16A34A, 0xFF0D9488}, {0xFFE11D48, 0xFFF97316}, {0xFFDB2777, 0xFF9333EA},
            {0xFF2563EB, 0xFF0891B2}, {0xFF7C3AED, 0xFF4F46E5}, {0xFF0D9488, 0xFF0284C7}};
    static final int[] ACCENT = {Views.GREEN, Views.CORAL, Views.PINK, Views.BLUE, Views.PURPLE, Views.TEAL};
    static final int RQ_CSV = 1, RQ_PDF = 2, RQ_BACKUP = 3, RQ_RESTORE = 4, RQ_SYNC_OWN = 5, RQ_SYNC_PEER = 6;

    int bg, card, card2, fg, sub, accent, good, warn, bad, track;
    Prefs prefs;
    LinearLayout content, tabBar, appBar;
    TextView barTitle, barBack, barLive;
    LiveScroll scroll;
    int tab;
    String page; // a Tools page, or null
    final Handler h = new Handler(Looper.getMainLooper());
    char[] pendingPassword;
    List<Db.Sample> cache; long cacheTs, cacheFrom;

    // The Now screen: its parts, what it shows, and the next readings waiting to be shown.
    Slots slots;              // set only while the Now screen is being filled or refreshed
    final Slots nowParts = new Slots();
    NowData shown, ready;
    boolean loading, late, stopped;
    final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();

    final Runnable refresh = new Runnable() {
        @Override public void run() { tick(); h.postDelayed(this, 3000); }
    };

    /** New readings every 3 seconds. Nothing on the screen changes while the page is moving: it waits until the page rests. */
    void tick() {
        late = scroll.busy();
        if (late || loading) return;
        final NowData before = shown;
        final boolean nowScreen = tab == 0 && page == null;
        if (!nowScreen) { liveBar(snap()); return; }
        loading = true;
        worker.execute(() -> {
            NowData d = null;
            try { d = NowData.load(getApplicationContext(), prefs, before); }
            catch (RuntimeException e) { android.util.Log.e("battery", "refresh", e); }
            final NowData got = d;
            h.post(() -> { loading = false; if (stopped) return; if (got != null) ready = got; showReady(); });
        });
    }

    void showReady() {
        if (ready == null || scroll.busy()) return;
        NowData d = ready; ready = null;
        liveBar(d.s);
        if (tab == 0 && page == null) refreshNow(d);
    }

    void pageRests() {
        if (stopped || onScreen != this) return;
        if (ready != null) showReady(); else if (late) tick();
    }

    /** Puts new values into the parts already on the screen. The screen is filled again only when it needs different parts. */
    void refreshNow(NowData d) {
        try {
            if (nowParts.size() == 0) throw new Slots.Changed("empty", "all");
            nowParts.begin(true); slots = nowParts;
            now(d);
            nowParts.end();
            shown = d;
        } catch (Slots.Changed c) {
            slots = null;
            int y = scroll.getScrollY();
            fillNow(d);
            scroll.setScrollY(y);
        } catch (RuntimeException e) {
            slots = null; failed(e);
        } finally { slots = null; }
    }

    void fillNow(NowData d) {
        content.removeAllViews();
        try {
            shown = null;          // new views need everything, the charts too
            nowParts.begin(false); slots = nowParts;
            now(d);
            shown = d;
        } catch (RuntimeException e) {
            slots = null; failed(e);
        } finally { slots = null; }
    }

    void failed(RuntimeException e) {
        nowParts.begin(false); shown = null;
        android.util.Log.e("battery", "tab " + tab + " " + page, e);
        note(card("Something went wrong"), String.valueOf(e));
    }

    /** A page that knows when it is being moved, and says when it has come to rest. */
    static final class LiveScroll extends ScrollView {
        private final ScrollRest rest = new ScrollRest();
        private boolean waiting;
        Runnable whenRests;
        private final Runnable look = new Runnable() {
            @Override public void run() {
                if (busy()) { postDelayed(this, ScrollRest.QUIET_MS / 2); return; }
                waiting = false;
                if (whenRests != null) whenRests.run();
            }
        };
        LiveScroll(android.content.Context c) { super(c); }
        boolean busy() { return rest.busy(android.os.SystemClock.uptimeMillis()); }
        void reset() { rest.reset(); }
        private void moving() { if (!waiting) { waiting = true; postDelayed(look, ScrollRest.QUIET_MS); } }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN) { rest.finger(true, android.os.SystemClock.uptimeMillis()); moving(); }
            boolean used = super.dispatchTouchEvent(e);
            if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) rest.finger(false, android.os.SystemClock.uptimeMillis());
            return used;
        }
        @Override protected void onScrollChanged(int x, int y, int ox, int oy) {
            super.onScrollChanged(x, y, ox, oy);
            if (rest != null) { rest.moved(android.os.SystemClock.uptimeMillis()); moving(); }
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        palette();
        Notif.channels(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 9);
        MonitorService.start(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            int top = in.getSystemWindowInsetTop(), bot = in.getSystemWindowInsetBottom();
            appBar.setPadding(dp(16), dp(12) + top, dp(12), dp(12));
            tabBar.setPadding(0, dp(4), 0, dp(4) + bot);
            tabBar.getLayoutParams().height = dp(64) + bot; tabBar.requestLayout();
            v.setPadding(in.getSystemWindowInsetLeft(), 0, in.getSystemWindowInsetRight(), 0);
            return in.consumeSystemWindowInsets();
        });
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        appBar = new LinearLayout(this);
        appBar.setGravity(Gravity.CENTER_VERTICAL);
        appBar.setPadding(dp(16), dp(12), dp(12), dp(12));
        barBack = text("←  ", 22, Color.WHITE); barBack.setTypeface(Typeface.DEFAULT_BOLD);
        barBack.setContentDescription("Back to main tab");
        barBack.setMinimumWidth(dp(48)); barBack.setMinimumHeight(dp(48)); barBack.setGravity(Gravity.CENTER_VERTICAL);
        barBack.setOnClickListener(v -> show(tab));
        appBar.addView(barBack);
        barTitle = text("", 22, Color.WHITE); barTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appBar.addView(barTitle, new LinearLayout.LayoutParams(0, -2, 1));
        barLive = text("", 11, Color.WHITE); barLive.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable lg = new GradientDrawable(); lg.setColor(0x55000000); lg.setCornerRadius(dp(10)); barLive.setBackground(lg);
        barLive.setPadding(dp(8), dp(3), dp(8), dp(3));
        appBar.addView(barLive);
        root.addView(appBar, new LinearLayout.LayoutParams(-1, -2));

        scroll = new LiveScroll(this);
        scroll.whenRests = this::pageRests;
        scroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        tabBar = new LinearLayout(this);
        tabBar.setBackgroundColor(card);
        tabBar.setPadding(0, dp(4), 0, dp(4));
        root.addView(tabBar, new LinearLayout.LayoutParams(-1, dp(64)));
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            LinearLayout it = new LinearLayout(this);
            it.setOrientation(LinearLayout.VERTICAL); it.setGravity(Gravity.CENTER);
            TextView ic = text(ICONS[i], 18, fg); ic.setGravity(Gravity.CENTER); ic.setPadding(dp(14), dp(2), dp(14), dp(2));
            TextView lb = text(TABS[i], 11, sub); lb.setGravity(Gravity.CENTER);
            it.setContentDescription(TABS[i]);
            it.setFocusable(true);
            ic.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            lb.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            it.addView(ic); it.addView(lb);
            it.setOnClickListener(v -> show(t));
            tabBar.addView(it, new LinearLayout.LayoutParams(0, -1, 1));
        }
        setContentView(root);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(card);
        show(getIntent().getIntExtra("tab", 0));
    }

    /** Set while the app is on screen; the floating overlay hides then (the app bar shows the same live numbers). */
    static volatile MainActivity onScreen;
    @Override protected void onResume() { super.onResume(); onScreen = this; h.removeCallbacks(refresh); liveBar(snap());
        long age = shown == null ? 0 : System.currentTimeMillis() - shown.now;
        h.postDelayed(refresh, age < 0 || age > 5000 ? 300 : 3000); }
    @Override protected void onPause() { super.onPause(); if (onScreen == this) onScreen = null; h.removeCallbacks(refresh); scroll.reset(); }
    @Override protected void onDestroy() { stopped = true; worker.shutdown(); super.onDestroy(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); show(i.getIntExtra("tab", tab)); }
    @Override public void onBackPressed() { if (page != null) show(tab); else super.onBackPressed(); }
    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] r) { super.onRequestPermissionsResult(rc, p, r); if (page != null) open(page); }

    void palette() {
        String t = prefs.s(Prefs.THEME, "system");
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = t.equals("dark") || t.equals("amoled") || (t.equals("system") && night);
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        if (t.equals("amoled")) { bg = Color.BLACK; card = 0xFF0E0E11; card2 = 0xFF17171C; fg = 0xFFEDEDED; sub = 0xFF9A9A9A; track = 0xFF26262C; }
        else if (dark) { bg = 0xFF111318; card = 0xFF1C1F26; card2 = 0xFF262A33; fg = 0xFFE8EAED; sub = 0xFF9AA0A6; track = 0xFF333844; }
        else { bg = 0xFFF2F4F8; card = Color.WHITE; card2 = 0xFFF3F5FA; fg = 0xFF111827; sub = 0xFF6B7280; track = 0xFFE5E8EF; }
        accent = Views.GREEN; good = 0xFF16A34A; warn = 0xFFD97706; bad = 0xFFDC2626;
    }

    // ---------------- UI helpers ----------------
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    GradientDrawable round(int color, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(r)); return g; }

    /** While the Now screen is refreshed: the view this step made before. Otherwise null, and the step makes a new one. */
    <T> T old(String key) { return slots == null ? null : slots.<T>reuse(key); }
    <T> T keep(String key, T view) { return slots == null ? view : slots.made(key, view); }

    static void put(TextView t, CharSequence s) { if (!android.text.TextUtils.equals(t.getText(), s)) t.setText(s); }
    static void tint(TextView t, int color) { if (t.getCurrentTextColor() != color) t.setTextColor(color); }

    LinearLayout card(String title) {
        LinearLayout was = old("card:" + title);
        if (was != null) return was;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(round(card, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12);
        content.addView(c, lp);
        if (title != null) { TextView t = text(title, 17, fg); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, 0, 0, dp(8)); c.addView(t); }
        return keep("card:" + title, c);
    }

    void section(String title) {
        if (old("section:" + title) != null) return;
        TextView t = text(title, 19, fg); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(dp(4), dp(20), 0, dp(2));
        content.addView(keep("section:" + title, t));
    }

    TextView text(String s, float sp, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); return t;
    }

    /** One line of text inside a card. */
    TextView line(LinearLayout c, String key, String s, float sp, int color) {
        TextView t = old("line:" + key);
        if (t != null) { put(t, s); tint(t, color); return t; }
        t = text(s, sp, color); c.addView(t);
        return keep("line:" + key, t);
    }

    TextView chip(ViewGroup parent, String s, int color) {
        TextView was = old("chip");
        if (was != null) {
            put(was, s);
            if (was.getCurrentTextColor() != color) { was.setTextColor(color); was.setBackground(round(Views.alpha(color, 0x2E), 14)); }
            return was;
        }
        TextView t = text(s, 12, color); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(round(Views.alpha(color, 0x2E), 14)); t.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(6); lp.bottomMargin = dp(4);
        if (parent != null) parent.addView(t, lp);
        return keep("chip", t);
    }

    /** A chip that does something when tapped: room for a fingertip, and its name is spoken as a button. */
    TextView choice(TextView t, boolean on, View.OnClickListener l) {
        t.setTextSize(14); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(44)); t.setMinWidth(dp(48)); t.setPadding(dp(14), dp(8), dp(14), dp(8));
        t.setSelected(on); t.setOnClickListener(l);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i); i.setClassName("android.widget.Button");
            }
        });
        return t;
    }

    LinearLayout chipRow(LinearLayout parent) {
        LinearLayout was = old("chips");
        if (was != null) return was;
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = new LinearLayout(this); hs.addView(r); parent.addView(hs); return keep("chips", r);
    }

    void legend(LinearLayout c, String[] names, int[] colors) {
        if (old("legend") != null) return;
        LinearLayout r = new LinearLayout(this); r.setPadding(0, dp(6), 0, dp(4));
        for (int i = 0; i < names.length; i++) {
            TextView t = text("●  " + names[i] + "     ", 12, sub);
            SpannableStringBuilder b = new SpannableStringBuilder(t.getText());
            b.setSpan(new ForegroundColorSpan(colors[i]), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(b); r.addView(t);
        }
        c.addView(keep("legend", r));
    }

    LinearLayout grid() {
        LinearLayout was = old("grid");
        if (was != null) return was;
        LinearLayout g = new LinearLayout(this); g.setOrientation(LinearLayout.VERTICAL);
        content.addView(g, new LinearLayout.LayoutParams(-1, -2));
        return keep("grid", g);
    }

    /** A coloured stat tile: label, big value + unit, coloured line under it. Two per row. */
    LinearLayout tile(LinearLayout g, String label, String value, String unit, String line, int lineColor) {
        String key = "tile:" + label + (line == null ? "" : "+");
        LinearLayout was = old(key);
        if (was != null) {
            put((TextView) was.getChildAt(1), value(value, unit));
            if (line != null) { TextView l = (TextView) was.getChildAt(2); put(l, line); tint(l, lineColor); }
            return was;
        }
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(12), dp(14), dp(12)); t.setBackground(round(card, 18));
        t.addView(text(label, 13, sub));
        TextView v = text("", 26, fg); v.setText(value(value, unit)); v.setPadding(0, dp(2), 0, dp(1)); t.addView(v);
        if (line != null) { TextView l = text(line, 12, lineColor); l.setTypeface(Typeface.DEFAULT_BOLD); t.addView(l); }
        LinearLayout row = g.getChildCount() == 0 ? null : (LinearLayout) g.getChildAt(g.getChildCount() - 1);
        if (row != null && row.getChildCount() == 2 && row.getChildAt(1).getTag() != null) {
            row.removeViewAt(1);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1); lp.leftMargin = dp(10);
            row.addView(t, lp);
        } else {
            row = new LinearLayout(this);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = dp(10);
            g.addView(row, rp);
            row.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
            View spacer = new View(this); spacer.setTag("spacer");
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -1, 1); sp.leftMargin = dp(10);
            row.addView(spacer, sp);
        }
        return keep(key, t);
    }

    /** A bold value with its unit in smaller letters. */
    static CharSequence value(String value, String unit) {
        SpannableStringBuilder b = new SpannableStringBuilder(value);
        b.setSpan(new StyleSpan(Typeface.BOLD), 0, value.length(), 0);
        if (unit != null && !unit.isEmpty()) { int st = b.length(); b.append(unit.startsWith("%") || unit.startsWith("°") ? unit : " " + unit); b.setSpan(new AbsoluteSizeSpan(14, true), st, b.length(), 0); }
        return b;
    }

    void row(LinearLayout c, String label, String value) { row(c, label, value, null); }

    /** label … value [badge]. badge colours: Measured/Works green, Estimated amber, other grey. */
    void row(LinearLayout c, String label, String value, String badge) {
        String key = "row:" + label + "|" + badge;
        LinearLayout was = old(key);
        if (was != null) { put((TextView) was.getChildAt(1), value); return; }
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, dp(5), 0, dp(5));
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = text(label, 14, sub);
        r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = text(value, 14, fg); v.setGravity(Gravity.END); v.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(v, new LinearLayout.LayoutParams(0, -2, 1.3f));
        if (badge != null) r.addView(badge(badge));
        c.addView(keep(key, r));
    }

    TextView badge(String b) {
        TextView t = text(b, 10, Color.WHITE);
        int col = b.equals(Features.WORKS) || b.equals("Measured") || b.equals(CapacityModel.VERIFIED) || b.equals("System") ? Views.GREEN
                : b.equals(Features.EST) || b.equals(CapacityModel.ESTIMATED) || b.equals("Model") ? Views.AMBER
                : b.equals(Features.NO) || b.equals(Features.LIMITED) ? 0xFF6B7280 : Views.BLUE;
        t.setBackground(round(col, 8)); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(7), dp(2), dp(7), dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(6); t.setLayoutParams(lp);
        return t;
    }

    void note(LinearLayout c, String s) { TextView was = old("note"); if (was != null) { put(was, s); return; }
        TextView t = text(s, 12, sub); t.setPadding(0, dp(4), 0, dp(2)); c.addView(keep("note", t)); }
    void noteOut(String s) { TextView was = old("noteOut"); if (was != null) { put(was, s); return; }
        TextView t = text(s, 12, sub); t.setPadding(dp(4), dp(6), dp(4), 0); content.addView(keep("noteOut", t)); }

    Button button(LinearLayout c, String label, View.OnClickListener l) {
        Button was = old("button:" + label);
        if (was != null) return was;
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setOnClickListener(l);
        b.setTextColor(ACCENT[tab]); b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(Views.alpha(ACCENT[tab], 0x22), 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); b.setMinHeight(dp(48)); b.setMinimumHeight(dp(48)); lp.topMargin = dp(8);
        c.addView(b, lp);
        return keep("button:" + label, b);
    }

    void toggle(LinearLayout c, String label, String key, boolean def, Runnable after) {
        Switch s = new Switch(this);
        s.setText(label); s.setTextColor(fg); s.setTextSize(14); s.setChecked(prefs.b(key, def));
        s.setPadding(0, dp(6), 0, dp(6)); s.setMinHeight(dp(50));
        s.setOnCheckedChangeListener((v, on) -> { prefs.put(key, on); if (after != null) after.run(); });
        c.addView(s);
    }

    void number(LinearLayout c, String label, String key, int def, String unit) {
        LinearLayout r = new LinearLayout(this); r.setPadding(0, dp(8), 0, dp(8)); r.setGravity(Gravity.CENTER_VERTICAL); r.setMinimumHeight(dp(50));
        r.addView(text(label, 14, fg), new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = chip(r, prefs.i(key, def) + (unit.startsWith(":") ? "" : " ") + unit, ACCENT[tab]);
        r.setOnClickListener(x -> ask(label, String.valueOf(prefs.i(key, def)), true, s -> {
            try { prefs.put(key, Integer.parseInt(s.trim())); } catch (NumberFormatException ignored) { }
            if (page != null) open(page); else show(tab);
        }));
        c.addView(r);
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

    /** Samples since `from` (at most 3 days), cached for 20 s. */
    List<Db.Sample> samples(long from) {
        long now = System.currentTimeMillis();
        from = Math.max(from, now - 3 * Stats.DAY);
        if (cache == null || now - cacheTs > 20_000 || from < cacheFrom) {
            cacheFrom = Math.min(from, now - Stats.DAY);
            cache = Db.get(this).samples(cacheFrom, Long.MAX_VALUE); cacheTs = now;
        }
        if (from <= cacheFrom) return cache;
        int i = 0; while (i < cache.size() && cache.get(i).ts < from) i++;
        return cache.subList(i, cache.size());
    }

    void liveBar(BatteryReader.Snap s) {
        double w = s.powerW();
        put(barLive, (s.level>=0?s.level+"%":"—") + "  " + Stats.f0(s.currentMa) + " mA  " + (Double.isNaN(w) ? "" : ChargeDisplayValues.watts(w) + "  ") + Stats.f1(s.tempC) + "°C");
    }

    void bar(String title, boolean back) {
        int[] g = GRAD[tab];
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, g);
        appBar.setBackground(d);
        barTitle.setText(title);
        barBack.setVisibility(back ? View.VISIBLE : View.GONE);
    }

    void show(int t) {
        tab = t; page = null;
        for (int i = 0; i < tabBar.getChildCount(); i++) {
            LinearLayout it = (LinearLayout) tabBar.getChildAt(i);
            TextView ic = (TextView) it.getChildAt(0), lb = (TextView) it.getChildAt(1);
            boolean on = i == t;
            ic.setBackground(on ? round(Views.alpha(ACCENT[i], 0x33), 14) : null);
            lb.setTextColor(on ? ACCENT[i] : sub);
            lb.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        bar(t == 0 ? "Battery Monitor" : TABS[t], false);
        render();
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    void render() {
        ready = null;
        if (tab == 0 && page == null) { fillNow(NowData.load(this, prefs, shown)); return; }
        content.removeAllViews();
        nowParts.begin(false);   // the Now screen's parts are gone; let them be freed
        try {
            if (page != null) { renderPage(); return; }
            switch (tab) {
                case 1: usage(); break;
                case 2: health(); break;
                case 3: history(); break;
                case 4: tools(); break;
                default: settings();
            }
        } catch (RuntimeException e) {
            android.util.Log.e("battery", "tab " + tab + " " + page, e);
            note(card("Something went wrong"), String.valueOf(e));
        }
    }

    // ================= NOW =================
    /** Fills the screen the first time. On a refresh every step below hands back the view it made before, with the new value. */
    void now(NowData d) {
        BatteryReader.Snap s = d.s;
        Calibrator cal = d.cal;
        NowData.History past = d.h;
        CapacityModel.Result cap = past.cap;
        double c = past.capacity;
        boolean plugged = s.isPlugged(), cur = !Double.isNaN(s.currentMa);
        double w = s.powerW();
        long now = past.at;
        boolean newPast = shown == null || shown.h != past;   // the history charts are drawn again only when the history was

        LinearLayout hd = card(null);
        LinearLayout chips = chipRow(hd);
        chip(chips, plugged ? (s.isFull() ? "✓ Full" : s.isCharging() ? "⚡ Charging" : "Plugged in · not charging") : "▼ Discharging", plugged ? Views.GREEN : Views.CORAL);
        if (plugged) chip(chips, s.plugLabel(), Views.TEAL);
        if (plugged && s.isCharging() && !Double.isNaN(w)) chip(chips, "Battery-side power", Views.AMBER);
        chip(chips, d.saver ? "🍃 Battery saver" : "Normal mode", d.saver ? Views.LIME : Views.BLUE);
        String under;
        if (plugged) {
            long ttf = !s.isCharging() ? -1 : s.chargeTimeRemainingMs > 0 ? s.chargeTimeRemainingMs : d.historyFull;
            under = s.isFull() ? "Fully charged" : ttf > 0 ? (s.chargeTimeRemainingMs>0?"Android est. ":"History to 100%: ") + Stats.dur(ttf) : "";
        } else {
            double hh = cur && cal.confident() && s.level>=0 && s.currentMa < -5 && c > 0 ? s.level / 100.0 * c / -s.currentMa : Stats.hoursLeftFromHistory(past.rates, s.level);
            under = Double.isNaN(hh) ? "" : "About " + Stats.dur((long) (hh * Stats.HOUR)) + " left";
        }
        int marker = plugged && prefs.b(Prefs.A_CUSTOM, true) ? prefs.i(Prefs.A_CUSTOM_LVL, 80) : -1;
        Views.Ring ring = old("ring");
        if (ring == null) {
            ring = keep("ring", new Views.Ring(this).style(track, fg, sub, false, 230));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2); rl.gravity = Gravity.CENTER_HORIZONTAL; rl.topMargin = dp(4);
            hd.addView(ring, rl);
        }
        ring.set(s.level, plugged, marker, s.level>=0?s.level+"%":"—", plugged ? (s.isFull() ? "FULL" : s.isCharging() ? "CHARGING" : "NOT CHARGING") : "ON BATTERY", under);
        if (!plugged) {
            Stats.Rates r = past.rates;
            TextView lt = line(hd, "remaining", "Estimated time remaining", 14, fg); lt.setTypeface(Typeface.DEFAULT_BOLD); lt.setGravity(Gravity.CENTER); lt.setPadding(0, dp(6), 0, dp(4));
            LinearLayout lr = old("remaining chips");
            if (lr == null) { lr = keep("remaining chips", new LinearLayout(this)); lr.setGravity(Gravity.CENTER); hd.addView(lr); }
            double on = s.level>=0 && r.onPctH > 0 ? s.level / r.onPctH : Double.NaN, off = s.level>=0 && r.offPctH > 0 ? s.level / r.offPctH : Double.NaN, mix = Stats.hoursLeftFromHistory(r, s.level);
            chip(lr, "☀ " + (Double.isNaN(on) ? "—" : Stats.dur((long) (on * Stats.HOUR))), Views.ORANGE);
            chip(lr, "🌙 " + (Double.isNaN(off) ? "—" : Stats.dur((long) (off * Stats.HOUR))), Views.PURPLE);
            chip(lr, "◐ " + (Double.isNaN(mix) ? "—" : Stats.dur((long) (mix * Stats.HOUR))), Views.BLUE);
            TextView k = line(hd, "remaining key", Double.isNaN(on) && Double.isNaN(off) ? "Needs a few hours of history (14-day averages)." : "☀ screen on · 🌙 screen off · ◐ your usual mix (14-day averages)", 11, sub);
            k.setGravity(Gravity.CENTER);
        }

        if (plugged) {
            LinearLayout cs = card(null);
            button(cs, "Configure automatic charging display", v -> { show(4); open("aod"); });
        }
        section(plugged ? "Charge status" : "Battery now");
        LinearLayout g = grid();
        String curBadge = cur ? (cal.confident() ? "Device-reported, normalized" : "Provisional · documented unit") : "Unavailable";
        tile(g, "Net battery current", cur ? ChargeDisplayValues.current(s.currentMa) : "—", "", curBadge, plugged ? Views.GREEN : Views.CORAL);
        tile(g, "Net battery power", ChargeDisplayValues.watts(w), "", "Calculated · current × voltage", Views.AMBER);
        tile(g, "Temperature", Stats.f1(s.tempC), "°C", Double.isFinite(s.tempC) ? "Device-reported" : "Unavailable", s.tempC >= 40 ? Views.CORAL : s.tempC >= 35 ? Views.ORANGE : Views.TEAL);
        tile(g, "Voltage", Stats.f0(s.voltageMv), "mV", Double.isFinite(s.voltageMv) ? "Device-reported" : "Unavailable", Views.BLUE);
        if (s.counterUah != BatteryReader.NONE) tile(g, "Charge in battery", Stats.f0(s.counterUah / 1000.0), "mAh", "Fuel gauge", Views.PURPLE);
        if(s.energyNwh!=BatteryReader.NONE)tile(g,"Remaining battery energy",Stats.f2(s.energyNwh/1e9),"Wh","Device-reported gauge",Views.PURPLE);
        if(s.rawCurrentAvg!=BatteryReader.NONE)
            tile(g,"System average current",ChargeDisplayValues.current(ChargeDisplayValues.avgMa(s.rawCurrentAvg,cal,s.isPlugged(),s.isCharging())),"",cal.confident()?"Device average · window varies":"Provisional device average",Views.CYAN);
        if (s.maxChargeCurrentUa != BatteryReader.NONE && plugged)
            tile(g, "Charger limit reported", Stats.f1(s.maxChargeCurrentUa / 1e6), "A", s.maxChargeVoltageUv != BatteryReader.NONE ? "at " + Stats.f1(s.maxChargeVoltageUv / 1e6) + " V (reported)" : "reported", Views.CYAN);

        LinearLayout quality=card("Data quality & calibration");
        row(quality,"Sample received",Stats.dur(Math.max(0,android.os.SystemClock.elapsedRealtime()-s.elapsed))+" ago","Poll age; hardware update age unknown");
        row(quality,"Units",cal.unitLabel());
        row(quality,"Direction",cal.signLabel());
        row(quality,"Capacity inputs",cap.sessions+" usable · "+cap.pairedSessions+" paired","Repeatability only");
        if(Double.isFinite(cap.roundingLow))row(quality,"1-point SOC sensitivity",Stats.f0(cap.roundingLow)+"–"+Stats.f0(cap.roundingHigh)+" mAh","Illustration; not total error bounds");
        float usbW=prefs.f("usb_meter_w",-1), usbMin=prefs.f("usb_meter_minutes",0);
        row(quality,"USB input watts",usbW>=0?Stats.f2(usbW)+" W":"Unavailable","Manual external-meter reading; not from Android");
        if(usbW>=0&&usbMin>0)row(quality,"External input energy",Stats.f2(usbW*usbMin/60.0)+" Wh","Manual average × duration; recorded "+new Date(prefs.l("usb_meter_recorded",0)).toString());
        button(quality,"Record external USB meter",v->ask("USB meter average input watts","",false,wText->{
            try {
                double inputW=Double.parseDouble(wText.trim());if(!Double.isFinite(inputW)||inputW<0||inputW>300)throw new NumberFormatException();
                ask("Measured interval in minutes","",false,mText->{try{double minutes=Double.parseDouble(mText.trim());if(!Double.isFinite(minutes)||minutes<=0||minutes>1440)throw new NumberFormatException();
                    prefs.put("usb_meter_w",(float)inputW);prefs.put("usb_meter_minutes",(float)minutes);prefs.put("usb_meter_recorded",System.currentTimeMillis());show(0);
                }catch(NumberFormatException ex){Toast.makeText(this,"Enter a duration above zero, up to 1440 minutes.",Toast.LENGTH_LONG).show();}});
            }catch(NumberFormatException ex){Toast.makeText(this,"Enter a measured value between 0 and 300 watts.",Toast.LENGTH_LONG).show();}
        }));
        if(usbW>=0)button(quality,"Clear external meter record",v->{prefs.put("usb_meter_w",null);prefs.put("usb_meter_minutes",null);prefs.put("usb_meter_recorded",null);show(0);});
        if(s.isCharging()&&s.isPlugged()){
            int target=past.target;
            ScientificMetrics.Estimate fc=past.toTarget;
            row(quality,"Selected target "+target+"%",fc.median>0?Stats.dur(fc.median):"Learning / target reached","History projection, not enforced charge limit");
            if(fc.median>0)row(quality,"Observed range",Stats.dur(fc.low)+"–"+Stats.dur(fc.high),fc.observations+" observed SOC edges · not confidence interval");
            ScientificMetrics.Estimate full=past.toFull;
            if(full.median>0)row(quality,"History projection to 100%",Stats.dur(full.median),"Assumes charging continues, no limit");
            note(quality,"Forecast uses comparable charger source, screen state and temperature; gaps and pauses are excluded. The target is the app’s alert setting, not Android’s charging cap.");
        }
        // the current run, split by screen state
        Stats.Run run = past.run;
        if (run.startLevel >= 0 && run.ms() > 0 && run.onMs+run.offMs>=run.ms()*0.9) {
            SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.US);
            if (plugged) {
                section("Since plugged in");
                LinearLayout g2 = grid();
                tile(g2, "Charged", (run.pct() >= 0 ? "+" : "") + run.pct(), "%", Stats.f0(run.mah()) + " mAh (covered intervals) in " + Stats.dur(run.ms()), Views.GREEN);
                tile(g2, "Plugged in since", hm.format(new Date(run.startTs)), "", "from " + run.startLevel + "%", Views.TEAL);
                tile(g2, "Average speed", Stats.f1(Stats.Run.perH(run.pct(), run.ms())), "%/h", Stats.f0(Stats.Run.perH(run.mah(), run.ms())) + " mA average", Views.AMBER);
                long ttfA = s.isCharging() ? s.chargeTimeRemainingMs : -1;
                long ttfO = d.historyFull;
                tile(g2, "Est. time to full", ttfA > 0 ? Stats.dur(ttfA) : ttfO > 0 ? Stats.dur(ttfO) : s.isFull() ? "Full" : "—",
                        "", ttfA > 0 ? "Android estimate" : ttfO > 0 ? "History projection to 100%; no charge limit assumed" : "Not reported", Views.BLUE);
                tile(g2, "Screen on", Stats.f1(Stats.Run.perH(run.onPct, run.onMs)), "%/h", Stats.f0(Stats.Run.perH(run.onMah, run.onMs)) + " mA · " + Stats.dur(run.onMs), Views.ORANGE);
                tile(g2, "Screen off", Stats.f1(Stats.Run.perH(run.offPct, run.offMs)), "%/h", Stats.f0(Stats.Run.perH(run.offMah, run.offMs)) + " mA · " + Stats.dur(run.offMs), Views.PURPLE);
                noteOut("Compare the same level, temperature, workload and cable. Screen-off is not a guarantee of equal workload. mAh " + (run.fromCounter ? "from the phone's fuel gauge." : "from % × capacity (estimated)."));
            } else {
                section("Since unplug");
                Stats.Window win = past.win;
                LinearLayout g2 = grid();
                tile(g2, "Screen on", Stats.f0(run.onPct), "%", Stats.f0(run.onMah) + " mAh in " + Stats.dur(run.onMs), Views.ORANGE);
                tile(g2, "Screen off", Stats.f0(run.offPct), "%", Stats.f0(run.offMah) + " mAh in " + Stats.dur(run.offMs), Views.PURPLE);
                if (win != null && win.deepSleepMs >= 0)
                    tile(g2, "In deep sleep for", Stats.dur(win.deepSleepMs), "", win.screenOffMs > 0 ? Stats.f0(Math.min(100, 100.0 * win.deepSleepMs / win.screenOffMs)) + "% of screen-off time" : "", Views.BLUE);
                tile(g2, "Right now", cur ? Stats.f0(Math.abs(s.currentMa)) : "—", "mA", Double.isNaN(w) ? "" : Stats.f2(Math.abs(w)) + " W", Views.CORAL);
                tile(g2, "Screen-on speed", Stats.f1(Stats.Run.perH(run.onPct, run.onMs)), "%/h", Stats.f0(Stats.Run.perH(run.onMah, run.onMs)) + " mA", Views.ORANGE);
                tile(g2, "Screen-off speed", Stats.f1(Stats.Run.perH(run.offPct, run.offMs)), "%/h", Stats.f0(Stats.Run.perH(run.offMah, run.offMs)) + " mA", Views.PURPLE);
                tile(g2, "Combined", Stats.f1(Stats.Run.perH(run.onPct + run.offPct, run.onMs + run.offMs)), "%/h", Stats.f0(Stats.Run.perH(run.mah(), run.onMs + run.offMs)) + " mA", Views.TEAL);
                noteOut("Based on covered sample intervals since you unplugged. mAh " + (run.fromCounter ? "from the phone's fuel gauge." : "from % × capacity (estimated)."));
            }
        }

        LinearLayout day = card("Last 24 hours");
        Views.LevelBars bars = old("level bars");
        if (bars == null) { bars = keep("level bars", new Views.LevelBars(this, sub)); day.addView(bars); }
        if (newPast) bars.set(past.day, now - Stats.DAY, now, 48);
        legend(day, new String[]{"Charging", "Screen on", "Screen off"}, new int[]{Views.GREEN, Views.BLUE, Views.PURPLE});
        Views.Lanes lanes = old("lanes");
        if (lanes == null) { lanes = keep("lanes", new Views.Lanes(this, fg, track)); day.addView(lanes); }
        if (newPast) lanes.set(past.lanes, now - Stats.DAY, now);
        note(day, "Deep sleep / awake come from Android's sleep clock between samples (about 1-minute steps). Grey = the app was not running.");

        LinearLayout chart = card("Last 2 hours");
        line(chart, "current chart", "Net battery current (positive = into the battery)", 12, sub);
        ChartView ma = old("current");
        if (ma == null) { ma = keep("current", new ChartView(this, Views.BLUE, sub)); chart.addView(ma); }
        line(chart, "temperature chart", "Battery sensor temperature", 12, sub);
        ChartView tc = old("temperature");
        if (tc == null) { tc = keep("temperature", new ChartView(this, Views.ORANGE, sub)); chart.addView(tc); }
        if (newPast) {
            ma.timeSeries(past.ma, past.times, now - 2 * Stats.HOUR, now, "mA");
            tc.timeSeries(past.temp, past.times, now - 2 * Stats.HOUR, now, "°C");
        }
        note(chart, "Horizontal spacing shows elapsed time since each reading. Breaks are missing readings, not zero.");

        LinearLayout ch = card("Test your charger");
        row(ch, "Name in use", prefs.s(Prefs.CHARGER, "(not named)"));
        button(ch, "Name this charger or cable", v -> ask("Charger / cable name", prefs.s(Prefs.CHARGER, ""), false, n -> { prefs.put(Prefs.CHARGER, n.trim().isEmpty() ? null : n.trim()); show(0); }));
        button(ch, "Run 60-second benchmark", v -> benchmark());
        note(ch, "For a fair comparison: same battery level range (20–60 % is best), screen off or the same apps open. Results are on the History tab.");

        tip();
        note(card("Labels"), "Measured = read from the phone or measured by this app. Estimated / model = worked out with the formula shown. Nothing on this screen is made up: when the phone does not report something it shows —.");
    }

    static final String[] TIPS = {
            "Keeping the battery between about 20 % and 80 % wears it less than going 0 → 100 % every day.",
            "Heat ages a battery fastest. Avoid charging under a pillow, in a hot car or while gaming.",
            "Fast charging is fine for top-ups. When you have time (overnight), a slower charger is gentler.",
            "Screen brightness is often the biggest drain. Auto-brightness and a dark theme on an OLED screen help.",
            "Low deep sleep with the screen off means something keeps the phone awake. Check Tools → Wakelocks.",
            "Capacity is estimated from suitable sessions. Agreement is repeatability, not a laboratory measurement.",
            "Wireless charging is slower and warmer than cable charging. Line the phone up with the pad's centre.",
            "Battery saver lowers background work and screen refresh. Turn it on early on long days."};

    void tip() {
        int d = (int) (System.currentTimeMillis() / Stats.DAY);
        if (prefs.i("tip_hidden", -1) == d || old("tip:" + d) != null) return;
        Slots parts = slots; slots = null;   // the tip never changes while it is shown, so it counts as one part
        LinearLayout t = card(null);
        t.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Views.alpha(Views.PURPLE, 0x55), Views.alpha(Views.PINK, 0x44)}));
        ((GradientDrawable) t.getBackground()).setCornerRadius(dp(20));
        LinearLayout r = new LinearLayout(this);
        chip(r, "Today's tip", Views.PURPLE);
        View sp = new View(this); r.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        TextView x = text("✕", 16, sub); x.setPadding(dp(10), 0, dp(4), 0); x.setOnClickListener(v -> { prefs.put("tip_hidden", d); render(); });
        r.addView(x); t.addView(r);
        TextView tx = text(TIPS[d % TIPS.length], 15, fg); tx.setPadding(0, dp(6), 0, 0); t.addView(tx);
        slots = parts; keep("tip:" + d, t);
    }

    /** Timeline lanes from samples and screen events. */
    static List<Views.Lane> lanes(android.content.Context c, List<Db.Sample> ss, long from, long to) {
        Views.Lane on = new Views.Lane("Screen on", Views.BLUE), off = new Views.Lane("Screen off", Views.PURPLE),
                deep = new Views.Lane("Deep sleep", Views.TEAL), awake = new Views.Lane("Awake (screen off)", Views.AMBER), chg = new Views.Lane("Charging", Views.GREEN);
        List<long[]> ons = Stats.screenOnIntervals(c, from, to, null);
        for (long[] iv : ons) merge(on.iv, iv[0], iv[1]);
        long cov = ss.isEmpty() ? to : Math.max(from, ss.get(0).ts), at = cov;
        for (long[] iv : ons) { if (iv[0] > at) merge(off.iv, at, iv[0]); at = Math.max(at, iv[1]); }
        if (at < to) merge(off.iv, at, to);
        for (int i = 1; i < ss.size(); i++) {
            Db.Sample p = ss.get(i - 1), q = ss.get(i);
            long dt = q.ts - p.ts; if (dt <= 0 || dt > 6 * Stats.HOUR) continue;
            if (p.plugged > 0 && q.plugged > 0) { if (dt < 15 * 60_000) merge(chg.iv, p.ts, q.ts); continue; }
            if (p.screen || q.screen) continue;
            long de = q.elapsed - p.elapsed, du = q.uptime - p.uptime;
            if (de <= 0 || du < 0) continue;
            if ((de - du) / (double) de > 0.5) merge(deep.iv, p.ts, q.ts); else merge(awake.iv, p.ts, q.ts);
        }
        List<Views.Lane> l = new ArrayList<>();
        l.add(on); l.add(off); l.add(deep); l.add(awake); l.add(chg);
        return l;
    }

    static void merge(List<long[]> l, long a, long b) {
        if (b <= a) return;
        if (!l.isEmpty() && a <= l.get(l.size() - 1)[1] + 90_000) { long[] x = l.get(l.size() - 1); x[1] = Math.max(x[1], b); }
        else l.add(new long[]{a, b});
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
                if (s.isCharging() && cal.confident() && Double.isFinite(s.currentMa) && s.currentMa>0 && Double.isFinite(s.voltageMv) && Double.isFinite(s.tempC)) {
                    sumMa += s.currentMa; double mw = s.currentMa * s.voltageMv / 1000; sumMw += mw; peak = Math.max(peak, mw); sumT += s.tempC; n++;
                }
                final int left = 59 - i;
                runOnUiThread(() -> status.setText("Measuring… " + left + " s left\nLive: " + Stats.f0(s.currentMa) + " mA"));
                try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
            }
            final String msg;
            if (unplugged) msg = "Unplugged during the test — nothing saved.";
            else if (n < 54) msg = "Insufficient valid, calibrated charging samples (need at least 54 of 60). Nothing saved.";
            else {
                double am = sumMa / n, aw = sumMw / n;
                Db.get(this).addBenchmark(label, s0.plugged, s0.level, am, aw, peak, sumT / n, 60);
                String verdict = "";
                if (s0.plugged == android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS)
                    verdict = "\nNet battery-side power does not identify the Qi charging profile or wall power.";
                msg = label + " at " + s0.level + " %:\n" + Stats.f0(am) + " mA average, " + Stats.f2(aw / 1000) + " W battery-side average ("+n+"/60 samples), " + Stats.f2(peak / 1000) + " W peak, " + Stats.f1(sumT / n) + " °C" + verdict;
            }
            runOnUiThread(() -> { status.setText(msg); d.setCancelable(true); d.setButton(AlertDialog.BUTTON_POSITIVE, "OK", (x, y) -> { }); d.dismiss();
                new AlertDialog.Builder(this).setTitle("Benchmark result").setMessage(msg).setPositiveButton("OK", null).show(); });
        }).start();
    }


    // ================= HEALTH =================
    void health() {
        BatteryReader.Snap s = snap();
        Stats.Health hh = Stats.health(this, s);
        List<Db.Session> ss = Db.get(this).sessions(null, 0);

        LinearLayout hd = card(null);
        boolean has = !Double.isNaN(hh.healthPct);
        int hp = has ? (int) Math.round(Math.min(100, hh.healthPct)) : 0;
        Views.Ring ring = new Views.Ring(this).style(track, fg, sub, false, 200).colors(Views.CORAL, Views.ORANGE, Views.AMBER, Views.LIME, Views.GREEN)
                .set(hp, false, -1, has ? Stats.f0(hh.healthPct) + "%" : "—", "CAPACITY RATIO", has ? hh.cap.confidence : "Learning from normal charging");
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2); rl.gravity = Gravity.CENTER_HORIZONTAL;
        hd.addView(ring, rl);
        int n = 0, pct = 0; double mah = 0;
        for (Db.Session x : ss) if (x.charge()) { n++; pct += Math.max(0, x.endLevel - x.startLevel); if (!Double.isNaN(x.mah)) mah += x.mah; }
        TextView b = text("", 13, sub); b.setGravity(Gravity.CENTER);
        SpannableStringBuilder sb = new SpannableStringBuilder("Based on ");
        int a = sb.length(); sb.append(n + " charges"); sb.setSpan(new ForegroundColorSpan(Views.GREEN), a, sb.length(), 0);
        sb.append(" with "); a = sb.length(); sb.append(pct + "%"); sb.setSpan(new ForegroundColorSpan(Views.GREEN), a, sb.length(), 0);
        sb.append(" charged for "); a = sb.length(); sb.append(Stats.f0(mah) + " mAh"); sb.setSpan(new ForegroundColorSpan(Views.GREEN), a, sb.length(), 0);
        sb.append(" total. " + hh.cap.sessions + " valid measurements.");
        b.setText(sb); hd.addView(b);

        LinearLayout g = grid();
        tile(g, "Capacity estimate", Double.isNaN(hh.cap.capacityMah) ? "—" : Stats.f0(hh.cap.capacityMah), "mAh", hh.cap.confidence, Views.GREEN);
        tile(g, "Design capacity", hh.design > 0 ? "" + hh.design : "—", "mAh", hh.design > 0 ? (hh.designFromSystem ? "From the phone" : "Entered by you") : "Unknown", Views.BLUE);
        if (!Double.isNaN(hh.cap.counterMah)) tile(g, "Gauge-based estimate", Stats.f0(hh.cap.counterMah), "mAh", "Estimated", Views.PURPLE);
        if (hh.sohPct > 0) tile(g, "Android's own health", "" + hh.sohPct, "%", "System", Views.TEAL);
        tile(g, "Cycles", Stats.f1(hh.cycles), "", hh.cyclesFromSystem ? "Android-reported" : "Equivalent cycles recorded by app", Views.AMBER);
        tile(g, "Samples at or above 40 °C", Double.isNaN(hh.hotFraction) ? "—" : Stats.f1(hh.hotFraction * 100), "%", "Last 30 days", Views.CORAL);
        tile(g, "Android health flag", BatteryReader.healthName(s.health), "", s.technology == null ? "System" : s.technology, Views.CYAN);
        if (has) {
            LinearLayout m = card(null);
            row(m, "Capacity ratio (estimate ÷ design)", Stats.f0(hh.healthPct) + " %", hh.cap.confidence);
            m.addView(new Views.Meter(this, hh.healthPct / 100, Views.levelColor(hp)));
            if (!Double.isNaN(hh.cap.spreadPct)) row(m, "Spread between charges", Stats.f1(hh.cap.spreadPct) + " %");
            if(Double.isFinite(hh.cap.roundingLow))row(m,"SOC-step sensitivity",Stats.f0(hh.cap.roundingLow)+"–"+Stats.f0(hh.cap.roundingHigh)+" mAh","Illustration only; no calibrated accuracy range");
            note(m, hh.cap.why);
        }
        if (hh.designFromSystem && hh.design > 0) noteOut("Design capacity comes from the phone's power profile, which some makers leave at a placeholder. Check it against the spec sheet; you can change it in Settings.");
        if (hh.design <= 0) button(card(null), "Enter design capacity", v -> ask("Design capacity (mAh, from the spec sheet)", "", true, x -> { try { prefs.put(Prefs.DESIGN_MAH, Integer.parseInt(x.trim())); } catch (NumberFormatException ignored) { } show(2); }));
        if (Build.VERSION.SDK_INT >= 34 && hh.sohPct <= 0 && !SysTools.hasBatteryStats(this))
            noteOut("Android 14+ can report its own health % to apps granted BATTERY_STATS over ADB (see Tools → ADB).");

        // capacity per charge
        LinearLayout sc = card("Battery capacity per charge");
        note(sc, "Each dot is an estimate from one monitored charge after the method update. Green dots contribute to the latest estimate. Dashed blue line = design capacity.");
        List<double[]> pts = new ArrayList<>();
        int used = 0;
        for (int i = ss.size() - 1; i >= 0; i--) {
            Db.Session x = ss.get(i);
            double y = !Double.isNaN(x.capCoulomb) ? x.capCoulomb : x.capCounter;
            if (!x.charge() || Double.isNaN(y) || x.startTs < prefs.l(Stats.METHOD_START, Long.MAX_VALUE)) continue;
            pts.add(new double[]{x.span > 0 ? x.span : x.endLevel - x.startLevel, y, used++ < 10 ? 1 : 0});
        }
        sc.addView(new Views.Scatter(this, sub).set(pts, hh.design > 0 ? hh.design : Double.NaN, "Charged in one go (%)", "mAh"));

        note(card("How capacity is estimated"), "The app integrates signed battery current between reported percentage changes, then scales the covered change to a full charge. Phone sampling, rounding, battery temperature and gauge behavior limit accuracy. The charge counter provides a comparison from the same phone, not an independent laboratory test. No capacity-loss or failure prediction is made.");
    }

    // ================= USAGE =================
    void usage() {
        BatteryReader.Snap s = snap();
        CapacityModel.Result cap = Stats.capacity(this);
        double c = capOrDesign(cap);
        long now = System.currentTimeMillis(), today = Stats.startOfDay(now);

        section(prefs.b("unplug_seen", false) ? "Since last charge" : "Since monitoring started");
        Stats.Window w = Stats.sinceUnplug(this, s, c);
        if (w == null) noteOut(s.isPlugged() ? "Charging now. Figures start when you unplug." : "Waiting for the first unplug.");
        else {
            LinearLayout g = grid();
            tile(g, "Used", "" + (w.startLevel - w.endLevel), "%", Double.isNaN(w.mahUsed) ? "in " + Stats.dur(w.durationMs) : Stats.f0(w.mahUsed) + " mAh · " + (w.mahSource.startsWith("fuel") ? "gauge-reported change" : "estimated"), Views.CORAL);
            tile(g, "Average drain", Stats.f2(w.pctPerHour()), "%/h", Double.isNaN(w.avgMa()) ? "" : Stats.f0(w.avgMa()) + " mA", Views.ORANGE);
            tile(g, "Screen on", Stats.dur(w.screenOnMs), "", w.durationMs > 0 ? Stats.f0(100.0 * w.screenOnMs / w.durationMs) + "% of the time" : "", Views.BLUE);
            tile(g, "Screen off", Stats.dur(w.screenOffMs), "", "Measured", Views.PURPLE);
            tile(g, "Deep sleep", w.deepSleepMs < 0 ? "—" : Stats.f0(100.0 * w.deepSleepMs / Math.max(1, w.durationMs)), w.deepSleepMs < 0 ? "" : "%", w.deepSleepMs < 0 ? "Phone restarted" : Stats.dur(w.deepSleepMs), Views.TEAL);
            tile(g, "Unplugged", Stats.dur(w.durationMs), "ago", "at " + w.startLevel + "%", Views.GREEN);
            noteOut("Deep sleep = time passed minus time the CPU was awake (Android's elapsed and uptime clocks). Only recorded intervals are covered.");
        }
        Stats.Rates r = Stats.rates(this);
        section("Average battery use (14 days)");
        LinearLayout g = grid();
        tile(g, "Screen on", Double.isNaN(r.onPctH) ? "—" : Stats.f1(r.onPctH), "%/h", Double.isNaN(r.onPctH) ? "Needs ≥ 1 h" : c > 0 ? Stats.f0(r.onPctH / 100 * c) + " mA" : "Measured", Views.ORANGE);
        tile(g, "Screen off", Double.isNaN(r.offPctH) ? "—" : Stats.f2(r.offPctH), "%/h", Double.isNaN(r.offPctH) ? "Needs ≥ 2 h" : c > 0 ? Stats.f0(r.offPctH / 100 * c) + " mA" : "Measured", Views.PURPLE);
        double full = Stats.hoursLeftFromHistory(r, 100), left = Stats.hoursLeftFromHistory(r, s.level);
        tile(g, "Time left (your mix)", Double.isNaN(left) ? "—" : Stats.dur((long) (left * Stats.HOUR)), "", "Estimated", Views.BLUE);
        tile(g, "Full battery lasts", Double.isNaN(full) ? "—" : Stats.dur((long) (full * Stats.HOUR)), "", "Your usual mix", Views.GREEN);
        if (!Double.isNaN(r.onPctH)) tile(g, "Full, screen always on", Stats.dur((long) (100 / r.onPctH * Stats.HOUR)), "", "Estimated", Views.ORANGE);
        if (!Double.isNaN(r.offPctH)) tile(g, "Full, screen always off", Stats.dur((long) (100 / r.offPctH * Stats.HOUR)), "", "Estimated", Views.PURPLE);

        // statistics, last 10 days
        List<Db.Session> ss = Db.get(this).sessions(null, 0);
        double[] chg = new double[10], dis = new double[10]; String[] dl = new String[10];
        SimpleDateFormat ef = new SimpleDateFormat("EEE", Locale.US);
        for (int i = 0; i < 10; i++) dl[i] = ef.format(new Date(today - (9 - i) * Stats.DAY)).substring(0, 2);
        int sessions = 0; double tc = 0, td = 0, wk = 0, prevWk = 0;
        for (Db.Session x : ss) {
            int i = 9 - (int) ((today - Stats.startOfDay(x.endTs)) / Stats.DAY);
            int d = x.endLevel - x.startLevel;
            if (i >= 0 && i < 10) { sessions++; if (x.charge()) { chg[i] += Math.max(0, d); tc += Math.max(0, d); } else { dis[i] += Math.max(0, -d); td += Math.max(0, -d); } }
            long age = now - x.endTs;
            if (!x.charge()) { if (age < 7 * Stats.DAY) wk += Math.max(0, -d); else if (age < 14 * Stats.DAY) prevWk += Math.max(0, -d); }
        }
        LinearLayout st = card("Statistics · last 10 days");
        legend(st, new String[]{"Charged", "Discharged", "100 %"}, new int[]{Views.GREEN, Views.CORAL, sub});
        st.addView(new Views.DayBars(this, sub).set(chg, Views.GREEN, dis, Views.CORAL, dl, 100, "%"));
        LinearLayout tr = new LinearLayout(this); tr.setPadding(0, dp(8), 0, 0);
        tr.setBackground(round(Views.alpha(Views.BLUE, 0x22), 14));
        for (String[] kv : new String[][]{{"Charged", Stats.f0(tc) + "%"}, {"Discharged", Stats.f0(td) + "%"}, {"Sessions", "" + sessions}}) {
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER); col.setPadding(0, dp(8), 0, dp(8));
            col.addView(text(kv[0], 12, sub));
            TextView v = text(kv[1], 22, kv[0].equals("Charged") ? Views.GREEN : kv[0].equals("Discharged") ? Views.CORAL : fg); v.setTypeface(Typeface.DEFAULT_BOLD); col.addView(v);
            tr.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2); tlp.topMargin = dp(8);
        st.addView(tr, tlp);
        if (prevWk > 0) {
            double ch = (wk - prevWk) / prevWk * 100;
            TextView t = text((ch <= 0 ? "Used " + Stats.f0(-ch) + "% less" : "Used " + Stats.f0(ch) + "% more") + " battery than the week before (" + Stats.f0(wk) + "% vs " + Stats.f0(prevWk) + "%).", 13, ch <= 0 ? Views.GREEN : Views.ORANGE);
            t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, dp(8), 0, 0); st.addView(t);
        }
        button(st, "Show this week's summary", v -> new AlertDialog.Builder(this).setTitle("Your battery week").setMessage(Reports.weeklyText(this)).setPositiveButton("OK", null).show());

        Stats.Window night = Stats.lastNight(this, c);
        LinearLayout nc = card("🌙 Last night");
        if (night == null) note(nc, "No full night unplugged in the window (" + prefs.i(Prefs.NIGHT_FROM, 0) + ":00–" + prefs.i(Prefs.NIGHT_TO, 7) + ":00) yet.");
        else note(nc, Reports.overnightText(night));

        // screen time
        boolean[] sys = new boolean[1];
        List<long[]> iv = Stats.screenOnIntervals(this, today - 6 * Stats.DAY, now, sys);
        LinearLayout sct = card("Screen time");
        double[] hours = Stats.bucketMinutes(iv, today, Stats.HOUR, 24);
        double tot = 0; for (double x : hours) tot += x;
        row(sct, "Today", Stats.dur((long) (tot * 60_000)), "Measured");
        String[] hl = new String[24]; for (int i = 0; i < 24; i++) hl[i] = i + "";
        sct.addView(text("Minutes per hour, today", 12, sub));
        sct.addView(new ChartView(this, Views.BLUE, sub).set(hours, hl, true, "min"));
        double[] days = Stats.bucketMinutes(iv, today - 6 * Stats.DAY, Stats.DAY, 7);
        String[] d7 = new String[7];
        for (int i = 0; i < 7; i++) { d7[i] = ef.format(new Date(today - (6 - i) * Stats.DAY)); days[i] /= 60; }
        sct.addView(text("Hours per day, last 7 days", 12, sub));
        sct.addView(new ChartView(this, Views.PURPLE, sub).set(days, d7, true, "h"));
        note(sct, sys[0] ? "From Android's usage events." : "From this app's own screen log (only since install). Allow usage access for full history.");

        // per app
        LinearLayout pa = card("Foreground apps since last charge");
        if (!Stats.hasUsageAccess(this)) {
            note(pa, "Needs usage access (Android setting) to list app screen time.");
            button(pa, "Allow usage access", v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        } else {
            TextView loading = text("Loading…", 13, sub); pa.addView(loading);
            long from = s.isPlugged() ? now - Stats.DAY : prefs.l(Prefs.LAST_UNPLUG_TS, now - Stats.DAY);
            final int myTab = tab;
            new Thread(() -> {
                List<Stats.AppUse> apps = Stats.perApp(this, from, now);
                runOnUiThread(() -> {
                    if (tab != myTab || page != null) return;
                    pa.removeView(loading);
                    long max = 1; for (Stats.AppUse a : apps) max = Math.max(max, a.fgMs);
                    int k = 0;
                    int[] cols = {Views.BLUE, Views.PINK, Views.AMBER, Views.TEAL, Views.PURPLE, Views.ORANGE, Views.GREEN, Views.CYAN};
                    for (Stats.AppUse a : apps) {
                        if (k >= 15) break;
                        row(pa, a.label, Stats.dur(a.fgMs) + (Double.isNaN(a.mah) ? "" : " · " + Stats.f0(a.mah) + " mAh"));
                        pa.addView(new Views.Meter(this, a.fgMs / (double) max, cols[k % cols.length]));
                        k++;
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
        List<Db.Session> ss = Db.get(this).sessions(null, 0);
        SimpleDateFormat f = new SimpleDateFormat("d MMM, HH:mm", Locale.US);
        if (ss.isEmpty()) noteOut("No finished sessions yet. A session ends when you plug in or unplug.");
        int n = 0;
        for (int i = ss.size() - 1; i >= 0 && n < 60; i--, n++) {
            Db.Session x = ss.get(i);
            boolean chg = x.charge();
            int col = chg ? Views.GREEN : Views.CORAL, d = x.endLevel - x.startLevel;
            long dur = x.endTs - x.startTs;
            LinearLayout c = card(null);
            LinearLayout top = new LinearLayout(this);
            top.addView(text((chg ? "Charged for " : "Used for ") + Stats.dur(dur), 13, sub), new LinearLayout.LayoutParams(0, -2, 1));
            top.addView(text(f.format(new Date(x.startTs)), 13, sub));
            c.addView(top);
            LinearLayout mid = new LinearLayout(this); mid.setGravity(Gravity.CENTER_VERTICAL);
            TextView big = text(x.startLevel + "% to " + x.endLevel + "%", 24, fg);
            mid.addView(big, new LinearLayout.LayoutParams(0, -2, 1));
            TextView dv = text((d > 0 ? "+" : "") + d + "%", 24, col); mid.addView(dv);
            c.addView(mid);
            LinearLayout bot = new LinearLayout(this);
            String l = chg ? (Double.isNaN(x.avgPowerMw) ? "" : Stats.f1(x.avgPowerMw / 1000) + " W avg · ") + "≈ " + Stats.f2(Math.max(0, d) / 100.0) + " cycles"
                    : "Screen on " + Stats.dur(x.screenOnMs) + (dur > 0 ? " (" + Stats.f0(100.0 * x.screenOnMs / dur) + "%)" : "") + (x.deepSleepMs >= 0 && dur > 0 ? " · deep sleep " + Stats.f0(100.0 * x.deepSleepMs / dur) + "%" : "");
            bot.addView(text(l, 12, sub), new LinearLayout.LayoutParams(0, -2, 1));
            bot.addView(text(Double.isNaN(x.mah) ? "" : (chg ? "+" : "−") + Stats.f0(Math.abs(x.mah)) + " mAh", 12, sub));
            c.addView(bot);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(8);
            c.addView(new Views.Range(this, x.startLevel, x.endLevel, col), lp);
            double capx = Double.isNaN(x.capCoulomb) ? x.capCounter : x.capCoulomb;
            if (chg) {
                String det = (x.charger == null ? BatteryReader.plugName(x.plug) : x.charger) + " · " + Stats.f1(x.peakTemp) + " °C max" + (Double.isNaN(capx) ? "" : " · estimated " + Stats.f0(capx) + " mAh");
                LinearLayout dr = new LinearLayout(this); dr.setPadding(0, dp(6), 0, 0); dr.setGravity(Gravity.CENTER_VERTICAL);
                if(Double.isFinite(x.energyWh))det+=" · "+Stats.f2(x.energyWh)+" Wh observed ("+Stats.f0(x.powerCoverage*100)+"% power coverage)";
                dr.addView(text(det, 12, sub), new LinearLayout.LayoutParams(0, -2, 1));
                c.addView(dr);
            }
        }

        // charger comparison
        Map<String, double[]> by = new LinkedHashMap<>(); // name -> [n, sumAvgMw, best peak, sumTemp]
        for (Db.Session x : ss) if (x.charge() && x.startTs>=prefs.l(Stats.METHOD_START,Long.MAX_VALUE) && x.endLevel - x.startLevel >= 5 && x.powerCoverage>=.9 && x.tempCoverage>=.9 && Double.isFinite(x.avgPowerMw)&&Double.isFinite(x.peakPowerMw)&&Double.isFinite(x.peakTemp)) {
            String k = (x.charger == null ? BatteryReader.plugName(x.plug) : x.charger);
            double[] a = by.computeIfAbsent(k, z -> new double[4]);
            a[0]++; a[1] += x.avgPowerMw; a[2] = Math.max(a[2], x.peakPowerMw); a[3] += x.peakTemp;
        }
        LinearLayout cc = card("⚡ Charger observations");
        note(cc,"Only recent method sessions with ≥90% valid power and temperature coverage. Averages are not controlled adapter ratings; compare matched SOC, temperature, screen and cable.");
        if (by.isEmpty()) note(cc, "Charge a few times (name the charger on the Now tab) to compare.");
        double best = 1; for (double[] a : by.values()) best = Math.max(best, a[1] / a[0]);
        for (Map.Entry<String, double[]> e : by.entrySet()) {
            double[] a = e.getValue();
            row(cc, e.getKey() + " (" + (int) a[0] + ")", Stats.f1(a[1] / a[0] / 1000) + " W net avg · " + Stats.f1(a[2] / 1000) + " W peak · " + Stats.f0(a[3] / a[0]) + " °C");
            cc.addView(new Views.Meter(this, a[1] / a[0] / best, Views.AMBER));
        }
        try (Cursor b = Db.get(this).benchmarks()) {
            if (b.getCount() > 0) {
                LinearLayout bc = card("60-second battery-side benchmarks (includes earlier method)");
                SimpleDateFormat bf = new SimpleDateFormat("d MMM", Locale.US);
                while (b.moveToNext())
                    row(bc, b.getString(1) + " · " + bf.format(new Date(b.getLong(0))) + " · " + b.getInt(3) + " %", Stats.f2(b.getDouble(5) / 1000) + " W · " + Stats.f0(b.getDouble(4)) + " mA");
            }
        }
        List<String> others = Db.get(this).otherDevices();
        if (!others.isEmpty()) {
            LinearLayout op = card("📱 Other phones");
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
        exportCard();
    }

    void exportCard() {
        LinearLayout ex = card("Export & backup");
        button(ex, "Export PDF report", v -> create("application/pdf", "battery-report.pdf", RQ_PDF));
        button(ex, "Export CSV", v -> create("text/csv", "battery-history.csv", RQ_CSV));
        button(ex, "Encrypted backup", v -> askPassword("Backup password", pw -> {
            if (pw.length() < 8) { Toast.makeText(this, "Use at least 8 characters.", Toast.LENGTH_LONG).show(); return; }
            pendingPassword = pw.toCharArray(); create("application/octet-stream", "battery-backup.nbmb", RQ_BACKUP);
        }));
        button(ex, "Merge backup / import another phone", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            startActivityForResult(i, RQ_RESTORE);
        });
        note(ex, "Import merges missing history only. Existing records and settings are preserved. Another phone is added under \"Other phones\". Keep earlier backup copies; some cloud providers cannot replace files atomically.");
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
        if (rq == RQ_RESTORE) { askPassword("Backup password", pw -> runIo(() -> {char[] secret=pw.toCharArray();try{return Exporter.restore(this,uri,secret);}finally{java.util.Arrays.fill(secret,'\0');}})); return; }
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


    // ================= TOOLS =================
    static final String[][] TOOLS = {
            {"alarms", "⏰", "Alarms"}, {"bluetooth", "🎧", "Bluetooth devices"}, {"overlay", "🪟", "Overlays"}, {"widgets", "🧩", "Widgets"},
            {"log", "📋", "Device log"}, {"idle", "💤", "Idle log"}, {"wakelocks", "🔒", "Wakelocks"}, {"saver", "🍃", "Battery saver"},
            {"aod", "🕗", "Charging screen"}, {"cpu", "🖥️", "CPU & sensors"}};
    static final int[] TOOL_COL = {Views.ORANGE, Views.CYAN, Views.BLUE, Views.PURPLE, Views.PINK, Views.TEAL, Views.AMBER, Views.LIME, Views.BLUE, Views.CORAL};

    void tools() {
        LinearLayout g = grid();
        for (int i = 0; i < TOOLS.length; i++) {
            String[] t = TOOLS[i];
            LinearLayout tl = tile(g, "", "", "", null, 0);
            tl.removeAllViews(); tl.setOrientation(LinearLayout.HORIZONTAL); tl.setGravity(Gravity.CENTER_VERTICAL); tl.setMinimumHeight(dp(64));
            TextView ic = text(t[1], 18, fg); ic.setGravity(Gravity.CENTER);
            ic.setBackground(round(Views.alpha(TOOL_COL[i], 0x40), 12));
            tl.addView(ic, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView nm = text(t[2], 15, fg); nm.setTypeface(Typeface.DEFAULT_BOLD); nm.setPadding(dp(10), 0, 0, 0);
            tl.addView(nm, new LinearLayout.LayoutParams(0, -2, 1));
            tl.setOnClickListener(v -> open(t[0]));
        }
        LinearLayout ad = card("Unlock more with ADB (no root)");
        note(ad, "From a computer with USB debugging on, run once:\n\nadb shell pm grant " + getPackageName() + " android.permission.DUMP\nadb shell pm grant " + getPackageName() + " android.permission.PACKAGE_USAGE_STATS\nadb shell pm grant " + getPackageName() + " android.permission.BATTERY_STATS\n\nDUMP + PACKAGE_USAGE_STATS: wakelocks. DUMP: sensors. BATTERY_STATS: Android 14+'s own health %. Status: DUMP "
                + (SysTools.hasDump(this) ? "granted" : "not granted") + ", BATTERY_STATS " + (SysTools.hasBatteryStats(this) ? "granted" : "not granted") + ".");
    }

    void open(String p) {
        page = p;
        String title = p;
        for (String[] t : TOOLS) if (t[0].equals(p)) title = t[2];
        bar(title, true);
        render();
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    void renderPage() {
        switch (page) {
            case "alarms": alarms(); break;
            case "bluetooth": bluetooth(); break;
            case "overlay": overlays(); break;
            case "widgets": widgets(); break;
            case "log": deviceLog(); break;
            case "idle": idleLog(); break;
            case "wakelocks": wakelocks(); break;
            case "saver": saver(); break;
            case "aod": aod(); break;
            default: cpu();
        }
    }

    void alarms() {
        LinearLayout a = card("Charging");
        toggle(a, "Full charge", Prefs.A_FULL, true, null);
        toggle(a, "Custom level while charging", Prefs.A_CUSTOM, true, null);
        number(a, "Custom level", Prefs.A_CUSTOM_LVL, 80, "%");
        LinearLayout b = card("Battery");
        toggle(b, "Low battery", Prefs.A_LOW, true, null);
        number(b, "Low level", Prefs.A_LOW_LVL, 15, "%");
        toggle(b, "Health failure", Prefs.A_HEALTH, true, null);
        number(b, "Alert when repeated capacity estimate falls below", Prefs.A_HEALTH_PCT, 80, "%");
        toggle(b, "Unusual drain alert (screen off)", Prefs.ANOMALY, true, null);
        LinearLayout t = card("Temperature");
        toggle(t, "High temperature", Prefs.A_HOT, true, null);
        number(t, "High temperature", Prefs.A_HOT_C, 42, "°C");
        toggle(t, "Low temperature", Prefs.A_COLD, true, null);
        number(t, "Low temperature", Prefs.A_COLD_C, 5, "°C");
        LinearLayout q = card("Quiet hours");
        toggle(q, "Quiet hours (alarms silent)", Prefs.QUIET, false, null);
        number(q, "Quiet from (hour)", Prefs.QUIET_FROM, 22, ":00");
        number(q, "Quiet until (hour)", Prefs.QUIET_TO, 7, ":00");
        note(q, "Critical alarms (very hot, very low) still make a sound.");
    }

    void bluetooth() {
        List<Bt.Dev> l = Bt.list(this);
        LinearLayout c = card(null);
        if (l == null) {
            if (!Bt.allowed(this)) {
                note(c, "Allow \"Nearby devices\" so the app can read the battery level of your paired headphones, watches and other Bluetooth devices. Nothing is sent anywhere.");
                button(c, "Allow nearby devices", v -> requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"}, 11));
            } else note(c, "Bluetooth is not available on this phone.");
            return;
        }
        if (l.isEmpty()) note(c, "No paired Bluetooth devices.");
        for (Bt.Dev d : l) {
            LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(8), 0, dp(2));
            LinearLayout nm = new LinearLayout(this); nm.setOrientation(LinearLayout.VERTICAL);
            TextView t = text(d.name, 15, fg); t.setTypeface(Typeface.DEFAULT_BOLD); nm.addView(t);
            nm.addView(text(d.kind + (d.connected ? " · connected" : ""), 12, d.connected ? Views.GREEN : sub));
            r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1));
            TextView lv = text(d.level >= 0 ? d.level + "%" : "not reported", d.level >= 0 ? 20 : 12, d.level >= 0 ? Views.levelColor(d.level) : sub);
            lv.setTypeface(Typeface.DEFAULT_BOLD); r.addView(lv);
            c.addView(r);
            if (d.level >= 0) {
                c.addView(new Views.Meter(this, d.level / 100.0, Views.levelColor(d.level)));
                if (!"Android".equals(d.source)) note(c, "Last reported " + Stats.dur(System.currentTimeMillis() - d.levelTs) + " ago");
            }
        }
        noteOut("Shows the level for devices that report it to Android (most headphones and watches, while connected). Others show \"not reported\": Android gives apps no other way to read them.");
    }

    void overlays() {
        LinearLayout d = card("Floating overlay");
        toggle(d, "Show live stats over other apps", Prefs.OVERLAY, false, () -> {
            if (prefs.b(Prefs.OVERLAY, false) && !Settings.canDrawOverlays(this))
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        });
        note(d, "A small strip with level, current, power and temperature. Drag it where you want it.");
        TextView pv = text("", 12, Color.WHITE); pv.setBackgroundColor(0xAA000000); pv.setPadding(dp(8), dp(4), dp(8), dp(4)); pv.setText(barLive.getText());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(6); d.addView(pv, lp);
        LinearLayout s = card("Status-bar icon");
        String mode = prefs.s(Prefs.ICON_MODE, "level");
        LinearLayout r = chipRow(s);
        String[][] opts = {{"level", "Battery %"}, {"temp", "Temperature"}, {"plain", "Plain icon"}};
        for (String[] o : opts) {
            TextView ch = chip(r, (o[0].equals(mode) ? "✓ " : "") + o[1], o[0].equals(mode) ? Views.GREEN : sub);
            choice(ch, o[0].equals(mode), v -> { prefs.put(Prefs.ICON_MODE, o[0]); open("overlay"); });
        }
        note(s, "What the small icon in the status bar shows. Changes at the next update (within a minute).");
    }

    void widgets() {
        LinearLayout c = card("Home-screen widgets");
        note(c, "Five live widgets. Each preview below uses your phone's real numbers right now.");
        AppWidgetManager am = getSystemService(AppWidgetManager.class);
        boolean pin = am != null && am.isRequestPinAppWidgetSupported();
        String[][] w = {{"Battery ring", "Colour gauge with time to full or time left · 2×2"},
                {"Live strip", "Level, current, watts, temperature and time · 4×1"},
                {"Dashboard", "Ring, level bar and six live tiles · 4×2"},
                {"Battery health", "Health %, measured vs design capacity, cycles · 2×2"},
                {"24-hour history", "Level chart coloured by charging, screen on and off · 4×2"}};
        Class<?>[] cls = Widgets.ALL;
        int[][] size = {{170, 170}, {-1, 84}, {-1, 210}, {170, 170}, {-1, 200}}; // preview size in dp, -1 = full width
        for (int i = 0; i < w.length; i++) {
            LinearLayout wc = card(w[i][0]);
            note(wc, w[i][1]);
            try {
                int wd = size[i][0] > 0 ? size[i][0] : (int) (getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density) - 80;
                View pv = Widgets.view(this, snap(), i, wd, size[i][1]).apply(this, wc);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size[i][0] > 0 ? dp(size[i][0]) : -1, dp(size[i][1]));
                lp.gravity = Gravity.CENTER_HORIZONTAL; lp.topMargin = dp(6); lp.bottomMargin = dp(6);
                wc.addView(pv, lp);
            } catch (RuntimeException e) { note(wc, "Preview not available: " + e.getMessage()); }
            final Class<?> k = cls[i];
            if (pin) button(wc, "Add to home screen", v -> am.requestPinAppWidget(new ComponentName(this, k), null, null));
        }
        note(c, pin ? "Or long-press the home screen → Widgets → Battery Monitor." : "Long-press the home screen → Widgets → Battery Monitor.");
        note(card("DashClock"), "DashClock users: the Battery Monitor extension appears in DashClock's list.");
    }

    void deviceLog() {
        String flt = prefs.s("log_filter", "all");
        LinearLayout fr = chipRow(content);
        String[][] fs = {{"all", "All"}, {"charger", "Charger"}, {"screen", "Screen"}, {"level", "Level"}, {"alarm", "Alarms"}, {"idle", "Doze & saver"}};
        for (String[] f : fs) {
            TextView ch = chip(fr, f[1], f[0].equals(flt) ? Views.PINK : sub);
            choice(ch, f[0].equals(flt), v -> { prefs.put("log_filter", f[0]); open("log"); });
        }
        String[] kinds = flt.equals("charger") ? new String[]{Db.E_PLUG, Db.E_UNPLUG, Db.E_FULL} : flt.equals("screen") ? new String[]{Db.E_SCREEN_ON, Db.E_SCREEN_OFF}
                : flt.equals("level") ? new String[]{Db.E_LEVEL} : flt.equals("alarm") ? new String[]{Db.E_ALARM} : flt.equals("idle") ? new String[]{Db.E_DOZE_ON, Db.E_DOZE_OFF, Db.E_SAVER_ON, Db.E_SAVER_OFF} : null;
        List<Db.Event> ev = Db.get(this).events(0, 300, kinds);
        if (ev.isEmpty()) { noteOut("Nothing logged yet. Events are recorded from now on while the app runs."); return; }
        SimpleDateFormat tf = new SimpleDateFormat("HH:mm:ss", Locale.US), df = new SimpleDateFormat("EEEE, d MMM", Locale.US);
        long today = Stats.startOfDay(System.currentTimeMillis());
        long lastDay = -1;
        for (Db.Event e : ev) {
            long d = Stats.startOfDay(e.ts);
            if (d != lastDay) {
                lastDay = d;
                TextView hd = text(d == today ? "Today" : d == today - Stats.DAY ? "Yesterday" : df.format(new Date(d)), 15, Views.PINK);
                hd.setTypeface(Typeface.DEFAULT_BOLD); hd.setPadding(dp(4), dp(16), 0, dp(2)); content.addView(hd);
            }
            String[] t = eventText(e);
            LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
            c.setBackground(round(card, 16)); c.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout r1 = new LinearLayout(this);
            r1.addView(text((e.level >= 0 ? e.level + "% · " : "") + (e.plugged > 0 ? "Charging" : "Discharging"), 13, sub), new LinearLayout.LayoutParams(0, -2, 1));
            r1.addView(text(tf.format(new Date(e.ts)), 13, sub));
            c.addView(r1);
            TextView m = text(t[0] + "  " + t[1], 15, fg); m.setTypeface(Typeface.DEFAULT_BOLD); c.addView(m);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(6);
            content.addView(c, lp);
        }
    }

    static String[] eventText(Db.Event e) {
        switch (e.kind) {
            case Db.E_LEVEL: return new String[]{"🔋", "Battery level changed"};
            case Db.E_PLUG: return new String[]{"⚡", "Charger connected" + (e.detail != null ? " · " + e.detail : "")};
            case Db.E_UNPLUG: return new String[]{"🔌", "Charger disconnected"};
            case Db.E_FULL: return new String[]{"✅", "Fully charged"};
            case Db.E_SCREEN_ON: return new String[]{"💡", "Screen turned on"};
            case Db.E_SCREEN_OFF: return new String[]{"🌙", "Screen turned off"};
            case Db.E_ALARM: return new String[]{"🚨", e.detail == null ? "Alarm" : e.detail};
            case Db.E_DOZE_ON: return new String[]{"💤", "Doze started (deep idle)"};
            case Db.E_DOZE_OFF: return new String[]{"☀️", "Doze ended"};
            case Db.E_SAVER_ON: return new String[]{"🍃", "Battery saver turned on"};
            case Db.E_SAVER_OFF: return new String[]{"🍃", "Battery saver turned off"};
            default: return new String[]{"•", e.kind};
        }
    }

    void idleLog() {
        long now = System.currentTimeMillis();
        List<Db.Event> ev = Db.get(this).events(now - 7 * Stats.DAY, 2000, Db.E_DOZE_ON, Db.E_DOZE_OFF);
        // pair oldest-first
        List<long[]> per = new ArrayList<>(); long start = -1;
        for (int i = ev.size() - 1; i >= 0; i--) {
            Db.Event e = ev.get(i);
            if (e.kind.equals(Db.E_DOZE_ON)) start = e.ts;
            else if (start > 0) { per.add(new long[]{start, e.ts}); start = -1; }
        }
        if (start > 0) per.add(new long[]{start, now});
        long today = Stats.startOfDay(now), tot = 0, totToday = 0;
        for (long[] p : per) { tot += p[1] - p[0]; if (p[1] > today) totToday += p[1] - Math.max(p[0], today); }
        section("Doze (deep idle)");
        LinearLayout g = grid();
        tile(g, "Today", Stats.dur(totToday), "", "in doze", Views.TEAL);
        tile(g, "Last 7 days", Stats.dur(tot), "", per.size() + " periods", Views.BLUE);
        List<Db.Sample> ss = samples(now - Stats.DAY);
        LinearLayout tl = card("Last 24 hours");
        Views.Lane dz = new Views.Lane("Doze", Views.TEAL);
        for (long[] p : per) merge(dz.iv, p[0], p[1]);
        List<Views.Lane> lanes = lanes(this, ss, now - Stats.DAY, now);
        List<Views.Lane> show = new ArrayList<>(); show.add(dz); show.add(lanes.get(2)); show.add(lanes.get(3)); show.add(lanes.get(0));
        tl.addView(new Views.Lanes(this, fg, track).set(show, now - Stats.DAY, now));
        LinearLayout c = card("Periods");
        SimpleDateFormat f = new SimpleDateFormat("EEE HH:mm", Locale.US);
        int k = 0;
        for (int i = per.size() - 1; i >= 0 && k < 50; i--, k++) row(c, f.format(new Date(per.get(i)[0])) + " → " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(per.get(i)[1])), Stats.dur(per.get(i)[1] - per.get(i)[0]));
        if (per.isEmpty()) note(c, "No doze yet. Android enters doze after the phone lies still, unplugged, with the screen off for a while.");
        noteOut("Doze start/end come from Android's own broadcast (deep doze only; Android does not tell apps about light doze). Deep sleep = CPU asleep, measured from Android's sleep clock.");
    }

    void wakelocks() {
        boolean root = prefs.b(Prefs.USE_ROOT, false);
        LinearLayout wl = card("Wakelocks");
        TextView wlt = text("Reading…", 12, fg); wlt.setTypeface(Typeface.MONOSPACE); wl.addView(wlt);
        new Thread(() -> {
            SysTools.Out w = SysTools.wakelocks(this, root);
            runOnUiThread(() -> { if ("wakelocks".equals(page)) wlt.setText(w.text + (w.ok ? "\nSource: " + w.source : "")); });
        }).start();
        noteOut("Wakelocks keep the CPU awake with the screen off. Android lets apps read them only after the one-time ADB grant on the Tools tab, or with root.");
    }

    void cpu() {
        boolean root = prefs.b(Prefs.USE_ROOT, false);
        LinearLayout cpu = card("CPU per core");
        boolean any = false;
        for (SysTools.Core k : SysTools.cores()) {
            if (k.curKhz > 0) any = true;
            row(cpu, "Core " + k.id, !k.online ? "offline" : k.curKhz > 0 ? mhz(k.curKhz) + (k.maxKhz > 0 ? " (max " + mhz(k.maxKhz) + ")" : "") : "blocked");
            if (k.online && k.curKhz > 0 && k.maxKhz > 0) cpu.addView(new Views.Meter(this, k.curKhz / (double) k.maxKhz, Views.CORAL));
        }
        note(cpu, any ? "Frequencies read from /sys (allowed on this phone)." : "This phone blocks CPU frequency files for apps.");
        TextView usage = text(root ? "Reading usage…" : "Usage % per core needs root (Android 8+ blocks /proc/stat).", 13, sub);
        cpu.addView(usage);
        LinearLayout se = card("Sensors in use");
        TextView set = text("Reading…", 12, fg); set.setTypeface(Typeface.MONOSPACE); se.addView(set);
        new Thread(() -> {
            SysTools.Out u = root ? SysTools.cpuUsage(true) : null;
            SysTools.Out s = SysTools.sensors(this, root);
            runOnUiThread(() -> {
                if (!"cpu".equals(page)) return;
                if (u != null) usage.setText(u.ok ? u.text + "(" + u.source + ")" : u.text);
                set.setText(s.text + (s.ok ? "\nSource: " + s.source : ""));
            });
        }).start();
    }

    void saver() {
        PowerManager pm = getSystemService(PowerManager.class);
        boolean on = pm != null && pm.isPowerSaveMode();
        section("Battery saver");
        LinearLayout g = grid();
        tile(g, "Battery saver", on ? "On" : "Off", "", on ? "Android is saving power" : "Normal mode", on ? Views.LIME : Views.BLUE);
        boolean ign = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        tile(g, "This app", ign ? "Unrestricted" : "Optimised", "", ign ? "Measures without gaps" : "May pause in deep sleep", ign ? Views.GREEN : Views.AMBER);
        LinearLayout c = card(null);
        button(c, "Open battery saver settings", v -> {
            try { startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)); } catch (RuntimeException e) { Toast.makeText(this, "Not available on this phone", Toast.LENGTH_SHORT).show(); }
        });
        button(c, "Battery optimisation settings", v -> {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (RuntimeException e) { Toast.makeText(this, "Not available on this phone", Toast.LENGTH_SHORT).show(); }
        });
        note(c, "Apps cannot turn battery saver on or off themselves; Android only lets you do it in settings or quick settings. Setting this app to \"Unrestricted\" helps it keep measuring while the screen is off.");
        LinearLayout lg = card("Recent changes");
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM, HH:mm", Locale.US);
        List<Db.Event> ev = Db.get(this).events(0, 20, Db.E_SAVER_ON, Db.E_SAVER_OFF);
        for (Db.Event e : ev) row(lg, f.format(new Date(e.ts)), e.kind.equals(Db.E_SAVER_ON) ? "turned on at " + e.level + "%" : "turned off at " + e.level + "%");
        if (ev.isEmpty()) note(lg, "No changes logged yet.");
    }

    static final int[] AOD_COLORS = {Views.PINK, Views.GREEN, Views.BLUE, Views.AMBER, Views.TEAL, Views.PURPLE, 0xFFFFFFFF};

    void aod() {
        LinearLayout p = card(null);
        p.setBackground(round(Color.BLACK, 20));
        Views.Ring ring = new Views.Ring(this).style(0xFF2A2A2A, 0xFFEEEEEE, 0xFF888888, true, 170)
                .colors(AOD_COLORS[prefs.i("aod_color", 0) % AOD_COLORS.length], AOD_COLORS[prefs.i("aod_color", 0) % AOD_COLORS.length])
                .set(snap().level, true, -1, snap().level + "%", "CHARGING", null);
        if (prefs.i("aod_color", 0) == 0) ring.colors(Views.CORAL, Views.PINK, Views.PURPLE);
        TextView clk = text(new SimpleDateFormat(prefs.b("aod_24", true) ? "HH:mm" : "h:mm", Locale.US).format(new Date()), 40, 0xFFEEEEEE);
        clk.setGravity(Gravity.CENTER); clk.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        p.addView(clk);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2); rl.gravity = Gravity.CENTER_HORIZONTAL; p.addView(ring, rl);
        LinearLayout c = card("Charging screen");
        note(c, "Android can start a charging screensaver automatically when the plugged-in phone becomes idle. It does not replace the secure lock screen, and pressing the power button may stop it on some phones.");
        toggle(c, "Enable charging screensaver", Prefs.CHARGE_SCREEN, true, () -> { ChargeTile.refresh(this); open("aod"); });
        button(c, "Set up automatic display in Android", v -> {
            try { startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS)); }
            catch (RuntimeException e) { Toast.makeText(this,"Open Settings → Display → Screen saver manually",Toast.LENGTH_LONG).show(); }
        });
        note(c, "Select Battery Monitor charging display, then choose While charging. Allow the normal display timeout instead of pressing the power button. No charging pop-up or full-screen notification is used. Android retains the normal ongoing monitoring notification and your battery alarms.");
        button(c, "Preview now", v -> startActivity(new Intent(this, ChargingActivity.class).putExtra("preview", true)));
        if (Build.VERSION.SDK_INT >= 33) button(c, "Add an on/off switch to Quick Settings", v -> ChargeTile.requestAdd(this));
        else note(c, "Tip: add the \"Charging screen\" tile from the Quick Settings edit menu for a one-tap on/off switch.");
        LinearLayout lf = card("Look & feel");
        lf.addView(text("Ring colour", 14, fg));
        LinearLayout sw = new LinearLayout(this); sw.setPadding(0, dp(8), 0, dp(8));
        for (int i = 0; i < AOD_COLORS.length; i++) {
            final int k = i;
            TextView s = text(prefs.i("aod_color", 0) == i ? "✓" : "", 16, Color.BLACK); s.setGravity(Gravity.CENTER);
            GradientDrawable sg = round(AOD_COLORS[i], 12);
            if (i == 0) { sg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Views.CORAL, Views.PINK, Views.PURPLE}); sg.setCornerRadius(dp(12)); }
            if (AOD_COLORS[i] == 0xFFFFFFFF) sg.setStroke(dp(1), 0xFFBBBBBB);
            s.setBackground(sg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1); if (i < AOD_COLORS.length - 1) lp.rightMargin = dp(8);
            s.setOnClickListener(v -> { prefs.put("aod_color", k); open("aod"); });
            sw.addView(s, lp);
        }
        lf.addView(sw);
        toggle(lf, "24-hour clock", "aod_24", true, () -> open("aod"));
        toggle(lf, "Dotted ring", "aod_ticks", true, null);
        toggle(lf, "OLED pixel shift (moves slightly every minute)", "aod_shift", true, null);
        noteOut("The system screensaver is dimmed, pure black, and read-only. Touch exits it. It stops when unplugged. Some manufacturers will not start it on manual lock. No overlay or full-screen alert permission is needed.");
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
        LinearLayout q = card("Reports");
        toggle(q, "Unplug summary", Prefs.UNPLUG_SUMMARY, true, null);
        toggle(q, "Overnight drain report", Prefs.OVERNIGHT, true, null);
        number(q, "Night from (hour)", Prefs.NIGHT_FROM, 0, ":00");
        number(q, "Night until (hour)", Prefs.NIGHT_TO, 7, ":00");
        toggle(q, "Weekly summary (Sunday evening)", Prefs.WEEKLY, true, null);
        button(q, "Alarms and quiet hours", v -> { show(4); open("alarms"); });

        LinearLayout d = card("Look");
        String th = prefs.s(Prefs.THEME, "system");
        LinearLayout r = chipRow(d);
        String[][] themes = {{"system", "System"}, {"light", "Light"}, {"dark", "Dark"}, {"amoled", "AMOLED black"}};
        for (String[] t : themes) {
            TextView ch = chip(r, (t[0].equals(th) ? "✓ " : "") + t[1], t[0].equals(th) ? Views.TEAL : sub);
            choice(ch, t[0].equals(th), v -> { prefs.put(Prefs.THEME, t[0]); recreate(); });
        }
        button(d, "Overlay and status-bar icon", v -> { show(4); open("overlay"); });
        button(d, "Charging screen", v -> { show(4); open("aod"); });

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
        note(ab, "Nepal Battery Monitor " + BuildConfig.VERSION_NAME + ". No internet permission: all data stays on this phone unless you export it or turn on cloud sync.");
    }
}
