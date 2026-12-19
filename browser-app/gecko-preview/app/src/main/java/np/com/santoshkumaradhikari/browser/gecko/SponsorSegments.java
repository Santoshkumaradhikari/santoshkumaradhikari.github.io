// Copied from browser-app/src/.../SponsorSegments.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

/** Optional YouTube VOD lookup. Only numeric ranges for the matching ID leave this class.
 * Data from https://sponsor.ajay.app/ under CC BY-NC-SA 4.0. */
final class SponsorSegments {
    static String video(String address) {
        if (address == null) return null;
        try {
            URI u = URI.create(address);
            String host = u.getHost();
            if (!"https".equals(u.getScheme()) || u.getRawUserInfo()!=null ||
                (u.getPort()!=-1 && u.getPort()!=443) || !"/watch".equals(u.getRawPath()) ||
                !("m.youtube.com".equals(host) || "www.youtube.com".equals(host) || "youtube.com".equals(host))
                || u.getRawQuery()==null) return null;
            String id = null;
            for (String pair : u.getRawQuery().split("&")) {
                if (!pair.startsWith("v=")) continue;
                if (id!=null || !pair.substring(2).matches("[A-Za-z0-9_-]{11}")) return null;
                id = pair.substring(2);
            }
            return id;
        } catch (IllegalArgumentException bad) { return null; }
    }

    static String prefix(String id) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(id.getBytes("UTF-8"));
        return String.format(java.util.Locale.ROOT,"%02x%02x",hash[0]&255,hash[1]&255);
    }

    static final String[] KEYS = {"sponsor", "intro", "outro", "interaction", "selfpromo",
            "music_offtopic", "preview", "poi_highlight", "filler"};
    private static final String[] LABELS = {"Paid sponsor", "Intro / intermission", "Endcards / credits",
            "Subscribe reminders", "Self-promotion", "Non-music section", "Preview / recap",
            "Highlight / bookmark", "Off-topic filler"};
    private static final String[] MODES = {"Off", "Mark only", "Auto-skip"};

    static int[] modes(SharedPreferences prefs) {
        int[] selected = new int[KEYS.length];
        for (int i=0;i<KEYS.length;i++)
            selected[i] = Math.max(0, Math.min(i==7 ? 1 : 2, prefs.getInt("sb_mode_"+KEYS[i], i==0 ? 2 : 0)));
        return selected;
    }

    static int minimum(SharedPreferences prefs) {
        return Math.max(1, Math.min(20, prefs.getInt("sb_minimum_half_seconds", 2)));
    }

    static void settings(Activity a, SharedPreferences prefs, Runnable refresh) {
        int[] selected = modes(prefs);
        int minimum = minimum(prefs);
        String[] items = new String[KEYS.length+2];
        for (int i=0;i<KEYS.length;i++) items[i]=LABELS[i]+" · "+MODES[selected[i]];
        items[KEYS.length] = "Ignore segments shorter than "+(minimum/2.0)+" s";
        items[KEYS.length+1] = "SponsorBlock service status";
        new AlertDialog.Builder(a).setTitle("SponsorBlock categories")
                .setItems(items, (dialog, index) -> {
                    if (index==KEYS.length+1) {
                        // User taps a fixed, public service-status link; no browsing data is attached.
                        try {
                            a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://status.sponsor.ajay.app/")));
                        } catch (RuntimeException unavailable) {
                            android.widget.Toast.makeText(a, "Open status.sponsor.ajay.app in a browser", android.widget.Toast.LENGTH_SHORT).show();
                        }
                        return;
                    }
                    if (index==KEYS.length) {
                        String[] times = new String[20];
                        for(int i=0;i<times.length;i++) times[i]=((i+1)/2.0)+" s";
                        new AlertDialog.Builder(a).setTitle("Ignore short segments")
                                .setSingleChoiceItems(times, minimum-1, (d,i) -> {
                                    prefs.edit().putInt("sb_minimum_half_seconds", i+1).apply();
                                    d.dismiss();refresh.run();
                                }).setNegativeButton("Cancel", null).show();
                    } else {
                        String[] labels = index==7 ? new String[]{"Off","Mark only"} : MODES;
                        new AlertDialog.Builder(a).setTitle(LABELS[index])
                                .setSingleChoiceItems(labels, selected[index], (d,i) -> {
                                    prefs.edit().putInt("sb_mode_"+KEYS[index], i).apply();
                                    d.dismiss();refresh.run();
                                }).setNegativeButton("Cancel", null).show();
                    }
                }).setNegativeButton("Close", null).show();
    }

    static String parse(String id, String data, int[] selected, double minimum) throws Exception {
        JSONArray records = new JSONArray(data), ranges = new JSONArray();
        for (int i=0; i<records.length(); i++) {
            JSONObject row = records.optJSONObject(i);
            if (row==null || !id.equals(row.optString("videoID"))) continue;
            JSONArray list = row.optJSONArray("segments");
            if (list==null) break;
            for (int j=0; j<list.length() && ranges.length()<60; j++) {
                JSONObject s = list.optJSONObject(j);
                if (s==null) continue;
                String key=s.optString("category");
                int category=java.util.Arrays.asList(KEYS).indexOf(key);
                if (category<0 || selected[category]==0) continue;
                boolean point=category==7;
                if (!(point ? "poi" : "skip").equals(s.optString("actionType"))) continue;
                JSONArray pair = s.optJSONArray("segment");
                if (pair==null || pair.length()!=2) continue;
                double a=pair.optDouble(0), b=pair.optDouble(1), duration=s.optDouble("videoDuration");
                if (!(a>=0 && duration>0 && duration<=86400 && b<=duration+1 && b>=a)) continue;
                if (point ? b!=a : !(b-a>=minimum && b-a<=600 && b-a<duration*.8)) continue;
                ranges.put(new JSONArray().put(a).put(b).put(duration).put(category).put(!point && selected[category]==2));
            }
            break;
        }
        return ranges.toString();
    }

    static String fetch(String id, int[] selected, double minimum) {
        if (id==null || !id.matches("[A-Za-z0-9_-]{11}")) return "[]";
        HttpsURLConnection c = null;
        try {
            JSONArray categories=new JSONArray();
            for(int i=0;i<KEYS.length;i++) if(selected[i]>0) categories.put(KEYS[i]);
            if(categories.length()==0) return "[]";
            String query=URLEncoder.encode(categories.toString(), "UTF-8");
            URL endpoint = new URL("https://sponsor.ajay.app/api/skipSegments/"+prefix(id)
                    +"?categories="+query+"&actionTypes=%5B%22skip%22%2C%22poi%22%5D");
            c = (HttpsURLConnection)endpoint.openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(6000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent","NepalBrowser/"+GeckoBrowserActivity.VERSION);
            if (c.getResponseCode()!=200) return "[]";
            try (InputStream in=c.getInputStream(); ByteArrayOutputStream bytes=new ByteArrayOutputStream()) {
                byte[] buffer=new byte[8192];
                for(int n;(n=in.read(buffer))!=-1;) {
                    if (bytes.size()+n>512*1024) return "[]";
                    bytes.write(buffer,0,n);
                }
                return parse(id, bytes.toString("UTF-8"), selected, minimum);
            }
        } catch (Exception unavailable) { return "[]"; }
        finally { if (c!=null) c.disconnect(); }
    }
}
