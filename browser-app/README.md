# Nepal Browser — source (version 1.6.1, build 15)

A small privacy browser on Android System WebView, written for santoshkumaradhikari.com.np.

- `BrowserActivity` – tabs, address bar, Shields blocking (`shouldInterceptRequest`), HTTPS first, pop-up blocker,
  cross-site cookie blocking, GPC/DNT headers, downloads, file uploads, full-screen video, dark pages.
- `MediaService` – background play: a media-playback foreground service with notification, lock-screen and headphone
  controls, a wake lock and a Wi-Fi lock while something plays. `TabWebView` keeps the page "visible" to the web engine
  while media plays, so the screen turning off does not pause it. Picture-in-picture is in `BrowserActivity`
  (`pipParams`, `onPictureInPictureModeChanged`), with `Extras.MEDIA_JS` making an inline video fill the floating window.
- `Filters` – the Maximum level: reads Adblock Plus–format filter lists (EasyList, EasyPrivacy, AdGuard, IndianList):
  network rules with exceptions, third-party and domain= options, and element-hiding rules. Script-injecting rules are not used.
- `Shields` – built-in list `app/assets/blocklist.txt` (our own list of well-known ad and tracker domains) and the optional
  Steven Black "Unified hosts" list (MIT), downloaded on the phone only if the person chooses.
- `app/assets/ui/panel.html` – new-tab page, menu, tabs, bookmarks, history, find bar, settings (talks to `NB` bridge).
- `Patro` + `app/assets/patro.txt` – today's Nepali date on the new-tab page (same data as the Radio Patro widgets).

Build: `javac --release 8` against Android API stand-ins, dex2jar `d2j-jar2dex` + `d2j-dex2smali`,
`python3 fixsmali.py app/smali`, `apktool b app`, then sign with the same key as the other apps.
For every change raise `versionCode`/`versionName` in `app/apktool.yml` and `VERSION` in `BrowserActivity.java`,
and keep the old APK in `/browser/versions/`.
Not made by or connected to Brave Software.
