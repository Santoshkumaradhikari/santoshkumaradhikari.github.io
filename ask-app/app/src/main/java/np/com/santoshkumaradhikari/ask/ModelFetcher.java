package np.com.santoshkumaradhikari.ask;

import android.app.ActivityManager;
import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.StatFs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

/**
 * Gets the offline AI model by itself. On first start the app picks a free, openly licensed model that suits the
 * phone's memory (Qwen 2.5 Instruct, Apache-2.0, converted for on-phone use by Google's LiteRT community), and
 * hands the download to Android's download manager. By default that waits for Wi-Fi, so it never uses mobile data
 * unless the user allows it. When the download finishes, ModelReceiver moves the file into place.
 */
final class ModelFetcher {
    /** Hugging Face model pages, best first. Checked at download time, so a renamed file is still found. */
    private static final String[] LARGE = {"litert-community/Qwen2.5-1.5B-Instruct", "litert-community/Qwen2.5-0.5B-Instruct"};
    private static final String[] SMALL = {"litert-community/Qwen2.5-0.5B-Instruct"};
    private static final long MAX_BYTES = ModelFiles.MAX_BYTES;
    private static final java.util.concurrent.atomic.AtomicBoolean CHECKING=new java.util.concurrent.atomic.AtomicBoolean();

    private ModelFetcher() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("model", Context.MODE_PRIVATE); }

    static File incomingDir(Context c) { return c.getExternalFilesDir("incoming"); }
    static File externalModelDir(Context c) { File d = c.getExternalFilesDir("model"); if (d != null) d.mkdirs(); return d; }

    static long totalRam(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.totalMem;
    }

    /** Phones under about 3.5 GB of RAM cannot run even the small model well. */
    static boolean phoneCanRun(Context c) { return totalRam(c) >= 3300L << 20; }

    static boolean pending(Context c) { return prefs(c).getLong("id", -1) >= 0; }

    /** Starts the automatic download if no model is installed and none is on its way. Call off the main thread. */
    static String autoStart(Context c, boolean allowMobileData) {
        if(!Net.allowed()) return "Offline only blocks model downloads. Turn it off to download.";
        if (LocalAi.model(c) != null) return "installed";
        if (pending(c)) { check(c); if (pending(c)) return "pending"; }
        if (!phoneCanRun(c)) return "This phone has less than 4 GB of memory, which is not enough for the offline AI.";
        String[] repos = totalRam(c) >= 5500L << 20 ? LARGE : SMALL;
        String lastError = "Could not find a model to download.";
        for (String repo : repos) {
            try {
                Net.Reply r = Net.get("https://huggingface.co/api/models/" + repo + "?blobs=true", null);
                if (!r.ok()) { lastError = "Model list unavailable (" + r.code + ")."; continue; }
                JSONObject j = new JSONObject(r.body);
                Object gated = j.opt("gated");
                if (gated instanceof String || Boolean.TRUE.equals(gated)) continue; // needs sign-in: skip
                String[] best = pickFile(j.optJSONArray("siblings"));
                if (best == null) continue;
                long size = Long.parseLong(best[1]);
                String revision=j.optString("sha","");
                String digest=digestFor(j.optJSONArray("siblings"),best[0],size);
                if(!revision.matches("(?i)[0-9a-f]{40}")||digest==null||!ModelFiles.validSize(size)){lastError="Model revision, size or checksum unavailable.";continue;}
                File dir = incomingDir(c);
                if (dir == null) return "No storage available for the offline AI.";
                long free = new StatFs(dir.getPath()).getAvailableBytes();
                if (size > 0 && free < size + (size / 4) + (300L << 20)) {
                    lastError = "Not enough free storage: the offline AI needs " + SettingsActivity.size(size + (300L << 20)) + " free.";
                    continue;
                }
                String url = "https://huggingface.co/" + repo + "/resolve/" + revision + "/" + Uri.encode(best[0]);
                enqueue(c, url, best[0], size, digest, repo.replace("litert-community/", "").replace('-', ' '), allowMobileData);
                return "pending";
            } catch (Exception e) {
                lastError = "Could not reach the model site: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
        }
        return lastError;
    }

    /** Picks the .task file made for phones: 8-bit, longest context, under the size cap. Returns {name, size}. */
    static String[] pickFile(JSONArray siblings) {
        if (siblings == null) return null;
        String best = null; long bestSize = 0; int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < siblings.length(); i++) {
            JSONObject s = siblings.optJSONObject(i);
            if (s == null) continue;
            String n = s.optString("rfilename", "");
            String l = n.toLowerCase(Locale.ROOT);
            if (!l.endsWith(".task") || n.contains("/")) continue;
            if (l.contains("web") || l.contains("mtk") || l.contains("qualcomm") || l.contains("sm8") || l.contains("npu") || l.contains("f32")) continue;
            long size = s.optLong("size", 0);
            if (!ModelFiles.validSize(size)) continue;
            int score = 0;
            if (l.contains("q8") || l.contains("int8")) score += 30;
            else if (l.contains("q4") || l.contains("int4")) score += 20;
            if (l.contains("ekv4096")) score += 4; else if (l.contains("ekv2048")) score += 3; else if (l.contains("ekv1280")) score += 2;
            if (l.contains("multi-prefill")) score += 1;
            if (score > bestScore) { bestScore = score; best = n; bestSize = size; }
        }
        return best == null ? null : new String[]{best, String.valueOf(bestSize)};
    }

    static String digestFor(JSONArray siblings,String name,long size){
        if(siblings==null)return null;
        for(int i=0;i<siblings.length();i++){JSONObject item=siblings.optJSONObject(i);
            if(item==null||!name.equals(item.optString("rfilename")))continue;
            JSONObject lfs=item.optJSONObject("lfs");
            if(lfs!=null&&lfs.optLong("size",-1)==size&&ModelFiles.validDigest(lfs.optString("sha256")))return lfs.optString("sha256");
        }
        return null;
    }
    static synchronized void enqueue(Context c, String url, String fileName, long size, String digest, String label, boolean allowMobileData) {
        if(!Net.allowed()||!Net.https(url)||!ModelFiles.validName(fileName)||!ModelFiles.validSize(size)||!ModelFiles.validDigest(digest))throw new IllegalArgumentException("A valid HTTPS address, exact byte size and SHA-256 are required; Offline only must be off.");
        String incomingName=java.util.UUID.randomUUID()+"-"+fileName;
        File dir = incomingDir(c);
        if(dir==null||new StatFs(dir.getPath()).getAvailableBytes()<2*size+(300L<<20))throw new IllegalArgumentException("Not enough storage for download and verification; previous model will be kept.");
        if(pending(c))throw new IllegalStateException("Another model download is pending.");
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url))
                .setTitle("Nepal Ask offline AI")
                .setDescription(label)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setAllowedOverMetered(allowMobileData)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalFilesDir(c, "incoming", incomingName);
        long id = dm.enqueue(r);
        prefs(c).edit().putLong("id", id).putString("name", fileName).putLong("size", size).putString("digest",digest).putString("incoming",incomingName).putString("label", label)
                .putString("url", url).putBoolean("mobile", allowMobileData).remove("error").apply();
    }

    /** {status, bytesSoFar, total}; status is a DownloadManager status or -1 if none. */
    static long[] progress(Context c) {
        long id = prefs(c).getLong("id", -1);
        if (id < 0) return new long[]{-1, 0, 0};
        DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
        try (Cursor cur = dm.query(new DownloadManager.Query().setFilterById(id))) {
            if (cur == null || !cur.moveToFirst()) return new long[]{-1, 0, 0};
            return new long[]{
                    cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                    cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    Math.max(cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)), prefs(c).getLong("size", 0))};
        } catch (Exception e) { return new long[]{-1, 0, 0}; }
    }

    /** Called only from a worker. Android completion is not integrity verification. */
    static void check(Context c) {
        if(!CHECKING.compareAndSet(false,true))return;
        SharedPreferences p=prefs(c);long id=p.getLong("id",-1);
        File privatePart=null;
        try{
            if(id<0)return;
            if(!Net.allowed()){cancel(c);return;}
            long[] st=progress(c);long size=p.getLong("size",0);
            String digest=p.getString("digest","");
            if(!ModelFiles.validSize(size)||!ModelFiles.validDigest(digest)||st[1]>size){cancel(c);p.edit().putString("error","Unverified or oversized download rejected; previous model kept.").apply();return;}
            if(st[0]==DownloadManager.STATUS_SUCCESSFUL){
                File dir=incomingDir(c);String incoming=p.getString("incoming","");
                File f=dir==null||incoming.isEmpty()?null:new File(dir,incoming);
                String name=p.getString("name","");
                if(f==null||!f.isFile()||f.length()!=size||!ModelFiles.validName(name))throw new java.io.IOException("Downloaded model size or filename invalid.");
                java.util.function.BooleanSupplier keep=()->Net.allowed()&&p.getLong("id",-1)==id;
                privatePart=ModelFiles.stage(c,new java.io.FileInputStream(f),size,digest,keep);
                synchronized(ModelFetcher.class){
                    ModelFiles.publish(c,privatePart,name,keep);
                    p.edit().remove("id").remove("error").apply();
                }
                f.delete();
            }else if(st[0]==DownloadManager.STATUS_FAILED||st[0]==-1){cancel(c);p.edit().putString("error","The offline AI download failed.").apply();}
        }catch(Exception e){
            if(p.getLong("id",-1)==id){cancel(c);p.edit().putString("error","Model verification failed; previous model kept.").apply();}
        }finally{
            if(privatePart!=null)privatePart.delete();
            CHECKING.set(false);
        }
    }

    static synchronized void cancel(Context c) {
        SharedPreferences p=prefs(c);
        long id=p.getLong("id",-1);
        String name=p.getString("incoming","");
        p.edit().remove("id").apply();
        if(id>=0)try{((DownloadManager)c.getSystemService(Context.DOWNLOAD_SERVICE)).remove(id);}catch(RuntimeException ignored){}
        File dir=incomingDir(c);if(dir!=null&&!name.isEmpty())new File(dir,name).delete();
    }

    /** Restarts the current download so it may use mobile data. Call off the main thread. */
    static void useMobileData(Context c) {
        SharedPreferences p = prefs(c);
        String url = p.getString("url", "");
        if (pending(c) && !url.isEmpty()) {
            String name = p.getString("name", "model.task"), label = p.getString("label", "");
            long size = p.getLong("size", 0);
            String digest=p.getString("digest","");
            cancel(c);
            enqueue(c, url, name, size, digest,label,true);
        } else {
            autoStart(c, true);
        }
    }

    /** One line for the header and Settings. */
    static String describe(Context c) {
        if (!pending(c)&&LocalAi.model(c) != null) return null;
        long[] st = progress(c);
        String label = prefs(c).getString("label", "offline AI");
        if (st[0] == DownloadManager.STATUS_RUNNING || st[0] == DownloadManager.STATUS_PENDING) {
            return st[2] > 0 ? "Downloading " + label + ": " + (st[1] * 100 / st[2]) + "% of " + SettingsActivity.size(st[2]) : "Downloading " + label + "…";
        }
        if (st[0] == DownloadManager.STATUS_PAUSED) {
            return prefs(c).getBoolean("mobile", false) ? "Offline AI download paused: waiting for the internet" : "Offline AI download waiting for Wi-Fi" + (st[2] > 0 ? " (" + SettingsActivity.size(st[2]) + ")" : "");
        }
        return prefs(c).getString("error", null);
    }
}
