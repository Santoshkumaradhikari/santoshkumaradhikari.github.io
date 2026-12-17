package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Meter byaj (मिटर ब्याज): Nepal's informal high-interest village lending. Explains the practice, converts
 * "rupees per hundred" rates to yearly rates, works out the totals, and compares with the legal limit and a bank loan.
 */
class MeterByajTool extends Tool {
    EditText amt, rate, months, bank;
    Ui.Seg per, comp;
    TextView[] hero;
    Ui.Table out;
    static final int[] COMP = {0, 12, 1};

    @Override void build() {
        LinearLayout w = u.card(root);
        u.title(w, "What is meter byaj? · मिटर ब्याज के हो?");
        u.para(w, "Meter byaj is a loan from a private moneylender (sahu-mahajan) in a village or town, at an interest rate far above a bank's. People say the debt runs like a taxi meter: it keeps climbing whether you can pay or not.");
        u.para(w, "गाउँघरमा साहु-महाजनले दिने चर्को ब्याजको ऋणलाई मिटर ब्याज भनिन्छ। ब्याज ट्याक्सीको मिटरझैं रोकिँदैन, त्यसैले यो नाम।");
        u.heading(w, "How the rate is said");
        u.para(w, "The rate is said as rupees per hundred (सयकडा): \"सयको दुई रुपैयाँ महिनाको\" means Rs 2 of interest on every Rs 100, every month. That is 2 × 12 = 24 % a year. Banks quote a yearly rate, which is why a village rate sounds small: \"only 3 rupees\" is 36 % a year.");
        u.heading(w, "How the debt grows");
        u.para(w, "• The borrower signs or thumb-prints a hand-written deed (kapali tamasuk). Government investigations found deeds written for 3 to 10 times the cash actually given (Human Rights Watch, 25 Nov 2026).");
        u.para(w, "• Interest not paid on time is added to the principal and a new deed is written (byajko byaj, interest on interest), so the debt compounds.");
        u.para(w, "• Land or a house is often taken as security, sometimes by a sale deed (rajinama) signed at the start.");
        u.para(w, "• Human Rights Watch reports these loans compounding at 36 % to 60 % a year or more, against under 10 % at banks.");

        LinearLayout c = u.card(root);
        u.title(c, "Calculator · हिसाब गर्नुहोस्");
        amt = u.field(c, "Money borrowed (Rs)", "100000", this::calc);
        rate = u.field(c, "Rupees per hundred · सयकडा रुपैयाँ", "3", this::calc);
        per = u.seg(c, new String[]{"per month · मासिक", "per year · वार्षिक", "per day · दैनिक"}, 0, i -> calc());
        months = u.field(c, "For how many months", "24", this::calc);
        u.sub(c, "Unpaid interest added to the principal:");
        comp = u.seg(c, new String[]{"Never (simple)", "Every year", "Every month"}, 1, i -> calc());
        bank = u.field(c, "Bank rate to compare, % a year", "10", this::calc);
        hero = u.hero(c);
        out = u.table(c);

        LinearLayout t = u.card(root);
        u.title(t, "Quick table · छिटो हेर्नुहोस्");
        u.sub(t, "Rupees per hundred per month → yearly rate, interest on Rs 1 lakh in one year (simple), and how long until the interest equals the loan.");
        Ui.Table q = u.table(t);
        double[] rs = {1, 1.5, 2, 2.5, 3, 4, 5, 10};
        for (double r : rs) {
            double y = r * 12;
            q.add("Rs " + n4(r) + " / 100 / month", n4(y) + " % a year\n" + money(1000 * y) + " a year · doubles in " + n4(Money.monthsToDouble(y)) + " months");
        }

        LinearLayout l = u.card(root);
        u.title(l, "What the law says · कानुन");
        u.para(l, "• National Civil Code 2074 (मुलुकी देवानी संहिता), lending chapter: a lender may charge at most 10 % a year, simple interest (section 478). If the deed says there is interest but gives no rate, the lender gets 10 % a year. Total interest can never be more than the principal (section 481).");
        u.para(l, "• National Criminal Code 2074 (मुलुकी अपराध संहिता), section 249A (२४९क), as amended by the ordinance published on 22 Baisakh 2080 (5 May 2023) and later passed by Parliament: \"unfair lending\" is a crime with up to 7 years in prison and a fine up to Rs 70,000. It covers deeds for money never given or for more than was given, adding interest to the principal in a new deed, taking more interest than the principal, threats or violence, and taking the borrower's land or house through such a loan. A transfer of property made through such a loan is void.");
        u.para(l, "• The same change asks for at least one witness from each side on a loan deed, and a loan over Rs 1 lakh given in cash or privately (gharsar) cannot be recovered through the courts.");
        u.callout(l, "Before you borrow: never sign or thumb-print a deed for more than you receive, or a blank paper. Keep a copy of the deed and a receipt for every payment, and pay through a bank where you can. If you are trapped, you can complain to the District Administration Office (CDO) or the police. For free legal help, ask your District Legal Aid Committee (जिल्ला कानुनी सहायता समिति) or the local Bar.", 1);
        u.sub(l, "Sources: National Civil Code 2074 and National Criminal Code 2074 (Nepal Law Commission); Setopati and Nagarik News on the 2080 ordinance (May 2023); Human Rights Watch, \"Nepal: Predatory lending abuses…\" (25 Nov 2026); Kathmandu Post (27 Nov 2026). This is general information, not legal advice. " + Money.CHECKED + ".");
        calc();
    }

    Money.Per unit() { return per.sel == 0 ? Money.Per.MONTH : per.sel == 1 ? Money.Per.YEAR : Money.Per.DAY; }

    void calc() {
        if (out == null) return;
        double p = Ui.num0(amt), r = Ui.num0(rate), m = Ui.num0(months), b = Ui.num0(bank);
        out.clear();
        if (p <= 0 || r <= 0 || m <= 0) { hero[1].setText("—"); hero[2].setText("Enter the amount, rate and months."); return; }
        int ce = COMP[comp.sel];
        Money.Village v = Money.village(p, r, unit(), m, ce == 0 ? Integer.MAX_VALUE : ce, b);
        boolean compound = ce != 0;
        double interest = compound ? v.compoundInterest : v.simpleInterest, total = compound ? v.compoundTotal : v.simpleTotal;
        hero[0].setText("Yearly rate · वार्षिक ब्याज दर");
        hero[1].setText(n2(v.annualPct) + " % a year");
        hero[2].setText("Rs " + n4(r) + " per 100 " + (per.sel == 0 ? "per month" : per.sel == 1 ? "per year" : "per day") + " = " + n2(v.annualPct / 12) + " % a month");
        out.add("Interest every month", money(v.monthlyInterest));
        out.add("Simple interest for " + n4(m) + " months", money(v.simpleInterest));
        if (compound) out.add("With interest added " + (ce == 1 ? "monthly" : "yearly"), money(v.compoundInterest));
        out.add("You would owe in total", money(total), true);
        out.add("Debt doubles (simple) after", n2(Money.monthsToDouble(v.annualPct)) + " months");
        out.rule();
        out.add("Most the law allows (10 %, simple)", money(v.legalInterest));
        out.add("Asked above the legal limit", money(Math.max(0, interest - v.legalInterest)), true);
        out.add("Bank loan at " + n2(b) + " % (monthly EMI)", money(v.bankInterest) + " interest");
        out.add("Meter byaj costs", v.bankInterest > 0 ? n2(interest / v.bankInterest) + " × the bank's interest" : "—");
        if (v.annualPct > Money.LEGAL_MAX_ANNUAL) out.note("This rate is above the 10 % a year the Civil Code allows on private loans.");
        if (interest > p) out.note("The interest is more than the money borrowed. The law never lets a lender collect interest above the principal.");
        if (compound) out.note("Adding unpaid interest to the principal in a new deed is itself listed as unfair lending in the Criminal Code.");
    }
}
