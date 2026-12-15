package np.com.santoshkumaradhikari.battery;

import android.content.Intent;
import com.google.android.apps.dashclock.api.DashClockExtension;
import com.google.android.apps.dashclock.api.ExtensionData;

/** DashClock extension (43). DashClock is no longer on the Play Store; this serves people who still run it. */
public final class DashClock extends DashClockExtension {
    @Override protected void onInitialize(boolean isReconnect) { setUpdateWhenScreenOn(true); }

    @Override protected void onUpdateData(int reason) {
        BatteryReader.Snap s = Widgets.snap(this);
        double w = s.powerW();
        publishUpdate(new ExtensionData()
                .visible(true)
                .icon(R.drawable.ic_stat_battery)
                .status(s.level + "%")
                .expandedTitle(s.level + "% · " + (s.isPlugged() ? "Charging" : "On battery"))
                .expandedBody(Stats.f0(s.currentMa) + " mA" + (Double.isNaN(w) ? "" : " · " + Stats.f1(Math.abs(w)) + " W") + " · " + Stats.f1(s.tempC) + " °C")
                .clickIntent(new Intent(this, MainActivity.class)));
    }
}
