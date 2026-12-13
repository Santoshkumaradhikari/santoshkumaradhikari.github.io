# Nepal Browser 1.9.0 Beta 27 • build 45

APK SHA-256 `e64a24436079349e9d277c9234310a055efe82175884cfb60f7dba5fc73eec49`

## Watch-page alternatives

Use Menu → YouTube player options on a regular HTTPS YouTube watch page. Try the separate YouTube in-app player, the installed YouTube application, a supported installed browser or the existing experimental ExoPlayer path. The original tab remains available. The chooser can be used even if the watch page never begins playback.

The in-app option uses YouTube’s embedded player in a separate WebView with the application ID as the base origin. It sends a validated video ID and a requested starting time. Tap Play. If Android allows PiP and playback starts, use PiP or Home. The player reports loading, playback, buffering and errors. Retry starts over from the originally requested time. Back returns to the original tab. Playback may require another tap and positions are not synchronised on return.

The embedded player shares the regular WebView profile. Its separate controls do not use the browser’s injected scripts, ad filters or styles. It has no JavaScript bridge to Android. Third-party cookies, file and content access and mixed content are disabled. YouTube may show ads or refuse playback. The player does not promise 4K or support for every title.

For other public HTTPS links, Open in another browser displays supported installed browsers. Review the URL before sending it. YouTube handoffs use a reduced watch URL with the ID and optional time. The selected app controls its own settings, cookies, extensions and video behaviour. No full Chromium binary or Chrome extension runtime was added.

## Scope

The original direct ExoPlayer path still requires a compatible combined stream. The embedded player is an alternative for watch pages. A successful menu test or player launch alone is insufficient to claim a live video played. Samsung hardware, live ads and 4K require separate checks.
