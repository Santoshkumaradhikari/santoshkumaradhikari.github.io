package np.com.santoshkumaradhikari.browser.gecko;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.PictureInPictureParams;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.Configuration;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Rational;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.browser.customtabs.CustomTabsIntent;

import org.json.JSONArray;
import org.json.JSONObject;
import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.ContentBlocking;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.MediaSession;
import org.mozilla.geckoview.PictureInPictureController;
import org.mozilla.geckoview.StorageController;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.GeckoWebExecutor;
import org.mozilla.geckoview.WebRequest;
import org.mozilla.geckoview.WebRequestError;
import org.mozilla.geckoview.WebResponse;

import android.speech.tts.TextToSpeech;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;

/**
 * GeckoView preview of Nepal Browser. Browser chrome, menu, tabs, Shields sheet, settings, new-tab page,
 * suggestions, long-press menu and find bar are the same local page as the WebView release
 * (assets/ui/panel.html, adapted by tools/make-panel.py) so the two editions look the same.
 * Web pages render in Mozilla GeckoView. A built-in web extension (assets/nbext) gives the release's Shields engine,
 * media.js video tools, reader, listen and offline saving the same reach into pages that WebView gives them.
 */
public final class GeckoBrowserActivity extends Activity {
    private final DownloadBanner downloadBanner = new DownloadBanner(this,
            this::canShowDownloadBanner);
    private boolean canShowDownloadBanner() { return cur != null && !cur.priv && !fullscreen && immersivePage == null; }
    static final String VERSION = BuildConfig.VERSION_NAME;
    static volatile GeckoBrowserActivity inst;   // for the media notification's buttons (MediaService)
    private static final String PANEL = "file:///android_asset/ui/panel.html";
    private static final String EXT_ID = "page-tools@nepal-browser.santoshkumaradhikari.com.np";
    private static final String EXT_URL = "resource://android/assets/nbext/";
    /** YouTube's own mobile sign-in address; "passive" skips the form when you are already signed in. */
    static final String YOUTUBE_SIGN_IN = "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue="
            + Uri.encode("https://www.youtube.com/signin?action_handle_signin=true&app=m&hl=en&next=" + Uri.encode("https://m.youtube.com/feed/library"));
    private static final int REQ_PERMS = 721, REQ_VOICE = 722, REQ_FILE = 723, REQ_PLAYER = 43, REQ_STORAGE = 724;
    static final float[] SPEEDS = {1f, 1.25f, 1.5f, 2f, 0.5f, 0.75f};
    static final String[] NO_DOWNLOAD = {"youtube.com", "youtu.be", "youtube-nocookie.com", "googlevideo.com", "netflix.com", "primevideo.com",
            "amazon.com", "hotstar.com", "disneyplus.com", "jiocinema.com", "jiohotstar.com", "sonyliv.com", "zee5.com", "spotify.com",
            "tv.apple.com", "hulu.com", "max.com", "hbomax.com", "facebook.com", "fb.watch", "instagram.com", "tiktok.com", "twitter.com",
            "x.com", "twitch.tv", "kick.com", "dailymotion.com", "vimeo.com", "soundcloud.com",
            // the same services' video servers, which also serve their players embedded in other sites
            "vimeocdn.com", "fbcdn.net", "cdninstagram.com", "tiktokcdn.com", "tiktokcdn-us.com", "tiktokv.com", "ibytedtos.com",
            "twimg.com", "dmcdn.net", "dmxleo.com", "ttvnw.net", "jtvnw.net", "nflxvideo.net", "nflximg.net", "sndcdn.com",
            "scdn.co", "spotifycdn.com", "aiv-cdn.net", "media-amazon.com", "hotstarext.com"};
    static final String[] FIT = {"fit", "width", "height", "crop", "stretch", "zoom", "zoom2"};
    static final String[] FIT_NAME = {"Fit", "Width", "Height", "Crop", "Stretch", "Zoom 125%", "Zoom 150%"};
    static final String[] FIT_TIP = {"Fit: the whole picture, with black bars", "Fit width, preserve proportions", "Fit height, preserve proportions", "Crop: fills the screen, edges are cut",
            "Stretch: fills the screen, the picture is stretched", "Zoom 125%", "Zoom 150%"};
    static final String[] BROWSER_NAMES = {"Chrome", "Brave", "Firefox", "Edge", "Samsung Internet", "Opera", "Chrome Beta"};
    private static final String CHROME = "com.android.chrome";
    static final String[] BROWSERS = {CHROME, "com.brave.browser", "org.mozilla.firefox", "com.microsoft.emmx",
            "com.sec.android.app.sbrowser", "com.opera.browser", "com.chrome.beta"};
    static final String PIP_ACTION = "np.com.santoshkumaradhikari.browser.gecko.PIP_BUTTON";

    /** A video the page loaded: its address, type, size in bytes (-1 if unknown) and whether it is an HLS playlist. */
    static final class Found {
        final String url, mime; final long size; final boolean hls;
        Found(String url, String mime, long size, boolean hls) { this.url = url; this.mime = mime; this.size = size; this.hls = hls; }
    }

    /** One browser tab: a Gecko session plus the state the shared panel reads (same fields as the release's Tab). */
    private final AtomicLong studioKeys = new AtomicLong();
    private final java.util.LinkedHashMap<Long, String> studioPreviews = new java.util.LinkedHashMap<>();
    private static final int STUDIO_PREVIEW_LIMIT = 16;
    private boolean studioCaptureBusy;
    private long studioPreviewEpoch;
    private String[] studioUndoEntry;
    private long studioUndoUntil;
    private static final long STUDIO_INACTIVE_MS = 30 * 60_000L;
    private static final long STUDIO_UNDO_MS = 8_000L;

    private boolean studioUndoAvailable() {
        return studioUndoEntry != null && android.os.SystemClock.elapsedRealtime() < studioUndoUntil
                && closed.contains(studioUndoEntry);
    }

    private void refreshChromeVisibility() {
        letterbox();
        bar.setVisibility(fullscreen || immersivePage != null || inPip || "tabs".equals(panelMode)
                ? View.GONE : View.VISIBLE);
    }

    final class Tab {
        final long studioKey = studioKeys.incrementAndGet();
        long studioDocument;
        long studioUsed;
        final long born = android.os.SystemClock.elapsedRealtime();
        long lastUse() { return Math.max(born, studioUsed); }     // a page opened in the background counts from then
        String studioGroup = ""; // Regular tabs only; no new disk retention.
        boolean studioPageLoaded;
        GeckoSession session;
        GeckoView view;
        String title = "New tab", url = "", host, pending;
        String lastPageUrl = "", lastPageTitle = "";
        String attachmentUrl;
        boolean restoringTab;
        GeckoSession.SessionState state;  // Gecko's own record of this page: back list, scroll place, forms. Memory only.
        boolean home = true, priv, canBack, canFwd, desktop, scriptsOff, attached, mediaActive, playing, extraCookieBlock, errorPage;
        final AtomicLong blocked = new AtomicLong();
        final java.util.concurrent.atomic.AtomicInteger trackerHits = new java.util.concurrent.atomic.AtomicInteger();
        // From the page tools extension: the port to this tab's page, the page's id, and the extension's tab number.
        WebExtension.Port port;
        String doc = "";
        int extTab = -1;
        boolean pageReady;
        long lastRecoveryAt = -1;
        boolean recoveryPending;
        // Engine-owned child sessions must not be opened by the application's tab selection.
        boolean engineOpening, closing;
        volatile String pausedHost;
        volatile long pauseUntil;
        String sponsorId;
        int sponsorGeneration;
        String offlineFile;              // showing a page saved for offline reading
        String upgradedFrom;             // HTTPS first: the http address this https load replaced
        String loading;                  // the page that started last (about:blank included)
        boolean detectedVideo;
        String torWaiting;               // an address that waits until Tor protection is confirmed
        String httpAllowed;              // HTTPS first: the site (host) you chose to open over plain HTTP
        GeckoSession.ProgressDelegate.SecurityInformation security;   // of the page now shown
        MediaSession gmedia;             // Gecko's own media controls for this tab (used when the page script is off)
        // Video files and HLS streams this page loaded (from the page tools extension), newest last; cleared on a new page.
        final java.util.LinkedHashMap<String, Found> found = new java.util.LinkedHashMap<>();
        // Every video, music file, HLS and DASH stream this page loaded, newest last, for the Cast button.
        final java.util.LinkedHashMap<String, Found> castSeen = new java.util.LinkedHashMap<>();
        boolean paused() {
            return host != null && host.equals(pausedHost) && android.os.SystemClock.elapsedRealtime() < pauseUntil;
        }
        // Never retain full addresses, query strings, or private activity (same as the release).
        private final java.util.ArrayDeque<String> recent = new java.util.ArrayDeque<>();
        synchronized void record(String name, int reason) {
            if (priv || name == null || reason <= 0 || reason >= Shields.reasons.length || name.length() > 253) return;
            String item = Shields.reasons[reason] + " · " + name;
            recent.remove(item);
            recent.addFirst(item);
            if (recent.size() > 20) recent.removeLast();
        }
        synchronized void recordGecko(String item) {
            if (priv || item == null) return;
            recent.remove(item);
            recent.addFirst(item);
            if (recent.size() > 20) recent.removeLast();
        }
        synchronized void resetReport() { recent.clear(); blocked.set(0); trackerHits.set(0); }
        synchronized String report() {
            if (priv) return "Host logging is off in private tabs.";
            return android.text.TextUtils.join("\n", recent);
        }
    }

    private static GeckoRuntime sharedRuntime;
    private static PrivacyEngineOptions enginePrivacy;
    private static final HardwarePrivacy hardwarePrivacy = new HardwarePrivacy();
    private static final EngineGuard referrerGuard = EngineGuard.referrer(), speculationGuard = EngineGuard.speculation(), hardenedGuard = EngineGuard.hardened();
    private static String dnsLogged = "";
    private static int identity;     // "New identity" counts up: other Tor routes and other per-site randomisation from then on
    private GeckoRuntime runtime;
    final List<Tab> tabs = new ArrayList<>();
    private final List<PendingWindow> pendingWindows = new ArrayList<>();
    // Separate bounded handoff callbacks: after onDestroy they only release sessions.
    private final Handler windowHandoffUi = new Handler(Looper.getMainLooper());
    private static final int MAX_PENDING_WINDOWS = 8;

    private final class PendingWindow {
        final Tab opener, child;
        final WindowHandoff handoff;
        PendingWindow(Tab opener, Tab child) {
            this.opener = opener;
            this.child = child;
            handoff = new WindowHandoff(android.os.SystemClock.elapsedRealtime());
        }
    }
    private Tab cur;
    private final List<String[]> closed = new ArrayList<>();

    private LinearLayout main, bar;
    private EditText url;
    private TextView tabsBtn, count;
    private View shieldBtn, pipBtn, menuBtn;
    private ProgressBar progress;
    private FrameLayout content;

    private WebView panel;
    private String panelMode = "", pendingMode;
    private boolean panelReady;
    private boolean suppressSuggest;

    private SharedPreferences prefs;
    private int level;
    private long statBlocked, statPopups, statHttps, statParams;
    private String todayText = "";
    private final Handler ui = new Handler(Looper.getMainLooper());

    private String ctxLink, ctxImage;
    private boolean inPip, fullscreen, immersiveApplied;
    private Tab immersivePage;
    private TextView exitPageFullscreen;
    private int priorSystemUi;
    private GeckoSession.PermissionDelegate.Callback androidPermissionCallback;
    private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> fileResult;
    private GeckoSession.PromptDelegate.FilePrompt filePrompt;

    // Page tools extension
    private WebExtension ext;
    private UserAddons userAddons;
    private WebExtension.Port bgPort;
    private final java.util.Map<Integer, Tab> extTabs = new java.util.HashMap<>();
    private final java.util.Map<Integer, List<int[]>> earlyBlocks = new java.util.HashMap<>();
    private final java.util.Map<String, java.util.function.Consumer<Object>> waiting = new java.util.HashMap<>();
    private final java.util.Map<String, WebExtension.Port> waitingPort = new java.util.HashMap<>();
    private final java.security.SecureRandom callSalt = new java.security.SecureRandom();
    private long nextCall = 1;
    final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ExecutorService segmentWorker = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ExecutorService shieldsWorker = java.util.concurrent.Executors.newFixedThreadPool(2);
    StyleExtensions extensions;
    private GeckoUpdate updates;

    // Media on the page (reported by the release's media.js), as in the release
    private Tab mediaTab;
    private boolean mediaPlaying, mediaVideo, mediaDownloadable, adMasked;
    private int mediaW = 16, mediaH = 9;
    private float speed = 1f, videoZoom = 1f;
    private String videoFit = "fit";
    boolean openingCast, nativeOpen;
    private boolean visibleNow, askedNotif, askedBattery, safeStart, exiting;
    private AlertDialog sharedTextDialog;
    private AlertDialog exitCleanupDialog;
    private TextToSpeech tts;
    private boolean ttsReady;
    private String pendingSpeech;
    private android.content.BroadcastReceiver pipRx;

    // Full-screen video tools (speed, PiP, cast, player, save, restore, size; brightness and volume swipes; pinch)
    private TouchFrame stage;
    private View toolsOverlay;
    private LinearLayout fullBar;
    private TextView fitBtn, speedBtn, dlFullBtn, gestureTip, dlFab;
    private int previousOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private Tab fullTab;
    private boolean restoreFullscreenOrientationInPip;
    private int fullscreenCutoutMode;
    private boolean siteFullscreen;

    // ================= lifecycle =================

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        inst = this;
        CrashLog.install(getApplicationContext());
        safeStart = CrashLog.starting(this);      // the last start did not finish: skip optional start-up work
        prefs = Shields.prefs(this);
        migratePrefs();
        migrateVideoFit();
        // Persist the existing Strict default without blocking input.
        if (!prefs.contains("strict_privacy")) prefs.edit().putBoolean("strict_privacy", true).apply();
        Shields.bootstrap(this);
        if (BuildConfig.LAB && !prefs.getBoolean("lab_init", false))
            prefs.edit().putBoolean("lab_init", true).putInt("level", Shields.MAXIMUM).putBoolean("fp_farble_strict", true).apply();
        level = Shields.level(this);
        NepalSync.pendingApplied = () -> ui(() -> { level = Shields.level(this); applyRuntime(); pushConfig(); notifyPanel(); });
        videoFit = prefs.getString(VideoFitPrefs.MODE, "fit");
        videoZoom = VideoSize.factor(videoFit);
        statBlocked = prefs.getLong("stat_blocked", 0); statPopups = prefs.getLong("stat_popups", 0);
        statHttps = prefs.getLong("stat_https", 0); statParams = prefs.getLong("stat_params", 0);
        extensions = new StyleExtensions(this);
        updates = new GeckoUpdate();
        try { Shields.manual = Shields.parseManual(prefs.getString("manual_hosts", "")); } catch (Exception ignored) { }
        // One engine per app process: Android can recreate this screen (for example when the menu's WebView adds
        // its resources), and GeckoView refuses a second runtime.
        if (sharedRuntime == null) sharedRuntime = GeckoRuntime.create(getApplicationContext(), new GeckoRuntimeSettings.Builder()
                .contentBlocking(new ContentBlocking.Settings.Builder().build())
                .automaticFontSizeAdjustment(false)
                .globalPrivacyControlEnabled(on("gpc", true))
                .consoleOutput(false)
                .build());
        runtime = sharedRuntime;
        if (enginePrivacy == null) enginePrivacy = new PrivacyEngineOptions(runtime.getSettings());
        userAddons = new UserAddons(this, runtime.getWebExtensionController(), () -> on("tor_private", false), address -> { if (cur != null && !cur.priv && !inPip && !on("tor_private", false)) newTab(address, false); });
        applyRuntime();
        buildChrome();
        // Web links and restored ordinary pages already have Gecko content.
        // Construct the local platform WebView only when its UI is requested.
        // A new home tab still creates it immediately through showPanel().
        refreshToday();
        installExtension();
        try { registerPipButtons(); } catch (Throwable e) { problem("floating-video buttons", e); }
        // A recreated screen (state != null) has already opened its launch link.
        Intent incoming = getIntent();
        boolean isShare = incoming != null && Intent.ACTION_SEND.equals(incoming.getAction());
        if (isShare) setIntent(new Intent(Intent.ACTION_MAIN)); // Never leave shared input on the Activity intent.
        String launch = state != null || incoming == null || !Intent.ACTION_VIEW.equals(incoming.getAction()) ? null : webLink(incoming.getDataString());
        // Rebuilt before that link had begun to load: open it now, unless the kept tabs already have it.
        if (state != null) launch = webLink(state.getString("nb_launch"));
        boolean kept = restoreSession(launch != null);
        if (state != null && launch != null) for (Tab t : tabs) if (launch.equals(t.url)) { select(t); launch = null; break; }
        launchLink = launch;
        if (!kept || launch != null) newOwnTab(launch);
        offerCrashReport();
        if (state == null && isShare) confirmSharedText(incoming);
        pruneHistory();
        ui.postDelayed(() -> { if (!isDestroyed()) forgetClosedSites(); }, 4000);
        new Thread(() -> {
            try {
                Shields.load(this);
                NepalShield.ensure(this, Shields.level(this), on("adblock_only", false) && Shields.level(this) > 0, lowMemoryPhone());
                refreshLists(0);
            } catch (Throwable e) { problem("loading block lists", e); }
            ui(() -> { pushConfig(); notifyPanel(); });
        }, "shields").start();
        ui.postDelayed(() -> CrashLog.started(this), 2000);
    }

    private static final long[] LIST_WAITS = {60000, 5 * 60000, 20 * 60000};
    /**
     * Maximum level: keeps the block lists fresh (once a week, only on Wi-Fi or other unmetered internet). The app can start
     * before the connection is there, so lists that did not come are asked for again while it is open. Not on the screen's thread.
     */
    private void refreshLists(int turn) {
        boolean again = false;
        if (!safeStart && Shields.level(this) > 0) {
            int failed = unmetered() ? Shields.downloadAll(this, true, null) : 1;
            again = failed > 0 || failed == -2;         // -2: another update is running
        }
        List<String> refused = ListGuard.check(this);
        if (!refused.isEmpty()) NepalShield.recheck();
        if (again && turn < LIST_WAITS.length) ui.postDelayed(() -> {
            if (isDestroyed() || isFinishing()) return;
            new Thread(() -> {
                try { refreshLists(turn + 1); } catch (Throwable e) { problem("loading block lists", e); }
                ui(() -> { pushConfig(); notifyPanel(); });
            }, "shields-again").start();
        }, LIST_WAITS[turn]);
    }

    private String launchLink;      // the link this screen was opened with, until its page begins to load

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (launchLink != null) out.putString("nb_launch", launchLink);
    }

    /** 0.2.0 kept settings in its own file; the release's Shields engine reads "nb". Copy them once. */
    private void migratePrefs() {
        if (prefs.getBoolean("gecko_migrated", false)) return;
        SharedPreferences old = getSharedPreferences("nepal_gecko_browser", MODE_PRIVATE);
        SharedPreferences.Editor e = prefs.edit();
        for (java.util.Map.Entry<String, ?> x : old.getAll().entrySet()) {
            Object v = x.getValue();
            if (prefs.contains(x.getKey()) || "shields_off".equals(x.getKey())) continue;
            if (v instanceof Boolean) e.putBoolean(x.getKey(), (Boolean) v);
            else if (v instanceof Integer) e.putInt(x.getKey(), (Integer) v);
            else if (v instanceof Long) e.putLong(x.getKey(), (Long) v);
            else if (v instanceof String) e.putString(x.getKey(), (String) v);
        }
        e.putBoolean("gecko_migrated", true).apply();
        for (String h : old.getStringSet("shields_off", new java.util.HashSet<>())) Shields.setSite(this, h, false);
    }

    /** Repair the preference collision from earlier releases without clearing any user data. */
    private void migrateVideoFit() {
        java.util.Map<String, ?> all = prefs.getAll();
        boolean repairEnabled = VideoFitPrefs.repairEnabled(all);
        boolean repairMode = VideoFitPrefs.repairMode(all);
        if (!repairEnabled && !repairMode) return;
        SharedPreferences.Editor edit = prefs.edit();
        if (repairMode) edit.putString(VideoFitPrefs.MODE, VideoFitPrefs.recoverMode(all));
        if (repairEnabled) edit.remove(VideoFitPrefs.ENABLED);
        edit.apply();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (exiting) return;
        // Another app's link or share is not authentication.
        if (lockCover != null) { toast("Unlock private tabs before opening another link"); return; }
        if (Intent.ACTION_SEND.equals(intent == null ? null : intent.getAction())) {
            confirmSharedText(intent);
            return;
        }
        String data = intent == null || !Intent.ACTION_VIEW.equals(intent.getAction()) ? null : webLink(intent.getDataString());
        if (data != null) {
            dismissSharedText();
            newOwnTab(data);
        }
    }

    private void dismissSharedText() {
        if (sharedTextDialog != null) sharedTextDialog.dismiss();
        sharedTextDialog = null;
    }

    private void confirmSharedText(Intent incoming) {
        dismissSharedText();
        if (exiting || isFinishing() || isDestroyed()) return;
        SharedText incomingText = null;
        try {
            if ("text/plain".equalsIgnoreCase(incoming.getType()) && incoming.getData() == null
                    && !incoming.hasExtra(Intent.EXTRA_STREAM)) {
                incomingText = SharedText.parse(incoming.getCharSequenceExtra(Intent.EXTRA_TEXT));
            }
        } catch (RuntimeException ignored) { /* Bad content from another app must not crash startup. */ }
        if (incomingText == null) { toast("Share one web link or plain text. Files are not supported."); return; }
        final SharedText choice = incomingText;
        sharedTextDialog = new AlertDialog.Builder(this)
                .setTitle(choice.link ? "Open shared link?" : "Search shared text?")
                .setMessage(choice.value + (choice.link ? "\n\nOpens in a new tab." :
                        "\n\nSends this text to your selected search engine and opens a new tab."))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(choice.link ? "Open link" : "Search", (dialog, which) -> {
                    if (!exiting && !isFinishing() && !isDestroyed()) {
                        newOwnTab(choice.link ? choice.value : searchUrl(choice.value));
                    }
                }).create();
        sharedTextDialog.setOnDismissListener(dialog -> { if (sharedTextDialog == dialog) sharedTextDialog = null; });
        sharedTextDialog.show();
        if (choice.link) {
            android.widget.TextView message = sharedTextDialog.findViewById(android.R.id.message);
            if (message != null) message.setTextDirection(View.TEXT_DIRECTION_LTR);
        }
    }

    /**
     * Another app can start this screen by name with any address, which skips the manifest's http/https filter
     * (file:, javascript:, about:, data: …). Only web addresses are opened from outside.
     */
    static String webLink(String data) {
        if (data == null) return null;
        String d = data.trim();
        return d.matches("(?i)^https?://[^\\s]+") && d.length() <= 65536 ? d : null;
    }

    @Override protected void onStart() {
        super.onStart();
        visibleNow = true;
        returning();
        openingCast = false;
        updatePip();
    }

    @Override protected void onResume() {
        super.onResume();
        downloadBanner.resume();
        visibleNow = true;
        screenResumed = true;
        scheduleTabSleep(4000L);
        ui.removeCallbacks(checkStableUpdates);
        ui.postDelayed(checkStableUpdates, 8000);
        ui.postDelayed(this::expireGrants, 5000);
        android.util.Log.i(WINDOW_LOG, "resumed; left for floating " + leftForPip);
        watchLostWindow();
        if (cur != null) cur.session.setActive(true);
        if (panelReady) panel.evaluateJavascript("window.paintBat&&paintBat()", null);
        if (BuildConfig.ACCOUNT_PILOT && ("settings".equals(panelMode) || "home".equals(panelMode))) notifyPanel();
        if (BuildConfig.ACCOUNT_PILOT && NepalSync.on(this) && System.currentTimeMillis() - prefs.getLong("sync_last", 0) > 10 * 60000L)
            NepalSync.syncNow(this, NepalSync.pendingApplied, (msg, ok) -> ui(this::notifyPanel));
    }

    private final Runnable checkStableUpdates = () -> {
        if (!this.screenResumed || isFinishing() || isDestroyed() || inPip || fullscreen
                || updates == null || cur == null || cur.priv || this.lockCover != null
                || !on("daily_update", true) || on("tor_private", false)) return;
        for (Tab tab : tabs) if (tab.priv) return;
        long now = System.currentTimeMillis();
        long last = Math.max(updates.checkedAt(), prefs.getLong("daily_attempt", 0L));
        if (now >= last && now - last < 86400000L) return;
        prefs.edit().putLong("daily_attempt", now).apply();
        updates.check(this, true);
    };

    @Override protected void onPause() {
        ui.removeCallbacks(checkStableUpdates);
        ui.removeCallbacks(tabSleep);
        boolean pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        // Background play: a playing tab stays active so Gecko keeps decoding its sound.
        boolean keepPlaying = cur != null && cur == mediaTab && mediaPlaying && (on("bg_play", true) || pipWanted() || refreshingWindow);
        ui.removeCallbacks(lostWindowCheck);
        screenResumed = false;
        // Android goes by what it was told last, also when the video has just paused.
        if (pip || autoFloatSet || pipWanted()) leftForPip = true;
        android.util.Log.i(WINDOW_LOG, "paused; left for floating " + leftForPip + ", set " + autoFloatSet);
        if (pipWanted()) preparePip();
        if (cur != null && !pip && !keepPlaying) cur.session.setActive(false);
        saveSession(); saveStats();
        downloadBanner.pause();
        super.onPause();
    }

    @Override protected void onStop() {
        leaving();
        dismissSharedText();
        visibleNow = false;
        clearStudioPreviews();
        // Android can report the Activity stop before the PiP mode callback.
        if (mediaTab != null && mediaPlaying && !on("bg_play", true) && !inPip && !refreshingWindow
                && !isInPictureInPictureMode()) {
            Tab target = mediaTab;
            String doc = target.doc;
            if (pipPlayback.entering(target, android.os.SystemClock.elapsedRealtime())) {
                ui.postDelayed(() -> {
                    if (!visibleNow && !inPip && !isInPictureInPictureMode() && !isDestroyed()
                            && mediaTab == target && java.util.Objects.equals(doc, target.doc)
                            && mediaPlaying && !on("bg_play", true)) mediaCmd("pause");
                }, 3300);
            } else mediaCmd("pause");
        }
        if (mediaTab != null && mediaPlaying && on("bg_play", true)) {
            String site = mediaTab.priv || mediaTab.host == null ? "" : Shields.site(mediaTab.host);
            MediaService.update(this, mediaTab.priv ? "Private playback" : mediaTab.title, site, true, true);
        }
        super.onStop();
    }

    /** Leaving the app (Home button or gesture) while a video plays: keep watching in a floating window.
     *  Android 12 and newer enter it by themselves (auto-enter, set in updatePip); older versions need this call. */
    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (pipWanted()) {
            preparePip();
            if (Build.VERSION.SDK_INT < 31) enterPip(false);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        // Some players pause on blur, before onUserLeaveHint or onPause arrives.
        if (!focused && pipWanted()) preparePip();
        if (focused && !inPip) { updateImmersiveUi(); lastPipParamsKey = null; updatePip(); offerStrictNotice(); }
    }

    @Override protected void onDestroy() {
        dismissSharedText();
        if (userAddons != null) userAddons.close();
        if (inst == this) inst = null;
        exiting = true;
        MediaService.stop(this);
        if (pipRx != null) try { unregisterReceiver(pipRx); } catch (Exception ignored) { }
        if (tts != null) try { tts.shutdown(); } catch (Exception ignored) { }
        segmentWorker.shutdownNow();
        shieldsWorker.shutdownNow();
        io.shutdown();
        ui.removeCallbacksAndMessages(null);       // timers (calendar refresh, battery tip, recovery) must not outlive the screen
        if (updates != null) updates.discard();
        if (downloadPrompt != null) downloadPrompt.dismiss();
        if (exitCleanupDialog != null) exitCleanupDialog.dismiss();
        dismissVideoSaveDialog();
        if (videoCheckWorker != null) videoCheckWorker.interrupt();
        closeQuietly(confirmingDownloadBody);
        confirmingDownloadBody = null;
        closeQuietly(storageBody);
        storageBody = null;
        storageWaiting = null;
        for (Tab t : tabs) closeSession(t);
        tabs.clear();
        if (panel != null) { try { panel.destroy(); } catch (Throwable ignored) { } }
        downloadBanner.destroy();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (lockCover != null) { moveTaskToBack(true); return; }
        if (fullscreen && cur != null) { endVideoFullscreen(cur); return; }
        if (immersivePage != null) { clearPageFullscreen(); return; }
        if (cur != null && cur.offlineFile != null && !cur.canBack) { goHome(cur); return; }
        if (panelVisible() && "settings".equals(panelMode) && panelReady) {
            // A settings page goes back to the settings list first.
            panel.evaluateJavascript("window.spBack?spBack():false", r -> { if (!"true".equals(r)) hidePanel(); });
            return;
        }
        if (panelVisible() && !"home".equals(panelMode)) { hidePanel(); return; }
        if (url.hasFocus()) { hideKeyboard(); return; }
        if (cur == null) { moveTaskToBack(true); return; }
        if (!cur.home && cur.canBack) { cur.session.goBack(); return; }
        if (!cur.home) { goHome(cur); return; }
        if (tabs.size() > 1) { closeTab(cur); return; }
        moveTaskToBack(true);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (inPip) { refreshPipLayout(); return; }
        updateBar();
        if (fullscreen || immersivePage != null) updateImmersiveUi();
    }

    // ================= chrome (same layout as the WebView release) =================

    private void buildChrome() {
        setContentView(R.layout.main);
        main = findViewById(R.id.main);
        // Android 15 draws apps under the status and navigation bars: keep the browser between them (and above the
        // keyboard). In full screen the bars are hidden, so the insets are zero and the video fills the screen.
        View root = (View) main.getParent();
        root.setBackgroundColor(getColor(R.color.bar));
        // WindowInsets.Type is Android 11+. Without this check Android 8, 9 and 10 stopped the app at its first layout.
        if (Build.VERSION.SDK_INT >= 30) root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
            if (fullscreen || inPip) v.setPadding(0, 0, 0, 0);
            else if (immersivePage != null) {
                android.graphics.Insets cutout = insets.getInsets(WindowInsets.Type.displayCutout());
                v.setPadding(cutout.left, cutout.top, cutout.right, Math.max(cutout.bottom, ime.bottom));
            } else v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsets.CONSUMED;
        });
        bar = findViewById(R.id.bar);
        url = findViewById(R.id.url);
        tabsBtn = findViewById(R.id.b_tabs);
        count = findViewById(R.id.t_count);
        shieldBtn = findViewById(R.id.b_shield);
        pipBtn = findViewById(R.id.b_pip);
        menuBtn = findViewById(R.id.b_menu);
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);
        stage = new TouchFrame(this);
        stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol || b - t != ob - ot) ui.post(this::letterbox); });
        content.addView(stage, 0, new FrameLayout.LayoutParams(-1, -1));

        shieldBtn.setOnClickListener(v -> showPanel("shields"));
        tabsBtn.setOnClickListener(v -> showPanel("tabs"));
        menuBtn.setOnClickListener(v -> showPanel("menu"));
        pipBtn.setOnClickListener(v -> doAction("pip"));
        url.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                go(url.getText().toString());
                return true;
            }
            return false;
        });
        url.setOnFocusChangeListener((v, has) -> {
            if (has) {
                suppressSuggest = true;
                url.setText(cur == null || cur.home ? "" : cur.url);
                url.selectAll();
                suppressSuggest = false;
            } else {
                if ("suggest".equals(panelMode)) hidePanel();
                showUrl();
            }
        });
        url.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                if (suppressSuggest || !url.hasFocus()) return;
                suggest(s.toString().trim());
            }
        });
        placeBar();
    }

    private void placeBar() {
        boolean bottom = on("bar_bottom", false);
        main.removeView(bar); main.removeView(progress); main.removeView(content);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(-1, 0, 1);
        if (bottom) { main.addView(content, contentLp); main.addView(progress); main.addView(bar); }
        else { main.addView(bar); main.addView(progress); main.addView(content, contentLp); }
    }

    private void updateBar() {
        if (cur == null || bar == null) return;
        tabsBtn.setText(String.valueOf(tabs.size()));
        int bg = getColor(cur.priv ? R.color.bar_private : R.color.bar);
        bar.setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (!fullscreen && immersivePage == null && !inPip)
            getWindow().getDecorView().setSystemUiVisibility(!cur.priv && !night ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        url.setHint(cur.priv ? "Private tab · search or address" : "Search or type an address");
        url.setTextColor(getColor(cur.priv ? R.color.ink_private : R.color.ink));
        url.setHintTextColor(getColor(cur.priv ? R.color.muted_private : R.color.muted));
        long b = cur.blocked.get();
        count.setText(b > 0 ? (b > 99 ? "99+" : String.valueOf(b)) : "");
        count.setVisibility(b > 0 ? View.VISIBLE : View.GONE);
        shieldBtn.setAlpha(level > 0 && siteOn(cur.host) ? 1f : 0.45f);
        pipBtn.setVisibility(cur.mediaActive && !cur.home && !inPip && !fullscreen ? View.VISIBLE : View.GONE);
        if (!url.hasFocus()) showUrl();
    }

    private void showUrl() {
        if (cur == null || cur.home) { setUrlText(""); return; }
        String u = cur.url;
        if (u.startsWith("https://")) u = u.substring(8);
        else if (u.startsWith("http://")) u = "⚠ " + u.substring(7);
        if (u.startsWith("www.")) u = u.substring(4);
        if (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        setUrlText(u);
    }

    private void setUrlText(String s) { suppressSuggest = true; url.setText(s); suppressSuggest = false; }

    private void hideKeyboard() {
        url.clearFocus();
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(url.getWindowToken(), 0);
    }

    // ================= panel: the shared local UI page =================

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void makePanel() {
        if (panel != null) return;
        panelReady = false;
        panel = new WebView(this);
        android.util.Log.d("NBPanel", "Local panel initialized");
        panel.setBackgroundColor(0);
        WebSettings ps = panel.getSettings();
        ps.setJavaScriptEnabled(true);
        ps.setDomStorageEnabled(true);
        ps.setAllowFileAccess(false);
        ps.setAllowFileAccessFromFileURLs(false);
        ps.setAllowUniversalAccessFromFileURLs(false);
        ps.setBlockNetworkLoads(true);
        ps.setAllowContentAccess(false);
        panel.addJavascriptInterface(new Bridge(), "NB");
        panel.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (PANEL.equals(u) && r.isForMainFrame()) return false;
                if (!r.isForMainFrame() || !r.hasGesture() || !NavigationPolicy.webDownload(u)) return true;
                go(u);
                return true;
            }
            /** The NB bridge is visible to every frame of this page: no web page or frame may load in it, only pictures. */
            @Override public android.webkit.WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (PANEL.equals(u) && r.isForMainFrame()) return null;
                return new android.webkit.WebResourceResponse("text/plain", "utf-8", 403, "Blocked", null,
                        new java.io.ByteArrayInputStream(new byte[0]));
            }
            @Override public void onPageFinished(WebView v, String u) {
                if (v != panel || u == null || !(PANEL.equals(u) || u.startsWith(PANEL + "#"))) return;
                panelReady = true;
                if (pendingMode != null) {
                    String m = pendingMode; pendingMode = null;
                    if ("suggest".equals(m)) suggest(url.getText().toString());
                    else if ("ctx".equals(m)) showContextPanel();
                    else showPanel(m);
                }
            }
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                boolean current = v == panel;
                boolean shown = current && panelVisible();
                String mode = panelMode;
                content.removeView(v);
                try { v.destroy(); } catch (Throwable ignored) { }
                if (current) {
                    panel = null; panelReady = false; pendingMode = null;
                    if (shown && mode.length() > 0) {
                        pendingMode = mode;
                        makePanel();
                    }
                }
                return true;
            }
        });
        panel.setVisibility(View.GONE);
        content.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        panel.loadUrl(PANEL);
    }

    private boolean panelVisible() { return panel != null && panel.getVisibility() == View.VISIBLE; }

    private void hidePanelView() {
        pendingMode = null;
        if (panel != null) panel.setVisibility(View.GONE);
    }

    private void showPanel(String mode) {
        makePanel();
        if ("tabs".equals(mode)) captureStudioPreview(cur);
        else if ("tabs".equals(panelMode)) clearPaintedStudioPreviews();
        if (!"suggest".equals(mode)) hideKeyboard();
        panelMode = mode;
        refreshChromeVisibility();
        layoutPanel();
        panel.bringToFront();
        panel.setVisibility(View.VISIBLE);
        if (!panelReady) { pendingMode = mode; return; }
        panel.evaluateJavascript("window.UI&&UI.show(" + q(mode) + ")", null);
    }

    private void layoutPanel() {
        secureWindow();
        float d = getResources().getDisplayMetrics().density;
        boolean find = "find".equals(panelMode);
        if (panel != null) panel.setLayoutParams(new FrameLayout.LayoutParams(-1, find ? (int) (64 * d) : -1, find ? Gravity.BOTTOM : Gravity.TOP));
    }

    private void hidePanel() {
        if ("tabs".equals(panelMode)) clearPaintedStudioPreviews();
        if ("find".equals(panelMode) && cur != null) cur.session.getFinder().clear();
        if (cur != null && cur.home) { if (!"home".equals(panelMode)) showPanel("home"); return; }
        panelMode = "";
        refreshChromeVisibility();
        secureWindow();
        hidePanelView();
    }

    void refreshUpdatePanel() { notifyPanel(); }

    private void notifyPanel() {
        if (panel != null && panel.getVisibility() == View.VISIBLE && panelReady)
            panel.evaluateJavascript("window.UI&&UI.refresh()", null);
    }

    private void secureWindow() {
        boolean secure = lockCover != null || on("secure_regular", false) || cur != null && cur.priv;
        if ("tabs".equals(panelMode)) {
            // Do not expose opt-in regular previews in Android's task snapshot.
            secure |= studioPreviewsEnabled();
            for (Tab t : tabs) if (t.priv) secure = true;
        }
        if (secure) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void suggest(String text) {
        if (text.isEmpty()) {
            if ("suggest".equals(panelMode)) { panelMode = ""; if (cur != null && cur.home) showPanel("home"); else hidePanelView(); }
            return;
        }
        makePanel();
        panelMode = "suggest";
        layoutPanel();
        panel.bringToFront();
        panel.setVisibility(View.VISIBLE);
        if (panelReady) panel.evaluateJavascript("window.UI&&UI.suggest(" + q(text) + ")", null);
        else pendingMode = "suggest";
    }

    private void showContextPanel() {
        makePanel();
        panelMode = "ctx";
        layoutPanel();
        panel.bringToFront();
        panel.setVisibility(View.VISIBLE);
        if (panelReady) panel.evaluateJavascript("window.UI&&UI.ctx(" + q(ctxLink == null ? "" : ctxLink) + "," + q(ctxImage == null ? "" : ctxImage) + ")", null);
        else pendingMode = "ctx";
    }

    // ================= tabs =================

    private Tab newTab(String target, boolean priv) {
        Tab t = makeTab(priv, true);
        tabs.add(t);
        String u = target == null ? null : address(target);
        select(t, panel == null && u != null);
        if (priv && on("tor_private", false)) {
            if (!torConfirmed) pushConfig();
            toast(orbotInstalled() ? "Private tab · through Tor (Orbot)" : "Tor mode is on · install and connect Orbot to load pages");
        }
        if (u != null) {
            load(t, u);
            // Tor waiting, refused schemes and other early returns must still
            // leave the normal home tools available.
            if (t.home && panel == null) showPanel("home");
        } else showPanel("home");
        return t;
    }

    private Tab makeTab(boolean priv, boolean open) {
        Tab t = new Tab();
        t.priv = priv;
        t.session = new GeckoSession(new GeckoSessionSettings.Builder()
                .usePrivateMode(priv)
                .useTrackingProtection(on("strict_privacy", true) || level > 0)
                .allowJavascript(on("js", true))
                .build());
        delegates(t);
        if (ext != null) attachExtension(t);
        if (open) t.session.open(runtime);
        return t;
    }

    private void select(Tab t) { select(t, false); }

    private void select(Tab t, boolean deferHomePanel) {
        if (t == null || !tabs.contains(t) || t.closing || t.engineOpening) return;
        if (cur != t) {
            if (!"tabs".equals(panelMode)) captureStudioPreview(cur);
            if (fullscreen && cur != null) endVideoFullscreen(cur);
            clearPageFullscreen();
        }
        // Sleeping tabs (release setting): other tabs stop running, except one that is playing.
        if (cur != null && cur != t && cur.session.isOpen() && (on("sleep_tabs", true) && !(cur == mediaTab && mediaPlaying))) cur.session.setActive(false);
        if (cur != null && cur != t && cur.session.isOpen()) cur.session.setFocused(false);
        boolean cookieRule = (cur != null && cur.extraCookieBlock) || t.extraCookieBlock;
        cur = t;
        t.studioUsed = android.os.SystemClock.elapsedRealtime();
        downloadBanner.refresh();
        if (cookieRule) applyRuntime();
        for (int i = stage.getChildCount() - 1; i >= 0; i--) {
            View v = stage.getChildAt(i);
            if (v instanceof GeckoView) stage.removeViewAt(i);
        }
        if (!t.session.isOpen()) { t.session.open(runtime); }
        if (t.view == null) {
            t.view = new GeckoView(this);
            t.view.setActivityContextDelegate(() -> canUseSystemPrint(t) ? this : null);
        }
        if (!t.attached) { t.view.setSession(t.session); t.attached = true; }
        if (t.view.getParent() != null) ((ViewGroup) t.view.getParent()).removeView(t.view);
        stage.addView(t.view, 0, new FrameLayout.LayoutParams(-1, -1));
        t.session.setActive(true);
        if (t.pending != null) { String p = t.pending; t.pending = null; if (t.state != null && !t.priv) wake(t, p); else load(t, p); }
        t.session.setFocused(true);
        updateBar();
        if (t.home && !deferHomePanel) showPanel("home");
        else if ("home".equals(panelMode) || "tabs".equals(panelMode)) { clearPaintedStudioPreviews(); panelMode = ""; hidePanelView(); refreshChromeVisibility(); }
        secureWindow();
        updateScreenOn();
        updatePip();
        updateDlFab();
        saveSession();
        keepImportant();
        scheduleTabSleep(4000L);
    }

    // ---- sleeping tabs ----
    // Every tab you open keeps a whole page in memory. With many tabs open Android then stops the browser, or the page
    // you are watching. The tabs used longest ago are therefore closed inside and only remembered (address, back list,
    // scroll place, form text); they load again when you open them. Never: the tab on screen, private tabs (closing
    // them would sign you out there), sound or video, a page that is opening a window, or while a file is being saved.

    // The old single 4-second callback never returned once tabs became idle (60s).
    // Restrict inactive ordinary sessions and recheck after they become eligible;
    // only close one per scheduled pass, avoiding a burst of main-thread teardown.
    private int awakeTabBudget() { return lowMemoryPhone() ? 5 : 8; }
    private final Runnable tabSleep = this::runTabSleep;
    private void runTabSleep() {
        if (!screenResumed || !on("sleep_tabs", true) || exiting || isFinishing() || isDestroyed()) return;
        sleepTabs(awakeTabBudget(), 60000L, 1);
        scheduleTabSleep(10000L);
    }
    private void scheduleTabSleep(long delay) {
        ui.removeCallbacks(tabSleep);
        if (!screenResumed || !on("sleep_tabs", true) || exiting || isFinishing() || isDestroyed()) return;
        int awake = 0;
        for (Tab t : tabs) if (t != cur && t.session.isOpen() && !t.priv && !t.home && !t.playing) awake++;
        if (awake > awakeTabBudget()) ui.postDelayed(tabSleep, delay);
    }

    private boolean canSleep(Tab t, long idle) {
        return t != cur && t != mediaTab && t != pipTab && t != fullTab && !t.priv && !t.home && !t.playing
                && !t.closing && !t.engineOpening && t.offlineFile == null && t.pending == null && !t.recoveryPending
                && t.session.isOpen() && !hasPendingWindow(t) && NavigationPolicy.webDownload(t.url)
                && android.os.SystemClock.elapsedRealtime() - t.lastUse() >= idle;
    }

    /** Leaves at most keep pages awake besides the one on screen. */
    private void sleepTabs(int keep, long idle) { sleepTabs(keep, idle, Integer.MAX_VALUE); }

    private void sleepTabs(int keep, long idle, int limit) {
        if (exiting || isFinishing() || isDestroyed() || DownloadService.busy() || !pendingWindows.isEmpty()) return;
        try {
            int awake = 0;
            List<Tab> old = new ArrayList<>();
            for (Tab t : tabs) {
                if (t == cur || !t.session.isOpen()) continue;
                awake++;
                if (canSleep(t, idle)) old.add(t);
            }
            java.util.Collections.sort(old, (a, b) -> Long.compare(a.lastUse(), b.lastUse()));
            for (Tab t : old) {
                if (awake <= keep || limit <= 0) break;
                sleep(t);
                awake--;
                limit--;
                android.util.Log.d("NBTabSleep", "Inactive tab released; awake=" + awake);
            }
        } catch (RuntimeException e) { problem("sleeping tabs", e); }
    }

    /** The same swap as after a crashed page: a closed copy takes the tab's place. */
    private void sleep(Tab t) {
        int i = tabs.indexOf(t);
        if (i < 0) return;
        Tab n = makeTab(false, false);
        n.desktop = t.desktop;
        n.scriptsOff = t.scriptsOff;
        n.extraCookieBlock = t.extraCookieBlock;
        n.session.getSettings().setAllowJavascript(on("js", true) && !n.scriptsOff);
        n.session.getSettings().setUserAgentMode(n.desktop ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
        n.session.getSettings().setViewportMode(n.desktop ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
        String address=t.attachmentUrl==null?t.url:t.lastPageUrl;
        n.home=address==null||address.isEmpty();
        if(!n.home){
            n.url=address;n.host=host(address);n.title=t.attachmentUrl==null?t.title:t.lastPageTitle;n.pending=address;
            n.state=t.attachmentUrl==null?t.state:null;
            n.lastPageUrl=t.lastPageUrl;n.lastPageTitle=t.lastPageTitle;
        }
        n.studioGroup = t.studioGroup;
        n.studioUsed = t.studioUsed;
        if (t.extTab >= 0) extTabs.remove(t.extTab);
        t.port = null; t.pageReady = false;
        tabs.set(i, n);
        closeSession(t);
        if (t.view != null) stage.removeView(t.view);
    }

    /** Opens a remembered page; if Gecko cannot bring it back, the address is loaded the normal way. */
    private void wake(Tab t, String address) {
        invalidateStudioDocument(t);
        syncTracking(t, t.host);
        t.loading = null;
        try { t.session.restoreState(t.state); }
        catch (RuntimeException e) { load(t, address); return; }
        ui.postDelayed(() -> {
            if (tabs.contains(t) && !t.closing && !t.home && t.session.isOpen() && address.equals(t.url)
                    && (t.loading == null || t.loading.startsWith("about:"))) load(t, address);
        }, 5000);
    }

    /** Tells Gecko which pages Android should stop last: the one on screen and the one that plays. */
    private void keepImportant() {
        for (Tab t : tabs) if (t.session.isOpen())
            t.session.setPriorityHint(t == cur || (t == mediaTab && mediaPlaying) ? GeckoSession.PRIORITY_HIGH : GeckoSession.PRIORITY_DEFAULT);
    }

    @SuppressWarnings("deprecation")       // Android 14 and newer send only some of these; the others still do
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (prefs == null || exiting) return;
        if (level == TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_COMPLETE) sleepTabs(1, 0);
        else if (level == TRIM_MEMORY_RUNNING_LOW || level >= TRIM_MEMORY_BACKGROUND) sleepTabs(4, 0);
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        if (prefs != null && !exiting) sleepTabs(1, 0);
    }

    private void closeTab(Tab t) {
        int i = tabs.indexOf(t);
        if (i < 0) { cancelPendingChild(t); return; }
        if (t == cur) { endVideoFullscreen(t); clearPageFullscreen(); }
        String closedUrl=t.attachmentUrl==null?t.url:t.lastPageUrl;
        String closedTitle=t.attachmentUrl==null?t.title:t.lastPageTitle;
        if (!t.priv && !t.home && closedUrl!=null && !closedUrl.isEmpty() && on("recent_tabs", on("save_history", true))) {
            closed.add(0, new String[]{closedUrl, closedTitle});
            while (closed.size() > 10) closed.remove(closed.size() - 1);
        }
        tabs.remove(i);
        if (!t.priv && t.host != null) maybeForget(t.host);
        if (t == mediaTab) mediaGone(t);
        if (t.extTab >= 0) extTabs.remove(t.extTab);
        if (t.view != null) stage.removeView(t.view);
        closeSession(t);
        if (tabs.isEmpty()) { cur = null; newOwnTab(null); if (on("close_all_exits", false)) moveTaskToBack(true); }
        else if (t == cur) { cur = null; select(tabs.get(Math.max(0, i - 1))); }
        else updateBar();
        saveSession();
    }

    private void closeSession(Tab t) {
        invalidateStudioDocument(t);
        t.closing = true;
        try { if (t.attached && t.view != null) t.view.releaseSession(); } catch (Throwable ignored) { }
        t.attached = false;
        // Gecko resolves onNewSession asynchronously and still needs the opener's runtime.
        // Retain only the session (not its view) until each outstanding handoff resolves.
        boolean wait = false;
        for (PendingWindow p : pendingWindows) {
            if (p.opener == t) { p.handoff.cancel(); wait = true; }
        }
        if (!wait) closeSessionNow(t);
    }

    private void closeSessionNow(Tab t) {
        try { if (t.session.isOpen()) t.session.close(); } catch (Throwable ignored) { }
    }

    private void cancelPendingChild(Tab t) {
        for (PendingWindow p : pendingWindows) if (p.child == t) p.handoff.cancel();
    }

    private boolean hasPendingWindow(Tab opener) {
        for (PendingWindow p : pendingWindows) if (p.opener == opener) return true;
        return false;
    }

    private void finishWindowHandoff(PendingWindow request) {
        if (!pendingWindows.contains(request)) return;
        Tab owner = request.opener, child = request.child;
        boolean valid = !exiting && !isFinishing() && !isDestroyed()
                && tabs.contains(owner) && !owner.closing;
        WindowHandoff.Decision decision = request.handoff.step(
                child.session.isOpen(), valid, android.os.SystemClock.elapsedRealtime());
        if (decision == WindowHandoff.Decision.WAIT) {
            windowHandoffUi.postDelayed(() -> finishWindowHandoff(request), 25);
            return;
        }
        pendingWindows.remove(request);
        child.engineOpening = false;
        if (decision == WindowHandoff.Decision.READY) {
            // Gecko has adopted/opened the window. It is now safe to expose it to select().
            tabs.add(tabs.indexOf(owner) + 1, child);
            if (cur == owner && visibleNow && !inPip && !fullscreen) select(child);
            else {
                child.session.setActive(false);
                updateBar();
                notifyPanel();
                saveSession();
            }
        } else {
            if (child.extTab >= 0) extTabs.remove(child.extTab);
            child.port = null;
            child.pageReady = false;
            closeSession(child);
        }
        if (owner.closing && !hasPendingWindow(owner)) closeSessionNow(owner);
    }

    private void load(Tab t, String u) {
        if (t.priv && on("tor_private", false) && !torConfirmed && (u.startsWith("http://") || u.startsWith("https://"))) {
            t.torWaiting = u;
            pushConfig(); toast("Preparing Tor protection. The page opens when it is ready."); return;
        }
        t.torWaiting = null;
        invalidateStudioDocument(t);
        t.state = null;
        t.recoveryPending = false;
        t.upgradedFrom = null; t.httpAllowed = null;
        if (t.offlineFile != null) { t.offlineFile = null; t.session.getSettings().setAllowJavascript(on("js", true) && !t.scriptsOff); }
        t.home = false;
        t.attachmentUrl = null;
        if (!stripHash(u).equals(stripHash(t.url))) t.title = u;     // until the page sends its own title
        t.url = u;
        String was = t.host;
        t.host = host(u);
        syncTracking(t, t.host);
        if (!t.priv && was != null && !was.equals(t.host)) maybeForget(was);
        t.session.loadUri(u);
        if (t == cur) { hideKeyboard(); if (panelVisible() && !"find".equals(panelMode)) { if ("tabs".equals(panelMode)) clearPaintedStudioPreviews(); panelMode = ""; hidePanelView(); refreshChromeVisibility(); } updateBar(); }
    }

    private void goHome(Tab t) {
        invalidateStudioDocument(t);
        t.state = null;
        if (t == cur) { endVideoFullscreen(t); clearPageFullscreen(); }
        if (t == mediaTab) mediaGone(t);
        if (t.offlineFile != null) { t.offlineFile = null; t.session.getSettings().setAllowJavascript(on("js", true) && !t.scriptsOff); }
        String was = t.host;
        t.home = true; t.title = "New tab"; t.url = ""; t.host = null;
        t.lastPageUrl = ""; t.lastPageTitle = ""; t.attachmentUrl = null; t.restoringTab = false;
        if (!t.priv && was != null) maybeForget(was);
        t.session.loadUri("about:blank");
        if (t == cur) { updateBar(); showPanel("home"); }
    }

    private void go(String input) {
        String target = address(input);
        if (target == null) return;
        hideKeyboard();
        if (target.matches("(?i)^[a-z][a-z0-9+.-]*:.*") && !target.matches("(?i)^(https?|about|data):.*")) { openOutside(target); return; }
        if (cur == null) { newTab(target, false); return; }
        cur.restoringTab = false; load(cur, target);
    }

    private String address(String text) {
        if (text == null) return null;
        String s = text.trim();
        if (s.isEmpty()) return null;
        if (s.matches("(?i)^(https?|about|data):.*")) return s;
        if (s.matches("(?i)^[a-z][a-z0-9+.-]*:.*") && !s.matches("(?i)^[a-z0-9.-]+:\\d+.*")) return s;
        if (!s.contains(" ") && (s.matches("^[^\\s.]+(\\.[^\\s.]+)+(/.*)?$") || s.startsWith("localhost"))) {
            String h = host("http://" + s);
            return (on("https_first", true) && h != null && !isLocal(h) && !onion(h) ? "https://" : "http://") + s;   // routers, dev servers, onion sites
        }
        return searchUrl(s);
    }

    private String searchUrl(String q) {
        String e;
        try { e = URLEncoder.encode(q, "UTF-8"); } catch (Exception x) { e = q; }
        String engine = prefs.getString("engine", "ddg");
        if ("brave".equals(engine)) return "https://search.brave.com/search?q=" + e;
        if ("google".equals(engine)) return "https://www.google.com/search?q=" + e;
        if ("bing".equals(engine)) return "https://www.bing.com/search?q=" + e;
        if ("startpage".equals(engine)) return "https://www.startpage.com/do/search?q=" + e;
        if ("mojeek".equals(engine)) return "https://www.mojeek.com/search?q=" + e;
        if ("qwant".equals(engine)) return "https://www.qwant.com/?q=" + e;
        if ("ecosia".equals(engine)) return "https://www.ecosia.org/search?q=" + e;
        return "https://duckduckgo.com/?q=" + e;
    }

    /**
     * Links for other apps (only after a tap, see onLoadRequest). As Chrome does it: an intent:// link opens the app it
     * names when that app is installed (for example "Open in Chrome" buttons), limited to the parts of apps that
     * accept links from browsers (CATEGORY_BROWSABLE, no fixed component or selector); otherwise its web fallback opens
     * here, otherwise the app's Play Store page. Other schemes: only tel, mailto, sms, geo and market.
     */
    private void openOutside(String u) {
        if (cur != null && cur.priv && on("tor_private", false)) { toast("External apps are blocked in Tor private tabs"); return; }
        try {
            if (u.startsWith("intent:") || u.startsWith("googlechrome:")) {
                Intent in;
                if (u.startsWith("googlechrome:")) {     // googlechrome://navigate?url=https://…
                    String target = Uri.parse(u).getQueryParameter("url");
                    if (target == null || !NavigationPolicy.webDownload(target)) { toast("Unsupported app link"); return; }
                    in = new Intent(Intent.ACTION_VIEW, Uri.parse(target)).setPackage("com.android.chrome");
                } else in = Intent.parseUri(u, Intent.URI_INTENT_SCHEME);
                String fallback = in.getStringExtra("browser_fallback_url");
                String pkg = in.getPackage();
                in.addCategory(Intent.CATEGORY_BROWSABLE);
                in.setComponent(null);
                in.setSelector(null);
                in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                Uri data = in.getData();
                String scheme = data == null || data.getScheme() == null ? "" : data.getScheme().toLowerCase(Locale.ROOT);
                boolean safe = !getPackageName().equals(pkg) && !scheme.equals("file") && !scheme.equals("content")
                        && !scheme.equals("javascript");
                if (safe && in.resolveActivity(getPackageManager()) != null) {
                    if (mediaTab == cur && mediaPlaying) mediaCmd("pause");
                    startActivity(in);
                    return;
                }
                if (NavigationPolicy.webDownload(fallback)) { go(fallback); return; }
                if (pkg != null && pkg.matches("[A-Za-z0-9_.]{1,200}")) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg)).addCategory(Intent.CATEGORY_BROWSABLE)); return; }
                    catch (Exception noStore) { }
                }
                toast("The app for this link is not installed");
                return;
            }
            Uri link = Uri.parse(u);
            if (!NavigationPolicy.external(link.getScheme())) { toast("Unsupported app link"); return; }
            Intent i = new Intent(Intent.ACTION_VIEW, link);
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(i);
        } catch (Exception e) { toast("No app on this phone can open this link"); }
    }

    // ================= Gecko delegates =================

    private boolean retired(Tab t) { return t.closing || exiting || isDestroyed(); }

    private static String stripHash(String u) {
        if (u == null) return "";
        int i = u.indexOf('#');
        return i < 0 ? u : u.substring(0, i);
    }

    @androidx.annotation.OptIn(markerClass = org.mozilla.geckoview.ExperimentalGeckoViewApi.class)
    private void delegates(Tab t) {
        t.session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override public void onPageStart(GeckoSession s, String u) {
                if (retired(t)) return;
                invalidateStudioDocument(t);
                if (savedCopy(u) && t.offlineFile != null) return;
                if (t == cur && fullscreen) endVideoFullscreen(t);
                t.resetReport();
                t.found.clear();
                t.detectedVideo = false;
                t.castSeen.clear();
                if (t == cur) updateDlFab();
                String h = host(u);
                if (h == null || !h.equals(t.pausedHost)) t.pausedHost = null;
                syncTracking(t, h);
                t.pageReady = false;
                t.errorPage = false;
                if (t.attachmentUrl != null && u != null && !u.startsWith("about:") && !stripHash(u).equals(stripHash(t.attachmentUrl))) t.attachmentUrl = null;
                t.loading = u;
                if (launchLink != null && u != null && !u.startsWith("about:")) launchLink = null;
                if (t == mediaTab) mediaGone(t);
                if (t == cur) { progress.setVisibility(immersivePage == null && !inPip ? View.VISIBLE : View.GONE); progress.setProgress(5); updateBar(); }
            }
            @Override public void onProgressChange(GeckoSession s, int value) {
                if (retired(t)) return;
                if (t != cur) return;
                progress.setProgress(value);
                progress.setVisibility(value >= 100 || fullscreen || immersivePage != null || inPip ? View.GONE : View.VISIBLE);
            }
            @Override public void onSecurityChange(GeckoSession s, SecurityInformation info) { if (!retired(t)) t.security = info; }
            @Override public void onPageStop(GeckoSession s, boolean success) {
                if (retired(t)) return;
                if (t == cur) progress.setVisibility(View.GONE);
                if (t.offlineFile != null) return;
                // A real page finished: the upgrade worked. (Gecko's own about:blank must not count.)
                if (success && t.loading != null && !t.loading.startsWith("about:") && !t.errorPage) t.upgradedFrom = null;
                // A page that failed to load is not history (it kept the previous page's title, too).
                // Only a web page that loaded: not the tab's own blank start page (which finishes after load() already
                // set the new address, so it was saved as "New tab" with that address) and not a failed one.
                boolean webPage = t.loading != null && !t.loading.startsWith("about:");
                boolean attachment = t.attachmentUrl != null && stripHash(t.attachmentUrl).equals(stripHash(t.loading));
                if (success && webPage && !attachment && !t.priv && !t.home && !t.errorPage && host(t.url) != null) {
                    t.lastPageUrl = t.url; t.lastPageTitle = t.title; t.restoringTab = false;
                }
                if (success && webPage && !attachment && !t.priv && !t.home && !t.errorPage && on("save_history", true)) record("history", t.title, t.url, 2000);
                t.studioPageLoaded = success && !t.home && !t.errorPage && t.loading != null
                        && stripHash(t.loading).equals(stripHash(t.url)) && host(t.url) != null;
                if ("tabs".equals(panelMode) && t == cur) captureStudioPreview(t);
                if (success && !t.home && t.url.startsWith("http")) afterPage(t);
            }
            /** Kept in memory only, so that a tab that slept or whose page stopped comes back where it was. */
            @Override public void onSessionStateChange(GeckoSession s, GeckoSession.SessionState state) {
                if (retired(t) || t.priv || t.home || t.offlineFile != null) return;
                t.state = state;
            }
        });
        t.session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override public void onCanGoBack(GeckoSession s, boolean v) { t.canBack = v; }
            @Override public void onCanGoForward(GeckoSession s, boolean v) { t.canFwd = v; }
            @Override public void onLocationChange(GeckoSession s, String u, List<GeckoSession.PermissionDelegate.ContentPermission> perms, Boolean gesture) {
                if (retired(t)) return;
                if (u == null || u.equals("about:blank")) { if (t == cur) updateBar(); return; }
                if (savedCopy(u) && t.offlineFile != null) {
                    t.home = false; t.url = t.offlineFile; t.host = null;
                    if (t == cur) { updateBar(); if ("home".equals(panelMode)) { panelMode = ""; hidePanelView(); } }
                    return;
                }
                if (t.offlineFile != null) {           // left the saved page: scripts back on
                    t.offlineFile = null;
                    t.session.getSettings().setAllowJavascript(on("js", true) && !t.scriptsOff);
                }
                t.home = false;
                // Another page (not just a #section of this one): forget the old title until the new page sends its own.
                if (!stripHash(u).equals(stripHash(t.url))) {
                    t.title = u;
                    ++t.studioDocument;
                    if (studioPreviews.remove(t.studioKey) != null && "tabs".equals(panelMode)) notifyPanel();
                }
                t.url = u;
                String h = host(u);
                if (h != null && !h.equals(t.host)) {
                    String was = t.host;
                    t.host = h;
                    syncTracking(t, h);
                    if (!t.priv && was != null) maybeForget(was);
                }
                if (t == cur) { updateBar(); updateCastFab(); if ("home".equals(panelMode)) { panelMode = ""; hidePanelView(); } }
                saveSession();
            }
            @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest r) {
                if (retired(t)) return GeckoResult.fromValue(AllowOrDeny.DENY);
                if (r.hasUserGesture) t.restoringTab = false;
                Uri uri = Uri.parse(r.uri);
                String h = uri.getHost();
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                // Google sign-in stays in this browser. (The WebView release sends it to another app because Google
                // refuses sign-in inside Android WebView; GeckoView is a full browser engine, the same as Firefox,
                // where Google allows it. Accounts live in this app's own profile; private tabs forget them.)
                if (savedCopy(r.uri)) return GeckoResult.fromValue(AllowOrDeny.ALLOW);
                if (t.priv && on("tor_private", false) && !torConfirmed && (scheme.equals("http") || scheme.equals("https"))) {
                    ui.post(() -> toast("Tor protection is not ready. Connect Orbot and retry."));
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                if (!(scheme.equals("http") || scheme.equals("https") || scheme.equals("about") || scheme.equals("data")
                        || scheme.equals("blob") || scheme.equals("moz-extension") || scheme.equals("resource"))) {
                    // Another app only after a tap or an address you typed: a page cannot launch apps by itself (release rule).
                    if (t.priv && on("tor_private", false)) { ui.post(() -> toast("External app blocked in Tor private tab")); return GeckoResult.fromValue(AllowOrDeny.DENY); }
                    if (NavigationPolicy.userNavigation(true, r.hasUserGesture || r.isDirectNavigation, t == cur && !t.home)) openOutside(r.uri);
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                if (onion(h) && !(t.priv && on("tor_private", false))) {
                    // Brave's rule: onion addresses are only looked up in Tor windows, never through normal DNS.
                    String wanted = r.uri;
                    ui.post(() -> onionOutsideTor(wanted));
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                if (r.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW
                        && protectedPage(t) && on("block_popups", true)
                        && !r.isRedirect && !r.hasUserGesture && !r.isDirectNavigation) {
                    if (!t.priv) statPopups++;
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                boolean siteSaysHttp = r.isRedirect && t.upgradedFrom != null && h != null && h.equalsIgnoreCase(host(t.upgradedFrom));
                if (scheme.equals("http") && on("https_first", true) && h != null && !isLocal(h) && !onion(h) && !h.equalsIgnoreCase(t.httpAllowed)
                        && !siteSaysHttp && !r.uri.equals(t.upgradedFrom) && r.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT) {
                    String secure = "https://" + r.uri.substring(r.uri.indexOf("://") + 3);
                    t.upgradedFrom = r.uri;
                    if (!t.priv) statHttps++;
                    ui.post(() -> s.loadUri(secure));
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                if (r.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT && (scheme.equals("http") || scheme.equals("https"))) {
                    // Brave: open the publisher's page instead of an AMP copy, and skip known redirect links.
                    String direct = BravePrivacy.skip(r.uri, on("amp_redirect", true), on("debounce", true));
                    if (direct != null) {
                        if (!t.priv) statParams++;
                        ui.post(() -> s.loadUri(direct));
                        return GeckoResult.fromValue(AllowOrDeny.DENY);
                    }
                }
                if (r.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT && !r.isRedirect) {
                    if (on("strip_tracking", true) && (scheme.equals("http") || scheme.equals("https"))) {
                        String clean = UrlCleaner.clean(r.uri);
                        if (clean != null) {
                            if (!t.priv) statParams++;
                            ui.post(() -> s.loadUri(clean));
                            return GeckoResult.fromValue(AllowOrDeny.DENY);
                        }
                    }
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW);
            }
            @Override public GeckoResult<String> onLoadError(GeckoSession s, String u, WebRequestError e) {
                if (retired(t)) return GeckoResult.fromValue(null);
                String back = t.upgradedFrom;
                t.upgradedFrom = null;
                boolean upgradeFailed = back != null && u != null && u.equals("https://" + back.substring(back.indexOf("://") + 3))
                        && (e.category == WebRequestError.ERROR_CATEGORY_NETWORK || e.category == WebRequestError.ERROR_CATEGORY_SECURITY);
                if (upgradeFailed) ui.post(() -> httpsUnavailable(t, back, u));
                t.errorPage = true;
                return GeckoResult.fromValue(errorPage(u, e));   // GeckoView has no error page of its own: a blank screen
            }
            @Override public GeckoResult<GeckoSession> onNewSession(GeckoSession s, String u) {
                if (exiting || isFinishing() || isDestroyed() || t.closing || t.engineOpening
                        || !tabs.contains(t) || !s.isOpen() || pendingWindows.size() >= MAX_PENDING_WINDOWS) {
                    return GeckoResult.fromValue(null);
                }
                if (protectedPage(t) && on("block_popups", true) && on("strict_windows", false)) {
                    if (!t.priv) statPopups++;
                    ui.post(() -> popupBlocked());
                    return GeckoResult.fromValue(null);
                }
                Tab child = makeTab(t.priv, false);
                child.engineOpening = true;
                child.home = false;
                child.url = u == null ? "about:blank" : u;
                child.host = host(child.url);
                // Do not add it to the tab list, attach a GeckoView, or call open().
                // GeckoSession.NavigationDelegate requires a fresh unopened session.
                PendingWindow request = new PendingWindow(t, child);
                pendingWindows.add(request);
                windowHandoffUi.post(() -> finishWindowHandoff(request));
                return GeckoResult.fromValue(child.session);
            }
        });
        t.session.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override public void onTitleChange(GeckoSession s, String title) {
                if (retired(t)) return;
                t.title = (title == null || title.trim().isEmpty()) ? t.url : title;
                if (t.attachmentUrl == null && t.lastPageUrl.equals(t.url)) t.lastPageTitle = t.title;
            }
            @Override public void onExternalResponse(GeckoSession s, WebResponse response) {
                if (retired(t)) { closeQuietly(response.body); return; }
                // Gecko hands an attachment to the app instead of committing a normal page.
                // Do not serialize that URL as a web tab and re-trigger it on every restart.
                if (!t.priv) {
                    final boolean wasRestored = t.restoringTab;
                    t.attachmentUrl = t.loading != null && !t.loading.startsWith("about:") ? t.loading : response.uri;
                    t.restoringTab = false;
                    saveSession(true);
                    if (wasRestored) {
                        closeQuietly(response.body);
                        toast("A restored address was a file download; open its link again to download");
                        return;
                    }
                }
                saveResponse(response, t.priv);
            }
            @Override public void onFullScreen(GeckoSession s, boolean active) {
                boolean current = !retired(t) && t == cur;
                android.util.Log.d("NBFullscreen", "Gecko callback active=" + active + "; current=" + current);
                if (current) setFullscreen(active);
            }
            @Override public void onCloseRequest(GeckoSession s) { closeTab(t); }
            @Override public void onContextMenu(GeckoSession s, int x, int y, ContextElement e) {
                if (retired(t)) return;
                if (t != cur || lockCover != null) return;
                ctxLink = e.linkUri;
                ctxImage = e.type == ContextElement.TYPE_IMAGE ? e.srcUri : null;
                if (ctxLink == null && ctxImage == null) return;
                showContextPanel();
            }
            @Override public void onCrash(GeckoSession s) { CrashLog.note(GeckoBrowserActivity.this, "web engine crashed; tabs: " + tabs.size()); recover(t); }
            @Override public void onKill(GeckoSession s) { CrashLog.note(GeckoBrowserActivity.this, "web engine was closed by Android to free memory; tabs: " + tabs.size()); recover(t); }
        });
        t.session.setContentBlockingDelegate(new ContentBlocking.Delegate() {
            @Override public void onContentBlocked(GeckoSession s, ContentBlocking.BlockEvent e) {
                if (retired(t)) return;
                long n = t.blocked.incrementAndGet();
                if (!t.priv) statBlocked++;
                String h = host(e.uri);
                if (h != null) t.recordGecko("Gecko " + category(e) + " · " + h);
                if (t == cur) ui.post(() -> {
                    count.setText(n > 99 ? "99+" : String.valueOf(n));
                    count.setVisibility(View.VISIBLE);
                    if ("shields".equals(panelMode)) notifyPanel();
                });
            }
        });
        t.session.setMediaSessionDelegate(new MediaSession.Delegate() {
            @Override public void onActivated(GeckoSession s, MediaSession m) { if (retired(t)) return; t.mediaActive = true; t.gmedia = m; if (t == cur) updateBar(); updatePip(); }
            @Override public void onDeactivated(GeckoSession s, MediaSession m) { if (retired(t)) return; t.mediaActive = false; t.playing = false; t.gmedia = null; updateScreenOn(); if (t == cur) updateBar(); updatePip(); }
            @Override public void onPlay(GeckoSession s, MediaSession m) { if (retired(t)) return; t.playing = true; t.mediaActive = true; updateScreenOn(); if (t == cur) updateBar(); updatePip(); }
            @Override public void onPause(GeckoSession s, MediaSession m) { if (retired(t)) return; t.playing = false; updateScreenOn(); updatePip(); }
            @Override public void onStop(GeckoSession s, MediaSession m) { if (retired(t)) return; t.playing = false; updateScreenOn(); if (t == cur) updateBar(); updatePip(); }
        });
        t.session.setPictureInPictureDelegate(new PictureInPictureController.SessionPictureInPicture.Delegate() {
            @Override public void onEnterPictureInPicture(GeckoSession s, String token) {
                // The page asked for picture-in-picture: the whole app floats, as in the release.
                ui.post(() -> { try { s.getSessionPictureInPicture().exit(); } catch (Throwable ignored) { } if (t == cur) enterPip(true); });
            }
            @Override public void onExitPictureInPicture(GeckoSession s) { }
        });
        t.session.setPermissionDelegate(permissions());
        t.session.setPromptDelegate(new Prompts());
    }

    /** A small page that says why a page failed, with Try again (no scripts). */
    static String errorPage(String u, WebRequestError e) {
        String title = "Can't open this page", text = "Check your internet connection and try again.";
        switch (e.code) {
            case WebRequestError.ERROR_UNKNOWN_HOST: title = "Site not found"; text = "Check the address, or your internet connection."; break;
            case WebRequestError.ERROR_CONNECTION_REFUSED: title = "Site refused to connect"; text = "The site may be down. Try again later."; break;
            case WebRequestError.ERROR_NET_TIMEOUT: title = "The site took too long"; text = "The site or your connection is slow. Try again."; break;
            case WebRequestError.ERROR_REDIRECT_LOOP: title = "This page redirects in a loop"; text = "Clearing the site's cookies may help."; break;
            case WebRequestError.ERROR_OFFLINE: title = "No internet"; text = "Connect to Wi-Fi or mobile data, then try again."; break;
            default:
                if (e.category == WebRequestError.ERROR_CATEGORY_SECURITY) { title = "Secure connection failed"; text = "The site's security certificate or encryption could not be verified, so the page was not opened to protect your data."; }
                else if (e.category == WebRequestError.ERROR_CATEGORY_SAFEBROWSING) { title = "Deceptive or harmful site"; text = "This page was blocked to protect you."; }
        }
        String safe = android.text.Html.escapeHtml(u == null ? "" : u);
        boolean web = u != null && (u.startsWith("https://") || u.startsWith("http://"));
        String html = "<!DOCTYPE html><html><head><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<title>" + title + "</title><style>body{font-family:sans-serif;margin:0;padding:48px 24px;color:#1b1b1f;background:#f3f4f8}"
                + "h1{font-size:22px;margin:0 0 12px}p{line-height:1.5;color:#44464f}.u{word-break:break-all;font-size:13px;color:#74777f}"
                + "a.b{display:inline-block;margin-top:20px;padding:12px 22px;border-radius:24px;background:#C8102E;color:#fff;text-decoration:none;font-weight:bold}"
                + "@media(prefers-color-scheme:dark){body{background:#121316;color:#e3e2e6}p{color:#c5c6d0}}</style></head><body>"
                + "<h1>" + title + "</h1><p>" + text + "</p><p>पेज खुलेन। इन्टरनेट जाँचेर फेरि प्रयास गर्नुहोस्।</p>"
                + "<p class=u>" + safe + "</p>" + (web ? "<a class=b href=\"" + safe + "\">Try again</a>" : "") + "</body></html>";
        return "data:text/html;charset=utf-8;base64," + android.util.Base64.encodeToString(html.getBytes(java.nio.charset.StandardCharsets.UTF_8), android.util.Base64.NO_WRAP);
    }

    /** The release's "HTTPS unavailable" choice: stay safe, or open the plain HTTP address once. */
    private void httpsUnavailable(Tab t, String back, String secure) {
        if (!tabs.contains(t) || t != cur || t.home || isFinishing() || isDestroyed()) return;
        if (on("https_only", true)) {
            new AlertDialog.Builder(this).setTitle("This site has no secure version")
                    .setMessage(Uri.parse(back).getHost() + " could not be opened over HTTPS. HTTPS-only is on, so it was not opened without encryption.\n\nIf you need this site, turn HTTPS-only off in Settings → Security. HTTPS first then still asks before each insecure site.")
                    .setPositiveButton("Stay safe", null)
                    .setNegativeButton("Open settings", (d, w) -> showPanel("settings")).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("HTTPS unavailable")
                .setMessage("An unencrypted connection to " + Uri.parse(back).getHost() + " could expose your data.")
                .setNegativeButton("Stay safe", null)
                .setPositiveButton("Open HTTP", (d, w) -> {
                    if (cur == t && tabs.contains(t) && !t.home && !on("https_only", true)) {
                        t.httpAllowed = host(back);
                        t.url = back;
                        t.session.loadUri(back);
                    }
                }).show();
    }

    private void recover(Tab t) {
        int i = tabs.indexOf(t);
        if (i < 0) { cancelPendingChild(t); return; }
        if (isDestroyed() || isFinishing() || t.closing) return;
        String u = t.home ? null : t.attachmentUrl==null?t.url:t.lastPageUrl;
        if(u!=null && u.isEmpty())u=null;
        boolean wasCur = t == cur;
        long now = android.os.SystemClock.elapsedRealtime();
        boolean repeated = t.lastRecoveryAt >= 0 && now - t.lastRecoveryAt < 60000;
        if (wasCur) { endVideoFullscreen(t); clearPageFullscreen(); }
        if (t == mediaTab) mediaGone(t);
        if (t.extTab >= 0) extTabs.remove(t.extTab);
        t.port = null; t.pageReady = false;
        // Replace the tab before closing the old session so late crash callbacks cannot recover it again.
        Tab n = makeTab(t.priv, wasCur);
        n.lastRecoveryAt = now;
        n.desktop = t.desktop;
        n.scriptsOff = t.scriptsOff;
        n.extraCookieBlock = t.extraCookieBlock;
        n.session.getSettings().setAllowJavascript(on("js", true) && !n.scriptsOff);
        n.session.getSettings().setUserAgentMode(n.desktop ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
        n.session.getSettings().setViewportMode(n.desktop ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
        tabs.set(i, n);
        closeSession(t);
        if (t.view != null) stage.removeView(t.view);
        if (u != null) {
            n.home = false; n.url = u; n.title = t.attachmentUrl==null?t.title:t.lastPageTitle; n.host = host(u);
            n.lastPageUrl=t.lastPageUrl;n.lastPageTitle=t.lastPageTitle;
            // An explicit reload is required after a second crash within one minute.
            n.recoveryPending = repeated;
            n.pending = repeated ? null : u;
            if (!repeated && !t.priv && t.attachmentUrl==null) n.state = t.state;
        }
        if (wasCur) {
            cur = null; select(n);
            if (n.recoveryPending) {
                new AlertDialog.Builder(this).setTitle("Page stopped again")
                        .setMessage("To avoid a crash loop, automatic reload has stopped. You can retry manually, or close this tab.")
                        .setNegativeButton("Stay here", null)
                        .setPositiveButton("Retry page", (d,w) -> { if (cur == n && n.recoveryPending) reloadTab(n); }).show();
            } else toast("The page stopped. It was reloaded.");
        }
        saveSession();
    }

    private void reloadTab(Tab t) {
        if (t == null || t.home) return;
        t.restoringTab=false;
        if(t.attachmentUrl!=null) {
            if(t.lastPageUrl.isEmpty())goHome(t);else load(t,t.lastPageUrl);
            return;
        }
        if (t.recoveryPending) { t.recoveryPending = false; load(t, t.url); }
        else t.session.reload();
    }

    private static String category(ContentBlocking.BlockEvent e) {
        int c = e.getAntiTrackingCategory();
        if ((c & ContentBlocking.AntiTracking.AD) != 0) return "ad";
        if ((c & ContentBlocking.AntiTracking.ANALYTIC) != 0) return "analytics";
        if ((c & ContentBlocking.AntiTracking.SOCIAL) != 0 || (c & ContentBlocking.AntiTracking.STP) != 0) return "social tracker";
        if ((c & ContentBlocking.AntiTracking.CRYPTOMINING) != 0) return "cryptominer";
        if ((c & ContentBlocking.AntiTracking.FINGERPRINTING) != 0) return "fingerprinter";
        if ((c & ContentBlocking.AntiTracking.EMAIL) != 0) return "email tracker";
        if ((c & ContentBlocking.AntiTracking.CONTENT) != 0) return "tracking content";
        if (e.getSafeBrowsingCategory() != 0) return "dangerous site";
        if (e.getCookieBehaviorCategory() != ContentBlocking.CookieBehavior.ACCEPT_ALL) return "cross-site cookie";
        return "tracker";
    }

    private boolean blockedAndroidPermission(String p) {
        return PrivacyEngineOptions.blocksAndroidPermission(p, on("block_camera", false), on("block_mic", false), on("block_location", false));
    }

    private GeckoSession.PermissionDelegate permissions() {
        return new GeckoSession.PermissionDelegate() {
            @Override public void onAndroidPermissionsRequest(GeckoSession session, String[] perms, Callback callback) {
                if (perms == null || perms.length == 0) { callback.grant(); return; }
                for (String p : perms) if (blockedAndroidPermission(p)) { callback.reject(); return; }
                boolean granted = true;
                for (String p : perms) if (checkSelfPermission(p) != android.content.pm.PackageManager.PERMISSION_GRANTED) granted = false;
                if (granted) callback.grant();
                else {
                    if (androidPermissionCallback != null) androidPermissionCallback.reject();   // one question at a time
                    androidPermissionCallback = callback;
                    requestPermissions(perms, REQ_PERMS);
                }
            }

            @androidx.annotation.OptIn(markerClass = org.mozilla.geckoview.ExperimentalGeckoViewApi.class)
            @Override public GeckoResult<Integer> onContentPermissionRequest(GeckoSession session, ContentPermission p) {
                if (p.permission == PERMISSION_STORAGE_ACCESS && strictOn()) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                if (p.permission == PERMISSION_GEOLOCATION && on("block_location", false)) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                if (p.permission == PERMISSION_AUTOPLAY_AUDIBLE)
                    return GeckoResult.fromValue(on("no_autoplay", true) ? ContentPermission.VALUE_DENY : ContentPermission.VALUE_ALLOW);
                if (p.permission == PERMISSION_AUTOPLAY_INAUDIBLE)
                    return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW);
                // A saved choice is ALLOW (1) or DENY (2). A first request arrives with 0 (nothing saved yet), not PROMPT (3):
                // passing that 0 back made Gecko refuse every site permission (location, protected video, storage) unasked.
                if (p.value == ContentPermission.VALUE_ALLOW || p.value == ContentPermission.VALUE_DENY) return GeckoResult.fromValue(p.value);
                if (p.permission == PERMISSION_XR) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);   // no VR on phones here
                if (p.permission == PERMISSION_TRACKING) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                // This app shows no web notifications (no notification delegate), so allowing them would do nothing.
                if (p.permission == PERMISSION_DESKTOP_NOTIFICATION) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                // A tab in the background must not ask over the site you are looking at (its name would be easy to miss).
                if (cur == null || cur.session != session || isFinishing() || isDestroyed()) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                if (p.privateMode && p.permission == PERMISSION_PERSISTENT_STORAGE) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                GeckoResult<Integer> result = new GeckoResult<>(ui);
                String label = permissionLabel(p.permission);
                AlertDialog prompt = new AlertDialog.Builder(GeckoBrowserActivity.this)
                        .setTitle("Allow " + label + "?")
                        .setMessage(Uri.parse(p.uri).getHost() + " wants to use " + label.toLowerCase(Locale.ROOT) + ".")
                        .setNegativeButton("Block", (d, w) -> result.complete(ContentPermission.VALUE_DENY))
                        .setPositiveButton("Allow", (d, w) -> result.complete(
                                (cur == null || cur.session != session || (p.permission == PERMISSION_GEOLOCATION && on("block_location", false)) || (p.permission == PERMISSION_STORAGE_ACCESS && on("strict_privacy", true)))
                                        ? ContentPermission.VALUE_DENY : ContentPermission.VALUE_ALLOW))
                        .setOnCancelListener(d -> result.complete(ContentPermission.VALUE_DENY))
                        .create();
                prompt.setOnShowListener(d -> p.notifyShown());
                prompt.show();
                return result;
            }

            @Override public void onMediaPermissionRequest(GeckoSession session, String uri, MediaSource[] video, MediaSource[] audio, MediaCallback callback) {
                String host = Uri.parse(uri).getHost();
                boolean v = video != null && video.length > 0, a = audio != null && audio.length > 0;
                if (!v && !a || PrivacyEngineOptions.blocksMedia(v, a, on("block_camera", false), on("block_mic", false))) { callback.reject(); return; }
                if (cur == null || cur.session != session || isFinishing() || isDestroyed()) { callback.reject(); return; }
                String what = (v ? "camera" : "") + (v && a ? " and " : "") + (a ? "microphone" : "");
                new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle("Allow camera or microphone?")
                        .setMessage(host + " wants to use your " + what + ".")
                        .setNegativeButton("Block", (d, w) -> callback.reject())
                        .setOnCancelListener(d -> callback.reject())
                        .setPositiveButton("Allow", (d, w) -> {
                            if (cur == null || cur.session != session || PrivacyEngineOptions.blocksMedia(v, a, on("block_camera", false), on("block_mic", false))) callback.reject();
                            else callback.grant(v ? video[0] : null, a ? audio[0] : null);
                        }).show();
            }
        };
    }

    private static final long GRANT_MS = 24 * 3600000L;
    private long grantsLookedAt;

    /** A site permission you gave ends after a day ("Site permissions end after a day"): the site has to ask again. */
    private void expireGrants() {
        long up = android.os.SystemClock.elapsedRealtime();
        if (!on("temp_permissions", true) || runtime == null || grantsLookedAt != 0 && up - grantsLookedAt < 1800000L) return;
        grantsLookedAt = up;
        try {
            final StorageController store = runtime.getStorageController();
            store.getAllPermissions().accept(all -> {
                if (all == null) return;
                JSONObject before, after = new JSONObject();
                try { before = new JSONObject(prefs.getString("grant_times", "{}")); } catch (Exception e) { before = new JSONObject(); }
                long now = System.currentTimeMillis();
                for (GeckoSession.PermissionDelegate.ContentPermission c : all) {
                    if (c.privateMode || c.value != GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW || !endingGrant(c.permission)) continue;
                    String key = c.permission + " " + c.uri;
                    long since = before.optLong(key, now);
                    if (since > now) since = now;                       // the phone's clock was set back
                    if (now - since >= GRANT_MS) store.setPermission(c, GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT);
                    else try { after.put(key, since); } catch (Exception ignored) { }
                }
                prefs.edit().putString("grant_times", after.toString()).apply();
            }, e -> { });
        } catch (RuntimeException ignored) { }
    }

    private static boolean endingGrant(int p) {
        return p == GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION || p == GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS
                || p == GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS || p == GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS;
    }

    // ================= private-tab lock, timed clearing, profiles (0.5.1) =================

    private static final int REQ_UNLOCK = 725;
    private static final long LOCK_GRACE_MS = 5000, IDLE_MS = 30 * 60000L;
    private View lockCover;
    private boolean unlocking;
    private boolean lockPromptPending;
    private int preLockAccessibility, preLockFocusability;
    private long leftAt;
    private final Runnable autoUnlockPrivate = () -> {
        if (lockPromptPending && this.visibleNow && this.screenResumed && lockCover != null && !unlocking) unlockPrivate();
    };

    private boolean hasPrivateTabs() { for (Tab t : tabs) if (t.priv) return true; return false; }
    private android.app.KeyguardManager keyguard() { return (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE); }

    /** The app goes out of sight: cover it at once, so that nothing private is there when it comes back. */
    private void leaving() {
        ui.removeCallbacks(autoUnlockPrivate);
        // The few seconds of grace count from an open app. Leaving while it is still locked must not start them again.
        if (lockCover == null) leftAt = android.os.SystemClock.elapsedRealtime();
        if (!inPip) prefs.edit().putLong("away_at", System.currentTimeMillis()).apply();
        if (!unlocking && !refreshingWindow && !inPip && lockCover == null && on("private_lock", false) && hasPrivateTabs()) coverPrivate();
    }

    private void returning() {
        if (lockCover != null && !unlocking && lockPromptPending) {
            if (android.os.SystemClock.elapsedRealtime() - leftAt < LOCK_GRACE_MS) uncover();
            else {
                ui.removeCallbacks(autoUnlockPrivate);
                ui.postDelayed(autoUnlockPrivate, 300);
            }
        }
        clearAfterIdle();
    }

    private void coverPrivate() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(getColor(R.color.bar_private));
        box.setClickable(true); box.setFocusable(true); box.setFocusableInTouchMode(true);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        box.setPadding(p, p, p, p);
        TextView words = new TextView(this);
        words.setText("Private tabs are locked");
        words.setTextColor(getColor(R.color.ink_private)); words.setTextSize(20); words.setGravity(Gravity.CENTER);
        words.setPadding(0, 0, 0, p);
        android.widget.Button open = new android.widget.Button(this), close = new android.widget.Button(this);
        open.setText("Unlock"); open.setOnClickListener(v -> unlockPrivate());
        close.setText("Close private tabs"); close.setOnClickListener(v -> { closePrivateTabs(); uncover(); });
        box.addView(words); box.addView(open); box.addView(close);
        lockCover = box;
        lockPromptPending = true;
        dismissSharedText();
        hideKeyboard();
        preLockAccessibility = main.getImportantForAccessibility();
        preLockFocusability = main.getDescendantFocusability();
        main.clearFocus();
        if (cur != null && cur.session.isOpen()) cur.session.setFocused(false);
        main.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        main.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        // Gecko's virtual accessibility nodes are exposed with the importance
        // flag alone. Hide the rendering ancestor and block focus until auth.
        main.setVisibility(View.INVISIBLE);
        secureWindow();
        addContentView(box, new FrameLayout.LayoutParams(-1, -1));
        hideKeyboard();
        box.requestFocus();
    }

    private void uncover() {
        if (lockCover == null) return;
        if (lockCover.getParent() instanceof ViewGroup) ((ViewGroup) lockCover.getParent()).removeView(lockCover);
        lockCover = null;
        lockPromptPending = false;
        ui.removeCallbacks(autoUnlockPrivate);
        main.setImportantForAccessibility(preLockAccessibility);
        main.setDescendantFocusability(preLockFocusability);
        main.setVisibility(View.VISIBLE);
        if (cur != null && !cur.home && cur.view != null && cur.session.isOpen()) {
            cur.session.setActive(visibleNow);
            cur.view.requestFocus();
            cur.session.setFocused(visibleNow);
        }
        secureWindow();
        updatePip();
        offerStrictNotice();
    }

    /** Android's own question: fingerprint, face or the phone's PIN. The app never sees any of them. */
    @SuppressWarnings("deprecation")
    private void unlockPrivate() {
        if (lockCover == null || unlocking || !screenResumed || isFinishing() || isDestroyed()) return;
        // Cancellation cannot cause an automatic re-prompt or a grace-period unlock.
        lockPromptPending = false;
        ui.removeCallbacks(autoUnlockPrivate);
        android.app.KeyguardManager km = keyguard();
        Intent ask = km == null || !km.isDeviceSecure() ? null : km.createConfirmDeviceCredentialIntent("Private tabs", "Confirm it is you to see your private tabs");
        if (ask == null) { toast("Your phone has no screen lock any more. Private tabs were closed"); closePrivateTabs(); uncover(); return; }
        try { unlocking = true; startActivityForResult(ask, REQ_UNLOCK); }
        catch (RuntimeException e) { unlocking = false; toast("Could not open the screen lock"); }
    }

    private void closePrivateTabs() { for (Tab t : new ArrayList<>(tabs)) if (t.priv) closeTab(t); }

    /** "Clear after 30 minutes away": counts from when the app went out of sight, also when Android closed it since. */
    private void clearAfterIdle() {
        long away = prefs.getLong("away_at", 0), now = System.currentTimeMillis();
        prefs.edit().remove("away_at").apply();
        if (!on("clear_idle", false) || away == 0 || now >= away && now - away < IDLE_MS || mediaPlaying || DownloadService.busy()) return;
        closePrivateTabs();
        if (lockCover != null) uncover();
        clearData(true, true, true);
        toast("Cleared after 30 minutes away");
    }

    /** New private tabs, links and empty starts ("Open new tabs as private"). */
    private Tab newOwnTab(String target) { return newTab(target, on("private_default", false)); }

    /**
     * Ends every private session and starts another that sites cannot link to it by storage, noise or Tor route.
     * The engine drops private data when its last private page is gone, so for a moment there is none at all.
     */
    private void newIdentity() {
        hidePanel();
        boolean regular = false;
        for (Tab t : tabs) if (!t.priv) regular = true;
        final Tab bridge = regular ? null : newTab(null, false);
        closePrivateTabs();
        identity++;
        pushConfig();
        ui.postDelayed(() -> {
            if (isDestroyed() || isFinishing() || exiting) return;
            newTab(null, true);
            if (bridge != null && tabs.contains(bridge) && bridge.home) closeTab(bridge);
        }, 900);
        toast(on("tor_private", false) ? "New identity · new Tor routes for private tabs" : "New private session · your IP address stays the same without Tor");
    }

    private void askProfile(String name) {
        final boolean strict = "strict".equals(name), extreme = "extreme".equals(name);
        new AlertDialog.Builder(this).setTitle(extreme ? "Use the Extreme profile?" : strict ? "Use the Strict profile?" : "Use the Standard profile?")
                .setMessage(extreme ? "Strongest settings: Shields Extreme, extra fingerprint masks, hardened engine, no camera, microphone, location, WebGL or web audio, UTC time zone, no saved history, and cookies cleared on Exit. Many sites, games, calls and sign-ins will not work."
                        : strict ? "Shields Maximum with downloaded lists, location blocked, screen details reduced and safer video-call addresses. Some sites may need Shields off."
                        : "The recommended settings: strong protection that keeps nearly all sites working.")
                .setNegativeButton("Cancel", null).setPositiveButton("Use it", (d, w) -> applyProfile(name)).show();
    }

    private void applyProfile(String name) {
        final boolean strict = "strict".equals(name), extreme = "extreme".equals(name);
        SharedPreferences.Editor e = prefs.edit();
        for (String k : new String[]{"strict_privacy", "https_only", "https_first", "block_3p", "gpc", "strip_tracking", "safe_browsing", "block_popups",
                "amp_redirect", "debounce", "no_autoplay", "cookie_reject", "referrer_trim", "limit_prefetch", "temp_permissions", "js"}) e.putBoolean(k, true);
        e.putBoolean("adblock_only", false);
        for (String k : new String[]{"block_location", "screen_guard"}) e.putBoolean(k, strict || extreme);
        for (String k : new String[]{"extreme_fingerprint", "hardware_lockdown", "safer_js", "utc_time", "letterbox", "clear_on_exit", "block_camera", "block_mic"}) e.putBoolean(k, extreme);
        if (extreme) e.putBoolean("save_history", false).putBoolean("restore_tabs", false).putBoolean("recent_tabs", false).remove("session").remove("session_titles");
        else e.remove("save_history").remove("restore_tabs").remove("recent_tabs");
        e.putString("webrtc_policy", extreme ? "disable_non_proxied_udp" : strict ? "default_public_interface_only" : "default");
        e.putString("privacy_profile", name).apply();
        if (extreme) closed.clear();
        for (Tab t : tabs) if (t.offlineFile == null) t.session.getSettings().setAllowJavascript(!t.scriptsOff);
        letterbox();
        new Bridge().setLevel(extreme ? Shields.EXTREME : strict ? Shields.MAXIMUM : 1);
        toast("Profile applied · reload open pages");
        notifyPanel();
    }

    /** "Restore recommended protection": the Standard profile, and no site keeps an exception. */
    private void restorePrivacy() {
        new AlertDialog.Builder(this).setTitle("Restore recommended protection?")
                .setMessage("Uses the Standard profile, turns Shields back on for every site where you switched them off, and ends all ten-minute pauses. Bookmarks, history and sign-ins stay.")
                .setNegativeButton("Cancel", null).setPositiveButton("Restore", (d, w) -> {
                    for (String host : new ArrayList<>(Shields.allow)) Shields.setSite(this, host, true);
                    for (Tab t : tabs) { t.pausedHost = null; syncTracking(t, t.host); }
                    applyProfile("standard");
                }).show();
    }

    private java.util.List<String> optionalTargets() {
        java.util.List<String> more = new ArrayList<>();
        if (on("utc_time", false)) java.util.Collections.addAll(more, PrivacyEngineOptions.CLOCK_TARGETS);
        if (on("screen_guard", false)) java.util.Collections.addAll(more, PrivacyEngineOptions.SCREEN_TARGETS);
        if (on("font_guard", false)) java.util.Collections.addAll(more, PrivacyEngineOptions.FONT_TARGETS);
        return more;
    }

    /** Rounds the page's size down to steps many phones share (50 wide, 100 high), with a plain border around it. */
    private void letterbox() {
        if (stage == null) return;
        int side = 0, below = 0;
        if (on("letterbox", false) && !fullscreen && !inPip && immersivePage == null && stage.getWidth() > 0 && stage.getHeight() > 0) {
            // Gecko counts 60 units to a page pixel and whole units to a screen pixel, so its scale is not quite Android's.
            float d = 60f / Math.max(1, Math.round(60 / getResources().getDisplayMetrics().density));
            int w = (int) (stage.getWidth() / d), h = (int) (stage.getHeight() / d);
            if (w >= 200) side = Math.max(0, stage.getWidth() - (int) Math.ceil(w / 50 * 50 * d));
            if (h >= 300) below = Math.max(0, stage.getHeight() - (int) Math.ceil(h / 100 * 100 * d));
        }
        if (stage.getPaddingLeft() != side / 2 || stage.getPaddingRight() != side - side / 2 || stage.getPaddingBottom() != below)
            stage.setPadding(side / 2, 0, side - side / 2, below);
    }

    /** Shields → Site privacy report: what the app and the engine know about this page, in plain words. */
    private void siteReport() {
        final Tab t = cur;
        if (t == null || t.home || t.host == null) { toast("Open a website first"); return; }
        StringBuilder b = new StringBuilder();
        GeckoSession.ProgressDelegate.SecurityInformation s = t.security;
        b.append("CONNECTION\n");
        if (!t.url.startsWith("https://")) b.append("Not encrypted. Others on the network can read and change this page.");
        else if (s == null || !s.isSecure) b.append(s != null && s.isException ? "Encrypted, but you allowed a certificate problem." : "Encrypted address; the engine has not confirmed the certificate.");
        else {
            b.append("Encrypted");
            if (s.certificate != null) b.append(", certificate from ").append(issuer(s.certificate.getIssuerX500Principal().getName()))
                    .append(", valid until ").append(android.text.format.DateFormat.getDateFormat(this).format(s.certificate.getNotAfter()));
            b.append('.');
            if (s.mixedModeActive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED || s.mixedModePassive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED)
                b.append(" Some parts of the page came without encryption.");
        }
        b.append("\n\nTRACKERS AND ADS\n").append(!protectedPage(t) ? "Shields are off or paused here." : t.blocked.get() + " requests blocked on this page.");
        if (!t.priv && t.trackerHits.get() > 0) b.append(' ').append(t.trackerHits.get()).append(" were known trackers.");
        b.append("\n\nCOOKIES\n").append(cookieMode(t.priv).description).append(" This is the configured engine mode, not an independent tracking test.");
        if (!t.priv) b.append(forgetSite(t.host) ? " Deleted when you close the site." : " Kept until you clear them.");
        else b.append(" Private tabs share temporary private storage; close every private tab to end the session. Cleanup can be delayed.");
        b.append("\n\nFINGERPRINTING\n").append(strictOn() ? on("extreme_fingerprint", false) ? "Strict and Extreme masks requested." : "Strict masks requested." : farbleOn() ? "Readings differ per site." : "No masks.");
        b.append("\n\nPERMISSIONS\n");
        final String head = b.toString();
        runtime.getStorageController().getPermissions(t.url, t.priv).accept(all -> {
            StringBuilder p = new StringBuilder();
            if (all != null) for (GeckoSession.PermissionDelegate.ContentPermission c : all)
                if (c.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW && endingGrant(c.permission))
                    p.append(p.length() > 0 ? ", " : "").append(permissionLabel(c.permission));
            showReport(t, head + (p.length() == 0 ? "None given." : p + " allowed" + (on("temp_permissions", true) ? ", for up to a day." : ".")));
        }, e -> showReport(t, head + "Could not be read."));
    }

    private void showReport(Tab t, String text) {
        if (cur != t || isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this).setTitle(t.host).setMessage(text)
                .setPositiveButton("Close", null).setNeutralButton("Permissions", (d, w) -> sitePermissions()).show();
    }

    private static String issuer(String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:^|,)O=((?:\\\\.|[^,])+)").matcher(name);
        return m.find() ? m.group(1).replace("\\", "").replace("\"", "") : "an unnamed authority";
    }

    /** Menu → Site permissions: every choice Gecko keeps (location, storage, protected media), each can be reset. */
    private void sitePermissions() {
        runtime.getStorageController().getAllPermissions().accept(all -> {
            final List<GeckoSession.PermissionDelegate.ContentPermission> kept = new ArrayList<>();
            if (all != null) for (GeckoSession.PermissionDelegate.ContentPermission c : all) {
                if (c.privateMode || c.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING
                        || c.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE
                        || c.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE) continue;
                if (c.value != GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW && c.value != GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY) continue;
                kept.add(c);
            }
            if (isFinishing() || isDestroyed()) return;
            if (kept.isEmpty()) { toast("No site has saved permissions"); return; }
            String[] rows = new String[kept.size()];
            boolean[] reset = new boolean[kept.size()];
            for (int i = 0; i < rows.length; i++) {
                GeckoSession.PermissionDelegate.ContentPermission c = kept.get(i);
                String h = Uri.parse(c.uri).getHost();
                rows[i] = (h == null ? c.uri : h) + " · " + permissionLabel(c.permission) + " · " + (c.value == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW ? "Allowed" : "Blocked");
            }
            new AlertDialog.Builder(this).setTitle("Site permissions · tick to reset")
                    .setMultiChoiceItems(rows, reset, (d, w, on) -> reset[w] = on)
                    .setNeutralButton("Reset all", (d, w) -> {
                        for (GeckoSession.PermissionDelegate.ContentPermission c : kept) runtime.getStorageController().setPermission(c, GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT);
                        toast("Sites will ask again");
                    })
                    .setPositiveButton("Reset ticked", (d, w) -> {
                        int n = 0;
                        for (int i = 0; i < reset.length; i++) if (reset[i]) { runtime.getStorageController().setPermission(kept.get(i), GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT); n++; }
                        toast(n == 0 ? "Nothing changed" : n == 1 ? "That site will ask again" : n + " permissions reset");
                    })
                    .setNegativeButton("Close", null).show();
        }, e -> toast("Could not read site permissions"));
    }

    private static String permissionLabel(int p) {
        if (p == GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION) return "Location";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) return "Notifications";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE) return "Persistent site storage";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS) return "Protected media playback";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS) return "Its cookies inside other sites";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS) return "Devices on your network";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS) return "Apps on this phone";
        return "This site permission";
    }

    /** Page dialogs: alerts, confirms, text input, select lists, pop-ups and file pickers. */
    private final class Prompts implements GeckoSession.PromptDelegate {
        private boolean closing() { return isFinishing() || isDestroyed(); }

        /** <input type=date|time|month|week|datetime-local>: Android's own pickers (WebView shows them by itself). */
        @Override public GeckoResult<PromptResponse> onDateTimePrompt(GeckoSession s, DateTimePrompt p) {
            if (closing()) return GeckoResult.fromValue(p.dismiss());
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            java.util.Calendar c = java.util.Calendar.getInstance();
            String v = p.defaultValue == null ? "" : p.defaultValue;
            int[] d = DateField.parse(p.type, v, c);
            boolean[] done = {false};
            Runnable cancel = () -> { if (!done[0]) { done[0] = true; r.complete(p.dismiss()); } };
            if (p.type == DateTimePrompt.Type.TIME) {
                android.app.TimePickerDialog t = new android.app.TimePickerDialog(GeckoBrowserActivity.this, (view, h, m) -> {
                    done[0] = true; r.complete(p.confirm(DateField.time(h, m)));
                }, d[3], d[4], android.text.format.DateFormat.is24HourFormat(GeckoBrowserActivity.this));
                t.setOnCancelListener(x -> cancel.run());
                t.setOnDismissListener(x -> cancel.run());
                t.show();
                return r;
            }
            android.app.DatePickerDialog dp = new android.app.DatePickerDialog(GeckoBrowserActivity.this, (view, y, mo, day) -> {
                if (p.type == DateTimePrompt.Type.DATETIME_LOCAL) {
                    done[0] = true;      // the time comes next
                    android.app.TimePickerDialog t = new android.app.TimePickerDialog(GeckoBrowserActivity.this, (v2, h, m) ->
                            r.complete(p.confirm(DateField.date(y, mo, day) + "T" + DateField.time(h, m))), d[3], d[4],
                            android.text.format.DateFormat.is24HourFormat(GeckoBrowserActivity.this));
                    t.setOnCancelListener(x -> r.complete(p.dismiss()));
                    t.show();
                } else { done[0] = true; r.complete(p.confirm(DateField.value(p.type, y, mo, day))); }
            }, d[0], d[1], d[2]);
            long min = DateField.millis(p.minValue), max = DateField.millis(p.maxValue);
            if (min > 0) dp.getDatePicker().setMinDate(min);
            if (max > 0 && max >= min) dp.getDatePicker().setMaxDate(max);
            dp.setOnCancelListener(x -> cancel.run());
            dp.setOnDismissListener(x -> { if (p.type != DateTimePrompt.Type.DATETIME_LOCAL) cancel.run(); });
            dp.show();
            return r;
        }

        /** A site's own sign-in box (HTTP authentication, for example a router page). Nothing is stored. */
        @Override public GeckoResult<PromptResponse> onAuthPrompt(GeckoSession s, AuthPrompt p) {
            if (closing()) return GeckoResult.fromValue(p.dismiss());
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            float dp = getResources().getDisplayMetrics().density;
            LinearLayout box = new LinearLayout(GeckoBrowserActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding((int) (20 * dp), 0, (int) (20 * dp), 0);
            boolean passwordOnly = (p.authOptions.flags & AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD) != 0;
            EditText user = new EditText(GeckoBrowserActivity.this);
            user.setHint("Username"); user.setSingleLine(true); user.setSaveEnabled(false);
            if (p.authOptions.username != null) user.setText(p.authOptions.username);
            EditText pass = new EditText(GeckoBrowserActivity.this);
            pass.setHint("Password"); pass.setSingleLine(true); pass.setSaveEnabled(false);
            pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            if (!passwordOnly) box.addView(user);
            box.addView(pass);
            String site = Uri.parse(p.authOptions.uri == null ? "" : p.authOptions.uri).getHost();
            new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle("Sign in to " + (site == null ? "this site" : site))
                    .setMessage(p.message == null || p.message.isEmpty() ? "This site asks for a username and password." : p.message)
                    .setView(box)
                    .setNegativeButton("Cancel", (d, w) -> r.complete(p.dismiss()))
                    .setPositiveButton("Sign in", (d, w) -> r.complete(passwordOnly ? p.confirm(pass.getText().toString())
                            : p.confirm(user.getText().toString(), pass.getText().toString())))
                    .setOnCancelListener(d -> r.complete(p.dismiss())).show();
            return r;
        }

        @Override public GeckoResult<PromptResponse> onAlertPrompt(GeckoSession s, AlertPrompt p) {
            if (closing()) return GeckoResult.fromValue(p.dismiss());
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle(p.title).setMessage(p.message)
                    .setPositiveButton("OK", (d, w) -> r.complete(p.dismiss()))
                    .setOnCancelListener(d -> r.complete(p.dismiss())).show();
            return r;
        }
        @Override public GeckoResult<PromptResponse> onButtonPrompt(GeckoSession s, ButtonPrompt p) {
            if (closing()) return GeckoResult.fromValue(p.dismiss());
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle(p.title).setMessage(p.message)
                    .setPositiveButton("OK", (d, w) -> r.complete(p.confirm(ButtonPrompt.Type.POSITIVE)))
                    .setNegativeButton("Cancel", (d, w) -> r.complete(p.confirm(ButtonPrompt.Type.NEGATIVE)))
                    .setOnCancelListener(d -> r.complete(p.dismiss())).show();
            return r;
        }
        @Override public GeckoResult<PromptResponse> onTextPrompt(GeckoSession s, TextPrompt p) {
            if (closing()) return GeckoResult.fromValue(p.dismiss());
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            EditText input = new EditText(GeckoBrowserActivity.this);
            input.setSingleLine(true);
            if (p.defaultValue != null) input.setText(p.defaultValue);
            new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle(p.title).setMessage(p.message).setView(input)
                    .setPositiveButton("OK", (d, w) -> r.complete(p.confirm(input.getText().toString())))
                    .setNegativeButton("Cancel", (d, w) -> r.complete(p.dismiss()))
                    .setOnCancelListener(d -> r.complete(p.dismiss())).show();
            return r;
        }
        @Override public GeckoResult<PromptResponse> onChoicePrompt(GeckoSession s, ChoicePrompt p) {
            if (closing()) return GeckoResult.fromValue(p.dismiss());
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            List<ChoicePrompt.Choice> flat = new ArrayList<>();
            for (ChoicePrompt.Choice c : p.choices) {
                if (c.items != null) { for (ChoicePrompt.Choice i : c.items) if (!i.separator) flat.add(i); }
                else if (!c.separator) flat.add(c);
            }
            if (flat.isEmpty()) return GeckoResult.fromValue(p.dismiss());
            String[] labels = new String[flat.size()];
            boolean[] checked = new boolean[flat.size()];
            int selected = -1;
            for (int i = 0; i < flat.size(); i++) {
                labels[i] = flat.get(i).label; checked[i] = flat.get(i).selected;
                if (checked[i] && selected < 0) selected = i;
            }
            AlertDialog.Builder b = new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle(p.title);
            if (p.type == ChoicePrompt.Type.MULTIPLE) {
                b.setMultiChoiceItems(labels, checked, (d, w, v) -> checked[w] = v)
                        .setPositiveButton("OK", (d, w) -> {
                            List<String> ids = new ArrayList<>();
                            for (int i = 0; i < flat.size(); i++) if (checked[i]) ids.add(flat.get(i).id);
                            r.complete(p.confirm(ids.toArray(new String[0])));
                        });
            } else {
                b.setSingleChoiceItems(labels, selected, (d, w) -> {
                    if (flat.get(w).disabled) return;
                    d.dismiss();
                    r.complete(p.confirm(flat.get(w)));
                });
            }
            b.setOnCancelListener(d -> r.complete(p.dismiss()));
            b.show();
            return r;
        }
        @Override public GeckoResult<PromptResponse> onPopupPrompt(GeckoSession s, PopupPrompt p) {
            if (on("block_popups", true)) {
                Tab owner = tabOf(s);
                if (owner == null || !owner.priv) statPopups++;   // private tabs leave no trace, as for new windows
                popupBlocked();
                return GeckoResult.fromValue(p.confirm(AllowOrDeny.DENY));
            }
            return GeckoResult.fromValue(p.confirm(AllowOrDeny.ALLOW));
        }
        @Override public GeckoResult<PromptResponse> onFilePrompt(GeckoSession s, FilePrompt p) {
            if (fileResult != null) return GeckoResult.fromValue(p.dismiss());
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            String type = "*/*";
            if (p.mimeTypes != null && p.mimeTypes.length == 1 && p.mimeTypes[0] != null && p.mimeTypes[0].contains("/")) type = p.mimeTypes[0];
            pick.setType(type);
            if (p.mimeTypes != null && p.mimeTypes.length > 1) pick.putExtra(Intent.EXTRA_MIME_TYPES, p.mimeTypes);
            if (p.type == FilePrompt.Type.MULTIPLE) pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            fileResult = new GeckoResult<>(ui);
            filePrompt = p;
            try { startActivityForResult(Intent.createChooser(pick, "Choose a file"), REQ_FILE); }
            catch (Exception e) { GeckoResult<PromptResponse> r = fileResult; fileResult = null; filePrompt = null; return GeckoResult.fromValue(p.dismiss()); }
            return fileResult;
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == BookmarkTransfer.IMPORT || req == BookmarkTransfer.EXPORT) {
            pickingBookmarks = false;
            updatePip();
            BookmarkTransfer.finish(this, req, res, data, new BookmarkTransfer.Shelf() {
                public org.json.JSONArray read() { return rows("bookmarks"); }
                public boolean save(org.json.JSONArray merged) {
                    return prefs.edit().putString("bookmarks", merged.toString()).commit();
                }
            }, this::notifyPanel);
            return;
        }
        super.onActivityResult(req, res, data);
        if (req == REQ_UNLOCK) {
            unlocking = false;
            lockPromptPending = false;
            if (res == RESULT_OK) uncover();
            return;
        }
        if (req == REQ_PLAYER) { nativeOpen = false; returnYoutube(data); updatePip(); return; }
        if (req == GeckoUpdate.SAVE) { updates.save(this, res == RESULT_OK && data != null ? data.getData() : null); return; }
        if (req == StyleExtensions.PICK) { if (res == RESULT_OK && data != null) extensions.load(data.getData()); return; }
        if (req == REQ_FILE && fileResult != null) {
            GeckoResult<GeckoSession.PromptDelegate.PromptResponse> r = fileResult;
            GeckoSession.PromptDelegate.FilePrompt p = filePrompt;
            fileResult = null; filePrompt = null;
            if (res != RESULT_OK || data == null) { r.complete(p.dismiss()); return; }
            try {
                if (data.getClipData() != null && p.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE) {
                    ClipData c = data.getClipData();
                    Uri[] uris = new Uri[c.getItemCount()];
                    for (int i = 0; i < uris.length; i++) uris[i] = c.getItemAt(i).getUri();
                    r.complete(p.confirm(this, uris));
                } else if (data.getData() != null) r.complete(p.confirm(this, data.getData()));
                else r.complete(p.dismiss());
            } catch (Exception e) { r.complete(p.dismiss()); }
            return;
        }
        if (req == REQ_VOICE && res == RESULT_OK && data != null) {
            ArrayList<String> said = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (said != null && !said.isEmpty()) go(said.get(0));
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE) {
            Runnable r = storageWaiting; InputStream b = storageBody;
            storageWaiting = null; storageBody = null;
            boolean ok = grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (ok && r != null) r.run();
            else { if (b != null) closeQuietly(b); if (r != null) toast("Downloads need permission to use the Downloads folder"); }
            return;
        }
        if (requestCode != REQ_PERMS || androidPermissionCallback == null) return;
        boolean granted = grantResults.length > 0;
        if (permissions != null) for (String p : permissions) if (blockedAndroidPermission(p)) granted = false;
        for (int v : grantResults) if (v != android.content.pm.PackageManager.PERMISSION_GRANTED) granted = false;
        if (granted) androidPermissionCallback.grant(); else androidPermissionCallback.reject();
        androidPermissionCallback = null;
    }

    // ================= settings → Gecko =================

    boolean on(String key, boolean def) { return prefs.getBoolean(key, BuildConfig.LAB ? LabPrivacy.defaultBoolean(key, def) : def); }

    // ================= Brave-style options =================

    /** Adblock-only mode: keeps ad blocking, drops privacy protections (only while Shields are on). */
    boolean adblockOnly() { return on("adblock_only", false) && level > 0; }

    /** The Strict privacy profile as it applies now (Adblock-only mode switches it off). */
    boolean strictOn() { return on("strict_privacy", true) && !adblockOnly(); }

    static boolean onion(String h) { return h != null && h.toLowerCase(Locale.ROOT).endsWith(".onion"); }

    private void onionOutsideTor(String address) {
        if (isFinishing() || isDestroyed()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Onion site")
                .setNegativeButton("Cancel", null);
        if (on("tor_private", false)) {
            b.setMessage("Onion sites open only in private tabs, which go through Tor.")
                    .setPositiveButton("Open in private tab", (d, w) -> newTab(address, true));
        } else {
            b.setMessage("Onion sites need Tor. Turn on \"Tor for private tabs\" in Settings (it needs the free Orbot app), then open the address in a private tab.");
        }
        b.show();
    }

    private String siteBase(String host) {
        String c = SiteDomains.canonical(host == null ? "" : host);
        return c.isEmpty() ? "" : SiteDomains.base(c);
    }

    private JSONObject forgetSites() {
        try { return new JSONObject(prefs.getString("forget_sites", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    /** "Forget me when I close this site": this site's own choice, or the default for every site. */
    boolean forgetSite(String host) {
        String b = siteBase(host);
        if (b.isEmpty()) return false;
        JSONObject m = forgetSites();
        return m.has(b) ? m.optBoolean(b) : on("forget_all", false);
    }

    private void setForgetSite(String host, boolean v) {
        String b = siteBase(host);
        if (b.isEmpty()) return;
        JSONObject m = forgetSites();
        try {
            if (v == on("forget_all", false)) m.remove(b); else m.put(b, v);
            while (m.length() > 500) m.remove(m.keys().next());
        } catch (Exception ignored) { }
        prefs.edit().putString("forget_sites", m.toString()).apply();
    }

    /** When no regular tab shows the site any more, clear its cookies, site storage, sign-ins and cache. */
    private void maybeForget(String host) {
        if (!forgetSite(host)) return;
        String b = siteBase(host);
        ui.postDelayed(() -> {
            if (isDestroyed() || runtime == null || !forgetSite(host)) return;
            for (Tab o : tabs) if (!o.priv && o.host != null && b.equals(siteBase(o.host))) return;
            forgetNow(b);
        }, 1500);
    }

    private void forgetNow(String base) {
        long flags = StorageController.ClearFlags.COOKIES | StorageController.ClearFlags.DOM_STORAGES
                | StorageController.ClearFlags.AUTH_SESSIONS | StorageController.ClearFlags.ALL_CACHES;
        try {
            runtime.getStorageController().clearDataFromBaseDomain(base, flags).then(v -> {
                android.util.Log.i("NepalBrowserGecko", "forgot site data");
                return null;
            }, e -> { android.util.Log.w("NepalBrowserGecko", "forget site failed"); return null; });
        } catch (Throwable e) { android.util.Log.w("NepalBrowserGecko", "forget site failed"); }
    }

    /** At start-up: sites set to be forgotten that no restored tab shows (the app may have been closed first). */
    private void forgetClosedSites() {
        JSONObject m = forgetSites();
        java.util.Set<String> open = new java.util.HashSet<>();
        for (Tab o : tabs) if (!o.priv && o.host != null) open.add(siteBase(o.host));
        java.util.Iterator<String> it = m.keys();
        while (it.hasNext()) { String b = it.next(); if (m.optBoolean(b) && !open.contains(b)) forgetNow(b); }
    }

    /** How many days of history to keep (0 = until you delete it). */
    int historyDays() { return Math.max(0, prefs.getInt("history_days", 0)); }

    private void pruneHistory() {
        int days = historyDays();
        if (days <= 0) return;
        long oldest = System.currentTimeMillis() - days * 86400000L;
        JSONArray old = rows("history"), next = new JSONArray();
        for (int i = 0; i < old.length(); i++) { JSONObject o = old.optJSONObject(i); if (o != null && o.optLong("t", 0) >= oldest) next.put(o); }
        if (next.length() != old.length()) prefs.edit().putString("history", next.toString()).apply();
    }

    static final String[] WEBRTC_POLICIES = {"default", "default_public_and_private_interfaces", "default_public_interface_only", "disable_non_proxied_udp"};

    String webrtcPolicy() {
        String p = prefs.getString("webrtc_policy", BuildConfig.LAB ? "disable_non_proxied_udp" : "default");
        for (String w : WEBRTC_POLICIES) if (w.equals(p)) return p;
        return "default";
    }

    private CookiePolicy.Mode cookieMode(boolean privateMode) {
        return CookiePolicy.choose(privateMode, adblockOnly(), strictOn(), on("block_3p", true),
                cur != null && cur.extraCookieBlock, level);
    }

    private static int cookieEngineValue(CookiePolicy.Mode mode) {
        switch (mode) {
            case FIRST_PARTY: return ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY;
            case PARTITIONED: return ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS;
            case NON_TRACKERS: return ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS;
            default: return ContentBlocking.CookieBehavior.ACCEPT_ALL;
        }
    }

    private void applyRuntime() {
        GeckoRuntimeSettings s = runtime.getSettings();
        ContentBlocking.Settings cb = s.getContentBlocking();
        // Gecko's own tracking protection runs under the release's Shields levels: default lists from Standard,
        // strict lists from Aggressive up. The release's lists and rules are applied by the page tools extension.
        boolean strict = strictOn();
        if (adblockOnly()) {
            // Adblock-only mode (as Brave's): Gecko blocks only its ad category; no tracker, social or fingerprint lists.
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT);
            cb.setAntiTracking(ContentBlocking.AntiTracking.AD);
            cb.setStrictSocialTrackingProtection(false);
        } else if (!strict && level <= 0) {
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.NONE);
            cb.setAntiTracking(ContentBlocking.AntiTracking.NONE);
            cb.setStrictSocialTrackingProtection(false);
        } else if (!strict && level == 1) {
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT);
            cb.setAntiTracking(ContentBlocking.AntiTracking.DEFAULT | ContentBlocking.AntiTracking.STP
                    | ContentBlocking.AntiTracking.CRYPTOMINING | ContentBlocking.AntiTracking.FINGERPRINTING);
            cb.setStrictSocialTrackingProtection(false);
        } else {
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT);
            // The engine's "content" list also holds hosts that ordinary sites need: Google Fonts, jQuery and other script
            // libraries, maps, YouTube and Vimeo players, Google sign-in. Firefox's Strict mode leaves it out. Extreme uses it.
            int categories = ContentBlocking.AntiTracking.STRICT | ContentBlocking.AntiTracking.STP;
            cb.setAntiTracking(level >= Shields.EXTREME ? categories : categories & ~ContentBlocking.AntiTracking.CONTENT);
            cb.setStrictSocialTrackingProtection(true);
        }
        cb.setCookieBehavior(cookieEngineValue(cookieMode(false)));
        cb.setCookieBehaviorPrivateMode(cookieEngineValue(cookieMode(true)));
        cb.setSafeBrowsing(on("safe_browsing", true) ? ContentBlocking.SafeBrowsing.DEFAULT : ContentBlocking.SafeBrowsing.NONE);
        LabPrivacy.engineTracking(cb, strict || level > 0 && !adblockOnly());
        cb.setQueryParameterStrippingEnabled(on("strip_tracking", true));
        cb.setQueryParameterStrippingPrivateBrowsingEnabled(on("strip_tracking", true));
        s.setGlobalPrivacyControl(on("gpc", true));
        s.setJavaScriptEnabled(on("js", true));
        // Saved user choices take precedence over the new HTTPS-only default.
        s.setAllowInsecureConnections(on("https_only", true) ? GeckoRuntimeSettings.HTTPS_ONLY : GeckoRuntimeSettings.ALLOW_ALL);
        if (enginePrivacy != null) enginePrivacy.apply(on("tor_private", false) ? "system" : prefs.getString("privacy_dns", "default"), on("fingerprint_guard", false) && !adblockOnly(), strict, on("extreme_fingerprint", false) && strict, optionalTargets());
        if (enginePrivacy != null && !enginePrivacy.dnsStatus().equals(dnsLogged)) android.util.Log.i("NepalBrowserGecko", "dns " + (dnsLogged = enginePrivacy.dnsStatus()));
        hardwarePrivacy.apply(on("hardware_lockdown", false), () -> { if (!isDestroyed() && !isFinishing()) notifyPanel(); });
        Runnable repaint = () -> { if (!isDestroyed() && !isFinishing()) notifyPanel(); };
        referrerGuard.apply(on("referrer_trim", true), repaint);
        speculationGuard.apply(on("limit_prefetch", true), repaint);
        hardenedGuard.apply(on("safer_js", false), repaint);
        s.setPreferredColorScheme(on("dark_pages", true) ? GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM : GeckoRuntimeSettings.COLOR_SCHEME_LIGHT);
        s.setAutomaticFontSizeAdjustment(false);
        s.setFontSizeFactor(Math.max(50, Math.min(200, prefs.getInt("text_zoom", 100))) / 100f);
        s.setForceUserScalableEnabled(on("zoom_all", false));
    }

    /** Same rule as the release: Shields are on for a site unless the level is Off or the site was switched off. */
    private boolean siteOn(String h) {
        return h == null || Shields.onFor(this, h);
    }

    // Keep Gecko's own protection in agreement with the native filtering policy.
    // This never turns off Safe Browsing, HTTPS checks, or global cookie settings.
    private void syncTracking(Tab t, String host) {
        if (t == null) return;
        boolean paused = host != null && host.equals(t.pausedHost)
                && android.os.SystemClock.elapsedRealtime() < t.pauseUntil;
        t.session.getSettings().setUseTrackingProtection(strictOn() || (level > 0 && siteOn(host) && !paused));
    }

    private void setSite(String h, boolean onNow) { Shields.setSite(this, h, onNow); pushConfig(); }

    /** Shields protect this page (the release's protectedPage). */
    boolean protectedPage(Tab t) {
        return level > 0 && t != null && t.host != null && !t.paused() && Shields.onFor(this, t.host);
    }

    private void updateScreenOn() {
        boolean keep = on("keep_screen", true) && cur != null && cur.playing;
        if (keep) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ================= data =================

    private JSONArray rows(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private boolean has(String key, String u) {
        if (u == null) return false;
        JSONArray a = rows(key);
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && u.equals(o.optString("url"))) return true; }
        return false;
    }

    private void record(String key, String title, String u, int max) {
        if (u == null || !(u.startsWith("http://") || u.startsWith("https://"))) return;
        JSONArray old = rows(key), next = new JSONArray();
        try {
            JSONObject item = new JSONObject();
            item.put("title", title == null || title.isEmpty() ? u : title); item.put("url", u); item.put("t", System.currentTimeMillis());
            next.put(item);
            long oldest = "history".equals(key) && historyDays() > 0 ? System.currentTimeMillis() - historyDays() * 86400000L : 0;
            for (int i = 0; i < old.length() && next.length() < max; i++) {
                JSONObject o = old.optJSONObject(i);
                if (o != null && !u.equals(o.optString("url")) && o.optLong("t", Long.MAX_VALUE) >= oldest) next.put(o);
            }
            prefs.edit().putString(key, next.toString()).apply();
            if (!"history".equals(key) || NepalSync.kind(this, "hist")) NepalSync.changed(this);
        } catch (Exception ignored) { }
    }

    private void removeRow(String key, String u) {
        if ("bookmarks".equals(key) || "quick".equals(key) || "history".equals(key)) NepalSync.removed(this, key, u);
        JSONArray old = rows(key), next = new JSONArray();
        for (int i = 0; i < old.length(); i++) { JSONObject o = old.optJSONObject(i); if (o != null && !o.optString("url").equals(u)) next.put(o); }
        prefs.edit().putString(key, next.toString()).apply();
    }

    private void saveStats() {
        prefs.edit().putLong("stat_blocked", statBlocked).putLong("stat_popups", statPopups)
                .putLong("stat_https", statHttps).putLong("stat_params", statParams).apply();
    }

    private void saveSession() { saveSession(false); }
    private void saveSession(boolean durable) {
        if (prefs == null || exiting) return;
        if (!on("restore_tabs", on("save_history", true))) { prefs.edit().remove("session").remove("session_titles").apply(); return; }
        StringBuilder b = new StringBuilder(), names = new StringBuilder();
        int selected = 0, index = 0;
        long newest = -1;
        for (Tab t : tabs) {
            String keptUrl = t.attachmentUrl != null ? t.lastPageUrl : t.url;
            String keptTitle = t.attachmentUrl != null ? t.lastPageTitle : t.title;
            if (t.priv || t.home || keptUrl == null || keptUrl.isEmpty()) continue;
            // When the selected tab was download-only, return to the latest ordinary page.
            if (t == cur || t.studioUsed > newest && (cur == null || cur.priv || cur.home || cur.attachmentUrl != null && cur.lastPageUrl.isEmpty())) { selected = index; newest = t.studioUsed; }
            b.append(keptUrl).append('\n');
            String name = keptTitle == null || keptTitle.equals(keptUrl) ? "" : keptTitle.replaceAll("[\\r\\n]+", " ").trim();
            names.append(name.length() > 200 ? name.substring(0, 200) : name).append('\n');
            index++;
        }
        SharedPreferences.Editor ed = prefs.edit().putString("session", b.toString()).putString("session_titles", names.toString()).putInt("session_index", selected);
        if (durable) ed.commit(); else ed.apply();
    }

    private boolean restoreSession(boolean deferSelection) {
        if (!on("restore_tabs", on("save_history", true))) return false;
        String s = prefs.getString("session", "");
        if (s.trim().isEmpty()) return false;
        String[] urls = s.trim().split("\n");
        String[] names = prefs.getString("session_titles", "").split("\n", -1);
        boolean named = names.length == urls.length + 1;          // written together; anything else is from an older version
        int sel = Math.max(0, Math.min(urls.length - 1, prefs.getInt("session_index", 0)));
        for (int k = 0; k < urls.length; k++) {
            String u = urls[k];
            if (!(u.startsWith("http://") || u.startsWith("https://"))) continue;
            Tab t = makeTab(false, false);  // open only the tab the user selects
            t.home = false; t.url = u; t.host = host(u); t.title = named && !names[k].isEmpty() ? names[k] : u; t.pending = u; t.restoringTab = true;
            tabs.add(t);
        }
        if (tabs.isEmpty()) return false;
        // A cold external link (or a recreated pending launch) selects its own
        // tab next. Do not start a restored page's Gecko session at the same
        // time, especially on an upgrade or a memory-constrained phone.
        if (deferSelection) return true;
        if (safeStart) {
            // Preserve all prior tabs but avoid automatically reloading a page after interrupted startup.
            newTab(null, false);
            toast("Recovery start: previous tabs are saved. Open one when ready.");
        } else select(tabs.get(Math.min(sel, tabs.size() - 1)));
        return true;
    }

    /** YouTube page clean-up switches as bits for media.js: Shorts 1, recommended 2, comments 4, thumbnails 8. */
    int ytHideMask() {
        return (on("yt_hide_shorts", false) ? 1 : 0) | (on("yt_hide_recs", false) ? 2 : 0)
                | (on("yt_hide_comments", false) ? 4 : 0) | (on("yt_hide_thumbs", false) ? 8 : 0);
    }

    /** Delete browsing data with a time range. Gecko clears cookies, cache and permissions for all time. */
    private void clearRange(boolean cookies, boolean cache, boolean history, boolean perms, int hours) {
        boolean wholeHistory = history;
        if (history && hours > 0) {
            long from = System.currentTimeMillis() - hours * 3600000L;
            syncForgetHistory(from);
            JSONArray old = rows("history"), next = new JSONArray();
            for (int i = 0; i < old.length(); i++) { JSONObject o = old.optJSONObject(i); if (o != null && o.optLong("t", 0) < from) next.put(o); }
            prefs.edit().putString("history", next.toString()).apply();
            closed.clear();
            wholeHistory = false;
        }
        final boolean others = cookies || cache || wholeHistory;
        if (perms) runtime.getStorageController().clearData(StorageController.ClearFlags.PERMISSIONS | StorageController.ClearFlags.SITE_SETTINGS)
                .then(v -> { if (!others) ui.post(() -> toast("Site permissions deleted")); return null; },
                      e -> { ui.post(() -> toast("Could not delete site permissions")); return null; });
        if (others) clearData(cookies, cache, wholeHistory);
        else if (!perms) toast("History deleted for the selected time");
        notifyPanel();
    }

    /** History deleted on this phone (from a time on) is deleted on your other phones too, when history syncs. */
    private void syncForgetHistory(long from) {
        if (!NepalSync.on(this) || !NepalSync.kind(this, "hist")) return;
        JSONArray a = rows("history");
        java.util.List<String> urls = new java.util.ArrayList<>();
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optLong("t", 0) >= from) urls.add(o.optString("url")); }
        NepalSync.removedAll(this, "history", urls);
    }

    private void clearData(boolean cookies, boolean cache, boolean history) {
        if (history) syncForgetHistory(0);
        clearStudioPreviews();
        long flags = 0;
        if (cookies) flags |= StorageController.ClearFlags.COOKIES | StorageController.ClearFlags.AUTH_SESSIONS | StorageController.ClearFlags.DOM_STORAGES;
        if (cache) flags |= StorageController.ClearFlags.ALL_CACHES;
        if (history) {
            prefs.edit().remove("history").apply();
            closed.clear();
            for (Tab t : tabs) if (t.session.isOpen()) t.session.purgeHistory();
        }
        if (flags == 0) { toast("History cleared"); notifyPanel(); return; }
        runtime.getStorageController().clearData(flags).then(v -> { ui.post(() -> toast("Browsing data cleared")); return null; },
                e -> { ui.post(() -> toast("Could not clear all browsing data")); return null; });
    }

    private void burn() {
        // "Delete all browsing data" is for this phone: sync is turned off first, so it does not empty your other phones.
        if (NepalSync.on(this)) NepalSync.off(this);
        clearStudioPreviews();
        if (fullscreen) setFullscreen(false);
        clearPageFullscreen();
        if (mediaTab != null) mediaGone(mediaTab);
        stage.removeAllViews();                     // only the pages: the panel, download button and video tools stay
        for (Tab t : tabs) closeSession(t);
        tabs.clear(); cur = null; closed.clear(); extTabs.clear();
        prefs.edit().remove("history").remove("bookmarks").remove("session").remove("session_titles").apply();
        // Offline pages too, as the button says (their list and the saved files were left behind before).
        savedId = null; savedHtml = null; savedTitle = null;
        runtime.getStorageController().clearData(StorageController.ClearFlags.ALL).then(v -> {
            finishBurn(true); return null;
        }, e -> { finishBurn(false); return null; });
    }

    private void finishBurn(boolean engineCleared) {
        io.execute(() -> {
            boolean offlineCleared = Store.clear(this, "offline.txt");
            File directory = new File(getFilesDir(), "offline");
            File[] saved = directory.listFiles();
            if (saved != null) {
                for (File file : saved) if (!file.delete() && file.exists()) offlineCleared = false;
            } else if (directory.exists()) {
                offlineCleared = false;
            }
            final boolean completed = engineCleared && offlineCleared;
            ui.post(() -> {
                toast(completed ? "All browsing data deleted" : "Some browsing data could not be deleted");
                if (cur == null) newTab(null, false);
            });
        });
    }

    private void refreshToday() {
        new Thread(() -> {
            String s = "";
            try {
                Patro p = Patro.get(this);
                int n = p.today(this);
                if (p.inRange(n)) {
                    s = Patro.WEEK_NE[p.weekday(n)] + ", " + p.bsText(n) + " · " + p.tithi(n);
                    String ev = p.event(n, true);
                    if (ev != null) s += " · " + ev;
                }
            } catch (Throwable ignored) { }
            String text = s;
            ui.post(() -> { todayText = text; if ("home".equals(panelMode)) notifyPanel(); });
            ui.postDelayed(this::refreshToday, Patro.msToMidnight(this));
        }, "patro").start();
    }

    // ================= downloads =================

    private AlertDialog downloadPrompt;
    private InputStream confirmingDownloadBody;

    private void saveResponse(WebResponse response, boolean priv) {
        if (exiting || isFinishing() || isDestroyed()) { closeQuietly(response.body); return; }
        if (priv) { toast("Downloads are blocked in private tabs"); closeQuietly(response.body); return; }
        String filename = dispositionName(header(response, "content-disposition"));
        if (filename == null) filename = Uri.parse(response.uri).getLastPathSegment();
        String mime = header(response, "content-type");
        long total = -1;
        try { String len = header(response, "content-length"); if (len != null) total = Long.parseLong(len.trim()); } catch (Exception ignored) { }
        final String name = withExtension(safeName(filename), mime);
        if (response.body == null) { toast("This download could not be saved"); return; }
        final InputStream body = steady(response.body, response.statusCode, total, header(response, "content-encoding"), header(response, "accept-ranges"),
                header(response, "etag"), header(response, "last-modified"), response.uri, null, true, engineSource(runtime, response.uri));
        if (downloadPrompt != null) {
            closeQuietly(body);
            toast("Finish the current download prompt, then try this link again");
            return;
        }
        final long size = total;
        confirmingDownloadBody = body;
        AlertDialog prompt = new AlertDialog.Builder(this).setTitle("Download file?")
                .setMessage(name + (size > 0 ? "\n" + Downloads.bytes(size) : ""))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Download", (d, w) -> {
                    if (confirmingDownloadBody != body) return;
                    confirmingDownloadBody = null; // The transfer now owns the stream.
                    writeDownload(body, name, mime, size);
                }).create();
        downloadPrompt = prompt;
        prompt.setOnDismissListener(d -> {
            if (confirmingDownloadBody == body) {
                confirmingDownloadBody = null;
                closeQuietly(body);
            }
            if (downloadPrompt == prompt) downloadPrompt = null;
        });
        prompt.show();
    }

    /** A download that the site can continue: it can be paused, and a dropped connection does not end it. */
    private InputStream steady(InputStream body, int status, long total, String encoding, String ranges, String etag, String modified,
                               String address, String referer, boolean byEngine, SteadyBody.Source source) {
        String validator = address != null && address.matches("(?i)^https?://.*") ? SteadyBody.validator(status, total, encoding, ranges, etag, modified) : null;
        if (validator == null) return body;
        InputStream first = on("parallel_downloads", false) ? FastBody.around(body, total, validator, source) : body;
        SteadyBody steady = new SteadyBody(first, 0, total, validator, source, on("resume_downloads", true), HeldBody.WAITS);
        steady.address = address; steady.referer = referer; steady.byEngine = byEngine;
        return steady;
    }

    private static void sameSafety(String first, String now, InputStream body) throws java.io.IOException {
        if (!first.regionMatches(true, 0, "https:", 0, 6) || now != null && now.regionMatches(true, 0, "https:", 0, 6)) return;
        closeQuietly(body);
        throw new HeldBody.Gone("The site no longer uses a secure connection for this file");
    }

    /** The rest of a file through the engine, so the site gets the same cookies, DNS and proxy as before. */
    private static SteadyBody.Source engineSource(GeckoRuntime engine, String address) {
        return (from, to, validator) -> {
            WebResponse r;
            try {
                r = new GeckoWebExecutor(engine).fetch(new WebRequest.Builder(address).header("Range", SteadyBody.range(from, to))
                        .header("If-Range", validator).header("Accept-Encoding", "identity").cacheMode(WebRequest.CACHE_MODE_NO_STORE).build()).poll(30000);
            } catch (Throwable e) { throw new java.io.IOException("No connection"); }
            if (r == null) throw new java.io.IOException("No connection");
            sameSafety(address, r.uri, r.body);
            return new SteadyBody.Part(SteadyBody.plain(header(r, "content-encoding")) ? r.statusCode : 416, header(r, "content-range"), r.body);
        };
    }

    /** The rest of a video file that the app itself asked for, with the same page as referrer. */
    private static SteadyBody.Source fileSource(String address, String referer) {
        return (from, to, validator) -> {
            HttpURLConnection c = HlsStream.connect(address, referer, agent(), from, to, validator);
            int code = c.getResponseCode();
            InputStream rest = code < 400 ? c.getInputStream() : null;
            if (rest == null) c.disconnect();
            sameSafety(address, c.getURL().toString(), rest);
            return new SteadyBody.Part(SteadyBody.plain(c.getContentEncoding()) ? code : 416, c.getHeaderField("Content-Range"), rest);
        };
    }

    private long popupToastAt;
    /** One short notice for a burst of pop-ups (a page can try dozens), naming the switch that allows them. */
    private void popupBlocked() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - popupToastAt < 4000) return;
        popupToastAt = now;
        toast("Pop-up blocked · allow them in Menu → Block pop-ups");
        if ("shields".equals(panelMode)) notifyPanel();
    }

    private Tab tabOf(GeckoSession s) {
        for (Tab t : tabs) if (t.session == s) return t;
        return null;
    }

    /**
     * The file name a server gives in Content-Disposition. filename*= (RFC 6266/5987, percent-encoded, with a
     * charset and an optional language) wins over the plain filename=, which is used as written.
     */
    static String dispositionName(String d) {
        if (d == null) return null;
        java.util.regex.Matcher star = java.util.regex.Pattern.compile("(?i)filename\\*\\s*=\\s*([^';]*)'[^']*'([^;]+)").matcher(d);
        if (star.find()) {
            try {
                String cs = star.group(1).trim().isEmpty() ? "UTF-8" : star.group(1).trim();
                String v = java.net.URLDecoder.decode(star.group(2).trim().replace("+", "%2B"), cs);
                if (!v.trim().isEmpty()) return v.trim();
            } catch (Exception ignored) { }
        }
        java.util.regex.Matcher plain = java.util.regex.Pattern.compile("(?i)(?:^|;)\\s*filename\\s*=\\s*(\"([^\"]*)\"|[^;]+)").matcher(d);
        if (plain.find()) {
            String v = plain.group(2) != null ? plain.group(2) : plain.group(1);
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return null;
    }

    /** "download" + video/mp4 → "download.mp4": a file without an ending cannot be opened by other apps. */
    static String withExtension(String name, String mime) {
        if (mime == null || name.matches(".*\\.[A-Za-z0-9]{1,5}")) return name;
        String type = mime.split(";")[0].trim().toLowerCase(Locale.ROOT);
        String ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type);
        if (ext == null && "video/mp2t".equals(type)) ext = "ts";
        return ext == null ? name : name + "." + ext;
    }

    private static String header(WebResponse r, String name) {
        if (r.headers == null) return null;
        for (java.util.Map.Entry<String, String> e : r.headers.entrySet())
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) return e.getValue();
        return null;
    }

    private static String safeName(String n) {
        if (n == null || n.trim().isEmpty()) n = "download";
        n = n.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (n.isEmpty() || n.equals(".") || n.equals("..")) n = "download";
        return n.length() > 120 ? n.substring(n.length() - 120) : n;
    }

    private Runnable storageWaiting;
    private InputStream storageBody;

    private String savedName(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) { String n = c.getString(0); return n == null || n.isEmpty() ? null : n; }
        } catch (Exception ignored) { }
        return null;
    }

    private OutputStream downloadSink(OutputStream raw) throws java.io.IOException {
        if (raw == null) throw new java.io.IOException("Storage unavailable");
        return on("buffer_downloads", true) ? new java.io.BufferedOutputStream(raw, 256 * 1024) : raw;
    }

    private void writeDownload(InputStream body, String name, String mime, long total) {
        // Preserve extensions in MediaStore; in particular a generic server MIME must not hide APKs.
        String given = mime == null ? "application/octet-stream" : mime.split(";")[0].trim();
        int dot = name.lastIndexOf('.');
        String byName = dot > 0 ? android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(Locale.ROOT)) : null;
        final String type = Downloads.isApkName(name) ? Downloads.APK : byName != null ? byName : given;
        // MediaStore.Downloads exists from Android 10. Android 8 and 9 (this app supports 8.0 and newer) save to the
        // public Downloads folder with the storage permission, then let the media scanner list the file.
        if (Build.VERSION.SDK_INT < 29) {
            if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                if (storageWaiting != null) {
                    closeQuietly(body);
                    toast("Finish the storage permission prompt, then try this download again");
                    return;
                }
                storageBody = body;
                storageWaiting = () -> writeDownload(body, name, mime, total);
                try {
                    requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
                } catch (RuntimeException e) {
                    storageBody = null; storageWaiting = null;
                    closeQuietly(body);
                    toast("Could not request storage permission");
                }
                return;
            }
            legacyDownload(body, name, type, total);
            return;
        }
        DownloadStore.Entry entry = DownloadStore.start(this, name, type, total);
        DownloadStore.follow(entry, body);
        downloadBanner.start(name, () -> new DownloadBanner.Snapshot(entry.title, entry.state,
                entry.done, entry.total, 0, DownloadStore.detail(entry)));
        DownloadService.begin(this);
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            java.io.File part = null;
            try {
                part = PrivateDownloadParts.create(app, entry, total);
                DownloadStore.keepPrivate(app, entry, body, part);
                long expected = body instanceof SteadyBody ? ((SteadyBody)body).total : -1L;
                PrivateDownloadParts.append(app, entry, part, body, expected, false);
                DownloadStore.markReady(app, entry, part.length());
                PrivateDownloadParts.publish(app, entry, part);
                say(app, "Saved to Downloads/Nepal Browser/" + entry.title);
            } catch (Throwable e) {
                closeQuietly(body);
                if (DownloadStore.keepsPart(entry, e)) { keepInterrupted(app,entry,e); return; }
                if (PrivateDownloadParts.isPrivate(entry.part)) PrivateDownloadParts.discard(app, entry);
                else if (part != null) part.delete();
                entry.part = null;
                entry.error = entry.cancel ? "Cancelled" : (e.getMessage() == null ? "Download failed" : e.getMessage());
                entry.state = DownloadManager.STATUS_FAILED;
                DownloadStore.finish(app, entry);
                say(app, entry.cancel ? "Download cancelled" : "Download failed: " + entry.error);
            } finally { new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> DownloadService.end(app)); }
        }, "gecko-download").start();
    }

    private static void say(android.content.Context c, String text) {
        final android.content.Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, text, Toast.LENGTH_LONG).show());
    }

    /** The connection broke for good, but what is already saved can be continued later from Downloads. */
    private static void cutOff(android.content.Context c, DownloadStore.Entry entry) {
        entry.error = "Interrupted";
        entry.state = DownloadManager.STATUS_FAILED;
        DownloadStore.finish(c, entry);
        say(c, "Download interrupted · resume it in Downloads");
    }

    private static void keepInterrupted(android.content.Context app, DownloadStore.Entry entry, Throwable e) {
        entry.error = e.getMessage() == null ? "Interrupted" : e.getMessage();
        entry.state = DownloadManager.STATUS_FAILED;
        DownloadStore.finish(app, entry);
        say(app, "Download interrupted · kept part can be retried in Downloads");
    }

    /** Retry from the actual private file size, then publish once from its durable completed journal. */
    private static void resumePrivate(android.content.Context app, DownloadStore.Entry entry, JSONObject kept) {
        DownloadService.begin(app);
        new Thread(() -> {
            try {
                java.io.File part = PrivateDownloadParts.checkedFile(app, entry);
                if (!part.isFile()) throw new java.io.IOException("The private part is unavailable; kept record for retry");
                long total = kept.optLong("total",-1), have = part.length();
                if (!kept.optBoolean("ready")) {
                    if (have < 0 || total < 0 || have > total || !kept.optBoolean("resumable"))
                        throw new java.io.IOException("Invalid retained download length");
                    String address = kept.optString("address"), referer=kept.optString("referer", null), validator=kept.optString("validator");
                    final boolean engine=kept.optBoolean("engine");
                    if (!NavigationPolicy.webDownload(address) || validator.isEmpty())
                        throw new HeldBody.Gone("The retained source is no longer valid");
                    if (have < total) {
                        SteadyBody body = new SteadyBody(null,have,total,validator,
                            engine ? engineSource(sharedRuntime,address) : fileSource(address,referer),
                            Shields.prefs(app).getBoolean("resume_downloads",true), HeldBody.WAITS);
                        DownloadStore.follow(entry,body);
                        PrivateDownloadParts.append(app,entry,part,body,total,true);
                    }
                    DownloadStore.markReady(app,entry,part.length());
                }
                PrivateDownloadParts.publish(app,entry,part);
                say(app,"Saved to Downloads/Nepal Browser/"+entry.title);
            } catch (Throwable e) {
                if (DownloadStore.keepsPart(entry,e)) { keepInterrupted(app,entry,e); return; }
                PrivateDownloadParts.discard(app,entry);
                entry.part=null;entry.error=entry.cancel?"Cancelled":(e.getMessage()==null?"Download failed":e.getMessage());
                entry.state=DownloadManager.STATUS_FAILED;
                DownloadStore.finish(app,entry);
                say(app,entry.cancel?"Download cancelled":"Download failed: "+entry.error);
            } finally { new Handler(Looper.getMainLooper()).post(() -> DownloadService.end(app)); }
        },"gecko-resume-private").start();
    }

    /** Continues a download from the part that is already on the phone, also after the app was closed. Null when it starts. */
    static String resumeKept(android.content.Context c, long id) {
        final android.content.Context app = c.getApplicationContext();
        DownloadStore.load(app);
        final DownloadStore.Entry entry = DownloadStore.live(id);
        final JSONObject kept = entry == null ? null : entry.part;
        if (!PrivateDownloadParts.canResume(kept) || entry.state != DownloadManager.STATUS_FAILED) return "This download cannot be continued";
        final boolean engine = kept.optBoolean("engine");
        if (engine && sharedRuntime == null && !kept.optBoolean("ready")) return "Open a page in Nepal Browser first, then tap Resume again";
        final String address = kept.optString("address"), referer = kept.optString("referer", null), validator = kept.optString("validator");
        final long total = kept.optLong("total");
        final Uri dest = Uri.parse(kept.optString("file"));
        final boolean plain = "file".equals(dest.getScheme());          // Android 8 and 9
        final boolean recover = Shields.prefs(app).getBoolean("resume_downloads", true);
        entry.cancel = false; entry.error = ""; entry.total = total;
        entry.state = DownloadManager.STATUS_RUNNING;
        if (PrivateDownloadParts.isPrivate(kept)) { resumePrivate(app, entry, kept); return null; }
        DownloadService.begin(app);
        new Thread(() -> {
            try {
                android.os.ParcelFileDescriptor file;
                try {
                    file = plain ? android.os.ParcelFileDescriptor.open(PrivateDownloadParts.verifyLegacyFile(dest), android.os.ParcelFileDescriptor.MODE_READ_WRITE)
                            : app.getContentResolver().openFileDescriptor(PrivateDownloadParts.verifyLegacyMedia(app,dest), "rw");
                }
                catch (java.io.FileNotFoundException | SecurityException e) {
                    keepInterrupted(app, entry, new java.io.IOException("Android could not reopen the kept part; its record has been preserved", e));
                    return;
                }
                if (file == null) { keepInterrupted(app, entry, new java.io.IOException("Android could not reopen the kept part; its record has been preserved")); return; }
                try (android.os.ParcelFileDescriptor f = file; java.io.FileOutputStream raw = new java.io.FileOutputStream(f.getFileDescriptor())) {
                    long have = f.getStatSize();
                    if (have < 0 || have > total) throw new HeldBody.Gone("The kept part does not fit this file. Download it again");
                    raw.getChannel().position(have);
                    entry.done = have;
                    SteadyBody body = new SteadyBody(null, have, total, validator, engine ? engineSource(sharedRuntime, address) : fileSource(address, referer), recover, HeldBody.WAITS);
                    DownloadStore.follow(entry, body);
                    try (InputStream in = body; OutputStream out = new java.io.BufferedOutputStream(raw, 256 * 1024)) {
                        byte[] buf = new byte[65536]; int n;
                        while ((n = in.read(buf)) != -1) {
                            if (entry.cancel) throw new InterruptedException("Cancelled");
                            out.write(buf, 0, n);
                            entry.done += n;
                        }
                    }
                }
                if (entry.cancel) throw new InterruptedException("Cancelled");
                if (plain) legacyDone(app, entry, PrivateDownloadParts.verifyLegacyFile(dest));
                else {
                    ContentValues done = new ContentValues(); done.put(MediaStore.Downloads.IS_PENDING, 0);
                    if (app.getContentResolver().update(dest, done, null, null) <= 0) throw new java.io.IOException("Could not make file visible");
                    entry.part = null; entry.uri = dest.toString(); entry.total = entry.done; entry.state = DownloadManager.STATUS_SUCCESSFUL;
                }
                DownloadStore.finish(app, entry);
                say(app, "Saved to Downloads/Nepal Browser/" + entry.title);
            } catch (Throwable e) {
                if (DownloadStore.keepsPart(entry, e)) { cutOff(app, entry); return; }
                entry.part = null;
                DownloadStore.discard(app, dest);
                entry.error = entry.cancel ? "Cancelled" : e.getMessage() == null ? "Download failed" : e.getMessage();
                entry.state = DownloadManager.STATUS_FAILED;
                DownloadStore.finish(app, entry);
                say(app, entry.cancel ? "Download cancelled" : "Download failed");
            } finally { new Handler(Looper.getMainLooper()).post(() -> DownloadService.end(app)); }
        }, "gecko-resume").start();
        return null;
    }

    /** Android 8 and 9: the whole file gets its own name and is made known to other apps. */
    private static void legacyDone(android.content.Context app, DownloadStore.Entry entry, java.io.File part) throws java.io.IOException {
        java.io.File file = PartFile.finish(part);
        entry.part = null;
        entry.title = file.getName();
        entry.uri = LegacyDownloads.uri(app, file).toString(); entry.total = entry.done;
        android.media.MediaScannerConnection.scanFile(app, new String[]{file.getAbsolutePath()}, new String[]{entry.type}, null);
        entry.state = DownloadManager.STATUS_SUCCESSFUL;
    }

    private void legacyDownload(InputStream body, String name, String type, long total) {
        DownloadStore.Entry entry = DownloadStore.start(this, name, type, total);
        DownloadStore.follow(entry, body);
        downloadBanner.start(name, () -> new DownloadBanner.Snapshot(entry.title, entry.state,
                entry.done, entry.total, 0, DownloadStore.detail(entry)));
        DownloadService.begin(this);
        new Thread(() -> {
            java.io.File part = null;
            try {
                part = PartFile.begin(new java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Nepal Browser"), name);
                if (body instanceof SteadyBody) DownloadStore.keep(this, entry, (SteadyBody) body, Uri.fromFile(part));
                try (InputStream in = body; OutputStream out = downloadSink(new java.io.FileOutputStream(part))) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) != -1) {
                        if (entry.cancel) throw new InterruptedException("Cancelled");
                        out.write(buf, 0, n);
                        entry.done += n;
                    }
                }
                if (entry.cancel) throw new InterruptedException("Cancelled");
                legacyDone(this, entry, part);
                DownloadStore.finish(this, entry);
                final String shown = entry.title;
                ui.post(() -> toast("Saved to Downloads/Nepal Browser/" + shown));
            } catch (Throwable e) {
                closeQuietly(body);
                if (DownloadStore.keepsPart(entry, e)) { cutOff(this, entry); return; }
                entry.part = null;
                if (part != null) PartFile.drop(part.getPath());
                entry.error = entry.cancel ? "Cancelled" : (e.getMessage() == null ? "Download failed" : e.getMessage());
                entry.state = DownloadManager.STATUS_FAILED;
                DownloadStore.finish(this, entry);
                ui.post(() -> toast(entry.cancel ? "Download cancelled" : "Download failed"));
            } finally { new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> DownloadService.end(getApplicationContext())); }
        }, "gecko-download").start();
    }

    private void downloadPicture(String src) {
        if (src == null || !(src.startsWith("http://") || src.startsWith("https://"))) { toast("This picture cannot be saved"); return; }
        if (cur != null && cur.priv) { toast("Downloads are blocked in private tabs"); return; }
        final String pageUrl = cur == null ? null : cur.url;
        new Thread(() -> {
            try {
                HttpURLConnection c = HlsStream.connect(src, pageUrl, agent());   // redirects, referrer, engine's name
                String name = withExtension(safeName(Uri.parse(src).getLastPathSegment()), c.getContentType());
                InputStream in = c.getInputStream();
                String type = c.getContentType();
                long len = c.getContentLengthLong();
                ui.post(() -> writeDownload(in, name, type, len));
            } catch (Throwable e) { ui.post(() -> toast("Could not download the picture")); }
        }, "gecko-picture").start();
    }

    private static void closeQuietly(InputStream s) { try { if (s != null) s.close(); } catch (Exception ignored) { } }

    private static final String NEPAL_PRINT_URL = "https://santoshkumaradhikari.com.np/print/";

    private boolean canUseSystemPrint(Tab tab) {
        return tab == cur && !tab.priv && !tab.home && !isFinishing() && !isDestroyed()
                && NEPAL_PRINT_URL.equals(tab.url);
    }

    private void savePdf() {
        Tab t = cur;
        if (t == null || t.home) return;
        if (t.priv) { toast("Downloads are blocked in private tabs"); return; }
        hidePanel();
        toast("Making PDF…");
        String name = safeName((t.title == null || t.title.isEmpty() ? "page" : t.title) + ".pdf");
        t.session.saveAsPdf().then(in -> { ui.post(() -> writeDownload(in, name, "application/pdf", -1)); return null; },
                e -> { ui.post(() -> toast("Could not make a PDF of this page")); return null; });
    }

    // ================= picture-in-picture and full screen =================

    private Tab pipTab;
    private long pipPreparedAt;
    private int pipPrepareGeneration;
    /** Playback intent across the window change: YouTube and others pause themselves while the window shrinks. */
    private final PipPlayback<Tab> pipPlayback = new PipPlayback<>();
    private boolean recoveryQueued;

    private final Runnable recoverPip = new Runnable() {
        @Override public void run() {
            recoveryQueued = false;
            Tab t = pipTab;
            if (!inPip || t == null || t != mediaTab || !tabs.contains(t) || !mediaVideo || mediaPlaying || isFinishing() || isDestroyed()) return;
            if (!pipPlayback.tryRecover(t, android.os.SystemClock.elapsedRealtime())) return;
            t.session.setActive(true);
            page(t, "background", null, true);
            page(t, "resumePip", null);
            // A refused play() may produce no second media event.
            recoveryQueued = true;
            content.postDelayed(this, 850);
        }
    };

    private void recoverPipPlayback(Tab t) {
        if (!inPip || t != pipTab || !pipPlayback.wants(t) || recoveryQueued) return;
        recoveryQueued = true;
        content.postDelayed(recoverPip, 250);
    }

    private void cancelRecovery() { content.removeCallbacks(recoverPip); recoveryQueued = false; }

    // The page can miss events while the window changes size: ask it for a fresh report a few times.
    private final int[] probeDelays = {160, 380, 650, 1000, 1100};
    private int probeIndex;
    private final Runnable probePlayer = new Runnable() {
        @Override public void run() {
            Tab t = pipTab;
            if (!inPip || t == null || t != mediaTab || !tabs.contains(t) || !pipPlayback.wants(t) || isDestroyed()) { probeIndex = 0; return; }
            page(t, "probePip", null);
            if (probeIndex < probeDelays.length) content.postDelayed(this, probeDelays[probeIndex++]);
            else if (mediaPlaying) content.postDelayed(this, 2000);
            else probeIndex = 0;
        }
    };
    private void startProbes() {
        if (!pipPlayback.wants(pipTab) || probeIndex != 0) return;
        content.postDelayed(probePlayer, probeDelays[probeIndex++]);
    }
    private void stopProbes() { content.removeCallbacks(probePlayer); probeIndex = 0; }

    /** Only the current, playing video goes to the floating window by itself (release rule). */
    boolean pipWanted() {
        if (Build.VERSION.SDK_INT < 26 || !pipAllowed()) return false;
        if (!getPackageManager().hasSystemFeature("android.software.picture_in_picture")) return false;
        boolean pageVideo = cur == mediaTab && mediaVideo && pipPlayback.eligible(cur, mediaPlaying, android.os.SystemClock.elapsedRealtime());
        boolean geckoVideo = cur != null && cur.playing && (cur.scriptsOff || !on("js", true));   // no page script: Gecko's report
        return MediaPolicy.autoPip(cur != null && !cur.home, true, pageVideo || geckoVideo, true);
    }

    private boolean pickingBookmarks;
    private boolean pipAllowed() {
        if (lockCover != null) return false;
        return MediaPolicy.pipAllowed(on("pip", true), cur != null && cur.priv, on("private_pip", false),
                refreshingWindow || nativeOpen || openingCast || pickingBookmarks || exiting || isFinishing() || isDestroyed() || fileResult != null);
    }

    // Android 14 can lose the window when the app is opened while its floating window is still being made: the
    // browser is resumed and in front, but the screen stays black and takes no taps until the app is closed.
    // The window may get the focus for a moment first, so it counts as back only after it kept it for a while.
    // Checked only after leaving with a video that floats. See WindowRefresh.
    private static final String WINDOW_LOG = "NepalWindow";
    private boolean leftForPip, refreshingWindow, screenResumed, autoFloatSet;
    private int windowRefreshes;
    private long windowLostAt, windowOkAt;
    private final Runnable lostWindowCheck = this::checkLostWindow;

    private void watchLostWindow() {
        ui.removeCallbacks(lostWindowCheck);
        if (!leftForPip || Build.VERSION.SDK_INT < 29) return;
        windowLostAt = windowOkAt = 0;
        ui.postDelayed(lostWindowCheck, 500);
    }

    private void windowIsBack() {
        ui.removeCallbacks(lostWindowCheck);
        boolean changed = refreshingWindow;
        leftForPip = refreshingWindow = false;
        windowRefreshes = 0;
        if (changed) { lastPipParamsKey = null; updatePip(); }
    }

    /** Android's own "floating" and "split screen" answers can be left over from the interrupted change, so the size decides. */
    private boolean smallerThanScreen() {
        if (Build.VERSION.SDK_INT < 30) return true;
        android.graphics.Rect all = getWindowManager().getMaximumWindowMetrics().getBounds();
        View own = getWindow().getDecorView();
        return (long) own.getWidth() * own.getHeight() < (long) all.width() * all.height() * 7 / 10;
    }

    private void checkLostWindow() {
        if (Build.VERSION.SDK_INT < 29 || !leftForPip || exiting || isFinishing() || isDestroyed() || !screenResumed) return;
        long now = android.os.SystemClock.elapsedRealtime();
        boolean focus = false;
        for (View v : android.view.inspector.WindowInspector.getGlobalWindowViews()) focus |= v.hasWindowFocus();    // ours, or one of our dialogs
        if (focus) {
            windowLostAt = 0;
            if (windowOkAt == 0) windowOkAt = now;
            if (refreshingWindow) { refreshingWindow = false; lastPipParamsKey = null; updatePip(); }
            if (now - windowOkAt >= 5000) windowIsBack(); else ui.postDelayed(lostWindowCheck, 500);
            return;
        }
        windowOkAt = 0;
        boolean floating = isInPictureInPictureMode();
        if ((floating || isInMultiWindowMode()) && smallerThanScreen()) {
            if (floating) ui.postDelayed(lostWindowCheck, 1000); else windowIsBack();        // split screen: the other half may have the focus
            return;
        }
        if (windowLostAt == 0) windowLostAt = now;
        if (now - windowLostAt < 1500) { ui.postDelayed(lostWindowCheck, 500); return; }
        android.util.Log.i(WINDOW_LOG, "no focus after floating; try " + (windowRefreshes + 1) + ", floating " + floating);
        CrashLog.note(this, "window did not come back after the floating window; try " + (windowRefreshes + 1));
        refreshingWindow = true;
        lastPipParamsKey = null;
        updatePip();                       // no floating window for this short change of screen
        if (windowRefreshes >= 2) {        // the home screen is better than a black one; opening the app again then works
            windowRefreshes = 0;
            moveTaskToBack(true);          // refreshingWindow stays set, so this does not float again; the next focus clears it
            return;
        }
        windowRefreshes++;
        try {
            startActivity(new Intent(this, WindowRefresh.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            windowLostAt = 0;
            ui.postDelayed(lostWindowCheck, 3000);        // if even that screen does not open
        } catch (RuntimeException e) { windowIsBack(); }
    }

    /** Tells the page that the window is about to float, so a pause caused by the transition is undone. */
    private void preparePip() {
        if (inPip || cur == null || cur != mediaTab || !mediaVideo) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - pipPreparedAt < 1500 && pipPlayback.entering(cur, now)) return;
        pipPreparedAt = now;
        if (mediaPlaying) pipPlayback.prepare(cur, now);
        Tab target = cur;
        String doc = target.doc;
        int generation = ++pipPrepareGeneration;
        target.session.setActive(true);
        page(target, "background", null, true);
        page(target, "preparePip", null);
        ui.postDelayed(() -> {
            if (!inPip && !isInPictureInPictureMode() && generation == pipPrepareGeneration && !isDestroyed()
                    && !pipPlayback.entering(target, android.os.SystemClock.elapsedRealtime())) cancelPipPreparation(target, doc);
        }, 3100);
    }

    private void cancelPipPreparation(Tab target, String doc) {
        pipPrepareGeneration++;
        pipPlayback.cancelEntry();
        if (!tabs.contains(target) || !java.util.Objects.equals(doc, target.doc)) return;
        page(target, "cancelPrepare", null);
        page(target, "background", null, on("bg_play", true));
    }

    /** Floating window for the current video (menu item, toolbar button, Home on Android 8-11, page request). */
    private boolean enterPip(boolean asked) {
        if (Build.VERSION.SDK_INT < 26 || inPip) return inPip;
        if (!getPackageManager().hasSystemFeature("android.software.picture_in_picture")) {
            if (asked) toast("This device does not support floating video");
            return false;
        }
        if (!pipAllowed()) {
            if (asked) toast("Floating video is off or unavailable for this tab");
            return false;
        }
        Tab t = cur;
        if (t == null || t.home || !(t.mediaActive || t.playing || (t == mediaTab && mediaVideo))) {
            if (asked) toast("Play a video first, then tap Floating video");
            return false;
        }
        try {
            hidePanel();
            pipPreparedAt = 0;
            preparePip();
            lastPipParamsKey = null;
            boolean entered = enterPictureInPictureMode(pipParams());
            if (!entered) {
                cancelPipPreparation(t, t.doc);
                if (asked) toast("Floating video is turned off for Nepal Browser in Android settings");
            }
            return entered;
        } catch (Exception e) {
            cancelPipPreparation(t, t.doc);
            if (asked) toast("Floating video is turned off for Nepal Browser in Android settings");
            return false;
        }
    }

    /** In the floating window the page's video fills the whole window (release media.js). */
    private final Runnable pipLayout = () -> {
        if (!inPip || pipTab == null || !tabs.contains(pipTab)) return;
        page(pipTab, "pip", null, true);
    };

    private void refreshPipLayout() {
        if (!inPip || pipTab == null) return;
        content.removeCallbacks(pipLayout);
        content.postOnAnimation(pipLayout);
        content.postDelayed(pipLayout, 350);
    }

    @Override public void onPictureInPictureModeChanged(boolean active, Configuration config) {
        super.onPictureInPictureModeChanged(active, config);
        downloadBanner.refresh();
        if (active == inPip) { refreshPipLayout(); return; }
        inPip = active;
        View root = (View) main.getParent();
        root.requestApplyInsets();
        if (active) {
            pipPrepareGeneration++;
            pipTab = cur;
            hidePanel();
            bar.setVisibility(View.GONE);
            progress.setVisibility(View.GONE);
            if (toolsOverlay != null) toolsOverlay.setVisibility(View.GONE);
            if (gestureTip != null) gestureTip.setVisibility(View.GONE);
            if (dlFab != null) dlFab.setVisibility(View.GONE);
            if (castFab != null) castFab.setVisibility(View.GONE);
            if (pipTab != null) {
                pipTab.session.setActive(true);
                page(pipTab, "background", null, true);
                if (pipTab == mediaTab && mediaVideo) {
                    pipPlayback.enter(pipTab, mediaPlaying, android.os.SystemClock.elapsedRealtime());
                    // Force one fresh report even if the pause event was lost during the resize.
                    page(pipTab, "enterPip", null);
                    startProbes();
                    if (!mediaPlaying) recoverPipPlayback(pipTab);
                }
                refreshPipLayout();
            }
        } else {
            content.removeCallbacks(pipLayout);
            cancelRecovery(); stopProbes();
            pipPlayback.clear();
            Tab t = pipTab;
            pipTab = null;
            if (fullscreen) showFitButton();
            updateBar();
            if (t != null && tabs.contains(t)) {
                page(t, "pip", null, false);
                page(t, "background", null, on("bg_play", true));
                // The floating window was closed (not expanded): stop unless background play is on.
                if (!visibleNow && !on("bg_play", true) && t == mediaTab && mediaPlaying) mediaCmd("pause");
            }
            if (restoreFullscreenOrientationInPip) {
                restoreFullscreenOrientationInPip = false;
                if (!fullscreen) restoreVideoOrientation();
            }
            updateDlFab();
        }
        updateImmersiveUi();
        for (Tab x : tabs) youtubeTools(x);
        updatePip();
    }

    private void endVideoFullscreen(Tab tab) {
        if (!fullscreen || fullTab != tab) return;
        try { if (tab.session.isOpen()) tab.session.exitFullScreen(); } catch (RuntimeException ignored) { }
        setFullscreen(false);
    }

    private void clearPageFullscreen() {
        if (immersivePage == null) return;
        immersivePage = null;
        if (exitPageFullscreen != null) { stage.removeView(exitPageFullscreen); exitPageFullscreen = null; }
        updateImmersiveUi();
    }

    private void enterPageFullscreen(Tab tab) {
        if (tab == null || tab != cur || tab.home || inPip || fullscreen) return;
        hidePanel();
        hideKeyboard();
        if (immersivePage != null) { clearPageFullscreen(); return; }
        immersivePage = tab;
        String site = tab.host == null ? "Page" : Shields.site(tab.host);
        exitPageFullscreen = pill("↙ Exit full screen  ·  " + site, "Exit page full screen", v -> clearPageFullscreen());
        exitPageFullscreen.setMaxLines(1);
        exitPageFullscreen.setEllipsize(android.text.TextUtils.TruncateAt.END);
        exitPageFullscreen.setMaxWidth(Math.round(getResources().getDisplayMetrics().widthPixels * 0.72f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        int margin = Math.round(8 * getResources().getDisplayMetrics().density);
        lp.setMargins(margin, margin, margin, margin);
        stage.addView(exitPageFullscreen, lp);
        updateImmersiveUi();
    }

    private void updateImmersiveUi() {
        if (bar == null || main == null) return;
        final boolean hide = (fullscreen || immersivePage != null) && !inPip;
        final View decor = getWindow().getDecorView();
        final View root = (View) main.getParent();
        final int backing = fullscreen || inPip ? android.graphics.Color.BLACK : getColor(R.color.bar);
        root.setBackgroundColor(backing);
        content.setBackgroundColor(fullscreen || inPip ? android.graphics.Color.BLACK : android.graphics.Color.TRANSPARENT);
        stage.setBackgroundColor(fullscreen || inPip ? android.graphics.Color.BLACK : android.graphics.Color.TRANSPARENT);
        if (hide && !immersiveApplied) priorSystemUi = decor.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 30 && decor.getWindowInsetsController() != null) {
            WindowInsetsController controller = decor.getWindowInsetsController();
            if (hide) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            } else if (immersiveApplied) {
                controller.show(WindowInsets.Type.systemBars());
                androidx.core.view.WindowCompat.getInsetsController(getWindow(), decor)
                        .setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT);
            }
        } else if (hide) {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        } else if (immersiveApplied) decor.setSystemUiVisibility(priorSystemUi);
        immersiveApplied = hide;
        updateDlFab();
        downloadBanner.refresh();
        bar.setVisibility(hide || inPip || "tabs".equals(panelMode) ? View.GONE : View.VISIBLE);
        if (hide || inPip) progress.setVisibility(View.GONE);
        if (exitPageFullscreen != null) exitPageFullscreen.setVisibility(fullscreen || inPip ? View.GONE : View.VISIBLE);
        root.requestApplyInsets();
    }

    private void restoreVideoOrientation() {
        try { setRequestedOrientation(previousOrientation); } catch (IllegalStateException ignored) { }
    }

    private void videoCutoutMode(boolean entering) {
        if (Build.VERSION.SDK_INT < 28) return;
        final WindowManager.LayoutParams attrs = getWindow().getAttributes();
        if (entering) fullscreenCutoutMode = attrs.layoutInDisplayCutoutMode;
        attrs.layoutInDisplayCutoutMode = entering
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                : fullscreenCutoutMode;
        getWindow().setAttributes(attrs);
    }

    private int fullscreenProbeGeneration;

    /** One bounded, isolated-document refresh when the media bridge missed its
     * initial state. Never treat an arbitrary page message as a video signal. */
    private void refreshFullscreenMedia(Tab tab, int generation, int attempt) {
        if (generation != fullscreenProbeGeneration || !fullscreen || siteFullscreen || lockCover != null
                || tab != cur || tab != fullTab || retired(tab) || toolsOverlay != null) return;
        final String doc = tab.doc;
        final WebExtension.Port port = tab.port;
        if (port != null && doc != null && !doc.isEmpty()) {
            try {
                call(tab, new JSONObject().put("op", "fullscreen-media"), value -> {
                    if (generation != fullscreenProbeGeneration || !fullscreen || siteFullscreen || lockCover != null
                            || tab != cur || tab != fullTab || retired(tab) || toolsOverlay != null
                            || port != tab.port || !doc.equals(tab.doc) || !(value instanceof String)) return;
                    String state = (String) value;
                    if (!state.matches("1,[01],1,[1-9][0-9]{0,5},[1-9][0-9]{0,5},[01],0,[0-9.]{1,12}")) return;
                    android.util.Log.d("NBFullscreen", "Recovered current fullscreen video state from isolated document");
                    onMedia(tab, state, tab.title);
                }, 1100L);
            } catch (Exception ignored) { }
        }
        if (attempt < 3) ui.postDelayed(() -> refreshFullscreenMedia(tab, generation, attempt + 1), 1300L);
    }

    private void setFullscreen(boolean active) {
        if (fullscreen == active) return;
        fullscreen = active;
        final int generation = ++fullscreenProbeGeneration;
        if (active) {
            hidePanel();
            fullTab = cur;
            siteFullscreen = on("site_fullscreen", false);
            previousOrientation = getRequestedOrientation();
            if (!siteFullscreen && cur == mediaTab && mediaVideo) addFullscreenTools();
            else if (!siteFullscreen && cur != null) refreshFullscreenMedia(cur, generation, 1);
            videoCutoutMode(true);
            // Fullscreen can arrive before the media report, including for a player inside a frame.
            // Rotate on the fullscreen event itself; the page-wide fullscreen command is separate.
            if (!inPip && on("auto_rotate", true))
                try { setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE); } catch (IllegalStateException ignored) { }
        } else {
            removeFullscreenTools();
            if (inPip) restoreFullscreenOrientationInPip = true; else restoreVideoOrientation();
            videoCutoutMode(false);
            resetBrightness();
            if ("custom".equals(videoFit)) { videoFit = prefs.getString(VideoFitPrefs.MODE, "fit"); videoZoom = VideoSize.factor(videoFit); }
            if (fullTab != null) resetSize(fullTab);
            fullTab = null;
            siteFullscreen = false;
            updateBar();
            updatePip();
        }
        updateImmersiveUi();
        updateDlFab();
    }

    // ================= menu actions =================

    /** Start only a platform chooser or a Cast control; never send page data on this path. */
    private void openCastControl(String action) {
        try {
            Intent intent;
            if ("cast_direct".equals(action)) {
                intent = new Intent(this, DirectCastActivity.class);
                // Prefill only an already-open, policy-approved direct file. No page extraction or sending.
                if (cur != null && !cur.priv && DirectCastUrl.mime(cur.url) != null)
                    intent.putExtra(DirectCastActivity.DIRECT_FILE, cur.url);
            } else if ("mirror_home".equals(action)) {
                intent = getPackageManager().getLaunchIntentForPackage("com.google.android.apps.chromecast.app");
            } else if ("mirror_android".equals(action)) {
                intent = new Intent(android.provider.Settings.ACTION_CAST_SETTINGS);
            } else return;
            if (intent == null) throw new android.content.ActivityNotFoundException();
            openingCast = true;
            updatePip();
            startActivity(intent);
        } catch (RuntimeException unavailable) {
            openingCast = false;
            updatePip();
            String message;
            if ("mirror_home".equals(action)) {
                message = "Google Home could not open. If installed, open it yourself and hold the device tile. Choose Cast my screen or Stop mirroring.";
            } else if ("mirror_android".equals(action)) {
                message = "This phone did not open Android Cast settings. Swipe down twice and look for Smart View, Cast, or Screen Cast. Use the same control to disconnect.";
            } else message = "The media Cast screen could not open. Check Google Play services, or use a supported screen-mirroring method.";
            new android.app.AlertDialog.Builder(this).setTitle("Cast control unavailable")
                    .setMessage(message).setPositiveButton("OK", null).show();
        }
    }

    private void doAction(String a) {
        if (exiting) return;
        if ("sponsorcategories".equals(a)) {
            if (cur == null || cur.priv || inPip) { toast("Open a regular tab to configure SponsorBlock"); return; }
            SponsorSegments.settings(this, prefs, () -> {
                for (Tab tab : tabs) { tab.sponsorId=null; youtubeTools(tab); }
            });
            return;
        }
        if ("bookmarkimport".equals(a) || "bookmarkexport".equals(a)) {
            if (cur == null || cur.priv) { toast("Open a regular tab to transfer bookmarks"); return; }
            if (pickingBookmarks || inPip) return;
            pickingBookmarks = true;
            updatePip();
            if (!BookmarkTransfer.pick(this, "bookmarkexport".equals(a))) {
                pickingBookmarks = false;
                updatePip();
            }
            return;
        }
        Tab t = cur;
        if (a.startsWith("panel:")) { panelMode = a.substring(6); layoutPanel(); return; }
        switch (a) {
            case "back": hidePanel(); if (t != null && t.canBack) t.session.goBack(); break;
            case "forward": hidePanel(); if (t != null && t.canFwd) t.session.goForward(); break;
            case "reload": hidePanel(); reloadTab(t); break;
            case "home": if (t != null) goHome(t); break;
            case "bookmark":
                if (t == null || t.home) return;
                if (has("bookmarks", t.url)) { removeRow("bookmarks", t.url); toast("Bookmark removed"); }
                else { record("bookmarks", t.title, t.url, 1000); toast("Bookmarked"); }
                notifyPanel(); break;
            case "share":
                if (t == null || t.home) return;
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.url);
                try { startActivity(Intent.createChooser(i, "Share page")); } catch (Exception ignored) { }
                break;
            case "translate":
                if (t == null || t.home || !t.url.startsWith("http")) return;
                hidePanel();
                String tu = Extras.translateUrl(t.url, t.title);
                if (tu != null) go(tu);
                break;
            case "print": savePdf(); break;
            case "nepalprint":
                if (t != null && t.priv) { toast("Open a regular tab to use Nepal Print"); break; }
                hidePanel();
                newTab(NEPAL_PRINT_URL, false);
                break;
            case "desktop":
                if (t == null) return;
                t.desktop = !t.desktop;
                t.session.getSettings().setUserAgentMode(t.desktop ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
                t.session.getSettings().setViewportMode(t.desktop ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
                hidePanel();
                if (!t.home) {
                    String target = NavigationPolicy.watchAddress(t.url, t.desktop);
                    if (target != null && !target.equals(t.url)) load(t, target); else t.session.reload();
                }
                break;
            case "quickadd":
                if (t == null || t.home) return;
                if (has("quick", t.url)) { removeRow("quick", t.url); toast("Removed from quick links"); }
                else { record("quick", t.title, t.url, 16); toast("Added to quick links on the new-tab page"); }
                notifyPanel(); break;
            case "homescreen": hidePanel(); addToHome(); break;
            case "downloads":
                if (t != null && t.priv) { toast("Open a regular tab to see downloads"); return; }
                if (mediaTab != null && mediaPlaying) mediaCmd("pause");
                startActivity(new Intent(this, DownloadLibrary.class)); break;
            case "voice":
                try {
                    startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a website or what to search"), REQ_VOICE);
                } catch (Exception e) { toast("No voice input app on this phone"); }
                break;
            case "privatedns":
                try { startActivity(new Intent("android.settings.WIRELESS_SETTINGS")); } catch (Exception e) { toast("Open Settings → Network & internet → Private DNS"); }
                break;
            case "pagefullscreen": enterPageFullscreen(t); break;
            case "playbackhelp": showPlaybackHelp(t); break;
            case "otherbrowser": playbackOptions(false, null); break;
            case "ytplayer": playbackOptions(true, null); break;
            case "pastewatch": pasteWatch(); break;
            case "welcome_dismiss": case "welcome_show":
                if (t == null || t.priv || inPip || !("home".equals(panelMode) || "settings".equals(panelMode))) return;
                prefs.edit().putBoolean("guest_welcome_hidden", "welcome_dismiss".equals(a)).apply();
                notifyPanel();
                if ("welcome_show".equals(a)) toast("Welcome card will appear on your next regular new tab");
                break;
            case "accountsignout":
                if (BuildConfig.ACCOUNT_PILOT) { AccountPilotActivity.signOutNow(); NepalSync.off(this); toast("Signed out · sync is off on this phone"); notifyPanel(); }
                break;
            case "accountpilot":
                if (BuildConfig.ACCOUNT_PILOT && t != null && !t.priv && !inPip && "settings".equals(panelMode)) {
                    startActivity(new Intent(this, AccountPilotActivity.class));
                }
                break;
            case "siteperms": hidePanel(); sitePermissions(); break;
            case "site_report": hidePanel(); siteReport(); break;
            case "new_identity": newIdentity(); break;
            case "profile_standard": case "profile_strict": case "profile_extreme": askProfile(a.substring(8)); break;
            case "restore_privacy": restorePrivacy(); break;
            case "ytlibrary":
                // Sign in to YouTube here, then land on your Library. Already signed in: straight to the Library.
                if (t != null) { hidePanel(); go(YOUTUBE_SIGN_IN); }
                break;
            case "pip":
                hidePanel();
                if (Build.VERSION.SDK_INT < 26) { toast("This device does not support floating video"); return; }
                enterPip(true);
                break;
            case "tabscripts":
                if (t == null || t.home) return;
                if (!on("js", true)) { toast("JavaScript is off globally"); return; }
                t.scriptsOff = !t.scriptsOff;
                if (t.scriptsOff && t == mediaTab) mediaGone(t);
                t.session.getSettings().setAllowJavascript(!t.scriptsOff);
                hidePanel(); t.session.reload(); break;
            case "tabcookies":
                if (t == null || t.home) return;
                if (adblockOnly()) { toast("Turn off Adblock-only mode to restrict cookies"); return; }
                if (strictOn() || on("block_3p", true)) { toast("Global cookie policy already applies"); return; }
                // Gecko has one cookie rule per browser: this tab's choice is applied while it is the current tab.
                t.extraCookieBlock = !t.extraCookieBlock;
                applyRuntime();
                hidePanel(); t.session.reload(); break;
            case "edithosts": if (t != null && !t.priv) editHosts(); break;
            case "pausesite": pauseSite(); break;
            case "restorevideo": case "pickbox": case "undobox": case "undosponsor": {
                if (t == null || t.home) return;
                hidePanel();
                String method = "restorevideo".equals(a) ? "restoreVideo" : "pickbox".equals(a) ? "pickBox" : "undobox".equals(a) ? "undoBox" : "undoSponsor";
                page(t, "has", r -> {
                    if (!Boolean.TRUE.equals(r)) toast("No matching action on this page");
                    else if ("pickbox".equals(a)) toast("Tap an element to hide it. Cancel by waiting 15 seconds.");
                }, method);
                break;
            }
            case "playhere": playerHandoff(); break;
            case "webtracks": webTrackMenu(); break;
            case "nativevideo": {
                Tab owner = cur;
                if (owner == null || owner.priv || inPip) return;
                String doc = owner.doc;
                hidePanel();
                if (owner.home || owner.host == null || noDownloadSite(owner.host) || !on("js", true)) nativeDialog(owner, "", doc);
                else page(owner, "direct", v -> nativeDialog(owner, v instanceof String ? (String) v : "", doc));
                break;
            }
            case "checkupdate":
                updates.check(this); break;
            case "extensions":
                hidePanel();
                if (t != null && !t.priv && !inPip) userAddons.show(extensions::manage, address -> { if (cur != null && !cur.priv) go(address); });
                else extensions.manage();
                break;
            case "cast":
                if (t == null || t.priv || inPip) return;
                showPanel("castHub");
                break;
            case "cast_media":
                if (t == null || t.priv || inPip || !"castHub".equals(panelMode)) return;
                hidePanel();
                castMedia(t);
                break;
            case "cast_enable":
                if (t == null || t.priv || inPip || !"castHub".equals(panelMode)) return;
                prefs.edit().putBoolean("cast_controls", true).apply();
                updateCastFab();
                notifyPanel();
                break;
            case "cast_direct": case "mirror_android": case "mirror_home":
                if (t == null || t.priv || inPip || !"castHub".equals(panelMode)
                        || !on("cast_controls", true) || openingCast) return;
                openCastControl(a);
                break;
            case "videofit": hidePanel(); cycleFit(); break;
            case "speed": hidePanel(); cycleSpeed(); break;
            case "dlvideo":
                hidePanel();
                if (t != null && t == mediaTab && mediaVideo) saveVideo(t);
                else toast("Play a video first, then tap Download video");
                break;
            case "reader":
                hidePanel();
                if (t == null || t.home) return;
                exec(t, Extras.READER_JS, v -> { if ("none".equals(v)) toast("No article found on this page for reader view"); });
                break;
            case "listen": hidePanel(); readAloud(); break;
            case "offline": hidePanel(); saveOffline(); break;
            case "cleanup_exit":
                new AlertDialog.Builder(this)
                        .setTitle("Clear browsing traces and exit?")
                        .setMessage("Clears browser cookies, site storage, sign-in sessions, cache, history and saved open-tab addresses. You may be signed out. Bookmarks, downloads and saved offline pages stay.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear and exit", (dialog, which) -> exitBrowser(true, true))
                        .show();
                break;
            case "exit":
                exitBrowser(on("clear_on_exit", false), false);
                break;
            default: break;
        }
    }

    private void exitBrowser(boolean cleanup, boolean forgetTabAddresses) {
        if (exiting) return;
        if (cleanup && !pendingWindows.isEmpty()) {
            toast("A new tab is finishing. Try Exit again in a moment.");
            return;
        }
        if (!forgetTabAddresses) saveSession();
        saveStats();
        if (!cleanup) {
            exiting = true;
            MediaService.stop(this);
            finishAndRemoveTask();
            return;
        }
        if (fullscreen) setFullscreen(false);
        clearPageFullscreen();
        if (mediaTab != null) mediaGone(mediaTab);
        exiting = true;
        MediaService.stop(this);
        for (Tab tab : tabs) closeSession(tab);
        tabs.clear();
        closed.clear();
        cur = null;
        stage.removeAllViews();
        SharedPreferences.Editor changes = prefs.edit().remove("history");
        if (forgetTabAddresses) changes.remove("session").remove("session_titles").remove("session_index");
        showExitCleanupProgress();
        // Persist local deletion before acknowledging success. Android can kill the
        // process after it leaves the foreground, so do not finish before both results.
        io.execute(() -> {
            boolean persisted;
            try { persisted = changes.commit(); }
            catch (RuntimeException e) { persisted = false; }
            final boolean localCleared = persisted;
            ui.post(() -> {
                if (isDestroyed() || isFinishing()) return;
                long flags = StorageController.ClearFlags.COOKIES | StorageController.ClearFlags.AUTH_SESSIONS
                        | StorageController.ClearFlags.DOM_STORAGES | StorageController.ClearFlags.ALL_CACHES;
                try {
                    runtime.getStorageController().clearData(flags).then(value -> {
                        ui.post(() -> exitCleanupResult(localCleared));
                        return null;
                    }, error -> {
                        ui.post(() -> exitCleanupResult(false));
                        return null;
                    });
                } catch (RuntimeException e) {
                    exitCleanupResult(false);
                }
            });
        });
    }

    private void showExitCleanupProgress() {
        AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle("Clearing browsing data")
                .setMessage("Keep the browser open until cleanup finishes.")
                .setCancelable(false)
                .setNegativeButton("Exit without waiting", null)
                .create();
        exitCleanupDialog = progress;
        progress.show();
        View exit = progress.getButton(AlertDialog.BUTTON_NEGATIVE);
        exit.setVisibility(View.GONE);
        exit.setOnClickListener(v -> finishAndRemoveTask());
        ui.postDelayed(() -> {
            if (exitCleanupDialog != progress || isFinishing() || isDestroyed()) return;
            progress.setMessage("Cleanup has not been confirmed. You can keep waiting or exit without confirmation.");
            exit.setVisibility(View.VISIBLE);
        }, 15000L);
    }

    private void exitCleanupResult(boolean cleared) {
        if (isFinishing() || isDestroyed()) return;
        if (exitCleanupDialog != null) exitCleanupDialog.dismiss();
        exitCleanupDialog = null;
        if (cleared) {
            toast("Browsing data cleared");
            finishAndRemoveTask();
        } else {
            exitCleanupDialog = new AlertDialog.Builder(this)
                    .setTitle("Cleanup could not be confirmed")
                    .setMessage("Some browsing data may remain. Reopen Nepal Browser and try clearing it again in Privacy & local data.")
                    .setCancelable(false)
                    .setPositiveButton("Exit", (dialog, which) -> finishAndRemoveTask())
                    .show();
        }
    }

    private void addToHome() {
        Tab t = cur;
        if (t == null || t.home) return;
        ShortcutManager sm = getSystemService(ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) { toast("Your home screen does not support shortcuts"); return; }
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(t.url), this, GeckoBrowserActivity.class);
        String label = t.title == null || t.title.isEmpty() ? t.host : t.title;
        if (label == null || label.isEmpty()) label = "Page";
        if (label.length() > 24) label = label.substring(0, 23) + "…";
        ShortcutInfo info = new ShortcutInfo.Builder(this, "page-" + Math.abs(t.url.hashCode()))
                .setShortLabel(label).setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher)).setIntent(open).build();
        try { sm.requestPinShortcut(info, null); } catch (Exception e) { toast("Could not add the shortcut"); }
    }

    private void ctxDo(String what, String target) {
        hidePanel();
        if (target == null || target.isEmpty()) return;
        switch (what) {
            case "newtab": newTab(target, false); break;
            case "privtab": newTab(target, true); break;
            case "copy":
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("Link", target)); toast("Copied"); }
                break;
            case "share":
                try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, target), "Share link")); } catch (Exception ignored) { }
                break;
            case "download": downloadPicture(target); break;
        }
    }

    // ================= state for the panel =================

    private String stateJson() {
        Tab t = cur;
        StringBuilder b = new StringBuilder("{");
        b.append("\"version\":").append(q(VERSION)).append(",\"gecko\":true");
        b.append(",\"buildCode\":").append(BuildConfig.VERSION_CODE);
        b.append(",\"accountPilot\":").append(BuildConfig.ACCOUNT_PILOT && t != null && !t.priv);
        b.append(",\"welcomeHidden\":").append(t == null || t.priv || on("guest_welcome_hidden", false));
        b.append(",\"sync\":").append(BuildConfig.ACCOUNT_PILOT ? NepalSync.statusJson(this) : "{}");
        b.append(",\"filterDegraded\":").append(filterDegraded).append(",\"torReady\":").append(torConfirmed);
        b.append(",\"lab\":").append(BuildConfig.LAB).append(",\"cname\":").append(CnameUncloak.statusJson());
        if (BuildConfig.ACCOUNT_PILOT && t != null && !t.priv) {
            String account = AccountPilotActivity.profileJson();
            if (account != null) b.append(",\"account\":").append(account);
        }

        b.append(",\"engineVersion\":").append(q(BuildConfig.GECKO_VERSION));
        if (updates != null) {
            b.append(",\"updateStatus\":").append(q(updates.channelStatus()));
            b.append(",\"updateVersion\":").append(q(updates.channelVersion()));
            b.append(",\"updateCheckedAt\":").append(updates.checkedAt());
        }
        b.append(",\"tabs\":").append(tabs.size());
        if (t != null) {
            b.append(",\"priv\":").append(t.priv).append(",\"home\":").append(t.home);
            b.append(",\"url\":").append(q(t.home ? "" : t.url)).append(",\"title\":").append(q(t.title));
            b.append(",\"youtubeWatch\":").append(!t.home && !t.priv && SponsorSegments.video(t.url) != null);
            b.append(",\"host\":").append(q(t.home || t.host == null ? "" : Shields.site(t.host)));
            b.append(",\"scriptsOff\":").append(t.scriptsOff).append(",\"extraCookieBlock\":").append(t.extraCookieBlock);
            b.append(",\"pausedHere\":").append(t.paused()).append(",\"why\":").append(q(t.report()));
            b.append(",\"blocked\":").append(t.blocked.get());
            b.append(",\"siteOn\":").append(siteOn(t.host));
            b.append(",\"siteForget\":").append(!t.priv && forgetSite(t.host));
            b.append(",\"desktop\":").append(t.desktop).append(",\"canBack\":").append(t.canBack).append(",\"canFwd\":").append(t.canFwd);
            b.append(",\"bookmarked\":").append(!t.home && has("bookmarks", t.url));
            b.append(",\"secure\":").append(t.url.startsWith("https://"));
        }
        b.append(",\"stats\":{\"blocked\":").append(statBlocked).append(",\"popups\":").append(statPopups)
                .append(",\"https\":").append(statHttps).append(",\"params\":").append(statParams).append('}');
        b.append(",\"level\":").append(level);
        Filters fl = Filters.cur;
        b.append(",\"trackerHits\":").append(t == null || t.home ? 0 : t.trackerHits.get());
        b.append(",\"trackerCount\":").append(Shields.trackers.length);
        b.append(",\"lists\":{\"builtin\":").append(Shields.builtIn).append(",\"total\":").append(Shields.count())
                .append(",\"rules\":").append(fl.network).append(",\"hide\":").append(fl.cosmetic).append(",\"busy\":").append(Shields.busy).append(",\"engine\":").append(NepalShield.statusJson())
                .append(",\"items\":[");
        for (int i = 0; i < Shields.LISTS.length; i++) {
            String[] l = Shields.LISTS[i];
            b.append(i > 0 ? "," : "").append("{\"id\":").append(q(l[0])).append(",\"name\":").append(q(l[1])).append(",\"lic\":").append(q(l[3]))
                    .append(",\"group\":").append(q(LabFilterCatalogue.group(l)))
                    .append(",\"tier\":").append(Shields.tier(l))
                    .append(",\"selected\":").append(Shields.chosen(this,l))
                    .append(",\"eligible\":").append(Shields.eligible(this,l,level,on("adblock_only",false)))
                    .append(",\"source\":").append(q(l[2]))
                    .append(",\"has\":").append(Shields.has(this, l[0])).append(",\"previous\":").append(Shields.previous(this, l[0]).exists())
                    .append(",\"held\":").append(prefs.getBoolean("hold_" + l[0], false)).append(",\"size\":").append(Shields.size(l[0]))
                    .append(",\"err\":").append(q(prefs.getString("err_" + l[0], ""))).append(",\"longLines\":").append(prefs.getInt("long_" + l[0], 0))
                    .append(",\"at\":").append(prefs.getLong("at_" + l[0], 0))
                    .append(",\"sha\":").append(q(prefs.getString("sha_" + l[0], ""))).append(",\"rulesN\":").append(prefs.getInt("rules_" + l[0], 0))
                    .append(",\"guard\":").append(q(prefs.getString("guard_" + l[0], ""))).append('}');
        }
        b.append("]}");
        b.append(",\"set\":{");
        String[] keys = {"strip_tracking", "cosmetic", "https_first", "block_3p", "block_popups", "gpc", "save_history", "clear_on_exit", "dark_pages", "js", "no_autoplay",
                "bar_bottom", "sleep_tabs", "no_images", "pip", "safe_browsing", "bg_play", "keep_screen",
                "dl_button", "auto_rotate", "gestures", "zoom_all", "private_pip", "restore_tabs", "recent_tabs", "yt_header", "pinch_video", "site_fullscreen", "yt_page_zoom", "yt_cards", "yt_sponsors", "strict_windows", "yt_skip", "netflix_mute", "cast_controls", "yt_mute", "yt_ads_enabled", "block_camera", "block_mic", "block_location", "secure_regular", "https_only", "fingerprint_guard", "strict_privacy", "hardware_lockdown",
                "amp_redirect", "debounce", "forget_all", "allow_fb", "allow_x", "allow_linkedin", "adblock_only",
                "close_all_exits", "yt_hide_shorts", "yt_hide_recs", "yt_hide_comments", "yt_hide_thumbs",
                "fp_farble", "fp_farble_strict", "cname_uncloak", "cast_button",
                "video_speed", "video_timeline", "video_player", "video_fit", "video_restore", "buffer_downloads", "show_rate", "cast_full", "save_full", "resume_downloads",
                "cookie_reject", "referrer_trim", "limit_prefetch", "temp_permissions",
                "private_lock", "private_default", "clear_idle", "utc_time", "screen_guard", "font_guard", "safer_js", "letterbox", "parallel_downloads"};
        if (switches == null) switches = new java.util.HashSet<>(java.util.Arrays.asList(keys));
        boolean hist = on("save_history", true);
        // Match the runtime defaults. Preserve saved preferences.
        boolean[] defs = {true, false, true, true, true, true, true, false, true, true,
                true, false, true, false, true, true, true, true, true, true,
                true, false, false, hist, hist, true, true, false, false, true,
                false, false, true, true, true, true, true, false, false, false,
                false, true, false, true, false, true, true, false, true, true,
                false, false, false, false, false, false, false, true, BuildConfig.LAB, true,
                true, true, true, true, true, true, true, true, true, true, true,
                true, true, true, true,
                false, false, false, false, false, false, false, false, false};
        for (int i = 0; i < keys.length; i++) b.append(i > 0 ? "," : "").append(q(keys[i])).append(':').append(on(keys[i], defs[i]));
        b.append(",\"daily_update\":").append(on("daily_update", true));
        b.append(",\"extreme_fingerprint\":").append(on("strict_privacy", true) && on("extreme_fingerprint", false));
        b.append(",\"tor_private\":").append(on("tor_private", false));
        b.append(",\"engine\":").append(q(prefs.getString("engine", "ddg"))).append(",\"zoom\":").append(prefs.getInt("text_zoom", 100))
                .append(",\"fit\":").append(q(videoFit)).append(",\"speed\":").append(q(speedName())).append('}');
        b.append(",\"guards\":").append(q(referrerGuard.status() + " · " + speculationGuard.status() + " · " + hardenedGuard.status()))
                .append(",\"profile\":").append(q(prefs.getString("privacy_profile", "")));
        b.append(",\"historyDays\":").append(historyDays()).append(",\"webrtc\":").append(q(webrtcPolicy()));
        b.append(",\"privacyDns\":").append(q(prefs.getString("privacy_dns", "default")))
                .append(",\"dnsStatus\":").append(q(enginePrivacy == null ? "Unknown" : enginePrivacy.dnsStatus()))
                .append(",\"fingerprintStatus\":").append(q(enginePrivacy == null ? "Unknown" : enginePrivacy.fingerprintStatus()))
                .append(",\"strictStatus\":").append(q(enginePrivacy == null ? "Unknown" : enginePrivacy.strictStatus()))
                .append(",\"hardwareStatus\":").append(q(hardwarePrivacy.status()));
        b.append(",\"video\":").append(t != null && t == mediaTab && mediaVideo).append(",\"canSave\":").append(canSaveVideo(t))
                .append(",\"noSaveSite\":").append(t != null && t == mediaTab && mediaVideo && noDownloadSite(t.host));
        b.append(",\"speaking\":").append(tts != null && tts.isSpeaking());
        b.append(",\"inQuick\":").append(t != null && !t.home && has("quick", t.url));
        b.append(",\"today\":").append(q(todayText));
        return b.append('}').toString();
    }

    private java.util.Set<String> switches;
    private boolean knownSwitch(String key) {
        return switches != null && switches.contains(key) || "daily_update".equals(key) || "extreme_fingerprint".equals(key) || "tor_private".equals(key);
    }
    private static boolean needsStrict(String key) { return "utc_time".equals(key) || "screen_guard".equals(key) || "font_guard".equals(key); }

    private void applyStudioPictures(boolean enabled) {
        if (!"tabs".equals(panelMode) || on("secure_regular", false)) return;
        prefs.edit().putBoolean("studio_page_thumbnails", enabled).apply();
        secureWindow();
        if (enabled) captureStudioPreview(cur);
        else clearStudioPreviews();
        notifyPanel();
    }

    private boolean studioPreviewsEnabled() {
        return on("studio_page_thumbnails", false) && !on("secure_regular", false);
    }

    private void clearPaintedStudioPreviews() {
        if (panelReady && panel != null) panel.evaluateJavascript("window.studioClearPictures&&studioClearPictures()", null);
    }

    private void clearStudioPreviews() {
        ++studioPreviewEpoch;
        studioPreviews.clear();
        clearPaintedStudioPreviews();
    }

    private void invalidateStudioDocument(Tab tab) {
        ++tab.studioDocument;
        tab.studioPageLoaded = false;
        if (studioPreviews.remove(tab.studioKey) != null && "tabs".equals(panelMode)) notifyPanel();
    }

    private boolean eligibleStudioPreview(Tab tab) {
        return tab != null && !tab.priv && !tab.home && !tab.errorPage && !tab.closing
                && tab.studioPageLoaded && tab.offlineFile == null && tab.host != null
                && (tab.url.startsWith("https://") || tab.url.startsWith("http://"));
    }

    private void captureStudioPreview(Tab tab) {
        if (!visibleNow || !studioPreviewsEnabled() || !eligibleStudioPreview(tab) || studioCaptureBusy
                || tab != cur || fullscreen || inPip || isInPictureInPictureMode()
                || tab.view == null || !tab.view.isAttachedToWindow()) return;
        final long document = tab.studioDocument, epoch = studioPreviewEpoch;
        studioCaptureBusy = true;
        try {
            tab.view.capturePixels().then(bitmap -> {
                if (bitmap == null) { studioCaptureBusy = false; return null; }
                new Thread(() -> {
                    String image = null;
                    try { image = encodeStudioPreview(bitmap); }
                    catch (RuntimeException ignored) { /* A failed capture leaves the initials visible. */ }
                    finally {
                        bitmap.recycle();
                        final String picture = image;
                        ui.post(() -> {
                            studioCaptureBusy = false;
                            if (picture == null || !visibleNow || isDestroyed() || !studioPreviewsEnabled()
                                    || epoch != studioPreviewEpoch || document != tab.studioDocument
                                    || !eligibleStudioPreview(tab) || !tabs.contains(tab)) return;
                            studioPreviews.remove(tab.studioKey);
                            studioPreviews.put(tab.studioKey, picture);
                            while (studioPreviews.size() > STUDIO_PREVIEW_LIMIT)
                                studioPreviews.remove(studioPreviews.keySet().iterator().next());
                            if ("tabs".equals(panelMode)) notifyPanel();
                        });
                    }
                }, "tab-preview-image").start();
                return null;
            }, error -> { studioCaptureBusy = false; return null; });
        } catch (RuntimeException ignored) { studioCaptureBusy = false; }
    }

    @androidx.annotation.WorkerThread
    private static String encodeStudioPreview(android.graphics.Bitmap bitmap) {
        final int width = bitmap.getWidth(), height = bitmap.getHeight();
        // Center-crop horizontally; use the top of the current visible viewport.
        final float scale = Math.max(256f / width, 160f / height);
        android.graphics.Bitmap thumb = android.graphics.Bitmap.createBitmap(256, 160,
                android.graphics.Bitmap.Config.RGB_565);
        try {
            android.graphics.Canvas canvas = new android.graphics.Canvas(thumb);
            canvas.drawColor(android.graphics.Color.WHITE);
            canvas.translate((256f - width * scale) / 2, 0);
            canvas.scale(scale, scale);
            canvas.drawBitmap(bitmap, 0, 0, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            if (!thumb.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, buffer)
                    || buffer.size() > 36000) return null;
            return android.util.Base64.encodeToString(buffer.toByteArray(), android.util.Base64.NO_WRAP);
        } finally { thumb.recycle(); }
    }

    private String tabsJson(boolean pictures) {
        pictures = pictures && studioPreviewsEnabled() && "tabs".equals(panelMode);
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            if (i > 0) b.append(',');
            b.append("{\"i\":").append(i).append(",\"key\":").append(t.studioKey).append(",\"title\":").append(q(t.home ? "New tab" : (t.title == null || t.title.isEmpty() ? t.url : t.title)))
                    .append(",\"url\":").append(q(t.home ? "" : t.url)).append(",\"priv\":").append(t.priv).append(",\"cur\":").append(t == cur);
            if (!t.priv && "tabs".equals(panelMode)) {
                b.append(",\"group\":").append(q(t.studioGroup))
                        .append(",\"used\":").append(t.studioUsed)
                        .append(",\"inactive\":").append(t != cur && !t.home && !(t == mediaTab && mediaPlaying)
                                && (t.studioUsed == 0 || android.os.SystemClock.elapsedRealtime() - t.studioUsed >= STUDIO_INACTIVE_MS));
            }
            if (pictures && eligibleStudioPreview(t)) {
                String picture = studioPreviews.get(t.studioKey);
                if (picture != null) b.append(",\"picture\":").append(q(picture));
            }
            b.append('}');
        }
        return b.append(']').toString();
    }

    private String closedJson() {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < closed.size(); i++)
            b.append(i > 0 ? "," : "").append("{\"i\":").append(i).append(",\"url\":").append(q(closed.get(i)[0])).append(",\"title\":").append(q(closed.get(i)[1])).append('}');
        return b.append(']').toString();
    }

    /** Bridge used by panel.html. Same names as the WebView release; unported ones do nothing. */
    public final class Bridge {
        private String onUi(Callable<String> c, String fallback) {
            if (Looper.myLooper() == Looper.getMainLooper()) { try { return c.call(); } catch (Exception e) { return fallback; } }
            final String[] out = new String[1];
            final Object lock = new Object();
            ui.post(() -> { synchronized (lock) { try { out[0] = c.call(); } catch (Throwable e) { out[0] = null; } lock.notifyAll(); } });
            synchronized (lock) {
                long end = System.currentTimeMillis() + 2000;
                while (out[0] == null && System.currentTimeMillis() < end) {
                    try { lock.wait(200); } catch (InterruptedException e) { break; }
                }
            }
            return out[0] == null ? fallback : out[0];
        }
        private void run(Runnable r) { ui.post(() -> { if (trusted()) r.run(); }); }
        /** Only the app's own page may use these functions. Nothing else can load there; this is a second lock. */
        private boolean trusted() {
            String u = panel == null ? null : panel.getUrl();
            return lockCover == null && panel != null && (u == null || u.equals(PANEL) || u.startsWith(PANEL + "#"));
        }

        @JavascriptInterface public boolean batteryFree() {
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                return pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
            } catch (Throwable e) { return true; }
        }
        @JavascriptInterface public void openBattery() {
            run(() -> {
                try { startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName()))); }
                catch (Exception e) {
                    try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); }
                    catch (Exception ignored) { toast("Open Android Settings → Apps → Nepal Browser → Battery → Unrestricted"); }
                }
            });
        }
        /** Battery saver back on: Android lets only you do this, in the app's own settings page (Battery → Optimised). */
        @JavascriptInterface public void openAppBattery() {
            run(() -> {
                try {
                    startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
                    toast("Tap Battery, then choose Optimised · Battery थिचेर Optimised छान्नुहोस्");
                } catch (Exception e) {
                    try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); }
                    catch (Exception ignored) { toast("Open Android Settings → Apps → Nepal Browser → Battery → Optimised"); }
                }
            });
        }
        @JavascriptInterface public String state() { return onUi(GeckoBrowserActivity.this::stateJson, "{}"); }
        @JavascriptInterface public String tabs() { return onUi(() -> tabsJson(false), "[]"); }
        @JavascriptInterface public String studioTabs(boolean pictures) { return onUi(() -> tabsJson(pictures), "[]"); }
        @JavascriptInterface public boolean studioPicturesEnabled() { return studioPreviewsEnabled(); }
        @JavascriptInterface public boolean studioPicturesProtected() { return on("secure_regular", false); }
        @JavascriptInterface public void studioSetPictures(boolean enabled) {
            run(() -> {
                if (!"tabs".equals(panelMode) || on("secure_regular", false)) return;
                if (enabled) {
                    new android.app.AlertDialog.Builder(GeckoBrowserActivity.this)
                            .setTitle("Show page thumbnails?")
                            .setMessage("Grid view can show pictures of regular pages, including sensitive information. Pictures stay in memory on this device. Private tabs never show pictures.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Turn on", (dialog, which) -> applyStudioPictures(true))
                            .show();
                } else applyStudioPictures(false);
            });
        }
        @JavascriptInterface public String bookmarks() { return onUi(() -> rows("bookmarks").toString(), "[]"); }
        @JavascriptInterface public String history() { return onUi(() -> rows("history").toString(), "[]"); }
        @JavascriptInterface public String quick() { return onUi(() -> rows("quick").toString(), "[]"); }
        @JavascriptInterface public String offline() { return Store.rows(Store.load(GeckoBrowserActivity.this, "offline.txt")); }
        @JavascriptInterface public String closed() { return onUi(GeckoBrowserActivity.this::closedJson, "[]"); }
        @JavascriptInterface public void go(String s) { run(() -> GeckoBrowserActivity.this.go(s)); }
        @JavascriptInterface public void newTab(boolean priv) { run(() -> GeckoBrowserActivity.this.newTab(null, priv)); }
        @JavascriptInterface public void switchTab(int i) { run(() -> { if (i >= 0 && i < GeckoBrowserActivity.this.tabs.size()) { select(GeckoBrowserActivity.this.tabs.get(i)); if (!cur.home) hidePanel(); } }); }
        @JavascriptInterface public void closeTab(int i) { run(() -> { if (i >= 0 && i < GeckoBrowserActivity.this.tabs.size()) GeckoBrowserActivity.this.closeTab(GeckoBrowserActivity.this.tabs.get(i)); notifyPanel(); }); }
        @JavascriptInterface public void studioOpen(long key, boolean privatePane) {
            run(() -> {
                if (!"tabs".equals(panelMode)) return;
                for (Tab tab : GeckoBrowserActivity.this.tabs) if (tab.studioKey == key && tab.priv == privatePane) {
                    select(tab);
                    if (!tab.home) hidePanel();
                    return;
                }
            });
        }
        @JavascriptInterface public boolean studioCanUndo() {
            return Boolean.parseBoolean(onUi(() -> Boolean.toString("tabs".equals(panelMode) && studioUndoAvailable()), "false"));
        }

        @JavascriptInterface public void studioUndo() {
            run(() -> {
                if (!"tabs".equals(panelMode) || !studioUndoAvailable()) return;
                String[] entry = studioUndoEntry;
                studioUndoEntry = null;
                closed.remove(entry);
                GeckoBrowserActivity.this.newTab(entry[0], false);
            });
        }

        @JavascriptInterface public void studioSetGroup(String keys, String name) {
            if (keys == null || keys.isEmpty() || keys.length() > 32000 || name == null || name.length() > 40) return;
            String label = name.trim().replaceAll("[\\p{Cc}\\p{Cf}]", "");
            java.util.Set<String> picked = new java.util.HashSet<>(java.util.Arrays.asList(keys.split(",")));
            run(() -> {
                if (!"tabs".equals(panelMode)) return;
                for (Tab t : GeckoBrowserActivity.this.tabs) {
                    if (!t.priv && picked.contains(Long.toString(t.studioKey))) t.studioGroup = label;
                }
                notifyPanel();
            });
        }

        @JavascriptInterface public void studioClose(String keys, boolean privatePane) {
            if (keys == null || keys.isEmpty() || keys.length() > 32000) return;
            // Match immutable process-local IDs, not indices that shift when another tab closes.
            java.util.Set<String> chosen = new java.util.HashSet<>(java.util.Arrays.asList(keys.split(",")));
            run(() -> {
                if (!"tabs".equals(panelMode)) return;
                studioUndoEntry = null;
                for (Tab tab : new ArrayList<>(GeckoBrowserActivity.this.tabs)) {
                    if (tab.priv != privatePane || !chosen.contains(Long.toString(tab.studioKey))) continue;
                    String[] earlier = closed.isEmpty() ? null : closed.get(0);
                    GeckoBrowserActivity.this.closeTab(tab);
                    if (!privatePane && chosen.size() == 1 && !closed.isEmpty() && closed.get(0) != earlier) {
                        String[] entry = closed.get(0);
                        studioUndoEntry = entry;
                        studioUndoUntil = android.os.SystemClock.elapsedRealtime() + STUDIO_UNDO_MS;
                        ui.postDelayed(() -> {
                            if (studioUndoEntry == entry) { studioUndoEntry = null; if ("tabs".equals(panelMode)) notifyPanel(); }
                        }, STUDIO_UNDO_MS);
                    }
                }
                if (!"tabs".equals(panelMode)) showPanel("tabs");
                else { secureWindow(); notifyPanel(); }
            });
        }
        @JavascriptInterface public void closeAll(boolean privOnly) {
            run(() -> { for (Tab t : new ArrayList<>(GeckoBrowserActivity.this.tabs)) if (!privOnly || t.priv) GeckoBrowserActivity.this.closeTab(t); notifyPanel(); });
        }
        @JavascriptInterface public void hide() { run(GeckoBrowserActivity.this::hidePanel); }
        @JavascriptInterface public void focusBar() { run(() -> { url.requestFocus(); InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(url, 0); }); }
        @JavascriptInterface public void action(String a) { run(() -> doAction(a == null ? "" : a)); }
        @JavascriptInterface public void set(String key, boolean v) {
            run(() -> {
                if (!knownSwitch(key)) { android.util.Log.w("NepalBrowserGecko", "unknown switch refused"); return; }
                if ("private_lock".equals(key) && v && (keyguard() == null || !keyguard().isDeviceSecure())) {
                    toast("Set a screen lock (PIN, pattern, fingerprint or face) on your phone first"); notifyPanel(); return;
                }
                if (needsStrict(key) && v && !on("strict_privacy", true)) { toast("Turn on the Strict privacy profile first"); notifyPanel(); return; }
                if ("extreme_fingerprint".equals(key) && v && !on("strict_privacy", true)) {
                    toast("Enable Strict privacy before using Extreme fingerprint protection");
                    notifyPanel();
                    return;
                }
                if ("tor_private".equals(key) && v != on("tor_private", false)) {
                    for (Tab t : tabs) if (t.priv) {
                        toast("Close all private tabs before changing Tor routing"); notifyPanel(); return;
                    }
                    torConfirmed = false;
                }
                SharedPreferences.Editor edit = prefs.edit().putBoolean(key, v);
                NepalSync.settingChanged(GeckoBrowserActivity.this, key);
                if (key.startsWith("fp_") || "cname_uncloak".equals(key) || "fingerprint_guard".equals(key) || "adblock_only".equals(key))
                    ui.post(() -> pushConfig());
                if ("strict_privacy".equals(key) && !v) edit.putBoolean("extreme_fingerprint", false);
                edit.apply();
                if ("secure_regular".equals(key)) {
                    if (v) clearStudioPreviews();
                    secureWindow();
                }
                if ("https_only".equals(key) && v) for (Tab t : tabs) t.httpAllowed = null;
                // The menu's one pop-up switch: off lets every pop-up and new window open, strict blocking included.
                if ("block_popups".equals(key)) {
                    if (!v) prefs.edit().putBoolean("strict_windows", false).apply();
                    toast(v ? "Pop-ups blocked" : "Pop-ups allowed · they open in a new tab");
                    notifyPanel();
                }
                if (!v && "save_history".equals(key)) { prefs.edit().putBoolean("restore_tabs", false).putBoolean("recent_tabs", false).apply(); notifyPanel(); }
                if (!on("recent_tabs", on("save_history", true))) closed.clear();
                if (!on("restore_tabs", on("save_history", true))) prefs.edit().remove("session").remove("session_titles").apply();
                applyRuntime();
                if ("js".equals(key)) {
                    if (!v && mediaTab != null) mediaGone(mediaTab);
                    for (Tab t : GeckoBrowserActivity.this.tabs) if (t.offlineFile == null) t.session.getSettings().setAllowJavascript(v && !t.scriptsOff);
                }
                if ("yt_ads_enabled".equals(key) || "netflix_mute".equals(key) || "yt_mute".equals(key) || "yt_skip".equals(key) || "yt_cards".equals(key) || "yt_sponsors".equals(key) || "js".equals(key))
                    for (Tab tab : GeckoBrowserActivity.this.tabs) youtubeTools(tab);
                if ("yt_ads_enabled".equals(key) || "js".equals(key)) pushConfig();
                if ("yt_header".equals(key)) for (Tab t : GeckoBrowserActivity.this.tabs) if (!t.home) page(t, "youtubeHeader", null, v);
                if (key.startsWith("yt_hide_")) for (Tab t : GeckoBrowserActivity.this.tabs) if (!t.home) page(t, "youtubeHide", null, ytHideMask());
                if ("strict_privacy".equals(key)) {
                    for (Tab t : GeckoBrowserActivity.this.tabs) syncTracking(t, t.host);
                    toast("Privacy profile changed · reload open pages");
                }
                if ("extreme_fingerprint".equals(key)) {
                    toast("Fingerprint profile changed · reopen pages and check engine status");
                    notifyPanel();
                }
                if ("hardware_lockdown".equals(key)) toast("Hardware policy changed · reload after engine readback");
                if ("fingerprint_guard".equals(key) || "https_only".equals(key) || "strict_privacy".equals(key) || "hardware_lockdown".equals(key)) notifyPanel();
                if ("no_images".equals(key) || "amp_redirect".equals(key)) pushConfig();
                if ("forget_all".equals(key)) prefs.edit().remove("forget_sites").apply();
                if ("adblock_only".equals(key)) {
                    for (Tab t : GeckoBrowserActivity.this.tabs) syncTracking(t, t.host);
                    new Thread(() -> {
                        try { Shields.reload(GeckoBrowserActivity.this); } catch (Throwable e) { problem("reloading block lists", e); }
                        NepalShield.recheck();
                        ui(() -> { pushConfig(); notifyPanel(); });
                    }, "shields").start();
                    toast(v ? "Adblock-only mode · privacy protections are off · reload pages" : "Privacy protections back on · reload pages");
                    notifyPanel();
                }
                if ("cookie_reject".equals(key)) pushConfig();
                if ("letterbox".equals(key)) letterbox();
                if ("temp_permissions".equals(key) && v) { grantsLookedAt = 0; expireGrants(); }
                if ("safer_js".equals(key)) toast("Engine parts changed · close and reopen the browser");
                if (needsStrict(key)) toast("Fingerprint masks changed · reload open pages");
                if (key.endsWith("_guard") || "safer_js".equals(key) || "utc_time".equals(key)) prefs.edit().remove("privacy_profile").apply();
                if ("tor_private".equals(key)) {
                    torConfirmed = false;
                    pushConfig();
                    if (v) checkTor(); else toast("Tor mode off · private tabs connect directly again");
                }
                if ("bar_bottom".equals(key)) placeBar();
                if ("sleep_tabs".equals(key)) {
                    if (cur != null) for (Tab t : GeckoBrowserActivity.this.tabs) if (t != cur && t.session.isOpen()) t.session.setActive(!v || (t == mediaTab && mediaPlaying));
                    scheduleTabSleep(4000L);
                }
                if ("pip".equals(key) || "private_pip".equals(key)) updatePip();
                if ("keep_screen".equals(key)) updateScreenOn();
                if ("dl_button".equals(key) || "cast_button".equals(key) || "cast_controls".equals(key)) {
                    updateDlFab();
                    notifyPanel();
                }
                if ("zoom_all".equals(key) || "yt_page_zoom".equals(key)) for (Tab t : GeckoBrowserActivity.this.tabs) if (!t.home) pageZoom(t);
                if ("cosmetic".equals(key)) for (Tab t : GeckoBrowserActivity.this.tabs) if (!t.home) pageStyles(t);
                if ("bg_play".equals(key)) {
                    for (Tab t : GeckoBrowserActivity.this.tabs) if (!t.home) page(t, "background", null, v || (inPip && t == mediaTab));
                    if (!v) {
                        if (mediaTab != null && mediaTab != cur && mediaPlaying) mediaCmd("pause");
                        MediaService.stop(GeckoBrowserActivity.this);
                    }
                }
            });
        }
        @JavascriptInterface public void siteForget(boolean v) {
            run(() -> {
                if (cur == null || cur.priv || cur.host == null) return;
                setForgetSite(cur.host, v);
                toast(v ? "This site will be forgotten when you close it" : "This site's data will be kept");
                notifyPanel();
            });
        }
        @JavascriptInterface public void setHistoryDays(int days) {
            run(() -> {
                int d = days == 1 || days == 7 || days == 30 || days == 90 || days == 180 || days == 365 || days == 1825 ? days : 0;
                prefs.edit().putInt("history_days", d).apply();
                pruneHistory();
                notifyPanel();
            });
        }
        @JavascriptInterface public void setWebrtc(String policy) {
            run(() -> {
                for (String w : WEBRTC_POLICIES) if (w.equals(policy)) { prefs.edit().putString("webrtc_policy", w).apply(); pushConfig(); notifyPanel(); return; }
            });
        }
        @JavascriptInterface public void setPrivacyDns(String id) {
            run(() -> {
                if (!PrivacyEngineOptions.dnsAllowed(id) || "default".equals(id)) return;
                if (on("tor_private", false)) { toast("Turn off Tor before changing browser DNS"); notifyPanel(); return; }
                prefs.edit().putString("privacy_dns", id).apply();
                applyRuntime(); notifyPanel();
            });
        }
        @JavascriptInterface public void videoFit(String mode) { run(() -> setFit(mode)); }
        @JavascriptInterface public void setEngine(String e) { prefs.edit().putString("engine", e).apply(); NepalSync.settingChanged(GeckoBrowserActivity.this, "engine"); }
        @JavascriptInterface public void siteShields(boolean onNow) {
            run(() -> {
                if (cur == null || cur.host == null) return;
                cur.pausedHost = null;
                setSite(cur.host, onNow);
                for (Tab tab : GeckoBrowserActivity.this.tabs) youtubeTools(tab);
                cur.resetReport();
                pushConfig();
                for (Tab t : GeckoBrowserActivity.this.tabs) if (t.host != null) syncTracking(t, t.host);
                cur.session.reload();
                updateBar();
            });
        }
        @JavascriptInterface public void removeBookmark(String u) { run(() -> removeRow("bookmarks", u)); }
        @JavascriptInterface public void removeHistory(String u) { run(() -> removeRow("history", u)); }
        @JavascriptInterface public void clearData(boolean cookies, boolean cache, boolean history) { run(() -> GeckoBrowserActivity.this.clearData(cookies, cache, history)); }
        @JavascriptInterface public void syncStart() { if (BuildConfig.ACCOUNT_PILOT) ui(() -> { NepalSync.start(GeckoBrowserActivity.this, NepalSync.pendingApplied, syncDone()); notifyPanel(); }); }
        @JavascriptInterface public void syncJoin(String code) { if (BuildConfig.ACCOUNT_PILOT && code != null && code.length() < 200) ui(() -> NepalSync.join(GeckoBrowserActivity.this, code, NepalSync.pendingApplied, syncDone())); }
        @JavascriptInterface public void syncNow() { if (BuildConfig.ACCOUNT_PILOT) ui(() -> { NepalSync.syncNow(GeckoBrowserActivity.this, NepalSync.pendingApplied, syncDone()); notifyPanel(); }); }
        @JavascriptInterface public void syncOff() { if (BuildConfig.ACCOUNT_PILOT) ui(() -> { NepalSync.off(GeckoBrowserActivity.this); toast("Sync is off on this phone. Synced data stays for your other phones."); notifyPanel(); }); }
        @JavascriptInterface public void syncDelete() {
            if (!BuildConfig.ACCOUNT_PILOT) return;
            ui(() -> new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle("Delete synced data?")
                    .setMessage("Deletes your encrypted bookmarks, settings and history from the sync server and turns sync off here. Each phone keeps its own copy. This cannot be undone.")
                    .setPositiveButton("Delete", (d, w) -> NepalSync.deleteServer(GeckoBrowserActivity.this, syncDone()))
                    .setNegativeButton("Cancel", null).show());
        }
        @JavascriptInterface public String syncCode() { return BuildConfig.ACCOUNT_PILOT && "settings".equals(panelMode) ? NepalSync.code(GeckoBrowserActivity.this) : null; }
        @JavascriptInterface public void syncKind(String k, boolean v) { if (BuildConfig.ACCOUNT_PILOT) { NepalSync.setKind(GeckoBrowserActivity.this, k, v); ui(GeckoBrowserActivity.this::notifyPanel); } }
        @JavascriptInterface public void clearRange(boolean cookies, boolean cache, boolean history, boolean perms, int hours) { run(() -> GeckoBrowserActivity.this.clearRange(cookies, cache, history, perms, Math.max(0, Math.min(hours, 24 * 365)))); }
        @JavascriptInterface public void resetStats() { run(() -> { statBlocked = statPopups = statHttps = statParams = 0; saveStats(); notifyPanel(); }); }
        @JavascriptInterface public void ctx(String what, boolean image) { run(() -> ctxDo(what, image ? ctxImage : ctxLink)); }
        @JavascriptInterface public void quickRemove(String u) { run(() -> removeRow("quick", u)); }
        @JavascriptInterface public void offlineRemove(String u) {
            Store.remove(GeckoBrowserActivity.this, "offline.txt", u);
            File f = offlineArchive(u);
            if (f != null) f.delete();
        }
        @JavascriptInterface public void openOffline(String u) { run(() -> GeckoBrowserActivity.this.openOffline(u)); }
        @JavascriptInterface public void reopen(int i) {
            run(() -> { if (i < 0 || i >= closed.size()) return; String[] c = closed.remove(i); GeckoBrowserActivity.this.newTab(c[0], false); });
        }
        @JavascriptInterface public void setZoom(int z) { run(() -> { prefs.edit().putInt("text_zoom", Math.max(50, Math.min(200, z))).apply(); applyRuntime(); }); }
        @JavascriptInterface public void setLevel(int lv) {
            run(() -> {
                int old = level;
                level = Math.max(0, Math.min(Shields.PRO, lv));
                prefs.edit().putInt("level", level).apply();
                applyRuntime();
                pushConfig();
                NepalShield.recheck();
                NepalSync.settingChanged(GeckoBrowserActivity.this, "level");
                for (Tab t : GeckoBrowserActivity.this.tabs) { syncTracking(t, t.host); youtubeTools(t); }
                if (level >= Shields.MAXIMUM) getAllLists(old != level && Math.max(old, level) >= Shields.EXTREME);
                else if (old >= Shields.EXTREME && old != level) new Thread(() -> {
                    try { Shields.reload(GeckoBrowserActivity.this); } catch (Throwable e) { problem("reloading block lists", e); }
                }).start();
                if (cur != null && !cur.home) { cur.resetReport(); if (cur != mediaTab && cur != fullTab && cur.attachmentUrl==null) cur.session.reload(); }
                updateBar();
            });
        }
        @JavascriptInterface public void downloadList(String id) {
            new Thread(() -> {
                int got = Shields.download(GeckoBrowserActivity.this, id);
                if (ListGuard.check(GeckoBrowserActivity.this).contains(id)) got = -1;
                NepalShield.recheck();
                final int n = got;
                ui(() -> { if (panelReady) panel.evaluateJavascript("window.UI&&UI.listDone(" + q(id) + "," + n + ")", null); });
            }).start();
        }
        @JavascriptInterface public void rollback(String id) {
            if (Shields.list(id) == null) return;
            ui(() -> new AlertDialog.Builder(GeckoBrowserActivity.this)
                    .setTitle("Restore previous filter list?")
                    .setMessage("This replaces the current list with the previous download and pauses automatic updates for this list. Tap Update to resume.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Restore", (d, w) -> new Thread(() -> {
                        boolean ok = Shields.undo(GeckoBrowserActivity.this, id);
                        ui(() -> { if (!isDestroyed()) { toast(ok ? "Previous list restored" : "No backup available or update in progress"); notifyPanel(); } });
                    }).start()).show());
        }
        @JavascriptInterface public void removeList(String id) {
            new Thread(() -> {
                final boolean removed = Shields.remove(GeckoBrowserActivity.this, id);
                ui(() -> { if (!removed) toast("Could not remove list. Wait for updates and retry."); notifyPanel(); });
            }).start();
        }
        @JavascriptInterface public void burn() { run(GeckoBrowserActivity.this::burn); }
        @JavascriptInterface public void find(String s) {
            run(() -> { if (cur == null || cur.home) return; if (s == null || s.isEmpty()) cur.session.getFinder().clear(); else cur.session.getFinder().find(s, 0); });
        }
        @JavascriptInterface public void findNext(boolean fwd) {
            run(() -> { if (cur != null && !cur.home) cur.session.getFinder().find(null, fwd ? 0 : GeckoSession.FINDER_FIND_BACKWARDS); });
        }
        @JavascriptInterface public void findClear() { run(() -> { if (cur != null) cur.session.getFinder().clear(); }); }
    }

    // ================= page tools extension (Gecko's way into pages) =================

    private void installExtension() {
        runtime.getWebExtensionController().ensureBuiltIn(EXT_URL, EXT_ID).accept(e -> ui.post(() -> {
            if (e == null || isDestroyed() || isFinishing()) return;
            runtime.getWebExtensionController().setAllowedInPrivateBrowsing(e, true).accept(
                    x -> ui.post(() -> { privateExtensionAllowed = x != null; extensionReady(x != null ? x : e); }),
                    err -> ui.post(() -> { privateExtensionAllowed = false; extensionReady(e); }));
        }), err -> ui.post(() -> problem("page tools extension", err)));
    }

    private void extensionReady(WebExtension e) {
        if (isDestroyed() || isFinishing()) return;
        ext = e;
        e.setMessageDelegate(backgroundDelegate, "browser");
        for (Tab t : tabs) attachExtension(t);
        for (PendingWindow p : pendingWindows) if (!p.child.closing) attachExtension(p.child);
    }

    private final WebExtension.MessageDelegate backgroundDelegate = new WebExtension.MessageDelegate() {
        @Override public GeckoResult<Object> onMessage(String app, Object message, WebExtension.MessageSender sender) {
            if (!(message instanceof JSONObject)) return null;
            JSONObject m = (JSONObject) message;
            if ("decide".equals(m.optString("type"))) {
                // Read the tab on this (UI) thread; match the filter lists on a worker so pages never wait on the screen.
                Tab t = extTabs.get(m.optInt("tabId", -1));
                boolean paused = t != null && t.paused();
                // Background messages can arrive before the tab mapping; never use local DNS for an unknown/private Tor request.
                try { m.put("nbPriv", t == null || t.priv || m.optBoolean("incognito")); } catch (Exception ignored) { }
                GeckoResult<Object> r = new GeckoResult<>();
                try { shieldsWorker.execute(() -> r.complete(paused ? 0 : decide(m))); }
                catch (RuntimeException closed) { r.complete(-1); }
                return r;
            }
            if ("cosmetic".equals(m.optString("type")) || "generic".equals(m.optString("type"))) {
                Tab t = extTabs.get(m.optInt("tabId", -1));
                boolean paused = t != null && t.paused();
                GeckoResult<Object> r = new GeckoResult<>();
                try { shieldsWorker.execute(() -> r.complete(paused ? "" : cosmeticFor(m))); }
                catch (RuntimeException closed) { r.complete(""); }
                return r;
            }
            if ("scriptlets".equals(m.optString("type"))) {
                Tab t = extTabs.get(m.optInt("tabId", -1));
                boolean paused = t != null && t.paused();
                GeckoResult<Object> r = new GeckoResult<>();
                try { shieldsWorker.execute(() -> r.complete(paused ? "" : scriptletsFor(m))); }
                catch (RuntimeException closed) { r.complete(""); }
                return r;
            }
            return null;
        }
        @Override public void onConnect(WebExtension.Port port) {
            bgPort = port;
            port.setDelegate(new WebExtension.PortDelegate() {
                @Override public void onPortMessage(Object message, WebExtension.Port p) { onBackgroundMessage(message); }
                @Override public void onDisconnect(WebExtension.Port p) { if (bgPort == p) {
                    bgPort = null; torConfirmed = false;
                    if (on("tor_private", false)) ui(() -> {
                        for (Tab tab : new ArrayList<>(tabs)) if (tab.priv) closeTab(tab);
                        toast("Tor protection disconnected. Private tabs closed for safety.");
                    });
                } }
            });
            pushConfig();
        }
    };

    private void attachExtension(Tab t) {
        if (ext == null) return;
        t.session.getWebExtensionController().setMessageDelegate(ext, new WebExtension.MessageDelegate() {
            // offline.html (the extension's page for saved pages) runs inside this tab
            @Override public GeckoResult<Object> onMessage(String app, Object message, WebExtension.MessageSender sender) {
                if (!(message instanceof JSONObject) || !sender.isTopLevel()) return null;
                JSONObject m = (JSONObject) message;
                if ("offline".equals(m.optString("type")) && t.offlineFile != null) return savedPage(m.optString("id"), m.optInt("from", 0));
                return null;
            }
            @Override public void onConnect(WebExtension.Port port) {
                port.setDelegate(new WebExtension.PortDelegate() {
                    @Override public void onPortMessage(Object message, WebExtension.Port p) {
                        try { onPageMessage(t, p, message); } catch (Throwable e) { problem("page message", e); }
                    }
                    @Override public void onDisconnect(WebExtension.Port p) { if (t.port == p) { t.port = null; t.pageReady = false; } }
                });
            }
        }, "browser");
    }

    private final long shieldsDeadline = android.os.SystemClock.elapsedRealtime() + 15000;

    /**
     * The lists need a moment after the app starts, while the last page is already loading. Its requests wait for them
     * (on the Shields worker, never on the screen): refusing them would show that page without its pictures and styles.
     */
    private boolean shieldsReady() {
        while (!Shields.loaded && !isDestroyed() && android.os.SystemClock.elapsedRealtime() < shieldsDeadline) {
            try { Thread.sleep(20); }
            catch (InterruptedException closing) { Thread.currentThread().interrupt(); break; }
        }
        return Shields.loaded;
    }

    /** Reason codes the panel and reports know (Shields.reasons): "Filter rule" and the user's own "Custom host". */
    private static final int NATIVE_BLOCK = 5, CUSTOM_HOST = 7;

    /**
     * Returns a reason number, or JSON when Nepal Shield (adblock-rust) wants a blank stand-in file ($redirect)
     * or a cleaned address ($removeparam). Without the native engine this is exactly the release's Shields.decide,
     * as in the release's shouldInterceptRequest.
     */
    private Object decide(JSONObject m) {
        try {
            if (level == 0) return 0;
            if (!shieldsReady()) return -1;
            String url = m.optString("url");
            String page = host(m.optString("page")), h = host(url);
            if (page == null || h == null || !Shields.onFor(this, page)) return 0;
            h = SiteDomains.canonical(h);
            page = SiteDomains.canonical(page);
            if (h.isEmpty() || page.isEmpty()) return 0;
            String kind = m.optString("kind");
            if (level >= Shields.MAXIMUM && !adblockOnly() && LabPrivacy.beacon(url, kind)) return 2;
            int social = BravePrivacy.social(SiteDomains.base(page), h, url, on("allow_fb", true), on("allow_x", true), on("allow_linkedin", false));
            if (social > 0) return social;
            if (social == BravePrivacy.SOCIAL_ALLOWED) return 0;      // allowed social embed: not blocked by the lists
            int k = level >= Shields.MAXIMUM ? Filters.type("sub_frame".equals(kind) ? "subdocument" : kind) : 0;
            if (level >= Shields.MAXIMUM) {
                NepalShield.ensure(this, level, adblockOnly(), lowMemoryCached());
                JSONObject n = NepalShield.check(url, m.optString("page"), kind, m.optString("method", "GET"), h);
                if (n != null) {
                    if (n.optBoolean("b")) {
                        String r = n.optString("r", "");
                        return r.isEmpty() ? (Object) NATIVE_BLOCK : "{\"reason\":" + NATIVE_BLOCK + ",\"redirect\":" + JSONObject.quote(r) + "}";
                    }
                    int j = Shields.decide(level, page, h, url, k);
                    // A list exception (@@) keeps a site working, as in Brave. The user's own blocked hosts still apply.
                    if (j != 0 && n.optBoolean("x") && j != CUSTOM_HOST) return 0;
                    if (j != 0) return j;
                    if (!n.optBoolean("x")) { int cn = uncloak(m, page, h, url, kind, k); if (cn != 0) return cn; }
                    String u = n.optString("u", "");
                    return u.isEmpty() ? (Object) 0 : "{\"reason\":0,\"url\":" + JSONObject.quote(u) + "}";
                }
            }
            int plain = Shields.decide(level, page, h, url, k);
            if (plain == 0 && level >= 2) { int cn = uncloak(m, page, h, url, kind, k); if (cn != 0) return cn; }
            return plain;
        } catch (Throwable e) { return -1; }
    }

    /**
     * CNAME uncloaking (Aggressive and higher): a first-party subdomain whose DNS alias points to another site is
     * checked again under its real name, with the native engine and the Java lists. 0 when it stays allowed.
     */
    private int uncloak(JSONObject m, String page, String h, String url, String kind, int k) {
        try {
            if (!on("cname_uncloak", true) || !CnameUncloak.supported() || adblockOnly()) return 0;
            String dns = prefs.getString("privacy_dns", "default");
            if (!"default".equals(dns) && !"system".equals(dns)) return 0;          // Secure DNS: never ask the phone's resolver
            if (m.optBoolean("nbPriv") && on("tor_private", false)) return 0;      // Tor: names only through Tor
            if (h.equals(page) || NepalShield.youtubeCore(h) || !SiteDomains.base(h).equals(SiteDomains.base(page))) return 0;
            String canon = CnameUncloak.canonical(h);
            if (canon == null) return 0;
            canon = SiteDomains.canonical(canon);
            if (canon.isEmpty() || SiteDomains.base(canon).equals(SiteDomains.base(page))) return 0;
            android.net.Uri u = android.net.Uri.parse(url);
            String cloaked = u.buildUpon().encodedAuthority(canon + (u.getPort() > 0 ? ":" + u.getPort() : "")).build().toString();
            int r = 0;
            if (level >= Shields.MAXIMUM) {
                JSONObject n = NepalShield.check(cloaked, m.optString("page"), kind, m.optString("method", "GET"), canon);
                if (n != null && n.optBoolean("b")) r = NATIVE_BLOCK;
            }
            if (r == 0) { int j = Shields.decide(level, page, canon, cloaked, k); if (j != 0 && j != CUSTOM_HOST) r = j; }
            if (r != 0) CnameUncloak.blocked++;
            return r;
        } catch (Throwable e) { return 0; }
    }

    private NepalSync.Done syncDone() {
        return (msg, ok) -> ui(() -> { toast(msg); notifyPanel(); });
    }

    /** Fingerprint randomisation: on unless Shields are off, Adblock-only mode is on or Gecko's own protection runs. */
    private boolean farbleOn() {
        return Shields.loaded && level > 0 && on("fp_farble", true) && !adblockOnly() && !on("fingerprint_guard", false)
                && !(on("strict_privacy", true) && on("extreme_fingerprint", false));
    }
    private org.json.JSONArray farbleOff() {
        org.json.JSONArray a = new org.json.JSONArray();
        for (String host : Shields.allow) { String b = SiteDomains.base(host); if (b != null && !b.isEmpty()) a.put(b); }
        return a;
    }

    private volatile int lowMem = -1;
    /** lowMemoryPhone(), asked once: decide() runs for every request. */
    private boolean lowMemoryCached() {
        if (lowMem < 0) lowMem = lowMemoryPhone() ? 1 : 0;
        return lowMem == 1;
    }

    /** Nepal Shield element hiding for one document or frame (Maximum and up), as JSON, or "". */
    private String cosmeticFor(JSONObject m) {
        try {
            if (!Shields.loaded || level < Shields.MAXIMUM) return "";
            String page = host(m.optString("page")), url = m.optString("url");
            if (page == null || !url.startsWith("http") || !Shields.onFor(this, page)) return "";
            boolean ready = NepalShield.ready();
            if ("generic".equals(m.optString("type"))) return ready ? NepalShield.hidden(m.optJSONArray("classes"), m.optJSONArray("ids"), m.optJSONArray("exc")) : "";
            String nativeResult = ready ? NepalShield.cosmetic(url) : "";
            // Only use the local fallback when native cosmetics are unavailable; respect filter-list exceptions.
            if (ready || (Filters.cur != null && Filters.cur.pageAllowed(page))) return nativeResult;
            String[] local = LabPrivacy.socialSelectors(url);
            if (local.length == 0) return "";
            JSONArray hide = new JSONArray();
            for (String css : local) hide.put(css);
            return new JSONObject().put("hide", hide).put("exc", new JSONArray()).put("proc", new JSONArray()).toString();
        } catch (Throwable e) { return ""; }
    }

    /** Brave / uBlock Origin scriptlet rules for one page or frame (Maximum and up), as JSON, or "". */
    private String scriptletsFor(JSONObject m) {
        try {
            if (!Shields.loaded || level < Shields.MAXIMUM) return "";
            String page = host(m.optString("page")), h = host(m.optString("url"));
            if (page == null || h == null || !Shields.onFor(this, page)) return "";
            String rules = Shields.scriptlets(level, SiteDomains.canonical(page), SiteDomains.canonical(h));
            return rules == null ? "" : rules;
        } catch (Throwable e) { return ""; }
    }

    // ================= Tor for private tabs (through Orbot) =================
    static final String ORBOT = "org.torproject.android";
    static final int TOR_SOCKS_PORT = 9050;
    private volatile boolean torConfirmed, privateExtensionAllowed;
    private volatile boolean filterDegraded;

    private boolean orbotInstalled() {
        try { getPackageManager().getPackageInfo(ORBOT, 0); return true; } catch (Exception e) { return false; }
    }

    /** Is Orbot's SOCKS port answering on this phone? Runs off the UI thread. */
    private static boolean torPortOpen() {
        try (java.net.Socket so = new java.net.Socket()) {
            so.connect(new java.net.InetSocketAddress("127.0.0.1", TOR_SOCKS_PORT), 700);
            return true;
        } catch (Exception e) { return false; }
    }

    /** After Tor mode is turned on: make sure Orbot is there and running, and say what happens. */
    private void checkTor() {
        if (!on("tor_private", false)) return;
        if (!orbotInstalled()) {
            new AlertDialog.Builder(this).setTitle("Orbot is needed for Tor")
                    .setMessage("Tor mode sends private tabs through the Tor network using the free Orbot app from the Tor Project. "
                            + "Private tabs will not load until Orbot is installed and connected.")
                    .setNegativeButton("Later", null)
                    .setPositiveButton("Get Orbot", (d, w) -> {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + ORBOT))); }
                        catch (Exception e) {
                            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + ORBOT))); }
                            catch (Exception ignored) { toast("Install Orbot from the Play Store or F-Droid"); }
                        }
                    }).show();
            return;
        }
        new Thread(() -> {
            boolean up = torPortOpen();
            ui.post(() -> {
                if (isFinishing() || isDestroyed() || !on("tor_private", false)) return;
                if (up) { toast("Orbot SOCKS port is responding. Check your Tor IP before private browsing."); return; }
                try {
                    Intent start = new Intent("org.torproject.android.intent.action.START");
                    start.setPackage(ORBOT);
                    start.putExtra("org.torproject.android.intent.extra.PACKAGE_NAME", getPackageName());
                    sendBroadcast(start);
                } catch (Exception ignored) { }
                Intent open = getPackageManager().getLaunchIntentForPackage(ORBOT);
                toast("Start Orbot and connect · private tabs load only through Tor");
                if (open != null) try { startActivity(open); } catch (Exception ignored) { }
            });
        }, "Tor check").start();
    }

    private void onBackgroundMessage(Object message) {
        if (!(message instanceof JSONObject)) return;
        JSONObject m = (JSONObject) message;
        String type = m.optString("type");
        if ("filter-degraded".equals(type)) { filterDegraded = true; return; }
        if ("filter-healthy".equals(type)) { filterDegraded = false; return; }
        if ("tor-ready".equals(type)) {
            boolean dns = enginePrivacy != null && enginePrivacy.systemDnsReady(), was = torConfirmed;
            torConfirmed = privateExtensionAllowed && dns && m.optBoolean("on") && on("tor_private", false) && m.optBoolean("ready");
            if (on("tor_private", false)) android.util.Log.i("NepalBrowserGecko", "tor mode confirmed " + torConfirmed + ": private tabs " + privateExtensionAllowed + ", dns " + dns + ", proxy " + m.optBoolean("ready"));
            // A link that came in before the protection was ready opens now, not only when the person tries again.
            if (torConfirmed && !was) for (Tab t : new ArrayList<>(tabs)) if (t.priv && t.torWaiting != null) { String u = t.torWaiting; t.torWaiting = null; load(t, u); }
            notifyPanel(); return;
        }
        if ("blocked".equals(type)) {
            int tabId = m.optInt("tabId", -1);
            int reason = m.optInt("reason", 0);
            String h = m.optString("host");
            Tab t = extTabs.get(tabId);
            if (t != null) { countBlock(t, h, reason); return; }
            if (tabId < 0) return;
            List<int[]> early = earlyBlocks.get(tabId);
            if (early == null) { if (earlyBlocks.size() > 50) { earlyBlocks.clear(); earlyHosts.clear(); } earlyBlocks.put(tabId, early = new ArrayList<>()); }
            if (early.size() < 300) { early.add(new int[]{reason}); earlyHosts.put(tabId + ":" + early.size(), h); }
        } else if ("media".equals(type)) {
            Tab t = extTabs.get(m.optInt("tabId", -1));
            String u = m.optString("url");
            if (t == null || t.priv || t.home || !HlsStream.web(u) || u.length() > 8192) return;
            String page = host(m.optString("page"));
            if (page == null || t.host == null || !SiteDomains.canonical(page).equals(SiteDomains.canonical(t.host))) return;
            String frame = host(m.optString("frame"));
            if (frame != null && noDownloadSite(frame)) return;            // a no-download site's player embedded here
            if (noDownloadSite(Uri.parse(u).getHost())) return;
            if (!t.castSeen.containsKey(u)) {
                if (t.castSeen.size() >= 24) t.castSeen.remove(t.castSeen.keySet().iterator().next());
                t.castSeen.put(u, new Found(u, m.optString("mime"), m.optLong("size", -1), m.optBoolean("hls")));
                if (t == cur) updateCastFab();
            }
            if (m.optBoolean("castOnly")) return;
            if (t.found.containsKey(u)) return;
            if (t.found.size() >= 16) t.found.remove(t.found.keySet().iterator().next());
            t.found.put(u, new Found(u, m.optString("mime"), m.optLong("size", -1), m.optBoolean("hls")));
            if (t == cur) updateDlFab();
            if (dlFullBtn != null && t == fullTab) dlFullBtn.setVisibility(canSaveFull(t) ? View.VISIBLE : View.GONE);
        } else if ("ready".equals(type)) pushConfig();
        else if ("log".equals(type)) android.util.Log.i("NepalBrowserGecko", "page-tools status event");
    }
    private final java.util.Map<String, String> earlyHosts = new java.util.HashMap<>();

    private void countBlock(Tab t, String host, int reason) {
        if (reason <= 0) return;
        String h = host == null ? "" : SiteDomains.canonical(host);
        t.record(h, reason);
        if (reason == 2) t.trackerHits.incrementAndGet();
        long n = t.blocked.incrementAndGet();
        if (!t.priv) statBlocked++;
        if (t == cur && !countQueued) {
            countQueued = true;
            ui.postDelayed(() -> {
                countQueued = false;
                if (cur == null) return;
                long b = cur.blocked.get();
                count.setText(b > 99 ? "99+" : String.valueOf(b));
                count.setVisibility(b > 0 ? View.VISIBLE : View.GONE);
                if ("shields".equals(panelMode)) notifyPanel();
            }, 300);
        }
    }
    private boolean countQueued;

    private void onPageMessage(Tab t, WebExtension.Port p, Object message) {
        if (t.closing || exiting || isDestroyed()) return;
        // Very fast child pages can connect before the next handoff timer. Promote only if
        // Gecko has already opened the session, so the initial hello isn't lost.
        if (t.engineOpening && t.session.isOpen()) {
            for (PendingWindow request : new ArrayList<>(pendingWindows)) {
                if (request.child == t) { finishWindowHandoff(request); break; }
            }
        }
        if (!(message instanceof JSONObject) || !tabs.contains(t) || t.closing) return;
        JSONObject m = (JSONObject) message;
        String type = m.optString("type");
        switch (type) {
            case "hello":
                t.port = p;
                t.doc = m.optString("doc");
                t.pageReady = false;
                if (t.home) return;
                pageStyles(t);
                hideAds(t);
                break;
            case "tab": {
                if (p != t.port) return;
                int id = m.optInt("tabId", -1);
                if (id < 0) return;
                if (t.extTab >= 0 && t.extTab != id) extTabs.remove(t.extTab);
                t.extTab = id;
                extTabs.put(id, t);
                List<int[]> early = earlyBlocks.remove(id);
                if (early != null) for (int i = 0; i < early.size(); i++) countBlock(t, earlyHosts.remove(id + ":" + (i + 1)), early.get(i)[0]);
                break;
            }
            case "ready":
                if (p != t.port) return;
                t.pageReady = true;
                injectMedia(t);
                break;
            case "media":
                if (p != t.port || !t.doc.equals(m.optString("doc"))) return;
                if (!on("js", true) || t.scriptsOff) return;
                onMedia(t, m.optString("s"), m.optString("title"));
                break;
            case "reply-part": {
                String rid = m.optString("id");
                if (waitingPort.get(rid) != p) return;                 // not this tab's call
                int i = m.optInt("i", -1), n = m.optInt("n", 0);
                String data = m.optString("data", "");
                StringBuilder b = replyParts.get(rid);
                if (i == 0 && b == null && n > 0 && n <= 120) { b = new StringBuilder(); replyParts.put(rid, b); replyPartNext.put(rid, 0); }
                Integer next = replyPartNext.get(rid);
                if (b == null || next == null || i != next) { replyParts.remove(rid); replyPartNext.remove(rid); return; }   // out of order: let it time out
                b.append(data);
                if (i + 1 < n) { replyPartNext.put(rid, i + 1); return; }
                replyParts.remove(rid); replyPartNext.remove(rid);
                waitingPort.remove(rid);
                java.util.function.Consumer<Object> cb = waiting.remove(rid);
                if (cb != null) cb.accept(b.toString());
                break;
            }
            case "reply": {
                String rid = m.optString("id");
                if (waitingPort.get(rid) != p) return;                 // not this tab's call
                waitingPort.remove(rid);
                java.util.function.Consumer<Object> cb = waiting.remove(rid);
                Object v = m.opt("value");
                if (cb != null) cb.accept(v == JSONObject.NULL ? null : v);
                break;
            }
            default: break;
        }
    }

    /** Long answers arriving in pieces ("reply-part"), by call id; dropped when the call times out. */
    private final java.util.HashMap<String, StringBuilder> replyParts = new java.util.HashMap<>();
    private final java.util.HashMap<String, Integer> replyPartNext = new java.util.HashMap<>();

    /** Sends one request to a tab's page; the answer (or null after the time limit) goes to cb on the UI thread. */
    private void call(Tab t, JSONObject msg, java.util.function.Consumer<Object> cb, long timeoutMs) {
        if (t == null || t.port == null || t.home) { if (cb != null) cb.accept(null); return; }
        // Unguessable and bound to this tab's page: a site cannot answer a call meant for itself or another tab.
        String id = "c" + (nextCall++) + "-" + Long.toHexString(callSalt.nextLong());
        try { msg.put("id", id); } catch (Exception ignored) { }
        if (cb != null) {
            waiting.put(id, cb);
            waitingPort.put(id, t.port);
            ui.postDelayed(() -> { waitingPort.remove(id); replyParts.remove(id); replyPartNext.remove(id); java.util.function.Consumer<Object> c = waiting.remove(id); if (c != null) c.accept(null); }, timeoutMs);
        }
        try { t.port.postMessage(msg); } catch (Throwable e) { waitingPort.remove(id); java.util.function.Consumer<Object> c = waiting.remove(id); if (c != null) c.accept(null); }
    }

    /** window.__nbMedia.method(args) in the page (what the release runs with evaluateJavascript). */
    void page(Tab t, String method, java.util.function.Consumer<Object> cb, Object... args) {
        if (t == null || t.scriptsOff || !on("js", true) || t.offlineFile != null) { if (cb != null) cb.accept(null); return; }
        try {
            JSONArray a = new JSONArray();
            if (args != null) for (Object x : args) a.put(x instanceof Float ? (double) (Float) x : x);
            call(t, new JSONObject().put("op", "page").put("method", method).put("args", a), cb, 4000);
        } catch (Exception e) { if (cb != null) cb.accept(null); }
    }

    /** One of the release's page scripts (reader, listen text, cookie notices, element hiding, zoom, site styles). */
    void exec(Tab t, String code, java.util.function.Consumer<Object> cb) {
        try { call(t, new JSONObject().put("op", "exec").put("code", code), cb, 8000); }
        catch (Exception e) { if (cb != null) cb.accept(null); }
    }

    private void insertCss(Tab t, String css) {
        try { call(t, new JSONObject().put("op", "css").put("css", css), null, 4000); } catch (Exception ignored) { }
    }

    /** What the background page needs to decide alone (no request goes to the app when Shields are off). */
    private void pushConfig() {
        if (bgPort == null) return;
        try { bgPort.postMessage(new JSONObject().put("type", "config").put("level", level).put("noImages", on("no_images", false))
                .put("ytClean", Shields.loaded && level > 0 && on("js", true) && on("yt_ads_enabled", true) && Shields.onFor(this, "youtube.com"))
                .put("lab", BuildConfig.LAB).put("tor", on("tor_private", false)).put("torPort", TOR_SOCKS_PORT)
                .put("webrtc", webrtcPolicy()).put("amp", on("amp_redirect", true))
                .put("consent", on("cookie_reject", true) && level > 0).put("consentOff", farbleOff()).put("identity", identity)
                .put("farble", farbleOn()).put("farbleStrict", on("fp_farble_strict", BuildConfig.LAB) || level >= Shields.PRO)
                .put("farbleOff", farbleOff())); }
        catch (Exception ignored) { }
    }

    /** The release's onPageFinished styles: ad boxes (Aggressive up, or the setting) and cookie notices. */
    private void pageStyles(Tab t) {
        if (!protectedPage(t)) return;
        // A cookie notice is hidden only after its reject button could be pressed: a hidden notice answers nothing.
        boolean later = level >= 2 && on("cookie_reject", true);
        String css = (level >= 2 || on("cosmetic", false) ? Shields.CSS : "") + (level >= 2 && !later ? Shields.COOKIE_CSS : "");
        if (css.length() > 0) insertCss(t, css);
        final String page = t.url;
        if (later) ui.postDelayed(() -> { if (tabs.contains(t) && !t.home && java.util.Objects.equals(page, t.url) && protectedPage(t)) insertCss(t, Shields.COOKIE_CSS); }, 3500);
    }

    /** Maximum and higher: element-hiding rules of the downloaded lists (the release's hideAds). */
    private void hideAds(Tab t) {
        try {
            if (level < Shields.MAXIMUM || !protectedPage(t)) return;
            Filters f = Filters.cur;
            String h = t.host.toLowerCase(Locale.ROOT);
            if (f.isEmpty() || f.pageAllowed(h)) return;
            String js = f.hideScript(h, !lowMemoryPhone() || level >= Shields.EXTREME);
            if (js != null) exec(t, js, null);
        } catch (Throwable e) { problem("ad-box hiding", e); }
    }

    private void afterPage(Tab t) {
        if (protectedPage(t) && level >= 2) ui.postDelayed(() -> { if (tabs.contains(t) && !t.home) exec(t, Shields.COOKIE_JS, null); }, 1200);
        extensions.apply(t, t.url);
        pageZoom(t);
    }

    private void pageZoom(Tab t) {
        if (on("zoom_all", false) && NavigationPolicy.pageZoom(t.host, on("yt_page_zoom", false))) exec(t, Extras.ZOOM_JS, null);
    }

    /** Called by StyleExtensions (site styles) with the release's own style script for this site. */
    void siteStyle(Tab tab, String host, String css, String script, Object unused) {
        if (tab.priv || tab.home || !host.equals(tab.host)) return;
        exec(tab, script, null);
    }

    void ui(Runnable r) {
        ui.post(() -> { try { r.run(); } catch (Throwable e) { problem("screen action", e); } });
    }

    void problem(String where, Throwable e) {
        try {
            CrashLog.note(this, where + ": " + CrashLog.safeThrowable(e));
        } catch (Throwable ignored) { }
    }

    // ================= media on pages (release media.js) and background play =================

    static boolean videoToolsHost(String h) {
        String host = Shields.site(h);
        return host.equals("youtube.com") || host.equals("m.youtube.com") ||
                host.equals("music.youtube.com") || host.equals("youtube-nocookie.com") || host.equals("netflix.com");
    }

    private void injectMedia(Tab t) {
        if (t.home || t.scriptsOff || !tabs.contains(t)) return;
        page(t, "background", null, on("bg_play", true) || (inPip && t == mediaTab));
        page(t, "youtubeHeader", null, on("yt_header", true));
        page(t, "youtubeHide", null, ytHideMask());
        youtubeTools(t);
    }

    private String eligibleVideo(Tab t) {
        if (t.priv || t.home || !on("js", true) || !on("yt_ads_enabled", true) || !on("yt_sponsors", false) || !protectedPage(t)) return null;
        return SponsorSegments.video(t.url);
    }

    private void youtubeTools(Tab t) {
        if (t == null || t.home || t.pending != null || exiting || isDestroyed() || !tabs.contains(t) || t.host == null) return;
        String host = Shields.site(t.host);
        if (t.sponsorId == null && !videoToolsHost(host)) return;
        boolean shields = protectedPage(t);
        boolean youtubeAds = shields && on("yt_ads_enabled", true);
        boolean cards = youtubeAds && on("yt_cards", true);
        boolean skip = youtubeAds && t == cur && (hasWindowFocus() || inPip) && on("yt_skip", true);
        boolean mute = host.equals("netflix.com") ? shields && on("netflix_mute", true) : youtubeAds && on("yt_mute", true);
        page(t, "cards", null, cards, skip, mute, shields ? level : 0);
        String id = eligibleVideo(t);
        if (id != null && id.equals(t.sponsorId)) return;
        t.sponsorId = null;
        int generation = ++t.sponsorGeneration;
        page(t, "sponsors", null, "", new JSONArray());
        if (id == null || t != cur || t != mediaTab || !mediaPlaying || !mediaVideo || segmentWorker.isShutdown()) return;
        t.sponsorId = id;
        String document = t.doc;
        int[] sponsorModes = SponsorSegments.modes(prefs);
        double sponsorMinimum = SponsorSegments.minimum(prefs)/2.0;
        segmentWorker.execute(() -> {
            if (!on("yt_ads_enabled", true) || !on("yt_sponsors", false) || generation != t.sponsorGeneration) return;
            String ranges = SponsorSegments.fetch(id, sponsorModes, sponsorMinimum);
            ui(() -> {
                if (isDestroyed() || exiting || !tabs.contains(t) || generation != t.sponsorGeneration
                        || !document.equals(t.doc) || !id.equals(eligibleVideo(t))) return;
                try { page(t, "sponsors", null, id, new JSONArray(ranges)); } catch (Exception ignored) { }
            });
        });
    }

    /** s = "has,playing,isVideo,width,height[,ended,canSave,speed,userPaused,adMasked,pending]" from media.js */
    private void onMedia(Tab t, String s, String title) {
        if (!tabs.contains(t) || s == null || s.length() > 100 || t.home) return;
        String[] p = s.split(",");
        if (p.length < 5) return;
        boolean has = "1".equals(p[0]), playing = "1".equals(p[1]), video = "1".equals(p[2]);
        boolean ended = p.length > 5 && "1".equals(p[5]);
        boolean canSave = p.length > 6 && "1".equals(p[6]);
        if (nativeOpen && playing) { page(t, "pause", null); return; }
        boolean wasPlaying = t == mediaTab && mediaPlaying;
        int w = 0, h = 0;
        try { w = Integer.parseInt(p[3]); h = Integer.parseInt(p[4]); } catch (Exception ignored) { }
        if (t.detectedVideo != (has && video)) {
            t.detectedVideo = has && video;
            if (t == cur) updateCastFab();
        }
        if (!has) { if (t == mediaTab) mediaGone(t); return; }
        if ((t != cur || (!visibleNow && !inPip && !pipPlayback.entering(t, android.os.SystemClock.elapsedRealtime()))) && playing && !on("bg_play", true)) { page(t, "pause", null); return; }
        if (t != cur && t != mediaTab) return; // autoplay in another tab cannot take over the foreground player
        if (mediaTab != null && mediaTab != t) {
            if (!playing) return;                               // another tab's paused video does not take over
            page(mediaTab, "pause", null);                      // one thing plays at a time
        }
        if (playing && !wasPlaying && t == pipTab && inPip) pipPlayback.command(true);
        speed = MediaPolicy.speed(p.length > 7 ? p[7] : "1");
        if (speedBtn != null && fullTab == t) speedBtn.setText(speedName());
        mediaTab = t;
        mediaPlaying = playing;
        mediaVideo = video;
        if (fullTab == t && t == cur && fullTools() && toolsOverlay == null) addFullscreenTools();
        t.playing = playing;
        adMasked = video && p.length > 9 && "1".equals(p[9]) && t.host != null && videoToolsHost(t.host);
        if (playing && video && t == cur && !t.priv && on("yt_sponsors", false)) youtubeTools(t);
        mediaDownloadable = canSave && video;
        mediaW = w > 0 && h > 0 ? w : 16;
        mediaH = w > 0 && h > 0 ? h : 9;
        if (dlFullBtn != null && t == fullTab) dlFullBtn.setVisibility(canSaveFull(t) ? View.VISIBLE : View.GONE);
        // The person paused it themself: the floating window must not start it again.
        if (!playing && p.length > 8 && "1".equals(p[8])) { pipPlayback.command(false); stopProbes(); cancelRecovery(); }
        if (ended) { cancelRecovery(); stopProbes(); pipPlayback.clear(); }
        if (!inPip && playing && hasWindowFocus()) pipPlayback.clear();
        if (inPip && t == pipTab && video) {
            refreshPipLayout();
            if (playing) {
                cancelRecovery();
                pipPlayback.enter(t, true, android.os.SystemClock.elapsedRealtime());
                if (probeIndex == 0) startProbes();
            } else if (!ended) {
                if (wasPlaying) pipPlayback.interrupted(t);
                recoverPipPlayback(t);
            }
        }
        boolean bg = on("bg_play", true);
        if (bg) {
            if (playing && !inPip && visibleNow) {
                askNotifications();
                if (video) offerBattery();
            }
            String site = t.priv || t.host == null ? "" : Shields.site(t.host);
            MediaService.update(this, t.priv ? "Private playback" : title == null || title.length() == 0 ? site : title, site, playing,
                    (visibleNow || batteryFreeNow()) && !isFinishing());
        }
        if (wasPlaying && !playing && ended) MediaService.update(this, MediaService.title, MediaService.site, false, false);
        updatePip();
        updateScreenOn();
        updateDlFab();
        if ("menu".equals(panelMode)) notifyPanel();
    }

    /** The page with the video was closed or left. */
    private void mediaGone(Tab t) {
        if (t != mediaTab) return;
        mediaTab = null;
        speed = 1f;
        mediaW = 16; mediaH = 9;
        mediaPlaying = mediaVideo = mediaDownloadable = adMasked = false;
        t.playing = false;
        if (dlFullBtn != null) dlFullBtn.setVisibility(View.GONE);
        if (speedBtn != null) speedBtn.setText(speedName());
        // Away from the screen (for example the next episode loads with the screen off): keep the notification, paused.
        if (!visibleNow && on("bg_play", true) && !isFinishing() && MediaService.inst != null)
            MediaService.update(this, MediaService.title, MediaService.site, false, false);
        else MediaService.stop(this);
        updatePip();
        updateScreenOn();
        updateDlFab();
        if ("menu".equals(panelMode)) notifyPanel();
    }

    /** A button in the notification, lock screen, headphones or floating window. */
    void mediaCmd(final String cmd) {
        ui(() -> {
            Tab t = mediaTab;
            if (t == null) {
                // A page whose script is off: Gecko's own media controls.
                Tab g = cur;
                if (g != null && g.gmedia != null) {
                    if ("pause".equals(cmd) || "stop".equals(cmd)) g.gmedia.pause(); else if ("play".equals(cmd)) g.gmedia.play();
                    else if ("back".equals(cmd)) g.gmedia.seekBackward(); else if ("fwd".equals(cmd)) g.gmedia.seekForward();
                }
                if ("stop".equals(cmd)) MediaService.stop(this);
                return;
            }
            boolean pausing = "pause".equals(cmd) || "stop".equals(cmd) || ("toggle".equals(cmd) && mediaPlaying);
            if (pausing || "play".equals(cmd) || "toggle".equals(cmd)) {
                cancelRecovery();
                pipPlayback.command(!pausing);     // a deliberate choice: recovery must not undo it
                if (pausing) stopProbes();
            }
            if ("play".equals(cmd)) page(t, "play", null);
            else if ("pause".equals(cmd) || "stop".equals(cmd)) page(t, "pause", null);
            else if ("back".equals(cmd)) page(t, "seek", null, -10);
            else if ("fwd".equals(cmd)) page(t, "seek", null, 10);
            else page(t, "toggle", null);
            if ("stop".equals(cmd)) MediaService.stop(this);
        });
    }

    /** Android 13+: the media notification needs permission; asked once, the first time something plays. */
    private void askNotifications() {
        if (askedNotif || Build.VERSION.SDK_INT < 33) return;
        askedNotif = true;
        if (prefs.getBoolean("asked_notif", false)) return;
        try {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                prefs.edit().putBoolean("asked_notif", true).apply();
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 31);
            }
        } catch (Exception ignored) { }
    }

    private boolean batteryFreeNow() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable e) { return false; }
    }

    /** Non-modal onboarding; the privacy choice is always available in Settings. */
    private void offerStrictNotice() {
        if (prefs.getBoolean("strict_notice_shown", false) || lockCover != null || !hasWindowFocus()) return;
        prefs.edit().putBoolean("strict_notice_shown", true).apply();
        if (on("strict_privacy", true)) toast("Strict privacy is on · change in Settings → Privacy & local data");
    }

    private void offerBattery() {
        if (askedBattery || prefs.getBoolean("asked_battery", false)) return;
        askedBattery = true;
        ui.postDelayed(() -> {
            try {
                if (!visibleNow || inPip || !mediaPlaying || batteryFreeNow() || isFinishing()) return;
                prefs.edit().putBoolean("asked_battery", true).apply();
                new AlertDialog.Builder(this)
                        .setTitle("Keep videos playing with the screen off?")
                        .setMessage("This phone may stop Nepal Browser a few minutes after the screen turns off, to save battery. "
                                + "Turn the battery saver off for Nepal Browser, and videos and music keep playing.\n\n"
                                + "स्क्रिन बन्द हुँदा पनि भिडियो बजिरहन ब्याट्री बचत बन्द गर्नुहोस्।\n\nYou can change this later in Settings → Battery saver.")
                        .setPositiveButton("Turn off saver", (d, w) -> {
                            try { startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName()))); }
                            catch (Exception e) { try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); } catch (Exception ignored) { } }
                        })
                        .setNegativeButton("Not now", null)
                        .show();
            } catch (Throwable e) { problem("battery tip", e); }
        }, 5000);
    }

    private boolean unmetered() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            return cm != null && !cm.isActiveNetworkMetered();
        } catch (Exception e) { return false; }
    }

    private boolean lowMemoryPhone() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            return am != null && (am.isLowRamDevice() || am.getMemoryClass() < 160);
        } catch (Throwable e) { return false; }
    }

    // ================= floating video buttons =================

    private PictureInPictureParams pipParams() {
        PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
        int w = mediaW, h = mediaH;
        if (mediaTab != cur || w <= 0 || h <= 0) { w = 16; h = 9; }
        double r = (double) w / h;
        if (r > 2.39) { w = 239; h = 100; } else if (r < 1 / 2.39) { w = 100; h = 239; }
        b.setAspectRatio(new Rational(w, h));
        ArrayList<android.app.RemoteAction> acts = new ArrayList<>();
        if (mediaTab != null && mediaTab == (inPip && pipTab != null ? pipTab : cur) && mediaVideo) {
            acts.add(pipButton("ic_back10", "Back 10 seconds", "back", 51));
            acts.add(pipButton(mediaPlaying ? "ic_pause" : "ic_play", mediaPlaying ? "Pause" : "Play", mediaPlaying ? "pause" : "play", 52));
            if (adMasked) acts.add(pipButton("ic_restore", "Restore picture and sound", "restore", 54));
            else acts.add(pipButton("ic_fwd10", "Forward 10 seconds", "fwd", 53));
        }
        b.setActions(acts);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setAutoEnterEnabled(pipWanted());       // Home button or gesture: Android opens the floating window by itself
            // A GeckoView browser has chrome, web content and asynchronously resized surfaces.
            // Use Android's non-seamless transition instead of assuming its entire hierarchy resizes atomically.
            b.setSeamlessResizeEnabled(false);
        }
        return b.build();
    }

    private android.app.RemoteAction pipButton(String icon, String label, String cmd, int code) {
        Intent i = new Intent(PIP_ACTION).setPackage(getPackageName()).putExtra("cmd", cmd);
        android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(this, code, i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
        return new android.app.RemoteAction(Icon.createWithResource(this, Res.id(this, "drawable", icon)), label, label, pi);
    }

    private String lastPipParamsKey;
    void updatePip() {
        if (pipBtn != null && cur != null)
            pipBtn.setVisibility(!cur.home && !inPip && !fullscreen && (cur.mediaActive || (cur == mediaTab && mediaVideo)) ? View.VISIBLE : View.GONE);
        if (Build.VERSION.SDK_INT < 26 || !getPackageManager().hasSystemFeature("android.software.picture_in_picture")) return;
        // Reports arrive repeatedly while Android is reparenting the window. Avoid submitting identical
        // layout/action params on every report; still immediately apply an actual eligibility change.
        boolean actions = mediaTab != null && mediaTab == (inPip && pipTab != null ? pipTab : cur) && mediaVideo;
        String key = (mediaTab == cur ? mediaW + ":" + mediaH : "default") + ":" + inPip
                + ":" + (Build.VERSION.SDK_INT >= 31 && pipWanted()) + ":" + actions
                + ":" + (actions && mediaPlaying) + ":" + (actions && adMasked);
        if (key.equals(lastPipParamsKey)) return;
        try {
            setPictureInPictureParams(pipParams());
            autoFloatSet = Build.VERSION.SDK_INT >= 31 && pipWanted();
            lastPipParamsKey = key;
        } catch (RuntimeException ignored) { lastPipParamsKey = null; }
    }

    private void registerPipButtons() {
        pipRx = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                String cmd = i == null ? null : i.getStringExtra("cmd");
                if (cmd == null || !inPip || mediaTab == null || mediaTab != pipTab) return;
                if ("restore".equals(cmd)) { if (adMasked) page(mediaTab, "restoreVideo", null); }
                else if ("play".equals(cmd) || "pause".equals(cmd) || "back".equals(cmd) || "fwd".equals(cmd)) mediaCmd(cmd);
            }
        };
        android.content.IntentFilter f = new android.content.IntentFilter(PIP_ACTION);
        androidx.core.content.ContextCompat.registerReceiver(this, pipRx, f,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    // ================= full-screen video tools =================

    static boolean noDownloadSite(String host) {
        if (host == null) return true;
        String h = host.toLowerCase(Locale.ROOT);
        for (String d : NO_DOWNLOAD) if (h.equals(d) || h.endsWith("." + d)) return true;
        return false;
    }

    private boolean canSaveVideo(Tab t) {
        return on("dl_button", true) && eligibleVideoSave(t);
    }

    private boolean canSaveFull(Tab t) {
        return on("save_full", true) && eligibleVideoSave(t);
    }

    private boolean eligibleVideoSave(Tab t) {
        return t != null && ((t == mediaTab && mediaDownloadable) || !t.found.isEmpty())
                && !t.priv && !t.home && !noDownloadSite(t.host);
    }

    // ================= Cast to TV (0.3.43) =================
    // A Chromecast fetches media by itself from an address: it never sees this phone's screen, cookies or sign-in.
    // So only addresses go to your own Chromecast, only after you tap Cast, and never from a private tab.

    private TextView castFab;
    private boolean castChecking;

    private boolean canCast(Tab t) {
        return t != null && !t.priv && !t.home && on("cast_controls", true) && on("cast_button", true) && (t.detectedVideo || t == mediaTab || !t.castSeen.isEmpty());
    }

    /** Round blue Cast button over a page that plays video or audio, just above the download button. */
    private void updateCastFab() {
        try {
            boolean show = cur != null && canCast(cur) && !fullscreen && immersivePage == null && !inPip;
            float d = getResources().getDisplayMetrics().density;
            if (show && castFab == null) {
                castFab = new TextView(this);
                castFab.setText("📺");
                castFab.setTextSize(21);
                castFab.setTextColor(0xFFFFFFFF);
                castFab.setGravity(Gravity.CENTER);
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(0xFF1A73E8);
                bg.setCornerRadius(26 * d);
                castFab.setBackground(bg);
                castFab.setContentDescription("Cast to TV");
                castFab.setLayoutParams(new FrameLayout.LayoutParams((int) (52 * d), (int) (52 * d), Gravity.BOTTOM | Gravity.RIGHT));
                castFab.setOnClickListener(v -> castMedia(cur));
                castFab.setOnLongClickListener(v -> { if (cur != null && !cur.priv) doAction("cast"); return true; });
                content.addView(castFab);
            }
            if (castFab != null) {
                boolean visible = show && !panelVisible();
                boolean dlShown = dlFab != null && dlFab.getVisibility() == View.VISIBLE;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) castFab.getLayoutParams();
                // Shorts, Reels and TikTok have their own buttons down the right side: there it sits on the left, above the name.
                boolean tall = cur != null && NavigationPolicy.tallFeed(cur.url);
                int gravity = Gravity.BOTTOM | (tall ? Gravity.LEFT : Gravity.RIGHT);
                int right = (int) (20 * d), bottom = (int) ((tall ? 168 : dlShown ? 22 + 56 + 14 : 22) * d);
                if (lp.gravity != gravity || lp.rightMargin != right || lp.bottomMargin != bottom) {
                    lp.gravity = gravity;
                    lp.leftMargin = (int) (16 * d);
                    lp.rightMargin = right;
                    lp.bottomMargin = bottom;
                    castFab.setLayoutParams(lp);
                }
                castFab.setVisibility(visible ? View.VISIBLE : View.GONE);
                if (visible) castFab.bringToFront();
            }
        } catch (Throwable e) { problem("cast button", e); }
    }

    /** The Cast button: play what this page plays on a Chromecast, hand YouTube to its app, or explain mirroring. */
    private void castMedia(Tab t) {
        if (!on("cast_controls", true)) return;
        if (t == null || t != cur || t.priv || t.home || inPip || openingCast || nativeOpen || castChecking || isFinishing()) return;
        final String pageUrl = t.url, host = t.host;
        if (CastMedia.site(host, CastMedia.YOUTUBE_SITES)) { castYoutube(t, CastMedia.youtubeId(pageUrl)); return; }
        castChecking = true;
        ui.postDelayed(() -> castChecking = false, 5000);
        page(t, "castInfo", r -> {
            castChecking = false;
            if (!on("cast_controls", true)) return;
            if (t != cur || !tabs.contains(t) || t.priv || !java.util.Objects.equals(pageUrl, t.url) || isFinishing() || isDestroyed()) return;
            CastMedia.Info info = CastMedia.info(r instanceof String ? (String) r : null);
            List<String[]> seen = new ArrayList<>();
            List<Found> all = new ArrayList<>(t.castSeen.values());
            for (int i = all.size() - 1; i >= 0; i--) {
                Found f = all.get(i);
                seen.add(new String[]{f.url, f.mime == null ? "" : f.mime, f.hls ? "1" : "0", Long.toString(f.size)});
            }
            CastMedia.Pick p = CastMedia.choose(host, h -> h != null && noDownloadSite(h), info, seen);
            String site = host == null ? "" : Shields.site(host);
            if (p.kind == CastMedia.DIRECT) {
                String title = info.title.isEmpty() ? (t.title == null ? site : t.title) : info.title;
                castDirect(t, p, title, site, info.live);
            } else if (p.kind == CastMedia.YOUTUBE) {
                castYoutube(t, CastMedia.youtubeId(pageUrl));
            } else if (p.kind == CastMedia.DRM) {
                castDialog("Protected video",
                        "This video is copy-protected (DRM). Only the service's own app can send it to a TV. Open the "
                        + (site.isEmpty() ? "service's" : site) + " app and use its Cast icon, or mirror your whole screen (protected video may show black on the TV).", true);
            } else if (p.kind == CastMedia.OWN) {
                castDialog("Use the player's own Cast",
                        (site.isEmpty() ? "This service" : site) + " streams through its own player, so Nepal Browser does not send its videos. Use the Cast icon inside the video player or the service's app, or mirror your whole screen.", true);
            } else if (t == mediaTab || !all.isEmpty()) {
                castDialog("No address to send",
                        "This player builds the " + ("audio".equals(info.kind) ? "sound" : "video") + " inside the page, so a Chromecast cannot fetch it by itself. You can mirror your whole screen instead. Your display and notifications are then visible on the TV.", true);
            } else {
                castDialog("Nothing playing", "Start the video or music on this page, then tap Cast again. Or mirror your whole screen.", true);
            }
        });
    }

    private void castDirect(Tab t, CastMedia.Pick p, String title, String site, boolean live) {
        Intent i = new Intent(this, DirectCastActivity.class)
                .putExtra(DirectCastActivity.CAST_URL, p.url)
                .putExtra(DirectCastActivity.CAST_MIME, p.mime)
                .putExtra(DirectCastActivity.CAST_TITLE, title)
                .putExtra(DirectCastActivity.CAST_SITE, site)
                .putExtra(DirectCastActivity.CAST_LABEL, p.label)
                .putExtra(DirectCastActivity.CAST_AT, p.ms)
                .putExtra(DirectCastActivity.CAST_LIVE, live);
        openingCast = true;
        updatePip();
        try {
            startActivity(i);
            if (mediaTab == t && mediaPlaying) mediaCmd("pause");    // the TV plays it now; no double sound
        } catch (RuntimeException unavailable) {
            openingCast = false;
            updatePip();
            castDialog("Cast unavailable", "The Cast screen could not open. Check Google Play services, or mirror your screen instead.", true);
        }
    }

    /** YouTube casts through its own app: open the same video there at the same moment. */
    private void castYoutube(Tab t, String id) {
        if (id == null) {
            castDialog("YouTube", "Open a video first, then tap Cast. YouTube videos go to the TV through the YouTube app, which plays them on the Chromecast by itself.", false);
            return;
        }
        page(t, "playerInfo", r -> {
            if (t != cur || !tabs.contains(t) || t.priv || inPip || openingCast || isFinishing() || isDestroyed()) return;
            long ms = 0;
            String s = r instanceof String ? (String) r : "";
            int c = s.indexOf(',');
            if (c > 0 && (s.startsWith("active") || s.startsWith("paused")))
                try { ms = Long.parseLong(s.substring(c + 1)); } catch (NumberFormatException ignored) { }
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(CastMedia.youtubeLink(id, ms))).setPackage("com.google.android.youtube");
            openingCast = true;
            updatePip();
            try {
                startActivity(i);
                if (mediaTab == t && mediaPlaying) mediaCmd("pause");
                toast("Opening in YouTube · tap the Cast icon there to play on your TV");
            } catch (RuntimeException missing) {
                openingCast = false;
                updatePip();
                castDialog("YouTube app needed", "YouTube videos go to a TV through the YouTube app. Install or enable YouTube, or mirror your whole screen instead.", true);
            }
        });
    }

    private void castDialog(String title, String message, boolean mirror) {
        if (isFinishing() || isDestroyed()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(title).setMessage(message);
        if (mirror) {
            b.setPositiveButton("Google Home", (d, w) -> openCastControl("mirror_home"));
            b.setNeutralButton("Android Cast", (d, w) -> openCastControl("mirror_android"));
            b.setNegativeButton("Cancel", null);
        } else b.setPositiveButton("OK", null);
        b.show();
    }

    /** Round download button over the page (bottom right), like the release. */
    private void updateDlFab() {
        try {
            boolean show = cur != null && !cur.home && canSaveVideo(cur) && !fullscreen && immersivePage == null && !inPip;
            if (show && dlFab == null) {
                float d = getResources().getDisplayMetrics().density;
                dlFab = new TextView(this);
                dlFab.setText("⬇");
                dlFab.setTextSize(22);
                dlFab.setTextColor(0xFFFFFFFF);
                dlFab.setGravity(Gravity.CENTER);
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(0xFFC8102E);
                bg.setCornerRadius(28 * d);
                dlFab.setBackground(bg);
                dlFab.setContentDescription("Download video");
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (56 * d), (int) (56 * d), Gravity.BOTTOM | Gravity.RIGHT);
                lp.rightMargin = (int) (18 * d);
                lp.bottomMargin = (int) (22 * d);
                dlFab.setLayoutParams(lp);
                dlFab.setOnClickListener(v -> saveVideo(cur));
                content.addView(dlFab);
            }
            if (dlFab != null) {
                dlFab.setVisibility(show && !panelVisible() ? View.VISIBLE : View.GONE);
                if (show) dlFab.bringToFront();
            }
        } catch (Throwable e) { problem("download button", e); }
        updateCastFab();
    }

    /**
     * Lists what can be saved on this page: the playing video's own file (asked from the page) and the video files
     * and HLS streams the page loaded (from the page tools extension). One is saved after you confirm; with several
     * you choose. DRM and encrypted streams, live streams, and sites that forbid downloads are refused.
     */
    private long videoCheckGeneration;
    private Thread videoCheckWorker;
    private AlertDialog videoSaveDialog;
    private boolean sameVideoPage(Tab t, String pageUrl, long generation) {
        return !exiting && !isFinishing() && !isDestroyed() && cur == t && !t.priv
                && pageUrl.equals(t.url) && generation == videoCheckGeneration;
    }

    private void dismissVideoSaveDialog() {
        if (videoSaveDialog != null) videoSaveDialog.dismiss();
        videoSaveDialog = null;
    }

    private void saveVideo(final Tab t) {
        if (t == null) return;
        final String pageUrl = t.url;
        if (t.priv) { toast("Videos are not saved from private tabs"); return; }
        if (videoCheckWorker != null) { toast("Still checking the video…"); return; }
        dismissVideoSaveDialog();
        final long generation = ++videoCheckGeneration;
        if (noDownloadSite(t.host)) { toast("This site does not allow saving its videos. Use the site's own app if it offers downloads."); return; }
        page(t, "src", v -> {
            if (!sameVideoPage(t, pageUrl, generation)) return;
            final String u = v instanceof String ? (String) v : "";
            final List<Found> items = new ArrayList<>();
            if (MediaPolicy.videoUrl(u) && !noDownloadSite(Uri.parse(u).getHost())) {
                Found known = t.found.get(u);
                String path = Uri.parse(u).getPath();
                boolean hls = path != null && path.toLowerCase(Locale.ROOT).endsWith(".m3u8");
                items.add(known != null ? known : new Found(u, null, -1, hls));
            }
            List<Found> loaded = new ArrayList<>(t.found.values());
            // A player loads the main playlist first, then one of the versions it lists, usually from the same folder
            // or one below: those versions are the same video, so only the first playlist of a folder is offered.
            List<String> streamDirs = new ArrayList<>();
            for (java.util.Iterator<Found> it = loaded.iterator(); it.hasNext(); ) {
                Found f = it.next();
                if (!f.hls) continue;
                String dir = f.url.split("[?#]")[0];
                dir = dir.substring(0, dir.lastIndexOf('/') + 1);
                boolean known = false;
                for (String d : streamDirs) if (dir.startsWith(d)) known = true;
                if (known) it.remove(); else streamDirs.add(dir);
            }
            java.util.Collections.reverse(loaded);                         // newest first: usually the one playing
            for (Found f : loaded) {
                if (f.url.equals(u) || noDownloadSite(Uri.parse(f.url).getHost())) continue;
                if (!f.hls && f.size >= 0 && f.size < 300 * 1024) continue;  // previews and adverts' small clips
                items.add(f);
            }
            if (items.isEmpty()) {
                toast("Nothing to save yet. Start the video, then tap ⬇ again. Protected (DRM) videos cannot be saved.");
                return;
            }
            if (items.size() == 1) { confirmVideo(t, pageUrl, generation, items.get(0)); return; }
            String[] names = new String[items.size()];
            for (int i = 0; i < names.length; i++) names[i] = videoLabel(items.get(i));
            videoSaveDialog = new AlertDialog.Builder(this).setTitle("Choose the video to save")
                    .setItems(names, (d, w) -> confirmVideo(t, pageUrl, generation, items.get(w)))
                    .setNegativeButton("Cancel", null).show();
        });
    }

    private static String videoLabel(Found f) {
        String name = android.webkit.URLUtil.guessFileName(f.url, null, f.hls ? null : f.mime);
        String host = Uri.parse(f.url).getHost();
        String kind = f.hls ? "Stream (HLS) · joined into one file" : (f.size > 0 ? Downloads.bytes(f.size) : "Video file");
        String file = Uri.parse(f.url).getLastPathSegment();
        return (f.hls ? "▶ Stream" + (file == null ? "" : " · " + file) : name) + "\n" + kind + (host == null ? "" : " · " + host);
    }

    private void confirmVideo(Tab t, String pageUrl, long generation, Found f) {
        if (!sameVideoPage(t, pageUrl, generation)) return;
        if (f.hls) {
            inspectVideo(t, pageUrl, generation, () -> HlsStream.inspect(f.url, pageUrl, agent()),
                    choices -> showVideoQualities(t, pageUrl, generation, choices));
            return;
        }
        String name = android.webkit.URLUtil.guessFileName(f.url, null, f.mime);
        String size = f.size > 0 ? Downloads.bytes(f.size) : "Size unknown";
        confirmSelectedVideo(t, pageUrl, generation, name, "Original quality · " + size,
                () -> downloadUrl(f.url, pageUrl, name));
    }

    private <V> void inspectVideo(Tab t, String pageUrl, long generation,
                                 Callable<V> read, java.util.function.Consumer<V> next) {
        if (!sameVideoPage(t, pageUrl, generation) || videoCheckWorker != null) return;
        toast("Checking video quality and download availability…");
        videoCheckWorker = new Thread(() -> {
            V result = null;
            String refusal = null;
            try { result = read.call(); }
            catch (HlsStream.Refused e) { refusal = e.getMessage(); }
            catch (Exception e) { refusal = "Couldn’t check this stream. Check your connection and try again."; }
            final V checked = result; final String error = refusal;
            ui.post(() -> {
                videoCheckWorker = null;
                if (!sameVideoPage(t, pageUrl, generation)) return;
                if (error == null) next.accept(checked);
                else videoSaveDialog = new AlertDialog.Builder(this).setTitle("Video can’t be saved")
                        .setMessage(error + "\n\nIf the service offers an official download, use that option.")
                        .setPositiveButton("OK", null).show();
            });
        }, "gecko-video-check");
        videoCheckWorker.start();
    }

    private String streamSize(HlsStream.Variant v, double seconds) {
        long estimate = v.estimate(seconds);
        return estimate > 0 ? "About " + Downloads.bytes(estimate) : "Size unknown";
    }

    private void showVideoQualities(Tab t, String pageUrl, long generation, HlsStream.Choices choices) {
        if (!sameVideoPage(t, pageUrl, generation)) return;
        HlsStream.Variant first = null;
        for (HlsStream.Variant v : choices.variants) if (!v.separateAudio) { first = v; break; }
        final HlsStream.Variant checked = first;
        if (choices.variants.size() == 1) {
            confirmStream(t, pageUrl, generation, checked, choices.firstPlan);
            return;
        }
        String[] labels = new String[choices.variants.size()];
        for (int i = 0; i < labels.length; i++) {
            HlsStream.Variant v = choices.variants.get(i);
            String rate = v.rate() > 0 ? String.format(Locale.ROOT, " · %.2f Mb/s%s", v.rate() / 1_000_000.0,
                    v.average > 0 ? "" : " peak") : "";
            labels[i] = v.quality() + rate + "\n" + (v.separateAudio
                    ? "Unavailable: separate audio" : streamSize(v, choices.firstPlan.seconds));
        }
        android.widget.ArrayAdapter<String> list = new android.widget.ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_1, labels) {
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int position) { return !choices.variants.get(position).separateAudio; }
        };
        videoSaveDialog = new AlertDialog.Builder(this).setTitle("Choose download quality")
                .setAdapter(list, (d, i) -> {
                    if (!sameVideoPage(t, pageUrl, generation)) return;
                    HlsStream.Variant selected = choices.variants.get(i);
                    if (selected.separateAudio) return;
                    if (selected == checked) confirmStream(t, pageUrl, generation, selected, choices.firstPlan);
                    else inspectVideo(t, pageUrl, generation, () -> HlsStream.selected(selected, pageUrl, agent()),
                            plan -> confirmStream(t, pageUrl, generation, selected, plan));
                }).setNegativeButton("Cancel", null).show();
    }

    private void confirmStream(Tab t, String pageUrl, long generation, HlsStream.Variant selected, HlsStream.Plan plan) {
        if (selected == null || plan == null) return;
        String title = t.title == null || t.title.isEmpty() || t.title.equals(t.url) ? "video" : t.title;
        String name = safeName(title.replaceAll("\\s+", " "));
        if (name.length() > 80) name = name.substring(0, 80).trim();
        if (selected.height > 0) name += " " + selected.height + "p";
        final String file = name + "." + plan.ext;
        confirmSelectedVideo(t, pageUrl, generation, file, selected.quality() + " · " + streamSize(selected, plan.seconds),
                () -> writeDownload(HlsStream.open(plan, pageUrl, agent(), on("resume_downloads", true)), file, plan.mime, -1));
    }

    private void confirmSelectedVideo(Tab t, String pageUrl, long generation, String name, String detail, Runnable start) {
        if (!sameVideoPage(t, pageUrl, generation)) return;
        videoSaveDialog = new AlertDialog.Builder(this).setTitle("Download video? · भिडियो डाउनलोड")
                .setMessage(name + "\n" + detail + "\n\nSaved in Downloads. Save only videos you have permission to keep.")
                .setPositiveButton("Download", (d, w) -> {
                    if (!sameVideoPage(t, pageUrl, generation)) { toast("The page changed; tap the download button again"); return; }
                    start.run();
                }).setNegativeButton("Cancel", null).show();
    }

    /** The engine's own browser name, so file servers treat the download like the page's own request. */
    private static String agent() {
        try { return GeckoSession.getDefaultUserAgent(); } catch (Throwable e) { return "Mozilla/5.0 (Android; Mobile; rv:140.0) Gecko/140.0 Firefox/140.0"; }
    }

    private void downloadUrl(String src, String referer, String fileName) {
        toast("Starting download…");
        new Thread(() -> {
            try {
                HttpURLConnection c = HlsStream.connect(src, referer, agent());
                String type = c.getContentType();
                if (type != null && type.toLowerCase(Locale.ROOT).startsWith("text/html")) { c.disconnect(); throw new HlsStream.Refused("The site sent a web page instead of the video"); }
                String name = fileName;
                String disposition = c.getHeaderField("Content-Disposition");
                String given = dispositionName(disposition);
                if (given != null) name = given;
                long len = c.getContentLengthLong();
                InputStream in = steady(c.getInputStream(), c.getResponseCode(), len, c.getContentEncoding(), c.getHeaderField("Accept-Ranges"),
                        c.getHeaderField("ETag"), c.getHeaderField("Last-Modified"), src, referer, false, fileSource(src, referer));
                final String finalName = withExtension(safeName(name), type);
                ui.post(() -> writeDownload(in, finalName, type, len));
            } catch (HlsStream.Refused e) { ui.post(() -> toast(e.getMessage()));
            } catch (Throwable e) { ui.post(() -> toast("Download failed: " + (e.getMessage() == null ? "no connection" : e.getMessage().contains("leartext") ? "the site offers this file only without encryption" : e.getMessage()))); }
        }, "gecko-video").start();
    }

    private String speedName() {
        String s = speed == (int) speed ? String.valueOf((int) speed) : String.valueOf(speed);
        return s + "×";
    }

    /** 1x → 1.25x → 1.5x → 2x → 0.5x → 0.75x → 1x */
    private void cycleSpeed() {
        int i = 0;
        for (int k = 0; k < SPEEDS.length; k++) if (Math.abs(SPEEDS[k] - speed) < 0.01f) i = k;
        final float requested = SPEEDS[(i + 1) % SPEEDS.length];
        final Tab t = fullTab != null ? fullTab : cur;
        if (t == null || t != mediaTab) { toast("Speed control unavailable for this player"); return; }
        page(t, "rate", result -> {
            if (t != mediaTab || t != cur) return;
            if (result == null || !MediaPolicy.confirmed(String.valueOf(result), requested)) { toast("This player did not confirm the speed"); return; }
            speed = requested;
            if (speedBtn != null) speedBtn.setText(speedName());
            toast("Speed " + speedName());
            showFitButton();
        }, requested);
    }

    private int fitIndex() { for (int i = 0; i < FIT.length; i++) if (FIT[i].equals(videoFit)) return i; return 0; }
    private String fitName() { return "custom".equals(videoFit) ? Math.round(videoZoom * 100) + "%" : FIT_NAME[fitIndex()]; }

    private void setFit(String mode) {
        boolean ok = false;
        for (String f : FIT) if (f.equals(mode)) ok = true;
        videoFit = ok ? mode : "fit";
        videoZoom = VideoSize.factor(videoFit);
        prefs.edit().putString(VideoFitPrefs.MODE, videoFit).apply();
        applyFit(fullTab != null ? fullTab : cur);
        if (fitBtn != null) { fitBtn.setText("⤢ " + fitName()); showFitButton(); }
        updateDlFab();
    }

    /** Fit → Width → Height → Crop → Stretch → Zoom 125% → Zoom 150% → Fit */
    private void cycleFit() {
        setFit("custom".equals(videoFit) ? "fit" : FIT[(fitIndex() + 1) % FIT.length]);
        if (fullTab == null) toast(FIT_TIP[fitIndex()]);
    }

    private void applyFit(Tab t) {
        if (siteFullscreen || t == null || t.home || !tabs.contains(t)) return;
        page(t, "fitNow", null, videoFit, (double) videoZoom, t == fullTab);
    }

    private void applyFitSoon(Tab t) {
        if (t == null || t != fullTab || siteFullscreen || inPip) return;
        String doc = t.doc;
        Runnable resize = () -> { if (fullTab == t && doc.equals(t.doc) && !inPip && !isDestroyed()) applyFit(t); };
        ui.post(resize);
        ui.postDelayed(resize, 350);
    }

    private void resetSize(Tab t) { if (t != null && tabs.contains(t) && !t.home) page(t, "resetSize", null); }

    private boolean zoomQueued;
    void pinchVideo(float factor) {
        if (!VideoSize.validStep(factor) || siteFullscreen) return;
        videoZoom = VideoSize.limit(videoZoom * factor);
        videoFit = "custom";
        gestureTip(fitName());
        if (fitBtn != null) fitBtn.setText("⤢ " + fitName());
        if (!zoomQueued) {
            zoomQueued = true;
            content.postOnAnimation(() -> { zoomQueued = false; if (fullTab != null && !inPip) applyFit(fullTab); });
        }
    }

    private TextView pill(String text, String desc, View.OnClickListener click) {
        float d = getResources().getDisplayMetrics().density;
        TextView b = new TextView(this);
        b.setTextColor(0xFFFFFFFF);
        b.setTextSize(14);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setPadding((int) (15 * d), (int) (9 * d), (int) (15 * d), (int) (9 * d));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0x99000000);
        bg.setCornerRadius(22 * d);
        bg.setStroke((int) (1 * d), 0x66FFFFFF);
        b.setBackground(bg);
        b.setContentDescription(desc);
        b.setText(text);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = (int) (8 * d);
        b.setLayoutParams(lp);
        return b;
    }

    private void openWebTimeline() {
        final Tab tab=fullTab;
        if(tab==null || tab!=cur || tab!=mediaTab || !fullTools())return;
        final String doc=tab.doc;
        WebTimeline.open(this,(operation,token,value,reply)->{
            if(tab!=fullTab || tab!=cur || !fullTools() || !doc.equals(tab.doc)){
                reply.accept("");return;
            }
            page(tab,"webSeek",result->reply.accept(result instanceof String?(String)result:""),operation,token,value);
        });
    }

    /** The buttons over a full-screen video, as in the release: speed, PiP, cast, player, save, restore, size. */
    private void addFullscreenTools() {
        float d = getResources().getDisplayMetrics().density;
        fullBar = new LinearLayout(this);
        fullBar.setOrientation(LinearLayout.HORIZONTAL);
        speedBtn = pill(speedName(), "Playback speed", v -> cycleSpeed());
        if (on("video_speed", true)) fullBar.addView(speedBtn);
        if (on("video_timeline", true)) fullBar.addView(pill("Timeline","Open video timeline",v->openWebTimeline()));
        if (on("pip", true) && getPackageManager().hasSystemFeature("android.software.picture_in_picture"))
            fullBar.addView(pill("PiP", "Play in picture-in-picture", v -> doAction("pip")));
        if (on("cast_controls", true) && on("cast_full", true) && cur != null && !cur.priv) fullBar.addView(pill("TV", "Cast to TV", v -> castMedia(cur)));
        if (cur != null && !cur.priv && cur.host != null && !noDownloadSite(cur.host))
            if (on("video_player", true)) fullBar.addView(pill("Player", "Play direct video in native player", v -> doAction("playhere")));
        dlFullBtn = pill("⬇ Save", "Download video", v -> saveVideo(fullTab));
        dlFullBtn.setVisibility(canSaveFull(fullTab) ? View.VISIBLE : View.GONE);
        fullBar.addView(dlFullBtn);
        if (cur != null && cur.host != null && videoToolsHost(cur.host))
            if (on("video_restore", true)) fullBar.addView(pill("Restore", "Restore video and previous sound", v -> doAction("restorevideo")));
        fitBtn = pill("⤢ " + fitName(), "Video size", v -> cycleFit());
        fitBtn.setOnLongClickListener(v -> { setFit("fit"); return true; });
        if (on("video_fit", true)) fullBar.addView(fitBtn);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = (int) (64 * d);
        lp.leftMargin = lp.rightMargin = (int) (12 * d);
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.setLayoutParams(lp);
        scroll.addView(fullBar);
        toolsOverlay = scroll;
        content.addView(toolsOverlay);
        gestureTip = new TextView(this);
        gestureTip.setTextColor(0xFFFFFFFF);
        gestureTip.setTextSize(18);
        gestureTip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        gestureTip.setPadding((int) (20 * d), (int) (12 * d), (int) (20 * d), (int) (12 * d));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xAA000000);
        bg.setCornerRadius(16 * d);
        gestureTip.setBackground(bg);
        gestureTip.setVisibility(View.GONE);
        gestureTip.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        content.addView(gestureTip);
        android.util.Log.d("NBFullscreen", "Tools ready; size shortcut=" + on("video_fit", true));
        showFitButton();
    }

    private void removeFullscreenTools() {
        if (fullBar != null) fullBar.removeCallbacks(hideFit);
        if (toolsOverlay != null) content.removeView(toolsOverlay);
        if (gestureTip != null) content.removeView(gestureTip);
        toolsOverlay = null; fullBar = null; fitBtn = speedBtn = dlFullBtn = gestureTip = null;
    }

    private final Runnable hideFit = () -> { if (toolsOverlay != null) toolsOverlay.setVisibility(View.GONE); };

    void showFitButton() {
        if (fullBar == null || toolsOverlay == null || inPip) return;
        toolsOverlay.setVisibility(View.VISIBLE);
        toolsOverlay.bringToFront();
        fullBar.removeCallbacks(hideFit);
        fullBar.postDelayed(hideFit, 2200);
    }

    float brightness() {
        try {
            float v = getWindow().getAttributes().screenBrightness;
            if (v >= 0) return v;
            return android.provider.Settings.System.getInt(getContentResolver(), "screen_brightness", 128) / 255f;
        } catch (Throwable e) { return 0.5f; }
    }

    void setBrightness(float v) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = Math.max(0.02f, v);
        getWindow().setAttributes(lp);
        gestureTip("☀ Brightness " + Math.round(v * 100) + "%");
    }

    private void resetBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        if (lp.screenBrightness < 0) return;
        lp.screenBrightness = -1f;
        getWindow().setAttributes(lp);
    }

    float volume() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(3);
            return max <= 0 ? 0 : am.getStreamVolume(3) / (float) max;
        } catch (Throwable e) { return 0.5f; }
    }

    void setVolume(float v) {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(3);
            int n = Math.round(v * max);
            if (n != am.getStreamVolume(3)) am.setStreamVolume(3, n, 0);
            gestureTip("🔊 Volume " + n + " / " + max);
        } catch (Throwable e) { problem("volume", e); }
    }

    private void gestureTip(String text) {
        if (gestureTip == null) return;
        gestureTip.setText(text);
        gestureTip.setVisibility(View.VISIBLE);
        gestureTip.bringToFront();
    }

    void hideGestureTip() { if (gestureTip != null) gestureTip.postDelayed(() -> { if (gestureTip != null) gestureTip.setVisibility(View.GONE); }, 600); }

    boolean fullTools() { return fullscreen && !siteFullscreen && !inPip && fullTab == mediaTab && mediaVideo; }

    /**
     * Holds the pages. In full screen (release behaviour): a touch shows the buttons, a slow up/down swipe on the
     * left side sets the brightness, on the right side the volume, and two fingers resize the video.
     */
    static final class TouchFrame extends FrameLayout {
        float x0, y0, start;
        int mode = 0;                   // 0 not yet decided, 1 brightness, 2 volume, -1 left to the page
        boolean pinching;
        final android.view.ScaleGestureDetector detector;
        TouchFrame(Context c) {
            super(c);
            detector = new android.view.ScaleGestureDetector(c, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(android.view.ScaleGestureDetector g) {
                    GeckoBrowserActivity b = (GeckoBrowserActivity) getContext();
                    if (pinching && b.fullTools()) b.pinchVideo(g.getScaleFactor());
                    return true;
                }
            });
            detector.setQuickScaleEnabled(false);
        }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
            GeckoBrowserActivity owner = (GeckoBrowserActivity) getContext();
            if (!owner.fullTools()) { pinching = false; return super.dispatchTouchEvent(e); }
            owner.showFitButton();
            int action = e.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) pinching = false;
            if (!pinching && e.getPointerCount() >= 2 && owner.on("pinch_video", true)) {
                android.view.MotionEvent cancel = android.view.MotionEvent.obtain(e);
                cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                mode = -1;
                pinching = true;
            }
            if (pinching || action == android.view.MotionEvent.ACTION_DOWN) detector.onTouchEvent(e);
            if (pinching) {
                if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
                    pinching = false;
                    if (action == android.view.MotionEvent.ACTION_UP && Math.abs(owner.videoZoom - 1f) < .04f && "custom".equals(owner.videoFit)) owner.setFit("fit");
                    owner.hideGestureTip();
                }
                return true;
            }
            return super.dispatchTouchEvent(e);
        }
        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            GeckoBrowserActivity b = (GeckoBrowserActivity) getContext();
            if (!b.fullTools() || !b.on("gestures", true)) return false;
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                x0 = e.getX(); y0 = e.getY(); mode = 0;
                int w = getWidth(), h = getHeight();
                boolean side = x0 < w * 0.3f || x0 > w * 0.7f;
                boolean middle = y0 > h * 0.12f && y0 < h * 0.88f;   // not the screen edges (Android's own swipes)
                if (!side || !middle) mode = -1;
                return false;
            }
            if (a == android.view.MotionEvent.ACTION_MOVE && mode == 0) {
                float dx = Math.abs(e.getX() - x0), dy = Math.abs(e.getY() - y0);
                float slop = 28 * getResources().getDisplayMetrics().density;
                if (dx > slop && dx > dy) { mode = -1; return false; }
                if (dy > slop && dy > dx * 2) {
                    mode = x0 < getWidth() / 2f ? 1 : 2;
                    y0 = e.getY();
                    start = mode == 1 ? b.brightness() : b.volume();
                    return true;
                }
            }
            return false;
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            GeckoBrowserActivity b = (GeckoBrowserActivity) getContext();
            if (mode <= 0) return false;
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_MOVE) {
                float change = (y0 - e.getY()) / (getHeight() * 0.7f);
                float v = Math.max(0f, Math.min(1f, start + change));
                if (mode == 1) b.setBrightness(v); else b.setVolume(v);
            } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) { mode = 0; b.hideGestureTip(); }
            return true;
        }
    }

    // ================= Shields page tools =================

    private void pauseSite() {
        final Tab owner = cur;
        if (owner == null || owner.home || owner.host == null) return;
        if (owner.paused()) owner.pausedHost = null;
        else {
            if (!protectedPage(owner)) return;
            owner.pauseUntil = android.os.SystemClock.elapsedRealtime() + 600000L;
            owner.pausedHost = owner.host;
            final long deadline = owner.pauseUntil;
            ui.postDelayed(() -> {
                if (isDestroyed() || !tabs.contains(owner) || deadline != owner.pauseUntil || owner.pausedHost == null) return;
                owner.pausedHost = null;
                syncTracking(owner, owner.host);
                pushConfig();
                youtubeTools(owner);
                if (protectedPage(owner)) { pageStyles(owner); hideAds(owner); }
                if (cur == owner) { updateBar(); notifyPanel(); }
            }, 600000L);
        }
        syncTracking(owner, owner.host);
        pushConfig();  // invalidate request decisions before retrying the page
        hidePanel();
        owner.session.reload();
    }

    private void editHosts() {
        EditText box = new EditText(this);
        box.setSaveEnabled(false);
        box.setMinLines(3); box.setMaxLines(8);
        box.setHint("ads.example.org");
        box.setText(prefs.getString("manual_hosts", ""));
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Block exact hosts")
                .setMessage("One hostname per line, up to 100. Applies to subresources and native streams with Shields on. Clear the list to undo. Reload open pages after saving.")
                .setView(box).setNegativeButton("Cancel", null).setPositiveButton("Save", null).show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                java.util.Set<String> hosts = Shields.parseManual(box.getText().toString());
                prefs.edit().putString("manual_hosts", android.text.TextUtils.join("\n", hosts)).apply();
                Shields.manual = hosts;
                dlg.dismiss();
                pushConfig();
                toast("Blocked hosts saved");
            } catch (IllegalArgumentException invalid) { box.setError("Use hostnames only, without URLs or wildcards"); }
        });
    }

    /** Downloads every block list that is missing (Maximum level), showing progress in the panel. */
    private void getAllLists(final boolean reload) {
        new Thread(() -> {
            final int failed = Shields.downloadAll(this, false, (done, total) -> ui(() -> {
                if (panelReady) panel.evaluateJavascript("window.UI&&UI.maxProgress(" + done + "," + total + ")", null);
            }));
            if (reload) try { Shields.reload(this); } catch (Throwable e) { problem("reloading block lists", e); }
            ListGuard.check(this);
            NepalShield.recheck();
            ui(() -> {
                if (panelReady) panel.evaluateJavascript("window.UI&&UI.maxDone(" + failed + ")", null);
                pushConfig();
                notifyPanel();
            });
        }).start();
    }

    // ================= reader, listen, offline pages =================

    private void readAloud() {
        if (cur == null || cur.home) return;
        if (tts != null && tts.isSpeaking()) { tts.stop(); toast("Stopped reading"); return; }
        exec(cur, Extras.TEXT_JS, v -> {
            String text = v instanceof String ? (String) v : "";
            if (text.trim().length() == 0) { toast("Nothing to read on this page"); return; }
            if (tts == null) {
                pendingSpeech = text;
                tts = new TextToSpeech(this, status -> {
                    ttsReady = status == TextToSpeech.SUCCESS;
                    if (!ttsReady) { toast("No text-to-speech voice on this phone"); return; }
                    if (pendingSpeech != null) { Extras.speak(tts, pendingSpeech); pendingSpeech = null; }
                });
            } else if (ttsReady) Extras.speak(tts, text);
            toast("Reading aloud · tap Listen again to stop");
        });
    }

    /** Saves the page on the phone to read later without internet (one file: text, pictures and styles; no scripts). */
    private void saveOffline() {
        Tab t = cur;
        if (t == null || t.home) return;
        if (t.priv) { toast("Open a regular tab to save offline pages"); return; }
        if (t.port == null) { toast("Could not save this page"); return; }
        if (savingOffline) { toast("Still saving the page…"); return; }
        savingOffline = true;
        ui.postDelayed(() -> savingOffline = false, 61000);
        toast("Saving page…");
        try {
            call(t, new JSONObject().put("op", "save").put("limit", 20000000), v -> {
                savingOffline = false;
                if (!(v instanceof String)) { toast("Could not save this page"); return; }
                io.execute(() -> {
                    try {
                        JSONObject o = new JSONObject((String) v);
                        File dir = new File(getFilesDir(), "offline");
                        dir.mkdirs();
                        File f = new File(dir, System.currentTimeMillis() + ".mht");
                        try (OutputStream out = new java.io.FileOutputStream(f)) { out.write(o.getString("html").getBytes("UTF-8")); }
                        String title = o.optString("title", t.url);
                        Store.add(this, "offline.txt", "file://" + f.getAbsolutePath(), title, 200);
                        ui(() -> toast("Saved for offline reading"));
                    } catch (Exception e) { ui(() -> toast("Could not save this page")); }
                });
            }, 60000);
        } catch (Exception e) { toast("Could not save this page"); }
    }

    private boolean savingOffline;

    /**
     * The saved file for offline.html of the page tools extension, in pieces of 256 K characters
     * (GeckoView refuses one very large message).
     */
    private String savedId, savedHtml, savedTitle;

    private GeckoResult<Object> savedPage(String id, int from) {
        GeckoResult<Object> result = new GeckoResult<>();
        if (!id.matches("[0-9]{1,19}") || from < 0) { result.complete(null); return result; }
        io.execute(() -> {
            try {
                if (!id.equals(savedId) || from == 0) {
                    File f = new File(new File(getFilesDir(), "offline"), id + ".mht");
                    savedHtml = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                    String key = "file://" + f.getAbsolutePath();
                    savedTitle = "Saved page";
                    for (String[] r : Store.load(this, "offline.txt")) if (r.length > 1 && key.equals(r[0])) savedTitle = r[1];
                    savedId = id;
                }
                String html = savedHtml;
                int end = Math.min(html.length(), from + 256 * 1024);
                if (from > html.length()) throw new IllegalArgumentException();
                // A JSON string: GeckoView passes text replies through unchanged.
                result.complete(new JSONObject().put("title", savedTitle).put("total", html.length()).put("part", html.substring(from, end)).toString());
                if (end >= html.length()) { savedId = null; savedHtml = null; }
            } catch (Exception e) { result.complete(null); }
        });
        return result;
    }

    /** A saved offline page, as GeckoView shows it. */
    private boolean savedCopy(String u) {
        return u != null && (u.startsWith("data:") || (ext != null && u.startsWith(ext.metaData.baseUrl + "offline.html")));
    }

    private File offlineArchive(String url) {
        return NavigationPolicy.archive(new File(getFilesDir(), "offline"), url);
    }

    private void openOffline(String fileUrl) {
        File archive = offlineArchive(fileUrl);
        if (archive == null || !archive.isFile()) { toast("Saved page unavailable"); return; }
        String title = fileUrl;
        for (String[] r : Store.load(this, "offline.txt")) if (r.length > 1 && fileUrl.equals(r[0])) title = r[1];
        Tab t = makeTab(false, true);
        tabs.add(t);
        t.home = false; t.offlineFile = fileUrl; t.url = fileUrl; t.title = title;
        t.session.getSettings().setAllowJavascript(false);
        select(t);
        // Shown by the page tools extension (a large page does not fit in a data: address; GeckoView reads
        // only PDFs from content:// addresses).
        if (ext != null) t.session.loadUri(ext.metaData.baseUrl + "offline.html?id=" + archive.getName().replace(".mht", ""));
        else io.execute(() -> {
            try {
                byte[] html = java.nio.file.Files.readAllBytes(archive.toPath());
                ui(() -> t.session.load(new GeckoSession.Loader().data(html, "text/html")));
            } catch (Exception e) { ui(() -> toast("Saved page unavailable")); }
        });
        hidePanel();
    }

    // ================= players, captions, YouTube and other apps (as in the release) =================

    private boolean samePage(Tab t, String doc, String address) {
        return !isFinishing() && !isDestroyed() && !nativeOpen && !inPip && cur == t && t != null &&
                !t.priv && !t.home && doc != null && doc.equals(t.doc) && address != null && address.equals(t.url);
    }

    private void nativeDialog(final Tab t, final String source, final String document) {
        if (isFinishing() || isDestroyed() || cur != t || t.priv || !document.equals(t.doc)) return;
        final boolean detected = MediaPolicy.directStream(source);
        final EditText address = new EditText(this);
        address.setHint("https://example.org/video.mp4");
        address.setSingleLine(true);
        address.setSaveEnabled(false);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        if (detected) address.setText(source);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Native video player")
                .setMessage("Use a trusted direct HTTPS MP4, WebM, M4V, DASH (.mpd) or HLS (.m3u8) link. YouTube watch pages stay in the browser. Native playback checks stream requests against Shields for the direct link host. Some streams require ads.")
                .setView(address)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Play", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            String url = address.getText().toString().trim();
            if (!MediaPolicy.directStream(url)) { address.setError("Enter a direct HTTPS video or playlist link"); return; }
            if (cur != t || !document.equals(t.doc) || nativeOpen) { dialog.dismiss(); return; }
            dialog.dismiss();
            if (!detected || !url.equals(source)) { startNative(url, 0); return; }
            page(t, "directAt", value -> {
                if (isDestroyed() || isFinishing() || t != cur || !document.equals(t.doc)) return;
                long pos = value instanceof Number ? ((Number) value).longValue() : -1;
                if (pos < 0) { toast("Video changed. Open the player again."); return; }
                startNative(url, pos);
            }, url);
        });
    }

    private void webTrackMenu() {
        Tab t = cur;
        if (t == null || t.home || inPip || nativeOpen) return;
        hidePanel();
        String doc = t.doc, address = t.url;
        page(t, "webTracks", value -> {
            if (isFinishing() || isDestroyed() || t != cur || !doc.equals(t.doc) || !address.equals(t.url)) return;
            try {
                JSONArray data = new JSONArray(value instanceof String ? (String) value : String.valueOf(value));
                JSONArray tracks = data.getJSONArray(2);
                if (tracks.length() > 40) return;
                String info = data.getInt(0) + " × " + data.getInt(1) + " · " +
                        (data.getBoolean(3) ? "Protected video" : data.getBoolean(4) ? "Browser stream" : "Web video");
                String help = "For quality, open the video’s settings and choose an available resolution. For site-managed subtitles use CC.";
                if (SponsorSegments.video(address) != null) help = "Tap the YouTube player, then Settings → Quality. Choose Advanced if offered. Use CC for YouTube captions.";
                if (tracks.length() == 0) { new AlertDialog.Builder(this).setTitle(info).setMessage(help).setPositiveButton("Done", null).show(); return; }
                String[] items = new String[tracks.length() + 2];
                items[0] = "Quality options"; items[1] = "Captions off";
                for (int i = 0; i < tracks.length(); i++) items[i + 2] = tracks.getString(i);
                final String tips = help;
                new AlertDialog.Builder(this).setTitle(info).setItems(items, (d, i) -> {
                    if (isFinishing() || isDestroyed() || t != cur || !doc.equals(t.doc) || !address.equals(t.url)) return;
                    if (i == 0) { new AlertDialog.Builder(this).setTitle("Quality").setMessage(tips).setPositiveButton("Done", null).show(); return; }
                    page(t, "webCaption", ok -> { if (!Boolean.TRUE.equals(ok)) toast("Video changed. Reopen captions."); }, i - 2);
                }).setNegativeButton("Cancel", null).show();
            } catch (Exception e) { toast("Play a video first, then reopen this menu"); }
        });
    }

    private void launchEmbed(Tab t, String target) {
        if (t == null || t != cur || t.priv || nativeOpen || inPip || isFinishing() || isDestroyed() || SponsorSegments.video(target) == null) return;
        if (!on("js", true) || t.scriptsOff) { toast("Enable JavaScript to use this player"); return; }
        nativeOpen = true; updatePip();
        if (mediaTab != null) mediaCmd("stop");
        try {
            startActivityForResult(new Intent(this, WatchPlayer.class).putExtra("watch", target)
                    .putExtra("start", MediaPolicy.startTime(target, "") / 1000).putExtra("pip", on("pip", true)), REQ_PLAYER);
        } catch (RuntimeException e) { nativeOpen = false; updatePip(); toast("Player unavailable"); }
    }

    private void pasteWatch() {
        Tab t = cur;
        if (t == null || t.priv || nativeOpen || inPip) return;
        if (t.home) showPanel("home"); else hidePanel();
        EditText entry = new EditText(this);
        entry.setHint("YouTube link, video ID or embed code");
        entry.setSingleLine(true); entry.setSaveEnabled(false);
        entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("YouTube video link")
                .setMessage("Paste a link, a video ID, or a whole <iframe> embed code. The embedded player sends the video ID and start time to YouTube. Browser filters do not apply. Ads or sign-in may be required.")
                .setView(entry).setNegativeButton("Cancel", null).setPositiveButton("Open player", null).create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String typed = entry.getText().toString();
            String address = EmbedCode.address(typed);
            if (EmbedCode.EMPTY.equals(address) && EmbedCode.looksLikeEmbed(typed)) {
                entry.setError("This embed code has no video address: its src=\"…\" is empty");
                return;
            }
            String target = MediaPolicy.watchInput(address);
            if (target == null) {
                entry.setError(EmbedCode.looksLikeEmbed(typed) ? "This embed code is not a YouTube video" : "Enter a valid HTTPS YouTube link, video ID or embed code");
                return;
            }
            dlg.dismiss(); launchEmbed(t, target);
        });
    }

    private boolean samePlaybackPage(Tab t, String doc, String address) {
        return !isFinishing() && !isDestroyed() && !nativeOpen && !inPip
                && t != null && cur == t && !t.home && java.util.Objects.equals(address, t.url)
                && java.util.Objects.equals(doc, t.doc);
    }

    private void showPlaybackHelp(Tab t) {
        if (t == null || t.home || inPip || nativeOpen) return;
        final String address = t.url, doc = t.doc;
        hidePanel();
        ArrayList<String> options = new ArrayList<>();
        options.add("Check playback & codec support");
        options.add("Reload original page");
        if (!t.errorPage && SponsorSegments.video(address) != null)
            options.add("YouTube fullscreen on this page");
        if (!t.priv && !t.errorPage && MediaPolicy.shareable(address)) {
            if (MediaPolicy.directStream(address) && !noDownloadSite(t.host)) options.add("Play this direct link");
            else if (SponsorSegments.video(address) != null) options.add("YouTube playback options");
            else options.add("Open page in an installed browser");
        }
        new AlertDialog.Builder(this).setTitle("Video playback help")
                .setItems(options.toArray(new String[0]), (d,w) -> {
                    if (!samePlaybackPage(t,doc,address)) return;
                    String action = options.get(w);
                    if (w == 0) playbackDiagnostics(t,doc,address);
                    else if (w == 1) reloadTab(t);
                    else if (action.equals("YouTube fullscreen on this page")) youtubeFullscreen(t,doc,address);
                    else if (action.equals("Play this direct link")) startNative(address,0);
                    else if (action.equals("YouTube playback options")) playbackOptions(true,null);
                    else offerPagePlayback(t,doc,address);
                }).setNegativeButton("Close", null).show();
    }

    private void youtubeFullscreen(Tab t, String doc, String address) {
        if (!samePlaybackPage(t, doc, address) || fullscreen || inPip
                || SponsorSegments.video(address) == null) return;
        if (t.scriptsOff || !on("js", true)) { toast("YouTube needs JavaScript for fullscreen"); return; }
        try {
            call(t, new JSONObject().put("op","youtube-fullscreen"), result -> {
                if (!samePlaybackPage(t, doc, address)) return;
                if ("ready".equals(result)) toast("Tap YouTube fullscreen on the page");
                else if ("missing".equals(result)) toast("Start the YouTube video, then try fullscreen again");
                else if (!"already".equals(result)) toast("This page does not allow fullscreen");
            }, 3000);
        } catch (Exception e) { toast("YouTube fullscreen unavailable"); }
    }

    private void playbackDiagnostics(Tab t, String doc, String address) {
        try {
            call(t, new JSONObject().put("op", "diagnostics"), raw -> {
                if (!samePlaybackPage(t, doc, address)) return;
                StringBuilder report = new StringBuilder("GeckoView · ").append(BuildConfig.VERSION_NAME)
                        .append("\nJavaScript: ").append(on("js",true) && !t.scriptsOff ? "On" : "Off")
                        .append("\nAudible autoplay: ").append(on("no_autoplay",true) ? "Requires user action" : "Allowed")
                        .append("\nSite Shields: ").append(protectedPage(t) ? "On" : "Off / paused")
                        .append("\nGecko tracking protection: ").append(t.session.getSettings().getUseTrackingProtection() ? "On" : "Off")
                        .append("\nBlocked requests this load: ").append(t.blocked.get())
                        .append("\n\n");
                // Only bounded numbers/booleans/enums from the isolated document diagnostic. No URL, title or cookies.
                if (raw instanceof JSONObject) {
                    JSONObject data = (JSONObject) raw;
                    int total = Math.max(0, Math.min(1000, data.optInt("count",0)));
                    int frames = Math.max(0, Math.min(1000, data.optInt("frames",0)));
                    report.append("Media elements in top page: ").append(total)
                            .append("\nEmbedded frames: ").append(frames)
                            .append("\nMedia Source Extensions: ").append(data.optBoolean("mse") ? "Available" : "Unavailable")
                            .append("\nEncrypted Media API: ").append(data.optBoolean("eme") ? "Present (not proof of DRM support)" : "Not detected")
                            .append("\n\nReported format support:");
                    String[] names = {"H.264 + AAC (MP4)", "HEVC (MP4)", "VP9 + Opus (WebM)", "AV1 (MP4)", "HLS (native)"};
                    JSONArray codecs = data.optJSONArray("codecs"), mse = data.optJSONArray("mseTypes");
                    for (int i=0;i<names.length;i++) {
                        int v = codecs == null ? -1 : codecs.optInt(i,-1);
                        int m = mse == null ? -1 : mse.optInt(i,-1);
                        report.append("\n").append(names[i]).append(": ")
                                .append(v == 2 ? "probably" : v == 1 ? "maybe" : v == 0 ? "not reported" : "unknown")
                                .append(" · MSE: ").append(m == 1 ? "yes" : m == 0 ? "no" : "unknown");
                    }
                    if (total == 0) report.append("\n\nNo top-page media element detected. The player may be inside an embedded frame, or playback has not initialized.");
                    JSONArray elements = data.optJSONArray("media");
                    String[] errors = {"none","aborted","network","decode","unsupported source"};
                    if (elements != null) for (int i=0;i<Math.min(8,elements.length());i++) {
                        JSONObject item = elements.optJSONObject(i);
                        if (item == null) continue;
                        int err = item.optInt("error",-1);
                        int ready = item.optInt("ready",-1);
                        report.append("\n\n").append(item.optBoolean("video") ? "Video " : "Audio ").append(i+1)
                                .append(": ").append(item.optBoolean("paused") ? "paused" : "playing")
                                .append("\nReady state: ").append(ready >= 0 && ready <= 4 ? String.valueOf(ready) : "unknown")
                                .append(" / 4, error: ").append(err >= 0 && err < errors.length ? errors[err] : "unknown")
                                .append("\nResolution: ").append(Math.max(0, Math.min(16384,item.optInt("width",0))))
                                .append(" × ").append(Math.max(0, Math.min(16384,item.optInt("height",0))));
                    }
                } else report.append("Page diagnostics unavailable. Reload or try the original site's player; it may use an inaccessible frame.");
                report.append("\n\nFormat probes are estimates, not a playback guarantee. Embedded frames, site browser policies, signed requests and DRM can still prevent playback. Tap Play on the site and retry diagnostics. No media URLs, account data or licences are collected.");
                new AlertDialog.Builder(this).setTitle("Playback diagnostics").setMessage(report.toString())
                        .setPositiveButton("Done",null).show();
            }, 4000);
        } catch (Exception e) { toast("Page diagnostics unavailable"); }
    }

    /** Open the original page in an installed browser, not a guessed video file or an embedded Custom Tab. */
    private void offerPagePlayback(Tab t, String doc, String address) {
        if (!samePage(t, doc, address) || !MediaPolicy.shareable(address)) return;
        Intent chrome = new Intent(Intent.ACTION_VIEW, Uri.parse(address)).setPackage(CHROME);
        boolean hasChrome = chrome.resolveActivity(getPackageManager()) != null;
        AlertDialog.Builder prompt = new AlertDialog.Builder(this).setTitle("Video not playing?")
                .setMessage("If the site asks for Chrome, open the original page in the full Chrome app. Only the page link is sent; your Nepal Browser cookies and sign-in stay here.")
                .setNeutralButton("Other browser", (d,w) -> otherBrowser(t,doc,address,address))
                .setNegativeButton("Cancel", null);
        if (hasChrome) prompt.setPositiveButton("Open in Chrome", (d,w) -> {
            if (samePage(t,doc,address)) launchReader(t,address,CHROME,false);
        });
        else prompt.setPositiveButton("Reload page", (d,w) -> {
            if (samePage(t,doc,address)) t.session.reload();
        });
        prompt.show();
    }

    private void playbackOptions(boolean watch, String reason) {
        Tab t = cur;
        if (t == null || t.priv || t.home || inPip || nativeOpen) return;
        String address = t.url, doc = t.doc;
        hidePanel();
        if (!MediaPolicy.shareable(address)) { toast("Choose a public HTTPS page"); return; }
        if (!watch) { otherBrowser(t, doc, address, address); return; }
        if (SponsorSegments.video(address) == null) return;
        page(t, "playerInfo", value -> {
            if (!samePage(t, doc, address)) return;
            String info = value instanceof String ? (String) value : null;
            long ms = MediaPolicy.startTime(address, info);
            String target = MediaPolicy.youtubeLink(address, ms);
            String status = "YouTube playback";
            if (info != null) {
                if (info.startsWith("browser,")) status = "Browser-managed stream";
                if (info.startsWith("protected,")) status = "Protected video";
                if (info.startsWith("live,")) status = "Live or unknown duration";
                if (info.startsWith("none,")) status = "No active video detected";
                if (info.startsWith("ad,")) status = "Ad break";
            }
            final String[] options = {"Reload original YouTube player", "Continue in YouTube app", "Open in another browser",
                    "Try YouTube embedded player", "Experimental direct video handoff", "Stay on this page"};
            new AlertDialog.Builder(this).setTitle(reason == null ? status : reason)
                    .setItems(options, (dialog, index) -> {
                        if (!samePage(t, doc, address)) return;
                        if (index == 0) t.session.reload();
                        else if (index == 3) {
                            if (!on("js", true) || t.scriptsOff) { toast("Enable JavaScript to use this player"); return; }
                            new AlertDialog.Builder(this).setTitle("Open YouTube’s embedded player?")
                                    .setMessage("Loads the video ID and starting time from YouTube in a separate WebView. Browser filters and extensions do not run there. YouTube may show ads. Back returns to this page.")
                                    .setNegativeButton("Cancel", null).setPositiveButton("Open player", (d, w) -> {
                                        if (samePage(t, doc, address)) launchEmbed(t, target);
                                    }).show();
                        } else if (index == 1) launchReader(t, target, "com.google.android.youtube", false);
                        else if (index == 2) otherBrowser(t, doc, address, target);
                        else if (index == 4) tryYoutubeNative();
                    }).show();
        });
    }

    private void otherBrowser(Tab t, String doc, String address, String target) {
        if (!samePage(t, doc, address) || !MediaPolicy.shareable(target)) return;
        ArrayList<String> labels = new ArrayList<>(), packages = new ArrayList<>();
        for (int i = 0; i < BROWSERS.length; i++) {
            Intent action = new Intent(Intent.ACTION_VIEW, Uri.parse(target)).setPackage(BROWSERS[i]);
            if (action.resolveActivity(getPackageManager()) != null) { labels.add(BROWSER_NAMES[i]); packages.add(BROWSERS[i]); }
        }
        if (labels.isEmpty()) { toast("No supported browser installed. Staying here."); return; }
        new AlertDialog.Builder(this).setTitle("Share link with browser")
                .setItems(labels.toArray(new String[0]), (d, i) -> {
                    if (!samePage(t, doc, address)) return;
                    new AlertDialog.Builder(this).setTitle("Open in " + labels.get(i) + "?")
                            .setMessage("This browser will receive the link below and use its own cookies and protections.\n\n" + target)
                            .setNegativeButton("Cancel", null).setPositiveButton("Open", (dialog, which) -> {
                                String selected = packages.get(i);
                                if (samePage(t, doc, address)) launchReader(t, target, selected, !CHROME.equals(selected));
                            }).show();
                }).setNegativeButton("Cancel", null).show();
    }

    private void launchReader(Tab t, String target, String pkg, boolean customTab) {
        if (t != cur || t.priv || inPip || nativeOpen || !MediaPolicy.shareable(target)) return;
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(target)).setPackage(pkg);
        if (customTab) {
            Bundle extras = new Bundle();
            extras.putBinder("android.support.customtabs.extra.SESSION", null);
            i.putExtras(extras);
        }
        openingCast = true; updatePip();
        try {
            startActivity(i);
            if (mediaTab == t) mediaCmd("pause");
        } catch (RuntimeException unavailable) { openingCast = false; updatePip(); toast("App unavailable. Staying on this page."); }
    }

    private Tab ytOwner;
    private String ytDoc, ytAddress;

    private void tryYoutubeNative() {
        Tab t = cur;
        if (t == null || t.priv || t.home || nativeOpen || inPip) return;
        if (t != mediaTab || !mediaPlaying) { playbackOptions(true, "ExoPlayer needs a playing video"); return; }
        String address = t.url, doc = t.doc;
        if (SponsorSegments.video(address) == null) return;
        hidePanel();
        page(t, "youtubeTransfer", value -> {
            if (isFinishing() || isDestroyed() || t != cur || t.priv || t != mediaTab || inPip || nativeOpen || !doc.equals(t.doc) || !address.equals(t.url)) return;
            try {
                JSONArray data = new JSONArray(value instanceof String ? (String) value : String.valueOf(value));
                String src = data.getString(0);
                long ms = data.getLong(1);
                if (MediaPolicy.youtubeProgressive(src) && ms >= 0 && ms < Integer.MAX_VALUE && mediaPlaying) {
                    ytOwner = t; ytDoc = doc; ytAddress = address;
                    startPlayer(src, ms, true);
                    return;
                }
            } catch (Exception invalid) { }
            playbackOptions(true, "No compatible direct stream");
        });
    }

    private void returnYoutube(Intent result) {
        Tab t = ytOwner;
        ytOwner = null;
        String doc = ytDoc, address = ytAddress;
        ytDoc = ytAddress = null;
        if (t == null || t != cur || t.priv || doc == null || !doc.equals(t.doc) || !address.equals(t.url) || result == null || isFinishing() || isDestroyed()) return;
        long ms = result.getLongExtra("ms", -1);
        boolean resume = result.getBooleanExtra("retry", false) && (mediaTab == null || mediaTab == t);
        page(t, "returnTransfer", null, ms, resume);
    }

    private void playerHandoff() {
        Tab t = cur;
        if (t == null || t.priv || t.home || nativeOpen || inPip || t.host == null) return;
        String doc = t.doc, address = t.url;
        if (noDownloadSite(t.host)) return;
        hidePanel();
        page(t, "handoff", value -> {
            if (isDestroyed() || isFinishing() || t != cur || t.priv || inPip || nativeOpen || !doc.equals(t.doc) || !address.equals(t.url)) return;
            try {
                JSONArray data = new JSONArray(value instanceof String ? (String) value : "");
                long ms = data.getLong(1);
                if (ms < 0) return;
                String src = data.getString(0);
                if (MediaPolicy.directStream(src)) startNative(src, ms);
                else toast("This video needs the web player");
            } catch (Exception e) { toast("Start the video first"); }
        });
    }

    private void startNative(String source, long ms) {
        if (nativeOpen || inPip || cur == null || cur.priv || !MediaPolicy.directStream(source)) return;
        startPlayer(source, ms, false);
    }

    private void startPlayer(String source, long ms, boolean youtube) {
        nativeOpen = true;
        if (mediaTab != null) mediaCmd("stop");
        updatePip();
        try {
            startActivityForResult(new Intent(this, NativePlayback.class)
                    .putExtra("source", source).putExtra("position", ms).putExtra("youtube", youtube), REQ_PLAYER);
        } catch (RuntimeException e) {
            nativeOpen = false;
            updatePip();
            returnYoutube(new Intent().putExtra("retry", true));
            toast("Native player unavailable. Continue on the page.");
        }
    }

    static final java.util.regex.Pattern SIGN_IN = java.util.regex.Pattern.compile(
            "(?i)^/(ServiceLogin|ServiceLoginAuth|signin|v3/signin|AccountChooser|InteractiveLogin|AddSession|o/oauth2|lifecycle/steps/signup|signup)");
    static boolean googleSignIn(String u) {
        if (u == null || !u.startsWith("http")) return false;
        try {
            Uri p = Uri.parse(u);
            String h = p.getHost(), path = p.getPath();
            return h != null && h.equalsIgnoreCase("accounts.google.com") && path != null && SIGN_IN.matcher(path).find();
        } catch (Exception e) { return false; }
    }

    void signInHelp(Tab tab, String login) {
        if (tab == null || tab != cur || isFinishing() || isDestroyed() || inPip) return;
        String destination = AccountRoute.destination(login, tab.url);
        if (destination == null) { toast("Use a valid HTTPS Google sign-in link"); return; }
        accountChooser(tab, destination);
    }

    private Tab tabFor(GeckoSession s) {
        for (Tab t : tabs) if (t.session == s) return t;
        return null;
    }

    private AlertDialog accountDialog;

    private void accountChooser(Tab tab, String destination) {
        if (tab == null || tab != cur || inPip || nativeOpen || isFinishing() || isDestroyed()) return;
        if (accountDialog != null && accountDialog.isShowing()) return;
        boolean youtube = AccountRoute.youtube(destination) != null;
        if (!youtube && !AccountRoute.google(destination)) return;
        boolean library = AccountRoute.LIBRARY.equals(destination);
        String last = tab.priv ? "" : prefs.getString(youtube ? "yt_account_app" : "google_account_app", "");
        ArrayList<String> labels = new ArrayList<>(), packages = new ArrayList<>();
        final Intent appHome = library ? getPackageManager().getLaunchIntentForPackage(AccountRoute.YOUTUBE) : null;
        for (int n = youtube ? -1 : 0; n < BROWSERS.length; n++) {
            if (n < 0 && library && appHome == null) continue;
            String pkg = n < 0 ? AccountRoute.YOUTUBE : BROWSERS[n];
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(destination)).setPackage(pkg);
            if (!(n < 0 && library) && i.resolveActivity(getPackageManager()) == null) continue;
            boolean recent = pkg.equals(last);
            int at = recent ? 0 : packages.size();
            labels.add(at, (n < 0 ? (library ? "YouTube app · Tap You" : "YouTube app") : BROWSER_NAMES[n]) + (recent ? " · Last used" : ""));
            packages.add(at, pkg);
        }
        String title = library ? "Open YouTube Library" : youtube ? "Continue on YouTube" : "Sign in to Google";
        if (packages.isEmpty()) {
            new AlertDialog.Builder(this).setTitle(title)
                    .setMessage(youtube ? "Enable YouTube, Chrome or another supported browser on this phone, then try again." : "Enable Chrome or another supported browser on this phone, then try again.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        list.setPadding(pad, 0, pad, 0);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list);
        String note = tab.priv ? "This opens outside private browsing. The selected app can save your activity." :
                "Choose where to sign in. Your account stays in that app. Nepal Browser stays signed out.";
        TextView help = new TextView(this);
        help.setText(note + "\nसाइन इन छानेको एपमै रहन्छ।");
        help.setTextSize(15); help.setPadding(0, pad / 2, 0, pad / 2);
        list.addView(help);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Cancel", null).create();
        for (int n = 0; n < packages.size(); n++) {
            final String pkg = packages.get(n);
            android.widget.Button choice = new android.widget.Button(this);
            choice.setAllCaps(false);
            choice.setText(labels.get(n));
            choice.setOnClickListener(v -> {
                if (cur != tab || inPip || isFinishing() || isDestroyed()) { dlg.dismiss(); return; }
                Intent request = library && AccountRoute.YOUTUBE.equals(pkg) ? new Intent(appHome)
                        : new Intent(Intent.ACTION_VIEW, Uri.parse(destination)).setPackage(pkg);
                if (!AccountRoute.YOUTUBE.equals(pkg)) {
                    Bundle extra = new Bundle();
                    extra.putBinder("android.support.customtabs.extra.SESSION", null);
                    request.putExtras(extra);
                    request.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", 0xffc8102e);
                }
                openingCast = true; updatePip();
                try {
                    startActivity(request);
                    dlg.dismiss();
                    if (!tab.priv) prefs.edit().putString(youtube ? "yt_account_app" : "google_account_app", pkg).apply();
                    if (mediaTab == tab && mediaPlaying) mediaCmd("pause");
                } catch (RuntimeException unavailable) {
                    openingCast = false; updatePip();
                    toast("Could not open this app. Choose another.");
                }
            });
            list.addView(choice);
        }
        accountDialog = dlg;
        dlg.setOnDismissListener(d -> { if (accountDialog == dlg) accountDialog = null; });
        dlg.show();
    }

    // ================= crash report =================

    /** Offers to copy the report of the last crash (kept on the phone only). */
    private void offerCrashReport() {
        final String r = CrashLog.fresh(this, VERSION);
        if (r == null) return;
        CrashLog.shown(this, r);
        try {
            new AlertDialog.Builder(this)
                    .setTitle("Nepal Browser closed unexpectedly")
                    .setMessage("Please take a screenshot of this message and send it to the developer, or tap Copy report.\n\n"
                            + "स्क्रिनसट लिएर पठाउनुहोस्।\n\n" + CrashLog.summary(r))
                    .setPositiveButton("Copy report", (d, w) -> {
                        try {
                            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(ClipData.newPlainText("Nepal Browser crash report", r));
                            toast("Report copied. Paste it in a message to the developer.");
                        } catch (Exception ignored) { }
                        CrashLog.clear(this);
                    })
                    .setNeutralButton("Delete", (d, w) -> CrashLog.clear(this))
                    .setNegativeButton("Later", null)
                    .show();
        } catch (Exception ignored) { }
    }

    // ================= helpers =================

    static String host(String u) {
        try { String h = Uri.parse(u).getHost(); return h == null || h.isEmpty() ? null : h.toLowerCase(Locale.ROOT); } catch (Exception e) { return null; }
    }

    static String base(String h) {
        if (h == null) return "";
        return h.startsWith("www.") ? h.substring(4) : h;
    }

    private static boolean isLocal(String h) {
        return h != null && NavigationPolicy.localHost(h);
    }

    static String q(String s) {
        if (s == null) return "\"\"";
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '<': b.append("\\u003c"); break;
                case '>': b.append("\\u003e"); break;
                case ' ': b.append("\\u2028"); break;
                case ' ': b.append("\\u2029"); break;
                default:
                    if (c < 0x20) b.append(String.format(Locale.ROOT, "\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.append('"').toString();
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
