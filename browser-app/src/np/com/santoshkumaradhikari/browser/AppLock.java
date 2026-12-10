package np.com.santoshkumaradhikari.browser;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * App lock: a PIN screen that covers the app when it opens, and again after it has been away for more than
 * 30 seconds. The PIN is never stored as plain digits: only a salted SHA-256 fingerprint of it is kept,
 * on this phone only. The first PIN is 2047; it can be changed or the lock turned off in Settings
 * (both need the current PIN). After 5 wrong tries the lock waits 30 seconds, then longer each time.
 * Music or radio that is playing keeps playing while the app is locked.
 */
final class AppLock {
    static final String DEFAULT_PIN = "2047";
    static final long GRACE = 30000;              // away for less than 30 s (a call, a quick look): no PIN

    final Activity a;
    final String help;
    View root;
    EditText pin;
    TextView msg;
    boolean locked = false, first = true;
    long stoppedAt = 0;
    Runnable onChange;                            // told when the lock shows or hides

    AppLock(Activity a, String help) { this.a = a; this.help = help; }

    // ---------------- stored PIN ----------------

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("applock", 0); }

    /** First run of a version with the lock: PIN 2047, lock on. */
    static void ensure(Context c) {
        SharedPreferences p = prefs(c);
        if (p.contains("hash")) return;
        String salt = salt();
        p.edit().putString("salt", salt).putString("hash", hash(salt, DEFAULT_PIN)).putBoolean("on", true).apply();
    }

    static boolean enabled(Context c) { ensure(c); return prefs(c).getBoolean("on", true); }

    static String salt() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return hex(b);
    }

    static String hash(String salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest((salt + ":" + pin).getBytes("UTF-8"));
            for (int i = 0; i < 2000; i++) h = md.digest(h);        // a little slower to guess
            return hex(h);
        } catch (Exception e) { return ""; }
    }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) { String t = Integer.toHexString(x & 0xff); if (t.length() < 2) s.append('0'); s.append(t); }
        return s.toString();
    }

    static boolean valid(String p) { return p != null && p.matches("[0-9]{4,8}"); }

    /** Waiting time after too many wrong tries, in ms (0 = may try now). */
    static long waitLeft(Context c) { return Math.max(0, prefs(c).getLong("wait_until", 0) - System.currentTimeMillis()); }

    /** Checks a PIN and counts wrong tries (5 wrong: wait 30 s, then 1 min, 2 min ...). */
    static boolean check(Context c, String p) {
        ensure(c);
        if (waitLeft(c) > 0 || !valid(p)) return false;
        SharedPreferences s = prefs(c);
        boolean ok = hash(s.getString("salt", ""), p).equals(s.getString("hash", "-"));
        if (ok) { s.edit().putInt("fails", 0).putInt("rounds", 0).apply(); return true; }
        int fails = s.getInt("fails", 0) + 1;
        if (fails >= 5) {
            int rounds = s.getInt("rounds", 0);
            s.edit().putInt("fails", 0).putInt("rounds", rounds + 1)
                    .putLong("wait_until", System.currentTimeMillis() + 30000L * (1L << Math.min(rounds, 6))).apply();
        } else s.edit().putInt("fails", fails).apply();
        return false;
    }

    /** "ok", "wrong" (current PIN wrong), "bad" (new PIN not 4-8 digits) or "wait". */
    static String change(Context c, String old, String nw) {
        if (waitLeft(c) > 0) return "wait";
        if (!valid(nw)) return "bad";
        if (!check(c, old)) return waitLeft(c) > 0 ? "wait" : "wrong";
        String salt = salt();
        prefs(c).edit().putString("salt", salt).putString("hash", hash(salt, nw)).apply();
        return "ok";
    }

    /** Turns the lock on or off; needs the current PIN. "ok", "wrong" or "wait". */
    static String setOn(Context c, String p, boolean on) {
        if (waitLeft(c) > 0) return "wait";
        if (!check(c, p)) return waitLeft(c) > 0 ? "wait" : "wrong";
        prefs(c).edit().putBoolean("on", on).apply();
        return "ok";
    }

    // ---------------- the lock screen ----------------

    /** Call from onStart. */
    void onStart() {
        boolean away = first || System.currentTimeMillis() - stoppedAt > GRACE;
        first = false;
        if (enabled(a) && away) show();
    }

    /** Call from onStop. */
    void onStop() { if (!locked) stoppedAt = System.currentTimeMillis(); }

    /** Call first in onBackPressed: while locked, Back leaves the app instead of reaching it. */
    boolean onBack() {
        if (!locked) return false;
        a.moveTaskToBack(true);
        return true;
    }

    void show() {
        if (root == null) {
            root = View.inflate(a, Res.id(a, "layout", "lock"), null);
            a.addContentView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            pin = (EditText) root.findViewById(Res.id(a, "id", "lock_pin"));
            msg = (TextView) root.findViewById(Res.id(a, "id", "lock_msg"));
            ((TextView) root.findViewById(Res.id(a, "id", "lock_help"))).setText(help);
            root.findViewById(Res.id(a, "id", "lock_ok")).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { tryUnlock(); }
            });
            pin.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                public boolean onEditorAction(TextView v, int action, KeyEvent e) { tryUnlock(); return true; }
            });
        }
        locked = true;
        root.setVisibility(View.VISIBLE);
        root.bringToFront();
        if (onChange != null) onChange.run();
        pin.setText("");
        long w = waitLeft(a);
        msg.setText(w > 0 ? "Too many wrong tries. Wait " + ((w + 999) / 1000) + " seconds." : "");
        pin.requestFocus();
        pin.postDelayed(new Runnable() { public void run() {
            if (!locked) return;
            InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(pin, 0);
        } }, 250);
    }

    void tryUnlock() {
        String p = pin.getText().toString().trim();
        long w = waitLeft(a);
        if (w > 0) { msg.setText("Too many wrong tries. Wait " + ((w + 999) / 1000) + " seconds."); pin.setText(""); return; }
        if (check(a, p)) { hide(); return; }
        pin.setText("");
        w = waitLeft(a);
        msg.setText(w > 0 ? "Too many wrong tries. Wait " + ((w + 999) / 1000) + " seconds."
                : "Wrong PIN. Try again. · गलत पिन");
    }

    void hide() {
        locked = false;
        InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null && pin != null) im.hideSoftInputFromWindow(pin.getWindowToken(), 0);
        if (root != null) root.setVisibility(View.GONE);
        if (onChange != null) onChange.run();
    }
}
