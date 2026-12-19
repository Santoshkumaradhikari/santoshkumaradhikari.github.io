package np.com.santoshkumaradhikari.browser.gecko;

/** Optional Gecko APIs are version-dependent. Check availability and readback before reporting a configuration.
 *  Readback is not a network or fingerprinting test. No provider is selected automatically.
 */
final class PrivacyEngineOptions {
    private final Object settings;
    private final Boolean initialFingerprint;
    private String appliedDns = "", dnsStatus = "Engine default; not measured";
    private Boolean appliedFingerprint;
    private String fingerprintStatus = "Engine default; not measured";
    PrivacyEngineOptions(Object settings) {
        this.settings = settings;
        Boolean initial = null;
        try { initial = (Boolean)get("getFingerprintingProtection"); } catch (Exception ignored) {}
        initialFingerprint = initial;
    }
    private Object get(String name) throws Exception { return settings.getClass().getMethod(name).invoke(settings); }
    private void set(String name, Class<?> type, Object value) throws Exception { settings.getClass().getMethod(name,type).invoke(settings,value); }
    static boolean dnsAllowed(String id) { return "default".equals(id) || "system".equals(id) || "quad9".equals(id) || "cloudflare".equals(id); }
    static String resolver(String id) {
        if ("quad9".equals(id)) return "https://dns.quad9.net/dns-query";
        if ("cloudflare".equals(id)) return "https://cloudflare-dns.com/dns-query";
        return null;
    }
    String dnsStatus() { return dnsStatus; }
    String fingerprintStatus() { return fingerprintStatus; }
    void apply(String dns, boolean fingerprint) {
        if (!dnsAllowed(dns)) dns = "default";
        if (!dns.equals(appliedDns)) {
            applyDns(dns);
            appliedDns = dns;
        }
        if (appliedFingerprint == null || appliedFingerprint != fingerprint) {
            applyFingerprint(fingerprint);
            appliedFingerprint = fingerprint;
        }
    }
    private void applyDns(String id) {
        // Unmodified installs retain the engine's default. "default" is not an option after explicit selection.
        if ("default".equals(id)) { dnsStatus = "Engine default; not measured"; return; }
        Integer oldMode = null; String oldUri = null;
        try {
            oldMode = (Integer)get("getTrustedRecusiveResolverMode"); // Gecko's documented spelling
            oldUri = (String)get("getTrustedRecursiveResolverUri");
            if (oldMode == null || oldUri == null) throw new IllegalStateException();
            String uri = resolver(id);
            int mode = uri == null ? 5 : 3; // documented TRR_MODE_DISABLED / TRR_MODE_ONLY
            // Verify both setters exist before touching either preference.
            settings.getClass().getMethod("setTrustedRecursiveResolverMode",int.class);
            settings.getClass().getMethod("setTrustedRecursiveResolverUri",String.class);
            if (uri != null) set("setTrustedRecursiveResolverUri",String.class,uri);
            set("setTrustedRecursiveResolverMode",int.class,mode);
            if (!Integer.valueOf(mode).equals(get("getTrustedRecusiveResolverMode")) ||
                    (uri != null && !uri.equals(get("getTrustedRecursiveResolverUri")))) throw new IllegalStateException();
            dnsStatus = uri == null ? "Engine reports system DNS; connection not measured" :
                    "Engine reports encrypted DNS only; leak test required";
        } catch (Exception ex) {
            boolean restored = false;
            if (oldMode != null && oldUri != null) try {
                set("setTrustedRecursiveResolverUri",String.class,oldUri);
                set("setTrustedRecursiveResolverMode",int.class,oldMode);
                restored = oldMode.equals(get("getTrustedRecusiveResolverMode")) && oldUri.equals(get("getTrustedRecursiveResolverUri"));
            } catch (Exception ignored) {}
            dnsStatus = restored ? "DNS option failed; previous configuration restored" : "DNS option unavailable or failed; configuration unverified";
        }
    }
    private void applyFingerprint(boolean enabled) {
        if (!enabled && appliedFingerprint == null) { fingerprintStatus = "Engine default; not measured"; return; }
        if (initialFingerprint == null) { fingerprintStatus = "Engine API unavailable; protection unverified"; return; }
        try {
            boolean desired = enabled || initialFingerprint;
            set("setFingerprintingProtection",boolean.class,desired);
            if (!Boolean.valueOf(desired).equals(get("getFingerprintingProtection"))) throw new IllegalStateException();
            fingerprintStatus = enabled ? "Engine reports extra fingerprint protection enabled; test required" : "Engine default restored; not measured";
        } catch (Exception ex) {
            fingerprintStatus = "Fingerprint setting failed; protection unverified";
        }
    }
    static boolean blocksAndroidPermission(String permission, boolean camera, boolean microphone, boolean location) {
        if (permission == null) return false;
        return (camera && "android.permission.CAMERA".equals(permission))
                || (microphone && "android.permission.RECORD_AUDIO".equals(permission))
                || (location && ("android.permission.ACCESS_COARSE_LOCATION".equals(permission)
                || "android.permission.ACCESS_FINE_LOCATION".equals(permission)));
    }
    static boolean blocksMedia(boolean video, boolean audio, boolean camera, boolean microphone) {
        return video && camera || audio && microphone;
    }
}
