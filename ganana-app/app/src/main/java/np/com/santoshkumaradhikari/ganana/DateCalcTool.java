package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Add or subtract days, months or years to a BS date, and count working days and holidays between two dates. */
class DateCalcTool extends Tool {
    int base, from, to;
    TextView baseT, fromT, toT;
    EditText yy, mm, dd;
    Ui.Seg sign, offDays;
    TextView[] hero, hero2;
    Ui.Table out, out2;

    @Override void build() {
        Patro p = p();
        base = from = Math.max(0, Math.min(p.total - 1, p.nOf(todayNepal())));
        to = Math.min(p.total - 1, from + 30);
        LinearLayout c = u.card(root);
        u.title(c, "Add or subtract · मिति जोड्नुहोस्");
        u.sub(c, "Months and years count in BS months, as Nepali offices and deeds do (for example \"3 months from 15 Poush\").");
        baseT = u.heading(c, "");
        LinearLayout r = u.hbox(c);
        u.chip(r, "Pick in BS", v -> Pickers.bs(a, p, base, k -> { base = k; calc(); }));
        u.chip(r, "Pick in AD", v -> Pickers.ad(a, p, base, k -> { base = k; calc(); }));
        u.chip(r, "Today", v -> { int today = p.nOf(todayNepal()); if (p.hasN(today)) { base = today; calc(); } });
        sign = u.seg(c, new String[]{"+ Add", "− Subtract"}, 0, i -> calc());
        LinearLayout r2 = u.row(c);
        yy = u.fieldIn(r2, "Years", "0", this::calc);
        mm = u.fieldIn(r2, "Months", "0", this::calc);
        dd = u.fieldIn(r2, "Days", "45", this::calc);
        hero = u.hero(c);
        out = u.table(c);

        LinearLayout w = u.card(root);
        u.title(w, "Working days between dates · कार्य दिन");
        fromT = u.heading(w, "");
        LinearLayout r3 = u.hbox(w);
        u.chip(r3, "From (BS)", v -> Pickers.bs(a, p, from, k -> { from = k; calc(); }));
        u.chip(r3, "From (AD)", v -> Pickers.ad(a, p, from, k -> { from = k; calc(); }));
        toT = u.heading(w, "");
        LinearLayout r4 = u.hbox(w);
        u.chip(r4, "To (BS)", v -> Pickers.bs(a, p, to, k -> { to = k; calc(); }));
        u.chip(r4, "To (AD)", v -> Pickers.ad(a, p, to, k -> { to = k; calc(); }));
        offDays = u.seg(w, new String[]{"Saturday off", "Saturday and Sunday off"}, 0, i -> calc());
        hero2 = u.hero(w);
        out2 = u.table(w);
        u.sub(w, "Both dates are counted. Holidays are the festivals that are usually public holidays nationwide; the Government's yearly list can add or move some, and regional holidays are not counted.");
        calc();
    }

    void calc() {
        if (out2 == null) return;
        Patro p = p();
        baseT.setText(p.bsText(base, true) + " · " + Patro.adText(p.ad(base)));
        out.clear();
        int s = sign.sel == 0 ? 1 : -1;
        double y = offset(yy), m = offset(mm), d = offset(dd);
        int res = -1;
        if (validOffset(y) && validOffset(m) && validOffset(d)) {
            int[] b = p.fromN(base);
            res = shift(p, base, s, (int) y, (int) m, (int) d);
            long total = b[0] * 12L + b[1] - 1 + s * ((long) y * 12 + (long) m);
            int ny = (int) Math.floorDiv(total, 12L), nm = (int) Math.floorMod(total, 12L) + 1;
            if (res >= 0 && b[2] > p.monthLength(ny, nm)) out.note("Day adjusted to the last day of the target month.");
            if (res < 0) { hero[1].setText("—"); hero[2].setText("Outside BS " + p.y0 + "–" + p.y1 + "."); }
        } else { hero[1].setText("—"); hero[2].setText("Enter whole, non-negative values. Use Add or Subtract to choose direction."); }
        if (res >= 0) {
            hero[0].setText("Result · नतिजा");
            hero[1].setText(p.bsText(res, true));
            hero[2].setText(Patro.WEEK_EN[p.weekday(res)] + ", " + Patro.adText(p.ad(res)));
            out.add("In BS", p.bsText(res, false));
            out.add("Days from the start", String.valueOf(Math.abs(res - base)));
            if (p.calculated(p.fromN(res)[0])) out.note("This year's months are calculated, so the date can be a day off.");
        }

        fromT.setText("From: " + p.bsText(from, true) + " · " + Patro.adText(p.ad(from)));
        toT.setText("To: " + p.bsText(to, true) + " · " + Patro.adText(p.ad(to)));
        out2.clear();
        int lo = Math.min(from, to), hi = Math.max(from, to);
        int days = hi - lo + 1, sat = 0, sun = 0, hol = 0;
        boolean sunOff = offDays.sel == 1;
        for (int n = lo; n <= hi; n++) {
            int wd = p.weekday(n);
            if (wd == 6) { sat++; continue; }
            if (wd == 0 && sunOff) { sun++; continue; }
            for (Patro.Festival f : p.festivalsOn(n)) if (f.holiday()) { hol++; break; }
        }
        int work = days - sat - sun - hol;
        hero2[0].setText("Working days · कार्य दिन");
        hero2[1].setText(String.valueOf(work));
        hero2[2].setText("of " + days + " days");
        out2.add("Saturdays", String.valueOf(sat));
        if (sunOff) out2.add("Sundays", String.valueOf(sun));
        out2.add("Festival holidays on working days", String.valueOf(hol));
        out2.add("Weeks", (days / 7) + " weeks " + (days % 7) + " days");
    }
    private static double offset(EditText field) {
        return field.getText().toString().trim().isEmpty() ? 0 : Ui.num(field);
    }

    static boolean validOffset(double x) { return x >= 0 && x <= 100_000 && x == Math.rint(x); }

    static int shift(Patro p, int base, int sign, int years, int months, int days) {
        if (!p.hasN(base) || (sign != 1 && sign != -1) || !validOffset(years)
                || !validOffset(months) || !validOffset(days)) return -1;
        int[] b = p.fromN(base);
        long total = b[0] * 12L + b[1] - 1 + sign * (years * 12L + months);
        int y = (int) Math.floorDiv(total, 12L), m = (int) Math.floorMod(total, 12L) + 1;
        if (!p.inRange(y)) return -1;
        long result = (long) p.toN(y, m, Math.min(b[2], p.monthLength(y, m))) + sign * (long) days;
        return result < 0 || result >= p.total ? -1 : (int) result;
    }

}
