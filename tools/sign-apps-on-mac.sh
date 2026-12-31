#!/usr/bin/env bash
# Finishes the app updates on your Mac, in one step:
#
#   cd ~/santoshkumaradhikari.github.io && git pull && bash tools/sign-apps-on-mac.sh
#   bash tools/sign-apps-on-mac.sh ganana battery        # only some of them
#
# For each app it downloads the tested file without a signature, checks it, signs it with the key the published app
# already has and puts it on its download page. It asks once before anything goes live. Phones then update the app they
# have and keep its data. Keys and passwords stay on this Mac: they are looked for in ~/nepal-browser-keys and
# ~/nepal-app-keys. A password file next to the key (for example ganana-password.txt) is used; otherwise you are asked.
# An app whose key is not found, or is not the right one, is left out and the others go on.
# The pages are changed in a temporary copy of the newest site, so files and unfinished changes in this folder do not
# matter: they are never touched and never published.
set -euo pipefail

BASE="${BASE:-https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/apps-easier-20261231}"
# app | version | file | SHA-256 of the tested file | key name | alias | certificate of the app people already have
APPS="ganana|0.4.6|Ganana-0.4.6-unsigned.apk|38ebf936090dfc926427856d265f263e3d2be10f405ad6a4d352d36c3f9ba2cd|ganana|ganana|cdae406958f6e6d8e1458184360d0270c22f9bdaffa72885196c72224fe8731d
battery|0.2.11|Battery-Monitor-0.2.11-unsigned.apk|4865f409b330313f5b51565f8e40625c131d8fde177a3a71a3bda36f39912126|battery-monitor|battery-monitor|5c6d45b77efeaf8bb7d6556114d13dd8bea36ccc7e7d01a3dbd1b6ba9d2b7213
ask|0.3.2|Nepal-Ask-0.3.2-unsigned.apk|cdf682dd2cb736bdd717d4a4124c5977d6b008a3fa477dd49253d1201420ec46|nepal-ask|nepal-ask|b2e4ab4bbde95c65c70489644d3f2a32bb13e98a49cbbe10027561b1a4c898bc
budbridge|0.2.8|BudBridge-0.2.8-unsigned.apk|3413845265d46411932f89912994faf64a137bd9885ff29c64dccc268015bf2f|budbridge|budbridge|8aef10a464f0e03335f2f7645ca6897f18b5a7834a6ef1ac306056322a3aebf0
ember|0.2.3|Ember-Icons-0.2.3-unsigned.apk|b1bb46c3a39e1bfce72bd399625b811658645f88cf4c3108339cf71d2a1c58ff|ember-icons|ember-icons|8be93dd02fb85668dd7cf108a6096f2e4b814ef8941f0e35792dece5b29b18fb
radio|1.6.2|Nepal-Radio-Patro-1.6.2-unsigned.apk|9abbec48e25c2ba08a30de78fb22a0a4fe63205c2d8daf171d82e111b0e4fabf|nepalfm|nepalfm|1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5"
cd "$(dirname "$0")/.."; ROOT="$PWD"
PAGES="index.html app/index.html app/versions/index.html ganana/index.html battery/index.html ask/index.html budbridge/index.html ember/index.html"

fail() { printf '\nStopped: %s\nNothing was published.\n' "$*" >&2; exit 1; }
sum()  { if command -v shasum >/dev/null; then shasum -a 256 "$1"; else sha256sum "$1"; fi | cut -d' ' -f1; }
WANT=" ${*:-ganana battery ask budbridge ember radio} "
for w in $WANT; do printf '%s\n' "$APPS" | grep -q "^$w|" || fail "there is no app called '$w'. Use: ganana battery ask budbridge ember radio"; done

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
SIGNER="${APKSIGNER:-$(ls -d "$SDK"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)}"
[ -x "$SIGNER" ] || fail "apksigner was not found. Open Android Studio, Settings, Android SDK, SDK Tools, and install Android SDK Build-Tools."
if ! java -version >/dev/null 2>&1; then
  J="/Applications/Android Studio.app/Contents/jbr/Contents/Home"; [ -x "$J/bin/java" ] || fail "Java was not found. Install Android Studio."
  export JAVA_HOME="$J" PATH="$J/bin:$PATH"
fi
T="$(mktemp -d)"; SITE="$T/site"
clean() { cd "$ROOT"; git worktree remove --force "$SITE" >/dev/null 2>&1 || true; rm -rf "$T"; git worktree prune >/dev/null 2>&1 || true; }
trap clean EXIT; trap 'exit 130' INT TERM
KEYDIRS="${KEYS:-$HOME/nepal-browser-keys} $HOME/nepal-app-keys"
READY=""; LEFT=""
skip() { echo "   left out: $1"; LEFT="$LEFT $app"; }
files() { case "$app" in radio) MAIN=app/nepal-radio-patro.apk; COPY="app/versions/nepal-radio-patro-$ver.apk";; *) MAIN="$app/$name.apk"; COPY="$app/versions/$name-$ver.apk";; esac; }
git fetch -q origin main || fail "the newest site could not be fetched. Check your connection."

while IFS='|' read -r app ver file want name alias cert <&3; do
  case "$WANT" in *" $app "*) ;; *) continue;; esac
  printf '\n%s %s\n' "$app" "$ver"; files
  if git cat-file -e "origin/main:$COPY" 2>/dev/null; then echo "   already on its page"; continue; fi
  KEY=""; for d in $KEYDIRS; do for e in jks keystore p12; do [ -z "$KEY" ] && [ -f "$d/$name.$e" ] && KEY="$d/$name.$e"; done; done
  [ -n "$KEY" ] || { skip "its key ($name.jks or $name.keystore) is not in ~/nepal-browser-keys or ~/nepal-app-keys. Do not make a new one."; continue; }
  if [ -n "${LOCAL:-}" ]; then cp "$LOCAL/$file" "$T/u.apk"; else curl -fsSL -o "$T/u.apk" "$BASE/$file" || { skip "the download did not work."; continue; }; fi
  [ "$(sum "$T/u.apk")" = "$want" ] || { skip "the file is not the one that was tested."; continue; }
  PASS="${KEY%.*}-password.txt"; rm -f "$T/$app.apk"
  if [ -f "$PASS" ]; then "$SIGNER" sign --ks "$KEY" --ks-key-alias "$alias" --ks-pass "file:$PASS" --v4-signing-enabled false --out "$T/$app.apk" "$T/u.apk"
  else "$SIGNER" sign --ks "$KEY" --ks-key-alias "$alias" --v4-signing-enabled false --out "$T/$app.apk" "$T/u.apk"; fi || { skip "signing did not work. Check the password."; continue; }
  GOT="$("$SIGNER" verify --print-certs "$T/$app.apk" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
  [ "$GOT" = "$cert" ] || { skip "this is not the key of the published app."; continue; }
  echo "   signed with the right key"; READY="$READY $app"
done 3<<EOF
$APPS
EOF

[ -n "$READY$LEFT" ] || { printf '\nEverything is already published.\n'; exit 0; }
[ -n "$READY" ] || fail "no app could be signed."
# Makes one commit on top of the newest site, in the temporary copy, with only the files of the signed apps
prepare() {
  git fetch -q origin main || fail "the newest site could not be fetched. Check your connection."
  if [ -e "$SITE/.git" ]; then git -C "$SITE" reset -q origin/main; else git worktree add -q --no-checkout --detach "$SITE" origin/main >/dev/null && git -C "$SITE" reset -q; fi || fail "the temporary copy could not be made."
  git -C "$SITE" checkout -q origin/main -- $PAGES tools/app_page.py
  mkdir -p "$SITE/app/versions"; for d in ganana battery ask budbridge ember; do mkdir -p "$SITE/$d/versions"; done
  while IFS='|' read -r app ver file want name alias cert <&3; do
    case " $READY " in *" $app "*) ;; *) continue;; esac
    (cd "$SITE" && python3 tools/app_page.py "$app" "$ver" "$T/$app.apk") || fail "the page of $app could not be changed."
    files; git -C "$SITE" add -- $PAGES "$MAIN" "$COPY"
  done 3<<EOF
$APPS
EOF
}
printf '\nDownload pages\n'; prepare
[ -z "$LEFT" ] || printf '\nLeft out:%s (the reasons are above)\n' "$LEFT"
printf '\nPublish now:%s? [Y/n] ' "$READY"; read -r ok || ok=n
case "$ok" in n|N|no|No) echo "Not published. Nothing was changed."; exit 0;; esac
for try in 1 2 3; do
  git -C "$SITE" commit -q -m "Signed app updates:$READY"
  if git -C "$SITE" push -q origin HEAD:main; then
    [ "$(git branch --show-current)" = main ] && git pull -q --ff-only origin main >/dev/null 2>&1 || printf '\nThis folder has changes of its own, so it was left as it is. The website is up to date.\n'
    printf '\nDone. In about two minutes the new versions are on their pages. On the phone, download and open each one: it updates the app you have.\n'; exit 0
  fi
  echo "The site changed meanwhile, or the connection dropped. Trying again."; sleep 3; prepare
done
fail "the push did not work. Check your connection and run the same command again."
