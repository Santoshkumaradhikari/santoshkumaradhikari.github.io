package np.com.santoshkumaradhikari.browser.gecko;

import java.util.Map;

/** The fullscreen shortcut is a boolean, while the last size preset is a string. */
final class VideoFitPrefs {
    static final String ENABLED = "video_fit";
    static final String MODE = "video_fit_mode";
    static boolean valid(Object value) {
        return value instanceof String && java.util.Arrays.asList(
                "fit", "width", "height", "crop", "stretch", "zoom", "zoom2").contains(value);
    }

    // Keep the user's last choice when it can be recovered. The old key recorded only
    // one type, so a missing shortcut choice uses its documented default (on).
    static String recoverMode(Map<String, ?> all) {
        Object current = all.get(MODE);
        if (valid(current)) return (String) current;
        Object legacy = all.get(ENABLED);
        return valid(legacy) ? (String) legacy : "fit";
    }
    static boolean repairEnabled(Map<String, ?> all) {
        return all.containsKey(ENABLED) && !(all.get(ENABLED) instanceof Boolean);
    }
    static boolean repairMode(Map<String, ?> all) {
        return !valid(all.get(MODE));
    }
}
