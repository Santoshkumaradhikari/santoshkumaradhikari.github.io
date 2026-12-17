package np.com.santoshkumaradhikari.ganana;

import android.widget.LinearLayout;

import java.time.LocalDate;

/** Panchang for any day: tithi, nakshatra, yoga, karana, moon sign, sunrise, Rahu kaal and more, for a chosen city. */
class PanchangTool extends Tool {
    static final String[][] CITIES = {{"Kathmandu", "27.7172", "85.324"}, {"Pokhara", "28.2096", "83.9856"}, {"Biratnagar", "26.4525", "87.2718"},
            {"Janakpur", "26.7288", "85.9254"}, {"Birgunj", "27.0104", "84.877"}, {"Bharatpur", "27.6833", "84.4333"}, {"Butwal", "27.7006", "83.4483"},
            {"Nepalgunj", "28.05", "81.6167"}, {"Surkhet", "28.6019", "81.6339"}, {"Dhangadhi", "28.6852", "80.6216"}};
    int n, city;
    LinearLayout c;

    @Override void build() {
        Patro p = p();
        n = a.getIntent().getIntExtra("n", p.nOf(todayNepal()));
        if (!p.hasN(n)) n = p.nOf(todayNepal());
        city = a.getPreferences(0).getInt("city", 0);
        c = u.card(root);
        LinearLayout notes = u.card(root);
        u.title(notes, "How accurate is this?");
        u.para(notes, "Tithi and festival days are the ones Nepali patros use: the tithi running at sunrise in Kathmandu, from the Surya Siddhanta (the traditional method). End times, nakshatra and yoga use the same method and can differ from another patro. This app does not provide a validated error bound. The traditional model is not a modern observed ephemeris or official saait.");
        u.para(notes, "Sunrise and sunset are for the chosen city, to about a minute. Rahu kaal, Gulika and Yamaganda split the daytime into eight parts by weekday; Abhijit is the 8th of 15 daytime muhurtas around midday. For a wedding, bratabandha or other important saait, ask a jyotishi.");
        render();
    }

    void render() {
        Patro p = p();
        c.removeAllViews();
        LinearLayout nav = u.hbox(c);
        u.chip(nav, "‹ Day before", v -> { if (p.hasN(n - 1)) { n--; render(); } });
        u.chip(nav, "Pick", v -> Pickers.bs(a, p, n, k -> { n = k; render(); }));
        u.chip(nav, "Next day ›", v -> { if (p.hasN(n + 1)) { n++; render(); } });
        LocalDate d = p.ad(n);
        u.gap(c, 6);
        u.title(c, p.bsText(n, true));
        u.sub(c, Patro.WEEK_EN[p.weekday(n)] + ", " + Patro.adText(d));
        double lat = Double.parseDouble(CITIES[city][1]), lon = Double.parseDouble(CITIES[city][2]);
        Astro.Day x = Astro.day(d.toEpochDay(), p.weekday(n), p.tithi(n), lat, lon);
        Ui.Table t = u.table(c);
        t.add("Tithi · तिथि", p.lunarDate(n, true), true);
        t.add("Tithi ends", Astro.hm(x.tithiEnd, false));
        t.add("Nakshatra · नक्षत्र", Astro.NAKSHATRA[x.nakshatra][1] + " · " + Astro.NAKSHATRA[x.nakshatra][0] + "\nuntil " + Astro.hm(x.nakEnd, false));
        t.add("Yoga · योग", Astro.YOGA[x.yoga][1] + " · " + Astro.YOGA[x.yoga][0] + "\nuntil " + Astro.hm(x.yogaEnd, false));
        t.add("Karana at sunrise · करण", x.karana[1] + " · " + x.karana[0]);
        t.add("Moon sign · चन्द्र राशि", Astro.RASHI[x.moonRashi][1] + " · " + Astro.RASHI[x.moonRashi][0]);
        t.add("Sun sign · सूर्य राशि", Astro.RASHI[x.sunRashi][1] + " · " + Astro.RASHI[x.sunRashi][0]);
        int[] b = p.fromN(n);
        t.add("Season · ऋतु", Astro.RITU[Astro.RITU_OF_MONTH[b[1] - 1]][1] + " · " + Astro.RITU[Astro.RITU_OF_MONTH[b[1] - 1]][0]);
        t.add("Nepal Sambat", p.nepalSambat(n, true));
        t.rule();
        t.add("Sunrise · सूर्योदय", Astro.hm(x.sunrise, false));
        t.add("Sunset · सूर्यास्त", Astro.hm(x.sunset, false));
        t.add("Day length", (int) ((x.sunset - x.sunrise) / 60) + " h " + Math.round((x.sunset - x.sunrise) % 60) + " min");
        t.add("Rahu kaal · राहु काल", Astro.hm(x.rahuFrom, false) + " – " + Astro.hm(x.rahuTo, false));
        t.add("Gulika kaal", Astro.hm(x.gulikaFrom, false) + " – " + Astro.hm(x.gulikaTo, false));
        t.add("Yamaganda", Astro.hm(x.yamaFrom, false) + " – " + Astro.hm(x.yamaTo, false));
        t.add("Abhijit muhurta", Astro.hm(x.abhijitFrom, false) + " – " + Astro.hm(x.abhijitTo, false));
        String[] names = new String[CITIES.length];
        for (int i = 0; i < names.length; i++) names[i] = CITIES[i][0];
        u.heading(c, "Times for · " + CITIES[city][0]);
        android.widget.Spinner sp = new android.widget.Spinner(a);
        sp.setAdapter(new android.widget.ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, names));
        sp.setSelection(city);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> av, android.view.View v, int pos, long id) {
                if (pos != city) { city = pos; a.getPreferences(0).edit().putInt("city", pos).apply(); c.post(PanchangTool.this::render); }
            }
            public void onNothingSelected(android.widget.AdapterView<?> av) {}
        });
        c.addView(sp, u.matchWrap());
        u.sub(c, "All times are Nepal time (UTC+5:45). Tithi and festival dates stay those of Kathmandu, as patros print them.");
        for (Patro.Festival f : p.festivalsOn(n)) u.callout(c, "🪔 " + f.ne + " · " + f.en + (f.desc.isEmpty() ? "" : "\n" + f.desc), 0);
    }
}
