#!/usr/bin/env bash
set -euo pipefail
out="$1"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
rev=d0f199eee5db3b46e2a6af54c75bd3c1efea9831
fetch_checked() {
  if [ -n "${ENGINE_INPUTS:-}" ]; then
    cp "$ENGINE_INPUTS/$1" "$out/$1"
  else
    curl --retry 2 -fLsS "$2" -o "$out/$1"
  fi
  echo "$3  $out/$1" | shasum -a 256 -c -
}
fetch_checked st12.zip "https://codeload.github.com/yuliskov/SmartTube/zip/$rev" 2a89bb8230333d91eef99e7176c0b8d64557a16e74a1e2b0a34661e5e51592af
fetch_checked st-ann.jar https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar 97dc45afefe3a1e421da42b8b6e9f90491477c45fc6178203e3a5e8a05ee8553
repo=https://repo.maven.apache.org/maven2/org/checkerframework
fetch_checked st-qual.jar "$repo/checker-qual/3.33.0/checker-qual-3.33.0.jar" e316255bbfcd9fe50d165314b85abb2b33cb2a66a93c491db648e498a82c2de1
fetch_checked st-compat.jar "$repo/checker-compat-qual/2.5.5/checker-compat-qual-2.5.5.jar" 11d134b245e9cacc474514d2d66b5b8618f8039a1465cdc55bbc0b34e0008b7a
cd "$out"
lib="SmartTube-$rev/exoplayer-amzn-2.10.6/library"
unzip -q st12.zip "$lib/core/src/main/java/*.java" "$lib/hls/src/main/java/*.java" "$lib/dash/src/main/java/*.java" -x "*/DashManifestParser2.java"
python3 - "$lib" <<'PY'
import pathlib,sys
up=pathlib.Path(sys.argv[1])/'core/src/main/java/com/google/android/exoplayer2/upstream'
for name in ['DataSpec','DefaultHttpDataSource']:
    p=up/(name+'.java')
    text=p.read_text()
    text='\n'.join(line for line in text.splitlines() if not line.startswith('import com.liskovsoft.sharedutils.'))
    if name=='DataSpec':
        text=text[:text.index('  /**\n   * MOD: Google throttle fix')]+'}'
    else:
        text=text.replace('HttpURLConnection connection = (HttpURLConnection) url.openConnection();','if (!"https".equalsIgnoreCase(url.getProtocol()) || url.getUserInfo()!=null) throw new IOException("HTTPS required");\n    HttpURLConnection connection = (HttpURLConnection) url.openConnection();')
    p.write_text('// Modified by Nepal Browser: drop unused TV helpers and restrict transport to HTTPS.\n'+text+'\n')
PY
mkdir engine
find "$lib" -name '*.java' | LC_ALL=C sort >sources
"$JAVA_HOME/bin/javac" --release 8 -encoding UTF-8 -cp "$platform:st-ann.jar:st-qual.jar:st-compat.jar" -d engine @sources
"$JAVA_HOME/bin/jar" cf engine.jar -C engine .
