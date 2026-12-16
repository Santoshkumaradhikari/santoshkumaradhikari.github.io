package np.com.santoshkumaradhikari.ask;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Shows the chosen AI search service's own website, with the question already filled in.
 * It is a plain browser view: the page, its answer, its ads and its sign-in are the service's own.
 */
public class WebActivity extends Activity {
    private WebView web;
    private ProgressBar progress;
    private String startUrl;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui ui = new Ui(this);
        startUrl = getIntent().getStringExtra("url");
        String title = getIntent().getStringExtra("title");
        int color = getIntent().getIntExtra("color", ui.accent);
        getWindow().setStatusBarColor(ui.surface);
        if (!ui.dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ui.surface);
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int top = android.os.Build.VERSION.SDK_INT >= 30 ? ins.getInsets(WindowInsets.Type.systemBars()).top : ins.getSystemWindowInsetTop();
            int bottom = android.os.Build.VERSION.SDK_INT >= 30 ? ins.getInsets(WindowInsets.Type.ime() | WindowInsets.Type.systemBars()).bottom : ins.getSystemWindowInsetBottom();
            v.setPadding(0, top, 0, bottom);
            return ins;
        });

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        bar.addView(icon(ui, android.R.drawable.ic_menu_close_clear_cancel, "Close", v -> finish()));
        TextView t = ui.text(title == null ? "Search" : title, 17, color, true);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(icon(ui, android.R.drawable.ic_menu_share, "Share link", v -> share()));
        bar.addView(icon(ui, android.R.drawable.ic_menu_view, "Open in my browser", v -> external(web.getUrl() != null ? web.getUrl() : startUrl)));
        root.addView(bar);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
        root.addView(progress, new LinearLayout.LayoutParams(-1, ui.dp(3)));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { progress.setProgress(p); progress.setVisibility(p >= 100 ? View.INVISIBLE : View.VISIBLE); }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String sch = u.getScheme() == null ? "" : u.getScheme();
                if (sch.equals("https") || sch.equals("http")) return false;
                external(u.toString());   // intent:, mailto:, tel: and app links
                return true;
            }
            @Override public void onPageStarted(WebView v, String url, Bitmap f) { progress.setVisibility(View.VISIBLE); }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        if (b != null) web.restoreState(b); else web.loadUrl(startUrl);
    }

    private ImageButton icon(Ui ui, int res, String label, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setColorFilter(ui.ink);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setContentDescription(label);
        b.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        b.setOnClickListener(l);
        return b;
    }

    private void external(String url) {
        try {
            Intent i = url.startsWith("intent:") ? Intent.parseUri(url, Intent.URI_INTENT_SCHEME) : new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setComponent(null);
            i.setSelector(null);
            startActivity(i);
        } catch (ActivityNotFoundException | java.net.URISyntaxException e) {
            Toast.makeText(this, "No app can open this link.", Toast.LENGTH_SHORT).show();
        }
    }

    private void share() {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, web.getUrl() != null ? web.getUrl() : startUrl);
        startActivity(Intent.createChooser(i, "Share"));
    }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }

    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    @Override protected void onDestroy() { if (web != null) web.destroy(); super.onDestroy(); }
}
