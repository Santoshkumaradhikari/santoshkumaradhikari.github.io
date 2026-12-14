package np.com.santoshkumaradhikari.browser.gecko;

import java.util.Calendar;
import java.util.Locale;

import org.mozilla.geckoview.GeckoSession.PromptDelegate.DateTimePrompt;

/** Reads and writes the values of HTML date, month, week, time and datetime-local fields. */
final class DateField {
    private DateField() { }

    /** {year, month (0-based), day, hour, minute} from the field's value, else today. */
    static int[] parse(int type, String v, Calendar now) {
        int[] d = {now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH),
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)};
        try {
            if (v == null || v.isEmpty()) return d;
            String date = v, time = null;
            if (type == DateTimePrompt.Type.TIME) { date = null; time = v; }
            else if (v.contains("T")) { date = v.substring(0, v.indexOf('T')); time = v.substring(v.indexOf('T') + 1); }
            if (date != null) {
                if (type == DateTimePrompt.Type.WEEK) {
                    String[] p = date.split("-W");
                    Calendar c = Calendar.getInstance(Locale.ROOT);
                    c.setMinimalDaysInFirstWeek(4); c.setFirstDayOfWeek(Calendar.MONDAY);
                    c.clear(); c.set(Calendar.YEAR, Integer.parseInt(p[0]));
                    c.set(Calendar.WEEK_OF_YEAR, Integer.parseInt(p[1])); c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
                    d[0] = c.get(Calendar.YEAR); d[1] = c.get(Calendar.MONTH); d[2] = c.get(Calendar.DAY_OF_MONTH);
                } else {
                    String[] p = date.split("-");
                    d[0] = Integer.parseInt(p[0]); d[1] = Integer.parseInt(p[1]) - 1;
                    d[2] = p.length > 2 ? Integer.parseInt(p[2]) : 1;
                }
            }
            if (time != null) {
                String[] p = time.split(":");
                d[3] = Integer.parseInt(p[0]); d[4] = Integer.parseInt(p[1].substring(0, 2));
            }
        } catch (RuntimeException ignored) { }
        return d;
    }

    static String date(int y, int m, int day) { return String.format(Locale.ROOT, "%04d-%02d-%02d", y, m + 1, day); }
    static String time(int h, int m) { return String.format(Locale.ROOT, "%02d:%02d", h, m); }

    static String value(int type, int y, int m, int day) {
        if (type == DateTimePrompt.Type.MONTH) return String.format(Locale.ROOT, "%04d-%02d", y, m + 1);
        if (type == DateTimePrompt.Type.WEEK) {
            Calendar c = Calendar.getInstance(Locale.ROOT);
            c.setMinimalDaysInFirstWeek(4); c.setFirstDayOfWeek(Calendar.MONDAY);
            c.clear(); c.set(y, m, day);
            int week = c.get(Calendar.WEEK_OF_YEAR);
            int year = c.getWeekYear();
            return String.format(Locale.ROOT, "%04d-W%02d", year, week);
        }
        return date(y, m, day);
    }

    /** A min or max value's date in milliseconds, or 0 when absent or not a date. */
    static long millis(String v) {
        if (v == null || v.length() < 7) return 0;
        try {
            String[] p = v.split("T")[0].split("-");
            if (p.length < 2 || p[1].startsWith("W")) return 0;
            Calendar c = Calendar.getInstance();
            c.clear();
            c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, p.length > 2 ? Integer.parseInt(p[2]) : 1);
            return c.getTimeInMillis();
        } catch (RuntimeException e) { return 0; }
    }
}
