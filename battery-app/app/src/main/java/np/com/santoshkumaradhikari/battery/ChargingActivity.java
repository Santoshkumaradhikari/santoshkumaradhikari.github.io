package np.com.santoshkumaradhikari.battery;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/** Black always-on style charging screen (44): shown over the lock screen when plugged in with the screen off. */
public final class ChargingActivity extends Activity {
    static volatile ChargingActivity visible;
    static volatile long pausedTs, createdTs;
    private TextView clock, date, temp, volt, est, watts, speed;
    private Views.Ring ring;
    private LinearLayout box;
    private Prefs prefs;
    private boolean preview, torch;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();

    private final Runnable tickClock = new Runnable() {
        @Override public void run() {
            clock.setText(new SimpleDateFormat(prefs.b("aod_24", true) ? "HH:mm" : "h:mm", Locale.US).format(new Date()));
            date.setText(new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date()));
            h.postDelayed(this, 10_000);
        }
    };
    private final Runnable shift = new Runnable() {
        @Override public void run() {
            if (prefs.b("aod_shift", true)) { float d = getResources().getDisplayMetrics().density * 8; box.setTranslationX((rnd.nextFloat() * 2 - 1) * d); box.setTranslationY((rnd.nextFloat() * 2 - 1) * d); }
            h.postDelayed(this, 60_000);
        }
    };

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        createdTs = System.currentTimeMillis();
        preview = getIntent().getBooleanExtra("preview", false);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        if (prefs.b(Prefs.CHARGE_SCREEN_KEEP, true)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK); getWindow().setNavigationBarColor(Color.BLACK);

        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(Color.BLACK);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(20), dp(48), dp(20), dp(28));
        root.addView(box, new FrameLayout.LayoutParams(-1, -1));

        clock = tv(64, 0xFFE5E5E5); clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL)); box.addView(clock);
        date = tv(15, 0xFF8A8A8A); box.addView(date);
        int ci = prefs.i("aod_color", 0) % MainActivity.AOD_COLORS.length, col = MainActivity.AOD_COLORS[ci];
        ring = new Views.Ring(this).style(0xFF262626, 0xFFE5E5E5, 0xFF8A8A8A, prefs.b("aod_ticks", true), 250);
        if (ci == 0) ring.colors(Views.CORAL, Views.PINK, Views.PURPLE); else ring.colors(col, col);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2); rl.topMargin = dp(36); rl.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(ring, rl);

        LinearLayout r1 = new LinearLayout(this); r1.setGravity(Gravity.CENTER);
        temp = info(r1, "Battery temperature"); volt = info(r1, "Battery voltage");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(-1, -2); l1.topMargin = dp(28); box.addView(r1, l1);
        LinearLayout r2 = new LinearLayout(this); r2.setGravity(Gravity.CENTER);
        est = info(r2, "Estimate");
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(-1, -2); l2.topMargin = dp(10); box.addView(r2, l2);

        View sp = new View(this); box.addView(sp, new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout bottom = new LinearLayout(this); bottom.setGravity(Gravity.CENTER_VERTICAL);
        boolean buttons = prefs.b("aod_buttons", true);
        TextView tb = round("🔦"); if (buttons) bottom.addView(tb, new LinearLayout.LayoutParams(dp(64), dp(64)));
        LinearLayout mid = new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setGravity(Gravity.CENTER);
        watts = tv(22, 0xFFE5E5E5); speed = tv(14, 0xFF8A8A8A); mid.addView(watts); mid.addView(speed);
        bottom.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
        TextView cb = round("📷"); if (buttons) bottom.addView(cb, new LinearLayout.LayoutParams(dp(64), dp(64)));
        box.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        TextView hint = tv(12, 0xFF555555); hint.setText(prefs.b("aod_double", true) ? "Double-tap to close" : "Tap to close"); hint.setPadding(0, dp(10), 0, 0);
        box.addView(hint);

        tb.setOnLongClickListener(v -> { toggleTorch(); return true; });
        tb.setOnClickListener(v -> Toast.makeText(this, "Long-press for the torch", Toast.LENGTH_SHORT).show());
        cb.setOnLongClickListener(v -> {
            try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE)); } catch (RuntimeException e) {
                try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); } catch (RuntimeException ignored) { }
            }
            return true;
        });
        cb.setOnClickListener(v -> Toast.makeText(this, "Long-press for the camera", Toast.LENGTH_SHORT).show());

        GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { if (!prefs.b("aod_double", true)) finish(); return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { finish(); return true; }
        });
        root.setOnTouchListener((v, e) -> gd.onTouchEvent(e));
        setContentView(root);
        getSystemService(NotificationManager.class).cancel(Notif.ID_CHARGE_SCREEN);
    }

    private TextView tv(int sp, int color) {
        TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER); return t;
    }

    private TextView info(LinearLayout row, String label) {
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setColor(Color.BLACK); g.setStroke(dp(1), 0xFF333333); g.setCornerRadius(dp(16));
        b.setBackground(g); b.setPadding(dp(14), dp(10), dp(14), dp(10));
        TextView v = tv(18, 0xFFD4D4D4); b.addView(v); b.addView(tv(12, 0xFFA8A8A8)); ((TextView) b.getChildAt(1)).setText(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = dp(6); lp.rightMargin = dp(6);
        row.addView(b, lp);
        return v;
    }

    private TextView round(String s) {
        TextView t = tv(22, Color.WHITE); t.setText(s);
        GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(0xFF1C1C1C); t.setBackground(g);
        return t;
    }

    private void toggleTorch() {
        try {
            CameraManager cm = getSystemService(CameraManager.class);
            for (String id : cm.getCameraIdList()) {
                Boolean f = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (f != null && f) { torch = !torch; cm.setTorchMode(id, torch); return; }
            }
            Toast.makeText(this, "No torch on this phone", Toast.LENGTH_SHORT).show();
        } catch (Exception e) { Toast.makeText(this, "Torch not available", Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onResume() {
        super.onResume(); visible = this;
        h.post(tickClock); h.postDelayed(shift, 60_000);
        BatteryReader.Snap s = MonitorService.last != null ? MonitorService.last : Widgets.snap(this);
        if (s != null) render(s);
    }
    @Override protected void onPause() { super.onPause(); if (visible == this) visible = null; pausedTs = System.currentTimeMillis(); h.removeCallbacksAndMessages(null); }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i); setIntent(i);
        createdTs = System.currentTimeMillis();
        preview = i.getBooleanExtra("preview", false);
        getSystemService(NotificationManager.class).cancel(Notif.ID_CHARGE_SCREEN);
    }
    @Override protected void onDestroy() {
        if (torch) toggleTorch();
        super.onDestroy();
    }

    private double cap() { CapacityModel.Result r = Stats.capacity(this); return !Double.isNaN(r.capacityMah) ? r.capacityMah : prefs.designMah(this); }

    void render(BatteryReader.Snap s) {
        runOnUiThread(() -> {
            if (!s.isPlugged() && !preview) { finish(); return; }
            double w = s.powerW();
            ring.set(s.level, s.isCharging(), -1, s.level >= 0 ? s.level + "%" : "—",
                    s.isFull() ? "FULL" : s.isCharging() ? "CHARGING" : s.isPlugged() ? "PLUGGED IN" : "ON BATTERY", null);
            temp.setText(Stats.f1(s.tempC) + " °C");
            volt.setText(Stats.f0(s.voltageMv) + " mV");
            long ttf = s.isCharging() && s.chargeTimeRemainingMs >= 60_000 ? s.chargeTimeRemainingMs : -1;
            long projection = s.isCharging() && Calibrator.load(prefs.s(Prefs.CAL, null)).confident() ? CapacityModel.timeToFullMs(s.level, cap(), s.currentMa) : -1;
            est.setText(s.isFull() ? "Full" : ttf > 0 ? "≈ " + Stats.dur(ttf) : projection > 0 ? Stats.dur(projection) + " at this rate" : "—");
            watts.setText(Double.isNaN(w) ? "—" : (w > 0 ? "+" : "") + Stats.f1(w) + " W");
            speed.setText(s.plugLabel());
        });
    }
}
