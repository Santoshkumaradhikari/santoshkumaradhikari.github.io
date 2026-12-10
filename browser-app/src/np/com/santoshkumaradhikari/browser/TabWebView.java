package np.com.santoshkumaradhikari.browser;

import android.content.Context;
import android.webkit.WebView;

/**
 * A tab's web view. While a video or song is playing (and "Keep playing in the background" is on), it keeps
 * telling the web engine that its window is still visible when the screen turns off or another app opens.
 * Otherwise the engine marks the page as hidden, and the page or the engine pauses the sound.
 */
public class TabWebView extends WebView {
    volatile boolean keepVisible = false;

    public TabWebView(Context c) { super(c); }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(keepVisible && visibility != VISIBLE ? VISIBLE : visibility);
    }
}
