#!/usr/bin/env bash
# Signs every *-unsigned.apk in this folder with your permanent Nepal Apps key. The password is asked for here only.
set -euo pipefail
cd "$(dirname "$0")"
KEY=${1:-$HOME/nepal-app-keys/nepal-apps.keystore}
[[ -f "$KEY" ]] || { echo "Key not found: $KEY. Run make-key.sh first."; exit 1; }
S=${APKSIGNER:-$(ls -d "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)}
[[ -x "$S" ]] || { echo "Set APKSIGNER to the Android SDK apksigner executable."; exit 1; }
shasum -a 256 -c SHA256.txt || { echo "An app file does not match its checksum."; exit 1; }
for U in *-unsigned.apk; do
  O="${U%-unsigned.apk}-signed.apk"
  [[ ! -e "$O" ]] || { echo "$O already exists; move it away first."; exit 1; }
  trap 'rm -f "$O.pending" "$O.pending.idsig"' EXIT
  "$S" sign --ks "$KEY" --ks-key-alias nepal-apps --v4-signing-enabled false --out "$O.pending" "$U"
  "$S" verify --print-certs "$O.pending" | grep "certificate SHA-256 digest"
  mv "$O.pending" "$O"; shasum -a 256 "$O"
done
