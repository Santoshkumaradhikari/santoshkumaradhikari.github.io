package np.com.santoshkumaradhikari.budbridge;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.util.TypedValue;

/**
 * Left bud, right bud and case, each with a battery bar and percentage. The shapes are simple
 * generic earbud outlines drawn in code (no product images).
 */
final class PodsView extends View {
    private PodState s = new PodState();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    boolean compact;

    PodsView(Context c) {
        super(c); setLayerType(LAYER_TYPE_SOFTWARE, null);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void set(PodState st) {
        s = st;
        String label = sourceLabel() + ". Left: " + reading(s.left, s.leftCharging)
                + (s.leftRecent?", last seen":s.leftEstimated?", approximate":"")
                + ". Right: " + reading(s.right, s.rightCharging)+(s.rightRecent?", last seen":s.rightEstimated?", approximate":"");
        if (s.model.has(Models.CASE)) label += ". Case: " + reading(s.caseLevel, !s.caseStale && s.caseCharging)
                + (s.caseRecent && valid(s.caseLevel) ? ", last seen" : s.caseEstimated?", approximate":"");
        if (!label.contentEquals(getContentDescription() == null ? "" : getContentDescription())) setContentDescription(label);
        invalidate();
    }

    private String sourceLabel() {
        switch (s.source) {
            case SIMULATED: return "Demo readings";
            case AAP: return "Earbud reports · about = Bluetooth estimate";
            case BLE: return "Bluetooth broadcast readings";
            default: return "No current battery readings";
        }
    }

    private boolean valid(int level) { return s.source != PodState.Source.NONE && level >= 0 && level <= 100; }

    private String reading(int level, boolean charging) {
        return valid(level) ? level + " percent" + (charging ? ", charging" : "") : "not reported";
    }

    @Override protected void onMeasure(int w, int h) {
        float needed = Math.max(d(compact ? 169 : 204), sp(16) * 7);
        setMeasuredDimension(resolveSize((int) d(280), w), resolveSize((int) needed, h));
    }

    private float d(float v) { return Ui.dp(getContext(), v); }
    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
    private void fitted(Canvas c, String label, float x, float y, float size, float width) {
        if (width <= 0) return;
        p.setTextSize(size);
        float measured = p.measureText(label);
        if (measured > width) p.setTextSize(size * width / measured);
        c.drawText(label, x, y, p);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        boolean hasCase = s.model.has(Models.CASE);
        float colW = w / (hasCase ? 3f : 2f);
        if (colW < d(16) || h < d(90)) return;
        float budH = Math.min(h * .36f, colW * .89f), top = d(12);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.FILL);
        for (int i = 0; i < (hasCase ? 3 : 2); i++) {
            float left = colW * i + d(4), right = colW * (i + 1) - d(4);
            if (right > left) c.drawRoundRect(left, d(3), right, h - d(26), d(16), d(16), p);
        }
        drawBud(c, colW * .5f, top, budH, true, valid(s.left));
        drawBud(c, colW * 1.5f, top, budH, false, valid(s.right));
        if (hasCase) drawCase(c, colW * 2.5f, top + budH * .10f, colW * .63f, budH * .74f, valid(s.caseLevel));
        float y = top + budH + d(9);
        battery(c, colW * .5f, y, colW, "Left", s.left, s.leftCharging,
                s.leftRecent ? "Last seen" : s.leftEstimated ? "About" : s.leftInEar ? "In ear" : s.leftInCase ? "In case" : s.leftAway ? "Not connected" : "");
        battery(c, colW * 1.5f, y, colW, "Right", s.right, s.rightCharging,
                s.rightRecent ? "Last seen" : s.rightEstimated ? "About" : s.rightInEar ? "In ear" : s.rightInCase ? "In case" : s.rightAway ? "Not connected" : "");
        if (hasCase) battery(c, colW * 2.5f, y, colW, "Case", s.caseLevel, !s.caseStale && s.caseCharging,
                s.caseRecent ? "Last seen" : s.caseEstimated ? "About" : s.lid == PodState.Lid.OPEN ? "Lid open" : s.lid == PodState.Lid.CLOSED ? "Lid closed" : "");
        p.setTextAlign(Paint.Align.CENTER); p.setColor(Ui.SUB);
        fitted(c, sourceLabel(), w / 2, h - d(8), sp(12), w - d(12));
    }

    private void shade(float x0, float y0, float x1, float y1, boolean on) {
        int a = on ? 0xFFFFFFFF : 0xFFB9B9BE, b = on ? 0xFFDADAE0 : 0xFF9A9AA0;
        if (Ui.dark) { a = on ? 0xFFF4F4F6 : 0xFF6A6A70; b = on ? 0xFFC9C9CF : 0xFF4E4E54; }
        p.setShader(new LinearGradient(x0, y0, x1, y1, a, b, Shader.TileMode.CLAMP));
    }

    /** An in-ear bud: round head with a short nozzle, and a stem going down. */
    private void drawBud(Canvas c, float cx, float top, float h, boolean left, boolean on) {
        float headR = h * 0.24f, stemW = h * 0.15f, stemH = h * 0.62f;
        float dir = left ? 1 : -1; // stems point inwards, like a pair seen from the front
        float hx = cx, hy = top + headR;
        p.setStyle(Paint.Style.FILL);
        p.setShadowLayer(d(5), 0, d(3), 0x33000000);
        shade(hx - headR, hy - headR, hx + headR, hy + h, on);
        Path stem = new Path();
        float sx = hx + dir * headR * 0.35f;
        r.set(sx - stemW / 2, hy, sx + stemW / 2, hy + stemH);
        stem.addRoundRect(r, stemW / 2, stemW / 2, Path.Direction.CW);
        c.drawPath(stem, p);
        c.drawCircle(hx, hy, headR, p);
        p.setShadowLayer(0, 0, 0, 0);
        p.setShader(null);
        // ear tip and sensor dots
        p.setColor(on ? 0xFFE4E4EA : 0xFF8E8E93);
        if (Ui.dark) p.setColor(on ? 0xFFDADADF : 0xFF5A5A60);
        c.drawCircle(hx - dir * headR * 0.55f, hy - headR * 0.05f, headR * 0.42f, p);
        p.setColor(0xFF2C2C2E);
        c.drawCircle(hx + dir * headR * 0.28f, hy - headR * 0.45f, headR * 0.09f, p);
        r.set(sx - stemW * 0.22f, hy + stemH - stemW * 0.9f, sx + stemW * 0.22f, hy + stemH - stemW * 0.55f);
        c.drawRoundRect(r, stemW * 0.2f, stemW * 0.2f, p);
    }

    private void drawCase(Canvas c, float cx, float top, float w, float h, boolean on) {
        p.setStyle(Paint.Style.FILL);
        p.setShadowLayer(d(6), 0, d(3), 0x33000000);
        shade(cx - w / 2, top, cx + w / 2, top + h, on);
        r.set(cx - w / 2, top, cx + w / 2, top + h);
        c.drawRoundRect(r, w * 0.28f, w * 0.28f, p);
        p.setShadowLayer(0, 0, 0, 0);
        p.setShader(null);
        p.setColor(Ui.dark ? 0xFF8A8A90 : 0xFFC7C7CC);
        p.setStrokeWidth(d(1));
        float ly = top + h * 0.3f;
        c.drawLine(cx - w / 2 + d(2), ly, cx + w / 2 - d(2), ly, p);
        p.setColor(s.caseCharging ? Ui.GREEN : (Ui.dark ? 0xFF6A6A70 : 0xFFB0B0B5));
        c.drawCircle(cx, top + h * 0.62f, d(2.4f), p);
    }

    private void battery(Canvas c, float cx, float y, float colW, String slot, int level, boolean charging, String note) {
        final float width = colW - d(17), textY = y + Math.min(sp(22), colW * .43f);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextAlign(Paint.Align.CENTER); p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.SUB);
        fitted(c, slot, cx, y, sp(12), width);
        p.setColor(valid(level) && level <= 20 ? Ui.RED : Ui.TEXT);
        String amount = valid(level) ? (charging ? "⚡ " : "") + level + "%" : "—";
        fitted(c, amount, cx, textY, sp(20), width);
        float by = textY + d(7), bw = Math.min(d(50), width), cap = d(3), left = cx - bw/2;
        p.setColor(Ui.SEP);
        c.drawRoundRect(left, by, cx + bw/2, by + cap * 2, cap, cap, p);
        if (valid(level) && level > 0) {
            p.setColor(level <= 20 ? Ui.RED : Ui.GREEN);
            float r = left + bw * level / 100f;
            c.drawRoundRect(left, by, r, by + cap * 2, Math.min((r-left)/2,cap), cap, p);
        }
        if (!note.isEmpty()) {
            p.setColor(Ui.SUB); p.setTypeface(Typeface.DEFAULT);
            fitted(c, note, cx, Math.min(getHeight() - d(30), by + d(22)), sp(11), width);
        }
    }
}
