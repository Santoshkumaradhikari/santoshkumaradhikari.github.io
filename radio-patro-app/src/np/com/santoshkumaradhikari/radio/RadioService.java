package np.com.santoshkumaradhikari.radio;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays the radio in the background with a notification, lock-screen controls and headset buttons.
 * It keeps playing when the screen is off or another app is open (Settings can turn this off).
 * If a link does not answer it tries the station's next link, like the website does.
 */
public class RadioService extends Service implements MediaPlayer.OnPreparedListener, MediaPlayer.OnErrorListener,
        MediaPlayer.OnInfoListener, MediaPlayer.OnCompletionListener, AudioManager.OnAudioFocusChangeListener {

    public static final String A_PLAY = "np.radio.PLAY";        // extra "station" (line), "link"
    public static final String A_TOGGLE = "np.radio.TOGGLE";
    public static final String A_STOP = "np.radio.STOP";
    public static final String A_NEXT = "np.radio.NEXT";
    public static final String A_PREV = "np.radio.PREV";
    public static final String A_SLEEP = "np.radio.SLEEP";      // extra "min"

    public static final int STOPPED = 0, BUFFERING = 1, PLAYING = 2, HELD = 3, FAILED = 4;
    static final int NOTE_ID = 7;
    static final String CH = "radio";

    // State shared with the page, the widget and the notification
    public static volatile int state = STOPPED;
    public static volatile Station cur;
    public static volatile int link = 0;
    public static volatile float volume = 1f;
    public static volatile long sleepAt = 0;
    public static volatile boolean noNet = false;    // the last try failed because the phone has no internet
    public static volatile String lastError = "";    // why the last link failed (for the page's message)
    static RadioService inst;

    MediaPlayer mp;
    MediaSession session;
    AudioManager am;
    PowerManager.WakeLock wake;
    WifiManager.WifiLock wifi;
    final Handler h = new Handler(Looper.getMainLooper());
    int tried = 0, retries = 0, generation = 0;
    Runnable retryPending;
    boolean everPlayed = false, noisyOn = false, ducked = false, foreground = false;
    Bitmap art;

    final Runnable timeout = new Runnable() { public void run() { if (state == BUFFERING) { lastError = "timeout"; failLink(); } } };
    final Runnable sleep = new Runnable() { public void run() { sleepAt = 0; stopAll(true); } };
    final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (state == PLAYING || state == BUFFERING) stopAll(true); }
    };

    // ---------- small helpers others use ----------

    public static Intent cmd(Context c, String action) {
        Intent i = new Intent(c, RadioService.class);
        i.setAction(action);
        return i;
    }

    public static void send(Context c, Intent i) {
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    /** PendingIntent for notification and widget buttons. */
    public static PendingIntent pending(Context c, String action, int code) {
        Intent i = cmd(c, action);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        if (Build.VERSION.SDK_INT >= 26) return PendingIntent.getForegroundService(c, code, i, fl);
        return PendingIntent.getService(c, code, i, fl);
    }

    public static boolean active() { return state == PLAYING || state == BUFFERING || state == HELD; }

    public static String statusText() {
        switch (state) {
            case PLAYING: return "Live · बजिरहेको";
            case BUFFERING: return "Tuning in…";
            case HELD: return "Paused for a call";
            case FAILED: return noNet ? "No internet · इन्टरनेट छैन" : "No link answered · try the next station";
            default: return "Stopped · रोकिएको";
        }
    }

    // ---------- lifecycle ----------

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RadioPatro:radio");
        wake.setReferenceCounted(false);
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wm != null) { wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "RadioPatro:radio"); wifi.setReferenceCounted(false); }
        session = new MediaSession(this, "RadioPatro");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { toggle(true); }
            @Override public void onPause() { stopAll(true); }
            @Override public void onStop() { stopAll(true); }
            @Override public void onSkipToNext() { step(1); }
            @Override public void onSkipToPrevious() { step(-1); }
        });
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Radio player · रेडियो", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shows the station that is playing, with play, next and stop buttons");
            ch.setShowBadge(false);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        // Android asks every service started with startForegroundService to show its notification quickly.
        goForeground();
        String a = i == null ? null : i.getAction();
        if (A_PLAY.equals(a)) {
            Station s = Station.parse(i.getStringExtra("station"));
            if (s != null) play(s, i.getIntExtra("link", -1));
        } else if (A_TOGGLE.equals(a)) {
            toggle(!active());
        } else if (A_STOP.equals(a)) {
            stopAll(true);
        } else if (A_NEXT.equals(a)) {
            step(1);
        } else if (A_PREV.equals(a)) {
            step(-1);
        } else if (A_SLEEP.equals(a)) {
            setSleep(i.getIntExtra("min", 0));
        }
        if (!active()) finishIfIdle();
        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent root) {
        // The app was swiped away: keep playing only if background play is on.
        if (!Patro.prefs(this).getBoolean("bg_play", true)) stopAll(true);
        super.onTaskRemoved(root);
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        release();
        if (session != null) session.release();
        inst = null;
        if (state != FAILED) state = STOPPED;
        Widgets.updateRadio(this);
        super.onDestroy();
    }

    // ---------- playing ----------

    void toggle(boolean on) {
        if (!on) { stopAll(true); return; }
        Station s = cur;
        if (s == null) s = Station.parse(Patro.prefs(this).getString("last", null));
        if (s == null) {
            List<Station> l = Station.loadList(this);
            if (!l.isEmpty()) s = l.get(0);
        }
        if (s == null) {
            // Nothing played yet: open the radio in the app.
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab", "radio");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i); } catch (Exception ignored) { }
            finishIfIdle();
            return;
        }
        play(s, -1);
    }

    void step(int d) {
        List<Station> l = Station.loadList(this);
        if (l.isEmpty()) { toggle(true); return; }
        int k = -1;
        if (cur != null) for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(cur.id)) { k = i; break; }
        k = k < 0 ? 0 : (k + d + l.size()) % l.size();
        play(l.get(k), -1);
    }

    void play(Station s, int startLink) {
        if (s == null || !SitePolicy.stationLine(s.line())) { stopAll(true); return; }
        release();
        cur = s;
        noNet = false;
        lastError = "";
        if (!OfflineStore.online(this)) { offline(); return; }
        Patro.prefs(this).edit().putString("last", s.line()).apply();
        int good = Patro.prefs(this).getInt("gl_" + s.id, 0);
        link = startLink >= 0 ? startLink : good;
        if (link >= s.links.length) link = 0;
        tried = 0;
        retries = 0;
        everPlayed = false;
        art = s.art(256);
        MainActivity.emit("station", s.id);
        if (!requestFocus()) { state=FAILED; lastError="audio focus"; MainActivity.emit("failed",lastError); release(); refresh(); finishIfIdle(); return; }
        if (!noisyOn) { registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); noisyOn = true; }
        wake.acquire();
        if (wifi != null) wifi.acquire();
        session.setActive(true);
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, s.name)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, s.sub)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "Nepal Radio & Patro")
                .putBitmap(MediaMetadata.METADATA_KEY_ART, art)
                .build());
        startLink();
    }

    void startLink() {
        releasePlayer();
        h.removeCallbacks(timeout);
        if (retryPending != null) h.removeCallbacks(retryPending);
        retryPending = null;
        state = BUFFERING;
        MainActivity.emit("link", String.valueOf(link));
        refresh();
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnPreparedListener(this);
            mp.setOnErrorListener(this);
            mp.setOnInfoListener(this);
            mp.setOnCompletionListener(this);
            Map<String, String> hd = new HashMap<String, String>();
            hd.put("User-Agent", "NepalRadioPatro/" + MainActivity.VERSION + " (Android)");
            if (cur==null || link<0 || link>=cur.links.length || !SitePolicy.stream(cur.links[link])) throw new IllegalArgumentException("not a station stream");
            mp.setDataSource(getApplicationContext(), Uri.parse(cur.links[link]), hd);
            mp.prepareAsync();
            h.postDelayed(timeout, 15000);
        } catch (Exception e) {
            lastError = "format";
            final int token=generation;
            h.post(new Runnable() { public void run() { if (generation==token && state==BUFFERING) failLink(); } });
        }
    }

    @Override
    public void onPrepared(MediaPlayer p) {
        if (p != mp) return;
        h.removeCallbacks(timeout);
        p.setVolume(volume, volume);
        p.start();
        state = PLAYING;
        everPlayed = true;
        retries = 0;
        if (cur != null) Patro.prefs(this).edit().putInt("gl_" + cur.id, link).apply();
        MainActivity.emit("playing", null);
        refresh();
    }

    @Override
    public boolean onInfo(MediaPlayer p, int what, int extra) {
        if (p != mp) return false;
        if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
            state = BUFFERING;
            MainActivity.emit("waiting", null);
            h.removeCallbacks(timeout);
            h.postDelayed(timeout, 20000);
            refresh();
        } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
            h.removeCallbacks(timeout);
            state = PLAYING;
            MainActivity.emit("playing", null);
            refresh();
        }
        return true;
    }

    @Override
    public boolean onError(MediaPlayer p, int what, int extra) {
        if (p == mp) {
            lastError = extra == MediaPlayer.MEDIA_ERROR_UNSUPPORTED || extra == MediaPlayer.MEDIA_ERROR_MALFORMED ? "format"
                    : extra == MediaPlayer.MEDIA_ERROR_TIMED_OUT ? "timeout"
                    : what == MediaPlayer.MEDIA_ERROR_SERVER_DIED ? "server" : "network";
            failLink();
        }
        return true;
    }

    @Override
    public void onCompletion(MediaPlayer p) {
        if (p == mp && state != STOPPED) failLink();   // a live stream should never end
    }

    /** This link stopped or never started: retry a working link a few times (weak signal), then try the next link. */
    void failLink() {
        if (cur == null) return;
        h.removeCallbacks(timeout);
        if (everPlayed && retries < 3) {
            retries++;
            state = BUFFERING;
            refresh();
            releasePlayer();
            final int token=generation;
            retryPending=()->{retryPending=null;if(generation==token && cur!=null && state==BUFFERING)startLink();};
            h.postDelayed(retryPending,2000L*retries);
            return;
        }
        tried++;
        everPlayed = false;
        if (tried < cur.links.length) {
            MainActivity.emit("linkfail", link + "|" + lastError);   // the page says which link failed; the next one starts here, inside the app
            link = (link + 1) % cur.links.length;
            startLink();
            return;
        }
        if (!OfflineStore.online(this)) { offline(); return; }
        state = FAILED;
        MainActivity.emit("failed", lastError);
        release();
        refresh();
        finishIfIdle();
    }

    /** No Wi-Fi or mobile data: say so instead of trying every link. */
    void offline() {
        noNet = true;
        state = FAILED;
        MainActivity.emit("nonet", null);
        release();
        refresh();
        finishIfIdle();
    }

    // ---------- stopping ----------

    /** Stop from inside the app without starting the service again. */
    public static void stopNow() {
        RadioService s = inst;
        if (s != null) s.stopAll(true);
    }

    void stopAll(boolean tellPage) {
        h.removeCallbacks(sleep);
        sleepAt = 0;
        state = STOPPED;
        release();
        if (tellPage) MainActivity.emit("stopped", null);
        refresh();
        finishIfIdle();
    }

    void releasePlayer() {
        if (mp != null) {
            try { mp.reset(); } catch (Exception ignored) { }
            try { mp.release(); } catch (Exception ignored) { }
            mp = null;
        }
    }

    void release() {
        generation++;
        h.removeCallbacks(timeout);
        if (retryPending!=null) { h.removeCallbacks(retryPending); retryPending=null; }
        releasePlayer();
        if (am != null) am.abandonAudioFocus(this);
        if (noisyOn) { try { unregisterReceiver(noisy); } catch (Exception ignored) { } noisyOn = false; }
        if (wake != null && wake.isHeld()) wake.release();
        if (wifi != null && wifi.isHeld()) wifi.release();
    }

    void finishIfIdle() {
        if (active()) return;
        if (Build.VERSION.SDK_INT >= 24) stopForeground(Service.STOP_FOREGROUND_REMOVE); else stopForeground(true);
        foreground = false;
        if (session != null) session.setActive(false);
        stopSelf();
    }

    // ---------- audio focus: calls, other apps, headphones ----------

    boolean requestFocus() {
        return am != null && am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @Override
    public void onAudioFocusChange(int f) {
        if (f == AudioManager.AUDIOFOCUS_LOSS) {
            stopAll(true);                                   // another app started playing
        } else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (mp != null && state == PLAYING) { try { mp.pause(); } catch (Exception ignored) { } state = HELD; refresh(); }
        } else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            if (mp != null) { try { mp.setVolume(volume * 0.2f, volume * 0.2f); } catch (Exception ignored) { } ducked = true; }
        } else if (f == AudioManager.AUDIOFOCUS_GAIN) {
            if (ducked && mp != null) { try { mp.setVolume(volume, volume); } catch (Exception ignored) { } ducked = false; }
            if (state == HELD && cur != null) startLink();   // live radio: reconnect after the call
        }
    }

    public static void setVolume(float v) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return;
        volume = Math.max(0f, Math.min(1f, v));
        RadioService s = inst;
        if (s != null && s.mp != null) try { s.mp.setVolume(volume, volume); } catch (Exception ignored) { }
    }

    void setSleep(int min) {
        h.removeCallbacks(sleep);
        if (min <= 0) { sleepAt = 0; refresh(); return; }
        min = Math.min(min,720);
        sleepAt = System.currentTimeMillis() + min * 60000L;
        h.postDelayed(sleep, min * 60000L);
        refresh();
    }

    // ---------- notification, lock screen and widget ----------

    void goForeground() {
        Notification n = build();
        if (!foreground) { startForeground(NOTE_ID, n); foreground = true; }
        else ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(NOTE_ID, n);
    }

    void refresh() {
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        int ps = state == PLAYING ? PlaybackState.STATE_PLAYING : state == BUFFERING ? PlaybackState.STATE_BUFFERING
                : state == HELD ? PlaybackState.STATE_PAUSED : state == FAILED ? PlaybackState.STATE_ERROR : PlaybackState.STATE_STOPPED;
        if (session != null) session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
                .setState(ps, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build());
        if (active()) goForeground();
        Widgets.updateRadio(this);
    }

    Notification build() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        Station s = cur;
        String title = s == null ? "Nepal Radio & Patro" : s.name;
        String text = statusText();
        if (s != null && s.links.length > 1 && state == BUFFERING) text = "Tuning in · link " + (link + 1) + " of " + s.links.length;
        if (sleepAt > 0) text += " · sleep in " + Math.max(1, (sleepAt - System.currentTimeMillis() + 59999) / 60000) + " min";
        b.setSmallIcon(Res.id(this, "drawable", "ic_stat_radio"))
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(s == null ? null : s.sub)
                .setShowWhen(false)
                .setOngoing(active())
                .setOnlyAlertOnce(true)
                .setColor(0xFFC8102E)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setContentIntent(MainActivity.open(this, "radio", 30));
        if (art != null) b.setLargeIcon(art);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
        boolean on = active();
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", "ic_prev"), "Previous", pending(this, A_PREV, 32)).build());
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", on ? "ic_pause" : "ic_play"), on ? "Pause" : "Play", pending(this, A_TOGGLE, 33)).build());
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", "ic_next"), "Next", pending(this, A_NEXT, 34)).build());
        b.addAction(new Notification.Action.Builder(Res.id(this, "drawable", "ic_close"), "Stop", pending(this, A_STOP, 35)).build());
        Notification.MediaStyle st = new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2);
        if (session != null) st.setMediaSession(session.getSessionToken());
        b.setStyle(st);
        return b.build();
    }
}
