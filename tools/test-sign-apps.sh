#!/usr/bin/env bash
# Rehearsal of tools/sign-apps-on-mac.sh: throw-away keys, a local stand-in for GitHub, the real unsigned files.
set -euo pipefail
cd "$(dirname "$0")/.."; SRC="$PWD"; W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT; export HOME="$W/home"; mkdir -p "$HOME"
git config --global user.name Rehearsal; git config --global user.email rehearsal@example.invalid; git config --global init.defaultBranch main; git config --global --add safe.directory '*'
export ANDROID_HOME="${ANDROID_HOME:-/Users/runner/Library/Android/sdk}"
SIGNER="${APKSIGNER:-$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)}"; export APKSIGNER="$SIGNER"
SH="${SH:-/bin/bash}"; ok() { echo "ok   $*"; }; bad() { echo "FAIL $*"; exit 1; }
KEYS="$W/keys"; export KEYS; mkdir -p "$KEYS"; FILES="$W/files"; mkdir "$FILES"
LIST="$(sed -n '/^APPS="/,/"$/p' tools/sign-apps-on-mac.sh | sed 's/^APPS="//; s/"$//')"
BASE="$(sed -n 's/^BASE="${BASE:-\(.*\)}"$/\1/p' tools/sign-apps-on-mac.sh)"
# the stand-in site: the current files as one commit, with the script pinned to the throw-away keys
mkdir "$W/seed"; git ls-files -z | grep -zE '^(index\.html|\.gitignore|tools/|app/|ganana/|battery/|ask/|budbridge/|ember/)' | xargs -0 tar cf - | tar xf - -C "$W/seed"
while IFS='|' read -r app ver file want name alias cert <&3; do
  curl -fsSL --retry 3 -o "$FILES/$file" "$BASE/$file"
  e=jks; [ "$app" = radio ] && e=keystore
  keytool -genkeypair -keystore "$KEYS/$name.$e" -storetype PKCS12 -alias "$alias" -keyalg RSA -keysize 2048 -validity 100 -storepass rehearsal -dname "CN=Rehearsal" >/dev/null 2>&1
  printf 'rehearsal\n' > "$KEYS/$name-password.txt"
  new="$(keytool -exportcert -keystore "$KEYS/$name.$e" -alias "$alias" -storepass rehearsal 2>/dev/null | shasum -a 256 | cut -d' ' -f1)"
  sed "s/$cert/$new/" "$W/seed/tools/sign-apps-on-mac.sh" > "$W/s" && cp "$W/s" "$W/seed/tools/sign-apps-on-mac.sh"
  rm -f "$W/seed/$app/versions/$name-$ver.apk" "$W/seed/app/versions/nepal-radio-patro-$ver.apk"
done 3<<EOF
$LIST
EOF
git -C "$W/seed" init -q; git -C "$W/seed" add -A -f; git -C "$W/seed" commit -qm seed; git clone -q --bare "$W/seed" "$W/live.git"
fresh() { rm -rf "$W/mac"; git clone -q "$W/live.git" "$W/mac"; }
head_of() { git -C "$W/live.git" rev-parse main; }
run() { (cd "$W/mac" && LOCAL="$FILES" "$SH" tools/sign-apps-on-mac.sh "$@") > "$W/log" 2>&1; }
show() { sed 's/^/     | /' "$W/log"; }

fresh; before="$(head_of)"
# what stopped the first try: leftovers and unfinished changes in the folder
echo mine > "$W/mac/ganana/leftover.txt"; echo mine > "$W/mac/ember/leftover.apk"; echo '<!-- mine -->' >> "$W/mac/ask/index.html"; echo mine > "$W/mac/app/versions/nepal-radio-patro-1.6.2.apk"
state() { (cd "$W/mac" && git status --porcelain && git diff | shasum); }; s0="$(state)"

echo n | run || { show; bad "answering no"; }
[ "$(head_of)" = "$before" ] && [ "$(state)" = "$s0" ] && grep -q "Not published" "$W/log" && ok "no: nothing published, folder untouched" || { show; bad "answering no changed something"; }

mv "$KEYS/budbridge.jks" "$W/b.jks"; cp "$KEYS/ganana.jks" "$W/g.jks"
keytool -genkeypair -keystore "$KEYS/wrong.jks" -storetype PKCS12 -alias ganana -keyalg RSA -keysize 2048 -validity 100 -storepass rehearsal -dname "CN=Wrong" >/dev/null 2>&1; mv "$KEYS/wrong.jks" "$KEYS/ganana.jks"
echo y | run || { show; bad "publishing with leftovers in the folder"; }; show
[ "$(git -C "$W/live.git" rev-list --count main)" = 2 ] || bad "expected one new commit"
grep -q "Left out: ganana budbridge" "$W/log" || bad "wrong key and missing key were not left out"
changed="$(git -C "$W/live.git" diff --name-only main~1 main | tr '\n' ' ')"; echo "     changed: $changed"
case "$changed" in *leftover*|*ganana*|*budbridge*) bad "a file that does not belong was published";; esac
git -C "$W/live.git" show main:ask/index.html | grep -q 'mine' && bad "an unfinished change was published"
[ "$(cat "$W/mac/ganana/leftover.txt")" = mine ] && grep -q mine "$W/mac/ask/index.html" && ok "published 4 apps; the leftovers stayed in the folder and off the site" || bad "the folder was changed"
[ "$(git -C "$W/mac" worktree list | wc -l | tr -d ' ')" = 1 ] && ok "the temporary copy is gone" || bad "temporary copy left behind"

# second run with the keys back, from the same folder, while the site changes in between
mv "$W/b.jks" "$KEYS/budbridge.jks"; mv "$W/g.jks" "$KEYS/ganana.jks"
git clone -q "$W/live.git" "$W/other"
cat > "$W/live.git/hooks/pre-receive" <<H
#!/bin/sh
[ -e "$W/raced" ] && exit 0; : > "$W/raced"; echo "stand-in: refused once" >&2; exit 1
H
chmod +x "$W/live.git/hooks/pre-receive"
echo y | run || { show; bad "second run"; }; show
grep -q "Trying again" "$W/log" && [ "$(grep -c 'already on its page' "$W/log")" = 4 ] && ok "second run: only the two missing apps, and a refused push is tried again" || bad "second run"
while IFS='|' read -r app ver file want name alias cert <&3; do
  case "$app" in radio) m=app/nepal-radio-patro.apk; c="app/versions/nepal-radio-patro-$ver.apk"; p=app/versions/index.html;; *) m="$app/$name.apk"; c="$app/versions/$name-$ver.apk"; p="$app/index.html";; esac
  git -C "$W/live.git" show "main:$m" > "$W/a"; git -C "$W/live.git" show "main:$c" > "$W/b"; cmp "$W/a" "$W/b"; "$SIGNER" verify "$W/a" >/dev/null 2>&1 || bad "$app signature"
  git -C "$W/live.git" show "main:$p" | grep -q "$(shasum -a 256 "$W/a" | cut -d' ' -f1)" && ok "$app $ver: signed file, archive copy and checksum on the page agree" || bad "$app page"
done 3<<EOF
$LIST
EOF
run </dev/null; grep -q "Everything is already published" "$W/log" && ok "third run: nothing left to do" || { show; bad "third run"; }
fresh; run ganana </dev/null || true; run nosuch </dev/null && bad "unknown name accepted" || ok "unknown name refused"
echo "All rehearsal checks passed."
