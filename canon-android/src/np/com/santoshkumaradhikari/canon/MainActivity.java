package np.com.santoshkumaradhikari.canon;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** One screen: the book's own app page, with every file answered by Site. */
public class MainActivity extends Activity {
    static final int VERSION = 2;                       // keep in step with build.sh
    static final String HOST = "santoshkumaradhikari.com.np";
    static final String START = "https://" + HOST + Site.APP;
    private static final int PICK = 1, SAVE = 2;

    private WebView web;
    private FrameLayout frame;
    private Site site;
    private ValueCallback<Uri[]> picking;
    private byte[] saving;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            site = new Site(new Site.Bundle() {
                public InputStream open(String path) throws IOException { return getAssets().open(path); }
            }, new File(getFilesDir(), "book"), "https://" + HOST, String.valueOf(VERSION));
        } catch (IOException e) { throw new IllegalStateException("The book is missing from this copy of the app", e); }

        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        frame = new FrameLayout(this);
        frame.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
                return in.consumeSystemWindowInsets();
            }
        });
        setContentView(frame, new ViewGroup.LayoutParams(-1, -1));
        makeWeb(state);
    }

    private void makeWeb(Bundle state) {
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setTextZoom(100);                             // the app has its own text size
        web.addJavascriptInterface(new Bridge(), "CanonApp");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());
        frame.addView(web, new FrameLayout.LayoutParams(-1, -1));
        String at = state == null ? null : state.getString("at");
        web.loadUrl(at != null && at.startsWith(START) ? at : START);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) out.putString("at", web.getUrl());
    }

    @Override protected void onPause() { super.onPause(); if (web != null) web.onPause(); }
    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); }

    @Override protected void onDestroy() {
        if (web != null) { frame.removeView(web); web.destroy(); web = null; }
        super.onDestroy();
    }

    /** Back closes an open panel, then goes to the screen before, then leaves the app. */
    @Override public void onBackPressed() {
        if (web == null) { finish(); return; }
        web.evaluateJavascript("!!(window.canonBack && window.canonBack())", new ValueCallback<String>() {
            public void onReceiveValue(String did) {
                if ("true".equals(did) || web == null) return;
                if (web.canGoBack()) web.goBack(); else finish();
            }
        });
    }

    private void outside(String url) {
        if (url == null || url.length() > 4096) return;
        Uri u = Uri.parse(url);
        String s = u.getScheme();
        if (!"https".equals(s) && !"http".equals(s) && !"mailto".equals(s)) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "No app on this phone can open that link.", Toast.LENGTH_LONG).show(); }
    }

    private final class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if ("data".equals(u.getScheme()) || "blob".equals(u.getScheme())) return null;   // made by the page itself
            // The book needs nothing from other websites, so nothing from them is loaded beside the page's phone functions.
            if (!"https".equals(u.getScheme()) || !HOST.equals(u.getHost()) || u.getUserInfo() != null || (u.getPort() != -1 && u.getPort() != 443))
                return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
            if (!"GET".equals(r.getMethod()) || u.getPath() == null) return null;
            Site.Answer a = site.answer(u.getPath(), u.getEncodedQuery());
            return a == null ? null : new WebResourceResponse(a.type, "utf-8", a.body);
        }

        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return r.isForMainFrame() ? leave(r.getUrl().toString()) : false;
        }

        @SuppressWarnings("deprecation")
        @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return leave(url); }

        private boolean leave(String url) {
            if (url.startsWith(START)) return false;
            outside(url);
            return true;
        }

        /** Android may stop the page to free memory; start it again instead of closing the app. */
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            if (v != web) return true;
            Bundle b = new Bundle(); b.putString("at", web.getUrl());
            frame.removeView(web); web.destroy(); web = null;
            makeWeb(b);
            return true;
        }
    }

    private final class Chrome extends WebChromeClient {
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> done, FileChooserParams p) {
            if (picking != null) picking.onReceiveValue(null);
            picking = done;
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            try { startActivityForResult(i, PICK); }
            catch (ActivityNotFoundException e) { picking = null; done.onReceiveValue(null); }
            return true;
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        Uri u = result == RESULT_OK && data != null ? data.getData() : null;
        if (code == PICK && picking != null) {
            picking.onReceiveValue(u == null ? null : new Uri[] { u });
            picking = null;
        } else if (code == SAVE) {
            byte[] b = saving; saving = null;
            if (u == null || b == null) return;
            try {
                OutputStream o = getContentResolver().openOutputStream(u);
                if (o == null) throw new IOException();
                try { o.write(b); } finally { o.close(); }
                Toast.makeText(this, "Saved.", Toast.LENGTH_SHORT).show();
            } catch (IOException e) { Toast.makeText(this, "The file could not be saved there. Choose another folder.", Toast.LENGTH_LONG).show(); }
        }
    }

    /** What the page may ask of the phone. Only pages of the book are ever shown in this web view. */
    private final class Bridge {
        @JavascriptInterface public int version() { return VERSION; }

        @JavascriptInterface public String missing(String lines) { return site.missing(lines); }

        @JavascriptInterface public void open(final String url) {
            runOnUiThread(new Runnable() { public void run() { outside(url); } });
        }

        @JavascriptInterface public void save(final String name, final String type, final String base64) {
            runOnUiThread(new Runnable() { public void run() {
                if (name == null || type == null || base64 == null || base64.length() > 12 * 1024 * 1024) return;
                try { saving = Base64.decode(base64, Base64.DEFAULT); } catch (IllegalArgumentException e) { return; }
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(type.isEmpty() ? "application/octet-stream" : type)
                        .putExtra(Intent.EXTRA_TITLE, name.replaceAll("[\\\\/:*?\"<>|]", "-"));
                try { startActivityForResult(i, SAVE); } catch (ActivityNotFoundException e) { saving = null; }
            } });
        }

        /** Colours the space behind the clock and the navigation keys to match the page. */
        @JavascriptInterface public void look(final String top, final String bottom, final boolean dark) {
            runOnUiThread(new Runnable() { public void run() {
                int a, b;
                try { a = Color.parseColor(top); b = Color.parseColor(bottom); } catch (IllegalArgumentException e) { return; }
                frame.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {
                        new android.graphics.drawable.ColorDrawable(a), new Half(b) }));
                int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
                if (!dark && Build.VERSION.SDK_INT >= 23) f |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (!dark && Build.VERSION.SDK_INT >= 26) f |= 0x10;   // SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                getWindow().getDecorView().setSystemUiVisibility(f);
            } });
        }
    }

    /** Paints the lower half only. */
    private static final class Half extends android.graphics.drawable.ColorDrawable {
        Half(int c) { super(c); }
        @Override public void setBounds(int l, int t, int r, int b) { super.setBounds(l, t + (b - t) / 2, r, b); }
    }
}
