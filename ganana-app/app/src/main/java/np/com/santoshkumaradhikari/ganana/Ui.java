package np.com.santoshkumaradhikari.ganana;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builds the app's cards, fields and result tables in code (no XML layouts, no libraries). */
final class Ui {
    final Activity a;
    final float density;
    final int bg, surface, surface2, line, ink, muted, primary, primaryDeep, onPrimary, accent, red, green, today, blue, gold;

    Ui(Activity a) {
        this.a = a;
        density = a.getResources().getDisplayMetrics().density;
        bg = c(R.color.bg); surface = c(R.color.surface); surface2 = c(R.color.surface2); line = c(R.color.line);
        ink = c(R.color.ink); muted = c(R.color.muted); primary = c(R.color.primary); primaryDeep = c(R.color.primaryDeep);
        onPrimary = c(R.color.onPrimary); accent = c(R.color.accent); red = c(R.color.red); green = c(R.color.green); today = c(R.color.today);
        blue = c(R.color.blue); gold = c(R.color.gold);
    }

    int c(int id) { return a.getColor(id); }

    /** Draw behind the status and navigation bars on every Android version (15+ does this anyway). */
    @SuppressWarnings("deprecation")
    static void edgeToEdge(Activity a) {
        if (android.os.Build.VERSION.SDK_INT >= 30) a.getWindow().setDecorFitsSystemWindows(false);
        else a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** {top, bottom} system bar insets (bottom includes the keyboard); works on Android 8 and later. */
    @SuppressWarnings("deprecation")
    static int[] insets(android.view.WindowInsets in) {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            int top = in.getInsets(android.view.WindowInsets.Type.statusBars() | android.view.WindowInsets.Type.displayCutout()).top;
            int bottom = Math.max(in.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom, in.getInsets(android.view.WindowInsets.Type.ime()).bottom);
            return new int[]{top, bottom};
        }
        return new int[]{in.getSystemWindowInsetTop(), in.getSystemWindowInsetBottom()};
    }
    int dp(float v) { return Math.round(v * density); }

    static GradientDrawable round(int color, float radiusPx, int stroke, int strokePx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        if (strokePx > 0) g.setStroke(strokePx, stroke);
        return g;
    }

    /** Ripple over a rounded colour, for anything tappable. */
    View.OnClickListener tappable(View v, int color, float radiusDp, View.OnClickListener l) {
        GradientDrawable shape = round(color, dp(radiusDp), line, 0);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf((primary & 0x00FFFFFF) | 0x33000000), shape, round(0xFF000000, dp(radiusDp), 0, 0)));
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(l);
        return l;
    }

    LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    LinearLayout.LayoutParams matchWrap() { return lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); }

    LinearLayout vbox(ViewGroup parent) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        if (parent != null) parent.addView(l, matchWrap());
        return l;
    }

    LinearLayout hbox(ViewGroup parent) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        if (parent != null) parent.addView(l, matchWrap());
        return l;
    }

    /** Fixed crimson used for headers in both themes (dark mode keeps the flag colour). */
    static final int CRIMSON = 0xFFB0102C, CRIMSON_DEEP = 0xFF6E0A1C, FLAG_BLUE = 0xFF1C3F94, GOLD = 0xFFE8B04A;

    /** Crimson header background with a faint dhaka texture and a woven band along the bottom. */
    android.graphics.drawable.Drawable header(boolean roundBottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFC4142F, CRIMSON_DEEP});
        if (roundBottom) g.setCornerRadii(new float[]{0, 0, 0, 0, dp(28), dp(28), dp(28), dp(28)});
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{g, new Dhaka(dp(1), Dhaka.TEXTURE, roundBottom ? dp(28) : 0)});
    }

    /** A thin woven dhaka band, as on a dhaka topi. */
    View band(ViewGroup parent, int heightDp) {
        View v = new View(a);
        v.setBackground(new Dhaka(dp(1), Dhaka.BAND, 0));
        if (parent != null) parent.addView(v, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
        return v;
    }

    LinearLayout card(ViewGroup parent) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(surface, dp(20), line, dp(1)));
        l.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams p = matchWrap();
        p.setMargins(dp(14), dp(12), dp(14), 0);
        parent.addView(l, p);
        return l;
    }

    TextView text(ViewGroup parent, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setLineSpacing(0, 1.12f);
        if (parent != null) parent.addView(t, matchWrap());
        return t;
    }

    TextView title(ViewGroup parent, CharSequence s) {
        TextView t = text(parent, s, 18, ink, true);
        return t;
    }

    TextView sub(ViewGroup parent, CharSequence s) {
        TextView t = text(parent, s, 13.5f, muted, false);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(2);
        return t;
    }

    TextView para(ViewGroup parent, CharSequence s) {
        TextView t = text(parent, s, 15, ink, false);
        t.setLineSpacing(0, 1.22f);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(8);
        return t;
    }

    TextView heading(ViewGroup parent, CharSequence s) {
        TextView t = text(parent, s, 15, primary, true);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(14);
        return t;
    }

    /** Small grey section label above a group of tiles. */
    TextView section(ViewGroup parent, String s) {
        TextView t = text(parent, s.toUpperCase(java.util.Locale.ROOT), 12.5f, muted, true);
        t.setLetterSpacing(0.08f);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).setMargins(dp(22), dp(22), dp(22), dp(2));
        return t;
    }

    void gap(ViewGroup parent, int dpH) { View v = new View(a); parent.addView(v, lp(1, dp(dpH))); }

    void divider(ViewGroup parent) {
        View v = new View(a);
        v.setBackgroundColor(line);
        LinearLayout.LayoutParams p = lp(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        p.setMargins(0, dp(10), 0, dp(4));
        parent.addView(v, p);
    }

    /** A labelled number field; onChange runs on every edit. */
    EditText field(ViewGroup parent, String label, String value, Runnable onChange) {
        LinearLayout box = vbox(parent);
        ((LinearLayout.LayoutParams) box.getLayoutParams()).topMargin = dp(10);
        TextView l = text(box, label, 13, muted, true);
        EditText e = new EditText(a);
        e.setText(value);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        e.setTextColor(ink);
        e.setHintTextColor(muted);
        e.setBackground(round(surface2, dp(12), line, dp(1)));
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        e.setMinHeight(dp(50));
        e.setSelectAllOnFocus(true);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setContentDescription(label);
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(4);
        box.addView(e, p);
        if (onChange != null) e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable s) { onChange.run(); }
        });
        return e;
    }

    /** Room for a fingertip (48 dp) around a small piece of text; the text itself stays where it was. */
    TextView roomy(TextView t) {
        t.setMinHeight(dp(48));
        t.setMinWidth(dp(48));
        t.setGravity(Gravity.CENTER_VERTICAL | (t.getGravity() & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK));
        return t;
    }

    /** Runs a search a moment after the last letter, so typing never waits for the list. */
    static final class Pause {
        private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        void run(Runnable r) { h.removeCallbacksAndMessages(null); h.postDelayed(r, 140); }
    }

    /** Several fields side by side. */
    LinearLayout row(ViewGroup parent) {
        LinearLayout r = hbox(parent);
        r.setGravity(Gravity.BOTTOM);
        return r;
    }

    EditText fieldIn(LinearLayout row, String label, String value, Runnable onChange) {
        EditText e = field(row, label, value, onChange);
        View box = (View) e.getParent();
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.topMargin = dp(10);
        if (row.getChildCount() > 1) p.leftMargin = dp(8);
        box.setLayoutParams(p);
        return e;
    }

    static double num(EditText e) {
        String s = Nepali.ascii(e.getText().toString()).replace(",", "").trim();
        if (s.isEmpty() || s.equals(".")) return Double.NaN;
        try { double v = Double.parseDouble(s); return Double.isFinite(v) ? v : Double.NaN; } catch (NumberFormatException x) { return Double.NaN; }
    }

    static double num0(EditText e) { double v = num(e); return Double.isNaN(v) ? 0 : v; }

    /** Segmented choice. */
    interface Pick { void on(int i); }

    final class Seg {
        final TextView[] items;
        int sel;
        final Pick pick;
        Seg(ViewGroup parent, String[] labels, int initial, Pick pick) {
            this.pick = pick;
            LinearLayout r = hbox(parent);
            r.setBackground(round(surface2, dp(14), line, dp(1)));
            r.setPadding(dp(3), dp(3), dp(3), dp(3));
            ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = dp(12);
            items = new TextView[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int k = i;
                TextView t = text(null, labels[i], 13.5f, ink, true);
                t.setGravity(Gravity.CENTER);
                t.setPadding(dp(4), dp(9), dp(4), dp(9));
                t.setMaxLines(2);
                t.setMinHeight(dp(46));
                r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                t.setOnClickListener(v -> set(k, true));
                items[i] = t;
            }
            set(initial, false);
        }
        void set(int i, boolean fire) {
            sel = i;
            for (int k = 0; k < items.length; k++) {
                boolean on = k == i;
                items[k].setBackground(on ? round(primary, dp(11), 0, 0) : null);
                items[k].setTextColor(on ? onPrimary : ink);
            }
            if (fire && pick != null) pick.on(i);
        }
    }

    Seg seg(ViewGroup parent, String[] labels, int initial, Pick pick) { return new Seg(parent, labels, initial, pick); }

    /** Key-value result table that can be cleared and refilled. */
    final class Table {
        final LinearLayout box;
        Table(ViewGroup parent) { box = vbox(parent); ((LinearLayout.LayoutParams) box.getLayoutParams()).topMargin = dp(8); }
        void clear() { box.removeAllViews(); }
        TextView add(String k, String v) { return add(k, v, false); }
        TextView add(String k, String v, boolean strong) {
            LinearLayout r = hbox(box);
            r.setGravity(Gravity.TOP);
            r.setPadding(0, dp(6), 0, dp(6));
            TextView kt = text(null, k, 14.5f, muted, false);
            r.addView(kt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f));
            TextView vt = text(null, v, strong ? 17 : 15, strong ? primary : ink, true);
            vt.setGravity(Gravity.END);
            vt.setTextIsSelectable(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            p.leftMargin = dp(10);
            r.addView(vt, p);
            return vt;
        }
        void rule() { divider(box); }
        TextView note(String s) { TextView t = sub(box, s); t.setPadding(0, dp(4), 0, 0); return t; }
    }

    Table table(ViewGroup parent) { return new Table(parent); }

    /** Big highlighted answer block. */
    TextView[] hero(ViewGroup parent) {
        LinearLayout b = vbox(parent);
        b.setBackground(round(primary, dp(16), 0, 0));
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        ((LinearLayout.LayoutParams) b.getLayoutParams()).topMargin = dp(14);
        TextView label = text(b, "", 13, onPrimary, false);
        label.setAlpha(0.85f);
        TextView big = text(b, "", 26, onPrimary, true);
        big.setTextIsSelectable(true);
        TextView small = text(b, "", 13.5f, onPrimary, false);
        small.setAlpha(0.9f);
        return new TextView[]{label, big, small};
    }

    /** Callout box: tone 0 = info, 1 = warning. */
    TextView callout(ViewGroup parent, CharSequence s, int tone) {
        int col = tone == 1 ? red : primary;
        TextView t = text(parent, s, 14, ink, false);
        t.setLineSpacing(0, 1.2f);
        t.setBackground(round((col & 0x00FFFFFF) | 0x1A000000, dp(14), (col & 0x00FFFFFF) | 0x55000000, dp(1)));
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(12);
        return t;
    }

    TextView button(ViewGroup parent, String s, View.OnClickListener l) {
        TextView t = text(null, s, 15, onPrimary, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setMinHeight(dp(50));
        tappable(t, primary, 14, l);
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(12);
        parent.addView(t, p);
        return t;
    }

    TextView chip(ViewGroup parent, String s, View.OnClickListener l) {
        TextView t = text(null, s, 14, ink, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(9), dp(10), dp(9));
        t.setMinHeight(dp(48));
        tappable(t, surface2, 14, l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (parent.getChildCount() > 0) p.leftMargin = dp(8);
        parent.addView(t, p);
        return t;
    }
}
