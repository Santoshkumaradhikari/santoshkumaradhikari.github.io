package np.com.santoshkumaradhikari.browser.gecko;

public final class DirectCastUrlChecks {
    private static int cases;
    private static void expect(String url, String mime) {
        cases++;
        if (!java.util.Objects.equals(DirectCastUrl.mime(url), mime))
            throw new AssertionError("Wrong Cast decision for " + url);
    }
    public static void main(String[] args) {
        expect("https://media.w3.org/video.MP4", "video/mp4");
        expect("HTTPS://a.b.net:443/clip.WebM", "video/webm");
        expect("https://audio.wikimedia.org/a%20b.mp3", "audio/mpeg");
        for (String blocked : new String[] {null, "", "http://media.w3.org/movie.mp4",
                "file:///sdcard/Download/a.mp4", "data:video/mp4,a.mp4", "content://file/a.mp4",
                "blob:https://media.w3.org/clip.mp4", "https://media.w3.org:8080/video.mp4",
                "https://someone:password@media.w3.org/video.mp4", "https://media.w3.org/movie.mp4?token=x",
                "https://media.w3.org/movie.mp4?", "https://media.w3.org/movie.mp4#t=15",
                "https://127.0.0.1/clip.mp4", "https://[::1]/clip.mp4", "https://192.168.1.2/clip.mp4",
                "https://bell.local/a.mp4", "https://a.internal/a.mp4", "https://foo/a.mp4",
                "https://a.b.net/stream.m3u8", "https://a.b.net/stream.mpd", "https://a.b.net/movie",
                "https://a.b.net/movie.mp4/extra", "https://www.youtube.com/watch.mp4",
                "https://youtu.be/video.mp4", "https://assets.netflix.com/video.mp4",
                "https://r2.cdn.nflxvideo.net/video.mp4", "https://r3.googlevideo.com/a.mp4",
                "https://a.b.net/clip.mp4\n", "https://bad host.net/clip.mp4",
                "https://badhost.net/a%2emp4", "https://a.b.net/" + "x".repeat(2049) + ".mp4"})
            expect(blocked, null);
        System.out.println(cases + " direct Cast URL decisions passed");
    }
}
