package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Minimal line or bar chart. */
public final class ChartView extends View {
    private double[] v = new double[0];
    private String[] labels;
    private boolean bars;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint();
    private String unit = "";

    public ChartView(Context c, int color, int textColor) {
        super(c);
        line.setColor(color); line.setStrokeWidth(3 * dp()); line.setStyle(Paint.Style.STROKE);
        text.setColor(textColor); text.setTextSize(10 * getResources().getDisplayMetrics().scaledDensity);
        grid.setColor((textColor & 0x00FFFFFF) | 0x33000000);
    }
    float dp() { return getResources().getDisplayMetrics().density; }

    public ChartView set(double[] values, String[] labels, boolean bars, String unit) {
        this.v = values; this.labels = labels; this.bars = bars; this.unit = unit; invalidate(); return this;
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (140 * dp()));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), top = 14 * dp(), bottom = h - 16 * dp(), left = 4 * dp();
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double x : v) if (!Double.isNaN(x)) { min = Math.min(min, x); max = Math.max(max, x); }
        if (min == Double.MAX_VALUE) { c.drawText("No data yet", left, h / 2, text); return; }
        if (bars) min = Math.min(0, min);
        if (max - min < 1e-9) { max += 1; min -= bars ? 0 : 1; }
        c.drawLine(left, bottom, w, bottom, grid);
        c.drawText(Stats.f0(max) + " " + unit, left, top - 2 * dp(), text);
        if (!bars) c.drawText(Stats.f0(min) + " " + unit, left, bottom - 2 * dp(), text);
        int n = v.length;
        if (bars) {
            float bw = (w - left) / n;
            Paint f = new Paint(line); f.setStyle(Paint.Style.FILL);
            for (int i = 0; i < n; i++) {
                if (Double.isNaN(v[i])) continue;
                float y = (float) (bottom - (v[i] - min) / (max - min) * (bottom - top));
                c.drawRect(left + i * bw + bw * 0.15f, y, left + (i + 1) * bw - bw * 0.15f, bottom, f);
            }
        } else {
            Path p = new Path(); boolean started = false;
            for (int i = 0; i < n; i++) {
                if (Double.isNaN(v[i])) { started = false; continue; }
                float x = left + (w - left) * i / Math.max(1, n - 1);
                float y = (float) (bottom - (v[i] - min) / (max - min) * (bottom - top));
                if (!started) { p.moveTo(x, y); started = true; } else p.lineTo(x, y);
            }
            c.drawPath(p, line);
        }
        if (labels != null && labels.length > 0) {
            int step = Math.max(1, labels.length / 6);
            for (int i = 0; i < labels.length; i += step) {
                float x = left + (w - left) * (bars ? (i + 0.5f) / labels.length : i / (float) Math.max(1, labels.length - 1));
                c.drawText(labels[i], Math.min(x, w - text.measureText(labels[i])), h - 3 * dp(), text);
            }
        }
    }
}
