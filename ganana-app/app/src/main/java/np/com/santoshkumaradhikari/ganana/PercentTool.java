package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;

/** Everyday percentages: % of a number, change between two numbers, discount, and shop profit margin. */
class PercentTool extends Tool {
    EditText p1, of1, a2, b2, price3, off3, cost4, sell4;
    Ui.Table t1, t2, t3, t4;

    @Override void build() {
        LinearLayout c1 = u.card(root);
        u.title(c1, "Percent of · प्रतिशत");
        LinearLayout r1 = u.row(c1);
        p1 = u.fieldIn(r1, "Percent", "15", this::calc);
        of1 = u.fieldIn(r1, "of", "2000", this::calc);
        t1 = u.table(c1);

        LinearLayout c2 = u.card(root);
        u.title(c2, "Change from one number to another");
        LinearLayout r2 = u.row(c2);
        a2 = u.fieldIn(r2, "From", "80", this::calc);
        b2 = u.fieldIn(r2, "To", "100", this::calc);
        t2 = u.table(c2);

        LinearLayout c3 = u.card(root);
        u.title(c3, "Discount · छुट");
        LinearLayout r3 = u.row(c3);
        price3 = u.fieldIn(r3, "Marked price (Rs)", "2500", this::calc);
        off3 = u.fieldIn(r3, "Discount %", "20", this::calc);
        t3 = u.table(c3);

        LinearLayout c4 = u.card(root);
        u.title(c4, "Profit margin and markup · नाफा");
        LinearLayout r4 = u.row(c4);
        cost4 = u.fieldIn(r4, "Cost price (Rs)", "800", this::calc);
        sell4 = u.fieldIn(r4, "Selling price (Rs)", "1000", this::calc);
        t4 = u.table(c4);
        u.sub(c4, "Markup is profit as a % of cost; margin is profit as a % of the selling price.");
        calc();
    }

    void calc() {
        if (t4 == null) return;
        t1.clear(); t2.clear(); t3.clear(); t4.clear();
        double p = Ui.num0(p1), x = Ui.num0(of1);
        t1.add(n4(p) + " % of " + n4(x), n4(p / 100 * x), true);
        t1.add(n4(x) + " + " + n4(p) + " %", n4(x * (1 + p / 100)));
        t1.add(n4(x) + " − " + n4(p) + " %", n4(x * (1 - p / 100)));
        if (x != 0) t1.add(n4(p) + " is what % of " + n4(x), n4(p / x * 100) + " %");
        double a = Ui.num0(a2), b = Ui.num0(b2);
        if (a != 0) t2.add(b >= a ? "Increase" : "Decrease", n4(Math.abs(b - a) / Math.abs(a) * 100) + " %", true);
        t2.add("Difference", n4(b - a));
        if (a + b != 0) t2.add("Percent difference (of the average)", n4(Math.abs(b - a) / ((Math.abs(a) + Math.abs(b)) / 2) * 100) + " %");
        double pr = Ui.num0(price3), off = Ui.num0(off3);
        t3.add("You pay", money(pr * (1 - off / 100)), true);
        t3.add("You save", money(pr * off / 100));
        double c = Ui.num0(cost4), s = Ui.num0(sell4);
        t4.add("Profit", money(s - c), true);
        if (c != 0) t4.add("Markup (on cost)", pct((s - c) / c * 100));
        if (s != 0) t4.add("Margin (on selling price)", pct((s - c) / s * 100));
    }
}
