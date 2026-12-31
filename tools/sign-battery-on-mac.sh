#!/usr/bin/env bash
# Finishes the Battery Monitor update on your Mac, in one step:
#
#   cd ~/santoshkumaradhikari.github.io && git pull && bash tools/sign-battery-on-mac.sh
#
# It downloads the tested, unsigned 0.2.10, checks it, signs it with the key the published app already has, puts it on
# the download page, and asks before it goes live. Phones then update the installed app and keep its history.
# The key and its password stay on this Mac:
#   ~/nepal-browser-keys/battery-monitor.jks   and   battery-monitor-password.txt next to it (or you are asked for it)
set -euo pipefail

VERSION=0.2.10
UNSIGNED_SHA=b3a3fd4c2d4c5402ec87188a5e74120b89708138fb779108180c03c5e171d086
URL="https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/battery-monitor-v$VERSION-smooth-test/Battery-Monitor-$VERSION-unsigned.apk"
CERT="${CERT:-5c6d45b77efeaf8bb7d6556114d13dd8bea36ccc7e7d01a3dbd1b6ba9d2b7213}"   # the certificate of the app people already have
KEYS="${KEYS:-$HOME/nepal-browser-keys}"; KEY="$KEYS/battery-monitor.jks"; PASS="$KEYS/battery-monitor-password.txt"
cd "$(dirname "$0")/.."

fail() { printf '\nStopped: %s\nNothing was published.\n' "$*" >&2; exit 1; }
sum()  { if command -v shasum >/dev/null; then shasum -a 256 "$1"; else sha256sum "$1"; fi | cut -d' ' -f1; }

[ -f "$KEY" ] || fail "the key was not found at $KEY. Do not make a new one: phones accept updates only from the old key."
[ -z "$(git status --porcelain -- battery index.html)" ] || fail "the battery folder or the home page has changes that are not committed (see: git status)."
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
SIGNER="${APKSIGNER:-$(ls -d "$SDK"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)}"
[ -x "$SIGNER" ] || fail "apksigner was not found. Open Android Studio, Settings, Android SDK, SDK Tools, and install Android SDK Build-Tools."
if ! java -version >/dev/null 2>&1; then
  J="/Applications/Android Studio.app/Contents/jbr/Contents/Home"; [ -x "$J/bin/java" ] || fail "Java was not found. Install Android Studio."
  export JAVA_HOME="$J" PATH="$J/bin:$PATH"
fi

T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
echo "1. Downloading Battery Monitor $VERSION"
if [ -n "${UNSIGNED:-}" ]; then cp "$UNSIGNED" "$T/u.apk"; else curl -fsSL -o "$T/u.apk" "$URL" || fail "the download did not work. Check your connection."; fi
[ "$(sum "$T/u.apk")" = "$UNSIGNED_SHA" ] || fail "the file is not the one that was tested."

echo "2. Signing it with your key"
if [ -f "$PASS" ]; then "$SIGNER" sign --ks "$KEY" --ks-key-alias battery-monitor --ks-pass "file:$PASS" --v4-signing-enabled false --out "$T/s.apk" "$T/u.apk"
else "$SIGNER" sign --ks "$KEY" --ks-key-alias battery-monitor --v4-signing-enabled false --out "$T/s.apk" "$T/u.apk"; fi || fail "signing did not work. Check the password."
GOT="$("$SIGNER" verify --print-certs "$T/s.apk" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
[ "$GOT" = "$CERT" ] || fail "this is not the key of the published app ($GOT)."

echo "3. Putting it on the download page"
git pull -q --rebase origin main || fail "git pull did not work."
cp "$T/s.apk" battery/battery-monitor.apk; cp "$T/s.apk" "battery/versions/battery-monitor-$VERSION.apk"
python3 tools/battery_page.py "$VERSION" battery/battery-monitor.apk "$(sum "$T/s.apk")" || { git checkout -q -- battery index.html; rm -f "battery/versions/battery-monitor-$VERSION.apk"; fail "the page could not be changed."; }
git add battery index.html; git diff --cached --stat
printf '\nPublish Battery Monitor %s now? [Y/n] ' "$VERSION"; read -r ok || ok=n
case "$ok" in n|N|no|No) git reset -q -- battery index.html; git checkout -q -- battery index.html; rm -f "battery/versions/battery-monitor-$VERSION.apk"; echo "Not published. Nothing was changed."; exit 0;; esac
git commit -q -m "Battery Monitor $VERSION: signed regular update"
git push -q origin HEAD:main || { git pull -q --rebase origin main && git push -q origin HEAD:main; } || fail "the push did not work. Run: git push origin HEAD:main"
printf '\nDone. In about two minutes: https://santoshkumaradhikari.com.np/battery/\nOn the phone, download and open it. It updates the app you have and keeps the history.\n'
