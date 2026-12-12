# Nepal Browser — source (version 1.9.0-beta.2, build 20)

A small privacy browser on Android System WebView, written for santoshkumaradhikari.com.np.

- `BrowserActivity` – tabs, address bar, Shields blocking (`shouldInterceptRequest`), HTTPS first, pop-up blocker,
  cross-site cookie blocking, GPC/DNT headers, downloads, file uploads, full-screen video, dark pages.
- `MediaService` – background play: a media-playback foreground service with notification, lock-screen and headphone
  controls, a wake lock and a Wi-Fi lock while something plays. `TabWebView` keeps the page "visible" to the web engine
  while media plays, so the screen turning off does not pause it. Picture-in-picture is in `BrowserActivity`
  (`pipParams`, `onPictureInPictureModeChanged`), with `app/assets/media.js` making an inline video fill the floating window.
- `Filters` – the Maximum level: reads Adblock Plus–format filter lists (EasyList, EasyPrivacy, AdGuard, IndianList):
  network rules with exceptions, third-party and domain= options, and element-hiding rules. Script-injecting rules are not used.
- `Shields` – built-in list `app/assets/blocklist.txt` (our own list of well-known ad and tracker domains) and the optional
  Steven Black "Unified hosts" list (MIT), downloaded on the phone only if the person chooses.
- `app/assets/ui/panel.html` – new-tab page, menu, tabs, bookmarks, history, find bar, settings (talks to `NB` bridge).
- `Patro` + `app/assets/patro.txt` – today's Nepali date on the new-tab page (same data as the Radio Patro widgets).

Build 20 is a device-test beta. The stable website download is build 18.
The beta uses JDK 17 (javac --release 8), SDK platform 35, D8 with min API 21, and
AAPT2 compile/link with app/res, app/AndroidManifest.xml and app/assets. Link with
min API 21, target 34, version code 20 and version name 1.9.0-beta.2. Add classes.dex
at the APK root, zipalign, sign with the existing release key and verify with apksigner.

StyleExtensions imports a flat Manifest V3 ZIP containing manifest.json and simple
CSS files. The sample is /browser/reading-style.zip. Use one content_scripts entry
with one exact https://hostname/* match and a css array. No scripts, permissions,
at-rules, functions, CSS escapes, comments or subdirectories. Limit 64 KiB unpacked,
10 entries, 16 hosts. Site styles require JavaScript in WebView and skip private tabs.
The media helper works on top-level HTML media. Cross-origin players can limit controls.

Not made by or connected to Brave Software.

## Beta 2 regression checks

From the repository root, run `node browser-app/tests/test-media.cjs` for the simulated media checks.
Compile the app sources with JDK 17 and android.jar as above. Compile tests/Checks.java separately with
those compiled classes, org.json 20240303 and android.jar on the classpath, in that order.
Run `np.com.santoshkumaradhikari.browser.Checks browser/reading-style.zip` with the test classes included.
These checks cover media state, URL policy and style imports. Verify Android lifecycle transitions on a device.
