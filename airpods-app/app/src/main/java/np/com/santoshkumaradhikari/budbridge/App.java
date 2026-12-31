package np.com.santoshkumaradhikari.budbridge;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class App extends Application {
    private static Sim sim;

    static synchronized Sim sim(Context c) {
        if (sim == null) sim = new Sim(Hub.get(c));
        return sim;
    }

    @Override public void onCreate() {
        super.onCreate();
        PodService.channels(this);
    }

    /** Starts the service after a reboot, and when Bluetooth audio connects while it is stopped. */
    public static class Starter extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (BuildConfig.STANDALONE_PREVIEW) return; // open the preview explicitly
            String a = i.getAction();
            if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                    && !"android.bluetooth.device.action.ACL_CONNECTED".equals(a)) return;
            if (!Hub.get(c).prefs.getBoolean("run_in_background", true)) return;
            PodService.start(c);
        }
    }
}
