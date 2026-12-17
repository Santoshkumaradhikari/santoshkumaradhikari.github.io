package np.com.santoshkumaradhikari.ganana;

import static np.com.santoshkumaradhikari.ganana.Calc.*;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Date and time, building, science, electronics, internet, everyday, weather, transport and fun calculators. */
final class CalcOther {
    private CalcOther() {}

    static Calc c(List<Calc> l, String g, String id, String t, String s) { Calc c = new Calc(Catalog.OTHER, g, id, t, s); l.add(c); return c; }

    static final long BAD_TIME = Long.MIN_VALUE;
    private static final java.util.regex.Pattern TIME_INPUT = java.util.regex.Pattern.compile(
            "(-?)([0-9]{1,7})(?::([0-9]{1,2})(?::([0-9]{1,2}))?)?\\s*(a(?:m)?|p(?:m)?)?");
    /** Parse a clock reading or signed duration, with minute/second validation. */
    static long secs(String t) {
        t = Nepali.ascii(t).trim().toLowerCase(Locale.ROOT).replace('.', ':').replace('−','-');
        java.util.regex.Matcher m = TIME_INPUT.matcher(t);
        if (!m.matches()) return BAD_TIME;
        long hour = Long.parseLong(m.group(2)), min = m.group(3) == null ? 0 : Long.parseLong(m.group(3));
        long sec = m.group(4) == null ? 0 : Long.parseLong(m.group(4));
        boolean negative = !m.group(1).isEmpty();
        if (min > 59 || sec > 59) return BAD_TIME;
        if (m.group(5) != null) {
            if (hour < 1 || hour > 12 || negative) return BAD_TIME;
            hour = hour % 12 + (m.group(5).startsWith("p") ? 12 : 0);
        }
        long total = hour * 3600 + min * 60 + sec;
        return negative ? -total : total;
    }
    static boolean validClock(long t) { return t >= 0 && t < 86400; }

    static String hms(long s) {
        boolean neg = s < 0; s = Math.abs(s);
        return (neg ? "−" : "") + String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }

    static String clock12(long s) {
        s = ((s % 86400) + 86400) % 86400; long h = s / 3600, m = s / 60 % 60;
        return String.format(Locale.US, "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
    }

    // ---------- Molecular weight ----------
    static final Map<String, Double> MASS = new HashMap<>();
    static {
        String t = "H 1.008 He 4.0026 Li 6.94 Be 9.0122 B 10.81 C 12.011 N 14.007 O 15.999 F 18.998 Ne 20.180 Na 22.990 Mg 24.305 Al 26.982 Si 28.085 P 30.974 S 32.06 Cl 35.45 Ar 39.948 "
                + "K 39.098 Ca 40.078 Sc 44.956 Ti 47.867 V 50.942 Cr 51.996 Mn 54.938 Fe 55.845 Co 58.933 Ni 58.693 Cu 63.546 Zn 65.38 Ga 69.723 Ge 72.630 As 74.922 Se 78.971 Br 79.904 Kr 83.798 "
                + "Rb 85.468 Sr 87.62 Y 88.906 Zr 91.224 Nb 92.906 Mo 95.95 Tc 98 Ru 101.07 Rh 102.91 Pd 106.42 Ag 107.87 Cd 112.41 In 114.82 Sn 118.71 Sb 121.76 Te 127.60 I 126.90 Xe 131.29 "
                + "Cs 132.91 Ba 137.33 La 138.91 Ce 140.12 Pr 140.91 Nd 144.24 Pm 145 Sm 150.36 Eu 151.96 Gd 157.25 Tb 158.93 Dy 162.50 Ho 164.93 Er 167.26 Tm 168.93 Yb 173.05 Lu 174.97 "
                + "Hf 178.49 Ta 180.95 W 183.84 Re 186.21 Os 190.23 Ir 192.22 Pt 195.08 Au 196.97 Hg 200.59 Tl 204.38 Pb 207.2 Bi 208.98 Po 209 At 210 Rn 222 Fr 223 Ra 226 Ac 227 Th 232.04 Pa 231.04 U 238.03 Np 237 Pu 244";
        String[] p = t.split(" ");
        for (int k = 0; k < p.length; k += 2) MASS.put(p[k], Double.parseDouble(p[k + 1]));
    }

    /** Element counts of a formula such as Ca(OH)2 or CuSO4·5H2O. */
    static Map<String, Double> formula(String f) {
        f = f.replace(" ", "").replace('[', '(').replace(']', ')').replace('*', '·').replace('.', '·');
        Map<String, Double> total = new java.util.LinkedHashMap<>();
        for (String part : f.split("·")) {
            if (part.isEmpty()) continue;
            int k = 0; double mult = 1;
            while (k < part.length() && Character.isDigit(part.charAt(k))) k++;
            if (k > 0) { mult = Double.parseDouble(part.substring(0, k)); part = part.substring(k); }
            int[] pos = {0};
            Map<String, Double> m = group(part, pos);
            if (pos[0] != part.length()) throw new IllegalArgumentException("Unexpected “" + part.charAt(pos[0]) + "”");
            for (Map.Entry<String, Double> e : m.entrySet()) total.merge(e.getKey(), e.getValue() * mult, Double::sum);
        }
        if (total.isEmpty()) throw new IllegalArgumentException("Enter a formula");
        return total;
    }

    static Map<String, Double> group(String s, int[] p) {
        Map<String, Double> m = new java.util.LinkedHashMap<>();
        while (p[0] < s.length()) {
            char ch = s.charAt(p[0]);
            Map<String, Double> sub;
            if (ch == '(') { p[0]++; sub = group(s, p); if (p[0] >= s.length() || s.charAt(p[0]) != ')') throw new IllegalArgumentException("Missing )"); p[0]++; }
            else if (ch == ')') return m;
            else if (Character.isUpperCase(ch)) {
                int st = p[0]++; while (p[0] < s.length() && Character.isLowerCase(s.charAt(p[0]))) p[0]++;
                String el = s.substring(st, p[0]); if (!MASS.containsKey(el)) throw new IllegalArgumentException("Unknown element “" + el + "”");
                sub = new java.util.LinkedHashMap<>(); sub.put(el, 1.0);
            } else throw new IllegalArgumentException("Unexpected “" + ch + "”");
            int st = p[0]; while (p[0] < s.length() && Character.isDigit(s.charAt(p[0]))) p[0]++;
            double n = st == p[0] ? 1 : Double.parseDouble(s.substring(st, p[0]));
            for (Map.Entry<String, Double> e : sub.entrySet()) m.merge(e.getKey(), e.getValue() * n, Double::sum);
        }
        return m;
    }

    static double molarMass(String f) { double t = 0; for (Map.Entry<String, Double> e : formula(f).entrySet()) t += MASS.get(e.getKey()) * e.getValue(); return t; }

    // ---------- Roman numerals ----------
    static final int[] RV = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    static final String[] RS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    static String roman(int n) { StringBuilder b = new StringBuilder(); for (int k = 0; k < RV.length; k++) while (n >= RV[k]) { b.append(RS[k]); n -= RV[k]; } return b.toString(); }

    static int fromRoman(String s) {
        s = s.trim().toUpperCase(Locale.ROOT); int n = 0, k = 0;
        for (int j = 0; j < RV.length; j++) while (s.startsWith(RS[j], k)) { n += RV[j]; k += RS[j].length(); }
        if (k != s.length() || n == 0 || !roman(n).equals(s)) return -1; // only the standard form
        return n;
    }

    // ---------- Weather ----------
    static double windChill(double c, double kmh) { double v = Math.pow(kmh, 0.16); return 13.12 + 0.6215 * c - 11.37 * v + 0.3965 * c * v; }

    /** NOAA heat index (Rothfusz with adjustments), °C in and out. */
    static double heatIndex(double c, double rh) {
        double t = c * 9 / 5 + 32, hi = 0.5 * (t + 61 + (t - 68) * 1.2 + rh * 0.094);
        hi = (hi + t) / 2;
        if (hi >= 80) {
            hi = -42.379 + 2.04901523 * t + 10.14333127 * rh - 0.22475541 * t * rh - 0.00683783 * t * t - 0.05481717 * rh * rh + 0.00122874 * t * t * rh + 0.00085282 * t * rh * rh - 0.00000199 * t * t * rh * rh;
            if (rh < 13 && t >= 80 && t <= 112) hi -= (13 - rh) / 4 * Math.sqrt((17 - Math.abs(t - 95)) / 17);
            else if (rh > 85 && t >= 80 && t <= 87) hi += (rh - 85) / 10 * (87 - t) / 5;
        }
        return (hi - 32) * 5 / 9;
    }

    static double dewPoint(double c, double rh) { double g = Math.log(rh / 100) + 17.62 * c / (243.12 + c); return 243.12 * g / (17.62 - g); }

    // ---------- Golf ----------
    /** WHS handicap index from score differentials (Rules of Handicapping 2024, table 5.2a). */
    static double handicapIndex(double[] diffs) {
        int n = Math.min(20, diffs.length); if (n < 3) return Double.NaN;
        double[] d = Arrays.copyOfRange(diffs, diffs.length - n, diffs.length); Arrays.sort(d);
        int[] use = {0, 0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 6, 6, 7, 8};
        double[] adj = {0, 0, 0, -2, -1, 0, -1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        double s = 0; for (int k = 0; k < use[n]; k++) s += d[k];
        return Math.floor((s / use[n] + adj[n]) * 10) / 10;
    }

    static final String[] COLORS = {"Black", "Brown", "Red", "Orange", "Yellow", "Green", "Blue", "Violet", "Grey", "White"};

    static String ohms(double r) { r = Math.round(r * 100) / 100.0; return r >= 1e6 ? g(Math.round(r / 1e4) / 100.0) + " MΩ" : r >= 1e3 ? g(Math.round(r / 10) / 100.0) + " kΩ" : g(r) + " Ω"; }

    static void add(List<Calc> l) {
        String g = "Date and time";
        c(l, g, "agecalc", "Age calculator", "Exact age in BS and AD").link("age");
        c(l, g, "datecalc2", "Date calculator", "Days between and add or subtract").link("datecalc");
        c(l, g, "timecalc", "Time calculator", "Add or subtract times and durations")
                .text("a", "Time or duration (h:mm:ss)", "2:45:30").choice("op", "", 0, "+", "−").text("b", "Duration (h:mm:ss)", "1:20:45")
                .f((v, o) -> {
                    long a = secs(v.s("a")), b = secs(v.s("b")); if (a == BAD_TIME || b == BAD_TIME) { o.err("Write times like 2:45 or 2:45:30."); return; }
                    long r = v.c("op") == 0 ? a + b : a - b;
                    o.hero("Result", hms(r), "");
                    o.row("As a clock time", clock12(r) + (r < 0 || r >= 86400 ? " (day offset " + Math.floorDiv(r, 86400) + ")" : "")).row("In hours", g(Math.round(r / 36.0) / 100.0)).row("In minutes", g(r / 60.0)).row("In seconds", String.valueOf(r));
                });
        c(l, g, "hours", "Hours calculator", "Hours worked between two times")
                .text("start", "Start time", "9:30 am").text("end", "End time", "6:15 pm").num("brk", "Break (minutes)", "45").num("rate", "Pay per hour (optional)", "")
                .f((v, o) -> {
                    long s = secs(v.s("start")), e = secs(v.s("end")); if (!validClock(s) || !validClock(e)) { o.err("Write times like 9:30 am or 18:15."); return; }
                    if (v.n0("brk") < 0 || v.n0("rate") < 0) { o.err("Break and pay cannot be negative."); return; }
                    long d = e - s; if (d < 0) d += 86400;
                    d -= Math.round(v.n0("brk") * 60); if (d < 0) { o.err("The break is longer than the shift."); return; }
                    o.hero("Hours worked", hm(d / 60.0), g(Math.round(d / 36.0) / 100.0) + " hours (decimal)");
                    if (v.has("rate")) o.row("Pay", rs(d / 3600.0 * v.n0("rate")));
                });
        c(l, g, "timecard", "Time card calculator", "Weekly hours, breaks and overtime pay")
                .list("days", "One line per day: start, end, break minutes", "9:00, 17:00, 30\n9:00, 18:30, 30\n9:00, 17:00, 30\n9:00, 19:00, 30\n9:00, 17:00, 30\n10:00, 14:00, 0")
                .num("rate", "Pay per hour", "250").num("daily", "Normal hours a day", "8").num("weekly", "Normal hours a week", "48").num("ot", "Overtime rate × normal", "1.5")
                .note("Estimate gross pay from your entered limits and pay multiplier. Overtime uses the larger of the daily excess and the weekly excess; verify your employment agreement and applicable law.")
                .f((v, o) -> {
                    if (v.n0("rate") < 0 || v.n0("daily") < 0 || v.n0("weekly") < 0 || v.n0("ot") < 0) { o.err("Enter non-negative pay and time limits."); return; }
                    double tot = 0, dailyOt = 0; int day = 0;
                    for (String line : v.s("days").split("\n")) {
                        if (line.trim().isEmpty()) continue;
                        String[] p = line.split(",",-1);
                        if (day == 7 || p.length < 2 || p.length > 3) { o.err("Use up to seven lines, each with start, end and an optional break."); return; }
                        long s = secs(p[0]), e = secs(p[1]); if (!validClock(s) || !validClock(e)) { o.err("Line " + (day + 1) + ": write start, end, break like 9:00, 17:00, 30."); return; }
                        long d = e - s; if (d < 0) d += 86400;
                        double brk;
                        try { brk = p.length > 2 && !p[2].trim().isEmpty() ? Double.parseDouble(Nepali.ascii(p[2]).trim()) : 0; }
                        catch (NumberFormatException ex) { o.err("Line " + (day + 1) + ": enter a valid break in minutes."); return; }
                        if (!Double.isFinite(brk) || brk < 0 || brk > d / 60.0) { o.err("Line " + (day + 1) + ": the break must fit within the shift."); return; }
                        double h = d / 3600.0 - brk/60;
                        day++; tot += h; dailyOt += Math.max(0, h - v.n0("daily"));
                        o.row("Day " + day, n2(h) + " h");
                    }
                    if (day == 0) { o.err("Enter at least one day."); return; }
                    double ot = Math.max(dailyOt, tot - v.n0("weekly")), reg = tot - ot, pay = reg * v.n0("rate") + ot * v.n0("rate") * v.n0("ot");
                    o.hero("Total pay", rs(pay), n2(tot) + " hours this week");
                    o.rule().row("Normal hours", n2(reg)).row("Overtime hours", n2(ot));
                });
        c(l, g, "timezone", "Time zone calculator", "Nepal time and world cities").link("worldtime");
        c(l, g, "duration", "Time duration calculator", "Exact time between two moments")
                .date("d1", "Start date", -1).text("t1", "Start time", "8:00").date("d2", "End date", 0).text("t2", "End time", "17:30")
                .f((v, o) -> {
                    long a = secs(v.s("t1")), b = secs(v.s("t2")); if (!validClock(a) || !validClock(b)) { o.err("Write times like 8:00 or 5:30 pm."); return; }
                    long s = (v.c("d2") - v.c("d1")) * 86400L + b - a;
                    long abs = Math.abs(s);
                    o.hero("Duration", (s < 0 ? "−" : "") + abs / 86400 + " days " + abs / 3600 % 24 + " h " + abs / 60 % 60 + " min " + abs % 60 + " s", "");
                    o.row("In hours", g(Math.round(s / 36.0) / 100.0)).row("In minutes", g(s / 60.0)).row("In seconds", String.valueOf(s)).row("In weeks", g(Math.round(s / 6048.0) / 100.0));
                });
        c(l, g, "daycounter", "Day counter", "Calendar days, weekdays and weekends")
                .date("d1", "From", 0).date("d2", "To", 30).choice("inc", "", 0, "Don't count the end day", "Count the end day")
                .f((v, o) -> {
                    int a = Math.min(v.c("d1"), v.c("d2")), b = Math.max(v.c("d1"), v.c("d2")) + v.c("inc"); int wd = 0, sat = 0, sun = 0;
                    for (int n = a; n < b; n++) { int w = v.p.weekday(n); if (w == 6) sat++; else if (w == 0) sun++; else wd++; }
                    o.hero("Days", String.valueOf(b - a), g(Math.round((b - a) / 7.0 * 100) / 100.0) + " weeks");
                    o.row("Monday to Friday", String.valueOf(wd)).row("Saturdays", String.valueOf(sat)).row("Sundays", String.valueOf(sun)).row("Days except Saturdays (holidays not excluded)", String.valueOf(b - a - sat)).note("For festival holidays too, use Add days and working days.");
                });
        c(l, g, "weekday", "Day of the week calculator", "Weekday, ISO week and day of the year")
                .date("d", "Date", 0)
                .f((v, o) -> {
                    LocalDate d = v.p.ad(v.c("d")); int[] b = v.p.fromN(v.c("d"));
                    o.hero(Patro.WEEK_EN[v.p.weekday(v.c("d"))], Patro.WEEK_NE[v.p.weekday(v.c("d"))], "");
                    o.row("ISO week", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + " of " + d.get(IsoFields.WEEK_BASED_YEAR)).row("Day of the AD year", d.getDayOfYear() + " of " + d.lengthOfYear())
                            .row("Day of the BS year", (v.c("d") - v.p.toN(b[0], 1, 1) + 1) + " of " + v.p.yearLength(b[0])).row("Leap year (AD)", d.isLeapYear() ? "yes" : "no");
                });

        g = "Housing and building";
        c(l, g, "concrete", "Concrete calculator", "Volume, cement bags, sand and aggregate")
                .choice("shape", "Shape", 0, "Slab / footing", "Column (round)").num("l", "Length (m) or diameter", "4").num("w", "Width (m)", "3").num("d", "Thickness / height (m)", "0.125").num("n", "How many", "1")
                .choice("mix", "Mix", 1, "M10 (1:3:6)", "M15 (1:2:4)", "M20 (1:1.5:3)", "M25 (1:1:2)")
                .note("Nominal mix by volume; dry volume = wet volume × 1.54. One 50 kg cement bag = 0.0347 m³. 1 m³ = 35.31 cft. Add 5–10 % for waste. Larger works need a designed mix from an engineer.")
                .f((v, o) -> {
                    double vol = (v.c("shape") == 0 ? v.n0("l") * v.n0("w") * v.n0("d") : Math.PI * v.n0("l") * v.n0("l") / 4 * v.n0("d")) * Math.max(1, v.n0("n"));
                    double[][] mx = {{1, 3, 6}, {1, 2, 4}, {1, 1.5, 3}, {1, 1, 2}}; double[] m = mx[v.c("mix")]; double sum = m[0] + m[1] + m[2], dry = vol * 1.54;
                    double cem = dry * m[0] / sum, sand = dry * m[1] / sum, agg = dry * m[2] / sum;
                    o.hero("Concrete", n2(vol) + " m³", n2(vol * 35.3147) + " cft");
                    o.row("Cement", i(Math.ceil(cem / 0.0347)) + " bags (50 kg)").row("Sand", n2(sand) + " m³ · " + n2(sand * 35.3147) + " cft").row("Aggregate (gitti)", n2(agg) + " m³ · " + n2(agg * 35.3147) + " cft").row("Weight (about 2,400 kg/m³)", n2(vol * 2.4) + " tonnes");
                });
        c(l, g, "housecost", "House construction cost (Nepal)", "Cost and materials by area")
                .num("area", "Floor area per storey (sq ft)", "1000").num("floors", "Storeys", "2.5").choice("q", "Finish", 1, "Basic", "Standard", "Premium").num("rate", "Rate per sq ft (Rs, blank = typical)", "")
                .note("Typical contractor rates for RCC frame houses in the Kathmandu valley in 2026 are roughly Rs 3,800 (basic), Rs 4,800 (standard) and Rs 6,500+ (premium) per sq ft; they vary a lot by place and design, so ask local contractors. Materials use common thumb rules: per sq ft, 0.4 bag cement, 4 kg steel, 1.8 cft sand, 1.35 cft aggregate, 8 bricks. A half storey (stair cover, 0.5) counts half. Map approval, design and land are extra.")
                .f((v, o) -> {
                    double[] typ = {3800, 4800, 6500}; double rate = v.has("rate") ? v.n0("rate") : typ[v.c("q")], a = v.n0("area") * v.n0("floors");
                    o.hero("Estimated cost", rs(a * rate), n2(a) + " sq ft at " + rs(rate));
                    o.row("Cement", i(a * 0.4) + " bags").row("Steel (rod)", n2(a * 4 / 1000) + " tonnes").row("Sand", i(a * 1.8) + " cft").row("Aggregate", i(a * 1.35) + " cft").row("Bricks", i(a * 8))
                            .rule().row("Structure (about 45 %)", rs(a * rate * 0.45)).row("Finishing (about 35 %)", rs(a * rate * 0.35)).row("Plumbing and electrical (about 12 %)", rs(a * rate * 0.12)).row("Doors and windows (about 8 %)", rs(a * rate * 0.08));
                });
        c(l, g, "btu", "BTU calculator", "Air conditioner and heater size")
                .num("l", "Room length (ft)", "15").num("w", "Room width (ft)", "12").num("people", "People usually in the room", "2").choice("sun", "Sun", 1, "Shady", "Normal", "Very sunny").choice("kitchen", "", 0, "Not a kitchen", "Kitchen")
                .note("ENERGY STAR guide: about 20 BTU per sq ft; −10 % if shady, +10 % if very sunny, +600 BTU per person above two, +4,000 BTU for a kitchen. 12,000 BTU/h = 1 ton = 3.52 kW.")
                .f((v, o) -> {
                    double a = v.n0("l") * v.n0("w"), b = a * 20 * (v.c("sun") == 0 ? 0.9 : v.c("sun") == 2 ? 1.1 : 1) + Math.max(0, v.n0("people") - 2) * 600 + v.c("kitchen") * 4000;
                    o.hero("Cooling needed", i(b) + " BTU/h", n2(b / 12000) + " ton · " + n2(b * 0.000293071) + " kW");
                    double[] std = {9000, 12000, 18000, 24000}; String pick = "more than 2 tons: use two units or ask an installer";
                    for (double s : std) if (s >= b) { pick = i(s) + " BTU (" + g(s / 12000) + " ton)"; break; }
                    o.row("Room area", n2(a) + " sq ft").row("Nearest standard AC", pick);
                });
        c(l, g, "sqft", "Square footage calculator", "Floor, wall and land area with cost")
                .choice("s", "Shape", 0, "Rectangle", "Circle", "Triangle", "Wall (minus openings)").num("a", "Length / diameter / base (ft)", "20").num("b", "Width / height (ft)", "15").num("open", "Doors and windows to subtract (sq ft)", "0").num("price", "Price per sq ft (optional)", "")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), ar;
                    switch (v.c("s")) { case 1: ar = Math.PI * a * a / 4; break; case 2: ar = a * b / 2; break; case 3: ar = a * b - v.n0("open"); break; default: ar = a * b; }
                    o.hero("Area", n2(ar) + " sq ft", n2(ar * 0.092903) + " m²");
                    o.row("Aana (342.25 sq ft)", n2(ar / 342.25)).row("Dhur (182.25 sq ft)", n2(ar / 182.25)).row("Square yards", n2(ar / 9));
                    if (v.has("price")) o.row("Cost", rs(ar * v.n0("price")));
                });
        c(l, g, "stairs", "Stair calculator", "Risers, treads and stringer length")
                .num("rise", "Total height floor to floor (cm)", "300").num("riser", "Wanted riser height (cm)", "17").num("tread", "Tread depth (cm)", "27")
                .note("Comfort rule: 2 × riser + tread = 60–64 cm. Nepal's building code (NBC 206) and most codes keep risers at or under about 19 cm and treads at least 25 cm in homes.")
                .f((v, o) -> {
                    double h = v.n0("rise"); if (h <= 0 || v.n0("riser") <= 0) { o.err("Enter the height and riser."); return; }
                    int n = (int) Math.ceil(h / v.n0("riser")); double r = h / n, run = (n - 1) * v.n0("tread"), str = Math.sqrt(run * run + h * h);
                    o.hero("Steps (risers)", String.valueOf(n), "each " + n2(r) + " cm high");
                    o.row("Treads", String.valueOf(n - 1)).row("Total run", n2(run / 100) + " m").row("Stringer length", n2(str / 100) + " m").row("Angle", n2(Math.toDegrees(Math.atan(h / run))) + "°")
                            .row("2R + T", n2(2 * r + v.n0("tread")) + " cm " + (2 * r + v.n0("tread") >= 60 && 2 * r + v.n0("tread") <= 64 ? "(comfortable)" : "(outside 60–64)")).row("Riser check", r <= 19 ? "OK (≤ 19 cm)" : "Too steep (over 19 cm)");
                });
        c(l, g, "roofing", "Roofing calculator", "Sloped roof area, sheets and bundles")
                .num("l", "Building length incl. overhang (ft)", "40").num("w", "Width incl. overhang (ft)", "30").num("pitch", "Pitch (rise per 12 of run)", "4").num("sheet", "Area one sheet covers (sq ft, CGI 8 ft ≈ 20)", "20").num("waste", "Waste %", "10")
                .f((v, o) -> {
                    double f = Math.sqrt(1 + Math.pow(v.n0("pitch") / 12, 2)), ar = v.n0("l") * v.n0("w") * f, aw = ar * (1 + v.n0("waste") / 100);
                    o.hero("Roof area", n2(ar) + " sq ft", n2(ar * 0.092903) + " m² · slope " + n2(Math.toDegrees(Math.atan(v.n0("pitch") / 12))) + "°");
                    o.row("With waste", n2(aw) + " sq ft").row("Roofing squares (100 sq ft)", n2(aw / 100)).row("Shingle bundles (3 per square)", i(Math.ceil(aw / 100 * 3)));
                    if (v.n0("sheet") > 0) o.row("Sheets", i(Math.ceil(aw / v.n0("sheet"))));
                });
        c(l, g, "tile", "Tile calculator", "Tiles, boxes and grout for floor or wall")
                .num("l", "Area length (ft)", "12").num("w", "Area width (ft)", "10").num("tl", "Tile length (inches)", "24").num("tw", "Tile width (inches)", "24").num("box", "Tiles per box", "4").num("waste", "Waste %", "10").num("price", "Price per box (optional)", "")
                .f((v, o) -> {
                    double ar = v.n0("l") * v.n0("w"), t = v.n0("tl") * v.n0("tw") / 144; if (t <= 0) { o.err("Enter the tile size."); return; }
                    double n = Math.ceil(ar / t * (1 + v.n0("waste") / 100)), boxes = v.n0("box") > 0 ? Math.ceil(n / v.n0("box")) : Double.NaN;
                    o.hero("Tiles needed", i(n), v.n0("box") > 0 ? i(boxes) + " boxes" : "");
                    o.row("Area", n2(ar) + " sq ft").row("One tile covers", n2(t) + " sq ft").row("Grout (about 0.25 kg per sq ft)", n2(ar * 0.25) + " kg");
                    if (v.has("price") && v.n0("box") > 0) o.row("Cost", rs(boxes * v.n0("price")));
                });
        c(l, g, "mulch", "Mulch calculator", "Cubic yards, cubic feet and bags")
                .num("l", "Length (ft)", "20").num("w", "Width (ft)", "10").num("d", "Depth (inches)", "3").num("bag", "Bag size (cu ft)", "2")
                .f((v, o) -> {
                    double cf = v.n0("l") * v.n0("w") * v.n0("d") / 12;
                    o.hero("Mulch", n2(cf / 27) + " cubic yards", n2(cf) + " cu ft · " + n2(cf * 0.0283168) + " m³");
                    if (v.n0("bag") > 0) o.row("Bags", i(Math.ceil(cf / v.n0("bag"))));
                });
        c(l, g, "gravel", "Gravel calculator", "Volume, weight and cost")
                .num("l", "Length (m)", "10").num("w", "Width (m)", "3").num("d", "Depth (cm)", "10").num("dens", "Density (t/m³, gravel ≈ 1.6)", "1.6").num("price", "Price per cft (optional)", "")
                .f((v, o) -> {
                    double m3 = v.n0("l") * v.n0("w") * v.n0("d") / 100;
                    o.hero("Gravel", n2(m3) + " m³", n2(m3 * 35.3147) + " cft · " + n2(m3 * v.n0("dens")) + " tonnes");
                    if (v.has("price")) o.row("Cost", rs(m3 * 35.3147 * v.n0("price")));
                    o.note("A 6-wheel tipper usually carries about 100–150 cft.");
                });

        g = "Measurements and science";
        c(l, g, "conversion", "Conversion calculator", "Units of length, weight, area and more").link("units");
        c(l, g, "height", "Height calculator", "A child's likely adult height")
                .choice("sex", "Child", 0, "Boy", "Girl").num("f", "Father's height (cm)", "170").num("m", "Mother's height (cm)", "156")
                .note("Mid-parental method (Tanner): boys (father + mother + 13) ÷ 2, girls (father + mother − 13) ÷ 2; about 95 % of children end within ±8.5 cm. Nutrition matters: see a health worker if your child's growth falls off the chart.")
                .f((v, o) -> {
                    double h = (v.n0("f") + v.n0("m") + (v.c("sex") == 0 ? 13 : -13)) / 2;
                    o.hero("Likely adult height", i(h) + " cm", ft(h));
                    o.row("Range (±8.5 cm)", i(h - 8.5) + "–" + i(h + 8.5) + " cm");
                });
        c(l, g, "gdp", "GDP calculator", "Expenditure and income approaches")
                .choice("m", "Approach", 0, "Expenditure", "Income").num("a", "Consumption (C) or wages", "4500").num("b", "Investment (I) or rent", "1500").num("c2", "Government (G) or interest", "1100").num("d", "Exports (X) or profits", "400").num("e", "Imports (M) or indirect taxes less subsidies", "1700").num("f", "Depreciation (income approach only)", "0").num("pop", "Population (optional, for per head)", "")
                .note("GDP = C + I + G + (X − M), or wages + rent + interest + profits + indirect taxes − subsidies + depreciation. Use the same units throughout (e.g. Rs arba).")
                .f((v, o) -> {
                    double gdp = v.c("m") == 0 ? v.n0("a") + v.n0("b") + v.n0("c2") + v.n0("d") - v.n0("e") : v.n0("a") + v.n0("b") + v.n0("c2") + v.n0("d") + v.n0("e") + v.n0("f");
                    o.hero("GDP", n2(gdp), "");
                    if (v.c("m") == 0) o.row("Net exports", n2(v.n0("d") - v.n0("e")));
                    if (v.has("pop") && v.n0("pop") > 0) o.row("Per head", n2(gdp / v.n0("pop")));
                });
        c(l, g, "density", "Density calculator", "Solve density, mass or volume")
                .choice("solve", "Find", 0, "Density", "Mass", "Volume").num("m", "Mass (kg)", "10").num("v", "Volume (m³)", "0.004").num("d", "Density (kg/m³)", "")
                .f((v, o) -> {
                    int mode = v.c("solve");
                    if ((mode != 1 && !(v.n0("m") > 0)) || (mode != 2 && !(v.n0("v") > 0)) || (mode != 0 && !(v.n0("d") > 0))) {
                        o.err("Enter positive values for the two known quantities."); return;
                    }
                    if (mode == 0) { double d = v.n0("m") / v.n0("v"); o.hero("Density", g(d) + " kg/m³", g(d / 1000) + " g/cm³"); }
                    else if (v.c("solve") == 1) o.hero("Mass", g(v.n0("d") * v.n0("v")) + " kg", "");
                    else o.hero("Volume", g(v.n0("m") / v.n0("d")) + " m³", g(v.n0("m") / v.n0("d") * 1000) + " litres");
                    o.note("Water 1,000 · steel 7,850 · concrete 2,400 · gold 19,300 kg/m³.");
                });
        c(l, g, "mass", "Mass calculator", "From force, weight or density")
                .choice("from", "From", 0, "Force and acceleration", "Weight (N)", "Density and volume").num("a", "Force (N), weight (N) or density (kg/m³)", "100").num("b", "Acceleration (m/s²) or volume (m³)", "2")
                .f((v, o) -> {
                    if (!(v.n0("a") > 0) || (v.c("from") != 1 && !(v.n0("b") > 0))) { o.err("Enter positive input values."); return; }
                    double m = v.c("from") == 0 ? v.n0("a") / v.n0("b") : v.c("from") == 1 ? v.n0("a") / 9.80665 : v.n0("a") * v.n0("b");
                    o.hero("Mass", g(m) + " kg", n2(m * 2.20462) + " lb");
                });
        c(l, g, "weightcalc", "Weight calculator", "Weight on the Moon and planets")
                .num("kg", "Mass (kg)", "60")
                .f((v, o) -> {
                    String[] p = {"Sun", "Mercury", "Venus", "Moon", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto"}; double[] gr = {274, 3.70, 8.87, 1.62, 3.71, 24.79, 10.44, 8.69, 11.15, 0.62};
                    o.hero("Weight on Earth", n2(v.n0("kg") * 9.80665) + " N", "feels like " + n2(v.n0("kg")) + " kg");
                    for (int k = 0; k < p.length; k++) o.row(p[k], "feels like " + n2(v.n0("kg") * gr[k] / 9.80665) + " kg");
                });
        c(l, g, "speed", "Speed calculator", "Solve speed, distance or time")
                .choice("solve", "Find", 0, "Speed", "Distance", "Time").num("d", "Distance (km)", "200").num("t", "Time (hours)", "4.5").num("s", "Speed (km/h)", "")
                .f((v, o) -> {
                    int mode = v.c("solve");
                    if ((mode == 0 && (v.n0("d") < 0 || !(v.n0("t") > 0)))
                            || (mode == 1 && (v.n0("s") < 0 || v.n0("t") < 0))
                            || (mode == 2 && (v.n0("d") < 0 || !(v.n0("s") > 0)))) {
                        o.err("Use non-negative distances, times and speeds; a divisor must be positive."); return;
                    }
                    if (mode == 0) { double s = v.n0("d") / v.n0("t"); o.hero("Speed", n2(s) + " km/h", n2(s / 3.6) + " m/s · " + n2(s / 1.609344) + " mph"); }
                    else if (v.c("solve") == 1) o.hero("Distance", n2(v.n0("s") * v.n0("t")) + " km", "");
                    else o.hero("Time", hm(v.n0("d") / v.n0("s") * 60), "");
                });
        c(l, g, "molarity", "Molarity calculator", "Concentration, mass and dilution")
                .choice("m", "", 0, "Mass needed", "Molarity of a solution", "Dilution C₁V₁ = C₂V₂").text("f", "Formula (for molar mass)", "NaCl").num("c", "Molarity (mol/L) or C₁", "0.5").num("vol", "Volume (mL) or V₁", "250").num("mass", "Mass dissolved (g) or C₂", "0.1")
                .f((v, o) -> {
                    if (!(v.n0("vol") > 0)) { o.err("Enter a positive solution volume."); return; }
                    if (v.c("m") == 2) {
                        if (!(v.n0("mass") > 0) || v.n0("c") < v.n0("mass")) { o.err("The target concentration must be positive and no greater than the original concentration."); return; }
                        double v2 = v.n0("c") * v.n0("vol") / v.n0("mass");
                        o.hero("Final volume V₂", n2(v2) + " mL", "Make up to this final volume, not a separately measured solvent volume."); return;
                    }
                    if ((v.c("m") == 0 && v.n0("c") < 0) || (v.c("m") == 1 && v.n0("mass") < 0)) { o.err("Concentration and mass cannot be negative."); return; }
                    try {
                        double mw = molarMass(v.s("f"));
                        if (v.c("m") == 0) o.hero("Mass to dissolve", g(Math.round(v.n0("c") * v.n0("vol") / 1000 * mw * 1e4) / 1e4) + " g", "Molar mass " + n2(mw) + " g/mol");
                        else o.hero("Molarity", g(Math.round(v.n0("mass") / mw / (v.n0("vol") / 1000) * 1e4) / 1e4) + " mol/L", "Molar mass " + n2(mw) + " g/mol");
                    } catch (IllegalArgumentException e) { o.err(e.getMessage()); }
                });
        c(l, g, "molweight", "Molecular weight calculator", "Molar mass and element percentages")
                .text("f", "Chemical formula", "C6H12O6")
                .note("IUPAC standard atomic weights (abridged). Brackets and hydrates work: Ca(OH)2, CuSO4·5H2O (or CuSO4.5H2O).")
                .f((v, o) -> {
                    try {
                        Map<String, Double> m = formula(v.s("f")); double t = molarMass(v.s("f"));
                        o.hero("Molar mass", n2(t) + " g/mol", "");
                        for (Map.Entry<String, Double> e : m.entrySet()) o.row(e.getKey() + " × " + g(e.getValue()), pct(MASS.get(e.getKey()) * e.getValue() / t * 100));
                    } catch (IllegalArgumentException e) { o.err(e.getMessage()); }
                });
        c(l, g, "roman", "Roman numeral converter", "Numbers ↔ Roman numerals")
                .text("x", "Number (1–3999) or Roman numeral", "2083")
                .f((v, o) -> {
                    String s = Nepali.ascii(v.s("x")).trim();
                    if (s.matches("\\d+")) { int n = Integer.parseInt(s); if (n < 1 || n > 3999) { o.err("Roman numerals go from 1 to 3999."); return; } o.hero("Roman", roman(n), ""); }
                    else { int n = fromRoman(s); if (n < 0) { o.err("That isn't a standard Roman numeral."); return; } o.hero("Number", String.valueOf(n), ""); }
                });

        g = "Electronics and circuits";
        c(l, g, "neabill", "Electricity bill calculator", "NEA household bill").link("nea");
        c(l, g, "vdrop", "Voltage drop calculator", "Wire size, length and current")
                .choice("ph", "Supply", 0, "Single phase 230 V", "Three phase 400 V").choice("mat", "Wire", 0, "Copper", "Aluminium").num("mm", "Wire size (mm²)", "2.5").num("len", "One-way length (m)", "30").num("amp", "Current (A)", "16")
                .note("Drop = 2 × length × current × resistivity ÷ area (single phase), √3 instead of 2 for three phase. Resistivity at 20 °C: copper 0.0172, aluminium 0.0282 Ω·mm²/m. This is a simple resistive model, not a wiring compliance or safety check.")
                .f((v, o) -> {
                    double rho = v.c("mat") == 0 ? 0.0172 : 0.0282, k = v.c("ph") == 0 ? 2 : Math.sqrt(3), vs = v.c("ph") == 0 ? 230 : 400;
                    if (!(v.n0("mm") > 0) || v.n0("len") < 0 || v.n0("amp") < 0) { o.err("Enter positive wire area and non-negative length and current."); return; }
                    double d = k * v.n0("len") * v.n0("amp") * rho / v.n0("mm"), p = d / vs * 100;
                    if (!(d < vs)) { o.err("Estimated drop reaches the supply voltage; these inputs are outside the useful model range."); return; }
                    o.hero("Voltage drop", n2(d) + " V", pct(p) + " of nominal voltage · estimate only");
                    o.row("Voltage at the load", n2(vs - d) + " V").row("Power lost in the wire", n2(d * v.n0("amp") * (v.c("ph") == 0 ? 1 : Math.sqrt(3))) + " W");
                });
        c(l, g, "resistor", "Resistor calculator", "4-band colour code, series and parallel")
                .choice("b1", "Band 1", 1, COLORS).choice("b2", "Band 2", 0, COLORS).choice("mul", "Multiplier", 2, "Black ×1", "Brown ×10", "Red ×100", "Orange ×1k", "Yellow ×10k", "Green ×100k", "Blue ×1M", "Violet ×10M", "Gold ×0.1", "Silver ×0.01")
                .choice("tol", "Tolerance", 0, "Gold ±5 %", "Silver ±10 %", "Brown ±1 %", "Red ±2 %", "None ±20 %").list("net", "Series / parallel: resistor values in Ω", "100, 220, 470")
                .f((v, o) -> {
                    double[] mul = {1, 10, 100, 1e3, 1e4, 1e5, 1e6, 1e7, 0.1, 0.01}; double[] tol = {5, 10, 1, 2, 20};
                    double r = (v.c("b1") * 10 + v.c("b2")) * mul[v.c("mul")], t = tol[v.c("tol")];
                    o.hero("Resistance", ohms(r), "±" + g(t) + " % (" + ohms(r * (1 - t / 100)) + " – " + ohms(r * (1 + t / 100)) + ")");
                    double[] x = nums(v.s("net"));
                    if (x.length > 0) { double s = 0, p = 0; for (double d : x) { s += d; p += 1 / d; } o.rule().row("In series", ohms(s)).row("In parallel", ohms(1 / p)); }
                });
        c(l, g, "ohm", "Ohm's law calculator", "Any two of V, I, R, P")
                .num("v", "Voltage V (volts)", "230").num("i", "Current I (amps)", "").num("r", "Resistance R (ohms)", "").num("p", "Power P (watts)", "1000")
                .note("V = I × R, P = V × I. Leave the two you don't know blank.")
                .f((v, o) -> {
                    double V = v.n("v"), I = v.n("i"), R = v.n("r"), P = v.n("p"); int known = (Double.isNaN(V) ? 0 : 1) + (Double.isNaN(I) ? 0 : 1) + (Double.isNaN(R) ? 0 : 1) + (Double.isNaN(P) ? 0 : 1);
                    if (known != 2) { o.err("Fill exactly two of the four."); return; }
                    if (!Double.isNaN(V) && !Double.isNaN(I)) { R = V / I; P = V * I; }
                    else if (!Double.isNaN(V) && !Double.isNaN(R)) { I = V / R; P = V * I; }
                    else if (!Double.isNaN(V)) { I = P / V; R = V / I; }
                    else if (!Double.isNaN(I) && !Double.isNaN(R)) { V = I * R; P = V * I; }
                    else if (!Double.isNaN(I)) { V = P / I; R = V / I; }
                    else { I = Math.sqrt(P / R); V = I * R; }
                    o.hero("Results", g(Math.round(V * 1e4) / 1e4) + " V · " + g(Math.round(I * 1e4) / 1e4) + " A", "");
                    o.row("Voltage", g(Math.round(V * 1e4) / 1e4) + " V").row("Current", g(Math.round(I * 1e4) / 1e4) + " A").row("Resistance", ohms(Math.round(R * 1e4) / 1e4)).row("Power", g(Math.round(P * 1e4) / 1e4) + " W");
                });
        c(l, g, "appliance", "Electricity calculator", "What an appliance costs to run")
                .num("w", "Power (watts)", "1500").num("h", "Hours a day", "2").num("days", "Days a month", "30").num("rate", "Price per unit (Rs/kWh)", "11")
                .note("1 unit = 1 kWh. Check the wattage on the label. NEA's price per unit depends on your total use; use the Electricity bill tool to estimate tiered charges.")
                .f((v, o) -> {
                    double kwh = v.n0("w") * v.n0("h") * v.n0("days") / 1000;
                    o.hero("Cost a month", rs(kwh * v.n0("rate")), n2(kwh) + " units (kWh)");
                    o.row("Per day", rs(kwh / Math.max(1, v.n0("days")) * v.n0("rate"))).row("Per year", rs(kwh * 12 * v.n0("rate"))).row("Per hour of use", rs(v.n0("w") / 1000 * v.n0("rate")));
                });

        g = "Internet";
        c(l, g, "subnet", "Subnet calculator", "IPv4 CIDR and IPv6 prefixes")
                .text("ip", "Address with prefix", "192.168.1.130/26")
                .f((v, o) -> {
                    String s = v.s("ip").trim(); String[] p = s.split("/");
                    try {
                        if (s.contains(":")) {
                            byte[] b = java.net.InetAddress.getByName(p[0]).getAddress(); if (b.length != 16) throw new IllegalArgumentException();
                            int pre = p.length > 1 ? Integer.parseInt(p[1]) : 64; if (pre < 0 || pre > 128) throw new IllegalArgumentException();
                            BigInteger a = new BigInteger(1, b), mask = BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE).shiftRight(pre).not().and(BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE));
                            BigInteger net = a.and(mask), last = net.or(mask.not().and(BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE)));
                            o.hero("Network", v6(net) + "/" + pre, "");
                            o.row("First address", v6(net)).row("Last address", v6(last)).row("Addresses", BigInteger.ONE.shiftLeft(128 - pre).toString());
                            if (pre <= 64) o.row("/64 subnets inside", BigInteger.ONE.shiftLeft(64 - pre).toString());
                            return;
                        }
                        String[] q = p[0].split("\\."); if (q.length != 4) throw new IllegalArgumentException();
                        long a = 0; for (String x : q) { int n = Integer.parseInt(x); if (n < 0 || n > 255) throw new IllegalArgumentException(); a = a << 8 | n; }
                        int pre = p.length > 1 ? Integer.parseInt(p[1]) : 24; if (pre < 0 || pre > 32) throw new IllegalArgumentException();
                        long mask = pre == 0 ? 0 : 0xFFFFFFFFL << (32 - pre) & 0xFFFFFFFFL, net = a & mask, bc = net | (~mask & 0xFFFFFFFFL);
                        long hosts = pre >= 31 ? (pre == 32 ? 1 : 2) : (1L << (32 - pre)) - 2;
                        o.hero("Network", v4(net) + "/" + pre, hosts + " usable hosts");
                        o.row("Subnet mask", v4(mask)).row("Wildcard mask", v4(~mask & 0xFFFFFFFFL)).row("Broadcast", v4(bc)).row("First host", pre >= 31 ? v4(net) : v4(net + 1)).row("Last host", pre >= 31 ? v4(bc) : v4(bc - 1))
                                .row("Class / type", (a >>> 24 < 128 ? "A" : a >>> 24 < 192 ? "B" : a >>> 24 < 224 ? "C" : "D/E") + (isPrivate(a) ? " · private" : " · public")).row("Binary mask", Long.toBinaryString(mask | 0x100000000L).substring(1).replaceAll("(.{8})(?!$)", "$1."));
                    } catch (Exception e) { o.err("Write an address like 192.168.1.10/24 or 2001:db8::/48."); }
                });
        c(l, g, "password", "Password generator", "Strong random passwords")
                .num("len", "Length", "16").choice("set", "Characters", 3, "Letters", "Letters + digits", "Letters, digits, symbols", "All, no look-alikes (0 O l 1)").num("n", "How many", "5")
                .note("Made on your phone with a secure random generator; nothing is sent or saved. Edit any field for new ones. Use a password manager to keep them.")
                .f((v, o) -> {
                    String lo = "abcdefghijklmnopqrstuvwxyz", up = lo.toUpperCase(Locale.ROOT), dg = "0123456789", sy = "!@#$%^&*()-_=+[]{};:,.?/";
                    String[] sets = {lo + up, lo + up + dg, lo + up + dg + sy, "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#$%^&*-_=+?"};
                    String cs = sets[v.c("set")]; int len = (int) Math.max(4, Math.min(128, v.n0("len"))), n = (int) Math.max(1, Math.min(20, v.n0("n")));
                    SecureRandom r = new SecureRandom();
                    for (int k = 0; k < n; k++) { StringBuilder b = new StringBuilder(); for (int j = 0; j < len; j++) b.append(cs.charAt(r.nextInt(cs.length()))); if (k == 0) o.hero("Password", b.toString(), ""); else o.row(String.valueOf(k + 1), b.toString()); }
                    double bits = len * Math.log(cs.length()) / Math.log(2);
                    o.heroSmall = i(bits) + " bits of entropy · " + (bits >= 80 ? "very strong" : bits >= 60 ? "strong" : bits >= 40 ? "fair" : "weak");
                });
        c(l, g, "base64", "Base64 encode / decode", "Text to Base64 and back")
                .choice("m", "", 0, "Encode", "Decode").choice("url", "", 0, "Standard", "URL-safe").list("x", "Text", "नमस्ते Nepal")
                .f((v, o) -> {
                    try {
                        if (v.c("m") == 0) { byte[] b = v.s("x").getBytes(StandardCharsets.UTF_8); o.hero("Base64", v.c("url") == 1 ? java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b) : java.util.Base64.getEncoder().encodeToString(b), b.length + " bytes in"); }
                        else { String s = v.s("x").trim().replaceAll("\\s", ""); byte[] b = v.c("url") == 1 || s.contains("-") || s.contains("_") ? java.util.Base64.getUrlDecoder().decode(s) : java.util.Base64.getDecoder().decode(s); o.hero("Text", new String(b, StandardCharsets.UTF_8), b.length + " bytes"); }
                    } catch (IllegalArgumentException e) { o.err("That isn't valid Base64."); }
                });
        c(l, g, "checksum", "Checksum calculator", "MD5, SHA-1, SHA-256, SHA-512 and CRC32 of text")
                .list("x", "Text", "hello")
                .note("Hashes the text exactly as typed, in UTF-8. To check a downloaded file, compare its SHA-256 with the one the site publishes (as this site does for its APKs).")
                .f((v, o) -> {
                    byte[] b = v.s("x").getBytes(StandardCharsets.UTF_8);
                    try {
                        o.hero("SHA-256", hex(MessageDigest.getInstance("SHA-256").digest(b)), b.length + " bytes");
                        o.row("MD5", hex(MessageDigest.getInstance("MD5").digest(b))).row("SHA-1", hex(MessageDigest.getInstance("SHA-1").digest(b))).row("SHA-512", hex(MessageDigest.getInstance("SHA-512").digest(b)));
                        java.util.zip.CRC32 crc = new java.util.zip.CRC32(); crc.update(b); o.row("CRC32", String.format("%08x", crc.getValue()));
                    } catch (java.security.NoSuchAlgorithmException e) { o.err("Hashing isn't available."); }
                });
        c(l, g, "engagement", "Engagement calculator", "Social media engagement rate")
                .num("likes", "Likes / reactions", "450").num("comments", "Comments", "35").num("shares", "Shares", "20").num("saves", "Saves", "15").num("followers", "Followers", "12000").num("reach", "Reach or views (optional)", "")
                .note("By followers: interactions ÷ followers × 100. 1–3 % is common; over 5 % is high. By reach uses the people who actually saw the post.")
                .f((v, o) -> {
                    double t = v.n0("likes") + v.n0("comments") + v.n0("shares") + v.n0("saves"); if (v.n0("followers") <= 0) { o.err("Enter followers."); return; }
                    o.hero("Engagement rate", pct(t / v.n0("followers") * 100), i(t) + " interactions");
                    if (v.has("reach") && v.n0("reach") > 0) o.row("By reach", pct(t / v.n0("reach") * 100));
                });
        c(l, g, "datausage", "Data usage calculator", "How much mobile data you use")
                .num("web", "Browsing (hours a day)", "1").num("social", "Social media (hours)", "2").num("sd", "Video, standard quality (hours)", "0.5").num("hd", "Video, HD (hours)", "0").num("music", "Music streaming (hours)", "1").num("call", "Video calls (hours)", "0.5")
                .note("Rough averages per hour: browsing 60 MB, social media 150 MB (short video apps can use 500+), SD video 700 MB, HD video 3 GB, music 70 MB, video calls 500 MB.")
                .f((v, o) -> {
                    double mb = v.n0("web") * 60 + v.n0("social") * 150 + v.n0("sd") * 700 + v.n0("hd") * 3000 + v.n0("music") * 70 + v.n0("call") * 500;
                    o.hero("Data a month", n2(mb * 30 / 1000) + " GB", n2(mb) + " MB a day");
                    o.row("A week", n2(mb * 7 / 1000) + " GB");
                });
        c(l, g, "bandwidth", "Bandwidth calculator", "Download time and website traffic")
                .choice("m", "", 0, "Download time", "Website bandwidth").num("size", "File size (MB) or page size (MB)", "1500").num("speed", "Speed (Mbps)", "50").num("visits", "Visitors a month", "10000").num("pages", "Pages per visit", "3")
                .f((v, o) -> {
                    if (v.c("m") == 0) { if (v.n0("speed") <= 0) { o.err("Enter the speed."); return; } double s = v.n0("size") * 8 / v.n0("speed"); o.hero("Download time", s >= 3600 ? hm(s / 60) : s >= 60 ? i(s / 60) + " min " + i(s % 60) + " s" : n2(s) + " s", "at full speed; real speeds are often 70–90 %"); }
                    else { double gb = v.n0("visits") * v.n0("pages") * v.n0("size") / 1000, mbps = gb * 1000 * 8 / (30 * 86400); o.hero("Bandwidth a month", n2(gb) + " GB", "average " + n2(mbps) + " Mbps"); o.row("Peak (about 3× average)", n2(mbps * 3) + " Mbps"); }
                });
        c(l, g, "urlencode", "URL encode / decode", "Percent-encoding and query strings")
                .choice("m", "", 0, "Encode", "Decode").list("x", "Text or URL", "https://example.com/search?q=नेपाल पात्रो&page=2")
                .f((v, o) -> {
                    try {
                        if (v.c("m") == 0) o.hero("Encoded", java.net.URLEncoder.encode(v.s("x"), "UTF-8").replace("+", "%20"), "");
                        else {
                            String d = java.net.URLDecoder.decode(v.s("x").trim(), "UTF-8"); o.hero("Decoded", d, "");
                            int q = d.indexOf('?'); if (q >= 0) for (String kv : d.substring(q + 1).split("&")) { int e = kv.indexOf('='); o.row(e < 0 ? kv : kv.substring(0, e), e < 0 ? "" : kv.substring(e + 1)); }
                        }
                    } catch (Exception e) { o.err("That text can't be decoded (check the % signs)."); }
                });

        g = "Everyday";
        c(l, g, "gpacalc", "GPA calculator", "SEE and NEB grades").link("gpa");
        c(l, g, "grade", "Grade calculator", "Weighted average and the final exam score you need")
                .list("x", "One line per item: score %, weight %", "78, 20\n85, 20\n72, 20").num("final", "Final exam weight %", "40").num("target", "Grade you want overall %", "80")
                .f((v, o) -> {
                    double s = 0, w = 0; for (String line : v.s("x").split("\n")) { double[] n = nums(line); if (n.length >= 2) { s += n[0] * n[1]; w += n[1]; } }
                    if (w <= 0) { o.err("Enter score, weight on each line."); return; }
                    double cur = s / w, fw = v.n0("final"), need = (v.n0("target") * (w + fw) - s) / fw;
                    o.hero("Current average", pct(cur), "over " + g(w) + " % of the course");
                    if (fw > 0) o.row("Needed in the final", need > 100 ? pct(need) + " (not possible)" : need < 0 ? "0 % (already there)" : pct(need));
                });
        c(l, g, "tip", "Tip calculator", "Tip and split the bill")
                .num("bill", "Bill", "3500").num("tip", "Tip %", "10").num("people", "People", "4").choice("round", "", 0, "Exact", "Round each share up")
                .note("Use the amount on your actual bill. A tip is optional; this calculator does not decide whether any fee or tax is owed.")
                .f((v, o) -> {
                    double n = v.n0("people");
                    if (n < 1 || n != Math.rint(n) || v.n0("bill") < 0 || v.n0("tip") < 0) { o.err("Enter a positive whole group size, a non-negative bill and an optional non-negative tip."); return; }
                    double t = v.n0("bill") * v.n0("tip") / 100, tot = v.n0("bill") + t, each = v.c("round") == 1 ? Math.ceil(tot / n / 10) * 10 : tot / n;
                    o.hero("Each person pays", rs(each), "Total " + rs(tot));
                    o.row("Tip", rs(t));
                    if (v.c("round") == 1) o.row("Extra collected after rounding", rs(each*n - tot));
                });
        c(l, g, "sleep", "Sleep calculator", "Bedtimes or wake-up times by 90-minute cycles")
                .choice("m", "", 0, "I want to wake up at", "I'm going to bed at").text("t", "Time", "6:00 am").num("fall", "Minutes to fall asleep", "15")
                .note("Uses 90-minute planning blocks, not a measurement or prediction of your sleep stages. Sleep cycles and individual needs vary.")
                .f((v, o) -> {
                    long t = secs(v.s("t")); if (!validClock(t)) { o.err("Write a time like 6:00 am or 22:30."); return; }
                    if (v.n0("fall") < 0 || v.n0("fall") > 180) { o.err("Enter a settling allowance from 0 to 180 minutes."); return; }
                    long f = Math.round(v.n0("fall") * 60);
                    if (v.c("m") == 0) { o.hero("Go to bed at", clock12(t - 6 * 5400 - f) + " or " + clock12(t - 5 * 5400 - f), "for 9 h or 7 h 30 min of sleep"); for (int k = 6; k >= 3; k--) o.row(k + " cycles (" + hm(k * 90) + ")", clock12(t - k * 5400 - f)); }
                    else { o.hero("Wake up at", clock12(t + f + 5 * 5400) + " or " + clock12(t + f + 6 * 5400), "after 7 h 30 min or 9 h"); for (int k = 3; k <= 6; k++) o.row(k + " cycles (" + hm(k * 90) + ")", clock12(t + f + k * 5400)); }
                });
        c(l, g, "bra", "Bra size calculator", "US, UK and EU sizes")
                .num("under", "Underbust (cm)", "76").num("bust", "Fullest bust (cm)", "90")
                .note("Band: underbust in inches rounded to the nearest even number (UK/US); EU band is the underbust in cm rounded to the nearest 5. Cup: each inch (UK/US) or 2 cm (EU) of difference is one cup. Sizes vary by brand; try before buying.")
                .f((v, o) -> {
                    double ui = v.n0("under") / 2.54, bi = v.n0("bust") / 2.54; if (ui <= 0 || bi <= ui) { o.err("The bust must be larger than the underbust."); return; }
                    int band = (int) (Math.round(ui / 2) * 2), diff = (int) Math.round(bi - band);
                    String[] uk = {"AA", "A", "B", "C", "D", "DD", "E", "F", "FF", "G", "GG", "H"}, us = {"AA", "A", "B", "C", "D", "DD/E", "DDD/F", "G", "H", "I", "J", "K"}, eu = {"AA", "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K"};
                    int k = Math.max(0, Math.min(uk.length - 1, diff)); int euBand = (int) (Math.round(v.n0("under") / 5) * 5), ek = (int) Math.max(0, Math.min(eu.length - 1, Math.round((v.n0("bust") - v.n0("under") - 10) / 2)));
                    o.hero("UK size", band + uk[k], "");
                    o.row("US size", band + us[k]).row("EU size", euBand + eu[ek]).row("Sister sizes (UK)", (band - 2) + uk[Math.min(uk.length - 1, k + 1)] + ", " + (band + 2) + uk[Math.max(0, k - 1)]);
                });
        c(l, g, "shoe", "Shoe size conversion", "US, UK, EU and foot length")
                .choice("sex", "", 0, "Men", "Women").num("cm", "Foot length (cm, heel to longest toe)", "26")
                .note("Approximate adult sizes from foot length (standard Brannock-based tables). Brands differ; measure in the evening, standing.")
                .f((v, o) -> {
                    double[][] men = {{24.1, 6, 5.5, 39}, {24.4, 6.5, 6, 39}, {24.8, 7, 6.5, 40}, {25.4, 7.5, 7, 40.5}, {25.7, 8, 7.5, 41}, {26.0, 8.5, 8, 42}, {26.7, 9, 8.5, 42.5}, {27.0, 9.5, 9, 43}, {27.3, 10, 9.5, 44}, {27.9, 10.5, 10, 44.5}, {28.3, 11, 10.5, 45}, {28.6, 11.5, 11, 45.5}, {29.4, 12, 11.5, 46}, {30.2, 13, 12.5, 47.5}};
                    double[][] wom = {{22.5, 5.5, 3.5, 36}, {22.9, 6, 4, 36.5}, {23.5, 6.5, 4.5, 37}, {23.8, 7, 5, 37.5}, {24.1, 7.5, 5.5, 38}, {24.6, 8, 6, 38.5}, {25.1, 8.5, 6.5, 39}, {25.4, 9, 7, 40}, {25.9, 9.5, 7.5, 40.5}, {26.2, 10, 8, 41}, {26.7, 10.5, 8.5, 42}};
                    double[][] t = v.c("sex") == 0 ? men : wom; double cm = v.n0("cm"); double[] best = t[0];
                    for (double[] r : t) if (Math.abs(r[0] - cm) < Math.abs(best[0] - cm)) best = r;
                    o.hero("EU size", g(best[3]), "");
                    o.row("US", g(best[1])).row("UK", g(best[2])).row("Mondopoint (mm)", i(cm * 10));
                    if (cm < t[0][0] - 1 || cm > t[t.length - 1][0] + 1) o.note("Outside the usual adult range; check a children's or specialist chart.");
                });
        c(l, g, "golf", "Golf handicap calculator", "World Handicap System index")
                .list("x", "One round per line: score, course rating, slope", "88, 71.2, 128\n92, 70.5, 125\n85, 71.2, 128\n90, 72.0, 131\n87, 70.5, 125")
                .num("slope", "Course you'll play: slope", "125").num("cr", "…course rating", "70.5").num("par", "…par", "72")
                .note("WHS: differential = (113 ÷ slope) × (score − course rating). With 20 rounds the index is the average of the best 8; fewer rounds use the WHS table (3 rounds: best 1 − 2.0, and so on).")
                .f((v, o) -> {
                    List<Double> d = new ArrayList<>(); for (String line : v.s("x").split("\n")) { double[] n = nums(line); if (n.length >= 3 && n[2] > 0) d.add((113 / n[2]) * (n[0] - n[1])); }
                    double[] a = new double[d.size()]; for (int k = 0; k < a.length; k++) a[k] = d.get(k);
                    double hi = handicapIndex(a); if (Double.isNaN(hi)) { o.err("Enter at least 3 rounds."); return; }
                    o.hero("Handicap index", g(hi), a.length + " rounds");
                    o.row("Course handicap", i(hi * v.n0("slope") / 113 + (v.n0("cr") - v.n0("par"))));
                    for (int k = 0; k < a.length; k++) o.row("Round " + (k + 1) + " differential", g(Math.round(a[k] * 10) / 10.0));
                });

        g = "Weather";
        c(l, g, "windchill", "Wind chill calculator", "How cold the wind makes it feel")
                .num("t", "Air temperature (°C)", "-5").num("v", "Wind speed (km/h)", "30")
                .note("NWS / Environment Canada formula (2001), valid at 10 °C or colder with wind over 4.8 km/h. Frostbite in 30 minutes or less below about −27 °C wind chill.")
                .f((v, o) -> {
                    if (v.n0("t") > 10 || v.n0("v") <= 4.8) { o.hero("Feels like", n2(v.n0("t")) + " °C", "Wind chill applies only at 10 °C or colder with wind over 4.8 km/h"); return; }
                    double w = windChill(v.n0("t"), v.n0("v"));
                    o.hero("Feels like", n2(w) + " °C", w <= -48 ? "Extreme: frostbite in 2–5 minutes" : w <= -40 ? "Very high risk: frostbite in 5–10 minutes" : w <= -27 ? "High risk: frostbite in 10–30 minutes" : w <= -10 ? "Moderate: cover up" : "Low risk");
                    o.row("In °F", n2(w * 9 / 5 + 32));
                });
        c(l, g, "heatindex", "Heat index calculator", "How hot humidity makes it feel")
                .num("t", "Air temperature (°C)", "34").num("rh", "Relative humidity %", "70")
                .note("NOAA's Rothfusz regression. Caution 27–32 °C, extreme caution 32–39 °C, danger 39–51 °C, extreme danger above.")
                .f((v, o) -> {
                    if (v.n0("rh") < 0 || v.n0("rh") > 100) { o.err("Relative humidity must be 0–100%."); return; }
                    if (v.n0("t") < 20 || v.n0("t") > 50) { o.err("Use this hot-weather estimate only from 20 to 50 °C."); return; }
                    double h = heatIndex(v.n0("t"), v.n0("rh"));
                    o.hero("Feels like", n2(h) + " °C", h >= 51 ? "Extreme danger: heat stroke likely" : h >= 39 ? "Danger: heat exhaustion likely" : h >= 32 ? "Extreme caution" : h >= 27 ? "Caution: fatigue possible" : "Below chart's caution band; not a safety assessment");
                    o.row("In °F", n2(h * 9 / 5 + 32));
                });
        c(l, g, "dewpoint", "Dew point calculator", "Condensation point and comfort")
                .num("t", "Air temperature (°C)", "25").num("rh", "Relative humidity %", "60")
                .note("Magnus–Tetens formula (a = 17.62, b = 243.12 °C).")
                .f((v, o) -> {
                    if (v.n0("rh") <= 0 || v.n0("rh") > 100) { o.err("Humidity must be above 0% and at most 100%."); return; }
                    if (v.n0("t") < -45 || v.n0("t") > 60) { o.err("Use −45 to 60 °C for this Magnus approximation over water."); return; }
                    double d = dewPoint(v.n0("t"), v.n0("rh"));
                    o.hero("Dew point", n2(d) + " °C", d < 10 ? "Dry" : d < 16 ? "Comfortable" : d < 18 ? "Slightly humid" : d < 21 ? "Humid" : d < 24 ? "Very humid" : "Oppressive");
                });

        g = "Transportation";
        c(l, g, "parcel", "Parcel cost calculator", "Volumetric and chargeable weight")
                .num("kg", "Actual weight (kg)", "4").num("l", "Length (cm)", "40").num("w", "Width (cm)", "30").num("h", "Height (cm)", "25").num("div", "Volumetric divisor (courier: 5000)", "5000").num("base", "Base charge (Rs)", "150").num("perkg", "Rate per kg (Rs)", "120")
                .note("Couriers charge by the larger of the actual weight and the volumetric weight (L × W × H ÷ divisor). Most use 5000 for air, some 6000; ask yours.")
                .f((v, o) -> {
                    if (!(v.n0("l") > 0 && v.n0("w") > 0 && v.n0("h") > 0 && v.n0("div") > 0) || v.n0("kg") < 0 || v.n0("base") < 0 || v.n0("perkg") < 0) {
                        o.err("Enter positive parcel dimensions and divisor, and non-negative weight and prices."); return;
                    }
                    double vol = v.n0("l") * v.n0("w") * v.n0("h") / v.n0("div"), ch = Math.ceil(Math.max(vol, v.n0("kg")) * 2) / 2;
                    o.hero("Cost", rs(v.n0("base") + ch * v.n0("perkg")), "Charged for " + g(ch) + " kg");
                    o.row("Volumetric weight", n2(vol) + " kg").row("Actual weight", n2(v.n0("kg")) + " kg");
                });
        c(l, g, "fuel", "Fuel cost calculator", "Trip cost and share per person")
                .num("km", "Distance (km)", "200").num("eff", "Mileage (km per litre)", "15").num("price", "Fuel price (Rs per litre, today's)", "160").choice("trip", "", 1, "One way", "Return").num("people", "People sharing", "1")
                .note("Check Nepal Oil Corporation's current price for your area.")
                .f((v, o) -> {
                    if (v.n0("eff") <= 0) { o.err("Enter the mileage."); return; }
                    double km = v.n0("km") * (v.c("trip") + 1), l2 = km / v.n0("eff"), cost = l2 * v.n0("price");
                    o.hero("Fuel cost", rs(cost), n2(l2) + " litres for " + g(km) + " km");
                    o.row("Per person", rs(cost / Math.max(1, v.n0("people")))).row("Per km", rs(cost / km));
                });
        c(l, g, "mileagecalc", "Gas mileage calculator", "km/L, L/100 km and mpg")
                .num("km", "Distance driven (km)", "450").num("l", "Fuel used (litres)", "30")
                .f((v, o) -> {
                    double k = v.n0("km") / v.n0("l"); if (v.n0("l") <= 0) { o.err("Enter the fuel used."); return; }
                    o.hero("Mileage", n2(k) + " km/L", n2(100 / k) + " L/100 km");
                    o.row("US mpg", n2(k * 2.352146)).row("UK mpg", n2(k * 2.824809));
                });
        c(l, g, "horsepower", "Horsepower calculator", "From torque and rpm")
                .num("tq", "Torque (N·m)", "250").num("rpm", "Engine speed (rpm)", "4000")
                .note("kW = torque (N·m) × rpm ÷ 9,549. 1 kW = 1.341 hp (mechanical) = 1.36 PS (metric).")
                .f((v, o) -> {
                    double kw = v.n0("tq") * v.n0("rpm") / 9549;
                    o.hero("Power", n2(kw * 1.34102) + " hp", n2(kw) + " kW · " + n2(kw * 1.35962) + " PS");
                    o.row("Torque in lb·ft", n2(v.n0("tq") * 0.737562));
                });
        c(l, g, "enginehp", "Engine horsepower calculator", "From quarter-mile trap speed or time")
                .num("kg", "Car weight with driver (kg)", "1500").num("trap", "Trap speed (km/h, blank if unknown)", "160").num("et", "Elapsed time (s, if no trap speed)", "")
                .note("Hale's trap-speed formula hp = weight (lb) × (mph ÷ 234)³; elapsed-time formula hp = weight ÷ (ET ÷ 5.825)³. Results are wheel-ish estimates.")
                .f((v, o) -> {
                    double lb = v.n0("kg") * 2.20462;
                    if (v.has("trap")) { double hp = lb * Math.pow(v.n0("trap") / 1.609344 / 234, 3); o.hero("Estimated power", i(hp) + " hp", "from trap speed"); }
                    else if (v.has("et") && v.n0("et") > 0) { double hp = lb / Math.pow(v.n0("et") / 5.825, 3); o.hero("Estimated power", i(hp) + " hp", "from elapsed time"); }
                    else o.err("Enter the trap speed or elapsed time.");
                });
        c(l, g, "odometer", "Mileage calculator", "Distance from odometer and reimbursement")
                .num("start", "Odometer at start (km)", "12500").num("end", "Odometer at end (km)", "12780").num("rate", "Allowance per km (Rs)", "15")
                .f((v, o) -> {
                    double d = v.n0("end") - v.n0("start"); if (d < 0) { o.err("The end reading is lower than the start."); return; }
                    o.hero("Distance", n2(d) + " km", n2(d / 1.609344) + " miles");
                    o.row("Reimbursement", rs(d * v.n0("rate")));
                });
        c(l, g, "tire", "Tire size calculator", "Compare sizes and speedometer error")
                .text("a", "Current size", "185/65R15").text("b", "New size", "195/55R16").num("speed", "Speedometer reading (km/h)", "60")
                .f((v, o) -> {
                    double[] a = tire(v.s("a")), b = tire(v.s("b")); if (a == null || b == null) { o.err("Write sizes like 185/65R15."); return; }
                    double da = a[2] * 25.4 + 2 * a[0] * a[1] / 100, db = b[2] * 25.4 + 2 * b[0] * b[1] / 100, diff = (db - da) / da * 100;
                    o.hero("Diameter change", pct(diff), Math.abs(diff) <= 3 ? "Within the usual ±3 %" : "More than 3 %: not recommended");
                    o.row("Current diameter", n2(da) + " mm").row("New diameter", n2(db) + " mm").row("Sidewall", n2(a[0] * a[1] / 100) + " → " + n2(b[0] * b[1] / 100) + " mm").row("Revolutions per km", i(1e6 / (Math.PI * da)) + " → " + i(1e6 / (Math.PI * db)))
                            .row("Real speed at " + g(v.n0("speed")) + " km/h shown", n2(v.n0("speed") * db / da) + " km/h");
                });

        g = "Fun";
        c(l, g, "dice", "Dice roller", "d4 to d100, any number of dice")
                .num("n", "Number of dice", "2").choice("d", "Dice", 1, "d4", "d6", "d8", "d10", "d12", "d20", "d100").num("mod", "Add to the total", "0")
                .note("Edit any field to roll again.")
                .f((v, o) -> {
                    int[] sides = {4, 6, 8, 10, 12, 20, 100}; int n = (int) Math.max(1, Math.min(100, v.n0("n"))), s = sides[v.c("d")]; SecureRandom r = new SecureRandom(); int tot = 0; StringBuilder b = new StringBuilder();
                    for (int k = 0; k < n; k++) { int x = 1 + r.nextInt(s); tot += x; b.append(k == 0 ? "" : ", ").append(x); }
                    o.hero("Total", String.valueOf(tot + (int) v.n0("mod")), n + "d" + s + (v.n0("mod") != 0 ? " + " + i(v.n0("mod")) : ""));
                    o.row("Rolls", b.toString());
                });
        c(l, g, "love", "Love calculator", "A just-for-fun name score")
                .text("a", "Your name", "Ram").text("b", "Their name", "Sita")
                .note("Just for fun: the score comes from the letters of the names and means nothing.")
                .f((v, o) -> {
                    String a = v.s("a").trim().toLowerCase(Locale.ROOT), b = v.s("b").trim().toLowerCase(Locale.ROOT); if (a.isEmpty() || b.isEmpty()) { o.err("Enter both names."); return; }
                    String k = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a; int h = 7; for (char ch : k.toCharArray()) h = h * 31 + ch;
                    int sc = 40 + Math.floorMod(h, 61);
                    o.hero("Love score", sc + " %", sc >= 90 ? "A match made in heaven 💞" : sc >= 75 ? "Very good together" : sc >= 60 ? "Good friends first" : "Opposites attract?");
                });
    }

    static double[] tire(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{3})\\s*/\\s*(\\d{2})\\s*[A-Za-z]*\\s*(\\d{2})").matcher(Nepali.ascii(s));
        return m.find() ? new double[]{Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)), Double.parseDouble(m.group(3))} : null;
    }

    static String ft(double cm) { int in = (int) Math.round(cm / 2.54); return in / 12 + " ft " + in % 12 + " in"; }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
    static String v4(long a) { return (a >> 24 & 255) + "." + (a >> 16 & 255) + "." + (a >> 8 & 255) + "." + (a & 255); }
    static boolean isPrivate(long a) { long f = a >>> 24, s = a >>> 16 & 255; return f == 10 || (f == 172 && s >= 16 && s < 32) || (f == 192 && s == 168) || f == 127; }
    static String v6(BigInteger a) {
        byte[] raw = a.toByteArray(); byte[] b = new byte[16];
        System.arraycopy(raw, Math.max(0, raw.length - 16), b, Math.max(0, 16 - raw.length), Math.min(16, raw.length));
        try { return java.net.InetAddress.getByAddress(b).getHostAddress(); } catch (java.net.UnknownHostException e) { return a.toString(16); }
    }
}
