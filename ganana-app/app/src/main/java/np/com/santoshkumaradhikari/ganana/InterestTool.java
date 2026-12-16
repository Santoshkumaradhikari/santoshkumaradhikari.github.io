package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Simple and compound interest side by side. */
class InterestTool extends Tool {
    EditText amt, rate, years, months, days;
    Ui.Seg comp;
    TextView[] hero;
    Ui.Table out;
    static final int[] PER = {1, 2, 4, 12, 365};

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Simple & compound interest · ब्याज");
        u.sub(c, "Simple: interest on the principal only (साधारण ब्याज). Compound: interest is added to the principal and earns interest too (चक्रीय ब्याज).");
        amt = u.field(c, "Principal (Rs)", "100000", this::calc);
        rate = u.field(c, "Interest % a year", "10", this::calc);
        LinearLayout r = u.row(c);
        years = u.fieldIn(r, "Years", "2", this::calc);
        months = u.fieldIn(r, "Months", "0", this::calc);
        days = u.fieldIn(r, "Days", "0", this::calc);
        u.sub(c, "Compounding for the compound result:");
        comp = u.seg(c, new String[]{"Yearly", "6-monthly", "Quarterly", "Monthly", "Daily"}, 2, i -> calc());
        hero = u.hero(c);
        out = u.table(c);
        calc();
    }

    void calc() {
        if (out == null) return;
        double p = Ui.num0(amt), r = Ui.num0(rate);
        double t = Ui.num0(years) + Ui.num0(months) / 12 + Ui.num0(days) / 365;
        out.clear();
        if (t > 100) { hero[1].setText("—"); hero[2].setText("The longest time here is 100 years."); return; }
        if (p <= 0 || t <= 0) { hero[1].setText("—"); hero[2].setText("Enter the principal and time."); return; }
        double si = Money.simple(p, r, t);
        double ca = Money.compoundAmount(p, r, t, PER[comp.sel]);
        hero[0].setText("Simple interest · साधारण ब्याज");
        hero[1].setText(money(si));
        hero[2].setText("Total " + money(p + si) + " after " + n2(t) + " years");
        out.add("Compound interest", money(ca - p), true);
        out.add("Compound total", money(ca));
        out.add("Extra from compounding", money(ca - p - si));
        out.add("Effective yearly rate", pct(Money.effective(r, PER[comp.sel])));
        out.add("Simple interest per month", money(p * r / 1200));
        out.add("Years to double (compound)", r > 0 ? n2(Math.log(2) / (PER[comp.sel] * Math.log(1 + r / 100 / PER[comp.sel]))) : "—");
        out.note("Days are counted as 1/365 of a year, as Nepali banks do.");
    }
}
