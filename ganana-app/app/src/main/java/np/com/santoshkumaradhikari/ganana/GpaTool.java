package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** SEE and NEB (+2) grade and GPA from marks, using the letter grading table. */
class GpaTool extends Tool {
    final List<EditText[]> rows = new ArrayList<>();
    LinearLayout list;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Grade and GPA · ग्रेड");
        u.sub(c, "For SEE (class 10) and NEB class 11–12. Enter each subject's percentage and its credit hours (on the mark sheet).");
        list = u.vbox(c);
        double[][] demo = {{78, 4}, {85, 4}, {66, 4}, {91, 4}, {72, 4}, {58, 4}};
        for (double[] d : demo) addRow(n4(d[0]), n4(d[1]));
        LinearLayout r = u.hbox(c);
        ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = u.dp(10);
        u.chip(r, "+ Subject", v -> { addRow("", "4"); calc(); });
        u.chip(r, "− Last", v -> { if (rows.size() > 1) { rows.remove(rows.size() - 1); list.removeViewAt(list.getChildCount() - 1); calc(); } });
        hero = u.hero(c);
        out = u.table(c);

        LinearLayout n = u.card(root);
        u.title(n, "Grading table · ग्रेडिङ");
        Ui.Table t = u.table(n);
        for (int i = 0; i < Everyday.GRADE.length; i++) {
            String band = i == 0 ? "90 and above" : n4(Everyday.GRADE_MIN[i]) + " to under " + n4(Everyday.GRADE_MIN[i - 1]);
            t.add(band, Everyday.GRADE[i] + " · " + n4(Everyday.GRADE_POINT[i]) + " · " + Everyday.GRADE_TEXT[i]);
        }
        t.add("Below 35", "NG · not graded");
        u.para(n, "• Theory and internal (practical) parts are graded separately: you need at least 35 % in theory and 40 % in the internal part, or the subject is NG. NEB gives no GPA until every subject is graded; an NG subject can be taken again in the grade-increment exam.");
        u.para(n, "• GPA = sum of (grade point × credit hours) ÷ total credit hours. A subject's grade point here uses its total percentage; NEB grades theory and internal parts separately and combines them, so your mark sheet can differ slightly.");
        u.sub(n, "Letter grading table of the National Examinations Board (as published for SEE and class 11–12, 2083).");
        calc();
    }

    void addRow(String pct, String ch) {
        LinearLayout r = u.row(list);
        EditText p = u.fieldIn(r, "Subject " + (rows.size() + 1) + " %", pct, this::calc);
        EditText c = u.fieldIn(r, "Credit hours", ch, this::calc);
        rows.add(new EditText[]{p, c});
    }

    void calc() {
        if (out == null) return;
        out.clear();
        List<double[]> v = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[0].getText().toString().trim().isEmpty()) continue;
            double p = Ui.num(rows.get(i)[0]), c = Ui.num(rows.get(i)[1]);
            if (!(p >= 0 && p <= 100 && c > 0 && c <= 100)) {
                out.clear(); hero[0].setText("GPA estimate"); hero[1].setText("—");
                hero[2].setText("Check subject " + (i + 1) + ": enter marks from 0 to 100 and positive credits."); return;
            }
            v.add(new double[]{p, c});
            int g = Everyday.grade(p);
            out.add("Subject " + (i + 1) + " · " + n4(p) + " %", g < 0 ? "NG" : Everyday.GRADE[g] + " · " + n4(Everyday.GRADE_POINT[g]));
        }
        if (v.isEmpty()) { hero[1].setText("—"); hero[2].setText("Enter the marks."); return; }
        double[] ps = new double[v.size()], cs = new double[v.size()];
        double sum = 0, cr = 0;
        for (int i = 0; i < ps.length; i++) { ps[i] = v.get(i)[0]; cs[i] = v.get(i)[1]; sum += ps[i] * cs[i]; cr += cs[i]; }
        double gpa = Everyday.gpa(ps, cs);
        hero[0].setText("GPA estimate");
        if (Double.isNaN(gpa)) { hero[1].setText("NG"); hero[2].setText("A subject is below 35 %, so no GPA is given yet."); }
        else {
            hero[1].setText(String.format(java.util.Locale.US, "%.2f", gpa));
            hero[2].setText("Credit-weighted average " + n2(sum / cr) + " % · " + v.size() + " subjects");
        }
    }
}
