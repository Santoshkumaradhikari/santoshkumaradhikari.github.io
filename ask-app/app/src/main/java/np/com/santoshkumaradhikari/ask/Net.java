package np.com.santoshkumaradhikari.ask;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** Small blocking HTTPS helper. Call it from a background thread. */
final class Net {
    static final String AGENT = "NepalAsk/" + BuildConfig.VERSION_NAME + " (Android; https://santoshkumaradhikari.com.np/ask/)";

    private static volatile SharedPreferences policy;
    private static final Set<HttpURLConnection> active = new HashSet<>();
    static void configure(Context c){policy=c.getApplicationContext().getSharedPreferences("ask", Context.MODE_PRIVATE);}
    static boolean allowed(){SharedPreferences p=policy;return p!=null&&!p.getBoolean("offlineOnly",false);}
    static void requireOnline() throws IOException {if(!allowed())throw new IOException("Offline only: network request blocked.");}
    static void cancelAll(){ synchronized(active){for(HttpURLConnection c:active)c.disconnect();active.clear();} }
    static boolean https(String url){
        try { java.net.URI u=new java.net.URI(url); return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&!u.getHost().isEmpty()&&u.getUserInfo()==null; }
        catch(Exception e){return false;}
    }
    static final class Reply {
        final int code; final String body;
        Reply(int code, String body) { this.code = code; this.body = body; }
        boolean ok() { return code >= 200 && code < 300; }
    }

    static Reply get(String url, Map<String, String> headers) throws Exception { return send("GET", url, headers, null); }

    static Reply postJson(String url, Map<String, String> headers, String json) throws Exception { return send("POST", url, headers, json); }

    private static Reply send(String method, String url, Map<String, String> headers, String body) throws Exception {
        requireOnline();
        if(!https(url))throw new IOException("Only valid HTTPS addresses without embedded credentials are allowed.");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        synchronized(active){requireOnline();active.add(c);}
        try {
            c.setInstanceFollowRedirects(false); // never forward credentials or queries to an unexpected destination
            c.setRequestMethod(method);
            c.setConnectTimeout(15000);
            c.setReadTimeout(90000);
            c.setRequestProperty("User-Agent", AGENT);
            c.setRequestProperty("Accept", "application/json");
            if (headers != null) for (Map.Entry<String, String> h : headers.entrySet()) c.setRequestProperty(h.getKey(), h.getValue());
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] data=body.getBytes(StandardCharsets.UTF_8);
                if(data.length>1024*1024)throw new IOException("Request exceeds size limit.");
                requireOnline();
                try (OutputStream o = c.getOutputStream()) {requireOnline();o.write(data);}
            }
            requireOnline();
            int code = c.getResponseCode();
            requireOnline();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String reply = in == null ? "" : readLimited(in,4*1024*1024,true);
            requireOnline();
            return new Reply(code,reply);
        } finally { synchronized(active){active.remove(c);} c.disconnect(); }
    }

    static String read(InputStream in) throws Exception {
        return readLimited(in,32*1024*1024,false);
    }
    static String readLimited(InputStream in,int limit,boolean network)throws Exception{
        try (InputStream i = in) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384]; int n;
            while ((n = i.read(b)) != -1) {
                if(network)requireOnline();
                if(n>limit-o.size())throw new IOException("Response exceeds size limit.");
                o.write(b,0,n);
            }
            return o.toString(StandardCharsets.UTF_8.name());
        }
    }

    static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (Exception e) { return s; }
    }
}
