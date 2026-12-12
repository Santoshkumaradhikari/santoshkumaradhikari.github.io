# Nepal Browser 1.9.0 Beta 12 · build 30

12 December 2026. This is a signed beta for Android. The original web player is still available.

## What was ported

The build compiles the Java ExoPlayer core and HLS modules from the [SmartTube source revision](https://github.com/yuliskov/SmartTube/tree/d0f199eee5db3b46e2a6af54c75bd3c1efea9831/exoplayer-amzn-2.10.6/library). The upstream directory is exoplayer-amzn-2.10.6. The build uses 522 Java source files, not a downloaded SmartTube APK. The [build helper](native-engine.sh) pins the input hashes and compiles only the selected sources. It removes unused SharedModules imports and a disabled helper, and adds a transport check for HTTPS without embedded credentials. The engine [Apache 2.0 licence](app/assets/ExoPlayer-LICENSE.txt) and [SmartTube MIT notice](app/assets/SmartTube-LICENSE.txt) ship in assets.

NativePlayback is a phone activity written for Nepal Browser. It uses SimpleExoPlayer, ProgressiveMediaSource, HlsMediaSource and Android playback controls. Features include Fit, Crop, pinch scaling, playback speed, media session controls and manual PiP on supported phones. Native playback pauses when stopped. To return to a web page, use Back and resume the original video there. Position is passed into supported direct files, not synchronised back to the web page.

The TV application, remote interface, account flow, DASH and SABR modules, MediaServiceCore and YouTube stream resolution are not included. The SmartTube controller imports separate TV-specific services and models. A watch-page URL, protected video or browser blob is not a direct file or playlist. The core player cannot remove an advertisement embedded in a stream.

## Using the beta

1. In a regular tab, select Menu → Native video player. Review the detected URL or paste a trusted direct HTTPS MP4, WebM, M4V or M3U8 link. Confirm Play. Private tabs have no native handoff.
2. Native networking operates outside WebView and Shields. The app does not forward the browser cookie header. Media, playlist, redirect and segment hosts can see requests. Use only trusted streams. Compatibility depends on codecs and Android version. This older fork has not undergone an independent security review.
3. For YouTube use Settings → YouTube → Mute recognised YouTube ads. This local option starts off. With Shields on it looks for player ad markers and mutes the media element. It preserves pre-existing mute and a user unmute on the same ad. YouTube may change these markers. Non-skippable ads still run. The separate Skip button option requires an available control. SponsorBlock handles selected creator segments.

## Reproduction and outstanding tests

- SHA-256 of signed APK: `8f54df372d70601d41adce78a144f4cb4a449ebaa70aa831c8528e71180f1d12`.
- Certificate SHA-256: `1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5`.
- Run the verification script per README.md. Tests include direct-link rules, the engine’s MPEG audio frame parser, source handoff, optional muting, unmute, prior mute, existing skip controls and sponsor logic. The build reports deprecated APIs.
- No Android device was connected. Still required on hardware are launch and upgrade, actual MP4/WebM and HLS decoding, audio focus, rotation, pinch zoom, PiP, headset controls, returning to web playback and actual YouTube ad transitions. No claim of complete ad removal or end-to-end playback validation.
