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
import org.mozilla.geckoview.WebResponse;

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
 * Web pages render in Mozilla GeckoView. Features GeckoView cannot yet provide are hidden, not faked.
 */
public final class GeckoBrowserActivity extends Activity {
    static final String VERSION = "0.2.0 · GeckoView preview";
    private static final String PANEL = "file:///android_asset/ui/panel.html";
    private static final String RELEASES = "https://santoshkumaradhikari.com.np/browser/#gecko-versions";
    private static final int REQ_PERMS = 721, REQ_VOICE = 722, REQ_FILE = 723;

    /** One browser tab: a Gecko session plus the state the shared panel reads. */
    private final class Tab {
        GeckoSession session;
        GeckoView view;
        String title = "New tab", url = "", host, pending;
        boolean home = true, priv, canBack, canFwd, desktop, scriptsOff, attached, mediaActive, playing;
        final AtomicLong blocked = new AtomicLong();
        final LinkedHashSet<String> reasons = new LinkedHashSet<>();
        String report() {
            if (reasons.isEmpty()) return "";
            StringBuilder b = new StringBuilder();
            for (String r : reasons) b.append(r).append('\n');
            return b.toString().trim();
        }
    }

    private GeckoRuntime runtime;
    private final List<Tab> tabs = new ArrayList<>();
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
    private GeckoSession pipOwner, pipSession;
    private GeckoView pipView;
    private boolean inPip, fullscreen;
    private int priorSystemUi;
    private GeckoSession.PermissionDelegate.Callback androidPermissionCallback;
    private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> fileResult;
    private GeckoSession.PromptDelegate.FilePrompt filePrompt;

    // ================= lifecycle =================

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("nepal_gecko_browser", MODE_PRIVATE);
        level = Math.max(0, Math.min(2, prefs.getInt("level", 1)));
        statBlocked = prefs.getLong("stat_blocked", 0); statPopups = prefs.getLong("stat_popups", 0);
        statHttps = prefs.getLong("stat_https", 0); statParams = prefs.getLong("stat_params", 0);
        runtime = GeckoRuntime.create(this, new GeckoRuntimeSettings.Builder()
                .contentBlocking(new ContentBlocking.Settings.Builder().build())
                .automaticFontSizeAdjustment(false)
                .globalPrivacyControlEnabled(on("gpc", true))
                .build());
        applyRuntime();
        buildChrome();
        makePanel();
        refreshToday();
        String launch = getIntent() == null ? null : getIntent().getDataString();
        if (!restoreSession() || launch != null) newTab(launch, false);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String data = intent == null ? null : intent.getDataString();
        if (data != null) newTab(data, false);
    }

    @Override protected void onResume() {
        super.onResume();
        if (cur != null) cur.session.setActive(true);
        if (panelReady) panel.evaluateJavascript("window.paintBat&&paintBat()", null);
    }

    @Override protected void onPause() {
        boolean pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        if (cur != null && !pip) cur.session.setActive(false);
        saveSession(); saveStats();
        super.onPause();
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (cur == null || !cur.playing || !on("pip", true) || (cur.priv && !on("private_pip", false))) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try { cur.session.getSessionPictureInPicture().request(); } catch (Throwable ignored) { }
        }
    }

    @Override protected void onDestroy() {
        for (Tab t : tabs) closeSession(t);
        if (pipView != null) pipView.releaseSession();
        if (pipSession != null && pipSession.isOpen()) pipSession.close();
        tabs.clear();
        if (panel != null) { try { panel.destroy(); } catch (Throwable ignored) { } }
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (fullscreen && cur != null) { cur.session.exitFullScreen(); return; }
        if (panel.getVisibility() == View.VISIBLE && !"home".equals(panelMode)) { hidePanel(); return; }
        if (url.hasFocus()) { hideKeyboard(); return; }
        if (cur == null) { moveTaskToBack(true); return; }
        if (!cur.home && cur.canBack) { cur.session.goBack(); return; }
        if (!cur.home) { goHome(cur); return; }
        if (tabs.size() > 1) { closeTab(cur); return; }
        moveTaskToBack(true);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        updateBar();
    }

    // ================= chrome (same layout as the WebView release) =================

    private void buildChrome() {
        setContentView(R.layout.main);
        main = findViewById(R.id.main);
        bar = findViewById(R.id.bar);
        url = findViewById(R.id.url);
        tabsBtn = findViewById(R.id.b_tabs);
        count = findViewById(R.id.t_count);
        shieldBtn = findViewById(R.id.b_shield);
        pipBtn = findViewById(R.id.b_pip);
        menuBtn = findViewById(R.id.b_menu);
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);

        shieldBtn.setOnClickListener(v -> showPanel("shields"));
        tabsBtn.setOnClickListener(v -> showPanel("tabs"));
        menuBtn.setOnClickListener(v -> showPanel("menu"));
        pipBtn.setOnClickListener(v -> requestPip());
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
        if (!fullscreen)
            getWindow().getDecorView().setSystemUiVisibility(!cur.priv && !night ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        url.setHint(cur.priv ? "Private tab · search or address" : "Search or type an address");
        url.setTextColor(getColor(cur.priv ? R.color.ink_private : R.color.ink));
        url.setHintTextColor(getColor(cur.priv ? R.color.muted_private : R.color.muted));
        long b = cur.blocked.get();
        count.setText(b > 0 ? (b > 99 ? "99+" : String.valueOf(b)) : "");
        count.setVisibility(b > 0 ? View.VISIBLE : View.GONE);
        shieldBtn.setAlpha(level > 0 && siteOn(cur.host) ? 1f : 0.45f);
        pipBtn.setVisibility(cur.mediaActive && !cur.home ? View.VISIBLE : View.GONE);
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
        panelReady = false;
        panel = new WebView(this);
        panel.setBackgroundColor(0);
        WebSettings ps = panel.getSettings();
        ps.setJavaScriptEnabled(true);
        ps.setDomStorageEnabled(true);
        ps.setAllowFileAccess(true);
        ps.setAllowContentAccess(false);
        panel.addJavascriptInterface(new Bridge(), "NB");
        panel.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith("file:///android_asset/")) return false;
                go(u);
                return true;
            }
            @Override public void onPageFinished(WebView v, String u) {
                panelReady = true;
                if (pendingMode != null) { String m = pendingMode; pendingMode = null; showPanel(m); }
            }
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                boolean shown = panel.getVisibility() == View.VISIBLE;
                String mode = panelMode;
                content.removeView(panel);
                try { panel.destroy(); } catch (Throwable ignored) { }
                makePanel();
                if (shown && mode.length() > 0) pendingMode = mode;
                return true;
            }
        });
        panel.setVisibility(View.GONE);
        content.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        panel.loadUrl(PANEL);
    }

    private void showPanel(String mode) {
        if (!"suggest".equals(mode)) hideKeyboard();
        panelMode = mode;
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
        panel.setLayoutParams(new FrameLayout.LayoutParams(-1, find ? (int) (64 * d) : -1, find ? Gravity.BOTTOM : Gravity.TOP));
    }

    private void hidePanel() {
        if ("find".equals(panelMode) && cur != null) cur.session.getFinder().clear();
        if (cur != null && cur.home) { if (!"home".equals(panelMode)) showPanel("home"); return; }
        panelMode = "";
        secureWindow();
        panel.setVisibility(View.GONE);
    }

    private void notifyPanel() {
        if (panel != null && panel.getVisibility() == View.VISIBLE && panelReady)
            panel.evaluateJavascript("window.UI&&UI.refresh()", null);
    }

    private void secureWindow() {
        boolean secure = cur != null && cur.priv;
        if ("tabs".equals(panelMode)) for (Tab t : tabs) if (t.priv) secure = true;
        if (secure) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void suggest(String text) {
        if (text.isEmpty()) {
            if ("suggest".equals(panelMode)) { panelMode = ""; if (cur != null && cur.home) showPanel("home"); else panel.setVisibility(View.GONE); }
            return;
        }
        panelMode = "suggest";
        layoutPanel();
        panel.bringToFront();
        panel.setVisibility(View.VISIBLE);
        if (panelReady) panel.evaluateJavascript("window.UI&&UI.suggest(" + q(text) + ")", null);
    }

    // ================= tabs =================

    private Tab newTab(String target, boolean priv) {
        Tab t = makeTab(priv, true);
        tabs.add(t);
        select(t);
        String u = target == null ? null : address(target);
        if (u != null) load(t, u); else showPanel("home");
        return t;
    }

    private Tab makeTab(boolean priv, boolean open) {
        Tab t = new Tab();
        t.priv = priv;
        t.session = new GeckoSession(new GeckoSessionSettings.Builder()
                .usePrivateMode(priv)
                .useTrackingProtection(level > 0)
                .allowJavascript(on("js", true))
                .build());
        delegates(t);
        if (open) t.session.open(runtime);
        return t;
    }

    private void select(Tab t) {
        if (t == null) return;
        if (cur != null && cur != t) cur.session.setActive(false);
        cur = t;
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View v = content.getChildAt(i);
            if (v instanceof GeckoView) content.removeViewAt(i);
        }
        if (t.view == null) t.view = new GeckoView(this);
        if (!t.attached) { t.view.setSession(t.session); t.attached = true; }
        if (t.view.getParent() != null) ((ViewGroup) t.view.getParent()).removeView(t.view);
        content.addView(t.view, 0, new FrameLayout.LayoutParams(-1, -1));
        t.session.setActive(true);
        if (t.pending != null) { String p = t.pending; t.pending = null; load(t, p); }
        updateBar();
        if (t.home) showPanel("home");
        else if ("home".equals(panelMode) || "tabs".equals(panelMode)) { panelMode = ""; panel.setVisibility(View.GONE); }
        secureWindow();
        updateScreenOn();
        saveSession();
    }

    private void closeTab(Tab t) {
        int i = tabs.indexOf(t);
        if (i < 0) return;
        if (!t.priv && !t.home && on("recent_tabs", on("save_history", true))) {
            closed.add(0, new String[]{t.url, t.title});
            while (closed.size() > 10) closed.remove(closed.size() - 1);
        }
        tabs.remove(i);
        if (t.view != null) content.removeView(t.view);
        closeSession(t);
        if (tabs.isEmpty()) { cur = null; newTab(null, false); }
        else if (t == cur) { cur = null; select(tabs.get(Math.max(0, i - 1))); }
        else updateBar();
        saveSession();
    }

    private void closeSession(Tab t) {
        try { if (t.attached && t.view != null) t.view.releaseSession(); } catch (Throwable ignored) { }
        t.attached = false;
        try { if (t.session.isOpen()) t.session.close(); } catch (Throwable ignored) { }
    }

    private void load(Tab t, String u) {
        t.home = false;
        t.url = u;
        t.host = host(u);
        t.session.getSettings().setUseTrackingProtection(level > 0 && siteOn(t.host));
        t.session.loadUri(u);
        if (t == cur) { hideKeyboard(); if (panel.getVisibility() == View.VISIBLE && !"find".equals(panelMode)) { panelMode = ""; panel.setVisibility(View.GONE); } updateBar(); }
    }

    private void goHome(Tab t) {
        t.home = true; t.title = "New tab"; t.url = ""; t.host = null;
        t.session.loadUri("about:blank");
        if (t == cur) { updateBar(); showPanel("home"); }
    }

    private void go(String input) {
        String target = address(input);
        if (target == null) return;
        hideKeyboard();
        if (target.matches("(?i)^[a-z][a-z0-9+.-]*:.*") && !target.matches("(?i)^(https?|about|data):.*")) { openOutside(target); return; }
        if (cur == null) { newTab(target, false); return; }
        load(cur, target);
    }

    private String address(String text) {
        if (text == null) return null;
        String s = text.trim();
        if (s.isEmpty()) return null;
        if (s.matches("(?i)^(https?|about|data):.*")) return s;
        if (s.matches("(?i)^[a-z][a-z0-9+.-]*:.*") && !s.matches("(?i)^[a-z0-9.-]+:\\d+.*")) return s;
        if (!s.contains(" ") && (s.matches("^[^\\s.]+(\\.[^\\s.]+)+(/.*)?$") || s.startsWith("localhost")))
            return (on("https_first", true) ? "https://" : "http://") + s;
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
        if ("ecosia".equals(engine)) return "https://www.ecosia.org/search?q=" + e;
        return "https://duckduckgo.com/?q=" + e;
    }

    private void openOutside(String u) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
        catch (Exception e) { toast("No app can open this link"); }
    }

    // ================= Gecko delegates =================

    private void delegates(Tab t) {
        t.session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override public void onPageStart(GeckoSession s, String u) {
                t.blocked.set(0); t.reasons.clear();
                if (t == cur) { progress.setVisibility(View.VISIBLE); progress.setProgress(5); updateBar(); }
            }
            @Override public void onProgressChange(GeckoSession s, int value) {
                if (t != cur) return;
                progress.setProgress(value);
                progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public void onPageStop(GeckoSession s, boolean success) {
                if (t == cur) progress.setVisibility(View.GONE);
                if (!t.priv && !t.home && on("save_history", true)) record("history", t.title, t.url, 2000);
            }
        });
        t.session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override public void onCanGoBack(GeckoSession s, boolean v) { t.canBack = v; }
            @Override public void onCanGoForward(GeckoSession s, boolean v) { t.canFwd = v; }
            @Override public void onLocationChange(GeckoSession s, String u, List<GeckoSession.PermissionDelegate.ContentPermission> perms, Boolean gesture) {
                if (u == null || u.equals("about:blank")) { if (t == cur) updateBar(); return; }
                t.home = false;
                t.url = u;
                String h = host(u);
                if (h != null && !h.equals(t.host)) {
                    t.host = h;
                    t.session.getSettings().setUseTrackingProtection(level > 0 && siteOn(h));
                }
                if (t == cur) { updateBar(); if ("home".equals(panelMode)) { panelMode = ""; panel.setVisibility(View.GONE); } }
                saveSession();
            }
            @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest r) {
                Uri uri = Uri.parse(r.uri);
                String h = uri.getHost();
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                if (h != null && (h.equalsIgnoreCase("accounts.google.com") || h.endsWith(".accounts.google.com"))) {
                    try { new CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(GeckoBrowserActivity.this, uri); }
                    catch (Exception e) { toast("Open a supported browser to continue sign-in"); }
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                if (!(scheme.equals("http") || scheme.equals("https") || scheme.equals("about") || scheme.equals("data")
                        || scheme.equals("blob") || scheme.equals("moz-extension") || scheme.equals("resource"))) {
                    openOutside(r.uri);
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                if (r.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT && !r.isRedirect) {
                    if (on("strip_tracking", true) && (scheme.equals("http") || scheme.equals("https"))) {
                        String clean = UrlCleaner.clean(r.uri);
                        if (clean != null) {
                            statParams++;
                            ui.post(() -> s.loadUri(clean));
                            return GeckoResult.fromValue(AllowOrDeny.DENY);
                        }
                    }
                    if (scheme.equals("http") && on("https_first", true) && h != null && !isLocal(h)) statHttps++;
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW);
            }
            @Override public GeckoResult<GeckoSession> onNewSession(GeckoSession s, String u) {
                Tab child = makeTab(t.priv, false);
                child.home = false; child.url = u; child.host = host(u);
                tabs.add(tabs.indexOf(t) + 1, child);
                ui.post(() -> select(child));
                return GeckoResult.fromValue(child.session);
            }
        });
        t.session.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override public void onTitleChange(GeckoSession s, String title) {
                t.title = (title == null || title.trim().isEmpty()) ? t.url : title;
            }
            @Override public void onExternalResponse(GeckoSession s, WebResponse response) { saveResponse(response, t.priv); }
            @Override public void onFullScreen(GeckoSession s, boolean active) { if (t == cur) setFullscreen(active); }
            @Override public void onCloseRequest(GeckoSession s) { closeTab(t); }
            @Override public void onContextMenu(GeckoSession s, int x, int y, ContextElement e) {
                if (t != cur) return;
                ctxLink = e.linkUri;
                ctxImage = e.type == ContextElement.TYPE_IMAGE ? e.srcUri : null;
                if (ctxLink == null && ctxImage == null) return;
                panelMode = "ctx";
                layoutPanel();
                panel.bringToFront();
                panel.setVisibility(View.VISIBLE);
                if (panelReady) panel.evaluateJavascript("window.UI&&UI.ctx(" + q(ctxLink == null ? "" : ctxLink) + "," + q(ctxImage == null ? "" : ctxImage) + ")", null);
            }
            @Override public void onCrash(GeckoSession s) { recover(t); }
            @Override public void onKill(GeckoSession s) { recover(t); }
        });
        t.session.setContentBlockingDelegate(new ContentBlocking.Delegate() {
            @Override public void onContentBlocked(GeckoSession s, ContentBlocking.BlockEvent e) {
                long n = t.blocked.incrementAndGet();
                statBlocked++;
                String h = host(e.uri);
                synchronized (t.reasons) {
                    if (h != null && t.reasons.size() < 20) t.reasons.add(h + " · " + category(e));
                }
                if (t == cur) ui.post(() -> {
                    count.setText(n > 99 ? "99+" : String.valueOf(n));
                    count.setVisibility(View.VISIBLE);
                    if ("shields".equals(panelMode)) notifyPanel();
                });
            }
        });
        t.session.setMediaSessionDelegate(new MediaSession.Delegate() {
            @Override public void onActivated(GeckoSession s, MediaSession m) { t.mediaActive = true; if (t == cur) updateBar(); }
            @Override public void onDeactivated(GeckoSession s, MediaSession m) { t.mediaActive = false; t.playing = false; updateScreenOn(); if (t == cur) updateBar(); }
            @Override public void onPlay(GeckoSession s, MediaSession m) { t.playing = true; t.mediaActive = true; updateScreenOn(); if (t == cur) updateBar(); }
            @Override public void onPause(GeckoSession s, MediaSession m) { t.playing = false; updateScreenOn(); }
            @Override public void onStop(GeckoSession s, MediaSession m) { t.playing = false; updateScreenOn(); }
        });
        t.session.setPictureInPictureDelegate(new PictureInPictureController.SessionPictureInPicture.Delegate() {
            @Override public void onEnterPictureInPicture(GeckoSession s, String token) { openPip(t, token); }
            @Override public void onExitPictureInPicture(GeckoSession s) { closePip(true); }
        });
        t.session.setPermissionDelegate(permissions());
        t.session.setPromptDelegate(new Prompts());
    }

    private void recover(Tab t) {
        String u = t.home ? null : t.url;
        boolean wasCur = t == cur;
        closeSession(t);
        int i = tabs.indexOf(t);
        if (i < 0) return;
        Tab n = makeTab(t.priv, true);
        tabs.set(i, n);
        if (t.view != null) content.removeView(t.view);
        if (u != null) { n.home = false; n.url = u; n.host = host(u); n.pending = u; }
        if (wasCur) { cur = null; select(n); toast("The page stopped. It was reloaded."); }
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
        if (e.getCookieBehaviorCategory() != 0) return "cross-site cookie";
        return "tracker";
    }

    private GeckoSession.PermissionDelegate permissions() {
        return new GeckoSession.PermissionDelegate() {
            @Override public void onAndroidPermissionsRequest(GeckoSession session, String[] perms, Callback callback) {
                if (perms == null || perms.length == 0) { callback.grant(); return; }
                boolean granted = true;
                for (String p : perms) if (checkSelfPermission(p) != android.content.pm.PackageManager.PERMISSION_GRANTED) granted = false;
                if (granted) callback.grant();
                else { androidPermissionCallback = callback; requestPermissions(perms, REQ_PERMS); }
            }

            @Override public GeckoResult<Integer> onContentPermissionRequest(GeckoSession session, ContentPermission p) {
                if (p.permission == PERMISSION_AUTOPLAY_AUDIBLE)
                    return GeckoResult.fromValue(on("no_autoplay", true) ? ContentPermission.VALUE_DENY : ContentPermission.VALUE_ALLOW);
                if (p.permission == PERMISSION_AUTOPLAY_INAUDIBLE)
                    return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW);
                if (p.value != ContentPermission.VALUE_PROMPT) return GeckoResult.fromValue(p.value);
                if (p.permission == PERMISSION_TRACKING) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                if (p.privateMode && p.permission == PERMISSION_PERSISTENT_STORAGE) return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                GeckoResult<Integer> result = new GeckoResult<>(ui);
                String label = permissionLabel(p.permission);
                AlertDialog prompt = new AlertDialog.Builder(GeckoBrowserActivity.this)
                        .setTitle("Allow " + label + "?")
                        .setMessage(Uri.parse(p.uri).getHost() + " wants to use " + label.toLowerCase(Locale.ROOT) + ".")
                        .setNegativeButton("Block", (d, w) -> result.complete(ContentPermission.VALUE_DENY))
                        .setPositiveButton("Allow", (d, w) -> result.complete(ContentPermission.VALUE_ALLOW))
                        .setOnCancelListener(d -> result.complete(ContentPermission.VALUE_DENY))
                        .create();
                prompt.setOnShowListener(d -> p.notifyShown());
                prompt.show();
                return result;
            }

            @Override public void onMediaPermissionRequest(GeckoSession session, String uri, MediaSource[] video, MediaSource[] audio, MediaCallback callback) {
                String host = Uri.parse(uri).getHost();
                boolean v = video != null && video.length > 0, a = audio != null && audio.length > 0;
                if (!v && !a) { callback.reject(); return; }
                String what = (v ? "camera" : "") + (v && a ? " and " : "") + (a ? "microphone" : "");
                new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle("Allow camera or microphone?")
                        .setMessage(host + " wants to use your " + what + ".")
                        .setNegativeButton("Block", (d, w) -> callback.reject())
                        .setOnCancelListener(d -> callback.reject())
                        .setPositiveButton("Allow", (d, w) -> callback.grant(v ? video[0] : null, a ? audio[0] : null)).show();
            }
        };
    }

    private static String permissionLabel(int p) {
        if (p == GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION) return "Location";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) return "Notifications";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE) return "Persistent site storage";
        if (p == GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS) return "Protected media playback";
        return "This site permission";
    }

    /** Page dialogs: alerts, confirms, text input, select lists, pop-ups and file pickers. */
    private final class Prompts implements GeckoSession.PromptDelegate {
        @Override public GeckoResult<PromptResponse> onAlertPrompt(GeckoSession s, AlertPrompt p) {
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle(p.title).setMessage(p.message)
                    .setPositiveButton("OK", (d, w) -> r.complete(p.dismiss()))
                    .setOnCancelListener(d -> r.complete(p.dismiss())).show();
            return r;
        }
        @Override public GeckoResult<PromptResponse> onButtonPrompt(GeckoSession s, ButtonPrompt p) {
            GeckoResult<PromptResponse> r = new GeckoResult<>(ui);
            new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle(p.title).setMessage(p.message)
                    .setPositiveButton("OK", (d, w) -> r.complete(p.confirm(ButtonPrompt.Type.POSITIVE)))
                    .setNegativeButton("Cancel", (d, w) -> r.complete(p.confirm(ButtonPrompt.Type.NEGATIVE)))
                    .setOnCancelListener(d -> r.complete(p.dismiss())).show();
            return r;
        }
        @Override public GeckoResult<PromptResponse> onTextPrompt(GeckoSession s, TextPrompt p) {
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
                statPopups++;
                toast("Pop-up blocked");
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
        super.onActivityResult(req, res, data);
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
        if (requestCode != REQ_PERMS || androidPermissionCallback == null) return;
        boolean granted = grantResults.length > 0;
        for (int v : grantResults) if (v != android.content.pm.PackageManager.PERMISSION_GRANTED) granted = false;
        if (granted) androidPermissionCallback.grant(); else androidPermissionCallback.reject();
        androidPermissionCallback = null;
    }

    // ================= settings → Gecko =================

    private boolean on(String key, boolean def) { return prefs.getBoolean(key, def); }

    private void applyRuntime() {
        GeckoRuntimeSettings s = runtime.getSettings();
        ContentBlocking.Settings cb = s.getContentBlocking();
        if (level <= 0) {
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.NONE);
            cb.setAntiTracking(ContentBlocking.AntiTracking.NONE);
            cb.setStrictSocialTrackingProtection(false);
        } else if (level == 1) {
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT);
            cb.setAntiTracking(ContentBlocking.AntiTracking.DEFAULT | ContentBlocking.AntiTracking.STP
                    | ContentBlocking.AntiTracking.CRYPTOMINING | ContentBlocking.AntiTracking.FINGERPRINTING);
            cb.setStrictSocialTrackingProtection(false);
        } else {
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT);
            cb.setAntiTracking(ContentBlocking.AntiTracking.STRICT | ContentBlocking.AntiTracking.STP);
            cb.setStrictSocialTrackingProtection(true);
        }
        int cookies = on("block_3p", true) ? ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                : level > 0 ? ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS : ContentBlocking.CookieBehavior.ACCEPT_ALL;
        cb.setCookieBehavior(cookies);
        cb.setCookieBehaviorPrivateMode(on("block_3p", true) || level > 0 ? ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS : ContentBlocking.CookieBehavior.ACCEPT_ALL);
        cb.setSafeBrowsing(on("safe_browsing", true) ? ContentBlocking.SafeBrowsing.DEFAULT : ContentBlocking.SafeBrowsing.NONE);
        cb.setQueryParameterStrippingEnabled(on("strip_tracking", true));
        cb.setQueryParameterStrippingPrivateBrowsingEnabled(on("strip_tracking", true));
        s.setGlobalPrivacyControl(on("gpc", true));
        s.setJavaScriptEnabled(on("js", true));
        s.setAllowInsecureConnections(on("https_first", true) ? GeckoRuntimeSettings.HTTPS_ONLY : GeckoRuntimeSettings.ALLOW_ALL);
        s.setPreferredColorScheme(on("dark_pages", true) ? GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM : GeckoRuntimeSettings.COLOR_SCHEME_LIGHT);
        s.setAutomaticFontSizeAdjustment(false);
        s.setFontSizeFactor(Math.max(50, Math.min(200, prefs.getInt("text_zoom", 100))) / 100f);
        s.setForceUserScalableEnabled(on("zoom_all", false));
    }

    private boolean siteOn(String h) {
        if (h == null) return true;
        return !prefs.getStringSet("shields_off", new java.util.HashSet<>()).contains(base(h));
    }

    private void setSite(String h, boolean onNow) {
        java.util.Set<String> off = new java.util.HashSet<>(prefs.getStringSet("shields_off", new java.util.HashSet<>()));
        if (onNow) off.remove(base(h)); else off.add(base(h));
        prefs.edit().putStringSet("shields_off", off).apply();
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
            for (int i = 0; i < old.length() && next.length() < max; i++) {
                JSONObject o = old.optJSONObject(i);
                if (o != null && !u.equals(o.optString("url"))) next.put(o);
            }
            prefs.edit().putString(key, next.toString()).apply();
        } catch (Exception ignored) { }
    }

    private void removeRow(String key, String u) {
        JSONArray old = rows(key), next = new JSONArray();
        for (int i = 0; i < old.length(); i++) { JSONObject o = old.optJSONObject(i); if (o != null && !o.optString("url").equals(u)) next.put(o); }
        prefs.edit().putString(key, next.toString()).apply();
    }

    private void saveStats() {
        prefs.edit().putLong("stat_blocked", statBlocked).putLong("stat_popups", statPopups)
                .putLong("stat_https", statHttps).putLong("stat_params", statParams).apply();
    }

    private void saveSession() {
        if (prefs == null) return;
        if (!on("restore_tabs", on("save_history", true))) { prefs.edit().remove("session").apply(); return; }
        StringBuilder b = new StringBuilder();
        int selected = 0, index = 0;
        for (Tab t : tabs) {
            if (t.priv || t.home || t.url.isEmpty()) continue;
            if (t == cur) selected = index;
            b.append(t.url).append('\n');
            index++;
        }
        prefs.edit().putString("session", b.toString()).putInt("session_index", selected).apply();
    }

    private boolean restoreSession() {
        if (!on("restore_tabs", on("save_history", true))) return false;
        String s = prefs.getString("session", "");
        if (s.trim().isEmpty()) return false;
        String[] urls = s.trim().split("\n");
        int sel = Math.max(0, Math.min(urls.length - 1, prefs.getInt("session_index", 0)));
        for (String u : urls) {
            if (!(u.startsWith("http://") || u.startsWith("https://"))) continue;
            Tab t = makeTab(false, true);
            t.home = false; t.url = u; t.host = host(u); t.title = u; t.pending = u;
            tabs.add(t);
        }
        if (tabs.isEmpty()) return false;
        select(tabs.get(Math.min(sel, tabs.size() - 1)));
        return true;
    }

    private void clearData(boolean cookies, boolean cache, boolean history) {
        long flags = 0;
        if (cookies) flags |= StorageController.ClearFlags.COOKIES | StorageController.ClearFlags.AUTH_SESSIONS | StorageController.ClearFlags.DOM_STORAGES;
        if (cache) flags |= StorageController.ClearFlags.ALL_CACHES;
        if (history) {
            prefs.edit().remove("history").apply();
            closed.clear();
            for (Tab t : tabs) t.session.purgeHistory();
        }
        if (flags == 0) { toast("History cleared"); notifyPanel(); return; }
        runtime.getStorageController().clearData(flags).then(v -> { ui.post(() -> toast("Browsing data cleared")); return null; },
                e -> { ui.post(() -> toast("Could not clear all browsing data")); return null; });
    }

    private void burn() {
        content.removeAllViews();
        for (Tab t : tabs) closeSession(t);
        tabs.clear(); cur = null; closed.clear();
        content.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        prefs.edit().remove("history").remove("bookmarks").remove("session").apply();
        runtime.getStorageController().clearData(StorageController.ClearFlags.ALL).then(v -> {
            ui.post(() -> { toast("All browsing data deleted"); newTab(null, false); }); return null;
        }, e -> { ui.post(() -> { toast("Could not delete all browsing data"); newTab(null, false); }); return null; });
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

    private void saveResponse(WebResponse response, boolean priv) {
        if (priv) { toast("Downloads are blocked in private tabs"); closeQuietly(response.body); return; }
        String filename = null;
        String disposition = response.headers == null ? null : response.headers.get("content-disposition");
        if (disposition == null && response.headers != null) disposition = response.headers.get("Content-Disposition");
        if (disposition != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)filename\\*?=(?:UTF-8'')?\"?([^;\"]+)").matcher(disposition);
            if (m.find()) filename = Uri.decode(m.group(1).trim());
        }
        if (filename == null) filename = Uri.parse(response.uri).getLastPathSegment();
        String mime = header(response, "content-type");
        long total = -1;
        try { String len = header(response, "content-length"); if (len != null) total = Long.parseLong(len.trim()); } catch (Exception ignored) { }
        final String name = safeName(filename);
        final InputStream body = response.body;
        if (body == null) { toast("This download could not be saved"); return; }
        final long size = total;
        new AlertDialog.Builder(this).setTitle("Download file?").setMessage(name + (size > 0 ? "\n" + Downloads.bytes(size) : ""))
                .setNegativeButton("Cancel", (d, w) -> closeQuietly(body))
                .setPositiveButton("Download", (d, w) -> writeDownload(body, name, mime, size))
                .setOnCancelListener(d -> closeQuietly(body)).show();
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

    private void writeDownload(InputStream body, String name, String mime, long total) {
        String type = mime == null ? "application/octet-stream" : mime.split(";")[0].trim();
        DownloadStore.Entry entry = DownloadStore.start(this, name, type, total);
        toast("Downloading " + name);
        new Thread(() -> {
            Uri dest = null;
            try {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, name);
                values.put(MediaStore.Downloads.MIME_TYPE, type);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Nepal Browser");
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                dest = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (dest == null) throw new IllegalStateException("Storage unavailable");
                try (InputStream in = body; OutputStream out = getContentResolver().openOutputStream(dest, "w")) {
                    if (out == null) throw new IllegalStateException("Storage unavailable");
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) != -1) {
                        if (entry.cancel) throw new InterruptedException("Cancelled");
                        out.write(buf, 0, n);
                        entry.done += n;
                    }
                }
                ContentValues done = new ContentValues(); done.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(dest, done, null, null);
                entry.uri = dest.toString(); entry.total = entry.done; entry.state = DownloadManager.STATUS_SUCCESSFUL;
                DownloadStore.finish(this, entry);
                ui.post(() -> toast("Saved to Downloads/Nepal Browser/" + name));
            } catch (Throwable e) {
                if (dest != null) { try { getContentResolver().delete(dest, null, null); } catch (Throwable ignored) { } }
                closeQuietly(body);
                entry.state = DownloadManager.STATUS_FAILED;
                entry.error = entry.cancel ? "Cancelled" : (e.getMessage() == null ? "Download failed" : e.getMessage());
                DownloadStore.finish(this, entry);
                ui.post(() -> toast(entry.cancel ? "Download cancelled" : "Download failed"));
            }
        }, "gecko-download").start();
    }

    private void downloadPicture(String src) {
        if (src == null || !(src.startsWith("http://") || src.startsWith("https://"))) { toast("This picture cannot be saved"); return; }
        if (cur != null && cur.priv) { toast("Downloads are blocked in private tabs"); return; }
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(src).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) NepalBrowserGecko");
                if (c.getResponseCode() / 100 != 2) throw new IllegalStateException();
                String name = safeName(Uri.parse(src).getLastPathSegment());
                InputStream in = c.getInputStream();
                String type = c.getContentType();
                long len = c.getContentLengthLong();
                ui.post(() -> writeDownload(in, name, type, len));
            } catch (Throwable e) { ui.post(() -> toast("Could not download the picture")); }
        }, "gecko-picture").start();
    }

    private static void closeQuietly(InputStream s) { try { if (s != null) s.close(); } catch (Exception ignored) { } }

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

    private void requestPip() {
        if (cur == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        try { cur.session.getSessionPictureInPicture().request(); } catch (Throwable e) { toast("Play a video first"); }
    }

    private void openPip(Tab owner, String token) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || token == null || token.isEmpty()) return;
        if (pipOwner != null && pipOwner != owner.session) closePip(true);
        try {
            pipOwner = owner.session;
            pipOwner.getSessionPictureInPicture().setKeepActive(true);
            pipSession = new GeckoSession(new GeckoSessionSettings.Builder().pictureInPictureToken(token).allowJavascript(true).build());
            pipSession.open(runtime);
            pipView = new GeckoView(this);
            pipView.setSession(pipSession);
            content.addView(pipView, new FrameLayout.LayoutParams(-1, -1));
            pipView.bringToFront();
            bar.setVisibility(View.GONE); progress.setVisibility(View.GONE);
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
        } catch (Exception e) { closePip(true); toast("Picture-in-picture could not start"); }
    }

    private void closePip(boolean informGecko) {
        GeckoSession owner = pipOwner;
        if (pipView != null && pipView.getParent() != null) ((ViewGroup) pipView.getParent()).removeView(pipView);
        if (pipView != null) pipView.releaseSession();
        if (pipSession != null && pipSession.isOpen()) pipSession.close();
        pipSession = null; pipView = null; pipOwner = null; inPip = false;
        if (!fullscreen) bar.setVisibility(View.VISIBLE);
        if (owner != null) {
            owner.getSessionPictureInPicture().setKeepActive(false);
            if (informGecko) owner.getSessionPictureInPicture().exit();
        }
        if (cur != null) cur.session.setActive(true);
    }

    @Override public void onPictureInPictureModeChanged(boolean active, Configuration config) {
        super.onPictureInPictureModeChanged(active, config);
        inPip = active;
        if (!active && pipOwner != null) closePip(true);
    }

    private void setFullscreen(boolean active) {
        if (fullscreen == active) return;
        fullscreen = active;
        View decor = getWindow().getDecorView();
        if (active) {
            hidePanel();
            priorSystemUi = decor.getSystemUiVisibility();
            bar.setVisibility(View.GONE); progress.setVisibility(View.GONE);
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        } else {
            decor.setSystemUiVisibility(priorSystemUi);
            bar.setVisibility(View.VISIBLE);
            updateBar();
        }
    }

    // ================= menu actions =================

    private void doAction(String a) {
        Tab t = cur;
        if (a.startsWith("panel:")) { panelMode = a.substring(6); layoutPanel(); return; }
        switch (a) {
            case "back": hidePanel(); if (t != null && t.canBack) t.session.goBack(); break;
            case "forward": hidePanel(); if (t != null && t.canFwd) t.session.goForward(); break;
            case "reload": hidePanel(); if (t != null && !t.home) t.session.reload(); break;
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
                if (t == null || t.home) return;
                hidePanel();
                load(t, "https://translate.google.com/translate?sl=auto&tl=" + Locale.getDefault().getLanguage() + "&u=" + Uri.encode(t.url));
                break;
            case "print": savePdf(); break;
            case "desktop":
                if (t == null) return;
                t.desktop = !t.desktop;
                t.session.getSettings().setUserAgentMode(t.desktop ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
                t.session.getSettings().setViewportMode(t.desktop ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
                hidePanel();
                if (!t.home) t.session.reload();
                break;
            case "quickadd":
                if (t == null || t.home) return;
                if (has("quick", t.url)) { removeRow("quick", t.url); toast("Removed from quick links"); }
                else { record("quick", t.title, t.url, 16); toast("Added to quick links on the new-tab page"); }
                notifyPanel(); break;
            case "homescreen": hidePanel(); addToHome(); break;
            case "downloads":
                if (t != null && t.priv) { toast("Open a regular tab to see downloads"); return; }
                startActivity(new Intent(this, DownloadLibrary.class)); break;
            case "voice":
                try {
                    startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH), REQ_VOICE);
                } catch (Exception e) { toast("Voice search is not available on this phone"); }
                break;
            case "privatedns":
                try { startActivity(new Intent("android.settings.WIRELESS_SETTINGS")); } catch (Exception e) { toast("Open Settings → Network & internet → Private DNS"); }
                break;
            case "otherbrowser":
                if (t == null || t.home) return;
                try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW, Uri.parse(t.url)), "Open in another browser")); } catch (Exception ignored) { }
                break;
            case "pip": hidePanel(); requestPip(); break;
            case "tabscripts":
                if (t == null || t.home) return;
                if (!on("js", true)) { toast("JavaScript is off globally"); return; }
                t.scriptsOff = !t.scriptsOff;
                t.session.getSettings().setAllowJavascript(!t.scriptsOff);
                hidePanel(); t.session.reload(); break;
            case "checkupdate": newTab(RELEASES, false); break;
            case "exit":
                saveSession(); saveStats();
                if (on("clear_on_exit", false)) clearData(true, true, true);
                finishAndRemoveTask();
                break;
            default: toast("Not available in the GeckoView preview yet");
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
        b.append(",\"tabs\":").append(tabs.size());
        if (t != null) {
            b.append(",\"priv\":").append(t.priv).append(",\"home\":").append(t.home);
            b.append(",\"url\":").append(q(t.home ? "" : t.url)).append(",\"title\":").append(q(t.title));
            b.append(",\"youtubeWatch\":false");
            b.append(",\"host\":").append(q(t.home || t.host == null ? "" : base(t.host)));
            b.append(",\"scriptsOff\":").append(t.scriptsOff).append(",\"extraCookieBlock\":false,\"pausedHere\":false");
            String why; synchronized (t.reasons) { why = t.report(); }
            b.append(",\"why\":").append(q(why));
            b.append(",\"blocked\":").append(t.blocked.get());
            b.append(",\"siteOn\":").append(siteOn(t.host));
            b.append(",\"desktop\":").append(t.desktop).append(",\"canBack\":").append(t.canBack).append(",\"canFwd\":").append(t.canFwd);
            b.append(",\"bookmarked\":").append(!t.home && has("bookmarks", t.url));
            b.append(",\"secure\":").append(t.url.startsWith("https://"));
            b.append(",\"video\":").append(t.mediaActive && !t.home);
            b.append(",\"inQuick\":").append(!t.home && has("quick", t.url));
        }
        b.append(",\"stats\":{\"blocked\":").append(statBlocked).append(",\"popups\":").append(statPopups)
                .append(",\"https\":").append(statHttps).append(",\"params\":").append(statParams).append('}');
        b.append(",\"level\":").append(level);
        b.append(",\"trackerHits\":0,\"trackerCount\":0");
        b.append(",\"lists\":{\"builtin\":0,\"total\":0,\"rules\":0,\"hide\":0,\"busy\":false,\"items\":[]}");
        b.append(",\"set\":{");
        String[] keys = {"strip_tracking", "cosmetic", "https_first", "block_3p", "block_popups", "gpc", "save_history", "clear_on_exit", "dark_pages", "js", "no_autoplay",
                "bar_bottom", "sleep_tabs", "no_images", "pip", "safe_browsing", "bg_play", "keep_screen",
                "dl_button", "auto_rotate", "gestures", "zoom_all", "private_pip", "restore_tabs", "recent_tabs", "yt_header", "pinch_video", "site_fullscreen", "yt_page_zoom", "yt_cards", "yt_sponsors", "strict_windows", "yt_skip", "netflix_mute", "cast_controls", "yt_mute"};
        boolean hist = on("save_history", true);
        boolean[] defs = {true, false, true, true, true, true, true, false, true, true, true, false, true, false, true, true, false, true,
                false, false, false, false, false, hist, hist, false, false, false, false, false, false, false, false, false, false, false};
        for (int i = 0; i < keys.length; i++) b.append(i > 0 ? "," : "").append(q(keys[i])).append(':').append(on(keys[i], defs[i]));
        b.append(",\"engine\":").append(q(prefs.getString("engine", "ddg"))).append(",\"zoom\":").append(prefs.getInt("text_zoom", 100))
                .append(",\"fit\":\"fit\",\"speed\":\"1×\"}");
        b.append(",\"canSave\":false,\"noSaveSite\":false,\"speaking\":false");
        b.append(",\"today\":").append(q(todayText));
        return b.append('}').toString();
    }

    private String tabsJson() {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            if (i > 0) b.append(',');
            b.append("{\"i\":").append(i).append(",\"title\":").append(q(t.home ? "New tab" : (t.title == null || t.title.isEmpty() ? t.url : t.title)))
                    .append(",\"url\":").append(q(t.home ? "" : t.url)).append(",\"priv\":").append(t.priv).append(",\"cur\":").append(t == cur).append('}');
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
        private void run(Runnable r) { ui.post(r); }

        @JavascriptInterface public boolean batteryFree() {
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                return pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
            } catch (Throwable e) { return true; }
        }
        @JavascriptInterface public void openBattery() { }
        @JavascriptInterface public void openAppBattery() { }
        @JavascriptInterface public String state() { return onUi(GeckoBrowserActivity.this::stateJson, "{}"); }
        @JavascriptInterface public String tabs() { return onUi(GeckoBrowserActivity.this::tabsJson, "[]"); }
        @JavascriptInterface public String bookmarks() { return onUi(() -> rows("bookmarks").toString(), "[]"); }
        @JavascriptInterface public String history() { return onUi(() -> rows("history").toString(), "[]"); }
        @JavascriptInterface public String quick() { return onUi(() -> rows("quick").toString(), "[]"); }
        @JavascriptInterface public String offline() { return "[]"; }
        @JavascriptInterface public String closed() { return onUi(GeckoBrowserActivity.this::closedJson, "[]"); }
        @JavascriptInterface public void go(String s) { run(() -> GeckoBrowserActivity.this.go(s)); }
        @JavascriptInterface public void newTab(boolean priv) { run(() -> GeckoBrowserActivity.this.newTab(null, priv)); }
        @JavascriptInterface public void switchTab(int i) { run(() -> { if (i >= 0 && i < GeckoBrowserActivity.this.tabs.size()) { select(GeckoBrowserActivity.this.tabs.get(i)); if (!cur.home) hidePanel(); } }); }
        @JavascriptInterface public void closeTab(int i) { run(() -> { if (i >= 0 && i < GeckoBrowserActivity.this.tabs.size()) GeckoBrowserActivity.this.closeTab(GeckoBrowserActivity.this.tabs.get(i)); notifyPanel(); }); }
        @JavascriptInterface public void closeAll(boolean privOnly) {
            run(() -> { for (Tab t : new ArrayList<>(GeckoBrowserActivity.this.tabs)) if (!privOnly || t.priv) GeckoBrowserActivity.this.closeTab(t); notifyPanel(); });
        }
        @JavascriptInterface public void hide() { run(GeckoBrowserActivity.this::hidePanel); }
        @JavascriptInterface public void focusBar() { run(() -> { url.requestFocus(); InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(url, 0); }); }
        @JavascriptInterface public void action(String a) { run(() -> doAction(a == null ? "" : a)); }
        @JavascriptInterface public void set(String key, boolean v) {
            run(() -> {
                prefs.edit().putBoolean(key, v).apply();
                if (!v && "save_history".equals(key)) { prefs.edit().putBoolean("restore_tabs", false).putBoolean("recent_tabs", false).apply(); notifyPanel(); }
                if (!on("recent_tabs", on("save_history", true))) closed.clear();
                if (!on("restore_tabs", on("save_history", true))) prefs.edit().remove("session").apply();
                applyRuntime();
                if ("js".equals(key)) for (Tab t : GeckoBrowserActivity.this.tabs) t.session.getSettings().setAllowJavascript(v && !t.scriptsOff);
                if ("bar_bottom".equals(key)) placeBar();
                if ("keep_screen".equals(key)) updateScreenOn();
            });
        }
        @JavascriptInterface public void videoFit(String mode) { }
        @JavascriptInterface public void setEngine(String e) { prefs.edit().putString("engine", e).apply(); }
        @JavascriptInterface public void siteShields(boolean onNow) {
            run(() -> {
                if (cur == null || cur.host == null) return;
                setSite(cur.host, onNow);
                for (Tab t : GeckoBrowserActivity.this.tabs) if (t.host != null) t.session.getSettings().setUseTrackingProtection(level > 0 && siteOn(t.host));
                cur.session.reload();
                updateBar();
            });
        }
        @JavascriptInterface public void removeBookmark(String u) { run(() -> removeRow("bookmarks", u)); }
        @JavascriptInterface public void removeHistory(String u) { run(() -> removeRow("history", u)); }
        @JavascriptInterface public void clearData(boolean cookies, boolean cache, boolean history) { run(() -> GeckoBrowserActivity.this.clearData(cookies, cache, history)); }
        @JavascriptInterface public void resetStats() { run(() -> { statBlocked = statPopups = statHttps = statParams = 0; saveStats(); notifyPanel(); }); }
        @JavascriptInterface public void ctx(String what, boolean image) { run(() -> ctxDo(what, image ? ctxImage : ctxLink)); }
        @JavascriptInterface public void quickRemove(String u) { run(() -> removeRow("quick", u)); }
        @JavascriptInterface public void offlineRemove(String u) { }
        @JavascriptInterface public void openOffline(String u) { }
        @JavascriptInterface public void reopen(int i) {
            run(() -> { if (i < 0 || i >= closed.size()) return; String[] c = closed.remove(i); GeckoBrowserActivity.this.newTab(c[0], false); });
        }
        @JavascriptInterface public void setZoom(int z) { run(() -> { prefs.edit().putInt("text_zoom", Math.max(50, Math.min(200, z))).apply(); applyRuntime(); }); }
        @JavascriptInterface public void setLevel(int lv) {
            run(() -> {
                level = Math.max(0, Math.min(2, lv));
                prefs.edit().putInt("level", level).apply();
                applyRuntime();
                for (Tab t : GeckoBrowserActivity.this.tabs) t.session.getSettings().setUseTrackingProtection(level > 0 && siteOn(t.host));
                if (cur != null && !cur.home) cur.session.reload();
                updateBar();
            });
        }
        @JavascriptInterface public void downloadList(String id) { }
        @JavascriptInterface public void rollback(String id) { }
        @JavascriptInterface public void removeList(String id) { }
        @JavascriptInterface public void burn() { run(GeckoBrowserActivity.this::burn); }
        @JavascriptInterface public void find(String s) {
            run(() -> { if (cur == null || cur.home) return; if (s == null || s.isEmpty()) cur.session.getFinder().clear(); else cur.session.getFinder().find(s, 0); });
        }
        @JavascriptInterface public void findNext(boolean fwd) {
            run(() -> { if (cur != null && !cur.home) cur.session.getFinder().find(null, fwd ? 0 : GeckoSession.FINDER_FIND_BACKWARDS); });
        }
        @JavascriptInterface public void findClear() { run(() -> { if (cur != null) cur.session.getFinder().clear(); }); }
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
        return h.equals("localhost") || h.endsWith(".local") || h.matches("^(10|127|192\\.168|172\\.(1[6-9]|2\\d|3[01]))\\..*");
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

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
