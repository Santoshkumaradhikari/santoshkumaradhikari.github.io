package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Add or remove 13 % VAT (and optional service charge, as on restaurant bills). */
class VatTool extends Tool {
    EditText amt, vat, svc;
    Ui.Seg mode;
    TextView[] hero;
    Ui.Table out;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "VAT · मूल्य अभिवृद्धि कर");
        u.sub(c, "The default is Nepal’s standard VAT rate. The optional charge field is for a what-if calculation, not a statement that a charge is required or permitted.");
        mode = u.seg(c, new String[]{"Add VAT to a price", "Take VAT out of a total"}, 0, i -> calc());
        amt = u.field(c, "Amount (Rs)", "1000", this::calc);
        LinearLayout r = u.row(c);
        vat = u.fieldIn(r, "VAT %", n4(Money.VAT), this::calc);
        svc = u.fieldIn(r, "Service charge %", "0", this::calc);
        hero = u.hero(c);
        out = u.table(c);
        calc();
    }

    void calc() {
        if (out == null) return;
        double a = Ui.num(amt), v = Ui.num(vat), s = Ui.num(svc);
        out.clear();
        if (!(a >= 0 && a <= 1e15 && v >= 0 && v <= 100 && s >= 0 && s <= 100)) {
            hero[0].setText("VAT estimate"); hero[1].setText("—");
            hero[2].setText("Enter a non-negative amount and rates between 0% and 100%."); return;
        }
        double base, sc, tax, total;
        if (mode.sel == 0) { base = a; sc = base * s / 100; tax = (base + sc) * v / 100; total = base + sc + tax; }
        else { total = a; base = total / ((1 + s / 100) * (1 + v / 100)); sc = base * s / 100; tax = (base + sc) * v / 100; }
        hero[0].setText(mode.sel == 0 ? "Total with VAT" : "Price before VAT");
        hero[1].setText(money(mode.sel == 0 ? total : base));
        hero[2].setText("VAT " + money(tax));
        out.add("Price before tax", money(base));
        if (s > 0) out.add("Service charge", money(sc));
        out.add("VAT", money(tax), true);
        out.add("Total", money(total));
    }
}
