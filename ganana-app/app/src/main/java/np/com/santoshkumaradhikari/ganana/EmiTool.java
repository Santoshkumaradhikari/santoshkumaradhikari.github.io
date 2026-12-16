package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Bank loan EMI on a reducing balance, the yearly schedule, and how a "flat rate" offer compares. */
class EmiTool extends Tool {
    EditText amt, rate, years, months, fee;
    TextView[] hero;
    Ui.Table out, sched;
    Ui.Seg kind;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Loan instalment (EMI) · किस्ता");
        u.sub(c, "For home, auto, personal and education loans. Nepali banks charge interest on the balance left each month (reducing balance).");
        kind = u.seg(c, new String[]{"Reducing balance (banks)", "Flat rate offer"}, 0, i -> calc());
        amt = u.field(c, "Loan amount (Rs)", "2000000", this::calc);
        LinearLayout r = u.row(c);
        rate = u.fieldIn(r, "Interest % a year", "9.5", this::calc);
        fee = u.fieldIn(r, "Service fee %", "0.5", this::calc);
        LinearLayout r2 = u.row(c);
        years = u.fieldIn(r2, "Years", "10", this::calc);
        months = u.fieldIn(r2, "+ months", "0", this::calc);
        hero = u.hero(c);
        out = u.table(c);
        LinearLayout s = u.card(root);
        u.title(s, "Year by year");
        sched = u.table(s);
        LinearLayout n = u.card(root);
        u.title(n, "Good to know");
        u.para(n, "• Nepali bank loans float: the rate is the bank's base rate plus a premium, and it changes when the base rate changes (Nepal Rastra Bank requires banks to publish the base rate every month). Your EMI or term changes with it.");
        u.para(n, "• A \"flat rate\" charges interest on the full amount for the whole term even though you repay every month, so it costs much more than the same number on a reducing balance. Switch above to see the real rate.");
        u.para(n, "• Paying early: banks may charge a prepayment fee; ask for it in writing before you sign.");
        calc();
    }

    void calc() {
        if (out == null) return;
        double p = Ui.num0(amt), r = Ui.num0(rate), f = Ui.num0(fee);
        int m = (int) Math.round(Ui.num0(years) * 12 + Ui.num0(months));
        out.clear(); sched.clear();
        if (m > Money.MAX_MONTHS) { hero[1].setText("—"); hero[2].setText("The longest term here is 50 years."); return; }
        if (p <= 0 || m <= 0) { hero[1].setText("—"); hero[2].setText("Enter the amount and the term."); return; }
        boolean flat = kind.sel == 1;
        double effRate = flat ? Money.flatToReducing(r, m) : r;
        double e = Money.emi(p, effRate, m);
        double total = e * m, interest = total - p, feeAmt = p * f / 100;
        hero[0].setText("Monthly instalment · मासिक किस्ता");
        hero[1].setText(money(e));
        hero[2].setText("for " + m + " months (" + (m / 12) + " y " + (m % 12) + " m)");
        out.add("Total interest", money(interest), true);
        out.add("Total you pay", money(total));
        out.add("Service fee (once)", money(feeAmt));
        out.add("Interest as % of loan", pct(interest / p * 100));
        if (flat) {
            out.rule();
            out.add("Flat rate quoted", pct(r));
            out.add("Real (reducing) rate", pct(effRate), true);
            out.note("A " + n2(r) + " % flat loan costs the same as " + n2(effRate) + " % on a reducing balance.");
        } else {
            out.rule();
            List<Money.Row> rows = Money.schedule(p, r, m);
            Money.Row first = rows.get(0);
            out.add("First month: interest", money(first.interest));
            out.add("First month: principal", money(first.principal));
            out.add("Effective yearly rate", pct(Money.effective(r, 12)));
        }
        List<Money.Row> rows = Money.schedule(p, effRate, m);
        double yi = 0, yp = 0;
        for (Money.Row row : rows) {
            yi += row.interest; yp += row.principal;
            if (row.month % 12 == 0 || row.month == m) {
                int y = (row.month + 11) / 12;
                sched.add("Year " + y, "Interest " + money(yi) + "\nPrincipal " + money(yp) + "\nLeft " + money(row.balance));
                yi = 0; yp = 0;
            }
        }
    }
}
