package np.com.santoshkumaradhikari.ganana;

/**
 * Panchang details for one day, ported from the website's /patro/ page (same formulas, so both agree).
 * Sun and moon longitudes: Surya Siddhanta mean motions with its own sine table (the method of Nepali patros).
 * Sunrise and sunset: NOAA solar formulas (accurate to about a minute). Times are minutes after
 * midnight, Nepal time (UTC+5:45), and can be under 0 or over 1440 for the day before or after.
 *
 * Accuracy: tithi, nakshatra and yoga end times follow the Surya Siddhanta and can differ from a printed
 * patro by a few minutes; patros that use modern (drik) positions can differ by more.
 */
public final class Astro {
    private Astro() {}

    static final double RAD = Math.PI / 180;
    static final double SID_YEAR = 365 + 279457.0 / 1080000, ANOM_YEAR = 1577917828000.0 / (4320000000.0 - 387);
    static final double SID_MONTH = 1577917828.0 / 57753336, ANOM_MONTH = 1577917828.0 / (57753336 - 488203);
    static final double CREATION = -1132959 - 1955880000 * SID_YEAR, UJJ = 75 + 46 / 60.0 + 6 / 3600.0;

    public static final String[][] NAKSHATRA = {{"Ashwini", "अश्विनी"}, {"Bharani", "भरणी"}, {"Krittika", "कृत्तिका"}, {"Rohini", "रोहिणी"}, {"Mrigashira", "मृगशिरा"}, {"Ardra", "आर्द्रा"}, {"Punarvasu", "पुनर्वसु"}, {"Pushya", "पुष्य"}, {"Ashlesha", "आश्लेषा"}, {"Magha", "मघा"}, {"Purva Phalguni", "पूर्वा फाल्गुनी"}, {"Uttara Phalguni", "उत्तरा फाल्गुनी"}, {"Hasta", "हस्त"}, {"Chitra", "चित्रा"}, {"Swati", "स्वाती"}, {"Vishakha", "विशाखा"}, {"Anuradha", "अनुराधा"}, {"Jyeshtha", "ज्येष्ठा"}, {"Mula", "मूल"}, {"Purva Ashadha", "पूर्वाषाढा"}, {"Uttara Ashadha", "उत्तराषाढा"}, {"Shravana", "श्रवण"}, {"Dhanishtha", "धनिष्ठा"}, {"Shatabhisha", "शतभिषा"}, {"Purva Bhadrapada", "पूर्वभाद्रपद"}, {"Uttara Bhadrapada", "उत्तरभाद्रपद"}, {"Revati", "रेवती"}};
    public static final String[][] YOGA = {{"Vishkambha", "विष्कम्भ"}, {"Priti", "प्रीति"}, {"Ayushman", "आयुष्मान्"}, {"Saubhagya", "सौभाग्य"}, {"Shobhana", "शोभन"}, {"Atiganda", "अतिगण्ड"}, {"Sukarma", "सुकर्मा"}, {"Dhriti", "धृति"}, {"Shula", "शूल"}, {"Ganda", "गण्ड"}, {"Vriddhi", "वृद्धि"}, {"Dhruva", "ध्रुव"}, {"Vyaghata", "व्याघात"}, {"Harshana", "हर्षण"}, {"Vajra", "वज्र"}, {"Siddhi", "सिद्धि"}, {"Vyatipata", "व्यतीपात"}, {"Variyana", "वरीयान्"}, {"Parigha", "परिघ"}, {"Shiva", "शिव"}, {"Siddha", "सिद्ध"}, {"Sadhya", "साध्य"}, {"Shubha", "शुभ"}, {"Shukla", "शुक्ल"}, {"Brahma", "ब्रह्म"}, {"Indra", "इन्द्र"}, {"Vaidhriti", "वैधृति"}};
    static final String[][] KARANA = {{"Bava", "बव"}, {"Balava", "बालव"}, {"Kaulava", "कौलव"}, {"Taitila", "तैतिल"}, {"Garaja", "गर"}, {"Vanija", "वणिज"}, {"Vishti (Bhadra)", "विष्टि (भद्रा)"}};
    public static final String[][] RASHI = {{"Mesha", "मेष"}, {"Vrishabha", "वृष"}, {"Mithuna", "मिथुन"}, {"Karka", "कर्कट"}, {"Simha", "सिंह"}, {"Kanya", "कन्या"}, {"Tula", "तुला"}, {"Vrishchika", "वृश्चिक"}, {"Dhanu", "धनु"}, {"Makara", "मकर"}, {"Kumbha", "कुम्भ"}, {"Meena", "मीन"}};
    public static final String[][] RITU = {{"Vasanta (spring)", "बसन्त"}, {"Grishma (summer)", "ग्रीष्म"}, {"Varsha (monsoon)", "वर्षा"}, {"Sharad (autumn)", "शरद"}, {"Hemanta (early winter)", "हेमन्त"}, {"Shishir (winter)", "शिशिर"}};
    public static final int[] RITU_OF_MONTH = {0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 0};

    static double sineTable(double e) {
        double ex = 3438 * Math.sin(e * 225 / 60 * RAD);
        double err = 0.215 * Math.signum(ex) * Math.signum(Math.abs(ex) - 1716);
        return Math.round(ex + err) / 3438.0;
    }
    static double hsine(double th) { double e = th / (225 / 60.0), f = e - Math.floor(e); return f * sineTable(Math.ceil(e)) + (1 - f) * sineTable(Math.floor(e)); }
    static double harcsin(double a) {
        if (a < 0) return -harcsin(-a);
        int p = 0; while (a > sineTable(p)) p++;
        double b = sineTable(p - 1);
        return (225 / 60.0) * (p - 1 + (a - b) / (sineTable(p) - b));
    }
    static double meanPos(double t, double per) { double x = (t - CREATION) / per; return 360 * (x - Math.floor(x)); }
    static double truePos(double t, double per, double size, double anom, double ch) {
        double lam = meanPos(t, per), off = hsine(meanPos(t, anom)), c = Math.abs(off) * ch * size;
        return ((lam - harcsin(off * (size - c))) % 360 + 360) % 360;
    }
    static double tee(double jd) { return jd - 1721424.5 + UJJ / 360; }
    public static double sunL(double jd) { return truePos(tee(jd), SID_YEAR, 14 / 360.0, ANOM_YEAR, 1 / 42.0); }
    public static double moonL(double jd) { return truePos(tee(jd), SID_MONTH, 32 / 360.0, ANOM_MONTH, 1 / 96.0); }
    static double elong(double jd) { return ((moonL(jd) - sunL(jd)) % 360 + 360) % 360; }
    static double yogaL(double jd) { return (sunL(jd) + moonL(jd)) % 360; }

    interface F { double at(double jd); }
    /** Time when f (growing, mod 360) crosses b between a0 and a1, or NaN. */
    static double crossing(F f, double b, double a0, double a1) {
        double a = a0, c = a1;
        if (g(f, b, a) >= 0 || g(f, b, c) < 0) return Double.NaN;
        for (int i = 0; i < 40; i++) { double m = (a + c) / 2; if (g(f, b, m) < 0) a = m; else c = m; }
        return (a + c) / 2;
    }
    private static double g(F f, double b, double x) { return ((f.at(x) - b + 540) % 360) - 180; }

    /** Julian day at 00:00 UTC of the AD date with this epoch day. */
    static double jd0(long epochDay) { return epochDay + 2440587.5; }
    /** Nepal local minutes on that date to Julian day. */
    static double jdAt(long epochDay, double minutes) { return jd0(epochDay) + (minutes - 345) / 1440; }
    /** Julian day to Nepal minutes after midnight of the given date. */
    static double minutesOf(long epochDay, double jd) { return (jd - jd0(epochDay)) * 1440 + 345; }

    /** Sunrise and sunset, Nepal minutes, for a place. */
    public static double[] sunTimes(long epochDay, double lat, double lon) {
        double JD = jd0(epochDay), Tc = (JD + 0.5 - 2451545) / 36525;
        double L0 = (280.46646 + Tc * (36000.76983 + 0.0003032 * Tc)) % 360, M = 357.52911 + Tc * (35999.05029 - 0.0001537 * Tc), e = 0.016708634 - Tc * (0.000042037 + 0.0000001267 * Tc);
        double C = Math.sin(M * RAD) * (1.914602 - Tc * (0.004817 + 0.000014 * Tc)) + Math.sin(2 * M * RAD) * (0.019993 - 0.000101 * Tc) + Math.sin(3 * M * RAD) * 0.000289;
        double om = 125.04 - 1934.136 * Tc, lam = L0 + C - 0.00569 - 0.00478 * Math.sin(om * RAD);
        double eps = 23 + (26 + (21.448 - Tc * (46.815 + Tc * (0.00059 - Tc * 0.001813))) / 60) / 60 + 0.00256 * Math.cos(om * RAD);
        double dec = Math.asin(Math.sin(eps * RAD) * Math.sin(lam * RAD)), y = Math.pow(Math.tan(eps * RAD / 2), 2);
        double eot = 4 / RAD * (y * Math.sin(2 * L0 * RAD) - 2 * e * Math.sin(M * RAD) + 4 * e * y * Math.sin(M * RAD) * Math.cos(2 * L0 * RAD) - 0.5 * y * y * Math.sin(4 * L0 * RAD) - 1.25 * e * e * Math.sin(2 * M * RAD));
        double ha = Math.acos(Math.cos(90.833 * RAD) / (Math.cos(lat * RAD) * Math.cos(dec)) - Math.tan(lat * RAD) * Math.tan(dec)) / RAD;
        double noon = 720 - 4 * lon - eot + 345;
        return new double[]{noon - 4 * ha, noon + 4 * ha};
    }

    public static final double KTM_LAT = 27.7172, KTM_LON = 85.324;

    /** Everything shown on the Panchang screen for one day. */
    public static final class Day {
        public double sunrise, sunset, tithiEnd, nakEnd, yogaEnd, rahuFrom, rahuTo, gulikaFrom, gulikaTo, yamaFrom, yamaTo, abhijitFrom, abhijitTo;
        public int nakshatra, yoga, moonRashi, sunRashi;
        public String[] karana;
    }

    /** weekday: 0 = Sunday. tithi from the data file (1..30). */
    public static Day day(long epochDay, int weekday, int tithi, double lat, double lon) {
        Day d = new Day();
        double[] st = sunTimes(epochDay, lat, lon);
        d.sunrise = st[0]; d.sunset = st[1];
        double sr = jdAt(epochDay, st[0]);
        double te = crossing(Astro::elong, (tithi * 12) % 360, sr - 0.2, sr + 1.6);
        d.tithiEnd = Double.isNaN(te) ? Double.NaN : minutesOf(epochDay, te);
        double ml = moonL(sr);
        d.nakshatra = (int) Math.floor(ml / (360 / 27.0));
        d.moonRashi = (int) Math.floor(ml / 30);
        d.sunRashi = (int) Math.floor(sunL(sr) / 30);
        double ne = crossing(Astro::moonL, ((d.nakshatra + 1) * 360 / 27.0) % 360, sr, sr + 1.6);
        d.nakEnd = Double.isNaN(ne) ? Double.NaN : minutesOf(epochDay, ne);
        d.yoga = (int) Math.floor(yogaL(sr) / (360 / 27.0));
        double ye = crossing(Astro::yogaL, ((d.yoga + 1) * 360 / 27.0) % 360, sr, sr + 1.6);
        d.yogaEnd = Double.isNaN(ye) ? Double.NaN : minutesOf(epochDay, ye);
        int k = (int) Math.floor(elong(sr) / 6);
        if (k == 0) d.karana = new String[]{"Kimstughna", "किंस्तुघ्न"};
        else if (k == 57) d.karana = new String[]{"Shakuni", "शकुनि"};
        else if (k == 58) d.karana = new String[]{"Chatushpada", "चतुष्पद"};
        else if (k == 59) d.karana = new String[]{"Naga", "नाग"};
        else d.karana = KARANA[(k - 1) % 7];
        double part = (st[1] - st[0]) / 8;
        int ri = new int[]{8, 2, 7, 5, 6, 4, 3}[weekday] - 1;
        int gi = new int[]{7, 6, 5, 4, 3, 2, 1}[weekday] - 1;
        int yi = new int[]{5, 4, 3, 2, 1, 7, 6}[weekday] - 1;
        d.rahuFrom = st[0] + ri * part; d.rahuTo = d.rahuFrom + part;
        d.gulikaFrom = st[0] + gi * part; d.gulikaTo = d.gulikaFrom + part;
        d.yamaFrom = st[0] + yi * part; d.yamaTo = d.yamaFrom + part;
        double mid = (st[0] + st[1]) / 2, ah = (st[1] - st[0]) / 30;
        d.abhijitFrom = mid - ah; d.abhijitTo = mid + ah;
        return d;
    }

    /** "06:52", with "(next day)" past midnight. */
    public static String hm(double minutes, boolean ne) {
        if (Double.isNaN(minutes)) return "—";
        int m = (int) Math.round(minutes);
        String suffix = m >= 1440 ? (ne ? " (भोलिपल्ट)" : " (next day)") : m < 0 ? (ne ? " (अघिल्लो दिन)" : " (day before)") : "";
        m = ((m % 1440) + 1440) % 1440;
        String s = String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60);
        return (ne ? Nepali.digits(s) : s) + suffix;
    }
}
