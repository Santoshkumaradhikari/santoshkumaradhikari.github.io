#!/usr/bin/env bash
set -euo pipefail
aar="$1/webkit.aar"
if [ -n "${WEBKIT_AAR:-}" ]; then
  cp "$WEBKIT_AAR" "$aar"
else
  curl --retry 2 -fsSL https://dl.google.com/dl/android/maven2/androidx/webkit/webkit/1.12.1/webkit-1.12.1.aar -o "$aar"
fi
echo "18a0a51ad129e0c8563f031d46c8a7e61169f56ae84e562a0d75686941262111  $aar" | shasum -a 256 -c -
unzip -p "$aar" classes.jar > "$1/webkit.jar"
