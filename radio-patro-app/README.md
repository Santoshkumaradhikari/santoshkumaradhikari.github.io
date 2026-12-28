# Radio Patro (Nepal Radio & Patro) Android app — source

Version 1.5.4 (build 15). Opens directly. The previous app PIN preferences are cleared on upgrade. The app shows https://santoshkumaradhikari.com.np/app/ (Radio and Patro tabs)
and adds native parts the website cannot do on its own:

- `RadioService` – plays the radio in the background (screen off or locked) with a notification,
  lock-screen and headset controls, call handling, backup links and a sleep timer.
- `Widgets` + `WToday`, `WStrip`, `WMonth`, `WEvents`, `WRadio` – five home-screen widgets.
- `DateNotify` – today's Nepali date in the notification bar, refreshed at midnight: a custom layout (`res-notify/`,
  copied into `res/` before `apktool b`) with a calendar tile, the tithi, this week, days left in the month and the next festivals.
  The code looks views up by name (`Res.id`), since the Apktool build has no `R` class. Custom views (layouts in
  `res-notify/`): collapsed shows a calendar tile, weekday, BS date, tithi and AD date (today's festival in red);
  expanded adds this week as a strip of days, days left in the month, today's festival or holiday and the next
  festivals with days to go.
- `Patro` – offline Bikram Sambat calendar for the widgets (`app/assets/patro.txt`, made by `gendata.js`
  from the website's `patro/data.js`: BS 2080–2095).
- `OfflineStore` – makes the app work without internet. A copy of the app shell, the radio page and the whole
  Nepali Patro (with all festival pages) is built into `app/assets/site/` by `python3 mkassets.py <site folder>`.
  Pages are served from the phone copy first (fast and offline); newer copies are saved in the background when
  online (at most every 30 minutes, ETag checks so unchanged files cost almost nothing). Other pages show a
  "This page needs internet" screen when offline. Radio sound still needs internet.
- `MainActivity` – the WebView and the `NRPApp` bridge used by `/app/index.html` and `/radio/index.html`.

How it was built: `javac --release 8` against Android API stand-ins, dex2jar `d2j-jar2dex` and `d2j-dex2smali`,
`python3 fixsmali.py app/smali` (fixes float and flag numbers in the smali), then `apktool b app` and
uber-apk-signer with the same key as earlier versions. Run `node gendata.js <site folder> app/assets/patro.txt`
first, then `python3 mkassets.py <site folder>` (re-run it whenever the bundled pages change). When you change anything, raise `versionCode`/`versionName` in `app/apktool.yml` and `VERSION` in
`MainActivity.java`, and keep the old APK in `/app/versions/`.

## Build 14

The previous signed 1.5.2 APK provides resources, the offline site and the Station,
Widgets, WBase, WToday, WEvents, WStrip, WMonth, WRadio, DateNotify and Res classes
missing from the Java tree. Build 14 uses Apktool 2.11.1 and recompiles the available
Java sources with JDK 17, SDK 35 and D8 min API 21. Keep only those listed classes
and their nested classes from build 13. Replace the app, radio and credits HTML
and radio service worker in the offline assets. Version the downloaded web cache
separately so existing installs immediately use the new embedded pages.

## Build 15

`DateNotify` is Java again (`src/`) with its layouts and drawables in `res-notify/`. Build: decode the 1.5.3 APK
with Apktool 2.11.1, delete the smali of every class that is in `src/` (keep Station, Widgets, WBase, W*, Res),
copy `res-notify/*` into `res/`, use this folder's AndroidManifest.xml and versions, `apktool b`. Compile `src/` with
JDK 17 (`--release 8`) against android-35 and compile-only stubs for Station, Widgets and Res, then
`d8 --release --min-api 21` the built classes.dex together with the new classes, put the merged classes.dex back,
zipalign and sign with the nepalfm key (alias nepalfm).

## Build 17 (1.6.0)

The radio page (`/radio/`) hands playback to `RadioService` through the `NRPApp` bridge again, so stations play in the
app's own player (screen off, notification, lock screen, headphones, sleep timer). Bridge `api()` is 2: adds `lastError()`
and the `linkfail` event (`"index|reason"`); `failed` now carries the reason (`timeout`, `network`, `format`, `server`).
`MainActivity.Client` opens another website only after a tap (`hasGesture()` or a redirect), never hands a stream URL or an
audio download to another app, and keeps 1.5.5's station panel (`StationPanel.maybeShow` in `openOutside`). The offline
cache folder moved to `site-v16` so the new bundled pages are used at once.

Built without Apktool from the signed 1.5.5 APK: split its `classes.dex` with `d8 --file-per-class`, keep Res, Station,
Widgets and W*; recompile `src/` (JDK 17, `--release 8`, compile-only stubs for Station/Widgets/Res, `kit-r4/src` on the
source path for StationPanel); merge with `d8 --release --min-api 21`; keep 1.5.5's `classes2.dex` (station panel) as is;
patch versionCode 16 to 17 and versionName 1.5.5 to 1.6.0 in the binary manifest in place; refresh `assets/site/` from the
website (plus `site-navigation.css` and `.js`) and `assets/patro.txt`; zipalign and sign with the nepalfm key.
Tested on an Android 15 emulator: installs over 1.5.4, plays Radio Kantipur through RadioService, keeps playing with
the screen off, media Next key changes station and the page follows, Stop ends the service.

## Build 18 (1.6.1)

Security update. Only `https://santoshkumaradhikari.com.np` opens inside the app; before, any host name that ended in that text did, and
so could use the app's own functions. http and www forms are changed to the https address. Other sites never open in a frame, mixed content
and file access are off, and everything a page hands to the app is checked (`SitePolicy`). Late callbacks of a station you already left are ignored.

The address of the app's page is unchanged on purpose, so favourites, saved days, theme and language stay. The 27 December "security candidate"
patch in `/radio/` moved the pages to a new address, which would have hidden all of these from people who update; it is not used here.

Build and tests: `.github/workflows/radio-patro-161.yml` (`build161.py`, `tests/SitePolicyTest.java`, `tests/upgrade.py` on an Android 14 emulator).
The result is unsigned; sign it on the Mac with the nepalfm key.

## Build 19 (1.6.2)

Everything in 1.6.1 (which was never published), and stations that only have an http stream play in the app: `SitePolicy.stream` lists the
allowed radio servers; pages stay https only. Bridge `api()` is 3. The page (`HTTP` in `/radio/index.html`) hands such links only to an app
that plays them: 1.6.0, or `api()` 3 and later. Build and tests: `.github/workflows/radio-patro-162.yml`.
