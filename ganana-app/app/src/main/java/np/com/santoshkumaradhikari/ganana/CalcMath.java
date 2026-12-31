package np.com.santoshkumaradhikari.ganana;

import static np.com.santoshkumaradhikari.ganana.Calc.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Algebra, statistics and geometry calculators, with an expression parser for the scientific calculator. */
final class CalcMath {
    private CalcMath() {}

    static Calc c(List<Calc> l, String g, String id, String t, String s) { Calc c = new Calc(Catalog.MATH, g, id, t, s); l.add(c); return c; }

    // ---------- Expression parser: + − × ÷ ^ ! %, brackets, functions, pi, e, ans-free ----------
    static final class Expr {
        final String s; int i; final boolean deg;
        Expr(String s, boolean deg) {
            this.s = Nepali.ascii(s).toLowerCase(Locale.ROOT).replace('×', '*').replace('÷', '/').replace('−', '-').replace("π", "pi").replace("√", "sqrt").replace(" ", "");
            this.deg = deg;
        }
        static double eval(String s, boolean deg) {
            if (s.length() > 384) throw new IllegalArgumentException("Use at most 384 characters in one expression.");
            Expr e = new Expr(s, deg);
            double v = e.sum();
            if (e.i < e.s.length()) throw new IllegalArgumentException("Unexpected “" + e.s.charAt(e.i) + "”");
            if (!Double.isFinite(v)) throw new IllegalArgumentException("No finite real result for this expression.");
            return v;
        }
        boolean eat(char c) { if (i < s.length() && s.charAt(i) == c) { i++; return true; } return false; }
        double sum() { double v = prod(); while (true) { if (eat('+')) v += prod(); else if (eat('-')) v -= prod(); else return v; } }
        double prod() {
            double v = unary();
            while (true) {
                if (eat('*')) v = multiply(v, unary());
                else if (eat('/')) { double d=unary(); if (d==0) throw new IllegalArgumentException("Cannot divide by zero."); double r=v/d; if (r==0&&v!=0) throw new IllegalArgumentException("Nonzero result underflows numeric range."); v=r; }
                else if (i < s.length() && (s.charAt(i) == '(' || Character.isLetter(s.charAt(i)))) v = multiply(v, unary()); // 2pi, 3(4+1)
                else return v;
            }
        }
        double unary() { if (eat('-')) return -unary(); if (eat('+')) return unary(); return power(); }
        static double multiply(double a, double b) { double v=a*b; if(v==0&&a!=0&&b!=0) throw new IllegalArgumentException("Nonzero result underflows numeric range."); return v; }
        double power() { double b = post(); if (eat('^')) { double e=unary(); if(b==0&&e<=0) throw new IllegalArgumentException("Zero to zero or a negative power is undefined."); double v=Math.pow(b,e); if(v==0&&b!=0) throw new IllegalArgumentException("Nonzero result underflows numeric range."); return v; } return b; }
        double post() {
            double v = atom();
            while (true) {
                if (eat('!')) v = fact(v); else if (eat('%')) v /= 100; else return v;
            }
        }
        double atom() {
            if (eat('(')) { double v = sum(); if (!eat(')')) throw new IllegalArgumentException("Missing )"); return v; }
            int st = i;
            if (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) {
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
                if (i < s.length() && s.charAt(i) == 'e' && i + 1 < s.length() && (Character.isDigit(s.charAt(i + 1)) || s.charAt(i + 1) == '-' || s.charAt(i + 1) == '+')) {
                    i++; if (s.charAt(i) == '-' || s.charAt(i) == '+') i++;
                    while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
                }
                String token=s.substring(st,i);
                double v=Double.parseDouble(token);
                BigDecimal decimal=new BigDecimal(token);
                if(v==0&&decimal.signum()!=0) throw new IllegalArgumentException("Nonzero input underflows numeric range.");
                if(!Double.isFinite(v)) throw new IllegalArgumentException("Number outside supported range.");
                if(token.indexOf('e')<0 && decimal.stripTrailingZeros().scale()<=0 && decimal.abs().compareTo(BigDecimal.valueOf(9007199254740991L))>0)
                    throw new IllegalArgumentException("Whole number exceeds exact range; use Ganana web calculator for large integers.");
                return v;
            }
            while (i < s.length() && Character.isLetter(s.charAt(i))) i++;
            String f = s.substring(st, i);
            if (f.isEmpty()) throw new IllegalArgumentException(i < s.length() ? "Unexpected “" + s.charAt(i) + "”" : "Incomplete expression");
            if (f.equals("pi")) return Math.PI;
            if (f.equals("e")) return Math.E;
            double x = post();
            double a = deg ? Math.toRadians(x) : x;
            switch (f) {
                case "sin": return clean(Math.sin(a));
                case "cos": return clean(Math.cos(a));
                case "tan": if (Math.abs(Math.cos(a)) < 1e-15) throw new IllegalArgumentException("Tangent is undefined at this angle."); return clean(Math.tan(a));
                case "asin": return deg ? Math.toDegrees(Math.asin(x)) : Math.asin(x);
                case "acos": return deg ? Math.toDegrees(Math.acos(x)) : Math.acos(x);
                case "atan": return deg ? Math.toDegrees(Math.atan(x)) : Math.atan(x);
                case "sinh": return Math.sinh(x);
                case "cosh": return Math.cosh(x);
                case "tanh": return Math.tanh(x);
                case "sqrt": return Math.sqrt(x);
                case "cbrt": return Math.cbrt(x);
                case "ln": return Math.log(x);
                case "log": return Math.log10(x);
                case "exp": return Math.exp(x);
                case "abs": return Math.abs(x);
                default: throw new IllegalArgumentException("Unknown function “" + f + "”");
            }
        }
        static double clean(double v) { return Math.abs(v) < 1e-12 ? 0 : v; }
        static double fact(double n) {
            if (!Double.isFinite(n) || n < 0 || n != Math.floor(n)) throw new IllegalArgumentException("Factorial needs a non-negative whole number.");
            if (n > 170) return Double.POSITIVE_INFINITY;
            double r = 1; for (int k = 2; k <= n; k++) r *= k; return r;
        }

    }

    static boolean wholeIn(double x,double lo,double hi) { return Double.isFinite(x)&&x==Math.rint(x)&&x>=lo&&x<=hi; }
    static long gcd(long a, long b) { a = Math.abs(a); b = Math.abs(b); while (b != 0) { long t = a % b; a = b; b = t; } return a; }

    /** "3/4", "1 1/2", "-2", "0.75" → {numerator, denominator}. */
    static long[] frac(String t) {
        t = Nepali.ascii(t).trim();
        if (t.isEmpty()) throw new IllegalArgumentException();
        long whole = 0, n, d = 1; boolean neg = t.startsWith("-");
        if (neg) t = t.substring(1).trim();
        String[] parts = t.split("\\s+");
        if (parts.length == 2) { whole = Long.parseLong(parts[0]); t = parts[1]; }
        if (t.contains("/")) { String[] x = t.split("/"); n = Long.parseLong(x[0].trim()); d = Long.parseLong(x[1].trim()); }
        else if (t.contains(".")) { BigDecimal b = new BigDecimal(t); d = BigInteger.TEN.pow(Math.max(0, b.scale())).longValue(); n = b.movePointRight(b.scale()).longValueExact(); }
        else n = Long.parseLong(t);
        if (d == 0) throw new ArithmeticException();
        n += whole * d;
        if (neg) n = -n;
        if (d < 0) { n = -n; d = -d; }
        long g = gcd(n, d); return new long[]{n / g, d / g};
    }

    static String fracText(long n, long d) {
        long g = gcd(n, d); n /= g; d /= g; if (d < 0) { n = -n; d = -d; }
        if (d == 1) return String.valueOf(n);
        String s = n + "/" + d;
        if (Math.abs(n) > d) s += "  =  " + (n < 0 ? "−" : "") + Math.abs(n) / d + " " + Math.abs(n) % d + "/" + d;
        return s;
    }

    static List<Long> primeFactors(long n) {
        List<Long> f = new ArrayList<>();
        for (long p = 2; p * p <= n; p++) while (n % p == 0) { f.add(p); n /= p; }
        if (n > 1) f.add(n);
        return f;
    }

    static String factorText(long n) {
        StringBuilder b = new StringBuilder(); List<Long> f = primeFactors(n);
        for (int k = 0; k < f.size(); ) { int j = k; while (j < f.size() && f.get(j).equals(f.get(k))) j++; if (b.length() > 0) b.append(" × "); b.append(f.get(k)); if (j - k > 1) b.append('^').append(j - k); k = j; }
        return b.length() == 0 ? String.valueOf(n) : b.toString();
    }

    /** Standard normal cumulative probability. */
    static double phi(double z) {
        double t = 1 / (1 + 0.2316419 * Math.abs(z));
        double d = 0.3989422804014327 * Math.exp(-z * z / 2);
        double p = d * t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))));
        return z >= 0 ? 1 - p : p;
    }

    static double[][] matrix(String s) {
        List<double[]> rows = new ArrayList<>();
        for (String r : s.split("[\n;]")) { double[] n = nums(r); if (n.length > 0) rows.add(n); }
        if (rows.isEmpty()) throw new IllegalArgumentException("Enter a matrix");
        int c = rows.get(0).length;
        if (rows.size()>64 || c>64) throw new IllegalArgumentException("Matrices are limited to 64 rows and columns.");
        for (double[] r : rows) if (r.length != c) throw new IllegalArgumentException("Every row needs " + c + " numbers");
        return rows.toArray(new double[0][]);
    }

    /** Below this a pivot is only rounding noise for its column, so the matrix has no inverse. */
    static double[] noise(double[][] m) {
        double[] t = new double[m.length];
        for (double[] r : m) for (int k = 0; k < t.length; k++) t[k] = Math.max(t[k], Math.abs(r[k]));
        for (int k = 0; k < t.length; k++) t[k] *= 1e-12;
        return t;
    }

    static double det(double[][] m) {
        int n = m.length; double[][] a = new double[n][]; for (int k = 0; k < n; k++) a[k] = m[k].clone();
        double d = 1; double[] tiny = noise(m);
        for (int c = 0; c < n; c++) {
            int p = c; for (int r = c + 1; r < n; r++) if (Math.abs(a[r][c]) > Math.abs(a[p][c])) p = r;
            if (Math.abs(a[p][c]) <= tiny[c]) return 0;
            if (!Double.isFinite(a[p][c])) throw new IllegalArgumentException("Matrix calculation exceeds numeric range.");
            if (p != c) { double[] t = a[p]; a[p] = a[c]; a[c] = t; d = -d; }
            double next=d*a[c][c];
            if (!Double.isFinite(next) || next==0) throw new IllegalArgumentException("Determinant exceeds numeric range.");
            d=next;
            for (int r = c + 1; r < n; r++) { double f = a[r][c] / a[c][c]; for (int k = c; k < n; k++) a[r][k] -= f * a[c][k]; }
        }
        return d;
    }

    static double[][] inverse(double[][] m) {
        int n = m.length; double[][] a = new double[n][2 * n];
        for (int r = 0; r < n; r++) { System.arraycopy(m[r], 0, a[r], 0, n); a[r][n + r] = 1; }
        double[] tiny = noise(m);
        for (int c = 0; c < n; c++) {
            int p = c; for (int r = c + 1; r < n; r++) if (Math.abs(a[r][c]) > Math.abs(a[p][c])) p = r;
            if (Math.abs(a[p][c]) <= tiny[c]) return null;
            if (!Double.isFinite(a[p][c])) throw new IllegalArgumentException("Matrix calculation exceeds numeric range.");
            double[] t = a[p]; a[p] = a[c]; a[c] = t;
            double f = a[c][c]; for (int k = 0; k < 2 * n; k++) a[c][k] /= f;
            for (int r = 0; r < n; r++) if (r != c) { double g = a[r][c]; for (int k = 0; k < 2 * n; k++) a[r][k] -= g * a[c][k]; }
        }
        double[][] inv = new double[n][n]; for (int r = 0; r < n; r++) System.arraycopy(a[r], n, inv[r], 0, n); return inv;
    }

    static String mText(double[][] m) {
        StringBuilder b = new StringBuilder();
        for (double[] r : m) {
            if (b.length() > 0) b.append('\n');
            for (int k = 0; k < r.length; k++) {
                if(!Double.isFinite(r[k])) throw new IllegalArgumentException("Matrix result exceeds numeric range.");
                b.append(k == 0 ? "" : "   ").append(g(r[k]));
            }
        }
        return b.toString();
    }

    static double[] sorted(double[] x) { double[] y = x.clone(); Arrays.sort(y); return y; }
    static double mean(double[] x) { double s = 0; for (double d : x) s += d; return s / x.length; }
    static double median(double[] y) { int n = y.length; return n % 2 == 1 ? y[n / 2] : (y[n / 2 - 1] + y[n / 2]) / 2; }
    static double var(double[] x, boolean sample) { double m = mean(x), s = 0; for (double d : x) s += (d - m) * (d - m); return s / (x.length - (sample ? 1 : 0)); }
    static double quart(double[] y, double q) { double p = (y.length - 1) * q; int lo = (int) Math.floor(p); return lo + 1 < y.length ? y[lo] + (p - lo) * (y[lo + 1] - y[lo]) : y[lo]; }
    static String mode(double[] y) {
        int best = 1; List<Double> m = new ArrayList<>();
        for (int k = 0; k < y.length; ) { int j = k; while (j < y.length && y[j] == y[k]) j++; int c = j - k; if (c > best) { best = c; m.clear(); } if (c == best && c > 1) m.add(y[k]); k = j; }
        if (m.isEmpty()) return "none (every value once)";
        StringBuilder b = new StringBuilder(); for (double d : m) b.append(b.length() == 0 ? "" : ", ").append(g(d)); return b + " (" + best + " times)";
    }

    static BigInteger fact(int n) { BigInteger r = BigInteger.ONE; for (int k = 2; k <= n; k++) r = r.multiply(BigInteger.valueOf(k)); return r; }

    static String big(BigInteger b) { String s = b.toString(); return s.length() > 60 ? s.substring(0, 20) + "… (" + s.length() + " digits)" : s; }

    static final double[] ZC = {80, 85, 90, 95, 98, 99, 99.5, 99.9};
    static final double[] ZV = {1.2816, 1.4395, 1.6449, 1.9600, 2.3263, 2.5758, 2.8070, 3.2905};
    static final String[] CONF = {"80 %", "85 %", "90 %", "95 %", "98 %", "99 %", "99.5 %", "99.9 %"};

    /** Solve a triangle from three of its sides and angles (degrees). Returns {a,b,c,A,B,C} or null. */
    static double[] triangle(double a, double b, double c, double A, double B, double C) {
        int sides = (a > 0 ? 1 : 0) + (b > 0 ? 1 : 0) + (c > 0 ? 1 : 0), angs = (A > 0 ? 1 : 0) + (B > 0 ? 1 : 0) + (C > 0 ? 1 : 0);
        if (sides + angs != 3 || sides == 0) return null;
        for (double value : new double[]{a,b,c,A,B,C}) if (!Double.isFinite(value) || value < 0) return null;
        if (A >= 180 || B >= 180 || C >= 180) return null;
        double r = Math.PI / 180;
        if (angs == 2) { if (A <= 0) A = 180 - B - C; else if (B <= 0) B = 180 - A - C; else C = 180 - A - B; if (C <= 0 || A <= 0 || B <= 0) return null; angs = 3; }
        if (sides == 3) {
            if (a + b <= c || a + c <= b || b + c <= a) return null;
            A = Math.acos((b * b + c * c - a * a) / (2 * b * c)) / r; B = Math.acos((a * a + c * c - b * b) / (2 * a * c)) / r; C = 180 - A - B;
        } else if (angs == 3) {
            double k = a > 0 ? a / Math.sin(A * r) : b > 0 ? b / Math.sin(B * r) : c / Math.sin(C * r);
            a = k * Math.sin(A * r); b = k * Math.sin(B * r); c = k * Math.sin(C * r);
        } else { // two sides and one angle
            if (A > 0 && b > 0 && c > 0) a = Math.sqrt(b * b + c * c - 2 * b * c * Math.cos(A * r));
            else if (B > 0 && a > 0 && c > 0) b = Math.sqrt(a * a + c * c - 2 * a * c * Math.cos(B * r));
            else if (C > 0 && a > 0 && b > 0) c = Math.sqrt(a * a + b * b - 2 * a * b * Math.cos(C * r));
            else { // side-side-angle: the UI displays both possible branches.
                double[][] solutions = ssaSolutions(a,b,c,A,B,C);
                return solutions == null || solutions.length == 0 ? null : solutions[0];
            }
            return triangle(a, b, c, 0, 0, 0);
        }
        return new double[]{a, b, c, A, B, C};
    }

    /** Null means not the side-side-nonincluded-angle case. */
    static double[][] ssaSolutions(double a, double b, double c, double A, double B, double C) {
        double[] side = {a,b,c}, angle = {A,B,C};
        int sides = 0, angles = 0, j = -1, k = -1;
        for (int i = 0; i < 3; i++) {
            if (side[i] > 0) sides++;
            if (angle[i] > 0) { angles++; k = i; }
        }
        if (sides != 2 || angles != 1 || side[k] <= 0) return null;
        if (angle[k] >= 180 || a < 0 || b < 0 || c < 0 || A < 0 || B < 0 || C < 0) return new double[0][];
        for (int i = 0; i < 3; i++) if (i != k && side[i] > 0) j = i;
        int m = 3 - k - j;
        double sinK = Math.sin(Math.toRadians(angle[k]));
        double sinJ = side[j] * sinK / side[k];
        if (!Double.isFinite(sinJ) || sinJ <= 0 || sinJ > 1 + 1e-12) return new double[0][];
        double acute = Math.toDegrees(Math.asin(Math.min(1, sinJ)));
        List<double[]> solutions = new ArrayList<>();
        double[] branches = acute < 90 - 1e-9 ? new double[]{acute,180-acute} : new double[]{acute};
        for (double branch : branches) {
            double other = 180 - angle[k] - branch;
            if (other <= 1e-10) continue;
            double[] ans = {a,b,c,A,B,C};
            ans[j+3] = branch;
            ans[m+3] = other;
            ans[m] = side[k] * Math.sin(Math.toRadians(other)) / sinK;
            if (Double.isFinite(ans[m]) && ans[m] > 0) solutions.add(ans);
        }
        return solutions.toArray(new double[0][]);
    }

    static void add(List<Calc> l) {
        String g = "Algebra and numbers";
        c(l, g, "scientific", "Scientific calculator", "Type an expression: sin, cos, log, √, ^, !")
                .text("x", "Expression", "2 × (3 + 4)^2 − sqrt(16)").choice("ang", "Angles in", 0, "Degrees", "Radians")
                .note("Operators + − × ÷ ^ ! %, brackets. Functions: sin cos tan asin acos atan sinh cosh tanh sqrt cbrt ln log exp abs. Constants pi and e. 2pi and 3(4+1) multiply.")
                .f((v, o) -> {
                    if (v.s("x").trim().isEmpty()) { o.err("Type an expression."); return; }
                    try { double r = Expr.eval(v.s("x"), v.c("ang") == 0); o.hero("=", g(r), "Floating-point estimate; exact large integers in Ganana web calculator."); if (!Double.isNaN(r) && Math.abs(r) < 1e15 && r != Math.rint(r)) o.row("Rounded to 2 places", n2(r)); }
                    catch (IllegalArgumentException e) { o.err(e.getMessage()); }
                });
        c(l, g, "fraction", "Fraction calculator", "Add, subtract, multiply, divide and simplify")
                .text("a", "First fraction (e.g. 3/4 or 1 1/2)", "1 1/2").choice("op", "", 0, "+", "−", "×", "÷").text("b", "Second fraction", "2/3")
                .f((v, o) -> {
                    try {
                        long[] a = frac(v.s("a")), b = frac(v.s("b")); long n, d;
                        switch (v.c("op")) {
                            case 0: n = a[0] * b[1] + b[0] * a[1]; d = a[1] * b[1]; break;
                            case 1: n = a[0] * b[1] - b[0] * a[1]; d = a[1] * b[1]; break;
                            case 2: n = a[0] * b[0]; d = a[1] * b[1]; break;
                            default: if (b[0] == 0) { o.err("Can't divide by zero."); return; } n = a[0] * b[1]; d = a[1] * b[0];
                        }
                        o.hero("Result", fracText(n, d), "= " + g((double) n / d));
                    } catch (RuntimeException e) { o.err("Write fractions like 3/4, 1 1/2 or 0.25."); }
                });
        c(l, g, "percentage", "Percentage calculator", "Percent of, change and difference").link("percent");
        c(l, g, "random", "Random number generator", "Secure random numbers, or shuffle a list")
                .choice("mode", "", 0, "Numbers", "Shuffle a list").num("min", "From", "1").num("max", "To", "100").num("n", "How many", "1").choice("rep", "", 0, "Repeats allowed", "No repeats").list("list", "List to shuffle (one per line or commas)", "Ram, Sita, Hari, Gita")
                .note("Uses the phone's secure random generator. The result changes whenever you edit a field.")
                .f((v, o) -> {
                    java.security.SecureRandom r = new java.security.SecureRandom();
                    if (v.c("mode") == 1) {
                        List<String> it = new ArrayList<>(); for (String s : v.s("list").split("[,\n]")) if (!s.trim().isEmpty()) it.add(s.trim());
                        java.util.Collections.shuffle(it, r); if (it.isEmpty()) { o.err("Enter the list."); return; }
                        o.hero("Picked", it.get(0), ""); for (int k = 0; k < it.size(); k++) o.row(String.valueOf(k + 1), it.get(k)); return;
                    }
                    double from=v.n0("min"),to=v.n0("max"),count=v.n0("n");
                    if (!wholeIn(from,-1_000_000_000,1_000_000_000)||!wholeIn(to,-1_000_000_000,1_000_000_000)
                            ||!wholeIn(count,1,200)||to<from) { o.err("Use whole bounds between −1 billion and +1 billion, To ≥ From, and 1–200 numbers."); return; }
                    int lo=(int)from,hi=(int)to,n=(int)count,span=hi-lo+1;
                    if(v.c("rep")==1 && span<n){o.err("Not enough numbers for no repeats.");return;}
                    List<Integer> out=new ArrayList<>();
                    java.util.HashMap<Integer,Integer> swaps=new java.util.HashMap<>();
                    for(int k=0;k<n;k++){
                        if(v.c("rep")==0){out.add(lo+r.nextInt(span));continue;}
                        int j=k+r.nextInt(span-k);
                        int chosen=swaps.getOrDefault(j,j),first=swaps.getOrDefault(k,k);
                        swaps.put(j,first);
                        out.add(lo+chosen);
                    }
                    StringBuilder b = new StringBuilder(); for (int x : out) b.append(b.length() == 0 ? "" : ", ").append(x);
                    o.hero(n == 1 ? "Your number" : "Your numbers", b.toString(), "");
                });
        c(l, g, "percenterror", "Percent error calculator", "Measured vs true value")
                .num("m", "Measured (experimental) value", "9.6").num("t", "True (accepted) value", "9.81")
                .f((v, o) -> { if (v.n0("t") == 0) { o.err("The true value can't be zero."); return; } o.hero("Percent error", pct(Math.abs(v.n0("m") - v.n0("t")) / Math.abs(v.n0("t")) * 100), "Difference " + g(v.n0("m") - v.n0("t"))); });
        c(l, g, "exponent", "Exponent calculator", "Powers, negative and fractional exponents")
                .num("b", "Base", "2").num("e", "Exponent", "10")
                .f((v, o) -> {
                    double r = Math.pow(v.n0("b"), v.n0("e"));
                    o.hero(g(v.n0("b")) + "^" + g(v.n0("e")), Double.isNaN(r) ? "not a real number" : g(r), "");
                    if (v.n0("b") == Math.rint(v.n0("b")) && v.n0("e") == Math.rint(v.n0("e")) && v.n0("e") >= 0 && v.n0("e") <= 2000)
                        o.row("Exact", big(BigInteger.valueOf((long) v.n0("b")).pow((int) v.n0("e"))));
                });
        c(l, g, "binary", "Binary calculator", "Base-2 arithmetic and conversion")
                .text("a", "First number (binary)", "1011").choice("op", "", 0, "+", "−", "×", "÷", "AND", "OR", "XOR").text("b", "Second number (binary)", "110")
                .f((v, o) -> baseCalc(v, o, 2));
        c(l, g, "hex", "Hex calculator", "Base-16 arithmetic and conversion")
                .text("a", "First number (hex)", "FF").choice("op", "", 0, "+", "−", "×", "÷", "AND", "OR", "XOR").text("b", "Second number (hex)", "1A")
                .f((v, o) -> baseCalc(v, o, 16));
        c(l, g, "halflife", "Half-life calculator", "Decay of a substance or medicine")
                .choice("solve", "Find", 0, "Amount left", "Half-life", "Time").num("n0", "Starting amount", "100").num("n", "Amount left", "25").num("h", "Half-life", "5730").num("t", "Time passed", "11460")
                .note("N = N₀ × (½)^(t ÷ half-life). Use the same unit of time for half-life and time.")
                .f((v, o) -> {
                    double n0 = v.n0("n0"), n = v.n0("n"), h = v.n0("h"), t = v.n0("t");
                    int mode = v.c("solve");
                    if (!(n0 > 0) || (mode != 0 && !(n > 0 && n <= n0)) || (mode != 1 && !(h > 0))
                            || (mode == 0 && t < 0) || (mode == 1 && !(t > 0 && n < n0))) {
                        o.err("Use positive amounts and half-life. A time must be non-negative; to find half-life, the amount must fall after a positive time.");
                        return;
                    }
                    double logRatio = mode == 0 ? 0 : Math.log(n0) - Math.log(n);
                    if (mode == 0) o.hero("Amount left", g(n0 * Math.exp(-Math.log(2) * (t / h))), g(t / h) + " half-lives");
                    else if (mode == 1) { h = t * Math.log(2) / logRatio; o.hero("Half-life", g(h), ""); }
                    else o.hero("Time", g(h * logRatio / Math.log(2)), "");
                    o.row("Decay constant λ", g(Math.log(2) / h));
                });
        c(l, g, "quadratic", "Quadratic formula calculator", "Roots of ax² + bx + c = 0 and the vertex")
                .num("a", "a", "1").num("b", "b", "-3").num("c", "c", "2")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), c = v.n0("c"); if (a == 0) { if (b == 0) { o.err("a and b can't both be 0."); return; } o.hero("Linear: x", g(-c / b), ""); return; }
                    double d = b * b - 4 * a * c;
                    if (d >= 0) o.hero("Roots", "x = " + g((-b + Math.sqrt(d)) / (2 * a)) + ",  " + g((-b - Math.sqrt(d)) / (2 * a)), d == 0 ? "one repeated root" : "two real roots");
                    else o.hero("Complex roots", "x = " + g(-b / (2 * a)) + " ± " + g(Math.sqrt(-d) / (2 * Math.abs(a))) + "i", "no real roots");
                    o.row("Discriminant b² − 4ac", g(d)).row("Vertex", "(" + g(-b / (2 * a)) + ", " + g(c - b * b / (4 * a)) + ")").row("Axis of symmetry", "x = " + g(-b / (2 * a)));
                });
        c(l, g, "log", "Log calculator", "Logarithm in any base, ln and log₁₀")
                .num("x", "Number", "1000").num("b", "Base", "10")
                .f((v, o) -> {
                    double x = v.n0("x"), b = v.n0("b"); if (x <= 0 || b <= 0 || b == 1) { o.err("The number must be above 0, and the base above 0 and not 1."); return; }
                    o.hero("log" + g(b) + "(" + g(x) + ")", g(Math.log(x) / Math.log(b)), "");
                    o.row("ln (base e)", g(Math.log(x))).row("log₁₀", g(Math.log10(x))).row("log₂", g(Math.log(x) / Math.log(2)));
                });
        c(l, g, "ratio", "Ratio calculator", "Solve A : B = C : D and simplify")
                .num("a", "A", "3").num("b", "B", "4").num("c", "C", "15").num("d", "D (leave blank to solve)", "")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), c = v.n0("c");
                    if (!v.has("d")) { if (a == 0) { o.err("A can't be 0."); return; } o.hero("D", g(b * c / a), g(a) + " : " + g(b) + " = " + g(c) + " : " + g(b * c / a)); }
                    else o.hero("Equal ratios?", Math.abs(a * v.n0("d") - b * c) < 1e-9 ? "Yes" : "No", "");
                    if (a == Math.rint(a) && b == Math.rint(b) && b != 0) { long gg = gcd((long) a, (long) b); if (gg > 0) o.row("A : B simplified", (long) a / gg + " : " + (long) b / gg); }
                });
        c(l, g, "root", "Root calculator", "Square, cube and nth roots")
                .num("x", "Number", "64").num("n", "Root (n)", "3")
                .f((v, o) -> {
                    double x = v.n0("x"), n = v.n0("n");
                    if (n == 0 || (x == 0 && n < 0)) { o.err("The index cannot be zero; zero cannot have a negative root index."); return; }
                    double r = x < 0 && Math.abs(n % 2) == 1 ? -Math.pow(-x, 1 / n) : Math.pow(x, 1 / n);
                    o.hero(g(n) + "th root of " + g(x), Double.isNaN(r) ? "not a real number" : g(r), "");
                    o.row("Square root", x >= 0 ? g(Math.sqrt(x)) : g(Math.sqrt(-x)) + "i").row("Cube root", g(Math.cbrt(x)));
                });
        c(l, g, "lcm", "Least common multiple calculator", "LCM with prime factors")
                .list("x", "Whole numbers", "12, 18, 30")
                .f((v, o) -> {
                    double[] x = nums(v.s("x")); if (x.length < 2) { o.err("Enter two or more whole numbers."); return; }
                    BigInteger m = BigInteger.ONE;
                    for (double d : x) { BigInteger b = BigInteger.valueOf(Math.abs(Math.round(d))); if (b.signum() == 0) { o.err("0 has no LCM."); return; } m = m.multiply(b).divide(m.gcd(b)); }
                    o.hero("LCM", big(m), "");
                    for (double d : x) o.row(i(d), factorText(Math.abs(Math.round(d))));
                });
        c(l, g, "gcf", "Greatest common factor calculator", "GCF / GCD / HCF")
                .list("x", "Whole numbers", "48, 180, 72")
                .f((v, o) -> {
                    double[] x = nums(v.s("x")); if (x.length < 2) { o.err("Enter two or more whole numbers."); return; }
                    long gg = 0; for (double d : x) gg = gcd(gg, Math.round(d));
                    o.hero("GCF (HCF)", String.valueOf(gg), "");
                    for (double d : x) o.row(i(d), factorText(Math.abs(Math.round(d))));
                });
        c(l, g, "factor", "Factor calculator", "All factors, pairs and prime factors")
                .num("n", "Whole number", "360")
                .f((v, o) -> {
                    long n = Math.abs(Math.round(v.n0("n"))); if (n < 1 || n > 1_000_000_000_000L) { o.err("Enter a whole number from 1 to 10¹²."); return; }
                    List<Long> f = new ArrayList<>(), hi = new ArrayList<>();
                    for (long k = 1; k * k <= n; k++) if (n % k == 0) { f.add(k); if (k != n / k) hi.add(0, n / k); }
                    f.addAll(hi);
                    o.hero("Prime factors", factorText(n), f.size() + " factors" + (f.size() == 2 ? " · prime" : ""));
                    StringBuilder b = new StringBuilder(); for (long k : f) b.append(b.length() == 0 ? "" : ", ").append(k);
                    o.row("All factors", b.length() > 400 ? b.substring(0, 400) + "…" : b.toString());
                    StringBuilder p = new StringBuilder(); for (int k = 0; k < (f.size() + 1) / 2; k++) p.append(p.length() == 0 ? "" : "\n").append(f.get(k)).append(" × ").append(n / f.get(k));
                    o.row("Factor pairs", p.length() > 400 ? p.substring(0, 400) + "…" : p.toString());
                });
        c(l, g, "rounding", "Rounding calculator", "Decimal places and significant figures")
                .text("x", "Number", "3.14159265").num("dp", "Decimal places", "2").num("sf", "Significant figures", "3")
                .f((v, o) -> {
                    try {
                        String raw = Nepali.ascii(v.s("x")).trim();
                        double dpIn = v.n0("dp"), sfIn = v.n0("sf");
                        if (raw.length() > 256 || dpIn != Math.rint(dpIn) || sfIn != Math.rint(sfIn) || Math.abs(dpIn) > 100 || sfIn < 1 || sfIn > 100) {
                            o.err("Use 1–100 significant figures, −100 to 100 decimal places and at most 256 input characters."); return;
                        }
                        BigDecimal b = new BigDecimal(raw); int dp = (int) dpIn, sf = (int) sfIn;
                        if (Math.abs((long)b.scale()) > 300) { o.err("The exponent is outside this screen's display range."); return; }
                        o.hero("Rounded to " + dp + " places", b.setScale(dp, java.math.RoundingMode.HALF_UP).toPlainString(), "");
                        o.row(sf + " significant figures", b.round(new MathContext(sf, java.math.RoundingMode.HALF_UP)).toPlainString())
                                .row("Round down (floor)", b.setScale(dp, java.math.RoundingMode.FLOOR).toPlainString()).row("Round up (ceiling)", b.setScale(dp, java.math.RoundingMode.CEILING).toPlainString())
                                .row("Banker's rounding (half even)", b.setScale(dp, java.math.RoundingMode.HALF_EVEN).toPlainString()).row("Nearest 10", b.setScale(-1, java.math.RoundingMode.HALF_UP).toPlainString()).row("Nearest 100", b.setScale(-2, java.math.RoundingMode.HALF_UP).toPlainString());
                    } catch (RuntimeException e) { o.err("Enter a number."); }
                });
        c(l, g, "matrix", "Matrix calculator", "Add, multiply, determinant and inverse")
                .list("a", "Matrix A (rows on lines, numbers separated by spaces)", "2 1\n1 3").choice("op", "", 2, "A + B", "A × B", "det A", "inverse A", "transpose A").list("b", "Matrix B", "1 0\n4 2")
                .f((v, o) -> {
                    try {
                        double[][] a = matrix(v.s("a")); int r = a.length, c = a[0].length;
                        switch (v.c("op")) {
                            case 0: { double[][] b = matrix(v.s("b")); if (b.length != r || b[0].length != c) { o.err("A and B must be the same size."); return; } double[][] s = new double[r][c]; for (int x = 0; x < r; x++) for (int y = 0; y < c; y++) s[x][y] = a[x][y] + b[x][y]; o.hero("A + B", mText(s), ""); break; }
                            case 1: { double[][] b = matrix(v.s("b")); if (c != b.length) { o.err("A's columns must equal B's rows."); return; } double[][] p = new double[r][b[0].length]; for (int x = 0; x < r; x++) for (int y = 0; y < b[0].length; y++) for (int k = 0; k < c; k++) p[x][y] += a[x][k] * b[k][y]; o.hero("A × B", mText(p), ""); break; }
                            case 2: if (r != c) { o.err("The determinant needs a square matrix."); return; } o.hero("det A", g(det(a)), ""); break;
                            case 3: { if (r != c) { o.err("Only square matrices have inverses."); return; } double[][] inv = inverse(a); if (inv == null) { o.err("This matrix has no inverse (det = 0)."); return; } o.hero("A⁻¹", mText(inv), ""); break; }
                            default: { double[][] t = new double[c][r]; for (int x = 0; x < r; x++) for (int y = 0; y < c; y++) t[y][x] = a[x][y]; o.hero("Aᵀ", mText(t), ""); }
                        }
                    } catch (IllegalArgumentException e) { o.err(e.getMessage()); }
                });
        c(l, g, "scinot", "Scientific notation calculator", "Convert to and from a × 10ⁿ")
                .text("x", "Number (e.g. 0.000452 or 6.02e23)", "299792458")
                .f((v, o) -> {
                    try {
                        BigDecimal b = new BigDecimal(Nepali.ascii(v.s("x")).trim().replace("×10^", "e").replace("x10^", "e"));
                        if (b.signum() == 0) { o.hero("Scientific notation", "0", ""); return; }
                        int e = b.precision() - b.scale() - 1; BigDecimal m = b.movePointLeft(e).stripTrailingZeros();
                        o.hero("Scientific notation", m.toPlainString() + " × 10^" + e, "");
                        o.row("E notation", m.toPlainString() + "e" + e).row("Engineering notation", b.movePointLeft(Math.floorDiv(e, 3) * 3).stripTrailingZeros().toPlainString() + " × 10^" + Math.floorDiv(e, 3) * 3).row("Decimal", b.toPlainString());
                    } catch (RuntimeException ex) { o.err("Enter a number."); }
                });
        c(l, g, "bignum", "Big number calculator", "Exact arithmetic on very large numbers")
                .text("a", "First number", "123456789012345678901234567890").choice("op", "", 2, "+", "−", "×", "÷", "mod", "power").text("b", "Second number", "987654321")
                .f((v, o) -> {
                    try {
                        BigDecimal a = new BigDecimal(Nepali.ascii(v.s("a")).replace(",", "").trim()), b = new BigDecimal(Nepali.ascii(v.s("b")).replace(",", "").trim()); BigDecimal r;
                        switch (v.c("op")) {
                            case 0: r = a.add(b); break;
                            case 1: r = a.subtract(b); break;
                            case 2: r = a.multiply(b); break;
                            case 3: r = a.divide(b, new MathContext(60)); break;
                            case 4: r = a.remainder(b); break;
                            default: if (b.intValueExact() < 0 || b.intValueExact() > 5000) { o.err("Use a whole power from 0 to 5000."); return; } r = a.pow(b.intValueExact());
                        }
                        String s = r.stripTrailingZeros().toPlainString();
                        o.hero("Result", s.length() > 300 ? s.substring(0, 300) + "…" : s, s.replace("-", "").replace(".", "").length() + " digits");
                    } catch (ArithmeticException e) { o.err("Can't divide by zero, or the power isn't a whole number."); }
                    catch (RuntimeException e) { o.err("Enter whole or decimal numbers."); }
                });

        g = "Statistics";
        c(l, g, "stdev", "Standard deviation calculator", "Sample and population")
                .list("x", "Numbers", "10, 12, 23, 23, 16, 23, 21, 16")
                .f((v, o) -> {
                    double[] x = nums(v.s("x")); if (x.length < 2) { o.err("Enter two or more numbers."); return; }
                    o.hero("Sample standard deviation", g(Math.sqrt(var(x, true))), "n = " + x.length);
                    o.row("Population standard deviation", g(Math.sqrt(var(x, false)))).row("Sample variance", g(var(x, true))).row("Population variance", g(var(x, false))).row("Mean", g(mean(x)))
                            .row("Coefficient of variation", pct(Math.sqrt(var(x, true)) / mean(x) * 100)).row("Standard error of the mean", g(Math.sqrt(var(x, true) / x.length)));
                });
        c(l, g, "sequence", "Number sequence calculator", "Arithmetic, geometric and Fibonacci")
                .choice("t", "", 0, "Arithmetic", "Geometric", "Fibonacci").num("a", "First term", "2").num("d", "Difference or ratio", "3").num("n", "Number of terms", "10")
                .f((v, o) -> {
                    int n = (int) Math.max(1, Math.min(200, v.n0("n"))); double a = v.n0("a"), d = v.n0("d"), sum = 0; StringBuilder b = new StringBuilder(); double last = 0; String lastTerm = "";
                    BigInteger f0 = BigInteger.ZERO, f1 = BigInteger.ONE;
                    for (int k = 0; k < n; k++) {
                        String term;
                        if (v.c("t") == 2) { term = f0.toString(); BigInteger t = f0.add(f1); f0 = f1; f1 = t; last = Double.parseDouble(term); }
                        else { last = v.c("t") == 0 ? a + k * d : a * Math.pow(d, k); term = g(last); }
                        lastTerm = term; sum += last; if (k < 30) b.append(k == 0 ? "" : ", ").append(term);
                    }
                    if (n > 30) b.append(", …");
                    o.hero("Term " + n, lastTerm.length() > 40 ? g(last) : lastTerm, "Sum of " + n + " terms: " + g(sum));
                    o.row("Terms", b.toString());
                });
        c(l, g, "samplesize", "Sample size calculator", "For surveys and research")
                .choice("conf", "Confidence level", 3, CONF).num("moe", "Margin of error %", "5").num("p", "Expected proportion % (50 if unsure)", "50").num("pop", "Population size (blank = very large)", "")
                .note("n = z² × p(1−p) ÷ e², then corrected for a finite population: n ÷ (1 + (n − 1) ÷ N).")
                .f((v, o) -> {
                    double z = ZV[v.c("conf")], e = v.n0("moe") / 100, p = v.n0("p") / 100, pop = v.n0("pop");
                    if (!(e > 0 && e <= 1 && p > 0 && p < 1) || (v.has("pop") && (pop < 1 || pop != Math.rint(pop)))) {
                        o.err("Use a positive margin up to 100%, a proportion between 0% and 100%, and a positive whole population or leave it blank."); return;
                    }
                    double n = Math.max(1,z * z * p * (1 - p) / (e * e));
                    if (v.has("pop")) n = 1 / (1/pop + (1 - 1/pop)/n);
                    if (!Double.isFinite(n) || n >= Long.MAX_VALUE) { o.err("This margin gives a sample beyond the numeric range."); return; }
                    o.hero("Sample size", String.valueOf((long) Math.ceil(n)), "people (responses) needed");
                });
        c(l, g, "probability", "Probability calculator", "Two independent events A and B")
                .num("a", "P(A) %", "50").num("b", "P(B) %", "30")
                .f((v, o) -> {
                    double a = v.n0("a") / 100, b = v.n0("b") / 100; if (a < 0 || a > 1 || b < 0 || b > 1) { o.err("Probabilities are 0 to 100 %."); return; }
                    o.hero("Both A and B", pct(a * b * 100), "");
                    o.row("A or B (at least one)", pct((a + b - a * b) * 100)).row("Exactly one", pct((a + b - 2 * a * b) * 100)).row("Neither", pct((1 - a) * (1 - b) * 100)).row("Not A", pct((1 - a) * 100)).row("Not B", pct((1 - b) * 100));
                });
        c(l, g, "statistics", "Statistics calculator", "Full descriptive statistics and quartiles")
                .list("x", "Numbers", "12, 15, 11, 18, 20, 15, 14, 22, 30, 15")
                .f((v, o) -> {
                    double[] x = nums(v.s("x")); if (x.length < 2) { o.err("Enter two or more numbers."); return; }
                    double[] y = sorted(x); double q1 = quart(y, 0.25), q3 = quart(y, 0.75), m = mean(x), sd = Math.sqrt(var(x, true)), sk = 0;
                    for (double d : x) sk += Math.pow((d - m) / sd, 3); sk *= (double) x.length / ((x.length - 1) * Math.max(1, x.length - 2));
                    double s = 0; for (double d : x) s += d;
                    o.hero("Mean", g(m), "n = " + x.length + " · sum " + g(s));
                    o.row("Median", g(median(y))).row("Mode", mode(y)).row("Minimum", g(y[0])).row("Maximum", g(y[y.length - 1])).row("Range", g(y[y.length - 1] - y[0]))
                            .row("Q1 · Q3", g(q1) + " · " + g(q3)).row("Interquartile range", g(q3 - q1)).row("Sample SD", g(sd)).row("Skewness", g(Math.round(sk * 1e4) / 1e4))
                            .row("Outliers (beyond 1.5 × IQR)", outliers(y, q1, q3));
                });
        c(l, g, "mmmr", "Mean, median, mode, range", "Central tendency and spread")
                .list("x", "Numbers", "3, 7, 7, 2, 9, 4")
                .f((v, o) -> {
                    double[] x = nums(v.s("x")); if (x.length < 1) { o.err("Enter numbers."); return; }
                    double[] y = sorted(x); double h = 0; boolean pos = true; for (double d : x) { if (d <= 0) pos = false; h += 1 / d; }
                    double gm = 1; for (double d : x) gm *= Math.pow(d, 1.0 / x.length);
                    o.hero("Mean", g(mean(x)), "");
                    o.row("Median", g(median(y))).row("Mode", mode(y)).row("Range", g(y[y.length - 1] - y[0]));
                    if (pos) o.row("Geometric mean", g(gm)).row("Harmonic mean", g(x.length / h));
                });
        c(l, g, "permcomb", "Permutation and combination calculator", "Exact nPr and nCr")
                .num("n", "Total items (n)", "10").num("r", "Chosen (r)", "3")
                .f((v, o) -> {
                    int n = (int) v.n0("n"), r = (int) v.n0("r"); if (!wholeIn(v.n0("n"),0,5000)||!wholeIn(v.n0("r"),0,5000)||r>n) { o.err("Use 0 ≤ r ≤ n ≤ 5000."); return; }
                    BigInteger p = fact(n).divide(fact(n - r)), cc = p.divide(fact(r));
                    o.hero("Combinations nCr", big(cc), "order doesn't matter");
                    o.row("Permutations nPr", big(p)).row("With repetition, ordered (nʳ)", big(BigInteger.valueOf(n).pow(r))).row("With repetition, unordered", big(fact(n + r - 1).divide(fact(r).multiply(fact(n - 1 < 0 ? 0 : n - 1)))));
                });
        c(l, g, "zscore", "Z-score calculator", "Standard score and probability")
                .num("x", "Value (x)", "85").num("m", "Mean (μ)", "70").num("s", "Standard deviation (σ)", "10")
                .f((v, o) -> {
                    if (v.n0("s") <= 0) { o.err("The standard deviation must be above 0."); return; }
                    double z = (v.n0("x") - v.n0("m")) / v.n0("s"), p = phi(z);
                    o.hero("Z-score", g(Math.round(z * 10000) / 10000.0), "Percentile " + pct(p * 100));
                    o.row("P(X < x)", g(Math.round(p * 1e5) / 1e5)).row("P(X > x)", g(Math.round((1 - p) * 1e5) / 1e5)).row("Two-tailed p-value", g(Math.round(2 * Math.min(p, 1 - p) * 1e5) / 1e5));
                });
        c(l, g, "confidence", "Confidence interval calculator", "For a mean")
                .num("m", "Sample mean", "50").num("s", "Standard deviation", "8").num("n", "Sample size", "40").choice("conf", "Confidence level", 3, CONF)
                .note("Normal (z) interval for a population standard deviation, or a large-sample approximation. If you estimate SD from a small sample, use a Student t interval instead; this screen does not compute it.")
                .f((v, o) -> {
                    if (v.n0("n") < 2 || v.n0("n") != Math.rint(v.n0("n")) || !v.has("s") || v.n0("s") < 0) {
                        o.err("Enter a whole sample size of at least 2 and a non-negative standard deviation."); return;
                    }
                    double moe = ZV[v.c("conf")] * v.n0("s") / Math.sqrt(v.n0("n"));
                    o.hero(CONF[v.c("conf")] + " interval", g(Math.round((v.n0("m") - moe) * 1e4) / 1e4) + " to " + g(Math.round((v.n0("m") + moe) * 1e4) / 1e4), "Margin of error ± " + g(Math.round(moe * 1e4) / 1e4));
                    o.row("z value", g(ZV[v.c("conf")])).row("Standard error", g(v.n0("s") / Math.sqrt(v.n0("n"))));
                });

        g = "Geometry";
        c(l, g, "triangle", "Triangle calculator", "Solve from any three sides and angles")
                .num("a", "Side a", "5").num("b", "Side b", "6").num("c", "Side c", "7").num("A", "Angle A (degrees)", "").num("B", "Angle B", "").num("C", "Angle C", "")
                .note("Enter exactly three values, including at least one side. Angle A is opposite side a.")
                .f((v, o) -> {
                    double[] t = triangle(v.n0("a"), v.n0("b"), v.n0("c"), v.n0("A"), v.n0("B"), v.n0("C"));
                    double[][] ssa = ssaSolutions(v.n0("a"),v.n0("b"),v.n0("c"),v.n0("A"),v.n0("B"),v.n0("C"));
                    if (t == null) { o.err("Enter three values (at least one side) that make a triangle."); return; }
                    double s = (t[0] + t[1] + t[2]) / 2, area = Math.sqrt(Math.max(0, s * (s - t[0]) * (s - t[1]) * (s - t[2])));
                    String kind = (Math.abs(t[3] - 90) < 1e-6 || Math.abs(t[4] - 90) < 1e-6 || Math.abs(t[5] - 90) < 1e-6) ? "right" : (t[3] > 90 || t[4] > 90 || t[5] > 90) ? "obtuse" : "acute";
                    o.hero("Area", g(Math.round(area * 1e4) / 1e4), kind + " triangle" + (ssa != null && ssa.length == 2 ? " · solution 1 of 2" : ""));
                    o.row("Sides a, b, c", r4(t[0]) + ", " + r4(t[1]) + ", " + r4(t[2])).row("Angles A, B, C", r4(t[3]) + "°, " + r4(t[4]) + "°, " + r4(t[5]) + "°").row("Perimeter", r4(2 * s))
                            .row("Inradius", r4(area / s)).row("Circumradius", r4(t[0] * t[1] * t[2] / (4 * area)));
                    if (ssa != null && ssa.length == 2) {
                        double[] u = ssa[1];
                        double us = (u[0] + u[1] + u[2])/2;
                        o.rule().row("Solution 2: sides a, b, c", r4(u[0]) + ", " + r4(u[1]) + ", " + r4(u[2]))
                                .row("Solution 2: angles A, B, C", r4(u[3]) + "°, " + r4(u[4]) + "°, " + r4(u[5]) + "°")
                                .row("Solution 2: area", r4(Math.sqrt(us*(us-u[0])*(us-u[1])*(us-u[2]))));
                    }
                });
        c(l, g, "volume", "Volume calculator", "Box, cube, cylinder, cone, sphere, pyramid")
                .choice("s", "Shape", 0, "Box", "Cube", "Cylinder", "Cone", "Sphere", "Hemisphere", "Pyramid (rectangular base)", "Capsule").num("a", "Length / side / radius", "4").num("b", "Width", "3").num("h", "Height", "5")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), h = v.n0("h"), vol;
                    switch (v.c("s")) { case 0: vol = a * b * h; break; case 1: vol = a * a * a; break; case 2: vol = Math.PI * a * a * h; break; case 3: vol = Math.PI * a * a * h / 3; break; case 4: vol = 4 * Math.PI * a * a * a / 3; break; case 5: vol = 2 * Math.PI * a * a * a / 3; break; case 6: vol = a * b * h / 3; break; default: vol = Math.PI * a * a * (4 * a / 3 + h); }
                    o.hero("Volume", g(Math.round(vol * 1e4) / 1e4) + " cubic units", "");
                    o.row("If units are cm", n2(vol / 1000) + " litres").row("If units are m", n2(vol * 1000) + " litres");
                });
        c(l, g, "slope", "Slope calculator", "Slope, angle, distance and line equation")
                .num("x1", "x₁", "1").num("y1", "y₁", "2").num("x2", "x₂", "4").num("y2", "y₂", "8")
                .f((v, o) -> {
                    double dx = v.n0("x2") - v.n0("x1"), dy = v.n0("y2") - v.n0("y1");
                    if (dx == 0 && dy == 0) { o.err("A single repeated point does not define a line."); return; }
                    if (dx == 0) { o.hero("Slope", "undefined (vertical line)", "x = " + g(v.n0("x1"))); return; }
                    double m = dy / dx, b = v.n0("y1") - m * v.n0("x1");
                    o.hero("Slope m", g(m), "y = " + g(m) + "x " + (b < 0 ? "− " + g(-b) : "+ " + g(b)));
                    o.row("Angle", r4(Math.toDegrees(Math.atan(m))) + "°").row("Distance", r4(Math.hypot(dx, dy))).row("Midpoint", "(" + g((v.n0("x1") + v.n0("x2")) / 2) + ", " + g((v.n0("y1") + v.n0("y2")) / 2) + ")").row("Grade", pct(m * 100));
                });
        c(l, g, "area", "Area calculator", "Rectangle, triangle, trapezoid, circle and more")
                .choice("s", "Shape", 0, "Rectangle", "Triangle (base × height)", "Trapezoid", "Circle", "Ellipse", "Parallelogram", "Sector", "Regular hexagon").num("a", "Length / base / radius / side", "10").num("b", "Width / height / second base / angle°", "6").num("h", "Height (trapezoid)", "4")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), h = v.n0("h"), ar;
                    switch (v.c("s")) { case 0: case 5: ar = a * b; break; case 1: ar = a * b / 2; break; case 2: ar = (a + b) / 2 * h; break; case 3: ar = Math.PI * a * a; break; case 4: ar = Math.PI * a * b; break; case 6: ar = Math.PI * a * a * b / 360; break; default: ar = 3 * Math.sqrt(3) / 2 * a * a; }
                    o.hero("Area", g(Math.round(ar * 1e4) / 1e4) + " square units", "");
                    o.row("If units are feet", n2(ar / 342.25) + " aana · " + n2(ar / 5476) + " ropani").row("If units are metres", n2(ar / 31.79) + " aana · " + n2(ar / 6772.63) + " bigha");
                });
        c(l, g, "distance", "Distance calculator", "2D, 3D, or between two places (GPS)")
                .choice("m", "", 0, "2D / 3D points", "Latitude and longitude").num("x1", "x₁ or latitude 1", "27.7172").num("y1", "y₁ or longitude 1", "85.3240").num("z1", "z₁ (3D only)", "").num("x2", "x₂ or latitude 2", "28.2096").num("y2", "y₂ or longitude 2", "83.9856").num("z2", "z₂ (3D only)", "")
                .note("Places use the haversine formula on a sphere of radius 6,371 km: straight-line (as the crow flies), not by road. Defaults: Kathmandu to Pokhara.")
                .f((v, o) -> {
                    if (v.c("m") == 0) { double d = Math.sqrt(Math.pow(v.n0("x2") - v.n0("x1"), 2) + Math.pow(v.n0("y2") - v.n0("y1"), 2) + Math.pow(v.n0("z2") - v.n0("z1"), 2)); o.hero("Distance", r4(d), ""); return; }
                    if (Math.abs(v.n0("x1")) > 90 || Math.abs(v.n0("x2")) > 90 || Math.abs(v.n0("y1")) > 180 || Math.abs(v.n0("y2")) > 180) {
                        o.err("Latitude must be −90° to 90°; longitude must be −180° to 180°."); return;
                    }
                    double la1 = Math.toRadians(v.n0("x1")), la2 = Math.toRadians(v.n0("x2")), dl = Math.toRadians(v.n0("y2") - v.n0("y1"));
                    double h = Math.pow(Math.sin((la2 - la1) / 2), 2) + Math.cos(la1) * Math.cos(la2) * Math.pow(Math.sin(dl / 2), 2), d = 2 * 6371 * Math.asin(Math.sqrt(Math.max(0, Math.min(1,h))));
                    double brg = (Math.toDegrees(Math.atan2(Math.sin(dl) * Math.cos(la2), Math.cos(la1) * Math.sin(la2) - Math.sin(la1) * Math.cos(la2) * Math.cos(dl))) + 360) % 360;
                    o.hero("Distance", n2(d) + " km", n2(d / 1.609344) + " miles");
                    o.row("Initial bearing", h < 1e-24 || h > 1 - 1e-14 ? "Not unique for coincident or antipodal points" : r4(brg) + "°");
                });
        c(l, g, "circle", "Circle calculator", "From radius, diameter, circumference or area")
                .choice("from", "I know the", 0, "Radius", "Diameter", "Circumference", "Area").num("x", "Value", "5")
                .f((v, o) -> {
                    double x = v.n0("x"); if (!(x > 0)) { o.err("Enter a positive size."); return; }
                    double r = v.c("from") == 0 ? x : v.c("from") == 1 ? x / 2 : v.c("from") == 2 ? x / (2 * Math.PI) : Math.sqrt(x / Math.PI);
                    o.hero("Area", r4(Math.PI * r * r), "");
                    o.row("Radius", r4(r)).row("Diameter", r4(2 * r)).row("Circumference", r4(2 * Math.PI * r));
                });
        c(l, g, "surface", "Surface area calculator", "Total and lateral surface area")
                .choice("s", "Shape", 0, "Box", "Cube", "Cylinder", "Cone", "Sphere", "Hemisphere (with base)").num("a", "Length / side / radius", "4").num("b", "Width", "3").num("h", "Height", "5")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), h = v.n0("h"), tot, lat;
                    switch (v.c("s")) {
                        case 0: lat = 2 * h * (a + b); tot = lat + 2 * a * b; break;
                        case 1: lat = 4 * a * a; tot = 6 * a * a; break;
                        case 2: lat = 2 * Math.PI * a * h; tot = lat + 2 * Math.PI * a * a; break;
                        case 3: lat = Math.PI * a * Math.sqrt(a * a + h * h); tot = lat + Math.PI * a * a; break;
                        case 4: lat = tot = 4 * Math.PI * a * a; break;
                        default: lat = 2 * Math.PI * a * a; tot = 3 * Math.PI * a * a;
                    }
                    o.hero("Total surface area", r4(tot) + " square units", "");
                    o.row("Lateral (side) area", r4(lat));
                });
        c(l, g, "pythagoras", "Pythagorean theorem calculator", "a² + b² = c²")
                .num("a", "Leg a (blank to solve)", "3").num("b", "Leg b (blank to solve)", "4").num("c", "Hypotenuse c (blank to solve)", "")
                .f((v, o) -> {
                    int known=0;for(String k:new String[]{"a","b","c"}){if(v.has(k)){if(!(v.n(k)>0)){o.err("Enter positive sides.");return;}known++;}}
                    if(known<2){o.err("Enter at least two sides.");return;}
                    if (!v.has("c")) o.hero("Hypotenuse c", r4(Math.hypot(v.n0("a"), v.n0("b"))), "");
                    else if (!v.has("a")) { if (v.n0("c") <= v.n0("b")) { o.err("c must be the longest side."); return; } o.hero("Leg a", r4(Math.sqrt(v.n0("c") * v.n0("c") - v.n0("b") * v.n0("b"))), ""); }
                    else if (!v.has("b")) { if (v.n0("c") <= v.n0("a")) { o.err("c must be the longest side."); return; } o.hero("Leg b", r4(Math.sqrt(v.n0("c") * v.n0("c") - v.n0("a") * v.n0("a"))), ""); }
                    else o.hero("Right triangle?", Math.abs(v.n0("a") * v.n0("a") + v.n0("b") * v.n0("b") - v.n0("c") * v.n0("c")) < 1e-9 ? "Yes" : "No", "Leave one value blank to solve for it.");
                });
        c(l, g, "righttriangle", "Right triangle calculator", "Solve a 90° triangle from two values")
                .num("a", "Leg a", "6").num("b", "Leg b", "").num("c", "Hypotenuse c", "10").num("A", "Angle A (degrees, opposite a)", "")
                .f((v, o) -> {
                    double a = v.n0("a"), b = v.n0("b"), c = v.n0("c"), A = v.n0("A"), r = Math.PI / 180;
                    if (a > 0 && b > 0) c = Math.hypot(a, b);
                    else if (a > 0 && c > a) b = Math.sqrt(c * c - a * a);
                    else if (b > 0 && c > b) a = Math.sqrt(c * c - b * b);
                    else if (A > 0 && A < 90 && a > 0) { c = a / Math.sin(A * r); b = a / Math.tan(A * r); }
                    else if (A > 0 && A < 90 && b > 0) { a = b * Math.tan(A * r); c = b / Math.cos(A * r); }
                    else if (A > 0 && A < 90 && c > 0) { a = c * Math.sin(A * r); b = c * Math.cos(A * r); }
                    else { o.err("Enter two values: two sides, or one side and angle A."); return; }
                    double an = Math.toDegrees(Math.atan2(a, b));
                    o.hero("Area", r4(a * b / 2), "");
                    o.row("Sides a, b, c", r4(a) + ", " + r4(b) + ", " + r4(c)).row("Angles A, B", r4(an) + "°, " + r4(90 - an) + "°").row("Perimeter", r4(a + b + c)).row("Height to the hypotenuse", r4(a * b / c));
                });
    }

    static String r4(double d) { return Double.isFinite(d) ? (Math.abs(d)<1e-4||Math.abs(d)>=1e15 ? g(d) : new BigDecimal(d).setScale(4,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()) : "—"; }

    static String outliers(double[] y, double q1, double q3) {
        double lo = q1 - 1.5 * (q3 - q1), hi = q3 + 1.5 * (q3 - q1); StringBuilder b = new StringBuilder();
        for (double d : y) if (d < lo || d > hi) b.append(b.length() == 0 ? "" : ", ").append(g(d));
        return b.length() == 0 ? "none" : b.toString();
    }

    static void baseCalc(Calc.V v, Calc.Out o, int radix) {
        try {
            BigInteger a = new BigInteger(v.s("a").trim().replaceFirst("^(0x|0b)", ""), radix), b = new BigInteger(v.s("b").trim().replaceFirst("^(0x|0b)", ""), radix), r;
            switch (v.c("op")) {
                case 0: r = a.add(b); break; case 1: r = a.subtract(b); break; case 2: r = a.multiply(b); break;
                case 3: if (b.signum() == 0) { o.err("Can't divide by zero."); return; } r = a.divide(b); o.row("Remainder", a.remainder(b).toString(radix).toUpperCase(Locale.ROOT)); break;
                case 4: r = a.and(b); break; case 5: r = a.or(b); break; default: r = a.xor(b);
            }
            o.hero("Result (base " + radix + ")", r.toString(radix).toUpperCase(Locale.ROOT), "");
            o.row("Decimal", r.toString()).row("Binary", r.toString(2)).row("Hex", r.toString(16).toUpperCase(Locale.ROOT)).row("Octal", r.toString(8)).rule().row("First number in decimal", a.toString()).row("Second number in decimal", b.toString());
        } catch (NumberFormatException e) { o.err(radix == 2 ? "Use only 0 and 1." : "Use 0–9 and A–F."); }
    }
}
