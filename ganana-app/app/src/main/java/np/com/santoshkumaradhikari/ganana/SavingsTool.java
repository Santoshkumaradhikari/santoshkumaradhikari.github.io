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
        u.sub(c, "Model fixed monthly deposits and a constant return. Bank payout schedules vary; a SIP can lose value and is not a bank deposit.");
        mode = u.seg(c, new String[]{"What will I have?", "How much to save?"}, 0, i -> show());
        lump = u.field(c, "Starting amount (Rs)", "0", this::calc);
        monthly = u.field(c, "Saving every month (Rs)", "5000", this::calc);
        goal = u.field(c, "Goal (Rs)", "1000000", this::calc);
        LinearLayout r = u.row(c);
        rate = u.fieldIn(r, "Return % a year", "7", this::calc);
        rate.setInputType(rate.getInputType() | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        years = u.fieldIn(r, "Years", "10", this::calc);
        tds = u.field(c, "Assumed tax on positive monthly interest (%)", n4(Money.TDS_INDIVIDUAL), this::calc);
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
        double l = Ui.num(lump), r = Ui.num(rate), tax = Ui.num(tds), y = Ui.num(years);
        long months = Math.round(y * 12);
        out.clear();
        if (!(y > 0 && y <= 50) || months <= 0 || months > Money.MAX_MONTHS) { hero[1].setText("—"); hero[2].setText("Enter 1 month to 50 years."); return; }
        int m = (int) months;
        double input = Ui.num(mode.sel == 0 ? monthly : goal);
        if (!(l >= 0 && l <= 1e15 && input >= 0 && input <= 1e15 && r >= -100 && r <= 100 && tax >= 0 && tax <= 100)) {
            hero[0].setText("Savings estimate"); hero[1].setText("—");
            hero[2].setText("Enter valid amounts, a return from −100% to 100% and tax from 0% to 100%."); return;
        }
        double netRate = r > 0 ? r * (1 - tax / 100) : r;
        double mo = mode.sel == 0 ? input : Money.savingsNeeded(input, l, netRate, m);
        if (mode.sel == 1) mo = Math.ceil(mo * 100) / 100;
        double fv = Money.savingsFv(l, mo, r, m), paid = l + mo * m, interest = fv - paid;
        double netFv = Money.savingsFv(l, mo, netRate, m);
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
        out.note("Deposits are made at the start of each month. This model applies tax only to positive interest, not investment gains taxes or fund fees.");
    }
}
