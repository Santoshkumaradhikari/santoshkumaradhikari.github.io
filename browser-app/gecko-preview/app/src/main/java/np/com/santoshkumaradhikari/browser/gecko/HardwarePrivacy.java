package np.com.santoshkumaradhikari.browser.gecko;

import androidx.annotation.OptIn;
import org.mozilla.geckoview.ExperimentalGeckoViewApi;
import org.mozilla.geckoview.GeckoPreferenceController;
import org.mozilla.geckoview.GeckoPreferenceController.GeckoPreference;
import org.mozilla.geckoview.GeckoPreferenceController.SetGeckoPreference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Main-thread-only, serialized preference requests. Defaults are process-local and reversible.
 *  Never writes arbitrary names or the persistent user branch. Readback is not a page-side test.
 */
@OptIn(markerClass = ExperimentalGeckoViewApi.class)
final class HardwarePrivacy {
    private static final Map<String,Boolean> LOCK = new LinkedHashMap<>();
    static {
        LOCK.put("device.sensors.enabled", false);
        LOCK.put("dom.webaudio.enabled", false);
        LOCK.put("webgl.disabled", true);
    }
    private final Map<String,Boolean> original = new LinkedHashMap<>();
    private Boolean attempted = false;
    private boolean busy, requested;
    private String status = "Hardware APIs use engine defaults";
    private Runnable updated;
    String status() { return status; }

    void apply(boolean enabled, Runnable changed) {
        requested = enabled;
        if (busy) { updated = changed; return; }
        if (attempted == requested) return;
        updated = changed;
        final boolean desired = requested;
        busy = true;
        status = "Applying hardware policy; not yet verified";
        try {
            GeckoPreferenceController.getGeckoPrefs(new ArrayList<>(LOCK.keySet())).accept(
                prefs -> {
                    try {
                        List<SetGeckoPreference<?>> writes = new ArrayList<>();
                        for (GeckoPreference<?> pref : prefs) {
                            if (!LOCK.containsKey(pref.pref) || !(pref.defaultValue instanceof Boolean)) continue;
                            if (desired) original.putIfAbsent(pref.pref, (Boolean)pref.defaultValue);
                            Boolean value = desired ? LOCK.get(pref.pref) : original.get(pref.pref);
                            if (value != null) writes.add(SetGeckoPreference.setBoolPref(pref.pref, value,
                                    GeckoPreferenceController.PREF_BRANCH_DEFAULT));
                        }
                        if (writes.isEmpty()) { finish(desired, "Hardware preferences unavailable; unverified"); return; }
                        GeckoPreferenceController.setGeckoPrefs(writes).accept(
                            results -> verify(desired), error -> finish(desired, "Hardware preference write failed; unverified"));
                    } catch (RuntimeException | LinkageError error) { finish(desired, "Hardware preference API unavailable; unverified"); }
                }, error -> finish(desired, "Hardware preference read failed; unverified"));
        } catch (RuntimeException | LinkageError error) { finish(desired, "Hardware preference API unavailable; unverified"); }
    }

    private void verify(boolean desired) {
        try {
            GeckoPreferenceController.getGeckoPrefs(new ArrayList<>(LOCK.keySet())).accept(prefs -> {
                int matched = 0;
                Map<String,Boolean> expected = desired ? LOCK : original;
                for (GeckoPreference<?> pref : prefs) {
                    if (!expected.containsKey(pref.pref)) continue;
                    Boolean value = expected.get(pref.pref);
                    if (value.equals(pref.defaultValue) && (!desired || value.equals(pref.getValue()))) matched++;
                }
                finish(desired, (desired ? "Hardware API disable readback " : "Hardware default restore readback ")
                        + matched + "/" + LOCK.size() + " · reload pages; device test required");
                // Keep original values even if a write fails so later toggles can retry restoration.
            }, error -> finish(desired, "Hardware preference readback failed; unverified"));
        } catch (RuntimeException | LinkageError error) { finish(desired, "Hardware preference readback unavailable; unverified"); }
    }
    private void finish(boolean desired, String message) {
        status = message;
        attempted = desired;
        busy = false;
        Runnable callback = updated;
        updated = null;
        if (callback != null) callback.run();
        if (requested != desired) apply(requested, callback);
    }
}
