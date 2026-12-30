package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

/**
 * Signed update check for the GeckoView preview, following the release's VerifiedUpdate: one user-requested fetch,
 * nothing handed to Android before it is verified, installation stays manual.
 * The newest preview comes from this site's GitHub Releases. The APK must match the SHA-256 published with that
 * release, have this app's package name and a higher build number. Its signer is compared with the installed one.
 */
final class GeckoUpdate {
    static final int SAVE = 42;
    // Only this browser's own tags. The list of all releases is shared with the site's other apps: once 40 newer ones
    // stood before the browser's, the check of 0.3.43 and earlier found nothing.
    static final String REPO = "https://api.github.com/repos/Santoshkumaradhikari/santoshkumaradhikari.github.io/";
    static final String PREFIX = BuildConfig.LAB ? UpdateTags.LAB_PREFIX : UpdateTags.PREFIX;
    static final String TAGS = REPO + "git/matching-refs/tags/" + PREFIX;
    private static String apkName(String ver) {
        return (BuildConfig.LAB ? "nepal-browser-lab-" : "nepal-browser-geckoview-preview-") + ver + ".apk";
    }
    static final long MAX = 450L * 1024 * 1024;
    private File ready;
    private String readyName;
    private boolean checking;
    private String channelStatus = "Not checked in this session";
    private String channelVersion = "";
    private long checkedAt;

    String channelStatus() { return channelStatus; }
    String channelVersion() { return channelVersion; }
    long checkedAt() { return checkedAt; }

    private void updatePanel(Activity a) {
        if (a instanceof GeckoBrowserActivity && !a.isFinishing() && !a.isDestroyed())
            ((GeckoBrowserActivity) a).refreshUpdatePanel();
    }

    private static void message(Activity a, String s) {
        if (!a.isFinishing() && !a.isDestroyed()) Toast.makeText(a, s, Toast.LENGTH_LONG).show();
    }

    static int[] parse(String v) {
        Matcher m = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)").matcher(v == null ? "" : v);
        if (!m.find()) return new int[]{0, 0, 0};
        return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))};
    }

    static int compare(int[] a, int[] b) {
        for (int i = 0; i < 3; i++) if (a[i] != b[i]) return a[i] < b[i] ? -1 : 1;
        return 0;
    }

    /** Only GitHub's own HTTPS hosts. */
    static boolean trusted(URL u) {
        String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
        return "https".equals(u.getProtocol()) && (h.equals("github.com") || h.equals("api.github.com")
                || h.equals("objects.githubusercontent.com") || h.equals("release-assets.githubusercontent.com"));
    }

    private static HttpsURLConnection open(String address) throws IOException {
        URL u = new URL(address);
        for (int hop = 0; hop < 5; hop++) {
            if (!trusted(u)) throw new IOException("untrusted host");
            HttpsURLConnection c = (HttpsURLConnection) u.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "NepalBrowserGecko/" + GeckoBrowserActivity.VERSION);
            int code = c.getResponseCode();
            if (code / 100 == 3) {
                String next = c.getHeaderField("Location");
                c.disconnect();
                if (next == null) throw new IOException();
                u = new URL(u, next);
                continue;
            }
            if (code != 200) { c.disconnect(); throw new IOException("HTTP " + code); }
            return c;
        }
        throw new IOException("too many redirects");
    }

    private static String text(String address) throws IOException {
        HttpsURLConnection c = open(address);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) != -1; ) { out.write(b, 0, n); if (out.size() > 4_000_000) throw new IOException(); }
            return out.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    private static String hex(byte[] d) {
        StringBuilder s = new StringBuilder();
        for (byte b : d) s.append(String.format(Locale.ROOT, "%02x", b & 255));
        return s.toString();
    }

    /** signingInfo and getLongVersionCode are Android 9+; this preview runs from Android 8.0. */
    @SuppressWarnings("deprecation")
    private static int signingFlags() {
        return android.os.Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
    }

    @SuppressWarnings("deprecation")
    private static long build(PackageInfo info) {
        return android.os.Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    @SuppressWarnings("deprecation")
    private static String fingerprint(PackageInfo info) throws Exception {
        Signature[] signatures = android.os.Build.VERSION.SDK_INT >= 28
                ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
        if (signatures == null || signatures.length != 1) throw new IOException();
        return hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()));
    }

    void check(Activity a) { check(a, false); }

    /** quiet: the daily check speaks only when there is something newer. */
    void check(Activity a, boolean quiet) {
        if (checking || ready != null) { if (!quiet) message(a, "Update check already open"); return; }
        checking = true;
        channelStatus = "Checking GitHub Releases…";
        channelVersion = "";
        checkedAt = 0;
        updatePanel(a);
        if (!quiet) message(a, "Checking for a newer Nepal Browser…");
        new Thread(() -> {
            String status = "Could not check for updates";
            String[] found = null;
            String newestEligible = "";
            try {
                PackageInfo here = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
                int[] mine = parse(here.versionName);
                int asked = 0;
                for (int[] v : UpdateTags.newestFirst(text(TAGS), BuildConfig.LAB)) {
                    if (++asked > 6) break;
                    String ver = UpdateTags.name(v);
                    JSONObject r;
                    try { r = new JSONObject(text(REPO + "releases/tags/" + PREFIX + ver)); }
                    catch (IOException e) { if ("HTTP 404".equals(e.getMessage())) continue; throw e; }   // a tag without a release
                    if (r.optBoolean("draft")) continue;
                    String apk = null, sums = null;
                    long size = 0;
                    JSONArray assets = r.optJSONArray("assets");
                    for (int k = 0; assets != null && k < assets.length(); k++) {
                        JSONObject x = assets.getJSONObject(k);
                        String name = x.optString("name");
                        if (name.equals(apkName(ver))) { apk = x.optString("browser_download_url"); size = x.optLong("size"); }
                        if (name.equals("SHA256.txt")) sums = x.optString("browser_download_url");
                    }
                    if (apk == null || sums == null || size <= 0 || size > MAX) continue;
                    newestEligible = ver;
                    if (compare(v, mine) > 0) found = new String[]{ver, apk, sums, String.valueOf(size)};
                    break;                                 // the newest complete release decides
                }
                status = found == null ? (newestEligible.isEmpty() ? "No matching signed release found for this edition"
                        : "No newer build offered by this update check") : null;
            } catch (Exception e) {
                status = "Could not check for updates. Try again later.";
                newestEligible = "";
                found = null;
            }
            final String channel = newestEligible;
            final String[] offer = found;
            final String result = status;
            a.runOnUiThread(() -> {
                channelVersion = channel;
                checkedAt = System.currentTimeMillis();
                channelStatus = offer != null ? "Newer version listed; APK not yet verified" : result;
                updatePanel(a);
                if (offer == null) { checking = false; if (!quiet) message(a, result); return; }
                if (a.isFinishing() || a.isDestroyed()) { checking = false; return; }
                long mb = Math.max(1, Long.parseLong(offer[3]) / (1024 * 1024));
                new AlertDialog.Builder(a).setTitle("Nepal Browser " + offer[0])
                        .setMessage("A newer version is on GitHub Releases (" + mb + " MB). Download it and check its SHA-256, package name, build number and signer?")
                        .setNegativeButton("Cancel", (d, w) -> checking = false)
                        .setOnCancelListener(d -> checking = false)
                        .setPositiveButton("Download", (d, w) -> verify(a, offer)).show();
            });
        }, "Gecko update check").start();
    }

    private void verify(Activity a, String[] offer) {
        channelStatus = "Downloading and verifying the APK…";
        updatePanel(a);
        message(a, "Downloading and verifying " + offer[0] + "…");
        new Thread(() -> {
            File temp = null;
            String status = "Could not download or verify the update";
            boolean ok = false, sameKey = false;
            try {
                String sums = text(offer[2]).trim();
                String expected = UpdateDigest.expected(sums, apkName(offer[0]));
                if (expected == null || !expected.matches("[0-9a-f]{64}")) throw new IOException();
                temp = File.createTempFile("nb-gecko-update-", ".apk", a.getCacheDir());
                MessageDigest sha = MessageDigest.getInstance("SHA-256");
                HttpsURLConnection c = open(offer[1]);
                long total = 0;
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(temp)) {
                    byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) != -1; ) {
                        total += n;
                        if (total > MAX) throw new IOException();
                        sha.update(b, 0, n);
                        out.write(b, 0, n);
                    }
                } finally { c.disconnect(); }
                if (total != Long.parseLong(offer[3]) || !expected.equals(hex(sha.digest()))) { status = "Update rejected: the file does not match its published SHA-256"; throw new IOException(); }
                PackageManager pm = a.getPackageManager();
                PackageInfo here = pm.getPackageInfo(a.getPackageName(), signingFlags());
                PackageInfo next = pm.getPackageArchiveInfo(temp.getPath(), signingFlags());
                if (next == null || !here.packageName.equals(next.packageName) || build(next) <= build(here) || compare(parse(next.versionName), parse(offer[0])) != 0) {
                    status = "Update rejected. Check package and build number.";
                    throw new IOException();
                }
                sameKey = fingerprint(here).equals(fingerprint(next));
                // Every preview since 0.3.0 is signed with the same key: another signer means a replaced file.
                if (!sameKey) { status = "Update rejected: it is not signed with this preview's key"; throw new IOException(); }
                ok = true;
            } catch (Throwable invalid) { /* no unverified export; Throwable: an Android API error must not stop the app */ }
            final File apk = temp;
            final boolean verified = ok, keyMatches = sameKey;
            final String result = status;
            a.runOnUiThread(() -> {
                checking = false;
                channelStatus = verified ? "APK verified; installation is still manual" : result;
                updatePanel(a);
                if (!verified || a.isFinishing() || a.isDestroyed()) { if (apk != null) apk.delete(); message(a, result); return; }
                ready = apk;
                readyName = apkName(offer[0]);
                String note = keyMatches ? "Save the verified update, then open the saved APK to install it with Android. Your tabs, bookmarks and settings stay."
                        : "Verified (SHA-256, package and build number), but it is signed with a different key than this installed preview. "
                        + "Android installs it only after you uninstall this preview, which deletes its tabs, bookmarks and settings.";
                new AlertDialog.Builder(a).setTitle("Verified preview " + offer[0])
                        .setMessage(note)
                        .setNegativeButton("Cancel", (d, w) -> discard())
                        .setOnCancelListener(d -> discard())
                        .setPositiveButton("Save APK", (d, w) -> {
                            try {
                                a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                        .addCategory(Intent.CATEGORY_OPENABLE).setType("application/vnd.android.package-archive")
                                        .putExtra(Intent.EXTRA_TITLE, readyName), SAVE);
                            } catch (RuntimeException e) { discard(); message(a, "File picker unavailable"); }
                        }).show();
            });
        }, "Gecko update verify").start();
    }

    void discard() {
        if (ready != null) ready.delete();
        ready = null;
    }

    void save(Activity a, Uri uri) {
        if (ready == null || uri == null || !"content".equals(uri.getScheme())) { discard(); return; }
        File apk = ready;
        ready = null;
        new Thread(() -> {
            try {
                try (InputStream in = new FileInputStream(apk); OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                    byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) != -1; ) out.write(b, 0, n);
                }
                a.runOnUiThread(() -> message(a, "Open the saved APK to install the update"));
            } catch (Exception e) { a.runOnUiThread(() -> message(a, "Could not save update")); }
            finally { apk.delete(); }
        }, "Save APK").start();
    }
}
