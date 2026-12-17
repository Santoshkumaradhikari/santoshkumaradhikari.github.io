package np.com.santoshkumaradhikari.budbridge;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayDeque;

public class MainActivity extends Activity implements Hub.Listener {
    static volatile MainActivity resumed;

    private Hub hub;
    private Sim sim;
    private FrameLayout stage;
    private final ArrayDeque<Screen> stack = new ArrayDeque<>();
    private SharedPreferences prefs;

    abstract class Screen {
        View view;
        abstract View build();
        void update(PodState s) {}
    }

    // =================================================================== lifecycle

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        hub = Hub.get(this);
        String ap = getIntent() != null && testHooks() ? getIntent().getStringExtra("appearance") : null;
        if (ap != null) hub.prefs.edit().putString("appearance", ap).commit();
        Ui.theme(this);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        getWindow().getDecorView().setSystemUiVisibility(Ui.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        prefs = hub.prefs;
        sim = App.sim(this);
        stage = new FrameLayout(this);
        stage.setBackgroundColor(Ui.BG);
        stage.setOnApplyWindowInsetsListener((v, in) -> {
            int top = in.getSystemWindowInsetTop(), bottom = in.getSystemWindowInsetBottom();
            v.setPadding(in.getSystemWindowInsetLeft(), top, in.getSystemWindowInsetRight(), bottom);
            return in.consumeSystemWindowInsets();
        });
        setContentView(stage);
        push(new Home(), false);
        String[] miss = Perms.missingCore(this);
        if (miss.length > 0 && !prefs.getBoolean("asked_core", false)) {
            prefs.edit().putBoolean("asked_core", true).apply();
            requestPermissions(miss, 1);
        }
        PodService.start(this);
        handleIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); handleIntent(i); }

    /**
     * Test hooks for adb, e.g. am start -n …/.MainActivity --es screen features. The ones that
     * change data (simulator, injected frames, appearance) are excluded from release builds.
     * Global USB debugging is not proof that an intent came from adb.
     */
    private boolean testHooks() {
        if (!BuildConfig.DEBUG) return false;
        try { return Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1; }
        catch (Exception e) { return false; }
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        if (testHooks()) handleTestHooks(i);
        int scroll = i.getIntExtra("scroll", -1);
        String s = i.getStringExtra("screen");
        if (s != null) {
            while (stack.size() > 1) pop(false);
            switch (s) {
                case "features": push(new Features(), false); break;
                case "simulator": push(new SimScreen(), false); break;
                case "hold_left": push(new Hold(true), false); break;
                case "gestures": push(new Gestures(), false); break;
                case "rename": push(new Rename(), false); break;
                case "credits": push(new Credits(), false); break;
                default: break;
            }
        }
        if (scroll >= 0) stage.postDelayed(() -> {
            Screen top = stack.peek();
            if (top != null) ((ScrollView) top.view).smoothScrollTo(0, Ui.dp(this, scroll));
        }, 300);
    }

    private void handleTestHooks(Intent i) {
        String demo = i.getStringExtra("sim");
        if ("full".equals(demo)) sim.start(true);
        if ("ble".equals(demo)) sim.start(false);
        if ("off".equals(demo)) sim.stop();
        if (demo != null) PodService.poke(this);
        String act = i.getStringExtra("sim_action");
        if (act != null) switch (act) {
            case "open": sim.openCase(); break;
            case "close": sim.closeCase(); break;
            case "wear": sim.wear(); break;
            case "intocase": sim.intoCase(); break;
            case "removeright": sim.removeRight(); break;
            case "nod": sim.nod(); break;
            case "speak": sim.speak(true); break;
            case "replay": sim.replaySamples(); break;
            case "demo": sim.demo(); break;
            case "removeleft": sim.removeLeft(); break;
            case "putback": sim.putBack(); break;
            case "tone": TestPlayer.start(this); break;
            case "tone_off": TestPlayer.stop(); break;
            case "refuse": sim.refuse = 2; break;
            case "open_later": new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(sim::openCase, 5000); break;
            case "mode_off": hub.setListeningMode(Aap.MODE_OFF); break;
            case "mode_anc": hub.setListeningMode(Aap.MODE_ANC); break;
            case "mode_transparency": hub.setListeningMode(Aap.MODE_TRANSPARENCY); break;
            case "mode_adaptive": hub.setListeningMode(Aap.MODE_ADAPTIVE); break;
            default: break;
        }
        String ble = i.getStringExtra("inject_ble"), aap = i.getStringExtra("inject_aap");
        if (ble != null || aap != null) PodService.inject(this, ble, aap, i.getIntExtra("rssi", -45));
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = this;
        PodService.uiVisible = true;
        hub.addListener(this);
        PodService.poke(this);
        // Permissions and "display over other apps" may have changed in Settings meanwhile.
        for (Screen sc : stack) if (sc instanceof Home && ((Home) sc).stale()) rebuild(sc);
        onChanged(hub.snapshot());
    }

    @Override protected void onPause() {
        super.onPause();
        resumed = null;
        Popup.dismiss();
        PodService.uiVisible = false;
        hub.removeListener(this);
        PodService.poke(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == 2 && !Perms.hasPhone(this)) {
            prefs.edit().putBoolean("head_gestures", false).apply();
            android.widget.Toast.makeText(this, "Head gestures need the Phone permission to answer calls.", android.widget.Toast.LENGTH_LONG).show();
        }
        PodService.poke(this);
        for (Screen sc : stack) rebuild(sc);
    }

    @Override public void onBackPressed() {
        if (stack.size() > 1) pop(true); else super.onBackPressed();
    }

    @Override public void onChanged(PodState s) {
        Screen top = stack.peek();
        if (top != null) top.update(s);
    }

    // =================================================================== navigation

    void push(Screen s, boolean animate) {
        s.view = scroll(s.build());
        Screen prev = stack.peek();
        stack.push(s);
        stage.addView(s.view);
        s.update(hub.snapshot());
        if (animate) {
            s.view.setTranslationX(stage.getWidth());
            s.view.animate().translationX(0).setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
            if (prev != null) prev.view.animate().translationX(-stage.getWidth() * 0.3f).setDuration(260).withEndAction(() -> prev.view.setVisibility(View.GONE)).start();
        } else if (prev != null) prev.view.setVisibility(View.GONE);
    }

    void pop(boolean animate) {
        Screen s = stack.pop();
        Screen prev = stack.peek();
        if (prev != null) {
            prev.view.setVisibility(View.VISIBLE);
            prev.view.setTranslationX(animate ? -stage.getWidth() * 0.3f : 0);
            if (animate) prev.view.animate().translationX(0).setDuration(240).start();
            prev.update(hub.snapshot());
        }
        if (animate) s.view.animate().translationX(stage.getWidth()).setDuration(240).withEndAction(() -> stage.removeView(s.view)).start();
        else stage.removeView(s.view);
    }

    private void rebuild(Screen sc) {
        int i = stage.indexOfChild(sc.view);
        if (i < 0) return;
        int vis = sc.view.getVisibility();
        stage.removeView(sc.view);
        sc.view = scroll(sc.build());
        sc.view.setVisibility(vis);
        stage.addView(sc.view, i);
        sc.update(hub.snapshot());
    }

    private View scroll(View content) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(content);
        return sv;
    }

    private LinearLayout page(String title, boolean back) {
        LinearLayout l = Ui.vertical(this);
        l.setPadding(0, 0, 0, Ui.dp(this, 36));
        if (back) l.addView(Ui.navBar(this, title, () -> pop(true)));
        return l;
    }

    // =================================================================== Home

    final class Home extends Screen {
        TextView title, status;
        PodsView pods;
        Ui.Row conn, hl, hr, gest, name, model, fw, serial, signal, simRow;
        Ui.Segmented noise;
        int[] modes;
        Ui.Switch ca;
        View caRow;
        Ui.Slider adaptive;
        LinearLayout controls, adaptiveBox;
        TextView noiseFoot;
        String builtSig;

        /** Everything outside the app that changes what this screen shows. */
        String sig() {
            return Perms.missingCore(MainActivity.this).length + "/" + Settings.canDrawOverlays(MainActivity.this) + "/"
                    + Popup.canFullScreen(MainActivity.this) + "/" + noBatteryLimit() + "/" + (hub.irk() != null);
        }

        boolean stale() { return !sig().equals(builtSig); }

        @Override View build() {
            builtSig = sig();
            LinearLayout l = page(null, false);
            LinearLayout head = Ui.vertical(MainActivity.this);
            head.setPadding(Ui.dp(MainActivity.this, 20), Ui.dp(MainActivity.this, 18), Ui.dp(MainActivity.this, 20), 0);
            title = Ui.text(MainActivity.this, "BudBridge", 32, Ui.TEXT, true);
            title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            head.addView(title);
            status = Ui.text(MainActivity.this, "", 15, Ui.SUB, false);
            head.addView(status);
            l.addView(head);

            String[] miss = Perms.missingCore(MainActivity.this);
            if (miss.length > 0) {
                l.addView(Ui.header(MainActivity.this, "Permission needed"));
                LinearLayout pc = Ui.card(MainActivity.this);
                Ui.Row r = Ui.row(MainActivity.this, "Allow Nearby devices", "Allow", false, v -> askOrSettings(miss));
                r.value.setTextColor(Ui.ACCENT);
                r.sub.setText(Build.VERSION.SDK_INT >= 31 ? "Needed to see your earbuds' battery and case." : "Android 10-11 call this Location; it is only used to scan for your earbuds.");
                r.sub.setVisibility(View.VISIBLE);
                Ui.add(pc, r.view);
                l.addView(pc);
            }

            Ui.addSpace(l, 14);
            LinearLayout hero = Ui.card(MainActivity.this);
            pods = new PodsView(MainActivity.this);
            pods.setPadding(0, Ui.dp(MainActivity.this, 8), 0, 0);
            hero.addView(pods);
            conn = Ui.row(MainActivity.this, "Connection", "", true, v -> push(new Features(), true));
            Ui.add(hero, conn.view);
            l.addView(hero);

            // ---- noise control
            l.addView(Ui.header(MainActivity.this, "Noise control"));
            controls = Ui.vertical(MainActivity.this);
            LinearLayout nc = Ui.card(MainActivity.this);
            nc.setPadding(Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 8));
            noise = new Ui.Segmented(MainActivity.this,
                    new String[]{"Off", "Transparency", "Adaptive", "Noise Cancel"},
                    new int[]{Ui.Icons.OFF, Ui.Icons.TRANSPARENCY, Ui.Icons.ADAPTIVE, Ui.Icons.ANC},
                    i -> {
                        PodState st = hub.snapshot();
                        boolean known = st.source != PodState.Source.NONE && st.model.code != 0;
                        if (modes[i] == Aap.MODE_ADAPTIVE && known && !st.model.has(Models.ADAPTIVE)) {
                            android.widget.Toast.makeText(MainActivity.this, st.model.name + " has no Adaptive mode.", android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        act(hub.setListeningMode(modes[i]));
                    });
            modes = new int[]{Aap.MODE_OFF, Aap.MODE_TRANSPARENCY, Aap.MODE_ADAPTIVE, Aap.MODE_ANC};
            nc.addView(noise);
            l.addView(nc);
            noiseFoot = Ui.footer(MainActivity.this, "");
            l.addView(noiseFoot);

            // ---- conversation + adaptive
            l.addView(Ui.header(MainActivity.this, "Audio"));
            LinearLayout au = Ui.card(MainActivity.this);
            Ui.Row car = Ui.toggleRow(MainActivity.this, "Conversational Awareness",
                    "Lowers media volume and reduces background noise when you start speaking to people.", false,
                    on -> act(hub.setConversationalAwareness(on)));
            ca = (Ui.Switch) car.accessory;
            caRow = car.view;
            Ui.add(au, car.view);
            adaptiveBox = Ui.vertical(MainActivity.this);
            adaptiveBox.setPadding(Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 10), Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 10));
            adaptiveBox.addView(Ui.text(MainActivity.this, "Adaptive Audio", 17, Ui.TEXT, false));
            TextView ad = Ui.text(MainActivity.this, "In Adaptive mode, choose how much outside sound comes through.", 13, Ui.SUB, false);
            adaptiveBox.addView(ad);
            adaptive = new Ui.Slider(MainActivity.this, 50, (v, done) -> { if (done) act(hub.setAdaptiveLevel(v)); });
            adaptiveBox.addView(adaptive);
            LinearLayout lab = new LinearLayout(MainActivity.this);
            TextView a1 = Ui.text(MainActivity.this, "More noise", 12, Ui.SUB, false), a2 = Ui.text(MainActivity.this, "Less noise", 12, Ui.SUB, false);
            lab.addView(a1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            lab.addView(a2);
            adaptiveBox.addView(lab);
            Ui.add(au, adaptiveBox);
            l.addView(au);

            // ---- press and hold
            l.addView(Ui.header(MainActivity.this, "Press and hold"));
            LinearLayout ph = Ui.card(MainActivity.this);
            hl = Ui.row(MainActivity.this, "Left", "", true, v -> push(new Hold(true), true));
            hr = Ui.row(MainActivity.this, "Right", "", true, v -> push(new Hold(false), true));
            Ui.add(ph, hl.view); Ui.add(ph, hr.view);
            l.addView(ph);

            l.addView(Ui.header(MainActivity.this, "Head gestures"));
            LinearLayout hg = Ui.card(MainActivity.this);
            gest = Ui.row(MainActivity.this, "Head Gestures", "", true, v -> push(new Gestures(), true));
            Ui.add(hg, gest.view);
            l.addView(hg);

            // ---- ear detection (works without the control channel)
            l.addView(Ui.header(MainActivity.this, "Ear detection"));
            LinearLayout ed = Ui.card(MainActivity.this);
            Ui.add(ed, Ui.toggleRow(MainActivity.this, "Automatic Ear Detection", "Pause media when you take a bud out.",
                    prefs.getBoolean("ear_detect", false), on -> prefs.edit().putBoolean("ear_detect", on).apply()).view);
            Ui.add(ed, Ui.toggleRow(MainActivity.this, "Resume when put back", null,
                    prefs.getBoolean("auto_resume", true), on -> prefs.edit().putBoolean("auto_resume", on).apply()).view);
            l.addView(ed);
            l.addView(Ui.footer(MainActivity.this, "Works without root, from the earbuds' Bluetooth broadcasts."));

            // ---- general
            l.addView(Ui.header(MainActivity.this, "General"));
            LinearLayout g = Ui.card(MainActivity.this);
            name = Ui.row(MainActivity.this, "Name", "", true, v -> push(new Rename(), true));
            Ui.add(g, name.view);
            l.addView(g);

            // ---- low battery
            l.addView(Ui.header(MainActivity.this, "Low battery"));
            LinearLayout lb = Ui.card(MainActivity.this);
            Ui.add(lb, Ui.toggleRow(MainActivity.this, "Warn when an earbud or the case is low",
                    "Once per charge, when the left or right earbud (while worn) or the case drops to the level below.",
                    prefs.getBoolean(LowBattery.PREF_ON, true), on -> prefs.edit().putBoolean(LowBattery.PREF_ON, on).apply()).view);
            LinearLayout lvls = new LinearLayout(MainActivity.this);
            int[] levels = {10, 20, 30};
            TextView[] lbs = new TextView[levels.length];
            for (int k = 0; k < levels.length; k++) {
                int pct = levels[k];
                TextView b = Ui.text(MainActivity.this, "Warn at " + pct + " %", 15, prefs.getInt(LowBattery.PREF_PCT, 20) == pct ? Ui.ACCENT : Ui.SUB, true);
                b.setPadding(Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 12), Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 12));
                b.setOnClickListener(v -> {
                    prefs.edit().putInt(LowBattery.PREF_PCT, pct).apply();
                    for (int j = 0; j < lbs.length; j++) lbs[j].setTextColor(levels[j] == pct ? Ui.ACCENT : Ui.SUB);
                });
                lbs[k] = b;
                lvls.addView(b);
            }
            Ui.add(lb, lvls);
            l.addView(lb);

            // ---- pop-up: everything it needs, in one place
            l.addView(Ui.header(MainActivity.this, "Case pop-up"));
            LinearLayout pu = Ui.card(MainActivity.this);
            Ui.add(pu, Ui.toggleRow(MainActivity.this, "Pop-up when case opens", null,
                    prefs.getBoolean("popup", true), on -> prefs.edit().putBoolean("popup", on).apply()).view);
            Ui.add(pu, Ui.toggleRow(MainActivity.this, "Fast pop-up", "Listens all the time while the screen is on, so the card appears about a second after you open the case. Uses a little more battery.",
                    prefs.getBoolean("fast_popup", true), on -> { prefs.edit().putBoolean("fast_popup", on).apply(); PodService.poke(MainActivity.this); }).view);
            boolean ov = Settings.canDrawOverlays(MainActivity.this);
            setupRow(pu, "Show over other apps", ov, "Needed for the card to appear while you use another app. Without it you get a notification.",
                    () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
            if (Build.VERSION.SDK_INT >= 34) {
                setupRow(pu, "Show on lock screen", Popup.canFullScreen(MainActivity.this), "Needed for the card to wake the screen and appear when the phone is locked. Allow \"full-screen notifications\".",
                        () -> { try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName()))); }
                                catch (Exception e) { openAppSettings(); } });
            }
            setupRow(pu, "Keep running in the background", noBatteryLimit(), "Phones like Samsung stop background apps to save battery, and then the pop-up stops working. Choose \"Allow\" (or \"Unrestricted\").",
                    () -> {
                        try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
                        catch (Exception e) { openAppSettings(); }
                    });
            Ui.Row own = Ui.row(MainActivity.this, "Knows your own earbuds", hub.irk() != null ? "Yes" : "Not yet", false, null);
            own.sub.setText(hub.irk() != null ? "An address match helps identify your earbuds. Other nearby devices are not a trusted source for controls."
                    : "Once the control channel connects, the earbuds give their key and the pop-up stops reacting to other people's cases. Until then it only shows for a case opened right next to the phone.");
            own.sub.setVisibility(View.VISIBLE);
            Ui.add(pu, own.view);
            Ui.Row test = Ui.row(MainActivity.this, "Test the pop-up", null, true, v -> {
                Toast.makeText(MainActivity.this, "Lock the phone or open another app: the card appears in 5 seconds.", Toast.LENGTH_LONG).show();
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> Popup.show(getApplicationContext(), hub.snapshot()), 5000);
            });
            test.title.setTextColor(Ui.ACCENT);
            Ui.add(pu, test.view);
            l.addView(pu);

            // ---- about
            l.addView(Ui.header(MainActivity.this, "About"));
            LinearLayout ab = Ui.card(MainActivity.this);
            Ui.add(ab, Ui.row(MainActivity.this, "What works on this phone", null, true, v -> push(new Features(), true)).view);
            simRow = Ui.row(MainActivity.this, "Simulator", "", true, v -> push(new SimScreen(), true));
            Ui.add(ab, simRow.view);
            model = Ui.row(MainActivity.this, "Model", "", false, null);
            fw = Ui.row(MainActivity.this, "Firmware", "", false, null);
            serial = Ui.row(MainActivity.this, "Serial number", "", false, null);
            signal = Ui.row(MainActivity.this, "Signal", "", false, null);
            Ui.add(ab, model.view); Ui.add(ab, fw.view); Ui.add(ab, serial.view); Ui.add(ab, signal.view);
            Ui.add(ab, Ui.row(MainActivity.this, "Credits and licence", null, true, v -> push(new Credits(), true)).view);
            l.addView(ab);
            l.addView(Ui.footer(MainActivity.this, "BudBridge " + BuildConfig.VERSION_NAME + " · works with AirPods and Beats. Not made by or affiliated with Apple."));
            return l;
        }

        @Override void update(PodState s) {
            boolean known = s.source != PodState.Source.NONE;
            boolean ch = hub.hasChannel();
            title.setText(known ? s.displayName() : "BudBridge");
            status.setText(!known ? "Looking for your earbuds · " + PodService.scanStatus
                    : s.source == PodState.Source.SIMULATED ? "Simulated earbuds"
                    : ch ? "Connected · full controls"
                    : s.address != null ? "Connected for audio · battery and ear detection"
                    : "Nearby · " + (s.lid == PodState.Lid.OPEN ? "case open" : "battery and ear detection"));
            pods.set(s);
            conn.value.setText(ch ? (hub.simulated ? "Simulated controls" : "Full controls") : known ? "Battery only" : "Not found");
            conn.value.setTextColor(ch ? Ui.GREEN : Ui.SUB);

            boolean anc = !known || s.model.has(Models.ANC) || ch;
            boolean adapt = s.model.has(Models.ADAPTIVE) || (ch && !known);
            Ui.enable(noise, ch && anc);
            int sel = -1;
            for (int i = 0; i < modes.length; i++) if (modes[i] == s.listeningMode) sel = i;
            noise.select(ch ? sel : -1);
            noiseFoot.setText(ch ? (!anc ? "This model has no noise control."
                    : hub.isPending(Aap.C_LISTENING_MODE) ? "Switching…"
                    : !s.isWorn() && !s.model.has(Models.SINGLE) ? "Put at least one earbud in your ear to change noise control, as on iPhone."
                    : "Press and hold a stem to switch modes on the earbuds too.")
                    : "Needs the control channel. Tap Connection above to see if this phone allows it.");
            Ui.enable(caRow, ch && (s.model.has(Models.CONVO) || !known));
            ca.set(s.caEnabled == 1);
            Ui.enable(adaptiveBox, ch && (adapt || s.listeningMode == Aap.MODE_ADAPTIVE));
            if (s.adaptiveLevel >= 0) adaptive.set(s.adaptiveLevel);
            hl.value.setText(holdName(s.holdLeft, ch)); hr.value.setText(holdName(s.holdRight, ch));
            gest.value.setText(prefs.getBoolean("head_gestures", false) ? "On" : "Off");
            name.value.setText(s.name != null ? s.name : known ? s.model.name : "—");
            model.value.setText(known ? s.model.name + (s.modelNumber != null ? " (" + s.modelNumber + ")" : "") : "—");
            fw.value.setText(s.firmware != null ? s.firmware : ch ? "…" : "Needs control channel");
            serial.value.setText(s.serial != null ? s.serial : ch ? "…" : "Needs control channel");
            signal.value.setText(known && s.rssi != 0 ? s.rssi + " dBm" : "—");
            simRow.value.setText(hub.simulated ? "On" : "Off");
        }
    }

    static String holdName(int v, boolean ch) {
        if (!ch) return "Needs control channel";
        if (v == Aap.HOLD_ASSISTANT) return "Assistant";
        if (v == Aap.HOLD_NOISE) return "Noise Control";
        return "—";
    }

    private void act(boolean sent) {
        if (!sent) android.widget.Toast.makeText(this, "Needs the control channel (see What works on this phone).", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    /** True when Android will not put BudBridge to sleep to save battery. */
    private boolean noBatteryLimit() {
        android.os.PowerManager pm = getSystemService(android.os.PowerManager.class);
        return pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    /** A row that shows On/Off and, when off, opens the setting that turns it on. */
    private void setupRow(LinearLayout card, String title, boolean on, String why, Runnable fix) {
        Ui.Row r = Ui.row(this, title, on ? "On" : "Turn on", !on, on ? null : v -> fix.run());
        if (!on) { r.value.setTextColor(Ui.ACCENT); r.sub.setText(why); r.sub.setVisibility(View.VISIBLE); }
        Ui.add(card, r.view);
    }

    private void askOrSettings(String[] miss) {
        boolean canAsk = false;
        for (String p : miss) if (shouldShowRequestPermissionRationale(p) || !prefs.getBoolean("asked_" + p, false)) canAsk = true;
        if (canAsk) {
            SharedPreferences.Editor e = prefs.edit();
            for (String p : miss) e.putBoolean("asked_" + p, true);
            e.apply();
            requestPermissions(miss, 1);
        } else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    // =================================================================== Press and hold

    final class Hold extends Screen {
        final boolean left;
        Ui.Row noiseRow, asstRow;
        Ui.Row[] cyc = new Ui.Row[4];
        final int[] bits = {Aap.CYCLE_OFF, Aap.CYCLE_TRANSPARENCY, Aap.CYCLE_ADAPTIVE, Aap.CYCLE_ANC};
        LinearLayout cycleCard;

        Hold(boolean left) { this.left = left; }

        @Override View build() {
            LinearLayout l = page(left ? "Left" : "Right", true);
            l.addView(Ui.header(MainActivity.this, "Press and hold " + (left ? "left" : "right") + " bud"));
            LinearLayout c = Ui.card(MainActivity.this);
            noiseRow = Ui.row(MainActivity.this, "Noise Control", "", false, v -> act(hub.setHold(left, Aap.HOLD_NOISE)));
            asstRow = Ui.row(MainActivity.this, "Voice assistant", "", false, v -> act(hub.setHold(left, Aap.HOLD_ASSISTANT)));
            Ui.add(c, noiseRow.view); Ui.add(c, asstRow.view);
            l.addView(c);
            l.addView(Ui.footer(MainActivity.this, "Voice assistant needs recent earbud firmware."));
            l.addView(Ui.header(MainActivity.this, "Noise control cycles between"));
            cycleCard = Ui.card(MainActivity.this);
            String[] names = {"Off", "Transparency", "Adaptive", "Noise Cancellation"};
            for (int i = 0; i < 4; i++) {
                final int bit = bits[i];
                cyc[i] = Ui.row(MainActivity.this, names[i], "", false, v -> {
                    int m = hub.snapshot().cycleMask;
                    if (m < 0) m = Aap.CYCLE_ANC | Aap.CYCLE_TRANSPARENCY;
                    int n = m ^ bit;
                    if (Integer.bitCount(n) < 2) { android.widget.Toast.makeText(MainActivity.this, "Pick at least two.", android.widget.Toast.LENGTH_SHORT).show(); return; }
                    act(hub.setCycle(n));
                });
                Ui.add(cycleCard, cyc[i].view);
            }
            l.addView(cycleCard);
            l.addView(Ui.footer(MainActivity.this, "The earbuds forget these settings when they connect to an Apple device, so BudBridge sends them again every time they connect to this phone."));
            return l;
        }

        @Override void update(PodState s) {
            boolean ch = hub.hasChannel();
            int v = left ? s.holdLeft : s.holdRight;
            check(noiseRow, v == Aap.HOLD_NOISE);
            check(asstRow, v == Aap.HOLD_ASSISTANT);
            int m = s.cycleMask;
            for (int i = 0; i < 4; i++) check(cyc[i], m > 0 && (m & bits[i]) != 0);
            Ui.enable(noiseRow.view, ch); Ui.enable(asstRow.view, ch);
            Ui.enable(cycleCard, ch && v != Aap.HOLD_ASSISTANT);
        }
    }

    private static void check(Ui.Row r, boolean on) {
        r.value.setText(on ? "✓" : "");
        r.value.setTextColor(Ui.ACCENT);
        r.value.setTextSize(19);
    }

    // =================================================================== Head gestures

    final class Gestures extends Screen {
        TextView live;
        Ui.Switch sw;
        TextView testBtn;
        final Runnable tick = new Runnable() {
            @Override public void run() {
                Reactions r = hub.reactions();
                if (live != null) live.setText(r.isTracking()
                        ? String.format(java.util.Locale.US, "Up/down %+.0f°   Left/right %+.0f°   %s", r.livePitch, r.liveYaw, r.lastGesture)
                        : (r.lastGesture.isEmpty() ? "Not tracking" : "Last gesture: " + r.lastGesture));
                if (stack.peek() == Gestures.this) stage.postDelayed(this, 150);
            }
        };

        @Override View build() {
            LinearLayout l = page("Head Gestures", true);
            l.addView(Ui.header(MainActivity.this, "Calls"));
            LinearLayout c = Ui.card(MainActivity.this);
            Ui.Row r = Ui.toggleRow(MainActivity.this, "Head Gestures", "Nod to answer a call, shake your head to decline.",
                    prefs.getBoolean("head_gestures", false), on -> {
                        prefs.edit().putBoolean("head_gestures", on).apply();
                        if (on && !Perms.hasPhone(MainActivity.this)) requestPermissions(Perms.phone(), 2);
                    });
            sw = (Ui.Switch) r.accessory;
            Ui.add(c, r.view);
            Ui.add(c, Ui.row(MainActivity.this, "Nod", "Answer", false, null).view);
            Ui.add(c, Ui.row(MainActivity.this, "Shake", "Decline", false, null).view);
            l.addView(c);
            l.addView(Ui.footer(MainActivity.this, "Uses the earbuds' motion sensors over the control channel, and the Phone permission to answer or end the call."));
            l.addView(Ui.header(MainActivity.this, "Try it"));
            LinearLayout t = Ui.card(MainActivity.this);
            live = Ui.text(MainActivity.this, "", 15, Ui.TEXT, false);
            live.setPadding(Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 14));
            t.addView(live);
            Ui.Row b = Ui.row(MainActivity.this, "Start test", null, false, v -> {
                Reactions re = hub.reactions();
                if (re.isTracking()) re.stopTracking();
                else if (hub.hasChannel()) { prefs.edit().putBoolean("tracking_test", true).apply(); re.startTracking("test"); }
                else act(false);
            });
            b.title.setTextColor(Ui.ACCENT);
            testBtn = b.title;
            Ui.add(t, b.view);
            l.addView(t);
            stage.removeCallbacks(tick);
            stage.post(tick);
            return l;
        }

        @Override void update(PodState s) {
            Ui.enable(sw, hub.hasChannel() || prefs.getBoolean("head_gestures", false));
            testBtn.setText(hub.reactions().isTracking() ? "Stop test" : "Start test");
        }
    }

    // =================================================================== Rename

    final class Rename extends Screen {
        EditText field;
        @Override View build() {
            LinearLayout l = page("Name", true);
            Ui.addSpace(l, 20);
            LinearLayout c = Ui.card(MainActivity.this);
            field = new EditText(MainActivity.this);
            PodState cur = hub.snapshot();
            field.setText(cur.source != PodState.Source.NONE ? cur.displayName() : "");
            field.setTextColor(Ui.TEXT);
            field.setHintTextColor(Ui.SUB);
            field.setHint("Name");
            field.setSingleLine(true);
            field.setBackground(null);
            field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
            field.setPadding(Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 14));
            c.addView(field);
            l.addView(c);
            l.addView(Ui.footer(MainActivity.this, "Android may keep showing the old name until you forget and pair the earbuds again."));
            Ui.addSpace(l, 18);
            LinearLayout bc = Ui.card(MainActivity.this);
            Ui.Row save = Ui.row(MainActivity.this, "Save", null, false, v -> {
                String n = field.getText().toString().trim();
                if (n.isEmpty()) return;
                if (hub.rename(n)) pop(true); else act(false);
            });
            save.title.setTextColor(Ui.ACCENT);
            save.title.setGravity(Gravity.CENTER);
            Ui.add(bc, save.view);
            l.addView(bc);
            return l;
        }
    }

    // =================================================================== Features

    final class Features extends Screen {
        LinearLayout list;
        String shown;
        Ui.Row last;
        @Override View build() {
            LinearLayout l = page("What works on this phone", true);
            l.addView(Ui.header(MainActivity.this, "This phone"));
            LinearLayout c = Ui.card(MainActivity.this);
            Ui.add(c, Ui.row(MainActivity.this, "Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")", false, null).view);
            Ui.add(c, Ui.row(MainActivity.this, "Maker", Build.MANUFACTURER, false, null).view);
            Ui.Row pred = Ui.row(MainActivity.this, "Control channel", "", false, null);
            pred.value.setText(predictLabel());
            pred.sub.setText(predictText());
            pred.sub.setVisibility(View.VISIBLE);
            Ui.add(c, pred.view);
            String[] acc;
            try { acc = AapLink.socketAccess(android.bluetooth.BluetoothAdapter.getDefaultAdapter()); }
            catch (Throwable t) { acc = new String[]{"Unknown", t.getClass().getSimpleName()}; }
            Ui.Row access = Ui.row(MainActivity.this, "Socket access", acc[0], false, null);
            access.sub.setText(acc[1]);
            access.sub.setVisibility(View.VISIBLE);
            Ui.add(c, access.view);
            android.util.Log.i("BudBridge.AAP", "socket access: " + acc[0] + " – " + acc[1]);
            last = Ui.row(MainActivity.this, "Last attempt", "", false, null);
            last.sub.setVisibility(View.VISIBLE);
            Ui.add(c, last.view);
            Ui.Row retry = Ui.row(MainActivity.this, "Try control channel again", null, false, v -> {
                PodService.poke(MainActivity.this);
                PodService.retry();
                android.widget.Toast.makeText(MainActivity.this, "Trying… connect your earbuds first.", android.widget.Toast.LENGTH_SHORT).show();
            });
            retry.title.setTextColor(Ui.ACCENT);
            Ui.add(c, retry.view);
            l.addView(c);
            l.addView(Ui.footer(MainActivity.this, "Nearby readings do not require root, but some Android builds filter the broadcasts. Control-channel availability varies by phone and firmware."));

            l.addView(Ui.header(MainActivity.this, "Features"));
            list = Ui.card(MainActivity.this);
            l.addView(list);
            l.addView(Ui.footer(MainActivity.this, "Supported broadcasts typically show 10-point steps; the control channel may report individual percentage points. Both are device estimates."));
            return l;
        }

        @Override void update(PodState s) {
            boolean ch = hub.hasChannel();
            String lr = prefs.getString("last_aap_result", null);
            String st = hub.channelStatus == null ? "" : hub.channelStatus;
            last.value.setText(ch ? (hub.simulated ? "Simulated" : "Working") : st.startsWith("Trying") ? "Trying…"
                    : lr == null ? "Not tried yet" : lr.startsWith("OK") ? "Worked" : "Failed");
            last.sub.setText(lr != null && !lr.startsWith("OK") && !st.contains(lr) ? (st.isEmpty() ? lr : st + "\n" + lr) : st);
            String key = ch + "/" + hub.simulated;
            if (key.equals(shown)) return;
            shown = key;
            list.removeAllViews();
            for (String[] f : FEATURES) {
                Ui.Row r = Ui.row(MainActivity.this, f[0], null, false, null);
                r.sub.setText(f[2]);
                r.sub.setVisibility(View.VISIBLE);
                r.value.setVisibility(View.GONE);
                TextView chip;
                switch (f[1]) {
                    case "ok": chip = Ui.chip(MainActivity.this, "No root", Ui.GREEN); break;
                    case "aap": chip = ch ? (hub.simulated ? Ui.chip(MainActivity.this, "Simulated", Ui.ACCENT) : Ui.chip(MainActivity.this, "Working", Ui.GREEN))
                            : Ui.chip(MainActivity.this, "Control channel", Ui.ORANGE); break;
                    case "root": chip = Ui.chip(MainActivity.this, "Needs root", Ui.RED); break;
                    default: chip = Ui.chip(MainActivity.this, "Not possible", Ui.SUB); break;
                }
                r.view.addView(chip);
                Ui.add(list, r.view);
            }
        }
    }

    /** {name, status, note}. status: ok = no root on any phone; aap = needs the control channel. */
    static final String[][] FEATURES = {
            {"Battery: left, right, case", "ok", "With charging state. 10 % steps without the control channel."},
            {"Case-open pop-up", "ok", "From the case's broadcast."},
            {"Ear detection, auto pause/play", "ok", "About a second slower than on iPhone."},
            {"Model detection", "ok", ""},
            {"Exact battery (1 %)", "aap", ""},
            {"Noise control (Off, Transparency, Adaptive, ANC)", "aap", ""},
            {"Conversational Awareness", "aap", "BudBridge lowers the volume when the earbuds report you are speaking."},
            {"Adaptive Audio level", "aap", ""},
            {"Press and hold, left and right", "aap", "Noise control cycle or voice assistant."},
            {"Head gestures for calls", "aap", "Also needs the Phone permission."},
            {"Rename", "aap", "Android may show the new name only after pairing again."},
            {"Firmware and serial number", "aap", ""},
            {"Battery in Android's own Bluetooth settings", "root", "Needs BudBridge installed as a system app."},
            {"Hearing aid, transparency tuning, loud sound reduction", "root", "Need Apple's vendor ID spoofed in the Bluetooth stack."},
            {"Head-tracked spatial audio", "no", "Android's audio system doesn't take head tracking from the earbuds."},
            {"Find My, play sound from the case", "no", "Tied to Apple's network and iCloud."},
            {"Automatic switching between Apple devices", "no", "Tied to iCloud."},
            {"Firmware updates", "no", "Only Apple devices can update the earbuds."},
    };

    static String predictLabel() {
        int v = Build.VERSION.SDK_INT;
        String m = Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT);
        if (v >= 37) return "Should work";
        if (v == 36 && m.equals("google") && Build.ID.startsWith("CP1A")) return "Should work";
        if (v >= 36 && (m.equals("oneplus") || m.equals("oppo") || m.equals("realme"))) return "Should work";
        return "Unlikely without root";
    }

    static String predictText() {
        int v = Build.VERSION.SDK_INT;
        if (v >= 37) return "Android 17 includes Google's fix for the Bluetooth bug that blocks it.";
        if (predictLabel().startsWith("Should")) return "This Android 16 build is reported to include the fix (per the LibrePods project).";
        return "Most phones before Android 17 have a Bluetooth bug (Google issue 371713238) that stops this channel. BudBridge still tries each time the earbuds connect.";
    }

    // =================================================================== Simulator

    final class SimScreen extends Screen {
        TextView logView;
        Ui.Switch full, onSw;
        final Runnable tick = new Runnable() {
            @Override public void run() {
                if (logView != null) {
                    StringBuilder b = new StringBuilder();
                    synchronized (hub.reactions().log) { for (String s : hub.reactions().log) b.append(s).append('\n'); }
                    logView.setText(b.length() == 0 ? "Nothing yet" : b.toString().trim());
                }
                if (stack.peek() == SimScreen.this) stage.postDelayed(this, 400);
            }
        };

        @Override View build() {
            LinearLayout l = page("Simulator", true);
            l.addView(Ui.footer(MainActivity.this, "For testing without real earbuds (for example on an emulator). It feeds the same byte formats the earbuds send, through the same parser and screens. Real earbuds are ignored while it is on."));
            LinearLayout c = Ui.card(MainActivity.this);
            Ui.Row on = Ui.toggleRow(MainActivity.this, "Simulated earbuds", null, hub.simulated, v -> {
                if (v) sim.start(full.isOn()); else sim.stop();
                PodService.poke(MainActivity.this);
            });
            onSw = (Ui.Switch) on.accessory;
            Ui.add(c, on.view);
            Ui.Row fr = Ui.toggleRow(MainActivity.this, "With control channel", "Off = how a phone without root behaves.", sim.withChannel, v -> {
                if (hub.simulated) sim.start(v);
            });
            full = (Ui.Switch) fr.accessory;
            Ui.add(c, fr.view);
            l.addView(c);

            l.addView(Ui.header(MainActivity.this, "Actions"));
            LinearLayout a = Ui.card(MainActivity.this);
            addAct(a, "Run 14-second demo", sim::demo);
            addAct(a, "Play or stop a test sound", () -> { if (TestPlayer.isOn()) TestPlayer.stop(); else TestPlayer.start(MainActivity.this); });
            addAct(a, "Replay recorded sample frames", sim::replaySamples);
            addAct(a, "Open case", sim::openCase);
            addAct(a, "Close case", sim::closeCase);
            addAct(a, "Take out and wear", sim::wear);
            addAct(a, "Remove left bud", sim::removeLeft);
            addAct(a, "Remove right bud", sim::removeRight);
            addAct(a, "Put buds back in ears", sim::putBack);
            addAct(a, "Put buds in case", sim::intoCase);
            addAct(a, "Plug case into charger", sim::chargeCase);
            addAct(a, "Use 10 % battery", sim::drain);
            addAct(a, "Start speaking", () -> sim.speak(true));
            addAct(a, "Stop speaking", () -> sim.speak(false));
            addAct(a, "Nod", sim::nod);
            addAct(a, "Shake head", sim::shake);
            addAct(a, "Earbuds ignore the next 2 settings", () -> sim.refuse = 2);
            l.addView(a);

            l.addView(Ui.header(MainActivity.this, "What happened"));
            LinearLayout lg = Ui.card(MainActivity.this);
            logView = Ui.text(MainActivity.this, "", 13, Ui.TEXT, false);
            logView.setTypeface(android.graphics.Typeface.MONOSPACE);
            logView.setPadding(Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 12), Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 12));
            lg.addView(logView);
            l.addView(lg);
            stage.removeCallbacks(tick);
            stage.post(tick);
            return l;
        }

        private void addAct(LinearLayout card, String label, Runnable r) {
            Ui.Row row = Ui.row(MainActivity.this, label, null, false, v -> {
                if (!hub.simulated) { sim.start(full.isOn()); onSw.set(true); PodService.poke(MainActivity.this); }
                r.run();
            });
            row.title.setTextColor(Ui.ACCENT);
            Ui.add(card, row.view);
        }

        @Override void update(PodState s) { onSw.set(hub.simulated); }
    }

    // =================================================================== Credits

    final class Credits extends Screen {
        @Override View build() {
            LinearLayout l = page("Credits and licence", true);
            l.addView(Ui.header(MainActivity.this, "Thanks"));
            LinearLayout c = Ui.card(MainActivity.this);
            TextView t = Ui.text(MainActivity.this,
                    "BudBridge's code is its own, written for this app. It is based on public protocol research by:\n\n"
                            + "• LibrePods (GPL-3.0) – the AAP control-channel packet formats, the Android Bluetooth notes and the list of phones where the channel works without root. github.com/librepods-org/librepods\n\n"
                            + "• CAPod (GPL-3.0) and OpenPods – the layout of the BLE battery broadcast.\n\n"
                            + "• tyalie's AAP protocol definition.\n\n"
                            + "• HiddenApiBypass by LSPosed, used under the Apache License 2.0 (apache.org/licenses/LICENSE-2.0) – lets the app open the Bluetooth socket Android hides from apps. github.com/LSPosed/AndroidHiddenApiBypass\n\n"
                            + "AirPods and Beats are trademarks of Apple Inc. BudBridge is not made by, endorsed by or affiliated with Apple. It has no ads, no account and sends nothing to the internet.",
                    15, Ui.TEXT, false);
            t.setLineSpacing(0, 1.15f);
            t.setPadding(Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 16), Ui.dp(MainActivity.this, 14));
            c.addView(t);
            l.addView(c);
            return l;
        }
    }
}
