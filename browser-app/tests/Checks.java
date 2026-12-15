package np.com.santoshkumaradhikari.browser;
import java.io.*;
import java.util.zip.*;
class Checks {
    static int count;
    static void check(boolean condition) {if (!condition) throw new AssertionError("case "+(count+1)); count++;}
    static void style(String pattern, String css, String extra, boolean valid) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            zip.putNextEntry(new ZipEntry("manifest.json"));
            zip.write(("{\"name\":\"Style\",\"version\":\"1\",\"manifest_version\":3,\"content_scripts\":[{\"css\":[\"site.css\"],\"matches\":[\""+pattern+"\"]"+extra+"}]}").getBytes("UTF-8"));
            zip.putNextEntry(new ZipEntry("site.css"));
            zip.write(css.getBytes("UTF-8"));
        }
        try {
            StyleExtensions.Style result=StyleExtensions.parse(new ByteArrayInputStream(bytes.toByteArray()));
            check(valid && result.host.equals("example.org") && result.css.equals(css));
        } catch (IOException e) {check(!valid);}
    }
    public static void main(String[] args) throws Exception {
        check(NavigationPolicy.webDownload("https://example.org:443/a%20b?x=1"));
        check(NavigationPolicy.webDownload("http://localhost:8080/file"));
        for (String bad : new String[]{null,"","https:","httpfile://example.org","https://example.org:65536","https://me@example.org/file","file:///a","blob:https://example.org/1"})
            check(!NavigationPolicy.webDownload(bad));
        check(NavigationPolicy.filename("a/b\\c").equals("a_b_c"));
        check(NavigationPolicy.filename("..").equals("download"));
        check(NavigationPolicy.filename("report\u202E.pdf").equals("report_.pdf"));
        check(NavigationPolicy.filename("गीत.mp3").equals("गीत.mp3"));
        check(NavigationPolicy.userNavigation(true,true,true));
        check(!NavigationPolicy.userNavigation(true,false,true));
        check(!NavigationPolicy.userNavigation(false,true,true));
        check(!NavigationPolicy.userNavigation(true,true,false));
        check(NavigationPolicy.external("MAILTO"));
        check(!NavigationPolicy.external(null));
        check(!NavigationPolicy.external("content"));
        for(int i=0;i<16;i++)check(MediaPolicy.autoPip((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0)==(i==15));
        for (String name : new String[]{"localhost","[::1]","10.0.0.1","192.168.0.2","172.16.0.1","172.31.255.255","PRINTER.local"})
            check(NavigationPolicy.localHost(name));
        for (String name : new String[]{"10.example.org","127.example.com","172.32.1.1","172.15.1.1","192.168.4.999"})
            check(!NavigationPolicy.localHost(name));
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        try {
            CrashLog.install(null);
            Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
            CrashLog.install(null);
            check(handler != previous && handler == Thread.getDefaultUncaughtExceptionHandler());
        } finally { Thread.setDefaultUncaughtExceptionHandler(previous); }
        check(VerifiedUpdate.accepts("nb","nb",28,29,VerifiedUpdate.SIGNER));
        check(!VerifiedUpdate.accepts("nb","nb",28,28,VerifiedUpdate.SIGNER));
        check(!VerifiedUpdate.accepts("nb","nb",28,27,VerifiedUpdate.SIGNER));
        check(!VerifiedUpdate.accepts("nb","other",28,29,VerifiedUpdate.SIGNER));
        check(!VerifiedUpdate.accepts("nb","nb",28,29,"different"));
        check(VideoSize.validStep(1.1f) && !VideoSize.validStep(Float.NaN) && !VideoSize.validStep(0));
        check(!VideoSize.validStep(Float.POSITIVE_INFINITY));
        String sid="dQw4w9WgXcQ";
        check(sid.equals(SponsorSegments.video("https://m.youtube.com/watch?list=a&v="+sid+"&t=3")));
        check(SponsorSegments.prefix(sid).equals("5f6b"));
        for(String bad : new String[]{"http://m.youtube.com/watch?v="+sid,"https://youtube.com.example.com/watch?v="+sid,
                "https://youtube.com/watch?v=a","https://youtube.com/watch?v="+sid+"&v="+sid,"https://youtube.com/shorts/"+sid})
            check(SponsorSegments.video(bad)==null);
        String rec="{\"category\":\"sponsor\",\"actionType\":\"skip\",\"videoDuration\":90,\"segment\":[4,16]}";
        String data="[{\"videoID\":\""+sid+"\",\"segments\":["+rec+","+rec.replace("sponsor","intro")+","+
            rec.replace("skip","mute")+","+rec.replace("[4,16]","[4,99]")+","+rec.replace("[4,16]","[1,89]")+"]}]";
        check(SponsorSegments.parse(sid,data).equals("[[4,16,90]]"));
        check(SponsorSegments.parse("differentID",data).equals("[]"));
        check(VideoSize.limit(.3f)==.5f && VideoSize.limit(7f)==4f);
        check(VideoSize.limit(Float.NaN)==1f && VideoSize.limit(1.55f)==1.55f);
        check(VideoSize.factor("zoom")==1.25f && VideoSize.factor("zoom2")==1.5f);
        check(Shields.tier(Shields.list("trackerdb"))==6);
        String prefix = "! trackerdb_id:test trackerdb_category:";
        String sample = prefix+"advertising trackerdb_filter\n||ads.example.org^$3p\n"
                +prefix+"site_analytics trackerdb_filter\n||stats.example.org^\n"
                +prefix+"advertising trackerdb_domain\n||example.org^\n"
                +prefix+"audio_video_player trackerdb_filter\n||video.example.org^\n"
                +prefix+"advertising trackerdb_filter\n||cdn.example.org/a.js\n";
        long[] ids = Shields.parseTrackers(new ByteArrayInputStream(sample.getBytes("UTF-8")));
        check(ids.length==2);
        check(Shields.trackerMatch(ids,"ADS.EXAMPLE.ORG.","example.org",true));
        check(!Shields.trackerMatch(ids,"ads.example.org","notexample.org",true));
        check(SiteDomains.canonical("münchen.de.").equals("xn--mnchen-3ya.de"));
        String alternate = prefix+"advertising trackerdb_filter\n||ADS.EXAMPLE.ORG^$third-party\n";
        check(Shields.parseTrackers(new ByteArrayInputStream(alternate.getBytes("UTF-8"))).length==1);
        check(Shields.trackerMatch(ids,"sub.ads.example.org","example.org",true));
        check(!Shields.trackerMatch(ids,"ads.example.org","example.org",false));
        check(!Shields.trackerMatch(ids,"video.example.org","example.org",true));
        check(Shields.clean("https://a.org/?v=5&rdt_cid=x#ok").equals("https://a.org/?v=5#ok"));
        for (String untouched : new String[]{"https://a.org/?utm_a=x&sig=1","https://a.org/#route?utm_a=x"})
            check(Shields.clean(untouched).equals(untouched));
        // Every upstream parameter, plus scope, redirect and signature regressions.
        for (String[] pair : new String[][] {
            {"https://example.org/?__hsfp=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?__hssc=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?__hstc=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?__s=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?_bhlid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?_branch_match_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?_branch_referrer=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?_gl=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?_hsenc=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?_openstat=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?at_recipient_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?at_recipient_list=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?bbeml=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?bsft_clkid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?bsft_uid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?dclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?et_rid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?fb_action_ids=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?fb_comment_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?fbclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?gclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?guce_referrer=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?guce_referrer_sig=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?hsCtaTracking=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?irclickid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?mc_eid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?ml_subscriber=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?ml_subscriber_hash=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?msclkid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?mtm_cid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_c=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_ck=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_d=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_ids=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_k=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_lk=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oft_sk=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oly_anon_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?oly_enc_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?pk_cid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?rb_clickid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?s_cid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sc_customer=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sc_eh=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sc_uid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sfmc_activityid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sfmc_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sms_click=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sms_source=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?sms_uph=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?srsltid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?ss_email_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?syclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?ttclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?twclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?unicorn_click_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?vero_conv=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?vero_id=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?vgo_ee=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?wbraid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?wickedid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?yclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?ymclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://example.org/?ysclid=abc&keep=1", "https://example.org/?keep=1"},
            {"https://www.instagram.com/?igsh=abc&keep=1", "https://www.instagram.com/?keep=1"},
            {"https://www.instagram.com/?igshid=abc&keep=1", "https://www.instagram.com/?keep=1"},
            {"https://www.instagram.com/?stkn=abc&keep=1", "https://www.instagram.com/?keep=1"},
            {"https://mobile.x.com/?a=abc&keep=1", "https://mobile.x.com/?keep=1"},
            {"https://mobile.x.com/?ref_src=abc&keep=1", "https://mobile.x.com/?keep=1"},
            {"https://mobile.x.com/?ref_url=abc&keep=1", "https://mobile.x.com/?keep=1"},
            {"https://mobile.x.com/?s=abc&keep=1", "https://mobile.x.com/?keep=1"},
            {"https://mobile.x.com/?t=abc&keep=1", "https://mobile.x.com/?keep=1"},
            {"https://m.youtube.com/?si=abc&keep=1", "https://m.youtube.com/?keep=1"},
            {"https://youtu.be/id?si=z&t=90#here", "https://youtu.be/id?t=90#here"},
            {"https://twitter.com/x?t=1&s=2&v=3", "https://twitter.com/x?v=3"},
            {"https://www.youtube.com/watch?v=123&%73i=x&t=8&v=456#x", "https://www.youtube.com/watch?v=123&t=8&v=456#x"},
            {"https://e.org/?a=a%2Bb&&__hsfp=9&b=1+2", "https://e.org/?a=a%2Bb&&b=1+2"},
            {"https://youtube.com.example.org/?si=z", "https://youtube.com.example.org/?si=z"},
            {"https://notx.com/?a=1&s=2&t=3", "https://notx.com/?a=1&s=2&t=3"},
            {"https://example.com/?si=1&t=5&stkn=2", "https://example.com/?si=1&t=5&stkn=2"},
            {"https://youtube.com/?si=x&%73ig=abc", "https://youtube.com/?si=x&%73ig=abc"},
            {"https://youtu.be/?si=z&state=abc", "https://youtu.be/?si=z&state=abc"},
            {"https://youtu.be/?si=z&code=abc", "https://youtu.be/?si=z&code=abc"},
            {"https://evil@youtube.com/?si=z", "https://evil@youtube.com/?si=z"},
            {"https://youtu.be/?si=z&x=%ZZ", "https://youtu.be/?si=z&x=%ZZ"},
            {"https://x.com/?S=abc", "https://x.com/?S=abc"},
            {"mailto:x@example.org?fbclid=x", "mailto:x@example.org?fbclid=x"},
        }) check(Shields.clean(pair[0]).equals(pair[1]) && Shields.clean(pair[1]).equals(pair[1]));
        if (args.length>1) {
            int n = Shields.parseTrackers(new FileInputStream(args[1])).length;
            check(n>=100);
            System.out.println(n+" eligible TrackerDB domains");
        }
        SiteDomains.load(new FileInputStream("browser-app/app/assets/public_suffix_list.dat"));
        for (String h : new String[]{"example.com.np","example.co.uk","example.github.io","www.ck","a.b.ck"})
            check(h.equals(SiteDomains.base("x."+h+".")));
        check(SiteDomains.base("10.0.0.1").equals("10.0.0.1"));
        check(!SiteDomains.base("a.github.io").equals(SiteDomains.base("b.github.io")));
        Filters rules = new Filters();
        rules.add("||sample.org^$image");
        rules.add("||sample.org^$~script");
        check(rules.network==2);
        String scriptUrl="https://sample.org/a.js";
        check(rules.check(scriptUrl,"sample.org","site.example",true)==0);
        check(rules.check(scriptUrl,"sample.org","site.example",true,Filters.SCRIPT)==0);
        check(rules.check(scriptUrl,"sample.org","site.example",true,Filters.IMAGE)==1);
        check(rules.check(scriptUrl,"sample.org","site.example",true,Filters.MEDIA)==1);
        rules.add("||sample.org^$third-party");
        check(rules.network==3);
        check(Filters.destination(java.util.Collections.singletonMap("sec-fetch-dest","iframe"))==Filters.FRAME);
        check(Filters.destination(java.util.Collections.singletonMap("Sec-Fetch-Dest","video"))==Filters.MEDIA);
        check(Filters.destination(java.util.Collections.singletonMap("Accept","image/png"))==0);
        for(String h:new String[]{"youtube.com","M.YouTube.com","www.youtube.com.","music.youtube.com","youtu.be","www.youtube-nocookie.com"}) {
            check(!NavigationPolicy.pageZoom(h,false));
            check(NavigationPolicy.pageZoom(h,true));
        }
        for(String h:new String[]{null,"youtube.com.example","notyoutube.com","example.org","maps.google.com"})
            check(NavigationPolicy.pageZoom(h,false));
        boolean cname=false;
        for(String[] list:Shields.LISTS) if(list[0].equals("bravecname")) cname=Shields.tier(list)==Shields.PRO;
        check(cname);
        boolean regional=false;
        for(String[] list:Shields.LISTS) if(list[0].equals("braveregional")) regional=Shields.tier(list)==Shields.PRO;
        check(regional);
        check("https://www.youtube.com/watch?v=abcdefghijk&t=48s".equals(MediaPolicy.youtubeLink("https://m.youtube.com/watch?v=abcdefghijk&list=secret",48999)));
        check(MediaPolicy.youtubeLink("https://m.youtube.com.example.org/watch?v=abcdefghijk",123)==null);
        check(MediaPolicy.youtubeLink("https://m.youtube.com/watch?v=abcdefghijk&v=bbbbbbbbbbb",1000)==null);
        String progressive="https://rr1---test.googlevideo.com/videoplayback?itag=";
        check(MediaPolicy.youtubeProgressive(progressive+"18&mime=video%2Fmp4"));
        check(MediaPolicy.youtubeProgressive(progressive+"22"));
        for(String bad:new String[]{"137","140","18&itag=22","18&range=0-10","18&sq=1","18#bad","18&%69tag=22"})
            check(!MediaPolicy.youtubeProgressive(progressive+bad));
        for(String host:new String[]{"user@x.googlevideo.com","googlevideo.com.fake.com","a.googlevideo.com:8080","evilgooglevideo.com"})
            check(!MediaPolicy.youtubeProgressive("https://"+host+"/videoplayback?itag=18"));
        check(!MediaPolicy.directStream(progressive+"18"));
        check(TrackLabel.describe(3840,2160,15000000,null,null,-1,1).equals("3840 × 2160 · 15000 kbps"));
        check(TrackLabel.describe(-1,-1,-1,"ne","Nepali",2,1).equals("ne · Nepali · 2 ch"));
        check(TrackLabel.describe(-1,-1,-1,"und",null,-1,3).equals("Track 3"));
        String cleanWatch="https://www.youtube.com/watch?v=abcdefghijk";
        check(cleanWatch.equals(MediaPolicy.watchInput("abcdefghijk")));
        check((cleanWatch+"&t=120s").equals(MediaPolicy.watchInput("https://youtu.be/abcdefghijk?si=tracking&t=120")));
        check(cleanWatch.equals(MediaPolicy.watchInput("https://youtube.com/shorts/abcdefghijk")));
        check(cleanWatch.equals(MediaPolicy.watchInput("https://m.youtube.com/watch?v=abcdefghijk&list=private")));
        for(String badLink:new String[]{null,"http://youtu.be/abcdefghijk","https://youtu.be/abcdefghijk?v=abcdefghijk",
             "https://www.youtube.com@evil.example/watch?v=abcdefghijk","https://youtu.be.evil.example/abcdefghijk",
             "https://www.youtube.com/watch?v=<script>","https://youtu.be/abcdefghijk/next"})
            check(MediaPolicy.watchInput(badLink)==null);
        String watchTest="https://m.youtube.com/watch?v=abcdefghijk&t=45s";
        check(MediaPolicy.startTime(watchTest,"browser,12999")==12999);
        check(MediaPolicy.startTime(watchTest,"ad,30000")==45000);
        check(MediaPolicy.startTime(watchTest,"active,9999999999")==45000);
        check(MediaPolicy.startTime(watchTest,"none,0")==45000);
        check(MediaPolicy.startTime("https://example.com/watch?v=abcdefghijk","active,13000")==0);
        check(MediaPolicy.startTime(watchTest+"&v=abcdefghijk","paused,1200")==0);
        check(MediaPolicy.shareable(watchTest));
        for(String link:new String[]{"http://example.org/","https://user@example.org/","https://127.0.0.1","https://site.local","https://192.168.1.1","https://localhost","javascript:void(0)",null})
            check(!MediaPolicy.shareable(link));
        String loginRoute="https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fm.youtube.com%2Ffeed%2Flibrary";
        check(AccountRoute.LIBRARY.equals(AccountRoute.destination(loginRoute,null)));
        check(AccountRoute.LIBRARY.equals(AccountRoute.destination(loginRoute,"https://m.youtube.com/feed/library?tracking=123")));
        check("https://www.youtube.com/feed/history".equals(AccountRoute.destination(loginRoute,"https://m.youtube.com/feed/history")));
        check("https://www.youtube.com/watch?v=abcdefghijk".equals(AccountRoute.destination(loginRoute,"https://youtu.be/abcdefghijk?si=test")));
        String consentRoute="https://accounts.google.com/o/oauth2/v2/auth?state=opaque";
        check(consentRoute.equals(AccountRoute.destination(consentRoute,AccountRoute.LIBRARY)));
        String genericRoute="https://accounts.google.com/signin?continue=https%3A%2F%2Fyoutube.com.example.com";
        check(genericRoute.equals(AccountRoute.destination(genericRoute,null)));
        for(String invalid:new String[]{null,"http://accounts.google.com/signin","https://accounts.google.com.example.org/signin",
            "https://user@accounts.google.com/signin","https://accounts.google.com:999/signin"})
            check(AccountRoute.destination(invalid,AccountRoute.LIBRARY)==null);
        for(String invalid:new String[]{"https://youtube.com.evil.org/feed/library","https://www.youtube.com/redirect?q=foo",
            "https://youtube.com@evil.org/feed/library","http://youtube.com/feed/library","https://m.youtube.com:9000/feed/library"})
            check(AccountRoute.youtube(invalid)==null);
        check(Downloads.video("movie.MP4", null));
        check(Downloads.kind("song.M4A",null).equals("Audio"));
        check(Downloads.kind("x","video/mp4").equals("Videos"));
        check(Downloads.kind("x","image/jpeg").equals("Images"));
        check(Downloads.kind("notes.pdf",null).equals("Files"));
        check(Downloads.percent(-1,100)==-1 && Downloads.percent(100,0)==-1);
        check(Downloads.percent(12,10)==100);
        check(Downloads.bytes(1048576).equals("1.0 MiB"));
        check(Downloads.bytes(-1).equals("Size unknown"));
        check(Downloads.eta(0,1800,20).contains("1m 30s"));
        check(Downloads.eta(0,-1,20).isEmpty() && Downloads.eta(0,100,0).isEmpty());
        check(Downloads.reason(16,404).equals("HTTP 404"));
        check(Downloads.reason(4,2).equals("Waiting for network"));
        check(Downloads.video("file", "video/webm"));
        check(!Downloads.video("movie.mp4.exe","application/octet-stream"));
        check(Downloads.status(2,501,1000).equals("Downloading 50%"));
        check(Downloads.status(2,0,-1).equals("Downloading"));
        check(Downloads.status(8,10,10).equals("Saved"));
        check(Downloads.status(16,0,5).equals("Failed"));
        Filters priority=new Filters();
        String ad="https://cdn.adexample.org/ads/loader.js";
        priority.add("||cdn.adexample.org^$script");
        priority.add("@@||cdn.adexample.org^$script");
        check(priority.check(ad,"cdn.adexample.org","news.example",true,Filters.SCRIPT)==-1);
        priority.add("||adexample.org^$important,script,3p");
        check(priority.check(ad,"cdn.adexample.org","news.example",true,Filters.SCRIPT)==1);
        check(priority.check(ad,"cdn.adexample.org","news.example",false,Filters.SCRIPT)==-1);
        check(priority.check(ad,"cdn.adexample.org","news.example",true,Filters.MEDIA)==0);
        Filters prior=Filters.cur;
        Filters.cur=priority;
        check(Shields.decide(3,"news.example","cdn.adexample.org",ad,Filters.SCRIPT)!=0);
        Filters.cur=prior;
        check(Shields.adPath("https://a.org/assets/ads/vast.xml#fragment"));
        check(!Shields.adPath("https://a.org/guide#/ads/vast.xml"));
        check(!Shields.adPath("https://a.org/guide?jump=/ads/vast.xml"));
        check(Shields.adPath("https://a.org/ads/vmap.xml?campaign=33"));
        check(Shields.adPath("https://a.org/ads/vast.xml/"));
        check(!Shields.adPath("https://a.org/ads/vast.xml/tutorial"));
        check(Shields.clean("https://example.org/?fbclid=x&X-Goog-Signature=y").contains("fbclid"));
        check(Shields.clean("https://example.org/?fbclid=x&Signature=y").contains("fbclid"));
        check(Shields.clean("https://example.org/?fbclid=x&oauth_token=y").contains("fbclid"));
        check(Shields.clean("https://example.org/?fbclid=x&refresh_token=y").contains("fbclid"));
        check(Shields.clean("https://example.org/?fbclid=x&response_type=code").contains("fbclid"));
        check(Shields.clean("https://example.org/?fbclid=x&client_id=y&redirect_uri=z").contains("fbclid"));
        check(Shields.clean("https://example.org/?fbclid=x&keep=z").equals("https://example.org/?keep=z"));
        Filters typed=new Filters();
        typed.add("||media.example^$media,script,third-party");
        typed.add("@@||media.example^$script");
        String vurl="https://media.example/ads/clip.mp4";
        check(typed.check(vurl,"media.example","site.example",true,Filters.MEDIA)==1);
        check(typed.check(vurl,"media.example","site.example",true,Filters.SCRIPT)==-1);
        check(typed.check(vurl,"media.example","site.example",true,Filters.IMAGE)==0);
        check(typed.check(vurl,"media.example","site.example",false,Filters.MEDIA)==0);
        check(typed.check(vurl,"media.example","site.example",true)==0);
        check(Filters.simplePattern("/(a+)+/")==null);
        check(Filters.simplePattern("/foo.bar/")==null);
        typed.add("/ads/.*clip\\.mp4$/");
        check(typed.check(vurl,"media.example","site.example",false)==1);
        check(typed.check(vurl+".bak","media.example","site.example",false)==0);
        typed.addPixel("pixel.sample.org");typed.finishPixels();
        check(typed.check("https://pixel.sample.org/i","pixel.sample.org","media.example",true,Filters.IMAGE)==1);
        check(typed.check("https://pixel.sample.org/i","pixel.sample.org","media.example",true,Filters.MEDIA)==0);
        Shields.manual=Shields.parseManual("FAIL.EXAMPLE,fail.example");
        check(Shields.manual.size()==1);
        check(Shields.decide(1,"news.example","fail.example","https://fail.example/p",0)==7);
        check(Shields.decide(0,"news.example","fail.example","https://fail.example/p",0)==0);
        for(String bad:new String[]{"https://example.org","*.foo.example","example.org?q=x","example.org/x","localhost"}) {
            try { Shields.parseManual(bad);check(false); } catch(IllegalArgumentException expected){ check(true); }
        }
        Shields.manual=Shields.parseManual("");
        check(Shields.clean("https://a.example/page?fb_action_ids=x&keep=1").equals("https://a.example/page?keep=1"));
        StringBuilder list = new StringBuilder();
        for (int i=0;i<50;i++) list.append("ads"+i+".example.org\n");
        check(Shields.validList(new ByteArrayInputStream(list.toString().getBytes("UTF-8")),false));
        check(!Shields.validList(new ByteArrayInputStream(("<html>\n"+list).getBytes("UTF-8")),true));
        check(!Shields.validList(new ByteArrayInputStream("ads.site.org\n".getBytes("UTF-8")),false));
        check(Shields.beginUpdate() && !Shields.beginUpdate());
        Shields.busy = false;
        PipPlayback<Object> probe = new PipPlayback<>();
        Object player = new Object();
        PipPlayback<Object> homeEntry = new PipPlayback<>();
        check(!homeEntry.eligible(player,false,0));
        homeEntry.prepare(player,100);
        check(homeEntry.eligible(player,false,3099));
        check(!homeEntry.eligible(new Object(),false,200));
        check(!homeEntry.eligible(player,false,3100));
        homeEntry.prepare(player,3200);
        homeEntry.command(false);
        check(!homeEntry.eligible(player,true,3250));
        homeEntry.enter(player,true,3300);
        check(!homeEntry.tryRecover(player,3500));
        homeEntry.clear();
        homeEntry.prepare(player,4000);
        homeEntry.enter(player,false,4150);
        check(homeEntry.tryRecover(player,4400));
        PipPlayback<Object> moved = new PipPlayback<>();
        moved.enter(player,true,0);
        check(!moved.tryRecover(player,7000));
        moved.interrupted(player);
        check(moved.tryRecover(player,7100));
        check(!moved.tryRecover(player,7200));
        check(moved.tryRecover(player,7950));
        check(!moved.tryRecover(new Object(),7951));
        PipPlayback<Object> late=new PipPlayback<>();
        late.enter(player,true,0);
        late.interrupted(player);
        check(late.tryRecover(player,9000));
        check(late.tryRecover(player,9850));
        check(late.tryRecover(player,10700));
        check(!late.tryRecover(player,11550));
        check(!late.tryRecover(player,70000));
        moved.command(false);
        moved.interrupted(player);
        check(!moved.tryRecover(player,8000));
        moved.transition(8100);
        check(!moved.tryRecover(player,8200));
        probe.enter(player,false,0);
        check(!probe.wants(player));
        probe.enter(player,true,1);
        check(probe.wants(player) && probe.recent(100) && !probe.recent(5000));
        for (int i=0;i<3;i++) {
            probe.command(true); check(probe.tryResume(player,100+i)); probe.clear(); probe.enter(player,true,200+i);
        }
        check(probe.tryResume(player,500));
        check(probe.tryResume(player,600));
        check(probe.tryResume(player,650));
        probe.transition(700);
        check(!probe.tryResume(player,701));
        probe.clear();
        probe.prepare(player,800);
        probe.enter(player,false,900);
        check(probe.tryRecover(player,1000));
        probe.command(false);
        check(!probe.tryRecover(player,1100));
        PipPlayback<Object> pip = new PipPlayback<>();
        Object tab = new Object(), other = new Object();
        String tail = "/watch?v=movie&t=45&list=A%2BB#chapter";
        String mobile = "https://m.youtube.com"+tail, desktop = "https://www.youtube.com"+tail;
        String phone = "https://m.youtube.com/watch?app=m&v=movie&t=45&list=A%2BB#chapter";
        check(NavigationPolicy.watchAddress(desktop,false).equals(phone));
        check(NavigationPolicy.watchAddress(mobile,true).equals(desktop));
        check(NavigationPolicy.watchAddress(mobile,false).equals(phone));
        check(NavigationPolicy.watchAddress(phone,false).equals(phone));
        check(NavigationPolicy.watchAddress(phone,true).equals(desktop));
        // a shared desktop link must not force the desktop page into a phone tab, nor app=m into a desktop tab
        check(NavigationPolicy.watchAddress("https://www.youtube.com/watch?app=desktop&v=movie&t=45&list=A%2BB#chapter",false).equals(phone));
        check(NavigationPolicy.watchAddress("https://youtube.com/watch?v=movie&app=desktop&t=45&list=A%2BB#chapter",false).equals(phone));
        check(NavigationPolicy.watchAddress("https://www.youtube.com/watch?app=desktop&v=movie&t=45&list=A%2BB#chapter",true).equals(desktop));
        check(NavigationPolicy.watchAddress("https://m.youtube.com/watch?v=movie&app=m&app=desktop&t=45&list=A%2BB#chapter",true).equals(desktop));
        check(NavigationPolicy.watchAddress("https://www.youtube.com/watch?v=movie&apple=1",false).equals("https://m.youtube.com/watch?app=m&v=movie&apple=1"));
        check(NavigationPolicy.watchAddress("https://www.youtube.com/watch?",false).equals("https://m.youtube.com/watch?app=m"));
        for (String untouched : new String[]{"https://youtube.com.example.org"+tail,"https://youtube.com@other.org"+tail,
                "https://youtu.be/movie","https://www.youtube.com/shorts/movie","https://accounts.google.com/login"})
            check(NavigationPolicy.watchAddress(untouched,false).equals(untouched));
        pip.prepare(tab, 10);
        pip.cancelEntry();
        check(!pip.entering(tab, 11));
        pip.enter(tab,false,12);
        check(!pip.wants(tab));
        pip.clear();
        pip.prepare(tab, 100);
        check(pip.entering(tab, 101));
        check(!pip.entering(other, 101));
        pip.enter(tab, false, 400);
        check(pip.wants(tab));
        check(!pip.tryResume(other, 500));
        check(pip.tryResume(tab, 600));
        pip.enter(tab, false, 700);
        check(pip.tryResume(tab, 1000));
        check(pip.tryResume(tab, 1800));
        check(!pip.tryResume(tab, 2600));
        check(pip.tryResume(tab, 61000));
        pip.command(false);
        check(!pip.tryResume(tab, 62000));
        pip.command(true);
        check(pip.tryResume(tab, 62500));
        pip.clear();
        check(!pip.tryResume(tab, 63000));
        pip.prepare(tab, 64000);
        pip.enter(tab, false, 68000);
        check(!pip.wants(tab));
        pip.clear();
        pip.prepare(tab, 70000);
        pip.command(false);
        pip.enter(tab, false, 70400);
        check(!pip.wants(tab));
        pip.clear();
        pip.command(false);
        pip.prepare(tab, 71000);
        pip.enter(tab, true, 71100);
        check(!pip.wants(tab));
        pip.clear();
        pip.enter(tab, true, 72000);
        check(pip.wants(tab));
        String link = "http://example.org/news";
        String upgraded = "https://example.org/news";
        check(NavigationPolicy.allowFallback(link, upgraded, -6));
        for (int error : new int[]{-11,-8,-7,-2,-1})
            check(!NavigationPolicy.allowFallback(link, upgraded, error));
        check(!NavigationPolicy.allowFallback(link,"https://example.org/other",-6));
        check(!NavigationPolicy.allowFallback(null,upgraded,-6));
        File offline = new File("work/offline").getAbsoluteFile();
        String path = "file://" + offline.getAbsolutePath();
        check(NavigationPolicy.archive(offline,path+"/123.mht") != null);
        for(String url : new String[]{path+"/../123.mht",path+"/other",path+"/bad.mht",path+"-old/123.mht",null})
            check(NavigationPolicy.archive(offline,url) == null);
        String page="https://user:pwd@example.org/private?q=1#frag";
        check("https://example.org/".equals(MediaPolicy.referrer(page,"https://example.org/x")));
        for(String target:new String[]{"http://example.org/","https://other.com/","https://example.org:8080/","file:///x","bad url"})
            check(MediaPolicy.referrer(page,target)==null);
        for(String ext:new String[]{"mp4","M3U8","webm","m4v","mpd","MPD"})
            check(MediaPolicy.directStream("https://cdn.example.org/media."+ext+"?v=123"));
        for(String value:new String[]{null,"http://example.org/a.mp4","https://example.org/a.mpd.exe",
                "https://user@example.org/a.mp4","https://localhost/test.mp4","https://192.168.0.1/a.mp4",
                "https://www.youtube.com/watch?v=abcd","https://video.googlevideo.com/a.mp4","https://youtube.com./a.mp4",
                "https://example.org/a.mp4#fragment","https://example.org:444/a.mp4","file:///test.mp4","blob:https://a.org/a.mp4"})
            check(!MediaPolicy.directStream(value));
        check(com.google.android.exoplayer2.extractor.MpegAudioHeader.getFrameSize(0xfffb9000)==417);
        check(com.google.android.exoplayer2.extractor.MpegAudioHeader.getFrameSize(0)==-1);
        check(MediaPolicy.videoUrl("https://example.org/x.MP4?t=1"));
        for(String value:new String[]{"https://x/a.m3u8?a=.mp4","https://x/a.mpd","blob:https://x/a.mp4","file:///x.mp4","http://user@x/a.mp4",null})check(!MediaPolicy.videoUrl(value));
        check(MediaPolicy.speed("NaN")==1 && MediaPolicy.speed("1.25")==1.25);
        check(!MediaPolicy.confirmed("null",1) && !MediaPolicy.confirmed("0",1) && MediaPolicy.confirmed("1.5",1.5f));
        String host="https://example.org/*",css="body{color:navy}";
        style(host,css,"",true);
        style(host+"\",\"https://second.example.org/*",css,"",true);
        style(host+"\",\"https://*.example.org/*",css,"",false);
        style(host+"\",\""+host,css,"",false);
        style(host,css,",\"js\":[\"a.js\"]",false);
        style("https://*.example.org/*",css,"",false);
        style("http://example.org/*",css,"",false);
        style(host,"@import 'external';","",false);
        style(host,"div{background:url(x)}","",false);
        style(host,"x".repeat(66000),"",false);
        if(args.length>0)check(StyleExtensions.parse(new FileInputStream(args[0])).host.equals("santoshkumaradhikari.com.np"));
        check(Shields.decision(0,"news.example","ads.example","https://ads.example/ads/banner.js")==0);
        check(Shields.decision(2,"news.example","news.example","https://news.example/ads/banner.js?v=7")==1);
        check(Shields.decision(1,"news.example","news.example","https://news.example/ads/banner.js")==0);
        check(Shields.decision(1,"news.example","video.example","https://video.example/ads/vast.xml")==1);
        check(!Shields.adPath("https://media.example/play?next=/ads/banner.js"));
        check(!Shields.adPath("https://media.example/content/ads/banner.js.mp4"));
        check(!Shields.adWordHost("stats.news.example") && !Shields.adWordHost("metrics.news.example"));
        check(Shields.adWordHost("ads.news.example"));
        Shields.Fp badHosts=new Shields.Fp(), badPaths=new Shields.Fp();
        check(Shields.readPaths(new ByteArrayInputStream("||files.example/bad.zip^$all\n||fake.example^$all\n".getBytes("UTF-8")),badHosts,badPaths)==2);
        Shields.unsafePaths=badPaths.done();
        check(Shields.unsafePath("files.example","https://files.example/bad.zip?t=2"));
        check(!Shields.unsafePath("files.example","https://files.example/good.zip"));
        check(badHosts.done().length==1);
        ByteArrayOutputStream cleaned=new ByteArrayOutputStream();
        Shields.Intake intake=new Shields.Intake(50000,x->new ByteArrayInputStream("inside.example\n".getBytes("UTF-8")));
        String batch="before.example\n!#include part.txt\n!#include part.txt\n"+new String(new char[16500]).replace('\0','a')+"\nafter.example";
        intake.copy(new ByteArrayInputStream(batch.getBytes("UTF-8")),cleaned,0);
        check(cleaned.toString("UTF-8").equals("before.example\ninside.example\nafter.example\n") && intake.skipped==1);
        for(String bad:new String[]{"../outside.txt","https://other.example/x.txt","file.txt?x=1"}) {
            try {intake.copy(new ByteArrayInputStream(("!#include "+bad).getBytes("UTF-8")),cleaned,0);check(false);}
            catch(IOException rejected){check(true);}
        }
        try {new Shields.Intake(3,null).copy(new ByteArrayInputStream(new byte[5]),cleaned,0);check(false);}
        catch(IOException rejected){check(true);}
        File original=File.createTempFile("nb-list","txt");
        File backup=new File(original.getPath()+".previous");
        try {
            java.nio.file.Files.write(original.toPath(),new byte[]{1,2,3});
            check(Shields.snapshot(original,backup));
            java.nio.file.Files.write(original.toPath(),new byte[]{7});
            check(java.nio.file.Files.readAllBytes(backup.toPath())[2]==3);
            check(Shields.snapshot(original,backup) && backup.length()==1);
            check(original.delete() && !Shields.snapshot(original,backup) && backup.length()==1);
        } finally {original.delete();backup.delete();}
        System.out.println(count+" Java policy and ZIP checks passed");
    }
}
