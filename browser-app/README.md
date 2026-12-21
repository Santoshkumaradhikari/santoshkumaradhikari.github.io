# Nepal Browser — source (1.9.0-beta.35, build 53; published default 1.9.0-beta.35, build 53)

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
  provider lists in Shields.LISTS. Maximum and higher check for missing and week-old lists at startup on unmetered networks.
- `app/assets/ui/panel.html` – new-tab page, menu, tabs, bookmarks, history, find bar, settings (talks to `NB` bridge).
- `Patro` + `app/assets/patro.txt` – today's Nepali date on the new-tab page (same data as the Radio Patro widgets).

Build 46 is the default beta download. It keeps the PIN removed in build 26. See AUDIT-BUILD-46.md for changes and limitations. Build 18 remains in the archive.
The beta uses JDK 17 (javac --release 8), SDK platform 35, D8 with min API 21, and
AAPT2 compile/link with app/res, app/AndroidManifest.xml and app/assets. Link with
min API 21, target 34, version code 46 and version name 1.9.0-beta.28. Add classes.dex
at the APK root, zipalign, sign with the existing release key and verify with apksigner.

StyleExtensions imports a flat Manifest V3 ZIP containing manifest.json and simple
CSS files. The sample is /browser/reading-style.zip. Use one content_scripts entry
with up to 16 exact https://hostname/* matches and a css array. No scripts, permissions,
at-rules, functions, CSS escapes, comments or subdirectories. Limit 64 KiB unpacked,
10 entries, 16 hosts. Site styles require JavaScript in WebView and skip private tabs.
The media helper works on top-level HTML media. Cross-origin players can limit controls.

Not made by or connected to Brave Software.

## Beta 28 regression checks

From the repository root, run `node browser-app/tests/test-media.cjs` for the simulated media checks.
Compile the app sources with JDK 17 and android.jar as above. Compile tests/Checks.java separately with
those compiled classes, engine.jar, org.json 20240303 and android.jar on the classpath, in that order.
Run `np.com.santoshkumaradhikari.browser.Checks browser/reading-style.zip` with the test classes included.
These checks cover media state, URL policy and style imports. `verify-release.sh` also runs the standalone PiP lifecycle and media-gesture restoration checks. Verify Android lifecycle transitions on a device.

## Verify build 46

Build 46 is built from the tag `nepal-browser-beta28-build46` (commit 7407930). Later commits on main
are newer candidates and do not reproduce it. Check the tag out in its own worktree first:
`git worktree add /absolute/path/b46 nepal-browser-beta28-build46`, then run the steps below there.
Tag each future regular release the same way (`nepal-browser-betaNN-buildNN`).

Run from the repository root with JDK 17, Android SDK platform 35, build tools 36.0.0,
Python 3, Node 18+, zip and org.json 20240303 installed. Set JAVA_HOME, ANDROID_HOME
and JSON_JAR (absolute path) then run bash browser-app/verify-release.sh.
The build uses native-engine.sh to fetch a pinned SmartTube source archive and compile its
ExoPlayer core, DASH and HLS Java sources. It never runs the upstream build scripts. The helper
requires JAVA_HOME and ANDROID_HOME. For an offline rebuild set ENGINE_INPUTS to an absolute
directory containing st12.zip, st-ann.jar, st-qual.jar and st-compat.jar with the pinned hashes.
Use engine.jar in both javac and D8, as in verify-release.sh. The native player is opt-in
for trusted direct links only. No YouTube stream service is bundled.

The build downloads AndroidX WebKit 1.12.1 from Google Maven with a pinned SHA-256.
For an offline build set WEBKIT_AAR to the absolute path of that AAR. Include the extracted
webkit.jar on the javac classpath and pass it to D8 alongside app.jar. The AndroidX license
is in app/assets/androidx-webkit-LICENSE.txt.
The script needs no signing key. It compares the unsigned payload with the release,
checks the signer and website digest and runs both suites.

Use https://publicsuffix.org/list/public_suffix_list.dat (Mozilla Public Suffix List, MPL 2.0)
to refresh app/assets/public_suffix_list.dat at release time. Keep its attribution and
run the domain fixtures. Unsupported resource-type and regular-expression rules are skipped.
The bridge ID rejects stale document reports. The page itself can influence media events.

Before promotion test PIN-free launches and upgrades from a locked build, tab retention on restart,
cookie clearing with active pages, private downloads, filter interruption and midnight changes.
On Android, test Home and full-screen PiP with background play on and off. Drag, resize,
pause for ten seconds, resume, change tracks, expand and close. Verify audio stops on close.

## Full-screen and Pro Max checks

Verify two-finger pinch, a lift followed by a new pinch, rotation, the long-press Fit reset,
brightness and volume swipes, PiP and returning to inline video on a device.
For a separate data check pass trackerdb.txt as the second Checks argument.
Source https://github.com/ghostery/trackerdb/releases/latest/download/trackerdb.txt
Ghostery TrackerDB is downloaded separately under CC BY-NC-SA 4.0.
Only advertising, pornvertising and site analytics filter records in supported whole-host
syntax are matched against third-party subresources. Ownership entries are excluded.
The count may overlap other lists. Verify site exceptions and playback before promotion.

## Build 25 full-screen audit

The report shows YouTube controls and a blurred backdrop in Fit, Stretch and Crop.
The top-right browser toolbar overlaps captions and settings. A screenshot cannot
establish whether the decoder, site layout, compositor or a filter lost the image.

* Build 24 forced 100% dimensions even when the parent had zero height and replaced
  positioning and transforms. Fit now clears browser sizing completely. Other modes
  preserve site dimensions and transforms. Independent CSS scale requires compatible WebView.
* The WebView parent previously became GONE during playback. Keep it measured behind
  an opaque full-screen view and restore its accessibility state on exit.
* Cancel outdated sizing callbacks by checking full-screen generation, tab and document.
  Restore site sizing and orientation on exit. Ignore hide callbacks from unrelated tabs.
* Offset browser controls from the top row, hide the entire touch wrapper after 2.2 s
  and suppress size-selection toasts during full screen.
* Use site full-screen controls only bypasses the gesture frame, toolbar and custom sizes.

Run node browser-app/tests/fullscreen.cjs with Playwright and Chromium installed.
This optional synthetic rendering test checks a moving canvas stream in a collapsed
wrapper, five size states, two orientations, a reachable CC button and playback on exit.
Desktop rendering and Android emulator launch failed on the build host. No pixel-level
or phone pass is claimed. Repeat on Samsung using the same YouTube URL, first with Fit,
then Crop, Stretch, pinch, PiP and back. Repeat with only site controls enabled and
compare automatic rotation on and off. Confirm picture, captions, settings and sound.
