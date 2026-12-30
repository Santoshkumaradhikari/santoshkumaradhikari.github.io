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

/**
 * One switch over a fixed set of engine preferences, written to the process-local default branch (as HardwarePrivacy
 * does it), so switching off or restarting restores the engine's own values. Main thread only. What the app reports
 * is the engine's readback, never the wish.
 */
@OptIn(markerClass = ExperimentalGeckoViewApi.class)
final class EngineGuard {
    /** Other sites learn only which site you came from, never the page, also when a page asks for more. */
    static EngineGuard referrer() {
        return new EngineGuard("Referrer trimming").want("network.http.referer.XOriginTrimmingPolicy", 2)
                .want("browser.send_pings", false);
    }
    /** No connections, lookups or downloads for links you have not opened. */
    static EngineGuard speculation() {
        return new EngineGuard("Background connections").want("network.http.speculative-parallel-limit", 0)
                .want("network.dns.disablePrefetch", true).want("network.dns.disablePrefetchFromHTTPS", true)
                .want("network.prefetch-next", false).want("network.early-hints.enabled", false)
                .want("network.captive-portal-service.enabled", false).want("network.connectivity-service.enabled", false);
    }
    /** Fewer engine parts that attacks have used: no run-time compiled code, WebAssembly, MathML or complex fonts. */
    static EngineGuard hardened() {
        return new EngineGuard("Hardened engine").want("javascript.options.wasm", false)
                .want("javascript.options.ion", false).want("javascript.options.baselinejit", false)
                .want("javascript.options.native_regexp", false).want("mathml.disabled", true)
                .want("gfx.font_rendering.opentype_svg.enabled", false)
                .want("gfx.font_rendering.graphite.enabled", false).want("dom.webgpu.enabled", false);
    }

    private final String name;
    private final Map<String, Object> wanted = new LinkedHashMap<>();
    private final Map<String, Object> original = new LinkedHashMap<>();
    private boolean attempted, busy, requested;
    private Runnable updated;
    private String status;

    private EngineGuard(String name) { this.name = name; status = name + ": engine default"; }
    private EngineGuard want(String pref, Object value) { wanted.put(pref, value); return this; }
    String status() { return status; }

    void apply(boolean enabled, Runnable changed) {
        requested = enabled;
        if (busy) { updated = changed; return; }
        if (attempted == requested) return;
        updated = changed;
        final boolean desired = requested;
        busy = true;
        try {
            GeckoPreferenceController.getGeckoPrefs(new ArrayList<>(wanted.keySet())).accept(prefs -> {
                try {
                    List<SetGeckoPreference<?>> writes = new ArrayList<>();
                    for (GeckoPreference<?> p : prefs) {
                        Object value = wanted.get(p.pref);
                        // A preference this engine does not have, or has with another type, is left alone.
                        if (value == null || p.defaultValue == null || value.getClass() != p.defaultValue.getClass()) continue;
                        if (desired) { if (!original.containsKey(p.pref)) original.put(p.pref, p.defaultValue); }
                        else { value = original.get(p.pref); if (value == null) continue; }
                        writes.add(value instanceof Boolean
                                ? SetGeckoPreference.setBoolPref(p.pref, (Boolean) value, GeckoPreferenceController.PREF_BRANCH_DEFAULT)
                                : SetGeckoPreference.setIntPref(p.pref, (Integer) value, GeckoPreferenceController.PREF_BRANCH_DEFAULT));
                    }
                    if (writes.isEmpty()) { finish(desired, "not available in this engine"); return; }
                    GeckoPreferenceController.setGeckoPrefs(writes).accept(done -> verify(desired), e -> finish(desired, "could not be applied"));
                } catch (RuntimeException | LinkageError e) { finish(desired, "not available in this engine"); }
            }, e -> finish(desired, "could not be read"));
        } catch (RuntimeException | LinkageError e) { finish(desired, "not available in this engine"); }
    }

    private void verify(boolean desired) {
        try {
            GeckoPreferenceController.getGeckoPrefs(new ArrayList<>(wanted.keySet())).accept(prefs -> {
                int matched = 0;
                for (GeckoPreference<?> p : prefs) {
                    Object value = desired ? wanted.get(p.pref) : original.get(p.pref);
                    if (value != null && value.equals(p.getValue())) matched++;
                }
                finish(desired, desired ? "on, engine confirms " + matched + " of " + wanted.size() : "engine default restored");
            }, e -> finish(desired, "applied, not confirmed"));
        } catch (RuntimeException | LinkageError e) { finish(desired, "applied, not confirmed"); }
    }

    private void finish(boolean desired, String message) {
        status = name + ": " + message;
        android.util.Log.i("NepalBrowserGecko", "guard " + status);
        attempted = desired;
        busy = false;
        Runnable callback = updated;
        updated = null;
        if (callback != null) callback.run();
        if (requested != desired) apply(requested, callback);
    }
}
