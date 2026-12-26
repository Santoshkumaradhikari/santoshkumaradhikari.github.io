package np.com.santoshkumaradhikari.browser.gecko;

public final class UpdateTagsChecks {
    public static void main(String[] a) throws Exception {
        String j = "[{\"ref\":\"refs/tags/nepal-browser-gecko-preview-v0.3.9\"},{\"ref\": \"refs/tags/nepal-browser-gecko-preview-v0.3.43\"},"
                + "{\"ref\":\"refs/tags/nepal-browser-gecko-preview-v0.4.0\"},{\"ref\":\"refs/tags/nepal-browser-gecko-preview-v0.4.0-test\"},"
                + "{\"ref\":\"refs/tags/x-nepal-browser-gecko-preview-v9.9.9\"},{\"ref\":\"refs/heads/nepal-browser-gecko-preview-v9.9.9\"}]";
        StringBuilder b = new StringBuilder();
        for (int[] v : UpdateTags.newestFirst(a.length > 0 ? new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[0]))) : j)) b.append(UpdateTags.name(v)).append(' ');
        if (a.length > 0) { System.out.println(b); return; }
        if (!b.toString().equals("0.4.0 0.3.43 0.3.9 ")) throw new AssertionError(b);
        if (!UpdateTags.newestFirst(null).isEmpty() || !UpdateTags.newestFirst("rate limit").isEmpty()) throw new AssertionError("empty");
        System.out.println("Update tags: 3 checks passed");
    }
}
