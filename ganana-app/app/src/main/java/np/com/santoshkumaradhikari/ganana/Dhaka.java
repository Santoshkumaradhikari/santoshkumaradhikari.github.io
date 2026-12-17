package np.com.santoshkumaradhikari.ganana;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * Geometric patterns after Nepali dhaka weaving, drawn in code. BAND: a woven strip of triangles and diamonds in
 * crimson, black, white, gold and blue. TEXTURE: faint diamonds over a header.
 */
final class Dhaka extends Drawable {
    static final int BAND = 0, TEXTURE = 1;
    final float u; final int mode; final float bottomRadius;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();

    Dhaka(float unitPx, int mode, float bottomRadius) { this.u = unitPx; this.mode = mode; this.bottomRadius = bottomRadius; }

    static final int[] COLS = {0xFFE8B04A, 0xFFFFFFFF, 0xFF1C3F94, 0xFFFFFFFF, 0xFF2B8A3E, 0xFFFFFFFF};

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        if (mode == TEXTURE) {
            c.save();
            if (bottomRadius > 0) {
                Path clip = new Path();
                clip.addRoundRect(new android.graphics.RectF(b), new float[]{0, 0, 0, 0, bottomRadius, bottomRadius, bottomRadius, bottomRadius}, Path.Direction.CW);
                c.clipPath(clip);
            }
            float s = 22 * u;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * u);
            p.setColor(0x14FFFFFF);
            int row = 0;
            for (float y = b.top; y < b.bottom + s; y += s * 0.75f, row++) {
                for (float x = b.left + (row % 2 == 0 ? 0 : s / 2); x < b.right + s; x += s) diamond(c, x, y, s * 0.36f);
            }
            c.restore();
            return;
        }
        float h = b.height(), w = h; // one motif per square
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1A1012);
        c.drawRect(b, p);
        int k = 0;
        for (float x = b.left; x < b.right; x += w, k++) {
            int col = COLS[k % COLS.length];
            // crimson triangles top and bottom
            p.setColor(Ui.CRIMSON);
            path.reset(); path.moveTo(x, b.top); path.lineTo(x + w, b.top); path.lineTo(x + w / 2, b.top + h * 0.34f); path.close(); c.drawPath(path, p);
            path.reset(); path.moveTo(x, b.bottom); path.lineTo(x + w, b.bottom); path.lineTo(x + w / 2, b.bottom - h * 0.34f); path.close(); c.drawPath(path, p);
            // coloured diamond in the middle with a small dot
            p.setColor(col);
            diamondFill(c, x + w / 2, b.top + h / 2, h * 0.26f);
            p.setColor(Ui.CRIMSON);
            diamondFill(c, x + w / 2, b.top + h / 2, h * 0.08f);
            // small side ticks
            p.setColor(COLS[(k + 2) % COLS.length]);
            diamondFill(c, x, b.top + h / 2, h * 0.09f);
        }
    }

    void diamond(Canvas c, float cx, float cy, float r) {
        path.reset(); path.moveTo(cx, cy - r); path.lineTo(cx + r, cy); path.lineTo(cx, cy + r); path.lineTo(cx - r, cy); path.close(); c.drawPath(path, p);
    }

    void diamondFill(Canvas c, float cx, float cy, float r) { diamond(c, cx, cy, r); }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
