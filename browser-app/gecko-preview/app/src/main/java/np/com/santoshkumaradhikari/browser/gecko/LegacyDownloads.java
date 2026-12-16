package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.IOException;

/** Android 8/9: share only GeckoView's public Downloads subdirectory, never a file:// URI. */
final class LegacyDownloads {
    private LegacyDownloads() {}
    static Uri resolve(Context context, String location) {
        try {
            Uri saved = Uri.parse(location == null ? "" : location);
            if ("content".equals(saved.getScheme())) return saved;
            return "file".equals(saved.getScheme()) && saved.getPath() != null
                ? uri(context, new File(saved.getPath())) : null;
        } catch (IllegalArgumentException | SecurityException ignored) { return null; }
    }
    static Uri uri(Context context, File file) {
        try {
            File canonical = file.getCanonicalFile();
            return FileProvider.getUriForFile(context, context.getPackageName() + ".legacy-downloads", canonical);
        } catch (IOException error) {
            throw new IllegalArgumentException("Invalid saved file", error);
        }
    }
}
