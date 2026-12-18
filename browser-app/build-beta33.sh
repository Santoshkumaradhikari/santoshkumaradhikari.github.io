#!/usr/bin/env bash
# Builds and tests the exact regular beta candidate; signing is a separate step.
set -euo pipefail
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17}"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
: "${JSON_JAR:?Set JSON_JAR to org.json 20240303}"
output=${1:?Usage: browser-app/build-beta33.sh /absolute/path/candidate.apk}
[[ "$output" == /* ]]
[[ ! -e "$output" ]]
here=$(cd "$(dirname "$0")/.." && pwd)
cd "$here"
bt="$ANDROID_HOME/build-tools/36.0.0"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
export PATH="$JAVA_HOME/bin:$PATH"
bash browser-app/webkit.sh "$out"
bash browser-app/native-engine.sh "$out"
mkdir "$out/classes" "$out/dex" "$out/tests"
find browser-app/src -name '*.java' | LC_ALL=C sort > "$out/sources"
javac --release 8 -encoding UTF-8 -cp "$platform:$out/webkit.jar:$out/engine.jar:$out/st-ann.jar" -d "$out/classes" @"$out/sources"
jar cf "$out/app.jar" -C "$out/classes" .
"$bt/d8" --lib "$platform" --min-api 21 --output "$out/dex" "$out/app.jar" "$out/webkit.jar" "$out/engine.jar"
"$bt/aapt2" compile --dir browser-app/app/res -o "$out/res.zip"
"$bt/aapt2" link -I "$platform" --manifest browser-app/app/AndroidManifest.xml -A browser-app/app/assets \
  --min-sdk-version 21 --target-sdk-version 34 --version-code 51 --version-name 1.9.0-beta.33 \
  -o "$out/app.apk" "$out/res.zip"
zip -qj "$out/app.apk" "$out/dex/classes.dex"
cp="$out/classes:$out/engine.jar:$JSON_JAR:$platform"
javac -cp "$cp" -d "$out/tests" browser-app/tests/Checks.java
java -cp "$out/tests:$cp" np.com.santoshkumaradhikari.browser.Checks browser/reading-style.zip
javac -cp "$cp" -d "$out/tests" browser-app/tests/DownloadActionChecks.java
java -cp "$out/tests:$cp" np.com.santoshkumaradhikari.browser.DownloadActionChecks
javac --release 8 -d "$out/tests" browser-app/src/np/com/santoshkumaradhikari/browser/PipPlayback.java \
   browser-app/src/np/com/santoshkumaradhikari/browser/PipMediaGesture.java browser-app/tests/PipPlaybackChecks.java
java -cp "$out/tests" np.com.santoshkumaradhikari.browser.PipPlaybackChecks
javac -cp "$cp" -d "$out/tests" browser-app/tests/BookmarkTransferChecks.java
java -cp "$out/tests:$cp" np.com.santoshkumaradhikari.browser.BookmarkTransferChecks
node browser-app/tests/test-bookmark-panel.cjs
node browser-app/tests/test-media.cjs
node browser-app/tests/test-shields.cjs
node browser-app/tests/test-ad-controls.cjs
python3 browser-app/tests/check-patro-release.py "$out/app.apk"
python3 browser-app/tests/check-pip.py "$bt/aapt" "$out/app.apk"
"$bt/zipalign" -f 4 "$out/app.apk" "$output"
"$bt/zipalign" -c 4 "$output"
echo "Aligned unsigned build 51: $output"
