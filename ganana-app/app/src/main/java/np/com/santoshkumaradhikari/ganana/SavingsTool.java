package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Recurring deposit or SIP: what a monthly saving grows to, or how much to save for a goal. */
class SavingsTool extends Tool {
    EditText lump, monthly, rate, years, goal, tds;
    Ui.Seg mode;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Savings, RD and SIP · बचत");
        u.sub(c, "Save every month in a recurring deposit, a saving account or a mutual fund SIP. Interest is compounded monthly here; banks may compound quarterly, which gives a little less.");
        mode = u.seg(c, new String[]{"What will I have?", "How much to save?"}, 0, i -> show());
        lump = u.field(c, "Starting amount (Rs)", "0", this::calc);
        monthly = u.field(c, "Saving every month (Rs)", "5000", this::calc);
        goal = u.field(c, "Goal (Rs)", "1000000", this::calc);
        LinearLayout r = u.row(c);
        rate = u.fieldIn(r, "Return % a year", "7", this::calc);
        years = u.fieldIn(r, "Years", "10", this::calc);
        tds = u.field(c, "Tax on interest % (6 % TDS on bank interest for individuals; mutual fund gains differ)", n4(Money.TDS_INDIVIDUAL), this::calc);
        hero = u.hero(c);
        out = u.table(c);
        show();
    }

    void show() {
        ((android.view.View) monthly.getParent()).setVisibility(mode.sel == 0 ? android.view.View.VISIBLE : android.view.View.GONE);
        ((android.view.View) goal.getParent()).setVisibility(mode.sel == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        calc();
    }

    void calc() {
        if (out == null) return;
        double l = Ui.num0(lump), r = Ui.num0(rate), tax = Ui.num0(tds);
        int m = (int) Math.round(Ui.num0(years) * 12);
        out.clear();
        if (m <= 0 || m > Money.MAX_MONTHS) { hero[1].setText("—"); hero[2].setText("Enter 1 month to 50 years."); return; }
        double mo = mode.sel == 0 ? Ui.num0(monthly) : Money.savingsNeeded(Ui.num0(goal), l, r * (1 - tax / 100), m);
        double fv = Money.savingsFv(l, mo, r, m), paid = l + mo * m, interest = fv - paid;
        double netFv = Money.savingsFv(l, mo, r * (1 - tax / 100), m);
        if (mode.sel == 0) {
            hero[0].setText("After " + n4(m / 12.0) + " years, after tax");
            hero[1].setText(money(netFv));
            hero[2].setText("You put in " + money(paid));
        } else {
            hero[0].setText("Save every month");
            hero[1].setText(money(mo));
            hero[2].setText("for " + m + " months to reach " + money(Ui.num0(goal)) + " after tax");
        }
        out.add("Total you put in", money(paid));
        out.add("Interest before tax", money(interest));
        out.add("Value before tax", money(fv));
        out.add("Value after " + n4(tax) + " % tax", money(netFv), true);
        out.add("Growth on what you put in", paid > 0 ? pct((netFv - paid) / paid * 100) : "—");
        out.note("Tax is treated as taken from each month's interest. Deposits are made at the start of each month.");
    }
}
