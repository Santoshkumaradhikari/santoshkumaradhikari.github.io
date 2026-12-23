#!/usr/bin/env bash
# Builds the unsigned Android app from the website's own files. Needs a JDK, aapt, dalvik-exchange, zipalign and an
# android.jar (on Ubuntu: apt install aapt dalvik-exchange zipalign libandroid-23-java).
# Usage: bash canon-android/build.sh OUTPUT.apk     Run "python3 build.py" first, so book.json is current.
set -euo pipefail
OUT=$(realpath -m "${1:?Usage: bash canon-android/build.sh OUTPUT.apk}")
cd "$(dirname "$0")"; HERE=$PWD; SITE=$HERE/..
NAME=1.0.0; CODE=1          # also MainActivity.VERSION and ANDROID in tools/build-app.py
grep -q "int VERSION = $CODE;" src/np/com/santoshkumaradhikari/canon/MainActivity.java
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
W=$(mktemp -d)
python3 - "$SITE" "$W" <<'P'
import json, pathlib, shutil, sys
site, out = pathlib.Path(sys.argv[1]).resolve(), pathlib.Path(sys.argv[2]) / "assets"
book = json.loads((site / "investors-canon/app/book.json").read_text(encoding="utf-8"))
paths = [f[0] for f in book["files"]]
app = site / "investors-canon/app"
paths += ["/" + p.relative_to(site).as_posix() for p in sorted(app.rglob("*")) if p.is_file() and p.suffix in
          {".html", ".css", ".js", ".json", ".woff2", ".png", ".txt"}]
for p in paths:
    to = out / "site" / p.lstrip("/")
    to.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(site / p.lstrip("/"), to)
(out / "files.txt").write_text("".join(f"{f[1]} {f[0]}\n" for f in book["files"]), encoding="utf-8")
P
mkdir -p "$W/classes"
javac -nowarn --release 8 -cp "$JAR" -sourcepath "src:stubs" -d "$W/classes" $(find src -name '*.java') 2> "$W/javac.txt" || { cat "$W/javac.txt"; exit 1; }
rm -r "$W/classes/android"
dalvik-exchange --dex --min-sdk-version=24 --output="$W/classes.dex" "$W/classes"
aapt package -f -M AndroidManifest.xml -S res -A "$W/assets" -I "$JAR" -0 arsc \
  --min-sdk-version 24 --target-sdk-version 35 --version-code $CODE --version-name $NAME -F "$W/a.apk"
(cd "$W" && aapt add -k a.apk classes.dex >/dev/null)
zipalign -f 4 "$W/a.apk" "$OUT"
echo "Built $OUT ($(stat -c %s "$OUT" 2>/dev/null || stat -f %z "$OUT") bytes)"
