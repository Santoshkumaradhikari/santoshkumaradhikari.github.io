#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
javac -d "$temp" app/src/main/java/np/com/santoshkumaradhikari/glasshome/{Model,Desk,Feeds,Tones,Scenes,Patro,Almanac,MotionTiming}.java tests/ModelTest.java
java -cp "$temp" np.com.santoshkumaradhikari.glasshome.ModelTest
