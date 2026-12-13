# Nepal Browser 1.9.0 Beta 22 · build 40

13 December 2026 · WebView · SHA-256 `0617e496b3a6505e5397bf71cf1dc53a8c03b831a29b09167e75acc5a0855432`

## Picture-in-picture recovery

Beta 21 could detect a pause after the entry checks but only allow one late recovery attempt. YouTube's player API can return without starting playback. The Android retry then lacked permission to reach the HTML media fallback. This is a reproducible gap in the control flow. The exact trigger on Samsung devices remains unconfirmed.

In Beta 22 a new playing-to-paused transition opens a 3.2 second recovery window. The existing 250 ms delay lets a brief interruption clear. The next check follows after 850 ms. Repeated attempts can use the pinned video directly. The site API gets one attempt per pinned player in the session. The limit stays at three attempts per minute per PiP session. Intentional pause, calls, screen lock, lost ownership and end of playback remain stop conditions. A site can still reject playback.

## Browser downloads

Open Menu → Downloads → Videos in a regular tab. The browser reads up to 200 matching records from its own Android DownloadManager queue on a worker thread. Refresh updates progress. Video classification uses MIME or filename, which can be misleading. Saved files open with a compatible app through a read-only content URI. Removing a file outside the app can leave a stale record. Android files opens the system downloads screen. This does not scan the whole phone or enable downloading protected streams.

## Pro Max

Select Shields → Shields level for all sites → Pro Max. Download **Brave – regional ads and trackers** from the list settings. The [Brave regional list](https://github.com/brave/adblock-lists/blob/master/brave-lists/brave-firstparty-regional.txt) uses MPL-2.0. The tested snapshot supplied 1 domain entry, 6 network rules and 1,378 cosmetic rules understood by this parser. Counts do not measure ads blocked. Additional selectors cover YouTube watch-page ad panels and promoted items. If a site breaks, remove the offending list or lower protection. Hiding and muting a recognised video ad does not remove the waiting time.

## Scope and device checks

The review covered PiP state, downloads and targeted filtering. It did not certify every browser feature. There is no bundled Chromium fork or native Chrome extension runtime. Test with the same YouTube link on your phone. Press Home, wait ten seconds, move the window, verify playback, deliberately pause and resume. Repeat via the PiP shortcut. Test the same link once with Shields off to isolate filtering. A controlled Android test cannot reproduce all YouTube experiments, audio focus changes or device power policies.

## Release evidence

The clean rebuild matched 39 signed APK payload entries. The verification suite passed 386 Java checks, 228 media checks and 16 Shields panel checks. All 40 archive checksums matched. The [Android 15 test](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/49047715525) used a synthetic video in an emulator with the app exempted from battery optimisation. It suppressed a delayed pause event and ignored the first play call. Playback progressed again in PiP after both Home and button entry. A dummy MP4 attachment appeared as saved in the Videos list. This test verified listing, not video decoding or physical-device behaviour.
