// Copied from browser-app/src/.../VideoSize.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

final class VideoSize {
    static boolean validStep(float scale) { return scale > 0 && !Float.isInfinite(scale); }
    static float limit(float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale)) return 1f;
        return Math.max(.5f, Math.min(4f,scale));
    }
    static float factor(String mode) {
        return "zoom".equals(mode) ? 1.25f : "zoom2".equals(mode) ? 1.5f : 1f;
    }
}
