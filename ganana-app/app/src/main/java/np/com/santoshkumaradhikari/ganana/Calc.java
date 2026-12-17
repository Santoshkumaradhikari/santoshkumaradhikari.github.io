package np.com.santoshkumaradhikari.ganana;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One calculator in the catalogue, defined by its inputs and a formula. CalcTool draws it; the formulas are plain Java
 * and are unit-tested through {@link V} and {@link Out} without Android.
 */
final class Calc {
    static final int NUM = 0, TEXT = 1, CHOICE = 2, DATE = 3, LIST = 4;

    static final class In {
        final String key, label, def; final int type; final String[] opts;
        In(String key, String label, String def, int type, String[] opts) { this.key = key; this.label = label; this.def = def; this.type = type; this.opts = opts; }
    }

    interface Fn { void run(V v, Out o); }

    final String id, cat, group, title, sub;
    final List<In> ins = new ArrayList<>();
    final List<String> notes = new ArrayList<>();
    String link; // an existing full tool that does this job
    Fn fn;

    Calc(String cat, String group, String id, String title, String sub) { this.cat = cat; this.group = group; this.id = id; this.title = title; this.sub = sub; }

    Calc num(String k, String label, String def) { ins.add(new In(k, label, def, NUM, null)); return this; }
    Calc text(String k, String label, String def) { ins.add(new In(k, label, def, TEXT, null)); return this; }
    Calc list(String k, String label, String def) { ins.add(new In(k, label, def, LIST, null)); return this; }
    Calc choice(String k, String label, int def, String... opts) { ins.add(new In(k, label, String.valueOf(def), CHOICE, opts)); return this; }
    Calc date(String k, String label, int offsetDays) { ins.add(new In(k, label, String.valueOf(offsetDays), DATE, null)); return this; }
    Calc note(String s) { notes.add(s); return this; }
    Calc f(Fn fn) { this.fn = fn; return this; }
    Calc link(String toolId) { this.link = toolId; return this; }

    /** Values of the inputs. Numbers are NaN when blank. Dates are day numbers of the BS calendar. */
    static final class V {
        final Map<String, Double> n = new HashMap<>();
        final Map<String, String> s = new HashMap<>();
        final Map<String, Integer> c = new HashMap<>();
        Patro p; // the BS calendar, for date inputs
        double n(String k) { Double d = n.get(k); return d == null ? Double.NaN : d; }
        double n0(String k) { double d = n(k); return Double.isNaN(d) ? 0 : d; }
        boolean has(String k) { return !Double.isNaN(n(k)); }
        String s(String k) { String x = s.get(k); return x == null ? "" : x; }
        int c(String k) { Integer i = c.get(k); return i == null ? 0 : i; }
        V set(String k, double d) { n.put(k, d); return this; }
        V set(String k, String t) { s.put(k, t); return this; }
        V pick(String k, int i) { c.put(k, i); return this; }
    }

    /** What a formula produces: a big answer, rows, notes, or an error. */
    static final class Out {
        String heroLabel = "", heroBig = "—", heroSmall = "", error;
        final List<String[]> rows = new ArrayList<>(); // {key, value, "1" if strong} or {"--"} for a rule, {"note", text}
        Out hero(String label, String big, String small) { heroLabel = label; heroBig = big; heroSmall = small == null ? "" : small; return this; }
        Out row(String k, String v) { rows.add(new String[]{k, v, ""}); return this; }
        Out strong(String k, String v) { rows.add(new String[]{k, v, "1"}); return this; }
        Out rule() { rows.add(new String[]{"--"}); return this; }
        Out note(String s) { rows.add(new String[]{"note", s}); return this; }
        Out err(String s) { error = s; return this; }
        String row2(String k) { return get(k); }
        String get(String k) { for (String[] r : rows) if (r.length == 3 && r[0].equals(k)) return r[1]; return null; }
    }

    // ---------- Formatting shared by formulas ----------
    static String rs(double v) { return Double.isNaN(v) || Double.isInfinite(v) ? "—" : Nepali.rs(v); }
    static String usd(double v) { return Double.isNaN(v) || Double.isInfinite(v) ? "—" : (v < 0 ? "−$" : "$") + String.format(java.util.Locale.US, "%,.2f", Math.abs(v)); }
    static String n2(double v) { return Double.isNaN(v) || Double.isInfinite(v) ? "—" : Nepali.group(v, 2); }
    static String g(double v) { // general number: up to 6 significant decimals, no grouping noise
        if (Double.isNaN(v)) return "—";
        if (Double.isInfinite(v)) return v > 0 ? "∞" : "−∞";
        if (v != 0 && (Math.abs(v) >= 1e15 || Math.abs(v) < 1e-6)) return String.format(java.util.Locale.US, "%.6e", v);
        String s = new java.math.BigDecimal(v).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return s.equals("-0") ? "0" : s;
    }
    static String pct(double v) { return Double.isNaN(v) || Double.isInfinite(v) ? "—" : String.format(java.util.Locale.US, "%.2f %%", v); }
    static String i(double v) { return String.valueOf(Math.round(v)); }
    static String hm(double minutes) { long m = Math.round(minutes); return (m < 0 ? "−" : "") + Math.abs(m) / 60 + " h " + Math.abs(m) % 60 + " min"; }

    /** Numbers from a list like "12, 15 18;20". */
    static double[] nums(String s) {
        List<Double> l = new ArrayList<>();
        if (s.length() > 50_000) throw new NumberFormatException("List is too long.");
        for (String t : Nepali.ascii(s).split("[,;\\s]+")) {
            if (t.isEmpty()) continue;
            double value = Double.parseDouble(t);
            if (!Double.isFinite(value)) throw new NumberFormatException("List contains a non-finite value.");
            l.add(value);
        }
        double[] d = new double[l.size()];
        for (int i = 0; i < d.length; i++) d[i] = l.get(i);
        return d;
    }

    /** Monthly payment on a reducing balance. */
    static double pmt(double principal, double annualPct, int months) { return Money.emi(principal, annualPct, months); }

    /** Months to pay off a balance with a fixed monthly payment; -1 if it never ends. */
    static int monthsToPay(double bal, double annualPct, double pay) {
        double r = annualPct / 1200;
        if (pay <= bal * r) return -1;
        int m = 0;
        while (bal > 0.005 && m < 12000) { bal = bal * (1 + r) - pay; m++; }
        return m;
    }

    /** Total interest paying a balance with a fixed monthly payment. */
    static double interestToPay(double bal, double annualPct, double pay) {
        double r = annualPct / 1200, tot = 0;
        int m = 0;
        while (bal > 0.005 && m < 12000) { double i = bal * r; tot += i; bal = bal + i - pay; m++; }
        return tot;
    }

    /** A day number as "Magh 16, 2083 BS · Friday\n29 Jan 2027". */
    static String day(Patro p, int n) {
        if (n < 0 || n >= p.total) return "outside the calendar (BS 1983–2183)";
        return p.bsText(n, false) + "\n" + Patro.adText(p.ad(n));
    }

    static String years(int months) { return months < 0 ? "never (payment too small)" : months / 12 + " y " + months % 12 + " m (" + months + " months)"; }
}
