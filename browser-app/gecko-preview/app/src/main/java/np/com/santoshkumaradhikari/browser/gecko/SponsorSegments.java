// Copied from browser-app/src/.../SponsorSegments.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.net.URL;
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

    static String parse(String id, String data) throws Exception {
        JSONArray records = new JSONArray(data), ranges = new JSONArray();
        for (int i=0; i<records.length(); i++) {
            JSONObject row = records.optJSONObject(i);
            if (row==null || !id.equals(row.optString("videoID"))) continue;
            JSONArray list = row.optJSONArray("segments");
            if (list==null) break;
            for (int j=0; j<list.length() && ranges.length()<60; j++) {
                JSONObject s = list.optJSONObject(j);
                if (s==null || !"skip".equals(s.optString("actionType")) ||
                    !"sponsor".equals(s.optString("category"))) continue;
                JSONArray pair = s.optJSONArray("segment");
                if (pair==null || pair.length()!=2) continue;
                double a=pair.optDouble(0), b=pair.optDouble(1), duration=s.optDouble("videoDuration");
                if (!(a>=0 && b-a>=1 && b-a<=600 && b<=duration+1 && duration<=86400 && b-a<duration*.8)) continue;
                ranges.put(new JSONArray().put(a).put(b).put(duration));
            }
            break;
        }
        return ranges.toString();
    }

    static String fetch(String id) {
        HttpsURLConnection c = null;
        try {
            URL endpoint = new URL("https://sponsor.ajay.app/api/skipSegments/"+prefix(id)+"?category=sponsor");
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
                return parse(id, bytes.toString("UTF-8"));
            }
        } catch (Exception unavailable) { return "[]"; }
        finally { if (c!=null) c.disconnect(); }
    }
}
