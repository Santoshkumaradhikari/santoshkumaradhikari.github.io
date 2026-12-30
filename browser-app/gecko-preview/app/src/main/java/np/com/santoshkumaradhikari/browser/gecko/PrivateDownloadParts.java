package np.com.santoshkumaradhikari.browser.gecko;

import android.app.DownloadManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/** Seekable private staging. Only a complete copy is published to a verified app-owned MediaStore row. */
final class PrivateDownloadParts {
    static final long MAX_BYTES = 16L * 1024 * 1024 * 1024;
    private static final long RESERVE = 64L * 1024 * 1024;
    private static final String RELATIVE_PATH = Environment.DIRECTORY_DOWNLOADS + "/Nepal Browser/";

    private PrivateDownloadParts() {}

    static boolean isPrivate(JSONObject p) { return p != null && p.optBoolean("private_part", false); }
    static boolean canResume(JSONObject p) {
        return p != null && (!isPrivate(p) || p.optBoolean("ready") || p.optBoolean("resumable"));
    }

    private static File directory(Context c) throws IOException {
        File d = new File(c.getFilesDir(), "download-parts");
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("Private download storage unavailable");
        return d.getCanonicalFile();
    }

    static File file(Context c, long id) throws IOException {
        if (id <= 0) throw new IOException("Invalid kept download id");
        File dir = directory(c);
        File f = new File(dir, Long.toString(id) + ".part").getCanonicalFile();
        if (!dir.equals(f.getParentFile()) || !f.getName().equals(Long.toString(id) + ".part"))
            throw new IOException("Invalid kept download path");
        return f;
    }

    static File checkedFile(Context c, DownloadStore.Entry e) throws IOException {
        JSONObject p = e.part;
        if (!isPrivate(p)) throw new IOException("Not a private download part");
        File f = file(c, e.id);
        if (!Uri.fromFile(f).toString().equals(p.optString("file"))) throw new IOException("Invalid kept download path");
        return f;
    }

    static File create(Context c, DownloadStore.Entry e, long total) throws IOException {
        File f = file(c, e.id);
        if (total > MAX_BYTES) throw new IOException("Download exceeds the 16 GiB staging limit");
        requireSpace(f.getParentFile(), Math.max(0, total));
        if (!f.createNewFile()) throw new IOException("A kept part already exists");
        return f;
    }

    private static void requireSpace(File directory, long bytes) throws IOException {
        long usable = directory == null ? 0 : directory.getUsableSpace();
        if (usable > 0 && (bytes > MAX_BYTES || usable < bytes || usable - bytes < RESERVE))
            throw new IOException("Not enough storage space for this download");
    }

    static void append(Context c, DownloadStore.Entry e, File part, InputStream in, long expected, boolean append)
            throws IOException, InterruptedException {
        long have = append ? part.length() : 0;
        if (have < 0 || have > MAX_BYTES || expected > MAX_BYTES || expected >= 0 && have > expected)
            throw new IOException("Invalid download size");
        requireSpace(part.getParentFile(), expected < 0 ? 0 : expected - have);
        e.done = have;
        try (InputStream source = in; FileOutputStream raw = new FileOutputStream(part, append);
             OutputStream out = Shields.prefs(c).getBoolean("buffer_downloads", true) ? new BufferedOutputStream(raw, 256 * 1024) : raw) {
            byte[] buf = new byte[65536]; int n;
            long checkAt = have;
            while ((n = source.read(buf)) != -1) {
                if (e.cancel) throw new InterruptedException("Cancelled");
                if (n > MAX_BYTES - e.done || expected >= 0 && n > expected - e.done)
                    throw new IOException("Downloaded file exceeded its declared size");
                out.write(buf, 0, n);
                e.done += n;
                if (e.done - checkAt >= 4 * 1024 * 1024) {
                    out.flush();
                    requireSpace(part.getParentFile(), 0);
                    checkAt = e.done;
                }
            }
            out.flush(); raw.getFD().sync();
        }
        if (e.cancel) throw new InterruptedException("Cancelled");
        long actual = part.length();
        if (actual != e.done || expected >= 0 && actual != expected)
            throw new IOException("Download ended before all declared bytes were saved");
    }

    private static Uri checkedMediaUri(String value) throws IOException {
        Uri u = Uri.parse(value);
        List<String> p = u.getPathSegments();
        if (!"content".equals(u.getScheme()) || !"media".equals(u.getAuthority()) || p.size() != 3
                || !("external".equals(p.get(0)) || "external_primary".equals(p.get(0)))
                || !"downloads".equals(p.get(1)) || !p.get(2).matches("[0-9]{1,20}"))
            throw new IOException("Invalid pending download identity");
        return u;
    }

    private static final class Row {
        boolean pending; String title; long size;
        Row(boolean p, String t, long s) { pending=p;title=t;size=s; }
    }

    private static final String[] COLUMNS = {
            MediaStore.Downloads.OWNER_PACKAGE_NAME, MediaStore.Downloads.RELATIVE_PATH,
            MediaStore.Downloads.IS_PENDING, MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.SIZE
    };

    @android.annotation.TargetApi(29)
    private static Row ownedRow(Context c, Uri u) throws IOException {
        try (Cursor q = c.getContentResolver().query(MediaStore.setIncludePending(u), COLUMNS, null, null, null)) {
            if (q == null) throw new IOException("Download storage provider is not ready");
            if (!q.moveToFirst()) return null;
            if (!c.getPackageName().equals(q.getString(0)) || !RELATIVE_PATH.equals(q.getString(1)))
                throw new IOException("Pending download is not an owned Nepal Browser row");
            return new Row(q.getInt(2) == 1, q.getString(3), q.getLong(4));
        } catch (RuntimeException e) { throw new IOException("Android download storage is unavailable", e); }
    }

    /** Old MediaStore partials may be retried only if Android confirms an owned pending download. */
    @android.annotation.TargetApi(29)
    static Uri verifyLegacyMedia(Context c, Uri uri) throws IOException {
        Uri u=checkedMediaUri(uri.toString());
        Row row=ownedRow(c,u);
        if (row==null || !row.pending) throw new IOException("Android cannot verify the kept pending download yet");
        return u;
    }

    static File verifyLegacyFile(Uri uri) throws IOException {
        File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"Nepal Browser").getCanonicalFile();
        File f=new File(uri.getPath()).getCanonicalFile();
        if (!dir.equals(f.getParentFile()) || !f.getName().endsWith(PartFile.END))
            throw new IOException("Invalid legacy download path");
        return f;
    }

    private static String token(long id) { return "NepalBrowser-pending-" + id + ".tmp"; }

    /** An insertion and its journal commit can be separated by a process kill. Find only our own unique pending row. */
    @android.annotation.TargetApi(29)
    private static Uri findOwnPending(Context c, long id) throws IOException {
        String where = MediaStore.Downloads.DISPLAY_NAME + "=? AND " + MediaStore.Downloads.RELATIVE_PATH + "=? AND "
                + MediaStore.Downloads.OWNER_PACKAGE_NAME + "=? AND " + MediaStore.Downloads.IS_PENDING + "=1";
        Uri all = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try (Cursor q = c.getContentResolver().query(MediaStore.setIncludePending(all), new String[]{MediaStore.Downloads._ID}, where,
                new String[]{token(id), RELATIVE_PATH, c.getPackageName()}, null)) {
            if (q == null) throw new IOException("Download storage provider is not ready");
            if (!q.moveToFirst()) return null;
            long row = q.getLong(0);
            if (q.moveToNext()) throw new IOException("Several pending rows were found; kept the private file");
            return checkedMediaUri(android.content.ContentUris.withAppendedId(all, row).toString());
        } catch (RuntimeException e) { throw new IOException("Android download storage is unavailable", e); }
    }

    private static int fill(InputStream in, byte[] buf) throws IOException {
        int total = 0;
        while (total < buf.length) {
            int n = in.read(buf, total, buf.length-total);
            if (n < 0) break;
            if (n == 0) continue;
            total += n;
        }
        return total;
    }

    private static boolean identical(Context c, Uri u, File part) throws IOException {
        try (InputStream a = new BufferedInputStream(new FileInputStream(part));
             InputStream opened = c.getContentResolver().openInputStream(u)) {
            if (opened == null) return false;
            try (InputStream b = new BufferedInputStream(opened)) {
                byte[] x = new byte[65536], y = new byte[65536];
                for (;;) {
                    int n = fill(a, x), m = fill(b, y);
                    if (n != m) return false;
                    if (n == 0) return true;
                    for (int i=0;i<n;i++) if (x[i]!=y[i]) return false;
                }
            }
        } catch (RuntimeException e) { throw new IOException("Could not verify the saved download", e); }
    }

    @android.annotation.TargetApi(29)
    static void publish(Context c, DownloadStore.Entry e, File part) throws IOException, InterruptedException {
        if(android.os.Build.VERSION.SDK_INT < 29)throw new IOException("Private publication requires Android 10 or newer");
        if (!isPrivate(e.part) || !e.part.optBoolean("ready") || !part.equals(checkedFile(c,e))
                || part.length() < 0 || part.length() != e.part.optLong("total", -1))
            throw new IOException("The completed private download has not been verified");
        if (e.cancel) throw new InterruptedException("Cancelled");
        final long size = part.length();
        final String journal = e.part.optString("publish_uri", "");
        Uri u;
        Row row;
        if (!journal.isEmpty()) {
            u = checkedMediaUri(journal); row = ownedRow(c, u);
            if (row == null) throw new IOException("Android cannot reopen the pending download yet; your private copy is kept");
            if (!row.pending) {
                if (!identical(c, u, part)) throw new IOException("An existing completed file differs; your private copy is kept");
                DownloadStore.finishPublished(c, e, u, row.title, size);
                part.delete();
                return;
            }
        } else {
            u = findOwnPending(c, e.id);
            if (u == null) {
                File storage = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                requireSpace(storage.isDirectory() ? storage : storage.getParentFile(), size);
                ContentValues v = new ContentValues();
                v.put(MediaStore.Downloads.DISPLAY_NAME, token(e.id));
                v.put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream");
                v.put(MediaStore.Downloads.RELATIVE_PATH, RELATIVE_PATH);
                v.put(MediaStore.Downloads.IS_PENDING, 1);
                try { u = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v); }
                catch (RuntimeException ex) { throw new IOException("Could not create the final download", ex); }
                if (u == null) throw new IOException("Could not create the final download");
                u = checkedMediaUri(u.toString());
            }
            row = ownedRow(c, u);
            if (row == null || !row.pending || !token(e.id).equals(row.title))
                throw new IOException("Could not verify the new pending download");
            // Commit the identity before copying/publishing, so a restart cannot silently duplicate a visible file.
            DownloadStore.journalPublish(c, e, u);
        }
        if (!row.pending) throw new IOException("Refusing to overwrite a visible download");
        if (e.title == null || e.title.isEmpty() || e.title.length() > 240 || e.title.matches(".*[\\\\/\\p{Cntrl}].*"))
            throw new IOException("Invalid download filename");
        try {
            ParcelFileDescriptor f = c.getContentResolver().openFileDescriptor(u, "rwt");
            if (f == null) throw new IOException("Could not open the pending download");
            try (InputStream in = new BufferedInputStream(new FileInputStream(part));
                 ParcelFileDescriptor.AutoCloseOutputStream raw = new ParcelFileDescriptor.AutoCloseOutputStream(f);
                 OutputStream out = Shields.prefs(c).getBoolean("buffer_downloads", true) ? new BufferedOutputStream(raw, 256 * 1024) : raw) {
                byte[] buf = new byte[65536]; int n; long copied = 0;
                while ((n = in.read(buf)) != -1) {
                    if (e.cancel) throw new InterruptedException("Cancelled");
                    out.write(buf, 0, n); copied += n;
                }
                out.flush(); raw.getFD().sync();
                if (copied != size) throw new IOException("The final download was incomplete");
            }
            if (e.cancel) throw new InterruptedException("Cancelled");
            ContentValues done = new ContentValues();
            done.put(MediaStore.Downloads.DISPLAY_NAME, e.title);
            done.put(MediaStore.Downloads.MIME_TYPE, e.type);
            done.put(MediaStore.Downloads.IS_PENDING, 0);
            if (c.getContentResolver().update(u, done, null, null) <= 0) throw new IOException("Could not make file visible");
        } catch (RuntimeException ex) { throw new IOException("Android download storage is unavailable", ex); }
        Row finalRow = ownedRow(c, u);
        if (finalRow == null || finalRow.pending || !identical(c,u,part))
            throw new IOException("The final download has not been verified; your private copy is kept");
        DownloadStore.finishPublished(c, e, u, finalRow.title, size);
        part.delete();
    }

    /** Never deletes a visible or unverified MediaStore row. Only explicitly removed/cancelled private staging is erased. */
    @android.annotation.TargetApi(29)
    static void discard(Context c, DownloadStore.Entry e) {
        JSONObject p = e.part;
        if (!isPrivate(p)) return;
        try {
            if(android.os.Build.VERSION.SDK_INT < 29)throw new IOException("No MediaStore pending download on this version");
            String journal = p.optString("publish_uri", "");
            Uri u = journal.isEmpty() ? findOwnPending(c, e.id) : checkedMediaUri(journal);
            if (u != null) {
                Row r = ownedRow(c, u);
                if (r != null && r.pending) c.getContentResolver().delete(u, null, null);
            }
        } catch (Exception ignored) { }
        try { checkedFile(c,e).delete(); } catch (IOException ignored) { }
    }
}
