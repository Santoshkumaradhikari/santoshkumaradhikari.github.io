package np.com.santoshkumaradhikari.browser.gecko;

import java.net.URLDecoder;
import java.util.Locale;

/**
 * Brave-style link and embed privacy, in plain Java (no Android classes, so it can be tested on its own).
 * - De-AMP: Google and AMP-cache viewer addresses open the publisher's own page instead.
 * - Debounce: well-known redirect links (google.com/url, l.facebook.com, out.reddit.com ...) skip straight to
 *   where they lead, so the redirecting company does not see the click. Only http(s) destinations are followed.
 * - Social embeds: Facebook's SDK and embedded posts, X (Twitter) embeds and LinkedIn embeds inside other sites.
 */
final class BravePrivacy {
    static final int SOCIAL_REASON = 8;   // Shields.reasons[8] = "Social embed"
    static final int SOCIAL_ALLOWED = -1; // a social embed the person allows: not blocked by filter lists either

    private BravePrivacy() { }

    /** The address to open instead of url (after up to three AMP / redirect skips), or null to leave it alone. */
    static String skip(String url, boolean amp, boolean bounce) {
        String now = url, out = null;
        for (int i = 0; i < 3 && now != null; i++) {
            String next = amp ? deAmp(now) : null;
            if (next == null && bounce) next = debounce(now);
            if (next == null || next.equals(now)) break;
            out = now = next;
        }
        return out;
    }

    // ---------------- De-AMP ----------------

    static String deAmp(String url) {
        Parts p = Parts.of(url);
        if (p == null) return null;
        String rest = null;
        boolean secure = false;
        if (googleHost(p.host) || p.host.equals("www.bing.com") || p.host.equals("bing.com")) {
            if (p.path.startsWith("/amp/s/")) { rest = p.after("/amp/s/".length()); secure = true; }
            else if (p.path.startsWith("/amp/")) rest = p.after("/amp/".length());
        } else if (p.host.endsWith(".cdn.ampproject.org")) {
            for (String pre : new String[]{"/c/s/", "/v/s/"}) if (p.path.startsWith(pre)) { rest = p.after(pre.length()); secure = true; }
            if (rest == null) for (String pre : new String[]{"/c/", "/v/"}) if (p.path.startsWith(pre)) rest = p.after(pre.length());
        }
        if (rest == null || rest.isEmpty()) return null;
        String target = (secure ? "https://" : "http://") + rest;
        Parts t = Parts.of(target);
        if (t == null || t.host.indexOf('.') < 0 || t.host.endsWith(".cdn.ampproject.org")) return null;
        return target;
    }

    static boolean googleHost(String h) {
        return h.matches("(www\\.)?google\\.[a-z]{2,3}(\\.[a-z]{2})?");
    }

    // ---------------- Debounce ----------------

    /** host (exact, or "*google" for any Google search domain), path prefix, parameter holding the destination */
    private static final String[][] BOUNCE = {
            {"*google", "/url", "q"}, {"*google", "/url", "url"},
            {"l.facebook.com", "/l.php", "u"}, {"lm.facebook.com", "/l.php", "u"}, {"l.messenger.com", "/l.php", "u"},
            {"l.instagram.com", "/", "u"},
            {"out.reddit.com", "/", "url"},
            {"www.youtube.com", "/redirect", "q"}, {"m.youtube.com", "/redirect", "q"},
            {"slack-redir.net", "/link", "url"},
            {"t.umblr.com", "/redirect", "z"},
            {"steamcommunity.com", "/linkfilter/", "url"}, {"steamcommunity.com", "/linkfilter/", "u"},
            {"vk.com", "/away.php", "to"}, {"m.vk.com", "/away.php", "to"}, {"away.vk.com", "/away.php", "to"},
            {"go.redirectingat.com", "/", "url"},
            {"www.awin1.com", "/cread.php", "ued"},
            {"click.linksynergy.com", "/deeplink", "murl"}, {"click.linksynergy.com", "/link", "murl"},
            {"duckduckgo.com", "/l/", "uddg"},
            {"exit.sc", "/", "url"},
            {"www.linkedin.com", "/redir/redirect", "url"},
            {"www.pinterest.com", "/offsite/", "url"},
            {"clickserve.dartsearch.net", "/link/click", "ds_dest_url"},
    };

    static String debounce(String url) {
        Parts p = Parts.of(url);
        if (p == null || p.query == null) return null;
        for (String[] r : BOUNCE) {
            boolean hostOk = r[0].equals("*google") ? googleHost(p.host) : p.host.equals(r[0]);
            if (!hostOk || !p.path.startsWith(r[1])) continue;
            String v = param(p.query, r[2]);
            if (v == null) continue;
            Parts d = Parts.of(v);
            if (d == null || d.host.isEmpty() || d.host.equals(p.host)) continue;
            return v;
        }
        // href.li/?https://example.com
        if (p.host.equals("href.li") && (p.query.startsWith("http://") || p.query.startsWith("https://"))) {
            Parts d = Parts.of(p.query);
            if (d != null) return p.query;
        }
        return null;
    }

    static String param(String query, String name) {
        for (String kv : query.split("&")) {
            int eq = kv.indexOf('=');
            if (eq <= 0 || !kv.substring(0, eq).equals(name)) continue;
            try { return URLDecoder.decode(kv.substring(eq + 1), "UTF-8"); }
            catch (Exception e) { return null; }
        }
        return null;
    }

    // ---------------- Social embeds ----------------

    /**
     * For a request for host/url inside a page of pageSite (a base domain): SOCIAL_REASON when it is a social embed
     * that is switched off, SOCIAL_ALLOWED when it is one that is switched on (Brave lets these through even when a
     * filter list names them), or 0 when it is not a social embed.
     */
    static int social(String pageSite, String host, String url, boolean allowFb, boolean allowX, boolean allowLinkedIn) {
        if (host == null || url == null || pageSite == null) return 0;
        host = host.toLowerCase(Locale.ROOT);
        Parts p = Parts.of(url);
        String path = p == null ? "/" : p.path.toLowerCase(Locale.ROOT);
        boolean fb = host.equals("connect.facebook.net") || host.equals("staticxx.facebook.com")
                || ((host.equals("www.facebook.com") || host.equals("facebook.com") || host.equals("m.facebook.com") || host.equals("web.facebook.com"))
                    && (path.startsWith("/plugins/") || path.matches("/v\\d+(\\.\\d+)?/plugins/.*")));
        if (fb) return site(pageSite, "facebook.com", "messenger.com", "instagram.com", "fb.com", "facebook.net", "whatsapp.com") ? 0
                : allowFb ? SOCIAL_ALLOWED : SOCIAL_REASON;
        boolean x = host.equals("platform.twitter.com") || host.equals("syndication.twitter.com") || host.equals("cdn.syndication.twimg.com")
                || host.equals("platform.x.com") || host.equals("syndication.x.com") || host.equals("publish.twitter.com") || host.equals("publish.x.com");
        if (x) return site(pageSite, "twitter.com", "x.com", "twimg.com", "t.co") ? 0 : allowX ? SOCIAL_ALLOWED : SOCIAL_REASON;
        boolean li = host.equals("platform.linkedin.com")
                || ((host.equals("www.linkedin.com") || host.equals("linkedin.com")) && path.startsWith("/embed/"));
        if (li) return site(pageSite, "linkedin.com", "licdn.com", "lnkd.in") ? 0 : allowLinkedIn ? SOCIAL_ALLOWED : SOCIAL_REASON;
        return 0;
    }

    private static boolean site(String pageSite, String... own) {
        for (String o : own) if (pageSite.equals(o)) return true;
        return false;
    }

    /** scheme://host/path?query, split by hand (java.net.URI refuses many real-world links). */
    static final class Parts {
        String host, path, query, raw;
        int pathStart;

        static Parts of(String url) {
            if (url == null) return null;
            String lower = url.toLowerCase(Locale.ROOT);
            int start;
            if (lower.startsWith("https://")) start = 8;
            else if (lower.startsWith("http://")) start = 7;
            else return null;
            int end = start;
            while (end < url.length() && "/?#".indexOf(url.charAt(end)) < 0) end++;
            String authority = url.substring(start, end);
            if (authority.isEmpty() || authority.indexOf('@') >= 0 || authority.indexOf('\\') >= 0) return null;
            Parts p = new Parts();
            int colon = authority.lastIndexOf(':');
            p.host = (colon > 0 && authority.indexOf(']') < colon ? authority.substring(0, colon) : authority).toLowerCase(Locale.ROOT);
            if (!p.host.matches("[a-z0-9.\\-\\[\\]:]+")) return null;
            int hash = url.indexOf('#', end);
            String rest = hash < 0 ? url.substring(end) : url.substring(end, hash);
            int q = rest.indexOf('?');
            p.path = q < 0 ? rest : rest.substring(0, q);
            if (p.path.isEmpty()) p.path = "/";
            p.query = q < 0 ? null : rest.substring(q + 1);
            p.raw = url;
            p.pathStart = end;
            return p;
        }

        /** Everything after the first n characters of the path (including the query and fragment). */
        String after(int n) { return raw.substring(pathStart + n); }
    }
}
