package np.com.santoshkumaradhikari.browser.gecko;

/** Single configured cookie-policy decision used by Gecko runtime and privacy report. */
final class CookiePolicy {
    enum Mode {
        ALL("All cookies allowed by the browser cookie policy."),
        FIRST_PARTY("First-party cookies only; third-party cookie storage is blocked."),
        PARTITIONED("First-party cookies allowed; other cookie storage isolated per site."),
        NON_TRACKERS("Non-tracker cookies allowed; identified tracker cookies blocked.");
        final String description;
        Mode(String description) { this.description = description; }
    }
    private CookiePolicy() {}
    static Mode choose(boolean privateMode, boolean adblockOnly, boolean strict, boolean block3p, boolean tabBlock, int level) {
        if (privateMode) {
            if (strict) return Mode.FIRST_PARTY;
            return block3p || level > 0 ? Mode.PARTITIONED : Mode.ALL;
        }
        if (adblockOnly) return Mode.ALL;
        if (strict) return Mode.FIRST_PARTY;
        if (block3p || tabBlock) return Mode.PARTITIONED;
        return level > 0 ? Mode.NON_TRACKERS : Mode.ALL;
    }
}
