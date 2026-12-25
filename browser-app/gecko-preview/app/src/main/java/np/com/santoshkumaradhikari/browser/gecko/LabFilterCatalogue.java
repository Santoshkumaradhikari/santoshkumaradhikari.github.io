package np.com.santoshkumaradhikari.browser.gecko;

import java.util.Arrays;

/** Optional subscriptions, fetched directly from maintainers only after selection.
 * Sources: uBO assets.json, Brave list_catalog.json, AdGuard extension registry, HaGeZi and OISD.
 * Source licences vary; additional lists are not bundled or redistributed.
 */
final class LabFilterCatalogue {
    static final String[][] EXTRA = {
        {"brx_specific", "Brave Specific", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-specific.txt", "MPL-2.0", "abp", "max", "manual", "core", "false", "", "1"},
        {"brx_android", "Brave Android Specific", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-android-specific.txt", "MPL-2.0", "abp", "max", "manual", "core", "false", "", "1"},
        {"brx_social", "Brave Social", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-social.txt", "MPL-2.0", "abp", "max", "manual", "core", "false", "", "1"},
        {"brx_sugarcoat", "Brave SugarCoat", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-sugarcoat.txt", "MPL-2.0", "abp", "max", "manual", "core", "true", "", "1"},
        {"agx17", "AdGuard URL Tracking filter", "https://filters.adtidy.org/extension/edge/filters/17.txt", "See upstream licence", "abp", "pro", "manual", "privacy", "true", "", "1"},
        {"agx25", "AdGuard Mail Tracking Protection filter", "https://filters.adtidy.org/extension/edge/filters/25.txt", "See upstream licence", "abp", "pro", "manual", "privacy", "true", "", "1"},
        {"agx251", "Legitimate URL Shortener", "https://raw.githubusercontent.com/DandelionSprout/adfilt/master/LegitimateURLShortener.txt", "See upstream licence", "abp", "pro", "manual", "privacy", "true", "", "1"},
        {"agx225", "Fanboy's Anti-Facebook List", "https://filters.adtidy.org/extension/edge/filters/225.txt", "See upstream licence", "abp", "pro", "manual", "privacy", "true", "", "1"},
        {"ux_adguard_spyware_url", "AdGuard/uBO – URL Tracking Protection", "https://ublockorigin.github.io/uAssets/filters/privacy-removeparam.txt", "See upstream licence", "abp", "pro", "manual", "privacy", "true", "", "1"},
        {"ux_block_lan", "Block Outsider Intrusion into LAN", "https://ublockorigin.github.io/uAssets/filters/lan-block.txt", "See upstream licence", "abp", "pro", "manual", "privacy", "true", "", "1"},
        {"ux_curben_phishing", "Phishing URL Blocklist", "https://malware-filter.gitlab.io/phishing-filter/phishing-filter-agh.txt", "See upstream licence", "abp", "pro", "manual", "security", "false", "", "25"},
        {"ux_ublock_experimental", "uBlock filters – Experimental", "https://ublockorigin.github.io/uAssets/filters/experimental.txt", "See upstream licence", "abp", "pro", "manual", "experimental", "false", "", "1"},
        {"agx256", "Scam Blocklist by DurableNapkin", "https://raw.githubusercontent.com/durablenapkin/scamblocklist/master/adguard.txt", "See upstream licence", "abp", "pro", "manual", "security", "false", "", "25"},
        {"agx259", "Dandelion Sprout's Anti-Malware List", "https://raw.githubusercontent.com/DandelionSprout/adfilt/master/Alternate%20versions%20Anti-Malware%20List/AntiMalwareAdGuard.txt", "See upstream licence", "abp", "pro", "manual", "security", "false", "", "25"},
        {"agx5", "AdGuard Experimental filter", "https://filters.adtidy.org/extension/edge/filters/5.txt", "See upstream licence", "abp", "pro", "manual", "experimental", "false", "", "1"},
        {"ux_fanboy_cookiemonster", "EasyList – Cookie Notices", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-cookies.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_ublock_cookies_adguard", "uBlock filters – Cookie Notices", "https://ublockorigin.github.io/uAssets/filters/annoyances-cookies.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_fanboy_social", "EasyList – Social Widgets", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-social.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_easylist_annoyances", "EasyList – Other Annoyances", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-annoyances.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_easylist_chat", "EasyList – Chat Widgets", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-chat.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_fanboy_ai_suggestions", "EasyList – AI Widgets", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-ai.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_easylist_newsletters", "EasyList – Newsletter Notices", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-newsletters.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"ux_easylist_notifications", "EasyList – Notifications", "https://ublockorigin.github.io/uAssets/thirdparties/easylist-notifications.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"agx122", "Fanboy's Annoyances", "https://secure.fanboy.co.nz/fanboy-annoyance_ubo.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"agx250", "Dandelion Sprout's Annoyances List", "https://filters.adtidy.org/extension/edge/filters/250.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"agx201", "Web Annoyances Ultralist", "https://filters.adtidy.org/extension/edge/filters/201.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"agx220", "CJX's Annoyances List", "https://raw.githubusercontent.com/cjx82630/cjxlist/master/cjx-annoyance.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"agx207", "Adblock Warning Removal List", "https://easylist-downloads.adblockplus.org/antiadblockfilters.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"agx260", "Stevo's AI Blocklist", "https://raw.githubusercontent.com/Stevoisiak/Stevos-AI-Blocklist/refs/heads/main/GenAI-Blocklist.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"brx_cookie_notice_supplemental_resources", "Cookie notice supplemental resources", "https://raw.githubusercontent.com/brave/adblock-lists/refs/heads/master/brave-lists/brave-elc-resources.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"brx_brave_cookie_notice_blocker_exceptions", "Brave cookie notice blocker exceptions", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-cookie-notice-blocker-exceptions.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"brx_mobile_app_promo_blocker", "Mobile app promo blocker", "https://secure.fanboy.co.nz/fanboy-mobile-notifications.txt", "See upstream licence", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"brx_youtube_shorts_blocker", "YouTube Shorts blocker", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/yt-shorts.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_playables_blocker", "YouTube Playables blocker", "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/custom-lists/youtube-playables.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_recommendations_blocker_mobile_only", "YouTube recommendations blocker (mobile-only)", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/yt-recommended.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_autodubbed_videos_blocker", "YouTube autodubbed videos blocker", "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/custom-lists/youtube-autodubbed.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_end_video_elements_blocker", "YouTube end video elements blocker", "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/custom-lists/youtube-endscreen-elements.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_members_only_video_blocker", "YouTube members-only video blocker", "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/custom-lists/youtube-membersonly.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_distractions_elements_blocker_mobile_only", "YouTube distractions elements blocker (mobile-only)", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/yt-distracting.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_youtube_thumbnail_image_blocker", "YouTube thumbnail image blocker", "https://raw.githubusercontent.com/easylist/easylist/refs/heads/master/custom-lists/youtube-nothumbnails.txt", "See upstream licence", "abp", "pro", "manual", "youtube", "false", "", "1"},
        {"brx_cookie", "Brave Cookie Specific", "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-cookie-specific.txt", "MPL-2.0", "abp", "pro", "manual", "annoyance", "false", "", "1"},
        {"hz_light", "HaGeZi Multi Light", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/light-onlydomains.txt", "GPL-3.0", "hosts", "max", "manual", "domain", "false", "hagezi", "25"},
        {"hz_normal", "HaGeZi Multi Normal", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/multi-onlydomains.txt", "GPL-3.0", "hosts", "max", "manual", "domain", "false", "hagezi", "25"},
        {"hz_pro_plus", "HaGeZi Multi PRO++", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/pro.plus-onlydomains.txt", "GPL-3.0", "hosts", "max", "manual", "domain", "false", "hagezi", "25"},
        {"hz_ultimate", "HaGeZi Multi Ultimate", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/ultimate-onlydomains.txt", "GPL-3.0", "hosts", "max", "manual", "domain", "false", "hagezi", "25"},
        {"hz_tif", "HaGeZi Threat Intelligence Feeds", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/tif-onlydomains.txt", "GPL-3.0", "hosts", "pro", "manual", "security", "false", "", "25"},
        {"hz_fake", "HaGeZi Fake", "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/fake-onlydomains.txt", "GPL-3.0", "hosts", "pro", "manual", "security", "false", "", "25"},
        {"hz_nrd", "HaGeZi newly registered high-entropy domains (7 days)", "https://cdn.jsdelivr.net/gh/hagezi/nrd@latest/domains/dga7.txt", "GPL-3.0", "hosts", "pro", "manual", "experimental", "false", "", "25"},
        {"oisd_big", "OISD Big", "https://raw.githubusercontent.com/sjhgvr/oisd/main/domainswild2_big.txt", "GPL-3.0", "hosts", "max", "manual", "domain", "false", "oisd", "25"},
        {"dan_pollock", "Dan Pollock's hosts file", "https://someonewhocares.org/hosts/hosts", "See upstream licence", "hosts", "pro", "manual", "domain", "false", "", "25"},
        {"ux_alb_0", "🇦🇱al 🇽🇰xk: Adblock List for Albania", "https://raw.githubusercontent.com/AnXh3L0/blocklist/master/albanian-easylist-addition/Albania.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_ara_0", "🇪🇬eg 🇸🇦sa 🇲🇦ma 🇩🇿dz: Liste AR", "https://easylist-downloads.adblockplus.org/Liste_AR.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_bgr_0", "🇧🇬bg: Bulgarian Adblock list", "https://stanev.org/abp/adblock_bg.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_chn_0", "🇨🇳cn 🇹🇼tw: AdGuard Chinese (中文)", "https://filters.adtidy.org/extension/ublock/filters/224.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_cze_0", "🇨🇿cz 🇸🇰sk: EasyList Czech and Slovak", "https://raw.githubusercontent.com/tomasko126/easylistczechandslovak/master/filters.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_deu_0", "🇩🇪de 🇨🇭ch 🇦🇹at: EasyList Germany", "https://easylist.to/easylistgermany/easylistgermany.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_est_0", "🇪🇪ee: Eesti saitidele kohandatud filter", "https://ubo-et.lepik.io/list.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_fin_0", "🇫🇮fi: Adblock List for Finland", "https://raw.githubusercontent.com/finnish-easylist-addition/finnish-easylist-addition/gh-pages/Finland_adb.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_grc_0", "🇬🇷gr 🇨🇾cy: Greek AdBlock Filter", "https://www.void.gr/kargig/void-gr-filters.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_hrv_0", "🇭🇷hr 🇷🇸rs: Dandelion Sprout's Serbo-Croatian filters", "https://raw.githubusercontent.com/DandelionSprout/adfilt/master/SerboCroatianList.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_hun_0", "🇭🇺hu: hufilter", "https://cdn.jsdelivr.net/gh/hufilter/hufilter@gh-pages/hufilter-ublock.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_idn_0", "🇮🇩id 🇲🇾my: ABPindo", "https://raw.githubusercontent.com/ABPindo/indonesianadblockrules/master/subscriptions/abpindo.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_irn_0", "🇮🇷ir: فارسی (Persian)", "https://filters.adtidy.org/extension/edge/filters/235.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_isl_0", "🇮🇸is: Icelandic ABP List", "https://raw.githubusercontent.com/brave/adblock-lists/master/custom/is.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_isr_0", "🇮🇱il: EasyList Hebrew", "https://raw.githubusercontent.com/easylist/EasyListHebrew/master/EasyListHebrew.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_ita_0", "🇮🇹it: EasyList Italy", "https://easylist-downloads.adblockplus.org/easylistitaly.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_jpn_1", "🇯🇵jp: AdGuard Japanese", "https://filters.adtidy.org/extension/ublock/filters/7.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_kor_1", "🇰🇷kr: 한국어 (Korean)", "https://cdn.jsdelivr.net/npm/@filteringdev/filterslists-ko@latest/dist/filterslist-uBlockOrigin-classic.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_ltu_0", "🇱🇹lt: EasyList Lithuania", "https://raw.githubusercontent.com/EasyList-Lithuania/easylist_lithuania/master/easylistlithuania.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_lva_0", "🇱🇻lv: Latvian List", "https://raw.githubusercontent.com/Latvian-List/adblock-latvian/master/lists/latvian-list.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_mkd_0", "🇲🇰mk: Macedonian adBlock Filters", "https://raw.githubusercontent.com/DeepSpaceHarbor/Macedonian-adBlock-Filters/master/Filters", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_nld_0", "🇳🇱nl 🇧🇪be: AdGuard Dutch", "https://filters.adtidy.org/extension/ublock/filters/8.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_nor_0", "🇳🇴no 🇩🇰dk 🇮🇸is: Dandelion Sprouts nordiske filtre", "https://raw.githubusercontent.com/DandelionSprout/adfilt/master/NorwegianList.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_pol_0", "🇵🇱pl: Oficjalne Polskie Filtry do uBlocka Origin", "https://raw.githubusercontent.com/MajkiIT/polish-ads-filter/master/polish-adblock-filters/adblock.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_pol_3", "🇵🇱pl: CERT.PL's Warning List", "https://hole.cert.pl/domains/v2/domains_ublock.txt", "See upstream licence", "abp", "pro", "manual", "security", "false", "", "25"},
        {"ux_rou_1", "🇷🇴ro 🇲🇩md: Romanian Ad (ROad) Block List Light", "https://raw.githubusercontent.com/tcptomato/ROad-Block/master/road-block-filters-light.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_rus_0", "RU AdList Classic", "https://easylist-downloads.adblockplus.org/advblock.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_rus_1", "🇷🇺ru 🇺🇦ua 🇺🇿uz 🇰🇿kz: RU AdList: Counters", "https://raw.githubusercontent.com/easylist/ruadlist/master/cntblock.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_spa_0", "🇪🇸es 🇦🇷ar 🇲🇽mx 🇨🇴co: EasyList Spanish", "https://easylist-downloads.adblockplus.org/easylistspanish.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_svn_0", "🇸🇮si: Slovenian List", "https://raw.githubusercontent.com/betterwebleon/slovenian-list/master/filters.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_swe_1", "🇸🇪se: Frellwit's Swedish Filter", "https://raw.githubusercontent.com/lassekongo83/Frellwits-filter-lists/master/Frellwits-Swedish-Filter.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_tha_0", "🇹🇭th: EasyList Thailand", "https://raw.githubusercontent.com/easylist-thailand/easylist-thailand/master/subscription/easylist-thailand.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_tur_0", "🇹🇷tr: AdGuard Turkish", "https://filters.adtidy.org/extension/ublock/filters/13.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_ukr_0", "🇺🇦ua: AdGuard Ukrainian", "https://filters.adtidy.org/extension/ublock/filters/23.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"ux_vie_1", "🇻🇳vn: ABPVN List", "https://raw.githubusercontent.com/abpvn/abpvn/master/filter/abpvn_ublock.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"agx1", "AdGuard Russian filter", "https://filters.adtidy.org/extension/edge/filters/1.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"agx26", "AdGuard Italian filter", "https://filters.adtidy.org/extension/edge/filters/26.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
        {"agx27", "AdGuard Polish filter", "https://filters.adtidy.org/extension/edge/filters/27.txt", "See upstream licence", "abp", "pro", "manual", "region", "false", "", "25"},
    };
    static String[][] append(String[][] core) {
        String[][] all=Arrays.copyOf(core,core.length+EXTRA.length);
        System.arraycopy(EXTRA,0,all,core.length,EXTRA.length);
        return all;
    }
    static boolean extra(String[] l) { return l.length>=11; }
    static String group(String[] l) { return extra(l)?l[7]:""; }
    static boolean privacy(String[] l) { return extra(l)&&Boolean.parseBoolean(l[8]); }
    static String family(String[] l) {
        return extra(l)?l[9]:(l[0].equals("hagezi")||l[0].equals("oisd")?l[0]:"");
    }
    static int minRules(String[] l) { return extra(l)?Integer.parseInt(l[10]):25; }
    static long maxExtraBytes() { return 48L*1024*1024; }
    static boolean withinBudget(long stored,long incoming) { return incoming>=0 && stored>=0 && incoming<=maxExtraBytes()-stored; }
    private LabFilterCatalogue() {}
}
