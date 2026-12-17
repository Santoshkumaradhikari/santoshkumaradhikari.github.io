package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Adult BMI screening with general categories, Asian action points and rough energy estimates. */
class BodyTool extends Tool {
    EditText kg, cm, ft, in, age;
    Ui.Seg sex, act;
    TextView[] hero;
    Ui.Table out;
    boolean busy;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "BMI and daily needs · स्वास्थ्य");
        u.sub(c, "For adults. A guide only, not a diagnosis.");
        kg = u.field(c, "Weight (kg)", "65", this::calc);
        cm = u.field(c, "Height (cm)", "165", () -> { syncFt(); calc(); });
        LinearLayout r = u.row(c);
        ft = u.fieldIn(r, "or feet", "5", this::syncCm);
        in = u.fieldIn(r, "inches", "5", this::syncCm);
        age = u.field(c, "Age (years)", "30", this::calc);
        sex = u.seg(c, new String[]{"Man", "Woman"}, 0, i -> calc());
        u.sub(c, "How active are you?");
        act = u.seg(c, new String[]{"Desk", "Light", "Moderate", "Very", "Hard labour"}, 1, i -> calc());
        hero = u.hero(c);
        out = u.table(c);

        LinearLayout n = u.card(root);
        u.title(n, "What the numbers mean");
        Ui.Table t = u.table(n);
        t.add("BMI below 18.5", "Underweight");
        t.add("18.5 – 22.9", "Below Asian action point\nWHO: up to 24.9");
        t.add("23 – 27.4", "Asian action point: 23\nWHO: overweight from 25");
        t.add("27.5 and above", "Asian action point: 27.5\nWHO: obese from 30");
        u.para(n, "• An expert consultation identified additional BMI public-health action points at 23 and 27.5 for Asian populations. These are not a diagnosis or a separate universal definition of healthy weight. Individual risk depends on more than BMI.");
        u.para(n, "• Daily energy uses the Mifflin–St Jeor equation times an activity factor. This is an estimate, not an individually measured calorie target.");
        u.sub(n, "Sources: WHO (BMI classes); WHO expert consultation, Lancet 2004 (Asian cut-offs); Mifflin et al. 1990. Ask a doctor or dietitian for advice on your own health, in pregnancy, or for children.");
        syncFt();
        calc();
    }

    void syncFt() {
        if (busy || in == null) return;
        double h = Ui.num(cm);
        if (Double.isNaN(h)) return;
        busy = true;
        double inches = h / 2.54;
        long f = (long) Math.floor(inches / 12);
        ft.setText(String.valueOf(f));
        in.setText(n4(Math.round((inches - f * 12) * 10) / 10.0));
        busy = false;
    }

    void syncCm() {
        if (busy || cm == null) return;
        busy = true;
        cm.setText(n4(Math.round((Ui.num0(ft) * 12 + Ui.num0(in)) * 2.54 * 10) / 10.0).replace(",", ""));
        busy = false;
        calc();
    }

    void calc() {
        if (out == null) return;
        double w = Ui.num(kg), h = Ui.num(cm), a = Ui.num(age);
        out.clear();
        if (!(w > 0 && w <= 1_000 && h >= 50 && h <= 260 && a >= 18 && a <= 120)) { hero[1].setText("—"); hero[2].setText("Enter adult age (18–120), weight and height."); return; }
        double b = Everyday.bmi(w, h);
        hero[0].setText("Body mass index · BMI");
        hero[1].setText(n2(b));
        hero[2].setText(Everyday.bmiWho(b) + " (general adult category)");
        out.add("Asian public-health action points", b >= 27.5 ? "At or above 27.5" : b >= 23 ? "At or above 23" : "Below 23");
        if (a >= 18 && a <= 100) {
            double bmr = Everyday.bmr(w, h, a, sex.sel == 0);
            double tdee = bmr * Everyday.ACTIVITY[act.sel];
            out.rule();
            out.add("Energy at rest (BMR)", Math.round(bmr) + " kcal a day");
            out.add("Energy for your day", Math.round(tdee) + " kcal a day", true);
            out.note("This model does not predict a fixed weekly change in weight.");
        } else out.note("Energy needs are shown for ages 18 to 100.");

    }
}
