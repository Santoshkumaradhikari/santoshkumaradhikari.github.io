package np.com.santoshkumaradhikari.budbridge;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The card that slides up when the case opens near the phone.
 *
 * Where it appears:
 *  - BudBridge is open: inside the app.
 *  - Phone locked or screen off: a full-screen card over the lock screen that wakes the screen
 *    (needs "full-screen notifications", allowed by default before Android 14).
 *  - Phone unlocked, another app open: over that app (needs "show over other apps").
 *  - Otherwise: a heads-up notification.
 */
final class Popup {
    static final int NOTIF_ID = 2;
    private static final long SHOW_MS = 12_000;
    private static final Handler h = new Handler(Looper.getMainLooper());

    // What is showing now (main thread only).
    private static View showing;
    private static WindowManager showingWm;
    private static Activity showingHost;
    private static PodsView showingPods;
    private static TextView showingTitle, showingSub;
    private static Card activity;
    private static Context appCtx;
    private static PodState pending; // for the lock-screen activity, which starts a moment later

    /** Call on the main thread. Returns the actual route requested or the blocker. */
    static String show(Context app, PodState s) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            h.post(() -> show(app, s));
            return "case card queued";
        }
        appCtx = app.getApplicationContext();
        if (showing != null || activity != null) { update(s); restartTimer(); return "case card updated"; }
        Activity a = MainActivity.resumed;
        if (a != null && !a.isFinishing() && !a.isDestroyed() && attachInApp(a, s)) return "in-app case card";
        boolean isLocked = locked(app);
        if (isLocked && canFullScreen(app) && canNotify(app)) {
            pending = s;
            if (notify(app, s, true)) {
                h.removeCallbacksAndMessages(null);
                h.postDelayed(Popup::dismiss, SHOW_MS + 3000);
                return "lock-screen alert requested";
            }
            pending = null;
        }
        if (!isLocked && Settings.canDrawOverlays(app) && attachOverlay(app, s)) return "case overlay";
        return notify(app, s, false) ? "case notification posted" : "notifications unavailable";
    }

    static void dismissInApp(Activity a) {
        if (showingHost == a) dismiss();
    }

    static boolean canNotify(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null || !nm.areNotificationsEnabled()) return false;
        android.app.NotificationChannel ch = nm.getNotificationChannel(PodService.CH_POPUP);
        return ch != null && ch.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static boolean headsUpEnabled(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        android.app.NotificationChannel ch = nm == null ? null : nm.getNotificationChannel(PodService.CH_POPUP);
        return canNotify(c) && ch != null && ch.getImportance() >= NotificationManager.IMPORTANCE_HIGH;
    }

    /** New battery numbers while the card is up. */
    static void update(PodState s) {
        if (Looper.myLooper() != Looper.getMainLooper()) { h.post(() -> update(s)); return; }
        if (pending != null) pending = s;
        if (showingPods == null) return;
        showingPods.set(s);
        showingTitle.setText(s.displayName());
        showingSub.setText(subtitle(s));
    }

    static void dismiss() {
        if (Looper.myLooper() != Looper.getMainLooper()) { h.post(Popup::dismiss); return; }
        h.removeCallbacksAndMessages(null);
        pending = null;
        if (showing != null) {
            View v = showing; WindowManager wm = showingWm;
            showing = null; showingWm = null; showingHost = null;
            try {
                if (wm != null) wm.removeView(v);
                else if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
            } catch (Exception ignored) {}
        }
        if (activity != null) { Card c = activity; activity = null; c.finish(); }
        showingPods = null; showingTitle = null; showingSub = null;
        if (appCtx != null) try { appCtx.getSystemService(NotificationManager.class).cancel(NOTIF_ID); } catch (Exception ignored) {}
    }

    static boolean locked(Context c) {
        KeyguardManager km = c.getSystemService(KeyguardManager.class);
        PowerManager pm = c.getSystemService(PowerManager.class);
        return (km != null && km.isKeyguardLocked()) || (pm != null && !pm.isInteractive());
    }

    static boolean canFullScreen(Context c) {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        return nm != null && nm.canUseFullScreenIntent();
    }

    // ------------------------------------------------------------------ the card

    private static String subtitle(PodState s) {
        return s.aapConnected ? "Connected" : s.address != null ? "Connected for audio" : s.ours ? "Your earbuds" : "Nearby";
    }

    /** Builds the dimmed background with the card at the bottom. */
    private static FrameLayout build(Context c, PodState s) {
        Ui.theme(c);
        FrameLayout root = new FrameLayout(c);
        root.setBackgroundColor(0x33000000);
        root.setOnClickListener(v -> dismiss());

        LinearLayout card = Ui.vertical(c);
        card.setBackground(Ui.round(Ui.dark ? 0xFF1C1C1E : 0xFFF9F9FB, Ui.dp(c, 30)));
        card.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 20));
        card.setClickable(true);
        card.setElevation(Ui.dp(c, 12));
        TextView title = Ui.text(c, s.displayName(), 19, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        card.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        PodsView pv = new PodsView(c);
        pv.compact = true;
        pv.set(s);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(c, 14);
        card.addView(pv, plp);
        TextView sub = Ui.text(c, subtitle(s), 13, Ui.SUB, false);
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView done = Ui.text(c, "Done", 17, 0xFFFFFFFF, true);
        done.setGravity(Gravity.CENTER);
        done.setBackground(Ui.round(Ui.ACCENT, Ui.dp(c, 14)));
        done.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 50));
        dlp.topMargin = Ui.dp(c, 16);
        card.addView(done, dlp);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        clp.setMargins(Ui.dp(c, 10), 0, Ui.dp(c, 10), Ui.dp(c, 14));
        root.addView(card, clp);

        showingPods = pv; showingTitle = title; showingSub = sub;
        card.setTranslationY(Ui.dp(c, 400));
        card.animate().translationY(0).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        return root;
    }

    private static boolean attachInApp(Activity a, PodState s) {
        FrameLayout root = build(a, s);
        try {
            a.addContentView(root, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (RuntimeException ignored) {
            showingPods = null; showingTitle = null; showingSub = null;
            return false;
        }
        showing = root;
        showingHost = a;
        restartTimer();
        return true;
    }

    private static boolean attachOverlay(Context c, PodState s) {
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) return false;
        FrameLayout root = build(c, s);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM;
        try { wm.addView(root, lp); }
        catch (RuntimeException ignored) {
            showingPods = null; showingTitle = null; showingSub = null;
            return false;
        }
        showing = root; showingWm = wm;
        restartTimer();
        return true;
    }

    private static void restartTimer() {
        h.removeCallbacksAndMessages(null);
        h.postDelayed(Popup::dismiss, SHOW_MS);
    }

    // ------------------------------------------------------------------ lock screen

    /** Full-screen card over the lock screen; it also turns the screen on, as on iPhone. */
    public static final class Card extends Activity {
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
            else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
            PodState s = pending;
            if (s == null || !locked(this)) { finish(); return; }
            pending = null;
            if (activity != null && activity != this) activity.finish();
            activity = this;
            setContentView(build(this, s));
            restartTimer();
        }

        @Override protected void onDestroy() {
            super.onDestroy();
            if (activity == this) { activity = null; showingPods = null; showingTitle = null; showingSub = null; }
        }
    }

    // ------------------------------------------------------------------ notification

    private static boolean notify(Context c, PodState s, boolean fullScreen) {
        if (!canNotify(c)) return false;
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder nb = new Notification.Builder(c, PodService.CH_POPUP)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(PodService.BRAND)
                .setContentTitle(s.displayName())
                .setContentText(PodService.text(s))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setTimeoutAfter(SHOW_MS + 3000)
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        if (fullScreen) {
            Intent i = new Intent(c, Card.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
            nb.setFullScreenIntent(PendingIntent.getActivity(c, 3, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT), true);
        }
        try {
            c.getSystemService(NotificationManager.class).notify(NOTIF_ID, nb.build());
            return true;
        } catch (RuntimeException ignored) { return false; }
    }

    private Popup() {}
}
