// Copied from browser-app/src/.../Downloads.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.DownloadManager;
import java.util.Locale;

/** Transfer display policy. Unknown sizes must not show a fabricated percentage. */
final class Downloads {
    static final String APK = "application/vnd.android.package-archive";
    interface ExtensionType { String type(String extension); }
    static boolean isApkName(String name) {
        return name != null && name.trim().toLowerCase(Locale.ROOT).endsWith(".apk");
    }
    static boolean isApk(String title, String type) {
        return isApkName(title) || APK.equals(knownType(type));
    }
    static String openType(String name, String stored, String provider, ExtensionType extensions) {
        if (isApkName(name)) return APK;
        String fromResponse = knownType(stored);
        String fromProvider = knownType(provider);
        if (fromResponse != null) return fromResponse;
        if (fromProvider != null) return fromProvider;
        String base = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        int dot = base.lastIndexOf('.');
        String fromName = dot < 0 || dot == base.length() - 1 ? null : knownType(extensions.type(base.substring(dot+1)));
        return fromName == null || APK.equals(fromName) ? "*/*" : fromName;
    }
    private static String knownType(String value) {
        if (value == null) return null;
        String t = value.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!t.matches("[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+") || t.equals("application/octet-stream")
                || t.equals("application/download") || t.equals("binary/octet-stream")) return null;
        return t;
    }
    static boolean video(String title, String type) {
        return (type != null && type.toLowerCase(Locale.ROOT).startsWith("video/"))
            || title.toLowerCase(Locale.ROOT).matches(".*[.](mp4|m4v|mkv|webm|mov|avi|3gp|mpeg|mpg|ogv|ts)");
    }
    static String kind(String title,String type) {
        if(isApk(title,type)) return "Files";
        if(video(title,type)) return "Videos";
        String t=type==null?"":type.toLowerCase(Locale.ROOT);
        String s=title.toLowerCase(Locale.ROOT);
        if(t.startsWith("audio/") || s.matches(".*[.](mp3|m4a|wav|ogg|flac|aac|opus)")) return "Audio";
        if(t.startsWith("image/") || s.matches(".*[.](png|jpe?g|gif|webp|avif|heic)")) return "Images";
        return "Files";
    }
    static int percent(long done,long total) {
        return total<=0 || done<0 ? -1 : (int)Math.min(100,100.0*done/total);
    }
    static String status(int state, long done, long size) {
        switch (state) {
            case DownloadManager.STATUS_SUCCESSFUL: return "Saved";
            case DownloadManager.STATUS_FAILED: return "Failed";
            case DownloadManager.STATUS_PAUSED: return "Waiting";
            case DownloadManager.STATUS_RUNNING:
                int p=percent(done,size);
                return p<0?"Downloading":"Downloading "+p+"%";
            default: return "Queued";
        }
    }
    static String bannerStatus(int state,long done,long total,int code,String detail) {
        if (state == DownloadManager.STATUS_SUCCESSFUL)
            return done < 0 ? "Saved" : "Saved · " + bytes(done);
        if (state == DownloadManager.STATUS_FAILED)
            return detail != null && !detail.isEmpty() ? detail : reason(state,code);
        if (state == DownloadManager.STATUS_PAUSED) return reason(state,code);
        if (state != DownloadManager.STATUS_RUNNING) return "Starting download…";
        if (done < 0) return "Downloading…";
        int p=percent(done,total);
        return p < 0 ? "Downloading · " + bytes(done) + " received"
                : p + "% · " + bytes(done) + " of " + bytes(total);
    }
    static String bytes(long n) {
        if(n<0) return "Size unknown";
        if(n<1024) return n+" B";
        double value=n;
        int i=0;
        String[] units={"B","KiB","MiB","GiB","TiB","PiB","EiB"};
        while(value>=1024 && i<units.length-1){value/=1024;i++;}
        return String.format(Locale.ROOT,"%.1f %s",value,units[i]);
    }
    static String eta(long done,long total,long rate) {
        if(rate<=0 || done<0 || total<=done) return "";
        long sec=(long)Math.ceil((total-done)/(double)rate);
        return " · ~"+(sec<60?sec+"s":sec<3600?sec/60+"m "+sec%60+"s":sec/3600+"h "+sec%3600/60+"m")+" left";
    }
    static String reason(int state,int code) {
        if(state==DownloadManager.STATUS_PAUSED) {
            switch(code) {
                case DownloadManager.PAUSED_QUEUED_FOR_WIFI: return "Waiting for Wi-Fi";
                case DownloadManager.PAUSED_WAITING_FOR_NETWORK: return "Waiting for network";
                case DownloadManager.PAUSED_WAITING_TO_RETRY: return "Android will retry";
                default:return "Waiting";
            }
        }
        if(state!=DownloadManager.STATUS_FAILED) return "";
        if(code>=400 && code<=599) return "HTTP "+code;
        switch(code){
            case DownloadManager.ERROR_INSUFFICIENT_SPACE: return "Storage full";
            case DownloadManager.ERROR_FILE_ALREADY_EXISTS: return "Name already in use";
            case DownloadManager.ERROR_DEVICE_NOT_FOUND: return "Storage unavailable";
            case DownloadManager.ERROR_CANNOT_RESUME: return "Server cannot resume";
            default:return "Download failed";
        }
    }
}
