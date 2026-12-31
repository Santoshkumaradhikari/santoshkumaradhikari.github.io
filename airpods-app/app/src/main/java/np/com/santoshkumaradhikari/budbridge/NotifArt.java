package np.com.santoshkumaradhikari.budbridge;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * Draws the pictures inside the status notification: battery rings for left, right and case.
 * Drawn in code so it looks the same on every phone; colours follow light/dark mode.
 */
final class NotifArt {
    static final int GREEN = 0xFF30C85A, ORANGE = 0xFFFF9F0A, RED = 0xFFFF453A, BLUE = 0xFF0A84FF;

    static boolean dark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    static int levelColor(int v, boolean charging) {
        if (charging) return GREEN;
        return v < 0 ? 0xFF8E8E93 : v <= 10 ? RED : v <= 20 ? ORANGE : GREEN;
    }

    static final class Item {
        final String label, status; final int level; final boolean charging;
        Item(String label, int level, boolean charging, String status) { this.label = label; this.level = level; this.charging = charging; this.status = status; }
    }

    static Item[] items(PodState s) {
        boolean known = s.source != PodState.Source.NONE;
        Item l = new Item("Left", s.left, s.leftCharging, !known ? "" : s.leftRecent ? "Last seen" : s.leftEstimated ? "About" : s.leftInEar ? "In ear" : s.leftInCase ? "In case" : s.left < 0 ? "Not seen" : "Out");
        Item r = new Item("Right", s.right, s.rightCharging, !known ? "" : s.rightRecent ? "Last seen" : s.rightEstimated ? "About" : s.rightInEar ? "In ear" : s.rightInCase ? "In case" : s.right < 0 ? "Not seen" : "Out");
        if (s.model.has(Models.SINGLE)) return new Item[]{new Item("Battery", Math.max(s.left, s.right), s.leftCharging || s.rightCharging, s.isWorn() ? "On" : "")};
        if (!s.model.has(Models.CASE)) return new Item[]{l, r};
        String cs = s.caseRecent || s.caseStale ? "Last seen" : s.caseEstimated ? "About" : s.lid == PodState.Lid.OPEN ? "Lid open" : s.lid == PodState.Lid.CLOSED ? "Lid closed" : s.caseStale ? "Last seen" : s.caseLevel < 0 ? "Not seen" : "";
        return new Item[]{l, r, new Item("Case", s.caseLevel, s.caseCharging, cs)};
    }

    /** Grey that reads on both light and dark notification backgrounds. */
    static final int TRACK = 0x478E8E93;

    /** A battery ring: grey track, coloured arc for the level, a bolt at the bottom when charging. */
    static Bitmap ring(Context c, int level, boolean charging) {
        float d = c.getResources().getDisplayMetrics().density;
        int size = Math.round(68 * d);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float stroke = 6.5f * d, inset = stroke / 2f + d;
        RectF r = new RectF(inset, inset, size - inset, size - inset);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(TRACK);
        cv.drawArc(r, 0, 360, false, p);
        if (level >= 0) {
            p.setColor(levelColor(level, charging));
            cv.drawArc(r, -90, Math.max(3, 360f * level / 100f), false, p);
        }
        if (charging) bolt(cv, size / 2f, size * 0.74f, 5.5f * d, GREEN, p);
        return b;
    }

    /** A small battery shape filled to the level. */
    static Bitmap battery(Context c, int level, boolean charging) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.round(18 * d), h = Math.round(9 * d);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float bw = w - 3 * d;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f * d); p.setColor(0x998E8E93);
        cv.drawRoundRect(new RectF(d, d, bw, h - d), 2.5f * d, 2.5f * d, p);
        p.setStyle(Paint.Style.FILL);
        cv.drawRoundRect(new RectF(bw + 0.6f * d, h * 0.32f, w - 0.4f * d, h * 0.68f), d, d, p);
        if (level >= 0) {
            p.setColor(levelColor(level, charging));
            float fw = Math.max(2 * d, (bw - 4.2f * d) * level / 100f);
            cv.drawRoundRect(new RectF(2.6f * d, 2.6f * d, 2.6f * d + fw, h - 2.6f * d), 1.4f * d, 1.4f * d, p);
        }
        if (charging) {
            // bolt with a thin outline so it stands out on the green fill
            Paint o = new Paint(Paint.ANTI_ALIAS_FLAG);
            bolt(cv, bw / 2f + d, h / 2f, 3.6f * d, 0xFFFFFFFF, o);
            bolt(cv, bw / 2f + d, h / 2f, 2.8f * d, 0xFF1C7A36, o);
        }
        return b;
    }

    /** A small lightning bolt (charging). */
    static void bolt(Canvas cv, float cx, float cy, float s, int color, Paint p) {
        Path z = new Path();
        z.moveTo(cx + s * 0.15f, cy - s);
        z.lineTo(cx - s * 0.6f, cy + s * 0.15f);
        z.lineTo(cx - s * 0.02f, cy + s * 0.15f);
        z.lineTo(cx - s * 0.15f, cy + s);
        z.lineTo(cx + s * 0.6f, cy - s * 0.15f);
        z.lineTo(cx + s * 0.02f, cy - s * 0.15f);
        z.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        cv.drawPath(z, p);
    }

    private NotifArt() {}
}
