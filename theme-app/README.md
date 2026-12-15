# Ember Icons (Android icon pack + One UI theme helper)

An original icon pack app with a red accent, made for Samsung One UI (applied with Good Lock → Theme Park) and working in Nova, Lawnchair and other launchers. Package `np.com.santoshkumaradhikari.ember`, minSdk 26, targetSdk 35, no internet permission. Download page: `/ember/`.

## What's inside

- `tools/IconGen.java` draws every icon, the fallback layers, the app icon and both wallpapers with Java2D (all original artwork). Run `java -Djava.awt.headless=true tools/IconGen.java` from this folder. Previews go to `tools/out/` (ignored).
- `tools/appfilter.py` writes `res/xml/appfilter.xml`, `assets/appfilter.xml` and `drawable.xml` from its app → icon map. Activity names came from a real Galaxy S24 Ultra (One UI, Android 17). To add apps, use the app's "Copy the list of apps without an icon" button and paste the `ComponentInfo{…}` lines into the map.
- `MainActivity`: apply steps for Theme Park, set wallpapers, colour guide, lock screen steps, clock widget, and coverage of the phone's apps.
- `PickActivity`: per-app icon picker for launchers. `ClockWidget`: thin two-tone TextClock widget.

## Build

```bash
export ANDROID_HOME=~/Library/Android/sdk
export EMBER_KEYSTORE=~/nepal-browser-keys/ember-icons.jks
export EMBER_KEYSTORE_PASSWORD="$(cat ~/nepal-browser-keys/ember-icons-password.txt)"
$(ls -d ~/.gradle/wrapper/dists/gradle-9.6.0-bin/*/gradle-9.6.0)/bin/gradle --no-daemon -q assembleRelease
```

Never regenerate the key (alias `ember-icons`, cert SHA-256 8be93dd02fb85668dd7cf108a6096f2e4b814ef8941f0e35792dece5b29b18fb). Bump versionCode for each release, and copy the APK to `ember/ember-icons.apk` and `ember/versions/ember-icons-<ver>.apk`.
