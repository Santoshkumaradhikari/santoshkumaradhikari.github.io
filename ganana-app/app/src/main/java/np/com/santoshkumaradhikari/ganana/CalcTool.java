package np.com.santoshkumaradhikari.ganana;

import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** Draws any catalogue calculator: its inputs, the answer and the notes; recalculates on every change. */
class CalcTool extends Tool {
    final Calc c;
    final Map<String, EditText> fields = new HashMap<>();
    final Map<String, Integer> choices = new HashMap<>();
    final Map<String, Integer> days = new HashMap<>();
    final Map<String, TextView> dayLabels = new HashMap<>();
    TextView[] hero;
    Ui.Table out;
    TextView error;

    CalcTool(Calc c) { this.c = c; }

    @Override void build() {
        LinearLayout card = u.card(root);
        u.title(card, c.title);
        u.sub(card, c.sub);
        Patro p = p();
        for (Calc.In in : c.ins) {
            switch (in.type) {
                case Calc.NUM: {
                    EditText e = u.field(card, in.label, in.def, this::calc);
                    e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
                    fields.put(in.key, e);
                    break;
                }
                case Calc.TEXT: case Calc.LIST: {
                    EditText e = u.field(card, in.label, in.def, this::calc);
                    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | (in.type == Calc.LIST ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
                    if (in.type == Calc.LIST) { e.setSingleLine(false); e.setMinLines(2); e.setMaxLines(6); }
                    e.setSelectAllOnFocus(false);
                    fields.put(in.key, e);
                    break;
                }
                case Calc.CHOICE: {
                    int d = Integer.parseInt(in.def);
                    choices.put(in.key, d);
                    if (!in.label.isEmpty()) { TextView l = u.text(card, in.label, 13, u.muted, true); ((LinearLayout.LayoutParams) l.getLayoutParams()).topMargin = u.dp(12); }
                    int len = 0; for (String o : in.opts) len += o.length();
                    if (in.opts.length <= 4 && len <= 44) u.seg(card, in.opts, d, i -> { choices.put(in.key, i); calc(); });
                    else {
                        Spinner sp = new Spinner(a);
                        sp.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, in.opts));
                        sp.setSelection(d);
                        sp.setContentDescription(in.label);
                        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                            public void onItemSelected(android.widget.AdapterView<?> av, View v, int pos, long id) { choices.put(in.key, pos); calc(); }
                            public void onNothingSelected(android.widget.AdapterView<?> av) {}
                        });
                        card.addView(sp, u.matchWrap());
                    }
                    break;
                }
                case Calc.DATE: {
                    int today = p.nOf(todayNepal());
                    days.put(in.key, Math.max(0, Math.min(p.total - 1, today + Integer.parseInt(in.def))));
                    TextView l = u.heading(card, "");
                    dayLabels.put(in.key, l);
                    LinearLayout r = u.hbox(card);
                    u.chip(r, "Pick in BS", v -> Pickers.bs(a, p, days.get(in.key), k -> { days.put(in.key, k); calc(); }));
                    u.chip(r, "Pick in AD", v -> Pickers.ad(a, p, days.get(in.key), k -> { days.put(in.key, k); calc(); }));
                    u.chip(r, "Today", v -> { days.put(in.key, p.nOf(todayNepal())); calc(); });
                    break;
                }
            }
        }
        hero = u.hero(card);
        out = u.table(card);
        if (!c.notes.isEmpty()) {
            LinearLayout n = u.card(root);
            u.title(n, "How it works · कसरी");
            for (String s : c.notes) u.para(n, s.startsWith("Source") ? s : "• " + s);
        }
        calc();
    }

    Calc.V values() {
        Calc.V v = new Calc.V();
        v.p = p();
        for (Calc.In in : c.ins) {
            if (in.type == Calc.NUM) v.n.put(in.key, Ui.num(fields.get(in.key)));
            else if (in.type == Calc.TEXT || in.type == Calc.LIST) v.s.put(in.key, fields.get(in.key).getText().toString());
            else if (in.type == Calc.CHOICE) v.c.put(in.key, choices.get(in.key));
            else if (in.type == Calc.DATE) v.c.put(in.key, days.get(in.key));
        }
        return v;
    }

    void calc() {
        if (out == null) return;
        Patro p = p();
        for (Map.Entry<String, TextView> e : dayLabels.entrySet()) {
            int n = days.get(e.getKey());
            String label = "";
            for (Calc.In in : c.ins) if (in.key.equals(e.getKey())) label = in.label;
            e.getValue().setText(label + ": " + Calc.day(p, n));
        }
        out.clear();
        for (Calc.In in : c.ins) {
            EditText field = fields.get(in.key);
            if (field == null) continue;
            if (field.length() > 50_000) { showError("That input is too long. Enter a shorter value or list."); return; }
            if (in.type == Calc.NUM && field.getText().toString().trim().isEmpty() && !optionalNumber(in)) {
                showError("Enter " + in.label + ". Use 0 explicitly when it is zero."); return;
            }
            if (in.type == Calc.NUM && !field.getText().toString().trim().isEmpty()
                    && !Double.isFinite(Ui.num(field))) { showError("Enter a valid number for " + in.label + "."); return; }
        }
        Calc.Out o = new Calc.Out();
        try { c.fn.run(values(), o); }
        catch (NumberFormatException ex) { o.err("The list contains an invalid number or format. Check the separators and values."); }
        catch (RuntimeException ex) { o.err("Check the numbers you entered."); }
        if (o.error != null) { showError(o.error); return; }
        hero[0].setText(o.heroLabel);
        hero[1].setText(o.heroBig);
        hero[2].setText(o.heroSmall);
        hero[2].setVisibility(o.heroSmall.isEmpty() ? View.GONE : View.VISIBLE);
        for (String[] r : o.rows) {
            if (r[0].equals("--")) out.rule();
            else if (r.length == 2) out.note(r[1]);
            else out.add(r[0], r[1], r[2].equals("1"));
        }
    }
    private boolean optionalNumber(Calc.In in) {
        String label=in.label.toLowerCase(java.util.Locale.ROOT);
        if(c.id.equals("speed")) return (choices.getOrDefault("solve",0)==0&&in.key.equals("s"))||(choices.getOrDefault("solve",0)==1&&in.key.equals("d"))||(choices.getOrDefault("solve",0)==2&&in.key.equals("t"));
        if(c.id.equals("pythagoras")||c.id.equals("righttriangle")||c.id.equals("triangle")||c.id.equals("ohm")) return true;
        if(c.id.equals("tvm")) {
            String[] target={"fv","pv","pmt","n","iy"};
            return in.key.equals(target[choices.getOrDefault("solve",0)]);
        }
        return in.def.isEmpty()||label.contains("blank")||label.contains("optional")||(c.id.equals("tip")&&in.key.equals("tip"));
    }
    private void showError(String message) {
        hero[0].setText(c.title);
        hero[1].setText("—");
        hero[2].setText(message);
        hero[2].setVisibility(View.VISIBLE);
    }

}
