"""Check a development APK before attempting device installation."""
import argparse
import hashlib
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile
from prepare import PACKAGE, BRAND


def verify(apk, tools):
    subprocess.run([str(tools/'apksigner'), 'verify', '--print-certs', str(apk)], check=True)
    info = subprocess.check_output([str(tools/'aapt'), 'dump', 'badging', str(apk)], text=True)
    if not re.search(r"^package: name='" + re.escape(PACKAGE) + r"' ", info, re.M):
        raise SystemExit('Wrong package. Expected ' + PACKAGE)
    if f"application-label:'{BRAND} - Debug'" not in info:
        raise SystemExit('Unexpected default Android app label')
    with ZipFile(apk) as archive:
        if not any(n.startswith('lib/arm64-v8a/') and n.endswith('.so') for n in archive.namelist()):
            raise SystemExit('No ARM64 native libraries found')
        if archive.testzip():
            raise SystemExit('APK payload integrity failure')
    digest = hashlib.sha256()
    with apk.open('rb') as stream:
        for block in iter(lambda: stream.read(1024*1024), b''):
            digest.update(block)
    print('Development APK', PACKAGE, digest.hexdigest())


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk', type=Path)
    parser.add_argument('tools', type=Path, help='Android SDK build-tools version directory')
    args = parser.parse_args()
    verify(args.apk.resolve(), args.tools.resolve())
