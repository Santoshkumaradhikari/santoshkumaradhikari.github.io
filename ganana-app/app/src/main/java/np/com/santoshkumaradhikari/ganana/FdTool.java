package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fixed deposit maturity with quarterly interest and tax withheld at source (TDS). */
class FdTool extends Tool {
    EditText amt, rate, months, tds;
    Ui.Seg who, pay;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Fixed deposit · मुद्दती निक्षेप");
        u.sub(c, "Nepali banks work out FD interest every day and credit it every quarter. The bank withholds tax (TDS) on each credit.");
        amt = u.field(c, "Deposit (Rs)", "500000", this::calc);
        LinearLayout r = u.row(c);
        rate = u.fieldIn(r, "Interest % a year", "6.5", this::calc);
        months = u.fieldIn(r, "Months", "12", this::calc);
        who = u.seg(c, new String[]{"Individual (TDS " + n4(Money.TDS_INDIVIDUAL) + " %)", "Company / entity (" + n4(Money.TDS_ENTITY) + " %)"}, 0, i -> {
            tds.setText(n4(i == 0 ? Money.TDS_INDIVIDUAL : Money.TDS_ENTITY));
        });
        tds = u.field(c, "TDS % (change if your case differs)", n4(Money.TDS_INDIVIDUAL), this::calc);
        pay = u.seg(c, new String[]{"Add interest to deposit (compound)", "Pay interest to my account"}, 0, i -> calc());
        hero = u.hero(c);
        out = u.table(c);
        LinearLayout n = u.card(root);
        u.title(n, "Rules and sources");
        u.para(n, "• TDS: Income Tax Act 2058, section 88. Banks withhold " + n4(Money.TDS_INDIVIDUAL) + " % of interest paid to a natural person (it was 5 % before the Finance Act 2080) and " + n4(Money.TDS_ENTITY) + " % for companies and other entities. For individuals this is a final tax: you don't add the interest to your income return.");
        u.para(n, "• Banks change FD rates every month and publish them; the rate is fixed for your deposit's term when you open it. Use your bank's published rate.");
        u.para(n, "• Breaking an FD early usually means a lower rate and a fee; check your bank's terms.");
        u.sub(n, Money.CHECKED + ".");
        calc();
    }

    void calc() {
        if (out == null) return;
        double p = Ui.num0(amt), r = Ui.num0(rate), t = Ui.num0(tds);
        int m = (int) Math.round(Ui.num0(months));
        out.clear();
        if (m > Money.MAX_MONTHS) { hero[1].setText("—"); hero[2].setText("The longest term here is 600 months."); return; }
        if (p <= 0 || m <= 0) { hero[1].setText("—"); hero[2].setText("Enter the deposit and the term."); return; }
        boolean re = pay.sel == 0;
        Money.Fd f = Money.fd(p, r, m, t, re);
        hero[0].setText(re ? "At maturity · परिपक्व रकम" : "Interest you receive (after tax)");
        hero[1].setText(money(re ? f.maturity : f.netInterest));
        hero[2].setText("after " + m + " months, tax already taken");
        out.add("Interest before tax", money(f.grossInterest));
        out.add("TDS withheld", money(f.tds));
        out.add("Interest after tax", money(f.netInterest), true);
        if (!re) out.add("Per quarter (after tax)", money(p * r / 400 * (1 - t / 100)));
        out.add("Real yearly return after tax", pct(f.effectiveNet));
        out.note(re ? "Each quarter's interest, after TDS, is added to the deposit and earns interest the next quarter." : "Interest goes to your saving account each quarter, so it does not compound.");
    }
}
