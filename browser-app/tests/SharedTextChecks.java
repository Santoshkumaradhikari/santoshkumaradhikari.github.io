package np.com.santoshkumaradhikari.browser.gecko;

public final class SharedTextChecks {
    private static int cases;
    static void expect(CharSequence input, Boolean link, String value) {
        SharedText actual = SharedText.parse(input);
        if (link == null ? actual != null : actual == null || actual.link != link || !value.equals(actual.value))
            throw new AssertionError("Share check #" + (cases + 1));
        cases++;
    }
    public static void main(String[] args) {
        expect("https://example.org/video?x=a%20b#t=32", true, "https://example.org/video?x=a%20b#t=32");
        expect("Watch now\nhttps://youtu.be/example\nShare from YouTube", true, "https://youtu.be/example");
        expect("Watch (https://example.org/watch)", true, "https://example.org/watch");
        expect("HTTP://example.org:8080/", true, "HTTP://example.org:8080/");
        expect("  नेपाली calendar  ", false, "नेपाली calendar");
        expect(new StringBuilder("London weather"), false, "London weather");
        expect("https://example.org https://example.org", true, "https://example.org");
        expect("https://example.org https://other.example", null, null);
        expect("file:///sdcard/current.jpg", null, null);
        expect("Content://example/private", null, null);
        expect("javascript:alert(1)", null, null);
        expect("Link: (intent://example.org)", null, null);
        expect("ftp://example.org/", null, null);
        expect("custom://open?url=https://example.org", null, null);
        expect("https://username:secret@example.org/", null, null);
        expect("https://example.org:65536/", null, null);
        expect("https://", null, null);
        expect("https://exa\u202emple.org/", null, null);
        expect(" ", null, null);
        expect(null, null, null);
        expect("a".repeat(4097), null, null);
        System.out.println(cases + " Sharesheet parsing checks passed.");
    }
}
