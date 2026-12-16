package np.com.santoshkumaradhikari.ask;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.TextView;

/** Colours and small view helpers shared by the screens. Light and dark follow the phone. */
final class Ui {
    final Context c;
    final boolean dark;
    final int bg, surface, surface2, line, ink, muted, accent, onAccent;

    Ui(Context c) {
        this.c = c;
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        bg = dark ? 0xFF0E1117 : 0xFFF4F5F9;
        surface = dark ? 0xFF171B23 : 0xFFFFFFFF;
        surface2 = dark ? 0xFF1F2430 : 0xFFF0F2F7;
        line = dark ? 0xFF262C38 : 0xFFE3E6EE;
        ink = dark ? 0xFFF2F4F8 : 0xFF141824;
        muted = dark ? 0xFFB0B8C6 : 0xFF4F5869;
        accent = dark ? 0xFFFF5C76 : 0xFFC8102E;
        onAccent = dark ? 0xFF1A0006 : 0xFFFFFFFF;
    }

    int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics())); }

    GradientDrawable round(int fill, float radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    TextView text(CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    Button button(CharSequence s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(primary ? onAccent : ink);
        b.setBackground(round(primary ? accent : surface2, 22, primary ? 0 : line));
        b.setPadding(dp(18), dp(10), dp(18), dp(10));
        b.setGravity(Gravity.CENTER);
        b.setStateListAnimator(null);
        return b;
    }
}
