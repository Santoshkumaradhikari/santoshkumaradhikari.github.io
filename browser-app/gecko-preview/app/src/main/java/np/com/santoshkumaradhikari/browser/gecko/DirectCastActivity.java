package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Intent;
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
import com.google.android.gms.cast.framework.CastButtonFactory;
import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastOptions;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.OptionsProvider;
import com.google.android.gms.cast.framework.SessionProvider;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import java.util.Collections;
import java.util.List;

/** Explicit, opt-in direct media cast. Not screen mirroring or a web-video extractor. */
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

    private CastContext cast;
    private EditText address;
    private TextView status;
    private Button play;

    static void offer(GeckoBrowserActivity activity) {
        new android.app.AlertDialog.Builder(activity).setTitle("Cast")
            .setItems(new String[]{"Cast a direct media link", "Mirror your screen"}, (dialog, which) -> {
                if (which == 1) { ScreenCast.show(activity); return; }
                try {
                    activity.openingCast = true;
                    activity.updatePip();
                    activity.startActivity(new Intent(activity, DirectCastActivity.class));
                } catch (RuntimeException unavailable) {
                    activity.openingCast = false;
                    activity.updatePip();
                    android.widget.Toast.makeText(activity, "Direct Cast is unavailable on this device.", android.widget.Toast.LENGTH_LONG).show();
                }
            })
            .setNegativeButton("Cancel", null).show();
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Cast a direct media link");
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
        heading.setText("Cast a direct media link");
        heading.setTextSize(22);
        layout.addView(heading);

        TextView guide = new TextView(this);
        guide.setText("Use the same Wi-Fi as your Chromecast. Connect using the Cast button, then paste a public HTTPS MP4, WebM or MP3 link and tap Play on TV. The TV receives the link, not your screen, cookies or browser sign-in. YouTube, Netflix, account-only, protected and local media are not supported. Google Cast uses anonymous discovery and connection diagnostics.");
        layout.addView(guide);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("https://media.site/video.mp4");
        address.setSaveEnabled(false);
        layout.addView(address);
        MediaRouteButton route = new MediaRouteButton(this);
        route.setAlwaysVisible(true);
        route.setContentDescription("Choose or disconnect Chromecast");
        layout.addView(route, new LinearLayout.LayoutParams(-1, pad * 3));
        play = new Button(this);
        play.setText("Play on TV");
        layout.addView(play);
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

    private void load() {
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
                    status.setText(result.getStatus().isSuccess()
                        ? "Cast request accepted. Playback depends on the TV and the media server."
                        : "Chromecast could not load this link. Try a public, compatible media file.");
                });
        } catch (RuntimeException unavailable) {
            play.setEnabled(true);
            status.setText("Could not send the link. Reconnect the Chromecast and try again.");
        }
    }
}
