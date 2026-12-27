# The Investor's Canon for Android

One screen (`MainActivity`) showing the book's web app (`investors-canon/app/`). `Site` answers its page requests: the
APK carries the whole book, and only pages whose fingerprint in `book.json` has changed are downloaded, checked and kept.

- Build: `python3 build.py`, then `bash canon-android/build.sh OUTPUT.apk` (unsigned). Needs a JDK and, on Ubuntu,
  `apt install aapt dalvik-exchange zipalign libandroid-23-java`. No Gradle and no libraries.
- Sign on your Mac with the Nepal FM release key (`nepalfm.keystore`). The key is not in this repository.
  Certificate SHA-256: `1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5`.
- Publish as `app/investors-canon.apk`. The download page is `investors-canon/android.html`.
- Test without a phone: `test/SiteServer.java` serves a built APK to a computer's browser exactly as the app does.
- New version: raise `VERSION` in `MainActivity.java`, `NAME` and `CODE` in `build.sh`, `ANDROID` in
  `tools/build-app.py`, and the version on `android.html`. Older copies then offer the update.

Changes to the book's text need no new APK. Changes to the app's own files (`app.js`, `app.css`) do.

Version 1.0.1 carries the 123-chapter book, loads nothing from other websites and follows no redirects. Changed pages are
still downloaded when there is internet. `test/device.py` updates 1.0.0 to it on an emulator.

Raise `ANDROID` in `tools/build-app.py` only when the signed app is published, as that makes 1.0.0 offer the update.

Version 1.0.0 was built on 23 December 2026 and tested in a computer's browser through `SiteServer`, not on a phone.
