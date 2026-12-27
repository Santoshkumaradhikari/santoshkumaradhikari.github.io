#!/usr/bin/env bash
# This build must never replace the signed website APK without the original release key.
set -euo pipefail
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
apk="${1:?Pass the unsigned release candidate APK}"
bt="$ANDROID_HOME/build-tools/36.0.0"
live=battery/battery-monitor.apk
old=battery/versions/battery-monitor-0.2.6.apk
meta=$(mktemp); trap 'rm -f "$meta"' EXIT
"$bt/aapt2" dump badging "$apk" > "$meta"
grep -F "package: name='np.com.santoshkumaradhikari.battery' versionCode='8' versionName='0.2.6'" "$meta"
grep -Fx "minSdkVersion:'26'" "$meta"
if grep -Eq 'application-debuggable|android.permission.INTERNET' "$meta"; then exit 1; fi
if "$bt/apksigner" verify "$apk" >/dev/null 2>&1; then echo 'Expected an unsigned CI candidate.' >&2; exit 1; fi
cmp "$live" "$old"
echo "12a416f3f5a23e9f3657c0af1dd4f160a9b11c0eac155d1130a71756c41d7f8b  $live" | sha256sum -c -
"$bt/apksigner" verify --print-certs "$live" > "$meta"
grep -F 'certificate SHA-256 digest: 5c6d45b77efeaf8bb7d6556114d13dd8bea36ccc7e7d01a3dbd1b6ba9d2b7213' "$meta"
python3 - <<'PY'
from html.parser import HTMLParser
from pathlib import Path
class Page(HTMLParser):
    links=set()
    def handle_starttag(self, tag, attrs):
        a=dict(attrs)
        if tag=='a' and a.get('href','').endswith('.apk'): self.links.add(a['href'])
folder=Path('battery')
p=Page(); p.feed((folder/'index.html').read_text())
required={'/battery/'+f.relative_to(folder).as_posix() for f in folder.rglob('*.apk')}
# Separate test builds may be downloaded from this project's own GitHub Releases, and nowhere else.
releases='https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/battery-monitor-'
hosted={x for x in p.links if x.startswith(releases)}
assert p.links - hosted == required,(p.links - hosted,required)
print('Current and historical APK links preserved.')
PY
