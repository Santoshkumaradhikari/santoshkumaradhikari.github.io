package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Keeps the app alive while files are being saved. Downloads run on the app's own threads (a streamed video can take
 * many minutes); without a foreground service Android may stop the app once you switch away, which cut the download
 * off. It shows one quiet notification and stops by itself when the last download ends.
 */
public final class DownloadService extends Service {
    private static final String CHANNEL = "downloads";
    private static final int ID = 7301;
    private static int active;                     // touched on the main thread only

    /** A download starts (call on the main thread). */
    static void begin(Context c) {
        active++;
        if (active != 1) return;
        try {
            Intent i = new Intent(c, DownloadService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (RuntimeException e) { }   // not allowed now (rare: downloads start from a tap): the download still runs
    }

    /** A download ended, saved, failed or cancelled (call on the main thread). */
    static void end(Context c) {
        if (active <= 0) return;
        if (--active > 0) return;
        // A little later: stopping before onStartCommand ran would crash ("did not call startForeground").
        final Context app = c.getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (active == 0) app.stopService(new Intent(app, DownloadService.class));
        }, 2000);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shown while files are being saved");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, DownloadLibrary.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        int icon = Res.id(this, "drawable", "ic_stat_download");
        Notification n = b.setSmallIcon(icon != 0 ? icon : android.R.drawable.stat_sys_download)
                .setColor(0xFFB0164F)
                .setSubText("Downloads")
                .setProgress(0, 0, true)
                .setContentTitle("Saving downloads")
                .setContentText("Tap to see progress. Keep the app open in the background until it finishes.")
                .setOngoing(true).setContentIntent(tap).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(ID, n);
        } catch (RuntimeException e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    /** Android 15 limits this kind of service to 6 hours a day: stop when told to. */
    @Override public void onTimeout(int startId, int fgsType) { stopSelf(); }

    @Override public IBinder onBind(Intent intent) { return null; }
}
