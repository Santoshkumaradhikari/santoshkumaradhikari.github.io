#!/bin/bash
# run.sh NAME=URL_OR_PATH ...   (called inside the emulator step)
aapt=$(ls -d "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1); mkdir -p out
for p in "$@"; do n=${p%%=*}; u=${p#*=}; f=/tmp/$n.apk
  case "$u" in http*) curl -fsSL -o "$f" "$u";; *) cp "$u" "$f";; esac
  timeout 900 python3 tools/app-probe/probe.py "$n" "$f" out "$aapt" || echo "PROBE-FAILED $n"
done
