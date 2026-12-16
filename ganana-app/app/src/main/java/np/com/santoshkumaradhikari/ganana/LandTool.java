package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Land area: Ropani-Aana-Paisa-Dam (hills) and Bigha-Kattha-Dhur (Terai) to and from sq ft and sq m. */
class LandTool extends Tool {
    Ui.Seg from;
    LinearLayout inputs;
    EditText[] f = new EditText[4];
    TextView[] hero;
    Ui.Table out;
    static final String[][] LABELS = {{"Ropani", "Aana", "Paisa", "Dam"}, {"Bigha", "Kattha", "Dhur"}, {"Square feet"}, {"Square metres"}};

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Land area · जग्गाको क्षेत्रफल");
        u.sub(c, "Enter land in any system; everything else updates. Exact factors, works offline.");
        from = u.seg(c, new String[]{"Ropani", "Bigha", "Sq ft", "Sq m"}, 0, i -> inputs());
        inputs = u.vbox(c);
        hero = u.hero(c);
        out = u.table(c);
        LinearLayout r = u.card(root);
        u.title(r, "Standard factors · मानक");
        Ui.Table t = u.table(r);
        t.add("1 ropani", "16 aana = 5,476 sq ft\n= 508.74 m² (74 ft × 74 ft)");
        t.add("1 aana", "4 paisa = 342.25 sq ft = 31.80 m²");
        t.add("1 paisa", "4 dam = 85.56 sq ft = 7.95 m²");
        t.add("1 dam", "21.39 sq ft = 1.99 m²");
        t.rule();
        t.add("1 bigha", "20 kattha = 72,900 sq ft\n= 6,772.63 m²");
        t.add("1 kattha", "20 dhur = 3,645 sq ft = 338.63 m²");
        t.add("1 dhur", "182.25 sq ft = 16.93 m²");
        t.rule();
        t.add("1 bigha", "≈ 13.31 ropani");
        t.add("1 ropani", "≈ 1.50 kattha");
        t.add("1 hectare", "≈ 19.66 ropani ≈ 1.48 bigha");
        u.sub(r, "Hill districts and Kathmandu valley use ropani; the Terai uses bigha. Land Revenue (Malpot) offices and survey maps use these factors. 1 sq ft = 0.09290304 m² exactly.");
        inputs();
    }

    void inputs() {
        inputs.removeAllViews();
        String[] l = LABELS[from.sel];
        LinearLayout row = u.row(inputs);
        for (int i = 0; i < 4; i++) f[i] = null;
        for (int i = 0; i < l.length; i++) f[i] = u.fieldIn(row, l[i], i == 0 ? (from.sel >= 2 ? "5476" : "1") : "0", this::calc);
        calc();
    }

    double sqft() {
        switch (from.sel) {
            case 0: return Measures.ropaniToSqft(Ui.num0(f[0]), Ui.num0(f[1]), Ui.num0(f[2]), Ui.num0(f[3]));
            case 1: return Measures.bighaToSqft(Ui.num0(f[0]), Ui.num0(f[1]), Ui.num0(f[2]));
            case 2: return Ui.num0(f[0]);
            default: return Ui.num0(f[0]) / Measures.SQFT_M2;
        }
    }

    void calc() {
        if (out == null || f[0] == null) return;
        double s = sqft();
        out.clear();
        double[] r = Measures.sqftToRopani(s), b = Measures.sqftToBigha(s);
        hero[0].setText("Area · क्षेत्रफल");
        hero[1].setText(n2(s) + " sq ft");
        hero[2].setText(n2(s * Measures.SQFT_M2) + " m²");
        out.add("Ropani-Aana-Paisa-Dam", (long) r[0] + "-" + (long) r[1] + "-" + (long) r[2] + "-" + n2(r[3]), true);
        out.add("Bigha-Kattha-Dhur", (long) b[0] + "-" + (long) b[1] + "-" + n2(b[2]), true);
        out.rule();
        out.add("In ropani", n4(s / Measures.ROPANI));
        out.add("In aana", n4(s / Measures.AANA));
        out.add("In bigha", n4(s / Measures.BIGHA));
        out.add("In kattha", n4(s / Measures.KATTHA));
        out.add("In dhur", n4(s / Measures.DHUR));
        out.add("Square metres", n2(s * Measures.SQFT_M2));
        out.add("Acres", n4(s / Measures.ACRE));
        out.add("Hectares", n4(s * Measures.SQFT_M2 / Measures.HECTARE_M2));
    }
}
