package np.com.santoshkumaradhikari.radio;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Small daily files from the website, kept on the phone for the morning notification:
 *  - patro/forex.json: Nepal Rastra Bank's exchange rates, refreshed every morning by the website;
 *  - patro/sait.json: wedding and bratabandha dates from the official NPNS list (checked by hand).
 * If the phone is offline, the last saved copy is used (and the rates' date is shown).
 */
public final class DailyData {
    static final String BASE = "https://santoshkumaradhikari.com.np/patro/";
    static final String[] MAIN = {"USD", "EUR", "GBP", "AUD"};
    static final String[] MORE = {"QAR", "SAR", "AED", "MYR", "KRW", "JPY", "INR"};

    static SharedPreferences prefs(Context c) { return Patro.prefs(c); }

    /** Downloads both files (a few seconds at most). Safe to call from any background thread. */
    public static void refresh(Context c) {
        save(c, "fx_json", get(BASE + "forex.json"));
        save(c, "sait_json", get(BASE + "sait.json"));
    }

    static void save(Context c, String key, String body) {
        if (body == null || body.length() < 10 || body.charAt(0) != '{') return;
        prefs(c).edit().putString(key, body).putLong(key + "_at", System.currentTimeMillis()).apply();
    }

    static String get(String url) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(4000);
            con.setReadTimeout(4000);
            con.setUseCaches(false);
            con.setRequestProperty("User-Agent", "RadioPatro/" + MainActivity.VERSION);
            if (con.getResponseCode() != 200) return null;
            InputStream in = con.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int r, total = 0;
            try { while ((r = in.read(b)) > 0 && total < 500000) { bo.write(b, 0, r); total += r; } } finally { in.close(); }
            return new String(bo.toByteArray(), "UTF-8");
        } catch (Throwable e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    static String money(double v) {
        String s = String.valueOf(Math.round(v * 100) / 100.0);
        int dot = s.indexOf('.');
        if (dot < 0) return s + ".00";
        return s.length() - dot == 2 ? s + "0" : s;
    }

    /** "विनिमय दर (नेपाल राष्ट्र बैंक, 2026-12-10, खरिद): USD 147.76 · EUR 160.59 …" or null. */
    public static String forexText(Context c) {
        String js = prefs(c).getString("fx_json", null);
        return js == null ? null : forexFrom(js);
    }

    /** Pure part of forexText(), testable off the phone. */
    public static String forexFrom(String js) {
        try {
            org.json.JSONObject o = new org.json.JSONObject(js);
            org.json.JSONArray rs = o.optJSONArray("rates");
            if (rs == null) return null;
            StringBuilder a = new StringBuilder(), b = new StringBuilder();
            for (String[] group : new String[][]{MAIN, MORE}) {
                StringBuilder sb = group == MAIN ? a : b;
                for (String iso : group) {
                    for (int i = 0; i < rs.length(); i++) {
                        org.json.JSONObject r = rs.optJSONObject(i);
                        if (r == null || !iso.equals(r.optString("iso3", ""))) continue;
                        int unit = r.optInt("unit", 1);
                        if (sb.length() > 0) sb.append(" · ");
                        sb.append(iso).append(unit != 1 ? "(" + unit + ")" : "").append(" ").append(money(r.optDouble("buy", 0)));
                    }
                }
            }
            if (a.length() == 0) return null;
            return "विनिमय दर (राष्ट्र बैंक, " + o.optString("date", "") + ", खरिद): " + a + (b.length() > 0 ? "\n" + b : "");
        } catch (Throwable e) { return null; }
    }

    /** Saait on day n from the official NPNS list, e.g. "विवाहको साइत", plus Dashain saait times. */
    public static List<String> sait(Context c, Patro p, int n) {
        String js = prefs(c).getString("sait_json", null);
        if (js == null || !p.inRange(n)) return new ArrayList<String>();
        return saitFrom(js, p.bs(n));
    }

    /** Pure part of sait(): bs = {year, month, day}. Kept separate so it can be tested off the phone. */
    public static List<String> saitFrom(String js, int[] bs) {
        List<String> out = new ArrayList<String>();
        try {
            org.json.JSONObject years = new org.json.JSONObject(js).optJSONObject("years");
            org.json.JSONObject y = years == null ? null : years.optJSONObject(String.valueOf(bs[0]));
            if (y == null) return out;
            String[][] kinds = {{"bibaha", "विवाहको साइत"}, {"bratabandha", "व्रतबन्धको साइत"},
                {"pasni", "पास्नीको साइत"}, {"nwagi", "न्वागीको साइत"}, {"grihapravesh", "गृह प्रवेशको साइत"},
                {"jag", "जग राख्ने साइत"}, {"muthi", "मुठी लिने साइत"}, {"dokan", "दोकान खोल्ने साइत"}};
            for (String[] k : kinds) {
                org.json.JSONArray a = y.optJSONArray(k[0]);
                if (a == null) continue;
                for (int i = 0; i < a.length(); i++) {
                    org.json.JSONArray d = a.optJSONArray(i);
                    if (d != null && d.optInt(0, 0) == bs[1] && d.optInt(1, 0) == bs[2]) { out.add(k[1]); break; }
                }
            }
            org.json.JSONArray dash = y.optJSONArray("dashain");
            if (dash != null) for (int i = 0; i < dash.length(); i++) {
                org.json.JSONObject o = dash.optJSONObject(i);
                if (o == null || o.optInt("m", 0) != bs[1] || o.optInt("d", 0) != bs[2]) continue;
                String t = o.optString("time_ne", "");
                out.add(o.optString("ne", "") + (t.length() > 0 ? " · " + t : ""));
            }
        } catch (Throwable ignored) { }
        return out;
    }
}
