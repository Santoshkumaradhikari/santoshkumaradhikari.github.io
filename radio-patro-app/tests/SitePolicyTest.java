package np.com.santoshkumaradhikari.radio;
import java.nio.file.*;
public class SitePolicyTest {
    static int n;
    static void ok(boolean v, String why) { n++; if (!v) throw new AssertionError(why); }
    public static void main(String[] a) throws Exception {
        String h = "santoshkumaradhikari.com.np";
        ok(SitePolicy.own("https://" + h + "/app/#radio"), "own page");
        for (String bad : new String[]{"http://" + h + "/", "https://evil" + h + "/", "https://" + h + ".evil.example/", "https://x@" + h + "/",
                "https://www." + h + "/", "https://" + h + ":8443/", "file:///sdcard/a.html", "javascript:alert(1)", "data:text/html,a", "intent://" + h, null, ""})
            ok(!SitePolicy.own(bad), "not own: " + bad);
        ok(("https://" + h + "/radio/?a=1#b").equals(SitePolicy.upgraded("http://" + h + "/radio/?a=1#b")), "http form");
        ok(("https://" + h + "/").equals(SitePolicy.upgraded("https://www." + h)), "www form");
        ok(SitePolicy.upgraded("http://evil" + h + "/") == null, "no upgrade for look-alikes");
        ok(SitePolicy.upgraded("https://" + h + "/") == null, "nothing to upgrade");
        ok(SitePolicy.outside("http://station.example") && SitePolicy.outside("mailto:a@b.c"), "outside links");
        for (String bad : new String[]{"intent://x#Intent;end", "file:///a", "content://a", "javascript:1", "market://x", null}) ok(!SitePolicy.outside(bad), "not outside: " + bad);
        ok(SitePolicy.preference("morning_notif") && !SitePolicy.preference("my_days") && !SitePolicy.preference(null), "settings");
        String s = "id\tStation\tLocal\t0\t10\tSR\thttps://a.example/live";
        ok(SitePolicy.stationLine(s) && !SitePolicy.stationLine(s.replace("https:", "http:")) && !SitePolicy.stationLine("junk") && !SitePolicy.stationLine(null), "station line");
        ok(SitePolicy.stationLine(s.replace("https://a.example/live", "http://streaming.softnep.net:8047/;")), "a listed http station");
        for (String bad : new String[]{"http://softnep.net/", "http://x@streaming.softnep.net/", "http://streaming.softnep.net.evil.example/", "http://" + h + "/", "ftp://streaming.softnep.net/", null})
            ok(!SitePolicy.stream(bad), "not a stream: " + bad);
        ok(!SitePolicy.own("http://streaming.softnep.net:8047/"), "a radio server is never a page");
        ok(SitePolicy.stationList(s + "\njunk\n" + s).equals(s + "\n" + s), "a bad line is left out");
        ok(SitePolicy.stationList(null).isEmpty(), "no list");
        if (a.length > 0) {
            String all = new String(Files.readAllBytes(Paths.get(a[0])), "UTF-8");
            ok(SitePolicy.stationList(all).equals(all), "every station of the directory is kept");
            n += all.split("\n").length;
        }
        System.out.println("SitePolicyTest: " + n + " checks passed");
    }
}
