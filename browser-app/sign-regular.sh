#!/usr/bin/env bash
# Sign with existing regular release key. Never print key material.
set -euo pipefail
unsigned=${1:?unsigned APK}
out=${2:?output APK}
code=${3:?version code}
name=${4:?version name}
: "${ANDROID_HOME:?Set ANDROID_HOME}"
bt="$ANDROID_HOME/build-tools/36.0.0"
expected='1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5'
if [[ -z "${NFM_KEYSTORE_B64:-}" || -z "${NFM_KEYSTORE_PASSWORD:-}" ]]; then
  echo "::error::Missing NFM_KEYSTORE_B64 or NFM_KEYSTORE_PASSWORD."
  exit 1
fi
umask 077
tmp=$(mktemp -d "${RUNNER_TEMP:-/tmp}/nepal-sign.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
key="$tmp/key"
if ! printf '%s' "$NFM_KEYSTORE_B64" | tr -d '[:space:]' | base64 -d > "$key" 2>/dev/null; then
  echo "::error::Invalid base64 keystore secret. Re-create from the original keystore file."
  exit 1
fi
detect() {
  case "$(head -c 4 "$1" | od -An -tx1 | tr -d ' \n')" in
    feedfeed) echo JKS ;;
    cececece) echo JCEKS ;;
    30*) echo PKCS12 ;;
    *) echo unknown ;;
  esac
}
type=$(detect "$key")
if [[ "$type" == unknown ]]; then
  if tr -d '[:space:]' < "$key" | base64 -d > "$tmp/key2" 2>/dev/null; then
    type=$(detect "$tmp/key2")
    if [[ "$type" != unknown ]]; then
      mv "$tmp/key2" "$key"
      echo "Decoded a second base64 layer."
    fi
  fi
fi
if [[ "$type" == unknown ]]; then
  echo "::error::Secret is not a JKS, JCEKS or PKCS12 keystore. Re-create it from the original file."
  exit 1
fi
echo "Keystore format: $type"
candidate="$tmp/candidate.apk"
if ! "$bt/apksigner" sign --ks "$key" --ks-type "$type" --ks-key-alias nepalfm \
  --ks-pass env:NFM_KEYSTORE_PASSWORD --key-pass env:NFM_KEYSTORE_PASSWORD --out "$candidate" "$unsigned"; then
  echo "::error::Cannot load the keystore or private key. Check password and alias nepalfm."
  exit 1
fi
"$bt/apksigner" verify --print-certs "$candidate" | tee "$tmp/signer.txt"
grep -Fxq "Signer #1 certificate SHA-256 digest: $expected" "$tmp/signer.txt" || {
  echo "::error::Unexpected certificate; refusing incompatible update."
  exit 1
}
[[ $(grep -c 'certificate SHA-256 digest:' "$tmp/signer.txt") == 1 ]] || exit 1
"$bt/aapt2" dump badging "$candidate" > "$tmp/badging"
grep -Fq "package: name='np.com.santoshkumaradhikari.browser' versionCode='$code' versionName='$name'" "$tmp/badging" || {
  echo "::error::Wrong APK package/version."
  exit 1
}
if grep -q 'application-debuggable' "$tmp/badging"; then
  echo "::error::Debuggable APK."
  exit 1
fi
mv "$candidate" "$out"
echo "Signed and verified: $out"
