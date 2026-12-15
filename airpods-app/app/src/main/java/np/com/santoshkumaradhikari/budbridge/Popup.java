package np.com.santoshkumaradhikari.budbridge;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The card that slides up when the case opens near the phone. */
final class Popup {
    private static View showing;
    private static WindowManager showingWm;
    private static final Handler h = new Handler(Looper.getMainLooper());

    static void show(Context app, PodState s) {
        Activity a = MainActivity.resumed;
        boolean overlay = Settings.canDrawOverlays(app);
        if (a != null) attach(a, a.getWindowManager(), WindowManager.LayoutParams.TYPE_APPLICATION, s);
        else if (overlay) attach(app, (WindowManager) app.getSystemService(Context.WINDOW_SERVICE), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, s);
        else notify(app, s);
    }

    private static void attach(Context c, WindowManager wm, int type, PodState s) {
        dismiss();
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
        TextView sub = Ui.text(c, s.aapConnected ? "Connected" : s.address != null ? "Connected for audio" : "Nearby", 13, Ui.SUB, false);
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

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM;
        try {
            wm.addView(root, lp);
        } catch (Exception e) {
            notify(c.getApplicationContext(), s);
            return;
        }
        showing = root; showingWm = wm;
        card.setTranslationY(Ui.dp(c, 400));
        card.animate().translationY(0).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        h.removeCallbacksAndMessages(null);
        h.postDelayed(Popup::dismiss, 9000);
    }

    static void dismiss() {
        if (showing == null) return;
        View v = showing; WindowManager wm = showingWm;
        showing = null; showingWm = null;
        try { wm.removeView(v); } catch (Exception ignored) {}
    }

    private static void notify(Context c, PodState s) {
        PendingIntent pi = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, PodService.CH_POPUP)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(s.displayName())
                .setContentText(PodService.text(s))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setTimeoutAfter(15000)
                .setCategory(Notification.CATEGORY_STATUS)
                .build();
        try { c.getSystemService(NotificationManager.class).notify(2, n); } catch (SecurityException ignored) {}
    }

    private Popup() {}
}
