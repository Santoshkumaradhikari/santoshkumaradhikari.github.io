package np.com.santoshkumaradhikari.ganana;

/** Health, school grades and percentages. Pure Java, unit-tested. */
public final class Everyday {
    private Everyday() {}

    // ---------- Body ----------
    public static double bmi(double kg, double cm) { double m = cm / 100; return m > 0 ? kg / (m * m) : Double.NaN; }

    /** WHO adult classes. */
    public static String bmiWho(double b) { return b < 18.5 ? "Underweight" : b < 25 ? "Healthy weight" : b < 30 ? "Overweight" : "Obese"; }

    /** WHO expert consultation (Lancet 2004) public-health cut-offs for Asian populations. */
    public static String bmiAsian(double b) { return b < 18.5 ? "Underweight" : b < 23 ? "Healthy weight" : b < 27.5 ? "Increased risk" : "High risk"; }

    /** Mifflin–St Jeor resting energy, kcal a day. */
    public static double bmr(double kg, double cm, double age, boolean male) { return 10 * kg + 6.25 * cm - 5 * age + (male ? 5 : -161); }

    public static final double[] ACTIVITY = {1.2, 1.375, 1.55, 1.725, 1.9};

    /** Weight range for a BMI range at this height. */
    public static double weightFor(double bmi, double cm) { double m = cm / 100; return bmi * m * m; }

    // ---------- School grades (SEE and NEB, Letter Grading Directive) ----------
    public static final double[] GRADE_MIN = {90, 80, 70, 60, 50, 40, 35};
    public static final String[] GRADE = {"A+", "A", "B+", "B", "C+", "C", "D"};
    public static final double[] GRADE_POINT = {4.0, 3.6, 3.2, 2.8, 2.4, 2.0, 1.6};
    public static final String[] GRADE_TEXT = {"Outstanding", "Excellent", "Very good", "Good", "Satisfactory", "Acceptable", "Basic"};

    /** Index into the grade tables, or -1 for NG (below 35 %). */
    public static int grade(double pct) { for (int i = 0; i < GRADE_MIN.length; i++) if (pct >= GRADE_MIN[i]) return i; return -1; }

    /** Credit-weighted GPA; NaN if any subject is NG (NEB gives no GPA until every subject is graded). */
    public static double gpa(double[] pct, double[] credit) {
        double s = 0, c = 0;
        for (int i = 0; i < pct.length; i++) {
            int g = grade(pct[i]);
            if (g < 0) return Double.NaN;
            s += GRADE_POINT[g] * credit[i]; c += credit[i];
        }
        return c > 0 ? s / c : Double.NaN;
    }

    // ---------- Pregnancy ----------
    /** Days from the first day of the last period to the due date (Naegele's rule, adjusted for cycle length). */
    public static int dueDays(int cycle) { return 280 + (cycle - 28); }
}
