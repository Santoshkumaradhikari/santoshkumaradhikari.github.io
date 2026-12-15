package np.com.santoshkumaradhikari.battery;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONArray;
import org.json.JSONObject;

/** CSV (47), PDF (46), encrypted backup / restore (48) and file-based multi-phone sync (49). */
public final class Exporter {
    static final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
    static final String[] SESSION_COLS = {"kind", "start_ts", "end_ts", "start_level", "end_level", "plug", "charger", "mah",
            "cap_coulomb", "cap_counter", "span", "avg_power_mw", "peak_power_mw", "peak_temp", "avg_temp", "avg_current",
            "screen_on_ms", "screen_off_ms", "deep_sleep_ms", "score", "wear", "coverage"};

    // ---------- CSV ----------
    public static void csv(Context c, Uri uri) throws Exception {
        try (OutputStream os = c.getContentResolver().openOutputStream(uri, "wt"); Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            w.write("# Sessions\nkind,start,end,start_%,end_%,source,charger,mAh,capacity_coulomb_mAh,capacity_counter_mAh,span_%,avg_W,peak_W,peak_C,avg_C,avg_mA,screen_on_min,screen_off_min,deep_sleep_min,score,wear_%\n");
            for (Db.Session s : Db.get(c).sessions(null, 0)) {
                w.write(s.kind + "," + DF.format(new Date(s.startTs)) + "," + DF.format(new Date(s.endTs)) + "," + s.startLevel + "," + s.endLevel + ","
                        + BatteryReader.plugName(s.plug) + "," + q(s.charger) + "," + Stats.f1(s.mah) + "," + n(s.capCoulomb) + "," + n(s.capCounter) + ","
                        + s.span + "," + Stats.f2(s.avgPowerMw / 1000) + "," + Stats.f2(s.peakPowerMw / 1000) + "," + Stats.f1(s.peakTemp) + "," + Stats.f1(s.avgTemp) + ","
                        + Stats.f0(s.avgCurrent) + "," + s.screenOnMs / 60000 + "," + s.screenOffMs / 60000 + "," + (s.deepSleepMs < 0 ? "" : s.deepSleepMs / 60000) + ","
                        + (s.charge() ? s.score : "") + "," + n(s.wear) + "\n");
            }
            w.write("\n# Samples (last 35 days)\ntime,level_%,current_mA,voltage_mV,temp_C,plugged,status,screen_on,charge_counter_uAh\n");
            for (Db.Sample s : Db.get(c).samples(0, Long.MAX_VALUE)) {
                w.write(DF.format(new Date(s.ts)) + "," + s.level + "," + n(s.ma) + "," + n(s.mv) + "," + n(s.temp) + "," + s.plugged + "," + s.status + ","
                        + (s.screen ? 1 : 0) + "," + (s.counterUah == BatteryReader.NONE ? "" : s.counterUah) + "\n");
            }
        }
    }
    static String n(double v) { return Double.isNaN(v) ? "" : Stats.f1(v); }
    static String q(String s) { return s == null ? "" : "\"" + s.replace("\"", "\"\"") + "\""; }

    // ---------- PDF ----------
    public static void pdf(Context c, Uri uri) throws Exception {
        PdfDocument doc = new PdfDocument();
        Paint h1 = new Paint(Paint.ANTI_ALIAS_FLAG); h1.setTextSize(18); h1.setTypeface(Typeface.DEFAULT_BOLD);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG); t.setTextSize(10);
        Paint b = new Paint(t); b.setTypeface(Typeface.DEFAULT_BOLD);
        int pageNo = 1;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNo).create());
        android.graphics.Canvas cv = page.getCanvas();
        float y = 50;
        BatteryReader.Snap s = Widgets.snap(c);
        Stats.Health h = Stats.health(c, s);
        Prefs p = new Prefs(c);
        cv.drawText("Battery report · " + p.deviceName(), 40, y, h1); y += 20;
        cv.drawText("Generated " + DF.format(new Date()) + " by Nepal Battery Monitor", 40, y, t); y += 26;
        String[] lines = {
                "Measured capacity: " + Stats.f0(h.cap.capacityMah) + " mAh  [" + h.cap.confidence + "]  " + h.cap.why,
                "Design capacity: " + (h.design > 0 ? h.design + " mAh (" + (h.designFromSystem ? "system profile" : "entered by user") + ")" : "unknown"),
                "Health: " + Stats.f0(h.healthPct) + " %" + (h.sohPct > 0 ? "   Android's own health: " + h.sohPct + " %" : ""),
                "Cycles: " + Stats.f1(h.cycles) + (h.cyclesFromSystem ? " (reported by Android)" : " (counted by this app since install)"),
                "Health score: " + (h.score < 0 ? "—" : h.score + "/100") + "   Time above 40 °C (30 days): " + (Double.isNaN(h.hotFraction) ? "—" : Stats.f1(h.hotFraction * 100) + " %"),
                "Now: " + s.level + " %, " + Stats.f0(s.currentMa) + " mA, " + Stats.f0(s.voltageMv) + " mV, " + Stats.f1(s.tempC) + " °C, " + BatteryReader.healthName(s.health),
        };
        for (String l : lines) { y = wrap(cv, l, 40, y, 515, t); y += 4; }
        y += 14;
        cv.drawText("Sessions (latest first)", 40, y, b); y += 16;
        String hdr = String.format(Locale.US, "%-16s %-9s %-11s %7s %8s %7s %6s %5s", "Start", "Kind", "Levels", "mAh", "Cap mAh", "Avg W", "Max°C", "Score");
        Paint mono = new Paint(t); mono.setTypeface(Typeface.MONOSPACE); mono.setTextSize(9);
        cv.drawText(hdr, 40, y, mono); y += 13;
        List<Db.Session> ss = Db.get(c).sessions(null, 0);
        for (int i = ss.size() - 1; i >= 0; i--) {
            Db.Session x = ss.get(i);
            if (y > 800) {
                doc.finishPage(page); pageNo++;
                page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNo).create());
                cv = page.getCanvas(); y = 50;
            }
            cv.drawText(String.format(Locale.US, "%-16s %-9s %-11s %7s %8s %7s %6s %5s", DF.format(new Date(x.startTs)), x.kind,
                    x.startLevel + "→" + x.endLevel + "%", Stats.f0(x.mah), Stats.f0(Double.isNaN(x.capCoulomb) ? x.capCounter : x.capCoulomb),
                    Stats.f1(x.avgPowerMw / 1000), Stats.f1(x.peakTemp), x.charge() ? "" + x.score : ""), 40, y, mono);
            y += 12;
        }
        doc.finishPage(page);
        try (OutputStream os = c.getContentResolver().openOutputStream(uri, "wt")) { doc.writeTo(os); }
        doc.close();
    }

    static float wrap(android.graphics.Canvas cv, String text, float x, float y, float width, Paint p) {
        StringBuilder line = new StringBuilder();
        for (String w : text.split(" ")) {
            if (p.measureText(line + w) > width && line.length() > 0) { cv.drawText(line.toString(), x, y, p); y += 13; line.setLength(0); }
            line.append(w).append(' ');
        }
        if (line.length() > 0) { cv.drawText(line.toString(), x, y, p); y += 13; }
        return y;
    }

    // ---------- encrypted backup ----------
    static final byte[] MAGIC = "NBMB1".getBytes(StandardCharsets.US_ASCII);
    static final int ITER = 210_000;

    public static void backup(Context c, Uri uri, char[] password) throws Exception {
        Prefs p = new Prefs(c);
        JSONObject root = new JSONObject();
        root.put("device_id", p.deviceId()); root.put("device_name", p.deviceName()); root.put("created", System.currentTimeMillis());
        JSONArray ss = new JSONArray();
        SQLiteDatabase d = Db.get(c).getReadableDatabase();
        try (Cursor cu = d.rawQuery("SELECT " + String.join(",", SESSION_COLS) + " FROM sessions WHERE device IS NULL", null)) {
            while (cu.moveToNext()) {
                JSONObject o = new JSONObject();
                for (int i = 0; i < SESSION_COLS.length; i++) if (!cu.isNull(i)) o.put(SESSION_COLS[i], cu.getString(i));
                ss.put(o);
            }
        }
        root.put("sessions", ss);
        JSONArray sm = new JSONArray();
        for (Db.Sample s : Db.get(c).samples(System.currentTimeMillis() - 7 * Stats.DAY, Long.MAX_VALUE)) {
            sm.put(new JSONArray().put(s.ts).put(s.level).put(Double.isNaN(s.ma) ? JSONObject.NULL : s.ma).put(Double.isNaN(s.mv) ? JSONObject.NULL : s.mv)
                    .put(Double.isNaN(s.temp) ? JSONObject.NULL : s.temp).put(s.plugged).put(s.status).put(s.screen ? 1 : 0)
                    .put(s.counterUah == BatteryReader.NONE ? JSONObject.NULL : s.counterUah));
        }
        root.put("samples", sm);
        JSONObject pr = new JSONObject();
        for (Map.Entry<String, ?> e : p.p.getAll().entrySet()) {
            Object v = e.getValue();
            pr.put(e.getKey(), new JSONArray().put(v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : "s").put(String.valueOf(v)));
        }
        root.put("prefs", pr);

        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(raw)) { gz.write(root.toString().getBytes(StandardCharsets.UTF_8)); }
        byte[] salt = new byte[16], iv = new byte[12];
        SecureRandom r = new SecureRandom(); r.nextBytes(salt); r.nextBytes(iv);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.ENCRYPT_MODE, key(password, salt), new GCMParameterSpec(128, iv));
        ci.updateAAD(MAGIC);
        byte[] enc = ci.doFinal(raw.toByteArray());
        try (OutputStream os = c.getContentResolver().openOutputStream(uri, "wt")) {
            os.write(MAGIC); os.write(salt); os.write(iv); os.write(enc);
        }
    }

    static SecretKeySpec key(char[] pw, byte[] salt) throws Exception {
        SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] k = f.generateSecret(new PBEKeySpec(pw, salt, ITER, 256)).getEncoded();
        return new SecretKeySpec(k, "AES");
    }

    /** Returns a message for the user. Same phone → restore; another phone → add its history as a separate device. */
    public static String restore(Context c, Uri uri, char[] password) throws Exception { return restore(c, uri, password, false); }

    /** peerOnly: used by cloud sync — never restores over this phone, only adds other phones' history. */
    public static String restore(Context c, Uri uri, char[] password, boolean peerOnly) throws Exception {
        byte[] all;
        try (InputStream is = c.getContentResolver().openInputStream(uri)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            all = bo.toByteArray();
        }
        if (all.length < 33 || !new String(all, 0, 5, StandardCharsets.US_ASCII).equals("NBMB1")) return "Not a Battery Monitor backup file.";
        byte[] salt = java.util.Arrays.copyOfRange(all, 5, 21), iv = java.util.Arrays.copyOfRange(all, 21, 33);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.DECRYPT_MODE, key(password, salt), new GCMParameterSpec(128, iv));
        ci.updateAAD(MAGIC);
        byte[] plain;
        try { plain = ci.doFinal(all, 33, all.length - 33); }
        catch (javax.crypto.AEADBadTagException e) { return "Wrong password (or the file was changed)."; }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(plain))) { byte[] buf = new byte[8192]; int n; while ((n = gz.read(buf)) > 0) bo.write(buf, 0, n); }
        JSONObject root = new JSONObject(bo.toString("UTF-8"));
        Prefs p = new Prefs(c);
        boolean same = p.deviceId().equals(root.optString("device_id"));
        if (same && peerOnly) return "This is this phone's own sync file — skipped.";
        String tag = same ? null : root.optString("device_name", "Other phone") + " · " + root.optString("device_id").substring(0, 8);
        SQLiteDatabase d = Db.get(c).getWritableDatabase();
        d.beginTransaction();
        try {
            if (same) d.delete("sessions", "device IS NULL", null); else d.delete("sessions", "device=?", new String[]{tag});
            JSONArray ss = root.getJSONArray("sessions");
            for (int i = 0; i < ss.length(); i++) {
                JSONObject o = ss.getJSONObject(i); ContentValues v = new ContentValues();
                for (String k : SESSION_COLS) if (o.has(k)) v.put(k, o.getString(k));
                if (tag != null) v.put("device", tag);
                d.insert("sessions", null, v);
            }
            if (same) {
                JSONArray sm = root.getJSONArray("samples");
                long from = sm.length() > 0 ? sm.getJSONArray(0).getLong(0) : 0;
                d.delete("samples", "ts>=?", new String[]{"" + from});
                for (int i = 0; i < sm.length(); i++) {
                    JSONArray a = sm.getJSONArray(i); ContentValues v = new ContentValues();
                    v.put("ts", a.getLong(0)); v.put("level", a.getInt(1));
                    if (!a.isNull(2)) v.put("current_ma", a.getDouble(2)); if (!a.isNull(3)) v.put("voltage_mv", a.getDouble(3));
                    if (!a.isNull(4)) v.put("temp_c", a.getDouble(4)); v.put("plugged", a.getInt(5)); v.put("status", a.getInt(6));
                    v.put("screen", a.getInt(7)); if (!a.isNull(8)) v.put("counter_uah", a.getLong(8));
                    v.put("elapsed", 0); v.put("uptime", 0);
                    d.insert("samples", null, v);
                }
            }
            d.setTransactionSuccessful();
        } finally { d.endTransaction(); Stats.sessionsVersion++; }
        if (same) {
            JSONObject pr = root.getJSONObject("prefs");
            java.util.Iterator<String> it = pr.keys();
            while (it.hasNext()) {
                String k = it.next(); JSONArray a = pr.getJSONArray(k); String ty = a.getString(0), v = a.getString(1);
                if (k.equals(Prefs.METER)) continue; // the running session belongs to now, not the backup
                switch (ty) {
                    case "b": p.put(k, Boolean.parseBoolean(v)); break;
                    case "i": p.put(k, Integer.parseInt(v)); break;
                    case "l": p.put(k, Long.parseLong(v)); break;
                    case "f": p.put(k, Float.parseFloat(v)); break;
                    default: p.put(k, v);
                }
            }
            return "Restored " + root.getJSONArray("sessions").length() + " sessions and settings.";
        }
        return "Added " + root.getJSONArray("sessions").length() + " sessions from \"" + tag + "\". See History → Other phones.";
    }
}
