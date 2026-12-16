// Copied from browser-app/src/.../DownloadActions.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.webkit.MimeTypeMap;
import android.widget.Toast;
import java.io.IOException;

/** Only called from the non-exported Downloads screen after a user's file action. */
final class DownloadActions {
    static final int PICK_FILE = 284;
    private static final String READ_ERROR = "This file was moved, deleted or can no longer be read. Check My Files → Downloads.";
    private DownloadActions() {}

    static boolean readable(Activity a, Uri uri) {
        if (uri == null || !"content".equals(uri.getScheme())) return false;
        try (AssetFileDescriptor data = a.getContentResolver().openAssetFileDescriptor(uri, "r")) {
            return data != null;
        } catch (IOException | RuntimeException error) {
            return false;
        }
    }

    static String type(Activity a, Uri uri, String title, String recorded) {
        if (Downloads.isApkName(title)) return Downloads.APK;
        String provider = null;
        if (uri != null && "content".equals(uri.getScheme())) {
            try { provider = a.getContentResolver().getType(uri); } catch (RuntimeException ignored) { }
        }
        return Downloads.openType(title, recorded, provider, ext -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext));
    }

    static void folder(Activity a, boolean preferFiles) {
        if (!preferFiles) {
            try { a.startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); return; }
            catch (ActivityNotFoundException | SecurityException unavailable) { }
        }
        try {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            if (Build.VERSION.SDK_INT >= 26) pick.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildRootUri("com.android.providers.downloads.documents", "downloads"));
            a.startActivityForResult(pick, PICK_FILE);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            note(a, "Open My Files → Downloads");
        }
    }

    static void picked(Activity a, Uri uri) {
        if (uri == null) return;
        String name = null;
        try (android.database.Cursor c = a.getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (RuntimeException ignored) { }
        open(a, uri, name, null, true, false);
    }

    static Intent grant(Intent intent, Uri uri) {
        intent.setClipData(ClipData.newRawUri("Download", uri));
        return intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    static void open(Activity a, Uri uri, String title, String recorded, boolean chooser, boolean share) {
        if (!readable(a, uri)) { note(a, READ_ERROR); return; }
        String type = type(a, uri, title, recorded);
        if (!share && Downloads.APK.equals(type)) {
            new AlertDialog.Builder(a).setTitle("Install APK?")
                .setMessage("Only install apps you trust. Android will show the package and ask whether to install it.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (d, i) -> install(a, uri, chooser)).show();
            return;
        }
        Intent intent = share ? new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            : new Intent(Intent.ACTION_VIEW).setDataAndType(uri, type);
        launch(a, grant(intent, uri), chooser || share, share ? "Share file" : "Open with");
    }

    private static void install(Activity a, Uri uri, boolean chooser) {
        if (!readable(a, uri)) { note(a, READ_ERROR); return; }
        try {
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(a).setTitle("Android blocked installation from this app")
                    .setMessage("For a trusted APK, open Android Settings to allow this browser as a source, then return and tap Install again. You can also open the APK in My Files.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Android Settings", (d, i) -> {
                        try { a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", a.getPackageName(), null))); }
                        catch (ActivityNotFoundException | SecurityException e) { note(a, "Open the APK in My Files → Downloads."); }
                    }).show();
                return;
            }
            launch(a, grant(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, Downloads.APK), uri), chooser, "Open with");
        } catch (SecurityException denied) {
            note(a, "Android blocked installation. Try My Files → Downloads.");
        }
    }

    private static void launch(Activity a, Intent intent, boolean chooser, String title) {
        try { a.startActivity(chooser ? Intent.createChooser(intent, title) : intent); }
        catch (ActivityNotFoundException noApp) { note(a, "No compatible app installed. Try My Files → Downloads."); }
        catch (SecurityException denied) { note(a, "Android denied this action. Try My Files → Downloads."); }
    }

    static void unavailable(Activity a) { note(a, READ_ERROR); }
    private static void note(Activity a, String text) { Toast.makeText(a, text, Toast.LENGTH_LONG).show(); }
}
