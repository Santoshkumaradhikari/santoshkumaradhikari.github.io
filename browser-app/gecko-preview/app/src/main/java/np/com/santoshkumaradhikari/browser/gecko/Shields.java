// Copied from browser-app/src/.../Shields.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Shields: blocks ads and trackers, in four levels.
 *  0 Off · 1 Standard (other companies' ad and tracker domains; the site's own files always load)
 *  2 Aggressive (also the site's own tracker sub-domains, hides ad boxes and cookie pop-ups)
 *  3 Maximum (also every rule of the downloaded filter lists: ad addresses on any server and ad boxes they name),
 *  4 Extreme (8 more AdGuard lists, other companies' servers named like ads), 5 Extreme+ (also the lists uBlock Origin
 *  and Brave use, and the site's own sub-domains named like ads).
 * Lists: our built-in list (assets/blocklist.txt) plus free lists the person downloads on the phone from their makers.
 * They are not shipped inside the app. Domains are kept as 64-bit fingerprints in a sorted array, so even
 * 500,000 domains use only about 4 MB of memory.
 */
public final class Shields {
    /** id, name, URL, licence, format ("hosts" = domain list, "abp" = Adblock Plus filter rules) */
    private static final String[][] CORE_LISTS = {
            {"easylist", "EasyList", "https://easylist.to/easylist/easylist.txt", "GPL-3.0 / CC BY-SA 3.0", "abp"},
            {"easyprivacy", "EasyPrivacy", "https://easylist.to/easylist/easyprivacy.txt", "GPL-3.0 / CC BY-SA 3.0", "abp"},
            {"adguard", "AdGuard Base filter", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_2_Base/filter.txt", "GPL-3.0", "abp"},
            {"adguardmobile", "AdGuard Mobile Ads filter", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_11_Mobile/filter.txt", "GPL-3.0", "abp"},
            {"indian", "IndianList (Indian languages and Nepali)", "https://easylist-downloads.adblockplus.org/indianlist.txt", "EasyList project", "abp"},
            {"hagezi", "HaGeZi Multi PRO", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/pro-onlydomains.txt", "GPL-3.0", "hosts"},
            {"steven", "Steven Black Unified hosts", "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts", "MIT", "hosts"},
            {"oisd", "OISD small", "https://raw.githubusercontent.com/sjhgvr/oisd/main/domainswild2_small.txt", "GPL-3.0", "hosts"},
            {"adaway", "AdAway default hosts", "https://adaway.org/hosts.txt", "CC BY 3.0", "hosts"},
            {"anudeep", "AdServers by anudeepND", "https://raw.githubusercontent.com/anudeepND/blacklist/master/adservers.txt", "MIT", "hosts"},
            // Extreme level only
            {"agdns", "AdGuard DNS filter", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_15_DnsFilter/filter.txt", "GPL-3.0", "abp", "x"},
            {"agtrack", "AdGuard Tracking Protection", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_3_Spyware/filter.txt", "GPL-3.0", "abp", "x"},
            {"agsocial", "AdGuard Social media", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_4_Social/filter.txt", "GPL-3.0", "abp", "x"},
            {"agcookies", "AdGuard Cookie Notices", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_18_Annoyances_Cookies/filter.txt", "GPL-3.0", "abp", "x"},
            {"agpopups", "AdGuard Popups", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_19_Annoyances_Popups/filter.txt", "GPL-3.0", "abp", "x"},
            {"agappbanners", "AdGuard Mobile App Banners", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_20_Annoyances_MobileApp/filter.txt", "GPL-3.0", "abp", "x"},
            {"agother", "AdGuard Other Annoyances", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_21_Annoyances_Other/filter.txt", "GPL-3.0", "abp", "x"},
            {"agwidgets", "AdGuard Widgets", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_22_Annoyances_Widgets/filter.txt", "GPL-3.0", "abp", "x"},
            // Maximum and up: the lists Brave turns on by default (uBlock Origin's main lists and Brave's own), as Brave Shields uses them.
            // The rest are Extreme+ only.
            {"ubo", "uBlock filters – Ads", "https://ublockorigin.github.io/uAssets/filters/filters.txt", "GPL-3.0", "abp"},
            {"uboprivacy", "uBlock filters – Privacy", "https://ublockorigin.github.io/uAssets/filters/privacy.txt", "GPL-3.0", "abp"},
            {"ubobadware", "uBlock filters – Badware risks", "https://ublockorigin.github.io/uAssets/filters/badware.txt", "GPL-3.0", "abp", "xp"},
            {"uboquick", "uBlock filters – Quick fixes", "https://ublockorigin.github.io/uAssets/filters/quick-fixes.txt", "GPL-3.0", "abp"},
            {"ubounbreak", "uBlock filters – Unbreak", "https://ublockorigin.github.io/uAssets/filters/unbreak.txt", "GPL-3.0", "abp"},
            {"uboannoy", "uBlock filters – Annoyances", "https://ublockorigin.github.io/uAssets/filters/annoyances.txt", "GPL-3.0", "abp", "xp"},
            {"plowe", "Peter Lowe's ad and tracking server list", "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext", "Free list by Peter Lowe (pgl.yoyo.org)", "hosts", "xp"},
            {"urlhaus", "Online Malicious URL Blocklist (URLhaus)", "https://malware-filter.gitlab.io/urlhaus-filter/urlhaus-filter-ag-online.txt", "malware-filter project, data from abuse.ch URLhaus", "abp", "xp"},
            {"bravefp", "Brave – first-party ads and trackers", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-firstparty.txt", "MPL-2.0", "abp"},
            {"braveunbreak", "Brave – Unbreak", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-unbreak.txt", "MPL-2.0", "abp"},
            {"braveregional", "Brave – regional ads and trackers", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-firstparty-regional.txt", "MPL-2.0", "abp", "pro"},
            {"bravecname", "Brave – first-party tracker aliases", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-firstparty-cname.txt", "MPL-2.0", "abp", "pro"},
            {"trackerdb", "Ghostery TrackerDB", "https://github.com/ghostery/trackerdb/releases/latest/download/trackerdb.txt", "CC BY-NC-SA 4.0", "trackerdb", "pro"},
            {"ag_de", "AdGuard German filter", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_6_German/filter.txt", "GPL-3.0", "abp", "pro", "manual"},
            {"ag_es", "AdGuard Spanish filter", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_9_Spanish/filter.txt", "GPL-3.0", "abp", "pro", "manual"},
            {"ag_fr", "AdGuard French filter", "https://raw.githubusercontent.com/AdguardTeam/FiltersRegistry/master/filters/filter_16_French/filter.txt", "GPL-3.0", "abp", "pro", "manual"},
    };
    public static final String[][] LISTS = LabFilterCatalogue.append(CORE_LISTS);
    public static final int MAXIMUM = 3, EXTREME = 4, EXTREME_PLUS = 5, PRO = 6;
    static volatile long[] unsafePaths=new long[0];
    static volatile long[] trackers = new long[0];

    // Ownership records alone do not establish tracking. Require an explicit filter.
    static long[] parseTrackers(InputStream stream) throws IOException {
        Fp ids = new Fp();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(stream,"UTF-8"))) {
            String line;
            boolean eligible = false;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("!")) {
                    eligible = line.endsWith(" trackerdb_filter") &&
                        (line.contains(" trackerdb_category:advertising ") ||
                         line.contains(" trackerdb_category:site_analytics ") ||
                         line.contains(" trackerdb_category:pornvertising "));
                    continue;
                }
                if (!eligible) continue;
                eligible = false;
                if (line.endsWith("$3p") || line.endsWith("$third-party")) line = line.substring(0,line.indexOf('$'));
                line = line.toLowerCase(java.util.Locale.ROOT);
                if (!line.startsWith("||") || !line.endsWith("^") || line.length()>258) continue;
                String host = domainOf(line);
                if (host!=null && line.equals("||"+host+"^")) ids.add(fp(host));
            }
        }
        return ids.done();
    }

    // Store exact host/path fingerprints instead of scanning thousands of rules for the same CDN.
    static int readPaths(InputStream stream,Fp domains,Fp paths) throws IOException {
        int n=0;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"))) {
            String line;
            while((line=reader.readLine())!=null) {
                if(!line.startsWith("||") || !line.endsWith("^$all") || line.length()<9) continue;
                String target=line.substring(2,line.length()-5);
                int slash=target.indexOf('/');
                String host=slash<0?target:target.substring(0,slash);
                if(!host.equals(domainOf(host))) continue;
                if(slash<0) domains.add(fp(host)); else paths.add(fp(target));
                n++;
            }
        }
        return n;
    }
    static boolean unsafePath(String host,String url) {
        int start=url.indexOf("://");
        if(start<0) return false;
        int path=url.indexOf('/',start+3);
        if(path<0) return false;
        String key=host+url.substring(path);
        int q=key.indexOf('?');
        return has(unsafePaths,key) || (q>0 && has(unsafePaths,key.substring(0,q)));
    }
    static int decision(int level,String page,String h,String address) {
        return decide(level,page,h,address,0)==0 ? 0 : 1;
    }

    static final String[] reasons={"Allowed","Domain list","TrackerDB","Ad URL","URL list","Filter rule","Ad hostname","Custom host","Social embed"};
    /** Lists that only protect privacy (trackers, analytics, social trackers). Adblock-only mode (GeckoView edition) leaves them out. */
    static final Set<String> PRIVACY_ONLY = new HashSet<String>(java.util.Arrays.asList("easyprivacy", "uboprivacy", "agtrack", "agsocial", "trackerdb", "bravecname"));
    static volatile Set<String> manual=java.util.Collections.emptySet();
    static Set<String> parseManual(String text) {
        Set<String> result=new java.util.TreeSet<>();
        if(text.length()>8192) throw new IllegalArgumentException();
        for(String raw:text.split("[,\\s]+")) {
            if(raw.isEmpty()) continue;
            String h=SiteDomains.canonical(raw);
            if(h.length()>253 || !h.equals(domainOf(h)) || h.startsWith(".") || h.contains("_") || result.size()>=100)
                throw new IllegalArgumentException();
            result.add(h);
        }
        return java.util.Collections.unmodifiableSet(result);
    }
    static int decide(int level,String page,String h,String address,int kind) {
        if(level==0 || page.isEmpty() || h.isEmpty()) return 0;
        if(manual.contains(h)) return 7;
        String site=SiteDomains.base(page), requestSite=SiteDomains.base(h);
        boolean third=!requestSite.equals(site);
        int reason=(third ? isBlocked(h) : level>=2 && isBlocked(h,site)) ? 1 : 0;
        String url=address.toLowerCase(java.util.Locale.ROOT);
        if(level<MAXIMUM) return (level==2 || third) && adPath(url) ? 3 : reason;
        Filters f=Filters.cur;
        if(f.pageAllowed(page)) return 0;
        if(level>=EXTREME_PLUS && unsafePath(h,address)) reason=4;
        if(reason==0 && adPath(url)) reason=3;
        if(reason==0 && ((level>=EXTREME && third) || (level>=EXTREME_PLUS && !h.equals(page))) && adWordHost(h)) reason=6;
        if(level>=PRO && trackerMatch(trackers,h,requestSite,third)) reason=2;
        if(reason!=0) return f.allowed(url,h,page,third,kind)?0:reason;
        return f.check(url,h,page,third,kind)>0 ? 5 : 0;
    }
    /** Scriptlets for a frame on host h inside page (both canonical hosts), as JSON, or null. Maximum and up. */
    static String scriptlets(int level, String page, String h) {
        if (level < MAXIMUM || page == null || h == null || page.isEmpty() || h.isEmpty()) return null;
        Filters f = Filters.cur;
        if (f.pageAllowed(page)) return null;
        return f.scriptletsFor(h, SiteDomains.base(h));
    }
    static boolean adPath(String url) {
        int start=url.indexOf("://");
        if(start<0) return false;
        int slash=url.indexOf('/',start+3);
        if(slash<0) return false;
        int q=url.indexOf('?',start+3);
        int fragment=url.indexOf('#',start+3);
        int end=q<0 ? url.length() : q;
        if(fragment>=0) end=Math.min(end,fragment);
        if(end<=slash) return false;
        if(url.charAt(end-1)=='/') end--;
        String path=url.substring(slash,end);
        return path.endsWith("/ads/banner.js") || path.endsWith("/ads/loader.js")
            || path.endsWith("/ads/vast.xml") || path.endsWith("/ads/vmap.xml")
            || path.endsWith("/video-ads/vast") || path.endsWith("/gampad/ads")
            || path.endsWith("/pagead/ads") || path.endsWith("/pagead/interaction")
            || path.endsWith("/api/stats/ads") || path.endsWith("/adsbygoogle.js");
    }
    static boolean trackerMatch(long[] ids, String host, String base, boolean third) {
        if (!third || ids.length==0 || base.isEmpty()) return false;
        host = SiteDomains.canonical(host);
        if (!host.equals(base) && !host.endsWith("." + base)) return false;
        while (true) {
            if (has(ids,host)) return true;
            if (host.equals(base)) return false;
            int dot = host.indexOf('.');
            if (dot<0) return false;
            host=host.substring(dot+1);
        }
    }

    /** The lowest Shields level that uses this list: 3 Maximum, 4 Extreme ("x"), 5 Extreme+ ("xp"). */
    static int tier(String[] l) {
        if (l.length > 5 && "pro".equals(l[5])) return PRO;
        if (l.length > 5 && "xp".equals(l[5])) return EXTREME_PLUS;
        if (l.length > 5 && "x".equals(l[5])) return EXTREME;
        return MAXIMUM;
    }

    static boolean chosen(Context c, String[] l) {
        String family=LabFilterCatalogue.family(l);
        if (family.isEmpty()) return true;
        String choice=prefs(c).getString("list_family_"+family,family);
        return l[0].equals(choice);
    }
    static boolean eligible(Context c, String[] l, int level, boolean adsOnly) {
        if (!chosen(c,l)) return false;
        if (adsOnly && (PRIVACY_ONLY.contains(l[0]) || LabFilterCatalogue.privacy(l))) return false;
        return !(LabFilterCatalogue.extra(l) || tier(l)>=EXTREME) || tier(l)<=level;
    }
    static long extraBytes(Context c,String except) {
        long n=0;
        for(String[] l:LISTS) if(LabFilterCatalogue.extra(l)&&!l[0].equals(except)) n+=file(c,l[0]).length();
        return n;
    }

    static boolean extremeOnly(String[] l) { return tier(l) >= EXTREME; }

    /** Extreme level: also blocks other companies' servers whose name starts with a clear ad or tracking word
     *  (ads.example.com, pagead2..., tracker...). A few sites may break; turn Shields off for them. */
    static final java.util.Set<String> AD_WORDS = new java.util.HashSet<String>(java.util.Arrays.asList(
            "ad", "ads", "adserver", "adservice", "adservices", "adsrv", "adx", "adtech", "pagead", "pagead2", "ads-api",
            "track", "tracker", "tracking", "pixel", "analytics", "telemetry", "beacon", "doubleclick", "banners"));

    public static boolean adWordHost(String host) {
        if (host == null) return false;
        int d = host.indexOf('.');
        return d > 0 && AD_WORDS.contains(host.substring(0, d));
    }

    static volatile long[] dom = new long[0];                  // sorted fingerprints of blocked domains
    static volatile Set<String> allow = new HashSet<String>();   // sites where Shields are off (replaced, never changed in place: safe across threads)
    static final Map<String, Integer> sizes = new HashMap<String, Integer>();
    static volatile boolean loaded = false;
    static int builtIn = 0;
    static volatile boolean busy = false;                     // a list is downloading

    /** CSS that hides common ad boxes (cosmetic filtering). */
    public static final String CSS = "ins.adsbygoogle,[id^='google_ads_'],[id^='div-gpt-ad'],[data-google-query-id],.adsbygoogle,"
            + "iframe[src*='doubleclick.net'],iframe[src*='googlesyndication'],[class^='ad-slot'],[class*=' ad-slot'],"
            + ".ad-banner,.ad-container,.ad-wrapper,.advertisement,.sponsored-ad,.trc_rbox_container,.OUTBRAIN,"
            + "[id^='taboola-'],[id*='-taboola'],.taboola,[data-ad-slot],[data-ad-unit],amp-ad,amp-embed[type='taboola'],[data-ad-client][data-ad-slot],.ad-placement,.video-ad-banner,.ad-leaderboard,[data-ad-unit-id],.ad-inserter-wrapper,.sticky-ad-container"
            + "{display:none!important}";

    /** CSS that hides common cookie-consent pop-ups (Aggressive level). Hiding a prompt expresses no consent decision. */
    public static final String COOKIE_CSS = "#onetrust-banner-sdk,#onetrust-consent-sdk,.onetrust-pc-dark-filter,#CybotCookiebotDialog,"
            + "#CybotCookiebotDialogBodyUnderlay,.qc-cmp2-container,#qc-cmp2-container,.cc-window,.cc-banner,#cookie-law-info-bar,"
            + "#cookie-notice,.cmplz-cookiebanner,#usercentrics-root,.fc-consent-root,[id^='sp_message_container'],"
            + "#didomi-host,.didomi-popup-open .didomi-popup-backdrop,#truste-consent-track,.osano-cm-dialog,#cookiescript_injected"
            + "{display:none!important}";

    /** Script for the Aggressive level: if a cookie pop-up was hidden, let the page scroll again. */
    public static final String COOKIE_JS = "(function(){try{var q='#onetrust-banner-sdk,#CybotCookiebotDialog,.qc-cmp2-container,#usercentrics-root,"
            + ".fc-consent-root,[id^=\"sp_message_container\"],#didomi-host';if(document.querySelector(q)){"
            + "document.documentElement.style.setProperty('overflow','auto','important');"
            + "if(document.body){document.body.style.setProperty('overflow','auto','important');"
            + "document.body.classList.remove('didomi-popup-open');}}}catch(e){}})()";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nb", 0); }

    /** 0 Off, 1 Standard, 2 Aggressive, 3 Maximum. Version 1.0 had an on/off switch called "shields". */
    public static int level(Context c) {
        SharedPreferences p = prefs(c);
        return Math.max(0, Math.min(PRO, p.getInt("level", p.getBoolean("shields", true) ? 1 : 0)));
    }

    /** Growable list of domain fingerprints, sorted and de-duplicated at the end. */
    static final class Fp {
        long[] a = new long[512];
        int n = 0;
        void add(long v) { if (n == a.length) a = java.util.Arrays.copyOf(a, n * 2); a[n++] = v; }
        long[] done() {
            long[] b = java.util.Arrays.copyOf(a, n);
            java.util.Arrays.sort(b);
            int k = 0;
            for (int i = 0; i < b.length; i++) if (i == 0 || b[i] != b[i - 1]) b[k++] = b[i];
            return java.util.Arrays.copyOf(b, k);
        }
    }

    /** 64-bit FNV-1a fingerprint of a domain name. */
    static long fp(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) { h ^= s.charAt(i); h *= 0x100000001b3L; }
        return h;
    }

    private static boolean complete;
    static void bootstrap(Context c) {
        if (loaded) return;
        synchronized (Shields.class) {
        if (loaded) return;
        Fp initial=new Fp();
        try {
            manual=parseManual(prefs(c).getString("manual_hosts",""));
            builtIn=read(c.getAssets().open("blocklist.txt"),initial,null);
            dom=initial.done();
            readAllow(c);
            loaded=true;
        } catch (Exception ignored) { }
    }
    }
    public static synchronized void load(Context c) {
        if (complete) return;
        Fp f = new Fp();
        Filters fl = new Filters();
        Map<String, Integer> sz = new HashMap<String, Integer>();
        try { builtIn = read(c.getAssets().open("blocklist.txt"), f, null); } catch (Exception ignored) { }
        File old = new File(c.getFilesDir(), "hosts.txt");                 // 1.0 kept Steven Black's list here
        if (old.exists()) old.renameTo(file(c, "steven"));
        boolean rulesOk = true;
        int lv = level(c);
        long[] extra = new long[0];
        Fp paths=new Fp();
        boolean adblockOnly = prefs(c).getBoolean("adblock_only", false);
        for (String[] l : LISTS) {
            File fi = file(c, l[0]);
            if (!fi.exists()) continue;
            if (!eligible(c,l,lv,adblockOnly)) continue;
            if ("trackerdb".equals(l[0])) {
                try {
                    extra = parseTrackers(new FileInputStream(fi));
                    sz.put(l[0],extra.length);
                } catch (IOException ignored) { }
                continue;
            }
            if ("urlhaus".equals(l[0])) {
                try { sz.put(l[0], readPaths(new FileInputStream(fi),f,paths)); }
                catch(IOException | OutOfMemoryError e) { paths=new Fp(); CrashLog.note(c,"URL list unavailable"); }
                continue;
            }
            try { sz.put(l[0], read(new FileInputStream(fi), f, "abp".equals(l[4]) && rulesOk ? fl : null)); }
            catch (OutOfMemoryError oom) {
                // Phone with little memory: keep the domain lists, drop the extra Maximum rules
                rulesOk = false;
                fl = new Filters();
                System.gc();
                CrashLog.note(c, "not enough memory for all filter rules; Maximum uses domain lists only");
            } catch (Exception ignored) { }
        }
        long[] d;
        try { d = f.done(); } catch (OutOfMemoryError oom) { d = dom; CrashLog.note(c, "not enough memory to update the block lists"); }
        try { unsafePaths=paths.done(); }
        catch(OutOfMemoryError oom) { CrashLog.note(c,"Could not refresh URL index"); }
        trackers = extra;
        dom = d;
        if(rulesOk) fl.finishPixels();
        Filters.cur = rulesOk ? fl : new Filters();
        synchronized (sizes) { sizes.clear(); sizes.putAll(sz); }
        readAllow(c);
        complete=true;
        loaded=true;
    }
    private static void readAllow(Context c) {
        synchronized (siteLock) {
        Set<String> al = new HashSet<String>();
        String a = prefs(c).getString("allow", "");
        for (String s : a.split(",")) if (s.length() > 0) al.add(s);
        allow = al;
        }
    }

    static File file(Context c, String id) { return new File(c.getFilesDir(), "list_" + id + ".txt"); }

    /**
     * Reads any common list format line by line: plain domains, hosts files ("0.0.0.0 domain"), wildcard ("*.domain")
     * and adblock-style domain rules ("||domain^"). With rules != null, every other filter rule goes there too.
     * Returns how many domains the list has.
     */
    static int read(InputStream in, Fp f, Filters rules) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"), 65536);
        int n = 0;
        String line;
        try {
            while ((line = r.readLine()) != null) {
                // Compact the large unanchored tracking pixel host list separately.
                if (rules!=null && line.endsWith("$image") && line.indexOf('$')==line.length()-6) {
                    String h=line.substring(0,line.length()-6);
                    if(h.equals(domainOf(h))) { rules.addPixel(h); continue; }
                }
                String d = domainOf(line);
                if (d != null) { f.add(fp(d)); n++; }
                else if (rules != null) rules.add(line);
            }
        } finally { r.close(); }
        return n;
    }

    /** The domain a line blocks completely, or null if the line is something else (comment, rule with options, path...). */
    static String domainOf(String line) {
        line = line.trim();
        if (line.length() < 4) return null;
        char c0 = line.charAt(0);
        if (c0 == '#' || c0 == '!' || c0 == '[' || c0 == '@') return null;
        if (line.indexOf("##") >= 0 || line.indexOf("#@#") >= 0 || line.indexOf('$') >= 0) return null;
        int h = line.indexOf('#');
        if (h > 0) {
            char before = line.charAt(h - 1);
            if (before != ' ' && before != '\t') return null;      // "site#?#..." style rules, not a "# comment"
            line = line.substring(0, h).trim();
        }
        String d = line;
        int sp = indexOfSpace(line);
        if (sp > 0) {
            String ip = line.substring(0, sp);
            if (ip.equals("0.0.0.0") || ip.equals("127.0.0.1") || ip.equals("::") || ip.equals("::1")) d = line.substring(sp).trim();
            sp = indexOfSpace(d);
            if (sp > 0) d = d.substring(0, sp);
        }
        if (d.startsWith("||")) d = d.substring(2);
        if (d.endsWith("^")) d = d.substring(0, d.length() - 1);
        if (d.startsWith("*.")) d = d.substring(2);
        if (d.startsWith(".")) d = d.substring(1);
        d = d.toLowerCase(java.util.Locale.ROOT);
        if (d.indexOf('.') < 1 || d.equals("0.0.0.0") || d.endsWith(".localdomain") || d.equals("localhost")) return null;
        char prev = '.';
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            boolean an = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
            if (c == '.') { if (prev == '.' || prev == '-') return null; }       // no empty labels, no "-."
            else if (c == '-') { if (prev == '.') return null; }                   // no ".-" or leading "-"
            else if (!an) return null;
            prev = c;
        }
        if (prev == '.' || prev == '-') return null;
        return d;
    }

    static int indexOfSpace(String s) {
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == ' ' || c == '\t') return i; }
        return -1;
    }

    static String text(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int r;
        try { while ((r = in.read(buf)) > 0) bo.write(buf, 0, r); } finally { in.close(); }
        return new String(bo.toByteArray(), "UTF-8");
    }

    static boolean has(long[] a, String host) { return java.util.Arrays.binarySearch(a, fp(host)) >= 0; }

    /** True when this host or one of its parent domains is on a list (never matches a bare "com" or "np"). */
    public static boolean isBlocked(String host) { return isBlocked(host, null); }

    /** Same, but stops before reaching stopAt (used to block only a site's own tracker sub-domains). */
    public static boolean isBlocked(String host, String stopAt) {
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.ROOT);
        long[] a = dom;
        while (true) {
            if (stopAt != null && host.equals(stopAt)) return false;
            if (has(a, host)) return true;
            int dot = host.indexOf('.');
            if (dot < 0 || dot == host.length() - 1) return false;
            host = host.substring(dot + 1);
            if (host.indexOf('.') < 0) return false;
        }
    }

    public static String site(String host) {
        if (host == null) return "";
        host = host.toLowerCase(java.util.Locale.ROOT);
        if (host.startsWith("www.")) host = host.substring(4);
        return host;
    }

    public static boolean onFor(Context c, String host) {
        if (level(c) == 0) return false;
        return !allow.contains(site(host));
    }

    static final Object siteLock = new Object();   // separate from the list loader, so the screen never waits for it

    public static void setSite(Context c, String host, boolean on) {
        synchronized (siteLock) { setSite0(c, host, on); }
    }

    static void setSite0(Context c, String host, boolean on) {
        String s = site(host);
        if (s.length() == 0) return;
        Set<String> al = new HashSet<String>(allow);
        if (on) al.remove(s); else al.add(s);
        allow = al;
        StringBuilder b = new StringBuilder();
        for (String x : al) { if (b.length() > 0) b.append(','); b.append(x); }
        prefs(c).edit().putString("allow", b.toString()).apply();
    }

    public static int count() { return dom.length; }

    public static String[] list(String id) {
        for (String[] l : LISTS) if (l[0].equals(id)) return l;
        return null;
    }

    /** Downloads one list from its maker (background thread) and reloads. Returns the new total, or -1. */
    public static int download(Context c, String id) {
        if (!beginUpdate()) return -2;
        try {
            if (fetch(c,id) < 0) return -1;
            String family=LabFilterCatalogue.family(list(id));
            if(!family.isEmpty()) prefs(c).edit().putString("list_family_"+family,id).apply();
            prefs(c).edit().remove("removed_" + id).apply();
            reload(c);
            return count();
        } finally { busy = false; }
    }

    private static final Object updateLock = new Object();
    static boolean beginUpdate() {
        synchronized (updateLock) {
            if (busy) return false;
            busy = true;
            return true;
        }
    }

    static final int MAX_BYTES = 16 * 1024 * 1024;
    static int limit(String id) {
        return "agtrack".equals(id) || "urlhaus".equals(id) || "hz_tif".equals(id) || "hz_nrd".equals(id) ? 32*1024*1024 : MAX_BYTES;
    }
    // Keep only complete lines. An oversized rule must never turn into a shorter, broader rule.
    interface Source { InputStream open(String name) throws IOException; }
    static class Intake {
        final int limit;
        final Source includes;
        final Set<String> visited=new HashSet<>();
        int total, skipped;
        Intake(int max, Source source) { limit=max; includes=source; }
        void copy(InputStream stream, java.io.OutputStream dest,int depth) throws IOException {
            try (InputStream in=new java.io.BufferedInputStream(stream,32768)) {
                byte[] line=new byte[16384], buf=new byte[32768];
                int n, used=0;
                while ((n=in.read(buf))!=-1) {
                    if ((total+=n)>limit) throw new IOException("File limit");
                    for(int i=0;i<n;i++) {
                        byte b=buf[i];
                        if(b==0) throw new IOException("Invalid data");
                        if(b==10 || b==13) { emit(line,used,dest,depth); used=0; }
                        else if(used<line.length) line[used++]=b;
                        else used=line.length+1;
                    }
                }
                emit(line,used,dest,depth);
            }
        }
        void emit(byte[] data,int n,java.io.OutputStream out,int depth) throws IOException {
            if(n==0) return;
            if(n>data.length) { if(++skipped>128) throw new IOException("Too many long lines"); return; }
            if(includes!=null && data[0]=='!') {
                String line=new String(data,0,n,"UTF-8");
                if(line.startsWith("!#include ")) {
                    String name=line.substring(10).trim();
                    if(depth>=3 || !name.matches("[A-Za-z0-9_-]{1,80}\\.txt") || visited.size()>=24)
                        throw new IOException("Invalid include");
                    if(visited.add(name)) copy(includes.open(name),out,depth+1);
                    return;
                }
            }
            out.write(data,0,n); out.write(10);
        }
    }
    static InputStream openList(String url,boolean include,int cap) throws IOException {
        if (!LabPrivacy.safeListRedirect(url, url)) throw new IOException("Insecure filter source");
        HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();
        try {
            con.setInstanceFollowRedirects(false);
            if (!include) {
                for (int hops = 0; ; hops++) {
                    con.setConnectTimeout(15000);
                    con.setReadTimeout(60000);
                    con.setRequestProperty("User-Agent","NepalBrowser/"+GeckoBrowserActivity.VERSION);
                    int status = con.getResponseCode();
                    if (status < 300 || status >= 400) break;
                    String location = con.getHeaderField("Location");
                    if (hops >= 4 || location == null) throw new IOException("Filter redirect limit");
                    String next = new URL(con.getURL(), location).toExternalForm();
                    if (!LabPrivacy.safeListRedirect(con.getURL().toExternalForm(), next)) throw new IOException("Untrusted filter redirect");
                    con.disconnect();
                    con = (HttpURLConnection)new URL(next).openConnection();
                    con.setInstanceFollowRedirects(false);
                }
                // Keep the accepted connection in a final variable for the closing wrapper.
                final HttpURLConnection verified = con;
                if (verified.getResponseCode() != 200 || verified.getContentLength() > cap) throw new IOException("Source unavailable or too large");
                return new java.io.FilterInputStream(verified.getInputStream()) {
                    public void close() throws IOException { try { super.close(); } finally { verified.disconnect(); } }
                };
            }
            con.setConnectTimeout(15000);
            con.setReadTimeout(60000);
            con.setRequestProperty("User-Agent","NepalBrowser/"+GeckoBrowserActivity.VERSION);
            if(con.getResponseCode()!=200 || !"https".equalsIgnoreCase(con.getURL().getProtocol())
                    || con.getContentLength()>cap) throw new IOException("Source unavailable or too large");
            final HttpURLConnection accepted = con;
            return new java.io.FilterInputStream(accepted.getInputStream()) {
                public void close() throws IOException {try { super.close(); } finally {accepted.disconnect();}}
            };
        } catch(IOException e){con.disconnect();throw e;}
    }
    static boolean validList(InputStream source, boolean abp) throws IOException { return validList(source,abp,25); }
    static boolean validList(InputStream source, boolean abp,int minimum) throws IOException {
        java.util.Set<String> seen = new java.util.HashSet<>();
        Filters sample = new Filters();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(source, "UTF-8"))) {
            String s;
            while ((s = reader.readLine()) != null) {
                if (s.length() > 16384 || s.indexOf(0) >= 0) return false;
                s = s.trim();
                if (s.startsWith("<") || s.startsWith("{")) return false;
                if (seen.size() >= minimum || s.isEmpty() || s.startsWith("!") || seen.contains(s)) continue;
                if (domainOf(s) != null) seen.add(s);
                else if (abp && minimum==1 && (s.startsWith("||") || s.startsWith("@@||") || s.contains("##") || s.contains("#@#") || s.contains("#%#//scriptlet(")) && s.length()>=4) {
                    // Small trusted catalogue subscriptions (e.g. a single cosmetic rule) can be legitimate.
                    // This is syntax validation, not proof that the engine can apply the rule.
                    seen.add(s);
                } else if (abp && (s.startsWith("||") || s.startsWith("@@") || s.contains("##") || s.startsWith("/"))) {
                    int n = sample.network + sample.cosmetic;
                    sample.add(s);
                    if (sample.network + sample.cosmetic > n) seen.add(s);
                }
            }
        }
        return seen.size() >= minimum;
    }

    static File previous(Context c,String id) {
        return new File(c.getFilesDir(),"list_"+id+".previous");
    }

    // Keep one previous generation. Never move the active file out of the way.
    static boolean snapshot(File current,File backup) {
        if(!current.isFile() || current.length()>32L*1024*1024) return false;
        File part=new File(backup.getPath()+".part");
        try {
            try (FileInputStream in=new FileInputStream(current); FileOutputStream out=new FileOutputStream(part)) {
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1) out.write(buf,0,n);
                out.getFD().sync();
            }
            return part.length()==current.length() && part.renameTo(backup);
        } catch(IOException e){return false;}
        finally {part.delete();}
    }

    static boolean undo(Context c,String id) {
        if(list(id)==null || !beginUpdate()) return false;
        try {
            File old=previous(c,id);
            if(!old.isFile() || !old.renameTo(file(c,id))) return false;
            prefs(c).edit().putLong("at_"+id,prefs(c).getLong("prev_at_"+id,0))
                .putInt("long_"+id,prefs(c).getInt("prev_long_"+id,0)).remove("err_"+id)
                .putBoolean("hold_"+id,true).apply();
            reload(c);
            return true;
        } finally {busy=false;}
    }

    /** Saves one list to the phone without reloading. 1 = saved, -1 = failed. */
    static int fetch(Context c, String id) {
        String[] l = list(id);
        if (l == null) return -1;
        File tmp=new File(c.getFilesDir(),"list_"+id+".part");
        String reason="Network or file limit";
        try {
            String root="https://ublockorigin.github.io/uAssets/filters/";
            Intake intake=new Intake(limit(id),l[2].startsWith(root)?name->openList(root+name,true,MAX_BYTES):null);
            try(FileOutputStream file=new FileOutputStream(tmp);
                java.io.BufferedOutputStream out=new java.io.BufferedOutputStream(file,32768)) {
                intake.copy(openList(l[2],false,limit(id)),out,0);
                out.flush(); file.getFD().sync();
            }
            reason="Validation failed";
            int minimum=LabFilterCatalogue.minRules(l);
            if(tmp.length()<(minimum==1?1:2000) || tmp.length()>limit(id)) return -1;
            if(LabFilterCatalogue.extra(l)&&!LabFilterCatalogue.withinBudget(extraBytes(c,id),tmp.length())) {
                reason="Optional list storage limit reached (48 MiB). Remove an unused list first.";
                return -1;
            }
            if("trackerdb".equals(id)) {
                if(parseTrackers(new FileInputStream(tmp)).length<100) return -1;
            } else if (!validList(new FileInputStream(tmp),"abp".equals(l[4]),minimum)) return -1;
            reason="Could not save";
            File current=file(c,id);
            if(current.exists()) {
                if(!snapshot(current,previous(c,id))) return -1;
                prefs(c).edit().putLong("prev_at_"+id,prefs(c).getLong("at_"+id,0))
                    .putInt("prev_long_"+id,prefs(c).getInt("long_"+id,0)).apply();
            }
            if(!tmp.renameTo(current)) return -1;
            reason=null;
            prefs(c).edit().putLong("at_"+id,System.currentTimeMillis()).remove("err_"+id).remove("hold_"+id)
                .putInt("long_"+id,intake.skipped).apply();
            return 1;
        } catch(Exception e) { return -1; }
        finally {
            tmp.delete();
            if(reason!=null) prefs(c).edit().putString("err_"+id,reason).apply();
        }
    }

    /** Maximum level: downloads every list that is missing (or older than a week when update is true), then reloads once.
     *  progress gets (done, total) after each list. Returns how many lists failed. */
    public static int downloadAll(Context c, boolean update, Progress progress) {
        return downloadAll(c, update, progress, level(c));
    }

    /** upTo = the Shields level: lists for higher levels are left out. */
    public static int downloadAll(Context c, boolean update, Progress progress, int upTo) {
        if (!beginUpdate()) return -2;
        int failed = 0, done = 0;
        try {
            java.util.List<String> want = new java.util.ArrayList<String>();
            long week = 7L * 24 * 3600 * 1000;
            for (String[] l : LISTS) {
                boolean have = has(c, l[0]);
                // A list you added yourself is kept fresh at every level; missing ones are only fetched for their own level.
                if (!chosen(c,l) || tier(l) > upTo && !(update && have) || prefs(c).getBoolean("removed_" + l[0], false)) continue;
                if (!have && l.length > 6 && "manual".equals(l[6])) continue;
                if (!have || (update && !prefs(c).getBoolean("hold_"+l[0],false) && System.currentTimeMillis() - prefs(c).getLong("at_" + l[0], 0) > LabPrivacy.refreshMillis(l[0]))) want.add(l[0]);
            }
            if (want.isEmpty()) return -3;
            for (String id : want) {
                if (fetch(c, id) < 0) failed++;
                done++;
                if (progress != null) progress.at(done, want.size());
            }
            if (!want.isEmpty()) reload(c);
        } finally { busy = false; }
        return failed;
    }

    public interface Progress { void at(int done, int total); }

    public static boolean remove(Context c, String id) {
        if (list(id) == null || !beginUpdate()) return false;
        try {
            File current = file(c, id);
            if(previous(c,id).exists() && !previous(c,id).delete()) return false;
            if (current.exists() && !current.delete()) return false;
            String family=LabFilterCatalogue.family(list(id));
            if(!family.isEmpty()&&chosen(c,list(id))) prefs(c).edit().remove("list_family_"+family).apply();
            prefs(c).edit().putBoolean("removed_" + id, true).remove("at_" + id).remove("err_"+id).remove("hold_"+id).remove("long_"+id).apply();
            reload(c);
            return true;
        } finally { busy = false; }
    }

    static synchronized void reload(Context c) {
        complete = false;
        load(c);
    }

    public static boolean has(Context c, String id) { return file(c, id).exists(); }

    public static int size(String id) { synchronized (sizes) { Integer n = sizes.get(id); return n == null ? 0 : n; } }

    // ---------- removing tracking tags from links ----------

    static final Set<String> TRACK = new HashSet<String>(java.util.Arrays.asList(
            "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "mc_eid", "mc_cid", "yclid", "igshid", "igsh",
            "twclid", "ttclid", "li_fat_id", "_hsenc", "_hsmi", "mkt_tok", "oly_anon_id", "oly_enc_id", "vero_id", "vero_conv",
            "s_kwcid", "ef_id", "_openstat", "srsltid", "rdt_cid", "epik", "sc_click_id", "irclickid", "gad_source", "gad_campaignid", "mibextid", "gbraid_source", "mc_tc", "wickedid", "zanpid", "tt_campaignid", "vero_conv_id", "fb_action_ids", "fb_action_types", "fb_source", "li_click_id", "oly_enc_id", "s_cid", "gad_adgroupid"));

    // Derived from Brave Software query-filter.json at 7642edefeeb43558d1044815a43551e11b96d5f7.
    // MPL 2.0. Original data and license are included in the assets.
    private static final Set<String> BRAVE_PARAMS = new HashSet<String>(java.util.Arrays.asList(
            "__hsfp", "__hssc", "__hstc", "__s", "_bhlid", "_branch_match_id",
            "_branch_referrer", "_gl", "_hsenc", "_openstat", "at_recipient_id", "at_recipient_list",
            "bbeml", "bsft_clkid", "bsft_uid", "dclid", "et_rid", "fb_action_ids",
            "fb_comment_id", "fbclid", "gclid", "guce_referrer", "guce_referrer_sig", "hsctatracking",
            "irclickid", "mc_eid", "ml_subscriber", "ml_subscriber_hash", "msclkid", "mtm_cid",
            "oft_c", "oft_ck", "oft_d", "oft_id", "oft_ids", "oft_k",
            "oft_lk", "oft_sk", "oly_anon_id", "oly_enc_id", "pk_cid", "rb_clickid",
            "s_cid", "sc_customer", "sc_eh", "sc_uid", "sfmc_activityid", "sfmc_id",
            "sms_click", "sms_source", "sms_uph", "srsltid", "ss_email_id", "syclid",
            "ttclid", "twclid", "unicorn_click_id", "vero_conv", "vero_id", "vgo_ee",
            "wbraid", "wickedid", "yclid", "ymclid", "ysclid"));

    private static boolean onHost(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    private static boolean siteTag(String host, String key) {
        if (key.equals("si")) return onHost(host,"youtube.com") || host.equals("youtu.be");
        if (key.equals("stkn")) return onHost(host,"instagram.com");
        return (key.equals("ref_src") || key.equals("ref_url") ||
                key.equals("a") || key.equals("s") || key.equals("t"))
                && (onHost(host,"x.com") || onHost(host,"twitter.com"));
    }

    /** Removes click-tracking tags (utm_*, fbclid, gclid ...) from a web address. Returns the same text if nothing changes. */
    public static String clean(String url) {
        if (url == null) return null;
        int q = url.indexOf('?');
        if (q < 0 || (url.indexOf('#') >= 0 && url.indexOf('#') < q)) return url;
        String host;
        try {
            java.net.URI uri = new java.net.URI(url);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getRawUserInfo() != null) return url;
            host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        } catch (java.net.URISyntaxException invalid) { return url; }
        int hash = url.indexOf('#', q);
        String base = url.substring(0, q);
        String query = hash < 0 ? url.substring(q + 1) : url.substring(q + 1, hash);
        String frag = hash < 0 ? "" : url.substring(hash);
        StringBuilder keep = new StringBuilder();
        boolean changed = false;
        boolean retained = false;
        for (String part : query.split("&",-1)) {
            int eq = part.indexOf('=');
            String key;
            try {
                key = java.net.URLDecoder.decode(eq < 0 ? part : part.substring(0,eq), "UTF-8");
            } catch (Exception malformed) { return url; }
            String exact = key;
            key = key.toLowerCase(java.util.Locale.ROOT);
            if (key.equals("x-amz-signature") || key.equals("signature") || key.equals("x-goog-signature")
                    || key.equals("sig") || key.equals("oauth_signature") || key.equals("x-amz-credential")
                    || key.equals("x-goog-credential") || key.equals("access_token")
                    || key.equals("oauth_token") || key.equals("refresh_token") || key.equals("response_type")
                    || key.equals("redirect_uri") || key.equals("code_challenge")
                    || key.equals("id_token") || key.equals("code") || key.equals("state")) return url;
            if (key.startsWith("utm_") || TRACK.contains(key) || BRAVE_PARAMS.contains(key) || siteTag(host,exact)) { changed = true; continue; }
            if (retained) keep.append('&');
            retained = true;
            keep.append(part);
        }
        if (!changed) return url;
        return base + (keep.length() > 0 ? "?" + keep : "") + frag;
    }
}
