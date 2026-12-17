package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.TypedValue;
import android.view.View;

import java.text.DateFormat;
import java.util.Date;

/** Time-positioned line charts and discrete bars with a real zero baseline. */
public final class ChartView extends View {
    private double[] values = new double[0];
    private String[] labels;
    private long[] times;
    private long from, to;
    private boolean bars;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint();
    private String unit = "";

    public ChartView(Context c, int color, int textColor) {
        super(c);
        line.setColor(color);
        line.setStrokeWidth(dp(2.5f));
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setColor(textColor);
        text.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        text.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
        grid.setColor(Views.alpha(textColor, 0x44));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private float dp(float n) { return n * getResources().getDisplayMetrics().density; }

    public ChartView set(double[] values, String[] labels, boolean bars, String unit) {
        this.times = null; this.labels = labels; this.bars = bars;
        return data(values, unit);
    }

    public ChartView timeSeries(double[] values, long[] times, long from, long to, String unit) {
        if (values.length != times.length || to <= from) throw new IllegalArgumentException("Invalid time axis");
        this.times = times.clone(); this.from = from; this.to = to; this.labels = null; this.bars = false;
        return data(values, unit);
    }

    private ChartView data(double[] values, String unit) {
        this.values = values.clone(); this.unit = unit;
        int n = 0; double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
        for (double v : this.values) if (Double.isFinite(v)) { n++; lo = Math.min(lo, v); hi = Math.max(hi, v); }
        String hint = times != null ? " Recorded over time; gaps indicate missing samples." : "";
        setContentDescription(n == 0 ? "No " + unit + " readings recorded."
                : "Chart: " + n + " readings, " + (lo == hi ? value(lo) : value(lo) + " to " + value(hi)) + "." + hint);
        invalidate(); return this;
    }

    private String value(double n) {
        if (Math.abs(n) >= 1000) return Stats.f0(n) + " " + unit;
        return Stats.f1(n) + " " + unit;
    }

    @Override protected void onMeasure(int w, int h) {
        float ts = text.getTextSize();
        setMeasuredDimension(resolveSize((int) dp(280), w), resolveSize((int) Math.max(dp(158), ts * 9), h));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), ts = text.getTextSize();
        ChartScale scale = ChartScale.of(values, bars);
        if (scale == null) { c.drawText("No readings recorded yet", dp(6), h / 2, text); return; }
        float top = ts, bottom = h - ts * 1.6f, right = w - dp(7);
        float left = Math.min(w * .42f, Math.max(text.measureText(value(scale.min)), text.measureText(value(scale.max))) + dp(8));
        if (right <= left || bottom <= top) return;
        for (int i = 0; i <= 2; i++) {
            double val = scale.min + i * (scale.max - scale.min) / 2;
            float y = y(scale, val, top, bottom);
            c.drawLine(left, y, right, y, grid);
            String label = value(val);
            if (text.measureText(label) <= left - dp(3)) c.drawText(label, 0, y + ts * .26f, text);
        }
        float width = right - left, n = values.length;
        if (bars) {
            float slot = width / n;
            float zero = y(scale, 0, top, bottom);
            c.drawLine(left, zero, right, zero, grid);
            line.setStyle(Paint.Style.FILL);
            for (int i = 0; i < values.length; i++) {
                if (!Double.isFinite(values[i]) || values[i] == 0) continue;
                float yy = y(scale, values[i], top, bottom);
                c.drawRoundRect(left + (i + .16f) * slot, Math.min(zero, yy),
                        left + (i + .84f) * slot, Math.max(zero, yy), dp(2), dp(2), line);
            }
        } else {
            Path path = new Path(); int last = -1;
            line.setStyle(Paint.Style.FILL);
            for (int i = 0; i < values.length; i++) {
                double f = times == null ? i / Math.max(1, n - 1) : ChartScale.timeFraction(times[i], from, to);
                if (!Double.isFinite(values[i]) || !Double.isFinite(f) || f < 0 || f > 1) { last = -1; continue; }
                float x = left + width * (float) f, yy = y(scale, values[i], top, bottom);
                if (last < 0 || (times != null && !ChartScale.canConnect(times[last], times[i]))) {
                    path.moveTo(x, yy);
                    c.drawCircle(x, yy, dp(2), line);
                } else path.lineTo(x, yy);
                last = i;
            }
            line.setStyle(Paint.Style.STROKE);
            c.drawPath(path, line);
        }
        if (times != null) {
            DateFormat time = android.text.format.DateFormat.getTimeFormat(getContext());
            String start = time.format(new Date(from)), end = time.format(new Date(to));
            if (text.measureText(start) + text.measureText(end) + dp(16) <= width) {
                c.drawText(start, left, h - dp(3), text);
                c.drawText(end, right - text.measureText(end), h - dp(3), text);
            }
        } else if (labels != null) {
            float lastEnd = left;
            for (int i = 0; i < Math.min(labels.length, values.length); i++) {
                String label = labels[i]; if (label == null) continue;
                float tw = text.measureText(label);
                float center = left + width * (bars ? (i + .5f) / n : i / Math.max(1, n - 1));
                float start = Math.min(Math.max(left, center - tw / 2), right - tw);
                if (start < lastEnd) continue;
                c.drawText(label, start, h - dp(3), text);
                lastEnd = start + tw + dp(6);
            }
        }
    }

    private static float y(ChartScale scale, double val, float top, float bottom) {
        return bottom - (float) (scale.fraction(val) * (bottom - top));
    }
}
