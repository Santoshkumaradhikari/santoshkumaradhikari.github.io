package np.com.santoshkumaradhikari.ganana;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/** Home with bottom navigation: Home · Patro · Tools · Culture · More. */
public class MainActivity extends Activity {
    static final String[][] TABS = {{"🏠", "Home", "गृह"}, {"📅", "Patro", "पात्रो"}, {"🧮", "Tools", "हिसाब"}, {"🪔", "Culture", "संस्कृति"}, {"☰", "More", "थप"}};

    Ui u;
    FrameLayout frame;
    LinearLayout nav, content, tiles;
    int tab, topInset, bottomInset;
    LocalDate shown;
    String pendingQuery;
    final Page[] pages = new Page[TABS.length];
    EditText find;

    /** A tab as it was left: the page itself with its scroll position, and the list its search fills. */
    static final class Page {
        final ScrollView view; final LinearLayout tiles; final EditText find;
        Page(ScrollView view, LinearLayout tiles, EditText find) { this.view = view; this.tiles = tiles; this.find = find; }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.edgeToEdge(this);
        u = new Ui(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(u.bg);
        frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(u.surface);
        nav.setElevation(u.dp(8));
        root.addView(nav, u.matchWrap());
        root.setOnApplyWindowInsetsListener((v, in) -> {
            int[] ins = Ui.insets(in);
            boolean changed = ins[0] != topInset;   // the keyboard changes only the bottom: the page, its search text and the focus stay
            topInset = ins[0];
            bottomInset = ins[1];
            nav.setPadding(u.dp(6), u.dp(6), u.dp(6), u.dp(6) + bottomInset);
            if (changed || frame.getChildCount() == 0) { forget(); show(tab); }   // the first page is built here, once, when the space is known
            return in;
        });
        getWindow().setStatusBarColor(0x00000000);
        getWindow().setNavigationBarColor(u.surface);
        setContentView(root);
        if (b != null) tab = b.getInt("tab", 0);
        root.post(() -> { if (frame.getChildCount() == 0) show(tab); });
    }

    void forget() { java.util.Arrays.fill(pages, null); }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("tab", tab); }

    @Override protected void onResume() {
        super.onResume();
        if (shown != null && !shown.equals(Tool.todayNepal())) { forget(); show(tab); } // new day since last open
    }

    @Override @SuppressWarnings("deprecation") public void onBackPressed() {
        if (tab != 0) show(0); else super.onBackPressed();
    }

    void open(String id) { startActivity(new Intent(this, ToolActivity.class).putExtra("tool", id)); }

    void navBar() {
        nav.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            boolean on = i == tab;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, u.dp(4), 0, u.dp(4));
            u.tappable(item, 0x00000000, 16, v -> { if (k == tab && pages[k] != null) pages[k].view.smoothScrollTo(0, 0); else show(k); });
            item.setContentDescription(TABS[i][1] + (on ? ", selected" : ""));
            TextView ic = u.text(item, TABS[i][0], 19, u.ink, false);
            ic.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(u.dp(56), u.dp(30));
            ip.gravity = Gravity.CENTER_HORIZONTAL;
            ic.setLayoutParams(ip);
            if (on) ic.setBackground(Ui.round((u.primary & 0x00FFFFFF) | 0x2A000000, u.dp(15), 0, 0));
            TextView l = u.text(item, TABS[i][1], 11.5f, on ? u.primary : u.muted, on);
            l.setGravity(Gravity.CENTER);
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
    }

    /** Shows one tab. It is built the first time only; after that you come back to where you were. */
    void show(int t) {
        tab = t;
        navBar();
        frame.removeAllViews();
        if (pages[t] != null) {
            tiles = pages[t].tiles;
            find = pages[t].find;
            frame.addView(pages[t].view);
            scrim();
            if (t == 2) startSearch();
            return;
        }
        tiles = null;
        find = null;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(u.bg);
        sv.setClipToPadding(false);
        sv.setPadding(0, 0, 0, u.dp(20));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        sv.addView(content);
        frame.addView(sv);
        scrim();
        shown = Tool.todayNepal();
        switch (t) {
            case 1: patroTab(); break;
            case 2: toolsTab(); break;
            case 3: cultureTab(); break;
            case 4: moreTab(); break;
            default: homeTab();
        }
        pages[t] = new Page(sv, tiles, find);
        if (t == 2) startSearch();
    }

    void scrim() { // keeps the status bar readable when content scrolls under it
        View scrim = new View(this);
        scrim.setBackgroundColor(Ui.CRIMSON_DEEP);
        frame.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, topInset));
    }

    /** Coming from the search box on Home: the keyboard opens in the Tools search, at the top of the page. */
    void startSearch() {
        if (pendingQuery == null || find == null) return;
        pendingQuery = null;
        EditText q = find;
        pages[2].view.scrollTo(0, 0);
        q.requestFocus();
        q.postDelayed(() -> ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(q, 0), 150);
    }

    /** Crimson title bar with the dhaka band, for the tabs other than Home. */
    void bar(String title, String sub) {
        LinearLayout h = u.vbox(content);
        h.setBackground(u.header(false));
        h.setPadding(u.dp(22), topInset + u.dp(16), u.dp(22), u.dp(16));
        u.text(h, title, 24, 0xFFFFFFFF, true);
        TextView s = u.text(h, sub, 13.5f, 0xFFFFFFFF, false);
        s.setAlpha(0.88f);
        u.band(content, 10);
    }

    // ---------- Home ----------
    void homeTab() {
        Patro p = Tool.patro(this);
        LocalDate today = Tool.todayNepal();
        shown = today;
        int n = p.nOf(today);
        header(p, today, n);
        EditText q = u.field(content, "", "", null);
        q.setHint("🔍  Find a tool or calculator · खोज्नुहोस्");
        q.setFocusable(false);
        q.setOnClickListener(v -> { pendingQuery = ""; show(2); });
        View qbox = (View) q.getParent();
        ((LinearLayout.LayoutParams) qbox.getLayoutParams()).setMargins(u.dp(14), u.dp(14), u.dp(14), 0);
        ((ViewGroup) qbox).getChildAt(0).setVisibility(View.GONE);
        if (p.hasN(n)) saait(p, n);
        dailyCulture(today);
        upcoming(p, n);
        u.section(content, "Quick tools · छिटो");
        String[] quick = {"calendar", "convert", "panchang", "fguide", "emi", "meter", "salary", "forex", "land", "gold", "nea", "rashifal"};
        LinearLayout grid = u.vbox(content);
        grid.setPadding(u.dp(10), 0, u.dp(10), 0);
        LinearLayout row = null;
        for (int i = 0; i < quick.length; i++) {
            if (i % 4 == 0) { row = u.hbox(grid); row.setGravity(Gravity.TOP); }
            LinearLayout cell = new LinearLayout(this);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            cp.setMargins(u.dp(3), u.dp(8), u.dp(3), 0);
            row.addView(cell, cp);
            smallTile(cell, Tool.entry(quick[i]));
        }
        TextView all = u.text(content, "All 30 tools and 203 calculators →", 14.5f, u.primary, true);
        all.setGravity(Gravity.CENTER);
        all.setPadding(0, u.dp(14), 0, u.dp(6));
        all.setMinHeight(u.dp(56));
        all.setOnClickListener(v -> show(2));
    }

    /** Today's moon sign and the day's main saait, tap for more. */
    void saait(Patro p, int n) {
        LocalDate d0 = p.ad(n);
        Astro.Day d = Astro.day(d0.toEpochDay(), p.weekday(n), p.tithi(n), Astro.KTM_LAT, Astro.KTM_LON);
        LinearLayout c = u.card(content);
        u.tappable(c, u.surface, 20, v -> open("rashifal"));
        c.setPadding(u.dp(18), u.dp(14), u.dp(18), u.dp(14));
        LinearLayout r = u.hbox(c);
        TextView ic = u.text(null, Culture.RASHI_ICON[d.moonRashi], 26, u.ink, false);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Ui.round((u.blue & 0x00FFFFFF) | 0x22000000, u.dp(16), 0, 0));
        r.addView(ic, new LinearLayout.LayoutParams(u.dp(50), u.dp(50)));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(u.dp(14), 0, 0, 0);
        r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        u.text(tx, "आजको साइत · Today's saait", 13, u.muted, true);
        u.text(tx, "Moon in " + Astro.RASHI[d.moonRashi][1] + " · " + Astro.NAKSHATRA[d.nakshatra][1], 16, u.ink, true);
        u.text(tx, "Rahu kaal " + Astro.hm(d.rahuFrom, false) + "–" + Astro.hm(d.rahuTo, false) + (p.weekday(n) != 3 ? " · Abhijit " + Astro.hm(d.abhijitFrom, false) + "–" + Astro.hm(d.abhijitTo, false) : ""), 13, u.muted, false);
        u.text(r, "›", 26, u.muted, false).setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** Proverb, word and fact of the day. */
    void dailyCulture(LocalDate today) {
        long e = today.toEpochDay();
        String[] uk = Culture.UKHAN[(int) Math.floorMod(e, (long) Culture.UKHAN.length)];
        String[] w = Culture.WORDS[(int) Math.floorMod(e * 7 + 3, (long) Culture.WORDS.length)];
        String fact = Culture.DID_YOU_KNOW[(int) Math.floorMod(e * 5 + 1, (long) Culture.DID_YOU_KNOW.length)];
        LinearLayout c = u.card(content);
        c.setBackground(Ui.round(u.surface, u.dp(20), (u.gold & 0x00FFFFFF) | 0x88000000, u.dp(1)));
        LinearLayout hr = u.hbox(c);
        TextView t = u.text(hr, "आजको उखान · Proverb of the day", 13, u.primary, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView sh = u.text(null, "Share", 13, u.primary, true);
        sh.setPadding(u.dp(14), 0, 0, 0);
        u.roomy(sh);
        sh.setOnClickListener(v -> CultureTools.share(this, uk[0] + "\n" + uk[1] + "\n— Ganana"));
        hr.addView(sh);
        TextView pv = u.text(c, uk[0], 19, u.ink, true);
        u.text(c, uk[1], 14, u.muted, false);
        u.divider(c);
        LinearLayout wr = u.hbox(c);
        wr.setGravity(Gravity.TOP);
        TextView wl = u.text(null, "शब्द", 12, 0xFFFFFFFF, true);
        wl.setGravity(Gravity.CENTER);
        wl.setBackground(Ui.round(u.blue, u.dp(10), 0, 0));
        wl.setPadding(u.dp(8), u.dp(3), u.dp(8), u.dp(3));
        wr.addView(wl);
        TextView wt = u.text(null, w[0] + " (" + w[1] + ") — " + w[2], 15, u.ink, false);
        wt.setPadding(u.dp(10), 0, 0, 0);
        wr.addView(wt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView f = u.text(c, "💡 " + fact, 13.5f, u.muted, false);
        ((LinearLayout.LayoutParams) f.getLayoutParams()).topMargin = u.dp(10);
        TextView more = u.text(c, "More proverbs and words →", 14, u.primary, true);
        more.setMinHeight(u.dp(48));
        more.setGravity(Gravity.CENTER_VERTICAL);
        more.setOnClickListener(v -> open("ukhan"));
    }

    void smallTile(LinearLayout cell, Tool.Entry e) {
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(u.dp(2), u.dp(10), u.dp(2), u.dp(10));
        u.tappable(cell, u.surface, 18, v -> open(e.id));
        cell.setContentDescription(e.title);
        TextView ic = u.text(null, e.icon, 22, u.ink, false);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Ui.round((e.tint & 0x00FFFFFF) | 0x24000000, u.dp(16), 0, 0));
        cell.addView(ic, new LinearLayout.LayoutParams(u.dp(46), u.dp(46)));
        TextView t = u.text(cell, e.title, 12, u.ink, true);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = u.dp(6);
    }

    // ---------- Patro ----------
    void patroTab() {
        bar("पात्रो · Patro", "Bikram Sambat calendar with tithi and festivals");
        Tool t = Tool.make("calendar");
        t.init(this, u, content);
        t.build();
    }

    // ---------- Tools ----------
    void toolsTab() {
        bar("हिसाब · Tools", "30 tools and 203 calculators, all offline");
        EditText q = u.field(content, "", "", null);
        q.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        q.setHint("🔍  Find a tool or calculator · खोज्नुहोस्");
        q.setContentDescription("Find a tool");
        q.setSelectAllOnFocus(false);
        View qbox = (View) q.getParent();
        ((LinearLayout.LayoutParams) qbox.getLayoutParams()).setMargins(u.dp(14), u.dp(14), u.dp(14), 0);
        ((ViewGroup) qbox).getChildAt(0).setVisibility(View.GONE);
        tiles = u.vbox(content);
        Ui.Pause pause = new Ui.Pause();
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) { pause.run(() -> tiles(s.toString())); }
        });
        find = q;
        tiles("");
    }

    // ---------- Culture ----------
    void cultureTab() {
        bar("संस्कृति · Culture", "Festivals, rashi and saait, Nepal, ukhan");
        Patro p = Tool.patro(this);
        int today = p.nOf(Tool.todayNepal());
        u.section(content, "Next festivals · आउँदा चाडपर्व");
        Integer[] order = new Integer[Culture.FESTS.length];
        int[] nexts = new int[order.length];
        for (int i = 0; i < order.length; i++) { order[i] = i; nexts[i] = CultureTools.next(p, Culture.FESTS[i], today); }
        java.util.Arrays.sort(order, (x, y) -> Integer.compare(nexts[x] < 0 ? Integer.MAX_VALUE : nexts[x], nexts[y] < 0 ? Integer.MAX_VALUE : nexts[y]));
        for (int k = 0; k < 4; k++) CultureTools.row(this, u, content, Culture.FESTS[order[k]], p, nexts[order[k]], today);
        TextView all = u.text(content, "All " + Culture.FESTS.length + " festivals in the guide →", 14.5f, u.primary, true);
        all.setPadding(u.dp(22), 0, u.dp(22), 0);
        all.setMinHeight(u.dp(52));
        all.setGravity(Gravity.CENTER_VERTICAL);
        all.setOnClickListener(v -> open("fguide"));
        u.section(content, "Explore · थप");
        String[] ids = {"rashifal", "facts", "ukhan", "festivals", "panchang", "words"};
        LinearLayout grid = u.vbox(content);
        grid.setPadding(u.dp(10), 0, u.dp(10), 0);
        LinearLayout row = null;
        for (int i = 0; i < ids.length; i++) {
            if (i % 2 == 0) { row = u.hbox(grid); row.setGravity(Gravity.TOP); }
            LinearLayout cell = new LinearLayout(this);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            cp.setMargins(u.dp(4), u.dp(8), u.dp(4), 0);
            row.addView(cell, cp);
            tile(cell, Tool.entry(ids[i]));
        }
        dailyCulture(Tool.todayNepal());
    }

    // ---------- More ----------
    void moreTab() {
        bar("थप · More", "About Ganana, sharing and sources");
        LinearLayout c = u.card(content);
        u.text(c, "Ganana · गणना", 18, u.ink, true);
        u.para(c, "A Nepali calendar, culture guide and calculator in one app. Everything works offline except the exchange rates. No ads, no account, nothing leaves your phone.");
        u.sub(c, "Version " + version());
        LinearLayout r = u.hbox(c);
        r.setPadding(0, u.dp(10), 0, 0);
        u.chip(r, "Share Ganana", v -> CultureTools.share(this, "Ganana: Nepali calendar, festivals and 200+ calculators, free and offline. https://santoshkumaradhikari.com.np/ganana/"));
        u.chip(r, "Website", v -> startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://santoshkumaradhikari.com.np/ganana/"))));
        LinearLayout s = u.card(content);
        u.title(s, "Sources and accuracy");
        Patro p = Tool.patro(this);
        u.para(s, "Calendar BS " + p.y0 + "–" + p.y1 + ": month lengths 2000–2083 as published in Nepali calendars (checked against an independent table); 2084 onwards calculated by the Surya Siddhanta and marked so. Tithi, rashi and saait at Kathmandu sunrise.");
        u.para(s, "Rates for tax and fees: " + Money.CHECKED + "; each screen names its source and lets you change the rate. Nepal facts: Constitution of Nepal, Census 2021 (NSO), UNESCO.");
        u.para(s, "Every tool has “Show explanation and formula” with a worked example. For official dates, money, health and saait, check the official source or a professional.");
        LinearLayout d = u.card(content);
        u.title(d, "Design · डिजाइन");
        u.para(d, "Crimson and blue from the flag of Nepal, temple gold, and a woven band after the dhaka cloth of the dhaka topi.");
        u.band(d, 12);
    }

    // ---------- Shared pieces ----------
    void header(Patro p, LocalDate today, int n) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(u.header(true));
        h.setPadding(u.dp(22), topInset + u.dp(18), u.dp(22), u.dp(24));
        content.addView(h, u.matchWrap());
        getWindow().setStatusBarColor(0x00000000);
        h.setOnClickListener(v -> open("calendar"));
        h.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), null, null));

        LinearLayout brand = u.hbox(h);
        TextView name = u.text(brand, "Ganana · गणना", 14, Ui.GOLD, true);
        name.setLetterSpacing(0.04f);
        View band = u.band(h, 9);
        ((LinearLayout.LayoutParams) band.getLayoutParams()).setMargins(0, u.dp(10), u.dp(120), 0);
        band.setClipToOutline(true);
        band.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), u.dp(3)); }
        });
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
            TextView t = u.text(pill, "🪔 " + sb, 14, Ui.GOLD, true);
            ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = u.dp(4);
        }
        if (p.calculated(bs[0])) u.text(h, "This year's month lengths are calculated; they can be a day off.", 12, Ui.GOLD, false);
    }

    void upcoming(Patro p, int n) {
        LinearLayout c = u.card(content);
        LinearLayout hr = u.hbox(c);
        TextView t = u.text(hr, "Coming up · आउँदै", 16, u.ink, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView all = u.text(null, "All →", 14, u.primary, true);
        all.setPadding(u.dp(14), 0, 0, 0);
        u.roomy(all);
        hr.addView(all);
        all.setOnClickListener(v -> open("fguide"));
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

    String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }
}
