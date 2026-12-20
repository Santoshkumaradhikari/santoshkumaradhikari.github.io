package np.com.santoshkumaradhikari.browser.gecko;

/** Optional Gecko APIs are version-dependent. Check availability and readback before reporting a configuration.
 *  Readback is not a network or fingerprinting test. No provider is selected automatically.
 */
final class PrivacyEngineOptions {
    private final Object settings;
    private Boolean initialFingerprint;
    private Boolean initialPrivate;
    private String initialOverrides;
    private Boolean appliedStrict;
    private String strictStatus = "Compatibility profile; native defaults";
    static final String[] STRICT_TARGETS = {"NavigatorUserAgent","HttpUserAgent","NavigatorAppVersion",
            "NavigatorPlatform","NavigatorOscpu","DeviceSensors","AudioContext","AudioSampleRate",
            "CanvasExtractionFromThirdPartiesIsBlocked","CanvasExtractionBeforeUserInputIsBlocked",
            // Retain Gecko's generic renderer and capability limits. Do not also enable the
            // alternative vendor modes: WebGLRenderInfo takes precedence.
            "WebGLRenderInfo","WebGLRenderCapability","WebGLRandomization",
            "EfficientCanvasRandomization","NavigatorHWConcurrency"};
    private String appliedDns = "", dnsStatus = "Engine default; not measured";
    private Boolean appliedFingerprint;
    private String fingerprintStatus = "Engine default; not measured";
    PrivacyEngineOptions(Object settings) {
        this.settings = settings;
        Boolean initial = null;
        try { initial = (Boolean)get("getFingerprintingProtection"); } catch (Exception ignored) {}
        initialFingerprint = initial;
        Boolean privateInitial = null; String overrides = null;
        try { privateInitial = (Boolean)get("getFingerprintingProtectionPrivateBrowsing"); } catch (Exception ignored) {}
        try { overrides = (String)get("getFingerprintingProtectionOverrides"); } catch (Exception ignored) {}
        initialPrivate = privateInitial;
        initialOverrides = overrides;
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
    String strictStatus() { return strictStatus; }
    void apply(String dns, boolean fingerprint, boolean strict) {
        // PrefWithoutDefault getters can be null before the embedding app sets a value.
        // Use explicit compatibility policy values, but only for APIs that actually exist.
        if (strict) {
            try {
                if (initialFingerprint == null && get("getFingerprintingProtection") == null) initialFingerprint = false;
                if (initialPrivate == null && get("getFingerprintingProtectionPrivateBrowsing") == null) initialPrivate = true;
                if (initialOverrides == null && get("getFingerprintingProtectionOverrides") == null) initialOverrides = "";
            } catch (Exception ignored) {}
        }
        apply(dns, fingerprint || strict);
        if (appliedStrict != null && appliedStrict == strict) return;
        if (!strict && appliedStrict == null) { appliedStrict = false; return; }
        appliedStrict = strict;
        if (initialOverrides == null || initialPrivate == null) {
            strictStatus = "Native target or private-mode API unavailable; unverified";
            return;
        }
        try {
            String desired = strict ? strictOverrides(initialOverrides) : initialOverrides;
            boolean privateDesired = strict || initialPrivate;
            set("setFingerprintingProtectionOverrides", String.class, desired);
            set("setFingerprintingProtectionPrivateBrowsing", boolean.class, privateDesired);
            if (!desired.equals(get("getFingerprintingProtectionOverrides")) ||
                    !Boolean.valueOf(privateDesired).equals(get("getFingerprintingProtectionPrivateBrowsing")) ||
                    (strict && !Boolean.TRUE.equals(get("getFingerprintingProtection")))) throw new IllegalStateException();
            strictStatus = strict ? "Native privacy targets requested; readback matches. Reload and test." : "Compatibility target settings restored";
        } catch (Exception ex) {
            strictStatus = "Native privacy target configuration incomplete; unverified";
        }
    }
    static String strictOverrides(String original) {
        java.util.List<String> rules = new java.util.ArrayList<>();
        for (String rule : original.split(",")) {
            String trimmed = rule.trim();
            if (trimmed.isEmpty()) continue;
            boolean replaced = false;
            for (String target : STRICT_TARGETS)
                if (trimmed.equals("+" + target) || trimmed.equals("-" + target)) { replaced = true; break; }
            if (!replaced) rules.add(trimmed);
        }
        for (String target : STRICT_TARGETS) rules.add("+" + target);
        return String.join(",", rules);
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
