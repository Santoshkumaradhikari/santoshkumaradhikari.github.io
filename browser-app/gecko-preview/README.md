# Nepal Browser — GeckoView preview

This is a separate experimental Android app target. It reuses the production browser's Nepal-red/white toolbar treatment and its address-bar, tab-count, menu and navigation-control layout cues while using Mozilla GeckoView for web pages. It is intentionally isolated from the shipping WebView app.

## Current preview scope

- GeckoView runtime and per-tab Gecko sessions
- Production browser toolbar layout/icons/colors, address/search bar, back/forward, reload, home and simple tab switcher
- Google account authorization URLs routed to Android Custom Tabs
- External handling for non-web URI schemes
- Gecko lifecycle activation and loading progress
- Private sessions; non-private bookmarks and recent history
- Gecko tracking protection, GPC signal, in-page find, and Gecko storage data clearing
- Content permission prompts, Android camera/microphone/location permission requests, and response-stream downloads
- Gecko video PiP clone sessions, fullscreen toolbar hiding and Android PiP window

## Not at feature parity

This is not a production-ready replacement APK. The current implementation does not yet port the existing filter-list Shields levels/counts/site exceptions, durable tab/session restore, upload picker, bookmarks/history management, background playback notification/service and headset controls, media speed/seek/fit/gesture tools, offline archive, print/PDF, reader/speech/translation, data-saver image policy, suggestions, legacy settings page, custom new-tab Nepali date bridge, or context-menu actions. Gecko PiP and site permissions still require device testing; pop-up window handling and content-process recovery still need implementation. Do not replace or publish over the existing release based on this preview.

Google's OAuth policy forbids directing authorization into an embedded user agent controlled by the app. GeckoView is embedded too, so the preview sends Google account authorization to a real browser Custom Tab. That browser tab has separate cookies from GeckoView.

## Build

Open this directory as an Android Studio project with JDK 17 and Android SDK 35, or from the repository root run `./android-app/gradlew -p browser-app/gecko-preview assembleDebug`. The debug APK should be written to `browser-app/gecko-preview/app/build/outputs/apk/debug/app-debug.apk`. It uses GeckoView stable `164.0.20261212091610` from Mozilla Maven. The current execution workspace could not download Gradle and has no Android SDK or `javac`; no APK build or device validation is claimed here. Before a public beta, validate the resolved GeckoView artifact, APK ABIs/size, Android lifecycle and navigation behavior, Google sign-in, media, PiP, permissions, and feature-parity gaps on real devices.

The package ID intentionally differs from the existing app, so it installs as a side-by-side preview and cannot overwrite the production installation.
