package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Colourful drawing components used by the screens. All of them draw only the data they are given. */
public final class Views {
    private Views() { }

    // shared colours
    public static final int GREEN = 0xFF22C55E, TEAL = 0xFF14B8A6, BLUE = 0xFF3B82F6, PURPLE = 0xFF8B5CF6,
            PINK = 0xFFEC4899, CORAL = 0xFFF43F5E, AMBER = 0xFFF59E0B, ORANGE = 0xFFF97316, CYAN = 0xFF06B6D4, LIME = 0xFF84CC16;

    public static int levelColor(int level) { return level <= 15 ? CORAL : level <= 30 ? ORANGE : level <= 50 ? AMBER : GREEN; }
    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    static float dp(View v, float x) { return x * v.getResources().getDisplayMetrics().density; }
    static float sp(View v, float x) {
        return android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, x, v.getResources().getDisplayMetrics());
    }

    // ---------------------------------------------------------------- ring gauge
    /** 270° gauge with the level, an optional marker (alarm level) and two centre lines. ticks = dotted style. */
    public static final class Ring extends View {
        int level, marker = -1, track, textColor, subColor; boolean ticks, charging; String big, small, under;
        int[] colors; float sizeDp = 210;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Ring(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES); }
        public Ring set(int level, boolean charging, int marker, String big, String small, String under) {
            int l = Math.max(0, Math.min(100, level));
            if (getContentDescription() != null && l == this.level && charging == this.charging && marker == this.marker && java.util.Objects.equals(big, this.big)
                    && java.util.Objects.equals(small, this.small) && java.util.Objects.equals(under, this.under)) return this;   // nothing new to draw
            this.level = l; this.charging = charging; this.marker = marker; this.big = big; this.small = small; this.under = under;
            String description = (big == null ? "Battery reading unavailable" : big)
                    + (small == null || small.isEmpty() ? "" : ", " + small)
                    + (under == null || under.isEmpty() ? "" : ", " + under)
                    + (marker > 0 && marker < 100 ? ", alert at " + marker + " percent" : "");
            setContentDescription(description); invalidate(); return this;
        }
        public Ring style(int track, int textColor, int subColor, boolean ticks, float sizeDp) {
            this.track = track; this.textColor = textColor; this.subColor = subColor; this.ticks = ticks; this.sizeDp = sizeDp; return this;
        }
        public Ring colors(int... c) { colors = c; return this; }
        @Override protected void onMeasure(int w, int h) {
            int desired = (int) dp(this, sizeDp);
            int width = resolveSize(desired, w);
            setMeasuredDimension(width, resolveSize(Math.min(width, desired), h));
        }
        private void centered(Canvas canvas, String label, float x, float y, float size, float maxWidth) {
            p.setTextSize(size);
            float measured = p.measureText(label);
            if (measured > maxWidth && measured > 0) p.setTextSize(size * maxWidth / measured);
            canvas.drawText(label, x, y, p);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, stroke = dp(this, ticks ? 3 : 14);
            float r = Math.min(w, h) / 2 - dp(this, ticks ? 14 : 18);
            if (r <= dp(this, 10)) return;
            RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
            int[] cols = colors != null ? colors : charging ? new int[]{TEAL, GREEN, LIME} : new int[]{CORAL, ORANGE, AMBER, GREEN};
            // gradient along the arc (starts at 135°)
            int[] sweep = new int[cols.length + 1]; float[] pos = new float[cols.length + 1];
            for (int i = 0; i < cols.length; i++) { sweep[i] = cols[i]; pos[i] = 0.75f * i / Math.max(1, cols.length - 1); }
            sweep[cols.length] = cols[0]; pos[cols.length] = 1f;
            SweepGradient g = new SweepGradient(cx, cy, sweep, pos);
            Matrix m = new Matrix(); m.setRotate(135, cx, cy); g.setLocalMatrix(m);
            if (ticks) {
                int n = 60; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(stroke); p.setStyle(Paint.Style.STROKE);
                for (int i = 0; i <= n; i++) {
                    double a = Math.toRadians(135 + 270.0 * i / n);
                    boolean on = level > 0 && i * 100.0 / n <= level;
                    p.setShader(on ? g : null); p.setColor(on ? 0xFFFFFFFF : track);
                    float r1 = r - dp(this, 7), r2 = r + dp(this, 7);
                    c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1, cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, p);
                }
                p.setShader(null);
            } else {
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(stroke);
                p.setShader(null); p.setColor(track); c.drawArc(o, 135, 270, false, p);
                if (level > 0) { p.setColor(0xFFFFFFFF); p.setShader(g); c.drawArc(o, 135, 270f * level / 100, false, p); p.setShader(null); }
            }
            if (marker > 0 && marker < 100) {
                double a = Math.toRadians(135 + 270.0 * marker / 100);
                float mx = cx + (float) Math.cos(a) * r, my = cy + (float) Math.sin(a) * r;
                p.setStyle(Paint.Style.FILL); p.setColor(BLUE); c.drawCircle(mx, my, dp(this, 13), p);
                p.setColor(0xFFFFFFFF); p.setTextSize(sp(this, 9)); p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
                c.drawText(marker + "%", mx, my + sp(this, 3), p); p.setFakeBoldText(false);
            }
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
            float inner = (r - stroke / 2) * 1.55f;
            float numberSize = Math.min(sp(this, sizeDp / 4.4f), r * .78f);
            float numberY = cy + numberSize * .22f;
            if (big != null) { p.setColor(textColor); p.setFakeBoldText(true); centered(c, big, cx, numberY, numberSize, inner); p.setFakeBoldText(false); }
            if (small != null) { p.setColor(subColor); p.setLetterSpacing(.10f); centered(c, small, cx, numberY + r * .25f, Math.min(sp(this, 12), r * .20f), inner); p.setLetterSpacing(0); }
            if (under != null) { p.setColor(subColor); centered(c, under, cx, h - dp(this, 7), Math.min(sp(this, 12), r * .20f), w - dp(this, 8)); }
        }
    }

    // ---------------------------------------------------------------- level history bars
    /** Battery level over a time window as bars, coloured by what the phone was doing. */
    public static final class LevelBars extends View {
        final List<Db.Sample> s = new ArrayList<>(); long from, to; int n = 48, textColor, grid;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public LevelBars(Context c, int textColor) { super(c); this.textColor = textColor; grid = alpha(textColor, 0x44); }
        public LevelBars set(List<Db.Sample> samples, long from, long to, int bars) { s.clear(); s.addAll(samples); this.from = from; this.to = to; n = bars; invalidate(); return this; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) dp(this, 170)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), top = dp(this, 16), bottom = getHeight() - dp(this, 20), left = dp(this, 2);
            p.setTextSize(sp(this, 10)); p.setColor(textColor);
            Paint d = new Paint(Paint.ANTI_ALIAS_FLAG); d.setColor(grid); d.setStyle(Paint.Style.STROKE); d.setStrokeWidth(dp(this, 1));
            d.setPathEffect(new DashPathEffect(new float[]{dp(this, 4), dp(this, 4)}, 0));
            c.drawLine(left, top, w, top, d); c.drawLine(left, (top + bottom) / 2, w, (top + bottom) / 2, d);
            c.drawText("100%", left, top - dp(this, 3), p);
            float bw = (w - left) / n; long span = (to - from) / n; int k = 0;
            for (int i = 0; i < n; i++) {
                long a = from + i * span, b = a + span; int lvl = -1; int on = 0, off = 0, ch = 0;
                while (k < s.size() && s.get(k).ts < a) k++;
                int j = k;
                while (j < s.size() && s.get(j).ts < b) { Db.Sample x = s.get(j); lvl = x.level; if (x.plugged > 0) ch++; else if (x.screen) on++; else off++; j++; }
                float x0 = left + i * bw + bw * 0.14f, x1 = left + (i + 1) * bw - bw * 0.14f;
                if (lvl < 0) { p.setColor(alpha(textColor, 0x33)); c.drawRect(x0, bottom - dp(this, 2), x1, bottom, p); continue; }
                int col = ch >= on && ch >= off && ch > 0 ? GREEN : on >= off ? BLUE : PURPLE;
                float y = bottom - (bottom - top) * lvl / 100f;
                p.setColor(0xFFFFFFFF); p.setShader(new LinearGradient(0, y, 0, bottom, col, alpha(col, 0x99), Shader.TileMode.CLAMP));
                c.drawRoundRect(new RectF(x0, y, x1, bottom), dp(this, 2), dp(this, 2), p); p.setShader(null);
            }
            p.setColor(textColor);
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
            for (int i = 0; i <= 3; i++) {
                long t = from + (to - from) * i / 3; String l = f.format(new java.util.Date(t));
                float x = left + (w - left) * i / 3f - (i == 3 ? p.measureText(l) : i == 0 ? 0 : p.measureText(l) / 2);
                c.drawText(l, x, getHeight() - dp(this, 4), p);
            }
        }
    }

    // ---------------------------------------------------------------- timeline lanes
    public static final class Lane { public final String name; public final int color; public final List<long[]> iv = new ArrayList<>(); public Lane(String n, int c) { name = n; color = c; } }

    /** Horizontal lanes (screen on, screen off, deep sleep, awake, charging) over a time window. */
    public static final class Lanes extends View {
        final List<Lane> lanes = new ArrayList<>(); long from, to; int textColor, track;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Lanes(Context c, int textColor, int track) { super(c); this.textColor = textColor; this.track = track; }
        public Lanes set(List<Lane> l, long from, long to) { boolean taller = l.size() != lanes.size(); lanes.clear(); lanes.addAll(l); this.from = from; this.to = to; if (taller) requestLayout(); invalidate(); return this; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) dp(this, 46 * Math.max(1, lanes.size()))); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), rowH = dp(this, 46);
            for (int i = 0; i < lanes.size(); i++) {
                Lane l = lanes.get(i); float y = i * rowH;
                p.setColor(l.color); c.drawCircle(dp(this, 5), y + dp(this, 11), dp(this, 4), p);
                p.setColor(textColor); p.setTextSize(sp(this, 12)); c.drawText(l.name, dp(this, 14), y + dp(this, 15), p);
                RectF tr = new RectF(0, y + dp(this, 22), w, y + dp(this, 40));
                p.setColor(track); c.drawRoundRect(tr, dp(this, 6), dp(this, 6), p);
                p.setColor(l.color);
                for (long[] iv : l.iv) {
                    long a = Math.max(from, iv[0]), b = Math.min(to, iv[1]); if (b <= a) continue;
                    float x0 = w * (a - from) / (float) (to - from), x1 = Math.max(x0 + dp(this, 2), w * (b - from) / (float) (to - from));
                    c.drawRoundRect(new RectF(x0, tr.top, x1, tr.bottom), dp(this, 4), dp(this, 4), p);
                }
            }
        }
    }

    // ---------------------------------------------------------------- range bar (from % to %)
    public static final class Range extends View {
        int a, b, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Range(Context c, int from, int to, int color) { super(c); a = Math.min(from, to); b = Math.max(from, to); this.color = color; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) dp(this, 8)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2;
            p.setColor(alpha(color, 0x38)); c.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
            p.setColor(0xFFFFFFFF); p.setShader(new LinearGradient(w * a / 100f, 0, w * b / 100f, 0, alpha(color, 0xCC), color, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(w * a / 100f, 0, Math.max(w * a / 100f + h, w * b / 100f), h), r, r, p); p.setShader(null);
        }
    }

    // ---------------------------------------------------------------- simple horizontal meter
    public static final class Meter extends View {
        float frac; int color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Meter(Context c, double frac, int color) { super(c); this.frac = (float) Math.max(0, Math.min(1, frac)); this.color = color; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) dp(this, 6)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setColor(alpha(color, 0x38)); c.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, p);
            p.setColor(color); if (frac > 0) c.drawRoundRect(new RectF(0, 0, Math.max(h, w * frac), h), h / 2, h / 2, p);
        }
    }

    // ---------------------------------------------------------------- scatter (capacity per session)
    public static final class Scatter extends View {
        final List<double[]> pts = new ArrayList<>(); // x, y, used(1/0)
        double ref = Double.NaN; int textColor; String xl, yl; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public Scatter(Context c, int textColor) { super(c); this.textColor = textColor; }
        public Scatter set(List<double[]> pts, double ref, String xl, String yl) { this.pts.clear(); this.pts.addAll(pts); this.ref = ref; this.xl = xl; this.yl = yl; invalidate(); return this; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) dp(this, 200)); }
        @Override protected void onDraw(Canvas c) {
            float left = dp(this, 40), top = dp(this, 10), right = getWidth() - dp(this, 6), bottom = getHeight() - dp(this, 30);
            p.setTextSize(sp(this, 10)); p.setColor(textColor);
            if (pts.isEmpty()) { c.drawText("No measured sessions yet", left, (top + bottom) / 2, p); return; }
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (double[] q : pts) { lo = Math.min(lo, q[1]); hi = Math.max(hi, q[1]); }
            if (!Double.isNaN(ref)) { lo = Math.min(lo, ref); hi = Math.max(hi, ref); }
            double pad = Math.max(100, (hi - lo) * 0.15); lo = Math.floor((lo - pad) / 100) * 100; hi = Math.ceil((hi + pad) / 100) * 100;
            Paint g = new Paint(); g.setColor(alpha(textColor, 0x30)); g.setStrokeWidth(dp(this, 1));
            for (int i = 0; i <= 4; i++) {
                float y = bottom - (bottom - top) * i / 4f; c.drawLine(left, y, right, y, g);
                c.drawText(Stats.f0(lo + (hi - lo) * i / 4), 0, y + sp(this, 3), p);
            }
            for (int i = 0; i <= 5; i++) { float x = left + (right - left) * i / 5f; c.drawLine(x, top, x, bottom, g); String l = (i * 20) + "%"; c.drawText(l, x - p.measureText(l) / 2, bottom + sp(this, 13), p); }
            c.drawText(xl, (left + right) / 2 - p.measureText(xl) / 2, getHeight() - dp(this, 2), p);
            if (!Double.isNaN(ref)) {
                Paint d = new Paint(Paint.ANTI_ALIAS_FLAG); d.setColor(BLUE); d.setStrokeWidth(dp(this, 1.5f)); d.setStyle(Paint.Style.STROKE);
                d.setPathEffect(new DashPathEffect(new float[]{dp(this, 5), dp(this, 4)}, 0));
                float y = (float) (bottom - (bottom - top) * (ref - lo) / (hi - lo)); c.drawLine(left, y, right, y, d);
            }
            for (double[] q : pts) {
                float x = (float) (left + (right - left) * Math.min(100, q[0]) / 100), y = (float) (bottom - (bottom - top) * (q[1] - lo) / (hi - lo));
                p.setColor(q[2] > 0 ? GREEN : alpha(textColor, 0x77)); c.drawCircle(x, y, dp(this, 4), p);
            }
        }
    }

    // ---------------------------------------------------------------- paired day bars
    public static final class DayBars extends View {
        double[] a = new double[0], b; String[] labels; int ca, cb, textColor; double ref = Double.NaN; String unit = "";
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public DayBars(Context c, int textColor) { super(c); this.textColor = textColor; }
        public DayBars set(double[] a, int ca, double[] b, int cb, String[] labels, double ref, String unit) {
            this.a = a; this.ca = ca; this.b = b; this.cb = cb; this.labels = labels; this.ref = ref; this.unit = unit; invalidate(); return this;
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) dp(this, 150)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), top = dp(this, 14), bottom = getHeight() - dp(this, 18);
            double max = Double.isNaN(ref) ? 0 : ref;
            for (double x : a) if (!Double.isNaN(x)) max = Math.max(max, x);
            if (b != null) for (double x : b) if (!Double.isNaN(x)) max = Math.max(max, x);
            p.setTextSize(sp(this, 10)); p.setColor(textColor);
            if (max <= 0) { c.drawText("No data yet", 0, (top + bottom) / 2, p); return; }
            max *= 1.08;
            c.drawText(Stats.f0(max / 1.08) + unit, 0, top - dp(this, 3), p);
            if (!Double.isNaN(ref)) {
                Paint d = new Paint(Paint.ANTI_ALIAS_FLAG); d.setColor(alpha(textColor, 0x66)); d.setStyle(Paint.Style.STROKE); d.setStrokeWidth(dp(this, 1));
                d.setPathEffect(new DashPathEffect(new float[]{dp(this, 4), dp(this, 4)}, 0));
                float y = (float) (bottom - (bottom - top) * ref / max); c.drawLine(0, y, w, y, d);
            }
            int n = a.length; float slot = w / Math.max(1, n), bw = slot * (b == null ? 0.5f : 0.28f);
            for (int i = 0; i < n; i++) {
                float cx = slot * (i + 0.5f);
                if (b == null) bar(c, cx - bw / 2, a[i], ca, bw, top, bottom, max);
                else { bar(c, cx - bw - dp(this, 1), a[i], ca, bw, top, bottom, max); bar(c, cx + dp(this, 1), b[i], cb, bw, top, bottom, max); }
                if (labels != null && i < labels.length) { p.setColor(textColor); c.drawText(labels[i], cx - p.measureText(labels[i]) / 2, getHeight() - dp(this, 3), p); }
            }
        }
        void bar(Canvas c, float x, double v, int col, float bw, float top, float bottom, double max) {
            if (Double.isNaN(v) || v <= 0) return;
            float y = (float) (bottom - (bottom - top) * v / max);
            p.setColor(col); c.drawRoundRect(new RectF(x, y, x + bw, bottom), bw / 2, bw / 2, p);
        }
    }
}
