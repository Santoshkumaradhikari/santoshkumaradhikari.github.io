package np.com.santoshkumaradhikari.battery;

import android.app.Activity;
import android.app.NotificationManager;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Black full-screen charging view (44): shown over the lock screen when plugged in with the screen off. */
public final class ChargingActivity extends Activity {
    static volatile ChargingActivity visible;
    private TextView big, line1, line2;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(Color.BLACK);
        big = tv(96, 0xFF4ADE80); line1 = tv(22, 0xFFE5E7EB); line2 = tv(16, 0xFF9CA3AF);
        l.addView(big); l.addView(line1); l.addView(line2);
        TextView hint = tv(13, 0xFF6B7280); hint.setText("\nTap to close"); l.addView(hint);
        l.setOnClickListener(v -> finish());
        setContentView(l);
        getSystemService(NotificationManager.class).cancel(Notif.ID_CHARGE_SCREEN);
    }

    private TextView tv(int sp, int color) {
        TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER); return t;
    }

    @Override protected void onResume() {
        super.onResume(); visible = this;
        BatteryReader.Snap s = MonitorService.last;
        if (s != null) render(s);
    }
    @Override protected void onPause() { super.onPause(); if (visible == this) visible = null; }

    void render(BatteryReader.Snap s) {
        runOnUiThread(() -> {
            if (!s.isPlugged()) { finish(); return; }
            double w = s.powerW();
            big.setText(s.level + "%");
            line1.setText((Double.isNaN(w) ? "" : Stats.f1(Math.abs(w)) + " W · " + CapacityModel.speedLabel(w) + " · ") + s.plugLabel());
            line2.setText(Stats.f0(s.currentMa) + " mA · " + Stats.f0(s.voltageMv) + " mV · " + Stats.f1(s.tempC) + " °C"
                    + (MonitorService.liveLine2 != null ? "\n" + MonitorService.liveLine2 : ""));
        });
    }
}
