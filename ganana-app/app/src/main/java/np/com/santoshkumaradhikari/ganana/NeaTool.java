package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** NEA household electricity bill from units used, by meter size. */
class NeaTool extends Tool {
    EditText units, prev, now;
    Ui.Seg meter, vat;
    TextView[] hero;
    Ui.Table out;
    boolean busy;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Electricity bill · बिजुली बिल");
        u.sub(c, "Nepal Electricity Authority, household single-phase meter. Enter the units (kWh) used in the month, or the two meter readings.");
        meter = u.seg(c, Money.NEA_METER, 1, i -> calc());
        units = u.field(c, "Units used this month", "120", this::calc);
        LinearLayout r = u.row(c);
        prev = u.fieldIn(r, "Last reading", "", this::readings);
        now = u.fieldIn(r, "This reading", "", this::readings);
        vat = u.seg(c, new String[]{"From Poush 1, 2083", "Earlier FY 2083/84"}, 0, i -> calc());
        hero = u.hero(c);
        out = u.table(c);

        LinearLayout n = u.card(root);
        u.title(n, "Tariff used · दर");
        Ui.Table t = u.table(n);
        String[] blocks = {"0–20 units", "21–30", "31–50", "51–100", "101–250", "Above 250"};
        for (int i = 0; i < blocks.length; i++) {
            String rate = i == 0 ? "5 A: free if total ≤ 20, else Rs 3\n15 A Rs 4 · 30 A Rs 5 · 60 A Rs 6" : "Rs " + n4(Money.NEA_RATE[i]) + " a unit";
            t.add(blocks[i], rate + "\nService: Rs " + n4(Money.NEA_SERVICE[0][i]) + " / " + n4(Money.NEA_SERVICE[1][i]) + " / " + n4(Money.NEA_SERVICE[2][i]) + " / " + n4(Money.NEA_SERVICE[3][i]));
        }
        u.para(n, "• Each unit is charged at the rate of its own block. The monthly service charge (5 A / 15 A / 30 A / 60 A above) depends on the meter and on which block the month's total reaches, and is added once.");
        u.para(n, "• Select the rule for the bill period, not the payment date. From Poush 1, 2083 the estimate uses 1% on energy above 150 units. The earlier FY 2083/84 model uses 5% on energy above 50 units. This model does not tax the service charge; verify the transition on your actual NEA bill.");
        u.para(n, "• NEA gives a discount for paying early and adds a surcharge for paying late; those are not included.");
        u.sub(n, "Tariff: NEA Consumer Tariff Data, domestic single phase. Earlier VAT method: IRD guideline §3.1. See the Ganana audit for sources and the Poush update.");
        calc();
    }

    void readings() {
        if (busy) return;
        double a = Ui.num(prev), b = Ui.num(now);
        if (!Double.isFinite(a) || !Double.isFinite(b)) return;
        if (a < 0 || b < a) {
            if (out != null) { out.clear(); hero[1].setText("—"); hero[2].setText("Current reading cannot be below the previous reading."); }
            return;
        }
        busy = true;
        units.setText(n4(b - a).replace(",", ""));
        busy = false;
    }

    void calc() {
        if (out == null) return;
        double un = Ui.num(units);
        out.clear();
        if (!(un >= 0 && un <= 100_000)) { hero[1].setText("—"); hero[2].setText("Enter the units used."); return; }
        boolean earlier = vat.sel == 1;
        Money.Bill b = Money.nea(meter.sel, un, earlier);
        hero[0].setText("Bill for the month · मासिक बिल");
        hero[1].setText(money(b.total));
        hero[2].setText(n4(un) + " units on a " + Money.NEA_METER[meter.sel] + " meter" + (b.vat > 0 ? ", with VAT" : ""));
        String[] names = {"First 20 units", "Units 21–30", "Units 31–50", "Units 51–100", "Units 101–250", "Above 250"};
        for (int i = 0; i < names.length; i++) if (b.perBlock[i] > 0 || (i == 0 && un > 0)) out.add(names[i], money(b.perBlock[i]));
        out.add("Energy charge", money(b.energy));
        out.add("Service charge", money(b.service));
        if (b.vat > 0) out.add(earlier ? "VAT 5% (energy above 50 units)" : "VAT 1% (energy above 150 units)", money(b.vat));
        out.add("Total", money(b.total), true);
        if (un > 0) out.add("Average per unit", money(b.total / un));
        if (meter.sel == 0 && un > 20 && un <= 25) out.note("On a 5 A meter the first 20 units are free only when the month's total stays at 20 or less.");
    }
}
