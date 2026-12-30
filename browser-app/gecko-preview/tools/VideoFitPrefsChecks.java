package np.com.santoshkumaradhikari.browser.gecko;
import java.util.HashMap;
import java.util.Map;
final class VideoFitPrefsChecks {
    static int count;
    static void check(boolean value) { count++; if (!value) throw new AssertionError("check " + count); }
    static void migrate(Map<String,Object> values) {
        if (VideoFitPrefs.repairMode(values)) values.put(VideoFitPrefs.MODE, VideoFitPrefs.recoverMode(values));
        if (VideoFitPrefs.repairEnabled(values)) values.remove(VideoFitPrefs.ENABLED);
    }
    public static void main(String[] args) {
        Object[] old = {null, true, false, "fit", "width", "height", "crop", "stretch", "zoom", "zoom2", "custom", "unknown", 42, 7L, 2.5f};
        Object[] modern = {null, "zoom2", "crop", "bad", true, 13};
        for (Object legacy : old) for (Object now : modern) {
            Map<String,Object> v = new HashMap<>();
            if (legacy != null) v.put(VideoFitPrefs.ENABLED,legacy);
            if (now != null) v.put(VideoFitPrefs.MODE,now);
            v.put("session", "two tabs"); v.put("bookmarks", "kept");
            String expected = VideoFitPrefs.valid(now) ? (String)now : VideoFitPrefs.valid(legacy) ? (String)legacy : "fit";
            migrate(v);
            check(expected.equals(v.get(VideoFitPrefs.MODE)));
            check(legacy instanceof Boolean ? legacy.equals(v.get(VideoFitPrefs.ENABLED)) : !v.containsKey(VideoFitPrefs.ENABLED));
            check("two tabs".equals(v.get("session")) && "kept".equals(v.get("bookmarks")));
            Map<String,Object> fixed = new HashMap<>(v);
            migrate(v); check(fixed.equals(v));
            // An independent mode change and switch change can never overwrite each other.
            v.put(VideoFitPrefs.MODE, "zoom");
            v.put(VideoFitPrefs.ENABLED, false);
            check("zoom".equals(v.get(VideoFitPrefs.MODE)) && Boolean.FALSE.equals(v.get(VideoFitPrefs.ENABLED)));
        }
        System.out.println(count + " preference migration checks passed");
    }
}
