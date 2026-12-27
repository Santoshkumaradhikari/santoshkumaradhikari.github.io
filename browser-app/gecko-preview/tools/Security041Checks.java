package np.com.santoshkumaradhikari.browser.gecko;
public final class Security041Checks {
    static int n;
    static void ok(boolean result){if(!result)throw new AssertionError("case "+(n+1)); n++;}
    public static void main(String[] args) {
        String a="a".repeat(64), b="b".repeat(64), f="nepal-browser-lab-0.4.1.apk";
        ok(a.equals(UpdateDigest.expected(b+"  other.apk\n"+a+"  "+f+"\n", f)));
        ok(a.equals(UpdateDigest.expected(a+" *"+f+"\r\n", f)));
        ok(UpdateDigest.expected(a+"  other.apk", f)==null);
        ok(UpdateDigest.expected(a+"  "+f+"\n"+b+"  "+f, f)==null);
        ok(UpdateDigest.expected(a+"  ../"+f, f)==null);
        ok(UpdateDigest.expected("bad  "+f, f)==null);
        String json="[{\"ref\":\"refs/tags/nepal-browser-gecko-preview-v0.4.1\"},{\"ref\":\"refs/tags/nepal-browser-lab-update-v0.4.2\"},{\"ref\":\"refs/tags/nepal-browser-lab-update-v9.0.0-test\"}]";
        ok(UpdateTags.newestFirst(json).size()==1);
        ok(UpdateTags.newestFirst(json,true).size()==1);
        ok(UpdateTags.name(UpdateTags.newestFirst(json,true).get(0)).equals("0.4.2"));
        ok(UpdateTags.name(UpdateTags.newestFirst(json).get(0)).equals("0.4.1"));
        System.out.println("Security 0.4.1 signed update isolation and checksum parser: "+n+" passed");
    }
}
