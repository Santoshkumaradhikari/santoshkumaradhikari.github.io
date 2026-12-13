package np.com.santoshkumaradhikari.browser;

import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import java.util.ArrayList;
import java.util.Locale;

/** Read only this app's DownloadManager rows. Never persist URLs or grant a file path. */
final class Downloads {
    static boolean video(String title, String type) {
        return (type != null && type.toLowerCase(Locale.ROOT).startsWith("video/"))
            || title.toLowerCase(Locale.ROOT).matches(".*[.](mp4|m4v|mkv|webm|mov|avi|3gp|mpeg|mpg|ogv|ts)");
    }
    static String status(int state, long done, long size) {
        switch (state) {
            case DownloadManager.STATUS_SUCCESSFUL: return "Saved";
            case DownloadManager.STATUS_FAILED: return "Failed";
            case DownloadManager.STATUS_PAUSED: return "Waiting";
            case DownloadManager.STATUS_RUNNING:
                return size > 0 && done >= 0 ? "Downloading " + Math.min(100L,(long)(100.0*done/size)) + "%" : "Downloading";
            default: return "Queued";
        }
    }

    static void show(BrowserActivity a, boolean videos) {
        if (a.cur != null && a.cur.priv) { a.toast("Switch to a regular tab to see downloads"); return; }
        DownloadManager manager=(DownloadManager)a.getSystemService(android.content.Context.DOWNLOAD_SERVICE);
        ArrayList<String> rows=new ArrayList<>();
        ArrayList<Long> ids=new ArrayList<>();
        new Thread(() -> {
            boolean failed=false;
            try (Cursor c=manager.query(new DownloadManager.Query())) {
                if(c==null) throw new IllegalStateException();
                int id=c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID);
                int title=c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE);
                int mime=c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE);
                int state=c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS);
                int done=c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                int size=c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                while(rows.size()<200 && c.moveToNext()) {
                    String name=c.getString(title);
                    if(name==null || name.isEmpty()) name="Untitled";
                    boolean movie=video(name,c.getString(mime));
                    if(videos && !movie) continue;
                    int s=c.getInt(state);
                    ids.add(s==DownloadManager.STATUS_SUCCESSFUL ? c.getLong(id) : -1L);
                    rows.add((movie?"Video · ":"")+status(s,c.getLong(done),c.getLong(size))+" · "+name);
                }
            } catch (RuntimeException e) { failed=true; }
            final boolean error=failed;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed() || !a.visibleNow || a.inPip || (a.cur!=null && a.cur.priv)) return;
                AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(videos?"Video downloads":"Browser downloads")
                    .setNegativeButton(videos?"All files":"Videos",(d,i)->show(a,!videos))
                    .setNeutralButton("Refresh",(d,i)->show(a,videos))
                    .setPositiveButton("Android files",(d,i)->{
                        try { a.startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); }
                        catch(RuntimeException e) { a.toast("No downloads app found"); }
                    });
                if(error || rows.isEmpty()) b.setMessage(error?"Unable to read Android downloads.":"No matching downloads yet.");
                else b.setItems(rows.toArray(new String[0]),(d,i)->{
                    long key=ids.get(i);
                    if(key<0) { a.toast("Only saved downloads can be opened"); return; }
                    try {
                        Uri uri=manager.getUriForDownloadedFile(key);
                        if(uri==null || !"content".equals(uri.getScheme())) throw new IllegalStateException();
                        String type=manager.getMimeTypeForDownloadedFile(key);
                        a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,type==null?"*/*":type)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (RuntimeException e) { a.toast("File unavailable or no compatible app"); }
                });
                b.show();
            });
        },"BrowserDownloads").start();
    }
}
