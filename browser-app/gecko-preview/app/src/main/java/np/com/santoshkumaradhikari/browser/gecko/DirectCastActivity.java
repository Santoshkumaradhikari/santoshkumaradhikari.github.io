package np.com.santoshkumaradhikari.browser.gecko;

import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.mediarouter.app.MediaRouteButton;
import com.google.android.gms.cast.CastMediaControlIntent;
import com.google.android.gms.cast.MediaInfo;
import com.google.android.gms.cast.MediaLoadRequestData;
import com.google.android.gms.cast.MediaMetadata;
import com.google.android.gms.cast.framework.CastButtonFactory;
import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastOptions;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.OptionsProvider;
import com.google.android.gms.cast.framework.SessionManagerListener;
import com.google.android.gms.cast.framework.SessionProvider;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import java.util.Collections;
import java.util.List;

/**
 * Explicit, opt-in media cast. Not screen mirroring.
 * Two ways in: the Cast button on a page (0.3.43: the address of what that page plays, its type, title and position)
 * or the Cast hub's manual link box. Either way only the address goes to the Chromecast, which fetches it itself.
 */
public final class DirectCastActivity extends AppCompatActivity {
    public static final class CastConfig implements OptionsProvider {
        @Override public CastOptions getCastOptions(android.content.Context context) {
            return new CastOptions.Builder()
                .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
                .setStopReceiverApplicationWhenEndingSession(true)
                .setEnableReconnectionService(false)
                .build();
        }

        @Override public List<SessionProvider> getAdditionalSessionProviders(android.content.Context context) {
            return Collections.emptyList();
        }
    }

    static final String DIRECT_FILE = "nepal_browser_direct_cast_file";
    static final String CAST_URL = "nepal_browser_cast_url", CAST_MIME = "nepal_browser_cast_mime",
            CAST_TITLE = "nepal_browser_cast_title", CAST_SITE = "nepal_browser_cast_site",
            CAST_LABEL = "nepal_browser_cast_label", CAST_AT = "nepal_browser_cast_at", CAST_LIVE = "nepal_browser_cast_live";
    private static final java.util.regex.Pattern TYPES =
            java.util.regex.Pattern.compile("(video|audio)/[a-z0-9.+-]{1,40}|application/x-mpegURL|application/dash\\+xml");
    // The page's media (Cast button); null in the manual mode.
    private String pageUrl, pageMime, pageTitle, pageSite;
    private long pageAt;
    private boolean pageLive, sent;
    private Button toggle, stop;
    private final SessionManagerListener<CastSession> sessions = new SessionManagerListener<CastSession>() {
        @Override public void onSessionStarted(CastSession s, String id) { connected(); }
        @Override public void onSessionResumed(CastSession s, boolean wasSuspended) { connected(); }
        @Override public void onSessionEnded(CastSession s, int error) { sent = false; showControls(false); if (status != null) status.setText("Disconnected from the TV."); }
        @Override public void onSessionStartFailed(CastSession s, int error) { if (status != null) status.setText("Could not connect. Check that the phone and TV are on the same Wi-Fi."); }
        @Override public void onSessionStarting(CastSession s) { if (status != null) status.setText("Connecting…"); }
        @Override public void onSessionEnding(CastSession s) { }
        @Override public void onSessionResuming(CastSession s, String id) { }
        @Override public void onSessionResumeFailed(CastSession s, int error) { }
        @Override public void onSessionSuspended(CastSession s, int reason) { }
    };
    private CastContext cast;
    private EditText address;
    private TextView status;
    private Button play;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.content.Intent in = getIntent();
        String given = in.getStringExtra(CAST_URL), type = in.getStringExtra(CAST_MIME);
        if (CastMedia.castable(given) && type != null && TYPES.matcher(type).matches()) {
            pageUrl = given;
            pageMime = type;
            pageTitle = clip(in.getStringExtra(CAST_TITLE), 200);
            pageSite = clip(in.getStringExtra(CAST_SITE), 120);
            pageAt = Math.max(0, in.getLongExtra(CAST_AT, 0));
            pageLive = in.getBooleanExtra(CAST_LIVE, false);
        }
        sent = state != null && state.getBoolean("sent", false);
        boolean auto = pageUrl != null;
        setTitle(auto ? "Cast to TV" : "Cast a direct media link");
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);
        if (android.os.Build.VERSION.SDK_INT >= 30) scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return android.view.WindowInsets.CONSUMED;
        });

        TextView heading = new TextView(this);
        heading.setText(auto ? "Cast to TV" : "Cast a direct media link");
        heading.setTextSize(22);
        layout.addView(heading);

        if (auto) {
            TextView what = new TextView(this);
            String label = clip(in.getStringExtra(CAST_LABEL), 40);
            what.setText((pageTitle.isEmpty() ? "This page's media" : pageTitle) + "\n" + label
                    + (pageSite.isEmpty() ? "" : " · " + pageSite) + (pageAt > 0 ? " · from " + clock(pageAt) : ""));
            what.setTextSize(17);
            what.setPadding(0, pad / 2, 0, pad / 2);
            layout.addView(what);
        }
        TextView guide = new TextView(this);
        if (auto) guide.setText("Tap the Cast button below and choose your Chromecast (same Wi-Fi). Playback starts on the TV by itself and continues when you leave this screen or lock the phone. The TV receives only this address, not your screen, cookies or sign-in, so videos that need a sign-in may not play. Use the Cast button again to disconnect.");
        else guide.setText("Use the same Wi-Fi as your Google Cast receiver. Connect using the Cast button, then check or paste a public HTTPS MP4, WebM or MP3 link and tap Play on TV. The TV receives the link, not your screen, cookies or browser sign-in. YouTube, Netflix, account-only, protected and local media are not supported. Google Cast handles discovery and connection diagnostics. Use the Cast button again to disconnect.");
        layout.addView(guide);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("https://media.site/video.mp4");
        address.setSaveEnabled(false);
        String initial = getIntent().getStringExtra(DIRECT_FILE);
        getIntent().removeExtra(DIRECT_FILE);
        if (DirectCastUrl.mime(initial) != null) address.setText(initial);
        if (!auto) layout.addView(address);
        MediaRouteButton route = new MediaRouteButton(this);
        route.setAlwaysVisible(true);
        route.setContentDescription("Choose or disconnect Chromecast");
        layout.addView(route, new LinearLayout.LayoutParams(-1, pad * 3));
        play = new Button(this);
        play.setText(auto ? "Play on TV now" : "Play on TV");
        layout.addView(play);
        toggle = new Button(this);
        toggle.setText("Pause / Play on TV");
        toggle.setOnClickListener(v -> { RemoteMediaClient c = client(); if (c != null) c.togglePlayback(); });
        layout.addView(toggle);
        stop = new Button(this);
        stop.setText("Stop casting");
        stop.setOnClickListener(v -> {
            try { if (cast != null) cast.getSessionManager().endCurrentSession(true); } catch (RuntimeException ignored) { }
            sent = false;
            showControls(false);
            status.setText("Stopped. The TV is free.");
        });
        layout.addView(stop);
        showControls(false);
        status = new TextView(this);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(status);
        Button done = new Button(this);
        done.setText("Back to browser");
        done.setOnClickListener(v -> finish());
        layout.addView(done);

        try {
            cast = CastContext.getSharedInstance(this);
            if (cast == null) throw new IllegalStateException();
            CastButtonFactory.setUpMediaRouteButton(this, route);
            play.setOnClickListener(v -> load());
        } catch (RuntimeException | LinkageError unavailable) {
            route.setEnabled(false);
            play.setEnabled(false);
            status.setText("Direct Cast is unavailable. Check Google Play services, or try screen mirroring separately.");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        try { if (cast != null) cast.getSessionManager().addSessionManagerListener(sessions, CastSession.class); } catch (RuntimeException ignored) { }
        RemoteMediaClient c = client();
        showControls(c != null && sent);
        if (pageUrl != null && !sent && c != null) load();
    }

    @Override protected void onPause() {
        try { if (cast != null) cast.getSessionManager().removeSessionManagerListener(sessions, CastSession.class); } catch (RuntimeException ignored) { }
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("sent", sent);
    }

    private void connected() {
        if (pageUrl != null && !sent) load();
        else if (status != null && pageUrl == null) status.setText("Connected. Tap Play on TV.");
    }

    private RemoteMediaClient client() {
        try {
            CastSession session = cast == null ? null : cast.getSessionManager().getCurrentCastSession();
            return session != null && session.isConnected() ? session.getRemoteMediaClient() : null;
        } catch (RuntimeException e) { return null; }
    }

    private void showControls(boolean on) {
        if (toggle != null) toggle.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
        if (stop != null) stop.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    static String clip(String s, int n) {
        if (s == null) return "";
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    static String clock(long ms) {
        long s = ms / 1000, h = s / 3600, m = s / 60 % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s % 60) : String.format(java.util.Locale.ROOT, "%d:%02d", m, s % 60);
    }

    private void load() {
        if (pageUrl != null) { loadPage(); return; }
        String url = address.getText().toString().trim();
        String mime = DirectCastUrl.mime(url);
        if (mime == null) {
            address.setError("Enter a direct public HTTPS MP4, WebM or MP3 link without extra tokens.");
            return;
        }
        CastSession session = cast == null ? null : cast.getSessionManager().getCurrentCastSession();
        RemoteMediaClient client = session != null && session.isConnected() ? session.getRemoteMediaClient() : null;
        if (client == null) {
            status.setText("Choose a Chromecast with the Cast button first.");
            return;
        }
        status.setText("Sending the link to Chromecast…");
        play.setEnabled(false);
        try {
            MediaInfo media = new MediaInfo.Builder(url).setContentType(mime)
                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).build();
            client.load(new MediaLoadRequestData.Builder().setMediaInfo(media).setAutoplay(true).build())
                .setResultCallback(result -> {
                    if (isFinishing() || isDestroyed()) return;
                    play.setEnabled(true);
                    boolean ok = result.getStatus().isSuccess();
                    sent = ok;
                    showControls(ok);
                    status.setText(ok
                        ? "Cast request accepted. Playback depends on the TV and the media server."
                        : "Chromecast could not load this link. Try a public, compatible media file.");
                });
        } catch (RuntimeException unavailable) {
            play.setEnabled(true);
            status.setText("Could not send the link. Reconnect the Chromecast and try again.");
        }
    }

    /** The page's media: its own type, title and the moment it had reached on the phone. */
    private void loadPage() {
        RemoteMediaClient client = client();
        if (client == null) {
            status.setText("Tap the Cast button above and choose your Chromecast. Playback then starts by itself.");
            return;
        }
        status.setText("Sending to the TV…");
        play.setEnabled(false);
        try {
            boolean audio = pageMime.startsWith("audio/");
            MediaMetadata meta = new MediaMetadata(audio ? MediaMetadata.MEDIA_TYPE_MUSIC_TRACK : MediaMetadata.MEDIA_TYPE_MOVIE);
            meta.putString(MediaMetadata.KEY_TITLE, pageTitle.isEmpty() ? "Nepal Browser" : pageTitle);
            if (!pageSite.isEmpty()) meta.putString(MediaMetadata.KEY_SUBTITLE, pageSite);
            MediaInfo media = new MediaInfo.Builder(pageUrl).setContentType(pageMime)
                .setStreamType(pageLive ? MediaInfo.STREAM_TYPE_LIVE : MediaInfo.STREAM_TYPE_BUFFERED)
                .setMetadata(meta).build();
            MediaLoadRequestData.Builder req = new MediaLoadRequestData.Builder().setMediaInfo(media).setAutoplay(true);
            if (!pageLive && pageAt > 0) req.setCurrentTime(pageAt);
            sent = true;
            client.load(req.build()).setResultCallback(result -> {
                if (isFinishing() || isDestroyed()) return;
                play.setEnabled(true);
                boolean ok = result.getStatus().isSuccess();
                sent = ok;
                showControls(ok);
                status.setText(ok
                    ? "Playing on your TV. You can leave this screen; use the Cast button or Stop casting to end."
                    : "The TV could not play this. The site may need a sign-in, block other players, or use a format the Chromecast does not support. Try screen mirroring instead.");
            });
        } catch (RuntimeException unavailable) {
            sent = false;
            play.setEnabled(true);
            status.setText("Could not send it. Reconnect the Chromecast and try again.");
        }
    }
}
