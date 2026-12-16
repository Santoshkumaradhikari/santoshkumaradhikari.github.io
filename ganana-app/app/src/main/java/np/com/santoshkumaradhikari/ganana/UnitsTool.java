package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;

/** Everyday unit converter, with Nepali grain measures. */
class UnitsTool extends Tool {
    static final String[] CATS = {"Grain · अन्न", "Length", "Weight", "°C · °F"};
    // name, factor to the base unit (litre, metre, kilogram)
    static final Object[][][] UNITS = {
            {{"Mana · माना (about)", Measures.MANA_L}, {"Pathi · पाथी (8 mana)", Measures.MANA_L * 8}, {"Muri · मुरी (20 pathi)", Measures.MANA_L * 160}, {"Litre", 1.0}},
            {{"Millimetre", 0.001}, {"Centimetre", 0.01}, {"Metre", 1.0}, {"Kilometre", 1000.0}, {"Inch", 0.0254}, {"Foot", 0.3048}, {"Yard", 0.9144}, {"Mile", 1609.344}},
            {{"Gram", 0.001}, {"Kilogram", 1.0}, {"Quintal (100 kg)", 100.0}, {"Tonne", 1000.0}, {"Tola", Measures.TOLA_G / 1000}, {"Pound", 0.45359237}, {"Ounce", 0.028349523125}},
            {{"Celsius", 0.0}, {"Fahrenheit", 0.0}, {"Kelvin", 0.0}},
    };
    Ui.Seg cat;
    LinearLayout box;
    EditText value;
    int unit;
    Ui.Table out;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Units · एकाइ");
        cat = u.seg(c, CATS, 0, i -> { unit = 0; render(); });
        box = u.vbox(c);
        out = u.table(c);
        LinearLayout n = u.card(root);
        u.title(n, "Nepali grain measures");
        u.para(n, "1 muri = 20 pathi, 1 pathi = 8 mana. These are measures of volume, and the size of a mana varies between districts. Here 1 mana is taken as about " + Measures.MANA_L + " litre (a pathi about 4.5 litres).");
        render();
    }

    void render() {
        box.removeAllViews();
        Object[][] us = UNITS[cat.sel];
        String[] names = new String[us.length];
        for (int i = 0; i < us.length; i++) names[i] = (String) us[i][0];
        value = u.field(box, "Value", "1", this::calc);
        u.sub(box, "From:");
        android.widget.Spinner sp = new android.widget.Spinner(a);
        sp.setAdapter(new android.widget.ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, names));
        sp.setSelection(unit);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> av, android.view.View v, int pos, long id) { unit = pos; calc(); }
            public void onNothingSelected(android.widget.AdapterView<?> av) {}
        });
        box.addView(sp, u.matchWrap());
        calc();
    }

    void calc() {
        if (out == null || value == null) return;
        out.clear();
        double v = Ui.num(value);
        if (Double.isNaN(v)) return;
        Object[][] us = UNITS[cat.sel];
        if (cat.sel == 3) {
            double c = unit == 0 ? v : unit == 1 ? (v - 32) * 5 / 9 : v - 273.15;
            out.add("Celsius", n2(c) + " °C");
            out.add("Fahrenheit", n2(c * 9 / 5 + 32) + " °F");
            out.add("Kelvin", n2(c + 273.15) + " K");
            return;
        }
        double base = v * (Double) us[unit][1];
        for (Object[] x : us) out.add((String) x[0], n4(base / (Double) x[1]), x == us[unit]);
    }
}
