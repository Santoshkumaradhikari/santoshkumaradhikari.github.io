package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;

/** BS ↔ AD converter: type a date or pick one; shows the other calendar, weekday, tithi and Nepal Sambat. */
class ConverterTool extends Tool {
    Ui.Seg dir;
    EditText ey, em, ed;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        Patro p = p();
        LinearLayout c = u.card(root);
        u.title(c, "Convert a date · मिति रूपान्तरण");
        u.sub(c, "Works for BS " + p.y0 + "–" + p.y1 + " (AD " + p.ad(0).getYear() + "–" + p.ad(p.total - 1).getYear() + "). You can type Nepali digits too.");
        dir = u.seg(c, new String[]{"BS → AD", "AD → BS"}, 0, i -> { fill(last >= 0 ? last : p.nOf(todayNepal())); calc(); });
        LinearLayout r = u.row(c);
        ey = u.fieldIn(r, "Year", "", this::calc);
        em = u.fieldIn(r, "Month (1–12)", "", this::calc);
        ed = u.fieldIn(r, "Day", "", this::calc);
        LinearLayout ch = u.hbox(c);
        ((LinearLayout.LayoutParams) ch.getLayoutParams()).topMargin = u.dp(10);
        u.chip(ch, "Pick date", v -> {
            int n = current();
            if (n < 0) n = p.nOf(todayNepal());
            if (dir.sel == 0) Pickers.bs(a, p, n, this::fill); else Pickers.ad(a, p, n, this::fill);
        });
        u.chip(ch, "Today", v -> fill(p.nOf(todayNepal())));
        hero = u.hero(c);
        out = u.table(c);
        LinearLayout m = u.card(root);
        u.title(m, "Months · महिना");
        Ui.Table t = u.table(m);
        for (int i = 0; i < 12; i++) t.add((i + 1) + ". " + Patro.MONTH_EN[i], Patro.MONTH_NE[i]);
        u.sub(m, "Baisakh starts in mid-April. BS is 56 years 8 months ahead of AD.");
        fill(p.nOf(todayNepal()));
    }

    void fill(int n) {
        Patro p = p();
        if (!p.hasN(n)) return;
        if (dir.sel == 0) { int[] b = p.fromN(n); set(b[0], b[1], b[2]); }
        else { LocalDate d = p.ad(n); set(d.getYear(), d.getMonthValue(), d.getDayOfMonth()); }
    }

    void set(int y, int m, int d) { ey.setText(String.valueOf(y)); em.setText(String.valueOf(m)); ed.setText(String.valueOf(d)); }

    /** Day number from the fields, or -1 with a reason in the hero. */
    int last = -1;

    int current() {
        Patro p = p();
        double y = Ui.num(ey), m = Ui.num(em), d = Ui.num(ed);
        if (Double.isNaN(y) || Double.isNaN(m) || Double.isNaN(d)) return -1;
        try {
            if (dir.sel == 0) return p.toN((int) y, (int) m, (int) d);
            int n = p.nOf(LocalDate.of((int) y, (int) m, (int) d));
            return p.hasN(n) ? n : -2;
        } catch (Exception e) { return -2; }
    }

    void calc() {
        if (hero == null) return;
        Patro p = p();
        int n = current();
        out.clear();
        if (n < 0) {
            hero[0].setText(dir.sel == 0 ? "AD date" : "BS date");
            hero[1].setText("—");
            hero[2].setText(n == -1 ? "Enter year, month and day." : dir.sel == 0 ? "No such BS date. Check the month length in the calendar." : "Date outside the supported range.");
            return;
        }
        last = n;
        int[] b = p.fromN(n);
        LocalDate d = p.ad(n);
        if (dir.sel == 0) {
            hero[0].setText("In AD · ईस्वी सम्वत्मा");
            hero[1].setText(Patro.adText(d));
            hero[2].setText(Patro.WEEK_EN[p.weekday(n)] + " · " + d);
        } else {
            hero[0].setText("In BS · विक्रम सम्वत्मा");
            hero[1].setText(Nepali.digits(b[0]) + " " + Patro.MONTH_NE[b[1] - 1] + " " + Nepali.digits(b[2]));
            hero[2].setText(Patro.MONTH_EN[b[1] - 1] + " " + b[2] + ", " + b[0] + " · " + Patro.WEEK_NE[p.weekday(n)]);
        }
        out.add("BS", b[0] + "-" + String.format(java.util.Locale.US, "%02d-%02d", b[1], b[2]) + " · " + Patro.MONTH_EN[b[1] - 1]);
        out.add("AD", d.toString());
        out.add("Weekday · बार", Patro.WEEK_NE[p.weekday(n)] + " · " + Patro.WEEK_EN[p.weekday(n)]);
        out.add("Tithi · तिथि", p.lunarDate(n, true));
        out.add("Nepal Sambat", p.nepalSambat(n, true));
        int diff = n - p.nOf(todayNepal());
        out.add("From today", diff == 0 ? "Today" : diff > 0 ? diff + " days ahead" : (-diff) + " days ago");
        if (p.calculated(b[0])) out.note("BS " + b[0] + " month lengths are calculated, so this can be one day off near a month's start.");
    }
}
