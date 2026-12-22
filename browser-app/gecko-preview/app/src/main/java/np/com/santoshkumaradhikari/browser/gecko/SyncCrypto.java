package np.com.santoshkumaradhikari.browser.gecko;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * End-to-end encryption for Nepal Browser sync. Pure Java, so it is tested on a computer as well as on the phone.
 *
 * The sync key is 32 random bytes made on the first phone. It never leaves your phones except as the sync code you
 * type on another phone. Every synced record is gzip-compressed, then sealed with AES-256-GCM using a fresh random
 * 12-byte nonce; the record's kind (bookmarks, settings, history, meta) is bound in as associated data, so a record
 * cannot be moved to another kind without the check failing. The server only ever sees "v1." + base64 ciphertext.
 */
final class SyncCrypto {
    private SyncCrypto() { }

    static final String CHECK = "nepal-browser-sync-v1";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    static byte[] newKey() {
        byte[] k = new byte[32];
        RANDOM.nextBytes(k);
        return k;
    }

    /** The sync code: base32 of key + 2 check bytes, in groups of four, e.g. "ABCD-EFGH-…" (14 groups). */
    static String code(byte[] key) {
        if (key == null || key.length != 32) throw new IllegalArgumentException("key");
        byte[] all = Arrays.copyOf(key, 34);
        byte[] sum = sha256(key);
        all[32] = sum[0];
        all[33] = sum[1];
        String raw = base32(all);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            if (i > 0 && i % 4 == 0) b.append('-');
            b.append(raw.charAt(i));
        }
        return b.toString();
    }

    /** The key in a typed sync code, or null when it is mistyped (the 2 check bytes catch almost every typo). */
    static byte[] parseCode(String code) {
        if (code == null) return null;
        StringBuilder b = new StringBuilder();
        for (char ch : code.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            if (ch == '0') ch = 'O';
            else if (ch == '1') ch = 'I';
            else if (ch == '8') ch = 'B';
            if (B32.indexOf(ch) >= 0) b.append(ch);
        }
        byte[] all = unbase32(b.toString());
        if (all == null || all.length != 34) return null;
        byte[] key = Arrays.copyOf(all, 32);
        byte[] sum = sha256(key);
        return sum[0] == all[32] && sum[1] == all[33] ? key : null;
    }

    /** A short, non-secret name for the key, to tell two sync chains apart in diagnostics. */
    static String keyId(byte[] key) {
        byte[] s = sha256(concat("nb-sync-id|".getBytes(StandardCharsets.UTF_8), key));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 4; i++) b.append(String.format("%02x", s[i] & 255));
        return b.toString();
    }

    static String seal(byte[] key, String kind, String text) throws Exception {
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        c.updateAAD(("nb-sync-v1|" + kind).getBytes(StandardCharsets.UTF_8));
        byte[] ct = c.doFinal(gzip(text.getBytes(StandardCharsets.UTF_8)));
        return "v1." + Base64.getEncoder().encodeToString(concat(iv, ct));
    }

    /** The text of a sealed record, or null when the key, the kind or the data is wrong. */
    static String open(byte[] key, String kind, String sealed) {
        try {
            if (sealed == null || !sealed.startsWith("v1.")) return null;
            byte[] all = Base64.getDecoder().decode(sealed.substring(3));
            if (all.length < 12 + 16) return null;
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, all, 0, 12));
            c.updateAAD(("nb-sync-v1|" + kind).getBytes(StandardCharsets.UTF_8));
            byte[] plain = gunzip(c.doFinal(all, 12, all.length - 12), 8 * 1024 * 1024);
            return plain == null ? null : new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) { return null; }
    }

    // ---------- helpers ----------
    static byte[] sha256(byte[] b) {
        try { return MessageDigest.getInstance("SHA-256").digest(b); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static byte[] concat(byte[] a, byte[] b) {
        byte[] r = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }
    private static byte[] gzip(byte[] b) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(out)) { z.write(b); }
        return out.toByteArray();
    }
    private static byte[] gunzip(byte[] b, int max) throws Exception {
        try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(b)); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = z.read(buf)) > 0) {
                if (out.size() + n > max) return null;
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }
    static String base32(byte[] data) {
        StringBuilder b = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte x : data) {
            buffer = (buffer << 8) | (x & 255);
            bits += 8;
            while (bits >= 5) { b.append(B32.charAt((buffer >> (bits - 5)) & 31)); bits -= 5; }
        }
        if (bits > 0) b.append(B32.charAt((buffer << (5 - bits)) & 31));
        return b.toString();
    }
    static byte[] unbase32(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int buffer = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            int v = B32.indexOf(s.charAt(i));
            if (v < 0) return null;
            buffer = (buffer << 5) | v;
            bits += 5;
            if (bits >= 8) { out.write((buffer >> (bits - 8)) & 255); bits -= 8; }
        }
        return out.toByteArray();
    }
}
