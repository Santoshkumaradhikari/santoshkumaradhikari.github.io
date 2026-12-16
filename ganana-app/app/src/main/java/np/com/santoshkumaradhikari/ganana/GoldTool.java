package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Gold and silver: tola, lal and grams, and the price of a piece of jewellery from the day's rate. */
class GoldTool extends Tool {
    EditText tola, lal, gram, rate, jarti, jyala;
    TextView[] hero;
    Ui.Table out;
    boolean busy;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Weight · तौल");
        u.sub(c, "1 tola = 100 lal = 11.664 grams. Type in any box.");
        LinearLayout r = u.row(c);
        tola = u.fieldIn(r, "Tola", "1", () -> sync(0));
        lal = u.fieldIn(r, "Lal", "0", () -> sync(0));
        gram = u.field(c, "Grams", "11.6638", () -> sync(1));
        LinearLayout p = u.card(root);
        u.title(p, "Price · मूल्य");
        u.sub(p, "Enter today's rate per tola. The Federation of Nepal Gold and Silver Dealers' Association (FENEGOSIDA) announces fine gold (chhapawal), tejabi gold and silver rates every morning except Saturdays.");
        rate = u.field(p, "Rate per tola (Rs)", "", this::calc);
        LinearLayout r2 = u.row(p);
        jarti = u.fieldIn(r2, "Jarti (wastage) %", "0", this::calc);
        jyala = u.fieldIn(r2, "Jyala (making) Rs", "0", this::calc);
        hero = u.hero(p);
        out = u.table(p);
        u.sub(p, "Jewellers add jarti as a % of the gold and charge jyala for the work; ask for both on the bill. Taxes, if any, are not included.");
        calc();
    }

    void sync(int src) {
        if (busy || out == null) return;
        busy = true;
        if (src == 0) {
            double t = Ui.num0(tola) + Ui.num0(lal) / 100;
            gram.setText(n4(t * Measures.TOLA_G).replace(",", ""));
        } else {
            double g = Ui.num0(gram), t = g / Measures.TOLA_G;
            long whole = (long) Math.floor(t + 1e-9);
            tola.setText(String.valueOf(whole));
            lal.setText(n4((t - whole) * 100).replace(",", ""));
        }
        busy = false;
        calc();
    }

    void calc() {
        if (out == null) return;
        double g = Ui.num0(gram), t = g / Measures.TOLA_G, rt = Ui.num(rate);
        out.clear();
        out.add("Tola", n4(t));
        out.add("Lal", n4(t * 100));
        out.add("Grams", n4(g));
        out.add("Troy ounces", n4(g / Measures.TROY_OZ_G));
        if (Double.isNaN(rt) || rt <= 0) { hero[0].setText("Price"); hero[1].setText("—"); hero[2].setText("Enter the rate per tola."); return; }
        double metal = t * rt, w = metal * Ui.num0(jarti) / 100, mk = Ui.num0(jyala);
        hero[0].setText("Price · जम्मा मूल्य");
        hero[1].setText(money(metal + w + mk));
        hero[2].setText(n4(t) + " tola at " + money(rt));
        out.rule();
        out.add("Metal value", money(metal));
        out.add("Jarti", money(w));
        out.add("Jyala", money(mk));
        out.add("Rate per gram", money(rt / Measures.TOLA_G));
        out.add("Rate per 10 grams", money(rt / Measures.TOLA_G * 10));
    }
}
