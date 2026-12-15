package np.com.santoshkumaradhikari.budbridge;

/**
 * Turns the head-tracking stream into a nod (yes) or a shake (no).
 * Orientation maths follows the LibrePods notes: pitch and yaw come from the 2nd and 3rd
 * orientation values; the first samples set the neutral position.
 */
public final class HeadGestures {
    public static final int NONE = 0, NOD = 1, SHAKE = 2;
    private static final int CALIBRATE = 8;
    private static final float SWING = 12f;      // degrees each way
    private static final long WINDOW_MS = 1600;

    private int n;
    private long s2, s3;
    private float n2, n3;
    public float pitch, yaw;

    // swing tracking
    private int pDir, yDir, pSwings, ySwings;
    private long pStart, yStart;

    public void reset() { n = 0; s2 = s3 = 0; pDir = yDir = pSwings = ySwings = 0; pitch = yaw = 0; }

    public boolean calibrated() { return n >= CALIBRATE; }

    /** @return NOD, SHAKE or NONE */
    public int feed(int o1, int o2, int o3, long now) {
        if (n < CALIBRATE) {
            s2 += o2; s3 += o3; n++;
            if (n == CALIBRATE) { n2 = s2 / (float) CALIBRATE; n3 = s3 / (float) CALIBRATE; }
            return NONE;
        }
        float a = o2 - n2, b = o3 - n3;
        pitch = (a + b) / 2f / 32000f * 180f;
        yaw = (a - b) / 2f / 32000f * 180f;

        int pd = pitch > SWING ? 1 : pitch < -SWING ? -1 : 0;
        if (pd != 0 && pd != pDir) {
            if (pSwings == 0 || now - pStart > WINDOW_MS) { pSwings = 0; pStart = now; }
            pSwings++; pDir = pd;
        }
        int yd = yaw > SWING ? 1 : yaw < -SWING ? -1 : 0;
        if (yd != 0 && yd != yDir) {
            if (ySwings == 0 || now - yStart > WINDOW_MS) { ySwings = 0; yStart = now; }
            ySwings++; yDir = yd;
        }
        // Two opposite swings inside the window = one gesture.
        if (pSwings >= 2 && Math.abs(pitch) > Math.abs(yaw)) { clearSwings(); return NOD; }
        if (ySwings >= 2 && Math.abs(yaw) > Math.abs(pitch)) { clearSwings(); return SHAKE; }
        return NONE;
    }

    private void clearSwings() { pSwings = ySwings = 0; pDir = yDir = 0; }

    /** Builds a head-tracking packet with the given raw values (simulator and tests). */
    public static byte[] packet(int o1, int o2, int o3) {
        byte[] p = new byte[70];
        p[0] = 4; p[2] = 4; p[4] = Aap.OP_HEAD;
        put(p, 43, o1); put(p, 45, o2); put(p, 47, o3);
        return p;
    }

    private static void put(byte[] p, int o, int v) { p[o] = (byte) v; p[o + 1] = (byte) (v >> 8); }
}
