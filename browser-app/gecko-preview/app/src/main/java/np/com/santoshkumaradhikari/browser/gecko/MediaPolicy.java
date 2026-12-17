// Copied from browser-app/src/.../MediaPolicy.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URI;

final class MediaPolicy {
    static String youtubeLink(String address,long ms) {
        String id=SponsorSegments.video(address);
        if(id==null) return null;
        return "https://www.youtube.com/watch?v="+id+(ms>=1000 && ms<=Integer.MAX_VALUE ? "&t="+ms/1000+"s" : "");
    }

    static String watchInput(String raw){
        if(raw==null || raw.length()>4096)return null;
        String value=raw.trim();
        if(value.matches("[a-zA-Z0-9_-]{11}"))return "https://www.youtube.com/watch?v="+value;
        if(SponsorSegments.video(value)!=null)return youtubeLink(value,startTime(value,""));
        try{
            URI u=URI.create(value);
            if(!"https".equals(u.getScheme()) || u.getRawUserInfo()!=null || u.getPort()!=-1)return null;
            String host=u.getHost(),path=u.getRawPath();
            if(path==null)return null;
            if("youtu.be".equals(host) && path.matches("/[a-zA-Z0-9_-]{11}"))path=path.substring(1);
            else if(("youtube.com".equals(host)||"www.youtube.com".equals(host)||"m.youtube.com".equals(host))
                    && path.matches("/(shorts|live|embed)/[a-zA-Z0-9_-]{11}"))path=path.substring(path.lastIndexOf('/')+1);
            else return null;
            String address="https://www.youtube.com/watch?v="+path+(u.getRawQuery()==null?"":"&"+u.getRawQuery());
            return youtubeLink(address,startTime(address,""));
        }catch(IllegalArgumentException bad){return null;}
    }

    static long startTime(String address,String info){
        if(SponsorSegments.video(address)==null) return 0;
        if(info!=null && info.matches("(active|paused|protected|browser),[0-9]{1,10}")){
            long ms=Long.parseLong(info.substring(info.indexOf(',')+1));
            if(ms>0 && ms<=Integer.MAX_VALUE)return ms;
        }
        for(String pair:URI.create(address).getRawQuery().split("&")){
            if(!pair.matches("(t|start)=[0-9]{1,7}s?"))continue;
            long ms=Long.parseLong(pair.substring(pair.indexOf('=')+1).replace("s",""))*1000;
            return ms<=Integer.MAX_VALUE?ms:0;
        }
        return 0;
    }

    static boolean shareable(String address){
        if(address==null || address.length()>8192 || !address.startsWith("https://"))return false;
        try{
            URI url=URI.create(address);
            return url.getHost()!=null && url.getRawUserInfo()==null && url.getHost().contains(".") &&
                !NavigationPolicy.localHost(url.getHost()) && (url.getPort()==-1 || url.getPort()==443);
        }catch(IllegalArgumentException invalid){return false;}
    }

    static boolean pipAllowed(boolean enabled, boolean privateTab, boolean privateEnabled, boolean busy) {
        return enabled && (!privateTab || privateEnabled) && !busy;
    }

    static boolean autoPip(boolean page, boolean current, boolean playing, boolean video) {
        return page && current && playing && video;
    }

    static boolean confirmed(String result, float requested) {
        try { return Float.parseFloat(result) == requested; }
        catch (RuntimeException invalid) { return false; }
    }

    static float speed(String value) {
        try {
            float rate = Float.parseFloat(value);
            if (rate > 0 && rate <= 16) return rate;
        } catch (RuntimeException ignored) { }
        return 1f;
    }

    // Only a complete, already playable progressive rendition. Never resolve a watch URL.
    static boolean youtubeProgressive(String value) {
        if(value==null || value.length()>8192) return false;
        try {
            URI u=URI.create(value);
            if(!"https".equals(u.getScheme()) || u.getRawUserInfo()!=null || u.getPort()!=-1 ||
                u.getRawFragment()!=null || !"/videoplayback".equals(u.getRawPath()) ||
                u.getHost()==null || !u.getHost().matches("[a-z0-9-]+\\.googlevideo\\.com") ||
                u.getRawQuery()==null) return false;
            boolean muxed=false;
            for(String pair:u.getRawQuery().split("&")){
                int eq=pair.indexOf('=');
                if(eq<1) return false;
                String key=pair.substring(0,eq);
                if(!key.matches("[a-zA-Z0-9_-]+") || "range".equals(key) || "sq".equals(key)) return false;
                if("itag".equals(key)){
                    if(muxed || !(pair.equals("itag=18") || pair.equals("itag=22"))) return false;
                    muxed=true;
                }
            }
            return muxed;
        }catch(IllegalArgumentException invalid){return false;}
    }

    static boolean directStream(String value) {
        if (value == null || value.length() > 8192) return false;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getUserInfo()!=null
                    || (uri.getPort()!=-1 && uri.getPort()!=443) || uri.getRawFragment()!=null) return false;
            host = SiteDomains.canonical(host);
            if (NavigationPolicy.localHost(host) || host.indexOf('.')<0 || host.indexOf(':')>=0
                    || host.matches("[0-9.]+")) return false;
            for (String d : new String[]{"youtube.com","youtu.be","youtube-nocookie.com","googlevideo.com"})
                if (host.equals(d) || host.endsWith("."+d)) return false;
            return uri.getRawPath().matches("(?i).+\\.(mp4|webm|m4v|m3u8|mpd)");
        } catch (RuntimeException invalid) { return false; }
    }

    static boolean videoUrl(String value) {
        try {
            URI u = URI.create(value);
            return ("https".equals(u.getScheme()) || "http".equals(u.getScheme()))
                && u.getHost() != null && u.getUserInfo() == null
                && u.getRawPath().matches("(?i).+\\.(mp4|webm|m4v|ogv|mov)");
        } catch (RuntimeException e) { return false; }
    }

    static String referrer(String page, String target) {
        if (page == null) return null;
        try {
            URI from = URI.create(page);
            URI to = URI.create(target);
            if (!"https".equals(to.getScheme()) || !"https".equals(from.getScheme())
                    || from.getHost() == null || !from.getHost().equalsIgnoreCase(to.getHost())
                    || from.getPort() != to.getPort()) return null;
            return new URI("https", null, from.getHost(), from.getPort(), "/", null, null).toASCIIString();
        } catch (Exception invalid) { return null; }
    }
}
