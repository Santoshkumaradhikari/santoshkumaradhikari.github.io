package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Due date from the last period, in BS and AD, with the current week and the main dates of the pregnancy. */
class PregnancyTool extends Tool {
    int lmp;
    TextView lmpT;
    EditText cycle;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        Patro p = p();
        lmp = Math.max(0, p.nOf(todayNepal()) - 70);
        LinearLayout c = u.card(root);
        u.title(c, "Pregnancy due date · गर्भ");
        u.sub(c, "From the first day of the last menstrual period (LMP). Pick it in BS or AD.");
        lmpT = u.heading(c, "");
        LinearLayout r = u.hbox(c);
        u.chip(r, "Pick in BS", v -> Pickers.bs(a, p, lmp, k -> { lmp = k; calc(); }));
        u.chip(r, "Pick in AD", v -> Pickers.ad(a, p, lmp, k -> { lmp = k; calc(); }));
        cycle = u.field(c, "Usual cycle length (days)", "28", this::calc);
        hero = u.hero(c);
        out = u.table(c);
        LinearLayout n = u.card(root);
        u.title(n, "Good to know");
        u.para(n, "• The due date is 280 days (40 weeks) after the last period for a 28-day cycle (Naegele's rule), moved by the difference for longer or shorter cycles. This is an estimate, not a delivery appointment.");
        u.para(n, "• An early ultrasound dates a pregnancy more accurately than the last period. If your health worker gives a different date, use theirs.");
        u.para(n, "• WHO recommends at least eight antenatal contacts, the first in the first 12 weeks. Ask your local health facility what services and support are available.");
        u.callout(n, "Go to a health facility at once for bleeding, severe headache or blurred vision, fits, high fever, severe belly pain, water breaking early, or if the baby moves less.", 1);
        calc();
    }

    void calc() {
        Patro p = p();
        double cycleDays = Ui.num(cycle);
        out.clear();
        lmpT.setText("Last period: " + p.bsText(lmp, true) + "\n" + Patro.adText(p.ad(lmp)));
        if (!(cycleDays >= 20 && cycleDays <= 45) || cycleDays != Math.rint(cycleDays)) { hero[1].setText("—"); hero[2].setText("Enter a cycle of 20 to 45 days."); return; }
        int cy = (int) cycleDays;
        int today = p.nOf(todayNepal());
        if (!p.hasN(today) || lmp > today) { hero[1].setText("—"); hero[2].setText("Choose a last-period date on or before today."); return; }
        int due = lmp + Everyday.dueDays(cy);
        if (!p.hasN(due)) { hero[1].setText("—"); hero[2].setText("Date out of range."); return; }
        hero[0].setText("Due date · अनुमानित मिति");
        hero[1].setText(p.bsText(due, true));
        hero[2].setText(Patro.WEEK_EN[p.weekday(due)] + ", " + Patro.adText(p.ad(due)));
        int ga = today - lmp - (cy - 28);
        if (ga >= 0 && ga <= 44 * 7) {
            out.add("Today you are", (ga / 7) + " weeks " + (ga % 7) + " days", true);
            out.add("Trimester", ga < 14 * 7 ? "First (to week 13)" : ga < 28 * 7 ? "Second (weeks 14–27)" : "Third (week 28 on)");
            out.add("Days to the due date", (due - today) >= 0 ? String.valueOf(due - today) : "passed " + (today - due) + " days ago");
        }
        out.rule();
        int shift = cy - 28;
        add("Likely conception", lmp + 14 + shift);
        add("End of first trimester (13 w 6 d)", lmp + 13 * 7 + 6 + shift);
        add("Anomaly scan window opens (18 w)", lmp + 18 * 7 + shift);
        add("Third trimester starts (28 w)", lmp + 28 * 7 + shift);
        add("Early term begins (37 w)", lmp + 37 * 7 + shift);
        add("Full term begins (39 w)", lmp + 39 * 7 + shift);
        add("Postterm begins (42 w)", lmp + 42 * 7 + shift);
    }

    void add(String k, int n) {
        Patro p = p();
        if (p.hasN(n)) out.add(k, p.bsText(n, false) + "\n" + Patro.adText(p.ad(n)));
    }
}
