package np.com.santoshkumaradhikari.canon;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.zip.ZipFile;

/** Test only: answers a computer's browser exactly as Site answers the web view, reading the book out of a built APK.
    Usage: SiteServer APK DOWNLOAD_FOLDER ORIGIN PORT */
public class SiteServer {
    public static void main(final String[] a) throws Exception {
        final ZipFile apk = new ZipFile(a[0]);
        File dir = new File(a[1]); dir.mkdirs();
        final Site site = new Site(new Site.Bundle() {
            public InputStream open(String p) throws IOException {
                java.util.zip.ZipEntry e = apk.getEntry("assets/" + p);
                if (e == null) throw new FileNotFoundException(p);
                return apk.getInputStream(e);
            }
        }, dir, a[2], "1");
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[3])), 0);
        s.setExecutor(Executors.newFixedThreadPool(8));
        s.createContext("/", new HttpHandler() {
            public void handle(HttpExchange x) throws IOException {
                String p = x.getRequestURI().getPath();
                if (p.equals("/__missing")) { send(x, 200, "text/plain", new ByteArrayInputStream(site.missing(new String(x.getRequestBody().readAllBytes(), "UTF-8")).getBytes("UTF-8"))); return; }
                Site.Answer r = site.answer(p, x.getRequestURI().getRawQuery());
                if (r == null) send(x, 404, "text/plain", new ByteArrayInputStream(new byte[0])); else send(x, 200, r.type + "; charset=utf-8", r.body);
            }
        });
        s.start();
        System.out.println("ready");
    }
    static void send(HttpExchange x, int code, String type, InputStream in) throws IOException {
        byte[] b = in.readAllBytes(); in.close();
        x.getResponseHeaders().set("Content-Type", type);
        x.sendResponseHeaders(code, b.length == 0 ? -1 : b.length);
        if (b.length > 0) x.getResponseBody().write(b);
        x.close();
    }
}
