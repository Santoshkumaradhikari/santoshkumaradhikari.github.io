package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.net.Uri;
import android.util.Base64;
import android.widget.Toast;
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
    private Button google, logout, back;
    private TextView status, who;
    private boolean busy;
    private final Runnable redrawExpiry = () -> paint(null);
    private static final class Session {
        final String access, name, email, photo, refresh, uid;
        final long until;
        Session(String access, long millis, String name, String email, String photo) { this(access, millis, name, email, photo, null, null); }
        Session(String access, long millis, String name, String email, String photo, String refresh, String uid) {
            this.refresh = refresh;
            this.uid = uid;
            this.access = access;
            this.name = name;
            this.email = email;
            this.photo = photo;
            until = SystemClock.elapsedRealtime() + millis;
        }
    }

    /** The signed-in profile for the Settings card, from memory only; null when signed out or expired. */
    static String profileJson() {
        Session current = active;
        if (current == null) return null;
        long left = current.until - SystemClock.elapsedRealtime();
        if (left <= 0) { active = null; return null; }
        try {
            JSONObject o = new JSONObject().put("name", current.name).put("email", current.email)
                    .put("minutes", Math.max(1L, (left + 59999L) / 60000L));
            if (current.photo != null) o.put("photo", current.photo);
            return o.toString();
        } catch (Exception e) { return null; }
    }

    /** Sign-out from the Settings account page: clears the in-memory session and ends it on the server. */
    static void signOutNow() {
        Session previous = active;
        active = null;
        if (previous != null) revoke(previous);
    }

    /** For encrypted sync: the current access token, or null when signed out or about to expire. */
    static String accessToken() {
        Session s = active;
        return s == null || s.until - SystemClock.elapsedRealtime() < 60000L ? null : s.access;
    }
    static String userId() { Session s = active; return s == null ? null : s.uid; }
    static String refreshToken() { Session s = active; return s == null ? null : s.refresh; }

    /**
     * Encrypted sync keeps you signed in between app starts: a new session from the stored refresh token (Supabase
     * rotates it, so the new one is returned for storage). Off the main thread only. Null when it was refused.
     */
    static String refreshWith(String refresh) {
        try {
            JSONObject response = post("/token?grant_type=refresh_token", new JSONObject().put("refresh_token", refresh), null);
            String access = response.getString("access_token");
            long expiresIn = response.getLong("expires_in");
            JSONObject user = response.optJSONObject("user");
            if (!AccountPilotRules.jwtShape(access) || expiresIn < 1 || user == null || user.optString("id").isEmpty()) return null;
            JSONObject meta = user.optJSONObject("user_metadata");
            String email = clean(user.optString("email", ""), 120);
            String name = meta == null ? "" : clean(meta.optString("full_name", meta.optString("name", "")), 80);
            if (name.isEmpty()) name = email.contains("@") ? email.substring(0, email.indexOf('@')) : "Signed in";
            Session old = active;
            String pic = old != null && old.photo != null ? old.photo : photo(meta == null ? null : meta.optString("avatar_url", null));
            String next = response.optString("refresh_token", null);
            active = new Session(access, Math.min(expiresIn, 3600L) * 1000L, name, email, pic, next, user.optString("id"));
            return next;
        } catch (Exception e) { return null; }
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
        title.setText("Welcome to Nepal Browser");
        title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        TextView badge = new TextView(this);
        badge.setText("OPTIONAL ACCOUNT · TEST BUILD");
        badge.setTextSize(12);
        badge.setPadding(0, 0, 0, pad / 2);
        layout.addView(badge);
        layout.addView(title);
        TextView explanation = new TextView(this);
        explanation.setText("Optional sign-in. Google verifies your account and Supabase signs you in. If account creation is permitted by the configured provider, the first sign-in creates your account. No browser password is requested. Nothing from your browsing is sent unless you turn on encrypted sync in Settings › Account; then bookmarks, settings and (if you choose) history are sealed on this phone before they are uploaded. Without sync the session stays in memory only.");
        explanation.setPadding(0, pad / 2, 0, pad);
        layout.addView(explanation);
        who = new TextView(this);
        who.setTextSize(18);
        who.setPadding(0, 0, 0, pad / 2);
        layout.addView(who);
        google = new Button(this);
        google.setText("Continue with Google");
        google.setMinHeight((int)(48 * getResources().getDisplayMetrics().density));
        google.setOnClickListener(v -> begin());
        layout.addView(google);
        logout = new Button(this);
        logout.setText("Sign out");
        logout.setOnClickListener(v -> signOut());
        layout.addView(logout);
        status = new TextView(this);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(status);
        back = new Button(this);
        back.setText("Continue browsing without an account");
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
        who.setVisibility(signed ? TextView.VISIBLE : TextView.GONE);
        back.setText(signed ? "Back to browsing" : "Continue browsing without an account");
        if (signed) who.setText(current.email.isEmpty() ? current.name : current.name + "\n" + current.email);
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
                                GoogleIdTokenCredential g = GoogleIdTokenCredential.createFrom(value.getData());
                                String token = g.getIdToken();
                                if (!AccountPilotRules.jwtShape(token)) { fail("Google returned an invalid response."); return; }
                                Uri pic = g.getProfilePictureUri();
                                exchange(token, raw, g.getDisplayName(), g.getId(), pic == null ? null : pic.toString());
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

    private void exchange(String googleToken, String nonce, String googleName, String googleEmail, String picture) {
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
                JSONObject user = response.getJSONObject("user");
                JSONObject meta = user.optJSONObject("user_metadata");
                String email = clean(user.optString("email", googleEmail), 120);
                String name = clean(googleName, 80);
                if (name.isEmpty() && meta != null) name = clean(meta.optString("full_name", meta.optString("name", "")), 80);
                if (name.isEmpty()) name = email.contains("@") ? email.substring(0, email.indexOf('@')) : "Signed in";
                String pic = picture;
                if (pic == null && meta != null) pic = meta.optString("avatar_url", null);
                verified = new Session(access, Math.min(expiresIn, 3600L) * 1000L, name, email, photo(pic),
                        response.optString("refresh_token", null), user.optString("id"));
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
                NepalSync.signedIn(this, result.refresh);
                paint(null);
                Toast.makeText(this, "Signed in as " + result.name, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private static String clean(String value, int max) {
        if (value == null) return "";
        String v = value.replaceAll("\\p{Cntrl}", " ").trim();
        return v.length() > max ? v.substring(0, max) : v;
    }

    /** Google's profile picture as an in-memory data: URI, so the Settings page loads nothing from the network. */
    private static String photo(String url) {
        if (url == null) return null;
        HttpsURLConnection c = null;
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            if (!"https".equals(u.getScheme()) || host == null || !host.endsWith(".googleusercontent.com")) return null;
            c = (HttpsURLConnection) new URL(url.replaceFirst("=s\\d+(-c)?$", "=s128-c")).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setUseCaches(false);
            if (c.getResponseCode() != 200) return null;
            String type = c.getContentType();
            if (type == null || !(type.startsWith("image/jpeg") || type.startsWith("image/png") || type.startsWith("image/webp"))) return null;
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) >= 0) {
                    if (out.size() + n > 120000) return null;
                    out.write(buffer, 0, n);
                }
                return "data:" + type.split(";")[0].trim() + ";base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            }
        } catch (Exception e) {
            return null;
        } finally { if (c != null) c.disconnect(); }
    }

    private void fail(String message) { busy = false; paint(message); }

    private void signOut() {
        Session previous = active;
        active = null;
        NepalSync.off(this);
        paint("Signed out on this device. Sync is off on this phone.");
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
