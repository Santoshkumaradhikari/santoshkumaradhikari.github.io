package np.com.santoshkumaradhikari.budbridge;

/** Pure geometry for controls; invalid coordinates never trigger a device setting. */
final class ControlGeometry {
    static int segment(float x, float width, int count) {
        if (!Float.isFinite(x) || !Float.isFinite(width) || width <= 0 || x < 0 || x > width || count < 1) return -1;
        return Math.min(count - 1, (int) (x / width * count));
    }
    static int percent(float x, float width, float margin) {
        if (!Float.isFinite(x) || !Float.isFinite(width) || !Float.isFinite(margin) || margin < 0 || width <= 2 * margin) return -1;
        return Math.round(Math.max(0, Math.min(1, (x - margin) / (width - 2 * margin))) * 100);
    }
    private ControlGeometry() {}
}
