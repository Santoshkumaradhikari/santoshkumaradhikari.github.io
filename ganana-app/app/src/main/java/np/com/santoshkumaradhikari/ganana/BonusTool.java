package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** NEPSE book closure: price after bonus or right shares, and the cash you get from a dividend after tax. */
class BonusTool extends Tool {
    EditText price, bonus, right, issue, shares, cashPct, bonusPct, tax;
    TextView[] adj, div;
    Ui.Table adjT, divT;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Price after bonus or right · समायोजित मूल्य");
        u.sub(c, "This estimates the reference-price adjustment for bonus or rights shares. It is not a promise that your holding keeps its market value.");
        price = u.field(c, "Price before book closure (Rs)", "600", this::calc);
        LinearLayout r = u.row(c);
        bonus = u.fieldIn(r, "Bonus %", "20", this::calc);
        right = u.fieldIn(r, "Right %", "0", this::calc);
        issue = u.field(c, "Price of a right share (Rs, usually 100)", "100", this::calc);
        adj = u.hero(c);
        adjT = u.table(c);

        LinearLayout d = u.card(root);
        u.title(d, "Dividend after tax · लाभांश");
        u.sub(d, "Cash and bonus dividends are a % of the face value (Rs 100 for most companies).");
        shares = u.field(d, "Shares you hold (kitta)", "100", this::calc);
        LinearLayout r2 = u.row(d);
        cashPct = u.fieldIn(r2, "Cash dividend %", "10", this::calc);
        bonusPct = u.fieldIn(r2, "Bonus share %", "10", this::calc);
        tax = u.field(d, "Dividend tax %", n4(Money.DIVIDEND_TAX), this::calc);
        div = u.hero(d);
        divT = u.table(d);

        LinearLayout n = u.card(root);
        u.title(n, "How it is worked out");
        u.para(n, "• After a bonus: price ÷ (1 + bonus %). 600 with 20 % bonus becomes 500, and 100 shares become 120.");
        u.para(n, "• After a right issue: (price + right % × right share price) ÷ (1 + right %).");
        u.para(n, "• Dividend tax: " + n4(Money.DIVIDEND_TAX) + " % for individuals, withheld by the company as a final tax. Bonus shares are taxed at the same rate on their face value, so companies usually declare a small cash dividend to pay that tax (bonus % × 5/95).");
        u.para(n, "• Fractions of a share from a bonus are usually sold together and the money paid out; that is not shown.");
        u.sub(n, "Formulas as NEPSE applies them (ShareHub, Sharesansar). " + Money.CHECKED + ".");
        calc();
    }

    void calc() {
        if (divT == null) return;
        adjT.clear(); divT.clear();
        double p = Ui.num0(price), b = Ui.num0(bonus), rt = Ui.num0(right), is = Ui.num0(issue);
        double afterBonus = Money.bonusAdjusted(p, b);
        double after = rt > 0 ? Money.rightAdjusted(afterBonus, rt, is) : afterBonus;
        adj[0].setText("Adjusted price · समायोजित मूल्य");
        adj[1].setText(p > 0 ? money(after) : "—");
        adj[2].setText(p > 0 ? "from " + money(p) : "Enter the price.");
        if (p > 0) {
            if (b > 0) adjT.add("After the bonus", money(afterBonus));
            if (rt > 0) adjT.add("After the right issue", money(after));
            adjT.add("Fall in price", pct((p - after) / p * 100));
            if (b > 0 && rt > 0) adjT.note("Bonus applied first, then the right issue. If both have the same book closure, check NEPSE's notice.");
        }
        double s = Ui.num0(shares), cp = Ui.num0(cashPct), bp = Ui.num0(bonusPct), tx = Ui.num0(tax);
        Money.Dividend dv = Money.dividend(s, cp, bp, Money.FACE_VALUE, tx);
        div[0].setText("Cash you receive · हातमा आउने");
        div[1].setText(money(Math.max(0, dv.netCash)));
        div[2].setText(n4(dv.bonusShares) + " bonus shares too");
        divT.add("Cash dividend", money(dv.cash));
        divT.add("Tax on cash (" + n4(tx) + " %)", "− " + money(dv.cashTax));
        if (bp > 0) divT.add("Tax on bonus shares", "− " + money(dv.bonusTax));
        divT.add("Net cash", money(dv.netCash), true);
        if (dv.netCash < 0) divT.note("The cash dividend does not cover the tax on the bonus; the company collects the rest from you (usually through your bank or broker).");
        if (bp > 0) divT.note("Cash dividend needed just to cover the bonus tax: " + n4(Money.cashToCoverBonusTax(bp, tx)) + " %.");
    }
}
