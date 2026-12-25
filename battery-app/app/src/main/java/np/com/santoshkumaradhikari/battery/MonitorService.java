package np.com.santoshkumaradhikari.battery;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.TextView;
import java.util.ArrayDeque;

/**
 * Foreground service that samples the battery, keeps the charge/discharge session meters,
 * stores history, fires alarms, and drives the notification, widgets and overlay.
 *
 * Sampling: every 5 s while charging (a partial wake lock keeps the count gap-free; it costs
 * nothing from the battery while plugged in), 15 s with the screen on, 60 s with the screen off.
 * With the screen off the phone is allowed to deep sleep: the service does not wake it, so it
 * does not change the drain it measures.
 */
public final class MonitorService extends Service {
    public static volatile BatteryReader.Snap last;
    public static volatile String liveLine2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private android.os.HandlerThread worker;
    private Handler h;
    private Prefs prefs;
    private Calibrator cal;
    private SessionMeter meter;
    private PowerManager.WakeLock wake;
    private long lastStored, lastWidget, lastPrune, lastCalSave;
    private TextView overlay;
    private volatile boolean syncing;
    // window for the charge-counter cross-check of the current unit
    private long cwStartTs = -1, cwStartCounter, cwLastElapsed; private double cwIntegral, cwLastRaw; private int cwN;
    // 30-min screen-off drain window for the anomaly alert
    private final ArrayDeque<long[]> offWin = new ArrayDeque<>(); // [ts, counterUah, level]

    static volatile String lastLine2;

    public static void start(Context c) {
        Intent i = new Intent(c, MonitorService.class);
        try { c.startForegroundService(i); } catch (RuntimeException ignored) { /* background start not allowed now */ }
    }

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_ON.equals(a) || Intent.ACTION_SCREEN_OFF.equals(a)) {
                boolean on = Intent.ACTION_SCREEN_ON.equals(a);
                Db.get(c).addScreen(System.currentTimeMillis(), on);
                ev(on ? Db.E_SCREEN_ON : Db.E_SCREEN_OFF, null);
                if (meter != null && !meter.charging) screenToggle(on);
                if (!on) onScreenOffCharging();
            } else if (Intent.ACTION_USER_PRESENT.equals(a)) {
                csSuppressed = false;
                return;
            } else if (Intent.ACTION_POWER_CONNECTED.equals(a)) {
                csSuppressed = false;
                maybeChargingScreen();
            } else if (Intent.ACTION_POWER_DISCONNECTED.equals(a)) {
                csSuppressed = false;
                getSystemService(NotificationManager.class).cancel(Notif.ID_CHARGE_SCREEN);
            } else if (PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED.equals(a)) {
                ev(((PowerManager) getSystemService(POWER_SERVICE)).isDeviceIdleMode() ? Db.E_DOZE_ON : Db.E_DOZE_OFF, null);
                return;
            } else if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(a)) {
                ev(((PowerManager) getSystemService(POWER_SERVICE)).isPowerSaveMode() ? Db.E_SAVER_ON : Db.E_SAVER_OFF, null);
                return;
            } else if (Bt.ACTION_LEVEL.equals(a)) {
                Bt.onBroadcast(c, i);
                return;
            }
            tickNow();
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        cal = Calibrator.load(prefs.s(Prefs.CAL, null));
        // Do not mix a partially recorded session or legacy calibration with new rules.
        if (prefs.l(Stats.METHOD_START, 0) <= 0) {
            prefs.put(Stats.METHOD_START, System.currentTimeMillis());
            prefs.put(Prefs.METER, "");
            prefs.put(Prefs.CAL, "");
            prefs.put(Prefs.MAH_TOTAL, 0f);
            cal = new Calibrator();
            Stats.sessionsVersion++;
        }
        // Avoid combining samples across service or boot boundaries without a trusted monotonic anchor.
        meter = null;
        Notif.channels(this);
        worker = new android.os.HandlerThread("battery-sampler");
        worker.start();
        h = new Handler(worker.getLooper());
        BatteryReader.Snap s = BatteryReader.read(this, cal);
        last = s;
        Notification n = Notif.live(this, s, liveLine2);
        if (Build.VERSION.SDK_INT >= 34) startForeground(Notif.ID_LIVE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(Notif.ID_LIVE, n);
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_POWER_CONNECTED); f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED); f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        f.addAction(Bt.ACTION_LEVEL);
        registerReceiver(rx, f, null, h);
        h.post(() -> Db.get(this).addScreen(System.currentTimeMillis(), s.screenOn));
        Weekly.schedule(this);
        h.post(tick);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        try { unregisterReceiver(rx); } catch (RuntimeException ignored) { }
        worker.quitSafely();
        ui.post(this::removeOverlay);
        if (wake != null && wake.isHeld()) wake.release();
        prefs.put(Prefs.CAL, cal.save());
        if (meter != null) prefs.put(Prefs.METER, meter.save());
        super.onDestroy();
    }

    private void ev(String kind, String detail) {
        BatteryReader.Snap s = last;
        Db.get(this).addEvent(s == null ? -1 : s.level, s == null ? 0 : s.plugged, kind, detail);
    }

    private long lastTick;
    private void tickNow() {
        if (System.currentTimeMillis() - lastTick < 1500) return;
        h.removeCallbacks(tick); h.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long delay = 15_000;
            try { delay = sample(); } catch (RuntimeException e) { android.util.Log.e("battery", "sample", e); }
            h.postDelayed(this, delay);
        }
    };

    /** One sample; returns ms until the next. */
    private long sample() {
        lastTick = System.currentTimeMillis();
        int previousUnit = cal.unit, previousSign = cal.sign();
        BatteryReader.Snap s = BatteryReader.read(this, cal);
        BatteryReader.Snap prev = last;
        last = s;
        boolean charging = s.isCharging() && s.isPlugged();
        boolean paused = s.isPlugged() && !charging;
        boolean clockJump = prev != null && Math.abs((s.ts - prev.ts) - (s.elapsed - prev.elapsed)) > 2_000;
        if (clockJump || (meter != null && meter.lastTs > s.ts)) {
            meter = null; // never integrate across a wall-clock jump
            lastStored = lastCalSave = lastPrune = lastWidget = 0;
            offWin.clear(); cwStartTs = -1;
        }

        // Pause/full is not a charge or an unplugged discharge.
        if (paused && meter != null) { finishSession(meter,s,prev); meter=null; prefs.put(Prefs.METER,""); }
        if (!paused && (meter == null || meter.charging != charging || prev != null && prev.plugged != s.plugged)) {
            boolean first = meter == null;
            if (meter != null) finishSession(meter, s, prev);
            meter = new SessionMeter(charging);
            prefs.put("unplug_seen", !first);
            prefs.put(Prefs.METER_START_ELAPSED, s.elapsed);
            prefs.put(Prefs.METER_START_UPTIME, s.uptime);
            prefs.put(Prefs.METER_SCREEN_ON, 0L); prefs.put(Prefs.METER_SCREEN_OFF, 0L);
            prefs.put("meter_screen_state", s.screenOn ? 1 : 0); prefs.put("meter_screen_since", s.ts);
            prefs.put(Prefs.METER_PLUG, s.plugged);
            if (!charging) { prefs.put(Prefs.LAST_UNPLUG_TS, s.ts); prefs.put(Prefs.LAST_UNPLUG_LEVEL, s.level); }
            else prefs.put("plug_ts", s.ts);
            if (!first) ev(charging ? Db.E_PLUG : Db.E_UNPLUG, charging ? BatteryReader.plugName(s.plugged) : null);
            offWin.clear(); cwStartTs = -1;
        }
        // Warm-up current, full/paused charging and disconnected batteries do not inform capacity.
        boolean validFlow = s.present && !paused && (charging || !s.isPlugged());
        boolean compatible = cal.confident() && previousUnit == cal.unit && previousSign == cal.sign()
                && cal.unitBy != Calibrator.BY_HEURISTIC;
        if (meter != null) meter.add(s.ts, validFlow ? s.level : -1, validFlow && compatible ? s.currentMa : Double.NaN,
                s.counterUah, s.voltageMv, s.tempC);
        if (prev != null && prev.level != s.level) ev(Db.E_LEVEL, null);
        if (prev != null && !prev.isFull() && s.isFull()) ev(Db.E_FULL, null);

        // --- wake lock only while charging (keeps the coulomb count gap-free) ---
        if (s.isCharging() && prefs.b(Prefs.WAKE_CHARGING, true)) {
            if (wake == null) wake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "battery:charging");
            if (!wake.isHeld()) wake.acquire(6 * 3_600_000L);
        } else if (wake != null && wake.isHeld()) wake.release();

        // Never mix a calibration change into a single integrated result.
        crossCheck(s);
        if (meter != null && (cal.unit != previousUnit || cal.sign() != previousSign)) {
            prefs.put(Prefs.METER_START_ELAPSED,s.elapsed);prefs.put(Prefs.METER_START_UPTIME,s.uptime);prefs.put(Prefs.METER_SCREEN_ON,0L);prefs.put(Prefs.METER_SCREEN_OFF,0L);prefs.put("meter_screen_since",s.ts);
            meter = new SessionMeter(charging);
            meter.add(s.ts, s.level, Double.NaN, s.counterUah, s.voltageMv, s.tempC);
        }

        // --- store ---
        long storeEvery = s.isCharging() ? 5_000 : s.screenOn ? 15_000 : 55_000;
        if (s.ts - lastStored >= storeEvery - 500) {
            Db.get(this).addSample(s,cal.confident()&&cal.unitBy!=Calibrator.BY_HEURISTIC);
            lastStored = s.ts;
            prefs.put(Prefs.METER, meter == null ? "" : meter.save());
        }
        if (s.ts - lastCalSave > 60_000) { prefs.put(Prefs.CAL, cal.save()); lastCalSave = s.ts; }
        if (s.ts - lastPrune > Stats.DAY) { Db.get(this).prune(s.ts - 35 * Stats.DAY); lastPrune = s.ts; }

        // --- alarms, anomaly, overnight ---
        Alerts.check(this, s);
        if (!s.isPlugged() && !s.screenOn && s.level>=0 && s.present) anomaly(s); else offWin.clear();
        Reports.maybeOvernight(this, s);
        if (CloudSync.enabled(this) && !syncing) {
            syncing = true;
            new Thread(() -> { try { CloudSync.maybeSync(this, false); } finally { syncing = false; } }, "battery-sync").start();
        }

        // --- notification / widgets / overlay ---
        liveLine2 = line2(s); lastLine2 = liveLine2;
        getSystemService(NotificationManager.class).notify(Notif.ID_LIVE, Notif.live(this, s, liveLine2));
        if (s.ts - lastWidget > 30_000 || prev == null || prev.level != s.level || prev.plugged != s.plugged) {
            Widgets.updateAll(this, s); lastWidget = s.ts;
        }
        ui.post(() -> updateOverlay(s));
        if (ChargingActivity.visible != null) ChargingActivity.visible.render(s);

        return s.isCharging() ? 5_000 : s.screenOn ? 15_000 : 60_000;
    }

    private String line2(BatteryReader.Snap s) {
        if (s.isPlugged()) {
            long ttf = s.chargeTimeRemainingMs >= 60_000 ? s.chargeTimeRemainingMs : -1;
            if (ttf < 0) {
                CapacityModel.Result r = Stats.capacity(this);
                double cap = !Double.isNaN(r.capacityMah) ? r.capacityMah : prefs.designMah(this);
                ttf = s.isCharging() && cal.confident() ? CapacityModel.timeToFullMs(s.level, cap, s.currentMa) : -1;
            }
            return s.isFull() ? "Full" : s.isCharging() && ttf > 0 ? "Est. full in " + Stats.dur(ttf) : null;
        }
        if (cal.confident() && s.level>=0 && Double.isFinite(s.currentMa) && s.currentMa < -5) {
            CapacityModel.Result r = Stats.capacity(this);
            double cap = !Double.isNaN(r.capacityMah) ? r.capacityMah : prefs.designMah(this);
            if (cap > 0) return "About " + Stats.dur((long) (s.level / 100.0 * cap / -s.currentMa * Stats.HOUR)) + " left at this rate";
        }
        return null;
    }

    private void screenToggle(boolean on) {
        long now = System.currentTimeMillis();
        long since = prefs.l("meter_screen_since", now);
        boolean wasOn = prefs.i("meter_screen_state", 1) == 1;
        String k = wasOn ? Prefs.METER_SCREEN_ON : Prefs.METER_SCREEN_OFF;
        prefs.put(k, prefs.l(k, 0) + Math.max(0, now - since));
        prefs.put("meter_screen_state", on ? 1 : 0); prefs.put("meter_screen_since", now);
    }

    private void crossCheck(BatteryReader.Snap s) {
        if (s.counterUah == BatteryReader.NONE || s.rawCurrent == BatteryReader.NONE || s.rawCurrent == 0 || !s.present || (s.isPlugged() && !s.isCharging())) { cwStartTs = -1; return; }
        if (cwStartTs < 0 || s.elapsed-cwLastElapsed>SessionMeter.MAX_GAP_MS || s.elapsed<=cwLastElapsed) {
            cwStartTs=s.elapsed;cwStartCounter=s.counterUah;cwLastElapsed=s.elapsed;cwLastRaw=Math.abs(s.rawCurrent);cwIntegral=0;cwN=0;return;
        }
        cwIntegral+=(cwLastRaw+Math.abs(s.rawCurrent))/2*(s.elapsed-cwLastElapsed);
        cwLastElapsed=s.elapsed;cwLastRaw=Math.abs(s.rawCurrent);cwN++;
        long dt = s.elapsed - cwStartTs;
        long dc = s.isCharging() ? s.counterUah - cwStartCounter : cwStartCounter - s.counterUah;
        if (dt > 30 * 60_000) { cwStartTs = -1; return; } // too slow to be useful, restart
        if (dt >= 3 * 60_000 && dc >= 2_000 && cwN >= 10) {
            double rateUa = dc / (dt / 3_600_000.0);
            cal.observeCounterRate(cwIntegral / dt, rateUa);
            cwStartTs = -1;
        }
    }

    private void anomaly(BatteryReader.Snap s) {
        offWin.addLast(new long[]{s.ts, s.counterUah, s.level});
        while (!offWin.isEmpty() && s.ts - offWin.peekFirst()[0] > 40 * 60_000) offWin.pollFirst();
        long[] a = offWin.peekFirst();
        if (a == null || s.ts - a[0] < 30 * 60_000) return;
        double ma = Double.NaN;
        if (a[1] != BatteryReader.NONE && s.counterUah != BatteryReader.NONE && a[1] > s.counterUah)
            ma = (a[1] - s.counterUah) / 1000.0 / ((s.ts - a[0]) / 3_600_000.0);
        else {
            CapacityModel.Result r = Stats.capacity(this);
            if (!Double.isNaN(r.capacityMah) && a[2] > s.level) ma = (a[2] - s.level) / 100.0 * r.capacityMah / ((s.ts - a[0]) / 3_600_000.0);
        }
        Alerts.checkAnomaly(this, ma);
        offWin.clear();
    }

    private void finishSession(SessionMeter m, BatteryReader.Snap now, BatteryReader.Snap prev) {
        if (m.durationMs() < 60_000) return;
        Db.Session d = new Db.Session();
        d.kind = m.charging ? "charge" : "discharge";
        d.startTs = m.startTs; d.endTs = m.lastTs; d.startLevel = m.startLevel; d.endLevel = m.lastLevel;
        d.plug = prefs.i(Prefs.METER_PLUG, 0);
        d.charger = m.charging ? prefs.s(Prefs.CHARGER, BatteryReader.plugName(d.plug)) : null;
        d.mah = m.totalMah; d.capCoulomb = m.capacityCoulomb(); d.capCounter = m.capacityCounter();
        d.span = SessionMeter.plausible(d.capCoulomb)?m.span():m.counterSpanPct();
        d.avgPowerMw = m.avgPowerMw(); d.peakPowerMw = m.powerMs>0?m.peakPowerMw:Double.NaN; d.peakTemp = m.peakTempC > -100 ? m.peakTempC : Double.NaN; d.avgTemp = m.avgTempC();
        d.energyWh=m.powerMs>0?m.energyWh:Double.NaN; d.powerCoverage=m.durationMs()>0?(double)m.powerMs/m.durationMs():0; d.tempCoverage=m.durationMs()>0?(double)m.tempMs/m.durationMs():0;
        d.avgCurrent = m.avgCurrentMa(); d.coverage = m.coverage();
        // Coulomb count is only trusted when samples covered most of the session.
        if (m.coverage() < 0.9) d.capCoulomb = Double.NaN;
        if (m.durationMs()<=0 || (double)m.counterCoveredMs/m.durationMs()<.9) d.capCounter=Double.NaN;
        if(m.coveredMs==0)d.mah=Double.NaN;
        if (!cal.confident()) d.capCoulomb = Double.NaN; // unit/sign not settled yet
        if(!Double.isFinite(d.capCoulomb))d.span=m.counterSpanPct();
        if(Double.isFinite(d.capCoulomb)&&Double.isFinite(d.capCounter)&&(m.span()!=m.counterSpanPct() || m.gapMs>0 || m.counterCoveredMs!=m.coveredMs))d.capCounter=Double.NaN;
        if (!m.charging) {
            screenToggle(now.screenOn); // close the open screen interval
            d.screenOnMs = prefs.l(Prefs.METER_SCREEN_ON, 0); d.screenOffMs = prefs.l(Prefs.METER_SCREEN_OFF, 0);
            long el0 = prefs.l(Prefs.METER_START_ELAPSED, -1), up0 = prefs.l(Prefs.METER_START_UPTIME, -1);
            long ref = prev != null ? prev.elapsed : now.elapsed, refUp = prev != null ? prev.uptime : now.uptime;
            d.deepSleepMs = (el0 > 0 && ref > el0) ? Math.max(0, (ref - el0) - (refUp - up0)) : -1;
        } else {
            d.score = -1; // preserve the legacy storage column without generating scores
            d.wear = Double.NaN; // no generic ageing model can measure capacity loss
            if (d.coverage >= 0.90 && d.mah > 0 && cal.confident())
                prefs.put(Prefs.MAH_TOTAL, prefs.f(Prefs.MAH_TOTAL, 0) + (float) d.mah);
        }
        Db.get(this).addSession(d);
        CloudSync.markDirty(this);
        if (m.charging && !now.isPlugged() && prefs.b(Prefs.UNPLUG_SUMMARY, true)) Reports.unplugSummary(this, d);
        if (!Double.isNaN(d.capCoulomb) || !Double.isNaN(d.capCounter)) Alerts.checkMeasuredHealth(this, Stats.health(this, now));
    }

    // ---------- charging screen (44) ----------
    // Shown over the lock screen while charging: when the charger is plugged in with the phone locked or the screen
    // off, and (option) whenever the screen turns off during a charge. If the screen goes off while the charging
    // screen itself is showing, the person turned it off on purpose: stay off until they unlock or replug.
    private volatile boolean csSuppressed;

    private void maybeChargingScreen() {
        if (!prefs.b(Prefs.CHARGE_SCREEN, false)) return;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        android.app.KeyguardManager km = getSystemService(android.app.KeyguardManager.class);
        boolean locked = km != null && km.isKeyguardLocked();
        android.util.Log.i("battery", "power connected: interactive=" + pm.isInteractive() + " locked=" + locked);
        if (pm.isInteractive() && !locked) return; // in use and unlocked: don't get in the way
        h.postDelayed(this::launchChargingScreen, 700);
    }

    private void onScreenOffCharging() {
        if (!prefs.b(Prefs.CHARGE_SCREEN, false) || !prefs.b(Prefs.CHARGE_SCREEN_ON_OFF, true)) return;
        BatteryReader.Snap s = BatteryReader.read(this, cal);
        if (!s.isPlugged()) return;
        boolean wasShowing = ChargingActivity.visible != null || System.currentTimeMillis() - ChargingActivity.pausedTs < 2500;
        if (wasShowing) { csSuppressed = true; return; }
        if (csSuppressed) return;
        h.postDelayed(() -> {
            if (((PowerManager) getSystemService(POWER_SERVICE)).isInteractive() && ChargingActivity.visible != null) return;
            launchChargingScreen();
        }, 500);
    }

    private void launchChargingScreen() {
        Intent i = new Intent(this, ChargingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        long t0 = System.currentTimeMillis();
        if (Settings.canDrawOverlays(this)) {
            try { startActivity(i); } catch (RuntimeException e) { android.util.Log.w("battery", "direct start failed: " + e); }
        }
        // If Android blocked the direct start (or there is no overlay permission), use a full-screen notification.
        h.postDelayed(() -> {
            if (ChargingActivity.createdTs >= t0 || ChargingActivity.visible != null) return;
            NotificationManager nm = getSystemService(NotificationManager.class);
            boolean fsi = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent();
            android.util.Log.i("battery", "charging screen via notification, fullScreenAllowed=" + fsi);
            PendingIntent pi = PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder nb = new Notification.Builder(this, Notif.CH_CHARGE_SCREEN)
                    .setSmallIcon(R.drawable.ic_stat_battery).setColor(Notif.BRAND).setContentTitle("Charging " + (last != null ? last.level + "%" : ""))
                    .setContentText("Tap to open the charging screen")
                    .setCategory(Notification.CATEGORY_STATUS).setContentIntent(pi)
                    .setAutoCancel(true).setTimeoutAfter(60_000);
            if (fsi) nb.setFullScreenIntent(pi, true);
            nm.cancel(Notif.ID_CHARGE_SCREEN);
            nm.notify(Notif.ID_CHARGE_SCREEN, nb.build());
        }, 1500);
    }

    // ---------- floating overlay (42) ----------
    private float dx, dy; private int ox, oy;
    private void updateOverlay(BatteryReader.Snap s) {
        MainActivity app = MainActivity.onScreen;
        boolean want = prefs.b(Prefs.OVERLAY, false) && Settings.canDrawOverlays(this) && (app == null || "overlays".equals(app.page));
        if (!want) { removeOverlay(); return; }
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (overlay == null) {
            overlay = new TextView(this);
            overlay.setTextColor(0xFFFFFFFF); overlay.setTextSize(12);
            overlay.setBackgroundColor(0xAA000000);
            int pad = (int) (6 * getResources().getDisplayMetrics().density);
            overlay.setPadding(pad, pad / 2, pad, pad / 2);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = prefs.i("ov_x", 20); lp.y = prefs.i("ov_y", 200);
            overlay.setOnTouchListener((v, e) -> {
                WindowManager.LayoutParams p = (WindowManager.LayoutParams) v.getLayoutParams();
                if (e.getAction() == MotionEvent.ACTION_DOWN) { dx = e.getRawX(); dy = e.getRawY(); ox = p.x; oy = p.y; }
                else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    p.x = ox + (int) (e.getRawX() - dx); p.y = oy + (int) (e.getRawY() - dy); wm.updateViewLayout(v, p);
                } else if (e.getAction() == MotionEvent.ACTION_UP) { prefs.put("ov_x", p.x); prefs.put("ov_y", p.y); }
                return true;
            });
            try { wm.addView(overlay, lp); } catch (RuntimeException e) { overlay = null; return; }
        }
        double w = s.powerW();
        overlay.setText(s.level + "%  " + Stats.f0(s.currentMa) + " mA  " + (Double.isNaN(w) ? "" : Stats.f1(w) + " W  ") + Stats.f1(s.tempC) + "°C");
    }

    private void removeOverlay() {
        if (overlay != null) {
            try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(overlay); } catch (RuntimeException ignored) { }
            overlay = null;
        }
    }
}
