package np.com.santoshkumaradhikari.ganana;

import static np.com.santoshkumaradhikari.ganana.Calc.*;

import java.util.ArrayList;
import java.util.List;

/** Financial calculators: mortgage and real estate, auto, investment, retirement, tax and salary, loans and business. */
final class CalcFinance {
    private CalcFinance() {}

    static final String F = Catalog.FIN;

    static Calc c(List<Calc> l, String g, String id, String t, String s) { Calc c = new Calc(F, g, id, t, s); l.add(c); return c; }

    /** Balance left after k monthly payments. */
    static double balance(double p, double annualPct, int n, int k) {
        double r = annualPct / 1200, e = pmt(p, annualPct, n);
        if (r == 0) return Math.max(0, p - e * k);
        double f = Math.pow(1 + r, k);
        return Math.max(0, p * f - e * (f - 1) / r);
    }

    /** Annual rate (%) at which `months` payments of `pay` repay `loan` (bisection). */
    static double rateFor(double loan, double pay, int months) {
        if (!Double.isFinite(loan) || !Double.isFinite(pay) || loan <= 0 || pay <= 0 || months <= 0) return Double.NaN;
        if (pay * months <= loan) return 0;
        double lo = 0, hi = 1000;
        if (pmt(loan, hi, months) < pay) return Double.NaN;
        for (int i = 0; i < 200; i++) { double mid = (lo + hi) / 2; if (pmt(loan, mid, months) < pay) lo = mid; else hi = mid; }
        return (lo + hi) / 2;
    }

    static double fv(double start, double perPeriod, double ratePerPeriod, double n, boolean begin) {
        if (ratePerPeriod == 0) return start + perPeriod * n;
        double f = Math.pow(1 + ratePerPeriod, n);
        return start * f + perPeriod * (f - 1) / ratePerPeriod * (begin ? 1 + ratePerPeriod : 1);
    }

    /** Net present value of cash flows at rate (%), the first at time 0. */
    static double npv(double[] cf, double ratePct) { double s = 0; for (int t = 0; t < cf.length; t++) s += cf[t] / Math.pow(1 + ratePct / 100, t); return s; }

    static int cashFlowSignChanges(double[] cf) {
        int changes = 0, previous = 0;
        for (double value : cf) {
            int sign = Double.compare(value == 0 ? 0 : value, 0);
            if (sign != 0) {
                if (previous != 0 && previous != sign) changes++;
                previous = sign;
            }
        }
        return changes;
    }

    static double irr(double[] cf) {
        // Only report a unique IRR for one sign change. Compare signs, not
        // products (multiplication can overflow or underflow).
        if (cashFlowSignChanges(cf) != 1) return Double.NaN;
        int first = 0, last = cf.length - 1;
        while (cf[first] == 0) first++;
        while (cf[last] == 0) last--;
        double scale = 0;
        for (int i = first; i <= last; i++) scale = Math.max(scale, Math.abs(cf[i]));
        if (!Double.isFinite(scale)) return Double.NaN;
        double[] normalized = new double[last - first + 1];
        for (int i = 0; i < normalized.length; i++) normalized[i] = cf[first + i] / scale;
        double lo = -99.99, hi = 10000;
        boolean lowPositive = irrNpvSign(normalized, lo);
        if (lowPositive == irrNpvSign(normalized, hi)) return Double.NaN;
        for (int i = 0; i < 100; i++) {
            double mid = (lo + hi) / 2;
            if (irrNpvSign(normalized, mid) == lowPositive) lo = mid; else hi = mid;
        }
        double result = (lo + hi) / 2;
        return Math.abs(result) < 1e-10 ? 0 : result;
    }

    private static boolean irrNpvSign(double[] cf, double ratePct) {
        // At negative rates, rescale the NPV by (1 + r)^last, to avoid
        // overflow both in the discount term and in intermediate sums.
        double q = 1 + ratePct / 100, total = 0;
        if (q < 1) {
            for (double value : cf) total = q * total + value;
        } else {
            for (int i = cf.length - 1; i >= 0; i--) total = total / q + cf[i];
        }
        return total > 0;
    }

    /** US federal income tax 2026 (IRS Rev. Proc. 2025-32). status 0 single, 1 married filing jointly. */
    static final double[][] US_BRACKETS = {{12_400, 50_400, 105_700, 201_775, 256_225, 640_600}, {24_800, 100_800, 211_400, 403_550, 512_450, 768_700}};
    static final double[] US_RATES = {10, 12, 22, 24, 32, 35, 37};
    static final double[] US_STD = {16_100, 32_200};

    static double usTax(double taxable, int status) {
        double tax = 0, prev = 0;
        double[] b = US_BRACKETS[status];
        for (int i = 0; i < US_RATES.length; i++) {
            double top = i < b.length ? b[i] : Double.POSITIVE_INFINITY;
            if (taxable > prev) tax += (Math.min(taxable, top) - prev) * US_RATES[i] / 100;
            prev = top;
        }
        return tax;
    }

    /** Debt payoff simulation. debts: {balance, apr, minimum}. order 0 avalanche (highest rate first), 1 snowball (smallest balance first). */
    static double[] payoff(List<double[]> debts, double budget, int order) {
        List<double[]> d = new ArrayList<>();
        for (double[] x : debts) d.add(x.clone());
        double interest = 0;
        int m = 0;
        while (m < 1200) {
            boolean left = false;
            for (double[] x : d) if (x[0] > 0.005) left = true;
            if (!left) break;
            m++;
            double avail = budget;
            for (double[] x : d) if (x[0] > 0.005) { double i = x[0] * x[1] / 1200; interest += i; x[0] += i; }
            for (double[] x : d) if (x[0] > 0.005) { double p = Math.min(x[2], x[0]); x[0] -= p; avail -= p; }
            if (avail < -0.00000001) return new double[]{-1, interest};
            while (avail > 0.005) {
                double[] t = null;
                for (double[] x : d) if (x[0] > 0.005 && (t == null || (order == 0 ? x[1] > t[1] : x[0] < t[0]))) t = x;
                if (t == null) break;
                double p = Math.min(avail, t[0]); t[0] -= p; avail -= p;
            }
        }
        for (double[] x : d) if (x[0] > 0.005) return new double[]{-1, interest};
        return new double[]{m, interest};
    }

    static List<double[]> debts(String s) {
        List<double[]> l = new ArrayList<>();
        for (String line : s.split("\n")) { if (line.trim().isEmpty()) continue;
            String[] fields = Nepali.ascii(line.trim()).split("[,;\\s]+");
            if (fields.length != 3 || line.trim().endsWith(",") || line.trim().endsWith(";")) return new ArrayList<>();
            double[] n = nums(line);
            if (n.length != 3 || !(n[0] > 0) || n[1] < 0 || n[2] < 0
                    || !Double.isFinite(n[0]) || !Double.isFinite(n[1]) || !Double.isFinite(n[2])) return new ArrayList<>();
            l.add(n); }
        return l;
    }

    static void add(List<Calc> l) {
        String g = "Mortgage and real estate";
        c(l, g, "mortgage", "Mortgage calculator", "Home loan with tax, insurance, PMI and HOA")
                .num("price", "Home price", "15000000").num("down", "Down payment %", "20").num("rate", "Interest % a year", "9.5").num("years", "Years", "20")
                .num("tax", "Property tax % a year", "0.5").num("ins", "Home insurance a year", "20000").num("pmi", "Mortgage insurance (PMI) % a year if down < 20 %", "0.5").num("hoa", "HOA / society fee a month", "0")
                .note("Principal and interest use a reducing balance. This estimate assumes a fixed monthly PMI premium until the scheduled balance reaches 80 % of the original price; actual costs and cancellation rules depend on your lender and loan.")
                .f((v, o) -> {
                    double price = v.n0("price"), dp = v.n0("down"), loan = price * (1 - dp / 100); int n = (int) Math.round(v.n0("years") * 12);
                    if (price <= 0 || dp < 0 || dp > 100 || n <= 0 || n > Money.MAX_MONTHS || v.n0("rate") < 0 || v.n0("tax") < 0 || v.n0("ins") < 0 || v.n0("pmi") < 0 || v.n0("hoa") < 0) { o.err("Enter a positive price and term, a down payment between 0 and 100 %, and non-negative rates and costs."); return; }
                    double pi = pmt(loan, v.n0("rate"), n), tax = price * v.n0("tax") / 1200, ins = v.n0("ins") / 12, pmi = dp < 20 ? loan * v.n0("pmi") / 1200 : 0, hoa = v.n0("hoa");
                    int pmiMonths = 0;
                    while (pmi > 0 && pmiMonths < n && balance(loan, v.n0("rate"), n, pmiMonths) - 0.8 * price > 1e-7) pmiMonths++;
                    double base = pi + tax + ins + hoa;
                    o.hero("Initial monthly cost", rs(base + (pmiMonths > 0 ? pmi : 0)), "Principal and interest " + rs(pi));
                    o.row("Loan amount", rs(loan)).row("Property tax", rs(tax)).row("Insurance", rs(ins)).row("PMI", rs(pmi)).row("HOA / fees", rs(hoa));
                    if (pmiMonths > 0) o.row("Estimated PMI term", pmiMonths + " months").row("Monthly cost after PMI", rs(base));
                    o.rule().strong("Total interest", rs(pi * n - loan)).row("Total monthly costs (excludes down payment)", rs(base * n + pmi * pmiMonths));
                });
        c(l, g, "amortization", "Amortization calculator", "Schedule and extra payments")
                .num("loan", "Loan amount", "5000000").num("rate", "Interest % a year", "10").num("years", "Years", "15").num("extra", "Extra payment every month", "0").num("yearly", "Extra payment once a year", "0")
                .f((v, o) -> {
                    double p = v.n0("loan"), r = v.n0("rate"); int n = (int) Math.round(v.n0("years") * 12);
                    if (p <= 0 || n <= 0 || n > Money.MAX_MONTHS) { o.err("Enter the loan and years."); return; }
                    double e = pmt(p, r, n), bal = p, ti = 0, yi = 0, yp = 0; int m = 0;
                    while (bal > 0.005 && m < n) {
                        m++;
                        double i = bal * r / 1200, pr = Math.min(bal, e - i + v.n0("extra") + (m % 12 == 0 ? v.n0("yearly") : 0));
                        bal -= pr; ti += i; yi += i; yp += pr;
                        if (m % 12 == 0 || bal <= 0.005) { o.row("Year " + ((m + 11) / 12), "Interest " + rs(yi) + "\nPrincipal " + rs(yp) + "\nLeft " + rs(Math.max(0, bal))); yi = 0; yp = 0; }
                    }
                    double base = e * n - p;
                    o.hero("Monthly payment", rs(e), "Paid off in " + years(m));
                    o.rule().strong("Total interest", rs(ti)).row("Interest saved by extra payments", rs(base - ti)).row("Time saved", (n - m) + " months");
                });
        c(l, g, "payoff", "Mortgage payoff calculator", "Extra payments and early payoff")
                .num("bal", "Balance left", "4000000").num("rate", "Interest % a year", "10").num("years", "Years left", "12").num("extra", "Extra every month", "5000").num("lump", "One-time payment now", "0")
                .f((v, o) -> {
                    double b = v.n0("bal"), r = v.n0("rate"); int n = (int) Math.round(v.n0("years") * 12);
                    if (b <= 0 || n <= 0 || n > Money.MAX_MONTHS) { o.err("Enter the balance and years left."); return; }
                    double e = pmt(b, r, n), nb = Math.max(0, b - v.n0("lump"));
                    int m = monthsToPay(nb, r, e + v.n0("extra"));
                    double ni = nb > 0 ? interestToPay(nb, r, e + v.n0("extra")) : 0, oi = e * n - b;
                    o.hero("New payoff time", years(nb > 0 ? m : 0), "instead of " + years(n));
                    o.row("Current payment", rs(e)).row("Payment with extra", rs(e + v.n0("extra"))).rule().row("Interest as scheduled", rs(oi)).row("Interest with extra", rs(ni)).strong("Interest saved", rs(oi - ni));
                });
        c(l, g, "afford", "House affordability calculator", "How much house you can buy (28/36 rule)")
                .num("income", "Household income a year", "2400000").num("debts", "Other debt payments a month", "10000").num("down", "Down payment you have", "3000000")
                .num("rate", "Interest % a year", "9.5").num("years", "Loan years", "20").num("tax", "Tax and insurance, % of price a year", "0.6").num("front", "Housing limit % of income", "28").num("back", "All debts limit % of income", "36")
                .note("28 % of gross income for housing and 36 % for all debt are adjustable budgeting assumptions, not lenders’ approval limits. Check the actual lender and your take-home budget.")
                .f((v, o) -> {
                    double inc = v.n0("income") / 12; int n = (int) Math.round(v.n0("years") * 12);
                    if (inc <= 0 || n <= 0 || n > Money.MAX_MONTHS || v.n0("rate") < 0 || v.n0("tax") < 0 || v.n0("down") < 0 || v.n0("debts") < 0) { o.err("Enter a positive income and loan term, and non-negative rates, debts and cash available."); return; }
                    double max = Math.min(inc * v.n0("front") / 100, inc * v.n0("back") / 100 - v.n0("debts"));
                    if (max <= 0) { o.err("Your other debts already use the whole limit."); return; }
                    double k = pmt(1, v.n0("rate"), n), t = v.n0("tax") / 1200, down = v.n0("down");
                    double price = (max + k * down) / (k + t);
                    if (price < down) price = max / t; // Cash purchase; never take a negative loan.
                    double loan = Math.max(0, price - down);
                    o.hero("House price you can afford", rs(price), "Loan " + rs(loan));
                    o.row("Housing budget a month", rs(max)).row("Loan payment", rs(k * loan)).row("Tax and insurance", rs(price * t));
                });
        c(l, g, "rent", "Rent calculator", "Affordable monthly rent")
                .num("income", "Income before tax, a month", "100000").num("debts", "Debt payments a month", "0").num("share", "Share of income for rent %", "30")
                .f((v, o) -> {
                    double i = v.n0("income"), r = i * v.n0("share") / 100, r2 = i * 0.36 - v.n0("debts");
                    o.hero("Rent you can afford", rs(Math.max(0, Math.min(r, r2))), v.n0("share") + " % guideline, less debts above 36 %");
                    o.row("By the % rule", rs(r)).row("After debts (36 % of income)", rs(r2));
                });
        c(l, g, "dti", "Debt-to-income ratio", "Front-end and back-end DTI")
                .num("income", "Gross income a month", "150000").num("housing", "Housing cost a month", "40000").num("debts", "Other debt payments a month", "15000")
                .note("Housing DTI means housing payments only; total DTI also includes other recurring debt payments. Lenders can use different definitions and limits.")
                .f((v, o) -> {
                    double i = v.n0("income"); if (i <= 0) { o.err("Enter income."); return; }
                    double fe = v.n0("housing") / i * 100, be = (v.n0("housing") + v.n0("debts")) / i * 100;
                    o.hero("Back-end DTI", pct(be), "Gross income basis; not a lender decision");
                    o.row("Front-end (housing) DTI", pct(fe));
                });
        c(l, g, "realestate", "Real estate calculator", "Appreciation and net equity")
                .num("price", "Purchase price", "20000000").num("down", "Down payment %", "30").num("rate", "Loan interest %", "10").num("years", "Loan years", "20")
                .num("hold", "Years you keep it", "10").num("growth", "Price growth % a year", "6").num("buy", "Buying costs %", "4").num("sell", "Selling costs %", "3")
                .f((v, o) -> {
                    double p = v.n0("price"), dpay = p * v.n0("down") / 100, loan = p - dpay; int n = (int) Math.round(v.n0("years") * 12), h = (int) Math.round(v.n0("hold") * 12);
                    if (!(p>0) || !(v.n0("years")>0&&v.n0("years")<=100) || !(v.n0("hold")>0&&v.n0("hold")<=100) || n<=0 || h<=0
                            || v.n0("down")<0||v.n0("down")>100||v.n0("rate")<0||v.n0("growth")<=-100||v.n0("buy")<0||v.n0("buy")>100||v.n0("sell")<0||v.n0("sell")>100) { o.err("Enter valid price, terms, growth and percentages (down payment and costs 0–100%)."); return; }
                    double value = p * Math.pow(1 + v.n0("growth") / 100, h / 12.0), bal = balance(loan, v.n0("rate"), n, Math.min(h, n)), e = pmt(loan, v.n0("rate"), n);
                    double net = value * (1 - v.n0("sell") / 100) - bal, cash = dpay + p * v.n0("buy") / 100 + e * Math.min(h, n);
                    double ann = cash>0&&net>=0 ? (Math.pow(net / cash, 1 / (h / 12.0)) - 1) * 100 : Double.NaN;
                    if(!Double.isFinite(net)||!Double.isFinite(cash)){o.err("Values exceed the model's numeric range.");return;}
                    o.hero("Net equity when you sell", rs(net), "Value " + rs(value));
                    o.row("Loan left", rs(bal)).row("Cash you put in (incl. payments)", rs(cash)).strong("Annualised cash multiple (not IRR)", pct(ann)).note("A simplified annualised ratio, not a dated investment return: repayments are treated as an aggregate cash amount. Rent saved or earned is not counted.");
                });
        c(l, g, "refinance", "Refinance calculator", "Break-even and interest savings")
                .num("bal", "Current balance", "5000000").num("rate", "Current rate %", "12").num("left", "Years left", "15").num("nrate", "New rate %", "9.5").num("nyears", "New term years", "15").num("cost", "Switching costs", "60000")
                .f((v, o) -> {
                    double b = v.n0("bal"); int n1 = (int) Math.round(v.n0("left") * 12), n2 = (int) Math.round(v.n0("nyears") * 12);
                    if (b <= 0 || n1 <= 0 || n2 <= 0) { o.err("Enter balance and terms."); return; }
                    double p1 = pmt(b, v.n0("rate"), n1), p2 = pmt(b, v.n0("nrate"), n2), save = p1 - p2;
                    o.hero("Monthly saving", rs(save), save > 0 ? "Break-even after " + (int) Math.ceil(v.n0("cost") / save) + " months" : "The new loan costs more a month");
                    o.row("Current payment", rs(p1)).row("New payment", rs(p2)).strong("Lifetime saving after costs", rs(p1 * n1 - p2 * n2 - v.n0("cost")));
                });
        c(l, g, "rental", "Rental property calculator", "Cap rate, NOI and cash-on-cash")
                .num("price", "Price", "20000000").num("down", "Down payment %", "30").num("close", "Buying costs", "500000").num("rate", "Loan rate %", "10").num("years", "Loan years", "20")
                .num("rent", "Rent a month", "120000").num("vac", "Vacancy %", "5").num("exp", "Running costs a month (tax, repairs, insurance)", "20000")
                .f((v, o) -> {
                    double p = v.n0("price"), loan = p * (1 - v.n0("down") / 100); int n = (int) Math.round(v.n0("years") * 12);
                    if (p <= 0 || n <= 0) { o.err("Enter the price and loan years."); return; }
                    double noi = v.n0("rent") * 12 * (1 - v.n0("vac") / 100) - v.n0("exp") * 12, debt = pmt(loan, v.n0("rate"), n) * 12, cf = noi - debt, cash = p - loan + v.n0("close");
                    o.hero("Cash flow a month", rs(cf / 12), "Cap rate " + pct(noi / p * 100));
                    o.row("Net operating income (year)", rs(noi)).row("Loan payments (year)", rs(debt)).strong("Cash-on-cash return", pct(cf / cash * 100)).row("1 % rule (rent ≥ 1 % of price)", v.n0("rent") >= p / 100 ? "Passes" : "Fails");
                });
        c(l, g, "apr", "APR calculator", "Real yearly rate including fees")
                .num("loan", "Loan amount", "1000000").num("rate", "Interest % a year", "10").num("years", "Years", "5").num("fees", "Fees paid at the start (service, points, other)", "20000")
                .note("APR is the rate at which the money you actually receive (loan minus fees) is repaid by the same payments.")
                .f((v, o) -> {
                    double p = v.n0("loan"); int n = (int) Math.round(v.n0("years") * 12);
                    if (p <= 0 || n <= 0) { o.err("Enter the loan and years."); return; }
                    double fees = v.n0("fees"), rate = v.n0("rate");
                    if (!Double.isFinite(fees) || fees < 0 || fees >= p || !Double.isFinite(rate) || rate < 0) { o.err("Enter a non-negative rate and fees smaller than the loan."); return; }
                    double e = pmt(p, rate, n), apr = rateFor(p - fees, e, n);
                    if (!Double.isFinite(apr)) { o.err("The implied rate is outside this model’s range."); return; }
                    o.hero("Real APR", pct(apr), "Stated rate " + pct(v.n0("rate")));
                    o.row("Monthly payment", rs(e)).row("Total interest and fees", rs(e * n - p + v.n0("fees")));
                });
        c(l, g, "fha", "FHA loan calculator (USA)", "Upfront and annual MIP")
                .num("price", "Home price ($)", "400000").num("down", "Down payment % (min 3.5)", "3.5").num("rate", "Interest %", "6.5").num("years", "Years", "30").num("tax", "Property tax % a year", "1.1").num("ins", "Insurance a year ($)", "1500")
                .note("FHA: upfront MIP 1.75 % of the base loan, usually added to the loan. Annual MIP for terms over 15 years: 0.55 % if you put down under 5 %, 0.50 % otherwise; 15 years or less: 0.40 % / 0.15 % (loans up to $726,200). HUD Mortgagee Letter 2023-05.")
                .f((v, o) -> {
                    double price = v.n0("price"), base = price * (1 - v.n0("down") / 100); int n = (int) Math.round(v.n0("years") * 12);
                    if (base <= 0 || n <= 0) { o.err("Enter price and years."); return; }
                    if (v.n0("down") < 3.5) { o.err("FHA needs at least 3.5 % down."); return; }
                    double up = base * 0.0175, loan = base + up, ltv = base / price * 100;
                    double mipRate = n > 180 ? (ltv > 95 ? 0.55 : 0.50) : (ltv > 90 ? 0.40 : 0.15);
                    double pi = pmt(loan, v.n0("rate"), n), mip = base * mipRate / 1200, tax = price * v.n0("tax") / 1200, ins = v.n0("ins") / 12;
                    o.hero("Monthly payment", usd(pi + mip + tax + ins), "Loan with upfront MIP " + usd(loan));
                    o.row("Principal and interest", usd(pi)).row("Annual MIP (" + mipRate + " %)", usd(mip) + " a month").row("Upfront MIP (1.75 %)", usd(up)).row("Tax and insurance", usd(tax + ins));
                });
        c(l, g, "va", "VA mortgage calculator (USA)", "No PMI, VA funding fee")
                .num("price", "Home price ($)", "400000").num("down", "Down payment %", "0").choice("use", "VA loan use", 0, "First use", "Later use", "Exempt").num("rate", "Interest %", "6.25").num("years", "Years", "30").num("tax", "Property tax % a year", "1.1").num("ins", "Insurance a year ($)", "1500")
                .note("VA funding fee (purchase, from April 2023): first use 2.15 % with under 5 % down, 1.5 % with 5–9.99 %, 1.25 % with 10 % or more; later use 3.3 % / 1.5 % / 1.25 %. Veterans with a service-connected disability rating are exempt.")
                .f((v, o) -> {
                    double price = v.n0("price"), dpc = v.n0("down"), base = price * (1 - dpc / 100); int n = (int) Math.round(v.n0("years") * 12);
                    if (base <= 0 || n <= 0) { o.err("Enter price and years."); return; }
                    double fee = v.c("use") == 2 ? 0 : dpc >= 10 ? 1.25 : dpc >= 5 ? 1.5 : v.c("use") == 0 ? 2.15 : 3.3;
                    double loan = base * (1 + fee / 100), pi = pmt(loan, v.n0("rate"), n), ti = price * v.n0("tax") / 1200 + v.n0("ins") / 12;
                    o.hero("Monthly payment", usd(pi + ti), "Funding fee " + fee + " % = " + usd(base * fee / 100));
                    o.row("Loan incl. fee", usd(loan)).row("Principal and interest", usd(pi)).row("Tax and insurance", usd(ti)).row("Total interest", usd(pi * n - loan));
                });
        c(l, g, "homeequity", "Home equity loan calculator", "Second mortgage and CLTV")
                .num("value", "Home value", "20000000").num("owed", "Mortgage owed", "8000000").num("cltv", "Lender's limit, % of value (CLTV)", "80").num("want", "Amount you want", "3000000").num("rate", "Interest %", "11").num("years", "Years", "10")
                .f((v, o) -> {
                    double avail = v.n0("value") * v.n0("cltv") / 100 - v.n0("owed"), amt = Math.min(v.n0("want"), Math.max(0, avail)); int n = (int) Math.round(v.n0("years") * 12);
                    if (n <= 0) { o.err("Enter years."); return; }
                    double e = pmt(amt, v.n0("rate"), n);
                    o.hero("Monthly payment", rs(e), "on " + rs(amt));
                    o.row("Most you can borrow", rs(Math.max(0, avail))).row("Combined loan-to-value", pct((v.n0("owed") + amt) / v.n0("value") * 100)).row("Total interest", rs(e * n - amt));
                });
        c(l, g, "heloc", "HELOC calculator", "Draw period and repayment period")
                .num("draw", "Amount drawn", "2000000").num("rate", "Interest %", "11").num("dyears", "Draw period years (interest only)", "5").num("ryears", "Repayment years", "10")
                .f((v, o) -> {
                    double d = v.n0("draw"), io = d * v.n0("rate") / 1200; int n = (int) Math.round(v.n0("ryears") * 12);
                    if (n <= 0) { o.err("Enter the repayment years."); return; }
                    double e = pmt(d, v.n0("rate"), n);
                    o.hero("Payment while drawing", rs(io), "then " + rs(e) + " a month");
                    o.row("Interest in draw period", rs(io * v.n0("dyears") * 12)).row("Interest in repayment", rs(e * n - d)).strong("Total interest", rs(io * v.n0("dyears") * 12 + e * n - d));
                });
        c(l, g, "downpay", "Down payment calculator", "Cash needed, or the price you can reach")
                .choice("mode", "", 0, "Cash for a price", "Price from my cash").num("price", "Home price", "15000000").num("cash", "Cash on hand", "4000000").num("down", "Down payment %", "20").num("close", "Closing / buying costs %", "3")
                .f((v, o) -> {
                    double d = v.n0("down") / 100, cl = v.n0("close") / 100;
                    if (v.c("mode") == 0) { double p = v.n0("price"); o.hero("Cash needed", rs(p * (d + cl)), "Down " + rs(p * d) + " + costs " + rs(p * cl)).row("Loan", rs(p * (1 - d))); }
                    else { double p = (d + cl) > 0 ? v.n0("cash") / (d + cl) : Double.NaN; o.hero("Highest price", rs(p), "with " + pct(d * 100) + " down").row("Loan", rs(p * (1 - d))); }
                });
        c(l, g, "rentvsbuy", "Rent vs buy calculator", "Net cost of each over your stay")
                .num("price", "Home price", "15000000").num("down", "Down payment %", "20").num("rate", "Loan rate %", "10").num("years", "Loan years", "20").num("stay", "Years you'll stay", "8")
                .num("rent", "Rent now, a month", "35000").num("rentup", "Rent rise % a year", "5").num("grow", "Home price rise % a year", "5").num("inv", "Return on invested savings %", "7").num("own", "Ownership costs % of price a year", "1")
                .note("Buying: down payment, payments and upkeep, minus what you keep on selling (price less 3 % selling costs, less loan left). Renting: rent paid, minus what the down payment would have earned invested.")
                .f((v, o) -> {
                    double p = v.n0("price"), dp = p * v.n0("down") / 100, loan = p - dp; int n = (int) Math.round(v.n0("years") * 12), s = (int) Math.round(v.n0("stay") * 12);
                    if (!(v.n0("years") > 0 && v.n0("years") <= 100 && v.n0("stay") > 0 && v.n0("stay") <= 100) || n <= 0 || s <= 0) { o.err("Enter a loan term and stay of 1 month to 100 years."); return; }
                    double e = pmt(loan, v.n0("rate"), n), paid = e * Math.min(s, n), sale = p * Math.pow(1 + v.n0("grow") / 100, s / 12.0) * 0.97 - balance(loan, v.n0("rate"), n, Math.min(s, n));
                    double buy = dp + paid + p * v.n0("own") / 100 * s / 12.0 - sale;
                    double rent = 0, r = v.n0("rent"); for (int m = 0; m < s; m++) { rent += r; if (m % 12 == 11) r *= 1 + v.n0("rentup") / 100; }
                    double lost = dp * (Math.pow(1 + v.n0("inv") / 100, s / 12.0) - 1), rentCost = rent - lost;
                    o.hero(buy < rentCost ? "Buying costs less" : "Renting costs less", rs(Math.abs(rentCost - buy)), "over " + n2(s / 12.0) + " years");
                    o.row("Net cost of buying", rs(buy)).row("Net cost of renting", rs(rentCost)).row("Home value then (after selling costs)", rs(sale + balance(loan, v.n0("rate"), n, Math.min(s, n))));
                });

        g = "Auto";
        c(l, g, "autoloan", "Auto loan calculator", "Car payment with trade-in, tax and fees")
                .num("price", "Vehicle price", "4500000").num("incent", "Discount / incentives", "0").num("down", "Down payment", "1000000").num("trade", "Trade-in value", "0").num("owed", "Owed on trade-in", "0")
                .num("tax", "Sales tax % (on price less trade-in)", "0").num("fees", "Registration and other fees", "25000").num("rate", "Interest %", "12").num("months", "Months", "60")
                .note("Leave tax at 0 if it is already part of your quoted price. Separate tax treatment, charges and lending limits depend on the vehicle, quote and lender.")
                .f((v, o) -> {
                    double base = v.n0("price") - v.n0("incent"), amt = base - v.n0("down") - (v.n0("trade") - v.n0("owed")) + Math.max(0, base - v.n0("trade")) * v.n0("tax") / 100 + v.n0("fees"); int n = (int) Math.round(v.n0("months"));
                    if (amt <= 0 || n <= 0 || n > Money.MAX_MONTHS) { o.err("Nothing to borrow, or check the months."); return; }
                    double e = pmt(amt, v.n0("rate"), n);
                    o.hero("Monthly payment", rs(e), "for " + n + " months");
                    o.row("Amount financed", rs(amt)).row("Total interest", rs(e * n - amt)).row("Loan payments plus cash down", rs(e * n + v.n0("down")));
                });
        c(l, g, "cashback", "Cash back or low interest", "Dealer rebate vs a low-rate offer")
                .num("price", "Price", "3000000").num("down", "Down payment", "500000").num("rebate", "Cash back / rebate", "150000").num("bank", "Bank rate % (with rebate)", "11").num("dealer", "Dealer's low rate %", "6").num("months", "Months", "60")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("months")); if (n <= 0) { o.err("Enter months."); return; }
                    double a = Math.max(0, v.n0("price") - v.n0("rebate") - v.n0("down")), b = Math.max(0, v.n0("price") - v.n0("down"));
                    double ta = pmt(a, v.n0("bank"), n) * n, tb = pmt(b, v.n0("dealer"), n) * n;
                    o.hero(ta < tb ? "Take the cash back" : "Take the low rate", rs(Math.abs(ta - tb)), "saved over the loan");
                    o.row("Cash back: payment", rs(pmt(a, v.n0("bank"), n))).row("Cash back: total paid", rs(ta)).row("Low rate: payment", rs(pmt(b, v.n0("dealer"), n))).row("Low rate: total paid", rs(tb));
                });
        c(l, g, "autolease", "Auto lease calculator", "Residual value and money factor")
                .num("price", "Agreed price (cap cost)", "40000").num("down", "Down payment", "3000").num("resid", "Residual value %", "55").num("apr", "Interest % (money factor = APR ÷ 2400)", "6").num("months", "Months", "36").num("tax", "Sales tax %", "7")
                .f((v, o) -> {
                    double cap = v.n0("price") - v.n0("down"), res = v.n0("price") * v.n0("resid") / 100, mf = v.n0("apr") / 2400; int n = (int) Math.round(v.n0("months"));
                    if (n <= 0) { o.err("Enter months."); return; }
                    double dep = (cap - res) / n, fin = (cap + res) * mf, base = dep + fin, tot = base * (1 + v.n0("tax") / 100);
                    o.hero("Monthly lease payment", n2(tot), "Money factor " + g(mf));
                    o.row("Depreciation part", n2(dep)).row("Finance part", n2(fin)).row("Tax", n2(tot - base)).row("Total lease cost", n2(tot * n + v.n0("down")));
                });

        g = "Investment";
        c(l, g, "interestgrowth", "Interest calculator", "Growth with deposits, tax and inflation")
                .num("start", "Starting amount", "100000").num("monthly", "Added every month", "5000").num("rate", "Interest % a year", "8").num("years", "Years", "10")
                .choice("comp", "Compounding", 3, "Yearly", "Half-yearly", "Quarterly", "Monthly", "Daily").num("tax", "Tax on interest %", "6").num("infl", "Inflation % a year", "5")
                .f((v, o) -> {
                    int[] per = {1, 2, 4, 12, 365}; double y = v.n0("years"); if (y <= 0 || y > 100) { o.err("Enter 1 to 100 years."); return; }
                    double r = v.n0("rate") * (1 - v.n0("tax") / 100) / 100, eff = Math.pow(1 + r / per[v.c("comp")], per[v.c("comp")]) - 1, mr = Math.pow(1 + eff, 1 / 12.0) - 1;
                    double end = fv(v.n0("start"), v.n0("monthly"), mr, y * 12, false), put = v.n0("start") + v.n0("monthly") * y * 12;
                    o.hero("Balance after tax", rs(end), "In today's money " + rs(end / Math.pow(1 + v.n0("infl") / 100, y)));
                    o.row("You put in", rs(put)).row("Interest after tax", rs(end - put)).row("Effective yearly rate after tax", pct(eff * 100));
                });
        c(l, g, "investment", "Investment calculator", "Solve for amount, return, deposit, years or start")
                .choice("solve", "Find", 0, "End amount", "Return %", "Monthly deposit", "Years", "Start amount")
                .num("start", "Start amount", "100000").num("monthly", "Monthly deposit", "10000").num("rate", "Return % a year", "10").num("years", "Years", "10").num("target", "Target amount", "3000000")
                .f((v, o) -> {
                    double s = v.n0("start"), m = v.n0("monthly"), r = v.n0("rate") / 1200, n = v.n0("years") * 12, t = v.n0("target");
                    switch (v.c("solve")) {
                        case 0: o.hero("End amount", rs(fv(s, m, r, n, false)), "after " + g(n / 12) + " years"); break;
                        case 1: { double lo = -0.99, hi = 1; for (int i = 0; i < 200; i++) { double mid = (lo + hi) / 2; if (fv(s, m, mid / 12, n, false) < t) lo = mid; else hi = mid; } o.hero("Return needed", pct(lo * 100) + " a year", "to reach " + rs(t)); break; }
                        case 2: { double f = Math.pow(1 + r, n); double need = r == 0 ? (t - s) / n : (t - s * f) * r / (f - 1); o.hero("Monthly deposit needed", rs(Math.max(0, need)), "to reach " + rs(t)); break; }
                        case 3: { int k = 0; while (fv(s, m, r, k, false) < t && k < 12000) k++; o.hero("Time needed", k >= 12000 ? "over 1,000 years" : years(k), "to reach " + rs(t)); break; }
                        default: { double f = Math.pow(1 + r, n); double fm = r == 0 ? m * n : m * (f - 1) / r; o.hero("Start amount needed", rs(Math.max(0, (t - fm) / f)), "to reach " + rs(t)); }
                    }
                });
        c(l, g, "tvm", "Finance calculator (TVM)", "Solve FV, PV, payment, periods or rate")
                .choice("solve", "Find", 0, "FV", "PV", "PMT", "N", "I/Y").num("n", "Periods (N)", "120").num("iy", "Rate per year % (I/Y)", "8").num("pv", "Present value (PV, money in is −)", "-100000").num("pmt", "Payment each period (PMT)", "-2000").num("fv", "Future value (FV)", "0")
                .choice("ppy", "Periods per year", 1, "1", "12", "4", "52").choice("when", "Payments at", 0, "End", "Start")
                .note("Uses the usual sign convention of financial calculators: money you pay out is negative, money you receive is positive.")
                .f((v, o) -> {
                    int[] ppy = {1, 12, 4, 52}; double n = v.n0("n"), i = v.n0("iy") / 100 / ppy[v.c("ppy")], pv = v.n0("pv"), pm = v.n0("pmt"), f = v.n0("fv"); double b = v.c("when") == 1 ? 1 + i : 1;
                    java.util.function.DoubleUnaryOperator fvOf = rate -> rate == 0 ? -(pv + pm * n) : -(pv * Math.pow(1 + rate, n) + pm * (v.c("when") == 1 ? 1 + rate : 1) * (Math.pow(1 + rate, n) - 1) / rate);
                    switch (v.c("solve")) {
                        case 0: o.hero("FV", n2(fvOf.applyAsDouble(i)), ""); break;
                        case 1: o.hero("PV", n2(i == 0 ? -(f + pm * n) : -(f + pm * b * (Math.pow(1 + i, n) - 1) / i) / Math.pow(1 + i, n)), ""); break;
                        case 2: o.hero("PMT", n2(i == 0 ? -(f + pv) / n : -(f + pv * Math.pow(1 + i, n)) * i / (b * (Math.pow(1 + i, n) - 1))), "per period"); break;
                        case 3: {
                            double k = i == 0 ? -(f + pv) / pm : Math.log((pm * b / i - f) / (pm * b / i + pv)) / Math.log(1 + i);
                            o.hero("N", g(k), "periods"); break;
                        }
                        default: {
                            double lo = -0.99, hi = 1; java.util.function.DoubleUnaryOperator err = r -> fvOf.applyAsDouble(r) - f;
                            if (err.applyAsDouble(lo) * err.applyAsDouble(hi) > 0) { o.err("No rate solves these values; check the signs."); return; }
                            for (int k = 0; k < 300; k++) { double mid = (lo + hi) / 2; if (err.applyAsDouble(lo) * err.applyAsDouble(mid) <= 0) hi = mid; else lo = mid; }
                            o.hero("I/Y", pct(lo * ppy[v.c("ppy")] * 100) + " a year", pct(lo * 100) + " per period");
                        }
                    }
                });
        c(l, g, "compound", "Compound interest calculator", "APY, effective rate and compounding").link("interest");
        c(l, g, "ratesolver", "Interest rate calculator", "Find the rate from the loan and payment")
                .num("loan", "Loan amount", "500000").num("pay", "Monthly payment", "11000").num("months", "Months", "60")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("months")); if (v.n0("loan") <= 0 || n <= 0) { o.err("Enter the loan and months."); return; }
                    if (v.n0("pay") * n < v.n0("loan")) { o.err("Those payments don't even repay the loan."); return; }
                    double r = rateFor(v.n0("loan"), v.n0("pay"), n);
                    if (!Double.isFinite(r)) { o.err("The implied rate is outside this model’s range."); return; }
                    o.hero("Interest rate", pct(r) + " a year", "Effective " + pct(Money.effective(r, 12)));
                    o.row("Total interest", rs(v.n0("pay") * n - v.n0("loan")));
                });
        c(l, g, "simple", "Simple interest calculator", "Principal, rate and time").link("interest");
        c(l, g, "roi", "ROI calculator", "Return on investment")
                .num("cost", "Amount invested", "100000").num("back", "Amount returned", "150000").num("years", "Years held", "3")
                .f((v, o) -> {
                    double c = v.n0("cost"); if (c <= 0) { o.err("Enter the amount invested."); return; }
                    double roi = (v.n0("back") - c) / c * 100;
                    o.hero("ROI", pct(roi), "Gain " + rs(v.n0("back") - c));
                    if (v.n0("years") > 0) o.row("Per year (annualised)", pct((Math.pow(v.n0("back") / c, 1 / v.n0("years")) - 1) * 100));
                });
        c(l, g, "savingsacct", "Savings calculator", "Recurring savings growth").link("savings");
        c(l, g, "cd", "CD / fixed deposit calculator", "Maturity value and APY")
                .num("dep", "Deposit", "500000").num("rate", "Interest % a year", "7").num("months", "Months", "24").choice("comp", "Compounding", 2, "Yearly", "Half-yearly", "Quarterly", "Monthly", "Daily").num("tax", "Tax on interest %", "6")
                .note("For Nepali fixed deposits with TDS applied each quarter, use the Fixed deposit tool.")
                .f((v, o) -> {
                    int[] per = {1, 2, 4, 12, 365}; double y = v.n0("months") / 12, r = v.n0("rate") / 100, k = per[v.c("comp")];
                    if (y <= 0) { o.err("Enter months."); return; }
                    double m = v.n0("dep") * Math.pow(1 + r / k, k * y), in = m - v.n0("dep"), net = v.n0("dep") + in * (1 - v.n0("tax") / 100);
                    o.hero("At maturity after tax", rs(net), "APY " + pct(Money.effective(v.n0("rate"), (int) k)));
                    o.row("Interest before tax", rs(in)).row("Tax", rs(in * v.n0("tax") / 100));
                });
        c(l, g, "bond", "Bond calculator", "Price, yield and duration")
                .num("face", "Face value", "1000").num("coupon", "Coupon % a year", "8").num("ytm", "Yield to maturity %", "9").num("years", "Years to maturity", "5").choice("freq", "Coupons a year", 1, "1", "2", "4", "12")
                .f((v, o) -> {
                    int[] fq = {1, 2, 4, 12}; int f = fq[v.c("freq")]; int n = (int) Math.round(v.n0("years") * f); double c = v.n0("face") * v.n0("coupon") / 100 / f, y = v.n0("ytm") / 100 / f;
                    if (!(v.n0("years") > 0 && v.n0("years") <= 100 && v.n0("face") > 0 && v.n0("coupon") >= 0 && y > -1) || n <= 0) { o.err("Enter a maturity up to 100 years, a positive face value, a non-negative coupon and a discount factor above zero."); return; }
                    double price = 0, dur = 0;
                    for (int t = 1; t <= n; t++) { double cf = c + (t == n ? v.n0("face") : 0), pv = cf / Math.pow(1 + y, t); price += pv; dur += t * pv; }
                    double mac = dur / price / f;
                    o.hero("Price", n2(price), price > v.n0("face") ? "at a premium" : price < v.n0("face") ? "at a discount" : "at par");
                    o.row("Macaulay duration", g(mac) + " years").row("Modified duration", g(mac / (1 + y))).row("Current yield", pct(c * f / price * 100));
                });
        c(l, g, "mutualfund", "Mutual fund calculator", "Effect of the expense ratio and entry load")
                .num("start", "Starting amount", "100000").num("monthly", "Monthly SIP", "5000").num("ret", "Return % a year before costs", "11").num("er", "Expense ratio % a year", "1.5").num("load", "Entry load %", "0").num("years", "Years", "15")
                .f((v, o) -> {
                    double n = v.n0("years") * 12, ld = 1 - v.n0("load") / 100; if (n <= 0) { o.err("Enter years."); return; }
                    double gross = fv(v.n0("start"), v.n0("monthly"), v.n0("ret") / 1200, n, true), net = fv(v.n0("start") * ld, v.n0("monthly") * ld, (v.n0("ret") - v.n0("er")) / 1200, n, true);
                    o.hero("Value after costs", rs(net), "Costs took " + rs(gross - net));
                    o.row("Without any costs", rs(gross)).row("You put in", rs(v.n0("start") + v.n0("monthly") * n));
                });
        c(l, g, "avgreturn", "Average return calculator", "CAGR vs arithmetic mean")
                .list("r", "Yearly returns %, separated by commas", "12, -8, 20, 5, 15")
                .f((v, o) -> {
                    double[] r = nums(v.s("r")); if (r.length == 0) { o.err("Enter the yearly returns."); return; }
                    double s = 0, gr = 1; for (double x : r) { s += x; gr *= 1 + x / 100; }
                    o.hero("Compound annual growth (CAGR)", pct((Math.pow(gr, 1.0 / r.length) - 1) * 100), "over " + r.length + " years");
                    o.row("Arithmetic average", pct(s / r.length)).row("Total growth", pct((gr - 1) * 100));
                });
        c(l, g, "irr", "IRR calculator", "Internal rate of return and NPV")
                .list("cf", "Cash flows by year, starting now (outflows negative)", "-1000000, 200000, 300000, 400000, 400000").num("rate", "Discount rate for NPV %", "10")
                .f((v, o) -> {
                    double[] cf = nums(v.s("cf")); if (cf.length < 2) { o.err("Enter at least two cash flows."); return; }
                    double rate = v.n0("rate");
                    if (!Double.isFinite(rate) || rate <= -100) { o.err("Enter a finite discount rate above −100 %."); return; }
                    for (double value : cf) if (!Double.isFinite(value)) { o.err("Enter finite cash flows."); return; }
                    double net = npv(cf, rate);
                    if (!Double.isFinite(net)) { o.err("The NPV exceeds the numeric range."); return; }
                    int changes = cashFlowSignChanges(cf);
                    double irr = irr(cf);
                    String label = changes > 1 ? "Not unique or not found" : changes == 0 ? "No sign change" : Double.isNaN(irr) ? "Outside search range" : pct(irr);
                    o.hero("IRR", label, "NPV at " + g(rate) + " %: " + rs(net));
                    if (changes > 1) o.row("IRR not calculated", "Several changes of cash-flow sign may produce multiple IRRs; compare net present value instead.");
                    if (changes == 1 && Double.isNaN(irr)) o.row("Search range", "−99.99 % to 10,000 %.");
                });
        c(l, g, "payback", "Payback period calculator", "Simple and discounted payback")
                .num("cost", "Initial investment", "1000000").list("cf", "Cash inflows by year", "250000, 300000, 350000, 400000").num("rate", "Discount rate %", "10")
                .f((v, o) -> {
                    double[] cf = nums(v.s("cf")); double left = v.n0("cost"), dl = left; double sp = -1, dpb = -1;
                    for (int t = 0; t < cf.length; t++) {
                        if (sp < 0) { if (cf[t] >= left) sp = t + left / cf[t]; else left -= cf[t]; }
                        double d = cf[t] / Math.pow(1 + v.n0("rate") / 100, t + 1);
                        if (dpb < 0) { if (d >= dl) dpb = t + dl / d; else dl -= d; }
                    }
                    o.hero("Simple payback", sp < 0 ? "not within these years" : g(sp) + " years", "");
                    o.row("Discounted payback", dpb < 0 ? "not within these years" : g(dpb) + " years");
                });
        c(l, g, "pv", "Present value calculator", "Value today of future money")
                .num("fv", "Future amount", "1000000").num("rate", "Discount rate % a year", "8").num("years", "Years", "10").num("pmt", "Plus a payment each year", "0")
                .f((v, o) -> {
                    double r = v.n0("rate") / 100, n = v.n0("years"), f = Math.pow(1 + r, n);
                    double pv = v.n0("fv") / f + (r == 0 ? v.n0("pmt") * n : v.n0("pmt") * (1 - 1 / f) / r);
                    o.hero("Present value", rs(pv), "");
                });
        c(l, g, "fv", "Future value calculator", "Value later of money now")
                .num("pv", "Amount now", "100000").num("rate", "Rate % a period", "8").num("n", "Periods", "10").num("pmt", "Deposit each period", "0").choice("when", "Deposits at", 0, "End", "Start")
                .f((v, o) -> o.hero("Future value", rs(fv(v.n0("pv"), v.n0("pmt"), v.n0("rate") / 100, v.n0("n"), v.c("when") == 1)), ""));

        g = "Retirement";
        c(l, g, "retire", "Retirement calculator", "Savings and withdrawal planner")
                .num("age", "Age now", "30").num("rage", "Retirement age", "60").num("life", "Plan until age", "85").num("saved", "Saved now", "500000").num("monthly", "Saving each month", "15000")
                .num("ret", "Return % a year", "8").num("infl", "Inflation %", "6").num("need", "Income you want a month (today's money)", "50000")
                .note("Your income need grows with inflation; savings earn the return before and after retiring. Nepal's SSF, CIT and EPF balances count as savings.")
                .f((v, o) -> {
                    int n = (int) Math.round((v.n0("rage") - v.n0("age")) * 12), m2 = (int) Math.round((v.n0("life") - v.n0("rage")) * 12);
                    if (!(v.n0("age") >= 0 && v.n0("rage") > v.n0("age") && v.n0("life") > v.n0("rage") && v.n0("life") <= 120) || n <= 0 || m2 <= 0) { o.err("Use increasing ages from 0 to 120."); return; }
                    double r = v.n0("ret") / 1200, nest = fv(v.n0("saved"), v.n0("monthly"), r, n, false);
                    double need0 = v.n0("need") * Math.pow(1 + v.n0("infl") / 100, n / 12.0), g2 = Math.pow(1 + v.n0("infl") / 100, 1 / 12.0) - 1;
                    double req = 0; for (int k = 0; k < m2; k++) req += need0 * Math.pow(1 + g2, k) / Math.pow(1 + r, k);
                    double bal = nest; int last = 0;
                    // Match the present-value calculation: withdrawals at the start of each retirement month.
                    for (int k = 0; k < m2; k++) {
                        double withdrawal = need0 * Math.pow(1 + g2, k);
                        if (bal < withdrawal) break;
                        bal = (bal - withdrawal) * (1 + r);
                        last = k + 1;
                    }
                    o.hero(nest >= req ? "On track" : "Short by", rs(Math.abs(nest - req)), "at retirement");
                    o.row("You will have", rs(nest)).row("You need", rs(req)).row("First month's income needed", rs(need0)).row("Money lasts", nest >= req ? "the whole plan" : "about " + years(last));
                });
        c(l, g, "k401", "401(k) calculator (USA)", "Employer match and growth")
                .num("salary", "Salary ($ a year)", "70000").num("pct", "You contribute %", "8").num("match", "Employer matches % of your contribution", "50").num("upto", "…up to % of salary", "6")
                .num("bal", "Balance now ($)", "10000").num("raise", "Salary rise % a year", "3").num("ret", "Return %", "7").num("years", "Years", "30").num("limit", "Your yearly limit ($, 2026: 24,500)", "24500")
                .f((v, o) -> {
                    double s = v.n0("salary"), b = v.n0("bal"), yours = 0, emp = 0; int y = (int) Math.round(v.n0("years")); if (!(v.n0("years") >= 1 && v.n0("years") <= 100 && v.n0("years") == y)) { o.err("Enter a whole number from 1 to 100 years."); return; }
                    for (int k = 0; k < y; k++) {
                        double c = Math.min(s * v.n0("pct") / 100, v.n0("limit")), mt = Math.min(c, s * v.n0("upto") / 100) * v.n0("match") / 100;
                        b = b * (1 + v.n0("ret") / 100) + c + mt; yours += c; emp += mt; s *= 1 + v.n0("raise") / 100;
                    }
                    o.hero("Balance at the end", usd(b), "after " + y + " years");
                    o.row("You put in", usd(yours)).row("Employer put in", usd(emp)).row("Growth", usd(b - v.n0("bal") - yours - emp));
                });
        c(l, g, "pension", "Pension calculator", "Defined-benefit pension vs lump sum")
                .num("years", "Years of service", "25").num("salary", "Final yearly salary", "1200000").num("mult", "Multiplier % per year of service", "2").num("lump", "Lump sum offered instead", "8000000").num("disc", "Discount rate %", "7").num("payyears", "Years you expect to draw it", "25")
                .f((v, o) -> {
                    double p = v.n0("years") * v.n0("salary") * v.n0("mult") / 100, r = v.n0("disc") / 100, n = v.n0("payyears");
                    double pv = r == 0 ? p * n : p * (1 - Math.pow(1 + r, -n)) / r;
                    o.hero("Pension a year", rs(p), rs(p / 12) + " a month");
                    o.row("Value today of the pension", rs(pv)).strong(pv > v.n0("lump") ? "The pension is worth more by" : "The lump sum is worth more by", rs(Math.abs(pv - v.n0("lump"))));
                });
        c(l, g, "socialsec", "Social Security calculator (USA)", "Claiming age 62 to 70")
                .num("pia", "Benefit at full retirement age ($ a month)", "2000").num("fra", "Full retirement age", "67").num("live", "Compare totals to age", "85")
                .note("Before full retirement age the benefit falls 5/9 % a month for the first 36 months and 5/12 % for each further month; after it, it rises 2/3 % a month (8 % a year) until 70. Your own PIA is on your SSA statement.")
                .f((v, o) -> {
                    double pia = v.n0("pia"), fra = v.n0("fra"); double best = 0; int bestAge = 62;
                    for (int age = 62; age <= 70; age++) {
                        double mths = (age - fra) * 12, f = mths >= 0 ? 1 + mths * 2.0 / 300 : 1 - Math.min(36, -mths) * 5.0 / 900 - Math.max(0, -mths - 36) * 5.0 / 1200;
                        double b = pia * f, tot = b * 12 * Math.max(0, v.n0("live") - age);
                        if (tot > best) { best = tot; bestAge = age; }
                        o.row("Claim at " + age, usd(b) + " a month\n" + usd(tot) + " by age " + i(v.n0("live")));
                    }
                    o.hero("Most by age " + i(v.n0("live")), "Claim at " + bestAge, usd(best) + " in total");
                });
        c(l, g, "annuity", "Annuity calculator", "Growth of a deferred annuity")
                .num("start", "Starting amount", "500000").num("add", "Added each year", "60000").num("rate", "Rate %", "7").num("years", "Years", "20").choice("when", "Additions at", 0, "Year end", "Year start")
                .f((v, o) -> { double b = fv(v.n0("start"), v.n0("add"), v.n0("rate") / 100, v.n0("years"), v.c("when") == 1); o.hero("Value", rs(b), "You put in " + rs(v.n0("start") + v.n0("add") * v.n0("years"))); });
        c(l, g, "annuitypay", "Annuity payout calculator", "Fixed term or fixed payout")
                .choice("mode", "", 0, "Payment for a term", "How long it lasts").num("bal", "Balance", "5000000").num("rate", "Return %", "7").num("years", "Years", "20").num("pay", "Payment a month", "40000")
                .f((v, o) -> {
                    if (v.c("mode") == 0) { int n = (int) Math.round(v.n0("years") * 12); if (n <= 0) { o.err("Enter years."); return; } o.hero("Monthly payout", rs(pmt(v.n0("bal"), v.n0("rate"), n)), "for " + years(n)); }
                    else { int m = monthsToPay(v.n0("bal"), v.n0("rate"), v.n0("pay")); o.hero("The money lasts", m < 0 ? "for ever (the return covers it)" : years(m), ""); }
                });
        c(l, g, "roth", "Roth IRA calculator (USA)", "Tax-free growth vs a taxable account")
                .num("yearly", "Contribution a year ($, 2026 limit 7,500)", "7500").num("years", "Years", "30").num("ret", "Return %", "7").num("tax", "Tax rate on a taxable account's gains %", "22")
                .f((v, o) -> {
                    double n = v.n0("years"), r = v.n0("ret") / 100, roth = fv(0, v.n0("yearly"), r, n, true), tx = fv(0, v.n0("yearly"), r * (1 - v.n0("tax") / 100), n, true);
                    o.hero("Roth IRA at the end", usd(roth), "tax-free");
                    o.row("Same in a taxable account", usd(tx)).strong("Tax saved", usd(roth - tx));
                });
        c(l, g, "ira", "IRA calculator (USA)", "Traditional vs Roth")
                .num("yearly", "Contribution a year ($)", "7500").num("years", "Years", "30").num("ret", "Return %", "7").num("now", "Tax rate now %", "22").num("later", "Tax rate in retirement %", "12")
                .f((v, o) -> {
                    double n = v.n0("years"), r = v.n0("ret") / 100, trad = fv(0, v.n0("yearly"), r, n, true) * (1 - v.n0("later") / 100);
                    double roth = fv(0, v.n0("yearly") * (1 - v.n0("now") / 100), r, n, true);
                    o.hero(trad > roth ? "Traditional IRA wins" : "Roth IRA wins", usd(Math.abs(trad - roth)), "more after tax");
                    o.row("Traditional, after tax", usd(trad)).row("Roth (same pre-tax money)", usd(roth));
                });
        c(l, g, "rmd", "RMD calculator (USA)", "Required minimum distribution")
                .num("bal", "Balance on 31 Dec last year ($)", "500000").num("age", "Your age this year", "75")
                .note("IRS Uniform Lifetime Table (from 2022). RMDs start at 73 for people born 1951–1959.")
                .f((v, o) -> {
                    double[] t = {27.4, 26.5, 25.5, 24.6, 23.7, 22.9, 22.0, 21.1, 20.2, 19.4, 18.5, 17.7, 16.8, 16.0, 15.2, 14.4, 13.7, 12.9, 12.2, 11.5, 10.8, 10.1, 9.5, 8.9, 8.4, 7.8, 7.3, 6.8, 6.4, 6.0, 5.6, 5.2, 4.9, 4.6, 4.3, 4.1, 3.9, 3.7, 3.5, 3.4, 3.3, 3.1, 3.0, 2.9, 2.8, 2.7, 2.5, 2.3, 2.0};
                    int a = (int) Math.round(v.n0("age")); if (a < 72) { o.err("RMDs start at 73 (72 in the table)."); return; }
                    double d = t[Math.min(t.length - 1, a - 72)];
                    o.hero("Required this year", usd(v.n0("bal") / d), "Divisor " + d);
                });

        g = "Tax and salary";
        c(l, g, "nptax", "Income tax calculator (Nepal)", "FY 2083/84, SSF and deductions").link("salary");
        c(l, g, "ustax", "US federal income tax", "2026 brackets and standard deduction")
                .num("income", "Income ($)", "85000").choice("status", "Filing", 0, "Single", "Married jointly").num("ded", "Itemised deductions ($, 0 = standard)", "0")
                .note("IRS Rev. Proc. 2025-32 (tax year 2026): standard deduction $16,100 single, $32,200 married filing jointly; brackets 10–37 %. Credits and state tax not included.")
                .f((v, o) -> {
                    int st = v.c("status"); double ded = Math.max(US_STD[st], v.n0("ded")), ti = Math.max(0, v.n0("income") - ded), t = usTax(ti, st);
                    o.hero("Federal tax", usd(t), "Effective " + pct(v.n0("income") > 0 ? t / v.n0("income") * 100 : 0));
                    o.row("Deduction", usd(ded)).row("Taxable income", usd(ti));
                });
        c(l, g, "salaryconv", "Salary calculator", "Hourly, daily, weekly, monthly and yearly pay")
                .num("amt", "Pay", "50000").choice("per", "per", 2, "Hour", "Day", "Month", "Year").num("hours", "Hours a day", "8").num("days", "Days a week", "6").num("off", "Unpaid days off a year", "0")
                .f((v, o) -> {
                    double hd = v.n0("hours"), dw = v.n0("days"), off = v.n0("off"), daysYr = dw * 52 - off;
                    if (!(hd > 0 && hd <= 24 && dw > 0 && dw <= 7 && off >= 0 && daysYr > 0)) { o.err("Enter 1–7 workdays per week, up to 24 hours per day and fewer unpaid days than total workdays."); return; }
                    double year = v.c("per") == 0 ? v.n0("amt") * hd * daysYr : v.c("per") == 1 ? v.n0("amt") * daysYr : v.c("per") == 2 ? v.n0("amt") * 12 : v.n0("amt");
                    o.hero("A year", rs(year), "");
                    o.row("A month", rs(year / 12)).row("A week", rs(year / 52)).row("A day", rs(year / daysYr)).row("An hour", rs(year / daysYr / hd));
                });
        c(l, g, "marriagetax", "Marriage tax calculator (USA)", "Bonus or penalty of filing jointly")
                .num("a", "Spouse 1 income ($)", "90000").num("b", "Spouse 2 income ($)", "40000")
                .f((v, o) -> {
                    double s = usTax(Math.max(0, v.n0("a") - US_STD[0]), 0) + usTax(Math.max(0, v.n0("b") - US_STD[0]), 0), j = usTax(Math.max(0, v.n0("a") + v.n0("b") - US_STD[1]), 1);
                    o.hero(j <= s ? "Marriage bonus" : "Marriage penalty", usd(Math.abs(s - j)), "");
                    o.row("Two single returns", usd(s)).row("Married filing jointly", usd(j));
                });
        c(l, g, "estatetax", "Estate tax calculator (USA)", "Federal exemption and 40 % tax")
                .num("estate", "Estate value ($)", "20000000").num("debts", "Debts, costs and gifts to spouse/charity ($)", "1000000").num("ex", "Exemption ($, 2026: 15,000,000)", "15000000")
                .f((v, o) -> { double t = Math.max(0, v.n0("estate") - v.n0("debts") - v.n0("ex")) * 0.40; o.hero("Federal estate tax", usd(t), "40 % above the exemption"); });
        c(l, g, "paycheck", "Take-home paycheck (USA)", "Federal, FICA, state and 401(k)")
                .num("salary", "Salary ($ a year)", "75000").choice("per", "Paid", 1, "Weekly", "Every 2 weeks", "Twice a month", "Monthly").choice("status", "Filing", 0, "Single", "Married jointly").num("state", "State income tax %", "5").num("k", "401(k) %", "5")
                .note("Social Security 6.2 % up to $184,500 (2026), Medicare 1.45 % plus 0.9 % above $200,000 ($250,000 jointly).")
                .f((v, o) -> {
                    int[] per = {52, 26, 24, 12}; int st = v.c("status"); double s = v.n0("salary"), k = s * v.n0("k") / 100;
                    double fed = usTax(Math.max(0, s - k - US_STD[st]), st), ss = Math.min(s, 184_500) * 0.062, med = s * 0.0145 + Math.max(0, s - (st == 0 ? 200_000 : 250_000)) * 0.009, state = (s - k) * v.n0("state") / 100;
                    double net = s - k - fed - ss - med - state, p = per[v.c("per")];
                    o.hero("Take-home per paycheck", usd(net / p), usd(net) + " a year");
                    o.row("Federal tax", usd(fed / p)).row("Social Security", usd(ss / p)).row("Medicare", usd(med / p)).row("State tax", usd(state / p)).row("401(k)", usd(k / p));
                });

        g = "Loans, debt and business";
        c(l, g, "emi2", "Loan / EMI calculator", "EMI, schedule and flat rate").link("emi");
        c(l, g, "payment", "Payment calculator", "Fixed term, or time to pay with a fixed payment")
                .choice("mode", "", 0, "Fixed term", "Fixed payment").num("loan", "Loan", "1000000").num("rate", "Interest %", "12").num("months", "Months", "48").num("pay", "Monthly payment", "30000")
                .f((v, o) -> {
                    if (v.c("mode") == 0) { int n = (int) Math.round(v.n0("months")); if (n <= 0 || n > Money.MAX_MONTHS) { o.err("Enter months."); return; } double e = pmt(v.n0("loan"), v.n0("rate"), n); o.hero("Monthly payment", rs(e), "Total interest " + rs(e * n - v.n0("loan"))); }
                    else { int m = monthsToPay(v.n0("loan"), v.n0("rate"), v.n0("pay")); o.hero("Paid off in", years(m), m > 0 ? "Total interest " + rs(interestToPay(v.n0("loan"), v.n0("rate"), v.n0("pay"))) : ""); }
                });
        c(l, g, "inflation", "Inflation calculator", "Future cost and buying power")
                .num("amt", "Amount", "100000").num("rate", "Inflation % a year", "5").num("years", "Years", "10")
                .note("Nepal Rastra Bank publishes the consumer price index monthly; use the average inflation you expect.")
                .f((v, o) -> {
                    double f = Math.pow(1 + v.n0("rate") / 100, v.n0("years"));
                    o.hero("Will cost", rs(v.n0("amt") * f), "what costs " + rs(v.n0("amt")) + " today");
                    o.row("Today's money will buy", rs(v.n0("amt") / f) + " of today's goods").row("Lost buying power", pct((1 - 1 / f) * 100));
                });
        c(l, g, "salestax", "Sales tax calculator", "Forward and reverse")
                .choice("mode", "", 0, "Add tax", "Remove tax").num("amt", "Amount", "1000").num("rate", "Tax %", "13")
                .f((v, o) -> {
                    double r = v.n0("rate") / 100, a = v.n0("amt");
                    if (v.c("mode") == 0) o.hero("Total with tax", rs(a * (1 + r)), "Tax " + rs(a * r)); else o.hero("Price before tax", rs(a / (1 + r)), "Tax " + rs(a - a / (1 + r)));
                });
        c(l, g, "remit", "Remittance comparison", "Which service gives your family the most rupees")
                .num("send", "Amount you send (foreign currency)", "1000").num("ra", "Service A: rate (Rs per unit)", "36.5").num("fa", "Service A: fee", "15").num("rb", "Service B: rate", "36.9").num("fb", "Service B: fee", "25").num("rc", "Service C: rate", "36.2").num("fc", "Service C: fee", "0")
                .note("Enter the rate and fee each service shows you today (in the currency you send). The amount received is (amount − fee) × rate. Send through licensed channels: NRB lists the licensed remittance companies.")
                .f((v, o) -> {
                    double s = v.n0("send"); double[] r = {v.n0("ra"), v.n0("rb"), v.n0("rc")}, f = {v.n0("fa"), v.n0("fb"), v.n0("fc")}; String[] nm = {"A", "B", "C"};
                    if (!(s > 0 && Double.isFinite(s))) { o.err("Enter a positive sender budget."); return; }
                    int best = -1; double bv = -1;
                    for (int k = 0; k < 3; k++) {
                        double got = (s - f[k]) * r[k];
                        if (r[k] > 0 && f[k] >= 0 && f[k] < s && Double.isFinite(got)) {
                            o.row("Service " + nm[k], rs(got));
                            if (got > bv) { bv = got; best = k; }
                        }
                    }
                    if (best < 0) { o.err("Enter at least one positive rate and a fee below the sender budget."); return; }
                    o.hero("Best: service " + nm[best], rs(bv), "received in Nepal");
                });
        c(l, g, "currency", "Currency converter", "NRB rates").link("forex");
        c(l, g, "vat2", "PAN / VAT calculator", "Nepal 13 % VAT").link("vat");
        c(l, g, "margin", "Profit margin calculator", "Margin, markup and discount").link("percent");
        c(l, g, "meeting", "Meeting cost calculator", "What a meeting costs in salaries")
                .num("people", "People", "8").num("rate", "Average pay an hour", "800").num("mins", "Minutes", "60")
                .f((v, o) -> o.hero("Meeting cost", rs(v.n0("people") * v.n0("rate") * v.n0("mins") / 60), rs(v.n0("people") * v.n0("rate") / 60) + " a minute"));
        c(l, g, "discount", "Discount calculator", "Price after discount").link("percent");
        c(l, g, "price", "Price calculator", "Selling price from cost, margin or markup, with VAT")
                .num("cost", "Cost price", "800").choice("by", "Add profit as", 0, "Markup % on cost", "Margin % of price").num("pct", "Percent", "25").num("vat", "VAT %", "13")
                .note("Markup is profit ÷ cost; margin is profit ÷ selling price. A 25 % markup is a 20 % margin.")
                .f((v, o) -> {
                    double c = v.n0("cost"), p = v.n0("pct") / 100;
                    if (v.c("by") == 1 && p >= 1) { o.err("A margin must be under 100 %."); return; }
                    double sell = v.c("by") == 0 ? c * (1 + p) : c / (1 - p);
                    o.hero("Price with VAT", rs(sell * (1 + v.n0("vat") / 100)), "Before VAT " + rs(sell));
                    o.row("Profit", rs(sell - c)).row("Markup", pct(c > 0 ? (sell - c) / c * 100 : 0)).row("Margin", pct(sell > 0 ? (sell - c) / sell * 100 : 0)).row("VAT", rs(sell * v.n0("vat") / 100));
                });
        c(l, g, "creditcard", "Credit card calculator", "Payoff time or payment needed")
                .choice("mode", "", 0, "Fixed payment", "Pay off by a date").num("bal", "Balance", "200000").num("apr", "Interest % a year", "36").num("pay", "Monthly payment", "10000").num("months", "Months to clear it", "12")
                .note("Nepali banks charge card interest monthly on the unpaid balance; NRB caps it (check your card's terms).")
                .f((v, o) -> {
                    if (v.c("mode") == 0) { int m = monthsToPay(v.n0("bal"), v.n0("apr"), v.n0("pay")); o.hero("Paid off in", years(m), m > 0 ? "Interest " + rs(interestToPay(v.n0("bal"), v.n0("apr"), v.n0("pay"))) : "The payment doesn't cover the interest"); }
                    else { int n = (int) Math.round(v.n0("months")); if (n <= 0) { o.err("Enter months."); return; } double e = pmt(v.n0("bal"), v.n0("apr"), n); o.hero("Pay each month", rs(e), "Interest " + rs(e * n - v.n0("bal"))); }
                });
        String debtHelp = "One debt per line: positive balance, non-negative annual interest %, non-negative minimum payment";
        c(l, g, "cards", "Credit cards payoff", "Several cards, highest rate first")
                .list("d", debtHelp, "150000, 36, 7500\n80000, 30, 4000\n40000, 24, 2000").num("budget", "Total you can pay a month", "20000")
                .f((v, o) -> {
                    List<double[]> d = debts(v.s("d")); if (d.isEmpty()) { o.err(debtHelp + "."); return; }
                    double[] r = payoff(d, v.n0("budget"), 0); if (r[0] < 0) { o.err("The budget is below the minimum payments or too small to finish."); return; }
                    double min = 0; for (double[] x : d) min += x[2];
                    o.hero("Debt-free in", years((int) r[0]), "Interest " + rs(r[1]));
                    o.row("Minimum payments", rs(min)).row("Extra each month", rs(v.n0("budget") - min));
                });
        c(l, g, "debtpayoff", "Debt payoff calculator", "Snowball vs avalanche")
                .list("d", debtHelp, "300000, 14, 8000\n60000, 36, 3000\n20000, 24, 1500").num("budget", "Total you can pay a month", "20000")
                .note("Avalanche pays the highest interest rate first (least interest). Snowball pays the smallest balance first (quick wins).")
                .f((v, o) -> {
                    List<double[]> d = debts(v.s("d")); if (d.isEmpty()) { o.err(debtHelp + "."); return; }
                    double[] a = payoff(d, v.n0("budget"), 0), s = payoff(d, v.n0("budget"), 1);
                    if (a[0] < 0 && s[0] < 0) { o.err("The budget is below the minimum payments or too small to finish within 1,200 months."); return; }
                    if (a[0] < 0 || s[0] < 0) o.hero("Comparison unavailable", "One payoff not found", "Cannot compare total interest.");
                    else if (Math.abs(s[1] - a[1]) < 0.005) o.hero("Interest is the same", rs(0), "difference");
                    else o.hero(s[1] > a[1] ? "Avalanche saves" : "Snowball saves", rs(Math.abs(s[1] - a[1])), "in interest");
                    o.row("Avalanche", a[0] < 0 ? "No payoff within model" : years((int) a[0]) + "\ninterest " + rs(a[1]))
                        .row("Snowball", s[0] < 0 ? "No payoff within model" : years((int) s[0]) + "\ninterest " + rs(s[1]));
                });
        c(l, g, "consolidate", "Debt consolidation calculator", "One loan instead of several")
                .list("d", debtHelp, "150000, 36, 7500\n200000, 18, 6000").num("rate", "New loan rate %", "14").num("months", "New loan months", "36").num("fee", "New loan fee %", "1")
                .f((v, o) -> {
                    List<double[]> d = debts(v.s("d")); if (d.isEmpty()) { o.err(debtHelp + "."); return; }
                    double bal = 0, pay = 0; for (double[] x : d) { bal += x[0]; pay += x[2]; }
                    double term = v.n0("months"), rate = v.n0("rate"), fee = v.n0("fee");
                    if (term < 1 || term > Money.MAX_MONTHS || term != Math.rint(term) || !Double.isFinite(rate) || rate < 0 || !Double.isFinite(fee) || fee < 0) {
                        o.err("Enter 1 to 600 whole months and non-negative rate and fee."); return;
                    }
                    double[] now = payoff(d, pay, 0); int n = (int) term;
                    double loan = bal * (1 + fee / 100), e = pmt(loan, rate, n), cost = e * n - bal;
                    if (!Double.isFinite(e) || !Double.isFinite(cost) || !(e > 0)) { o.err("The loan amount or borrowing cost exceeds the model."); return; }
                    if (now[0] < 0) {
                        o.hero("New loan: monthly payment", rs(e), "Lifetime savings cannot be compared.");
                        o.row("Now: payoff", "No payoff found within the 1,200-month model limit.");
                    } else {
                        if (Math.abs(now[1] - cost) < 0.005) o.hero("Same lifetime borrowing cost", rs(0), "difference");
                        else o.hero(cost < now[1] ? "Consolidating saves" : "Consolidating costs more by", rs(Math.abs(now[1] - cost)), "");
                        o.row("Now: interest to finish", rs(now[1]));
                    }
                    o.row("Now: monthly", rs(pay)).row("New loan: monthly", rs(e))
                            .row("New loan: term", n + " months").row("New loan: interest and fee", rs(cost));
                });
        c(l, g, "repay", "Repayment calculator", "Monthly, fortnightly or weekly")
                .num("loan", "Loan", "1000000").num("rate", "Interest %", "12").num("years", "Years", "5").choice("freq", "Pay", 0, "Monthly", "Every 2 weeks", "Weekly")
                .f((v, o) -> {
                    int[] k = {12, 26, 52}; int f = k[v.c("freq")]; int n = (int) Math.round(v.n0("years") * f); double r = v.n0("rate") / 100 / f;
                    if (n <= 0) { o.err("Enter years."); return; }
                    double e = r == 0 ? v.n0("loan") / n : v.n0("loan") * r / (1 - Math.pow(1 + r, -n));
                    o.hero("Each payment", rs(e), n + " payments");
                    o.row("Total interest", rs(e * n - v.n0("loan")));
                });
        c(l, g, "student", "Student loan calculator", "Payments and extra payments")
                .num("bal", "Balance", "1500000").num("rate", "Interest %", "11").num("years", "Years", "10").num("extra", "Extra a month", "0")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("years") * 12); if (n <= 0) { o.err("Enter years."); return; }
                    double e = pmt(v.n0("bal"), v.n0("rate"), n), base = e * n - v.n0("bal"); int m = monthsToPay(v.n0("bal"), v.n0("rate"), e + v.n0("extra")); double ni = interestToPay(v.n0("bal"), v.n0("rate"), e + v.n0("extra"));
                    o.hero("Monthly payment", rs(e), "Total interest " + rs(base));
                    if (v.n0("extra") > 0) o.row("With extra: paid off in", years(m)).strong("Interest saved", rs(base - ni));
                });
        c(l, g, "college", "College cost calculator", "Future fees and saving needed")
                .num("cost", "Yearly cost today (fees, hostel, books)", "500000").num("until", "Years until study starts", "8").num("study", "Years of study", "4").num("infl", "Education cost rise % a year", "8").num("ret", "Return on savings %", "7").num("have", "Saved already", "200000")
                .f((v, o) -> {
                    double study = v.n0("study"), wait = v.n0("until");
                    if (!(study >= 1 && study <= 100 && study == Math.rint(study) && wait > 0 && wait <= 100)) {
                        o.err("Enter 1–100 whole years of study and a positive saving period up to 100 years."); return;
                    }
                    double tot = 0; for (int k = 0; k < study; k++) tot += v.n0("cost") * Math.pow(1 + v.n0("infl") / 100, v.n0("until") + k);
                    double n = v.n0("until") * 12, r = v.n0("ret") / 1200, have = v.n0("have") * Math.pow(1 + r, n), f = Math.pow(1 + r, n);
                    double need = n <= 0 ? Double.NaN : r == 0 ? (tot - have) / n : (tot - have) * r / (f - 1);
                    o.hero("Save each month", rs(Math.max(0, need)), "Total cost then " + rs(tot));
                });
        c(l, g, "depreciation", "Depreciation calculator", "Straight-line, declining balance, sum-of-years")
                .num("cost", "Cost", "1000000").num("salvage", "Salvage value", "100000").num("life", "Useful life (years)", "5").choice("m", "Method", 0, "Straight line", "Double declining", "Sum of years")
                .note("Nepal's Income Tax Act uses the declining-balance method by asset pool (for example 25 % a year for vehicles in pool C); use the rate your accountant gives.")
                .f((v, o) -> {
                    double c = v.n0("cost"), s = v.n0("salvage"), book = c; int n = (int) Math.round(v.n0("life")); if (n <= 0 || n > 60) { o.err("Enter a life of 1 to 60 years."); return; }
                    double syd = n * (n + 1) / 2.0;
                    for (int y = 1; y <= n; y++) {
                        double d = v.c("m") == 0 ? (c - s) / n : v.c("m") == 1 ? Math.min(book * 2 / n, Math.max(0, book - s)) : (c - s) * (n - y + 1) / syd;
                        if (v.c("m") == 1 && y == n) d = Math.max(0, book - s);
                        book -= d; o.row("Year " + y, rs(d) + "\nbook value " + rs(book));
                    }
                    o.hero("Total depreciation", rs(c - book), "");
                });
        c(l, g, "bizloan", "Business loan calculator", "Payment and real APR with fees")
                .num("loan", "Loan", "5000000").num("rate", "Interest %", "12").num("years", "Years", "5").num("fee", "Service fee %", "1").num("other", "Other fees", "10000")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("years") * 12); if (n <= 0) { o.err("Enter years."); return; }
                    double e = pmt(v.n0("loan"), v.n0("rate"), n), fees = v.n0("loan") * v.n0("fee") / 100 + v.n0("other");
                    o.hero("Monthly payment", rs(e), "Real APR " + pct(rateFor(v.n0("loan") - fees, e, n)));
                    o.row("Fees", rs(fees)).row("Total interest", rs(e * n - v.n0("loan")));
                });
        c(l, g, "personal", "Personal loan calculator", "Payment, fee and APR")
                .num("loan", "Loan", "500000").num("rate", "Interest %", "14").num("years", "Years", "3").num("fee", "Fee deducted at the start %", "1.5")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("years") * 12); if (n <= 0) { o.err("Enter years."); return; }
                    double e = pmt(v.n0("loan"), v.n0("rate"), n), fee = v.n0("loan") * v.n0("fee") / 100;
                    o.hero("Monthly payment", rs(e), "You receive " + rs(v.n0("loan") - fee));
                    o.row("Real APR", pct(rateFor(v.n0("loan") - fee, e, n))).row("Total interest", rs(e * n - v.n0("loan")));
                });
        c(l, g, "boat", "Boat loan calculator", "Marine financing")
                .num("price", "Price", "60000").num("down", "Down payment", "10000").num("trade", "Trade-in", "0").num("tax", "Sales tax %", "6").num("rate", "Interest %", "8").num("years", "Years", "15")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("years") * 12); double amt = v.n0("price") * (1 + v.n0("tax") / 100) - v.n0("down") - v.n0("trade");
                    if (n <= 0 || amt <= 0) { o.err("Check price and years."); return; }
                    double e = pmt(amt, v.n0("rate"), n); o.hero("Monthly payment", n2(e), "Financed " + n2(amt)); o.row("Total interest", n2(e * n - amt));
                });
        c(l, g, "lease", "Lease calculator", "Equipment and asset leasing")
                .num("cost", "Asset cost", "2000000").num("resid", "Value at the end", "400000").num("rate", "Interest %", "11").num("months", "Months", "36")
                .f((v, o) -> {
                    int n = (int) Math.round(v.n0("months")); double r = v.n0("rate") / 1200; if (n <= 0) { o.err("Enter months."); return; }
                    double e = r == 0 ? (v.n0("cost") - v.n0("resid")) / n : (v.n0("cost") - v.n0("resid") / Math.pow(1 + r, n)) * r / (1 - Math.pow(1 + r, -n));
                    o.hero("Monthly lease", rs(e), "Total " + rs(e * n));
                });
        c(l, g, "budget", "Budget calculator", "50/30/20 plan")
                .num("income", "Take-home pay a month", "80000")
                .f((v, o) -> { double i = v.n0("income"); o.hero("Needs (50 %)", rs(i * 0.5), "rent, food, bills, loan EMIs"); o.row("Wants (30 %)", rs(i * 0.3)).row("Savings and extra debt payments (20 %)", rs(i * 0.2)); });
        c(l, g, "commission", "Commission calculator", "Sales commission and target")
                .num("sales", "Sales", "2000000").num("rate", "Commission %", "3").num("base", "Base salary", "25000").num("goal", "Earnings you want", "100000")
                .f((v, o) -> {
                    double com = v.n0("sales") * v.n0("rate") / 100;
                    o.hero("Earnings", rs(v.n0("base") + com), "Commission " + rs(com));
                    if (v.n0("rate") > 0) o.row("Sales needed for your goal", rs(Math.max(0, v.n0("goal") - v.n0("base")) / (v.n0("rate") / 100)));
                });
    }
}
