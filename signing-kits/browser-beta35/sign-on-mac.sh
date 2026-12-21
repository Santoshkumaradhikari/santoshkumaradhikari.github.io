#!/usr/bin/env bash
# Signs Nepal Browser 1.9.0 Beta 35 (build 53) with the original release key.
# The password is asked for here only. Refuses any other key.
set -euo pipefail
cd "$(dirname "$0")"
KEY=${1:?Usage: bash sign-on-mac.sh /path/to/nepalfm.keystore}
S=${APKSIGNER:-"${ANDROID_HOME:-$HOME/Library/Android/sdk}/build-tools/36.0.0/apksigner"}
if [[ ! -x "$S" ]]; then echo "Set APKSIGNER to the Android SDK apksigner executable."; exit 1; fi
U=Nepal-Browser-1.9.0-beta.35-unsigned.apk
O=Nepal-Browser-1.9.0-beta.35-signed.apk
EXPECTED=98730ca39cd450cbfcd91ec58746d734b3570a8c075a73d40a20b3ff6f437678
CERT=1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5
[[ $(shasum -a 256 "$U" | awk '{print $1}') == "$EXPECTED" ]] || { echo "Unsigned APK checksum does not match."; exit 1; }
[[ ! -e "$O" && ! -e "$O.pending" ]] || { echo "Output already exists; back it up before retrying."; exit 1; }
trap 'rm -f "$O.pending" "$O.pending.idsig"' EXIT
"$S" sign --ks "$KEY" --ks-key-alias "${KS_ALIAS:-nepalfm}" --v4-signing-enabled false --out "$O.pending" "$U"
RESULT=$("$S" verify --print-certs "$O.pending")
grep -Fxq "Signer #1 certificate SHA-256 digest: $CERT" <<<"$RESULT" || { echo "Wrong key: this APK would not upgrade the installed app."; exit 1; }
mv "$O.pending" "$O"
echo "Signer matches the live app: $O"
shasum -a 256 "$O"
