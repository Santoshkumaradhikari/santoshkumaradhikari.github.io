package np.com.santoshkumaradhikari.ganana;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** Culture screens: festival guide, one festival, rashi and saait, Nepal facts, proverbs and words. */
final class CultureTools {
    private CultureTools() {}

    /** Next day number on or after `from` that carries this festival key, or -1 within about 13 months. */
    static int next(Patro p, String key, int from) {
        for (int n = Math.max(0, from); n < from + 400 && p.hasN(n); n++) for (Patro.Festival f : p.festivalsOn(n)) if (f.key.equals(key)) return n;
        return -1;
    }

    /** Earliest upcoming day of any of the festival's keys. */
    static int next(Patro p, Culture.Fest f, int from) {
        int best = -1;
        for (String k : f.keys) { int n = next(p, k, from); if (n >= 0 && (best < 0 || n < best)) best = n; }
        return best;
    }

    static String when(int k) { return k == 0 ? "Today" : k == 1 ? "Tomorrow" : "In " + k + " days"; }

    static void share(android.app.Activity a, String text) {
        a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"));
    }

    static void copy(android.app.Activity a, String text) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Ganana", text));
        android.widget.Toast.makeText(a, "Copied", android.widget.Toast.LENGTH_SHORT).show();
    }

    static void open(android.app.Activity a, String id) { a.startActivity(new Intent(a, ToolActivity.class).putExtra("tool", id)); }

    // ---------- Festival guide ----------
    static final class Guide extends Tool {
        @Override void build() {
            Patro p = p();
            int today = p.nOf(todayNepal());
            LinearLayout c = u.card(root);
            u.title(c, "Festival guide · चाडपर्व");
            u.sub(c, Culture.FESTS.length + " festivals of Nepal's many communities: the story, how each day is kept, the food and the greeting. Sorted by the next date.");
            Integer[] order = new Integer[Culture.FESTS.length];
            int[] nexts = new int[order.length];
            for (int i = 0; i < order.length; i++) { order[i] = i; nexts[i] = next(p, Culture.FESTS[i], today); }
            java.util.Arrays.sort(order, (x, y) -> Integer.compare(nexts[x] < 0 ? Integer.MAX_VALUE : nexts[x], nexts[y] < 0 ? Integer.MAX_VALUE : nexts[y]));
            for (int i : order) row(a, u, root, Culture.FESTS[i], p, nexts[i], today);
        }
    }

    static void row(android.app.Activity a, Ui u, LinearLayout parent, Culture.Fest f, Patro p, int n, int today) {
        LinearLayout r = u.hbox(parent);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) r.getLayoutParams();
        lp.setMargins(u.dp(14), u.dp(10), u.dp(14), 0);
        r.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12));
        u.tappable(r, u.surface, 18, v -> open(a, "fest:" + f.id));
        r.setElevation(u.dp(1));
        TextView ic = u.text(null, f.icon, 26, u.ink, false);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Ui.round((u.primary & 0x00FFFFFF) | 0x1A000000, u.dp(16), 0, 0));
        r.addView(ic, new LinearLayout.LayoutParams(u.dp(54), u.dp(54)));
        LinearLayout tx = new LinearLayout(a);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(u.dp(14), 0, 0, 0);
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        u.text(tx, f.ne, 17, u.ink, true);
        u.text(tx, f.en, 13.5f, u.muted, false);
        if (n >= 0) {
            int[] b = p.fromN(n);
            u.text(tx, when(n - today) + " · " + Patro.MONTH_NE[b[1] - 1] + " " + Nepali.digits(b[2]) + " · " + Patro.adText(p.ad(n)), 13, u.primary, true);
        }
        r.setContentDescription(f.en + ". " + (n >= 0 ? when(n - today) : ""));
        TextView go = u.text(null, "›", 26, u.muted, false);
        r.addView(go);
    }

    static final class Detail extends Tool {
        final Culture.Fest f;
        Detail(String id) { f = Culture.fest(id); }

        @Override void build() {
            Patro p = p();
            int today = p.nOf(todayNepal());
            LinearLayout top = u.vbox(root);
            ((LinearLayout.LayoutParams) top.getLayoutParams()).setMargins(u.dp(14), u.dp(12), u.dp(14), 0);
            top.setBackground(u.header(false));
            top.setClipToOutline(true);
            top.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), u.dp(22)); }
            });
            top.setPadding(u.dp(20), u.dp(18), u.dp(20), u.dp(18));
            u.text(top, f.icon, 40, 0xFFFFFFFF, false);
            u.text(top, f.ne, 26, 0xFFFFFFFF, true);
            TextView en = u.text(top, f.en, 15, 0xFFFFFFFF, false); en.setAlpha(0.9f);
            int n = next(p, f, today);
            if (n >= 0) {
                TextView nx = u.text(top, "Next: " + when(n - today) + " · " + p.bsText(n, true) + " · " + Patro.adText(p.ad(n)), 14, Ui.GOLD, true);
                ((LinearLayout.LayoutParams) nx.getLayoutParams()).topMargin = u.dp(8);
            }

            LinearLayout c = u.card(root);
            u.heading(c, "Who celebrates");
            u.para(c, f.who);
            u.heading(c, "The story");
            u.para(c, f.story);

            LinearLayout d = u.card(root);
            u.title(d, "How it is celebrated · कसरी मनाइन्छ");
            for (int i = 0; i < f.days.length; i++) {
                LinearLayout r = u.hbox(d);
                r.setGravity(Gravity.TOP);
                r.setPadding(0, u.dp(10), 0, 0);
                TextView num = u.text(null, Nepali.digits(i + 1), 14, 0xFFFFFFFF, true);
                num.setGravity(Gravity.CENTER);
                num.setBackground(Ui.round(u.primary, u.dp(14), 0, 0));
                r.addView(num, new LinearLayout.LayoutParams(u.dp(28), u.dp(28)));
                TextView t = u.text(null, f.days[i], 15, u.ink, false);
                t.setLineSpacing(0, 1.2f);
                t.setPadding(u.dp(12), u.dp(2), 0, 0);
                r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            }

            LinearLayout dates = u.card(root);
            u.title(dates, "Dates in the next year · मितिहरू");
            boolean any = false;
            for (String k : f.keys) {
                int m = next(p, k, today);
                if (m < 0) continue;
                String name = k;
                for (Patro.Festival x : p.festivalsOn(m)) if (x.key.equals(k)) name = x.ne + " · " + x.en;
                u.text(dates, name, 15, u.ink, true).setPadding(0, u.dp(8), 0, 0);
                u.sub(dates, p.bsText(m, false) + " · " + Patro.adText(p.ad(m)) + " · " + when(m - today).toLowerCase(Locale.ROOT));
                any = true;
            }
            if (!any) u.sub(dates, "Not in the calendar data for the coming year.");
            u.sub(dates, "Dates follow the tithi at Kathmandu sunrise; the Government's official list can differ.");

            LinearLayout fd = u.card(root);
            u.heading(fd, "Food and customs");
            u.para(fd, f.food);
            if (!f.greet.isEmpty()) {
                u.heading(fd, "Greeting · शुभकामना");
                TextView g = u.para(fd, f.greet);
                g.setTextIsSelectable(true);
                LinearLayout r = u.hbox(fd);
                r.setPadding(0, u.dp(8), 0, 0);
                u.chip(r, "Copy", v -> CultureTools.copy(a, f.greet));
                u.chip(r, "Share", v -> share(a, f.greet));
            }
        }
    }

    // ---------- Rashi and saait ----------
    static final class Rashi extends Tool {
        int dayOffset, rashi = 0;
        LinearLayout out;
        EditText name;

        @Override void build() {
            LinearLayout c = u.card(root);
            u.title(c, "Rashi and saait · राशि र साइत");
            u.sub(c, "Today's moon sign, chandra bal for your rashi, and the day's Rahu kaal and other muhurta, worked out from the Surya Siddhanta and sunrise in Kathmandu.");
            u.seg(c, new String[]{"Today", "Tomorrow", "Day after"}, 0, i -> { dayOffset = i; render(); });
            TextView l = u.text(c, "Your rashi", 13, u.muted, true);
            ((LinearLayout.LayoutParams) l.getLayoutParams()).topMargin = u.dp(12);
            String[] items = new String[12];
            for (int i = 0; i < 12; i++) items[i] = Culture.RASHI_ICON[i] + "  " + Astro.RASHI[i][1] + " · " + Astro.RASHI[i][0];
            Spinner sp = new Spinner(a);
            sp.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, items));
            sp.setContentDescription("Your rashi");
            sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                public void onItemSelected(android.widget.AdapterView<?> av, View v, int pos, long id) { rashi = pos; render(); }
                public void onNothingSelected(android.widget.AdapterView<?> av) {}
            });
            c.addView(sp, u.matchWrap());
            name = u.field(c, "Don't know it? Type your name in Nepali (e.g. सन्तोष)", "", () -> {
                int r = Culture.rashiOfName(name.getText().toString());
                if (r >= 0) sp.setSelection(r);
            });
            name.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
            name.setSelectAllOnFocus(false);
            u.sub(c, "By name the rashi comes from the first syllable (namakshar). Your janma rashi from your birth chart is the right one if you have it.");
            out = u.vbox(root);
            render();
        }

        void render() {
            if (out == null) return;
            out.removeAllViews();
            Patro p = p();
            int n = p.nOf(todayNepal()) + dayOffset;
            if (!p.hasN(n)) return;
            long ep = p.ad(n).toEpochDay();
            Astro.Day d = Astro.day(ep, p.weekday(n), p.tithi(n), Astro.KTM_LAT, Astro.KTM_LON);
            double sr = Astro.jdAt(ep, d.sunrise);
            double ch = Astro.crossing(Astro::moonL, ((d.moonRashi + 1) * 30) % 360, sr, sr + 1);
            int house = Culture.house(rashi, d.moonRashi);
            boolean good = Culture.chandraBal(house);

            LinearLayout c = u.card(out);
            u.text(c, p.bsText(n, true) + " · " + Patro.adText(p.ad(n)), 14, u.muted, true);
            TextView[] h = u.hero(c);
            h[0].setText("Moon (chandra) is in");
            h[1].setText(Culture.RASHI_ICON[d.moonRashi] + " " + Astro.RASHI[d.moonRashi][1] + " · " + Astro.RASHI[d.moonRashi][0]);
            h[2].setText(Double.isNaN(ch) ? "Until at least next sunrise" : "Until " + Astro.hm(Astro.minutesOf(ep, ch), false) + ", then " + Astro.RASHI[(d.moonRashi + 1) % 12][1]);
            Ui.Table t = u.table(c);
            t.add("Nakshatra", Astro.NAKSHATRA[d.nakshatra][1] + " · " + Astro.NAKSHATRA[d.nakshatra][0]);
            t.add("Tithi", p.lunarDate(n, true));
            t.add("Sun is in", Astro.RASHI[d.sunRashi][1] + " · " + Astro.RASHI[d.sunRashi][0]);

            LinearLayout y = u.card(out);
            u.title(y, "For " + Astro.RASHI[rashi][1] + " · " + Astro.RASHI[rashi][0]);
            TextView badge = u.text(y, good ? "✓ Chandra bal: favourable" : "✗ Chandra bal: not favourable", 17, good ? u.green : u.red, true);
            ((LinearLayout.LayoutParams) badge.getLayoutParams()).topMargin = u.dp(8);
            u.para(y, "The moon is in house " + house + " from your rashi. " + Culture.HOUSE_NOTE[house]);
            u.sub(y, "Name letters (namakshar): " + Culture.NAMAKSHAR[rashi]);

            LinearLayout all = u.card(out);
            u.title(all, "All twelve rashis today");
            LinearLayout grid = u.vbox(all);
            LinearLayout row = null;
            for (int r = 0; r < 12; r++) {
                if (r % 3 == 0) row = u.hbox(grid);
                boolean ok = Culture.chandraBal(Culture.house(r, d.moonRashi));
                TextView cell = u.text(null, Culture.RASHI_ICON[r] + " " + Astro.RASHI[r][1] + "\n" + (ok ? "✓ favourable" : "✗ weak"), 13, ok ? u.green : u.muted, true);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(u.dp(4), u.dp(10), u.dp(4), u.dp(10));
                cell.setBackground(Ui.round(r == rashi ? u.today : u.surface2, u.dp(14), 0, 0));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                cp.setMargins(u.dp(3), u.dp(6), u.dp(3), 0);
                row.addView(cell, cp);
            }

            LinearLayout s = u.card(out);
            u.title(s, "Saait of the day · साइत");
            Ui.Table st = u.table(s);
            st.add("Sunrise · sunset (Kathmandu)", Astro.hm(d.sunrise, false) + " · " + Astro.hm(d.sunset, false));
            if (p.weekday(n) != 3) st.add("Abhijit muhurta (good)", Astro.hm(d.abhijitFrom, false) + " – " + Astro.hm(d.abhijitTo, false), true);
            st.add("Rahu kaal (avoid starting)", Astro.hm(d.rahuFrom, false) + " – " + Astro.hm(d.rahuTo, false));
            st.add("Yamaganda", Astro.hm(d.yamaFrom, false) + " – " + Astro.hm(d.yamaTo, false));
            st.add("Gulika kaal", Astro.hm(d.gulikaFrom, false) + " – " + Astro.hm(d.gulikaTo, false));
            st.note("Day periods are eighths of the time from sunrise to sunset. Abhijit is not counted on Wednesdays.");

            u.callout(out, "This is a calculation from the classical rules, not a prediction or a horoscope reading. For weddings, bratabandha, griha pravesh and other important saait, ask a jyotishi, who also uses your birth chart.", 0).setLayoutParams(margin());
        }

        LinearLayout.LayoutParams margin() { LinearLayout.LayoutParams lp = u.matchWrap(); lp.setMargins(u.dp(14), u.dp(12), u.dp(14), 0); return lp; }
    }

    // ---------- Nepal facts ----------
    static final class Facts extends Tool {
        @Override void build() {
            LinearLayout c = u.card(root);
            u.title(c, "Nepal at a glance · नेपाल");
            Ui.Table t = u.table(c);
            for (String[] r : Culture.NUMBERS) t.add(r[0], r[1]);

            LinearLayout pr = u.card(root);
            u.title(pr, "Seven provinces · प्रदेश");
            Ui.Table pt = u.table(pr);
            for (String[] r : Culture.PROVINCES) pt.add(r[1] + " · " + r[0], "Capital " + r[2] + "\n" + r[3] + " districts");

            LinearLayout sy = u.card(root);
            u.title(sy, "National symbols · राष्ट्रिय चिह्न");
            for (String[] r : Culture.SYMBOLS) { u.heading(sy, r[0]); u.para(sy, r[1]); }

            LinearLayout pk = u.card(root);
            u.title(pk, "Eight-thousanders in Nepal · हिमाल");
            Ui.Table kt = u.table(pk);
            for (String[] r : Culture.PEAKS) kt.add(r[0], r[1]);
            kt.note("Eight of the world's fourteen peaks above 8,000 m stand wholly or partly in Nepal.");

            LinearLayout he = u.card(root);
            u.title(he, "UNESCO World Heritage · विश्व सम्पदा");
            for (String[] r : Culture.HERITAGE) { u.heading(he, r[0]); u.para(he, r[1]); }

            LinearLayout dy = u.card(root);
            u.title(dy, "Did you know? · के तपाईंलाई थाहा छ?");
            for (String s : Culture.DID_YOU_KNOW) u.para(dy, "• " + s);
            u.sub(dy, "Sources: Constitution of Nepal 2072, National Statistics Office (Census 2021), Survey Department, UNESCO.");
        }
    }

    // ---------- Proverbs and words ----------
    static final class Ukhan extends Tool {
        int mode;
        LinearLayout list;
        EditText q;

        @Override void build() {
            LinearLayout c = u.card(root);
            u.title(c, "Ukhan and words · उखान र शब्द");
            u.seg(c, new String[]{"Proverbs (" + Culture.UKHAN.length + ")", "Words (" + Culture.WORDS.length + ")"}, 0, i -> { mode = i; render(); });
            q = u.field(c, "Search", "", this::render);
            q.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
            q.setSelectAllOnFocus(false);
            list = u.vbox(root);
            render();
        }

        void render() {
            list.removeAllViews();
            String s = q.getText().toString().trim().toLowerCase(Locale.ROOT);
            int today = (int) Math.floorMod(todayNepal().toEpochDay(), (long) (mode == 0 ? Culture.UKHAN.length : Culture.WORDS.length));
            LinearLayout c = u.card(list);
            int shown = 0;
            String[][] data = mode == 0 ? Culture.UKHAN : Culture.WORDS;
            for (int i = 0; i < data.length; i++) {
                String[] r = data[i];
                String all = String.join(" ", r).toLowerCase(Locale.ROOT);
                if (!s.isEmpty() && !all.contains(s)) continue;
                LinearLayout item = u.vbox(c);
                item.setPadding(u.dp(12), u.dp(10), u.dp(12), u.dp(10));
                ((LinearLayout.LayoutParams) item.getLayoutParams()).topMargin = u.dp(6);
                item.setBackground(Ui.round(i == today ? u.today : u.surface2, u.dp(14), 0, 0));
                if (i == today) u.text(item, "Today's " + (mode == 0 ? "ukhan" : "word"), 12, u.primary, true);
                u.text(item, mode == 0 ? r[0] : r[0] + "  ·  " + r[1], 17, u.ink, true);
                u.text(item, mode == 0 ? r[1] : r[2], 14, u.muted, false);
                String text = mode == 0 ? r[0] + "\n" + r[1] : r[0] + " (" + r[1] + "): " + r[2];
                item.setOnLongClickListener(v -> { CultureTools.copy(a, text); return true; });
                shown++;
            }
            if (shown == 0) u.sub(c, "Nothing matches.");
            else u.sub(c, "Long-press any card to copy it.");
        }
    }
}
