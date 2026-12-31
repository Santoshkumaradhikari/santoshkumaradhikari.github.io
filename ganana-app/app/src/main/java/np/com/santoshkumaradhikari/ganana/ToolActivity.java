package np.com.santoshkumaradhikari.ganana;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Hosts one tool: a coloured top bar with a back button, and the tool's scrolling content. */
public class ToolActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.edgeToEdge(this);
        String id = getIntent().getStringExtra("tool");
        Tool.Entry e = Tool.entry(id == null ? "calendar" : id);
        Ui u = new Ui(this);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(u.bg);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(u.header(false));
        page.addView(bar, u.matchWrap());
        u.band(page, 10);
        TextView back = u.text(null, "←", 24, 0xFFFFFFFF, true);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("Back");
        u.tappable(back, 0x00000000, 24, v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(u.dp(52), u.dp(52)));
        LinearLayout tt = new LinearLayout(this);
        tt.setOrientation(LinearLayout.VERTICAL);
        bar.addView(tt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        u.text(tt, e.title, 20, 0xFFFFFFFF, true);
        TextView s = u.text(tt, e.sub, 13, 0xFFFFFFFF, false);
        s.setAlpha(0.85f);
        TextView icon = u.text(null, e.icon, 22, 0xFFFFFFFF, false);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.round(0x26FFFFFF, u.dp(14), 0x40FFFFFF, u.dp(1)));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(u.dp(44), u.dp(44));
        ip.setMargins(u.dp(8), 0, u.dp(14), 0);
        bar.addView(icon, ip);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, u.dp(28));
        sv.addView(content);
        page.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        getWindow().setStatusBarColor(0x00000000);
        page.setOnApplyWindowInsetsListener((v, in) -> {
            int[] ins = Ui.insets(in);
            int top = ins[0], bottom = ins[1];
            bar.setPadding(u.dp(4), top + u.dp(4), 0, u.dp(10));
            sv.setPadding(0, 0, 0, bottom);
            sv.setClipToPadding(false);
            return in;
        });
        setContentView(page);

        Tool t = Tool.make(e.id);
        t.init(this, u, content);
        t.build();
        GuidePanel.add(this, u, content, e.id);   // the tool first, the reading below it
    }
}
