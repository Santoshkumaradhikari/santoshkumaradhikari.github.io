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
 * on this phone only. Choose a PIN on first use; it can be changed or the lock turned off in Settings
 * (both need the current PIN). After 5 wrong tries the lock waits 30 seconds, then longer each time.
 * Music or radio that is playing keeps playing while the app is locked.
 */
final class AppLock {
    static final String LEGACY_PIN = "2047";
    String pendingPin;
    static final long GRACE = 30000;              // away for less than 30 s (a call, a quick look): no PIN

    final Activity a;
    final String help;
    View root;
    EditText pin;
    TextView msg;
    boolean locked = false, first = true;
    long stoppedAt = 0;
    Runnable onChange;                            // told when the lock shows or hides

    final String name;

    AppLock(Activity a, String name, String help) { this.a = a; this.name = name; this.help = help; }

    // ---------------- stored PIN ----------------

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("applock", 0); }

    static boolean needsSetup(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("hash")) return true;
        return !p.getBoolean("personal", false) && hash(p.getString("salt",""), LEGACY_PIN).equals(p.getString("hash",""));
    }

    static boolean enabled(Context c) { return prefs(c).getBoolean("on", true); }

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
        if (needsSetup(c)) return false;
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
        if (!valid(nw) || LEGACY_PIN.equals(nw)) return "bad";
        if (!check(c, old)) return waitLeft(c) > 0 ? "wait" : "wrong";
        String salt = salt();
        prefs(c).edit().putString("salt", salt).putString("hash", hash(salt, nw)).putBoolean("personal",true).apply();
        return "ok";
    }

    /** Turns the lock on or off; needs the current PIN. "ok", "wrong" or "wait". */
    static String setOn(Context c, String p, boolean on) {
        if (waitLeft(c) > 0) return "wait";
        if (on && needsSetup(c)) return "setup";
        if (!check(c, p)) return waitLeft(c) > 0 ? "wait" : "wrong";
        prefs(c).edit().putBoolean("on", on).apply();
        return "ok";
    }

    // ---------------- the lock screen ----------------

    boolean simple = false;                       // kept for older callers; the plain screen is always used now

    /** Call from onStart. Never lets an error close the app. */
    void onStart() {
        try {
            boolean away = first || System.currentTimeMillis() - stoppedAt > GRACE;
            first = false;
            if (enabled(a) && away) show();
        } catch (Throwable e) { problem("lock start", e); }
    }

    /** Call from onStop. */
    void onStop() { if (!locked) stoppedAt = System.currentTimeMillis(); }

    /** Call first in onBackPressed. While locked, Back only closes the keyboard; it does not leave the app
     *  (before 1.5.1/1.4.1 it sent the app away, which looked like a crash). Home still leaves. */
    boolean onBack() {
        if (!locked) return false;
        try {
            InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null && pin != null) im.hideSoftInputFromWindow(pin.getWindowToken(), 0);
            if (msg != null) msg.setText("Enter the PIN to open the app. Press Home to leave.");
        } catch (Throwable ignored) { }
        return true;
    }

    /**
     * Makes the lock screen in code. Version 1.5.0 / 1.4.0 used a layout file with the app's icon picture; on some
     * phones that screen closed the app when Android first drew it (after the safety nets, so it could not be caught),
     * while this plain screen worked (it is the one "safe start" showed). So only this screen is used now.
     */
    void build() {
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.FrameLayout f = new android.widget.FrameLayout(a);
        f.setBackgroundColor(0xFF7A0A1C);
        f.setClickable(true);
        android.widget.LinearLayout l = new android.widget.LinearLayout(a);
        l.setOrientation(android.widget.LinearLayout.VERTICAL);
        l.setGravity(1);                                                     // Gravity.CENTER_HORIZONTAL
        int pad = (int) (28 * d);
        l.setPadding(pad, pad, pad, pad);
        TextView lockIcon = new TextView(a);
        lockIcon.setText("🔒");
        lockIcon.setTextSize(40);
        lockIcon.setGravity(17);
        TextView title = new TextView(a);
        title.setText(name);
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(24);
        title.setGravity(17);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        TextView t = new TextView(a);
        t.setText("Enter your PIN · पिन हाल्नुहोस्");
        t.setTextColor(0xE6FFFFFF);
        t.setTextSize(16);
        t.setGravity(17);
        EditText p = new EditText(a);
        p.setInputType(18);                                                  // number + password
        p.setTextColor(0xFFFFFFFF);
        p.setTextSize(26);
        p.setGravity(17);
        p.setSingleLine(true);
        p.setBackground(round(0x26FFFFFF, 16 * d, (int) (1.5f * d), 0x80FFFFFF));
        p.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        TextView m = new TextView(a);
        m.setTextColor(0xFFFFD7DC);
        m.setTextSize(14);
        m.setGravity(17);
        android.widget.Button ok = new android.widget.Button(a);
        ok.setText("Unlock · खोल्नुहोस्");
        ok.setAllCaps(false);
        ok.setTextColor(0xFF7A0A1C);
        ok.setTextSize(17);
        ok.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        ok.setBackground(round(0xFFFFFFFF, 26 * d, 0, 0));
        TextView h = new TextView(a);
        h.setText(help);
        h.setTextColor(0xB3FFFFFF);
        h.setTextSize(12);
        h.setGravity(17);
        int w = (int) (230 * d);
        l.addView(lockIcon, lp(-2, -2, 0, d));
        l.addView(title, lp(-2, -2, 8, d));
        l.addView(t, lp(-2, -2, 4, d));
        l.addView(p, lp(w, (int) (60 * d), 22, d));
        l.addView(m, lp(-2, -2, 10, d));
        l.addView(ok, lp(w, (int) (54 * d), 6, d));
        l.addView(h, lp(-2, -2, 24, d));
        f.addView(l, new android.widget.FrameLayout.LayoutParams(-1, -2, 17));
        wire(f, p, m, ok);
    }

    static android.widget.LinearLayout.LayoutParams lp(int w, int h, int topDp, float d) {
        android.widget.LinearLayout.LayoutParams p = new android.widget.LinearLayout.LayoutParams(w, h);
        p.topMargin = (int) (topDp * d);
        return p;
    }

    static android.graphics.drawable.GradientDrawable round(int fill, float radius, int strokeW, int strokeColor) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (strokeW > 0) g.setStroke(strokeW, strokeColor);
        return g;
    }

    void wire(View r, EditText p, TextView m, View ok) {
        root = r;
        pin = p;
        msg = m;
        a.addContentView(r, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tryUnlock(); }
        });
        pin.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, KeyEvent e) {
                if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) tryUnlock();   // the Enter key sends two events: use one
                return true;
            }
        });
    }

    void show() {
        pendingPin = null;
        if (root == null) build();
        locked = true;
        root.setVisibility(View.VISIBLE);
        root.bringToFront();
        try { if (onChange != null) onChange.run(); } catch (Throwable e) { problem("lock change", e); }
        pin.setText("");
        long w = waitLeft(a);
        msg.setText(w > 0 ? "Too many wrong tries. Wait " + ((w + 999) / 1000) + " seconds." : "");
        if (needsSetup(a)) msg.setText("Choose a new PIN of 4 to 8 digits. Then enter it again.");
        pin.requestFocus();
        pin.postDelayed(new Runnable() { public void run() {
            try {
                if (!locked) return;
                InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (im != null) im.showSoftInput(pin, 0);
            } catch (Throwable ignored) { }
        } }, 250);
    }

    void tryUnlock() {
        try {
            if (!locked) return;
            String p = pin.getText().toString().trim();
            long w = waitLeft(a);
            if (w > 0) { msg.setText("Too many wrong tries. Wait " + ((w + 999) / 1000) + " seconds."); pin.setText(""); return; }
            if (p.length() == 0) { msg.setText("Type the PIN first."); return; }
            if (needsSetup(a)) {
                pin.setText("");
                if (!valid(p) || LEGACY_PIN.equals(p)) {
                    pendingPin = null;
                    msg.setText("Choose a different PIN of 4 to 8 digits.");
                    return;
                }
                if (pendingPin == null) {
                    pendingPin = p;
                    msg.setText("Enter your new PIN again to confirm.");
                    return;
                }
                boolean matches = pendingPin.equals(p);
                pendingPin = null;
                if (!matches) { msg.setText("PINs differ. Choose a PIN again."); return; }
                String salt = salt(), digest = hash(salt,p);
                if (digest.isEmpty() || !prefs(a).edit().putString("salt",salt).putString("hash",digest)
                        .putBoolean("personal",true).putBoolean("on",true).putInt("fails",0).putInt("rounds",0)
                        .remove("wait_until").commit()) {
                    msg.setText("Could not save the PIN. Retry.");
                    return;
                }
                hide();
                return;
            }
            if (check(a, p)) { hide(); return; }
            pin.setText("");
            w = waitLeft(a);
            msg.setText(w > 0 ? "Too many wrong tries. Wait " + ((w + 999) / 1000) + " seconds."
                    : "Wrong PIN. Try again. · गलत पिन");
        } catch (Throwable e) { problem("unlock", e); }
    }

    void hide() {
        locked = false;
        try {
            InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null && pin != null) im.hideSoftInputFromWindow(pin.getWindowToken(), 0);
        } catch (Throwable ignored) { }
        if (root != null) root.setVisibility(View.GONE);
        try { if (onChange != null) onChange.run(); } catch (Throwable e) { problem("lock change", e); }
    }

    void problem(String where, Throwable e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        CrashLog.note(a, "app lock, " + where + ": " + sw);
    }
}
