package np.com.santoshkumaradhikari.budbridge;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telecom.TelecomManager;
import android.view.KeyEvent;

import java.util.ArrayDeque;

/**
 * What the phone does when the earbuds change: pause/resume on ear detection, lower the volume
 * for Conversational Awareness, show the pop-up when the case opens, answer calls by nodding.
 */
public final class Reactions {
    private final Hub hub;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HeadGestures gestures = new HeadGestures();
    private boolean pausedByUs;
    private int wornWhenPaused;

    private static int worn(PodState s) { return (s.leftInEar ? 1 : 0) + (s.rightInEar ? 1 : 0); }
    volatile String lastRealPopup;
    volatile long lastRealPopupElapsed;
    private final CasePopupPolicy popupPolicy = new CasePopupPolicy();
    private int savedVolume = -1;
    private boolean ringing, tracking;
    public final ArrayDeque<String> log = new ArrayDeque<>();
    public volatile float livePitch, liveYaw;
    public volatile String lastGesture = "";

    Reactions(Hub hub) { this.hub = hub; }

    private SharedPreferences p() { return hub.prefs; }

    public void note(String s) {
        synchronized (log) {
            log.addFirst(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + "  " + s);
            while (log.size() > 40) log.removeLast();
        }
    }

    void onStateChange(PodState a, PodState b, Aap.Event e) {
        // Ignore queued events from a retired transport or simulator instance.
        if(b.source==PodState.Source.AAP && (!hub.hasReportedControl() || !java.util.Objects.equals(b.address,hub.connectedAddress()) || b.connectionSequence!=hub.snapshot().connectionSequence))return;
        if(b.source==PodState.Source.SIMULATED && !hub.simulated)return;
        // ---- ear detection: pause when a bud comes out, resume when it goes back in (as on iPhone)
        int was = worn(a), is = worn(b);
        boolean simulated = b.source == PodState.Source.SIMULATED;
        // Presence is not proof of the audio route; only an opted-in, same-device transition can act.
        boolean sameTrusted = ReadingPolicy.sameTrustedDevice(a, b);
        boolean earEvent = e == null ? b.source == PodState.Source.BLE : e.ear;
        if ((!sameTrusted && !simulated) || !p().getBoolean("ear_detect", false)) pausedByUs = false;
        if (!simulated && !hub.simulated && sameTrusted && earEvent && p().getBoolean("ear_detect", false)) {
            if (is < was) {
                if (audio().isMusicActive()) {
                    media(KeyEvent.KEYCODE_MEDIA_PAUSE); pausedByUs = true; wornWhenPaused = was;
                    note("Bud removed: paused media");
                } else note("Bud removed");
            } else if (is > was) {
                if (pausedByUs && is >= wornWhenPaused) {
                    if (p().getBoolean("auto_resume", true)) { media(KeyEvent.KEYCODE_MEDIA_PLAY); note("Bud back in: resumed media"); }
                    pausedByUs = false;
                } else note("Bud in ear");
            }
            if (b.leftInCase && b.rightInCase) pausedByUs = false; // both put away: don't resume later
        }

        // ---- conversational awareness: the earbuds only tell us; the host lowers the volume
        if (!simulated && !hub.simulated && ReadingPolicy.trusted(b)
                && e != null && e.convoLevel && p().getBoolean("ca_duck", !BuildConfig.STANDALONE_PREVIEW)) duck(b.caVolumeLevel);
        if (e != null && e.control && e.controlId == Aap.C_CONVO && b.caEnabled == 0) restoreVolume();

        // ---- head gestures
        if (e != null && e.head) {
            int g = gestures.feed(e.head3[0], e.head3[1], e.head3[2], SystemClock.elapsedRealtime());
            livePitch = gestures.pitch; liveYaw = gestures.yaw;
            if (g != HeadGestures.NONE) onGesture(g);
        }
    }

    void onCaseAdvert(PodState advert, boolean ownOnly, boolean demo) {
        if (!p().getBoolean("popup", true)) { popupPolicy.reset(); return; }
        int decision = popupPolicy.feed(advert, ownOnly, demo, SystemClock.elapsedRealtime(),
                p().getInt("popup_rssi", -75));
        if (decision == CasePopupPolicy.SHOW) {
            String outcome = Popup.show(hub.app, advert);
            if (!demo) { lastRealPopup = outcome; lastRealPopupElapsed=SystemClock.elapsedRealtime(); }
            note("Case opened: " + outcome);
            hub.notifyListeners();
        } else if (decision == CasePopupPolicy.DISMISS) {
            Popup.dismiss();
        } else if (decision == CasePopupPolicy.UPDATE) {
            Popup.update(advert);
        }
    }

    // ---------------------------------------------------------------- calls + gestures

    public void setRinging(boolean r) {
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post(() -> setRinging(r)); return; }
        ringing = r;
        if (r && p().getBoolean("head_gestures", false) && hub.canControl()) startTracking("incoming call");
        if (!r && tracking && !p().getBoolean("tracking_test", false)) stopTracking();
    }

    public void startTracking(String why) {
        if(!hub.canControl() || !hub.send(Aap.startHeadTracking())) return;
        gestures.reset();
        tracking = true;
        note("Head tracking started (" + why + ")");
    }

    public void stopTracking() {
        tracking = false;
        p().edit().putBoolean("tracking_test", false).apply();
        hub.send(Aap.stopHeadTracking());
    }

    public boolean isTracking() { return tracking; }

    @SuppressLint("MissingPermission")
    private void onGesture(int g) {
        lastGesture = g == HeadGestures.NOD ? "Nod (yes)" : "Shake (no)";
        note("Head gesture: " + lastGesture);
        if (!ringing || !tracking || hub.simulated || p().getBoolean("tracking_test", false)
                || !p().getBoolean("head_gestures", false) || !ReadingPolicy.trusted(hub.snapshot())
                || !Perms.hasPhone(hub.app)) return;
        TelecomManager tm = (TelecomManager) hub.app.getSystemService(Context.TELECOM_SERVICE);
        if (tm == null) return;
        try {
            if (g == HeadGestures.NOD) { tm.acceptRingingCall(); note("Call-answer requested by nod"); }
            else if (Build.VERSION.SDK_INT >= 28) { boolean ended=tm.endCall(); note(ended?"Android accepted call-end request":"Android refused call-end request"); }
        } catch (SecurityException ex) {
            note("Allow 'Phone' permission to answer calls with head gestures");
        }
        ringing = false;
        stopTracking();
    }

    // ---------------------------------------------------------------- media + volume

    private AudioManager audio() { return (AudioManager) hub.app.getSystemService(Context.AUDIO_SERVICE); }

    private void media(int code) {
        AudioManager am = audio();
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    /** Level 1-2: speaking (lower a lot); 3-5: in between; 6-9: stopped, back to normal (as LibrePods reads it). */
    void duck(int level) {
        if (level < 1) return;
        AudioManager am = audio();
        if (level >= 6) { restoreVolume(); return; }
        int now = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (savedVolume < 0) {
            if (now <= 1) return; // already quiet, nothing to lower
            savedVolume = now;
        }
        float f = level <= 2 ? 0.25f : 0.25f + (level - 2) * 0.15f;
        int target = Math.max(1, Math.min(savedVolume, Math.round(savedVolume * f)));
        if (target != now) am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
        if (level <= 2) note("You started speaking: volume lowered");
    }

    /** Puts the volume back if Conversational Awareness lowered it. */
    void restoreVolume() {
        if (savedVolume < 0) return;
        try { audio().setStreamVolume(AudioManager.STREAM_MUSIC, savedVolume, 0); } catch (SecurityException ignored) {}
        savedVolume = -1;
        note("Stopped speaking: volume restored");
    }

    /** The control channel went away: undo anything it was doing. */
    void channelLost() {
        restoreVolume();
        pausedByUs = false;
        if (tracking) { tracking = false; p().edit().putBoolean("tracking_test", false).apply(); }
    }
}
