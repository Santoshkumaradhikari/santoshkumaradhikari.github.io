# Nepal Battery Monitor (Android)

Native Java app, no third-party code except the tiny DashClock API. Package `np.com.santoshkumaradhikari.battery`, minSdk 26, targetSdk 35. All data stays on the phone.

## Build

```bash
export ANDROID_HOME=~/Library/Android/sdk
$(ls -d ~/.gradle/wrapper/dists/gradle-9.6.0-bin/*/gradle-9.6.0)/bin/gradle --no-daemon -q assembleDebug testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## How accuracy works

- **Current unit and sign are learned per phone** (`Calibrator.java`). µA vs mA: by magnitude, and confirmed against the fuel gauge's CHARGE_COUNTER rate. Sign: by the majority while charging and while unplugged. It handles flipped sign and phones that report only the size. Unplugged current always counts as flowing out.
- **Capacity by coulomb counting, edge to edge** (`SessionMeter.java`). Counting starts at the first % change and stops at the last one, so the % span is exact and not ±1 %. The CHARGE_COUNTER change over the same span is a second, independent measurement. A session is rejected when it spans under 15 %, has under 90 % sample coverage, or ran before the unit/sign was learned.
- **Confidence** (`CapacityModel.java`): Learning → Estimated (1+ session) → Verified (3+ sessions within 4 %, and the fuel gauge agrees within 4 %).
- **Sampling**: every 5 s while charging (a partial wake lock keeps the count gap-free), 15 s with the screen on, 60 s with it off (the phone is allowed to deep sleep, so the drain being measured isn't changed).
- **Deep sleep** = elapsedRealtime − uptimeMillis, which is exact.

`app/src/test/.../AccuracyTest.java` checks all of this against a simulated battery with a known capacity.

## Optional ADB unlocks (no root)

```bash
adb shell pm grant np.com.santoshkumaradhikari.battery android.permission.DUMP
adb shell pm grant np.com.santoshkumaradhikari.battery android.permission.PACKAGE_USAGE_STATS
adb shell pm grant np.com.santoshkumaradhikari.battery android.permission.BATTERY_STATS
```

DUMP + PACKAGE_USAGE_STATS unlock wakelocks, DUMP unlocks sensors per app, and BATTERY_STATS unlocks Android 14+'s own health %.

## Cloud sync between phones (`CloudSync.java`)

Sync goes through the user's own cloud drive: whatever appears in Android's file picker (Google Drive, OneDrive, Dropbox, Nextcloud). There is no account or server of ours.

- Each phone writes one end-to-end encrypted sync file there: AES-256-GCM, with the key derived from the sync password by PBKDF2 (210 000 rounds). The format is the same as the encrypted backup.
- Each phone reads the other phones' files, which are picked once. Their history appears under History → Other phones, and each refresh replaces the old copy instead of adding to it.
- Sync runs every 6 h and after each charge or unplug. "Sync now" is in Settings.
- The sync password is stored wrapped by an Android Keystore key. The cloud only ever sees ciphertext.
