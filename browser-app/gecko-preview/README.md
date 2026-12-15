# Nepal Browser — GeckoView preview 0.3.10

This is a separate experimental Android app target. Since 0.2.0 it has the same look, layout and design as the WebView release, and since 0.3.0 the same features as Nepal Browser 1.9.0-beta.28 (build 46), while web pages render in Mozilla GeckoView. It is intentionally isolated from the shipping WebView app and installs alongside it.

## How the design is shared

- The toolbar is the production `main.xml`: Shields button with blocked-count badge, address bar, picture-in-picture button, tab counter and menu, with the same day and night colours (`values-v29` DayNight theme) and the private-tab purple bar. "Address bar at the bottom" moves it like the release.
- The new-tab page, bottom-sheet menu, Shields sheet, tab grid, bookmarks and history lists, address suggestions, long-press menu, find bar and the full Settings page are the release's own `app/assets/ui/panel.html`, shown in an app-owned WebView over the Gecko page and driven by the same `NB` bridge names.
- `tools/make-panel.py` copies the release panel into `app/src/main/assets/ui/panel.html`, and changes the texts that name the engine, the update source and the credits. Nothing is hidden since 0.3.0. Run it after every change to the release panel; CI fails if the committed copy is stale.
- The Downloads screen is the release's `DownloadLibrary` (same colours, chips, search, sort and row menu) reading the files GeckoView streamed to the app.
- Today's Nepali date on the new-tab page uses the release's `Patro` and `patro.txt`.

## How the release features run in Gecko (0.3.0)

- `tools/sync-shared.py` copies the release's own classes (Shields, Filters, SiteDomains, Store, SponsorSegments, CrashLog, Extras, MediaPolicy, NavigationPolicy, AccountRoute, VideoSize, MediaService, ScreenCast, NativePlayback, WatchPlayer, StyleExtensions, Patro, Downloads and helpers) and the block-list assets into this app, renaming the package. Edit the release file and run the tool; CI fails if the copies are stale.
- A built-in WebExtension (`app/src/main/assets/nbext/`) is the preview's way into pages, where the release uses `shouldInterceptRequest` and `evaluateJavascript`:
  - `background.js` asks the app about every subresource request with native messaging; the app answers with the release's `Shields.decide` for the current level (Standard up to Pro Max, including the downloaded lists). Results are cached and blocked requests are reported for the badge and the hosts list.
  - The release's `media.js` and `page.js` run in the page itself (`world: "MAIN"`), so background play, the media notification, speed, video size, YouTube and Netflix tools, SponsorBlock, the native-player handoff and captions work as in the release.
  - `content.js` connects each page to the app; the app sends it the release's page scripts (reader, listen, cookie notices, element hiding, page zoom, site styles) and the offline-page builder.
- Gecko Enhanced Tracking Protection still runs as an extra layer (strict lists from Aggressive up).
- The native player uses ExoPlayer 2.13.3 from Google Maven (the release ships SmartTube's ExoPlayer 2.10 fork, which is not on a public Maven repository).
- Signed update check: `GeckoUpdate` looks for the newest `nepal-browser-gecko-preview-v*` release, downloads it after you confirm, and checks its SHA-256 against the release's `SHA256.txt`, its package, its build number and its signer before saving it for manual installation.

## YouTube layout fix (0.3.10)

- A YouTube link with `app=desktop` in it (shared links, or the desktop page's own links) loaded YouTube's desktop
  page into a phone-sized tab: it was drawn tiny, and when zoomed in it was cut off at the sides. Watch links now
  always open the layout of the tab: phone tabs ask YouTube for the mobile page (`app=m`), and *Desktop site*
  removes any `app=` setting. The rule now runs on every load and on tapped links, as in the WebView release,
  not only when *Desktop site* is switched.

## Patro data fix (0.3.9)

- The home page Patro data now matches the Government's 2083 holiday gazette: Gaura Parva 2083 is on
  Bhadra 19 (with Janmashtami), not Asoj 3. No other change.

## Full feature test fixes (0.3.8)

Every menu item and setting was tried on Android 10 and Android 15 emulators. Fixed:

- **Save offline failed on big pages** (for example a Wikipedia article with pictures, about 5 MB): GeckoView drops a
  very large message without an error, so nothing was saved. Long answers from the page now come in 256 K pieces.
- **Reader view and Listen showed one section only** (on Wikipedia the opening paragraph was missing). They now take
  the whole article, and Reader no longer shows small icons stretched to full width.
- **History:** a failed address was saved under the previous page's title, and a new tab saved a "New tab" entry
  for its blank start page. Only pages that loaded are saved now, with their own title.
- **Delete all browsing data** left offline pages behind although it says it deletes them; they are deleted now.
- **Downloads:** a second file of the same name is saved by Android as "name (1)"; the Downloads screen now shows
  that name instead of the original one.
- **Settings:** search engine names ran into their descriptions; *Check for signed update* had a plain button frame.

## Second audit fixes (0.3.7)

- **Android 11-only code ran on older phones.** The status-bar spacing used `WindowInsets.Type` (Android 11+)
  without a version check; it now runs from Android 11 only. Tested on an Android 10 emulator: 0.3.6 did not crash
  there (Android refused the call and the app carried on), and 0.3.7 starts, loads pages, downloads videos and
  streams, asks for location and checks for updates. Android 8 and 9 are not tested yet. Android lint's version
  check (NewApi, InlinedApi) now reports nothing; it reported 17 errors before.
- **Site permissions were always refused.** A first request arrives with value 0 (nothing saved), not PROMPT (3),
  and the app passed that 0 back, which Gecko took as "deny": location, protected (DRM) video and persistent
  storage never worked and were never asked. Sites are now asked.
- **Site permissions can be reset.** Menu → *Site permissions* lists every saved Allow or Block (location,
  storage, protected media, cookies in other sites) with *Reset ticked* and *Reset all*; before, only *Delete all
  data* removed them.
- A tab in the background can no longer ask for location, camera or microphone over the site you are viewing; web
  notifications are refused at once (this app cannot show them); VR is refused; overlapping Android permission
  questions no longer leave the first one unanswered.
- **Update check:** it crashed on Android 8.x (Android 9-only `getLongVersionCode` and `signingInfo`, and the
  error was not caught); it now works there. An update signed with a different key is now refused outright
  instead of offered with an "uninstall first" note.
- Camera and microphone are declared optional hardware; a stray byte-order mark was removed from HlsStream.java.

## Security audit fixes (0.3.6)

- **Sites could answer the app's own requests.** The page script world is shared with the site, and the content
  script passed on any "reply" from it under any number; the app matched answers by a predictable, app-wide number
  (c1, c2 …) without checking which tab answered. Now the content script forwards page answers only for calls it
  sent to the page, once each, and every call has an unguessable number bound to the tab it went to.
- **Other apps could open any address.** Starting the browser by name skips the manifest's http/https filter, so
  `file:`, `javascript:`, `about:` and `data:` addresses were opened. Links from other apps are now web only.
- **The menu page's bridge** is visible to every frame on that page; it now refuses to load any web page or frame
  (pictures still load, for the long-press preview).
- **No-download sites through their video servers.** A Vimeo, Facebook, Instagram, TikTok, X, Dailymotion, Twitch,
  Netflix or Spotify player embedded in another site loaded from CDN domains that were not on the list; those are
  added, and videos loaded inside an embedded no-download player are skipped.
- **Long downloads were cut off** when you switched away (the app had no foreground service while saving); a
  "Saving downloads" notification now keeps it running until the last download ends.
- Download progress fields are now safe to read while the download thread writes them.

## Video downloads and the pop-up switch (0.3.5)

- **Pop-up switch in the menu.** Menu → *Block pop-ups* turns pop-up blocking on or off in one tap (the same
  setting as Settings → Block pop-ups). Off also turns off strict blocking, so every pop-up and new window opens
  in a new tab. A burst of blocked pop-ups shows one notice, not one per pop-up, and private tabs no longer add to
  the pop-up count.
- **More videos can be saved.** The page tools extension notes the video files (.mp4, .webm, .mov, .m4v, .ogv)
  and HLS streams (.m3u8) a page loads, including those a player feeds in pieces through a `blob:` address, so
  the ⬇ button appears for them. With several, you choose. Clips under 300 KB (previews, adverts) are left out.
- **HLS streams are saved as one file.** The best version that has its own sound is picked, its pieces are
  fetched in order (each tried three times) and joined into a .ts file, or an .mp4 file for fragmented-MP4
  streams. Encrypted and DRM streams, live streams and byte-range playlists are refused with a reason; nothing is
  decrypted. Sites on the no-download list (YouTube, Netflix, Facebook and others) stay excluded.
- **Download fixes found in the audit.** Android 8 and 9 could not save any download (MediaStore.Downloads is
  Android 10+); they now save to Downloads/Nepal Browser with the storage permission. `filename*=` names from
  servers are decoded properly; files get an ending from their type; video and picture downloads follow
  http↔https redirects, send the engine's own browser name and the page as referrer, and say why they failed;
  a server that answers with a web page instead of the video is caught; Android no longer adds a second ending
  ("video.ts.m2ts").

## Embed code and screen fixes (0.3.4)

- Menu → *Play a YouTube link* also accepts a whole `<iframe>` embed code: the video address is read from its
  `src` (`youtube.com/embed/…`, `youtube-nocookie.com/embed/…`, `//www.youtube.com/embed/…`, with `?start=`).
  Embed code with an empty `src` says so; embed code for another site says it is not a YouTube video.
- The YouTube player and Downloads screens no longer sit under the status bar on Android 15 (the preview targets
  SDK 35, where Android draws apps edge to edge). The player fix is in the shared `WatchPlayer` and does nothing in
  the WebView release, which targets SDK 34.

## Google sign-in and app links (0.3.3)

- **Sign in to Google in the browser.** The WebView release sends Google sign-in pages to the YouTube app or
  another browser, because Google refuses sign-in inside Android WebView. GeckoView is a full browser engine (the one
  in Firefox for Android), where Google allows it, so the preview now keeps sign-in pages in the tab. Menu →
  *YouTube Library · Sign in* opens YouTube's own sign-in and then your Library. The account stays in this app's
  profile (private tabs forget it; *Delete all browsing data* signs you out).
- **"Open in Chrome" and other app buttons** (`intent://` and `googlechrome://` links) open the app they name when it
  is installed, as Chrome does: only after a tap, only the parts of apps that accept browser links
  (`CATEGORY_BROWSABLE`, no fixed component or selector, never this app, no `file:` or `content:` addresses).
  Otherwise the link's web fallback opens, otherwise the app's Play Store page.

## Review fixes (0.3.2)

A line-by-line review of the preview's own code, compared with the release:

- **HTTPS first, not HTTPS only.** Gecko's HTTPS-only mode refused sites that have no HTTPS. The app now upgrades
  `http` addresses itself and, when the secure page fails, asks as the release does: *HTTPS unavailable* →
  *Stay safe* or *Open HTTP* (remembered for that site in that tab). A site's own redirect back to `http` is not
  upgraded again, so there is no loop. Links that open a new tab are left to Gecko.
- **Error pages.** GeckoView has none of its own, so a failed page was a blank white screen. It now says why
  (site not found, refused, too slow, no internet, secure connection failed, redirect loop) with *Try again*.
- **Local addresses.** `localhost`, `192.168.x.x`, `10.x.x.x` and other LAN addresses typed into the address bar
  open over `http` (routers, dev servers). The local-address check is the release's (`NavigationPolicy.localHost`):
  the old pattern also matched names such as `10.example.com`.
- **Links to other apps** follow the release's rules: only after a tap or an address you typed (a page cannot launch
  an app by itself), only `tel:`, `mailto:`, `sms:`, `geo:` and `market:`, marked as coming from a browser;
  `intent:` links open their web fallback in the browser.
- **Date and time fields** (`date`, `time`, `month`, `week`, `datetime-local`) open Android's pickers; before,
  nothing happened. **Site sign-in boxes** (HTTP authentication, such as router pages) now ask for the username and
  password; nothing is stored.
- **Shields decisions** run on two worker threads instead of the screen's thread, so heavy pages do not make the
  app stutter.
- **Closing the app** stops its worker threads and timers and deletes an unsaved update download.
- **Delete all browsing data** keeps the download button and video buttons working (it used to remove them from the
  screen). The toolbar and floating-window buttons update when a site stops its media.
- The version shown in Settings and crash reports comes from the build (it still said 0.3.0 in 0.3.1).

## Picture-in-picture (0.3.1)

The preview floats the whole app window, as the release does (0.3.0 used Gecko's separate picture-in-picture session, which never opened a window on Android):

- Home button or gesture while a video plays: Android 12 and newer enter by themselves (`setAutoEnterEnabled`), Android 8 to 11 get `enterPictureInPictureMode` from `onUserLeaveHint`. The toolbar button, the menu item and a page's own `requestPictureInPicture()` use the same path.
- The release's `PipPlayback` (synced) keeps the playback intent across the window change: a pause caused by the transition is undone with `resumePip`, a pause you make with the window's buttons is kept.
- YouTube pauses on every progress tick once `outerWidth × outerHeight` drops far below the largest size it has seen (its check for picture-in-picture). WebView keeps reporting the full size; Gecko reports the real 229×129 window. `page.js` keeps reporting the last normal outer size while the window is under half of its normal area. Inner sizes stay real, so the page still lays out for the small window.
- The window's back 10 s, play/pause and forward 10 s buttons, the video-shaped window and the return to full screen follow the release.

## Differences that remain

- Offline pages are saved as one self-contained HTML file (text, pictures and styles; no scripts) instead of WebView's MHTML archive.
- Dark pages follow the site's own dark design (Gecko has no forced-dark mode like WebView's algorithmic darkening).
- Android installs a preview over an older one only when both are signed with the same key. Builds from CI use the key in the `GECKO_PREVIEW_*` secrets when they are set; without them each build has a new debug key, and the previous preview has to be uninstalled first.
- Not verified on physical devices.

Google's OAuth policy forbids directing authorization into an embedded user agent controlled by the app. GeckoView is embedded too, so the preview sends Google account authorization to a real browser Custom Tab. That browser tab has separate cookies from GeckoView.

## Build

GitHub Actions (`.github/workflows/browser-gecko-preview.yml`) builds the ARM64 debug APK with JDK 17, Gradle 9.3.1 and Android SDK 37 and publishes it as the GitHub release `nepal-browser-gecko-preview-v<version>`. Locally, open this directory in Android Studio or run `gradle -p browser-app/gecko-preview assembleDebug`. GeckoView `162.0.20261204170453` comes from Mozilla Maven.

Set the `GECKO_PREVIEW_KEYSTORE` (base64 JKS), `GECKO_PREVIEW_KEYSTORE_PASSWORD` and `GECKO_PREVIEW_KEY_ALIAS` secrets to sign every preview with one key; otherwise each preview may need the previous one uninstalled first. The package ID differs from the production app, so it cannot overwrite the production installation.
