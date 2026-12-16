package np.com.santoshkumaradhikari.ganana;

import java.util.ArrayList;
import java.util.List;

/**
 * Loan, interest, deposit, share and informal-lending maths. Pure Java, unit-tested.
 * Every rate the app assumes is here with its source and the date it was checked (Poush 2083 = December 2026).
 * Users can change each rate on screen.
 */
public final class Money {
    private Money() {}

    public static final String CHECKED = "Checked 15 Dec 2026 (29 Mangsir 2083)";

    // ---------- Rates ----------
    /** VAT Act 2052, standard rate. */
    public static final double VAT = 13;
    /** Income Tax Act 2058 s.88: tax withheld on deposit interest paid to a natural person (raised from 5 % by the Finance Act 2080). */
    public static final double TDS_INDIVIDUAL = 6;
    /** Same section, interest paid to a company or other entity. */
    public static final double TDS_ENTITY = 15;
    /** Share trading costs, NEPSE secondary market (SEBON commission ceilings, as published by brokers in 2026). */
    public static final double SEBON_FEE = 0.015;
    public static final double DP_CHARGE = 25;
    public static final double MIN_COMMISSION = 10;
    /** Capital gains tax on listed shares, resident individual, from 22 Sep 2026 (Finance Ministry notice in the Nepal Gazette, after the 2083/84 budget had raised them to 7.5 % / 10 %). */
    public static final double CGT_LONG = 3.75, CGT_SHORT = 5, CGT_ENTITY = 10;
    /** National Civil Code 2074, lending chapter (s.478): interest on a private loan at most 10 % a year, simple; total interest never above the principal (s.481). */
    public static final double LEGAL_MAX_ANNUAL = 10;

    /** Broker commission: the rate of the band the whole amount falls in (not split into bands). */
    public static double brokerRate(double amount) {
        if (amount <= 50_000) return 0.36;
        if (amount <= 500_000) return 0.33;
        if (amount <= 2_000_000) return 0.31;
        if (amount <= 10_000_000) return 0.27;
        return 0.24;
    }

    public static double commission(double amount) {
        if (amount <= 0) return 0;
        return Math.max(MIN_COMMISSION, amount * brokerRate(amount) / 100);
    }

    // ---------- EMI ----------
    /** Monthly instalment on a reducing balance (how Nepali banks quote home, auto and personal loans). */
    public static double emi(double principal, double annualPct, int months) {
        if (months <= 0) return 0;
        double r = annualPct / 1200;
        if (r == 0) return principal / months;
        double f = Math.pow(1 + r, months);
        return principal * r * f / (f - 1);
    }

    public static final class Row { public int month; public double payment, interest, principal, balance; }

    public static List<Row> schedule(double principal, double annualPct, int months) {
        List<Row> rows = new ArrayList<>();
        double e = emi(principal, annualPct, months), bal = principal, r = annualPct / 1200;
        for (int m = 1; m <= months; m++) {
            Row row = new Row();
            row.month = m;
            row.interest = bal * r;
            row.principal = m == months ? bal : e - row.interest;
            row.payment = row.interest + row.principal;
            bal -= row.principal;
            row.balance = Math.max(0, bal);
            rows.add(row);
        }
        return rows;
    }

    /** Flat rate (interest on the full original amount for the whole term), as some finance and microfinance offers quote. */
    public static double flatTotalInterest(double principal, double annualPct, int months) { return principal * annualPct / 100 * months / 12.0; }

    /** The reducing-balance annual rate that gives the same instalment as a flat-rate quote (bisection). */
    public static double flatToReducing(double annualFlatPct, int months) {
        double target = (1 + annualFlatPct / 100 * months / 12.0) / months; // instalment per rupee
        double lo = 0, hi = 400;
        for (int i = 0; i < 100; i++) { double mid = (lo + hi) / 2; if (emi(1, mid, months) < target) lo = mid; else hi = mid; }
        return (lo + hi) / 2;
    }

    // ---------- Simple and compound interest ----------
    public static double simple(double p, double annualPct, double years) { return p * annualPct / 100 * years; }
    public static double compoundAmount(double p, double annualPct, double years, int perYear) { return p * Math.pow(1 + annualPct / 100 / perYear, perYear * years); }
    /** Effective annual rate of a nominal rate compounded perYear times. */
    public static double effective(double annualPct, int perYear) { return (Math.pow(1 + annualPct / 100 / perYear, perYear) - 1) * 100; }

    // ---------- Fixed deposit ----------
    public static final class Fd { public double grossInterest, tds, netInterest, maturity, effectiveNet; }

    /**
     * Fixed deposit. Nepali banks work out interest daily and credit it every quarter (Asar, Asoj, Poush, Chaitra end).
     * reinvest = true: the net quarterly interest (after TDS) is added to the deposit, so it compounds quarterly.
     * reinvest = false: interest is paid out to the saving account each quarter (no compounding).
     */
    public static Fd fd(double p, double annualPct, int months, double tdsPct, boolean reinvest) {
        Fd f = new Fd();
        double r = annualPct / 100;
        int quarters = months / 3, rem = months % 3;
        double bal = p, gross = 0, tds = 0;
        for (int q = 0; q < quarters + (rem > 0 ? 1 : 0); q++) {
            double part = q < quarters ? 0.25 : rem / 12.0;
            double i = (reinvest ? bal : p) * r * part;
            double t = i * tdsPct / 100;
            gross += i; tds += t;
            if (reinvest) bal += i - t;
        }
        f.grossInterest = gross; f.tds = tds; f.netInterest = gross - tds;
        f.maturity = p + f.netInterest;
        double years = months / 12.0;
        f.effectiveNet = years > 0 ? (Math.pow(f.maturity / p, 1 / years) - 1) * 100 : 0;
        return f;
    }

    // ---------- Shares ----------
    public static final class Trade { public double amount, commission, sebon, dp, total; }

    public static Trade buy(double price, double qty, boolean ipo, double dp) {
        Trade t = new Trade();
        t.amount = price * qty;
        if (!ipo) { t.commission = commission(t.amount); t.sebon = t.amount * SEBON_FEE / 100; t.dp = dp; }
        t.total = t.amount + t.commission + t.sebon + t.dp;
        return t;
    }

    public static final class Sale { public Trade sell; public double costBasis, gain, cgt, receivable, profit, profitPct; }

    /** Sell side: commission, SEBON fee and DP charge come off; CGT is on the gain over the full buying cost. */
    public static Sale sell(double buyTotal, double price, double qty, double dp, double cgtPct) {
        Sale s = new Sale();
        Trade t = new Trade();
        t.amount = price * qty;
        t.commission = commission(t.amount); t.sebon = t.amount * SEBON_FEE / 100; t.dp = dp;
        t.total = t.amount - t.commission - t.sebon - t.dp;
        s.sell = t;
        s.costBasis = buyTotal;
        s.gain = t.total - buyTotal;
        s.cgt = s.gain > 0 ? s.gain * cgtPct / 100 : 0;
        s.receivable = t.total - s.cgt;
        s.profit = s.receivable - buyTotal;
        s.profitPct = buyTotal > 0 ? s.profit / buyTotal * 100 : 0;
        return s;
    }

    // ---------- Meter byaj / informal "per hundred" interest ----------
    /** Unit the lender quotes "rupees per hundred" in. */
    public enum Per { DAY, MONTH, YEAR }

    /** "Rs x per Rs 100 per month" = 12x % a year (simple). Per day uses 365 days. */
    public static double annualPct(double perHundred, Per per) {
        switch (per) { case DAY: return perHundred * 365; case MONTH: return perHundred * 12; default: return perHundred; }
    }

    public static final class Village {
        public double annualPct, monthlyInterest, simpleInterest, simpleTotal, compoundInterest, compoundTotal;
        public double legalInterest, legalTotal, overLegal, bankInterest, bankTotal;
        public boolean interestOverPrincipal;
    }

    /**
     * months: loan length. compoundEveryMonths: how often unpaid interest is written into a new deed (tamasuk) as principal
     * ("byajko byaj"); 12 = once a year, 1 = every month.
     */
    public static Village village(double principal, double perHundred, Per per, double months, int compoundEveryMonths, double bankAnnualPct) {
        Village v = new Village();
        v.annualPct = annualPct(perHundred, per);
        double years = months / 12.0;
        v.monthlyInterest = principal * v.annualPct / 1200;
        v.simpleInterest = simple(principal, v.annualPct, years);
        v.simpleTotal = principal + v.simpleInterest;
        int c = Math.max(1, compoundEveryMonths);
        double periods = months / c;
        v.compoundTotal = principal * Math.pow(1 + v.annualPct / 1200 * c, periods);
        v.compoundInterest = v.compoundTotal - principal;
        v.legalInterest = Math.min(principal, simple(principal, LEGAL_MAX_ANNUAL, years));
        v.legalTotal = principal + v.legalInterest;
        v.overLegal = Math.max(0, v.simpleInterest - v.legalInterest);
        v.interestOverPrincipal = v.simpleInterest > principal;
        int m = (int) Math.max(1, Math.round(months));
        v.bankInterest = emi(principal, bankAnnualPct, m) * m - principal;
        v.bankTotal = principal + v.bankInterest;
        return v;
    }

    /** Months until simple interest equals the principal (the debt has doubled). */
    public static double monthsToDouble(double annualPct) { return annualPct <= 0 ? Double.POSITIVE_INFINITY : 1200 / annualPct; }
}
