package np.com.santoshkumaradhikari.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import javax.net.ssl.HttpsURLConnection;

/** One user-requested fetch. Do not give downloaded bytes to another app before verification. */
final class VerifiedUpdate {
    static final int SAVE = 42;
    static final String SIGNER = "1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5";
    private File ready;
    private boolean checking;

    static boolean accepts(String installed, String offered, long current, long next, String signer) {
        return installed != null && installed.equals(offered) && next > current && SIGNER.equals(signer);
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] block = new byte[32768];
        int total = 0;
        for (int n; (n = in.read(block)) != -1;) {
            total += n;
            if (total > 16*1024*1024) throw new IOException();
            out.write(block,0,n);
        }
        if (total == 0) throw new IOException();
    }

    private static void message(Activity a, String s) {
        if (!a.isFinishing() && !a.isDestroyed()) Toast.makeText(a,s,Toast.LENGTH_LONG).show();
    }

    private static String fingerprint(PackageInfo info) throws Exception {
        Signature[] signatures = Build.VERSION.SDK_INT >= 28 ?
            info.signingInfo.getApkContentsSigners() : info.signatures;
        if (signatures == null || signatures.length != 1) throw new IOException();
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()))
            hex.append(String.format(java.util.Locale.ROOT,"%02x",b & 255));
        return hex.toString();
    }

    private static long version(PackageInfo p) {
        return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    void check(Activity a) {
        if (checking || ready != null) { message(a,"Update check already open"); return; }
        checking = true;
        message(a,"Checking the signed APK…");
        new Thread(() -> {
            File temp = null;
            String status = "Could not download or verify an update";
            long code = 0;
            try {
                temp = File.createTempFile("nb-update-", ".apk", a.getCacheDir());
                HttpsURLConnection c = (HttpsURLConnection)new URL("https://santoshkumaradhikari.com.np/browser/nepal-browser.apk").openConnection();
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setConnectTimeout(12000);
                c.setReadTimeout(15000);
                try {
                    if (c.getResponseCode() != 200) throw new IOException();
                    try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(temp)) {
                        copy(in,out);
                    }
                } finally { c.disconnect(); }
                PackageManager pm = a.getPackageManager();
                int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
                PackageInfo here = pm.getPackageInfo(a.getPackageName(),flags);
                PackageInfo next = pm.getPackageArchiveInfo(temp.getPath(),flags);
                if (next == null || !SIGNER.equals(fingerprint(here))) throw new IOException();
                String signer = fingerprint(next);
                if (accepts(here.packageName,next.packageName,version(here),version(next),signer))
                    code = version(next);
                else if (here.packageName.equals(next.packageName) && SIGNER.equals(signer) && version(next)==version(here))
                    status = "The website offers the same signed build";
                else status = "Update rejected. Check package, signer and build number.";
            } catch (Exception invalid) { /* no unverified export */ }
            final long build = code;
            final File apk = temp;
            final String result = status;
            a.runOnUiThread(() -> {
                checking = false;
                if (build == 0 || a.isFinishing() || a.isDestroyed()) {
                    if (apk != null) apk.delete();
                    message(a,result);
                    return;
                }
                ready = apk;
                new AlertDialog.Builder(a).setTitle("Verified build " + build)
                    .setMessage("Save the signed update, then open the saved APK to install it with Android.")
                    .setNegativeButton("Cancel",(d,w) -> discard())
                    .setOnCancelListener(d -> discard())
                    .setPositiveButton("Save APK",(d,w) -> {
                        try {
                            a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/vnd.android.package-archive")
                                .putExtra(Intent.EXTRA_TITLE,"nepal-browser-" + build + ".apk"),SAVE);
                        } catch (RuntimeException e) { discard(); message(a,"File picker unavailable"); }
                    }).show();
            });
        },"Verify APK").start();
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
                try (InputStream in = new FileInputStream(apk);
                        OutputStream out = a.getContentResolver().openOutputStream(uri,"wt")) {
                    copy(in,out);
                }
                a.runOnUiThread(() -> message(a,"Open the saved APK to install the update"));
            } catch (Exception e) { a.runOnUiThread(() -> message(a,"Could not save update")); }
            finally { apk.delete(); }
        },"Save APK").start();
    }
}
