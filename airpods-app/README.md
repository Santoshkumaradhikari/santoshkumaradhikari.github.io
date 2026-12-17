# BudBridge for Android

An experimental companion for compatible earbuds. The public site and package are independent of Apple. Android 8 or later is the installation minimum, not a promise that every feature will work.

## Build and test

Use JDK 17, Gradle 9.3.1, Android compile SDK 37 and Build Tools 37.0.0.

```bash
gradle -p airpods-app --no-daemon testDebugUnitTest assembleRelease lintVitalRelease
```

The default release build is unsigned and not installable. An update must be signed with the original BudBridge release key; never commit or share it. See [entry-point checks](verify-candidate.sh) and [measurement and compatibility audit](COMPATIBILITY-AUDIT.md).

## Where readings come from

- Supported Bluetooth proximity broadcasts can expose intermittent, coarse component battery levels. Availability depends on the accessory, firmware, Android, and scan permissions. Case data may be missing or last seen.
- On some combinations the experimental accessory connection reports finer per-component levels and offers controls such as noise mode. Finer resolution is not independently calibrated battery accuracy. There is no promise that the connection succeeds on a particular Android version or phone.
- Pair via Android settings. BudBridge requests only the privileges it needs for enabled features; basic monitoring does not require allowing overlays or phone-call access.

## Simulation

Settings → Simulator uses labelled sample states to preview the interface and is not a hardware compatibility test. Release builds do not accept external simulator/replay intents. Bluetooth and media/call compatibility still require physical testing.

## Credits

Protocol research references include LibrePods (GPL-3.0), CAPod (GPL-3.0), OpenPods and public descriptions of the accessory protocol. The project includes the LSPosed HiddenApiBypass dependency under Apache-2.0 for an existing experimental connection path. No Apple product images or logos are bundled. AirPods and Beats are Apple trademarks; BudBridge is not affiliated with Apple.
