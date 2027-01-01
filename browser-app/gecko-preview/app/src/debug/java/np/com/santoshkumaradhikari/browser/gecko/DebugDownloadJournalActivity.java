package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Debug-only emulator fixture: creates an owned pending row to simulate a kill between insert and journal commit. */
public final class DebugDownloadJournalActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        if (!BuildConfig.DEBUG || android.os.Build.VERSION.SDK_INT < 29) { finish(); return; }
        long id = getIntent().getLongExtra("fixture_id", -1);
        if (id <= 0) { finish(); return; }
        try {
            if (getIntent().getBooleanExtra("fixture_path_only", false)) {
                Uri path = Uri.fromFile(PrivateDownloadParts.file(this,id));
                try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "debug-journal-fixture-path"))) {
                    out.write(path.toString().getBytes(StandardCharsets.UTF_8)); out.getFD().sync();
                }
                finish();
                return;
            }
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, "NepalBrowser-pending-" + id + ".tmp");
            v.put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream");
            v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Nepal Browser/");
            v.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (u == null) throw new java.io.IOException("fixture row unavailable");
            try (java.io.OutputStream o = getContentResolver().openOutputStream(u)) {
                if (o == null) throw new java.io.IOException("fixture row not writable");
                o.write(new byte[]{17,19,23});
            }
            try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "debug-journal-fixture-uri"))) {
                out.write(u.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();
            }
        } catch (Exception e) {
            android.util.Log.e("NBDebugJournal","Synthetic fixture creation failed",e);
        }
        finish();
    }
}
