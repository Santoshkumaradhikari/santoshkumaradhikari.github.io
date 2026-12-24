package np.com.santoshkumaradhikari.browser;

/** Checks how filter-list scriptlet rules are read and looked up (Filters.addScriptlet / scriptletsFor). */
public final class ScriptletRuleChecks {
    static int checks = 0;
    static void same(String label, Object got, Object want) {
        checks++;
        if (want == null ? got != null : !want.equals(got)) throw new AssertionError(label + ": got " + got + ", want " + want);
    }
    public static void main(String[] a) throws Exception {
        Filters f = new Filters();
        f.add("example.com##+js(set-constant, adsEnabled, false)");
        f.add("example.com,~sub.example.com##+js(aopr, adblockDetector)");
        f.add("example.com##+js(trusted-set-cookie, a, b)");                         // never run
        f.add("example.com##+js(unknown-thing, a)");                                 // unknown
        f.add("news.org#%#//scriptlet('ubo-nostif.js', 'adblock', '2000')");
        f.add("news.org#%#//scriptlet('abort-current-inline-script', 'document.write', 'ads')");
        f.add("youtube.com##+js(json-prune, playerResponse.adPlacements playerResponse.playerAds, playerResponse)");
        f.add("www.youtube.com#@#+js(json-prune, playerResponse.adPlacements playerResponse.playerAds, playerResponse)");
        f.add("google.*##+js(set, google_ad_status, 1)");
        f.add("comma.net##+js(ra, onclick, a[href*=\"x\\,y\"])");
        f.add("face.com##+js(jsonl-edit-xhr-response, ..node[?.*.__typename==\"SponsoredData\"], propsToMatch, /graphql)");
        f.add("face.com##+js(json-edit, ..nodes.*[?.sponsored_data], matches, '/^.{1000,}/')");
        f.add("face.com##+js(trusted-prevent-dom-bypass, Node.prototype.appendChild, JSON.parse)");
        f.add("face.com##+js(trusted-json-edit, .isAdFree=true)");                   // never run
        f.add("face.com##+js(rpnt, script, a, b)");                                  // puts text in a script: never run
        f.add("video.tv##+js(xml-prune, 'xpath(//*[name()=\"Period\"][contains(text(),\"/ads-\")])', , .mpd)");
        f.add("video.tv##+js(rmnt, script, 'window,\"fetch\"')");
        f.add("##+js(nowoif, /popunder/)");
        f.add("quiet.net#@#+js()");
        f.add("quiet.net##+js(set, a, true)");

        same("plain site", f.scriptletsFor("example.com", "example.com"),
                "[[\"set-constant\",\"adsEnabled\",\"false\"],[\"abort-on-property-read\",\"adblockDetector\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("subdomain inherits, exclusion respected", f.scriptletsFor("sub.example.com", "example.com"),
                "[[\"set-constant\",\"adsEnabled\",\"false\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("AdGuard syntax and names", f.scriptletsFor("news.org", "news.org"),
                "[[\"prevent-setTimeout\",\"adblock\",\"2000\"],[\"abort-current-script\",\"document.write\",\"ads\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("exception on www", f.scriptletsFor("www.youtube.com", "youtube.com"), "[[\"no-window-open-if\",\"/popunder/\"]]");
        same("rule on m.", f.scriptletsFor("m.youtube.com", "youtube.com"),
                "[[\"json-prune\",\"playerResponse.adPlacements playerResponse.playerAds\",\"playerResponse\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("entity google.*", f.scriptletsFor("www.google.co.uk", "google.co.uk"),
                "[[\"set-constant\",\"google_ad_status\",\"1\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("escaped comma", f.scriptletsFor("comma.net", "comma.net"),
                "[[\"remove-attr\",\"onclick\",\"a[href*=\\\"x,y\\\"]\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("#@#+js() turns all off", f.scriptletsFor("quiet.net", "quiet.net"), null);
        same("generic only", f.scriptletsFor("other.com", "other.com"), "[[\"no-window-open-if\",\"/popunder/\"]]");
        same("Facebook rules", f.scriptletsFor("www.face.com", "face.com"),
                "[[\"jsonl-edit-xhr-response\",\"..node[?.*.__typename==\\\"SponsoredData\\\"]\",\"propsToMatch\",\"/graphql\"],"
                + "[\"json-edit\",\"..nodes.*[?.sponsored_data]\",\"matches\",\"/^.{1000,}/\"],"
                + "[\"prevent-dom-bypass\",\"Node.prototype.appendChild\",\"JSON.parse\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("commas inside a quoted argument", f.scriptletsFor("video.tv", "video.tv"),
                "[[\"xml-prune\",\"xpath(//*[name()=\\\"Period\\\"][contains(text(),\\\"/ads-\\\")])\",\"\",\".mpd\"],"
                + "[\"remove-node-text\",\"script\",\"window,\\\"fetch\\\"\"],[\"no-window-open-if\",\"/popunder/\"]]");
        same("counted", f.scriptlets, 14);

        // Real lists, if given: every stored rule must be valid JSON with a known name.
        for (String path : a) {
            Filters g = new Filters();
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(path), "UTF-8"))) {
                for (String line; (line = r.readLine()) != null; ) g.add(line);
            }
            int n = 0;
            for (java.util.ArrayList<String> l : g.scriptletSpec.values()) for (String c : l) {
                org.json.JSONArray j = new org.json.JSONArray(c);
                if (!Filters.SCRIPTLET_NAMES.containsValue(j.getString(0))) throw new AssertionError("bad name " + c);
                n++;
            }
            for (String c : g.scriptletGeneric) new org.json.JSONArray(c);
            System.out.println(new java.io.File(path).getName() + ": " + g.scriptlets + " scriptlet rules kept (" + n + " site entries, "
                    + g.scriptletGeneric.size() + " generic), youtube.com -> " + g.scriptletsFor("www.youtube.com", "youtube.com"));
        }
        System.out.println(checks + " scriptlet rule checks passed");
    }
}
