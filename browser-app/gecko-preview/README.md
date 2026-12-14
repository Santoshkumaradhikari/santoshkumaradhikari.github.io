# Nepal Browser — GeckoView preview 0.2.0

This is a separate experimental Android app target. Since 0.2.0 it has the same look, layout and design as the WebView release Nepal Browser 1.9.0-beta.28 (build 46), while web pages render in Mozilla GeckoView. It is intentionally isolated from the shipping WebView app and installs alongside it.

## How the design is shared

- The toolbar is the production `main.xml`: Shields button with blocked-count badge, address bar, picture-in-picture button, tab counter and menu, with the same day and night colours (`values-v29` DayNight theme) and the private-tab purple bar. "Address bar at the bottom" moves it like the release.
- The new-tab page, bottom-sheet menu, Shields sheet, tab grid, bookmarks and history lists, address suggestions, long-press menu, find bar and the full Settings page are the release's own `app/assets/ui/panel.html`, shown in an app-owned WebView over the Gecko page and driven by the same `NB` bridge names.
- `tools/make-panel.py` copies the release panel into `app/src/main/assets/ui/panel.html`, changes the texts that name the engine, and hides controls this preview cannot provide. Run it after every change to the release panel; CI fails if the committed copy is stale.
- The Downloads screen is the release's `DownloadLibrary` (same colours, chips, search, sort and row menu) reading the files GeckoView streamed to the app.
- Today's Nepali date on the new-tab page uses the release's `Patro` and `patro.txt`.

## What works in 0.2.0

- Gecko sessions per tab, private tabs, tab grid, swipe to close, recently closed tabs and restoring regular tabs
- Shields Off, Standard and Aggressive mapped to Gecko Enhanced Tracking Protection (default and strict lists), per-site Shields switch, blocked count and the hosts and reasons list
- Pop-up blocking with counts, tracking-tag removal from links, HTTPS-only with Gecko's "continue over HTTP" page, Total Cookie Protection, GPC, Safe Browsing, JavaScript switch and per-tab scripts
- Search engines, text size, always allow zoom, dark pages (sites with a dark design), save history, clear data, delete all data, clear on exit
- Bookmarks, history, quick links, address suggestions, find in page, share, desktop site, add to home screen, translate, print to PDF, voice search
- Page dialogs (alert, confirm, prompt, select lists) and file uploads
- Downloads with progress, cancel, open, share and delete; picture downloads from the long-press menu
- Fullscreen, Gecko picture-in-picture (manual and automatic when leaving), keep screen on while playing, block autoplay with sound
- Google account authorization in a Custom Tab

## Not at feature parity (hidden in the UI)

Maximum, Extreme, Extreme+ and Pro Max filter lists, element hiding, YouTube and Netflix tools, SponsorBlock, Chromecast, native player, video size and speed, full-screen gestures, background playback service and notification, offline pages, reader, listen, site styles, data saver, signed update checks and the battery saver row. Do not replace or publish over the existing release based on this preview.

Google's OAuth policy forbids directing authorization into an embedded user agent controlled by the app. GeckoView is embedded too, so the preview sends Google account authorization to a real browser Custom Tab. That browser tab has separate cookies from GeckoView.

## Build

GitHub Actions (`.github/workflows/browser-gecko-preview.yml`) builds the ARM64 debug APK with JDK 17, Gradle 9.3.1 and Android SDK 37 and publishes it as the GitHub release `nepal-browser-gecko-preview-v<version>`. Locally, open this directory in Android Studio or run `gradle -p browser-app/gecko-preview assembleDebug`. GeckoView `162.0.20261204170453` comes from Mozilla Maven.

The APK is signed with the CI debug key, so each preview may need the previous one uninstalled first. The package ID differs from the production app, so it cannot overwrite the production installation.
