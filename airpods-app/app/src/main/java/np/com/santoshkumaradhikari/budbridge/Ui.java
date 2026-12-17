package np.com.santoshkumaradhikari.budbridge;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A small settings-style UI kit: grouped cards, rows, switches, segmented control, slider. */
final class Ui {
    static boolean dark;
    static int BG, CARD, TEXT, SUB, SEP, ACCENT, GREEN, ORANGE, RED, FILL;

    static void theme(Context c) {
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        String forced = Hub.get(c).prefs.getString("appearance", "system");
        if (forced.equals("dark")) dark = true; else if (forced.equals("light")) dark = false;
        BG = dark ? 0xFF0B1420 : 0xFFF1F6FA;
        CARD = dark ? 0xFF152335 : 0xFFFFFFFF;
        TEXT = dark ? 0xFFF3F9FC : 0xFF152633;
        SUB = dark ? 0xFFADC3CF : 0xFF4F6573;
        SEP = dark ? 0xFF2F4658 : 0xFFD9E4EB;
        ACCENT = dark ? 0xFF7DDCFF : 0xFF005B77;
        GREEN = dark ? 0xFF79E8B6 : 0xFF056343;
        ORANGE = dark ? 0xFFFFC386 : 0xFF954300;
        RED = dark ? 0xFFFFA9AA : 0xFFA82434;
        FILL = dark ? 0xFF24384B : 0xFFE1EDF3;
    }

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** Small grey caps title above a group. */
    static TextView header(Context c, String s) {
        TextView t = text(c, s.toUpperCase(java.util.Locale.ROOT), 13, SUB, false);
        t.setLetterSpacing(0.04f);
        if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        t.setPadding(dp(c, 32), dp(c, 22), dp(c, 32), dp(c, 7));
        return t;
    }

    static TextView footer(Context c, String s) {
        TextView t = text(c, s, 13, SUB, false);
        t.setPadding(dp(c, 32), dp(c, 7), dp(c, 32), dp(c, 2));
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    /** A rounded white group; add rows with {@link #add}. */
    static LinearLayout card(Context c) {
        LinearLayout l = vertical(c);
        l.setBackground(round(CARD, dp(c, 18)));
        l.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, 16), 0, dp(c, 16), 0);
        l.setLayoutParams(lp);
        return l;
    }

    /** Adds a row, with a hairline separator after the first. */
    static void add(LinearLayout card, View row) {
        Context c = card.getContext();
        if (card.getChildCount() > 0) {
            View sep = new View(c);
            sep.setBackgroundColor(SEP);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.5f)));
            lp.leftMargin = dp(c, 16);
            card.addView(sep, lp);
        }
        card.addView(row);
    }

    static final class Row {
        LinearLayout view; TextView title, value, sub; View accessory;
    }

    static Row row(Context c, String title, String value, boolean chevron, View.OnClickListener click) {
        Row r = new Row();
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(c, 48));
        l.setPadding(dp(c, 16), dp(c, 6), dp(c, 14), dp(c, 6));
        LinearLayout texts = vertical(c);
        r.title = text(c, title, 17, TEXT, false);
        texts.addView(r.title);
        r.sub = text(c, "", 13, SUB, false);
        r.sub.setVisibility(View.GONE);
        texts.addView(r.sub);
        l.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.value = text(c, value == null ? "" : value, 17, SUB, false);
        r.value.setSingleLine(true);
        r.value.setEllipsize(TextUtils.TruncateAt.END);
        r.value.setMaxWidth(dp(c, 190));
        l.addView(r.value);
        if (chevron) {
            TextView ch = text(c, "›", 24, SEP, false);
            ch.setPadding(dp(c, 8), 0, 0, dp(c, 2));
            l.addView(ch);
        }
        if (click != null) {
            l.setOnClickListener(click);
            l.setFocusable(true);
            l.setBackground(pressable(c));
        }
        r.view = l;
        return r;
    }

    static Row toggleRow(Context c, String title, String sub, boolean on, Switch.OnChange change) {
        Row r = row(c, title, null, false, null);
        if (sub != null) { r.sub.setText(sub); r.sub.setVisibility(View.VISIBLE); r.sub.setPadding(0, dp(c, 2), dp(c, 8), 0); }
        Switch s = new Switch(c, on, change);
        s.label(title);
        r.view.addView(s, new LinearLayout.LayoutParams(dp(c, 58), dp(c, 48)));
        r.accessory = s;
        r.view.setOnClickListener(v -> s.toggle());
        return r;
    }

    static android.graphics.drawable.Drawable pressable(Context c) {
        android.graphics.drawable.StateListDrawable d = new android.graphics.drawable.StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, new android.graphics.drawable.ColorDrawable(dark ? 0xFF3A3A3C : 0xFFD1D1D6));
        d.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        return d;
    }

    /** Dims once at the top (nested dimming would multiply), disables the whole subtree. */
    static void enable(View v, boolean on) {
        v.setAlpha(1f); // keep unavailable labels readable; widgets signal disabled state via their accessibility nodes
        setEnabledDeep(v, on);
    }

    private static void setEnabledDeep(View v, boolean on) {
        v.setEnabled(on);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) setEnabledDeep(((ViewGroup) v).getChildAt(i), on);
    }

    /** A pill-shaped label: green "Works", orange "Needs ...", grey "Not possible". */
    static TextView chip(Context c, String s, int color) {
        TextView t = text(c, s, 12, color, true);
        GradientDrawable g = round((color & 0x00FFFFFF) | 0x26000000, dp(c, 10));
        t.setBackground(g);
        t.setPadding(dp(c, 8), dp(c, 2), dp(c, 8), dp(c, 3));
        return t;
    }

    // ===================================================================== Switch

    static final class Switch extends View {
        interface OnChange { void changed(boolean on); }
        private boolean on; private float pos; private final OnChange cb;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Switch(Context c, boolean on, OnChange cb) {
            super(c); this.on = on; this.pos = on ? 1 : 0; this.cb = cb;
            setLayerType(LAYER_TYPE_SOFTWARE, null);
            setOnClickListener(v -> toggle());
            setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(android.widget.Switch.class.getName());
                    info.setCheckable(true);
                    info.setChecked(Switch.this.on);
                }
            });
        }

        boolean isOn() { return on; }

        void set(boolean v) { if (v != on) { on = v; animateTo(); } }

        void label(CharSequence s) { setContentDescription(s); }

        void toggle() {
            if (!isEnabled()) return;
            on = !on; animateTo();
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            if (cb != null) cb.changed(on);
        }

        private void animateTo() {
            ValueAnimator a = ValueAnimator.ofFloat(pos, on ? 1 : 0).setDuration(180);
            a.addUpdateListener(x -> { pos = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float trackH = Math.min(dp(getContext(), 30), h);
            float trackW = Math.min(dp(getContext(), 51), w);
            float left = (w - trackW) / 2, top = (h - trackH) / 2;
            r.set(left, top, left + trackW, top + trackH);
            p.setShadowLayer(0, 0, 0, 0);
            p.setColor(blend(SEP, isEnabled() ? GREEN : SUB, pos));
            cv.drawRoundRect(r, trackH / 2, trackH / 2, p);
            float m = trackH * .09f, rad = trackH / 2 - m;
            float cx = left + m + rad + (trackW - 2 * m - 2 * rad) * pos;
            p.setColor(Color.WHITE);
            p.setShadowLayer(trackH * .08f, 0, trackH * .05f, 0x40000000);
            cv.drawCircle(cx, h / 2, rad, p);
        }
    }

    static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    // ===================================================================== Segmented

    /** iOS-like segmented control with a small drawn icon over each label. */
    static final class Segmented extends View {
        interface OnPick { void picked(int index); }
        final String[] labels; final int[] icons; int selected = -1; float anim = -1; OnPick cb;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final int[] actionIds;
        private int pressed = -1;

        Segmented(Context c, String[] labels, int[] icons, OnPick cb) {
            super(c); this.labels = labels; this.icons = icons; this.cb = cb;
            actionIds = new int[labels.length];
            for (int i = 0; i < labels.length; i++) actionIds[i] = View.generateViewId();
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        void select(int i) {
            setContentDescription("Noise control: " + (i >= 0 && i < labels.length ? labels[i] : "not available"));
            if (i == selected) return;
            float from = anim < 0 ? i : anim;
            selected = i;
            if (i < 0) { anim = -1; invalidate(); return; }
            ValueAnimator a = ValueAnimator.ofFloat(from, i).setDuration(200);
            a.addUpdateListener(x -> { anim = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(resolveSize(dp(getContext(), 300), w), resolveSize(dp(getContext(), icons != null ? 78 : 48), h));
        }

        private boolean pick(int i) {
            if (!isEnabled() || cb == null || i < 0 || i >= labels.length) return false;
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            cb.picked(i);
            return true;
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (isEnabled()) for (int i = 0; i < labels.length; i++)
                if (i != selected) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(actionIds[i], "Select " + labels[i]));
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            for (int i = 0; i < actionIds.length; i++) if (action == actionIds[i]) return pick(i);
            return super.performAccessibilityAction(action, args);
        }

        @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                int i = selected < 0 ? 0 : selected + (keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                return pick(Math.max(0, Math.min(labels.length - 1, i)));
            }
            return super.onKeyDown(keyCode, event);
        }

        @Override public boolean performClick() {
            super.performClick();
            return pick(pressed);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled()) return false;
            int i = e.getY() >= 0 && e.getY() <= getHeight() ? ControlGeometry.segment(e.getX(), getWidth(), labels.length) : -1;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { pressed = i; return i >= 0; }
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                if (i >= 0 && i == pressed) performClick();
                pressed = -1;
            } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) pressed = -1;
            return true;
        }

        @Override protected void onDraw(Canvas cv) {
            Context c = getContext();
            float w = getWidth(), h = getHeight(), m = dp(c, 2), seg = w / labels.length, rad = dp(c, 9);
            r.set(0, 0, w, h);
            p.setShadowLayer(0, 0, 0, 0);
            p.setStyle(Paint.Style.FILL);
            p.setColor(dark ? 0xFF2C2C2E : 0xFFEEEEF0);
            cv.drawRoundRect(r, rad, rad, p);
            if (anim >= 0) {
                r.set(anim * seg + m, m, anim * seg + seg - m, h - m);
                p.setColor(dark ? 0xFF636366 : Color.WHITE);
                p.setShadowLayer(dp(c, 3), 0, dp(c, 1), 0x22000000);
                cv.drawRoundRect(r, rad - m, rad - m, p);
                p.setShadowLayer(0, 0, 0, 0);
            }
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(c, icons != null ? 11.5f : 13));
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            for (int i = 0; i < labels.length; i++) {
                float cx = seg * i + seg / 2;
                boolean sel = i == selected;
                int col = sel ? TEXT : (dark ? 0xFFD0D0D5 : 0xFF3A3A3C);
                if (icons != null) {
                    Icons.draw(cv, icons[i], cx, h * 0.38f, dp(c, 11), col, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(col);
                    String label = TextUtils.ellipsize(labels[i], new android.text.TextPaint(p), Math.max(1, seg - dp(c, 7)), TextUtils.TruncateAt.END).toString();
                    cv.drawText(label, cx, h * 0.82f, p);
                } else {
                    p.setColor(col);
                    cv.drawText(labels[i], cx, h / 2 + p.getTextSize() * 0.36f, p);
                }
                if (i > 0 && anim >= 0 && Math.abs(anim - i) > 0.9f && Math.abs(anim - (i - 1)) > 0.9f) {
                    p.setColor(SEP);
                    cv.drawRect(seg * i - 0.5f, h * 0.25f, seg * i + 0.5f, h * 0.75f, p);
                }
            }
        }
    }

    // ===================================================================== Slider

    static final class Slider extends View {
        interface OnChange { void changed(int value, boolean done); }
        int value; final OnChange cb;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Slider(Context c, int value, OnChange cb) {
            super(c); this.cb = cb;
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setLayerType(LAYER_TYPE_SOFTWARE, null);
            showValue(value);
        }

        private boolean dragging;
        private int beforeDrag;

        private void showValue(int v) {
            value = Math.max(0, Math.min(100, v));
            setContentDescription("Adaptive Audio level, " + value + " percent");
            invalidate();
        }

        void set(int v) { if (!dragging && v != value) showValue(v); }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(resolveSize(dp(getContext(), 240), w), resolveSize(dp(getContext(), 48), h));
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(android.widget.SeekBar.class.getName());
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0, 100, value));
            if (isEnabled()) {
                info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
                if (value < 100) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
                if (value > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
            }
        }

        private boolean commit(int v) {
            if (!isEnabled() || v < 0 || v > 100) return false;
            showValue(v);
            if (cb != null) cb.changed(value, true);
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
            return true;
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId() && args != null
                    && args.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)) {
                float n = args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE);
                return Float.isFinite(n) && n >= 0 && n <= 100 && commit(Math.round(n));
            }
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return commit(Math.min(100, value + 5));
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return commit(Math.max(0, value - 5));
            return super.performAccessibilityAction(action, args);
        }

        @Override public boolean onKeyDown(int key, KeyEvent event) {
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) return commit(Math.max(0, value - 5));
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return commit(Math.min(100, value + 5));
            return super.onKeyDown(key, event);
        }

        @Override public boolean performClick() {
            super.performClick();
            return commit(value);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled()) return false;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_CANCEL) {
                if (dragging) showValue(beforeDrag);
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            }
            int v = ControlGeometry.percent(e.getX(), getWidth(), dp(getContext(), 14));
            if (action == MotionEvent.ACTION_DOWN) {
                if (v < 0) return false;
                beforeDrag = value;
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (!dragging) return false;
            if (v >= 0) showValue(v);
            if (action == MotionEvent.ACTION_UP) {
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                if (v >= 0) performClick(); else showValue(beforeDrag);
            }
            return true;
        }

        @Override protected void onDraw(Canvas cv) {
            Context c = getContext();
            float w = getWidth(), h = getHeight(), rad = dp(c, 14), th = dp(c, 4);
            float x = rad + (w - 2 * rad) * value / 100f;
            p.setShadowLayer(0, 0, 0, 0);
            p.setColor(dark ? 0xFF3A3A3C : 0xFFE5E5EA);
            cv.drawRoundRect(rad, h / 2 - th / 2, w - rad, h / 2 + th / 2, th, th, p);
            p.setColor(ACCENT);
            cv.drawRoundRect(rad, h / 2 - th / 2, x, h / 2 + th / 2, th, th, p);
            p.setColor(Color.WHITE);
            p.setShadowLayer(dp(c, 3), 0, dp(c, 1.5f), 0x38000000);
            cv.drawCircle(x, h / 2, rad, p);
        }
    }

    // ===================================================================== Nav bar

    static View navBar(Context c, String title, Runnable back) {
        FrameLayout f = new FrameLayout(c);
        f.setMinimumHeight(dp(c, 48));
        if (back != null) {
            TextView b = text(c, "‹ Back", 17, ACCENT, false);
            b.setPadding(dp(c, 10), dp(c, 10), dp(c, 16), dp(c, 10));
            b.setMinHeight(dp(c, 48));
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setContentDescription("Back");
            b.setOnClickListener(v -> back.run());
            f.addView(b, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.CENTER_VERTICAL));
        }
        TextView t = text(c, title, 17, TEXT, true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setMaxWidth(dp(c, 220));
        f.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        return f;
    }

    static void addSpace(LinearLayout l, int dpH) {
        View v = new View(l.getContext());
        l.addView(v, new LinearLayout.LayoutParams(1, dp(l.getContext(), dpH)));
    }

    private Ui() {}

    // ===================================================================== Icons

    /** Tiny procedural icons (no images), for the noise-control segments. */
    static final class Icons {
        static final int OFF = 0, TRANSPARENCY = 1, ADAPTIVE = 2, ANC = 3;

        static void draw(Canvas c, int which, float cx, float cy, float r, int color, Paint p) {
            p.setColor(color);
            p.setStrokeWidth(r * 0.16f);
            p.setStrokeCap(Paint.Cap.ROUND);
            switch (which) {
                case OFF:
                    p.setStyle(Paint.Style.STROKE);
                    head(c, cx, cy, r, p);
                    c.drawLine(cx - r, cy - r, cx + r, cy + r, p);
                    break;
                case TRANSPARENCY:
                    p.setStyle(Paint.Style.STROKE);
                    head(c, cx, cy, r * 0.8f, p);
                    p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < 10; i++) {
                        double a = Math.PI * 2 * i / 10;
                        c.drawCircle(cx + (float) Math.cos(a) * r * 1.18f, cy + (float) Math.sin(a) * r * 1.18f, r * 0.09f, p);
                    }
                    break;
                case ADAPTIVE:
                    p.setStyle(Paint.Style.STROKE);
                    head(c, cx - r * 0.15f, cy + r * 0.1f, r * 0.85f, p);
                    p.setStyle(Paint.Style.FILL);
                    star(c, cx + r * 0.85f, cy - r * 0.75f, r * 0.42f, p);
                    break;
                default:
                    p.setStyle(Paint.Style.STROKE);
                    head(c, cx, cy, r * 0.62f, p);
                    c.drawCircle(cx, cy, r * 1.08f, p);
                    break;
            }
            p.setStyle(Paint.Style.FILL);
        }

        /** A person's head and shoulders. */
        private static void head(Canvas c, float cx, float cy, float r, Paint p) {
            c.drawCircle(cx, cy - r * 0.35f, r * 0.38f, p);
            Path s = new Path();
            s.moveTo(cx - r * 0.75f, cy + r * 0.85f);
            s.quadTo(cx - r * 0.7f, cy + r * 0.15f, cx, cy + r * 0.15f);
            s.quadTo(cx + r * 0.7f, cy + r * 0.15f, cx + r * 0.75f, cy + r * 0.85f);
            c.drawPath(s, p);
        }

        private static void star(Canvas c, float cx, float cy, float r, Paint p) {
            Path s = new Path();
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i - Math.PI / 2;
                float rr = i % 2 == 0 ? r : r * 0.3f;
                float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
                if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
            }
            s.close();
            c.drawPath(s, p);
        }
    }
}
