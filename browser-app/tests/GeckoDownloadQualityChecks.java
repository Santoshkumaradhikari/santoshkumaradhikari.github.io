package np.com.santoshkumaradhikari.browser.gecko;

import java.util.List;

public final class GeckoDownloadQualityChecks {
    static final String URL = "https://example.invalid/master.m3u8";
    static int count;
    static void check(boolean ok) { if (!ok) throw new AssertionError("Check " + (count + 1)); count++; }
    static void refused(String text, boolean master, String reason) throws Exception {
        try {
            if (master) HlsStream.variants(URL, text);
            else HlsStream.mediaPlan(URL, text);
            throw new AssertionError("Expected refusal: " + reason);
        } catch (HlsStream.Refused e) { check(e.getMessage().contains(reason)); }
    }
    public static void main(String[] args) throws Exception {
        String vod = "#EXTM3U\n#EXTINF:3,\nseg.ts\n#EXT-X-ENDLIST\n";
        String master = "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"external\",URI=\"audio.m3u8\"\n"
                + "#EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=640x360\nlow.m3u8\n"
                + "#EXT-X-STREAM-INF:BANDWIDTH=4500000,AVERAGE-BANDWIDTH=2400000,RESOLUTION=1920x1080,FRAME-RATE=60\nhigh.m3u8\n"
                + "#EXT-X-STREAM-INF:BANDWIDTH=3000000,AVERAGE-BANDWIDTH=2000000,RESOLUTION=1920x1080\nhigh-small.m3u8\n"
                + "#EXT-X-STREAM-INF:BANDWIDTH=7000000,RESOLUTION=3840x2160,AUDIO=\"external\"\nuhd.m3u8\n"
                + "#EXT-X-STREAM-INF:BANDWIDTH=4500000\nhigh.m3u8\n";
        List<HlsStream.Variant> v = HlsStream.variants(URL, master);
        check(v.size() == 4);
        check(v.get(0).height == 2160 && v.get(0).separateAudio);
        check(v.get(1).quality().equals("1080p (1920 × 1080)"));
        check(!v.get(1).separateAudio && v.get(1).url.equals("https://example.invalid/high.m3u8"));
        check(v.get(1).estimate(120) == 36_000_000);
        check(v.get(2).estimate(120) == 30_000_000);
        check(v.get(3).rate() == 1_000_000 && v.get(3).estimate(120) == -1);
        check(v.get(1).estimate(Double.NaN) == -1 && v.get(1).estimate(0) == -1);
        check(HlsStream.variants(URL, vod).isEmpty());
        check(HlsStream.mediaPlan(URL, vod).seconds == 3 && HlsStream.mediaPlan(URL, vod).parts.size() == 1);
        check(HlsStream.mediaPlan(URL, vod.replace("#EXTINF:3", "#EXT-X-KEY:METHOD=NONE\n#EXTINF:3")).seconds == 3);
        refused(master + "#EXT-X-SESSION-KEY:METHOD=AES-128,URI=\"secret.key\"\n", true, "protected");
        refused(vod.replace("#EXTINF:3", "#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"secret.key\"\n#EXTINF:3"), false, "protected");
        refused(vod + "#EXT-X-KEY:URI=\"secret.key\"\n", false, "protected");
        refused(vod + "#EXT-X-KEY\n", false, "protected");
        refused(vod.replace("#EXT-X-ENDLIST", ""), false, "live stream");
        refused(vod.replace("seg.ts", "#EXT-X-BYTERANGE:12@0\nseg.ts"), false, "layout");
        refused(master, false, "could not be read");
        System.out.println(count + " fixture checks passed.");
    }
}
