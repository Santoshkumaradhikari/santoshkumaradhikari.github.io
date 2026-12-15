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

/**
 * Left bud, right bud and case, each with a battery bar and percentage. The shapes are simple
 * generic earbud outlines drawn in code (no product images).
 */
final class PodsView extends View {
    private PodState s = new PodState();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    boolean compact;

    PodsView(Context c) { super(c); setLayerType(LAYER_TYPE_SOFTWARE, null); }

    void set(PodState st) { s = st; invalidate(); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), compact ? 150 : 178));
    }

    private float d(float v) { return Ui.dp(getContext(), v); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        boolean known = s.source != PodState.Source.NONE;
        boolean hasCase = s.model.has(Models.CASE);
        float budH = h * 0.52f, top = h * 0.06f;
        float colW = w / (hasCase ? 3f : 2f);
        // buds
        drawBud(c, colW * 0.5f + (hasCase ? d(10) : 0), top, budH, true, known && s.left >= 0);
        drawBud(c, colW * 1.5f - (hasCase ? d(4) : 0), top, budH, false, known && s.right >= 0);
        if (hasCase) drawCase(c, colW * 2.5f, top + budH * 0.12f, colW * 0.72f, budH * 0.78f, known && s.caseLevel >= 0);
        float y = top + budH + d(16);
        battery(c, colW * 0.5f, y, s.left, s.leftCharging, known, s.leftInEar ? "In ear" : s.leftInCase ? "In case" : known ? "Out" : "");
        battery(c, colW * 1.5f, y, s.right, s.rightCharging, known, s.rightInEar ? "In ear" : s.rightInCase ? "In case" : known ? "Out" : "");
        if (hasCase) battery(c, colW * 2.5f, y, s.caseLevel, s.caseCharging, known,
                s.lid == PodState.Lid.OPEN ? "Lid open" : s.lid == PodState.Lid.CLOSED ? "Lid closed" : s.caseStale ? "Last seen" : "");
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
        // L / R letter
        p.setColor(Ui.SUB);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(d(12));
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.drawText(left ? "L" : "R", hx - dir * headR * 1.6f, hy + stemH * 0.9f, p);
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

    private void battery(Canvas c, float cx, float y, int level, boolean charging, boolean known, String note) {
        float bw = d(26), bh = d(12);
        float x0 = cx - bw / 2 - d(14);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d(1.2f));
        p.setColor(Ui.SUB);
        r.set(x0, y, x0 + bw, y + bh);
        c.drawRoundRect(r, d(3.5f), d(3.5f), p);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(x0 + bw + d(1), y + bh * 0.32f, x0 + bw + d(2.6f), y + bh * 0.68f, p);
        if (known && level >= 0) {
            p.setColor(level <= 20 ? Ui.RED : charging ? Ui.GREEN : Ui.TEXT);
            r.set(x0 + d(2), y + d(2), x0 + d(2) + (bw - d(4)) * Math.max(0.06f, level / 100f), y + bh - d(2));
            c.drawRoundRect(r, d(1.8f), d(1.8f), p);
        }
        p.setColor(Ui.TEXT);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(d(15));
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        String t = known && level >= 0 ? level + "%" : "—";
        c.drawText(t, x0 + bw + d(6), y + bh * 0.95f, p);
        if (charging && known) {
            float bx = x0 + bw + d(8) + p.measureText(t);
            Path bolt = new Path();
            bolt.moveTo(bx + d(5), y - d(1)); bolt.lineTo(bx, y + bh * 0.6f); bolt.lineTo(bx + d(3.5f), y + bh * 0.6f);
            bolt.lineTo(bx + d(2.5f), y + bh + d(1)); bolt.lineTo(bx + d(7.5f), y + bh * 0.4f); bolt.lineTo(bx + d(4), y + bh * 0.4f);
            bolt.close();
            p.setColor(Ui.GREEN);
            c.drawPath(bolt, p);
        }
        if (!note.isEmpty()) {
            p.setColor(Ui.SUB);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(d(12));
            p.setTypeface(Typeface.DEFAULT);
            c.drawText(note, cx, y + bh + d(18), p);
        }
    }
}
