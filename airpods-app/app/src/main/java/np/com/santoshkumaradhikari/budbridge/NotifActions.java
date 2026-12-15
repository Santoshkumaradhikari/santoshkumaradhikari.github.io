package np.com.santoshkumaradhikari.budbridge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Buttons on the status notification. Not exported: only our own notification can send these. */
public final class NotifActions extends BroadcastReceiver {
    static final String SET_MODE = "np.com.santoshkumaradhikari.budbridge.SET_MODE";

    @Override public void onReceive(Context c, Intent i) {
        if (!SET_MODE.equals(i.getAction())) return;
        int mode = i.getIntExtra("mode", -1);
        if (mode < Aap.MODE_OFF || mode > Aap.MODE_ADAPTIVE) return;
        Hub.get(c).setListeningMode(mode);
    }
}
