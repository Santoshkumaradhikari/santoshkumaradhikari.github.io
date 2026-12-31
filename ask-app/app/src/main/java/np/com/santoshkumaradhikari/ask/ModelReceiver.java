package np.com.santoshkumaradhikari.ask;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Android tells the app here when the offline AI download has finished, even if the app is closed. */
public class ModelReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(i.getAction())) return;
        long id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -2);
        if (id != ModelFetcher.prefs(c).getLong("id", -1)) return;
        // Android has completed the transfer but not checked the publisher checksum.
        // The app's next foreground verification processes the file; avoid hashing gigabytes in a receiver timeout.
    }
}
