package np.com.santoshkumaradhikari.browser;

import android.app.Activity;
import android.app.DownloadManager;
import android.app.PendingIntent;
import android.os.PowerManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.speech.tts.TextToSpeech;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import java.io.File;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.net.http.SslError;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewDatabase;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Nepal Browser: a small privacy browser on Android's own web engine.
 * Shields block ads and trackers, HTTPS is tried first, pop-ups need a tap, third-party cookies are blocked,
 * private tabs skip browser history and session restore. The new-tab page, menu, tabs and settings are one local page (assets/ui/panel.html).
 */
public class BrowserActivity extends Activity {
    private final DownloadBanner downloadBanner = new DownloadBanner(this,
            () -> this.cur != null && !this.cur.priv);
    public static final String VERSION = "1.9.0-beta.33";
    static final String PANEL = "file:///android_asset/ui/panel.html";
    static final String DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";

    final List<Tab> tabs = new ArrayList<Tab>();
    Tab cur;
    WebView panel;
    String panelMode = "";
    boolean panelReady = false;
    String pendingMode = null;
    EditText url;
    TextView tabsBtn, count;
    ProgressBar progress;
    FrameLayout content, full;
    View bar, main;
    View customView;
    static volatile BrowserActivity inst;   // for the media notification's buttons

    // ---- media playing in a page (for picture-in-picture and background play) ----
    StyleExtensions extensions;
    String mediaScript;
    Tab pipTab;
    Tab pipMediaGestureTab;
    final PipPlayback<Tab> pipPlayback = new PipPlayback<>();
    final PipMediaGesture<Tab> pipMediaGesture = new PipMediaGesture<>();
    Tab mediaTab;                    // tab whose page reported a video or song
    boolean mediaPlaying, mediaVideo, adMasked;
    int mediaW = 16, mediaH = 9;
    boolean inPip = false, askedNotif = false;
    long leftPipAt = 0;
    long userPauseAt = 0;            // the last time you paused (notification, lock screen, floating window, headphones)
    long resumeWindow = 0;           // auto-resume: at most 3 tries a minute
    int resumes = 0, resumeNotes = 0;
    boolean lowRam = false;
    boolean safeStart = false;
    boolean visibleNow = false;      // between onStart and onStop (Android lets us start the media service then)
    Tab pageFullscreenTab;
    Tab fullTab;                     // tab whose video is full screen
    String videoFit = "fit";         // video size: fit, crop, stretch, zoom (125%), zoom2 (150%)
    android.widget.TextView fitBtn;  // "Fit / Crop / ..." button over a full-screen video
    android.widget.TextView speedBtn, dlFullBtn, gestureTip;
    android.widget.LinearLayout fullBar; // the buttons over a full-screen video
    android.widget.FrameLayout fitFrame;
    View toolsOverlay;
    int fullscreenGeneration;
    boolean siteFullscreen;
    int previousAccessibility;
    int previousOrientation;
    android.widget.TextView dlFab;   // round download button over a page with a video you can save
    boolean mediaDownloadable = false;
    static final float[] SPEEDS = {1f, 1.25f, 1.5f, 2f, 0.5f, 0.75f};
    float speed = 1f;
    /** Sites whose terms do not allow saving their videos, or that stream in protected pieces: no download button there. */
    static final String[] NO_DOWNLOAD = {"youtube.com", "youtu.be", "youtube-nocookie.com", "googlevideo.com", "netflix.com", "primevideo.com",
            "amazon.com", "hotstar.com", "disneyplus.com", "jiocinema.com", "jiohotstar.com", "sonyliv.com", "zee5.com", "spotify.com",
            "tv.apple.com", "hulu.com", "max.com", "hbomax.com", "facebook.com", "fb.watch", "instagram.com", "tiktok.com", "twitter.com",
            "x.com", "twitch.tv", "kick.com", "dailymotion.com", "vimeo.com", "soundcloud.com"};
    boolean askedBattery = false;
    static final String[] FIT = {"fit", "width", "height", "crop", "stretch", "zoom", "zoom2"};
    static final String[] FIT_NAME = {"Fit", "Width", "Height", "Crop", "Stretch", "Zoom 125%", "Zoom 150%"};
    static final String[] FIT_TIP = {"Fit: the whole picture, with black bars", "Fit width, preserve proportions", "Fit height, preserve proportions", "Crop: fills the screen, edges are cut",
            "Stretch: fills the screen, the picture is stretched", "Zoom 125%", "Zoom 150%"};
    android.content.BroadcastReceiver pipRx;
    static final String PIP_ACTION = "np.com.santoshkumaradhikari.browser.PIP_BUTTON";
    WebChromeClient.CustomViewCallback customCb;
    ValueCallback<Uri[]> fileCb;
    Tab fileOwner;
    int fileRequest = 100;
    int eraseGeneration;
    int playbackGeneration;
    int closeGeneration;
    boolean exiting;

    final Runnable pipLayout = () -> {
        if (!inPip || pipTab == null || pipTab != cur || pipTab != mediaTab || !mediaVideo || !tabs.contains(pipTab)) return;
        pipTab.web.evaluateJavascript("window.__nbMedia&&__nbMedia.pip(true)", null);
    };

    void refreshPipLayout() {
        if (!inPip || pipTab == null) return;
        content.removeCallbacks(pipLayout);
        content.postOnAnimation(pipLayout);
    }

    void preparePip() {
        if (!inPip && mediaTab != null && mediaTab == cur && mediaVideo && mediaPlaying) {
            long now = android.os.SystemClock.elapsedRealtime();
            if (pipPlayback.entering(mediaTab, now)) return;
            pipPlayback.prepare(mediaTab, now);
            if (!pipPlayback.entering(mediaTab, now)) return;
            Tab target = mediaTab;
            allowPipMediaPlayback(target);
            keep(target, true);
            target.web.evaluateJavascript("window.__nbMedia&&__nbMedia.preparePip()", null);
            content.postDelayed(() -> {
                if (!isDestroyed() && !inPip && tabs.contains(target)
                        && !pipPlayback.entering(target,android.os.SystemClock.elapsedRealtime())) {
                    target.web.evaluateJavascript("window.__nbMedia&&__nbMedia.cancelPrepare()", null);
                    pipPlayback.cancelEntry();
                    restorePipMediaPlayback(target);
                    keep(target, target == mediaTab && mediaPlaying && on("bg_play",true));
                    updatePip();
                }
            }, 3100);
        }
    }

    void allowPipMediaPlayback(Tab tab) {
        if (tab == null || tab.web == null) return;
        if (pipMediaGestureTab != null && pipMediaGestureTab != tab) {
            restorePipMediaPlayback(pipMediaGestureTab);
        }
        WebSettings settings = tab.web.getSettings();
        if (pipMediaGesture.begin(tab, settings.getMediaPlaybackRequiresUserGesture())) {
            pipMediaGestureTab = tab;
            settings.setMediaPlaybackRequiresUserGesture(false);
        }
    }

    void restorePipMediaPlayback(Tab tab) {
        if (tab == null || tab.web == null) return;
        Boolean required = pipMediaGesture.finish(tab);
        if (required != null) {
            tab.web.getSettings().setMediaPlaybackRequiresUserGesture(required.booleanValue());
            if (pipMediaGestureTab == tab) pipMediaGestureTab = null;
        }
    }

    void restorePipMediaPlaybackOnDestroy() {
        Boolean required = pipMediaGesture.clear();
        if (required != null && pipMediaGestureTab != null && pipMediaGestureTab.web != null) {
            pipMediaGestureTab.web.getSettings().setMediaPlaybackRequiresUserGesture(required.booleanValue());
        }
        pipMediaGestureTab = null;
    }

    void recoverPipPlayback(Tab tab) {
        if (!inPip || tab != pipTab || !pipPlayback.wants(tab)) return;
        if (recoveryQueued || missingPlayer != null) return;
        recoveryQueued = true;
        content.postDelayed(recoverPip, 250);
    }

    boolean recoveryQueued;
    void cancelRecovery() {
        content.removeCallbacks(recoverPip);
        recoveryQueued = false;
    }

    // The WebView can throttle its event timer during a window transition.
    // Sample actual state from Android, independently of the last "playing" report.
    final int[] probeDelays = {160, 380, 650, 1000, 1100};
    int probeIndex;
    void startProbes() {
        if (!pipPlayback.wants(pipTab)) return;
        if (probeIndex == probeDelays.length) stopProbes();
        if (probeIndex != 0) return;
        content.postDelayed(probePlayer, probeDelays[probeIndex++]);
    }
    void stopProbes() {
        content.removeCallbacks(probePlayer);
        probeIndex = 0;
    }
    final Runnable probePlayer = new Runnable() {
        public void run() {
            Tab t = pipTab;
            if (inPip && t != null && t == cur && t == mediaTab && tabs.contains(t)
                    && pipPlayback.wants(t) && !isDestroyed() && !isFinishing()
                    && screenOn() && !lockedScreen() && !inCall()) {
                t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.probePip()", null);
                // A PiP drag may have no resize callback. Check the pinned video
                // while playing, and stop when paused, absent or no longer wanted.
                if (probeIndex < probeDelays.length || mediaPlaying) {
                    content.postDelayed(this, probeIndex < probeDelays.length
                            ? probeDelays[probeIndex++] : 2500);
                    return;
                }
            }
            probeIndex = 0;
        }
    };

    final Runnable recoverPip = new Runnable() {
        @Override public void run() {
            recoveryQueued = false;
            Tab t = pipTab;
            if (!inPip || t == null || t != mediaTab || t != cur || !tabs.contains(t)
                    || !mediaVideo || mediaPlaying || isFinishing() || isDestroyed()
                    || inCall() || !screenOn() || lockedScreen()) return;
            long now = android.os.SystemClock.elapsedRealtime();
            if (!pipPlayback.tryRecover(t,now)) {
                if (!mediaPlaying) keep(t,false);
                return;
            }
            t.web.onResume();
            t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.resumePip()", null);
            // A refused play() promise may produce no second media event.
            recoveryQueued = true;
            content.postDelayed(this, 850);
        }
    };

    void cancelPicker(Tab tab) {
        if (tab == null || tab != fileOwner) return;
        ValueCallback<Uri[]> pending = fileCb;
        fileCb = null;
        fileOwner = null;
        if (pending != null) pending.onReceiveValue(null);
        updatePip();
    }

    String externalAddress(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return null;
        Uri uri = intent.getData();
        if (uri == null || uri.getHost() == null) return null;
        return "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())
                ? uri.normalizeScheme().toString() : null;
    }

    final java.util.concurrent.atomic.AtomicLong statBlocked = new java.util.concurrent.atomic.AtomicLong();
    long statPopups, statHttps, statParams;
    volatile int level = 1;              // Shields level, cached for the network thread
    final List<String[]> closed = new ArrayList<String[]>();   // recently closed tabs: url, title
    TextToSpeech tts;
    final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();   // file writes off the UI thread
    volatile String todayText = "";
    volatile int todayIndex = -1;
    boolean settingText = false;          // true while the app itself changes the address bar text
    Tab ctxOwner;
    String ctxLink, ctxImage;             // long-pressed link and image
    boolean ttsReady = false;
    String pendingSpeech;

    SharedPreferences prefs() { return Shields.prefs(this); }
    boolean on(String k, boolean def) { return prefs().getBoolean(k, def); }
    int id(String n) { return getResources().getIdentifier(n, "id", getPackageName()); }
    int color(String n) { return getResources().getColor(getResources().getIdentifier(n, "color", getPackageName())); }

    // ================= lifecycle =================

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        extensions = new StyleExtensions(this);
        CrashLog.install(getApplicationContext());
        safeStart = CrashLog.starting(this);      // the last start did not finish: skip optional start-up work
        inst = this;
        lowRam = lowMemoryPhone();
        setContentView(getResources().getIdentifier("main", "layout", getPackageName()));
        main = findViewById(id("main"));
        bar = findViewById(id("bar"));
        url = (EditText) findViewById(id("url"));
        url.setSaveEnabled(false);
        findViewById(id("b_pip")).setOnClickListener(v -> doAction("pip"));
        tabsBtn = (TextView) findViewById(id("b_tabs"));
        count = (TextView) findViewById(id("t_count"));
        progress = (ProgressBar) findViewById(id("progress"));
        content = (FrameLayout) findViewById(id("content"));
        full = (FrameLayout) findViewById(id("full"));
        View.OnLayoutChangeListener resizePip = (view, l, top, r, b, oldL, oldTop, oldR, oldB) -> {
            if (inPip && (r-l != oldR-oldL || b-top != oldB-oldTop)) {
                // A resize can arrive without a configuration callback.
                pipPlayback.transition(android.os.SystemClock.elapsedRealtime());
                refreshPipLayout();
                startProbes();
                if (!mediaPlaying && missingPlayer == null) recoverPipPlayback(pipTab);
            }
        };
        content.addOnLayoutChangeListener(resizePip);
        full.addOnLayoutChangeListener(resizePip);
        statBlocked.set(prefs().getLong("stat_blocked", 0));
        statPopups = prefs().getLong("stat_popups", 0);
        statHttps = prefs().getLong("stat_https", 0);
        statParams = prefs().getLong("stat_params", 0);
        Shields.bootstrap(this);
        level = Shields.level(this);
        videoFit = prefs().getString("video_fit", "fit");
        videoZoom = VideoSize.factor(videoFit);
        placeBar();
        try { registerPipButtons(); } catch (Throwable e) { problem("floating-video buttons", e); }
        // Discard only the retired app-lock credentials on upgrade.
        getSharedPreferences("applock", MODE_PRIVATE).edit().clear().apply();
        offerCrashReport();

        new Thread(new Runnable() { public void run() {
            try {
                try { SiteDomains.load(getAssets().open("public_suffix_list.dat")); }
                catch (java.io.IOException e) { problem("suffix data",e); }
                Shields.load(BrowserActivity.this);
                // Maximum level: keep the block lists fresh (once a week, only on Wi-Fi or other unmetered internet)
                if (!safeStart && Shields.level(BrowserActivity.this) >= Shields.MAXIMUM && unmetered()) Shields.downloadAll(BrowserActivity.this, true, null);
            } catch (Throwable e) { problem("loading block lists", e); }
        } }).start();

        findViewById(id("b_shield")).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showPanel("shields"); }
        });
        findViewById(id("b_menu")).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showPanel("menu"); }
        });
        tabsBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showPanel("tabs"); }
        });
        url.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, KeyEvent e) {
                go(url.getText().toString());
                return true;
            }
        });
        url.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean has) {
                updatePipShortcut();
                if (has) {
                    setUrlText(cur == null || cur.home ? "" : cur.url);
                    url.selectAll();
                } else showUrl();
            }
        });
        // Suggestions from history, bookmarks and quick links while you type
        url.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) {
                if (settingText || !url.hasFocus()) return;
                suggest(e.toString().trim());
            }
        });

        makePanel(-1);
        privateSession.sweep();

        // Open the tabs from last time, or a new tab
        if (!remember("restore_tabs")) prefs().edit().remove("session").apply();
        String saved = prefs().getString("session", "");
        Intent in = getIntent();
        String start = externalAddress(in);
        if (saved.length() > 0) for (String s : saved.split("\n")) if (s.length() > 0) lazyTab(s);   // opens only when you look at it
        if (start != null) newTab(start, false, true);
        else if (tabs.isEmpty()) newTab(null, false, true);
        else {
            int selected = prefs().getInt("session_index",-1);
            select(tabs.get(selected >= 0 && selected < tabs.size() ? selected : tabs.size()-1));
        }
    }

    @Override
    protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        String address = externalAddress(in);
        if (address != null) {
            if (customView != null) exitFullscreen();
            newTab(address, false, true);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (cur != null && tabs.contains(cur) && on("yt_skip",true)) youtubeTools(cur);
        // Some players pause on blur, before onUserLeaveHint or onPause arrives.
        if (!focused && mediaTab != null && pipWanted()) preparePip();
        if (focused && !inPip) {
            if (pageFullscreenTab == cur && pageFullscreenTab != null && customView == null) applyImmersiveBars(true);
            pipPlayback.clear(); updatePip();
        }
    }

    @Override
    protected void onPause() {
        if (pipWanted()) preparePip();
        leavingAt = android.os.SystemClock.elapsedRealtime();
        downloadBanner.pause();
        super.onPause();
        bgOnLeave();                         // still on screen: Android allows starting the media service now
        saveSession();
        prefs().edit().putLong("stat_blocked", statBlocked.get()).putLong("stat_popups", statPopups).putLong("stat_https", statHttps).putLong("stat_params", statParams).apply();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onStart() {
        super.onStart();
        visibleNow = true;
        updateScreenOn();
    }

    @Override
    protected void onResume() {
        super.onResume();
        downloadBanner.resume();
        if (openingCast) { openingCast = false; updatePip(); }
        refreshDate.run();
        if (!inPip && !pipPlayback.entering(mediaTab, android.os.SystemClock.elapsedRealtime())) {
            pipPlayback.clear();
            restorePipMediaPlayback(pipMediaGestureTab);
        }
        closeGeneration++;
        // On screen for 2 seconds: this start worked (see CrashLog.starting)
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { public void run() { CrashLog.started(BrowserActivity.this); } }, 2000);
        leftPipAt = 0;                      // expanded back to full screen: keep playing
        try { if (panel != null) panel.evaluateJavascript("window.paintBat&&paintBat()", null); } catch (Throwable ignored) { }   // back from Android's battery page
    }

    void schedulePipCloseCheck() {
        final int generation = ++closeGeneration;
        final Tab closing = mediaTab;
        if (closing == null) return;
        content.postDelayed(() -> {
            if (generation == closeGeneration && closing == mediaTab && !visibleNow && !inPip && screenOn() && !lockedScreen())
                mediaCmd("pause");
        }, 800);
    }

    @Override
    protected void onStop() {
        super.onStop();
        content.removeCallbacks(refreshDate);
        visibleNow = false;
        updateScreenOn();
        if (!inPip && mediaPlaying && !on("bg_play", true)) {
            final Tab leaving = mediaTab;
            if (pipPlayback.entering(leaving, android.os.SystemClock.elapsedRealtime())) {
                content.postDelayed(() -> {
                    if (!isDestroyed() && !visibleNow && !inPip && leaving == mediaTab && mediaPlaying
                            && !on("bg_play", true)) mediaCmd("pause");
                }, 900);
            } else mediaCmd("pause");
        }
        bgOnLeave();
        // The floating window was closed (swiped away or X): stop the video, as Android asks.
        // Not when the screen just turned off: then it keeps playing.
        // Phones tell apps about the closed window and the screen in different orders, so wait a moment and look again.
        if (leftPipAt > 0 && System.currentTimeMillis() - leftPipAt < 2000) {
            schedulePipCloseCheck();
        }
        leftPipAt = 0;
        // A transient pause report in PiP must not lower the renderer priority before recovery runs.
        // Explicit PiP pause clears wants(), so an intentionally paused player can still release it.
        if (mediaTab != null && !pipPlayback.shouldKeepRendererImportant(mediaTab, mediaPlaying,
                on("bg_play", true), inPip && mediaTab == pipTab)) keep(mediaTab, false);
    }

    @Override
    protected void onDestroy() {
        restorePipMediaPlaybackOnDestroy();
        updates.discard();
        content.removeCallbacks(checkpoint);
        content.removeCallbacks(expirePlayer);
        content.removeCallbacks(refreshDate);
        content.removeCallbacks(pipLayout);
        cancelRecovery();
        stopProbes();
        pipPlayback.clear();
        cancelPicker(fileOwner);
        playbackGeneration++;
        closeGeneration++;
        if (inst == this) {
            inst = null;
            MediaService.stop(this);
        }
        if (pipRx != null) try { unregisterReceiver(pipRx); } catch (Exception ignored) { }
        if (!exiting && isFinishing() && on("clear_on_exit", false)) clearData(true, true, true);
        for (Tab t : tabs) {
            content.removeView(t.web);
            t.web.destroy();
        }
        tabs.clear();
        privateSession.end();
        content.removeView(panel);
        panel.destroy();
        segmentWorker.shutdownNow();
        io.shutdown();
        if (tts != null) tts.shutdown();
        downloadBanner.destroy();
        super.onDestroy();
    }

    boolean remember(String key) { return on(key, on("save_history", true)); }

    final Runnable checkpoint = () -> { if (!isDestroyed()) saveSession(); };

    void scheduleCheckpoint() {
        content.removeCallbacks(checkpoint);
        if (!exiting && remember("restore_tabs")) content.postDelayed(checkpoint,1000);
    }

    void saveSession() {
        content.removeCallbacks(checkpoint);
        if (exiting || !remember("restore_tabs")) return;
        if (isFinishing() && on("clear_on_exit", false)) return;
        StringBuilder b = new StringBuilder();
        int selected = -1, index = 0;
        for (Tab t : tabs) if (!t.priv && !t.home && t.url != null && t.url.startsWith("http")
                && t.url.indexOf('\n') < 0 && t.url.indexOf('\r') < 0) {
            if (t == cur) selected = index;
            index++;
            b.append(t.url).append('\n');
        }
        prefs().edit().putString("session", b.toString()).putInt("session_index",selected).apply();
    }

    @Override
    public void onBackPressed() {
        if (customView != null) { exitFullscreen(); return; }
        if (pageFullscreenTab != null) { exitPageFullscreen(); return; }
        if (panel.getVisibility() == View.VISIBLE && !"home".equals(panelMode)) { hidePanel(); return; }
        if (cur == null) { moveTaskToBack(true); return; }
        if (!cur.home && cur.web.canGoBack()) { cur.web.goBack(); return; }
        if (!cur.home) { goHome(cur); return; }
        if (tabs.size() > 1) { closeTab(cur); return; }
        moveTaskToBack(true);
    }

    /** The panel (new-tab page, menu, settings) is a page from the app itself. Made again if its engine stops. */
    void makePanel(int index) {
        panelReady = false;
        panel = new WebView(this);
        panel.setBackgroundColor(0);
        WebSettings ps = panel.getSettings();
        ps.setJavaScriptEnabled(true);
        ps.setDomStorageEnabled(true);
        panel.addJavascriptInterface(new Bridge(), "NB");
        panel.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String u) {
                if (u.startsWith("file:///android_asset/")) return false;
                go(u);                       // links on the new-tab page open in the tab
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String u) {
                panelReady = true;
                if (pendingMode != null) { String m = pendingMode; pendingMode = null; showPanel(m); }
            }

            @Override
            public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                engineGone(v, d, null);
                return true;                 // do not close the app
            }
        });
        panel.setVisibility(View.GONE);
        if (index >= 0) content.addView(panel, index); else content.addView(panel);
        panel.loadUrl(PANEL);
    }

    /**
     * Android closed the web engine (usually to free memory on a phone with little RAM, sometimes after an engine error).
     * Before 1.4.2 this closed the whole browser. Now each page and the panel get a fresh engine, and the page
     * reloads when you look at it again. All tabs share one engine, so this is called once for each of them.
     */
    void engineGone(WebView v, android.webkit.RenderProcessGoneDetail d, Tab t) {
        boolean crashed = false;
        try { crashed = d != null && d.didCrash(); } catch (Throwable ignored) { }
        long now = android.os.SystemClock.elapsedRealtime();
        if (engineNoteAt == 0 || now - engineNoteAt > 5000) {
            engineNoteAt = now;
            CrashLog.note(this, "web engine " + (crashed ? "crashed" : "was closed by Android to free memory") + "; tabs: " + tabs.size()
                    + "; Shields level " + level + "; low-memory phone: " + lowRam);
            toast(crashed ? "A page stopped working. Reloading…" : "Your phone needed memory, so pages were closed. They reload when you open them.");
        }
        if (v == panel) {
            int idx = content.indexOfChild(panel);
            boolean shown = panel.getVisibility() == View.VISIBLE;
            String mode = panelMode;
            content.removeView(panel);
            try { panel.destroy(); } catch (Throwable ignored) { }
            makePanel(idx);
            if (shown && mode != null && mode.length() > 0) showPanel(mode);
            return;
        }
        if (t == null || !tabs.contains(t) || t.web != v) return;
        t.errorPage = false;
        t.fileAccess = false;
        t.upgradedFrom = null;
        detachPlayer(t);
        int idx = content.indexOfChild(v);
        content.removeView(v);
        try { v.destroy(); } catch (Throwable ignored) { }
        if (!createView(t)) {
            tabs.remove(t);
            if (tabs.isEmpty()) newTab(null,false,true);
            else if (cur == t) select(tabs.get(0));
            finishPrivateIfEmpty();
            return;
        }
        content.addView(t.web, idx >= 0 ? idx : content.indexOfChild(panel));
        t.web.setVisibility(t == cur && !t.home ? View.VISIBLE : View.GONE);
        boolean again = t.goneAt > 0 && now - t.goneAt < 30000;          // the same page lost its engine twice in 30 s
        t.goneAt = now;
        if (t.home || t.url == null || !t.url.startsWith("http")) return;
        if (t != cur) {
            t.pending = again ? null : t.url;
            if (again) showError(t,t.url,-100);
            else if (on("sleep_tabs",true)) t.web.onPause();
            return;
        }    // other tabs reload when opened
        if (again) showError(t, t.url, -100);              // do not keep reloading a page that is too heavy
        else load(t, t.url);
    }
    long engineNoteAt = 0;

    /** A phone with little memory (Android Go and similar): ad-box hiding uses only each site's own rules. */
    boolean lowMemoryPhone() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            return am != null && (am.isLowRamDevice() || am.getMemoryClass() < 160);
        } catch (Throwable e) { return false; }
    }

    /** Offers to copy the report of the last crash (kept on the phone only). */
    void offerCrashReport() {
        final String r = CrashLog.fresh(this, VERSION);
        if (r == null) return;
        CrashLog.shown(this, r);                  // Later: not asked again for this crash
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Nepal Browser closed unexpectedly")
                    .setMessage("Please take a screenshot of this message and send it to the developer, or tap Copy report.\n\n"
                            + "स्क्रिनसट लिएर पठाउनुहोस्।\n\n" + CrashLog.summary(r))
                    .setPositiveButton("Copy report", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) {
                            try {
                                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                                cm.setPrimaryClip(ClipData.newPlainText("Nepal Browser crash report", r));
                                toast("Report copied. Paste it in a message to the developer.");
                            } catch (Exception ignored) { }
                            CrashLog.clear(BrowserActivity.this);
                        }
                    })
                    .setNeutralButton("Delete", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) { CrashLog.clear(BrowserActivity.this); }
                    })
                    .setNegativeButton("Later", null)
                    .show();
        } catch (Exception ignored) { }
    }

    /** Sets "keep the page visible to the engine" on a tab (background play). */
    static void keep(Tab t, boolean on) {
        if (t == null || !(t.web instanceof TabWebView)) return;
        TabWebView view = (TabWebView)t.web;
        if (view.keepVisible == on) return;
        view.keepVisible = on;
        if (Build.VERSION.SDK_INT >= 26) try {
            view.setRendererPriorityPolicy(on ? WebView.RENDERER_PRIORITY_IMPORTANT : WebView.RENDERER_PRIORITY_BOUND, !on);
        } catch (RuntimeException gone) { /* renderer cleanup */ }
    }

    // ================= tabs =================

    final PrivateSession privateSession = new PrivateSession();

    boolean createView(Tab tab) {
        tab.web = new TabWebView(this);
        if (tab.priv && !privateSession.bind(tab.web)) {
            tab.web.destroy();
            toast("Private tabs require a WebView with multi-profile support. Update Android System WebView.");
            return false;
        }
        setup(tab);
        return true;
    }

    Tab newTab(String address, boolean priv, boolean select) {
        final Tab t = new Tab();
        t.priv = priv;
        if (!createView(t)) { finishPrivateIfEmpty(); return null; }
        content.addView(t.web, content.indexOfChild(panel));
        t.web.setVisibility(View.GONE);
        tabs.add(t);
        if (address != null) { t.home = false; load(t, address); }
        if (select) select(t);
        updateBar();
        return t;
    }

    /** A tab from last time: shown in the tab list, but loads only when opened (fast start, less data). */
    void lazyTab(String address) {
        Tab t = newTab(null, false, false);
        t.home = false;
        t.pending = address;
        t.url = address;
        Uri u = Uri.parse(address);
        t.title = u.getHost() == null ? address : Shields.site(u.getHost());
    }

    void select(Tab t) {
        Tab prev = cur;
        if (prev != t && pageFullscreenTab != null) exitPageFullscreen();
        if (prev != t && fullTab != null && fullTab != t) exitFullscreen();
        try {
            // Background play inside the browser: the tab you leave keeps playing
            if (prev != null && tabs.contains(prev) && prev != t && !prev.home && on("bg_play", true)) {
                if (prev == mediaTab && mediaPlaying) keep(prev, true);
            }
        } catch (Throwable e) { problem("tab switch", e); }
        if (prev != t && prev != null && prev == mediaTab && mediaPlaying && !on("bg_play", true))
            mediaCmd("pause");
        cur = t;
        downloadBanner.refresh();
        scheduleCheckpoint();
        secureWindow();
        if (Build.VERSION.SDK_INT >= 26) {
            url.setImportantForAutofill(t.priv ? View.IMPORTANT_FOR_AUTOFILL_NO : View.IMPORTANT_FOR_AUTOFILL_AUTO);
            int flag = android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
            url.setImeOptions(t.priv ? url.getImeOptions() | flag : url.getImeOptions() & ~flag);
        }
        if (t.pending != null) { String p = t.pending; t.pending = null; load(t, p); }
        for (Tab x : tabs) {
            x.web.setVisibility(x == t && !t.home ? View.VISIBLE : View.GONE);
            // Battery saver: tabs you are not looking at sleep (animations and timers pause)
            if (x != t && on("sleep_tabs", true) && !(x == mediaTab && mediaPlaying)) x.web.onPause(); else x.web.onResume();
        }
        if (t.home) showPanel("home"); else hidePanel();
        if (on("yt_skip",true) && prev != t && prev != null && tabs.contains(prev)) youtubeTools(prev);
        if (on("yt_skip",true) || (t == mediaTab && mediaPlaying)) youtubeTools(t);
        updateBar();
        updatePip();
        updateScreenOn();
        updateDlFab();
    }

    void finishPrivateIfEmpty() {
        for (Tab tab : tabs) if (tab.priv) return;
        privateSession.end();
    }

    void closeTab(Tab t) {
        int i = tabs.indexOf(t);
        if (i < 0) return;
        if (t == pipMediaGestureTab) restorePipMediaPlayback(t);
        detachPlayer(t);
        tabs.remove(i);
        scheduleCheckpoint();
        if (remember("recent_tabs") && !t.priv && !t.home && t.url.startsWith("http")) {
            closed.add(0, new String[]{t.url, t.title});
            while (closed.size() > 10) closed.remove(closed.size() - 1);
        }

        content.removeView(t.web);
        t.web.destroy();
        if (t.priv) { finishPrivateIfEmpty(); secureWindow(); }
        if (tabs.isEmpty()) newTab(null, false, true);
        else if (cur == t) select(tabs.get(Math.max(0, i - 1)));
        updateBar();
    }

    void detachPlayer(Tab t) {
        t.sponsorId = null;
        t.sponsorGeneration++;
        t.mediaId = java.util.UUID.randomUUID().toString();
        cancelPicker(t);
        if (fullTab == t) exitFullscreen();
        if (mediaTab == t) mediaGone(t);
    }

    void goHome(Tab t) {
        if (pageFullscreenTab == t) exitPageFullscreen();
        t.home = true;
        if (t.fileAccess) {
            t.web.getSettings().setAllowFileAccess(false);
            t.fileAccess = false;
        }
        detachPlayer(t);
        t.resetReport(); t.pausedHost=null;
        t.host = null;
        t.upgradedFrom = null;
        t.canBack = t.canFwd = false;
        t.web.stopLoading();
        t.url = "";
        t.title = "";
        t.blocked.set(0);
        t.trackerHits.set(0);
        t.web.loadUrl("about:blank");
        select(t);
    }

    // ================= web view set-up =================

    void setup(final Tab t) {
        WebView w = t.web;
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(on("js", true));
        s.setDomStorageEnabled(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(on("no_autoplay", true));
        if (pipMediaGesture.owns(t)) s.setMediaPlaybackRequiresUserGesture(false);
        s.setGeolocationEnabled(false);
        s.setSaveFormData(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (t.priv) {
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);
            w.setSaveEnabled(false);
            if (Build.VERSION.SDK_INT >= 26) w.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        }
        if (Build.VERSION.SDK_INT >= 26) w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true);
        s.setTextZoom(prefs().getInt("text_zoom", 100));
        s.setBlockNetworkImage(on("no_images", false));
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(on("safe_browsing", true));
        dark(s);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, !on("block_3p", true));
        w.setWebViewClient(new Client(t));
        w.setWebChromeClient(new Chrome(t));
        // Only reports "a video/song is playing or paused" from the page; it cannot read or change anything else.
        w.addJavascriptInterface(new MediaBridge(t,w), "NBMedia");
        w.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { return longPress(t); }
        });
        w.setDownloadListener(new DownloadListener() {
            public void onDownloadStart(String u, String ua, String cd, String mime, long len) { if (t.web == w) ordinaryDownload(t,u,ua,cd,mime); }
        });
    }

    void dark(WebSettings s) {
        boolean d = on("dark_pages", true);
        if (Build.VERSION.SDK_INT >= 33) s.setAlgorithmicDarkeningAllowed(d);
        else if (Build.VERSION.SDK_INT >= 29) s.setForceDark(d ? WebSettings.FORCE_DARK_AUTO : WebSettings.FORCE_DARK_OFF);
    }

    Map<String, String> headers() {
        Map<String, String> h = new HashMap<String, String>();
        if (on("gpc", true)) { h.put("Sec-GPC", "1"); h.put("DNT", "1"); }
        return h;
    }

    // ================= going somewhere =================

    static boolean looksLikeAddress(String s) {
        if (s.contains(" ")) return false;
        if (s.startsWith("localhost")) return true;
        String host = s.split("[/?#]")[0];
        int colon = host.lastIndexOf(':');
        if (colon > 0 && host.substring(colon + 1).matches("\\d+")) host = host.substring(0, colon);
        if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}")) return true;
        int dot = host.lastIndexOf('.');
        return dot > 0 && host.substring(dot + 1).matches("(?i)[a-z][a-z0-9-]{1,23}");
    }

    String searchUrl(String q) {
        String e;
        try { e = URLEncoder.encode(q, "UTF-8"); } catch (Exception x) { e = q; }
        String engine = prefs().getString("engine", "ddg");
        if ("brave".equals(engine)) return "https://search.brave.com/search?q=" + e;
        if ("google".equals(engine)) return "https://www.google.com/search?q=" + e;
        if ("bing".equals(engine)) return "https://www.bing.com/search?q=" + e;
        if ("startpage".equals(engine)) return "https://www.startpage.com/do/search?q=" + e;
        if ("ecosia".equals(engine)) return "https://www.ecosia.org/search?q=" + e;
        return "https://duckduckgo.com/?q=" + e;
    }

    /** Typed text or a tapped link: open it in the current tab. */
    void go(String input) {
        if (input == null) return;
        String s = input.trim();
        if (s.length() == 0) return;
        String target;
        if (s.matches("(?i)^(https?|about|data|file):.*")) target = s;
        else if (s.matches("(?i)^[a-z][a-z0-9+.-]*:.*") && !s.matches("(?i)^[a-z0-9.-]+:\\d+.*")) { openOutside(s); return; }
        else if (looksLikeAddress(s)) target = (on("https_first", true) ? "https://" : "http://") + s;
        else target = searchUrl(s);
        hideKeyboard();
        if (cur == null) { newTab(target, false, true); return; }
        cur.home = false;
        load(cur, target);
        select(cur);
    }

    // Full-screen video gestures use a separate detector on the custom view.
    void pageZoom(WebView view, String host, boolean committed) {
        boolean allow = NavigationPolicy.pageZoom(host,on("yt_page_zoom",false));
        WebSettings settings = view.getSettings();
        settings.setSupportZoom(allow);
        settings.setBuiltInZoomControls(allow);
        if (committed && allow && on("zoom_all",false))
            view.evaluateJavascript(Extras.ZOOM_JS,null);
    }

    void load(Tab t, String address) {
        t.upgradedFrom = null;
        if (on("strip_tracking", true) && address.startsWith("http")) {
            String c = Shields.clean(address);
            if (!c.equals(address)) { if (!t.priv) statParams++; address = c; }
        }
        if (address.startsWith("http://") && on("https_first", true)) {
            Uri u = Uri.parse(address);
            if (u.getHost() != null && !isLocal(u.getHost())) {
                t.upgradedFrom = address;
                address = "https://" + address.substring(7);
                if (!t.priv) statHttps++;
            }
        }
        address = NavigationPolicy.watchAddress(address,t.desktop);
        t.url = address;
        pageZoom(t.web,Uri.parse(address).getHost(),false);
        t.web.loadUrl(address, headers());
    }

    static boolean isLocal(String h) {
        return NavigationPolicy.localHost(h);
    }

    // ================= video and music: picture-in-picture and background play =================

    boolean screenOn() {
        try { PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE); return pm == null || pm.isInteractive(); } catch (Throwable e) { return true; }
    }

    boolean lockedScreen() {
        try { android.app.KeyguardManager k = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE); return k != null && k.isKeyguardLocked(); } catch (Throwable e) { return false; }
    }

    /** You are not looking at the full browser: floating window, another app, or the screen is off. */
    boolean awayFromPage() { return inPip || !visibleNow || !screenOn(); }

    /** Android lets an app whose battery use is not limited start its media service at any time (also with the screen off). */
    boolean batteryFreeNow() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return Build.VERSION.SDK_INT < 23 || (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName()));
        } catch (Throwable e) { return false; }
    }

    /**
     * While a video plays in the browser you are looking at, the screen stays on (it does not dim and lock),
     * the same as video apps. When the video is paused or ends, the screen goes back to its normal time-out.
     */
    void updateScreenOn() {
        try {
            boolean want = on("keep_screen", true) && visibleNow && mediaPlaying && mediaVideo && mediaTab != null
                    && (mediaTab == cur || customView != null);
            if (want) getWindow().addFlags(128);            // WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            else getWindow().clearFlags(128);
        } catch (Throwable e) { problem("keep screen on", e); }
    }

    /**
     * Once: if the phone limits Nepal Browser's battery use, Android may stop videos a few minutes after the screen
     * turns off. Offer to turn the battery saver off for Nepal Browser.
     */
    void offerBattery() {
        if (askedBattery || prefs().getBoolean("asked_battery", false) || Build.VERSION.SDK_INT < 23) return;
        askedBattery = true;
        content.postDelayed(new Runnable() { public void run() {
            try {
                if (!visibleNow || inPip || !mediaPlaying || batteryFreeNow() || isFinishing()) return;
                prefs().edit().putBoolean("asked_battery", true).apply();
                new android.app.AlertDialog.Builder(BrowserActivity.this)
                        .setTitle("Keep videos playing with the screen off?")
                        .setMessage("This phone may stop Nepal Browser a few minutes after the screen turns off, to save battery. "
                                + "Turn the battery saver off for Nepal Browser, and videos and music keep playing.\n\n"
                                + "स्क्रिन बन्द हुँदा पनि भिडियो बजिरहन ब्याट्री बचत बन्द गर्नुहोस्।\n\nYou can change this later in Settings → Battery saver.")
                        .setPositiveButton("Turn off saver", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) {
                                try { startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName()))); }
                                catch (Exception e) { try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); } catch (Exception ignored) { } }
                            }
                        })
                        .setNegativeButton("Not now", null)
                        .show();
            } catch (Throwable e) { problem("battery tip", e); }
        } }, 5000);
    }

    /** A phone call is going on: never restart sound then. */
    boolean inCall() {
        try { android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE); return am != null && am.getMode() != android.media.AudioManager.MODE_NORMAL; } catch (Throwable e) { return false; }
    }

    /**
     * The video stopped by itself while you were away (floating window, screen off, another app), and you did not press pause:
     * some sites and some phones pause it then. Start it again, at most 3 times a minute.
     */
    long leavingAt;
    void maybeResume(final Tab t) {
        if (android.os.SystemClock.elapsedRealtime() - leavingAt > 3000) return;
        try {
            if (!on("bg_play", true) || isFinishing()) return;
            long now = System.currentTimeMillis();
            if (now - userPauseAt < 3000 || !awayFromPage()) return;
            if (now - resumeWindow > 60000) { resumeWindow = now; resumes = 0; }
            if (resumes >= 3) return;
            resumes++;
            if (resumeNotes < 3) { resumeNotes++; CrashLog.note(this, "auto-resume: pip=" + inPip + " visible=" + visibleNow + " screen=" + screenOn() + " locked=" + lockedScreen()); }
            final int generation = playbackGeneration;
            content.postDelayed(new Runnable() { public void run() {
                try {
                    if (inPip || generation != playbackGeneration || t != mediaTab || mediaPlaying || !tabs.contains(t) || !on("bg_play", true) || isFinishing()) return;
                    if (System.currentTimeMillis() - userPauseAt < 3000 || !awayFromPage() || inCall()) return;
                    keep(t, true);
                    t.web.onResume();
                    t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.play()", null);
                } catch (Throwable e) { problem("auto-resume", e); }
            } }, 450);
        } catch (Throwable e) { problem("auto-resume", e); }
    }

    /** Leaving the app (Home, another app, screen off) while something plays: keep it playing. */
    void bgOnLeave() {
        if (nativeOpen) return;
        try {
            if (!on("bg_play", true) || isFinishing()) return;
            if (mediaTab != null && mediaPlaying) {
                keep(mediaTab, true);
                String site = mediaTab.priv || mediaTab.host == null ? "" : Shields.site(mediaTab.host);
                MediaService.update(this, mediaTab.priv ? "Private playback" : mediaTab.title == null || mediaTab.title.length() == 0 ? site : mediaTab.title, site, true, true);
                return;
            }
        } catch (Throwable e) { problem("background play", e); }
    }

    void setBackgroundPlayback(WebView view, boolean enabled) {
        view.evaluateJavascript("window.__nbMedia&&__nbMedia.background(" + enabled + ")", null);
    }

    void applyYouTubeHeader(WebView view) {
        view.evaluateJavascript("window.__nbMedia&&__nbMedia.youtubeHeader(" + on("yt_header",true) + ")",null);
    }

    final java.util.concurrent.ExecutorService segmentWorker = java.util.concurrent.Executors.newSingleThreadExecutor();

    boolean protectedPage(Tab t) {
        return level > 0 && t.host != null && !t.paused() && Shields.onFor(this,t.host);
    }

    String eligibleVideo(Tab t) {
        if (t.priv || t.home || !on("js",true) || !on("yt_ads_enabled", true) || !on("yt_sponsors",false) || !protectedPage(t)) return null;
        return SponsorSegments.video(t.web.getUrl());
    }

    static boolean videoToolsHost(String h) {
        String host=Shields.site(h);
        return host.equals("youtube.com") || host.equals("m.youtube.com") ||
            host.equals("music.youtube.com") || host.equals("youtube-nocookie.com") || host.equals("netflix.com");
    }
    void youtubeTools(Tab t) {
        if (t.home || t.pending != null || exiting || isDestroyed() || !tabs.contains(t)) return;
        if (t.host==null) return;
        String host=Shields.site(t.host);
        if(t.sponsorId==null && !videoToolsHost(host)) return;
        boolean shields = protectedPage(t);
        boolean youtubeAds = shields && on("yt_ads_enabled", true);
        boolean cards = youtubeAds && on("yt_cards",true);
        boolean skip = youtubeAds && t == cur && (hasWindowFocus() || (inPip && pipTab==t)) && on("yt_skip",true);
        boolean mute = host.equals("netflix.com") ? shields && on("netflix_mute", true) : youtubeAds && on("yt_mute", true);
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.cards("+cards+","+skip+","+mute+")",null);
        String id = eligibleVideo(t);
        if (id != null && id.equals(t.sponsorId)) return;
        t.sponsorId = null;
        int generation = ++t.sponsorGeneration;
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.sponsors('',[])",null);
        if (id == null || t!=cur || t!=mediaTab || !mediaPlaying || !mediaVideo || segmentWorker.isShutdown()) return;
        t.sponsorId = id;
        WebView web = t.web;
        String document = t.mediaId;
        int[] sponsorModes = SponsorSegments.modes(prefs());
        double sponsorMinimum = SponsorSegments.minimum(prefs())/2.0;
        segmentWorker.execute(() -> {
            if (Thread.currentThread().isInterrupted() || !on("yt_ads_enabled", true) || !on("yt_sponsors",false) || generation != t.sponsorGeneration) return;
            String ranges = SponsorSegments.fetch(id, sponsorModes, sponsorMinimum);
            runOnUiThread(() -> {
                if (isDestroyed() || exiting || !tabs.contains(t) || web != t.web ||
                    generation != t.sponsorGeneration || !document.equals(t.mediaId) || !id.equals(eligibleVideo(t))) return;
                web.evaluateJavascript("window.__nbMedia&&__nbMedia.sponsors("+Store.q(id)+","+ranges+")",null);
            });
        });
    }

    void injectMedia(Tab owner, WebView v) {
        if (owner.web != v || owner.home || owner.scriptsOff || !tabs.contains(owner)) return;
        try {
            if (mediaScript == null) {
                try (java.io.InputStream in = getAssets().open("media.js")) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    mediaScript = out.toString("UTF-8");
                }
            }
            v.evaluateJavascript("(function(nbReport){" + mediaScript +
                    "})(function(s,title){window.NBMedia.state('" + owner.mediaId + "',s,title)})", null);
            setBackgroundPlayback(v, (inPip && owner==pipTab) || on("bg_play", true));
            applyYouTubeHeader(v);
            youtubeTools(owner);
        } catch (Exception ignored) { }
    }

    /** Receives "playing / paused" from a page. It can only report state; it cannot read or change anything else. */
    public class MediaBridge {
        final Tab t;
        final WebView view;
        MediaBridge(Tab t, WebView view) { this.t = t; this.view = view; }
        @JavascriptInterface public void state(final String id, final String s, final String title) {
            if (id == null || id.length() != 36 || s == null || s.length() > 100 || title == null || title.length() > 256) return;
            ui(new Runnable() { public void run() {
                if (view == t.web && on("js",true) && t.mediaId.equals(id) && !isDestroyed() && !exiting) onMedia(t,s,title);
            } });
        }
    }

    Tab missingPlayer;
    final Runnable expirePlayer = new Runnable() {
        public void run() {
            Tab old = missingPlayer;
            missingPlayer = null;
            if (old != null && old == mediaTab) mediaGone(old);
        }
    };

    /** s = "has,playing,isVideo,width,height" */
    void onMedia(Tab t, String s, String title) {
        if (!tabs.contains(t) || s == null || s.length() > 100 || t.home) return;
        if (inPip && pipTab != null && pipTab != t) return;
        String[] p = s.split(",");
        if (p.length < 5) return;
        boolean has = "1".equals(p[0]), playing = "1".equals(p[1]), video = "1".equals(p[2]);
        boolean ended = p.length > 5 && "1".equals(p[5]);
        boolean canSave = p.length > 6 && "1".equals(p[6]);
        if (nativeOpen && playing) {
            t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.pause()",null);
            return;
        }
        boolean wasPlaying = t == mediaTab && mediaPlaying;
        int w = 0, h = 0;
        try { w = Integer.parseInt(p[3]); h = Integer.parseInt(p[4]); } catch (Exception ignored) { }
        // An HTML video can temporarily lose its dimensions during a source swap.
        boolean pendingVideo = p.length>10 && "1".equals(p[10]) && !ended
                && !(p.length>8 && "1".equals(p[8]));
        if (!has || (pendingVideo && mediaVideo && t==mediaTab && pipPlayback.wants(t))) {
            if (t == mediaTab && ((inPip && t == pipTab && pipPlayback.wants(t))
                    || (!inPip && pipPlayback.entering(t, android.os.SystemClock.elapsedRealtime())))) {
                cancelRecovery();
                if (missingPlayer == null) {
                    missingPlayer = t;
                    if (inPip) startProbes();
                    content.postDelayed(expirePlayer, 2200);
                }
            } else if (t == mediaTab) mediaGone(t);
            return;
        }
        if (missingPlayer == t) { missingPlayer = null; content.removeCallbacks(expirePlayer); }
        if ((t != cur || (!visibleNow && !inPip && !pipPlayback.entering(t, android.os.SystemClock.elapsedRealtime()))) && playing && !on("bg_play", true)) {
            t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.pause()", null);
            return;
        }
        if (t != cur && t != mediaTab && !playing) return;
        if (mediaTab != null && mediaTab != t) {
            if (!playing) return;                                   // another tab's paused video does not take over
            keep(mediaTab, false);
            mediaTab.web.evaluateJavascript("window.__nbMedia&&__nbMedia.pause()", null);   // one thing plays at a time
        }
        if (playing || ended || t != mediaTab) playbackGeneration++;
        if (playing && !wasPlaying && t == pipTab && inPip) pipPlayback.command(true);
        speed = MediaPolicy.speed(p.length > 7 ? p[7] : "1");
        if (speedBtn != null && fullTab == t) speedBtn.setText(speedName());
        mediaTab = t;
        mediaPlaying = playing;
        mediaVideo = video;
        adMasked=video && p.length>9 && "1".equals(p[9]) && t.host!=null && videoToolsHost(t.host);
        if (playing && video && t == cur && !t.priv && on("yt_sponsors",false)) youtubeTools(t);
        mediaDownloadable = canSave && video;
        mediaW = w > 0 && h > 0 ? w : 16;
        mediaH = w > 0 && h > 0 ? h : 9;
        if (dlFullBtn != null && t == fullTab) dlFullBtn.setVisibility(canSaveVideo(t) ? View.VISIBLE : View.GONE);
        if (!playing && p.length > 8 && "1".equals(p[8])) {
            playbackGeneration++;
            userPauseAt = System.currentTimeMillis();
            pipPlayback.command(false);
            stopProbes();
            cancelRecovery();
        }
        if (ended) { cancelRecovery(); stopProbes(); pipPlayback.clear(); }
        if (!inPip && playing && hasWindowFocus()) pipPlayback.clear();
        if (inPip && t == pipTab && video) {
            refreshPipLayout();
            if (playing) {
                cancelRecovery();
                pipPlayback.enter(t, true, android.os.SystemClock.elapsedRealtime());
                if (probeIndex==0) startProbes();
            } else if (!ended) {
                if (wasPlaying) pipPlayback.interrupted(t);
                recoverPipPlayback(t);
            }
        }
        boolean bg = on("bg_play", true);
        keep(t, (playing && bg) || (inPip && pipPlayback.wants(t))
                || pipPlayback.entering(t, android.os.SystemClock.elapsedRealtime()));
        if (bg) {
            if (playing) {
                if (!inPip && visibleNow) {
                    askNotifications();
                    if (video) offerBattery();
                }
            }
            String site = t.priv || t.host == null ? "" : Shields.site(t.host);
            MediaService.update(this, t.priv ? "Private playback" : title == null || title.length() == 0 ? site : title, site, playing, (visibleNow || batteryFreeNow()) && !isFinishing());
        }
        if (wasPlaying && !playing && !ended && bg && !inPip) {
            maybeResume(t);
        }
        updatePip();
        updateScreenOn();
        updateDlFab();
        if ("menu".equals(panelMode)) notifyPanel();
    }

    /** The page with the video was closed or left. */
    void mediaGone(Tab t) {
        if (t != mediaTab) return;
        missingPlayer = null;
        content.removeCallbacks(expirePlayer);
        keep(t, false);
        cancelRecovery();
        stopProbes();
        pipPlayback.clear();
        playbackGeneration++;
        mediaTab = null;
        speed = 1f;
        mediaW = 16;
        mediaH = 9;
        mediaPlaying = mediaVideo = mediaDownloadable = false;
        if (dlFullBtn != null) dlFullBtn.setVisibility(View.GONE);
        if (speedBtn != null) speedBtn.setText(speedName());
        // Away from the screen (for example the next episode loads with the screen off): keep the media service,
        // paused, so the next video can play on. It closes by itself after 10 minutes of pause.
        if (awayFromPage() && on("bg_play", true) && !isFinishing() && MediaService.inst != null)
            MediaService.update(this, MediaService.title, MediaService.site, false, false);
        else MediaService.stop(this);
        updatePip();
        updateScreenOn();
        updateDlFab();
        if ("menu".equals(panelMode)) notifyPanel();
    }

    /** A button in the notification, lock screen, headphones or floating window. */
    void mediaCmd(final String cmd) {
        ui(new Runnable() { public void run() {
            playbackGeneration++;
            boolean pausing = "pause".equals(cmd) || "stop".equals(cmd) || ("toggle".equals(cmd) && mediaPlaying);
            if (pausing || "play".equals(cmd) || "toggle".equals(cmd)) {
                cancelRecovery();
                pipPlayback.command(!pausing);
                if (pausing) stopProbes();
                userPauseAt = pausing ? System.currentTimeMillis() : 0;
            }
            Tab t = mediaTab;
            if (t == null) { if ("stop".equals(cmd)) MediaService.stop(BrowserActivity.this); return; }
            String js = "play".equals(cmd) ? "play()" : "pause".equals(cmd) || "stop".equals(cmd) ? "pause()"
                    : "back".equals(cmd) ? "seek(-10)" : "fwd".equals(cmd) ? "seek(10)" : "toggle()";
            t.web.evaluateJavascript("window.__nbMedia&&__nbMedia." + js, null);
            if ("stop".equals(cmd)) { keep(t, false); MediaService.stop(BrowserActivity.this); }
        } });
    }

    /** Android 13+: the media notification needs permission; asked once, the first time something plays. */
    void askNotifications() {
        if (askedNotif || Build.VERSION.SDK_INT < 33) return;
        askedNotif = true;
        if (prefs().getBoolean("asked_notif", false)) return;
        try {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
                prefs().edit().putBoolean("asked_notif", true).apply();
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 31);
            }
        } catch (Exception ignored) { }
    }

    /** Only the current playing video is eligible for automatic PiP. */
    boolean nativeOpen, openingCast;
    boolean pipWanted() {
        if (Build.VERSION.SDK_INT < 24 || !pipAllowed()) return false;
        return getPackageManager().hasSystemFeature("android.software.picture_in_picture")
                && MediaPolicy.autoPip(cur != null && !cur.home, cur == mediaTab,
                        pipPlayback.eligible(cur, mediaPlaying, android.os.SystemClock.elapsedRealtime()), mediaVideo);
    }

    private boolean pickingBookmarks;
    private boolean pipAllowed() {
        return MediaPolicy.pipAllowed(on("pip", true), cur != null && cur.priv, on("private_pip", false),
                nativeOpen || openingCast || pickingBookmarks || fileOwner != null || exiting || isFinishing() || isDestroyed());
    }

    boolean enterPip() {
        if (Build.VERSION.SDK_INT < 24 || !pipAllowed()) return false;
        try {
            preparePip();
            if (Build.VERSION.SDK_INT >= 26) {
                boolean entered = enterPictureInPictureMode(pipParams());
                if (!entered) {
                    pipPlayback.cancelEntry();
                    restorePipMediaPlayback(mediaTab);
                }
                return entered;
            }
            enterPictureInPictureMode();
            return true;
        } catch (Exception e) { pipPlayback.cancelEntry(); restorePipMediaPlayback(mediaTab); return false; }
    }

    /** Shape of the floating window (the video's own shape, within Android's limits) and its buttons. */
    android.app.PictureInPictureParams pipParams() {
        android.app.PictureInPictureParams.Builder b = new android.app.PictureInPictureParams.Builder();
        int w = mediaW, h = mediaH;
        if (mediaTab != cur || w <= 0 || h <= 0) { w = 16; h = 9; }
        double r = h > 0 ? (double) w / h : 16.0 / 9;
        if (r > 2.39) { w = 239; h = 100; } else if (r < 1 / 2.39) { w = 100; h = 239; }
        b.setAspectRatio(new android.util.Rational(w, h));
        java.util.ArrayList<android.app.RemoteAction> acts = new java.util.ArrayList<android.app.RemoteAction>();
        if (mediaTab != null && mediaTab == cur && mediaVideo) {
            acts.add(pipButton("ic_back10", "Back 10 seconds", "back", 51));
            acts.add(pipButton(mediaPlaying ? "ic_pause" : "ic_play", mediaPlaying ? "Pause" : "Play", mediaPlaying ? "pause" : "play", 52));
            if(adMasked) acts.add(pipButton("ic_restore", "Restore picture and sound", "restore", 54));
            else acts.add(pipButton("ic_fwd10", "Forward 10 seconds", "fwd", 53));
        }
        b.setActions(acts);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setAutoEnterEnabled(pipWanted());       // Home button or gesture: Android opens the floating window by itself
            b.setSeamlessResizeEnabled(true);
        }
        return b.build();
    }

    android.app.RemoteAction pipButton(String icon, String label, String cmd, int code) {
        Intent i = new Intent(PIP_ACTION).setPackage(getPackageName()).putExtra("cmd", cmd);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getBroadcast(this, code, i, fl);
        return new android.app.RemoteAction(android.graphics.drawable.Icon.createWithResource(this, Res.id(this, "drawable", icon)), label, label, pi);
    }

    void updatePipShortcut() {
        View shortcut = findViewById(id("b_pip"));
        if (shortcut == null || url == null) return;
        boolean visible = cur != null && !cur.home && cur == mediaTab && mediaVideo
                && !url.hasFocus() && customView == null && !inPip
                && Build.VERSION.SDK_INT >= 24 && getPackageManager().hasSystemFeature("android.software.picture_in_picture");
        shortcut.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    void updatePip() {
        updatePipShortcut();
        if (Build.VERSION.SDK_INT < 26) return;
        try { setPictureInPictureParams(pipParams()); } catch (Exception ignored) { }
    }

    void registerPipButtons() {
        if (Build.VERSION.SDK_INT < 26) return;
        pipRx = new android.content.BroadcastReceiver() {
            @Override public void onReceive(android.content.Context c, Intent i) {
                String cmd = i == null ? null : i.getStringExtra("cmd");
                if (cmd != null && inPip && pipTab != null && pipTab == mediaTab) {
                    if("restore".equals(cmd)) {
                        if(adMasked) pipTab.web.evaluateJavascript("window.__nbMedia&&__nbMedia.restoreVideo()",null);
                    } else if("play".equals(cmd)||"pause".equals(cmd)||"back".equals(cmd)||"fwd".equals(cmd)) mediaCmd(cmd);
                }
            }
        };
        android.content.IntentFilter f = new android.content.IntentFilter(PIP_ACTION);
        try {
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(pipRx, f, 4);     // 4 = RECEIVER_NOT_EXPORTED: only our own buttons
            else registerReceiver(pipRx, f);
        } catch (Exception ignored) { }
    }

    /** Maximum level: ad boxes named by the downloaded filter lists are hidden on this page. */
    void hideAds(WebView v, Tab t) {
        try { hideAds0(v, t); } catch (Throwable e) { problem("ad-box hiding", e); }
    }

    void hideAds0(WebView v, Tab t) {
        if (level < Shields.MAXIMUM || !protectedPage(t)) return;
        Filters f = Filters.cur;
        if (f.isEmpty() || f.pageAllowed(t.host.toLowerCase())) return;
        String js = f.hideScript(t.host.toLowerCase(), !lowRam || level >= Shields.EXTREME);
        if (js != null) try { v.evaluateJavascript(js, null); } catch (Exception ignored) { }
    }

    /** Downloads every block list that is missing (Maximum level), showing progress in the panel. */
    void getAllLists() { getAllLists(false); }

    /** reload = the level moved to or from Extreme / Extreme+, so the set of lists in use changes. */
    void getAllLists(final boolean reload) {
        new Thread(new Runnable() { public void run() {
            final int failed = Shields.downloadAll(BrowserActivity.this, false, new Shields.Progress() {
                public void at(final int done, final int total) {
                    ui(new Runnable() { public void run() {
                        if (panelReady) panel.evaluateJavascript("window.UI&&UI.maxProgress(" + done + "," + total + ")", null);
                    } });
                }
            });
            if (reload) try { Shields.reload(BrowserActivity.this); } catch (Throwable e) { problem("reloading block lists", e); }
            ui(new Runnable() { public void run() {
                if (panelReady) panel.evaluateJavascript("window.UI&&UI.maxDone(" + failed + ")", null);
                notifyPanel();
                // Never reload whatever page happens to be active when a batch finishes.
            } });
        } }).start();
    }

    boolean unmetered() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            return cm != null && !cm.isActiveNetworkMetered();
        } catch (Exception e) { return false; }
    }

    // ---------- Google sign-in ----------
    // Account sessions belong to the selected external browser or app.
    private android.app.AlertDialog accountDialog;
    private static final String[] BROWSER_NAMES={"Chrome","Brave","Firefox","Edge","Samsung Internet","Opera","Chrome Beta"};
    static final String[] BROWSERS={"com.android.chrome","com.brave.browser","org.mozilla.firefox","com.microsoft.emmx",
            "com.sec.android.app.sbrowser","com.opera.browser","com.chrome.beta"};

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

    void signInHelp(Tab tab,String login){
        if(tab!=cur || tab==null || isFinishing() || isDestroyed() || inPip)return;
        String destination=AccountRoute.destination(login,tab.url);
        if(destination==null){toast("Use a valid HTTPS Google sign-in link");return;}
        accountChooser(tab,destination);
    }

    void accountChooser(Tab tab,String destination){
        if(tab==null || tab!=cur || inPip || nativeOpen || isFinishing() || isDestroyed())return;
        if(accountDialog!=null && accountDialog.isShowing())return;
        boolean youtube=AccountRoute.youtube(destination)!=null;
        if(!youtube && !AccountRoute.google(destination))return;
        boolean library=AccountRoute.LIBRARY.equals(destination);
        String last=tab.priv?"":prefs().getString(youtube?"yt_account_app":"google_account_app","");
        java.util.ArrayList<String> labels=new java.util.ArrayList<>(),packages=new java.util.ArrayList<>();
        final Intent appHome=library?getPackageManager().getLaunchIntentForPackage(AccountRoute.YOUTUBE):null;
        for(int n=youtube?-1:0;n<BROWSERS.length;n++){
            if(n<0 && library && appHome==null)continue;
            String pkg=n<0?AccountRoute.YOUTUBE:BROWSERS[n];
            Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(destination)).setPackage(pkg);
            if(!(n<0 && library) && i.resolveActivity(getPackageManager())==null)continue;
            boolean recent=pkg.equals(last);
            int at=recent?0:packages.size();
            labels.add(at,(n<0?(library?"YouTube app · Tap You":"YouTube app"):BROWSER_NAMES[n])+(recent?" · Last used":""));
            packages.add(at,pkg);
        }
        String title=library?"Open YouTube Library":youtube?"Continue on YouTube":"Sign in to Google";
        if(packages.isEmpty()){
            new android.app.AlertDialog.Builder(this).setTitle(title)
                .setMessage(youtube?"Enable YouTube, Chrome or another supported browser on this phone, then try again.":"Enable Chrome or another supported browser on this phone, then try again.")
                .setPositiveButton("OK",null).show();
            return;
        }
        android.widget.LinearLayout list=new android.widget.LinearLayout(this);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad=(int)(20*getResources().getDisplayMetrics().density);
        list.setPadding(pad,0,pad,0);
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        scroll.addView(list);
        String note=tab.priv?"This opens outside private browsing. The selected app can save your activity.":
            "Choose where to sign in. Your account stays in that app. Nepal Browser stays signed out.";
        android.widget.TextView help=new android.widget.TextView(this);
        help.setText(note+"\nसाइन इन छानेको एपमै रहन्छ।");
        help.setTextSize(15);help.setPadding(0,pad/2,0,pad/2);
        list.addView(help);
        android.app.AlertDialog dlg=new android.app.AlertDialog.Builder(this).setTitle(title)
            .setView(scroll).setNegativeButton("Cancel",null).create();
        for(int n=0;n<packages.size();n++){
            final String pkg=packages.get(n);
            android.widget.Button choice=new android.widget.Button(this);
            choice.setAllCaps(false);
            choice.setText(labels.get(n));
            choice.setOnClickListener(v->{
                if(cur!=tab || inPip || isFinishing() || isDestroyed()){dlg.dismiss();return;}
                // YouTube can redirect Library web links to Chrome. Launch the app directly.
                Intent request=library && AccountRoute.YOUTUBE.equals(pkg) ? new Intent(appHome)
                    : new Intent(Intent.ACTION_VIEW,Uri.parse(destination)).setPackage(pkg);
                if(!AccountRoute.YOUTUBE.equals(pkg)){
                    Bundle extra=new Bundle();
                    extra.putBinder("android.support.customtabs.extra.SESSION",null);
                    request.putExtras(extra);
                    request.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR",0xffc8102e);
                }
                openingCast=true;updatePip();
                try{
                    startActivity(request);
                    dlg.dismiss();
                    if(!tab.priv)prefs().edit().putString(youtube?"yt_account_app":"google_account_app",pkg).apply();
                    if(mediaTab==tab && mediaPlaying)mediaCmd("pause");
                }catch(RuntimeException unavailable){
                    openingCast=false;updatePip();
                    toast("Could not open this app. Choose another.");
                }
            });
            list.addView(choice);
        }
        accountDialog=dlg;
        dlg.setOnDismissListener(d->{if(accountDialog==dlg)accountDialog=null;});
        dlg.show();
    }

    void openOutside(String u) {
        try {
            if (u.startsWith("intent:")) {
                String fallback = Intent.parseUri(u, Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url");
                if (NavigationPolicy.webDownload(fallback)) { go(fallback); return; }
                toast("No web link available");
                return;
            }
            Uri link = Uri.parse(u);
            if (!NavigationPolicy.external(link.getScheme())) {
                toast("Unsupported app link");
                return;
            }
            Intent i = new Intent(Intent.ACTION_VIEW, link);
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(i);
        } catch (Exception e) {
            toast("No app on this phone can open this link");
        }
    }

    // ================= bar =================

    void updateBar() {
        updatePipShortcut();
        if (cur == null) return;
        tabsBtn.setText(String.valueOf(tabs.size()));
        int bg = color(cur.priv ? "bar_private" : "bar");
        bar.setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        boolean night = (getResources().getConfiguration().uiMode & 0x30) == 0x20;
        if (Build.VERSION.SDK_INT >= 23 && customView == null && pageFullscreenTab == null && !inPip)
            getWindow().getDecorView().setSystemUiVisibility(!cur.priv && !night ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        url.setHint(cur.priv ? "Private tab · search or address" : "Search or type an address");
        url.setTextColor(color(cur.priv ? "ink_private" : "ink"));
        url.setHintTextColor(color(cur.priv ? "muted_private" : "muted"));
        int blocked = cur.blocked.get();
        count.setText(blocked > 0 ? (blocked > 99 ? "99+" : String.valueOf(blocked)) : "");
        count.setVisibility(blocked > 0 ? View.VISIBLE : View.GONE);
        if (!url.hasFocus()) showUrl();
    }

    void showUrl() {
        if (cur == null || cur.home) { setUrlText(""); return; }
        String u = cur.url;
        if (u.startsWith("https://")) u = u.substring(8);
        else if (u.startsWith("http://")) u = "⚠ " + u.substring(7);
        if (u.startsWith("www.")) u = u.substring(4);
        if (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        setUrlText(u);
    }

    void hideKeyboard() {
        url.clearFocus();
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(url.getWindowToken(), 0);
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ================= panel (new-tab page, menu, tabs, settings) =================

    void showPanel(String mode) {
        hideKeyboard();
        panelMode = mode;
        layoutPanel();
        panel.setVisibility(View.VISIBLE);
        updateDlFab();
        if (!panelReady) { pendingMode = mode; return; }
        panel.evaluateJavascript("window.UI&&UI.show(" + Store.q(mode) + ")", null);
    }

    /** The find bar is a strip at the bottom; everything else covers the page. */
    void secureWindow() {
        boolean secure = cur != null && cur.priv;
        if ("tabs".equals(panelMode)) for (Tab tab : tabs) if (tab.priv) secure = true;
        if (secure) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }

    void layoutPanel() {
        secureWindow();
        float d = getResources().getDisplayMetrics().density;
        boolean find = "find".equals(panelMode);
        panel.setLayoutParams(new FrameLayout.LayoutParams(-1, find ? (int) (64 * d) : -1, find ? Gravity.BOTTOM : Gravity.TOP));
    }

    void hidePanel() {
        if ("find".equals(panelMode) && cur != null) cur.web.clearMatches();
        if (cur != null && cur.home) { if (!"home".equals(panelMode)) showPanel("home"); return; }
        panelMode = "";
        secureWindow();
        panel.setVisibility(View.GONE);
        updateDlFab();
    }

    void notifyPanel() {
        if (panel.getVisibility() == View.VISIBLE && panelReady) panel.evaluateJavascript("window.UI&&UI.refresh()", null);
    }

    // ================= web page events =================

    static String base(String h) { return SiteDomains.base(h); }

    class Client extends WebViewClient {
        final Tab t;
        final java.util.concurrent.atomic.AtomicBoolean countPending = new java.util.concurrent.atomic.AtomicBoolean();
        final Runnable logRefresh=()->{
            if(!isDestroyed() && "shields".equals(panelMode)) notifyPanel();
        };
        final Runnable countUi = new Runnable() { public void run() {
            countPending.set(false);
            if (t == cur && !isDestroyed()) {
                updateBar();
                if("shields".equals(panelMode)) { content.removeCallbacks(logRefresh); content.postDelayed(logRefresh,350); }
            }
        } };
        Client(Tab t) { this.t = t; }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            try { return intercept(r); } catch (Throwable e) { return null; }   // a blocking mistake must never close the browser
        }

        WebResourceResponse intercept(WebResourceRequest r) {
            if (r.isForMainFrame()) return null;
            String h = r.getUrl().getHost();
            String page = t.host;
            if (h == null || page == null || !Shields.loaded) return null;
            if (level == 0 || t.paused() || !Shields.onFor(BrowserActivity.this, page)) return null;
            h = SiteDomains.canonical(h);
            page = SiteDomains.canonical(page);
            if (h.isEmpty() || page.isEmpty()) return null;
            int kind=level>=Shields.MAXIMUM?Filters.destination(r.getRequestHeaders()):0;
            int decision=Shields.decide(level,page,h,r.getUrl().toString(),kind);
            if(decision!=0 && page.equalsIgnoreCase(t.host)) t.record(h,decision);
            if (decision==2) t.trackerHits.incrementAndGet();
            boolean block=decision!=0;
            if (!block) return null;
            t.blocked.incrementAndGet();
            if (!t.priv) statBlocked.incrementAndGet();
            if (countPending.compareAndSet(false,true)) runOnUiThread(countUi);
            return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return handle(v, r.getUrl().toString(), r.isForMainFrame(), r.hasGesture());
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, String u) {
            return handle(v, u, true, false);
        }

        boolean handle(WebView v, String u, boolean main, boolean gesture) {
            String low = u.toLowerCase();
            if (main && googleSignIn(u)) { signInHelp(t, u); return true; }
            if (main && (low.startsWith("http://") || low.startsWith("https://"))) {
                boolean upgrade = false;
                if (low.startsWith("http://") && on("https_first", true)) {
                    Uri p = Uri.parse(u);
                    upgrade = p.getHost() != null && !isLocal(p.getHost());
                }
                String c = on("strip_tracking", true) ? Shields.clean(u) : u;
                boolean cleaned = !c.equals(u) && !c.equals(t.lastClean);   // the guard stops a site that keeps adding tags
                if (upgrade || cleaned) {
                    t.lastClean = c;
                    load(t, u);
                    return true;
                }
            }
            if (low.startsWith("http:") || low.startsWith("https:") || low.startsWith("about:") || low.startsWith("data:")
                    || low.startsWith("blob:") || low.startsWith("javascript:")) return false;
            if (NavigationPolicy.userNavigation(main, gesture, t == cur && v == t.web && !t.home)) openOutside(u);
            return true;
        }

        @Override
        public void onPageStarted(WebView v, String u, Bitmap icon) {
            if (t.home || v != t.web || !tabs.contains(t) || exiting) return;
            if (googleSignIn(u)) { v.stopLoading(); signInHelp(t, u); if (v.canGoBack()) v.goBack(); return; }
            if (t.fileAccess && offlineArchive(u) == null) { t.fileAccess = false; v.getSettings().setAllowFileAccess(false); }   // saved page left: no file access
            detachPlayer(t);
            String h = Uri.parse(u).getHost();
            t.resetReport();
            if(h==null || !h.equals(t.pausedHost)) t.pausedHost=null;
            t.host = h;
            pageZoom(v,h,false);
            t.url = u;
            t.mainError = false;
            if (t == cur && !inPip) { updateBar(); if (pageFullscreenTab == null) progress.setVisibility(View.VISIBLE); }
        }

        @Override
        public void onPageCommitVisible(WebView v, String u) {
            if (v==t.web && !t.home && u.startsWith("http")) { hideAds(v, t); injectMedia(t,v); pageZoom(v,t.host,true); }
        }

        @Override
        public void onPageFinished(WebView v, String u) {
            if (t.home || t.web != v || !tabs.contains(t) || exiting) return;
            if (u.startsWith("http")) { injectMedia(t,v); pageZoom(v,t.host,true); }
            if (t.errorPage) { t.errorPage = false; if (t == cur) { updateBar(); progress.setVisibility(View.GONE); } return; }
            if (!t.mainError) extensions.apply(t, u);
            t.canBack = v.canGoBack();
            t.canFwd = v.canGoForward();
            if (!t.mainError) t.upgradedFrom = null;
            if (u.startsWith("http")) {
                t.url = u;
                if (!t.priv && !t.mainError) scheduleCheckpoint();
                String title = v.getTitle();
                if (title != null) t.title = title;
                if (!t.priv && on("save_history", true) && !t.errorPage) {
                    final String hu = u, ht = t.title;
                    final long generation = Store.historyGeneration();
                    io.execute(() -> Store.addHistory(BrowserActivity.this, generation, hu, ht));
                }
                if (protectedPage(t)) {
                    String css = (level >= 2 || on("cosmetic", false) ? Shields.CSS : "") + (level >= 2 ? Shields.COOKIE_CSS : "");
                    if (css.length() > 0) v.evaluateJavascript("(function(){try{var s=document.createElement('style');s.textContent=" + Store.q(css)
                            + ";(document.head||document.documentElement).appendChild(s);}catch(e){}})()", null);
                    hideAds(v, t);
                    if (level >= 2) {
                        final WebView w = v;
                        progress.postDelayed(new Runnable() { public void run() { try { w.evaluateJavascript(Shields.COOKIE_JS, null); } catch (Exception ignored) { } } }, 1200);
                    }
                }
            }
            if (t == cur) { updateBar(); progress.setVisibility(View.GONE); }
        }

        @Override
        public void doUpdateVisitedHistory(WebView v, String u, boolean reload) {
            t.canBack = v.canGoBack();
            t.canFwd = v.canGoForward();
            if (!t.home && t.web == v && u.startsWith("http")) { t.url = u; if (t == cur && !url.hasFocus()) showUrl(); injectMedia(t,v); }
        }

        @Override
        public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
            engineGone(v, d, t);
            return true;                     // do not close the app
        }

        @Override
        public void onSafeBrowsingHit(WebView view, WebResourceRequest request, int threat,
                android.webkit.SafeBrowsingResponse response) {
            response.backToSafety(false);
            if (t == cur && t.web == view && request.isForMainFrame())
                toast("WebView blocked a dangerous page");
        }

        void fallBack() {
            if (t.upgradedFrom == null) return;
            String back = t.upgradedFrom;
            t.upgradedFrom = null;
            if (t != cur || t.home || isFinishing() || isDestroyed()) {
                showError(t,back,-6);
                return;
            }
            final WebView owner = t.web;
            String secure = "https://" + back.substring(7);
            t.url = secure;
            showError(t,secure,-6);
            new android.app.AlertDialog.Builder(BrowserActivity.this)
                .setTitle("HTTPS unavailable")
                .setMessage("An unencrypted connection to " + Uri.parse(back).getHost() + " could expose your data.")
                .setNegativeButton("Stay safe", null)
                .setPositiveButton("Open HTTP", (dialog,which) -> {
                    if (cur == t && tabs.contains(t) && !t.home && owner == t.web && secure.equals(t.url)) {
                        t.url = back;
                        t.web.loadUrl(back,headers());
                    }
                }).show();
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
            if (!r.isForMainFrame()) return;
            t.mainError = true;
            String failed = r.getUrl().toString();
            if (NavigationPolicy.allowFallback(t.upgradedFrom, failed, e.getErrorCode())) fallBack();
            else { t.upgradedFrom = null; showError(t, failed, e.getErrorCode()); }
        }

        @Override
        public void onReceivedError(WebView v, int code, String desc, String failing) {
            if (Build.VERSION.SDK_INT < 23 && failing != null && failing.equals(t.url)) {
                t.mainError = true;
                if (NavigationPolicy.allowFallback(t.upgradedFrom, failing, code)) fallBack();
                else { t.upgradedFrom = null; showError(t, failing, code); }
            }
        }

        @Override
        public void onReceivedSslError(WebView v, SslErrorHandler h, SslError e) {
            h.cancel();
            t.upgradedFrom = null;
            if (e != null && t.url.equals(e.getUrl())) t.mainError = true;
            if (t == cur) toast("A resource was blocked because its certificate is invalid");
        }
    }

    class Chrome extends WebChromeClient {
        final Tab t;
        Chrome(Tab t) { this.t = t; }

        @Override
        public void onProgressChanged(WebView v, int p) {
            if (t != cur) return;
            progress.setProgress(p);
            progress.setVisibility(!inPip && p < 100 ? View.VISIBLE : View.GONE);
        }

        @Override
        public void onReceivedTitle(WebView v, String title) { t.title = title; }

        @Override
        public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message msg) {
            if ((on("block_popups", true) && !gesture) || (protectedPage(t) && on("strict_windows",false))) {
                if (!t.priv) statPopups++;
                toast("Pop-up blocked");
                return false;
            }
            Tab n = newTab(null, t.priv, true);
            if (n == null) return false;
            n.home = false;
            select(n);
            WebView.WebViewTransport tr = (WebView.WebViewTransport) msg.obj;
            tr.setWebView(n.web);
            msg.sendToTarget();
            return true;
        }

        @Override
        public void onCloseWindow(WebView w) {
            for (Tab x : new ArrayList<Tab>(tabs)) if (x.web == w) closeTab(x);
        }

        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (t != cur || t.home || fileCb != null) return false;
            fileOwner = t;
            fileCb = cb;
            updatePip();
            fileRequest = fileRequest >= 65534 ? 100 : fileRequest + 1;
            try { startActivityForResult(p.createIntent(), fileRequest); }
            catch (Exception e) { fileOwner = null; fileCb = null; updatePip(); return false; }
            return true;
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback cb) {
            if (customView != null || t != cur || t.home) { cb.onCustomViewHidden(); return; }
            exitPageFullscreen();
            fullscreenGeneration++;
            previousAccessibility = main.getImportantForAccessibility();
            previousOrientation = getRequestedOrientation();
            siteFullscreen = on("site_fullscreen",false);
            customView = view;
            customCb = cb;
            fullTab = t;
            if (siteFullscreen) {
                full.addView(view, new FrameLayout.LayoutParams(-1,-1));
            } else try {
                fitFrame = new TouchFrame(BrowserActivity.this);
                fitFrame.addView(view, new FrameLayout.LayoutParams(-1, -1));
                fitFrame.addView(makeGestureTip());
                toolsOverlay = makeFitButton();
                fitFrame.addView(toolsOverlay);
                full.addView(fitFrame, new FrameLayout.LayoutParams(-1, -1));
                showFitButton();
            } catch (Throwable e) {
                problem("video size button", e);
                if (view.getParent() == fitFrame && fitFrame != null) fitFrame.removeView(view);
                if (fitFrame != null) full.removeView(fitFrame);
                fitFrame = null;
                toolsOverlay = null;
                fullBar = null;
                fitBtn = speedBtn = dlFullBtn = gestureTip = null;
                siteFullscreen = true;
                full.addView(view, new FrameLayout.LayoutParams(-1,-1));
            }
            // Keep WebView laid out behind the opaque full-screen layer.
            main.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            full.setClickable(true);
            full.setVisibility(View.VISIBLE);
            view.requestFocus();
            if (siteFullscreen) resetSize(t);
            else applyFitSoon(t);
            // A wide video turns to landscape by itself (as Chrome and Samsung Internet do); a tall one (Shorts, Reels) stays upright
            if (!inPip && on("auto_rotate", true) && t == mediaTab && mediaW > mediaH && mediaH > 0) {
                try { setRequestedOrientation(6); } catch (Throwable ignored) { }       // SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            updateDlFab();

            applyImmersiveBars(true);
            updatePip();
        }

        @Override
        public void onHideCustomView() { if (fullTab == t) exitFullscreen(); }
    }

    private void applyImmersiveBars(boolean enabled) {
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int bars = android.view.WindowInsets.Type.systemBars();
                if (enabled) {
                    controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    controller.hide(bars);
                } else controller.show(bars);
                return;
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(enabled ? View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }

    private void enterPageFullscreen() {
        if (cur == null || cur.home || inPip || customView != null) return;
        hidePanel();
        pageFullscreenTab = cur;
        bar.setVisibility(View.GONE);
        progress.setVisibility(View.GONE);
        applyImmersiveBars(true);
        toast("Page full screen · Press Back to exit");
    }

    private void exitPageFullscreen() {
        if (pageFullscreenTab == null) return;
        pageFullscreenTab = null;
        if (inPip || customView != null) return;
        bar.setVisibility(View.VISIBLE);
        applyImmersiveBars(false);
        updateBar();
    }

    void exitFullscreen() {
        if (customView == null) return;
        fullscreenGeneration++;
        if (fullBar != null) fullBar.removeCallbacks(hideFit);
        toolsOverlay = null;
        siteFullscreen = false;
        customView.setScaleX(1f);
        customView.setScaleY(1f);
        if (fitFrame != null) { fitFrame.removeView(customView); full.removeView(fitFrame); fitFrame = null; fitBtn = null; fullBar = null; speedBtn = null; dlFullBtn = null; gestureTip = null; }
        else full.removeView(customView);
        if (!inPip) try { setRequestedOrientation(previousOrientation); } catch (Throwable ignored) { }
        resetBrightness();
        content.removeCallbacks(drawZoom);
        zoomQueued = false;
        if ("custom".equals(videoFit)) {
            videoFit = prefs().getString("video_fit","fit");
            videoZoom = VideoSize.factor(videoFit);
        }
        if (fullTab != null) resetSize(fullTab);
        fullTab = null;
        full.setVisibility(View.GONE);
        main.setImportantForAccessibility(previousAccessibility);
        applyImmersiveBars(false);
        customView = null;
        WebChromeClient.CustomViewCallback ending = customCb;
        customCb = null;
        if (ending != null) try { ending.onCustomViewHidden(); }
        catch (RuntimeException error) { problem("fullscreen exit",error); }
        refreshPipLayout();
        updateBar();
        updatePip();
        updateScreenOn();
        updateDlFab();
    }

    // ================= saving a video (direct video files only) =================

    static boolean noDownloadSite(String host) {
        if (host == null) return true;
        String h = host.toLowerCase();
        for (String d : NO_DOWNLOAD) if (h.equals(d) || h.endsWith("." + d)) return true;
        return false;
    }

    /** True when the video on this tab's page is a plain video file that can be saved (not a stream, not a site that forbids it). */
    boolean canSaveVideo(Tab t) {
        return t != null && t == mediaTab && mediaDownloadable && !t.priv && !noDownloadSite(t.host) && on("dl_button", true);
    }

    /** Round download button over the page (bottom right), like Aloha and Opera show over a video. */
    void updateDlFab() {
        try {
            boolean show = cur != null && !cur.home && canSaveVideo(cur) && customView == null && !inPip;
            if (show && dlFab == null) {
                float d = getResources().getDisplayMetrics().density;
                dlFab = new android.widget.TextView(this);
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
                dlFab.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { saveVideo(cur); } });
                content.addView(dlFab);
            }
            if (dlFab != null) {
                dlFab.setVisibility(show && panel.getVisibility() != View.VISIBLE ? View.VISIBLE : View.GONE);
                if (show) dlFab.bringToFront();
            }
        } catch (Throwable e) { problem("download button", e); }
    }

    /** Asks the page for the video file's address, then saves it with Android's download manager (after you confirm). */
    void saveVideo(final Tab t) {
        if (t == null) return;
        final String page = t.url;
        if (t.priv) { toast("Videos are not saved from private tabs"); return; }
        if (noDownloadSite(t.host)) { toast("This site does not allow saving its videos. Use the site's own app if it offers downloads."); return; }
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.src?__nbMedia.src():''", new ValueCallback<String>() {
            public void onReceiveValue(String v) {
                final String u = Extras.unjson(v);
                if (t != cur || !canSaveVideo(t) || !page.equals(t.url) || !MediaPolicy.videoUrl(u)
                        || noDownloadSite(Uri.parse(u).getHost())) {
                    toast("No supported direct video file on this page");
                    return;
                }
                String name = URLUtil.guessFileName(u, null, null);
                try {
                    new android.app.AlertDialog.Builder(BrowserActivity.this)
                            .setTitle("Download video? · भिडियो डाउनलोड")
                            .setMessage(name + "\n\nSaved in Downloads. Please save only videos you have the right to keep (for example your own, "
                                    + "free or Creative Commons videos). · आफूलाई अधिकार भएका भिडियो मात्र राख्नुहोस्।")
                            .setPositiveButton("Download", new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    if (cur == t && canSaveVideo(t) && page.equals(t.url))
                                        download(u, t.web.getSettings().getUserAgentString(), null, null, page);
                                }
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                } catch (Exception e) { problem("download video", e); }
            }
        });
    }

    /** 1x → 1.25x → 1.5x → 2x → 0.5x → 0.75x → 1x */
    void cycleSpeed() {
        int i = 0;
        for (int k = 0; k < SPEEDS.length; k++) if (Math.abs(SPEEDS[k] - speed) < 0.01f) i = k;
        final float requested = SPEEDS[(i + 1) % SPEEDS.length];
        final Tab t = fullTab != null ? fullTab : cur;
        if (t == null || t != mediaTab) { toast("Speed control unavailable for this player"); return; }
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.rate(" + requested + ")", result -> {
            if (t != mediaTab || t != cur) return;
            if (!MediaPolicy.confirmed(result, requested)) {
                toast("This player did not confirm the speed");
                return;
            }
            speed = requested;
            if (speedBtn != null) speedBtn.setText(speedName());
            toast("Speed " + speedName());
            showFitButton();
        });
    }

    String speedName() {
        String s = speed == (int) speed ? String.valueOf((int) speed) : String.valueOf(speed);
        return s + "×";
    }

    // ================= video size: fit, crop, stretch, zoom =================

    /** Full-screen frame that shows the video-size button when you touch the video (the touch still reaches the video). */
    /**
     * Full-screen frame. A touch shows the buttons (the touch still reaches the video). A slow up/down swipe on the
     * left side sets the brightness, on the right side the volume (as Samsung Internet, Aloha and video players do).
     */
    static class TouchFrame extends FrameLayout {
        float x0, y0, start;
        int mode = 0;                   // 0 not yet decided, 1 brightness, 2 volume, -1 left to the page
        boolean pinching;
        final android.view.ScaleGestureDetector detector;
        TouchFrame(android.content.Context c) {
            super(c);
            detector = new android.view.ScaleGestureDetector(c, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(android.view.ScaleGestureDetector detector) {
                    BrowserActivity b = (BrowserActivity)getContext();
                    if (pinching && !b.inPip && b.fitFrame == TouchFrame.this)
                        b.pinchVideo(detector.getScaleFactor());
                    return true;
                }
            });
            detector.setQuickScaleEnabled(false);
        }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
            try { BrowserActivity b = inst; if (b != null) b.showFitButton(); } catch (Throwable ignored) { }
            BrowserActivity owner = (BrowserActivity)getContext();
            int action = e.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) pinching = false;
            if (!pinching && e.getPointerCount() >= 2 && !owner.inPip && owner.on("pinch_video",true)) {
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
                    if (action == android.view.MotionEvent.ACTION_UP && Math.abs(owner.videoZoom-1f) < .04f
                            && "custom".equals(owner.videoFit)) owner.setFit("fit");
                    owner.hideGestureTip();
                }
                return true;
            }
            return super.dispatchTouchEvent(e);
        }
        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            try {
                BrowserActivity b = inst;
                if (b == null || b.inPip || !b.on("gestures", true)) return false;
                int a = e.getActionMasked();
                if (a == 0) {                                       // finger down
                    x0 = e.getX(); y0 = e.getY(); mode = 0;
                    int w = getWidth(), h = getHeight();
                    boolean side = x0 < w * 0.3f || x0 > w * 0.7f;
                    boolean middle = y0 > h * 0.12f && y0 < h * 0.88f;   // not the screen edges (Android's own swipes)
                    if (!side || !middle) mode = -1;
                    return false;
                }
                if (a == 2 && mode == 0) {                          // finger moving: a clear up/down swipe?
                    float dx = Math.abs(e.getX() - x0), dy = Math.abs(e.getY() - y0);
                    float slop = 28 * getResources().getDisplayMetrics().density;
                    if (dx > slop && dx > dy) { mode = -1; return false; }
                    if (dy > slop && dy > dx * 2) {
                        mode = x0 < getWidth() / 2f ? 1 : 2;
                        y0 = e.getY();
                        start = mode == 1 ? b.brightness() : b.volume();
                        return true;                                // from now on the swipe is ours; the page gets "cancel"
                    }
                }
            } catch (Throwable ignored) { }
            return false;
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            try {
                BrowserActivity b = inst;
                if (b == null || mode <= 0) return false;
                int a = e.getActionMasked();
                if (a == 2) {
                    float change = (y0 - e.getY()) / (getHeight() * 0.7f);   // a swipe over 70% of the screen = 0 to 100%
                    float v = Math.max(0f, Math.min(1f, start + change));
                    if (mode == 1) b.setBrightness(v); else b.setVolume(v);
                } else if (a == 1 || a == 3) { mode = 0; b.hideGestureTip(); }
                return true;
            } catch (Throwable ignored) { return false; }
        }
    }

    float brightness() {
        try {
            float v = getWindow().getAttributes().screenBrightness;
            if (v >= 0) return v;
            return android.provider.Settings.System.getInt(getContentResolver(), "screen_brightness", 128) / 255f;
        } catch (Throwable e) { return 0.5f; }
    }

    void setBrightness(float v) {
        try {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.02f, v);
            getWindow().setAttributes(lp);
            gestureTip("☀ Brightness " + Math.round(v * 100) + "%");
        } catch (Throwable e) { problem("brightness", e); }
    }

    /** Back to the phone's own brightness after full screen. */
    void resetBrightness() {
        try {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            if (lp.screenBrightness < 0) return;
            lp.screenBrightness = -1f;
            getWindow().setAttributes(lp);
        } catch (Throwable ignored) { }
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
            if (n != am.getStreamVolume(3)) am.setStreamVolume(3, n, 0);       // 3 = music and video
            gestureTip("🔊 Volume " + n + " / " + max);
        } catch (Throwable e) { problem("volume", e); }
    }

    void gestureTip(String text) {
        if (gestureTip == null) return;
        gestureTip.setText(text);
        gestureTip.setVisibility(View.VISIBLE);
    }

    void hideGestureTip() { if (gestureTip != null) gestureTip.postDelayed(new Runnable() { public void run() { if (gestureTip != null) gestureTip.setVisibility(View.GONE); } }, 600); }

    android.widget.TextView pill(String text, String desc, View.OnClickListener click) {
        float d = getResources().getDisplayMetrics().density;
        android.widget.TextView b = new android.widget.TextView(this);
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
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = (int) (8 * d);
        b.setLayoutParams(lp);
        return b;
    }

    /** The buttons over a full-screen video: speed, download (when the video can be saved) and size. */
    private void openWebTimeline() {
        final Tab tab=fullTab;
        if(tab==null || tab!=cur || tab!=mediaTab || customView==null || siteFullscreen || inPip)return;
        final String url=tab.url;
        final View frame=customView;
        WebTimeline.open(this, (operation,token,value,reply)->{
            if(tab!=fullTab || tab!=cur || customView!=frame || inPip || !url.equals(tab.url)){
                reply.accept("");return;
            }
            tab.web.evaluateJavascript("window.__nbMedia ? __nbMedia.webSeek("+
                operation+","+token+","+value+") : ''", raw->reply.accept(Extras.unjson(raw)));
        });
    }

    View makeFitButton() {
        float d = getResources().getDisplayMetrics().density;
        fullBar = new android.widget.LinearLayout(this);
        fullBar.setOrientation(0);
        speedBtn = pill(speedName(), "Playback speed", new View.OnClickListener() { public void onClick(View v) { cycleSpeed(); } });
        fullBar.addView(speedBtn);
        fullBar.addView(pill("Timeline","Open video timeline",v->openWebTimeline()));
        if (Build.VERSION.SDK_INT >= 24 && getPackageManager().hasSystemFeature("android.software.picture_in_picture")) {
            fullBar.addView(pill("PiP", "Play in picture-in-picture", new View.OnClickListener() {
                public void onClick(View v) { doAction("pip"); }
            }));
        }
        if (on("cast_controls",false) && cur != null && !cur.priv)
            fullBar.addView(pill("Cast", "Screen casting controls", v -> doAction("cast")));
        if(cur!=null && !cur.priv && cur.host!=null && !noDownloadSite(cur.host))
            fullBar.addView(pill("Player","Play direct video in native player",v->doAction("playhere")));
        dlFullBtn = pill("⬇ Save", "Download video", new View.OnClickListener() { public void onClick(View v) { saveVideo(fullTab); } });
        dlFullBtn.setVisibility(canSaveVideo(fullTab) ? View.VISIBLE : View.GONE);
        fullBar.addView(dlFullBtn);
        if(cur!=null && cur.host!=null && videoToolsHost(cur.host))
            fullBar.addView(pill("Restore","Restore video and previous sound",v->doAction("restorevideo")));
        fitBtn = pill("⤢ " + fitName(), "Video size", new View.OnClickListener() { public void onClick(View v) { cycleFit(); } });
        fitBtn.setOnLongClickListener(v -> { setFit("fit"); return true; });
        fullBar.addView(fitBtn);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = (int) (64 * d);
        lp.leftMargin = lp.rightMargin = (int) (12 * d);
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.setLayoutParams(lp);
        scroll.addView(fullBar);
        return scroll;
    }

    View makeGestureTip() {
        float d = getResources().getDisplayMetrics().density;
        gestureTip = new android.widget.TextView(this);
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
        return gestureTip;
    }

    final Runnable hideFit = new Runnable() { public void run() { if (toolsOverlay != null) toolsOverlay.setVisibility(View.GONE); } };

    void showFitButton() {
        if (fullBar == null || toolsOverlay == null || inPip) return;
        toolsOverlay.setVisibility(View.VISIBLE);
        fullBar.removeCallbacks(hideFit);
        fullBar.postDelayed(hideFit, 2200);
    }

    int fitIndex() { for (int i = 0; i < FIT.length; i++) if (FIT[i].equals(videoFit)) return i; return 0; }
    float videoZoom = 1f;
    String fitName() { return "custom".equals(videoFit) ? Math.round(videoZoom*100)+"%" : FIT_NAME[fitIndex()]; }

    boolean zoomQueued;
    final Runnable drawZoom = () -> {
        zoomQueued = false;
        if (fullTab != null && !inPip) applyFit(fullTab);
    };
    void pinchVideo(float factor) {
        if (!VideoSize.validStep(factor) || siteFullscreen) return;
        videoZoom = VideoSize.limit(videoZoom * factor);
        videoFit = "custom";
        gestureTip(fitName());
        if (fitBtn != null) fitBtn.setText("⤢ " + fitName());
        if (!zoomQueued) {
            zoomQueued = true;
            content.postOnAnimation(drawZoom);
        }
    }

    /** The size the video is shown at, on the page that has it. */
    void resetSize(Tab t) {
        if (t == null || t.web == null || !tabs.contains(t) || t.home) return;
        try { t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.resetSize()",null); }
        catch (RuntimeException ignored) { /* The renderer may already have closed. */ }
    }

    void applyFit(Tab t) {
        if (siteFullscreen || (fullTab != null && fullTab != t)) return;
        if (t == null || t.web == null || !tabs.contains(t) || t.home) return;
        final View surface = t == fullTab ? customView : null;
        final int generation = fullscreenGeneration;
        final float factor = videoZoom;
        final String requestedFit = videoFit;
        try {
            t.web.evaluateJavascript("(function(){var m=window.__nbMedia;if(!m)return false;m.fit("
                    + Store.q(videoFit) + "," + factor + "," + (surface != null)
                    + ");var v=m.best();return !!(v&&v.videoWidth&&("
                    + factor + "===1||(window.CSS&&CSS.supports('scale','1'))))})()", result -> {
                if (generation != fullscreenGeneration || surface == null || surface != customView || t != fullTab || inPip || factor != videoZoom || !requestedFit.equals(videoFit)) return;
                // Embedded players may expose only an Android custom view. Never scale both layers.
                float nativeScale = "true".equals(result) ? 1f : factor;
                surface.setScaleX(nativeScale);
                surface.setScaleY(nativeScale);
            });
        } catch (RuntimeException ignored) { }
    }

    /** Pages change the video's place when it goes full screen, so wait a moment (and once more) before sizing it. */
    void applyFitSoon(final Tab t) {
        if (t == null || t != fullTab || siteFullscreen || inPip) return;
        final int generation = fullscreenGeneration;
        final String document = t.mediaId;
        Runnable resize = () -> {
            if (generation == fullscreenGeneration && fullTab == t && t.web != null &&
                    document.equals(t.mediaId) && !inPip && !isDestroyed()) applyFit(t);
        };
        content.postOnAnimation(resize);
        content.postDelayed(resize,350);
    }

    void setFit(String mode) {
        boolean ok = false;
        for (String f : FIT) if (f.equals(mode)) ok = true;
        videoFit = ok ? mode : "fit";
        videoZoom = VideoSize.factor(videoFit);
        prefs().edit().putString("video_fit", videoFit).apply();
        Tab t = fullTab != null ? fullTab : cur;
        applyFit(t);
        if (fitBtn != null) { fitBtn.setText("⤢ " + fitName()); showFitButton(); }
        updateDlFab();
    }

    /** Fit → Crop → Stretch → Zoom 125% → Zoom 150% → Fit */
    void cycleFit() {
        setFit("custom".equals(videoFit) ? "fit" : FIT[(fitIndex() + 1) % FIT.length]);
        if (fullTab == null) toast(FIT_TIP[fitIndex()]);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (fullTab != null) applyFitSoon(fullTab);
        if (inPip) {
            pipPlayback.transition(android.os.SystemClock.elapsedRealtime());
            refreshPipLayout();
            startProbes();
            if (!mediaPlaying && missingPlayer == null) recoverPipPlayback(pipTab);
        } else updateBar();
    }

    // ================= quick response helpers =================

    void setUrlText(String s) { settingText = true; url.setText(s); settingText = false; }

    /** Address-bar suggestions, shown in the panel above the keyboard. */
    void suggest(String q) {
        if (cur != null && cur.priv) return;
        if (q.length() == 0) {
            if (cur != null && cur.home) showPanel("home");
            else if ("suggest".equals(panelMode)) { panelMode = ""; panel.setVisibility(View.GONE); }
            return;
        }
        panelMode = "suggest";
        layoutPanel();
        panel.setVisibility(View.VISIBLE);
        if (panelReady) panel.evaluateJavascript("window.UI&&UI.suggest(" + Store.q(q) + ")", null);
    }

    /** Today's Nepali date for the new-tab page, worked out once a day on a background thread. */
    final Runnable refreshDate = new Runnable() {
        public void run() {
            content.removeCallbacks(this);
            if (isDestroyed() || isFinishing()) return;
            io.execute(() -> {
                int previous = todayIndex;
                today();
                if (todayIndex != previous) ui(() -> { if (!isDestroyed() && panel != null && "home".equals(panelMode)) notifyPanel(); });
            });
            content.postDelayed(this, Math.min(60000L, Math.max(1000L, Patro.msToMidnight(BrowserActivity.this))));
        }
    };

    synchronized String today() {
        try {
            Patro p = Patro.get(this);
            int n = p.today(this);
            if (n == todayIndex) return todayText;
            String s = "";
            if (p.inRange(n)) {
                s = Patro.WEEK_NE[p.weekday(n)] + ", " + p.bsText(n) + " · " + p.tithi(n);
                String ev = p.event(n, true);
                if (ev != null) s += " · " + ev;
            }
            todayText = s;
            todayIndex = n;
            return s;
        } catch (Exception e) { return ""; }
    }

    /** A friendly page instead of the engine's grey error page. */
    void showError(Tab t, String failed, int code) {
        boolean noNet = code == -2 || code == -6 || code == -7 || code == -8;   // host lookup, connect, I/O, timeout
        boolean mem = code == -100;                                            // our own: the page's engine was closed twice
        if (!noNet && !mem && code != -11 && code != -12) return;              // other errors: keep the engine's own message
        String title = mem ? "This page needs more memory" : noNet ? "Can't reach this page" : "This page could not be opened safely";
        String why = mem ? "Your phone closed this page twice to free memory. Close some tabs (or other apps), then try again."
                : noNet ? "Check that Wi-Fi or mobile data is on, then try again. If the site's name is spelled wrong, fix it in the address bar."
                : "The site's secure connection failed.";
        String host = Shields.site(Uri.parse(failed).getHost());
        String html = "<!doctype html><html><head><meta name=viewport content='width=device-width,initial-scale=1'><style>"
                + ":root{color-scheme:light dark}body{margin:0;font:16px/1.55 system-ui,sans-serif;background:#f3f4f8;color:#141824;display:flex;min-height:100vh;align-items:center;justify-content:center;text-align:center}"
                + "@media(prefers-color-scheme:dark){body{background:#0f1218;color:#f1f3f8}}div{padding:28px;max-width:420px}"
                + "h1{font-size:1.35rem;margin:10px 0 6px}p{opacity:.8;margin:0 0 6px}a{display:inline-block;margin-top:16px;padding:12px 22px;border-radius:999px;background:#c8102e;color:#fff;text-decoration:none;font-weight:700}"
                + ".i{font-size:44px}.h{font-size:.85rem;opacity:.6;word-break:break-all}</style></head><body><div><div class=i>" + (mem ? "⚠️" : noNet ? "📶" : "🔒") + "</div>"
                + "<h1>" + title + "</h1><p>" + why + "</p><p class=h>" + host.replaceAll("[^a-z0-9.-]", "") + "</p><p class=h lang=ne>इन्टरनेट जाँच गरेर फेरि प्रयास गर्नुहोस्।</p>"
                + "<a href=\"" + failed.replace("\"", "%22").replace("<", "%3C") + "\">Try again</a></div></body></html>";
        t.errorPage = true;
        t.web.loadDataWithBaseURL(failed, html, "text/html", "utf-8", failed);
    }

    /** Long-press on a link or picture: open in a new tab, copy, share or download. */
    boolean longPress(final Tab t) {
        WebView.HitTestResult r = t.web.getHitTestResult();
        if (r == null) return false;
        int type = r.getType();
        final String extra = r.getExtra();
        if (extra == null || !(extra.startsWith("http") || extra.startsWith("data:image"))) return false;
        if (type == WebView.HitTestResult.SRC_ANCHOR_TYPE) { showCtx(extra, null); return true; }
        if (type == WebView.HitTestResult.IMAGE_TYPE) { showCtx(null, extra); return true; }
        if (type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
            Message m = new Handler(Looper.getMainLooper()) {
                @Override public void handleMessage(Message msg) {
                    String href = msg.getData() == null ? null : msg.getData().getString("url");
                    showCtx(href != null && href.startsWith("http") ? href : null, extra);
                }
            }.obtainMessage();
            t.web.requestFocusNodeHref(m);
            return true;
        }
        return false;
    }

    void showCtx(String link, String image) {
        ctxOwner = cur;
        ctxLink = link;
        ctxImage = image;
        panelMode = "ctx";
        layoutPanel();
        panel.setVisibility(View.VISIBLE);
        if (panelReady) panel.evaluateJavascript("window.UI&&UI.ctx(" + Store.q(link == null ? "" : link) + "," + Store.q(image == null ? "" : image) + ")", null);
    }

    void ctxDo(String what, String u) {
        if (u == null || u.length() == 0) return;
        hidePanel();
        if ("newtab".equals(what)) { newTab(u, false, false); toast("Opened in a new tab"); }
        else if ("privtab".equals(what)) { if (newTab(u, true, false) != null) toast("Opened in a private tab"); }
        else if ("open".equals(what)) { go(u); }
        else if ("copy".equals(what)) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("link", u));
            if (Build.VERSION.SDK_INT < 33) toast("Copied");
        }
        else if ("share".equals(what)) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, u);
            try { startActivity(Intent.createChooser(i, "Share")); } catch (Exception ignored) { }
        }
        else if ("download".equals(what)) ordinaryDownload(ctxOwner,u,null,null,null);
    }

    /** Leaving the app (Home button or gesture) while a video plays: keep watching in a small floating window.
     *  Android 12 and newer do this by themselves (auto-enter, set in updatePip); older versions need this call. */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (pipWanted()) {
            preparePip();
            if (Build.VERSION.SDK_INT < 31) enterPip();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean pip) {
        super.onPictureInPictureModeChanged(pip);
        downloadBanner.refresh();
        if (pip == inPip) { refreshPipLayout(); return; }
        inPip = pip;
        stopProbes();
        cancelRecovery();
        content.removeCallbacks(pipLayout);
        if (pip) {
            pageFullscreenTab = null;
            closeGeneration++;
            pipTab = customView != null ? fullTab : cur;
            if (pipTab == mediaTab && mediaVideo) allowPipMediaPlayback(pipTab);
            leftPipAt = 0;
            if (customView != null) { customView.setScaleX(1f); customView.setScaleY(1f); }
            if (toolsOverlay != null) toolsOverlay.setVisibility(View.GONE);
            if (gestureTip != null) gestureTip.setVisibility(View.GONE);
            hidePanel();
            if (dlFab != null) dlFab.setVisibility(View.GONE);
            bar.setVisibility(View.GONE);
            progress.setVisibility(View.GONE);
            if (pipTab != null && pipTab == mediaTab && mediaVideo) {
                youtubeTools(pipTab);
                pipPlayback.enter(pipTab, mediaPlaying, android.os.SystemClock.elapsedRealtime());
                keep(pipTab, pipPlayback.wants(pipTab));
                pipTab.web.onResume();
                setBackgroundPlayback(pipTab.web, true);
                // Force one fresh media report even if the pause event was lost during resize.
                pipTab.web.evaluateJavascript("window.__nbMedia&&__nbMedia.enterPip()", null);
                refreshPipLayout();
                startProbes();
                if (!mediaPlaying) recoverPipPlayback(pipTab);
            }
        } else {
            if (customView == null) applyImmersiveBars(false);
            leftPipAt = System.currentTimeMillis();
            restorePipMediaPlayback(pipMediaGestureTab);
            if (customView != null) showFitButton();
            bar.setVisibility(View.VISIBLE);
            updateDlFab();
            pipPlayback.clear();
            if (pipTab != null && tabs.contains(pipTab)) {
                pipTab.web.evaluateJavascript("window.__nbMedia&&__nbMedia.pip(false)", null);
                youtubeTools(pipTab);
                setBackgroundPlayback(pipTab.web, on("bg_play", true));
                keep(pipTab, mediaPlaying && pipTab == mediaTab && on("bg_play", true));
            }
            if (customView == null && getRequestedOrientation() == 6) {
                try { setRequestedOrientation(-1); } catch (IllegalStateException ignored) { }
            }
            pipTab = null;
            if (!visibleNow) schedulePipCloseCheck();
            if (!"fit".equals(videoFit)) applyFitSoon(fullTab != null ? fullTab : mediaTab);
            updateBar();
        }
    }

    /** The address bar at the top (default) or at the bottom, easier to reach with one thumb. */
    void placeBar() {
        android.widget.LinearLayout m = (android.widget.LinearLayout) main;
        m.removeView(bar);
        m.removeView(progress);
        if (on("bar_bottom", false)) { m.addView(progress); m.addView(bar); }
        else { m.addView(bar, 0); m.addView(progress, 1); }
    }

    // ================= read aloud, voice search, print, home screen =================

    void readAloud() {
        if (cur == null || cur.home) return;
        if (tts != null && tts.isSpeaking()) { tts.stop(); toast("Stopped reading"); return; }
        cur.web.evaluateJavascript(Extras.TEXT_JS, new ValueCallback<String>() {
            public void onReceiveValue(String v) {
                String text = Extras.unjson(v);
                if (text.trim().length() == 0) { toast("Nothing to read on this page"); return; }
                if (tts == null) {
                    pendingSpeech = text;
                    tts = new TextToSpeech(BrowserActivity.this, new TextToSpeech.OnInitListener() {
                        public void onInit(int status) {
                            ttsReady = status == TextToSpeech.SUCCESS;
                            if (!ttsReady) { toast("No text-to-speech voice on this phone"); return; }
                            if (pendingSpeech != null) { Extras.speak(tts, pendingSpeech); pendingSpeech = null; }
                        }
                    });
                } else if (ttsReady) Extras.speak(tts, text);
                toast("Reading aloud · tap Listen again to stop");
            }
        });
    }

    void voiceSearch() {
        Intent i = new Intent("android.speech.action.RECOGNIZE_SPEECH");
        i.putExtra("android.speech.extra.LANGUAGE_MODEL", "web_search");
        i.putExtra("android.speech.extra.PROMPT", "Say a website or what to search");
        try { startActivityForResult(i, 9); } catch (Exception e) { toast("No voice input app on this phone"); }
    }

    void printPage() {
        if (cur == null || cur.home) return;
        try {
            PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
            String name = (cur.title == null || cur.title.length() == 0 ? "Web page" : cur.title);
            pm.print(name, cur.web.createPrintDocumentAdapter(name), new PrintAttributes.Builder().build());
        } catch (Exception e) { toast("Printing is not available on this phone"); }
    }

    void addToHome() {
        if (cur == null || cur.home) return;
        if (Build.VERSION.SDK_INT < 26) { toast("Needs Android 8 or newer"); return; }
        try {
            ShortcutManager sm = (ShortcutManager) getSystemService("shortcut");
            if (sm == null || !sm.isRequestPinShortcutSupported()) { toast("Your home screen does not allow this"); return; }
            String label = cur.title == null || cur.title.length() == 0 ? Shields.site(cur.host) : cur.title;
            if (label.length() > 24) label = label.substring(0, 24);
            ShortcutInfo si = new ShortcutInfo.Builder(this, "nb" + Math.abs(cur.url.hashCode()))
                    .setShortLabel(label)
                    .setIcon(Icon.createWithBitmap(Extras.letterIcon(cur.host, cur.title)))
                    .setIntent(Extras.viewIntent(this, cur.url))
                    .build();
            sm.requestPinShortcut(si, null);
        } catch (Exception e) { toast("Could not add to home screen"); }
    }

    /** Saves the page on the phone to read later without internet (saves mobile data). */
    void saveOffline() {
        if (cur == null || cur.home) return;
        if (cur.priv) { toast("Open a regular tab to save offline pages"); return; }
        final File dir = new File(getFilesDir(), "offline");
        dir.mkdirs();
        final String title = cur.title == null || cur.title.length() == 0 ? cur.url : cur.title;
        final int generation = eraseGeneration;
        final File f = new File(dir, System.currentTimeMillis() + ".mht");
        cur.web.saveWebArchive(f.getAbsolutePath(), false, new ValueCallback<String>() {
            public void onReceiveValue(String path) {
                if (generation != eraseGeneration) { f.delete(); return; }
                if (path == null) { toast("Could not save this page"); return; }
                Store.add(BrowserActivity.this, "offline.txt", "file://" + path, title, 200);
                toast("Saved for offline reading");
            }
        });
    }

    File offlineArchive(String url) {
        return NavigationPolicy.archive(new File(getFilesDir(), "offline"), url);
    }

    void openOffline(String fileUrl) {
        File archive = offlineArchive(fileUrl);
        if (archive == null || !archive.isFile()) { toast("Saved page unavailable"); return; }
        Tab t = newTab(null, false, true);
        t.home = false;
        t.web.getSettings().setAllowFileAccess(true);       // only this tab, only while it shows the saved page
        t.fileAccess = true;
        t.url = fileUrl;
        t.web.loadUrl(fileUrl);
        select(t);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == BookmarkTransfer.IMPORT || req == BookmarkTransfer.EXPORT) {
            pickingBookmarks = false;
            updatePip();
            BookmarkTransfer.finish(this, req, res, data, new BookmarkTransfer.Shelf() {
                public org.json.JSONArray read() throws Exception {
                    return new org.json.JSONArray(Store.rows(Store.load(BrowserActivity.this, "bookmarks.txt")));
                }
                public boolean save(org.json.JSONArray merged) throws Exception {
                    java.util.List<String[]> list = new java.util.ArrayList<>();
                    for (int i = 0; i < merged.length(); i++) {
                        org.json.JSONObject row = merged.getJSONObject(i);
                        list.add(new String[]{row.getString("url"), row.getString("title"), Long.toString(row.optLong("t"))});
                    }
                    Store.save(BrowserActivity.this, "bookmarks.txt", list);
                    return Store.load(BrowserActivity.this, "bookmarks.txt").size() == list.size();
                }
            }, this::notifyPanel);
            return;
        }
        if (req == 43) {
            nativeOpen = false;
            returnYoutube(data);
            updatePip();
            return;
        }
        if (req == VerifiedUpdate.SAVE) {
            updates.save(this,res == RESULT_OK && data != null ? data.getData() : null);
            return;
        }
        if (req == StyleExtensions.PICK) {
            if (res == RESULT_OK && data != null) extensions.load(data.getData());
            return;
        }
        if (req == 9) {
            if (res == RESULT_OK && data != null) {
                ArrayList<String> r = data.getStringArrayListExtra("android.speech.extra.RESULTS");
                if (r != null && !r.isEmpty()) go(r.get(0));
            }
            return;
        }
        if (req == fileRequest && fileCb != null) {
            ValueCallback<Uri[]> pending = fileCb;
            Tab owner = fileOwner;
            fileCb = null;
            fileOwner = null;
            updatePip();
            Uri[] selected = null;
            if (owner == cur && tabs.contains(owner) && res == RESULT_OK) {
                try { selected = WebChromeClient.FileChooserParams.parseResult(res, data); }
                catch (RuntimeException invalid) { toast("Could not read that selection"); }
            }
            pending.onReceiveValue(selected);
            return;
        }
        super.onActivityResult(req, res, data);
    }

    // ================= downloads =================

    void ordinaryDownload(Tab owner, String u, String ua, String cd, String mime) {
        if (owner == null || owner != cur || !tabs.contains(owner) || owner.home) return;
        if (owner.priv) { toast("Downloads are saved publicly. Open in a regular tab to download."); return; }
        download(u, ua, cd, mime, null);
    }

    void download(String u, String ua, String cd, String mime, String referer) {
        if (!NavigationPolicy.webDownload(u)) { toast("This kind of download cannot be saved"); return; }
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 29 && checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != 0) {
            requestPermissions(new String[]{"android.permission.WRITE_EXTERNAL_STORAGE"}, 3);
            toast("Allow storage, then tap the download again");
            return;
        }
        try {
            String name = NavigationPolicy.filename(URLUtil.guessFileName(u, cd, mime));
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(u));
            String fileType=DownloadActions.type(this,null,name,mime);
            if (!"*/*".equals(fileType)) r.setMimeType(fileType);
            // DownloadManager handles redirects independently of the WebView cookie store.
            if (ua != null) r.addRequestHeader("User-Agent", ua);
            String origin = MediaPolicy.referrer(referer, u);
            if (origin != null) r.addRequestHeader("Referer", origin);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            long transfer = manager.enqueue(r);
            downloadBanner.start(name, DownloadBanner.manager(manager, transfer));
        } catch (Exception e) {
            toast("Could not start the download");
        }
    }

    // ================= clearing data =================

    void clearData(boolean cookies, boolean cache, boolean history) {
        boolean ok = true;
        if (cache) {
            if (panel != null) panel.clearCache(true);
            for (Tab t : tabs) if (t.priv) { t.web.clearCache(true); break; }
        }
        if (history) {
            content.removeCallbacks(checkpoint);
            closed.clear();
            ok = Store.clear(this, "history.txt");
            for (Tab t : tabs) { t.resetReport(); t.web.clearHistory(); }
            ok &= prefs().edit().remove("session").commit();
        }
        finishClear(cookies,ok);
    }

    void finishClear(boolean cookies, final boolean filesOk) {
        if (!cookies) { cleared(filesOk, ""); return; }
        for (Tab t : tabs) if (t.priv) {
            toast("Close all private tabs to end their separate session");
            break;
        }
        try {
            CookieManager manager = CookieManager.getInstance();
            manager.removeAllCookies(changed -> {
                try {
                    manager.flush();
                    cleared(filesOk && !manager.hasCookies(), changed ? " Cookies removed." : " No cookies removed.");
                } catch (RuntimeException e) { cleared(false,""); }
            });
        } catch (RuntimeException e) { cleared(false,""); }
    }

    void cleared(boolean ok, String detail) {
        if (isDestroyed() || isFinishing()) return;
        toast(ok ? "Clear requests processed." + detail + " Settings, quick links and downloads remain."
                 : "Some data may remain. Check storage and retry.");
        notifyPanel();
    }

    // ================= bridge for the local panel page =================

    String stateJson() {
        Tab t = cur;
        StringBuilder b = new StringBuilder("{");
        b.append("\"version\":").append(Store.q(VERSION));
        b.append(",\"tabs\":").append(tabs.size());
        if (t != null) {
            b.append(",\"priv\":").append(t.priv).append(",\"home\":").append(t.home);
            b.append(",\"url\":").append(Store.q(t.home ? "" : t.url)).append(",\"title\":").append(Store.q(t.title));
            b.append(",\"youtubeWatch\":").append(!t.home && !t.priv && SponsorSegments.video(t.url)!=null);
            b.append(",\"host\":").append(Store.q(t.home ? "" : Shields.site(t.host)));
            b.append(",\"scriptsOff\":").append(t.scriptsOff).append(",\"extraCookieBlock\":").append(t.extraCookieBlock);
            b.append(",\"pausedHere\":").append(t.paused()).append(",\"why\":").append(Store.q(t.report()));
            b.append(",\"blocked\":").append(t.blocked.get());
            b.append(",\"siteOn\":").append(t.host == null || Shields.onFor(this, t.host));
            b.append(",\"desktop\":").append(t.desktop).append(",\"canBack\":").append(t.canBack).append(",\"canFwd\":").append(t.canFwd);
            b.append(",\"bookmarked\":").append(!t.home && Store.has(this, "bookmarks.txt", t.url));
            b.append(",\"secure\":").append(t.url.startsWith("https://"));
        }
        b.append(",\"stats\":{\"blocked\":").append(statBlocked.get()).append(",\"popups\":").append(statPopups).append(",\"https\":").append(statHttps)
                .append(",\"params\":").append(statParams).append('}');
        b.append(",\"level\":").append(level);
        Filters fl = Filters.cur;
        b.append(",\"trackerHits\":").append(t == null || t.home ? 0 : t.trackerHits.get());
        b.append(",\"trackerCount\":").append(Shields.trackers.length);
        b.append(",\"lists\":{\"builtin\":").append(Shields.builtIn).append(",\"total\":").append(Shields.count())
                .append(",\"rules\":").append(fl.network).append(",\"hide\":").append(fl.cosmetic).append(",\"busy\":").append(Shields.busy)
                .append(",\"items\":[");
        for (int i = 0; i < Shields.LISTS.length; i++) {
            String[] l = Shields.LISTS[i];
            b.append(i > 0 ? "," : "").append("{\"id\":").append(Store.q(l[0])).append(",\"name\":").append(Store.q(l[1])).append(",\"lic\":").append(Store.q(l[3]))
                    .append(",\"has\":").append(Shields.has(this, l[0])).append(",\"previous\":").append(Shields.previous(this,l[0]).exists()).append(",\"held\":").append(prefs().getBoolean("hold_"+l[0],false)).append(",\"size\":").append(Shields.size(l[0])).append(",\"err\":").append(Store.q(prefs().getString("err_"+l[0],""))).append(",\"longLines\":").append(prefs().getInt("long_"+l[0],0)).append(",\"at\":").append(prefs().getLong("at_" + l[0], 0)).append('}');
        }
        b.append("]}");
        b.append(",\"set\":{");
        String[] keys = {"strip_tracking", "cosmetic", "https_first", "block_3p", "block_popups", "gpc", "save_history", "clear_on_exit", "dark_pages", "js", "no_autoplay",
                "bar_bottom", "sleep_tabs", "no_images", "pip", "safe_browsing", "bg_play", "keep_screen",
                "dl_button", "auto_rotate", "gestures", "zoom_all", "private_pip", "restore_tabs", "recent_tabs", "yt_header", "pinch_video", "site_fullscreen", "yt_page_zoom", "yt_cards", "yt_sponsors", "strict_windows", "yt_skip", "netflix_mute", "cast_controls", "yt_mute", "yt_ads_enabled"};
        boolean[] defs = {true, false, true, true, true, true, true, false, true, true, true, false, true, false, true, true, true, true,
                true, true, true, false, false, on("save_history", true), on("save_history", true), true, true, false, false, true, false, false, true, true, false, true, true};
        for (int i = 0; i < keys.length; i++) b.append(i > 0 ? "," : "").append(Store.q(keys[i])).append(':').append(on(keys[i], defs[i]));
        b.append(",\"engine\":").append(Store.q(prefs().getString("engine", "ddg"))).append(",\"zoom\":").append(prefs().getInt("text_zoom", 100))
                .append(",\"fit\":").append(Store.q(videoFit)).append(",\"speed\":").append(Store.q(speedName())).append('}');
        b.append(",\"video\":").append(t != null && t == mediaTab && mediaVideo).append(",\"canSave\":").append(canSaveVideo(t))
                .append(",\"noSaveSite\":").append(t != null && t == mediaTab && mediaVideo && noDownloadSite(t.host));
        b.append(",\"speaking\":").append(tts != null && tts.isSpeaking());
        b.append(",\"inQuick\":").append(t != null && !t.home && Store.has(this, "quick.txt", t.url));
        String today = todayIndex >= 0 ? todayText : "";
        if (today.length() == 0 && todayIndex == -1) content.post(refreshDate);
        b.append(",\"today\":").append(Store.q(today));
        return b.append('}').toString();
    }

    public class Bridge {
        // ---- battery saver (Settings) ----
        @JavascriptInterface public boolean batteryFree() {
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                return Build.VERSION.SDK_INT < 23 || pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
            } catch (Throwable e) { return true; }
        }
        @JavascriptInterface public void openBattery() {
            ui(new Runnable() { public void run() {
                try {
                    Intent i = new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) {
                    try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); } catch (Exception ignored) { toast("Open Android Settings → Apps → Nepal Browser → Battery → Unrestricted"); }
                }
            } });
        }

        /** Battery saver back on: Android lets only you do this, in the app's own settings page (Battery → Optimised). */
        @JavascriptInterface public void openAppBattery() {
            ui(new Runnable() { public void run() {
                try {
                    startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
                    toast("Tap Battery, then choose Optimised · Battery थिचेर Optimised छान्नुहोस्");
                } catch (Exception e) {
                    try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); } catch (Exception ignored) { toast("Open Android Settings → Apps → Nepal Browser → Battery → Optimised"); }
                }
            } });
        }

        @JavascriptInterface public String state() {
            return onUi(new java.util.concurrent.Callable<String>() { public String call() { return stateJson(); } }, "{}");
        }

        /** Reads the browser's state on the screen thread (where tabs change), so a list is never read while it changes. */
        String onUi(final java.util.concurrent.Callable<String> c, String fallback) {
            final String[] out = new String[1];
            final Object lock = new Object();
            runOnUiThread(new Runnable() { public void run() { synchronized (lock) {
                try { out[0] = c.call(); } catch (Throwable e) { out[0] = null; problem("panel state", e); }
                lock.notifyAll();
            } } });
            synchronized (lock) {
                long end = System.currentTimeMillis() + 2000;
                while (out[0] == null && System.currentTimeMillis() < end) {
                    try { lock.wait(200); } catch (InterruptedException e) { break; }
                }
            }
            return out[0] == null ? fallback : out[0];
        }

        @JavascriptInterface public String tabs() {
            return onUi(new java.util.concurrent.Callable<String>() { public String call() { return tabsJson(); } }, "[]");
        }

        String tabsJson() {
            StringBuilder b = new StringBuilder("[");
            List<Tab> l = new ArrayList<Tab>(BrowserActivity.this.tabs);
            for (int i = 0; i < l.size(); i++) {
                Tab t = l.get(i);
                if (i > 0) b.append(',');
                b.append("{\"i\":").append(i).append(",\"title\":").append(Store.q(t.home ? "New tab" : (t.title == null || t.title.length() == 0 ? t.url : t.title)))
                        .append(",\"url\":").append(Store.q(t.home ? "" : t.url)).append(",\"priv\":").append(t.priv).append(",\"cur\":").append(t == cur).append('}');
            }
            return b.append(']').toString();
        }

        @JavascriptInterface public String bookmarks() { return Store.rows(Store.load(BrowserActivity.this, "bookmarks.txt")); }
        @JavascriptInterface public String history() { return Store.rows(Store.load(BrowserActivity.this, "history.txt")); }

        @JavascriptInterface public void go(final String s) { ui(new Runnable() { public void run() { BrowserActivity.this.go(s); } }); }

        @JavascriptInterface public void newTab(final boolean priv) {
            ui(new Runnable() { public void run() { BrowserActivity.this.newTab(null, priv, true); } });
        }

        @JavascriptInterface public void switchTab(final int i) {
            ui(new Runnable() { public void run() { if (i >= 0 && i < tabs.size()) { Tab t = tabs.get(i); select(t); } } });
        }

        @JavascriptInterface public void closeTab(final int i) {
            ui(new Runnable() { public void run() { if (i >= 0 && i < tabs.size()) BrowserActivity.this.closeTab(tabs.get(i)); notifyPanel(); } });
        }

        @JavascriptInterface public void closeAll(final boolean privOnly) {
            ui(new Runnable() { public void run() {
                for (Tab t : new ArrayList<Tab>(tabs)) if (!privOnly || t.priv) BrowserActivity.this.closeTab(t);
                notifyPanel();
            } });
        }

        @JavascriptInterface public void hide() { ui(new Runnable() { public void run() { hidePanel(); } }); }
        @JavascriptInterface public void focusBar() { ui(new Runnable() { public void run() { url.requestFocus(); InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(url, 0); } }); }

        @JavascriptInterface public void action(final String a) {
            ui(new Runnable() { public void run() { doAction(a); } });
        }

        @JavascriptInterface public void set(final String key, final boolean v) {
            ui(new Runnable() { public void run() {
                prefs().edit().putBoolean(key, v).apply();
                if (!v && "save_history".equals(key)) {
                    prefs().edit().putBoolean("restore_tabs", false).putBoolean("recent_tabs", false).apply();
                    notifyPanel();
                }
                if (!remember("recent_tabs")) closed.clear();
                if (!remember("restore_tabs")) prefs().edit().remove("session").apply();
                if ("block_3p".equals(key)) for (Tab t : tabs) CookieManager.getInstance().setAcceptThirdPartyCookies(t.web, !v && !t.extraCookieBlock);
                if ("dark_pages".equals(key)) for (Tab t : tabs) dark(t.web.getSettings());
                if ("js".equals(key)) {
                    if (!v && mediaTab != null) mediaGone(mediaTab);
                    for (Tab tab : tabs) {
                        tab.web.getSettings().setJavaScriptEnabled(v && !tab.scriptsOff);
                        if (v && !tab.scriptsOff && !tab.home && tab.pending == null && tab.url.startsWith("http")) {
                            injectMedia(tab,tab.web);
                            extensions.apply(tab, tab.url);
                        }
                    }
                }
                if ("yt_ads_enabled".equals(key) || "netflix_mute".equals(key) || "yt_mute".equals(key) || "yt_skip".equals(key) || "yt_cards".equals(key) || "yt_sponsors".equals(key) || "js".equals(key))
                    for (Tab tab : tabs) youtubeTools(tab);
                if ("yt_header".equals(key)) for (Tab t : tabs) if (!t.home) applyYouTubeHeader(t.web);
                if ("no_autoplay".equals(key)) for (Tab t : tabs) t.web.getSettings().setMediaPlaybackRequiresUserGesture(v);
                if ("no_images".equals(key)) for (Tab t : tabs) t.web.getSettings().setBlockNetworkImage(v);
                if ("safe_browsing".equals(key) && Build.VERSION.SDK_INT >= 26) for (Tab t : tabs) t.web.getSettings().setSafeBrowsingEnabled(v);
                if ("bar_bottom".equals(key)) placeBar();
                if ("sleep_tabs".equals(key) && cur != null) select(cur);
                if ("pip".equals(key) || "private_pip".equals(key)) updatePip();
                if ("keep_screen".equals(key)) updateScreenOn();
                if ("dl_button".equals(key)) updateDlFab();
                if ("zoom_all".equals(key) || "yt_page_zoom".equals(key))
                    for (Tab tab : tabs) if (!tab.home && tab.web!=null) pageZoom(tab.web,tab.host,true);
                if ("bg_play".equals(key)) {
                    for (Tab tab : tabs) {
                        if (!tab.home && tab.pending == null) setBackgroundPlayback(tab.web, v || (inPip && tab==pipTab));
                    }
                    if (v && mediaTab != null && mediaPlaying) bgOnLeave();
                }
                if ("bg_play".equals(key) && !v) {
                    playbackGeneration++;
                    if (mediaTab != null) {
                        keep(mediaTab, false);
                        if (mediaTab != cur && mediaPlaying) mediaCmd("pause");
                    }
                    MediaService.stop(BrowserActivity.this);
                }
            } });
        }

        @JavascriptInterface public void videoFit(final String mode) { ui(new Runnable() { public void run() { setFit(mode); } }); }

        @JavascriptInterface public void setEngine(String e) { prefs().edit().putString("engine", e).apply(); }

        @JavascriptInterface public void siteShields(final boolean onNow) {
            ui(new Runnable() { public void run() {
                if (cur == null || cur.host == null) return;
                cur.pausedHost=null;
                Shields.setSite(BrowserActivity.this, cur.host, onNow);
                for (Tab tab : tabs) youtubeTools(tab);
                cur.resetReport();
                cur.web.reload();
                updateBar();
            } });
        }

        @JavascriptInterface public void removeBookmark(String u) { Store.remove(BrowserActivity.this, "bookmarks.txt", u); }
        @JavascriptInterface public void removeHistory(String u) { Store.remove(BrowserActivity.this, "history.txt", u); }

        @JavascriptInterface public void clearData(final boolean cookies, final boolean cache, final boolean history) {
            ui(new Runnable() { public void run() { BrowserActivity.this.clearData(cookies, cache, history); } });
        }

        @JavascriptInterface public void resetStats() {
            ui(new Runnable() { public void run() { statBlocked.set(0); statPopups = 0; statHttps = 0; statParams = 0; notifyPanel(); } });
        }

        @JavascriptInterface public void ctx(final String what, final boolean image) {
            ui(new Runnable() { public void run() { ctxDo(what, image ? ctxImage : ctxLink); } });
        }

        @JavascriptInterface public String quick() { return Store.rows(Store.load(BrowserActivity.this, "quick.txt")); }
        @JavascriptInterface public void quickRemove(String u) { Store.remove(BrowserActivity.this, "quick.txt", u); }
        @JavascriptInterface public String offline() { return Store.rows(Store.load(BrowserActivity.this, "offline.txt")); }

        @JavascriptInterface public void offlineRemove(String u) {
            Store.remove(BrowserActivity.this, "offline.txt", u);
            File archive = offlineArchive(u);
            if (archive != null) archive.delete();
        }

        @JavascriptInterface public void openOffline(final String u) {
            ui(new Runnable() { public void run() { BrowserActivity.this.openOffline(u); } });
        }

        @JavascriptInterface public String closed() {
            return onUi(new java.util.concurrent.Callable<String>() { public String call() { return closedJson(); } }, "[]");
        }

        String closedJson() {
            StringBuilder b = new StringBuilder("[");
            List<String[]> l = new ArrayList<String[]>(closed);
            for (int i = 0; i < l.size(); i++) b.append(i > 0 ? "," : "").append("{\"i\":").append(i).append(",\"url\":").append(Store.q(l.get(i)[0])).append(",\"title\":").append(Store.q(l.get(i)[1])).append('}');
            return b.append(']').toString();
        }

        @JavascriptInterface public void reopen(final int i) {
            ui(new Runnable() { public void run() {
                if (i < 0 || i >= closed.size()) return;
                String[] c = closed.remove(i);
                BrowserActivity.this.newTab(c[0], false, true);
            } });
        }

        @JavascriptInterface public void setZoom(final int z) {
            ui(new Runnable() { public void run() {
                int v = Math.max(50, Math.min(200, z));
                prefs().edit().putInt("text_zoom", v).apply();
                for (Tab t : tabs) t.web.getSettings().setTextZoom(v);
            } });
        }

        @JavascriptInterface public void setLevel(final int lv) {
            ui(new Runnable() { public void run() {
                int old = level;
                level = Math.max(0, Math.min(Shields.PRO, lv));
                prefs().edit().putInt("level", level).apply();
                for (Tab tab : tabs) youtubeTools(tab);
                if (level >= Shields.MAXIMUM) getAllLists(old != level && Math.max(old, level) >= Shields.EXTREME);
                else if (old >= Shields.EXTREME && old != level) new Thread(new Runnable() { public void run() {
                    try { Shields.reload(BrowserActivity.this); } catch (Throwable e) { problem("reloading block lists", e); }
                } }).start();
                if (cur != null && !cur.home) { cur.resetReport(); if (cur != mediaTab && cur != fullTab) cur.web.reload(); }
                updateBar();
            } });
        }

        @JavascriptInterface public void downloadList(final String id) {
            new Thread(new Runnable() { public void run() {
                final int n = Shields.download(BrowserActivity.this, id);
                ui(new Runnable() { public void run() {
                    panel.evaluateJavascript("window.UI&&UI.listDone(" + Store.q(id) + "," + n + ")", null);
                } });
            } }).start();
        }

        @JavascriptInterface public void rollback(final String id) {
            if(Shields.list(id)==null) return;
            ui(()->new android.app.AlertDialog.Builder(BrowserActivity.this)
                .setTitle("Restore previous filter list?")
                .setMessage("This replaces the current list with the previous download and pauses automatic updates for this list. Tap Update to resume.")
                .setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->new Thread(()->{
                    boolean ok=Shields.undo(BrowserActivity.this,id);
                    ui(()->{if(!isDestroyed()){toast(ok?"Previous list restored":"No backup available or update in progress");notifyPanel();}});
                }).start()).show());
        }

        @JavascriptInterface public void removeList(final String id) {
            new Thread(new Runnable() { public void run() {
                final boolean removed = Shields.remove(BrowserActivity.this, id);
                ui(new Runnable() { public void run() {
                    if (!removed) toast("Could not remove list. Wait for updates and retry.");
                    notifyPanel();
                } });
            } }).start();
        }

        /** One tap: close every tab and delete cookies, site data, cache, form data, history, bookmarks and the saved session. */
        @JavascriptInterface public void burn() {
            ui(new Runnable() { public void run() { burnAll(); } });
        }

        @JavascriptInterface public void find(final String q) {
            ui(new Runnable() { public void run() { if (cur != null && !cur.home) cur.web.findAllAsync(q); } });
        }

        @JavascriptInterface public void findNext(final boolean fwd) {
            ui(new Runnable() { public void run() { if (cur != null) cur.web.findNext(fwd); } });
        }

        @JavascriptInterface public void findClear() {
            ui(new Runnable() { public void run() { if (cur != null) cur.web.clearMatches(); } });
        }
    }

    /** Runs on the screen thread. A mistake in one button or panel action is written to the crash report
     *  instead of closing the whole browser. */
    void ui(final Runnable r) {
        runOnUiThread(new Runnable() { public void run() {
            try { r.run(); } catch (Throwable e) { problem("screen action", e); }
        } });
    }

    void problem(String where, Throwable e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        String st = sw.toString();
        CrashLog.note(this, where + ": " + (st.length() > 3000 ? st.substring(0, 3000) : st));
    }

    void burnAll() {
        eraseGeneration++;
        cancelPicker(fileOwner);
        if (customView != null) exitFullscreen();
        if (mediaTab != null) mediaGone(mediaTab);
        MediaService.stop(this);
        for (Tab t : new ArrayList<Tab>(tabs)) { tabs.remove(t); content.removeView(t.web); t.web.clearCache(true); t.web.clearHistory(); t.web.destroy(); }
        privateSession.end();
        WebStorage.getInstance().deleteAllData();
        WebViewDatabase db = WebViewDatabase.getInstance(this);
        db.clearFormData();
        db.clearHttpAuthUsernamePassword();
        boolean ok = Store.clear(this, "history.txt");
        ok &= Store.clear(this, "bookmarks.txt");
        ok &= Store.clear(this, "offline.txt");
        File off = new File(getFilesDir(), "offline");
        File[] fs = off.listFiles();
        if (fs != null) { for (File f : fs) ok &= f.delete(); } else if (off.exists()) ok = false;
        closed.clear();
        if (tts != null) tts.stop();
        ok &= prefs().edit().remove("session").commit();
        cur = null;
        newTab(null, false, true);
        finishClear(true,ok);
    }

    final VerifiedUpdate updates = new VerifiedUpdate();

    void nativeDialog(final Tab t, final String source, final String document) {
        if (isFinishing() || isDestroyed() || cur != t || t.priv || !document.equals(t.mediaId)) return;
        final boolean detected = MediaPolicy.directStream(source);
        final EditText address = new EditText(this);
        address.setHint("https://example.org/video.mp4");
        address.setSingleLine(true);
        address.setSaveEnabled(false);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        if (Build.VERSION.SDK_INT>=26) address.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        if (detected) address.setText(source);
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
            .setTitle("Native video player")
            .setMessage("Use a trusted direct HTTPS MP4, WebM, M4V, DASH (.mpd) or HLS (.m3u8) link. YouTube watch pages stay in the browser. Native playback checks stream requests against Shields for the direct link host. For service-managed, signed-in or protected streams, use the site’s player or its official app.")
            .setView(address)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Play",null).create();
        dialog.show();
        dialog.getButton(-1).setOnClickListener(button -> {
            String url=address.getText().toString().trim();
            if (!MediaPolicy.directStream(url)) { address.setError("Enter a direct HTTPS video or playlist link"); return; }
            if (cur != t || !document.equals(t.mediaId) || nativeOpen) {dialog.dismiss(); return;}
            dialog.dismiss();
            if (!detected || !url.equals(source)) { startNative(url,0); return; }
            t.web.evaluateJavascript("(function(){var x=window.__nbMedia,m=x&&x.best();return m&&x.direct()==="+Store.q(url)+"?Math.floor(m.currentTime*1000):-1})()",value->{
                if (isDestroyed() || isFinishing() || t!=cur || !document.equals(t.mediaId)) return;
                long pos=-1;
                try {pos=Long.parseLong(value);} catch (RuntimeException ignored) { }
                if (pos<0) {toast("Video changed. Open the player again.");return;}
                startNative(url,pos);
            });
        });
    }

    void webTrackMenu(){
        Tab t=cur;
        if(t==null || t.home || inPip || nativeOpen) return;
        hidePanel();
        String doc=t.mediaId,address=t.web.getUrl();
        if(doc==null || address==null) return;
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.webTracks()",value->{
            if(isFinishing() || isDestroyed() || t!=cur || !doc.equals(t.mediaId) || !address.equals(t.web.getUrl()))return;
            try{
                org.json.JSONArray data=new org.json.JSONArray(Extras.unjson(value));
                org.json.JSONArray tracks=data.getJSONArray(2);
                if(tracks.length()>40) return;
                String info=data.getInt(0)+" × "+data.getInt(1)+" · "+
                    (data.getBoolean(3)?"Protected video":data.getBoolean(4)?"Browser stream":"Web video");
                String help="For quality, open the video’s settings and choose an available resolution. For site-managed subtitles use CC.";
                if(SponsorSegments.video(address)!=null) help="Tap the YouTube player, then Settings → Quality. Choose Advanced if offered. Use CC for YouTube captions.";
                if(tracks.length()==0){
                    new android.app.AlertDialog.Builder(this).setTitle(info).setMessage(help)
                        .setPositiveButton("Done",null).show();
                    return;
                }
                String[] items=new String[tracks.length()+2];
                items[0]="Quality options"; items[1]="Captions off";
                for(int i=0;i<tracks.length();i++) items[i+2]=tracks.getString(i);
                final String tips=help;
                new android.app.AlertDialog.Builder(this).setTitle(info).setItems(items,(d,i)->{
                    if(isFinishing() || isDestroyed() || t!=cur || !doc.equals(t.mediaId) || !address.equals(t.web.getUrl()))return;
                    if(i==0){new android.app.AlertDialog.Builder(this).setTitle("Quality").setMessage(tips).setPositiveButton("Done",null).show();return;}
                    t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.webCaption("+(i-2)+")",ok->{
                        if(!"true".equals(ok)) toast("Video changed. Reopen captions.");
                    });
                }).setNegativeButton("Cancel",null).show();
            } catch(org.json.JSONException | RuntimeException e){toast("Play a video first, then reopen this menu");}
        });
    }

    private boolean samePage(Tab t,String doc,String address){
        return !isFinishing() && !isDestroyed() && !nativeOpen && !inPip && cur==t && t!=null &&
            !t.priv && !t.home && doc!=null && doc.equals(t.mediaId) && address!=null && address.equals(t.web.getUrl());
    }

    void launchEmbed(Tab t,String target){
        if(t==null || t!=cur || t.priv || nativeOpen || inPip || isFinishing() || isDestroyed() ||
                SponsorSegments.video(target)==null)return;
        if(!on("js",true) || t.scriptsOff){toast("Enable JavaScript to use this player");return;}
        nativeOpen=true; updatePip();
        if(mediaTab!=null)mediaCmd("stop");
        try{startActivityForResult(new Intent(this,WatchPlayer.class).putExtra("watch",target)
            .putExtra("start",MediaPolicy.startTime(target,"")/1000).putExtra("pip",on("pip",true)),43);}
        catch(RuntimeException e){nativeOpen=false;updatePip();toast("Player unavailable");}
    }
    void pasteWatch(){
        Tab t=cur;
        if(t==null || t.priv || nativeOpen || inPip)return;
        if(t.home)showPanel("home");else hidePanel();
        EditText entry=new EditText(this);
        entry.setHint("YouTube link or 11-character video ID");
        entry.setSingleLine(true);entry.setSaveEnabled(false);
        entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        if(Build.VERSION.SDK_INT>=26)entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        android.app.AlertDialog dlg=new android.app.AlertDialog.Builder(this).setTitle("YouTube video link")
            .setMessage("The embedded player sends the video ID and start time to YouTube. Browser filters do not apply. Ads or sign-in may be required.")
            .setView(entry).setNegativeButton("Cancel",null).setPositiveButton("Open player",null).create();
        dlg.show();
        dlg.getButton(-1).setOnClickListener(v->{
            String target=MediaPolicy.watchInput(entry.getText().toString());
            if(target==null){entry.setError("Enter a valid HTTPS YouTube link or video ID");return;}
            dlg.dismiss();launchEmbed(t,target);
        });
    }
    void playbackOptions(boolean watch,String reason){
        Tab t=cur;
        if(t==null || t.priv || t.home || inPip || nativeOpen)return;
        String address=t.web.getUrl(),doc=t.mediaId;
        hidePanel();
        if(!MediaPolicy.shareable(address)){toast("Choose a public HTTPS page");return;}
        if(!watch){otherBrowser(t,doc,address,address);return;}
        if(SponsorSegments.video(address)==null)return;
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.playerInfo&&__nbMedia.playerInfo()",value->{
            if(!samePage(t,doc,address))return;
            String info=Extras.unjson(value);
            long ms=MediaPolicy.startTime(address,info);
            String target=MediaPolicy.youtubeLink(address,ms);
            String status="YouTube playback";
            if(info!=null){
                if(info.startsWith("browser,"))status="Browser-managed stream";
                if(info.startsWith("protected,"))status="Protected video";
                if(info.startsWith("live,"))status="Live or unknown duration";
                if(info.startsWith("none,"))status="No active video detected";
                if(info.startsWith("ad,"))status="Ad break";
            }
            final String[] options={"YouTube in-app player","Continue in YouTube app","Open in another browser",
                "Try ExoPlayer (direct streams only)","Stay on this page"};
            new android.app.AlertDialog.Builder(this).setTitle(reason==null?status:reason)
                .setItems(options,(dialog,index)->{
                    if(!samePage(t,doc,address))return;
                    if(index==0){
                        if(!on("js",true) || t.scriptsOff){toast("Enable JavaScript to use this player");return;}
                        new android.app.AlertDialog.Builder(this).setTitle("Open YouTube’s embedded player?")
                            .setMessage("Loads the video ID and starting time from YouTube in a separate WebView. Browser filters and extensions do not run there. YouTube may show ads. Back returns to this page.")
                            .setNegativeButton("Cancel",null).setPositiveButton("Open player",(d,w)->{
                                if(!samePage(t,doc,address))return;
                                launchEmbed(t,target);
                            }).show();
                    }else if(index==1)launchReader(t,target,"com.google.android.youtube",false);
                    else if(index==2)otherBrowser(t,doc,address,target);
                    else if(index==3)tryYoutubeNative();
                }).show();
        });
    }
    void otherBrowser(Tab t,String doc,String address,String target){
        if(!samePage(t,doc,address) || !MediaPolicy.shareable(target))return;
        String[] names=BROWSER_NAMES;
        java.util.ArrayList<String> labels=new java.util.ArrayList<>(),packages=new java.util.ArrayList<>();
        for(int i=0;i<BROWSERS.length;i++){
            Intent action=new Intent(Intent.ACTION_VIEW,Uri.parse(target)).setPackage(BROWSERS[i]);
            if(action.resolveActivity(getPackageManager())!=null){
                labels.add(names[i]); packages.add(BROWSERS[i]);
            }
        }
        if(labels.isEmpty()){toast("No supported browser installed. Staying here.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Share link with browser")
          .setItems(labels.toArray(new String[0]),(d,i)->{
              if(!samePage(t,doc,address))return;
              new android.app.AlertDialog.Builder(this).setTitle("Open in "+labels.get(i)+"?")
                .setMessage("This browser will receive the link below and use its own cookies and protections.\n\n"+target)
                .setNegativeButton("Cancel",null).setPositiveButton("Open",(dialog,which)->{
                    if(samePage(t,doc,address))launchReader(t,target,packages.get(i),true);
                }).show();
          }).setNegativeButton("Cancel",null).show();
    }
    void launchReader(Tab t,String target,String pkg,boolean customTab){
        if(t!=cur || t.priv || inPip || nativeOpen || !MediaPolicy.shareable(target))return;
        Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(target)).setPackage(pkg);
        if(customTab){
            Bundle extras=new Bundle();
            extras.putBinder("android.support.customtabs.extra.SESSION",null);
            i.putExtras(extras);
        }
        openingCast=true; updatePip();
        try{
            startActivity(i);
            if(mediaTab==t)mediaCmd("pause");
        }catch(RuntimeException unavailable){
            openingCast=false;updatePip();toast("App unavailable. Staying on this page.");
        }
    }

    private Tab ytOwner;
    private String ytDoc, ytAddress;
    void tryYoutubeNative(){
        Tab t=cur;
        if(t==null || t.priv || t.home || nativeOpen || inPip) return;
        if(t!=mediaTab || !mediaPlaying){playbackOptions(true,"ExoPlayer needs a playing video");return;}
        String address=t.web.getUrl(), doc=t.mediaId;
        if(doc==null || SponsorSegments.video(address)==null) return;
        hidePanel();
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.youtubeTransfer()",value->{
            if(isFinishing() || isDestroyed() || t!=cur || t.priv || t!=mediaTab || inPip || nativeOpen ||
                !doc.equals(t.mediaId) || !address.equals(t.web.getUrl())) return;
            try {
                org.json.JSONArray data=new org.json.JSONArray(Extras.unjson(value));
                String src=data.getString(0);
                long ms=data.getLong(1);
                if(MediaPolicy.youtubeProgressive(src) && ms>=0 && ms<Integer.MAX_VALUE && mediaPlaying){
                    ytOwner=t; ytDoc=doc; ytAddress=address;
                    startPlayer(src,ms,true);
                    return;
                }
            }catch(org.json.JSONException | RuntimeException invalid){}
            playbackOptions(true,"No compatible direct stream");
        });
    }
    void returnYoutube(Intent result) {
        Tab t=ytOwner;
        ytOwner=null;
        String doc=ytDoc,address=ytAddress;
        ytDoc=ytAddress=null;
        if(t==null || t!=cur || t.priv || !doc.equals(t.mediaId) || !address.equals(t.web.getUrl()) ||
           result==null || isFinishing() || isDestroyed()) return;
        long ms=result.getLongExtra("ms",-1);
        boolean resume=result.getBooleanExtra("retry",false) && screenOn() && !lockedScreen() && !inCall()
            && (mediaTab==null || mediaTab==t);
        t.web.evaluateJavascript("window.__nbMedia&&__nbMedia.returnTransfer("+ms+","+resume+")",null);
    }

    void playerHandoff() {
        Tab t=cur;
        if(t==null || t.priv || t.home || nativeOpen || inPip || t.host==null) return;
        String doc=t.mediaId, address=t.web.getUrl();
        if(doc==null || address==null) return;
        if(noDownloadSite(t.host)) { toast("Use this site’s web player or official app"); return; }
        hidePanel();
        t.web.evaluateJavascript("(function(){var x=window.__nbMedia,m=x&&x.best();"+
            "if(!m||m.ended||m.error||m.closest('.ad-showing,.ad-interrupting'))return '';"+
            "return JSON.stringify([x.direct(),Math.floor(m.currentTime*1000)])})()",value->{
            if(isDestroyed() || isFinishing() || t!=cur || t.priv || inPip || nativeOpen ||
                !doc.equals(t.mediaId) || !address.equals(t.web.getUrl())) return;
            try {
                org.json.JSONArray data=new org.json.JSONArray(Extras.unjson(value));
                long ms=data.getLong(1);
                if(ms<0) return;
                String src=data.getString(0);
                if(MediaPolicy.directStream(src)) startNative(src,ms);
                else toast("This video needs the web player");
            } catch(Exception e){toast("Start the video first");}
        });
    }

    void startNative(String source,long ms) {
        if (nativeOpen || inPip || cur==null || cur.priv || !MediaPolicy.directStream(source)) return;
        startPlayer(source,ms,false);
    }
    private void startPlayer(String source,long ms,boolean youtube) {
        nativeOpen=true;
        if (mediaTab!=null) mediaCmd("stop");
        updatePip();
        try {
            startActivityForResult(new Intent(this,NativePlayback.class)
                .putExtra("source",source).putExtra("position",ms).putExtra("youtube",youtube),43);
        } catch (RuntimeException e) {
            nativeOpen=false;
            updatePip();
            returnYoutube(new Intent().putExtra("retry",true));
            toast("Native player unavailable. Continue on the page.");
        }
    }

    void editHosts() {
        EditText box=new EditText(this);
        box.setSaveEnabled(false);
        box.setMinLines(3);box.setMaxLines(8);
        box.setHint("ads.example.org");
        box.setText(prefs().getString("manual_hosts",""));
        android.app.AlertDialog dlg=new android.app.AlertDialog.Builder(this)
            .setTitle("Block exact hosts")
            .setMessage("One hostname per line, up to 100. Applies to subresources and native streams with Shields on. Clear the list to undo. Reload open pages after saving.")
            .setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save",null).show();
        dlg.getButton(-1).setOnClickListener(v->{
            try {
                java.util.Set<String> hosts=Shields.parseManual(box.getText().toString());
                prefs().edit().putString("manual_hosts",android.text.TextUtils.join("\n",hosts)).apply();
                Shields.manual=hosts;
                dlg.dismiss();
                toast("Blocked hosts saved");
            } catch(IllegalArgumentException invalid){box.setError("Use hostnames only, without URLs or wildcards");}
        });
    }

    void doAction(String a) {
        if ("pagefullscreen".equals(a)) { enterPageFullscreen(); return; }
        if ("sponsorcategories".equals(a)) {
            if (cur == null || cur.priv || inPip) { toast("Open a regular tab to configure SponsorBlock"); return; }
            SponsorSegments.settings(this, prefs(), () -> {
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
        if ("tabscripts".equals(a) || "tabcookies".equals(a)) {
            if(cur==null || cur.home) return;
            if("tabscripts".equals(a)) {
                if(!on("js",true)) {toast("JavaScript is off globally"); return;}
                cur.scriptsOff=!cur.scriptsOff;
                if(cur.scriptsOff && mediaTab==cur) mediaGone(cur);
                cur.web.getSettings().setJavaScriptEnabled(!cur.scriptsOff);
            } else {
                if(on("block_3p",true)) {toast("Cross-site cookies are already blocked globally"); return;}
                cur.extraCookieBlock=!cur.extraCookieBlock;
                CookieManager.getInstance().setAcceptThirdPartyCookies(cur.web,!cur.extraCookieBlock);
            }
            hidePanel(); cur.web.reload(); return;
        }
        if ("edithosts".equals(a)) { if(cur!=null && !cur.priv) editHosts(); return; }
        if ("pausesite".equals(a)) {
            final Tab owner=cur;
            if(owner==null || owner.home || owner.host==null) return;
            if(owner.paused()) owner.pausedHost=null;
            else {
                if(!protectedPage(owner)) return;
                owner.pauseUntil=android.os.SystemClock.elapsedRealtime()+600000L;
                owner.pausedHost=owner.host;
                final long deadline=owner.pauseUntil;
                content.postDelayed(()->{
                    if(isDestroyed() || !tabs.contains(owner) || deadline!=owner.pauseUntil || owner.pausedHost==null) return;
                    owner.pausedHost=null;
                    youtubeTools(owner);
                    if(protectedPage(owner)) hideAds(owner.web,owner);
                    if(cur==owner){updateBar();notifyPanel();}
                },600000L);
            }
            hidePanel();owner.web.reload();return;
        }
        if ("restorevideo".equals(a) || "pickbox".equals(a) || "undobox".equals(a) || "undosponsor".equals(a)) {
            if(cur==null || cur.home) return;
            hidePanel();
            String method="restorevideo".equals(a)?"restoreVideo":"pickbox".equals(a)?"pickBox":"undobox".equals(a)?"undoBox":"undoSponsor";
            cur.web.evaluateJavascript("!!(window.__nbMedia&&__nbMedia."+method+"&&__nbMedia."+method+"())",
                result->{ if(!"true".equals(result)) toast("No matching action on this page");
                    else if("pickbox".equals(a)) toast("Tap an element to hide it. Cancel by waiting 15 seconds."); });
            return;
        }
        if ("playhere".equals(a)) { playerHandoff(); return; }
        if ("webtracks".equals(a)) { webTrackMenu(); return; }
        if ("ytlibrary".equals(a)) {
            Tab tab=cur;
            if(tab!=null && !tab.priv){hidePanel();accountChooser(tab,AccountRoute.LIBRARY);}
            return;
        }
        if ("pastewatch".equals(a)) { pasteWatch(); return; }
        if ("ytplayer".equals(a)) { playbackOptions(true,null); return; }
        if ("otherbrowser".equals(a)) { playbackOptions(false,null); return; }
        if ("nativevideo".equals(a)) {
            Tab owner=cur;
            if (owner==null || owner.priv || inPip) return;
            String doc=owner.mediaId;
            hidePanel();
            if (owner.home || owner.host==null || noDownloadSite(owner.host) || !on("js",true))
                nativeDialog(owner,"",doc);
            else owner.web.evaluateJavascript("window.__nbMedia&&__nbMedia.direct?__nbMedia.direct():''",
                value -> nativeDialog(owner,Extras.unjson(value),doc));
            return;
        }
        if ("checkupdate".equals(a)) { updates.check(this); return; }
        if ("extensions".equals(a)) { hidePanel(); extensions.manage(); return; }
        if ("cast".equals(a)) {
            if (cur == null || cur.priv || inPip || !on("cast_controls",false)) return;
            hidePanel();
            ScreenCast.show(this);
            return;
        }
        if ("pip".equals(a)) {
            hidePanel();
            if (Build.VERSION.SDK_INT < 24 || !getPackageManager().hasSystemFeature("android.software.picture_in_picture")) { toast("This device does not support floating video"); return; }
            if (!pipAllowed()) { toast("Floating video is off or unavailable for this tab"); return; }
            if (customView == null && (mediaTab == null || mediaTab != cur || !mediaVideo)) { toast("Play a video first, then tap Floating video"); return; }
            if (!enterPip()) toast("This phone did not open the floating window. Check Settings → Apps → Nepal Browser → Picture-in-picture.");
            return;
        }
        if ("videofit".equals(a)) { hidePanel(); cycleFit(); return; }
        if ("speed".equals(a)) { hidePanel(); cycleSpeed(); return; }
        if ("dlvideo".equals(a)) {
            hidePanel();
            if (cur != null && cur == mediaTab && mediaVideo) saveVideo(cur);
            else toast("Play a video first, then tap Download video");
            return;
        }
        Tab t = cur;
        if (a.startsWith("panel:")) { panelMode = a.substring(6); layoutPanel(); return; }
        if ("reader".equals(a)) {
            hidePanel();
            if (t == null || t.home) return;
            t.web.evaluateJavascript(Extras.READER_JS, new ValueCallback<String>() {
                public void onReceiveValue(String v) { if ("\"none\"".equals(v)) toast("No article found on this page for reader view"); }
            });
            return;
        }
        if ("listen".equals(a)) { hidePanel(); readAloud(); return; }
        if ("voice".equals(a)) { voiceSearch(); return; }
        if ("print".equals(a)) { hidePanel(); printPage(); return; }
        if ("homescreen".equals(a)) { hidePanel(); addToHome(); return; }
        if ("offline".equals(a)) { hidePanel(); saveOffline(); return; }
        if ("translate".equals(a)) {
            if (t == null || t.home || !t.url.startsWith("http")) return;
            String tu = Extras.translateUrl(t.url, t.title);
            if (tu != null) go(tu);
            return;
        }
        if ("quickadd".equals(a)) {
            if (t == null || t.home) return;
            if (Store.has(this, "quick.txt", t.url)) { Store.remove(this, "quick.txt", t.url); toast("Removed from quick links"); }
            else { Store.add(this, "quick.txt", t.url, t.title, 16); toast("Added to quick links on the new-tab page"); }
            notifyPanel();
            return;
        }
        if ("privatedns".equals(a)) {
            try { startActivity(new Intent("android.settings.WIRELESS_SETTINGS")); } catch (Exception e) { toast("Open Settings → Network & internet → Private DNS"); }
            return;
        }
        if ("back".equals(a)) { hidePanel(); if (t != null && t.web.canGoBack()) t.web.goBack(); }
        else if ("forward".equals(a)) { hidePanel(); if (t != null && t.web.canGoForward()) t.web.goForward(); }
        else if ("reload".equals(a)) { hidePanel(); if (t != null && !t.home) t.web.reload(); }
        else if ("home".equals(a)) { if (t != null) goHome(t); }
        else if ("bookmark".equals(a)) {
            if (t == null || t.home) return;
            if (Store.has(this, "bookmarks.txt", t.url)) { Store.remove(this, "bookmarks.txt", t.url); toast("Bookmark removed"); }
            else { Store.add(this, "bookmarks.txt", t.url, t.title, 1000); toast("Bookmarked"); }
            notifyPanel();
        }
        else if ("share".equals(a)) {
            if (t == null || t.home) return;
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, t.url);
            try { startActivity(Intent.createChooser(i, "Share page")); } catch (Exception ignored) { }
        }
        else if ("desktop".equals(a)) {
            if (t == null) return;
            t.desktop = !t.desktop;
            t.web.getSettings().setUserAgentString(t.desktop ? DESKTOP_UA : null);
            hidePanel();
            if (!t.home) {
                String target = NavigationPolicy.watchAddress(t.url,t.desktop);
                if (target != null && !target.equals(t.url)) load(t,target);
                else t.web.reload();
            }
        }
        else if ("downloads".equals(a)) {
            if(cur!=null && cur.priv){toast("Open a regular tab to see downloads");return;}
            if(nativeOpen || inPip)return;
            nativeOpen=true;
            if(mediaTab!=null)mediaCmd("pause");
            updatePip();
            try { startActivityForResult(new Intent(this,DownloadLibrary.class),43); }
            catch(RuntimeException e){nativeOpen=false;updatePip();toast("Downloads unavailable");}
        }
        else if ("exit".equals(a)) {
            saveSession();
            if (on("clear_on_exit", false)) { exiting = true; clearData(true, true, true); }
            finish();
        }
    }
}
