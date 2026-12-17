package np.com.santoshkumaradhikari.ganana;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/** Home: today's Nepali date and panchang at a glance, then every tool. */
public class MainActivity extends Activity {
    Ui u;
    LinearLayout content;
    LocalDate shown;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.edgeToEdge(this);
        u = new Ui(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(u.bg);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        sv.addView(content);
        sv.setClipToPadding(false);
        sv.setOnApplyWindowInsetsListener((v, in) -> {
            int[] ins = Ui.insets(in);
            int top = ins[0], bottom = ins[1];
            content.setTag(top);
            if (content.getChildCount() > 0) content.getChildAt(0).setPadding(u.dp(22), top + u.dp(18), u.dp(22), u.dp(22));
            sv.setPadding(0, 0, 0, bottom + u.dp(20));
            return in;
        });
        setContentView(sv);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        if (shown != null && !shown.equals(Tool.todayNepal())) render(); // new day since last open
    }

    void open(String id) { startActivity(new Intent(this, ToolActivity.class).putExtra("tool", id)); }

    void render() {
        content.removeAllViews();
        Patro p = Tool.patro(this);
        LocalDate today = Tool.todayNepal();
        shown = today;
        int n = p.nOf(today);
        header(p, today, n);
        upcoming(p, n);
        u.sub(u.card(content), "New to a tool? Tap Show explanation and formula above its inputs. Guides work offline.");
        android.widget.EditText q = u.field(content, "", "", null);
        q.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        q.setHint("🔍  Find a tool · खोज्नुहोस्");
        q.setContentDescription("Find a tool");
        q.setSelectAllOnFocus(false);
        android.view.View qbox = (android.view.View) q.getParent();
        ((LinearLayout.LayoutParams) qbox.getLayoutParams()).setMargins(u.dp(14), u.dp(14), u.dp(14), 0);
        ((android.view.ViewGroup) qbox).getChildAt(0).setVisibility(android.view.View.GONE);
        tiles = u.vbox(content);
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) { tiles(s.toString()); }
        });
        tiles("");
        about();
    }

    LinearLayout tiles;

    void tiles(String query) {
        tiles.removeAllViews();
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        String group = null;
        LinearLayout grid = null, row = null;
        int col = 0, found = 0;
        for (Tool.Entry e : Tool.ALL) {
            if (!q.isEmpty() && !(e.title + " " + e.sub + " " + e.id).toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            found++;
            if (!e.group.equals(group)) {
                group = e.group;
                u.section(tiles, group);
                grid = u.vbox(tiles);
                grid.setPadding(u.dp(10), 0, u.dp(10), 0);
                col = 0;
            }
            if (col % 3 == 0) {
                row = u.hbox(grid);
                row.setGravity(Gravity.TOP);
                for (int k = 0; k < 3; k++) {
                    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                    cp.setMargins(u.dp(4), u.dp(8), u.dp(4), 0);
                    row.addView(new LinearLayout(this), cp);
                }
            }
            tile((LinearLayout) row.getChildAt(col % 3), e);
            col++;
        }
        // The calculator catalogue: four categories, or matching calculators when searching.
        if (q.isEmpty()) {
            u.section(tiles, "All calculators · सबै हिसाब");
            LinearLayout cg = u.vbox(tiles);
            cg.setPadding(u.dp(10), 0, u.dp(10), 0);
            LinearLayout crow = null;
            for (int i = 0; i < Catalog.CATS.length; i++) {
                if (i % 2 == 0) { crow = u.hbox(cg); crow.setGravity(Gravity.TOP); }
                LinearLayout cell = new LinearLayout(this);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                cp.setMargins(u.dp(4), u.dp(8), u.dp(4), 0);
                crow.addView(cell, cp);
                String cat = Catalog.CATS[i];
                tile(cell, new Tool.Entry(cat, "cat:" + cat, Catalog.CAT_ICON[i], cat, Catalog.count(cat) + " calculators · " + Catalog.CAT_NE[i], Catalog.CAT_TINT[i]));
            }
        } else {
            LinearLayout card = null;
            int n = 0;
            for (Calc c : Catalog.all()) {
                if (!(c.title + " " + c.sub + " " + c.group + " " + c.cat).toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
                if (card == null) { card = u.card(tiles); u.title(card, "Calculators"); }
                if (++n > 40) { u.sub(card, "More: open a category below the search."); break; }
                CatalogTool.row(this, u, card, c);
                found++;
            }
        }
        if (found == 0) { TextView t = u.sub(tiles, "No tool matches “" + query.trim() + "”."); t.setPadding(u.dp(22), u.dp(16), u.dp(22), 0); }
    }

    void header(Patro p, LocalDate today, int n) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF137279, 0xFF08393D});
        g.setCornerRadii(new float[]{0, 0, 0, 0, u.dp(28), u.dp(28), u.dp(28), u.dp(28)});
        h.setBackground(g);
        Object top = content.getTag();
        h.setPadding(u.dp(22), (top instanceof Integer ? (Integer) top : u.dp(24)) + u.dp(18), u.dp(22), u.dp(22));
        content.addView(h, u.matchWrap());
        getWindow().setStatusBarColor(0x00000000);
        h.setOnClickListener(v -> open("calendar"));
        h.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), null, null));

        LinearLayout brand = u.hbox(h);
        TextView name = u.text(brand, "Ganana · गणना", 14, 0xFFF2B654, true);
        name.setLetterSpacing(0.04f);
        if (!p.hasN(n)) { u.text(h, "Today is outside BS " + p.y0 + "–" + p.y1, 18, 0xFFFFFFFF, true); return; }
        int[] bs = p.fromN(n);
        TextView big = u.text(h, Patro.MONTH_NE[bs[1] - 1] + " " + Nepali.digits(bs[2]), 40, 0xFFFFFFFF, true);
        ((LinearLayout.LayoutParams) big.getLayoutParams()).topMargin = u.dp(10);
        u.text(h, Nepali.digits(bs[0]) + " साल, " + Patro.WEEK_NE[p.weekday(n)], 19, 0xFFFFFFFF, false);
        TextView ad = u.text(h, Patro.WEEK_EN[p.weekday(n)] + ", " + Patro.adText(today) + "  ·  " + Patro.MONTH_EN[bs[1] - 1] + " " + bs[2] + ", " + bs[0] + " BS", 14, 0xFFFFFFFF, false);
        ad.setAlpha(0.85f);
        ((LinearLayout.LayoutParams) ad.getLayoutParams()).topMargin = u.dp(6);

        LinearLayout pill = u.vbox(h);
        pill.setBackground(Ui.round(0x22FFFFFF, u.dp(16), 0x33FFFFFF, u.dp(1)));
        pill.setPadding(u.dp(14), u.dp(10), u.dp(14), u.dp(10));
        ((LinearLayout.LayoutParams) pill.getLayoutParams()).topMargin = u.dp(14);
        u.text(pill, "🌙 " + p.lunarDate(n, true), 16, 0xFFFFFFFF, true);
        TextView ns = u.text(pill, p.nepalSambat(n, true), 14, 0xFFFFFFFF, false);
        ns.setAlpha(0.9f);
        Astro.Day d = Astro.day(today.toEpochDay(), p.weekday(n), p.tithi(n), Astro.KTM_LAT, Astro.KTM_LON);
        TextView sun = u.text(pill, "☀ " + Astro.hm(d.sunrise, false) + " – " + Astro.hm(d.sunset, false) + " Kathmandu  ·  " + "Tithi till " + Astro.hm(d.tithiEnd, false), 13, 0xFFFFFFFF, false);
        sun.setAlpha(0.85f);
        List<Patro.Festival> fs = p.festivalsOn(n);
        StringBuilder sb = new StringBuilder();
        for (Patro.Festival f : fs) if (!"W".equals(f.type)) { if (sb.length() > 0) sb.append(" · "); sb.append(f.ne); }
        if (sb.length() > 0) {
            TextView t = u.text(pill, "🪔 " + sb, 14, 0xFFFFD58A, true);
            ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = u.dp(4);
        }
        if (p.calculated(bs[0])) u.text(h, "This year's month lengths are calculated; they can be a day off.", 12, 0xFFFFD58A, false);
    }

    void upcoming(Patro p, int n) {
        LinearLayout c = u.card(content);
        LinearLayout hr = u.hbox(c);
        TextView t = u.text(hr, "Coming up · आउँदै", 16, u.ink, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView all = u.text(null, "All →", 14, u.primary, true);
        all.setPadding(u.dp(10), u.dp(4), 0, u.dp(4));
        hr.addView(all);
        all.setOnClickListener(v -> open("festivals"));
        int shown = 0;
        for (int k = 1; k < 120 && shown < 3 && p.hasN(n + k); k++) {
            for (Patro.Festival f : p.festivalsOn(n + k)) {
                if (f.minor() || shown >= 3) continue;
                int[] b = p.fromN(n + k);
                LinearLayout r = u.hbox(c);
                r.setPadding(0, u.dp(8), 0, 0);
                TextView day = u.text(null, Nepali.digits(b[2]) + "\n" + Patro.MONTH_NE[b[1] - 1], 13, f.holiday() ? u.red : u.primary, true);
                day.setGravity(Gravity.CENTER);
                day.setBackground(Ui.round(u.surface2, u.dp(12), 0, 0));
                day.setPadding(u.dp(6), u.dp(6), u.dp(6), u.dp(6));
                r.addView(day, new LinearLayout.LayoutParams(u.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout tx = new LinearLayout(this);
                tx.setOrientation(LinearLayout.VERTICAL);
                tx.setPadding(u.dp(12), 0, 0, 0);
                r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                u.text(tx, f.ne + " · " + f.en, 15, u.ink, true);
                u.text(tx, (k == 1 ? "Tomorrow" : "In " + k + " days") + " · " + Patro.adText(p.ad(n + k)) + (f.holiday() ? " · usually a holiday" : ""), 13, u.muted, false);
                shown++;
            }
        }
        if (shown == 0) u.sub(c, "No big festival in the next four months.");
    }

    void tile(LinearLayout cell, Tool.Entry e) {
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(u.dp(6), u.dp(14), u.dp(6), u.dp(12));
        u.tappable(cell, u.surface, 20, v -> open(e.id));
        cell.setContentDescription(e.title + ". " + e.sub);
        cell.setElevation(u.dp(1));
        TextView ic = u.text(null, e.icon, 24, u.ink, false);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Ui.round((e.tint & 0x00FFFFFF) | 0x26000000, u.dp(18), 0, 0));
        cell.addView(ic, new LinearLayout.LayoutParams(u.dp(52), u.dp(52)));
        TextView t = u.text(cell, e.title, 14, u.ink, true);
        t.setGravity(Gravity.CENTER);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = u.dp(8);
        TextView s = u.text(cell, e.sub, 11.5f, u.muted, false);
        s.setGravity(Gravity.CENTER);
        s.setMaxLines(2);
    }

    void about() {
        LinearLayout c = u.card(content);
        ((LinearLayout.LayoutParams) c.getLayoutParams()).topMargin = u.dp(24);
        u.text(c, "About Ganana", 16, u.ink, true);
        u.para(c, "Everything works offline except the exchange rates. No ads, no account, nothing leaves your phone.");
        u.sub(c, "Calendar BS " + Tool.patro(this).y0 + "–" + Tool.patro(this).y1 + ": month lengths 2000–2083 as published in Nepali calendars (checked against an independent table); 2084 onwards calculated by the Surya Siddhanta and marked so. Tithi at Kathmandu sunrise. Rates for tax and fees: " + Money.CHECKED + "; each screen names its source and lets you change the rate.");
        u.sub(c, "Version " + version() + " · santoshkumaradhikari.com.np/ganana");
    }

    String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }
}
