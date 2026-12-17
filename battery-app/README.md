# Nepal Battery Monitor (Android)

Native Java app, no third-party code except the tiny DashClock API. Package `np.com.santoshkumaradhikari.battery`, minSdk 26, targetSdk 35. Monitoring data is local unless explicitly exported or opted in to file-provider sync.

## Build

```bash
export ANDROID_HOME=~/Library/Android/sdk
gradle --no-daemon assembleRelease testDebugUnitTest lintVitalRelease
```

Use JDK 17, Gradle 9.3.1, Android SDK 35 and build-tools 36.0.0. Without the original signing key, the release build produces a non-installable unsigned candidate in `app/build/outputs/apk/release/`.

## How accuracy works

Read the [measurement audit and test limits](ACCURACY-AUDIT.md). Battery current and voltage describe the battery side, not the charger input. Capacity, retention and runtime are estimates, not lab specifications. The candidate requires the original signing key to update an installed release.

## Optional ADB unlocks (no root)

```bash
adb shell pm grant np.com.santoshkumaradhikari.battery android.permission.DUMP
adb shell pm grant np.com.santoshkumaradhikari.battery android.permission.PACKAGE_USAGE_STATS
adb shell pm grant np.com.santoshkumaradhikari.battery android.permission.BATTERY_STATS
```

DUMP + PACKAGE_USAGE_STATS unlock wakelocks, DUMP unlocks sensors per app, and BATTERY_STATS unlocks Android 14+'s own health %.

## Cloud sync between phones (`CloudSync.java`)

Sync goes through the user's own cloud drive: whatever appears in Android's file picker (Google Drive, OneDrive, Dropbox, Nextcloud). There is no account or server of ours.

- Each phone writes one end-to-end encrypted sync file there: AES-256-GCM, with the key derived from the sync password by PBKDF2 (210 000 rounds). Peer sync contains session summaries, not recent raw readings or settings; same-phone encrypted manual backups may contain those.
- Each phone reads the other phones' files, which are picked once. Their history appears under History → Other phones, and each refresh replaces the old copy instead of adding to it.
- Sync runs every 6 h and after each charge or unplug. "Sync now" is in Settings.
- The sync password is stored wrapped by an Android Keystore key. The cloud only ever sees ciphertext.
