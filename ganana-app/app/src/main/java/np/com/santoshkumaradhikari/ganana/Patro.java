package np.com.santoshkumaradhikari.ganana;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Bikram Sambat calendar, tithi and festivals. Pure Java (no Android), so it is unit-tested on the JVM.
 *
 * Data: assets/patro.txt, made by tools/gendata.py from the website's /patro/data.js (BS 1983-2183).
 * Month lengths for 2000-2083 match published Nepali calendars; from 2084 on they are calculated from the
 * Surya Siddhanta sankranti times (the method Nepali patros use) and can be a day off until the
 * Government's calendar committee publishes that year. Tithi is the tithi running at Kathmandu sunrise.
 *
 * A day is counted as n = days since BS Y0 Baisakh 1.
 */
public final class Patro {
    public static final String[] MONTH_NE = {"बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"};
    public static final String[] MONTH_EN = {"Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Ashwin", "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra"};
    public static final String[] WEEK_NE = {"आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार"};
    public static final String[] WEEK_SHORT_NE = {"आइत", "सोम", "मंगल", "बुध", "बिही", "शुक्र", "शनि"};
    public static final String[] WEEK_EN = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    public static final String[] AD_MONTH = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    public static final String[] TITHI_NE = {"प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा"};
    public static final String[] TITHI_EN = {"Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima"};
    /** Lunar month names, index 0 = Chaitra (as in the data file). */
    public static final String[] LUNAR_NE = {"चैत्र", "वैशाख", "ज्येष्ठ", "आषाढ", "श्रावण", "भाद्र", "आश्विन", "कार्तिक", "मार्गशीर्ष", "पौष", "माघ", "फाल्गुन"};
    public static final String[] LUNAR_EN = {"Chaitra", "Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Ashwin", "Kartik", "Mangsir", "Poush", "Magh", "Falgun"};
    /** Nepal Sambat months, starting with Kachhala (lunar Kartik). */
    public static final String[] NS_MONTH = {"कछला", "थिंला", "पोहेला", "सिल्ला", "चिल्ला", "चौला", "बछला", "तछला", "दिल्ला", "गुंला", "ञला", "कौला"};
    public static final String[] NS_MONTH_EN = {"Kachhala", "Thinla", "Pohela", "Silla", "Chilla", "Chaula", "Bachhala", "Tachhala", "Dilla", "Gunla", "Yanla", "Kaula"};

    public static final class Festival {
        public final String key, en, ne, type, desc;
        public final boolean officialNationwide;
        Festival(String key, String en, String ne, String type, String desc) {
            this(key, en, ne, type, desc, false);
        }
        private Festival(String key, String en, String ne, String type, String desc, boolean officialNationwide) {
            this.key = key; this.en = en; this.ne = ne; this.type = type; this.desc = desc;
            this.officialNationwide = officialNationwide;
        }
        /** P = usually a public holiday, H = holiday for some groups or places, O = festival, M = vrat/tithi day, W = world or national day. */
        public boolean holiday() { return "P".equals(type); }
        public boolean minor() { return "M".equals(type) || "W".equals(type); }
    }

    public final int y0, y1;
    final long ad0;
    final int[][] ml;
    final int[] yStart;
    final String src, ti;
    final int[] lmStart, lmName, lmAdhik;
    final int[][] evByDay;
    public final List<Festival> festivals = new ArrayList<>();
    public final int total;

    public Patro(String text) {
        String[] L = text.split("\n");
        y0 = Integer.parseInt(L[0].trim());
        ad0 = LocalDate.parse(L[1].trim()).toEpochDay();
        String m = L[2].trim();
        int years = m.length() / 12;
        y1 = y0 + years - 1;
        ml = new int[years][12];
        yStart = new int[years + 1];
        for (int y = 0; y < years; y++) {
            int s = 0;
            for (int k = 0; k < 12; k++) { ml[y][k] = 29 + (m.charAt(y * 12 + k) - '0'); s += ml[y][k]; }
            yStart[y + 1] = yStart[y] + s;
        }
        total = yStart[years];
        src = L[3].trim();
        ti = L[4].trim();
        int[] lm = ints(L[5]);
        int c = lm.length / 3;
        lmStart = new int[c]; lmName = new int[c]; lmAdhik = new int[c];
        int k = 0;
        for (int i = 0; i < c; i++) { k += lm[3 * i]; lmStart[i] = k; lmName[i] = lm[3 * i + 1]; lmAdhik[i] = lm[3 * i + 2]; }
        int[] ev = ints(L[6]);
        int[] count = new int[total];
        k = 0;
        for (int i = 0; i + 1 < ev.length; i += 2) { k += ev[i]; if (k >= 0 && k < total) count[k]++; }
        evByDay = new int[total][];
        int[] fill = new int[total];
        k = 0;
        for (int i = 0; i + 1 < ev.length; i += 2) {
            k += ev[i];
            if (k < 0 || k >= total) continue;
            if (evByDay[k] == null) evByDay[k] = new int[count[k]];
            evByDay[k][fill[k]++] = ev[i + 1];
        }
        for (int i = 7; i < L.length; i++) {
            String[] f = L[i].split("\t", -1);
            if (f.length < 4) continue;
            festivals.add(new Festival(f[0], f[1], f[2], f[3], f.length > 4 ? f[4] : ""));
        }
    }

    /** Fast comma-separated integer parser (the festival list has over 100,000 numbers). */
    static int[] ints(String s) {
        int count = 1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == ',') count++;
        int[] r = new int[count];
        int k = 0, v = 0; boolean neg = false, any = false;
        for (int i = 0; i <= s.length(); i++) {
            char c = i < s.length() ? s.charAt(i) : ',';
            if (c == ',') { if (any) r[k++] = neg ? -v : v; v = 0; neg = false; any = false; }
            else if (c == '-') neg = true;
            else if (c >= '0' && c <= '9') { v = v * 10 + (c - '0'); any = true; }
        }
        return k == count ? r : java.util.Arrays.copyOf(r, k);
    }

    // ---------- BS <-> day number <-> AD ----------
    public boolean inRange(int y) { return y >= y0 && y <= y1; }
    public int monthLength(int y, int m) { return ml[y - y0][m - 1]; }
    public int yearLength(int y) { return yStart[y - y0 + 1] - yStart[y - y0]; }
    /** True when the month lengths of this year are calculated, not from a published calendar. */
    public boolean calculated(int y) { return src.charAt(y - y0) == 'c'; }

    public int toN(int y, int m, int d) {
        if (!inRange(y) || m < 1 || m > 12 || d < 1 || d > monthLength(y, m)) throw new IllegalArgumentException("No such BS date: " + y + "-" + m + "-" + d);
        int n = yStart[y - y0];
        for (int k = 1; k < m; k++) n += monthLength(y, k);
        return n + d - 1;
    }

    public int[] fromN(int n) {
        if (n < 0 || n >= total) throw new IllegalArgumentException("Outside BS " + y0 + "-" + y1);
        int lo = 0, hi = y1 - y0;
        while (lo < hi) { int mid = (lo + hi + 1) >> 1; if (yStart[mid] <= n) lo = mid; else hi = mid - 1; }
        int y = y0 + lo, r = n - yStart[lo], m = 1;
        while (r >= monthLength(y, m)) { r -= monthLength(y, m); m++; }
        return new int[]{y, m, r + 1};
    }

    public LocalDate ad(int n) { return LocalDate.ofEpochDay(ad0 + n); }
    public int nOf(LocalDate d) { return (int) (d.toEpochDay() - ad0); }
    public boolean hasN(int n) { return n >= 0 && n < total; }
    public int[] adToBs(LocalDate d) { return fromN(nOf(d)); }
    public LocalDate bsToAd(int y, int m, int d) { return ad(toN(y, m, d)); }
    /** 0 = Sunday. */
    public int weekday(int n) { return ad(n).getDayOfWeek().getValue() % 7; }

    // ---------- Tithi and lunar month ----------
    /** 1..30: 1-15 Shukla paksha (15 = Purnima), 16-30 Krishna paksha (30 = Aunsi). */
    public int tithi(int n) { char c = ti.charAt(n); return c >= 'a' ? c - 'a' + 27 : c - 'A' + 1; }

    int lunarIdx(int n) {
        int lo = 0, hi = lmStart.length - 1;
        while (lo < hi) { int mid = (lo + hi + 1) >> 1; if (lmStart[mid] <= n) lo = mid; else hi = mid - 1; }
        return lo;
    }

    public static String tithiName(int t, boolean ne) {
        if (t == 30) return ne ? "औंसी" : "Aunsi";
        return (ne ? TITHI_NE : TITHI_EN)[(t - 1) % 15];
    }

    /** Lunar date as Nepali patros print it: purnimanta month name, paksha, tithi. */
    public String lunarDate(int n, boolean ne) {
        int t = tithi(n), i = lunarIdx(n);
        boolean shukla = t <= 15;
        int name = lmName[i], pm = shukla ? name : (name + 1) % 12;
        String ad = lmAdhik[i] != 0 ? (ne ? "अधिक " : "Adhik ") : "";
        return ad + (ne ? LUNAR_NE : LUNAR_EN)[pm] + " " + (ne ? (shukla ? "शुक्ल" : "कृष्ण") : (shukla ? "Shukla" : "Krishna")) + " " + tithiName(t, ne);
    }

    /** Nepal Sambat: the year starts on Kachhala (Kartik) Shukla Pratipada, the day after Laxmi Puja. */
    public int nsYear(int n) {
        int i = lunarIdx(n);
        int j = i;
        while (j > 0 && !(lmName[j] == 7 && lmAdhik[j] == 0)) j--;
        return ad(lmStart[j]).getYear() - 879;
    }

    public String nepalSambat(int n, boolean ne) {
        int t = tithi(n), i = lunarIdx(n);
        boolean shukla = t <= 15;
        int name = lmName[i];
        int y = nsYear(n);
        int day = shukla ? t : t - 15;
        if (ne) {
            String mo = lmAdhik[i] != 0 ? "अनला" : NS_MONTH[(name - 7 + 12) % 12];
            return "नेपाल सम्वत् " + Nepali.digits(y) + " " + mo + " " + (shukla ? "थ्व" : "गा") + " " + Nepali.digits(day);
        }
        String mo = lmAdhik[i] != 0 ? "Anala" : NS_MONTH_EN[(name - 7 + 12) % 12];
        return "Nepal Sambat " + y + " " + mo + " " + (shukla ? "Thwa" : "Ga") + " " + day;
    }

    // ---------- Festivals ----------
    public List<Festival> festivalsOn(int n) {
        List<Festival> r = new ArrayList<>();
        if (!hasN(n) || evByDay[n] == null) return r;
        int[] bs = fromN(n);
        for (int i : evByDay[n]) if (i >= 0 && i < festivals.size()) {
            Festival f = festivals.get(i);
            // 2083 Nepal Gazette, sections 2.1 (Christmas) and 6.1 (Women's Day).
            // https://moha.gov.np/en/page/government-and-public-holidays-in-2083
            if (bs[0] == 2083 && ((bs[1] == 9 && bs[2] == 10 && "christmas".equals(f.key))
                    || (bs[1] == 11 && bs[2] == 24 && "womens".equals(f.key)))) {
                String desc = "womens".equals(f.key)
                        ? "A day to celebrate women and call for equal rights. Nationwide public holiday in Nepal for BS 2083."
                        : f.desc;
                f = new Festival(f.key, f.en, f.ne, "P", desc, true);
            }
            r.add(f);
        }
        return r;
    }

    /** Saturday or a festival that is usually a public holiday. */
    public boolean redDay(int n) {
        if (weekday(n) == 6) return true;
        for (Festival f : festivalsOn(n)) if (f.holiday()) return true;
        return false;
    }

    // ---------- Formatting ----------
    public String bsText(int n, boolean ne) {
        int[] b = fromN(n);
        return ne ? Nepali.digits(b[0]) + " " + MONTH_NE[b[1] - 1] + " " + Nepali.digits(b[2]) + ", " + WEEK_NE[weekday(n)]
                : MONTH_EN[b[1] - 1] + " " + b[2] + ", " + b[0] + " BS · " + WEEK_EN[weekday(n)];
    }

    public static String adText(LocalDate d) {
        return d.getDayOfMonth() + " " + AD_MONTH[d.getMonthValue() - 1] + " " + d.getYear();
    }
}
