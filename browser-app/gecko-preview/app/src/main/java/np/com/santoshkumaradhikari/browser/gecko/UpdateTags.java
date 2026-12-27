package np.com.santoshkumaradhikari.browser.gecko;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The update channel's version numbers, read from GitHub's list of tags. No Android classes, so it is tested alone. */
final class UpdateTags {
    private UpdateTags() { }

    static final String PREFIX = "nepal-browser-gecko-preview-v";
    static final String LAB_PREFIX = "nepal-browser-lab-update-v";
    private static final Pattern REF = Pattern.compile("\"ref\"\\s*:\\s*\"refs/tags/" + PREFIX + "(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})\"");

    /** Every channel version, newest first. Anything that is not exactly a channel tag is ignored. */
    static List<int[]> newestFirst(String refs) {
        return newestFirst(refs, false);
    }

    static List<int[]> newestFirst(String refs, boolean lab) {
        List<int[]> out = new ArrayList<>();
        Pattern pattern = lab ? Pattern.compile(REF.pattern().replace(PREFIX, LAB_PREFIX)) : REF;
        Matcher m = pattern.matcher(refs == null ? "" : refs);
        while (m.find()) out.add(new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))});
        out.sort((a, b) -> compare(b, a));
        return out;
    }

    static int compare(int[] a, int[] b) {
        for (int i = 0; i < 3; i++) if (a[i] != b[i]) return a[i] < b[i] ? -1 : 1;
        return 0;
    }

    static String name(int[] v) { return v[0] + "." + v[1] + "." + v[2]; }
}
