package np.com.santoshkumaradhikari.radio;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Midnight tick, phone restart, clock or time-zone change, app update: refresh the date notification and widgets. */
public class DateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i != null && MorningNotify.A_MORNING.equals(i.getAction())) {
            MorningNotify.show(c);
            MorningNotify.schedule(c);              // the next morning
            return;
        }
        DateNotify.refresh(c);
        Widgets.updateAll(c);
        MorningNotify.schedule(c);                  // phone restarted, clock or time zone changed, app updated
    }
}
