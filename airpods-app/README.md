# BudBridge (Android) — works with AirPods

Native Java app, no third-party libraries. Package `np.com.santoshkumaradhikari.budbridge`, minSdk 26, targetSdk 35. No root, no account, no internet.

## Build

```bash
export ANDROID_HOME=~/Library/Android/sdk
$(ls -d ~/.gradle/wrapper/dists/gradle-9.6.0-bin/*/gradle-9.6.0)/bin/gradle --no-daemon -q assembleDebug testDebugUnitTest
```

Signed release: set `BUDBRIDGE_KEYSTORE=~/nepal-browser-keys/budbridge.jks` and `BUDBRIDGE_KEYSTORE_PASSWORD` (from `budbridge-password.txt` next to it), then `assembleRelease`. The key never goes in the repository. Never regenerate it: phones with the app installed can only update from APKs signed with the same key.

## How it gets data

| Source | Needs root? | Gives |
|---|---|---|
| BLE proximity advert (Apple company 0x004C, type 0x07) — `Proximity.java` | No, any phone | Model, left/right/case battery (10 % steps), charging, in-ear, in-case, lid open/closed |
| AAP control channel, classic L2CAP PSM 0x1001 — `AapLink.java`, `Aap.java` | No on Android 17, Pixel on Android 16 QPR3, ColorOS/OxygenOS 16, realme UI 7. Elsewhere it usually fails (Google issue 371713238) | Exact battery, noise control, Conversational Awareness, Adaptive level, press-and-hold, head tracking, rename, firmware/serial |

`AapLink` tries the public Android 16 `BluetoothSocketSettings` API first, then `BluetoothSocket`'s constructors through reflection. If both fail, the app stays in battery mode and says so on the "What works on this phone" screen.

Phone-side reactions (`Reactions.java`): pause/resume media on ear detection, lower the music volume when the earbuds report you are speaking (Conversational Awareness), case-open pop-up (overlay if allowed, otherwise a heads-up notification), nod/shake to answer or decline calls.

## Simulator and replay

Settings → Simulator feeds byte frames through the same parsers. Debug hooks used for emulator testing:

```bash
adb shell am start -n np.com.santoshkumaradhikari.budbridge/.MainActivity --es sim full --es sim_action open
adb shell am start -n np.com.santoshkumaradhikari.budbridge/.MainActivity --es inject_ble 071901142044AA35310000E1037F924C18D56B20A93E77C0148B52
```

`--es sim` is `full`, `ble` (no control channel) or `off`. `--es screen` opens `features`, `simulator`, `hold_left`, `gestures`, `rename`, `credits` or `home`. `--es inject_ble` / `--es inject_aap` feed recorded bytes. The simulator, injection and `--es appearance` only work while USB debugging is on, and injection only while the simulator is on, so other apps cannot fake earbud states.

## Credits

Protocol knowledge from LibrePods (GPL-3.0, github.com/librepods-org/librepods), CAPod (GPL-3.0) and OpenPods, and tyalie's AAP protocol definition. The code here is original. It uses one library, LSPosed's HiddenApiBypass (Apache-2.0), to exempt BluetoothSocket from Android's hidden-API rules, as LibrePods does natively. AirPods and Beats are Apple trademarks; BudBridge is not affiliated with Apple, and uses no Apple logos or product images (the earbuds are drawn in code).
