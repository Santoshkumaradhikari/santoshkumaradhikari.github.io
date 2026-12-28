package np.com.santoshkumaradhikari.radio;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.webkit.JavascriptInterface;
import android.webkit.DownloadListener;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Nepal Radio & Patro: the website's /app/ page (Radio and Patro tabs) in a WebView,
 * plus a bridge so the radio plays through RadioService (background play, notification, widgets).
 */
public class MainActivity extends Activity {
    public static final String VERSION = "1.6.2";
    static final String HOME = "https://santoshkumaradhikari.com.np/app/";

    static MainActivity live;
    WebView web;
    boolean started = false;

    public static PendingIntent open(Context c, String tab, int code) {
        Intent i = new Intent(c, MainActivity.class);
        i.putExtra("tab", tab);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(c, code, i, fl);
    }

    /** Tell the page what the player is doing (it shows the same state as the notification). */
    public static void emit(final String type, final String arg) {
        final MainActivity a = live;
        if (a == null || a.web == null) return;
        a.runOnUiThread(new Runnable() {
            public void run() {
                if (a.web == null) return;
                String js = "window.NRP_event&&NRP_event(" + q(type) + "," + (arg == null ? "null" : q(arg)) + ")";
                try { a.web.evaluateJavascript(js, null); } catch (Exception ignored) { }
            }
        });
    }

    static String q(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 0x20 || c == 0x2028 || c == 0x2029) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        safeStart = CrashLog.starting(this);      // the last start did not finish: skip optional start-up work
        live = this;
        getWindow().setStatusBarColor(0xFFC8102E);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setUserAgentString(s.getUserAgentString() + " NepalRadioPatro/" + VERSION);
        web.addJavascriptInterface(new Bridge(), "NRPApp");
        web.setWebViewClient(new Client());
        // Pages saved on the phone also serve the radio page's own service worker
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
                    @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r) {
                        return OfflineStore.intercept(MainActivity.this, r.getUrl(), false);
                    }
                });
            } catch (Exception ignored) { }
        }
        web.setWebChromeClient(new WebChromeClient());
        // The web view cannot save files: hand downloads (for example app APKs) to the phone's browser
        web.setDownloadListener(new DownloadListener() {
            @Override public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
                // A radio stream is played by the app's own player, never handed to another app.
                if (isStream(url, mime)) { note("Stations play inside the app. Tap play on the station."); return; }
                openOutside(url);
            }
        });
        setContentView(web);
        // Discard only the retired app-lock credentials on upgrade.
        getSharedPreferences("applock", MODE_PRIVATE).edit().clear().apply();
        String tab = getIntent() == null ? null : getIntent().getStringExtra("tab");
        web.loadUrl(HOME + ("patro".equals(tab) ? "#patro" : "radio".equals(tab) ? "#radio" : ""));
        offerCrashReport();
        if (safeStart) return;                    // safe start: the rest waits until the next normal start
        try { askNotifications(); } catch (Throwable e) { problem("notification permission", e); }
        try { DateNotify.refresh(this); } catch (Throwable e) { problem("date notification", e); }
        try { MorningNotify.schedule(this); } catch (Throwable e) { problem("morning notification", e); }
        new Thread(new Runnable() { public void run() { try { DailyData.refresh(MainActivity.this); } catch (Throwable ignored) { } } }).start();
        try { Widgets.updateAll(this); } catch (Throwable e) { problem("widgets", e); }
    }

    boolean safeStart = false;

    @Override
    protected void onResume() {
        super.onResume();
        // On screen for 2 seconds: this start worked (see CrashLog.starting)
        if (web != null) web.postDelayed(new Runnable() { public void run() { CrashLog.started(MainActivity.this); } }, 2000);
        if (web != null) try { web.evaluateJavascript("window.paintBat&&paintBat()", null); } catch (Throwable ignored) { }   // back from Android's battery page
    }

    void problem(String where, Throwable e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        CrashLog.note(this, where + ": " + sw);
    }

    /** Offers to copy the report of the last crash (kept on the phone only). */
    void offerCrashReport() {
        final String r = CrashLog.fresh(this, VERSION);
        if (r == null) return;
        CrashLog.shown(this, r);                  // Later: not asked again for this crash
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Radio Patro closed unexpectedly")
                    .setMessage("Please take a screenshot of this message and send it to the developer, or tap Copy report.\n\n"
                            + "स्क्रिनसट लिएर पठाउनुहोस्।\n\n" + CrashLog.summary(r))
                    .setPositiveButton("Copy report", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) {
                            try {
                                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Radio Patro crash report", r));
                                android.widget.Toast.makeText(MainActivity.this, "Report copied. Paste it in a message to the developer.", android.widget.Toast.LENGTH_LONG).show();
                            } catch (Exception ignored) { }
                            CrashLog.clear(MainActivity.this);
                        }
                    })
                    .setNeutralButton("Delete", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) { CrashLog.clear(MainActivity.this); }
                    })
                    .setNegativeButton("Later", null)
                    .show();
        } catch (Exception ignored) { }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String tab = i == null ? null : i.getStringExtra("tab");
        if (web != null && ("patro".equals(tab) || "radio".equals(tab))) {
            web.evaluateJavascript("window.show&&show('" + tab + "')", null);
        }
    }


    @Override
    protected void onStart() {
        super.onStart();
        live = this;
        if (!safeStart) try { OfflineStore.refresh(this); } catch (Throwable e) { problem("offline pages", e); }      // save newer copies of the pages when online (at most every 30 minutes)
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Background play switched off: stop the radio when the app is hidden or the screen goes off.
        if (!Patro.prefs(this).getBoolean("bg_play", true) && RadioService.inst != null && RadioService.active() && !isChangingConfigurations()) {
            RadioService.stopNow();
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        if (live == this) live = null;
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }

    void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            SharedPreferences p = Patro.prefs(this);
            if (!p.getBoolean("asked_notif", false)) {
                p.edit().putBoolean("asked_notif", true).apply();
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        DateNotify.refresh(this);
        emit("settings", null);
    }

    boolean notifAllowed() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) return false;
        if (Build.VERSION.SDK_INT >= 24) {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            return nm.areNotificationsEnabled();
        }
        return true;
    }

    /** Called from the web pages as window.NRPApp.* */
    public class Bridge {
        /** 2 (1.6.0): adds lastError() and the "linkfail" event. Pages written for 1 keep working.
         *  3 (1.6.2): also plays the http streams of the stations SitePolicy lists. */
        @JavascriptInterface public int api() { return 3; }
        /** Why the last link failed: "timeout", "network", "format", "server" or "" */
        @JavascriptInterface public String lastError() { return RadioService.lastError; }
        @JavascriptInterface public String version() { return VERSION; }

        /** Play a station: one line (see Station.parse) and the link to start with. */
        @JavascriptInterface public void playStation(String line, int link) {
            if (!SitePolicy.stationLine(line) || link < -1) return;
            Intent i = RadioService.cmd(MainActivity.this, RadioService.A_PLAY);
            i.putExtra("station", line);
            i.putExtra("link", link);
            RadioService.send(MainActivity.this, i);
        }

        @JavascriptInterface public void stop() {
            runOnUiThread(new Runnable() { public void run() { RadioService.stopNow(); } });
        }

        @JavascriptInterface public void next() { RadioService.send(MainActivity.this, RadioService.cmd(MainActivity.this, RadioService.A_NEXT)); }
        @JavascriptInterface public void prev() { RadioService.send(MainActivity.this, RadioService.cmd(MainActivity.this, RadioService.A_PREV)); }
        @JavascriptInterface public void setVolume(float v) { if (!Float.isNaN(v) && !Float.isInfinite(v)) RadioService.setVolume(v); }

        /** The list the page is showing, so Next and Previous work from the notification and widget. */
        @JavascriptInterface public void setStations(String text) { String good = SitePolicy.stationList(text); if (good.length() > 0) Station.saveList(MainActivity.this, good); }

        /** "state|stationId|link|sleepMinutesLeft" */
        @JavascriptInterface public String state() {
            Station s = RadioService.cur;
            long left = RadioService.sleepAt > 0 ? Math.max(1, (RadioService.sleepAt - System.currentTimeMillis() + 59999) / 60000) : 0;
            return RadioService.state + "|" + (s == null ? "" : s.id) + "|" + RadioService.link + "|" + left;
        }

        @JavascriptInterface public void setSleep(int min) {
            Intent i = RadioService.cmd(MainActivity.this, RadioService.A_SLEEP);
            i.putExtra("min", Math.max(0, Math.min(720, min)));
            if (RadioService.active()) RadioService.send(MainActivity.this, i);
        }

        /** Settings: bg_play (default on), date_notif (default on), nepal_time (default off). */
        @JavascriptInterface public boolean getBool(String key, boolean def) { return SitePolicy.preference(key) ? Patro.prefs(MainActivity.this).getBoolean(key, def) : def; }

        @JavascriptInterface public void setBool(String key, boolean v) {
            if (!SitePolicy.preference(key)) return;
            Patro.prefs(MainActivity.this).edit().putBoolean(key, v).apply();
            runOnUiThread(new Runnable() { public void run() { DateNotify.refresh(MainActivity.this); Widgets.updateAll(MainActivity.this); MorningNotify.schedule(MainActivity.this); } });
        }

        // ---- morning notification and "My days" from the Patro page ----
        @JavascriptInterface public void setMyDays(String json) {
            if (json == null || json.length() > 20000) return;
            try { new org.json.JSONArray(json); } catch (org.json.JSONException bad) { return; }
            Patro.prefs(MainActivity.this).edit().putString("my_days", json).apply();
        }
        @JavascriptInterface public String getMyDays() { return Patro.prefs(MainActivity.this).getString("my_days", "[]"); }
        @JavascriptInterface public int morningHour() { return MorningNotify.hour(MainActivity.this); }
        @JavascriptInterface public void setMorningHour(int h) {
            Patro.prefs(MainActivity.this).edit().putInt("morning_hour", Math.max(4, Math.min(10, h))).apply();
            MorningNotify.schedule(MainActivity.this);
        }
        @JavascriptInterface public void testMorning() {
            try { DailyData.refresh(MainActivity.this); } catch (Throwable ignored) { }      // this runs on the page's thread, not the screen's
            runOnUiThread(new Runnable() { public void run() {
                if (!notifAllowed()) { askNotifications(); return; }
                boolean was = MorningNotify.on(MainActivity.this);
                if (!was) Patro.prefs(MainActivity.this).edit().putBoolean("morning_notif", true).commit();
                MorningNotify.show(MainActivity.this);
                if (!was) Patro.prefs(MainActivity.this).edit().putBoolean("morning_notif", false).commit();
            } });
        }

        @JavascriptInterface public boolean notificationsAllowed() { return notifAllowed(); }

        @JavascriptInterface public void openNotificationSettings() {
            Intent i;
            if (Build.VERSION.SDK_INT >= 26) {
                i = new Intent("android.settings.APP_NOTIFICATION_SETTINGS");
                i.putExtra("android.provider.extra.APP_PACKAGE", getPackageName());
            } else {
                i = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName()));
            }
            try { startActivity(i); } catch (Exception ignored) { }
        }

        @JavascriptInterface public boolean batteryFree() {
            if (Build.VERSION.SDK_INT < 23) return true;
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm.isIgnoringBatteryOptimizations(getPackageName());
        }

        /** Ask Android to let the radio run in the background without being stopped to save battery. */
        @JavascriptInterface public void openBattery() {
            if (Build.VERSION.SDK_INT < 23) return;
            try {
                startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); } catch (Exception ignored) { }
            }
        }

        /** Battery saver back on: Android lets only you do this, in the app's own settings page (Battery → Optimised). */
        @JavascriptInterface public void openAppBattery() {
            try {
                startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
                runOnUiThread(new Runnable() { public void run() {
                    android.widget.Toast.makeText(MainActivity.this, "Tap Battery, then choose Optimised · Battery थिचेर Optimised छान्नुहोस्", android.widget.Toast.LENGTH_LONG).show();
                } });
            } catch (Exception e) {
                try { startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS")); } catch (Exception ignored) { }
            }
        }

        /** Put a widget on the home screen (Android 8 and newer, on launchers that allow it). */
        @JavascriptInterface public boolean pinWidget(String kind) {
            if (Build.VERSION.SDK_INT < 26 || !java.util.Arrays.asList("today", "strip", "month", "events", "radio").contains(kind)) return false;
            Class<?> c = Widgets.provider(kind);
            if (c == null) return false;
            AppWidgetManager m = AppWidgetManager.getInstance(MainActivity.this);
            if (!m.isRequestPinAppWidgetSupported()) return false;
            return m.requestPinAppWidget(new ComponentName(MainActivity.this, c), null, null);
        }
    }

    /** A live audio stream (by type or address): these play through RadioService only. */
    static boolean isStream(String url, String mime) {
        if (mime != null && (mime.startsWith("audio/") || mime.contains("mpegurl") || mime.contains("ogg"))) return true;
        if (url == null) return false;
        Uri u = Uri.parse(url.toLowerCase());
        String p = u.getPath() == null ? "" : u.getPath();
        if (p.endsWith(".mp3") || p.endsWith(".aac") || p.endsWith(".m3u8") || p.endsWith(".m3u") || p.endsWith(".pls") || p.endsWith(".ogg")) return true;
        if (p.equals("/;") || p.startsWith("/;stream") || p.endsWith("/stream") || p.startsWith("/stream/")) return true;
        String h = u.getHost() == null ? "" : u.getHost();
        return h.endsWith("zeno.fm") || h.endsWith("zenolive.com") || h.endsWith("surfernetwork.com") || h.startsWith("stream.") || h.startsWith("live.itech");
    }

    void note(final String text) {
        runOnUiThread(new Runnable() { public void run() {
            try { android.widget.Toast.makeText(MainActivity.this, text, android.widget.Toast.LENGTH_SHORT).show(); } catch (Exception ignored) { }
        } });
    }

    /** Opens a link in the phone's own browser (other websites, and downloads such as APK files). */
    void openOutside(String url) {
        if (!SitePolicy.outside(url)) return;
        if (StationPanel.maybeShow(this, url)) return;     // a listed station page opens in the in-app station panel
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) {
            try { android.widget.Toast.makeText(this, "No browser found to open this link", android.widget.Toast.LENGTH_LONG).show(); } catch (Exception ignored) { }
        }
    }

    class Client extends WebViewClient {
        /** App, radio list and Nepali Patro open from the copy on the phone: instant, and they work offline. */
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest r) {
            // Another website never opens in a frame here: it could use the app's own functions.
            String accept = r.getRequestHeaders() == null ? null : r.getRequestHeaders().get("Accept");
            if (!SitePolicy.own(r.getUrl().toString()) && (r.isForMainFrame() || (accept != null && accept.contains("text/html"))))
                return new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0]));
            return OfflineStore.intercept(MainActivity.this, r.getUrl(), r.isForMainFrame());
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
            return route(view, r.getUrl().toString(), r.hasGesture() || r.isRedirect(), r.isForMainFrame());
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return route(view, url, true, true);      // Android 6 and older: no tap information
        }

        /**
         * The app's own pages load here. A station page you tap opens in the station panel (1.5.5), and other
         * websites open in the phone's browser only when you tapped a link. Automatic jumps (a failing stream,
         * a redirect, a script) are stopped, and radio streams never leave the app.
         */
        boolean route(WebView view, String url, boolean tapped, boolean main) {
            String path = Uri.parse(url).getPath();
            boolean apk = path != null && path.toLowerCase().endsWith(".apk");
            if (!apk && SitePolicy.own(url)) return false;
            String safe = apk ? null : SitePolicy.upgraded(url);       // http:// or www. form of the website
            if (safe != null) { if (main) view.loadUrl(safe); return true; }
            if (isStream(url, null)) { note("Stations play inside the app."); return true; }
            if (!tapped && !apk) return true;
            openOutside(url);
            return true;
        }
    }
}
