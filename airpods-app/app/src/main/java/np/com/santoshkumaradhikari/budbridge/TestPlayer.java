package np.com.santoshkumaradhikari.budbridge;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;

/**
 * A quiet test tone with a real media session, so the simulator can check that ear detection
 * really pauses and resumes playback through Android's media keys.
 */
final class TestPlayer {
    private static AudioTrack track;
    private static MediaSession session;

    static boolean isOn() { return track != null; }

    static void start(Context c) {
        if (track != null) return;
        int rate = 22050, n = rate; // one second, looped
        short[] pcm = new short[n];
        for (int i = 0; i < n; i++) pcm[i] = (short) (Math.sin(2 * Math.PI * 440 * i / rate) * 600);
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build();
        track.write(pcm, 0, n);
        track.setLoopPoints(0, n, -1);
        Hub hub = Hub.get(c);
        session = new MediaSession(c, "BudBridgeTest");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPause() { track.pause(); state(PlaybackState.STATE_PAUSED); hub.reactions().note("Test player: PAUSE key received"); }
            @Override public void onPlay() { track.play(); state(PlaybackState.STATE_PLAYING); hub.reactions().note("Test player: PLAY key received"); }
        });
        session.setActive(true);
        track.play();
        state(PlaybackState.STATE_PLAYING);
        hub.reactions().note("Test player: playing");
    }

    static void stop() {
        if (track == null) return;
        track.stop(); track.release(); track = null;
        session.release(); session = null;
    }

    private static void state(int st) {
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE)
                .setState(st, 0, 1f).build());
    }

    private TestPlayer() {}
}
