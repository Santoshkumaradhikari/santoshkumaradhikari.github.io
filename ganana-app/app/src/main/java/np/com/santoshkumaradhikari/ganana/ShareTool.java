package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** NEPSE share and IPO profit: broker commission, SEBON fee, DP charge and capital gains tax. */
class ShareTool extends Tool {
    EditText bp, qty, sp, dp, cgt;
    Ui.Seg src, hold;
    TextView[] hero;
    Ui.Table buyT, sellT;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Share & IPO profit · सेयर नाफा");
        u.sub(c, "Estimate NEPSE trading costs and withholding at settlement. Confirm the cost basis and tax treatment for your trade.");
        src = u.seg(c, new String[]{"Bought in market", "Got it in IPO / FPO"}, 0, i -> { if (i == 1) bp.setText("100"); calc(); });
        LinearLayout r = u.row(c);
        bp = u.fieldIn(r, "Buy price (Rs)", "500", this::calc);
        qty = u.fieldIn(r, "Shares (kitta)", "100", this::calc);
        sp = u.field(c, "Sell price (Rs)", "600", this::calc);
        hold = u.seg(c, new String[]{"Held over 365 days", "365 days or less", "Resident entity"}, 0, i -> {
            cgt.setText(n4(i == 0 ? Money.CGT_LONG : i == 1 ? Money.CGT_SHORT : Money.CGT_ENTITY));
        });
        LinearLayout r2 = u.row(c);
        cgt = u.fieldIn(r2, "Capital gains tax %", n4(Money.CGT_LONG), this::calc);
        dp = u.fieldIn(r2, "DP charge (Rs)", n4(Money.DP_CHARGE), this::calc);
        hero = u.hero(c);
        LinearLayout b = u.card(root);
        u.title(b, "Buying");
        buyT = u.table(b);
        LinearLayout s = u.card(root);
        u.title(s, "Selling");
        sellT = u.table(s);
        LinearLayout n = u.card(root);
        u.title(n, "Rates used and sources");
        Ui.Table t = u.table(n);
        t.add("Up to Rs 50,000", "0.36 % (min Rs 10)");
        t.add("Rs 50,001 – 5 lakh", "0.33 %");
        t.add("Rs 5 – 20 lakh", "0.31 %");
        t.add("Rs 20 lakh – 1 crore", "0.27 %");
        t.add("Above Rs 1 crore", "0.24 %");
        t.add("SEBON fee", n4(Money.SEBON_FEE) + " % of the amount");
        t.add("DP charge", "Rs " + n4(Money.DP_CHARGE) + " per company per day");
        u.para(n, "• Broker commission is the rate of the band the whole amount falls in. Since 2025 SEBON treats these as maximum rates, so your broker may charge less.");
        u.para(n, "• For eligible resident individual gains on listed interests: 3.75% if held more than 365 days, 5% otherwise, under Nepal Gazette No. 40 (BS 2083-05-31). Confirm sale-date applicability, cost basis and whether withholding is final. The 10% resident-entity field is an estimate, not a determination of final liability.");
        u.para(n, "• IPO shares: no broker commission or SEBON fee when you apply; your cost is the issue price. Your demat and Meroshare yearly fees are not included here.");
        u.para(n, "• Use the holding period and eligible acquisition cost recorded for settlement. This single-lot estimate does not reconstruct CDSC cost records, corporate actions or multi-lot history.");
        u.sub(n, Money.CHECKED + ". Rates come from brokers' and NEPSE-tool publications of SEBON's circulars; your broker's contract note is the final word.");
        calc();
    }

    void calc() {
        if (sellT == null) return;
        double b = Ui.num0(bp), q = Ui.num0(qty), s = Ui.num0(sp), d = Ui.num0(dp), g = Ui.num0(cgt);
        boolean ipo = src.sel == 1;
        buyT.clear(); sellT.clear();
        if (!(b > 0 && b <= 1e10 && q > 0 && q <= 1e9 && q == Math.rint(q) && d >= 0 && d <= 1e9 && g >= 0 && g <= 100)) { hero[1].setText("—"); hero[2].setText("Enter a valid buy price, whole number of shares, fee and tax rate."); return; }
        Money.Trade buy = Money.buy(b, q, ipo, d);
        buyT.add("Share amount", money(buy.amount));
        if (!ipo) {
            buyT.add("Broker commission (" + n4(Money.brokerRate(buy.amount)) + " %)", money(buy.commission));
            buyT.add("SEBON fee", money(buy.sebon));
            buyT.add("DP charge", money(buy.dp));
        }
        buyT.add("Total cost", money(buy.total), true);
        buyT.add("Estimated cost per share", money(buy.total / q));
        if (!(s > 0 && s <= 1e10)) { hero[1].setText("—"); hero[2].setText("Enter a sell price."); return; }
        Money.Sale sale = Money.sell(buy.total, s, q, d, g);
        sellT.add("Share amount", money(sale.sell.amount));
        sellT.add("Broker commission (" + n4(Money.brokerRate(sale.sell.amount)) + " %)", "− " + money(sale.sell.commission));
        sellT.add("SEBON fee", "− " + money(sale.sell.sebon));
        sellT.add("DP charge", "− " + money(sale.sell.dp));
        sellT.add("Gain before tax", money(sale.gain));
        sellT.add("Capital gains tax (" + n2(g) + " %)", "− " + money(sale.cgt));
        sellT.add("You receive", money(sale.receivable), true);
        // break-even sell price (profit = 0)
        double lo = 0, hi = Math.max(b, s) * 3 + (d + 100) / q;
        while (Money.sell(buy.total, hi, q, d, g).profit < 0) hi *= 2;
        for (int i = 0; i < 80; i++) { double mid = (lo + hi) / 2; if (Money.sell(buy.total, mid, q, d, g).profit < 0) lo = mid; else hi = mid; }
        sellT.rule();
        sellT.add("Break-even sell price", money(hi));
        hero[0].setText(sale.profit >= 0 ? "Profit after all costs · खुद नाफा" : "Loss after all costs · खुद नोक्सान");
        hero[1].setText(money(sale.profit));
        hero[2].setText(pct(sale.profitPct) + " on " + money(buy.total));
    }
}
