# Nepal Browser Beta 26 • build 44

Signed APK SHA-256 `dbaebf331fac130ed3ec5d1d7e71e1181c9f5099dec2c603671fb5099ffb082f`

## Native player

Use Menu → Native video player with a trusted HTTPS MPD or M3U8 manifest. The player can read separate video and audio representations from a compatible manifest. Press and hold the picture or tap Tracks for Quality, Audio and Subtitles (CC). Automatic lets ExoPlayer choose. The manual list filters to formats the renderer reports as handled. 3840 × 2160 requires both an available track and device support. The text overlay uses plain text. It omits bitmap subtitles and authored placement.

DASH uses the same pinned engine archive as HLS and excludes the optional SmartTube-specific parser. The player has no YouTube watch URL resolver, separate YouTube audio retrieval or DRM licence support. Native playback contacts the servers in the manifest outside WebView. Only use trusted sources.

## Browser playback

Video quality and captions displays the active frame dimensions. Where a top-level web video exposes text tracks, choose one or switch them off. YouTube controls its own stream quality and often its own captions. The experimental direct option remains restricted to progressive candidates. The menu can now be opened on recognised watch pages even before playback is detected. Additional promoted card and visible Skip checks complement the existing ad controls. Unrecognised and stitched ads can still appear.

## Extensions

One simple Manifest V3 CSS content script can target up to 16 exact HTTPS hosts. A confirmation lists the sites. Imported styles operate in regular tabs. No Chrome Web Store, JavaScript extension runtime or new Chromium binary is included.

## Samsung verification still needed

On the Galaxy S24 Ultra enable picture-in-picture for Nepal Browser in Android settings. Play the same YouTube video for 30 seconds, press Home, move and resize the PiP window, then confirm that playback advances for another 30 seconds. Pause manually and check that it stays paused. Repeat with the browser PiP button, then with a downloaded video. Record the Android and WebView versions and which step failed if the results differ.

## Results for build 44

423 Java and ZIP checks, 245 media checks and 16 panel checks passed. The rebuilt APK matched all 39 payload entries. All 44 archived checksums matched the files.

The [Android 15 emulator run](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/49082832592) opened all three menus by long press, selected a text track and verified the caption on screen. It selected the second of two language-tagged test tones and the 320 × 180 video track. Playback continued in native PiP. The simulated web video resumed after an interruption via Home and via the PiP button.

The public YouTube probe did not start a native activity or media session. The emulator test does not establish live YouTube PiP recovery, 4K playback, real-world DASH compatibility, an ad removal rate or Samsung-specific behaviour.
