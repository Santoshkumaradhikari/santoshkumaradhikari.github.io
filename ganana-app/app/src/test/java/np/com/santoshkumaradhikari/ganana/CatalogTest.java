package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;

import org.junit.BeforeClass;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

/** Every catalogue calculator runs with its default inputs; key formulas match worked examples. */
public class CatalogTest {
    static Patro p;

    @BeforeClass public static void load() throws Exception {
        p = new Patro(new String(Files.readAllBytes(Paths.get("src/main/assets/patro.txt")), StandardCharsets.UTF_8));
    }

    static Calc.V defaults(Calc c) {
        Calc.V v = new Calc.V(); v.p = p;
        int today = p.nOf(Tool.todayNepal());
        for (Calc.In in : c.ins) {
            switch (in.type) {
                case Calc.NUM: v.n.put(in.key, in.def.isEmpty() ? Double.NaN : Double.parseDouble(in.def)); break;
                case Calc.CHOICE: v.c.put(in.key, Integer.parseInt(in.def)); break;
                case Calc.DATE: v.c.put(in.key, today + Integer.parseInt(in.def)); break;
                default: v.s.put(in.key, in.def);
            }
        }
        return v;
    }

    static Calc.Out run(String id, Object... kv) {
        Calc c = Catalog.get(id); assertNotNull(id, c);
        Calc.V v = defaults(c);
        for (int k = 0; k < kv.length; k += 2) {
            String key = (String) kv[k]; Object val = kv[k + 1];
            if (val instanceof String) v.s.put(key, (String) val);
            else if (val instanceof Integer && isChoice(c, key)) v.c.put(key, (Integer) val);
            else v.n.put(key, ((Number) val).doubleValue());
        }
        Calc.Out o = new Calc.Out(); c.fn.run(v, o); return o;
    }

    static boolean isChoice(Calc c, String key) { for (Calc.In in : c.ins) if (in.key.equals(key)) return in.type == Calc.CHOICE; return false; }

    @Test public void catalogueIsComplete() {
        assertEquals(75, Catalog.count(Catalog.FIN));
        assertEquals(30, Catalog.count(Catalog.HEALTH));
        assertEquals(38, Catalog.count(Catalog.MATH));
        assertEquals(60, Catalog.count(Catalog.OTHER));
        Set<String> ids = new HashSet<>();
        for (Calc c : Catalog.all()) {
            assertTrue("duplicate id " + c.id, ids.add(c.id));
            if (c.link != null) assertEquals("bad link " + c.id, c.link, Tool.entry(c.link).id);
            else assertNotNull("no formula " + c.id, c.fn);
        }
    }

    @Test public void everyCalculatorRunsWithDefaults() {
        for (Calc c : Catalog.all()) {
            if (c.link != null) continue;
            Calc.Out o = new Calc.Out();
            c.fn.run(defaults(c), o);
            assertNull(c.id + ": " + o.error, o.error);
            assertFalse(c.id + " shows no answer", o.heroBig.equals("—") || o.heroBig.isEmpty());
            assertFalse(c.id + " shows NaN: " + o.heroBig, o.heroBig.contains("NaN") || o.heroBig.contains("Infinity"));
            for (String[] r : o.rows) if (r.length == 3) assertFalse(c.id + " row " + r[0] + " = " + r[1], r[1].contains("NaN") || r[1].contains("Infinity"));
        }
    }

    @Test public void finance() {
        // 1,00,000 at 12 % for 12 months: EMI 8,884.88
        assertEquals("Rs 8,884.88", run("payment", "loan", 100000, "rate", 12, "months", 12).heroBig);
        // Rule of thumb check: 10,000 at 10 % for 10 years, yearly compounding = 25,937.42
        assertEquals("Rs 25,937.42", run("fv", "pv", 10000, "rate", 10, "n", 10, "pmt", 0).heroBig);
        // IRR of -100, 110 is 10 %
        assertEquals("10.00 %", run("irr", "cf", "-100, 110").heroBig);
        // US tax 2026: single, $85,000 income: taxable 68,900 → 1,240 + 4,560 + 22 % × 18,500 = 9,870
        assertEquals("$9,870.00", run("ustax", "income", 85000, "status", 0).heroBig);
        // Straight-line: 10,00,000 − 1,00,000 over 5 years
        assertEquals("Rs 9,00,000.00", run("depreciation").heroBig);
        // APR is above the stated rate when there are fees
        assertTrue(Double.parseDouble(run("apr").heroBig.replace(" %", "")) > 10);
    }

    @Test public void consolidationRequiresAnExistingPayoff() {
        for (int payment : new int[]{2000, 1999}) {
            Calc.Out o = run("consolidate", "d", "100000, 24, " + payment, "rate", 12, "months", 36, "fee", 1);
            assertEquals("New loan: monthly payment", o.heroLabel);
            assertEquals("Rs 3,354.65", o.heroBig);
            assertEquals("Rs 20,767.23", o.get("New loan: interest and fee"));
            assertEquals("36 months", o.get("New loan: term"));
            assertNotNull(o.get("Now: payoff"));
            assertNull(o.get("Now: interest to finish"));
        }
        Calc.Out o = run("consolidate", "d", "100000, 24, 5000", "rate", 12, "months", 36, "fee", 1);
        assertEquals("Consolidating saves", o.heroLabel);
        assertEquals("Rs 8,220.05", o.heroBig);
        assertEquals("Rs 28,987.28", o.get("Now: interest to finish"));
    }

    @Test public void loanInputsAndPayoffLimit() {
        assertEquals(1200, CalcFinance.payoff(java.util.Collections.singletonList(new double[]{1200, 0, 1}), 1, 0)[0], 0);
        assertEquals(-1, CalcFinance.payoff(java.util.Collections.singletonList(new double[]{1201, 0, 1}), 1, 0)[0], 0);
        assertNotNull(run("consolidate", "d", "1000, 0, 1\n3000, -1, 10").error);
        assertNotNull(run("consolidate", "d", "1000, garbage, 0, 1").error);
        assertNotNull(run("consolidate", "months", 601).error);
        assertNotNull(run("consolidate", "months", 1.5).error);
        assertNotNull(run("consolidate", "fee", -1).error);
        assertEquals("Same lifetime borrowing cost", run("consolidate", "d", "1000, 0, 100", "months", 10, "rate", 0, "fee", 0).heroLabel);
    }

    @Test public void mortgageInsuranceUsesOnlyScheduledPmiMonths() {
        Calc.Out o = run("mortgage", "price", 1000000, "down", 10, "rate", 0, "years", 1, "tax", 0, "ins", 0, "pmi", 6, "hoa", 0);
        assertEquals("Rs 79,500.00", o.heroBig);
        assertEquals("2 months", o.get("Estimated PMI term"));
        assertEquals("Rs 75,000.00", o.get("Monthly cost after PMI"));
        assertEquals("Rs 9,09,000.00", o.row2("Total monthly costs (excludes down payment)"));
        assertNull(run("mortgage", "down", 100).error);
        assertNotNull(run("mortgage", "down", -1).error);
    }

    @Test public void affordabilityNeverInventsANegativeLoan() {
        Calc.Out o = run("afford", "income", 120000, "debts", 0, "down", 2000000, "tax", 12);
        assertEquals("Rs 2,80,000.00", o.heroBig);
        assertEquals("Rs 0.00", o.get("Loan payment"));
        assertEquals("Rs 2,800.00", o.get("Tax and insurance"));
    }

    @Test public void irrDoesNotHideMultipleOrUndefinedAnswers() {
        assertEquals("0.00 %", run("irr", "cf", "-100, 100").heroBig);
        assertEquals("-10.00 %", run("irr", "cf", "-100, 90").heroBig);
        assertEquals("10.00 %", run("irr", "cf", "0, -100, 110, 0").heroBig);
        assertEquals("Not unique or not found", run("irr", "cf", "-100, 230, -132").heroBig); // Roots: 10 and 20 %.
        assertEquals("No sign change", run("irr", "cf", "0, 0, 0").heroBig);
        assertNotNull(run("irr", "rate", -100).error);
        assertEquals(10, CalcFinance.irr(new double[]{-1e-250, 1.1e-250}), 1e-9);
    }

    @Test public void health() {
        assertEquals("1320 kcal a day", run("bmr", "sex", 1, "age", 30, "cm", 165, "kg", 60).heroBig.replace(",", ""));
        // CKD-EPI 2021: man 50 y, creatinine 1.0 → 91.7
        assertEquals("92 mL/min/1.73 m²", run("gfr").heroBig);
        // Navy: man 178 cm, neck 38, waist 86 → about 17 %
        double bf = CalcHealth.navy(true, 178, 38, 86, 0);
        assertEquals(16.8, bf, 0.6);
        assertEquals("1.869 m²", run("bsa", "cm", 170, "kg", 74).heroBig.replace(",", ""));
    }

    @Test public void math() {
        assertEquals(94.0, CalcMath.Expr.eval("2 × (3 + 4)^2 − sqrt(16)", true), 1e-9);
        assertEquals(1.0, CalcMath.Expr.eval("sin(90)", true), 1e-12);
        assertEquals(0.0, CalcMath.Expr.eval("cos(pi/2)", false), 1e-12);
        assertEquals(120.0, CalcMath.Expr.eval("5!", true), 1e-9);
        assertEquals(6 * Math.PI, CalcMath.Expr.eval("2pi*3", true), 1e-9);
        assertEquals(-8.0, CalcMath.Expr.eval("-2^3", true), 1e-9);
        assertEquals("13/6  =  2 1/6", run("fraction", "a", "1 1/2", "op", 0, "b", "2/3").heroBig);
        assertEquals("x = 2,  1", run("quadratic").heroBig);
        assertEquals("180", run("lcm", "x", "12, 18, 30").heroBig);
        assertEquals("12", run("gcf", "x", "48, 180, 72").heroBig);
        assertEquals("2^3 × 3^2 × 5", run("factor").heroBig);
        assertEquals("120", run("permcomb").heroBig);
        assertEquals("-2", run("matrix", "a", "1 2\n3 4", "op", 2).heroBig.replace("−", "-"));
        assertEquals("10001", run("binary").heroBig);
        assertEquals("281", run("hex").row2("Decimal"));
        assertNotNull(run("triangle", "a", 6, "b", 0, "c", 0, "A", 0, "B", 0, "C", 0).error); // needs three values
        assertEquals("6", run("triangle", "a", 3, "b", 4, "c", 5).heroBig);
        assertEquals("5", run("pythagoras").heroBig);
        assertEquals("1.5", run("zscore").heroBig);
        assertEquals(0.97725, CalcMath.phi(2), 1e-4);
    }

    @Test public void other() {
        assertEquals("MMLXXXIII", run("roman").heroBig);
        assertEquals("2083", run("roman", "x", "MMLXXXIII").heroBig);
        assertEquals("180.16 g/mol", run("molweight").heroBig);
        assertEquals("249.68 g/mol", run("molweight", "f", "CuSO4·5H2O").heroBig);
        assertEquals("74.09 g/mol", run("molweight", "f", "Ca(OH)2").heroBig);
        assertEquals("192.168.1.128/26", run("subnet").heroBig);
        assertEquals("192.168.1.191", run("subnet").row2("Broadcast"));
        assertEquals("2001:db8:0:0:0:0:0:0/48", run("subnet", "ip", "2001:db8::1/48").heroBig);
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", run("checksum").heroBig);
        assertEquals("4KSo4KSu4KS44KWN4KSk4KWHIE5lcGFs", run("base64").heroBig);
        assertEquals("नमस्ते Nepal", run("base64", "m", 1, "x", "4KSo4KSu4KS44KWN4KSk4KWHIE5lcGFs").heroBig);
        assertEquals("4:06:15", run("timecalc").heroBig);
        assertEquals("8 h 0 min", run("hours").heroBig);
        assertEquals(-13.0, CalcOther.windChill(-5, 30), 0.1); // Environment Canada table: −13
        assertEquals(15.2, CalcOther.dewPoint(20, 74), 0.05);
        assertEquals(41.1, CalcOther.heatIndex(32.2, 70), 0.6); // NWS table: 90 °F, 70 % → 106 °F
        assertEquals("2.2 kΩ", run("resistor", "b1", 2, "b2", 2, "mul", 2).heroBig);
        assertEquals(9.5, CalcOther.handicapIndex(new double[]{10, 12, 9.5}) + 2, 1e-9); // 3 rounds: lowest − 2.0
    }
}
