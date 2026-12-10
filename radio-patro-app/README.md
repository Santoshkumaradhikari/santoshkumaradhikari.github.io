# Radio Patro (Nepal Radio & Patro) Android app — source

Version 1.4.1 (build 7). Includes an app lock (`AppLock`, `res/layout/lock.xml`). The app shows https://santoshkumaradhikari.com.np/app/ (Radio and Patro tabs)
and adds native parts the website cannot do on its own:

- `RadioService` – plays the radio in the background (screen off or locked) with a notification,
  lock-screen and headset controls, call handling, backup links and a sleep timer.
- `Widgets` + `WToday`, `WStrip`, `WMonth`, `WEvents`, `WRadio` – five home-screen widgets.
- `DateNotify` – today's Nepali date in the notification bar, refreshed at midnight.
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
