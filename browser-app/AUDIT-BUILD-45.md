# Nepal Browser 1.9.0 Beta 27 • build 45

APK SHA-256 `a3574f0859914fc9b368901b00e93225b47a1b96d7d89ff4405757d5a623df06`

## Watch-page alternatives

Choose Menu → Play a YouTube link from any regular tab for the embedded player. Enter an HTTPS watch, Shorts, live, embed or youtu.be link, or the 11-character video ID. A numeric start time is kept where available. No clipboard is read automatically.

Use Menu → YouTube player options on a regular HTTPS YouTube watch page. Try the separate YouTube in-app player, the installed YouTube application, a supported installed browser or the existing experimental ExoPlayer path. The original tab remains available. The chooser can be used even if the watch page never begins playback.

The in-app option uses YouTube’s embedded player in a separate WebView with the application ID as the base origin. It sends a validated video ID and a requested starting time. Tap Play. If Android allows PiP and playback starts, use PiP or Home. The player reports loading, playback, buffering and errors. Retry starts over from the originally requested time. Back returns to the original tab. Playback may require another tap and positions are not synchronised on return.

The embedded player shares the regular WebView profile. Its separate controls do not use the browser’s injected scripts, ad filters or styles. It has no JavaScript bridge to Android. Third-party cookies, file and content access and mixed content are disabled. YouTube may show ads or refuse playback. The player does not promise 4K or support for every title.

For other public HTTPS links, Open in another browser displays supported installed browsers. Review the URL before sending it. YouTube handoffs use a reduced watch URL with the ID and optional time. The selected app controls its own settings, cookies, extensions and video behaviour. No full Chromium binary or Chrome extension runtime was added.

## Scope

The original direct ExoPlayer path still requires a compatible combined stream. The embedded player is an alternative for watch pages. A successful menu test or player launch alone is insufficient to claim a live video played. Samsung hardware, live ads and 4K require separate checks.

## Build 45 validation

The signed APK matched the 39 payload files from the clean build. 449 Java and ZIP checks, 250 media checks and 16 Shields checks passed. The [Android 15 test](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/49098396223) verified native video playback, a visible caption, track menus, native PiP and simulated web playback recovery via Home and the PiP button. The standalone link dialog launched the embedded player for video M7lc1UVf-VE. YouTube returned a sign-in verification prompt when Play was tapped. No live YouTube playback or PiP success was measured. The run failed its final Back assertion, which searched the full activity dump including history.

The [follow-up run](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/49099028047) on the same signed APK passed. It verified the embedded player loaded, the Back button returned to the foreground BrowserActivity, and its menu was visible. This test did not play the YouTube video.
