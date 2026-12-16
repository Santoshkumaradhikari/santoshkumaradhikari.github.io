package np.com.santoshkumaradhikari.ask;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline maths: arithmetic expressions, percentages and unit conversions,
 * including Nepali land and gold units. Returns null when the text is not maths.
 */
final class Calc {
    private Calc() {}

    /** Unit -> [kind, factor to the base unit of that kind]. Base units: m, m², kg, s, L. */
    private static final Map<String, Object[]> UNITS = new LinkedHashMap<>();
    private static void u(String kind, double f, String... names) { for (String n : names) UNITS.put(n, new Object[]{kind, f}); }
    static {
        u("len", 1000, "km", "kilometer", "kilometers", "kilometre", "kilometres");
        u("len", 1, "m", "meter", "meters", "metre", "metres");
        u("len", 0.01, "cm", "centimeter", "centimeters", "centimetre", "centimetres");
        u("len", 0.001, "mm", "millimeter", "millimeters", "millimetre", "millimetres");
        u("len", 1609.344, "mi", "mile", "miles");
        u("len", 0.9144, "yd", "yard", "yards");
        u("len", 0.3048, "ft", "foot", "feet");
        u("len", 0.0254, "in", "inch", "inches");
        u("area", 1, "m2", "sqm", "sq m", "square meter", "square meters", "square metre", "square metres");
        u("area", 0.09290304, "sqft", "sq ft", "square foot", "square feet");
        u("area", 10000, "hectare", "hectares", "ha");
        u("area", 4046.8564224, "acre", "acres");
        u("area", 1e6, "km2", "sq km", "square kilometer", "square kilometers", "square kilometre", "square kilometres");
        // Nepali land units (Government of Nepal, Survey Department conversions).
        u("area", 508.72, "ropani", "रोपनी");
        u("area", 31.795, "aana", "ana", "आना");
        u("area", 7.95, "paisa", "पैसा");
        u("area", 1.99, "daam", "dam", "दाम");
        u("area", 6772.63, "bigha", "बिघा");
        u("area", 338.63, "kattha", "katha", "कट्ठा");
        u("area", 16.93, "dhur", "धुर");
        u("mass", 1, "kg", "kilogram", "kilograms", "kilo", "kilos");
        u("mass", 0.001, "g", "gram", "grams", "gm");
        u("mass", 1e-6, "mg", "milligram", "milligrams");
        u("mass", 1000, "tonne", "tonnes", "ton", "tons");
        u("mass", 0.45359237, "lb", "lbs", "pound", "pounds");
        u("mass", 0.028349523125, "oz", "ounce", "ounces");
        u("mass", 0.0116638, "tola", "tolas", "तोला");
        u("mass", 0.0116638 / 16, "aana-gold");
        u("vol", 1, "l", "liter", "liters", "litre", "litres");
        u("vol", 0.001, "ml", "milliliter", "milliliters", "millilitre", "millilitres");
        u("vol", 3.785411784, "gallon", "gallons", "gal");
        u("time", 1, "second", "seconds", "sec", "secs");
        u("time", 60, "minute", "minutes", "min", "mins");
        u("time", 3600, "hour", "hours", "hr", "hrs");
        u("time", 86400, "day", "days");
        u("time", 604800, "week", "weeks");
        u("time", 31557600, "year", "years");
    }

    private static final Pattern CONVERT = Pattern.compile(
            "^(?:convert\\s+|how many\\s+(.+?)\\s+(?:are\\s+)?in\\s+)?(-?[\\d.,]+)\\s*([a-zA-Z\\u0900-\\u097F ²]+?)\\s+(?:to|in|into|=|मा)\\s+([a-zA-Z\\u0900-\\u097F ²]+?)\\s*\\??$");
    private static final Pattern HOW_MANY = Pattern.compile(
            "^how many\\s+([a-zA-Z\\u0900-\\u097F ²]+?)\\s+(?:are\\s+)?(?:there\\s+)?in\\s+(?:a\\s+|an\\s+|one\\s+)?(-?[\\d.,]*)\\s*([a-zA-Z\\u0900-\\u097F ²]+?)\\s*\\??$");
    private static final Pattern TEMP = Pattern.compile(
            "^(?:convert\\s+)?(-?[\\d.]+)\\s*°?\\s*(c|f|celsius|fahrenheit|centigrade)\\s+(?:to|in|into)\\s+°?\\s*(c|f|celsius|fahrenheit|centigrade)\\s*\\??$");
    private static final Pattern PCT_OF = Pattern.compile("^(?:what is\\s+|calculate\\s+)?([\\d.]+)\\s*(?:%|percent)\\s+of\\s+([\\d.,]+)\\s*\\??$");
    private static final Pattern PCT_IS = Pattern.compile("^(?:what percent(?:age)? is\\s+)([\\d.,]+)\\s+of\\s+([\\d.,]+)\\s*\\??$");

    static String answer(String raw) {
        String q = raw.trim().toLowerCase(Locale.ROOT).replace("sq.", "sq").replace("square ", "square ");
        q = q.replaceAll("[\\s]+", " ");
        String r;
        Matcher ly = Pattern.compile("^(?:is\\s+)?(?:the\\s+)?(?:year\\s+)?(\\d{3,4})\\s+(?:a\\s+)?leap\\s*year\\s*\\??$").matcher(q);
        if (ly.matches()) {
            int y = Integer.parseInt(ly.group(1));
            boolean leap = y % 4 == 0 && (y % 100 != 0 || y % 400 == 0);
            return (leap ? "Yes, " + y + " is a leap year (366 days, with 29 February)." : "No, " + y + " is not a leap year (365 days).");
        }
        if ((r = temperature(q)) != null) return r;
        if ((r = percent(q)) != null) return r;
        if ((r = convert(q)) != null) return r;
        return expression(q);
    }

    private static String temperature(String q) {
        Matcher m = TEMP.matcher(q);
        if (!m.matches()) return null;
        double v = Double.parseDouble(m.group(1));
        boolean fromC = m.group(2).startsWith("c"), toC = m.group(3).startsWith("c");
        if (fromC == toC) return null;
        double out = fromC ? v * 9 / 5 + 32 : (v - 32) * 5 / 9;
        return fmt(v) + (fromC ? " °C = " : " °F = ") + fmt(out) + (fromC ? " °F" : " °C");
    }

    private static String percent(String q) {
        Matcher m = PCT_OF.matcher(q);
        if (m.matches()) {
            double p = num(m.group(1)), b = num(m.group(2));
            return fmt(p) + "% of " + fmt(b) + " = " + fmt(p * b / 100);
        }
        m = PCT_IS.matcher(q);
        if (m.matches()) {
            double a = num(m.group(1)), b = num(m.group(2));
            if (b == 0) return null;
            return fmt(a) + " is " + fmt(a / b * 100) + "% of " + fmt(b);
        }
        return null;
    }

    private static String convert(String q) {
        Matcher m = CONVERT.matcher(q);
        if (m.matches() && m.group(1) == null) return conv(num(m.group(2)), m.group(3).trim(), m.group(4).trim());
        m = HOW_MANY.matcher(q);
        if (m.matches()) {
            String n = m.group(2);
            return conv(n == null || n.isEmpty() ? 1 : num(n), m.group(3).trim(), m.group(1).trim());
        }
        return null;
    }

    private static String conv(double v, String from, String to) {
        Object[] a = UNITS.get(from), b = UNITS.get(to);
        if (a == null || b == null || !a[0].equals(b[0])) return null;
        double out = v * (double) a[1] / (double) b[1];
        return fmt(v) + " " + from + " = " + fmt(out) + " " + to + note((String) a[0], from, to);
    }

    private static String note(String kind, String from, String to) {
        String s = from + " " + to;
        if (s.matches(".*(ropani|aana|ana|paisa|daam|dam|bigha|kattha|katha|dhur|रोपनी|आना|पैसा|दाम|बिघा|कट्ठा|धुर).*"))
            return "\n(1 ropani = 16 aana = 508.72 m²; 1 bigha = 20 kattha = 400 dhur = 6,772.63 m². Figures are rounded, as used by Nepal's Survey Department.)";
        if (s.contains("tola") || s.contains("तोला")) return "\n(1 tola = 11.6638 g.)";
        return "";
    }

    // ---- Arithmetic expression parser: + - * / ^ %, brackets, sqrt, sin, cos, tan, log, ln, pi, e ----

    static String expression(String q) {
        String s = q.replaceAll("^(what is|what's|calculate|compute|solve|=)\\s*", "")
                .replaceAll("[?=]+$", "").trim()
                .replace("×", "*").replace("x", "*").replace("÷", "/").replace("−", "-")
                .replace("plus", "+").replace("minus", "-").replace("times", "*").replace("multiplied by", "*")
                .replace("divided by", "/").replace("to the power of", "^").replace("squared", "^2").replace("cubed", "^3")
                .replace("square root of", "sqrt").replace(",", "");
        // Devanagari digits -> ASCII
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) sb.append(c >= '०' && c <= '९' ? (char) ('0' + (c - '०')) : c);
        s = sb.toString().trim();
        if (!s.matches("[0-9a-z+\\-*/^%().\\s]+") || !s.matches(".*\\d.*")) return null;
        if (!s.matches(".*[+\\-*/^%(].*|.*(sqrt|sin|cos|tan|log|ln).*")) return null;   // a bare number is not a sum
        if (s.matches(".*[a-z].*") && !s.replaceAll("sqrt|sin|cos|tan|log|ln|pi|e", "").matches("[^a-z]*")) return null;
        try {
            Parser p = new Parser(s);
            double v = p.parse();
            if (Double.isNaN(v) || Double.isInfinite(v)) return null;
            return s.replaceAll("\\s+", " ") + " = " + fmt(v);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static final class Parser {
        private final String s; private int i = -1, c;
        Parser(String s) { this.s = s; next(); }
        void next() { c = ++i < s.length() ? s.charAt(i) : -1; }
        boolean eat(int ch) { while (c == ' ') next(); if (c == ch) { next(); return true; } return false; }
        double parse() { double x = expr(); if (i < s.length()) throw new IllegalStateException("Unexpected: " + (char) c); return x; }
        double expr() { double x = term(); for (;;) { if (eat('+')) x += term(); else if (eat('-')) x -= term(); else return x; } }
        double term() {
            double x = factor();
            for (;;) {
                if (eat('*')) x *= factor();
                else if (eat('/')) x /= factor();
                else if (eat('%')) { // "50 % 3" is modulo only when a number follows; a trailing % means percent
                    int save = i, sc = c; while (c == ' ') next();
                    if (c >= '0' && c <= '9' || c == '(') x %= factor(); else { i = save; c = sc; x /= 100; }
                }
                else return x;
            }
        }
        double factor() {
            if (eat('+')) return factor();
            if (eat('-')) return -factor();
            double x; int start = i;
            if (eat('(')) { x = expr(); if (!eat(')')) throw new IllegalStateException("Missing )"); }
            else if (c >= '0' && c <= '9' || c == '.') { while (c >= '0' && c <= '9' || c == '.') next(); x = Double.parseDouble(s.substring(start, i)); }
            else if (c >= 'a' && c <= 'z') {
                while (c >= 'a' && c <= 'z') next();
                String f = s.substring(start, i);
                if (f.equals("pi")) x = Math.PI;
                else if (f.equals("e")) x = Math.E;
                else {
                    x = factor();
                    switch (f) {
                        case "sqrt": x = Math.sqrt(x); break;
                        case "sin": x = Math.sin(Math.toRadians(x)); break;
                        case "cos": x = Math.cos(Math.toRadians(x)); break;
                        case "tan": x = Math.tan(Math.toRadians(x)); break;
                        case "log": x = Math.log10(x); break;
                        case "ln": x = Math.log(x); break;
                        default: throw new IllegalStateException("Unknown function " + f);
                    }
                }
            } else throw new IllegalStateException("Unexpected: " + (char) c);
            if (eat('^')) x = Math.pow(x, factor());
            return x;
        }
    }

    static double num(String s) { return Double.parseDouble(s.replace(",", "")); }

    static String fmt(double v) {
        if (Math.abs(v) >= 1e15 || (Math.abs(v) < 1e-6 && v != 0)) return String.format(Locale.ROOT, "%.6g", v);
        BigDecimal b = new BigDecimal(v, MathContext.DECIMAL64).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
        String plain = b.toPlainString();
        int dot = plain.indexOf('.');
        String whole = dot < 0 ? plain : plain.substring(0, dot), frac = dot < 0 ? "" : plain.substring(dot);
        boolean neg = whole.startsWith("-"); if (neg) whole = whole.substring(1);
        StringBuilder g = new StringBuilder(whole);
        for (int k = g.length() - 3; k > 0; k -= 3) g.insert(k, ',');
        return (neg ? "-" : "") + g + frac;
    }
}
