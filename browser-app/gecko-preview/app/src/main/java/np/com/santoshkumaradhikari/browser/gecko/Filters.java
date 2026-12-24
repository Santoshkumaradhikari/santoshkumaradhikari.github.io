// Copied from browser-app/src/.../Filters.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;

/**
 * Ad-block filter rules for the Maximum level, in the common "Adblock Plus" format used by EasyList,
 * EasyPrivacy, AdGuard and IndianList. Two kinds of rules are used:
 *  - network rules: block a request whose web address matches a pattern (with exceptions, third-party and domain= options);
 *  - element hiding rules: CSS selectors that hide ad boxes on the page (generic, or only on some sites).
 * Scriptlet rules (uBlock Origin "##+js(...)", AdGuard "#%#//scriptlet(...)") are kept per site for the GeckoView
 * edition, which runs a safe subset of them in pages (nbext/scriptlets.js), as Brave and uBlock Origin do.
 * Other script rules ("#$#", raw "#%#" code, HTML filters, redirects) are not used.
 * A rule set is built in the background and then swapped in, so browsing never waits for it.
 */
final class Filters {

    static final int IMAGE=1, SCRIPT=2, MEDIA=4, STYLE=8, FONT=16, FRAME=32, OBJECT=64;
    static int type(String s) {
        if (s==null) return 0;
        switch(s) {
            case "image":return IMAGE;
            case "script":return SCRIPT;
            case "media":return MEDIA;
            case "stylesheet":return STYLE;
            case "font":return FONT;
            case "subdocument":case "frame":return FRAME;
            case "object":return OBJECT;
            default:return 0;
        }
    }
    static int destination(java.util.Map<String,String> headers) {
        if(headers==null) return 0;
        for(java.util.Map.Entry<String,String> e:headers.entrySet()) {
            if(!"Sec-Fetch-Dest".equalsIgnoreCase(e.getKey()) || e.getValue()==null) continue;
            String d=e.getValue().toLowerCase(java.util.Locale.ROOT);
            switch(d) {
                case "video":case "audio":return MEDIA;
                case "style":return STYLE;
                case "iframe":return FRAME;
                default:return type(d);
            }
        }
        return 0;
    }

    // Only literal expressions with optional anchors and .* wildcards.
    // Never compile downloaded expressions with a backtracking regex engine.
    static String simplePattern(String raw) {
        if(raw.length()>256 || raw.length()<5) return null;
        StringBuilder out=new StringBuilder();
        for(int i=1;i<raw.length()-1;i++){
            char c=raw.charAt(i);
            if(c=='^' && i==1 || c=='$' && i==raw.length()-2) out.append('|');
            else if(c=='\\' && i+1<raw.length()-1 && "./?-".indexOf(raw.charAt(i+1))>=0)
                out.append(raw.charAt(++i));
            else if(c=='.' && raw.charAt(i+1)=='*') {out.append('*');i++;}
            else if(Character.isLetterOrDigit(c) || "/_:-%=".indexOf(c)>=0) out.append(c);
            else return null;
        }
        return out.toString();
    }

    static final class Rule {
        int types, exclude;
        final String pat;           // lowercase glob: * = anything, ^ = separator or end
        final boolean host;         // || anchor: starts at a domain label
        final boolean start;        // | anchor: starts at the beginning of the address
        final boolean end;          // | at the end: must end there
        final int party;            // 0 any, 1 third-party only, 2 same-site only
        final String[] inc, exc;    // domain= option: only on / not on these sites
        final boolean important;
        Rule(String pat, boolean host, boolean start, boolean end, int party, String[] inc, String[] exc, boolean important) {
            this.pat = pat; this.host = host; this.start = start; this.end = end; this.party = party;
            this.inc = inc; this.exc = exc; this.important = important;
        }
    }

    // ---- network ----
    // Separate indexes prevent earlier ordinary rules from hiding priority blocks.
    final HashMap<String, ArrayList<Rule>> priorityHost = new HashMap<>();
    final HashMap<String, ArrayList<Rule>> priorityTok = new HashMap<>();
    final HashMap<String, ArrayList<Rule>> blockHost = new HashMap<String, ArrayList<Rule>>();
    final HashMap<String, ArrayList<Rule>> blockTok = new HashMap<String, ArrayList<Rule>>();
    final HashMap<String, ArrayList<Rule>> allowHost = new HashMap<String, ArrayList<Rule>>();
    final HashMap<String, ArrayList<Rule>> allowTok = new HashMap<String, ArrayList<Rule>>();
    final HashSet<String> docAllow = new HashSet<String>();     // @@||site^$document: no blocking on that site
    final HashSet<String> noGeneric = new HashSet<String>();    // @@||site^$generichide / $elemhide
    // ---- element hiding ----
    final LinkedHashSet<String> generic = new LinkedHashSet<String>();
    final HashSet<String> genericEx = new HashSet<String>();
    final HashMap<String, ArrayList<String>> spec = new HashMap<String, ArrayList<String>>();
    final HashMap<String, HashSet<String>> specEx = new HashMap<String, HashSet<String>>();
    private Shields.Fp pixelBuilder;
    private long[] pixels=new long[0];
    void addPixel(String host) {
        if(pixelBuilder==null) pixelBuilder=new Shields.Fp();
        pixelBuilder.add(Shields.fp(host));
    }
    void finishPixels() {
        if(pixelBuilder!=null) { pixels=pixelBuilder.done(); pixelBuilder=null; network+=pixels.length; }
    }
    int network = 0, cosmetic = 0;
    private String genericJs;

    static volatile Filters cur = new Filters();

    boolean isEmpty() { return network == 0 && cosmetic == 0; }

    // =====================================================================================
    // Reading lists
    // =====================================================================================

    static final String[] SKIP_COSMETIC = {"#?#", "#$#", "#%#", "#@?#", "#@$#", "#@%#", "$$", "$@$"};
    static final String[] PROCEDURAL = {":-abp-", ":has-text(", ":contains(", ":xpath(", ":upward(", ":remove(", ":style(",
            ":matches-css", ":matches-path(", ":min-text-length(", ":watch-attr(", ":others(", ":nth-ancestor(", ":if(",
            ":if-not(", ":matches-attr(", ":matches-prop(", ":matches-media(", ":remove-attr(", ":remove-class("};
    static final HashSet<String> BAD_TOKENS = new HashSet<String>(java.util.Arrays.asList("http", "https", "www", "com"));

    /** Reads one line of a filter list. */
    void add(String line) {
        line = line.trim();
        if (line.length() < 3) return;
        char c0 = line.charAt(0);
        if (c0 == '!' || c0 == '[') return;
        int hh = line.indexOf('#');
        if (hh >= 0 && (line.indexOf("##") >= 0 || line.indexOf("#@#") >= 0 || line.indexOf("#?#") >= 0
                || line.indexOf("#$#") >= 0 || line.indexOf("#%#") >= 0)) { addCosmetic(line); return; }
        if (line.indexOf("$$") >= 0 || line.indexOf("$@$") >= 0) return;
        addNetwork(line);
    }

    private void addCosmetic(String line) {
        if (line.indexOf("#+js(") >= 0 || line.indexOf("#%#//scriptlet(") >= 0) { addScriptlet(line); return; }
        for (String s : SKIP_COSMETIC) if (line.indexOf(s) >= 0) return;
        int i = line.indexOf("##"), j = line.indexOf("#@#");
        boolean ex = j >= 0 && (i < 0 || j < i);
        int at = ex ? j : i;
        String doms = line.substring(0, at).trim().toLowerCase(java.util.Locale.ROOT);
        String sel = line.substring(at + (ex ? 3 : 2)).trim();
        if (sel.length() == 0 || sel.startsWith("+js") || sel.startsWith("^") || sel.indexOf('{') >= 0 || sel.indexOf('}') >= 0) return;
        for (String p : PROCEDURAL) if (sel.indexOf(p) >= 0) return;
        if (!doms.matches("[a-z0-9.,~_-]*")) return;     // skips entity rules such as google.*
        ArrayList<String> incs = new ArrayList<String>(), excs = new ArrayList<String>();
        if (doms.length() > 0) for (String d : doms.split(",")) {
            d = d.trim();
            if (d.length() == 0) continue;
            if (d.startsWith("~")) { if (d.length() > 1) excs.add(d.substring(1)); } else incs.add(d);
        }
        if (ex) {
            if (incs.isEmpty() && excs.isEmpty()) genericEx.add(sel);
            for (String d : incs) exFor(d).add(sel);
            return;
        }
        if (incs.isEmpty()) generic.add(sel);
        for (String d : incs) {
            ArrayList<String> l = spec.get(d);
            if (l == null) spec.put(d, l = new ArrayList<String>(2));
            l.add(sel);
        }
        for (String d : excs) exFor(d).add(sel);
        cosmetic++;
    }

    private HashSet<String> exFor(String d) {
        HashSet<String> s = specEx.get(d);
        if (s == null) specEx.put(d, s = new HashSet<String>(2));
        return s;
    }

    private void addNetwork(String line) {
        boolean ex = line.startsWith("@@");
        if (ex) line = line.substring(2);
        if (line.length() == 0) return;
        String pat = line, opts = null;
        int dollar = line.lastIndexOf('$');
        if (dollar >= 0 && !(line.startsWith("/") && line.endsWith("/"))) {
            String o = line.substring(dollar + 1);
            if (o.matches("[A-Za-z0-9~,=|._*/:-]+")) { opts = o.toLowerCase(java.util.Locale.ROOT); pat = line.substring(0, dollar); }
        }
        if (pat.length()>1 && pat.startsWith("/") && pat.endsWith("/")) {
            pat=simplePattern(pat);
            if(pat==null) return;
        }
        int types=0, exclude=0;
        int party = 0;
        boolean important = false, doc = false, hide = false;
        String[] inc = null, exc = null;
        if (opts != null) {
            for (String o : opts.split(",")) {
                if (o.length() == 0) continue;
                if (o.equals("third-party") || o.equals("3p")) party = 1;
                else if (o.equals("~third-party") || o.equals("first-party") || o.equals("1p") || o.equals("~3p")) party = 2;
                else if (o.equals("important")) important = true;
                else if (o.equals("strict3p")) party = 1;                                // uBlock Origin spellings
                else if (o.equals("strict1p")) party = 2;
                else if (o.equals("all") || o.equals("_")) { }                           // every request type (as below)
                else if (o.startsWith("domain=") || o.startsWith("from=")) {
                    ArrayList<String> a = new ArrayList<String>(), b = new ArrayList<String>();
                    for (String d : o.substring(o.indexOf('=') + 1).split("\\|")) {
                        if (d.startsWith("~")) b.add(d.substring(1)); else if (d.length() > 0) a.add(d);
                    }
                    inc = a.isEmpty() ? null : a.toArray(new String[0]);
                    exc = b.isEmpty() ? null : b.toArray(new String[0]);
                } else if (o.equals("document") || o.equals("doc")) doc = true;
                else if (o.equals("elemhide") || o.equals("ehide") || o.equals("generichide") || o.equals("ghide")) hide = true;
                else {
                    boolean neg=o.startsWith("~");
                    int kind=type(neg?o.substring(1):o);
                    if(kind==0) return;
                    if(neg) exclude|=kind; else types|=kind;
                }
            }
        }
        boolean host = pat.startsWith("||");
        boolean start = !host && pat.startsWith("|");
        if (host) pat = pat.substring(2); else if (start) pat = pat.substring(1);
        boolean end = pat.endsWith("|");
        if (end) pat = pat.substring(0, pat.length() - 1);
        pat = pat.toLowerCase(java.util.Locale.ROOT);
        if ((doc || hide) && (types!=0 || exclude!=0 || party!=0)) return;
        if (ex && (doc || hide)) {
            HashSet<String> to = doc ? docAllow : noGeneric;
            String h = hostOnly(pat);
            if (host && h != null) to.add(h);
            else if (pat.length() == 0 && inc != null) for (String d : inc) to.add(d);
            return;
        }
        if (doc || hide) return;
        if (pat.length() == 0 || pat.equals("*") || pat.equals("^")) return;
        if (!ex && host && opts == null && hostOnly(pat) != null) return;              // plain domain rules are in the domain list
        if (!host && !start && pat.length() < 4) return;                                // too short to be safe
        String p = (host || start) ? pat : "*" + pat;
        Rule r = new Rule(p, host, start, end, party, inc, exc, important);
        r.types=types; r.exclude=exclude;
        String key = host ? hostKey(pat) : null;
        if (key != null) put(ex ? allowHost : important ? priorityHost : blockHost, key, r);
        else {
            String tok = token(pat, host || start, end);
            if (tok == null) return;
            put(ex ? allowTok : important ? priorityTok : blockTok, tok, r);
        }
        network++;
    }

    /** "example.com^" or "example.com" -> "example.com"; anything with a path or wildcard -> null. */
    static String hostOnly(String pat) {
        String h = pat.endsWith("^") ? pat.substring(0, pat.length() - 1) : pat;
        return h.matches("[a-z0-9-]+(\\.[a-z0-9-]+)+") ? h : null;
    }

    /** The full domain at the start of a || rule, when it is complete ("ads.example.com/x" -> "ads.example.com"). */
    static String hostKey(String pat) {
        int k = 0;
        while (k < pat.length()) {
            char c = pat.charAt(k);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-') k++; else break;
        }
        if (k == 0) return null;
        String h = pat.substring(0, k);
        if (h.indexOf('.') < 1 || h.endsWith(".")) return null;
        if (k < pat.length()) {
            char c = pat.charAt(k);
            if (c != '/' && c != '^' && c != ':' && c != '?') return null;           // "||ads*" style: not a complete domain
        }
        return h;
    }

    /** Picks a whole word from the pattern that must also appear as a whole word in a matching address. */
    static String token(String pat, boolean anchoredStart, boolean anchoredEnd) {
        String best = null;
        int n = pat.length(), i = 0;
        while (i < n) {
            char c = pat.charAt(i);
            if (!isTok(c)) { i++; continue; }
            int s = i;
            while (i < n && isTok(pat.charAt(i))) i++;
            boolean leftOk = s == 0 ? anchoredStart : pat.charAt(s - 1) != '*';
            boolean rightOk = i == n ? anchoredEnd : pat.charAt(i) != '*';
            if (leftOk && rightOk && i - s >= 3) {
                String t = pat.substring(s, i);
                if (!BAD_TOKENS.contains(t) && (best == null || t.length() > best.length())) best = t;
            }
        }
        return best;
    }

    static boolean isTok(char c) { return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '%'; }

    private static void put(HashMap<String, ArrayList<Rule>> m, String k, Rule r) {
        ArrayList<Rule> l = m.get(k);
        if (l == null) m.put(k, l = new ArrayList<Rule>(1));
        l.add(r);
    }

    // =====================================================================================
    // Matching requests
    // =====================================================================================

    /** 1 = block, -1 = an exception rule allows it, 0 = no rule. url must be lower case. */
    int check(String url, String host, String page, boolean thirdParty) {return check(url,host,page,thirdParty,0);}
    int check(String url, String host, String page, boolean thirdParty, int kind) {
        if (priority(url,host,page,thirdParty,kind)) return 1;
        Rule b = find(blockHost, blockTok, url, host, page, thirdParty,kind);
        if (b == null && !(kind==IMAGE && Shields.has(pixels,host))) return 0;
        return find(allowHost, allowTok, url, host, page, thirdParty,kind) != null ? -1 : 1;
    }

    /** True when an exception rule allows this request (used to unblock a domain-list match). */
    boolean allowed(String url, String host, String page, boolean thirdParty) {return allowed(url,host,page,thirdParty,0);}
    boolean allowed(String url, String host, String page, boolean thirdParty, int kind) {
        return find(allowHost, allowTok, url, host, page, thirdParty,kind) != null
                && !priority(url,host,page,thirdParty,kind);
    }

    private boolean priority(String url,String host,String page,boolean thirdParty,int kind) {
        return (!priorityHost.isEmpty() || !priorityTok.isEmpty())
                && find(priorityHost,priorityTok,url,host,page,thirdParty,kind)!=null;
    }

    /** True when the site has an "allow everything here" exception. */
    boolean pageAllowed(String page) { return suffixIn(docAllow, page); }

    private Rule find(HashMap<String, ArrayList<Rule>> byHost, HashMap<String, ArrayList<Rule>> byTok,
                      String url, String host, String page, boolean tp,int kind) {
        if (url == null || host == null || url.length()>32768) return null;
        int hs = url.indexOf("://");
        hs = hs < 0 ? 0 : hs + 3;
        int he = Math.min(url.length(),hs + host.length());
        if (!byHost.isEmpty()) {
            String h = host;
            while (true) {
                ArrayList<Rule> l = byHost.get(h);
                if (l != null) for (Rule r : l) if (ok(r, url, hs, he, page, tp,kind)) return r;
                int d = h.indexOf('.');
                if (d < 0) break;
                h = h.substring(d + 1);
                if (h.indexOf('.') < 0) break;
            }
        }
        if (!byTok.isEmpty()) {
            int n = url.length(), i = 0;
            while (i < n) {
                if (!isTok(url.charAt(i))) { i++; continue; }
                int s = i;
                while (i < n && isTok(url.charAt(i))) i++;
                if (i - s < 3) continue;
                ArrayList<Rule> l = byTok.get(url.substring(s, i));
                if (l != null) for (Rule r : l) if (ok(r, url, hs, he, page, tp,kind)) return r;
            }
        }
        return null;
    }

    private static boolean ok(Rule r, String url, int hs, int he, String page, boolean tp,int kind) {
        if ((r.types|r.exclude)!=0 && (kind==0 || (r.types!=0 && (r.types&kind)==0) || (r.exclude&kind)!=0)) return false;
        if (r.party == 1 && !tp) return false;
        if (r.party == 2 && tp) return false;
        if (r.inc != null && !anyMatch(r.inc, page)) return false;
        if (r.exc != null && anyMatch(r.exc, page)) return false;
        if (r.host) {
            for (int p = hs; p < he; p++) {
                if (p != hs && url.charAt(p - 1) != '.') continue;
                if (glob(r.pat, url, p, r.end)) return true;
            }
            return false;
        }
        return glob(r.pat, url, 0, r.end);
    }

    static boolean anyMatch(String[] doms, String page) {
        if (page == null) return false;
        for (String d : doms) if (page.equals(d) || page.endsWith("." + d)) return true;
        return false;
    }

    static boolean suffixIn(HashSet<String> set, String host) {
        if (host == null || set.isEmpty()) return false;
        String h = host;
        while (true) {
            if (set.contains(h)) return true;
            int d = h.indexOf('.');
            if (d < 0) return false;
            h = h.substring(d + 1);
            if (h.indexOf('.') < 0) return false;
        }
    }

    /** Pattern p matches text s starting at si. '*' = any run of characters, '^' = a separator or the end. */
    static boolean glob(String p, String s, int si, boolean mustEnd) {
        int pi = 0, star = -1, mark = 0;
        int pn = p.length(), sn = s.length();
        while (true) {
            if (pi < pn) {
                char c = p.charAt(pi);
                if (c == '*') { star = pi++; mark = si; continue; }
                if (si < sn) {
                    char d = s.charAt(si);
                    if (c == '^' ? sep(d) : c == d) { pi++; si++; continue; }
                } else if (c == '^') { pi++; continue; }
            } else if (!mustEnd || si == sn) return true;
            if (star < 0) return false;
            pi = star + 1;
            si = ++mark;
            if (si > sn) return false;
        }
    }

    static boolean sep(char c) {
        return !((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == '%');
    }

    // =====================================================================================
    // Element hiding (ad boxes)
    // =====================================================================================

    /** Script that hides ad boxes on this page. Each group of rules is added on its own, so one rule the
     *  phone's web view does not understand cannot cancel the others. Returns null when there is nothing to hide. */
    // =====================================================================================
    // Scriptlets (uBlock Origin "+js", AdGuard "//scriptlet"): kept as [name, args...] per site
    // =====================================================================================

    /** The scriptlets nbext/scriptlets.js knows, by every name the lists use, mapped to one name. */
    static final HashMap<String, String> SCRIPTLET_NAMES = new HashMap<String, String>();
    static {
        String[][] names = {
            {"set-constant", "set", "set-constant"},
            {"abort-on-property-read", "aopr"},
            {"abort-on-property-write", "aopw"},
            {"abort-current-script", "acs", "abort-current-inline-script", "acis"},
            {"json-prune"},
            {"json-prune-fetch-response", "jpfr"},
            {"json-prune-xhr-response", "jpxr"},
            {"json-edit", "jse"},
            {"json-edit-fetch-response", "json-edit-fr"},
            {"json-edit-xhr-response", "json-edit-xr"},
            {"jsonl-edit-fetch-response", "jsonl-edit-fr"},
            {"jsonl-edit-xhr-response", "jsonl-edit-xr"},
            {"m3u-prune"},
            {"xml-prune"},
            {"remove-node-text", "rmnt"},
            {"abort-on-stack-trace", "aost"},
            {"set-cookie"},
            {"remove-cookie", "cookie-remover"},
            {"nowebrtc"},
            {"href-sanitizer", "urlskip"},
            {"set-attr"},
            {"prevent-element-src-loading"},
            {"prevent-innerHTML"},
            {"hide-in-shadow-dom"},
            {"refresh-defuser", "prevent-refresh"},
            {"noeval", "silent-noeval"},
            {"nofab", "prevent-fab", "fuckadblock.js-3.2.0"},
            {"popads-dummy"},
            // The one "trusted" name that is accepted: it carries no code or value from the list (see scriptlets.js).
            {"prevent-dom-bypass", "trusted-prevent-dom-bypass"},
            {"prevent-setTimeout", "nostif", "no-setTimeout-if", "setTimeout-defuser"},
            {"prevent-setInterval", "nosiif", "no-setInterval-if", "setInterval-defuser"},
            {"prevent-addEventListener", "aeld", "addEventListener-defuser"},
            {"prevent-fetch", "no-fetch-if"},
            {"prevent-xhr", "no-xhr-if"},
            {"remove-attr", "ra"},
            {"remove-class", "rc"},
            {"no-window-open-if", "nowoif", "window.open-defuser", "prevent-window-open"},
            {"noeval-if", "prevent-eval-if"},
            {"set-local-storage-item"},
            {"set-session-storage-item"},
            {"nano-setTimeout-booster", "nano-stb", "adjust-setTimeout"},
            {"nano-setInterval-booster", "nano-sib", "adjust-setInterval"},
        };
        for (String[] group : names) for (String n : group) SCRIPTLET_NAMES.put(n.toLowerCase(java.util.Locale.ROOT), group[0]);
    }
    final HashMap<String, ArrayList<String>> scriptletSpec = new HashMap<String, ArrayList<String>>();
    final HashMap<String, HashSet<String>> scriptletEx = new HashMap<String, HashSet<String>>();
    final ArrayList<String> scriptletGeneric = new ArrayList<String>();
    final HashSet<String> scriptletGenericEx = new HashSet<String>();
    int scriptlets = 0;

    private void addScriptlet(String line) {
        boolean ag = line.indexOf("#%#//scriptlet(") >= 0;
        String mark = ag ? (line.indexOf("#@%#//scriptlet(") >= 0 ? "#@%#//scriptlet(" : "#%#//scriptlet(")
                         : (line.indexOf("#@#+js(") >= 0 ? "#@#+js(" : "##+js(");
        int at = line.indexOf(mark);
        if (at < 0 || !line.endsWith(")")) return;
        boolean ex = mark.indexOf('@') >= 0;
        String doms = line.substring(0, at).trim().toLowerCase(java.util.Locale.ROOT);
        String body = line.substring(at + mark.length(), line.length() - 1).trim();
        if (!doms.matches("[a-z0-9.,~_*-]*")) return;
        String call;
        if (body.length() == 0) {
            if (!ex) return;
            call = "";                                   // "#@#+js()": no scriptlets at all on these sites
        } else {
            ArrayList<String> args = ag ? quotedArgs(body) : plainArgs(body);
            if (args == null || args.isEmpty()) return;
            String n = args.get(0).toLowerCase(java.util.Locale.ROOT);
            if (n.startsWith("ubo-")) n = n.substring(4);
            if (n.endsWith(".js")) n = n.substring(0, n.length() - 3);
            String name = SCRIPTLET_NAMES.get(n);
            if (name == null) return;                    // unknown or "trusted-" scriptlets are never run
            args.set(0, name);
            if (ag && args.size() > 1 && name.equals("no-window-open-if") && (args.get(1).equals("0") || args.get(1).equals("1"))) args.set(1, "");
            call = new org.json.JSONArray(args).toString();
        }
        ArrayList<String> incs = new ArrayList<String>(), excs = new ArrayList<String>();
        for (String d : doms.split(",")) {
            d = d.trim();
            if (d.length() == 0) continue;
            if (d.startsWith("~")) { if (d.length() > 1) excs.add(d.substring(1)); } else incs.add(d);
        }
        if (ex) {
            if (incs.isEmpty()) scriptletGenericEx.add(call);
            for (String d : incs) { HashSet<String> e = scriptletEx.get(d); if (e == null) scriptletEx.put(d, e = new HashSet<String>(2)); e.add(call); }
            return;
        }
        if (call.length() == 0) return;
        if (incs.isEmpty()) {
            if (!excs.isEmpty() || doms.length() == 0) scriptletGeneric.add(call);
        }
        for (String d : incs) { ArrayList<String> l = scriptletSpec.get(d); if (l == null) scriptletSpec.put(d, l = new ArrayList<String>(2)); l.add(call); }
        for (String d : excs) { HashSet<String> e = scriptletEx.get(d); if (e == null) scriptletEx.put(d, e = new HashSet<String>(2)); e.add(call); }
        scriptlets++;
    }

    /** uBlock Origin syntax: name, arg, arg (commas inside an argument are written "\,"; quotes are optional). */
    static ArrayList<String> plainArgs(String body) {
        ArrayList<String> out = new ArrayList<String>();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            // An argument that is quoted from its first character to its last may contain plain commas.
            if ((c == '\'' || c == '"' || c == '`') && b.toString().trim().isEmpty()) {
                int end = closingQuote(body, i);
                if (end > 0) {
                    out.add(body.substring(i + 1, end).replace("\\,", ","));
                    b.setLength(0);
                    i = end + 1;
                    while (i < body.length() && body.charAt(i) != ',') i++;
                    if (i >= body.length()) return out.size() > 12 ? null : out;
                    continue;
                }
            }
            if (c == '\\' && i + 1 < body.length() && body.charAt(i + 1) == ',') { b.append(','); i++; continue; }
            if (c == ',') { out.add(unquote(b.toString().trim())); b.setLength(0); continue; }
            b.append(c);
        }
        out.add(unquote(b.toString().trim()));
        return out.size() > 12 ? null : out;
    }

    /** The quote that ends an argument opened at from: followed only by spaces and then a comma or the end; or -1. */
    private static int closingQuote(String body, int from) {
        char q = body.charAt(from);
        for (int i = from + 1; i < body.length(); i++) {
            if (body.charAt(i) != q || body.charAt(i - 1) == '\\') continue;
            int j = i + 1;
            while (j < body.length() && body.charAt(j) == ' ') j++;
            if (j >= body.length() || body.charAt(j) == ',') return i;
        }
        return -1;
    }

    /** AdGuard syntax: 'name', 'arg', "arg" (every argument quoted). */
    static ArrayList<String> quotedArgs(String body) {
        ArrayList<String> out = new ArrayList<String>();
        int i = 0, n = body.length();
        while (i < n) {
            while (i < n && (body.charAt(i) == ' ' || body.charAt(i) == ',')) i++;
            if (i >= n) break;
            char q = body.charAt(i);
            if (q != '\'' && q != '"') return null;
            StringBuilder b = new StringBuilder();
            i++;
            while (i < n && body.charAt(i) != q) {
                if (body.charAt(i) == '\\' && i + 1 < n) i++;
                b.append(body.charAt(i++));
            }
            if (i >= n) return null;
            i++;
            out.add(b.toString());
        }
        return out.size() > 12 ? null : out;
    }

    static String unquote(String a) {
        if (a.length() >= 2 && ((a.startsWith("'") && a.endsWith("'")) || (a.startsWith("\"") && a.endsWith("\"")) || (a.startsWith("`") && a.endsWith("`"))))
            return a.substring(1, a.length() - 1);
        return a;
    }

    /**
     * The scriptlets for one frame host, as a JSON array of [name, args...], or null when there are none.
     * site is the host's registrable domain, for entity rules such as "google.*".
     */
    String scriptletsFor(String host, String site) {
        if (host == null || pageAllowed(host)) return null;
        ArrayList<String> own = new ArrayList<String>();
        HashSet<String> exHere = new HashSet<String>(scriptletGenericEx);
        ArrayList<String> keys = new ArrayList<String>();
        String h = host;
        while (true) {
            keys.add(h);
            int d = h.indexOf('.');
            if (d < 0) break;
            h = h.substring(d + 1);
            if (h.indexOf('.') < 0) break;
        }
        if (site != null && site.indexOf('.') > 0) {
            String label = site.substring(0, site.indexOf('.'));       // google.co.uk -> google.*
            String prefix = host.length() > site.length() ? host.substring(0, host.length() - site.length()) : "";
            keys.add(prefix + label + ".*");
            if (!prefix.isEmpty()) keys.add(label + ".*");
        }
        for (String k : keys) {
            ArrayList<String> l = scriptletSpec.get(k);
            if (l != null) own.addAll(l);
            HashSet<String> e = scriptletEx.get(k);
            if (e != null) exHere.addAll(e);
        }
        if (exHere.contains("")) return null;
        if (!suffixIn(noGeneric, host)) own.addAll(scriptletGeneric);
        LinkedHashSet<String> calls = new LinkedHashSet<String>(own);
        calls.removeAll(exHere);
        if (calls.isEmpty()) return null;
        StringBuilder b = new StringBuilder("[");
        int count = 0;
        for (String c : calls) { if (count++ > 0) b.append(','); b.append(c); if (count >= 400) break; }
        return b.append(']').toString();
    }

    String hideScript(String page) { return hideScript(page, true); }

    /** withGeneric = false: only the rules written for this site (lighter, for phones with little memory). */
    String hideScript(String page, boolean withGeneric) {
        if (page == null || pageAllowed(page)) return null;
        ArrayList<String> own = new ArrayList<String>();
        HashSet<String> exHere = new HashSet<String>();
        String h = page;
        while (true) {
            ArrayList<String> l = spec.get(h);
            if (l != null) own.addAll(l);
            HashSet<String> e = specEx.get(h);
            if (e != null) exHere.addAll(e);
            int d = h.indexOf('.');
            if (d < 0) break;
            h = h.substring(d + 1);
            if (h.indexOf('.') < 0) break;
        }
        if (!exHere.isEmpty()) own.removeAll(exHere);
        own=new ArrayList<String>(new LinkedHashSet<String>(own));
        boolean gen = withGeneric && !generic.isEmpty() && !suffixIn(noGeneric, page);
        String genJs = null;
        if (gen) {
            boolean touches = false;
            for (String x : exHere) if (generic.contains(x)) { touches = true; break; }
            if (touches) {
                HashSet<String> skip = new HashSet<String>(genericEx);
                skip.addAll(exHere);
                genJs = json(generic, skip);
            } else genJs = genericJson();
        }
        if (own.isEmpty() && genJs == null) return null;
        StringBuilder b = new StringBuilder(64 + (genJs == null ? 0 : genJs.length()));
        b.append("(function(){try{if(window.__nbHide)return;window.__nbHide=1;var G=").append(genJs == null ? "[]" : genJs)
         .append(",O=").append(json(own, null))
         .append(";var st=document.createElement('style');st.id='nb-hide';(document.head||document.documentElement).appendChild(st);")
         .append("var sh=st.sheet;function add(L){for(var i=0;i<L.length;i+=60){var c=L.slice(i,i+60);")
         .append("try{sh.insertRule(c.join(',')+'{display:none!important}',sh.cssRules.length)}catch(e){")
         .append("for(var j=0;j<c.length;j++){try{sh.insertRule(c[j]+'{display:none!important}',sh.cssRules.length)}catch(e2){}}}}}")
         .append("add(O);add(G);}catch(e){}})()");
        return b.toString();
    }

    private synchronized String genericJson() {
        if (genericJs == null) genericJs = json(generic, genericEx);
        return genericJs;
    }

    static String json(Iterable<String> items, java.util.Set<String> skip) {
        StringBuilder b = new StringBuilder("[");
        boolean first = true;
        for (String s : items) {
            if (skip != null && skip.contains(s)) continue;
            if (!first) b.append(',');
            first = false;
            Store.quote(b, s);
        }
        return b.append(']').toString();
    }
}
