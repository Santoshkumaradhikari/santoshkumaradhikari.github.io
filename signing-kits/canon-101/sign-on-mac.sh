#!/usr/bin/env bash
# Signs The Investor's Canon 1.0.1 with the original release key (nepalfm.keystore).
# The password is asked for here only. Refuses any other key.
set -euo pipefail
cd "$(dirname "$0")"
KEY=${1:?Usage: bash sign-on-mac.sh /path/to/nepalfm.keystore}
S=${APKSIGNER:-$(ls -d "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)}
[[ -x "$S" ]] || { echo "Set APKSIGNER to the Android SDK apksigner executable."; exit 1; }
U=Investors-Canon-1.0.1-unsigned.apk
O=Investors-Canon-1.0.1-signed.apk
CERT=1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5
shasum -a 256 -c SHA256.txt || { echo "The app file does not match its checksum."; exit 1; }
[[ ! -e "$O" ]] || { echo "$O already exists; move it away first."; exit 1; }
trap 'rm -f "$O.pending" "$O.pending.idsig"' EXIT
"$S" sign --ks "$KEY" --ks-key-alias "${KS_ALIAS:-nepalfm}" --v4-signing-enabled false --out "$O.pending" "$U"
RESULT=$("$S" verify --print-certs "$O.pending")
grep -Fq "certificate SHA-256 digest: $CERT" <<<"$RESULT" || { echo "Wrong key: this app would not update the installed one."; exit 1; }
mv "$O.pending" "$O"; echo "SIGNED with the right key:"; shasum -a 256 "$O"
