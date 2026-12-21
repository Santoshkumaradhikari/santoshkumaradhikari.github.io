package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Opt-in account pilot. No browsing data access, no refresh-token storage, no JS bridge for credentials. */
public final class AccountPilotActivity extends Activity {
    private static final ExecutorService AUTH_IO = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private static volatile Session active;
    private final CancellationSignal signal = new CancellationSignal();
    private Button google, logout;
    private TextView status;
    private boolean busy;
    private final Runnable redrawExpiry = () -> paint(null);
    private static final class Session {
        final String access;
        final long until;
        Session(String access, long millis) {
            this.access = access;
            until = SystemClock.elapsedRealtime() + millis;
        }
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!BuildConfig.ACCOUNT_PILOT) { finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll = new ScrollView(this);
        scroll.setSaveFromParentEnabled(false);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        scroll.addView(layout);
        setContentView(scroll);
        TextView title = new TextView(this);
        title.setTextSize(25);
        title.setText("Nepal Browser account");
        layout.addView(title);
        TextView explanation = new TextView(this);
        explanation.setText("Optional test sign-in. Google verifies your account and Supabase signs you in. No bookmarks, history, tabs, passwords, or website cookies are sent. The session stays in memory only.");
        explanation.setPadding(0, pad / 2, 0, pad);
        layout.addView(explanation);
        google = new Button(this);
        google.setText("Sign in with Google");
        google.setOnClickListener(v -> begin());
        layout.addView(google);
        logout = new Button(this);
        logout.setText("Sign out");
        logout.setOnClickListener(v -> signOut());
        layout.addView(logout);
        status = new TextView(this);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(status);
        Button back = new Button(this);
        back.setText("Back to browsing");
        back.setOnClickListener(v -> finish());
        layout.addView(back);
    }

    @Override protected void onResume() {
        super.onResume();
        if (BuildConfig.ACCOUNT_PILOT && status != null) paint(null);
    }
    @Override protected void onDestroy() {
        main.removeCallbacks(redrawExpiry);
        signal.cancel();
        super.onDestroy();
    }

    private void paint(String message) {
        Session current = active;
        if (current != null && current.until <= SystemClock.elapsedRealtime()) {
            active = null;
            current = null;
        }
        boolean signed = current != null;
        main.removeCallbacks(redrawExpiry);
        if (signed) main.postDelayed(redrawExpiry, Math.max(1L, current.until - SystemClock.elapsedRealtime()));
        google.setEnabled(!busy && !signed);
        logout.setEnabled(!busy && signed);
        status.setText(message != null ? message : signed
                ? "Signed in for this app session. Sync is off." : "Browsing does not require an account.");
    }

    private void begin() {
        if (busy || active != null || !BuildConfig.ACCOUNT_PILOT) return;
        busy = true;
        paint("Opening Google’s account chooser…");
        try {
            String raw = AccountPilotRules.nonce();
            var googleOption = new GetSignInWithGoogleOption.Builder(BuildConfig.ACCOUNT_WEB_CLIENT_ID)
                    .setNonce(AccountPilotRules.forGoogle(raw)).build();
            var request = new GetCredentialRequest.Builder().addCredentialOption(googleOption).build();
            CredentialManager.create(this).getCredentialAsync(this, request, signal,
                    command -> main.post(command), new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse result) {
                            if (isFinishing() || isDestroyed()) return;
                            try {
                                Credential value = result.getCredential();
                                if (!(value instanceof CustomCredential)
                                        || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(value.getType())) {
                                    fail("Google did not return a compatible account."); return;
                                }
                                String token = GoogleIdTokenCredential.createFrom(value.getData()).getIdToken();
                                if (!AccountPilotRules.jwtShape(token)) { fail("Google returned an invalid response."); return; }
                                exchange(token, raw);
                            } catch (Exception e) { fail("Google sign-in could not be read."); }
                        }
                        @Override public void onError(GetCredentialException error) {
                            if (isFinishing() || isDestroyed()) return;
                            fail(error instanceof GetCredentialCancellationException ? "Sign-in cancelled."
                                    : "Google sign-in is unavailable. Check Google Play services or try again.");
                        }
                    });
        } catch (Exception | LinkageError e) {
            fail("Google sign-in is unavailable on this device.");
        }
    }

    private void exchange(String googleToken, String nonce) {
        paint("Verifying with the Nepal Browser test project…");
        AUTH_IO.execute(() -> {
            Session verified = null;
            try {
                JSONObject request = new JSONObject().put("provider", "google")
                        .put("id_token", googleToken).put("nonce", nonce);
                JSONObject response = post("/token?grant_type=id_token", request, null);
                String access = response.getString("access_token");
                long expiresIn = response.getLong("expires_in");
                if (!AccountPilotRules.jwtShape(access) || expiresIn < 1
                        || !response.has("user") || response.getJSONObject("user").optString("id").isEmpty())
                    throw new IOException("Incomplete verification");
                verified = new Session(access, Math.min(expiresIn, 3600L) * 1000L);
            } catch (Exception ignored) { /* Keep sensitive response and credentials out of logs and UI. */ }
            Session result = verified;
            main.post(() -> {
                if (isFinishing() || isDestroyed()) {
                    if (result != null) revoke(result);
                    return;
                }
                if (result == null) { fail("The test project could not verify this sign-in. Check the connection or provider setup."); return; }
                busy = false;
                active = result;
                paint(null);
            });
        });
    }

    private void fail(String message) { busy = false; paint(message); }

    private void signOut() {
        Session previous = active;
        active = null;
        paint("Signed out on this device.");
        if (previous != null) revoke(previous);
    }

    private static void revoke(Session previous) {
        AUTH_IO.execute(() -> {
            try { post("/logout?scope=local", null, previous.access); }
            catch (Exception ignored) { /* Device sign-out already cleared the in-memory session. */ }
        });
    }

    private static JSONObject post(String path, JSONObject payload, String access) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection) new URL(AccountPilotRules.AUTH + path).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setUseCaches(false);
            c.setRequestMethod("POST");
            c.setRequestProperty("apikey", BuildConfig.ACCOUNT_PUBLISHABLE_KEY);
            c.setRequestProperty("Accept", "application/json");
            if (access != null) c.setRequestProperty("Authorization", "Bearer " + access);
            if (payload != null) {
                c.setDoOutput(true);
                byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(body.length);
                try (var stream = c.getOutputStream()) { stream.write(body); }
            }
            int http = c.getResponseCode();
            if (http < 200 || http >= 300) throw new IOException("Auth request failed");
            if (http == 204 || payload == null) return new JSONObject();
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) >= 0) {
                    if (out.size() + n > 65536) throw new IOException("Auth response too large");
                    out.write(buffer, 0, n);
                }
                return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally { c.disconnect(); }
    }
}
