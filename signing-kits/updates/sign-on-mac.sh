#!/usr/bin/env bash
# Signs the app update in this folder with its own existing key. The password is asked for here only.
set -euo pipefail
cd "$(dirname "$0")"
source ./app.txt   # KEYFILE, ALIAS and CERT (the public certificate line of the version people already have)
KEY=${1:-$HOME/nepal-browser-keys/$KEYFILE}
[[ -f "$KEY" ]] || { echo "Key not found: $KEY"; echo "Do not make a new key: phones accept updates only from the old one."; exit 1; }
S=${APKSIGNER:-$(ls -d "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)}
[[ -x "$S" ]] || { echo "Set APKSIGNER to the Android SDK apksigner executable."; exit 1; }
shasum -a 256 -c SHA256.txt || { echo "The app file does not match its checksum."; exit 1; }
U=$(ls *-unsigned.apk); O="${U%-unsigned.apk}-signed.apk"
[[ ! -e "$O" ]] || { echo "$O already exists; move it away first."; exit 1; }
trap 'rm -f "$O.pending" "$O.pending.idsig"' EXIT
"$S" sign --ks "$KEY" --ks-key-alias "$ALIAS" --v4-signing-enabled false --out "$O.pending" "$U"
GOT=$("$S" verify --print-certs "$O.pending" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')
[[ "$GOT" == "$CERT" ]] || { echo "This is not the key of the published app. Nothing was saved."; exit 1; }
mv "$O.pending" "$O"; echo "SIGNED with the right key:"; shasum -a 256 "$O"
