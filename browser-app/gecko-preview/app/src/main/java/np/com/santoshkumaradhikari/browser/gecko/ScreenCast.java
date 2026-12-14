// Copied from browser-app/src/.../ScreenCast.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

/** The OS or Google Home owns screen mirroring. Never forward a media URL or cookies. */
final class ScreenCast {
    static void show(Activity activity) {
        if (!Shields.prefs(activity).getBoolean("cast_controls",false)) return;
        new AlertDialog.Builder(activity).setTitle("Chromecast · Screen mirroring")
            .setMessage("Use the same Wi-Fi as your TV. In Google Home, hold the TV tile and choose Cast my screen or Stop mirroring. In Android Cast, select a display to connect or disconnect. Return here to play.\n\nYour whole screen may be visible, including notifications and private tabs. Protected video may appear black.")
            .setPositiveButton("Google Home",(d,w)->open(activity,true))
            .setNeutralButton("Android Cast",(d,w)->open(activity,false))
            .setNegativeButton("Cancel",null).show();
    }

    private static void open(Activity activity, boolean home) {
        GeckoBrowserActivity browser = activity instanceof GeckoBrowserActivity ? (GeckoBrowserActivity)activity : null;
        try {
            Intent intent = home ? activity.getPackageManager().getLaunchIntentForPackage(
                "com.google.android.apps.chromecast.app") : new Intent(Settings.ACTION_CAST_SETTINGS);
            if (intent == null) throw new android.content.ActivityNotFoundException();
            if (browser != null) { browser.openingCast=true; browser.updatePip(); }
            activity.startActivity(intent);
        } catch (RuntimeException unavailable) {
            if (browser != null) { browser.openingCast=false; browser.updatePip(); }
            Toast.makeText(activity,home ? "Google Home unavailable. Try Android Cast." :
                "Android Cast unavailable. Try Google Home.",Toast.LENGTH_LONG).show();
        }
    }
}
