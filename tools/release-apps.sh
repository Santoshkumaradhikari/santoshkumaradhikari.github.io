#!/usr/bin/env bash
# Build, test and sign the Android apps on your Mac, put them on their download pages and push the site live.
#
#   cd ~/santoshkumaradhikari.github.io && git pull && bash tools/release-apps.sh
#   bash tools/release-apps.sh battery ember     # only some apps (battery, budbridge, ember, ask, ganana)
#
# Keys stay on your Mac in ~/nepal-browser-keys (never in the repository):
#   battery-monitor.jks, budbridge.jks, ember-icons.jks, nepal-ask.jks, ganana.jks
# The password for each is read from <key>-password.txt next to it, or asked for.
# Each APK must be signed by the same key as the version already on the website, or phones can't update it:
# the script checks this and stops if a key doesn't match.
#
# Needs: the Android SDK (Android Studio installs it) and Java 17 or newer (Android Studio includes one).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
KEYS="${KEYS:-$HOME/nepal-browser-keys}"
cd "$ROOT"

say()  { printf '\n\033[1m%s\033[0m\n' "$*"; }
fail() { printf '\n\033[31mStopped: %s\033[0m\n' "$*" >&2; exit 1; }

# app key | project folder | gradle env prefix | key file | key alias | SHA-256 of the key already on the site
APPS="battery|battery-app|BATTERY|battery-monitor|battery-monitor|${PIN_battery:-5c6d45b77efeaf8bb7d6556114d13dd8bea36ccc7e7d01a3dbd1b6ba9d2b7213}
budbridge|airpods-app|BUDBRIDGE|budbridge|budbridge|${PIN_budbridge:-8aef10a464f0e03335f2f7645ca6897f18b5a7834a6ef1ac306056322a3aebf0}
ember|theme-app|EMBER|ember-icons|ember-icons|${PIN_ember:-8be93dd02fb85668dd7cf108a6096f2e4b814ef8941f0e35792dece5b29b18fb}
ask|ask-app|ASK|nepal-ask|nepal-ask|${PIN_ask:-}
ganana|ganana-app|GANANA|ganana|ganana|${PIN_ganana:-cdae406958f6e6d8e1458184360d0270c22f9bdaffa72885196c72224fe8731d}"

WANT="${*:-battery budbridge ember ask ganana}"
for w in $WANT; do
  echo "$APPS" | grep -q "^$w|" || fail "unknown app '$w' (use: battery budbridge ember ask ganana)"
done

# ---------- tools ----------
if [ -z "${ANDROID_HOME:-}" ]; then
  for d in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" /opt/android-sdk; do
    [ -d "$d" ] && ANDROID_HOME="$d" && break
  done
fi
[ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME" ] ||
  fail "Android SDK not found. Install Android Studio (developer.android.com/studio), open it once, then run this again."
export ANDROID_HOME

java_ok() { "$1" -version 2>&1 | grep -E ' version "' | head -1 | grep -Eq '"(1[7-9]|[2-9][0-9])[."]'; }
if ! { command -v java >/dev/null && java_ok java; }; then
  for j in "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
           "$(/usr/libexec/java_home -v 17+ 2>/dev/null || true)"; do
    if [ -n "$j" ] && [ -x "$j/bin/java" ] && java_ok "$j/bin/java"; then
      export JAVA_HOME="$j" PATH="$j/bin:$PATH"; break
    fi
  done
fi
command -v java >/dev/null && java_ok java || fail "Java 17 or newer not found. Install Android Studio, or: brew install openjdk@17"

BT="$(ls -d "$ANDROID_HOME"/build-tools/*/ 2>/dev/null | sort | tail -1)"
[ -n "$BT" ] && [ -x "${BT}apksigner" ] ||
  fail "Android build-tools not found. In Android Studio: Settings > Languages & Frameworks > Android SDK > SDK Tools > Android SDK Build-Tools."
command -v python3 >/dev/null || fail "python3 not found (run: xcode-select --install)"
command -v keytool >/dev/null || fail "keytool not found (it comes with Java)"

[ -z "$(git status --porcelain -- battery budbridge ember ask ganana)" ] ||
  fail "the download-page folders have uncommitted changes. Commit or undo them first (git status)."

GRADLE="$ROOT/ask-app/gradlew"
chmod +x "$GRADLE"
export RELEASE_DATE="${RELEASE_DATE:-$(python3 -c 'import datetime; d = datetime.date.today(); print(f"{d.day} {d:%b %Y}")')}"
DONE=""

# ---------- each app ----------
for w in $WANT; do
  line="$(echo "$APPS" | grep "^$w|")"
  IFS='|' read -r key proj envp keyname alias pin <<EOF
$line
EOF
  ver="$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" "$proj/app/build.gradle" | head -1)"
  say "== $key $ver ($proj)"

  ks="$KEYS/$keyname.jks"
  pwfile="$KEYS/$keyname-password.txt"
  if [ ! -f "$ks" ]; then
    if [ "$key" = ask ] && [ -z "$pin" ]; then
      # Nepal Ask has never had a signed release, so its key is made once, here, and then kept for ever.
      say "Making the Nepal Ask signing key (first signed release). Back up $KEYS: without this key you can never update the app."
      mkdir -p "$KEYS" && chmod 700 "$KEYS"
      [ -f "$pwfile" ] || { (umask 077; python3 -c 'import secrets; print(secrets.token_urlsafe(24), end="")' >"$pwfile"); }
      keytool -genkeypair -keystore "$ks" -storetype PKCS12 -alias "$alias" -keyalg RSA -keysize 4096 -validity 36500 \
        -dname "CN=Nepal Ask, O=santoshkumaradhikari.com.np, C=NP" \
        -storepass "$(cat "$pwfile")" -keypass "$(cat "$pwfile")" >/dev/null 2>&1 || fail "could not make the Nepal Ask key"
      chmod 600 "$ks"
    else
      fail "key not found: $ks"
    fi
  fi
  if [ -f "$pwfile" ]; then pw="$(cat "$pwfile")"
  else printf 'Password for %s: ' "$ks"; read -rs pw; echo; fi

  if [ "$key" = ask ]; then python3 ask-app/tools/build-assets.py; fi

  export "${envp}_KEYSTORE=$ks" "${envp}_KEYSTORE_PASSWORD=$pw"
  "$GRADLE" -p "$proj" --no-daemon -q clean testDebugUnitTest assembleRelease || fail "$key: tests or build failed (see above)"
  unset "${envp}_KEYSTORE" "${envp}_KEYSTORE_PASSWORD"

  apk="$proj/app/build/outputs/apk/release/app-release.apk"
  [ -f "$apk" ] || fail "$key: no signed APK was made. Check the key password."
  "${BT}apksigner" verify "$apk" >/dev/null || fail "$key: the APK's signature does not verify"
  cert="$("${BT}apksigner" verify --print-certs "$apk" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
  if [ -n "$pin" ] && [ "$cert" != "$pin" ]; then
    fail "$key: signed with the wrong key ($cert). The site's version uses $pin, so phones could not update. Nothing for $key was published."
  fi
  apkver="$("${BT}aapt" dump badging "$apk" 2>/dev/null | sed -n "s/.*versionName='\([^']*\)'.*/\1/p" | head -1)"
  [ "$apkver" = "$ver" ] || fail "$key: the APK says version '$apkver', expected '$ver'"
  echo "  signed by $cert"
  python3 tools/release_pages.py "$key" "$apk" "$ver"
  if [ "$key" = ask ] && [ -z "$pin" ]; then
    # Record the new key on the page, as the other apps do, so a wrong key can be noticed later.
    python3 - "$cert" <<'PY'
import sys
p = "ask/index.html"; s = open(p, encoding="utf-8").read()
if "Signing certificate SHA-256" not in s:
    s = s.replace("<!-- versions -->",
                  "<!-- versions -->\n    <tr><td colspan=\"3\">Signing certificate SHA-256: "
                  f"<span class=\"sha\">{sys.argv[1]}</span></td></tr>", 1)
    open(p, "w", encoding="utf-8").write(s)
PY
  fi
  DONE="$DONE $key-$ver"
done

# ---------- publish ----------
say "Built and signed:$DONE"
git add battery budbridge ember ask ganana ask-app/app/src/main/assets 2>/dev/null || true
git diff --cached --quiet && { echo "Nothing new to publish."; exit 0; }
git diff --cached --stat | tail -15
printf '\nPush these to GitHub so they go live? [Y/n] '
read -r ok
case "$ok" in n|N|no|No) echo "Not pushed. The changes are staged: git commit, then git push origin main."; exit 0;; esac
git commit -q -m "Signed releases:$DONE"
git pull -q --rebase origin main
git push origin main
say "Done. The site updates in 1-2 minutes: https://santoshkumaradhikari.com.np/battery/ /budbridge/ /ember/ /ask/ /ganana/"
