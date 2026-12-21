#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
apk="${1:?Pass the unsigned release candidate APK}"
bt="$ANDROID_HOME/build-tools/37.0.0"
live=budbridge/budbridge.apk
archive=budbridge/versions/budbridge-0.2.1.apk
meta=$(mktemp); trap 'rm -f "$meta"' EXIT
"$bt/aapt2" dump badging "$apk" > "$meta"
grep -F "package: name='np.com.santoshkumaradhikari.budbridge' versionCode='8' versionName='0.2.1'" "$meta"
grep -Fx "minSdkVersion:'26'" "$meta"
if grep -Eq 'application-debuggable|android.permission.INTERNET' "$meta"; then exit 1; fi
if "$bt/apksigner" verify "$apk" >/dev/null 2>&1; then echo "Expected an unsigned CI candidate" >&2; exit 1; fi
cmp "$live" "$archive"
echo "1dcdf93f295dec1a207010efd7bbda820d401c29e70cf1eafe167896a955f47b  $live" | sha256sum -c -
"$bt/apksigner" verify --print-certs "$live" > "$meta"
grep -F 'certificate SHA-256 digest: 8aef10a464f0e03335f2f7645ca6897f18b5a7834a6ef1ac306056322a3aebf0' "$meta"
python3 - <<'PY'
from html.parser import HTMLParser
from pathlib import Path
class Page(HTMLParser):
    def __init__(self):
        super().__init__()
        self.apk = set()
        self.ids = set()
        self.anchors = set()
        self.main = self.h1 = 0
    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        self.main += tag == 'main'
        self.h1 += tag == 'h1'
        if 'id' in a:
            assert a['id'] not in self.ids, a['id']
            self.ids.add(a['id'])
        url = a.get('href', '')
        if tag == 'a' and url.endswith('.apk'): self.apk.add(url)
        if tag == 'a' and url.startswith('#'): self.anchors.add(url[1:])
root = Path('budbridge')
p=Page(); p.feed((root/'index.html').read_text())
required={'/budbridge/'+f.relative_to(root).as_posix() for f in root.rglob('*.apk')}
assert p.apk == required and p.anchors.issubset(p.ids) and p.h1 == 1 and p.main == 1
print('Current and archived APK links verified; page headings and section links checked.')
PY
