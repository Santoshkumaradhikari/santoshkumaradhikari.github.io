package np.com.santoshkumaradhikari.ganana;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;

/** Age from a birth date (BS or AD), and the gap between any two dates. */
class AgeTool extends Tool {
    int from, to;
    TextView fromT, toT;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        Patro p = p();
        to = p.nOf(todayNepal());
        from = p.toN(2050, 1, 1);
        LinearLayout c = u.card(root);
        u.title(c, "Age and days between dates · उमेर");
        u.sub(c, "Pick the dates in BS or AD. Age in BS counts whole Nepali months and days, as on Nepali forms.");
        fromT = u.heading(c, "");
        LinearLayout r1 = u.hbox(c);
        u.chip(r1, "Pick in BS", v -> Pickers.bs(a, p, from, k -> { from = k; calc(); }));
        u.chip(r1, "Pick in AD", v -> Pickers.ad(a, p, from, k -> { from = k; calc(); }));
        toT = u.heading(c, "");
        LinearLayout r2 = u.hbox(c);
        u.chip(r2, "Pick in BS", v -> Pickers.bs(a, p, to, k -> { to = k; calc(); }));
        u.chip(r2, "Pick in AD", v -> Pickers.ad(a, p, to, k -> { to = k; calc(); }));
        u.chip(r2, "Today", v -> { to = p.nOf(todayNepal()); calc(); });
        hero = u.hero(c);
        out = u.table(c);
        calc();
    }

    /** Years, months, days between two BS dates, borrowing the length of the month before the later date. */
    static int[] bsDiff(Patro p, int a, int b) {
        int[] x = p.fromN(a), y = p.fromN(b);
        int yy = y[0] - x[0], mm = y[1] - x[1], dd = y[2] - x[2];
        if (dd < 0) {
            int pm = y[1] - 1, py = y[0];
            if (pm < 1) { pm = 12; py--; }
            dd += p.inRange(py) ? p.monthLength(py, pm) : 30;
            mm--;
        }
        if (mm < 0) { mm += 12; yy--; }
        return new int[]{yy, mm, dd};
    }

    void calc() {
        Patro p = p();
        fromT.setText("From: " + p.bsText(from, true) + "\n" + Patro.adText(p.ad(from)));
        toT.setText("To: " + p.bsText(to, true) + "\n" + Patro.adText(p.ad(to)));
        out.clear();
        int lo = Math.min(from, to), hi = Math.max(from, to);
        int[] bs = bsDiff(p, lo, hi);
        LocalDate a0 = p.ad(lo), a1 = p.ad(hi);
        Period ad = Period.between(a0, a1);
        long days = hi - lo;
        hero[0].setText("Age / gap in BS · वि.सं. अनुसार");
        hero[1].setText(Nepali.digits(bs[0]) + " वर्ष " + Nepali.digits(bs[1]) + " महिना " + Nepali.digits(bs[2]) + " दिन");
        hero[2].setText(bs[0] + " years " + bs[1] + " months " + bs[2] + " days");
        out.add("In AD", ad.getYears() + " y " + ad.getMonths() + " m " + ad.getDays() + " d");
        out.add("Total days", Nepali.group(days, 0));
        out.add("Weeks", (days / 7) + " weeks " + (days % 7) + (days % 7 == 1 ? " day" : " days"));
        out.add("Months (AD, whole)", String.valueOf(ChronoUnit.MONTHS.between(a0, a1)));
        out.add("Hours (approx.)", Nepali.group(days * 24, 0));
        if (to >= from) {
            int[] f = p.fromN(from);
            int ty = p.fromN(to)[0];
            for (int y = ty; y <= ty + 1; y++) {
                if (!p.inRange(y)) continue;
                int d = Math.min(f[2], p.monthLength(y, f[1]));
                int bn = p.toN(y, f[1], d);
                if (bn > to) { out.rule(); out.add("Next BS birthday", p.bsText(bn, true) + "\nin " + (bn - to) + " days · turns " + (y - f[0])); break; }
            }
            LocalDate fa = p.ad(from), ta = p.ad(to);
            LocalDate nb = fa.withYear(ta.getYear());
            if (!nb.isAfter(ta)) nb = nb.plusYears(1);
            out.add("Next AD birthday", Patro.adText(nb) + "\nin " + ChronoUnit.DAYS.between(ta, nb) + " days");
        }
    }
}
