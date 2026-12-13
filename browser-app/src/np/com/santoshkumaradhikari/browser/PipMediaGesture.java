package np.com.santoshkumaradhikari.browser;

/** Temporarily relaxes WebView's media gesture requirement for one PiP session. */
final class PipMediaGesture<T> {
    private T owner;
    private boolean previousRequirement;

    /** Records the setting to restore and reports whether a session was recorded. */
    boolean begin(T tab, boolean required) {
        if (tab == null) return false;
        if (owner == tab) return false;
        owner = tab;
        previousRequirement = required;
        return true;
    }

    /** Returns the original setting for this tab, or null if it did not own the session. */
    Boolean finish(T tab) {
        if (tab == null || owner != tab) return null;
        boolean restore = previousRequirement;
        owner = null;
        previousRequirement = false;
        return Boolean.valueOf(restore);
    }

    /** Returns and clears any outstanding setting during Activity teardown. */
    Boolean clear() {
        if (owner == null) return null;
        boolean restore = previousRequirement;
        owner = null;
        previousRequirement = false;
        return Boolean.valueOf(restore);
    }

    boolean owns(T tab) { return tab != null && owner == tab; }
}
