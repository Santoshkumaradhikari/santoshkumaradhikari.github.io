// Copied from browser-app/src/.../MediaService.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * Keeps a video or song from a web page playing when the screen is off or another app is open.
 * Android stops or freezes apps in the background; a "media playback" foreground service with a
 * notification is the way Android allows an app to keep playing. The notification and the lock screen
 * get play/pause, back 10 s, forward 10 s and stop buttons, and headphone buttons work too.
 * The page itself does the playing; the buttons are passed to it by GeckoBrowserActivity.
 */
public class MediaService extends Service {
    static final String CH = "media";
    static final int NOTE_ID = 7;
    static final String A_UPDATE = "update", A_TOGGLE = "toggle", A_STOP = "stop", A_BACK = "back", A_FWD = "fwd";

    static volatile MediaService inst;
    static String title = "", site = "";
    static boolean playing = false;

    final Handler h = new Handler(Looper.getMainLooper());
    MediaSession session;
    PowerManager.WakeLock wake;
    WifiManager.WifiLock wifi;
    boolean foreground = false;

    /** Headphones or Bluetooth speaker disconnected: pause instead of playing out loud. */
    final android.content.BroadcastReceiver noisy = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (playing) send("pause"); }
    };
    boolean noisyOn = false;

    /** Paused for 10 minutes: remove the notification and let the phone sleep normally. */
    final Runnable idle = new Runnable() { public void run() { stopSelf(); } };

    /** Shows or updates the player (call from the UI thread). Starts the service only while the app is on screen. */
    static void update(Context c, String t, String s, boolean on, boolean canStart) {
        title = t == null ? "" : t;
        site = s == null ? "" : s;
        playing = on;
        MediaService m = inst;
        if (m != null) { m.refresh(); return; }
        if (!on || !canStart) return;
        try {
            Intent i = new Intent(c, MediaService.class).setAction(A_UPDATE);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception ignored) { }      // Android 12+ refuses when the app is not on screen
    }

    static void stop(Context c) {
        playing = false;
        MediaService m = inst;
        if (m != null) m.stopSelf();
    }

    PendingIntent pending(String action, int code) {
        Intent i = new Intent(this, MediaService.class).setAction(action);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getService(this, code, i, fl);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NepalBrowser:media");
        wake.setReferenceCounted(false);
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wm != null) { wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "NepalBrowser:media"); wifi.setReferenceCounted(false); }
        session = new MediaSession(this, "NepalBrowser");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { send("play"); }
            @Override public void onPause() { send("pause"); }
            @Override public void onStop() { send("stop"); }
            @Override public void onFastForward() { send("fwd"); }
            @Override public void onRewind() { send("back"); }
            @Override public void onSkipToNext() { send("fwd"); }
            @Override public void onSkipToPrevious() { send("back"); }
        });
        session.setActive(true);
        try { registerReceiver(noisy, new android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)); noisyOn = true; } catch (Exception ignored) { }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Media playing · मिडिया", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        goForeground();                       // Android needs the notification quickly after startForegroundService
        String a = i == null ? null : i.getAction();
        if (A_TOGGLE.equals(a)) send(playing ? "pause" : "play");
        else if (A_BACK.equals(a)) send("back");
        else if (A_FWD.equals(a)) send("fwd");
        else if (A_STOP.equals(a)) { send("stop"); stopSelf(); return START_NOT_STICKY; }
        refresh();
        return START_NOT_STICKY;
    }

    /** Passes a button press to the page that is playing. */
    void send(String cmd) {
        GeckoBrowserActivity b = GeckoBrowserActivity.inst;
        if (b != null) b.mediaCmd(cmd);
        if ("stop".equals(cmd)) stopSelf();
    }

    void refresh() {
        h.removeCallbacks(idle);
        if (!playing) h.postDelayed(idle, 10 * 60000L);
        try {
            if (playing) { wake.acquire(4 * 3600000L); if (wifi != null) wifi.acquire(); }
            else { if (wake.isHeld()) wake.release(); if (wifi != null && wifi.isHeld()) wifi.release(); }
        } catch (Exception ignored) { }
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP
                | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build());
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title.length() > 0 ? title : site)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, site).build());
        goForeground();
    }

    void goForeground() {
        Notification n = build();
        try {
            if (!foreground) {
                startForeground(NOTE_ID, n);         // the type (media playback) comes from the manifest
                foreground = true;
            } else ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(NOTE_ID, n);
        } catch (Exception e) { stopSelf(); }
    }

    Notification build() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        Intent open = new Intent(this, GeckoBrowserActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        int icon = Res.id(this, "drawable", "ic_stat_media");
        if (icon == 0) icon = getApplicationInfo().icon;        // never an empty icon (Android would refuse the notification)
        b.setSmallIcon(icon)
                .setContentTitle(title.length() > 0 ? title : "Nepal Browser")
                .setContentText((playing ? "Playing" : "Paused") + (site.length() > 0 ? " · " + site : ""))
                .setShowWhen(false)
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setColor(0xFFB0164F)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setContentIntent(PendingIntent.getActivity(this, 40, open, fl));
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", "ic_back10"), "Back 10 seconds", pending(A_BACK, 41)).build());
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", playing ? "ic_pause" : "ic_play"), playing ? "Pause" : "Play", pending(A_TOGGLE, 42)).build());
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", "ic_fwd10"), "Forward 10 seconds", pending(A_FWD, 43)).build());
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", "ic_close"), "Stop", pending(A_STOP, 44)).build());
        Notification.MediaStyle st = new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2);
        st.setMediaSession(session.getSessionToken());
        b.setStyle(st);
        return b.build();
    }

    @Override
    public void onDestroy() {
        inst = null;
        h.removeCallbacks(idle);
        if (noisyOn) try { unregisterReceiver(noisy); } catch (Exception ignored) { }
        try { if (wake.isHeld()) wake.release(); if (wifi != null && wifi.isHeld()) wifi.release(); } catch (Exception ignored) { }
        try { session.setActive(false); session.release(); } catch (Exception ignored) { }
        try { stopForeground(true); } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }
}
