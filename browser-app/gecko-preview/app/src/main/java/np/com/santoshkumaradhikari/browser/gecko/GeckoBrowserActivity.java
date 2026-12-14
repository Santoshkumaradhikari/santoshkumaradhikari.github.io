package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.Rational;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ContentValues;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.app.PictureInPictureParams;

import androidx.browser.customtabs.CustomTabsIntent;

import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.StorageController;
import org.mozilla.geckoview.PictureInPictureController;
import org.mozilla.geckoview.WebResponse;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.io.InputStream;
import java.io.OutputStream;

/** Isolated engine preview. Does not yet claim parity with the WebView release. */
public final class GeckoBrowserActivity extends Activity {
    private static final int RED = Color.rgb(200, 16, 46);
    private static final int INK = Color.rgb(20, 24, 36);
    private static final int BAR = Color.WHITE;
    private static final String HOME = "https://santoshkumaradhikari.com.np/browser/";

    private static final class BrowserTab {
        final GeckoSession session;
        final GeckoView view;
        String title = "New tab";
        String uri = "";
        boolean canGoBack;
        boolean attached;
        final boolean privateMode;
        BrowserTab(Context context, boolean privateMode, boolean trackingProtection) {
            this.privateMode = privateMode;
            session = new GeckoSession(new GeckoSessionSettings.Builder()
                    .allowJavascript(true).usePrivateMode(privateMode)
                    .useTrackingProtection(trackingProtection).build());
            view = new GeckoView(context);
        }
    }

    private GeckoRuntime runtime;
    private final List<BrowserTab> tabs = new ArrayList<>();
    private BrowserTab current;
    private EditText address;
    private TextView tabCount;
    private ProgressBar progress;
    private FrameLayout content;
    private View toolbar;
    private LinearLayout bottomBar;
    private SharedPreferences prefs;
    private boolean trackingProtection;
    private GeckoSession pipOwner;
    private GeckoSession pipSession;
    private GeckoView pipView;
    private boolean inPip;
    private boolean fullscreen;
    private int priorSystemUi;
    private GeckoSession.PermissionDelegate.Callback androidPermissionCallback;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("nepal_gecko_browser", MODE_PRIVATE);
        trackingProtection = prefs.getBoolean("tracking_protection", true);
        runtime = GeckoRuntime.create(this, new GeckoRuntimeSettings.Builder()
                .globalPrivacyControlEnabled(true).build());
        buildChrome();
        addTab(getIntent() != null ? getIntent().getDataString() : null, false);
    }

    private void buildChrome() {
        setContentView(R.layout.main);
        address = findViewById(R.id.url);
        tabCount = findViewById(R.id.b_tabs);
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);
        toolbar = findViewById(R.id.bar);
        // This preview has not ported Shields; hiding the production shield avoids a false claim.
        findViewById(R.id.b_shield).setVisibility(View.GONE);
        findViewById(R.id.b_pip).setVisibility(View.GONE);
        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                navigate(address.getText().toString());
                ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(), 0);
                address.clearFocus(); return true;
            }
            return false;
        });
        tabCount.setOnClickListener(v -> showTabs());
        findViewById(R.id.b_menu).setOnClickListener(v -> showMenu());
        LinearLayout root = findViewById(R.id.main);
        bottomBar = new LinearLayout(this);
        bottomBar.setGravity(Gravity.CENTER); bottomBar.setBackgroundColor(Color.WHITE);
        root.addView(bottomBar, new LinearLayout.LayoutParams(-1, dp(52)));
        addBottomButton(bottomBar, "‹", () -> { if (current != null) current.session.goBack(); });
        addBottomButton(bottomBar, "›", () -> { if (current != null) current.session.goForward(); });
        addBottomButton(bottomBar, "⌂", () -> navigate(HOME));
        addBottomButton(bottomBar, "+", () -> addTab(null, false));
        addBottomButton(bottomBar, "↻", () -> { if (current != null) current.session.reload(); });
        findViewById(R.id.b_pip).setVisibility(View.GONE);
        findViewById(R.id.b_pip).setOnClickListener(v -> {
            if (current != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                current.session.getSessionPictureInPicture().request();
        });
    }

    private void addBottomButton(LinearLayout row, String label, Runnable action) {
        TextView b = new TextView(this); b.setText(label); b.setTextSize(22); b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(INK); b.setGravity(Gravity.CENTER); b.setContentDescription(label);
        row.addView(b, new LinearLayout.LayoutParams(0, -1, 1)); b.setOnClickListener(v -> action.run());
    }
    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private void addTab(String initial) { addTab(initial, false); }

    private void addTab(String initial, boolean privateMode) {
        BrowserTab tab = new BrowserTab(this, privateMode, trackingProtection);
        tab.session.open(runtime);
        tab.session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override public void onProgressChange(GeckoSession session, int value) {
                if (tab != current) return;
                progress.setProgress(value);
                progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        tab.session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override public void onCanGoBack(GeckoSession session, boolean value) {
                tab.canGoBack = value;
            }
            @Override public void onLocationChange(GeckoSession session, String uri, List<GeckoSession.PermissionDelegate.ContentPermission> perms, Boolean gesture) {
                tab.uri = uri == null ? "" : uri;
                if (!tab.privateMode) record("history", tab.title, tab.uri, 100);
                if (tab == current) setAddress(tab.uri);
            }
            @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession session, GeckoSession.NavigationDelegate.LoadRequest request) {
                Uri uri = Uri.parse(request.uri);
                String host = uri.getHost();
                if (host != null && (host.equalsIgnoreCase("accounts.google.com") || host.endsWith(".accounts.google.com"))) {
                    try { new CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(GeckoBrowserActivity.this, uri); }
                    catch (Exception e) { Toast.makeText(GeckoBrowserActivity.this, "Open a supported browser to continue sign-in", Toast.LENGTH_LONG).show(); }
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                String scheme = uri.getScheme();
                if (scheme != null && !(scheme.equals("http") || scheme.equals("https") || scheme.equals("about") || scheme.equals("data"))) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (Exception ignored) { }
                    return GeckoResult.fromValue(AllowOrDeny.DENY);
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW);
            }
        });
        tab.session.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override public void onTitleChange(GeckoSession session, String title) {
                tab.title = (title == null || title.isBlank()) ? tab.uri : title;
                if (!tab.privateMode) record("history", tab.title, tab.uri, 100);
                if (tab == current) setTitle(tab.title);
            }
            @Override public void onExternalResponse(GeckoSession session, WebResponse response) {
                saveResponse(response);
            }
            @Override public void onFullScreen(GeckoSession session, boolean active) {
                if (tab == current) setFullscreen(active);
            }
        });
        tab.session.setPictureInPictureDelegate(new PictureInPictureController.SessionPictureInPicture.Delegate() {
            @Override public void onPictureInPictureAvailable(GeckoSession session) {
                if (tab == current && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    findViewById(R.id.b_pip).setVisibility(View.VISIBLE);
            }
            @Override public void onEnterPictureInPicture(GeckoSession session, String token,
                    PictureInPictureController.VideoDetails details) {
                openPip(tab, token, details);
            }
            @Override public void onExitPictureInPicture(GeckoSession session) { closePip(true); }
        });
        tab.session.setPermissionDelegate(new GeckoSession.PermissionDelegate() {
            @Override public void onAndroidPermissionsRequest(GeckoSession session, String[] permissions,
                    GeckoSession.PermissionDelegate.Callback callback) {
                if (permissions == null || permissions.length == 0) { callback.grant(); return; }
                boolean granted = true;
                for (String permission : permissions)
                    if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) granted = false;
                if (granted) callback.grant();
                else {
                    androidPermissionCallback = callback;
                    requestPermissions(permissions, 721);
                }
            }

            @Override public GeckoResult<Integer> onContentPermissionRequest(GeckoSession session,
                    GeckoSession.PermissionDelegate.ContentPermission permission) {
                if (permission.value != GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT)
                    return GeckoResult.fromValue(permission.value);
                // Do not disable protection by granting Gecko's per-site tracker exception.
                if (permission.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING)
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                if (permission.privateMode && permission.permission == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE)
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY);
                GeckoResult<Integer> result = new GeckoResult<>(new Handler(Looper.getMainLooper()));
                String label = permissionLabel(permission.permission);
                AlertDialog prompt = new AlertDialog.Builder(GeckoBrowserActivity.this)
                        .setTitle("Allow " + label + "?")
                        .setMessage(Uri.parse(permission.uri).getHost() + " wants to use " + label.toLowerCase(Locale.ROOT) + ".")
                        .setNegativeButton("Block", (d, w) -> result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY))
                        .setPositiveButton("Allow", (d, w) -> result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW))
                        .create();
                prompt.setOnShowListener(d -> permission.notifyShown());
                prompt.show();
                return result;
            }

            @Override public void onMediaPermissionRequest(GeckoSession session, String uri,
                    GeckoSession.PermissionDelegate.MediaSource[] video,
                    GeckoSession.PermissionDelegate.MediaSource[] audio,
                    GeckoSession.PermissionDelegate.MediaCallback callback) {
                String host = Uri.parse(uri).getHost();
                String resources = (video != null && video.length > 0 ? "camera" : "")
                        + ((video != null && video.length > 0 && audio != null && audio.length > 0) ? " and " : "")
                        + (audio != null && audio.length > 0 ? "microphone" : "");
                if (resources.isEmpty()) { callback.reject(); return; }
                new AlertDialog.Builder(GeckoBrowserActivity.this).setTitle("Allow camera or microphone?")
                        .setMessage(host + " wants to use your " + resources + ".")
                        .setNegativeButton("Block", (d, w) -> callback.reject())
                        .setPositiveButton("Allow", (d, w) -> callback.grant(
                                video != null && video.length > 0 ? video[0] : null,
                                audio != null && audio.length > 0 ? audio[0] : null)).show();
            }
        });
        tabs.add(tab); select(tab);
        String target = cleanAddress(initial);
        if (target != null) tab.session.loadUri(target);
    }

    private void select(BrowserTab tab) {
        if (current != null) current.session.setActive(false);
        current = tab; current.session.setActive(true);
        content.removeAllViews();
        if (current.view.getParent() != null) ((android.view.ViewGroup)current.view.getParent()).removeView(current.view);
        if (!current.attached) { current.view.setSession(current.session); current.attached = true; }
        content.addView(current.view, new FrameLayout.LayoutParams(-1, -1));
        tabCount.setText((current.privateMode ? "◉" : "") + tabs.size());
        setAddress(current.uri); setTitle(current.title);
    }

    private void showTabs() {
        String[] labels = new String[tabs.size() + 1];
        for (int i = 0; i < tabs.size(); i++) labels[i] = (i == tabs.indexOf(current) ? "✓  " : "")
                + (tabs.get(i).privateMode ? "Private · " : "") + tabs.get(i).title;
        labels[tabs.size()] = "+  New tab";
        new AlertDialog.Builder(this).setTitle("Open tabs").setItems(labels, (d, which) -> {
            if (which == tabs.size()) addTab(null, false); else select(tabs.get(which));
        }).setNegativeButton("Close current", (d, w) -> closeCurrent()).show();
    }

    private void closeCurrent() {
        if (current == null) return;
        BrowserTab old = current; tabs.remove(old); content.removeView(old.view);
        if (old.attached) old.view.releaseSession();
        old.session.close();
        if (tabs.isEmpty()) addTab(null, false); else select(tabs.get(tabs.size() - 1));
    }

    private void showMenu() {
        String[] items = {"New tab", "New private tab", "Add bookmark", "Bookmarks", "History", "Find in page",
                trackingProtection ? "Tracking protection: On" : "Tracking protection: Off",
                "Clear browsing data", "Share page", "Open in full browser", "About this preview"};
        new AlertDialog.Builder(this).setItems(items, (d, which) -> {
            if (which == 0) addTab(null, false);
            else if (which == 1) addTab(null, true);
            else if (which == 2) addBookmark();
            else if (which == 3) showSaved("bookmarks");
            else if (which == 4) showSaved("history");
            else if (which == 5) findInPage();
            else if (which == 6) toggleTrackingProtection();
            else if (which == 7) confirmClearData();
            else if (which == 8) sharePage();
            else if (which == 9 && current != null && !current.uri.isEmpty()) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(current.uri))); } catch (Exception ignored) { }
            } else if (which == 10) new AlertDialog.Builder(this).setMessage("GeckoView engine preview. Many Nepal Browser features are still being ported; this is not the production release.").setPositiveButton("OK", null).show();
        }).show();
    }

    private JSONArray records(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private void record(String key, String title, String uri, int max) {
        if (uri == null || !(uri.startsWith("http://") || uri.startsWith("https://"))) return;
        JSONArray old = records(key), next = new JSONArray();
        try {
            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item != null && !uri.equals(item.optString("url"))) next.put(item);
            }
            JSONObject item = new JSONObject(); item.put("title", title == null ? uri : title); item.put("url", uri);
            next = prepend(item, next, max);
            prefs.edit().putString(key, next.toString()).apply();
        } catch (Exception ignored) { }
    }

    private JSONArray prepend(JSONObject first, JSONArray rest, int max) {
        JSONArray out = new JSONArray(); out.put(first);
        for (int i = 0; i < rest.length() && out.length() < max; i++) out.put(rest.opt(i));
        return out;
    }

    private void addBookmark() {
        if (current == null || current.uri.isEmpty()) { toast("Open a page first"); return; }
        record("bookmarks", current.title, current.uri, 500);
        toast("Bookmark saved");
    }

    private void showSaved(String key) {
        JSONArray data = records(key);
        if (data.length() == 0) { toast(key.equals("history") ? "No saved history yet" : "No bookmarks yet"); return; }
        String[] labels = new String[data.length()];
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            labels[i] = item == null ? "" : item.optString("title", item.optString("url"));
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle(key.equals("history") ? "History" : "Bookmarks")
                .setItems(labels, (d, which) -> {
                    JSONObject item = data.optJSONObject(which);
                    if (item != null && current != null) current.session.loadUri(item.optString("url"));
                }).setNegativeButton("Close", null);
        if (key.equals("history")) dialog.setNeutralButton("Clear", (d, w) -> {
            prefs.edit().remove("history").apply(); toast("History cleared");
        });
        dialog.show();
    }

    private void findInPage() {
        if (current == null) return;
        EditText input = new EditText(this); input.setSingleLine(true); input.setHint("Find on this page");
        new AlertDialog.Builder(this).setTitle("Find in page").setView(input)
                .setPositiveButton("Find", (d, w) -> current.session.getFinder().find(input.getText().toString(), GeckoSession.FINDER_FIND_FORWARD))
                .setNegativeButton("Cancel", null).show();
    }

    private void toggleTrackingProtection() {
        trackingProtection = !trackingProtection;
        prefs.edit().putBoolean("tracking_protection", trackingProtection).apply();
        for (BrowserTab tab : tabs) tab.session.getSettings().setUseTrackingProtection(trackingProtection);
        toast(trackingProtection ? "Tracking protection on" : "Tracking protection off");
    }

    private String permissionLabel(int permission) {
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION) return "Location";
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) return "Notifications";
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE) return "Persistent site storage";
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS) return "Protected media playback";
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS) return "Local network access";
        if (permission == GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS) return "Local device access";
        return "This site permission";
    }

    private void sharePage() {
        if (current == null || current.uri.isEmpty()) return;
        Intent share = new Intent(Intent.ACTION_SEND); share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, current.uri); startActivity(Intent.createChooser(share, "Share page"));
    }

    private void saveResponse(WebResponse response) {
        String filename = "download";
        String disposition = response.headers == null ? null : response.headers.get("content-disposition");
        if (disposition != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)filename\\*?=(?:UTF-8''|\\\")?([^;\\\"]+)").matcher(disposition);
            if (m.find()) filename = Uri.decode(m.group(1).trim().replace("\\\"", ""));
        }
        if ("download".equals(filename)) {
            String path = Uri.parse(response.uri).getLastPathSegment();
            if (path != null && !path.isEmpty()) filename = path;
        }
        filename = filename.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (filename.isEmpty() || filename.equals(".") || filename.equals("..")) filename = "download";
        final String safeName = filename;
        final InputStream body = response.body;
        if (body == null) { toast("This download could not be saved by the preview"); return; }
        new AlertDialog.Builder(this).setTitle("Download file?").setMessage(safeName)
                .setNegativeButton("Cancel", (d, w) -> closeQuietly(body))
                .setPositiveButton("Download", (d, w) -> writeDownload(body, safeName, response.headers == null ? null : response.headers.get("content-type")))
                .setOnCancelListener(d -> closeQuietly(body)).show();
    }

    private void writeDownload(InputStream body, String name, String mime) {
        new Thread(() -> {
            Uri destination = null;
            try {
                OutputStream out;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    values.put(MediaStore.Downloads.MIME_TYPE, mime == null ? "application/octet-stream" : mime.split(";")[0]);
                    values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Nepal Browser");
                    values.put(MediaStore.Downloads.IS_PENDING, 1);
                    destination = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (destination == null) throw new IllegalStateException("Could not create download");
                    out = getContentResolver().openOutputStream(destination, "w");
                } else {
                    java.io.File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    if (dir == null || (!dir.exists() && !dir.mkdirs())) throw new IllegalStateException("Download folder unavailable");
                    java.io.File file = new java.io.File(dir, name);
                    out = new java.io.FileOutputStream(file);
                    destination = Uri.fromFile(file);
                }
                if (out == null) throw new IllegalStateException("Could not open download destination");
                try (InputStream input = body; OutputStream output = out) {
                    byte[] buffer = new byte[32768]; int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues done = new ContentValues(); done.put(MediaStore.Downloads.IS_PENDING, 0);
                    getContentResolver().update(destination, done, null, null);
                }
                runOnUiThread(() -> toast("Saved to Downloads/Nepal Browser/" + name));
            } catch (Exception e) {
                if (destination != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) getContentResolver().delete(destination, null, null);
                closeQuietly(body);
                runOnUiThread(() -> toast("Download failed"));
            }
        }, "gecko-download").start();
    }

    private void closeQuietly(InputStream stream) { try { stream.close(); } catch (Exception ignored) { } }

    private void confirmClearData() {
        new AlertDialog.Builder(this).setTitle("Clear browsing data?")
                .setMessage("This closes all tabs and requests GeckoView to delete cookies, site data, caches, permissions and history. Bookmarks and downloads are kept.")
                .setNegativeButton("Cancel", null).setPositiveButton("Clear", (d, w) -> clearData()).show();
    }

    private void clearData() {
        content.removeAllViews();
        for (BrowserTab tab : tabs) {
            if (tab.attached) { tab.view.releaseSession(); tab.attached = false; }
            if (tab.session.isOpen()) tab.session.close();
        }
        tabs.clear(); current = null;
        prefs.edit().remove("history").apply();
        runtime.getStorageController().clearData(StorageController.ClearFlags.ALL).then(ignored -> {
            runOnUiThread(() -> { toast("Browsing data cleared"); addTab(null, false); });
            return null;
        }, error -> {
            runOnUiThread(() -> { toast("Could not clear all browsing data"); addTab(null, false); });
            return null;
        });
    }

    private void openPip(BrowserTab owner, String token, PictureInPictureController.VideoDetails details) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || token == null || token.isEmpty()) return;
        if (pipOwner != null && pipOwner != owner.session) closePip(true);
        try {
            pipOwner = owner.session;
            pipOwner.getSessionPictureInPicture().setKeepActive(true);
            pipSession = new GeckoSession(new GeckoSessionSettings.Builder()
                    .pictureInPictureToken(token).allowJavascript(true).build());
            pipSession.open(runtime);
            pipView = new GeckoView(this);
            pipView.setSession(pipSession);
            content.removeAllViews();
            content.addView(pipView, new FrameLayout.LayoutParams(-1, -1));
            toolbar.setVisibility(View.GONE); progress.setVisibility(View.GONE); bottomBar.setVisibility(View.GONE);
            int width = details == null ? 16 : Math.max(1, details.videoWidth);
            int height = details == null ? 9 : Math.max(1, details.videoHeight);
            double ratio = Math.max(0.418, Math.min(2.39, (double)width / height));
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational((int)Math.round(ratio * 1000), 1000)).build();
            enterPictureInPictureMode(params);
        } catch (Exception e) { closePip(true); toast("Picture-in-picture could not start"); }
    }

    private void closePip(boolean informGecko) {
        GeckoSession owner = pipOwner;
        if (pipView != null && pipView.getParent() != null) ((android.view.ViewGroup)pipView.getParent()).removeView(pipView);
        if (pipView != null) pipView.releaseSession();
        if (pipSession != null && pipSession.isOpen()) pipSession.close();
        pipSession = null; pipView = null; pipOwner = null; inPip = false;
        toolbar.setVisibility(View.VISIBLE); progress.setVisibility(View.GONE); bottomBar.setVisibility(View.VISIBLE);
        if (owner != null) {
            owner.getSessionPictureInPicture().setKeepActive(false);
            if (informGecko) owner.getSessionPictureInPicture().exit();
        }
        if (current != null) {
            content.removeAllViews();
            if (current.view.getParent() != null) ((android.view.ViewGroup)current.view.getParent()).removeView(current.view);
            content.addView(current.view, new FrameLayout.LayoutParams(-1, -1));
            current.session.setActive(true);
        }
    }

    private void setFullscreen(boolean active) {
        if (fullscreen == active) return;
        fullscreen = active;
        if (active) {
            priorSystemUi = getWindow().getDecorView().getSystemUiVisibility();
            toolbar.setVisibility(View.GONE); progress.setVisibility(View.GONE); bottomBar.setVisibility(View.GONE);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(priorSystemUi);
            toolbar.setVisibility(View.VISIBLE); bottomBar.setVisibility(View.VISIBLE);
        }
    }

    @Override public void onPictureInPictureModeChanged(boolean active, android.content.res.Configuration config) {
        super.onPictureInPictureModeChanged(active, config);
        inPip = active;
        if (!active && pipOwner != null) closePip(true);
    }

    private void navigate(String text) {
        if (current == null) return;
        String uri = cleanAddress(text);
        if (uri != null) current.session.loadUri(uri);
    }

    private String cleanAddress(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String value = text.trim();
        if (value.matches("(?i)^https?://.*")) return value;
        if (value.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) return value;
        if (value.contains(" ") || !value.contains(".")) return "https://www.google.com/search?q=" + Uri.encode(value);
        return "https://" + value;
    }

    private void setAddress(String value) {
        if (value == null || value.equals("about:blank")) address.setText(""); else address.setText(value);
    }
    private void setTitle(String value) { super.setTitle((value == null || value.isEmpty() ? "Nepal Browser" : value) + " · Gecko Preview"); }
    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_SHORT).show(); }

    @Override public void onBackPressed() {
        if (current != null && current.canGoBack) current.session.goBack(); else super.onBackPressed();
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != 721 || androidPermissionCallback == null) return;
        boolean granted = grantResults.length > 0;
        for (int value : grantResults) if (value != android.content.pm.PackageManager.PERMISSION_GRANTED) granted = false;
        if (granted) androidPermissionCallback.grant(); else androidPermissionCallback.reject();
        androidPermissionCallback = null;
    }
    @Override protected void onResume() { super.onResume(); if (current != null) current.session.setActive(true); }
    @Override protected void onPause() {
        boolean pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        if (current != null && !pip) current.session.setActive(false);
        super.onPause();
    }
    @Override protected void onDestroy() {
        for (BrowserTab tab : tabs) {
            if (tab.attached) { tab.view.releaseSession(); tab.attached = false; }
            if (tab.session.isOpen()) tab.session.close();
        }
        if (pipView != null) pipView.releaseSession();
        if (pipSession != null && pipSession.isOpen()) pipSession.close();
        tabs.clear(); super.onDestroy();
    }
}
