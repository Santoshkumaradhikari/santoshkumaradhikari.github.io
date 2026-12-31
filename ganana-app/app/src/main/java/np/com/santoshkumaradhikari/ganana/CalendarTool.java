package np.com.santoshkumaradhikari.ganana;

import android.content.Intent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/** Month view of the Bikram Sambat calendar with AD dates, tithi and festivals. Swipe to change month. */
class CalendarTool extends Tool {
    int y, m, sel, todayN;
    LinearLayout gridCard, dayCard, listCard;
    boolean showMinor;
    GestureDetector gd;
    final java.util.HashMap<Integer, android.view.View> cells = new java.util.HashMap<>();

    @Override void build() {
        Patro p = p();
        todayN = p.nOf(todayNepal());
        sel = p.hasN(todayN) ? todayN : p.toN(2083, 1, 1);
        int[] b = p.fromN(sel);
        y = b[0]; m = b[1];
        gridCard = u.card(root);
        dayCard = u.card(root);
        listCard = u.card(root);
        gd = new GestureDetector(a, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null) return false;
                float dx = e2.getX() - e1.getX(), dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > u.dp(60) && Math.abs(dx) > Math.abs(dy) * 1.5f) { step(dx < 0 ? 1 : -1); return true; }
                return false;
            }
        });
        gridCard.setOnTouchListener((v, ev) -> gd.onTouchEvent(ev));
        render();
    }

    void step(int d) {
        Patro p = p();
        int ny = y, nm = m + d;
        if (nm > 12) { nm = 1; ny++; }
        if (nm < 1) { nm = 12; ny--; }
        if (!p.inRange(ny)) return;
        y = ny; m = nm;
        int first = p.toN(y, m, 1), last = first + p.monthLength(y, m) - 1;
        sel = todayN >= first && todayN <= last ? todayN : first;
        render();
    }

    void render() { grid(); day(); list(); }

    void grid() {
        Patro p = p();
        gridCard.removeAllViews();
        cells.clear();
        gridCard.setPadding(u.dp(10), u.dp(12), u.dp(10), u.dp(12));
        LinearLayout head = u.hbox(gridCard);
        TextView prev = u.text(null, "‹", 30, u.primary, true);
        prev.setGravity(Gravity.CENTER);
        u.tappable(prev, u.surface, 22, v -> step(-1));
        head.addView(prev, new LinearLayout.LayoutParams(u.dp(48), u.dp(48)));
        LinearLayout mid = new LinearLayout(a);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER);
        head.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView t = u.text(mid, Patro.MONTH_NE[m - 1] + " " + Nepali.digits(y), 21, u.ink, true);
        t.setGravity(Gravity.CENTER);
        int first = p.toN(y, m, 1), len = p.monthLength(y, m), last = first + len - 1;
        LocalDate a0 = p.ad(first), a1 = p.ad(last);
        String adRange = Patro.AD_MONTH[a0.getMonthValue() - 1].substring(0, 3) + (a0.getMonthValue() != a1.getMonthValue() ? "–" + Patro.AD_MONTH[a1.getMonthValue() - 1].substring(0, 3) : "") + " " + a1.getYear();
        TextView s = u.text(mid, Patro.MONTH_EN[m - 1] + " " + y + " · " + adRange + " · " + len + " days", 13, u.muted, false);
        s.setGravity(Gravity.CENTER);
        mid.setOnClickListener(v -> Pickers.bs(a, p, sel, k -> { int[] b = p.fromN(k); y = b[0]; m = b[1]; sel = k; render(); }));
        TextView next = u.text(null, "›", 30, u.primary, true);
        next.setGravity(Gravity.CENTER);
        u.tappable(next, u.surface, 22, v -> step(1));
        head.addView(next, new LinearLayout.LayoutParams(u.dp(48), u.dp(48)));

        LinearLayout wk = u.hbox(gridCard);
        ((LinearLayout.LayoutParams) wk.getLayoutParams()).topMargin = u.dp(8);
        for (int i = 0; i < 7; i++) {
            TextView w = u.text(null, Patro.WEEK_SHORT_NE[i], 12.5f, i == 6 ? u.red : u.muted, true);
            w.setGravity(Gravity.CENTER);
            wk.addView(w, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        int start = p.weekday(first);
        int count = ((start + len + 6) / 7) * 7;
        LinearLayout row = null;
        for (int c = 0; c < count; c++) {
            if (c % 7 == 0) { row = u.hbox(gridCard); ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = u.dp(3); }
            int d = c - start + 1;
            LinearLayout cell = new LinearLayout(a);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            cell.setMinimumHeight(u.dp(64));
            lp.setMargins(u.dp(1.5f), 0, u.dp(1.5f), 0);
            row.addView(cell, lp);
            if (d < 1 || d > len) continue;
            final int n = first + d - 1;
            boolean red = p.redDay(n);
            boolean fest = false;
            for (Patro.Festival f : p.festivalsOn(n)) if (!f.minor()) fest = true;
            int bgc = n == todayN ? u.today : u.surface;
            u.tappable(cell, bgc, 14, v -> pick(n));
            cells.put(n, cell);
            cell.setOnTouchListener((v, ev) -> { gd.onTouchEvent(ev); return false; });
            cell.setContentDescription(p.bsText(n, false) + ", " + Patro.adText(p.ad(n)) + ", " + p.lunarDate(n, false) + (red ? ", holiday" : "") + (n == todayN ? ", today" : ""));
            if (n == sel) mark(cell, true);
            TextView big = u.text(cell, Nepali.digits(d), 19, red ? u.red : u.ink, true);
            big.setGravity(Gravity.CENTER);
            int ti = p.tithi(n);
            String tl = ti == 15 ? "पूर्णिमा" : ti == 30 ? "औंसी" : Nepali.digits(ti > 15 ? ti - 15 : ti);
            TextView tt = u.text(cell, (fest ? "● " : "") + tl, 11, fest ? u.accent : u.muted, fest);
            tt.setGravity(Gravity.CENTER);
            tt.setSingleLine(true);
            TextView ad = u.text(cell, String.valueOf(p.ad(n).getDayOfMonth()), 12, u.muted, false);
            ad.setGravity(Gravity.CENTER);
        }
        LinearLayout ctl = u.hbox(gridCard);
        ((LinearLayout.LayoutParams) ctl.getLayoutParams()).topMargin = u.dp(10);
        u.chip(ctl, "Today · आज", v -> { int[] b = p.fromN(todayN); y = b[0]; m = b[1]; sel = todayN; render(); });
        u.chip(ctl, "Go to date", v -> Pickers.bs(a, p, sel, k -> { int[] b = p.fromN(k); y = b[0]; m = b[1]; sel = k; render(); }));
        if (p.calculated(y)) u.callout(gridCard, "BS " + y + " is not published yet: month lengths are calculated by the Surya Siddhanta and can be one day off at a month's start.", 1);
        TextView hint = u.sub(gridCard, "Big number: BS day · small: tithi (shukla/krishna day) and AD date. Red: Saturday or usual public holiday. Swipe to change month.");
        hint.setGravity(Gravity.CENTER);
    }

    /** Marks another day of the month on screen; the grid itself stays as it is. */
    void pick(int n) {
        android.view.View old = cells.get(sel), now = cells.get(n);
        sel = n;
        if (now == null) grid();
        else { if (old != null) mark(old, false); mark(now, true); }
        day();
    }

    void mark(android.view.View cell, boolean on) {
        cell.setForeground(on ? Ui.round(0x00000000, u.dp(14), u.primary, u.dp(2)) : null);
        cell.setSelected(on);
    }

    void day() {
        Patro p = p();
        dayCard.removeAllViews();
        int n = sel;
        u.title(dayCard, p.bsText(n, true));
        u.sub(dayCard, Patro.WEEK_EN[p.weekday(n)] + ", " + Patro.adText(p.ad(n)) + " · " + p.bsText(n, false).replace(" · " + Patro.WEEK_EN[p.weekday(n)], ""));
        Ui.Table t = u.table(dayCard);
        t.add("Tithi · तिथि", p.lunarDate(n, true));
        t.add("Nepal Sambat", p.nepalSambat(n, true));
        LocalDate d = p.ad(n);
        Astro.Day x = Astro.day(d.toEpochDay(), p.weekday(n), p.tithi(n), Astro.KTM_LAT, Astro.KTM_LON);
        t.add("Tithi ends", Astro.hm(x.tithiEnd, false));
        t.add("Sunrise · sunset (Kathmandu)", Astro.hm(x.sunrise, false) + " · " + Astro.hm(x.sunset, false));
        int diff = n - todayN;
        t.add("From today", diff == 0 ? "Today" : diff == 1 ? "Tomorrow" : diff == -1 ? "Yesterday" : diff > 0 ? "In " + diff + " days" : (-diff) + " days ago");
        List<Patro.Festival> fs = p.festivalsOn(n);
        for (Patro.Festival f : fs) {
            u.heading(dayCard, "🪔 " + f.ne + " · " + f.en);
            String kind = f.officialNationwide ? "Nationwide public holiday (BS 2083)" : f.holiday() ? "Usually a public holiday" : "H".equals(f.type) ? "Holiday for some groups or places" : "M".equals(f.type) ? "Vrat / tithi day" : "W".equals(f.type) ? "World or national day" : "Festival";
            u.sub(dayCard, kind);
            if (!f.desc.isEmpty()) u.para(dayCard, f.desc);
        }
        u.button(dayCard, "Full panchang for this day", v -> a.startActivity(new Intent(a, ToolActivity.class).putExtra("tool", "panchang").putExtra("n", n)));
    }

    void list() {
        Patro p = p();
        listCard.removeAllViews();
        u.title(listCard, "This month · यो महिना");
        u.seg(listCard, new String[]{"Festivals & holidays", "Also vrat & days"}, showMinor ? 1 : 0, i -> { showMinor = i == 1; list(); });
        int first = p.toN(y, m, 1), len = p.monthLength(y, m);
        int count = 0, sats = 0, hol = 0;
        for (int n = first; n < first + len; n++) {
            if (p.weekday(n) == 6) sats++;
            for (Patro.Festival f : p.festivalsOn(n)) {
                if (f.holiday()) hol++;
                if (f.minor() && !showMinor) continue;
                LinearLayout r = u.hbox(listCard);
                r.setGravity(Gravity.TOP);
                r.setPadding(0, u.dp(10), 0, 0);
                int[] b = p.fromN(n);
                TextView dd = u.text(null, Nepali.digits(b[2]), 17, f.holiday() ? u.red : u.primary, true);
                r.addView(dd, new LinearLayout.LayoutParams(u.dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout tx = new LinearLayout(a);
                tx.setOrientation(LinearLayout.VERTICAL);
                r.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                u.text(tx, f.ne + " · " + f.en, 15, u.ink, true);
                u.text(tx, Patro.WEEK_EN[p.weekday(n)] + ", " + Patro.adText(p.ad(n)) + (f.holiday() ? " · holiday" : ""), 12.5f, u.muted, false);
                final int k = n;
                r.setMinimumHeight(u.dp(48));
                r.setOnClickListener(v -> pick(k));
                count++;
            }
        }
        if (count == 0) u.sub(listCard, "No festival this month apart from Saturdays.");
        u.divider(listCard);
        u.sub(listCard, sats + " Saturdays · " + hol + " festival holidays (the Government's list can differ; it is published each year).");
    }
}
