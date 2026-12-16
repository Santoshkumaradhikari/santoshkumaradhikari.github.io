package np.com.santoshkumaradhikari.ask;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bikram Sambat dates, tithi and festivals, from the same data as the website's Nepali Patro
 * (assets/patro.json, made by tools/build-assets.py). Kathmandu dates; 1983-2183 BS.
 */
final class NepaliDate {
    static final ZoneId NPT = ZoneId.of("Asia/Kathmandu");
    static final String[] MN = {"बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"};
    static final String[] ME = {"Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Ashwin", "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra"};
    static final String[] WN = {"आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार"};
    static final String[] WE = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    static final String[] TN = {"प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी", "पूर्णिमा"};
    static final String[] TE = {"Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima"};
    private static final String TI_CODES = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcd";

    final int y0, y1;
    private final LocalDate epoch;
    private final int[][] ml;          // month lengths per year
    private final long[] yStart;       // day number where each year starts
    private final String ti;
    final List<String[]> fest = new ArrayList<>();   // key, English, Nepali, type
    private final List<long[]> events = new ArrayList<>();  // day number, festival index

    NepaliDate(JSONObject d) throws Exception {
        y0 = d.getInt("Y0"); y1 = d.getInt("Y1");
        epoch = LocalDate.parse(d.getString("D0"));
        String m = d.getString("ML");
        ml = new int[y1 - y0 + 1][12];
        yStart = new long[y1 - y0 + 2];
        for (int y = 0; y <= y1 - y0; y++) {
            int sum = 0;
            for (int k = 0; k < 12; k++) { ml[y][k] = 29 + (m.charAt(y * 12 + k) - '0'); sum += ml[y][k]; }
            yStart[y + 1] = yStart[y] + sum;
        }
        ti = d.getString("TI");
        JSONArray fe = d.getJSONArray("FE");
        for (int i = 0; i < fe.length(); i++) {
            JSONArray f = fe.getJSONArray(i);
            fest.add(new String[]{f.getString(0), f.getString(1), f.getString(2), f.optString(3)});
        }
        JSONArray ev = d.getJSONArray("EV");
        long k = 0;
        for (int i = 0; i + 1 < ev.length(); i += 2) { k += ev.getLong(i); events.add(new long[]{k, ev.getLong(i + 1)}); }
    }

    int len(int y, int m) { return ml[y - y0][m - 1]; }
    long firstDay() { return 0; }
    long lastDay() { return yStart[yStart.length - 1] - 1; }

    long bsToN(int y, int m, int d) {
        if (y < y0 || y > y1 || m < 1 || m > 12 || d < 1 || d > len(y, m)) return -1;
        long n = yStart[y - y0];
        for (int k = 1; k < m; k++) n += len(y, k);
        return n + d - 1;
    }

    int[] nToBs(long n) {
        if (n < 0 || n > lastDay()) return null;
        int y = y0;
        while (yStart[y - y0 + 1] <= n) y++;
        long r = n - yStart[y - y0];
        int m = 1;
        while (r >= len(y, m)) { r -= len(y, m); m++; }
        return new int[]{y, m, (int) r + 1};
    }

    long adToN(LocalDate ad) { return ChronoUnit.DAYS.between(epoch, ad); }
    LocalDate nToAd(long n) { return epoch.plusDays(n); }

    /** Tithi 1-30 (1-15 Shukla, 16-30 Krishna, 30 = Aunsi) at Kathmandu sunrise, or 0. */
    int tithi(long n) { return n >= 0 && n < ti.length() ? TI_CODES.indexOf(ti.charAt((int) n)) + 1 : 0; }

    static String tithiEn(int t) { return t == 30 ? "Krishna Aunsi" : (t <= 15 ? "Shukla " : "Krishna ") + TE[(t - 1) % 15]; }
    static String tithiNe(int t) { return t == 30 ? "कृष्ण औंसी" : (t <= 15 ? "शुक्ल " : "कृष्ण ") + TN[(t - 1) % 15]; }

    static String nd(int v) {   // Devanagari digits
        StringBuilder b = new StringBuilder();
        for (char c : String.valueOf(v).toCharArray()) b.append((char) ('०' + (c - '0')));
        return b.toString();
    }

    String describe(long n) {
        int[] b = nToBs(n);
        if (b == null) return null;
        LocalDate ad = nToAd(n);
        int w = ad.getDayOfWeek().getValue() % 7;
        int t = tithi(n);
        StringBuilder s = new StringBuilder();
        s.append(nd(b[0])).append(' ').append(MN[b[1] - 1]).append(' ').append(nd(b[2])).append(", ").append(WN[w]);
        s.append("\n").append(ME[b[1] - 1]).append(' ').append(b[2]).append(", ").append(b[0]).append(" BS · ")
                .append(WE[w]).append(", ").append(ad.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH))).append(" AD");
        if (t > 0) s.append("\nTithi: ").append(tithiNe(t)).append(" (").append(tithiEn(t)).append(")");
        List<String> f = festivalsOn(n);
        if (!f.isEmpty()) s.append("\nFestivals: ").append(String.join(", ", f));
        return s.toString();
    }

    List<String> festivalsOn(long n) {
        List<String> out = new ArrayList<>();
        for (long[] e : events) if (e[0] == n && e[1] < fest.size()) out.add(fest.get((int) e[1])[1] + " (" + fest.get((int) e[1])[2] + ")");
        return out;
    }

    long today() { return adToN(ZonedDateTime.now(NPT).toLocalDate()); }

    // ---------------------------------------------------------------- questions

    private static final Pattern ISO = Pattern.compile("(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})");
    private static final Pattern WORDS = Pattern.compile("(\\d{1,2})\\s+([a-z]+)\\s*,?\\s+(\\d{4})|([a-z]+)\\s+(\\d{1,2})\\s*,?\\s+(\\d{4})");
    private static final String[] AM = {"january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december"};

    String answer(String raw) {
        String q = Knowledge.ascii(raw.toLowerCase(Locale.ROOT));
        long today = today();

        boolean asksDate = q.matches(".*\\b(today|todays|aaja|aja|aajako|ajako|date|miti|gate|tithi|nepali date|bs date|nepali patro|patro)\\b.*")
                || raw.matches(".*(आज|मिति|गते|तिथि|पात्रो).*");
        boolean asksTime = q.matches(".*\\b(time|samay|baje|kati baje)\\b.*") || raw.matches(".*(समय|बज्यो|बजे).*");
        boolean wantAd = q.matches(".*\\b(in ad|to ad|english date|ad date|gregorian)\\b.*") || raw.contains("अंग्रेजी");
        boolean wantBs = q.matches(".*\\b(in bs|to bs|nepali|bs|bikram|vikram|sambat)\\b.*") || raw.contains("नेपाली");

        // A specific date: "2081-01-01 in AD", "2025-04-14 to BS", "14 April 2025 in nepali"
        Matcher m = ISO.matcher(Knowledge.digits(raw));
        if (m.find()) {
            int y = Integer.parseInt(m.group(1)), mo = Integer.parseInt(m.group(2)), d = Integer.parseInt(m.group(3));
            boolean isBs = y >= y0 && (y > 2100 || wantAd || (y >= 2050 && !wantBs));
            if (wantBs && y < 2050) isBs = false;
            if (isBs) {
                long n = bsToN(y, mo, d);
                if (n < 0) return "That Nepali date does not exist in the calendar (" + y + " BS has " + (y >= y0 && y <= y1 && mo >= 1 && mo <= 12 ? len(y, mo) + " days in " + ME[mo - 1] : "no such month") + ").";
                return describe(n);
            }
            try {
                LocalDate ad = LocalDate.of(y, mo, d);
                String s = describe(adToN(ad));
                return s != null ? s : "That date is outside the calendar I carry offline (" + y0 + "–" + y1 + " BS).";
            } catch (Exception e) { return null; }
        }
        m = WORDS.matcher(q);
        if (m.find() && (asksDate || wantBs || wantAd)) {
            String mon = m.group(2) != null ? m.group(2) : m.group(4);
            int d = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(5));
            int y = Integer.parseInt(m.group(3) != null ? m.group(3) : m.group(6));
            for (int k = 0; k < 12; k++) {
                if (AM[k].startsWith(mon) && mon.length() >= 3) {
                    try { return describe(adToN(LocalDate.of(y, k + 1, d))); } catch (Exception e) { return null; }
                }
                if (ME[k].toLowerCase(Locale.ROOT).startsWith(mon) && mon.length() >= 3) {
                    long n = bsToN(y, k + 1, d);
                    return n < 0 ? null : describe(n);
                }
            }
        }

        // Festivals: "when is dashain", "tihar kahile", "next holi"
        String f = festival(q, raw, today);
        if (f != null) return f;

        if (q.matches(".*\\b(tomorrow|bholi)\\b.*") || raw.contains("भोलि")) if (asksDate || q.contains("tomorrow") || q.contains("bholi") || raw.contains("भोलि")) return "Tomorrow:\n" + describe(today + 1);
        if (q.matches(".*\\b(yesterday|hijo)\\b.*") || raw.contains("हिजो")) return "Yesterday:\n" + describe(today - 1);
        if (asksTime && !asksDate) {
            ZonedDateTime now = ZonedDateTime.now(NPT);
            return "Nepal time (NPT, UTC+5:45): " + now.format(DateTimeFormatter.ofPattern("h:mm a, EEEE", Locale.ENGLISH));
        }
        if (asksDate && (q.contains("today") || q.contains("aaja") || q.contains("aja") || raw.contains("आज")
                || q.matches(".*\\b(what is the date|whats the date|date today|nepali date|miti|gate|tithi)\\b.*")))
            return "Today in Nepal:\n" + describe(today);
        return null;
    }

    private int festIndex(String key) {
        for (int i = 0; i < fest.size(); i++) if (fest.get(i)[0].equals(key)) return i;
        return -1;
    }

    private String festival(String q, String raw, long today) {
        if (!(q.matches(".*\\b(when|kahile|date of|next|festival|parba|chad|is)\\b.*") || raw.matches(".*(कहिले|चाड|पर्व).*"))) return null;
        int best = -1, bestLen = 0;
        for (int i = 0; i < fest.size(); i++) {
            String[] fe = fest.get(i);
            String en = Knowledge.ascii(fe[1].toLowerCase(Locale.ROOT));
            for (String name : new String[]{en, en.replaceAll("\\s*\\(.*\\)", ""), fe[0].replace('-', ' ')}) {
                if (name.length() >= 4 && (" " + q + " ").contains(" " + name + " ") && name.length() > bestLen) { best = i; bestLen = name.length(); }
            }
            if (raw.contains(fe[2].replaceAll("\\s*\\(.*\\)", "")) && fe[2].length() > bestLen) { best = i; bestLen = fe[2].length(); }
        }
        // Common short names
        String[][] alias = {{"dashain", "dashami"}, {"dasain", "dashami"}, {"tihar", "laxmi"}, {"deepawali", "laxmi"}, {"diwali", "laxmi"},
                {"bhai tika", "bhaitika"}, {"holi", "holihill"}, {"teej", "teej"}, {"chhath", "chhath"}, {"chhat", "chhath"},
                {"sonam lhosar", "sonam"}, {"gyalpo lhosar", "gyalpo"}, {"tamu lhosar", "tamu"}, {"lhosar", "sonam"},
                {"maghe sankranti", "maghe"}, {"maghi", "maghe"}, {"shivaratri", "shivaratri"}, {"shivratri", "shivaratri"},
                {"buddha jayanti", "buddha"}, {"new year", "newyear"}, {"naya barsa", "newyear"}, {"janai purnima", "janai"},
                {"raksha bandhan", "janai"}, {"gai jatra", "gaijatra"}, {"janmashtami", "janmashtami"}, {"indra jatra", "indrajatra"},
                {"ghatasthapana", "ghatasthapana"}, {"fulpati", "fulpati"}, {"constitution day", "constitution"}, {"republic day", "republic"},
                {"eid", "eidfitr"}, {"ram navami", "ramnavami"}};
        if (best < 0) for (String[] a : alias) if ((" " + q + " ").contains(" " + a[0] + " ")) { best = festIndex(a[1]); if (best >= 0) break; }
        if (best < 0) {
            String[][] ne = {{"दशैं", "dashami"}, {"दशैँ", "dashami"}, {"तिहार", "laxmi"}, {"भाइटीका", "bhaitika"}, {"होली", "holihill"},
                    {"तीज", "teej"}, {"छठ", "chhath"}, {"ल्होसार", "sonam"}, {"माघे संक्रान्ति", "maghe"}, {"शिवरात्री", "shivaratri"},
                    {"बुद्ध जयन्ती", "buddha"}, {"नयाँ वर्ष", "newyear"}, {"जनै पूर्णिमा", "janai"}};
            for (String[] a : ne) if (raw.contains(a[0])) { best = festIndex(a[1]); if (best >= 0) break; }
        }
        if (best < 0) return null;
        for (long[] e : events) {
            if (e[1] == best && e[0] >= today) {
                long days = e[0] - today;
                String[] fe = fest.get(best);
                return fe[1] + " (" + fe[2] + "): " + (days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days") + "\n" + describe(e[0])
                        + "\n\nDates are calculated for Kathmandu, as on the website's Nepali Patro. Confirm ritual dates with the official Panchang.";
            }
        }
        return null;
    }
}
