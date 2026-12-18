package np.com.santoshkumaradhikari.browser;

/** Pure JVM checks: content-type policy, not Android installer or file-manager integration. */
public class DownloadActionChecks {
    private static int checks;
    private static void eq(Object expected,Object actual) {
        ++checks;
        if (!expected.equals(actual)) throw new AssertionError("case "+checks+": expected "+expected+", got "+actual);
    }
    public static void main(String... args) {
        Downloads.ExtensionType map=e->{
            switch(e){case "pdf":return "application/pdf";case "mp4":return "video/mp4";case "jpg":return "image/jpeg";default:return null;}
        };
        eq(Downloads.APK,Downloads.openType("nepal-ask.apk","application/octet-stream",null,map));
        eq(Downloads.APK,Downloads.openType("sample (2).APK","video/mp4","text/plain",map));
        eq(Downloads.APK,Downloads.openType("sample.data",Downloads.APK,null,map));
        eq("Files",Downloads.kind("sample.APK","video/mp4"));
        eq("application/pdf",Downloads.openType("form.pdf","application/octet-stream",null,map));
        eq("application/pdf",Downloads.openType("report","application/download","application/pdf",map));
        eq("image/jpeg",Downloads.openType("sample.JPG",null,null,map));
        eq("video/mp4",Downloads.openType("sample.mp4",null,"application/octet-stream",map));
        eq("text/plain",Downloads.openType("notes.txt","Text/Plain; charset=UTF-8",null,map));
        eq("*/*",Downloads.openType("no-type",null,null,map));
        eq("*/*",Downloads.openType("sample.apk.txt","application/octet-stream",null,map));
        eq("*/*",Downloads.openType(null,"bogus\nheader",null,map));
        eq("Videos",Downloads.kind("movie.mp4","application/octet-stream"));
        eq(false,Downloads.isApkName("download.apk.zip"));
        eq("25% · 512 B of 2.0 KiB", Downloads.bannerStatus(2,512,2048,0,null));
        eq("Downloading · 512 B received", Downloads.bannerStatus(2,512,-1,0,null));
        eq("Downloading…", Downloads.bannerStatus(2,-1,1024,0,null));
        eq("Waiting for Wi-Fi", Downloads.bannerStatus(4,204,1024,3,null));
        eq("Saved · 0 B", Downloads.bannerStatus(8,0,0,0,null));
        eq("Download cancelled", Downloads.bannerStatus(16,52,100,0,"Download cancelled"));
        eq("HTTP 403", Downloads.bannerStatus(16,0,-1,403,null));
        eq("Starting download…", Downloads.bannerStatus(1,0,-1,0,null));
        System.out.println(checks+" Downloads action-policy checks passed");
    }
}
