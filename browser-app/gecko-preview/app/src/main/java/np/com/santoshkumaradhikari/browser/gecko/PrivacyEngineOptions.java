package np.com.santoshkumaradhikari.browser.gecko;

/** Optional Gecko APIs are version-dependent. Check availability and readback before reporting a configuration.
 *  Readback is not a network or fingerprinting test. No provider is selected automatically.
 */
final class PrivacyEngineOptions {
    private final Object settings;
    private Boolean initialFingerprint;
    private Boolean initialPrivate;
    private String initialOverrides;
    private String appliedProfile;
    private String strictStatus = "Compatibility profile; native defaults";
    static final String[] STRICT_TARGETS = {"NavigatorUserAgent","HttpUserAgent","NavigatorAppVersion",
            "NavigatorPlatform","NavigatorOscpu","DeviceSensors","AudioContext","AudioSampleRate",
            "CanvasExtractionFromThirdPartiesIsBlocked",
            // Retain Gecko's generic renderer and capability limits. Do not also enable the
            // alternative vendor modes: WebGLRenderInfo takes precedence.
            "WebGLRenderInfo","WebGLRenderCapability","WebGLRandomization",
            "EfficientCanvasRandomization","NavigatorHWConcurrency"};
    // Native target names from the pinned Gecko 162 release, not JavaScript shims.
    // Leave locale, time zone, layout, reduced motion and theme preferences alone.
    // Refusing every drawing read that does not come straight from a tap gives pages noise instead of their picture:
    // photo uploads that shrink the picture first are then spoiled. So only Extreme asks for it.
    static final String[] EXTREME_EXTRA = {"CanvasExtractionBeforeUserInputIsBlocked","PointerEvents","KeyboardEvents",
            "MaxTouchPoints","Gamepad","WindowScreenXY","WindowInnerScreenXY",
            "ScreenPixelDepth","NavigatorBuildID","ReduceTimerPrecision","NetworkConnection"};
    /** Optional targets with their own switches. They need the Strict profile, which turns the engine's protection on. */
    static final String[] CLOCK_TARGETS = {"JSDateTimeUTC"};
    static final String[] SCREEN_TARGETS = {"ScreenRect","ScreenAvailRect","WindowOuterSize","CSSDeviceSize"};
    static final String[] FONT_TARGETS = {"FontVisibilityBaseSystem","FontVisibilityLangPack"};
    private static final String TOUCH_COLLAPSE = "MaxTouchPointsCollapse";
    private Integer initialDnsMode; private String initialDnsUri;
    private String appliedDns = "", dnsStatus = "Engine default; not measured";
    private Boolean appliedFingerprint;
    private String fingerprintStatus = "Engine default; not measured";
    PrivacyEngineOptions(Object settings) {
        this.settings = settings;
        try { initialDnsMode = (Integer)get("getTrustedRecusiveResolverMode"); } catch (Exception neverSet) {}
        try { initialDnsUri = (String)get("getTrustedRecursiveResolverUri"); } catch (Exception ignored) {}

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
    boolean systemDnsReady() { return modeOr(-1) == 5; }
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
        apply(dns, fingerprint, strict, false);
    }
    void apply(String dns, boolean fingerprint, boolean strict, boolean extreme) {
        apply(dns, fingerprint, strict, extreme, java.util.Collections.<String>emptyList());
    }
    void apply(String dns, boolean fingerprint, boolean strict, boolean extreme, java.util.List<String> optional) {
        extreme = strict && extreme;
        final java.util.List<String> more = strict ? optional : java.util.Collections.<String>emptyList();
        String profile = (extreme ? "2" : strict ? "1" : "0") + more;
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
        if (profile.equals(appliedProfile)) return;
        if (!strict && appliedProfile == null) { appliedProfile = profile; return; }
        appliedProfile = profile;
        if (initialOverrides == null || initialPrivate == null) {
            strictStatus = "Native target or private-mode API unavailable; unverified";
            return;
        }
        String previousOverrides = null;
        Boolean previousPrivate = null;
        try {
            previousOverrides = (String)get("getFingerprintingProtectionOverrides");
            previousPrivate = (Boolean)get("getFingerprintingProtectionPrivateBrowsing");
            String desired = withTargets(extreme ? extremeOverrides(initialOverrides) :
                    strict ? strictOverrides(initialOverrides) : initialOverrides, more);
            boolean privateDesired = strict || initialPrivate;
            set("setFingerprintingProtectionOverrides", String.class, desired);
            set("setFingerprintingProtectionPrivateBrowsing", boolean.class, privateDesired);
            if (!desired.equals(get("getFingerprintingProtectionOverrides")) ||
                    !Boolean.valueOf(privateDesired).equals(get("getFingerprintingProtectionPrivateBrowsing")) ||
                    (strict && !Boolean.TRUE.equals(get("getFingerprintingProtection")))) throw new IllegalStateException();
            strictStatus = extreme ? "Extreme targets requested; readback matches. Reopen tabs and test." :
                    strict ? "Native privacy targets requested; readback matches. Reload and test." : "Compatibility target settings restored";
        } catch (Exception ex) {
            boolean restored = false;
            if (previousOverrides != null && previousPrivate != null) try {
                set("setFingerprintingProtectionOverrides", String.class, previousOverrides);
                set("setFingerprintingProtectionPrivateBrowsing", boolean.class, previousPrivate);
                restored = previousOverrides.equals(get("getFingerprintingProtectionOverrides"))
                    && previousPrivate.equals(get("getFingerprintingProtectionPrivateBrowsing"));
            } catch (Exception ignored) {}
            strictStatus = restored ? "Native target update failed; previous rules restored. Protection unverified." :
                    "Native privacy target configuration incomplete; unverified";
        }
    }
    static String withTargets(String rules, java.util.List<String> targets) {
        StringBuilder b = new StringBuilder(rules);
        for (String t : targets) b.append(b.length() > 0 ? "," : "").append('+').append(t);
        return b.toString();
    }
    static String strictOverrides(String original) {
        return configuredOverrides(original, false);
    }
    static String extremeOverrides(String original) {
        return configuredOverrides(original, true);
    }
    private static String configuredOverrides(String original, boolean extreme) {
        java.util.Set<String> replaced = new java.util.HashSet<>(java.util.Arrays.asList(STRICT_TARGETS));
        if (extreme) {
            replaced.addAll(java.util.Arrays.asList(EXTREME_EXTRA));
            replaced.add(TOUCH_COLLAPSE);
        }
        java.util.List<String> rules = new java.util.ArrayList<>();
        for (String rule : original.split(",")) {
            String t = rule.trim();
            if (!t.isEmpty() && !(t.length() > 1 && (t.charAt(0) == '+' || t.charAt(0) == '-')
                    && replaced.contains(t.substring(1)))) rules.add(t);
        }
        for (String target : STRICT_TARGETS) rules.add("+" + target);
        if (extreme) {
            // Android already enables the tiered collapse rule. Request a single common
            // multitouch value here, rather than ask Gecko for two competing policies.
            rules.add("-" + TOUCH_COLLAPSE);
            for (String target : EXTREME_EXTRA) rules.add("+" + target);
        }
        return String.join(",", rules);
    }
    private void applyDns(String id) {
        // Unmodified installs retain the engine's default. "default" is not an option after explicit selection.
        if ("default".equals(id) && appliedDns.isEmpty()) { dnsStatus = "Engine default; not measured"; return; }
        // While nobody has set a mode, this engine's getter throws instead of answering. That is the ordinary state of
        // a new start, not a missing function: treat it as "off", the engine's own default.
        final int oldMode = modeOr(TRR_OFF);
        String oldUri = null;
        try {
            oldUri = (String)get("getTrustedRecursiveResolverUri");
            String uri = resolver(id);
            int mode = "default".equals(id) ? (initialDnsMode == null ? TRR_OFF : initialDnsMode) : uri == null ? 5 : 3; // documented TRR_MODE_DISABLED / TRR_MODE_ONLY
            // Verify both setters exist before touching either preference.
            settings.getClass().getMethod("setTrustedRecursiveResolverMode",int.class);
            settings.getClass().getMethod("setTrustedRecursiveResolverUri",String.class);
            if ("default".equals(id) && initialDnsUri != null) set("setTrustedRecursiveResolverUri",String.class,initialDnsUri);
            else if (uri != null) set("setTrustedRecursiveResolverUri",String.class,uri);
            set("setTrustedRecursiveResolverMode",int.class,mode);
            if (modeOr(-1) != mode || (uri != null && !uri.equals(get("getTrustedRecursiveResolverUri")))) throw new IllegalStateException();
            dnsStatus = "default".equals(id) ? "Engine default restored; connection not measured" : uri == null ? "Engine reports system DNS; connection not measured" :
                    "Engine reports encrypted DNS only; leak test required";
        } catch (Exception ex) {
            boolean restored = false;
            try {
                if (oldUri != null) set("setTrustedRecursiveResolverUri",String.class,oldUri);
                set("setTrustedRecursiveResolverMode",int.class,oldMode);
                restored = modeOr(-1) == oldMode && (oldUri == null || oldUri.equals(get("getTrustedRecursiveResolverUri")));
            } catch (Exception ignored) {}
            dnsStatus = restored ? "DNS option failed; previous configuration restored" : "DNS option unavailable or failed; configuration unverified";
        }
    }
    private static final int TRR_OFF = 0;
    private int modeOr(int unset) {
        try { Object mode = get("getTrustedRecusiveResolverMode"); return mode == null ? unset : (Integer)mode; } // Gecko's documented spelling
        catch (Exception neverSet) { return unset; }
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
