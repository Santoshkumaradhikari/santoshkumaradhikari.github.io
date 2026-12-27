package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

/**
 * An empty screen that is shown for a moment and then opens the browser again.
 *
 * Android 14 can lose the browser's picture when the app is opened while its floating window is still being
 * made: Android lists the browser as open and in front, but shows black and gives it no taps. The system owns
 * that layer, so the app cannot show it again itself. Moving to another task and back makes Android do it.
 * GeckoBrowserActivity decides when this is needed.
 */
public final class WindowRefresh extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean returned;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(new View(this));
    }

    @Override protected void onResume() {
        super.onResume();
        ui.postDelayed(this::goBack, 900);            // also when this screen gets no focus
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) goBack();
    }

    /** The browser is a single task: this brings the open one forward, with its tabs. */
    private void goBack() {
        if (returned || isFinishing()) return;
        returned = true;
        startActivity(new Intent(this, GeckoBrowserActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        ui.postDelayed(this::finish, 1500);
    }

    @Override protected void onStop() {
        super.onStop();
        if (returned) finish();
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
