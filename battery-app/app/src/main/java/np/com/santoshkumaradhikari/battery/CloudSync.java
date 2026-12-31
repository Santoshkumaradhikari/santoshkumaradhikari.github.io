package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Multi-phone cloud sync (49) through the user's own cloud drive (Google Drive, OneDrive, Dropbox,
 * Nextcloud… anything that shows up in Android's file picker). No account or server of ours.
 *
 * Each phone writes its own end-to-end encrypted sync file (same format as the encrypted backup)
 * and reads the other phones' files. The cloud provider only ever sees ciphertext. All phones use
 * the same sync password; it is kept on the phone wrapped by an Android Keystore key, so it never
 * leaves the device in readable form.
 */
public final class CloudSync {
    static final String K_PW = "sync_pw", K_OWN = "sync_own", K_PEERS = "sync_peers", K_LAST = "sync_last",
            K_STATUS = "sync_status", K_DIRTY = "sync_dirty", K_ATTEMPT="sync_attempt", ALIAS = "battery_sync";
    static final long INTERVAL = 6 * Stats.HOUR;

    public static boolean hasPassword(Context c) { return new Prefs(c).s(K_PW, null) != null; }
    public static Uri own(Context c) { String s = new Prefs(c).s(K_OWN, null); return s == null ? null : Uri.parse(s); }

    public static List<Uri> peers(Context c) {
        List<Uri> out = new ArrayList<>();
        String s = new Prefs(c).s(K_PEERS, "");
        for (String x : s.split("\n")) if (!x.trim().isEmpty()) out.add(Uri.parse(x.trim()));
        return out;
    }

    public static String status(Context c) { return new Prefs(c).s(K_STATUS, "Not set up."); }
    public static long last(Context c) { return new Prefs(c).l(K_LAST, 0); }
    public static boolean enabled(Context c) { return hasPassword(c) && own(c) != null; }

    // ---------- setup ----------
    public static void setPassword(Context c, char[] pw) throws Exception {
        ByteBuffer enc = StandardCharsets.UTF_8.encode(CharBuffer.wrap(pw));
        byte[] plain = Arrays.copyOf(enc.array(), enc.limit());
        Arrays.fill(enc.array(), (byte) 0);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.ENCRYPT_MODE, keystoreKey());
        byte[] ct = ci.doFinal(plain);
        Arrays.fill(plain, (byte) 0);
        ByteBuffer b = ByteBuffer.allocate(1 + ci.getIV().length + ct.length);
        b.put((byte) ci.getIV().length).put(ci.getIV()).put(ct);
        new Prefs(c).put(K_PW, Base64.encodeToString(b.array(), Base64.NO_WRAP));
    }

    static char[] password(Context c) throws Exception {
        String s = new Prefs(c).s(K_PW, null);
        if (s == null) return null;
        byte[] all = Base64.decode(s, Base64.NO_WRAP);
        int ivLen = all[0];
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.DECRYPT_MODE, keystoreKey(), new GCMParameterSpec(128, all, 1, ivLen));
        byte[] plain = ci.doFinal(all, 1 + ivLen, all.length - 1 - ivLen);
        char[] pw = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(plain)).toString().toCharArray();
        Arrays.fill(plain, (byte) 0);
        return pw;
    }

    static SecretKey keystoreKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return g.generateKey();
    }

    static void persist(Context c, Uri u, boolean write) {
        int f = Intent.FLAG_GRANT_READ_URI_PERMISSION | (write ? Intent.FLAG_GRANT_WRITE_URI_PERMISSION : 0);
        c.getContentResolver().takePersistableUriPermission(u, f);
    }

    public static void setOwn(Context c, Uri u) {
        persist(c, u, true);
        new Prefs(c).put(K_OWN, u.toString());
        new Prefs(c).put(K_DIRTY, true);
    }

    public static void addPeer(Context c, Uri u) {
        persist(c, u, false);
        List<Uri> p = peers(c);
        if (!p.contains(u)) p.add(u);
        save(c, p);
    }

    public static void removePeer(Context c, Uri u) {
        List<Uri> p = peers(c); p.remove(u); save(c, p);
        try { c.getContentResolver().releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (RuntimeException ignored) { }
    }

    static void save(Context c, List<Uri> p) {
        StringBuilder b = new StringBuilder();
        for (Uri u : p) b.append(u).append('\n');
        new Prefs(c).put(K_PEERS, b.toString());
    }

    public static void stop(Context c) {
        Uri o = own(c);
        if (o != null) try { c.getContentResolver().releasePersistableUriPermission(o, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION); } catch (RuntimeException ignored) { }
        for (Uri u : peers(c)) removePeer(c, u);
        Prefs p = new Prefs(c);
        p.put(K_OWN, null); p.put(K_PEERS, null); p.put(K_PW, null); p.put(K_STATUS, "Turned off.");
        new android.util.AtomicFile(new java.io.File(c.getFilesDir(),"last-complete-sync.enc")).delete();
    }

    // ---------- run ----------
    /** Called from the monitor service; does nothing unless set up and due. Never on the main thread. */
    public static void maybeSync(Context c, boolean force) {
        Prefs p = new Prefs(c);
        if (!enabled(c)) return;
        boolean due = System.currentTimeMillis() - p.l(K_LAST, 0) > INTERVAL || p.b(K_DIRTY, false);
        if (!due && !force) return;
        if(!force && System.currentTimeMillis()-p.l(K_ATTEMPT,0)<5*60_000L && System.currentTimeMillis()>=p.l(K_ATTEMPT,0))return;
        syncNow(c);
    }

    public static synchronized String syncNow(Context c) {
        Prefs p = new Prefs(c);
        StringBuilder msg = new StringBuilder();
        char[] pw = null;
        boolean success=false;
        long started=System.currentTimeMillis();
        p.put(K_ATTEMPT,started);
        try {
            pw = password(c);
            if (pw == null) return "Set a sync password first.";
            Uri o = own(c);
            boolean uploadOk=false;
            if (o != null) {
                try { Exporter.backup(c, o, pw, true); uploadOk=true; msg.append("Uploaded and verified this phone. "); }
                catch (Exception e) { msg.append("Upload failed (").append(e.getClass().getSimpleName()).append("): choose the sync file again. "); }
            }
            int ok = 0, bad = 0;
            for (Uri u : peers(c)) {
                try {
                    String r = Exporter.restore(c, u, pw, true);
                    if (r.startsWith("Added")) ok++; else { bad++; msg.append(r).append(' '); }
                } catch (Exception e) { bad++; msg.append("A phone's file could not be read. "); }
            }
            success=uploadOk && bad==0;
            if (!peers(c).isEmpty()) msg.append("Read ").append(ok).append(" other phone").append(ok == 1 ? "" : "s").append(bad > 0 ? ", " + bad + " failed." : ".");
        } catch (Exception e) {
            msg.append("Sync key unavailable — set the sync password again.");
        } finally {
            if (pw != null) Arrays.fill(pw, '\0');
        }
        if(!enabled(c))return "Sync turned off.";
        if(success) p.put(K_LAST, System.currentTimeMillis());
        p.put(K_DIRTY, !success || p.l("sync_dirty_epoch",0)>started);
        p.put(K_STATUS, msg.toString().trim());
        return msg.toString().trim();
    }

    /** Ask for an upload at the next service tick (after a session ends). */
    public static void markDirty(Context c) { Prefs p=new Prefs(c);p.put("sync_dirty_epoch",System.currentTimeMillis());p.put(K_DIRTY,true); }
}
