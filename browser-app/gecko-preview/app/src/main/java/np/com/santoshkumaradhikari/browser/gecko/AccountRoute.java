// Copied from browser-app/src/.../AccountRoute.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;
import java.net.URLDecoder;

/** Keep account navigation outside WebView. Only fixed HTTPS destinations may open the YouTube app. */
final class AccountRoute {
    static final String LIBRARY="https://www.youtube.com/feed/library";
    static final String YOUTUBE="com.google.android.youtube";

    private static URI https(String link){
        if(link==null || link.length()>16384)return null;
        try{
            URI uri=URI.create(link);
            if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getRawUserInfo()!=null ||
                (uri.getPort()!=-1 && uri.getPort()!=443) || uri.getHost()==null)return null;
            return uri;
        }catch(IllegalArgumentException invalid){return null;}
    }

    static boolean google(String link){
        URI uri=https(link);
        return uri!=null && "accounts.google.com".equalsIgnoreCase(uri.getHost());
    }

    static String youtube(String link){
        URI uri=https(link);
        if(uri==null)return null;
        String host=uri.getHost().toLowerCase(java.util.Locale.ROOT);
        if(!host.equals("youtube.com") && !host.equals("www.youtube.com") &&
            !host.equals("m.youtube.com") && !host.equals("youtu.be")) return null;
        String watch=MediaPolicy.watchInput(link);
        if(watch!=null)return watch;
        if(host.equals("youtu.be"))return null;
        String path=uri.getRawPath();
        if(path.matches("/feed/(library|you|history|subscriptions|playlists|downloads)/?"))
            return "https://www.youtube.com"+path.replaceFirst("/$","");
        if(path.isEmpty() || path.equals("/") || path.equals("/signin"))return LIBRARY;
        return null;
    }

    static String destination(String login,String page){
        if(!google(login))return null;
        URI uri=https(login);
        String path=uri.getPath().toLowerCase(java.util.Locale.ROOT);
        if(path.contains("oauth"))return login;
        String yt=youtube(page);
        if(yt!=null)return yt;
        String q=uri.getRawQuery();
        if(q!=null) for(String part:q.split("&")){
            if(!part.startsWith("continue="))continue;
            try { yt=youtube(URLDecoder.decode(part.substring(9),"UTF-8")); }
            catch(Exception bad){return login;}
            if(yt!=null)return yt;
        }
        return login;
    }
}
