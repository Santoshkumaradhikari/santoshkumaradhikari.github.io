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
        base = from = p.nOf(todayNepal());
        to = from + 30;
        LinearLayout c = u.card(root);
        u.title(c, "Add or subtract · मिति जोड्नुहोस्");
        u.sub(c, "Months and years count in BS months, as Nepali offices and deeds do (for example \"3 months from 15 Poush\").");
        baseT = u.heading(c, "");
        LinearLayout r = u.hbox(c);
        u.chip(r, "Pick in BS", v -> Pickers.bs(a, p, base, k -> { base = k; calc(); }));
        u.chip(r, "Pick in AD", v -> Pickers.ad(a, p, base, k -> { base = k; calc(); }));
        u.chip(r, "Today", v -> { base = p.nOf(todayNepal()); calc(); });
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
        int y = (int) Ui.num0(yy), m = (int) Ui.num0(mm), d = (int) Ui.num0(dd);
        int[] b = p.fromN(base);
        int total = b[0] * 12 + (b[1] - 1) + s * (y * 12 + m);
        int ny = Math.floorDiv(total, 12), nm = Math.floorMod(total, 12) + 1;
        int res = -1;
        if (p.inRange(ny)) {
            int nd = Math.min(b[2], p.monthLength(ny, nm));
            res = p.toN(ny, nm, nd) + s * d;
            if (nd < b[2]) out.note("That month has only " + nd + " days, so the day was moved to " + nd + ".");
        }
        if (res < 0 || !p.hasN(res)) { hero[1].setText("—"); hero[2].setText("Outside BS " + p.y0 + "–" + p.y1 + "."); }
        else {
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
}
