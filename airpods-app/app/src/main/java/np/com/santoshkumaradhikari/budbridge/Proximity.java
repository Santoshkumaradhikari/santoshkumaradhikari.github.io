package np.com.santoshkumaradhikari.budbridge;

/**
 * Reads Apple's "proximity pairing" BLE advertisement (manufacturer data, company 0x004C,
 * message type 0x07, length 25). This is broadcast by the earbuds to everyone nearby, so it
 * may be visible on a compatible Android phone. Only the plain (unencrypted) part is read.
 *
 * Layout after the type/length bytes (d[0] .. d[24]):
 *   d[0] prefix 0x01   d[1..2] model code   d[3] status   d[4] bud battery nibbles
 *   d[5] high nibble = charging flags, low nibble = case battery   d[6] lid byte   d[7] colour
 *   d[9..24] encrypted (needs keys only the AAP channel can give us; not used)
 *
 * Bit meanings follow public community research (CAPod / OpenPods); the code here is our own.
 */
public final class Proximity {
    public static final int APPLE = 0x004C;
    public static final int TYPE_PROXIMITY = 0x07;
    public static final int LEN = 25;

    /** @param mfg bytes after the 2-byte company id (what ScanRecord.getManufacturerSpecificData returns). */
    public static PodState parse(byte[] mfg, int rssi, long now) {
        if (mfg == null) return null;
        int i = 0;
        // Apple packs several TLV messages into one advert; find the proximity one.
        while (i + 1 < mfg.length) {
            int type = mfg[i] & 0xFF, len = mfg[i + 1] & 0xFF;
            if (i + 2 + len > mfg.length) return null;
            if (type == TYPE_PROXIMITY && len == LEN) return parseMessage(mfg, i + 2, rssi, now);
            i += 2 + len;
        }
        return null;
    }

    static PodState parseMessage(byte[] b, int o, int rssi, long now) {
        if ((b[o] & 0xFF) != 0x01) return null; // other prefixes are not plain status frames
        int code = ((b[o + 1] & 0xFF) << 8) | (b[o + 2] & 0xFF);
        int status = b[o + 3] & 0xFF;
        int pods = b[o + 4] & 0xFF;
        int flags = (b[o + 5] & 0xF0) >> 4;
        int caseNib = b[o + 5] & 0x0F;
        int lidByte = b[o + 6] & 0xFF;

        PodState s = new PodState();
        s.source = PodState.Source.BLE;
        s.model = Models.byCode(code);
        s.rssi = rssi;
        s.lastSeen = now;
        s.color = b[o + 7] & 0xFF;

        // Bit 5 set: left bud is the primary one and its values sit in the low nibbles.
        boolean flipped = (status & 0x20) == 0;
        boolean thisInCase = (status & 0x40) != 0;
        boolean oneInCase = (status & 0x10) != 0;
        boolean bothInCase = (status & 0x04) != 0;

        if (s.model.has(Models.SINGLE)) {
            s.left = s.right = nibble(pods & 0x0F);
            s.leftCharging = s.rightCharging = (flags & 0x01) != 0;
            s.leftInEar = s.rightInEar = (status & 0x02) != 0;
            s.lid = PodState.Lid.NOT_IN_CASE;
            return s;
        }

        s.left = nibble(flipped ? (pods >> 4) : (pods & 0x0F));
        s.right = nibble(flipped ? (pods & 0x0F) : (pods >> 4));
        s.caseLevel = nibble(caseNib);
        s.leftCharging = s.left >= 0 && (flags & (flipped ? 0x02 : 0x01)) != 0;
        s.rightCharging = s.right >= 0 && (flags & (flipped ? 0x01 : 0x02)) != 0;
        s.caseCharging = s.caseLevel >= 0 && (flags & 0x04) != 0;

        boolean swap = flipped ^ thisInCase;
        s.leftInEar = (status & (swap ? 0x08 : 0x02)) != 0;
        s.rightInEar = (status & (swap ? 0x02 : 0x08)) != 0;
        s.leftPrimary = ((status & 0x20) != 0) ^ thisInCase;

        if (bothInCase) {
            s.leftInCase = s.rightInCase = true;
            s.leftInEar = s.rightInEar = false;
        } else if (oneInCase || thisInCase) {
            // Exactly one bud is in the case. Prefer the one that is not in an ear; if neither
            // is in an ear, the charging one is in the case.
            if (s.leftInEar != s.rightInEar) { s.leftInCase = !s.leftInEar; s.rightInCase = !s.rightInEar; }
            else if (s.leftCharging != s.rightCharging) { s.leftInCase = s.leftCharging; s.rightInCase = s.rightCharging; }
        }

        boolean caseContext = thisInCase || oneInCase || bothInCase;
        if (!caseContext) s.lid = PodState.Lid.NOT_IN_CASE;
        else if (!(thisInCase || bothInCase)) s.lid = PodState.Lid.UNKNOWN; // stale lid byte from the outside bud
        else s.lid = ((lidByte >> 3) & 1) == 0 ? PodState.Lid.OPEN : PodState.Lid.CLOSED;

        // The case only reports battery while a bud is inside it.
        if (!caseContext) { s.caseLevel = PodState.UNKNOWN; s.caseCharging = false; }
        return s;
    }

    /** 0..10 means tens of percent; 15 means "not available". */
    static int nibble(int v) {
        return v >= 0 && v <= 10 ? v * 10 : PodState.UNKNOWN;
    }

    /** Builds a frame in the same format; used by the simulator and the tests. */
    public static byte[] build(int code, boolean leftPrimary, int left, int right, int caseLvl,
                               boolean lCh, boolean rCh, boolean caseCh,
                               boolean lEar, boolean rEar, boolean lCase, boolean rCase, boolean lidOpen) {
        byte[] b = new byte[2 + LEN];
        b[0] = TYPE_PROXIMITY; b[1] = LEN; b[2] = 0x01;
        b[3] = (byte) (code >> 8); b[4] = (byte) code;
        boolean both = lCase && rCase, one = lCase ^ rCase;
        // The broadcasting bud: the primary unless it sits in the case while the other is out.
        boolean primaryInCase = leftPrimary ? lCase : rCase;
        boolean thisInCase = both || (one && primaryInCase);
        boolean leftLow = leftPrimary ^ thisInCase; // left in low nibbles?
        int status = 0;
        // flipped == !bit5, and leftLow == !flipped  => bit5 = leftLow
        if (leftLow) status |= 0x20;
        if (thisInCase) status |= 0x40;
        if (one) status |= 0x10;
        if (both) status |= 0x04;
        boolean swap = !leftLow ^ thisInCase; // == flipped ^ thisInCase
        if (lEar) status |= swap ? 0x08 : 0x02;
        if (rEar) status |= swap ? 0x02 : 0x08;
        b[5] = (byte) status;
        int ln = toNib(left), rn = toNib(right);
        b[6] = (byte) (leftLow ? ((rn << 4) | ln) : ((ln << 4) | rn));
        int fl = 0;
        if (lCh) fl |= leftLow ? 0x01 : 0x02;
        if (rCh) fl |= leftLow ? 0x02 : 0x01;
        if (caseCh) fl |= 0x04;
        b[7] = (byte) ((fl << 4) | toNib(caseLvl));
        b[8] = (byte) (lidOpen ? 0x31 : 0x39);
        b[9] = 0x00;
        for (int i = 11; i < b.length; i++) b[i] = (byte) (i * 37);
        return b;
    }

    private static int toNib(int pct) { return pct < 0 ? 0x0F : Math.min(10, (pct + 5) / 10); }

    private Proximity() {}
}
