package np.com.santoshkumaradhikari.browser.gecko;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Curated official AMO listings; no XPI is bundled or installed automatically. */
final class FirefoxCatalogue {
    static final class Entry {
        final String slug, guid, name, group, description;
        final boolean installable;
        final int rank;
        Entry(String slug, String guid, String name, String group, String description, boolean installable) {
            this.slug=slug; this.guid=guid; this.name=name; this.group=group; this.description=description; this.installable=installable; this.rank=rankFor(slug);
        }
        String listing() { return "https://addons.mozilla.org/en-US/android/addon/" + slug + "/"; }
        String api() { return "https://addons.mozilla.org/api/v5/addons/addon/" + slug + "/?app=android&appversion=162.0&lang=en-US"; }
        String label() { return name + "\n" + rankLabel(rank) + " · " + description; }
    }
    static final String[] GROUPS = {"All categories", "Ads & trackers", "Privacy & security", "Video", "Reading & tools"};
    static final String[] LEVELS = {"All levels", "1 · Primary alternative", "2 · Targeted protection", "3 · Convenience", "4 · Advanced / external service", "5 · Review only"};
    static String rankLabel(int rank) {return rank>=1&&rank<=5?LEVELS[rank]:"Unranked";}
    // Review priority, not a security score. All installs remain optional.
    static int rankFor(String slug) {
        switch(slug){
            case "ublock-origin": case "adguard-adblocker": return 1;
            case "ghostery": case "adblock-plus": case "adblocker-ultimate": case "privacy-badger17": case "clearurls": case "decentraleyes": return 2;
            case "video-background-play-fix": case "youtube-high-definition": case "darkreader": case "tomato-clock": return 3;
            case "noscript": case "private-relay": case "dearrow": case "sponsorblock": case "search_by_image": case "read-aloud": case "view-page-archive": case "google-search-fixer": return 4;
            case "foxyproxy-standard": return 5;
            default: return 0;
        }
    }
    static String advice(Entry e) {
        if(e.rank==1) return "Optional alternative to built-in Shields. Use one full blocker, not several.";
        if(e.rank==2) return "Targeted or alternative protection. Check overlap with Shields, existing extensions and privacy settings.";
        if(e.rank==3) return "Optional usability tool, not an anonymity or security improvement.";
        if(e.rank==4) return "Use only when needed; consider permissions, website breakage and external data sharing.";
        return "Review only. Proxy permissions can conflict with Tor; installation is disabled.";
    }
    static final Entry[] ENTRIES = {
        new Entry("ublock-origin", "uBlock0@raymondhill.net", "uBlock Origin", "Ads & trackers", "Wide-spectrum ad and tracker filtering. Overlaps with Nepal Shields.", true),
        new Entry("adguard-adblocker", "adguardadblocker@adguard.com", "AdGuard AdBlocker", "Ads & trackers", "Alternative full ad blocker. Avoid stacking with other full blockers.", true),
        new Entry("ghostery", "firefox@ghostery.com", "Ghostery \u2013 Privacy Ad Blocker", "Ads & trackers", "Alternative tracker and advertisement filtering.", true),
        new Entry("adblock-plus", "{d10d0bf8-f5b5-c8b4-a8b2-2b9879e08c5d}", "Adblock Plus", "Ads & trackers", "Alternative ad blocker; review acceptable-ads settings.", true),
        new Entry("adblocker-ultimate", "adblockultimate@adblockultimate.net", "AdBlocker Ultimate", "Ads & trackers", "Alternative ad blocker. May overlap with Shields.", true),
        new Entry("privacy-badger17", "jid1-MnnxcxisBPnSXQ@jetpack", "Privacy Badger", "Privacy & security", "Tracker protection. May change browser privacy settings.", true),
        new Entry("noscript", "{73a6fe31-595d-460b-a920-fcc0f8843232}", "NoScript Security Suite", "Privacy & security", "Fine-grained scripting controls; may break websites.", true),
        new Entry("clearurls", "{74145f27-f039-47ce-a470-a662b129930a}", "ClearURLs", "Privacy & security", "Removes tracking parameters. Overlaps with built-in clean links.", true),
        new Entry("decentraleyes", "jid1-BoFifL9Vbdl2zQ@jetpack", "Decentraleyes", "Privacy & security", "Local alternatives for selected CDN resources.", true),
        new Entry("foxyproxy-standard", "foxyproxy@eric.h.jung", "FoxyProxy Standard", "Privacy & security", "Review only: proxy permissions can interfere with Tor; not installable in Lab.", false),
        new Entry("private-relay", "private-relay@firefox.com", "Firefox Relay", "Privacy & security", "Email aliases; requires an external Mozilla account.", true),
        new Entry("video-background-play-fix", "video-bg-play@timdream.org", "Video Background Play Fix", "Video", "Background video tool; may alter fullscreen behavior.", true),
        new Entry("youtube-high-definition", "{7b1bf0b6-a1b9-42b0-b75d-252036438bdc}", "YouTube High Definition", "Video", "Player resolution and playback preferences.", true),
        new Entry("dearrow", "deArrow@ajay.app", "DeArrow - Better Titles and Thumbnails on YouTube", "Video", "Community titles and thumbnails; uses an external service.", true),
        new Entry("sponsorblock", "sponsorBlocker@ajay.app", "SponsorBlock - Skip Sponsorships on YouTube", "Video", "Community sponsor segments; overlaps with built-in skipping.", true),
        new Entry("darkreader", "addon@darkreader.org", "Dark Reader", "Reading & tools", "Dark website styling; may overlap with built-in dark pages.", true),
        new Entry("search_by_image", "{2e5ff8c8-32fe-46d0-9fc8-6b8986621f3c}", "Search by Image", "Reading & tools", "Reverse image search; selected images may be sent to external services.", true),
        new Entry("read-aloud", "{ddc62400-f22d-4dd3-8b4a-05837de53c2e}", "Read Aloud: A Text to Speech Voice Reader", "Reading & tools", "Text-to-speech; selected speech service may receive text.", true),
        new Entry("view-page-archive", "{d07ccf11-c0cd-4938-a265-2a4d6ad01189}", "Web Archives", "Reading & tools", "Find archived pages; sends page addresses to archive services.", true),
        new Entry("tomato-clock", "jid1-Kt2kYYgi32zPuw@jetpack", "Tomato Clock - A Simple Pomodoro Timer", "Reading & tools", "Pomodoro productivity timer.", true),
        new Entry("google-search-fixer", "{58c32ac4-0d6c-4d6f-ae2c-96aaf8ffcb66}", "Google Search Fixer", "Reading & tools", "Google-specific user-agent override; may alter fingerprint and layout.", true),
    };
    static List<Entry> search(String query) {
        String q=query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<>();
        for (Entry e : ENTRIES) if ((e.label()+" "+e.group+" "+e.slug).toLowerCase(Locale.ROOT).contains(q)) result.add(e);
        return result;
    }
    static List<Entry> ranked(String query, String category, int level) {
        List<Entry> out = search(query);
        out.removeIf(e -> (category!=null&&!GROUPS[0].equals(category)&&!e.group.equals(category)) || (level!=0&&e.rank!=level));
        out.sort(java.util.Comparator.comparingInt((Entry e)->java.util.Arrays.asList(GROUPS).indexOf(e.group)).thenComparingInt(e->e.rank));
        return out;
    }
    static boolean packageUrl(String url) {
        return url != null && url.length() <= 2048 && url.matches(
            "https://addons\\.mozilla\\.org/firefox/downloads/file/[0-9]+/[A-Za-z0-9._~+-]+\\.xpi");
    }
    static boolean optionsUrl(String base,String target) {
        if(base==null || target==null || !base.matches("moz-extension://[a-fA-F0-9-]+/") || !target.startsWith(base)) return false;
        try {
            java.net.URI b=java.net.URI.create(base), t=java.net.URI.create(target);
            return "moz-extension".equals(t.getScheme()) && b.getAuthority().equals(t.getAuthority()) &&
                t.getRawUserInfo()==null && t.getPort()==-1;
        } catch(IllegalArgumentException ex){return false;}
    }
    static boolean proxyPermission(String[] permissions) {
        if (permissions != null) for (String p : permissions) if ("proxy".equals(p)) return true;
        return false;
    }
    // AMO currently returns min/max such as 128.0 and *. Fail closed on unknown formats.
    static boolean supports162(String min,String max) {
        return validBound(min,false) && validBound(max,true) && compare(min,"162.0",false)<=0 &&
            ("*".equals(max) || compare(max,"162.0",true)>=0);
    }
    private static boolean validBound(String v,boolean max) {
        return v!=null && v.length()<40 && (max && "*".equals(v) || v.matches(max ? "[0-9]{1,5}(\\.[0-9]{1,5}){0,3}(\\.\\*)?" : "[0-9]{1,5}(\\.[0-9]{1,5}){0,3}"));
    }
    private static int compare(String a,String b,boolean upper) {
        String[] aa=a.split("\\."), bb=b.split("\\.");
        for(int i=0;i<Math.max(aa.length,bb.length);i++){
            int x=i<aa.length ? ("*".equals(aa[i]) ? 999999 : Integer.parseInt(aa[i])) : 0;
            int y=i<bb.length ? Integer.parseInt(bb[i]) : 0;
            if(x!=y)return Integer.compare(x,y);
        }
        return 0;
    }
}
