package np.com.santoshkumaradhikari.ganana;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Nepali digits, numbers in words (Nepali and English, lakh/crore system) and Nepali-style grouping. */
public final class Nepali {
    private Nepali() {}

    static final String DIG = "०१२३४५६७८९";

    public static String digits(Object o) {
        String s = String.valueOf(o);
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) b.append(c >= '0' && c <= '9' ? DIG.charAt(c - '0') : c);
        return b.toString();
    }

    /** Back to ASCII digits (so people can type Nepali digits in fields). */
    public static String ascii(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) { int i = DIG.indexOf(c); b.append(i >= 0 ? (char) ('0' + i) : c); }
        return b.toString();
    }

    static final String[] NE = {"शून्य", "एक", "दुई", "तीन", "चार", "पाँच", "छ", "सात", "आठ", "नौ", "दश",
            "एघार", "बाह्र", "तेह्र", "चौध", "पन्ध्र", "सोह्र", "सत्र", "अठार", "उन्नाइस", "बीस",
            "एक्काइस", "बाइस", "तेइस", "चौबीस", "पच्चीस", "छब्बीस", "सत्ताइस", "अठ्ठाइस", "उनन्तीस", "तीस",
            "एकतीस", "बत्तीस", "तेत्तीस", "चौंतीस", "पैंतीस", "छत्तीस", "सैंतीस", "अठतीस", "उनन्चालीस", "चालीस",
            "एकचालीस", "बयालीस", "त्रिचालीस", "चवालीस", "पैंतालीस", "छयालीस", "सतचालीस", "अठचालीस", "उनन्चास", "पचास",
            "एकाउन्न", "बाउन्न", "त्रिपन्न", "चउन्न", "पचपन्न", "छपन्न", "सन्ताउन्न", "अन्ठाउन्न", "उनन्साठी", "साठी",
            "एकसट्ठी", "बयसट्ठी", "त्रिसट्ठी", "चौंसट्ठी", "पैंसट्ठी", "छयसट्ठी", "सतसट्ठी", "अठसट्ठी", "उनन्सत्तरी", "सत्तरी",
            "एकहत्तर", "बहत्तर", "त्रिहत्तर", "चौहत्तर", "पचहत्तर", "छयहत्तर", "सतहत्तर", "अठहत्तर", "उनासी", "असी",
            "एकासी", "बयासी", "त्रियासी", "चौरासी", "पचासी", "छयासी", "सतासी", "अठासी", "उनान्नब्बे", "नब्बे",
            "एकानब्बे", "बयानब्बे", "त्रियानब्बे", "चौरानब्बे", "पन्चानब्बे", "छयानब्बे", "सन्तानब्बे", "अन्ठानब्बे", "उनान्सय"};

    static final String[] EN = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    static final String[] EN_TENS = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};

    static final long[] SCALE = {100_000_000_000L, 1_000_000_000L, 10_000_000L, 100_000L, 1000L, 100L};
    static final String[] SCALE_NE = {"खर्ब", "अर्ब", "करोड", "लाख", "हजार", "सय"};
    static final String[] SCALE_EN = {"kharab", "arab", "crore", "lakh", "thousand", "hundred"};

    static String en99(int n) { return n < 20 ? EN[n] : EN_TENS[n / 10] + (n % 10 != 0 ? "-" + EN[n % 10] : ""); }

    /** Whole number in Nepali words, e.g. 1,25,000 = "एक लाख पच्चीस हजार". Up to 99 kharab... */
    public static String wordsNe(long n) {
        if (n == 0) return NE[0];
        if (n < 0) return "ऋण " + wordsNe(-n);
        StringBuilder b = new StringBuilder();
        long top = n / (100L * SCALE[0]);
        if (top > 0) { b.append(wordsNe(top)).append(" नील "); n %= 100L * SCALE[0]; }
        for (int i = 0; i < SCALE.length; i++) {
            long q = n / SCALE[i];
            if (q > 0) { b.append(NE[(int) q]).append(' ').append(SCALE_NE[i]).append(' '); n %= SCALE[i]; }
        }
        if (n > 0) b.append(NE[(int) n]);
        return b.toString().trim();
    }

    public static String wordsEn(long n) {
        if (n == 0) return EN[0];
        if (n < 0) return "minus " + wordsEn(-n);
        StringBuilder b = new StringBuilder();
        long top = n / (100L * SCALE[0]);
        if (top > 0) { b.append(wordsEn(top)).append(" neel "); n %= 100L * SCALE[0]; }
        for (int i = 0; i < SCALE.length; i++) {
            long q = n / SCALE[i];
            if (q > 0) { b.append(en99((int) q)).append(' ').append(SCALE_EN[i]).append(' '); n %= SCALE[i]; }
        }
        if (n > 0) { if (b.length() > 0) b.append("and "); b.append(en99((int) n)); }
        return b.toString().trim();
    }

    /** Rupees and paisa in words, for cheques: "Rs. one lakh twenty-five thousand and fifty paisa only". */
    public static String rupeesNe(BigDecimal amt) {
        amt = amt.setScale(2, RoundingMode.HALF_UP);
        long r = amt.longValue();
        int p = amt.subtract(BigDecimal.valueOf(r)).movePointRight(2).intValue();
        String s = "रुपैयाँ " + wordsNe(r);
        if (p > 0) s += " र " + NE[p] + " पैसा";
        return s + " मात्र";
    }

    public static String rupeesEn(BigDecimal amt) {
        amt = amt.setScale(2, RoundingMode.HALF_UP);
        long r = amt.longValue();
        int p = amt.subtract(BigDecimal.valueOf(r)).movePointRight(2).intValue();
        String s = "Rupees " + wordsEn(r);
        if (p > 0) s += " and " + en99(p) + " paisa";
        s += " only";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** 12,34,567.89 (Nepali grouping: last three digits, then pairs). */
    public static String group(double v, int decimals) {
        boolean neg = v < 0;
        BigDecimal bd = BigDecimal.valueOf(Math.abs(v)).setScale(decimals, RoundingMode.HALF_UP);
        String s = bd.toPlainString();
        String ip = s, fp = "";
        int dot = s.indexOf('.');
        if (dot >= 0) { ip = s.substring(0, dot); fp = s.substring(dot); }
        StringBuilder b = new StringBuilder();
        int len = ip.length();
        if (len <= 3) b.append(ip);
        else {
            String head = ip.substring(0, len - 3), tail = ip.substring(len - 3);
            int h = head.length();
            for (int i = 0; i < h; i++) { b.append(head.charAt(i)); int left = h - i - 1; if (left > 0 && left % 2 == 0) b.append(','); }
            b.append(',').append(tail);
        }
        return (neg ? "-" : "") + b + fp;
    }

    public static String rs(double v) { return "Rs " + group(v, 2); }
}
