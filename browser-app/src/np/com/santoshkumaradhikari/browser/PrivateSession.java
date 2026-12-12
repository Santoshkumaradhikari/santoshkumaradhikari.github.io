package np.com.santoshkumaradhikari.browser;

import android.webkit.WebView;
import androidx.webkit.ProfileStore;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

/** Main thread only. Never bind a new session to an old profile. */
final class PrivateSession {
    private static final String PREFIX = "nb_private_";
    private String current;
    private static boolean swept;

    void sweep() {
        if (swept) return;
        swept = true;
        try {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return;
            ProfileStore store = ProfileStore.getInstance();
            for (String name : new java.util.ArrayList<>(store.getAllProfileNames()))
                if (name.startsWith(PREFIX)) remove(name);
        } catch (RuntimeException | LinkageError unavailable) { /* retry next process */ }
    }

    boolean bind(WebView view) {
        try {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return false;
            if (current == null) current = PREFIX + java.util.UUID.randomUUID();
            WebViewCompat.setProfile(view,current);
            return true;
        } catch (RuntimeException | LinkageError unavailable) { return false; }
    }

    void end() {
        String old = current;
        current = null;
        if (old != null) remove(old);
    }

    private static void remove(String name) {
        try { ProfileStore.getInstance().deleteProfile(name); }
        catch (RuntimeException | LinkageError busy) { /* sweep after process restart */ }
    }
}
