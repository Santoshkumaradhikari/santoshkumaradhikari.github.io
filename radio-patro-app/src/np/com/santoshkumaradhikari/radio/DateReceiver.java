package np.com.santoshkumaradhikari.radio;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Midnight tick, phone restart, clock or time-zone change, app update: refresh the date notification and widgets. */
public class DateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i != null && MorningNotify.A_MORNING.equals(i.getAction())) {
            // Fetch today's exchange rates and saait list first (a few seconds), then show the notification
            final Context ac = c.getApplicationContext();
            final PendingResult pr = goAsync();
            new Thread(new Runnable() { public void run() {
                try { DailyData.refresh(ac); } catch (Throwable ignored) { }
                try { MorningNotify.show(ac); MorningNotify.schedule(ac); } catch (Throwable ignored) { }
                try { pr.finish(); } catch (Throwable ignored) { }
            } }).start();
            return;
        }
        DateNotify.refresh(c);
        Widgets.updateAll(c);
        MorningNotify.schedule(c);                  // phone restarted, clock or time zone changed, app updated
    }
}
