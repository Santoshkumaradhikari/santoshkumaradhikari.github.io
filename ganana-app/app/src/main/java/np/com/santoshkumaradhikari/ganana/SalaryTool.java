package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Income tax on a salary in Nepal (FY 2083/84 schedule), with the usual deductions and take-home pay. */
class SalaryTool extends Tool {
    EditText monthly, months, extra, retire, life, health;
    Ui.Seg fund, who, remote;
    TextView[] hero;
    Ui.Table out, bands;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Salary tax estimate · आयकर");
        u.sub(c, "For a resident employee, " + Money.TAX_YEAR + " (from 1 Shrawan 2083). Resident salary only; not a tax return or payslip.");
        LinearLayout r = u.row(c);
        monthly = u.fieldIn(r, "Monthly salary (Rs)", "80000", this::calc);
        months = u.fieldIn(r, "Months", "12", this::calc);
        extra = u.field(c, "Festival allowance and other pay in the year (Rs)", "80000", this::calc);
        u.sub(c, "Retirement fund:");
        fund = u.seg(c, new String[]{"SSF / pension fund", "PF or CIT only", "None"}, 0, i -> { if (i == 2) retire.setText("0"); calc(); });
        retire = u.field(c, "Eligible annual retirement contributions (Rs, see payroll records)", "0", this::calc);
        LinearLayout r2 = u.row(c);
        life = u.fieldIn(r2, "Life insurance premium", "0", this::calc);
        health = u.fieldIn(r2, "Health insurance", "0", this::calc);
        u.sub(c, "Remote area (for the allowance deduction):");
        remote = u.seg(c, new String[]{"None", "A", "B", "C", "D", "E"}, 0, i -> calc());
        who = u.seg(c, new String[]{"Man / joint", "Woman, salary only (10 % rebate)"}, 0, i -> calc());
        hero = u.hero(c);
        out = u.table(c);

        LinearLayout b = u.card(root);
        u.title(b, "Tax by band");
        bands = u.table(b);

        LinearLayout n = u.card(root);
        u.title(n, "Rates and rules · दर र नियम");
        Ui.Table t = u.table(n);
        t.add("First Rs 10 lakh", "1 % social security tax\n(none for SSF or pension-fund members)");
        t.add("Next Rs 5 lakh", "10 %");
        t.add("Next Rs 10 lakh", "20 %");
        t.add("Next Rs 15 lakh", "27 %");
        t.add("Above Rs 40 lakh", "29 %");
        u.para(n, "• Deductions: retirement contributions up to one-third of income or Rs 5 lakh, whichever is lower; life insurance premium up to Rs 40,000; health insurance up to Rs 20,000; remote area allowance up to Rs 50,000 (A) to Rs 10,000 (E).");
        u.para(n, "• A woman with only salary income gets 10 % off the tax. Contributing only to PF or CIT does not remove the 1 % social security tax; SSF or an approved pension fund does.");
        u.para(n, "• SSF members contribute 31 % of basic salary (11 % from the employee, 20 % from the employer). Enter the yearly total above if it applies to you; it is deducted within the limits.");
        u.para(n, "• Not included: building insurance (Rs 10,000), children's tuition (25 % up to Rs 25,000), donations, medical tax credit, and income other than salary. Your employer withholds the tax each month (TDS) and actual tax depends on your facts and current IRD rules.");
        u.sub(n, "Finance Act 2083 (Nepal Gazette, 30 Asar 2083), and IRD’s natural-person FY 2083/84 tax rate notice (22 Shrawan).");
        calc();
    }

    void calc() {
        if (out == null) return;
        double m = Ui.num(months), salary = Ui.num(monthly), other = Ui.num0(extra);
        double gross = salary * m + other;
        out.clear(); bands.clear();
        if (!(m >= 1 && m <= 12 && m == Math.rint(m) && salary >= 0 && gross > 0 && gross <= 1e12)) { hero[1].setText("—"); hero[2].setText("Enter your annual pay inputs and 1–12 salary months."); return; }
        double ret = fund.sel == 2 ? 0 : Money.retirementDeduction(Ui.num0(retire), gross);
        double li = Math.min(Ui.num0(life), Money.LIFE_INS_CAP), he = Math.min(Ui.num0(health), Money.HEALTH_INS_CAP);
        double rem = Money.REMOTE[remote.sel];
        double taxable = Math.max(0, gross - ret - li - he - rem);
        Money.Tax t = Money.incomeTax(taxable, fund.sel == 0, who.sel == 1);
        hero[0].setText("Tax for the year · वार्षिक कर");
        hero[1].setText(money(t.total));
        hero[2].setText(money(t.total / 12) + " monthly average · " + pct(t.effectivePct) + " of taxable income");
        out.add("Gross pay in the year", money(gross));
        if (ret > 0) out.add("Retirement deduction", "− " + money(ret));
        if (li > 0) out.add("Life insurance", "− " + money(li));
        if (he > 0) out.add("Health insurance", "− " + money(he));
        if (rem > 0) out.add("Remote area", "− " + money(rem));
        out.add("Taxable income", money(taxable), true);
        out.rule();
        out.add("Social security tax (1 %)", money(t.sst));
        out.add("Income tax", money(t.incomeTax));
        if (t.rebate > 0) out.add("Women's rebate (10 %)", "− " + money(t.rebate));
        out.add("Total tax", money(t.total), true);
        out.add("Top rate you reach", n4(t.marginalPct) + " %");
        out.add("Gross pay less estimated tax", money(gross - t.total));
        out.note("This is not take-home pay: payroll deductions and employer/employee contributions may differ.");
        String[] names = {"First 10 lakh (1 %)", "10–15 lakh (10 %)", "15–25 lakh (20 %)", "25–40 lakh (27 %)", "Above 40 lakh (29 %)"};
        for (int i = 0; i < names.length; i++) if (t.perBand[i] > 0 || (i == 0 && taxable > 0)) bands.add(names[i], money(t.perBand[i]));
        if (fund.sel == 0) bands.note("The 1 % band is not charged to SSF or pension-fund members.");
    }
}
