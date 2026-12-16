package np.com.santoshkumaradhikari.ganana;

import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Festivals and holidays: what is coming up, or a whole BS year; search by name. */
class FestivalsTool extends Tool {
    LinearLayout list;
    int mode, year;
    EditText search;

    @Override void build() {
        Patro p = p();
        int today = p.nOf(todayNepal());
        year = p.hasN(today) ? p.fromN(today)[0] : 2083;
        LinearLayout c = u.card(root);
        u.title(c, "Festivals & holidays · चाडपर्व");
        u.seg(c, new String[]{"Next 12 months", "Year " + year, "Year " + (year + 1)}, 0, i -> { mode = i; render(); });
        search = u.field(c, "Find a festival (English or Nepali)", "", this::render);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        u.sub(c, "Red: usually a public holiday. Dates follow the tithi at Kathmandu sunrise. The Government publishes the official holiday list each year, and it can differ (for example, extra or regional holidays).");
        list = u.card(root);
        render();
    }

    void render() {
        Patro p = p();
        list.removeAllViews();
        int today = p.nOf(todayNepal());
        int from, to;
        if (mode == 0) { from = today; to = today + 365; }
        else { int y = year + mode - 1; if (!p.inRange(y)) return; from = p.toN(y, 1, 1); to = from + p.yearLength(y) - 1; }
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int count = 0, lastMonth = -1;
        for (int n = Math.max(0, from); n <= to && p.hasN(n); n++) {
            for (Patro.Festival f : p.festivalsOn(n)) {
                if (q.isEmpty() ? f.minor() : !(f.en.toLowerCase(Locale.ROOT).contains(q) || f.ne.contains(q))) continue;
                int[] b = p.fromN(n);
                if (b[1] != lastMonth) { lastMonth = b[1]; u.heading(list, Patro.MONTH_NE[b[1] - 1] + " " + Nepali.digits(b[0]) + " · " + Patro.MONTH_EN[b[1] - 1]); }
                LinearLayout r = u.hbox(list);
                r.setGravity(Gravity.TOP);
                r.setPadding(0, u.dp(8), 0, u.dp(4));
                TextView d = u.text(null, Nepali.digits(b[2]), 18, f.holiday() ? u.red : u.primary, true);
                r.addView(d, new LinearLayout.LayoutParams(u.dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout tx = new LinearLayout(a);
                tx.setOrientation(LinearLayout.VERTICAL);
                r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                u.text(tx, f.ne + " · " + f.en, 15, u.ink, true);
                int k = n - today;
                String when = k == 0 ? "today" : k == 1 ? "tomorrow" : k > 0 ? "in " + k + " days" : (-k) + " days ago";
                u.text(tx, Patro.WEEK_EN[p.weekday(n)] + ", " + Patro.adText(p.ad(n)) + " · " + when, 12.5f, u.muted, false);
                if (!f.desc.isEmpty()) { TextView ds = u.text(tx, f.desc, 13, u.muted, false); ds.setMaxLines(3); }
                final int day = n;
                r.setOnClickListener(v -> a.startActivity(new Intent(a, ToolActivity.class).putExtra("tool", "panchang").putExtra("n", day)));
                count++;
                if (count > 400) return;
            }
        }
        if (count == 0) u.sub(list, "Nothing found.");
    }
}
