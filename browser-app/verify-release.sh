#!/usr/bin/env bash
set -euo pipefail
# Verifies the published build 46 only. Run it in a checkout of tag nepal-browser-beta28-build46:
# main now holds later candidates whose source no longer reproduces build 46.
if ! grep -q -- '--version-code 46 ' browser-app/verify-release.sh || grep -q REQUEST_INSTALL_PACKAGES browser-app/app/AndroidManifest.xml; then
  echo "This checkout is not the build 46 source. Run: git worktree add /absolute/path/b46 nepal-browser-beta28-build46" >&2
  exit 1
fi
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
bt="$ANDROID_HOME/build-tools/36.0.0"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
apk=browser/versions/nepal-browser-1.9.0-beta.28.apk
python3 browser-app/tests/check-pip.py "$bt/aapt" "$apk"
export PATH="$JAVA_HOME/bin:$PATH"
bash browser-app/webkit.sh "$out"
ANDROID_HOME="${platform%/platforms/*}" bash browser-app/native-engine.sh "$out"
mkdir "$out/classes" "$out/dex" "$out/tests"
"$JAVA_HOME/bin/javac" --release 8 -cp "$platform:$out/webkit.jar:$out/engine.jar:$out/st-ann.jar" -d "$out/classes" $(find browser-app/src -name '*.java')
"$JAVA_HOME/bin/jar" cf "$out/app.jar" -C "$out/classes" .
"$bt/d8" --lib "$platform" --min-api 21 --output "$out/dex" "$out/app.jar" "$out/webkit.jar" "$out/engine.jar"
"$bt/aapt2" compile --dir browser-app/app/res -o "$out/res.zip"
"$bt/aapt2" link -I "$platform" --manifest browser-app/app/AndroidManifest.xml -A browser-app/app/assets --min-sdk-version 21 --target-sdk-version 34 --version-code 46 --version-name 1.9.0-beta.28 -o "$out/app.apk" "$out/res.zip"
zip -qj "$out/app.apk" "$out/dex/classes.dex"
cp="$out/classes:$out/engine.jar:$JSON_JAR:$platform"
javac -cp "$cp" -d "$out/tests" browser-app/tests/Checks.java
java -cp "$out/tests:$cp" np.com.santoshkumaradhikari.browser.Checks browser/reading-style.zip
javac --release 8 -d "$out/tests" browser-app/src/np/com/santoshkumaradhikari/browser/PipPlayback.java browser-app/src/np/com/santoshkumaradhikari/browser/PipMediaGesture.java browser-app/tests/PipPlaybackChecks.java
java -cp "$out/tests" np.com.santoshkumaradhikari.browser.PipPlaybackChecks
node browser-app/tests/test-media.cjs
node browser-app/tests/test-shields.cjs
node -e "new Function(require('fs').readFileSync('browser-app/app/assets/ui/panel.html','utf8').split('<script>')[1].split('</script>')[0])"
cmp "$apk" browser/nepal-browser.apk
"$bt/zipalign" -c 4 "$apk"
"$bt/apksigner" verify --print-certs "$apk" > "$out/signer"
grep -F 'certificate SHA-256 digest: 1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5' "$out/signer"
python3 - "$apk" "$out/app.apk" <<'PY'
import sys, zipfile, hashlib, pathlib
signed, built = map(zipfile.ZipFile,sys.argv[1:])
import re
activity = next(pathlib.Path('browser-app/src').rglob('BrowserActivity.java')).read_text()
keys = re.findall(r'"(\w+)"',activity.split('String[] keys = {"strip_tracking"')[1].split('};')[0])
defaults = re.findall(r'true|false',activity.split('boolean[] defs = {')[1].split('};')[0])
if len(keys)+1 != len(defaults) or keys[-1]!='yt_mute' or defaults[-1]!='true' or 'on("yt_mute",true)' not in activity:
    sys.exit("YouTube mute setting defaults do not match")
panel = signed.read("assets/ui/panel.html").decode()
if defaults[keys.index("yt_page_zoom")+1] != "false" or 'data-set="yt_page_zoom"' not in panel:
    sys.exit("Check YouTube page zoom default and control")
if keys[-4:-2] != ["yt_skip","netflix_mute"] or defaults[-4:-2] != ["true","true"] or 'data-set="netflix_mute"' not in panel:
    sys.exit("Video filter settings mismatch")
if keys[-2] != "cast_controls" or defaults[-2] != "false" or 'data-set="cast_controls"' not in panel or 'data-act="cast"' not in panel or '!!S.priv || !(S.set || {}).cast_controls' not in panel:
    sys.exit("Check Cast defaults and menu visibility")
extras = {"META-INF/NEPALFM.SF","META-INF/NEPALFM.RSA","META-INF/MANIFEST.MF"}
if signed.testzip() or len(signed.namelist()) != len(set(signed.namelist())):
    sys.exit("Invalid signed archive")
if set(signed.namelist()) != set(built.namelist()) | extras:
    sys.exit("Unexpected payload entries")
dex = signed.read("classes.dex")
for name in (b"ScreenCast;", b"NativePlayback;", b"WatchPlayer;", b"SimpleExoPlayer;", b"HlsMediaSource;", b"DashMediaSource;", b"DefaultTrackSelector;", b"ProgressiveMediaSource;"):
    if name not in dex: sys.exit("Missing native component " + str(name))
if not signed.read("assets/ExoPlayer-LICENSE.txt"): sys.exit("Missing license")
for key in built.namelist():
    if signed.read(key) != built.read(key):
        sys.exit("Build differs at " + key)
digest = hashlib.sha256(pathlib.Path(sys.argv[1]).read_bytes()).hexdigest()
page = pathlib.Path("browser/archive.html").read_text()
if page.count(digest) < 2 or page.count(sys.argv[1]) < 2:
    sys.exit("Check website links and hashes")
print(len(built.namelist()),"payload entries matched",digest)
PY
