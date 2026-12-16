package np.com.santoshkumaradhikari.ganana;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Nepal time and the time where family members work or study, with the difference; or a chosen Nepal time abroad. */
class WorldTimeTool extends Tool {
    static final String[][] CITIES = {
            {"Kathmandu", "Asia/Kathmandu"}, {"Delhi", "Asia/Kolkata"}, {"Doha (Qatar)", "Asia/Qatar"}, {"Dubai (UAE)", "Asia/Dubai"},
            {"Riyadh (Saudi Arabia)", "Asia/Riyadh"}, {"Kuwait", "Asia/Kuwait"}, {"Kuala Lumpur (Malaysia)", "Asia/Kuala_Lumpur"},
            {"Seoul (Korea)", "Asia/Seoul"}, {"Tokyo (Japan)", "Asia/Tokyo"}, {"Beijing (China)", "Asia/Shanghai"},
            {"Sydney", "Australia/Sydney"}, {"Melbourne", "Australia/Melbourne"}, {"Auckland", "Pacific/Auckland"},
            {"London (UK)", "Europe/London"}, {"Lisbon (Portugal)", "Europe/Lisbon"}, {"Bucharest (Romania)", "Europe/Bucharest"},
            {"Warsaw (Poland)", "Europe/Warsaw"}, {"Tel Aviv (Israel)", "Asia/Jerusalem"}, {"New York", "America/New_York"},
            {"Dallas", "America/Chicago"}, {"San Francisco", "America/Los_Angeles"}, {"Toronto", "America/Toronto"}};
    Ui.Seg mode;
    EditText hh, mi;
    Ui.Table out;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "World time · विश्व समय");
        u.sub(c, "Nepal is 5 hours 45 minutes ahead of UTC all year. Places with summer time change their difference from Nepal twice a year; this uses your phone's time-zone data.");
        mode = u.seg(c, new String[]{"Now", "When it is … in Nepal"}, 0, i -> calc());
        LinearLayout r = u.row(c);
        hh = u.fieldIn(r, "Nepal hour (0–23)", "20", this::calc);
        mi = u.fieldIn(r, "Minute", "0", this::calc);
        out = u.table(c);
        u.button(c, "Refresh", v -> calc());
        calc();
    }

    void calc() {
        if (out == null) return;
        out.clear();
        ((android.view.View) hh.getParent().getParent()).setVisibility(mode.sel == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        ZonedDateTime np = ZonedDateTime.now(NEPAL);
        if (mode.sel == 1) {
            int h = (int) Ui.num0(hh), m = (int) Ui.num0(mi);
            if (h < 0 || h > 23 || m < 0 || m > 59) { out.note("Enter an hour from 0 to 23 and minutes from 0 to 59."); return; }
            np = ZonedDateTime.of(LocalDate.now(NEPAL), LocalTime.of(h, m), NEPAL);
        }
        for (String[] city : CITIES) {
            ZonedDateTime t = np.withZoneSameInstant(ZoneId.of(city[1]));
            long diff = Duration.between(np.toLocalDateTime(), t.toLocalDateTime()).toMinutes();
            long ad = Math.abs(diff), h = ad / 60, mn = ad % 60;
            String d = diff == 0 ? "Nepal time" : (h > 0 ? h + " h" : "") + (h > 0 && mn > 0 ? " " : "") + (mn > 0 ? mn + " min" : "") + (diff > 0 ? " ahead of Nepal" : " behind Nepal");
            String day = t.toLocalDate().equals(np.toLocalDate()) ? "" : t.toLocalDate().isAfter(np.toLocalDate()) ? " (next day)" : " (day before)";
            out.add(city[0], String.format(java.util.Locale.US, "%02d:%02d", t.getHour(), t.getMinute()) + day + "\n" + d, city[1].equals("Asia/Kathmandu"));
        }
    }
}
