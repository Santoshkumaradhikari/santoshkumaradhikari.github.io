package np.com.santoshkumaradhikari.radio;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Offline Nepali Patro for widgets and the date notification.
 * Data (assets/patro.txt) is made from the website's Patro: BS 2080-2095, tithi at sunrise, holidays and festivals.
 */
public final class Patro {
    public static final String[] MONTH_NE = {"बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"};
    public static final String[] MONTH_EN = {"Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Ashwin", "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra"};
    /** Sunday first, like the printed patro. */
    public static final String[] WEEK_NE = {"आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार"};
    public static final String[] WEEK_SHORT_NE = {"आइत", "सोम", "मंगल", "बुध", "बिहि", "शुक्र", "शनि"};
    static final String[] WEEK_EN = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    static final String[] AD_MONTH = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    static final String[] TITHI = {"प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा"};

    private static Patro inst;

    int y0;
    long ad0;          // epoch day of BS y0 Baisakh 1
    int[][] ml;        // month lengths
    int[] yStart;      // day index where each year starts
    String ti, kd;
    String[][] ev;     // [day] -> {en, ne} or null
    int total;

    public static synchronized Patro get(Context c) {
        if (inst == null) {
            try { inst = new Patro(c); } catch (Exception e) { throw new RuntimeException(e); }
        }
        return inst;
    }

    private Patro(Context c) throws Exception {
        this(read(c.getAssets().open("patro.txt")));
    }

    static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    /** Text format: y0, ad0, month lengths (y;y;...), tithi chars, day kinds, then "day TAB en TAB ne" lines. */
    Patro(String text) {
        String[] L = text.split("\n");
        y0 = Integer.parseInt(L[0].trim());
        String a = L[1].trim();
        ad0 = epochDay(Integer.parseInt(a.substring(0, 4)), Integer.parseInt(a.substring(5, 7)), Integer.parseInt(a.substring(8, 10)));
        String[] years = L[2].trim().split(";");
        ml = new int[years.length][12];
        yStart = new int[years.length + 1];
        for (int y = 0; y < years.length; y++) {
            String[] row = years[y].split(",");
            int s = 0;
            for (int k = 0; k < 12; k++) { ml[y][k] = Integer.parseInt(row[k]); s += ml[y][k]; }
            yStart[y + 1] = yStart[y] + s;
        }
        total = yStart[years.length];
        ti = L[3].trim();
        kd = L[4].trim();
        ev = new String[total][];
        for (int i = 5; i < L.length; i++) {
            String[] f = L[i].split("\t");
            if (f.length < 3) continue;
            int n = Integer.parseInt(f[0]);
            if (n >= 0 && n < total) ev[n] = new String[]{f[1], f[2]};
        }
    }

    /** Days since 1970-01-01 for a Gregorian date. */
    public static long epochDay(int y, int m, int d) {
        y -= m <= 2 ? 1 : 0;
        long era = (y >= 0 ? y : y - 399) / 400;
        long yoe = y - era * 400;
        long doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /** {year, month, day} for an epoch day. */
    public static int[] civil(long z) {
        z += 719468;
        long era = (z >= 0 ? z : z - 146096) / 146097;
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long y = yoe + era * 400;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long d = doy - (153 * mp + 2) / 5 + 1;
        long m = mp + (mp < 10 ? 3 : -9);
        return new int[]{(int) (y + (m <= 2 ? 1 : 0)), (int) m, (int) d};
    }

    public static TimeZone zone(Context c) {
        return prefs(c).getBoolean("nepal_time", false) ? TimeZone.getTimeZone("Asia/Kathmandu") : TimeZone.getDefault();
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("radio_patro", 0);
    }

    /** Today's day index in the data (Nepal time or phone time, as chosen in Settings). */
    /** Today's day number for a given time zone (the morning notice uses Nepal time). */
    public int todayIn(TimeZone z) {
        Calendar cal = Calendar.getInstance(z);
        long e = epochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        return (int) (e - ad0);
    }

    public int today(Context c) {
        Calendar cal = Calendar.getInstance(zone(c));
        long e = epochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        return (int) (e - ad0);
    }

    /** Milliseconds until the next midnight in the chosen time zone (plus a few seconds). */
    public static long msToMidnight(Context c) {
        Calendar cal = Calendar.getInstance(zone(c));
        long now = cal.getTimeInMillis();
        cal.add(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 5);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis() - now;
    }

    public boolean inRange(int n) { return n >= 0 && n < total; }

    /** {bsYear, bsMonth 1-12, bsDay} */
    public int[] bs(int n) {
        int y = 0;
        while (y < ml.length - 1 && yStart[y + 1] <= n) y++;
        int r = n - yStart[y], m = 0;
        while (m < 11 && r >= ml[y][m]) { r -= ml[y][m]; m++; }
        return new int[]{y0 + y, m + 1, r + 1};
    }

    public int index(int by, int bm, int bd) {
        int y = by - y0;
        if (y < 0) return -1;
        if (y >= ml.length) return total;
        int n = yStart[y];
        for (int k = 0; k < bm - 1; k++) n += ml[y][k];
        return n + bd - 1;
    }

    public int monthLen(int by, int bm) {
        int y = by - y0;
        if (y < 0 || y >= ml.length) return 30;
        return ml[y][bm - 1];
    }

    public int minYear() { return y0; }
    public int maxYear() { return y0 + ml.length - 1; }

    /** 0 = Sunday ... 6 = Saturday */
    public int weekday(int n) {
        long e = ad0 + n;            // 1970-01-01 was a Thursday (4)
        return (int) (((e % 7) + 7 + 4) % 7);
    }

    public int[] ad(int n) { return civil(ad0 + n); }

    public String adText(int n) {
        int[] a = ad(n);
        return WEEK_EN[weekday(n)] + " " + a[2] + " " + AD_MONTH[a[1] - 1] + " " + a[0];
    }

    public String adShort(int n) {
        int[] a = ad(n);
        return a[2] + " " + AD_MONTH[a[1] - 1];
    }

    /** "शुक्ल एकादशी" */
    public String tithi(int n) {
        if (!inRange(n)) return "";
        int t = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcd".indexOf(ti.charAt(n)) + 1;
        if (t <= 0) return "";
        if (t <= 15) return t == 15 ? "पूर्णिमा" : "शुक्ल " + TITHI[t - 1];
        if (t == 30) return "औंसी";
        return "कृष्ण " + TITHI[t - 16];
    }

    /** 'h' holiday, 'p' holiday for some groups, 'o' festival, '0' nothing */
    public char kind(int n) { return inRange(n) ? kd.charAt(n) : '0'; }

    public boolean red(int n) { return weekday(n) == 6 || kind(n) == 'h'; }

    public String event(int n, boolean ne) {
        if (!inRange(n) || ev[n] == null) return null;
        return ev[n][ne ? 1 : 0];
    }

    /** Next days with a festival or holiday, starting from n (today included). */
    public List<Integer> upcoming(int n, int count) {
        List<Integer> out = new ArrayList<Integer>();
        for (int k = Math.max(0, n); k < total && out.size() < count && k < n + 400; k++) {
            if (ev[k] != null) out.add(k);
        }
        return out;
    }

    public static String nd(int v) { return nd(String.valueOf(v)); }

    public static String nd(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('०' + (c - '0')) : c);
        }
        return b.toString();
    }

    /** "मंसिर २३, २०८३" */
    public String bsText(int n) {
        int[] b = bs(n);
        return MONTH_NE[b[1] - 1] + " " + nd(b[2]) + ", " + nd(b[0]);
    }

    /** "आज", "भोलि", "५ दिनपछि" */
    public static String when(int days) {
        if (days <= 0) return "आज";
        if (days == 1) return "भोलि";
        return nd(days) + " दिनपछि";
    }
}
