package np.com.santoshkumaradhikari.browser;

final class VideoSize {
    static float limit(float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale)) return 1f;
        return Math.max(.5f, Math.min(4f,scale));
    }
    static float factor(String mode) {
        return "zoom".equals(mode) ? 1.25f : "zoom2".equals(mode) ? 1.5f : 1f;
    }
}
