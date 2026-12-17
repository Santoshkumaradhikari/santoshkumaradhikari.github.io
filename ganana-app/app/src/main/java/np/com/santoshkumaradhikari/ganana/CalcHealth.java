package np.com.santoshkumaradhikari.ganana;

import static np.com.santoshkumaradhikari.ganana.Calc.*;

import java.util.List;

/** Fitness, pregnancy, nutrition and medical calculators. None of them is medical advice. */
final class CalcHealth {
    private CalcHealth() {}

    static Calc c(List<Calc> l, String g, String id, String t, String s) { Calc c = new Calc(Catalog.HEALTH, g, id, t, s); l.add(c); return c; }

    static final String[] ACT = {"Little or no exercise", "Light: 1–3 days a week", "Moderate: 3–5 days", "Hard: 6–7 days", "Very hard / physical job"};
    static final String DOCTOR = "A guide only, not medical advice. Ask a doctor or health worker about your own case.";

    static boolean positive(double x) { return Double.isFinite(x) && x > 0; }

    static boolean adultBody(Calc.V v) {
        return v.n0("age") >= 18 && v.n0("age") <= 120 && v.n0("kg") >= 25 && v.n0("kg") <= 400
                && v.n0("cm") >= 120 && v.n0("cm") <= 240;
    }

    static boolean whole(double x, int min, int max) {
        return x >= min && x <= max && x == Math.rint(x);
    }

    static double tdee(Calc.V v) { if (!adultBody(v)) return 0; return Everyday.bmr(v.n0("kg"), v.n0("cm"), v.n0("age"), v.c("sex") == 0) * Everyday.ACTIVITY[v.c("act")]; }

    static Calc body(Calc c) { return c.choice("sex", "", 0, "Male", "Female").num("age", "Age (years)", "30").num("cm", "Height (cm)", "168").num("kg", "Weight (kg)", "65"); }

    /** US Navy body fat % from cm measurements. */
    static double navy(boolean male, double cm, double neck, double waist, double hip) {
        double in = 1 / 2.54;
        return male ? 86.010 * Math.log10((waist - neck) * in) - 70.041 * Math.log10(cm * in) + 36.76
                : 163.205 * Math.log10((waist + hip - neck) * in) - 97.684 * Math.log10(cm * in) - 78.387;
    }

    /** eGFR, CKD-EPI 2021 (race-free). Creatinine in mg/dL. */
    static double egfr(double scr, double age, boolean female) {
        double k = female ? 0.7 : 0.9, a = female ? -0.241 : -0.302;
        return 142 * Math.pow(Math.min(scr / k, 1), a) * Math.pow(Math.max(scr / k, 1), -1.200) * Math.pow(0.9938, age) * (female ? 1.012 : 1);
    }

    static void add(List<Calc> l) {
        String g = "Fitness";
        c(l, g, "bmi", "BMI calculator", "Body mass index, WHO and Asian").link("body");
        body(c(l, g, "calorie", "Calorie calculator", "Calories a day to keep, lose or gain weight")).choice("act", "Activity", 1, ACT)
                .note("Mifflin–St Jeor resting estimate × activity factor. The scenarios use fixed calorie differences, not predicted weight loss or gain. For adults, not pregnancy or breastfeeding.")
                .f((v, o) -> {
                    double t = tdee(v); if (t <= 0) { o.err("Enter age, height and weight."); return; }
                    o.hero("To keep your weight", i(t) + " kcal a day", "");
                    o.row("250 kcal below estimate", i(t - 250) + " kcal/day").row("250 kcal above estimate", i(t + 250) + " kcal/day");
                    o.note("These are comparison scenarios, not intake targets. Actual weight response varies and changes over time.");
                });
        body(c(l, g, "bodyfat", "Body fat calculator", "US Navy tape method and BMI method")).num("neck", "Neck (cm)", "38").num("waist", "Waist (cm: male at navel; female at narrowest)", "85").num("hip", "Hips at widest point, women only (cm)", "95")
                .note("US Navy circumference method (Hodgdon & Beckett); the BMI method is Deurenberg's formula. Measure in the morning, relaxed.")
                .f((v, o) -> {
                    if (!adultBody(v) || !positive(v.n0("neck")) || !positive(v.n0("waist")) || (v.c("sex") == 1 && !positive(v.n0("hip")))) { o.err("Enter valid adult age, height, weight and tape measurements."); return; }
                    boolean m = v.c("sex") == 0; double bf = navy(m, v.n0("cm"), v.n0("neck"), v.n0("waist"), v.n0("hip"));
                    if (Double.isNaN(bf) || bf <= 0 || bf > 70) { o.err("Check the tape measurements and units."); return; }
                    double bmi = Everyday.bmi(v.n0("kg"), v.n0("cm")), deur = 1.20 * bmi + 0.23 * v.n0("age") - 10.8 * (m ? 1 : 0) - 5.4;
                    o.hero("Body fat (Navy tape estimate)", pct(bf), "Not a diagnosis");
                    o.row("Fat mass", n2(v.n0("kg") * bf / 100) + " kg").row("Lean mass", n2(v.n0("kg") * (1 - bf / 100)) + " kg").row("BMI method estimate", pct(deur));
                });
        body(c(l, g, "bmr", "BMR calculator", "Basal metabolic rate, three formulas")).num("bf", "Body fat % (for Katch–McArdle, optional)", "")
                .f((v, o) -> {
                    if (!adultBody(v) || (v.has("bf") && !(v.n0("bf") > 0 && v.n0("bf") < 100))) { o.err("Enter adult age, height and weight; any body fat percentage must be between 0 and 100."); return; }
                    boolean m = v.c("sex") == 0; double kg = v.n0("kg"), cm = v.n0("cm"), a = v.n0("age");
                    double mif = Everyday.bmr(kg, cm, a, m), hb = m ? 88.362 + 13.397 * kg + 4.799 * cm - 5.677 * a : 447.593 + 9.247 * kg + 3.098 * cm - 4.330 * a;
                    o.hero("BMR (Mifflin–St Jeor)", i(mif) + " kcal a day", "Energy your body uses at complete rest");
                    o.row("Harris–Benedict (revised)", i(hb) + " kcal");
                    if (v.has("bf")) o.row("Katch–McArdle", i(370 + 21.6 * kg * (1 - v.n0("bf") / 100)) + " kcal");
                });
        c(l, g, "idealweight", "Ideal weight calculator", "Four clinical formulas and BMI range")
                .choice("sex", "", 0, "Male", "Female").num("cm", "Height (cm)", "168")
                .note("Robinson (1983), Miller (1983), Devine (1974) and Hamwi (1964) formulas; designed for adults over 152 cm (5 ft).")
                .f((v, o) -> {
                    boolean m = v.c("sex") == 0; double in = v.n0("cm") / 2.54 - 60;
                    if (in < 0 || v.n0("cm") > 240) { o.err("These historical formulas are shown for heights from 152.4 to 240 cm."); return; }
                    double rob = (m ? 52 : 49) + (m ? 1.9 : 1.7) * in, mil = (m ? 56.2 : 53.1) + (m ? 1.41 : 1.36) * in, dev = (m ? 50 : 45.5) + 2.3 * in, ham = (m ? 48 : 45.5) + (m ? 2.7 : 2.2) * in;
                    o.hero("Historical reference weight", n2((rob + mil + dev + ham) / 4) + " kg", "Average of four formulas, not a personal goal");
                    o.row("Robinson", n2(rob) + " kg").row("Miller", n2(mil) + " kg").row("Devine", n2(dev) + " kg").row("Hamwi", n2(ham) + " kg")
                            .row("Healthy BMI range (WHO)", n2(Everyday.weightFor(18.5, v.n0("cm"))) + "–" + n2(Everyday.weightFor(24.9, v.n0("cm"))) + " kg");
                });
        c(l, g, "pace", "Pace calculator", "Running pace, time and race splits")
                .choice("solve", "Find", 0, "Pace", "Time", "Distance").num("km", "Distance (km)", "10").num("h", "Time: hours", "0").num("m", "Time: minutes", "55").num("s", "Time: seconds", "0").num("pm", "Pace: minutes per km", "5").num("ps", "Pace: seconds per km", "30")
                .f((v, o) -> {
                    double t = v.n0("h") * 3600 + v.n0("m") * 60 + v.n0("s"), pace = v.n0("pm") * 60 + v.n0("ps"), km = v.n0("km");
                    if (v.c("solve") == 0) { if (km <= 0) { o.err("Enter the distance."); return; } pace = t / km; }
                    else if (v.c("solve") == 1) t = pace * km;
                    else { if (pace <= 0) { o.err("Enter the pace."); return; } km = t / pace; }
                    if (pace <= 0 || t <= 0) { o.err("Enter the time and distance."); return; }
                    o.hero(v.c("solve") == 0 ? "Pace" : v.c("solve") == 1 ? "Time" : "Distance", v.c("solve") == 0 ? clock(pace) + " /km" : v.c("solve") == 1 ? clock(t) : n2(km) + " km", "Speed " + n2(km / (t / 3600)) + " km/h");
                    o.row("Pace per mile", clock(pace * 1.609344)).rule();
                    double[] race = {5, 10, 21.0975, 42.195}; String[] nm = {"5 km", "10 km", "Half marathon", "Marathon"};
                    for (int k = 0; k < 4; k++) o.row(nm[k] + " at this pace", clock(pace * race[k]));
                });
        c(l, g, "heartzones", "Heart rate zones", "Training zones by Karvonen")
                .num("age", "Age", "30").num("rest", "Resting heart rate (beats/min)", "65").num("max", "Max heart rate if known (blank = 220 − age)", "")
                .f((v, o) -> {
                    double mx = v.has("max") ? v.n0("max") : 220 - v.n0("age"), r = v.n0("rest"), res = mx - r;
                    if (!(v.n0("age") >= 18 && v.n0("age") <= 120 && r > 0 && res > 0 && mx <= 260)) { o.err("Enter adult age and a resting rate below the maximum."); return; }
                    o.hero("Max heart rate", i(mx) + " bpm", "Heart rate reserve " + i(res));
                    String[] z = {"Zone 1 · very light (50–60 %)", "Zone 2 · light (60–70 %)", "Zone 3 · moderate, aerobic (70–80 %)", "Zone 4 · hard, threshold (80–90 %)", "Zone 5 · maximum (90–100 %)"};
                    for (int k = 0; k < 5; k++) o.row(z[k], i(r + res * (0.5 + k * 0.1)) + "–" + i(r + res * (0.6 + k * 0.1)) + " bpm");
                });
        c(l, g, "armybf", "Army body fat calculator", "Historical US Army one-site estimate (2023)")
                .choice("sex", "", 0, "Male", "Female").num("age", "Age", "25").num("kg", "Weight (kg)", "75").num("waist", "Abdomen at the navel (cm)", "86")
                .note("US Army Directive 2023-11: %BF = −26.97 − 0.12 × weight (lb) + 1.99 × abdomen (in) for men; −9.15 − 0.015 × weight + 1.27 × abdomen for women. Limits: men 17–20: 20 %, 21–27: 22 %, 28–39: 24 %, 40+: 26 %; women 30 / 32 / 34 / 36 %.")
                .f((v, o) -> {
                    boolean m = v.c("sex") == 0; double lb = v.n0("kg") * 2.20462, in = v.n0("waist") / 2.54, a = v.n0("age");
                    double bf = m ? -26.97 - 0.12 * lb + 1.99 * in : -9.15 - 0.015 * lb + 1.27 * in;
                    if (!(a >= 17 && a <= 120 && lb > 0 && in > 0 && bf > 0 && bf < 100)) { o.err("Enter valid measurements and age for the historical model."); return; }
                    int lim = (a < 21 ? 20 : a < 28 ? 22 : a < 40 ? 24 : 26) + (m ? 0 : 10);
                    o.hero("Body fat", pct(bf), bf <= lim ? "At or below the old " + lim + " % reference" : "Above the old " + lim + " % reference");
                });
        c(l, g, "lbm", "Lean body mass calculator", "Boer, James and Hume equations")
                .choice("sex", "", 0, "Male", "Female").num("cm", "Height (cm)", "170").num("kg", "Weight (kg)", "70")
                .f((v, o) -> {
                    boolean m = v.c("sex") == 0; double h = v.n0("cm"), w = v.n0("kg");
                    if (!positive(h) || !positive(w)) { o.err("Enter positive height and weight."); return; }
                    double boer = m ? 0.407 * w + 0.267 * h - 19.2 : 0.252 * w + 0.473 * h - 48.3;
                    double james = m ? 1.1 * w - 128 * (w / h) * (w / h) : 1.07 * w - 148 * (w / h) * (w / h);
                    double hume = m ? 0.32810 * w + 0.33929 * h - 29.5336 : 0.29569 * w + 0.41813 * h - 43.2933;
                    if (!(boer > 0 && boer <= w && james > 0 && james <= w && hume > 0 && hume <= w)) { o.err("These formulas do not give physically possible results for the supplied measurements."); return; }
                    o.hero("Lean body mass (Boer)", n2(boer) + " kg", "Body fat about " + pct((1 - boer / w) * 100));
                    o.row("James", n2(james) + " kg").row("Hume", n2(hume) + " kg");
                });
        c(l, g, "healthyweight", "Healthy weight calculator", "WHO and Asian ranges for your height")
                .num("cm", "Height (cm)", "165").num("kg", "Your weight (kg, optional)", "")
                .note("WHO: BMI 18.5–24.9. For South Asian adults WHO's expert consultation (2004) suggests acting from a BMI of 23.")
                .f((v, o) -> {
                    double h = v.n0("cm"); if (h <= 0) { o.err("Enter your height."); return; }
                    o.hero("Healthy weight (WHO)", n2(Everyday.weightFor(18.5, h)) + "–" + n2(Everyday.weightFor(24.9, h)) + " kg", "");
                    o.row("Illustrative range below Asian risk action point (BMI 18.5–22.9)", n2(Everyday.weightFor(18.5, h)) + "–" + n2(Everyday.weightFor(22.9, h)) + " kg");
                    if (v.has("kg")) { double b = Everyday.bmi(v.n0("kg"), h); o.row("Your BMI", n2(b)).row("WHO", Everyday.bmiWho(b)).row("Asian", Everyday.bmiAsian(b)); }
                });
        c(l, g, "burned", "Calories burned calculator", "By activity (MET values)")
                .choice("act", "Activity", 2, "Walking, slow (2.8 MET)", "Walking, brisk (4.3)", "Running 8 km/h (8.3)", "Running 10 km/h (9.8)", "Cycling, moderate (8.0)", "Swimming, laps (7.0)", "Hiking uphill (7.8)", "Yoga (2.5)", "Dancing (5.0)", "Football (7.0)", "Cricket (4.8)", "Housework (3.3)", "Weight lifting (5.0)", "Skipping rope (11.8)")
                .num("kg", "Your weight (kg)", "65").num("min", "Minutes", "30")
                .note("kcal = MET × 3.5 × weight (kg) ÷ 200 × minutes. Activity values are illustrative approximations, not direct measurements. See the Adult Compendium of Physical Activities for more specific descriptions.")
                .f((v, o) -> {
                    double[] met = {2.8, 4.3, 8.3, 9.8, 8.0, 7.0, 7.8, 2.5, 5.0, 7.0, 4.8, 3.3, 5.0, 11.8};
                    if (!positive(v.n0("kg")) || !positive(v.n0("min"))) { o.err("Enter positive weight and duration."); return; }
                    double k = met[v.c("act")] * 3.5 * v.n0("kg") / 200 * v.n0("min");
                    o.hero("Calories burned", i(k) + " kcal", "");
                    o.row("Per hour", i(k / v.n0("min") * 60) + " kcal");
                });
        c(l, g, "onerep", "One rep max calculator", "1RM and training loads")
                .num("w", "Weight lifted (kg)", "80").num("reps", "Repetitions done", "6")
                .f((v, o) -> {
                    double w = v.n0("w"), r = v.n0("reps"); if (!whole(r, 1, 12) || !positive(w)) { o.err("Enter positive weight and a whole number of reps from 1 to 12."); return; }
                    double ep = r == 1 ? w : w * (1 + r / 30), br = w * 36 / (37 - r), rm = (ep + br) / 2;
                    o.hero("One rep max", n2(rm) + " kg", "Epley " + n2(ep) + " · Brzycki " + n2(br));
                    int[] p = {95, 90, 85, 80, 75, 70, 65, 60};
                    int[] reps = {2, 4, 6, 8, 10, 12, 15, 20};
                    for (int k = 0; k < p.length; k++) o.row(p[k] + " % · about " + reps[k] + " reps", n2(rm * p[k] / 100) + " kg");
                });

        g = "Pregnancy";
        c(l, g, "pregcalc", "Pregnancy calculator", "Week, trimester and due date").link("pregnancy");
        c(l, g, "pregconception", "Pregnancy conception calculator", "When conception probably happened")
                .date("due", "Due date", 200)
                .f((v, o) -> {
                    int d = v.c("due"), c0 = d - 266;
                    o.hero("Likely conception", Patro.adText(v.p.ad(c0)), "Illustrative range (not a confidence interval): " + Patro.adText(v.p.ad(c0 - 3)) + " to " + Patro.adText(v.p.ad(c0 + 3)));
                    o.row("In BS", v.p.bsText(c0, false)).row("Last period started about", day(v.p, d - 280)).note("Intercourse up to 5 days before ovulation can lead to pregnancy, so the act may be a few days earlier.");
                });
        c(l, g, "duedate", "Due date calculator", "From last period, conception, IVF or ultrasound")
                .choice("m", "Based on", 0, "Last period", "Conception", "IVF day-3 transfer", "IVF day-5 transfer", "Ultrasound").date("d", "Date", -60).num("cycle", "Cycle length (days)", "28").num("uw", "Ultrasound: weeks", "8").num("ud", "Ultrasound: days", "0")
                .f((v, o) -> {
                    int d = v.c("d"); int due;
                    if (v.c("m") == 0 && !whole(v.n0("cycle"), 20, 45)) { o.err("Enter a whole cycle length from 20 to 45 days."); return; }
                    if (v.c("m") == 4 && !(whole(v.n0("uw"), 0, 42) && whole(v.n0("ud"), 0, 6) && v.n0("uw") * 7 + v.n0("ud") <= 294)) { o.err("Enter ultrasound gestational age from 0 to 42 weeks, using 0–6 extra days."); return; }
                    switch (v.c("m")) {
                        case 0: due = d + 280 + (int) Math.round(v.n0("cycle") - 28); break;
                        case 1: due = d + 266; break;
                        case 2: due = d + 263; break;
                        case 3: due = d + 261; break;
                        default: due = d + 280 - (int) Math.round(v.n0("uw") * 7 + v.n0("ud"));
                    }
                    int today = v.p.nOf(Tool.todayNepal()), ga = 280 - (due - today);
                    o.hero("Due date", Patro.adText(v.p.ad(due)), v.p.bsText(due, false));
                    if (ga >= 0 && ga <= 300) o.row("Pregnant today", ga / 7 + " weeks " + ga % 7 + " days").row("Trimester", ga < 98 ? "First" : ga < 196 ? "Second" : "Third");
                    o.note("The due date estimates 40 weeks. Use your antenatal team’s recorded date if it differs.");
                });
        c(l, g, "pregweight", "Pregnancy weight gain calculator", "Population guidance, not a personal target")
                .num("cm", "Height (cm)", "158").num("kg", "Weight before pregnancy (kg)", "55").num("week", "Week of pregnancy now", "20").choice("twins", "", 0, "One baby", "Twins")
                .note("Population ranges for one baby (Institute of Medicine, 2009) or twins (CDC, 2024). Ask your maternity team about a personal target, especially with complications or three or more babies. " + DOCTOR)
                .f((v, o) -> {
                    double b = Everyday.bmi(v.n0("kg"), v.n0("cm")); if (!positive(b)) { o.err("Enter positive height and weight before pregnancy."); return; }
                    int k = b < 18.5 ? 0 : b < 25 ? 1 : b < 30 ? 2 : 3;
                    double[][] tot = {{12.5, 18}, {11.5, 16}, {7, 11.5}, {5, 9}}, tw = {{22.7, 28.1}, {16.8, 24.5}, {14.1, 22.7}, {11.3, 19.1}}, wk = {{0.44, 0.58}, {0.35, 0.50}, {0.23, 0.33}, {0.17, 0.27}};
                    double[] t = v.c("twins") == 1 ? tw[k] : tot[k];
                    double w = v.n0("week");
                    if (w < 0 || w > 42) { o.err("Enter a week from 0 to 42."); return; }
                    double lo = w <= 13 ? 0.5 * w / 13 : 0.5 + (w - 13) * wk[k][0], hi = w <= 13 ? 2 * w / 13 : 2 + (w - 13) * wk[k][1];
                    o.hero("Population range for total gain", g(t[0]) + "–" + g(t[1]) + " kg", "BMI before pregnancy " + n2(b));
                    if (v.c("twins") == 0) o.row("Gain by week " + i(w), n2(lo) + "–" + n2(hi) + " kg").row("Weight by week " + i(w), n2(v.n0("kg") + lo) + "–" + n2(v.n0("kg") + hi) + " kg");
                });
        c(l, g, "ovulation", "Ovulation calculator", "Fertile window and ovulation dates")
                .date("lmp", "First day of last period", -10).num("cycle", "Cycle length (days)", "28").num("luteal", "Luteal phase (days, usually 14)", "14")
                .note("Calendar estimate only: the app subtracts the entered interval from the next estimated period. The approximate window is the five days before ovulation through ovulation day. Do not use this for contraception.")
                .f((v, o) -> {
                    int cy = (int) v.n0("cycle"); if (!whole(v.n0("cycle"), 20, 45)) { o.err("Enter a whole cycle length from 20 to 45 days."); return; }
                    if (!whole(v.n0("luteal"), 1, cy - 1)) { o.err("Enter a whole luteal phase shorter than the cycle."); return; }
                    int ov = v.c("lmp") + cy - (int) v.n0("luteal");
                    o.hero("Next ovulation", Patro.adText(v.p.ad(ov)), v.p.bsText(ov, false));
                    for (int k = 0; k < 3; k++) { int x = ov + k * cy; o.row("Cycle " + (k + 1) + " fertile window", Patro.adText(v.p.ad(x - 5)) + " – " + Patro.adText(v.p.ad(x))); }
                });
        c(l, g, "conception", "Conception calculator", "Best days to conceive and the due date")
                .date("lmp", "First day of last period", 0).num("cycle", "Cycle length (days)", "28")
                .f((v, o) -> {
                    int cy = (int) v.n0("cycle"); if (!whole(v.n0("cycle"), 20, 45)) { o.err("Enter a whole cycle length from 20 to 45 days."); return; }
                    int ov = v.c("lmp") + cy - 14;
                    o.hero("Best days", Patro.adText(v.p.ad(ov - 2)) + " – " + Patro.adText(v.p.ad(ov)), "Most fertile: the 2 days before ovulation and ovulation day");
                    o.row("Fertile window", Patro.adText(v.p.ad(ov - 5)) + " – " + Patro.adText(v.p.ad(ov))).row("Due date if you conceive", day(v.p, ov + 266)).note("Calendar estimate only. Do not use this for contraception.");
                });
        c(l, g, "period", "Period calculator", "Next six periods")
                .date("lmp", "First day of last period", -5).num("cycle", "Cycle length (days)", "28").num("len", "Period lasts (days)", "5")
                .f((v, o) -> {
                    int cy = (int) v.n0("cycle"), len = (int) v.n0("len");
                    if (!whole(v.n0("cycle"), 20, 45) || !whole(v.n0("len"), 1, cy - 1)) { o.err("Enter whole days: cycle 20–45 days, duration at least one day and shorter than the cycle."); return; }
                    int next = v.c("lmp") + cy;
                    o.hero("Next period", Patro.adText(v.p.ad(next)), v.p.bsText(next, false));
                    for (int k = 0; k < 6; k++) { int s = next + k * cy; o.row(Patro.adText(v.p.ad(s)), "to " + Patro.adText(v.p.ad(s + len - 1)) + "\novulation ~" + Patro.adText(v.p.ad(s + cy - 14))); }
                });

        g = "Nutrition and medical";
        c(l, g, "water", "Water intake reference", "Total water from foods and beverages")
                .choice("reference", "Adult reference", 0, "Men", "Women")
                .note("US and Canadian National Academies Dietary Reference Intakes. These are population reference values from observed intake, not a personalised target. Follow your clinician’s advice if you have a fluid limit.")
                .f((v, o) -> {
                    boolean men = v.c("reference") == 0;
                    o.hero("Reference total water", men ? "3.7 L/day" : "2.7 L/day", "Includes food and all drinks");
                    o.row("From drinks in reference data", men ? "About 3.0 L" : "About 2.2 L")
                     .note("Heat, sweat, pregnancy, breastfeeding and illness can change needs. Do not force water intake based on this reference.");
                });
        c(l, g, "quit", "Quit addiction calculator", "Money and health since you stopped")
                .choice("what", "", 0, "Smoking", "Drinking").date("since", "Quit date", -30).num("perday", "Cigarettes or drinks a day", "10").num("cost", "Cost of one (Rs)", "25")
                .f((v, o) -> {
                    int days = v.p.nOf(Tool.todayNepal()) - v.c("since"); if (days < 0) { o.err("The quit date is in the future."); return; }
                    double n = days * v.n0("perday");
                    o.hero("Money saved", rs(n * v.n0("cost")), days + " days free");
                    o.row(v.c("what") == 0 ? "Cigarettes not smoked" : "Drinks not taken", i(n)).row("Saved in a year at this rate", rs(365 * v.n0("perday") * v.n0("cost")));
                    if (v.c("what") == 1) o.note("If you may be dependent on alcohol, suddenly stopping can be dangerous. Ask a health professional for withdrawal support.");
                    else o.note("Quitting reduces many health risks over time. This app cannot estimate your personal health gain.");
                });
        Calc macro = body(c(l, g, "macro", "Macro calculator", "Protein, carbs and fat by goal")).choice("act", "Activity", 1, ACT).choice("goal", "Goal", 1, "Lose", "Keep", "Gain").choice("diet", "Diet", 0, "Balanced", "Low carb", "High protein", "Low fat");
        macro.f((v, o) -> {
            double t = tdee(v) + (v.c("goal") - 1) * 500; if (t <= 0) { o.err("Enter age, height and weight."); return; }
            int[][] sp = {{25, 50, 25}, {30, 25, 45}, {40, 35, 25}, {25, 60, 15}}; int[] s = sp[v.c("diet")];
            o.hero("Calories", i(t) + " kcal a day", "Protein " + s[0] + " % · carbs " + s[1] + " % · fat " + s[2] + " %");
            o.row("Protein", i(t * s[0] / 400) + " g").row("Carbohydrate", i(t * s[1] / 400) + " g").row("Fat", i(t * s[2] / 900) + " g").note("1 g protein or carbohydrate = 4 kcal; 1 g fat = 9 kcal.");
        });
        body(c(l, g, "carbs", "Carbohydrate calculator", "Daily carbs by activity and goal")).choice("act", "Activity", 1, ACT).choice("goal", "Goal", 1, "Lose", "Keep", "Gain")
                .note("The US Dietary Reference Intakes list carbohydrates at 45–65% of energy, with an adult population RDA of 130 g/day. This is not a personal minimum.")
                .f((v, o) -> {
                    double t = tdee(v) + (v.c("goal") - 1) * 500; if (t <= 0) { o.err("Enter age, height and weight."); return; }
                    o.hero("Carbohydrate a day", i(t * 0.45 / 4) + "–" + i(t * 0.65 / 4) + " g", "of " + i(t) + " kcal");
                    o.row("40 % (lower-carb)", i(t * 0.40 / 4) + " g").row("55 % (middle)", i(t * 0.55 / 4) + " g").note("A plate of rice (1 cup cooked, ~200 g) has about 55 g of carbohydrate.");
                });
        c(l, g, "protein", "Protein calculator", "RDA, active and muscle-building targets")
                .num("kg", "Weight (kg)", "65").choice("who", "You are", 0, "Not very active", "Active / sports", "Building muscle", "Pregnant", "Over 65")
                .note("US adult RDA 0.8 g/kg/day; other options are illustrative ranges (not individual prescriptions). For the pregnancy scenario, use weight before pregnancy and confirm needs with your maternity team.")
                .f((v, o) -> {
                    if (!positive(v.n0("kg"))) { o.err("Enter a positive weight in kilograms."); return; }
                    double[][] r = {{0.8, 0.8}, {1.2, 1.6}, {1.6, 2.2}, {1.1, 1.1}, {1.0, 1.2}}; double[] x = r[v.c("who")]; double k = v.n0("kg");
                    o.hero("Protein a day", (x[0] == x[1] ? i(k * x[0]) : i(k * x[0]) + "–" + i(k * x[1])) + " g", "");
                    o.note("About 7 g in one egg, 9 g in a cup of cooked dal, 25 g in 100 g of chicken.");
                });
        body(c(l, g, "fat", "Fat intake calculator", "Total and saturated fat limits")).choice("act", "Activity", 1, ACT)
                .note("WHO adult population guidance: generally at least 15 % of energy from fat, and 30 % or less may help prevent unhealthy weight gain. Saturated fat at most 10 %, trans fat at most 1 %. Not an individual diet prescription.")
                .f((v, o) -> {
                    double t = tdee(v); if (t <= 0) { o.err("Enter age, height and weight."); return; }
                    o.hero("Total fat a day", i(t * 0.15 / 9) + "–" + i(t * 0.30 / 9) + " g", "of " + i(t) + " kcal");
                    o.row("Saturated fat, approximate upper limit", i(t * 0.10 / 9) + " g").row("Trans fat, approximate upper limit", n2(t * 0.01 / 9) + " g").note("One tablespoon of ghee or oil is about 14 g of fat.");
                });
        body(c(l, g, "tdee", "TDEE calculator", "Total daily energy expenditure")).choice("act", "Activity", 1, ACT)
                .f((v, o) -> {
                    double b = adultBody(v) ? Everyday.bmr(v.n0("kg"), v.n0("cm"), v.n0("age"), v.c("sex") == 0) : 0; if (b <= 0) { o.err("Enter age, height and weight."); return; }
                    o.hero("TDEE", i(b * Everyday.ACTIVITY[v.c("act")]) + " kcal a day", "BMR " + i(b));
                    for (int k = 0; k < ACT.length; k++) o.row(ACT[k], i(b * Everyday.ACTIVITY[k]) + " kcal");
                });
        c(l, g, "gfr", "GFR calculator", "Kidney function, CKD-EPI 2021")
                .choice("sex", "", 0, "Male", "Female").num("age", "Age", "50").num("scr", "Serum creatinine", "1.0").choice("unit", "Unit", 0, "mg/dL", "µmol/L")
                .note("CKD-EPI 2021 creatinine equation for adults with stable kidney function. A single result does not diagnose chronic kidney disease; interpretation also uses trends, urine albumin and other clinical evidence. Do not use during pregnancy or when creatinine is changing rapidly. " + DOCTOR)
                .f((v, o) -> {
                    double s = v.n0("scr") / (v.c("unit") == 1 ? 88.4 : 1); if (!Double.isFinite(s) || !Double.isFinite(v.n0("age")) || s <= 0 || v.n0("age") < 18) { o.err("Enter creatinine; for adults (18+) only."); return; }
                    double e = egfr(s, v.n0("age"), v.c("sex") == 1);
                    if (!Double.isFinite(e) || e <= 0) { o.err("The estimated result is outside the numeric range."); return; }
                    o.hero("eGFR", i(e) + " mL/min/1.73 m²", "Estimate, not a diagnosis")
                        .note("Discuss unexpected results with a clinician. Do not use this estimate for medication dosing.");
                });
        c(l, g, "bodytype", "Body type calculator", "Waist-to-hip and waist-to-height ratios")
                .choice("sex", "", 0, "Male", "Female").num("waist", "Waist (cm)", "86").num("hip", "Hips (cm)", "98").num("cm", "Height (cm)", "168")
                .note("Common screening reference points: waist-to-hip 0.90 (men) and 0.85 (women); waist-to-height 0.50. Not diagnostic thresholds.")
                .f((v, o) -> {
                    double waist = v.n0("waist"), hip = v.n0("hip"), height = v.n0("cm");
                    if (!positive(waist) || !positive(hip) || !positive(height)) { o.err("Enter positive waist, hip and height measurements."); return; }
                    boolean m = v.c("sex") == 0;
                    double whr = waist / hip, whtr = waist / height;
                    o.hero("Waist-to-hip ratio", n2(whr), whr >= (m ? 0.90 : 0.85) ? "At or above the screening point" : "Below the screening point");
                    o.row("Waist-to-height ratio", n2(whtr) + (whtr >= 0.5 ? " (at or above 0.50)" : " (below 0.50)"));
                    o.note("These ratios do not diagnose disease or establish that you are healthy.");
                });
        c(l, g, "bsa", "Body surface area calculator", "Mosteller, Du Bois and Haycock")
                .num("cm", "Height (cm)", "170").num("kg", "Weight (kg)", "70")
                .f((v, o) -> {
                    double h = v.n0("cm"), w = v.n0("kg"); if (h <= 0 || w <= 0) { o.err("Enter height and weight."); return; }
                    o.hero("BSA (Mosteller)", g(Math.round(Math.sqrt(h * w / 3600) * 1000) / 1000.0) + " m²", "");
                    o.row("Du Bois", g(Math.round(0.007184 * Math.pow(h, 0.725) * Math.pow(w, 0.425) * 1000) / 1000.0) + " m²").row("Haycock", g(Math.round(0.024265 * Math.pow(h, 0.3964) * Math.pow(w, 0.5378) * 1000) / 1000.0) + " m²");
                });
        c(l, g, "bac", "BAC calculator", "Blood alcohol content (Widmark)")
                .choice("sex", "", 0, "Male", "Female").num("kg", "Weight (kg)", "70").num("drinks", "Standard drinks (10 g alcohol each)", "3").num("hours", "Hours since the first drink", "2")
                .note("Widmark: BAC = alcohol (g) ÷ (body weight (g) × r) × 100 − 0.015 × hours, with r = 0.68 for men and 0.55 for women. A 650 mL beer at 5 % ABV has about 26 g of alcohol; 30 mL of 40 % ABV spirits has about 9.5 g. The model does not measure BAC or establish sobriety. Never use it to decide whether to drive or operate machinery.")
                .f((v, o) -> {
                    double kg = v.n0("kg"), drinks = v.n0("drinks"), hours = v.n0("hours");
                    if (!Double.isFinite(kg) || !Double.isFinite(drinks) || !Double.isFinite(hours) || kg <= 0 || drinks < 0 || hours < 0) {
                        o.err("Enter positive weight, non-negative drinks and non-negative hours."); return;
                    }
                    double r = v.c("sex") == 0 ? 0.68 : 0.55;
                    double b = drinks / kg / r - 0.015 * hours;
                    if (!Double.isFinite(b) || b > 1) { o.err("Check input units; the estimate is outside the model range."); return; }
                    b = Math.max(0, b);
                    o.hero("Model BAC estimate", g(Math.round(b * 1000) / 1000.0) + " %", "Not a sobriety or driving test");
                    o.row("In g/L (‰)", g(Math.round(b * 10 * 100) / 100.0));
                });
    }

    static String clock(double sec) {
        long s = Math.round(sec);
        return s >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
