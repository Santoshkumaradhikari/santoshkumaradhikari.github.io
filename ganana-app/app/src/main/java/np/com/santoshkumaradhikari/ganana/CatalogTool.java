package np.com.santoshkumaradhikari.ganana;

import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A category of the calculator catalogue: every group and calculator, with search. */
class CatalogTool extends Tool {
    final String cat;
    LinearLayout list;
    EditText q;

    CatalogTool(String cat) { this.cat = cat; }

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, cat + " calculators · " + Catalog.CAT_NE[Catalog.catIndex(cat)]);
        u.sub(c, Catalog.count(cat) + " calculators. All work offline.");
        Ui.Pause pause = new Ui.Pause();
        q = u.field(c, "", "", () -> pause.run(this::render));
        q.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        q.setHint("🔍  Find a calculator");
        q.setSelectAllOnFocus(false);
        ((ViewGroup) q.getParent()).getChildAt(0).setVisibility(android.view.View.GONE);
        list = u.vbox(root);
        render();
    }

    void render() {
        list.removeAllViews();
        String s = q.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (Map.Entry<String, List<Calc>> g : Catalog.groups(cat).entrySet()) {
            LinearLayout card = null;
            for (Calc calc : g.getValue()) {
                if (!s.isEmpty() && !(calc.title + " " + calc.sub + " " + calc.group).toLowerCase(Locale.ROOT).contains(s)) continue;
                if (card == null) { card = u.card(list); u.title(card, g.getKey() + " (" + g.getValue().size() + ")"); }
                row(a, u, card, calc);
                shown++;
            }
        }
        if (shown == 0) { LinearLayout card = u.card(list); u.sub(card, "Nothing matches."); }
    }

    /** One tappable calculator row (also used by the home search). */
    static void row(android.app.Activity a, Ui u, LinearLayout card, Calc calc) {
        LinearLayout r = u.vbox(card);
        r.setPadding(u.dp(10), u.dp(10), u.dp(10), u.dp(10));
        ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = u.dp(4);
        u.tappable(r, u.surface2, 12, v -> open(a, calc));
        TextView t = u.text(r, calc.title, 15.5f, u.ink, true);
        t.setGravity(Gravity.START);
        u.text(r, calc.sub, 13, u.muted, false);
        r.setContentDescription(calc.title + ". " + calc.sub);
    }

    static void open(android.app.Activity a, Calc calc) {
        a.startActivity(new Intent(a, ToolActivity.class).putExtra("tool", calc.link != null ? calc.link : "calc:" + calc.id));
    }
}
