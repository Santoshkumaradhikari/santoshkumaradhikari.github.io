package np.com.santoshkumaradhikari.browser.gecko;

/** Checks of BravePrivacy (De-AMP, debounce, social embeds). Plain Java: javac -d out BravePrivacy.java BravePrivacyChecks.java */
public final class BravePrivacyChecks {
    static int n = 0;
    static void eq(Object got, Object want, String what) {
        if (want == null ? got != null : !want.equals(got)) throw new AssertionError(what + ": got " + got + ", want " + want);
        n++;
    }
    public static void main(String[] a) {
        // De-AMP
        eq(BravePrivacy.deAmp("https://www.google.com/amp/s/www.example.com/news/story.amp.html"), "https://www.example.com/news/story.amp.html", "google amp/s");
        eq(BravePrivacy.deAmp("https://www.google.co.uk/amp/www.example.com/a?x=1"), "http://www.example.com/a?x=1", "google amp http");
        eq(BravePrivacy.deAmp("https://www-example-com.cdn.ampproject.org/c/s/www.example.com/a/b"), "https://www.example.com/a/b", "amp cache c/s");
        eq(BravePrivacy.deAmp("https://www-example-com.cdn.ampproject.org/v/s/www.example.com/a?amp_js_v=0.1#x"), "https://www.example.com/a?amp_js_v=0.1#x", "amp cache v/s");
        eq(BravePrivacy.deAmp("https://www.google.com/search?q=amp"), null, "google search untouched");
        eq(BravePrivacy.deAmp("https://www.google.com/amp/s/"), null, "empty amp");
        eq(BravePrivacy.deAmp("https://www.google.com/amp/s/localhost/x"), null, "no dot host");
        eq(BravePrivacy.deAmp("https://evil.com/amp/s/www.example.com"), null, "other host");
        eq(BravePrivacy.deAmp("https://www.google.com/amp/s/user@evil.com/"), null, "userinfo refused");
        // Debounce
        eq(BravePrivacy.debounce("https://www.google.com/url?sa=t&q=https%3A%2F%2Fexample.org%2Fpage%3Fa%3D1&ved=x"), "https://example.org/page?a=1", "google url");
        eq(BravePrivacy.debounce("https://l.facebook.com/l.php?u=https%3A%2F%2Fnews.example.com%2F&h=AT0"), "https://news.example.com/", "facebook");
        eq(BravePrivacy.debounce("https://out.reddit.com/t3_abc?url=https%3A%2F%2Fexample.com%2Fx&token=1"), "https://example.com/x", "reddit");
        eq(BravePrivacy.debounce("https://www.youtube.com/redirect?event=video&q=https%3A%2F%2Fexample.com"), "https://example.com", "youtube");
        eq(BravePrivacy.debounce("https://duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2F&rut=1"), "https://example.com/", "ddg");
        eq(BravePrivacy.debounce("https://href.li/?https://example.com/x"), "https://example.com/x", "href.li");
        eq(BravePrivacy.debounce("https://www.google.com/url?q=javascript%3Aalert(1)"), null, "javascript refused");
        eq(BravePrivacy.debounce("https://www.google.com/url?q=intent%3A%2F%2Fx"), null, "intent refused");
        eq(BravePrivacy.debounce("https://www.google.com/url?q=https%3A%2F%2Fwww.google.com%2Fsearch"), null, "same host kept");
        eq(BravePrivacy.debounce("https://example.com/l.php?u=https%3A%2F%2Fx.com"), null, "unknown redirector untouched");
        eq(BravePrivacy.debounce("https://www.google.com/search?q=https%3A%2F%2Fx.com"), null, "search not a redirect");
        // Chains
        eq(BravePrivacy.skip("https://www.google.co.uk/url?q=https%3A%2F%2Fwww.google.com%2Famp%2Fs%2Fexample.com%2Fa", true, true), "https://example.com/a", "redirect to amp");
        eq(BravePrivacy.skip("https://www.google.com/amp/s/example.com/a", false, true), null, "amp off");
        eq(BravePrivacy.skip("https://example.com/", true, true), null, "plain page");
        // Social embeds
        int S = BravePrivacy.SOCIAL_REASON;
        eq(BravePrivacy.social("news.com", "connect.facebook.net", "https://connect.facebook.net/en_US/sdk.js", false, true, true), S, "fb sdk blocked");
        eq(BravePrivacy.social("news.com", "connect.facebook.net", "https://connect.facebook.net/en_US/sdk.js", true, true, true), BravePrivacy.SOCIAL_ALLOWED, "fb allowed");
        eq(BravePrivacy.social("facebook.com", "connect.facebook.net", "https://connect.facebook.net/x.js", false, true, true), 0, "fb on its own site");
        eq(BravePrivacy.social("news.com", "www.facebook.com", "https://www.facebook.com/plugins/post.php?href=x", false, true, true), S, "fb plugin");
        eq(BravePrivacy.social("news.com", "www.facebook.com", "https://www.facebook.com/v18.0/plugins/like.php", false, true, true), S, "fb versioned plugin");
        eq(BravePrivacy.social("news.com", "www.facebook.com", "https://www.facebook.com/somepage", false, true, true), 0, "fb page not embed");
        eq(BravePrivacy.social("news.com", "platform.twitter.com", "https://platform.twitter.com/widgets.js", true, false, true), S, "x widget");
        eq(BravePrivacy.social("x.com", "platform.twitter.com", "https://platform.twitter.com/widgets.js", true, false, true), 0, "x own site");
        eq(BravePrivacy.social("news.com", "platform.linkedin.com", "https://platform.linkedin.com/in.js", true, true, false), S, "linkedin sdk");
        eq(BravePrivacy.social("news.com", "www.linkedin.com", "https://www.linkedin.com/embed/feed/update/urn:li:share:1", true, true, false), S, "linkedin embed");
        eq(BravePrivacy.social("news.com", "www.linkedin.com", "https://www.linkedin.com/in/someone", true, true, false), 0, "linkedin profile link");
        eq(BravePrivacy.social("news.com", "platform.linkedin.com", "https://platform.linkedin.com/in.js", true, true, true), BravePrivacy.SOCIAL_ALLOWED, "linkedin allowed");
        eq(BravePrivacy.social("news.com", "ads.example.com", "https://ads.example.com/x.js", false, false, false), 0, "not social");
        System.out.println(n + " Brave privacy checks passed (De-AMP, debounce, social embeds).");
    }
}
