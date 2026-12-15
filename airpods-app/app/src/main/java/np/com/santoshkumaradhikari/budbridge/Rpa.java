package np.com.santoshkumaradhikari.budbridge;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * Recognises your own earbuds among everyone's. Earbuds change their Bluetooth address every few
 * minutes ("resolvable private address"); the address carries a hash made with a secret key (IRK)
 * that the earbuds hand to the phone over the control channel. If the hash matches our stored key,
 * the advert is from our earbuds. The maths is the "ah" function of the Bluetooth Core
 * Specification (Vol 3, Part H, 2.2.2); this implementation is our own.
 */
final class Rpa {
    /** @param address "AA:BB:CC:DD:EE:FF" as Android prints it (most significant byte first)
     *  @param irk the 16-byte key as the earbuds send it */
    static boolean matches(String address, byte[] irk) {
        if (address == null || irk == null || irk.length != 16) return false;
        byte[] a = parse(address);
        if (a == null || (a[0] & 0xC0) != 0x40) return false; // not a resolvable private address
        byte[] prand = {a[0], a[1], a[2]};
        byte[] hash = {a[3], a[4], a[5]};
        // The earbuds send the key least significant byte first; accept either order to be safe.
        return eq(ah(reverse(irk), prand), hash) || eq(ah(irk, prand), hash);
    }

    /** ah(k, r) = e(k, 0^104 || r) mod 2^24, all values most significant byte first. */
    static byte[] ah(byte[] keyMsbFirst, byte[] r) {
        try {
            byte[] block = new byte[16];
            System.arraycopy(r, 0, block, 13, 3);
            Cipher c = Cipher.getInstance("AES/ECB/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyMsbFirst, "AES"));
            byte[] out = c.doFinal(block);
            return new byte[]{out[13], out[14], out[15]};
        } catch (Exception e) {
            return new byte[3];
        }
    }

    static byte[] parse(String address) {
        String[] p = address.split(":");
        if (p.length != 6) return null;
        byte[] b = new byte[6];
        try { for (int i = 0; i < 6; i++) b[i] = (byte) Integer.parseInt(p[i], 16); }
        catch (NumberFormatException e) { return null; }
        return b;
    }

    static byte[] reverse(byte[] in) {
        byte[] o = new byte[in.length];
        for (int i = 0; i < in.length; i++) o[i] = in[in.length - 1 - i];
        return o;
    }

    private static boolean eq(byte[] x, byte[] y) {
        return x[0] == y[0] && x[1] == y[1] && x[2] == y[2];
    }

    private Rpa() {}
}
