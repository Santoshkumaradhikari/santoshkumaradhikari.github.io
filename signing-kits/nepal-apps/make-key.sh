#!/usr/bin/env bash
# Makes the one permanent key for Nepal Scan, Nepal Print, Flight Finder and Video Player. Run it ONCE, on your own Mac.
# You choose the password when keytool asks. It is not saved or shown. Never send the key or the password to anyone, or to any AI tool.
set -euo pipefail
DIR="$HOME/nepal-app-keys"; K="$DIR/nepal-apps.keystore"
T=$(command -v keytool || ls "/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool" 2>/dev/null || true)
[[ -n "$T" ]] && "$T" -help >/dev/null 2>&1 || { echo "keytool was not found. Install Java or Android Studio first."; exit 1; }
[[ ! -e "$K" ]] || { echo "The key already exists: $K. Keep using it; a second key could not update your apps."; exit 1; }
umask 077; mkdir -p "$DIR"
"$T" -genkeypair -keystore "$K" -storetype PKCS12 -alias nepal-apps -keyalg RSA -keysize 4096 -validity 12000 \
  -dname "CN=Nepal Apps, O=Santosh Kumar Adhikari, C=NP"
echo; echo "Made: $K"
echo "Now copy it to two safe places that are not this Mac (for example a USB stick and your password manager)."
echo "Without this file and its password nobody can update these apps."
echo; echo "The line below is public. Type the password once more to see it, and send only this line:"
"$T" -list -v -keystore "$K" -alias nepal-apps | grep "SHA256:"
