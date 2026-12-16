"""Stage public browser files only after both original-signer APKs pass release checks.

Run from repository root. This edits the working tree, but never signs, commits or pushes.
The Gecko candidate must already exist on GitHub Releases before the resulting page is published.
"""
import argparse
import hashlib
import re
import subprocess
from datetime import date
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--regular", type=Path, required=True)
parser.add_argument("--gecko", type=Path, required=True)
parser.add_argument("--aapt2", required=True)
parser.add_argument("--apksigner", required=True)
args = parser.parse_args()

def verify(path, package, code, version, digest, sdk, abi=None):
    result = subprocess.check_output([args.apksigner, "verify", "--print-certs", str(path)], text=True)
    found = re.findall(r"certificate SHA-256 digest: ([a-fA-F0-9]{64})", result)
    if found != [digest]:
        raise SystemExit(f"Wrong signer for {path}")
    badging = subprocess.check_output([args.aapt2, "dump", "badging", str(path)], text=True)
    fields = [f"package: name='{package}' versionCode='{code}' versionName='{version}'",
              f"minSdkVersion:'{sdk}'"]
    if abi:
        fields.append(f"native-code: '{abi}'")
    if any(x not in badging for x in fields) or "application-debuggable" in badging:
        raise SystemExit(f"Wrong package, build, compatibility, or debug flag: {path}")
    data = path.read_bytes()
    return data, hashlib.sha256(data).hexdigest()

regular, rs = verify(args.regular, "np.com.santoshkumaradhikari.browser", 47, "1.9.0-beta.29",
                     "1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5", 21)
gecko, gs = verify(args.gecko, "np.com.santoshkumaradhikari.browser.gecko", 15, "0.3.12-gecko-preview",
                   "b3c4d2bd5c3ba36d35ce4bf5e8395c037eac69c41443a65af2bb8d52d3ada162", 26, "arm64-v8a")
subprocess.run(["python3", "browser-app/tests/check-patro-release.py", str(args.regular), str(args.gecko)], check=True)
page = Path("browser/index.html")
h = page.read_text()
rsz, gsz = round(len(regular) / 1024), f"{len(gecko) / 1048576:.1f}"

def once(old, new):
    global h
    if old not in h:
        raise SystemExit("Expected baseline page text missing: " + old[:120])
    h = h.replace(old,new,1)

today = date.today().strftime("%d %b %Y").lstrip("0")
once("Download PIN-free APK · 1.9.0 Beta 28", "Download PIN-free APK · 1.9.0 Beta 29")
once("1108 KiB</span>", f"{rsz} KiB</span>")
once("Nepal Browser 1.9.0 Beta 28 (build 46, 13 Dec 2026) · 1108 KiB",
     f"Nepal Browser 1.9.0 Beta 29 (build 47, {today}) · {rsz} KiB")
once("SHA-256: f066abf1b34f03270070a503319335f17adb4162b875e8d6245473d6436eb26f", f"SHA-256: {rs}")
once('<section class="c" id="gecko-preview">', '''<section class="c"><h2>Regular Beta 29 · build 47</h2><p>Updates the PiP renderer recovery and reversible fullscreen gestures. Fixes the bundled BS 2083 holiday classifications and Gaura date. PiP on real apps and physical Android devices remains unverified.</p></section>
<section class="c" id="gecko-preview">''')
once("The v0.3.11 APK is debuggable and intended only for testing; avoid using it for personal accounts. Physical Android devices have not been verified.",
     "The current v0.3.12 preview is non-debuggable and uses the existing preview signer. Physical Android devices and real-account sign-in have not been verified; use a test account only.")
once('<p><strong>New in v0.3.11:</strong>', '<p><strong>v0.3.12:</strong> Non-debuggable preview, corrected calendar flags and clearer feedback if local browsing data could not be removed.</p>\n  <p><strong>Earlier v0.3.11:</strong>')
old_link = ('https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/releases/download/'
            'nepal-browser-gecko-preview-v0.3.11/nepal-browser-geckoview-preview-0.3.11.apk')
new_link = old_link.replace('0.3.11','0.3.12')
once(old_link, new_link)
once("Download the experimental GeckoView APK v0.3.11", "Download the experimental GeckoView APK v0.3.12")
once('>Current version</td><td style="padding:8px 6px">1.9.0 Beta 28 (build 46)</td><td style="padding:8px 6px">v0.3.11 preview',
     '>Current version</td><td style="padding:8px 6px">1.9.0 Beta 29 (build 47)</td><td style="padding:8px 6px">v0.3.12 preview')
row = '<tr style="border-bottom:1px solid var(--l)"><td style="padding:8px 6px"><a href="' + new_link + '">v0.3.12 preview</a></td><td style="padding:8px 6px">' + today + '</td><td style="padding:8px 6px">Non-debuggable preview; calendar and data removal feedback corrections.</td><td style="padding:8px 6px">' + gsz + ' MiB</td><td style="padding:8px 6px">Preview key</td><td style="padding:8px 6px"><code>' + gs + '</code></td></tr>'
anchor = '<tr style="border-bottom:1px solid var(--l)"><td style="padding:8px 6px"><a href="' + old_link
once(anchor,row+"\n"+anchor)
once("shasum -a 256 nepal-browser-geckoview-preview-0.3.11.apk", "shasum -a 256 nepal-browser-geckoview-preview-0.3.12.apk")
once('href="/browser/versions/nepal-browser-1.9.0-beta.28.apk" download>Download Beta 28 APK · Build 46',
     'href="/browser/versions/nepal-browser-1.9.0-beta.29.apk" download>Download Beta 29 APK · Build 47')
archive = "/browser/versions/nepal-browser-1.9.0-beta.29.apk"
regrow = f'<tr><td><a href="{archive}" download>1.9.0 Beta 29</a><br><small>build 47</small></td><td>{today}</td><td>PiP renderer and gesture updates; BS 2083 calendar corrections.</td><td>{rsz} KiB</td><td class="sha">{rs}</td></tr>'
old_row = '<tr><td><a href="/browser/versions/nepal-browser-1.9.0-beta.28.apk"'
once(old_row, regrow+"\n    "+old_row)
if "The APK is about 1108 KiB" in h:
    once("The APK is about 1108 KiB", f"The APK is about {rsz} KiB")
out = Path(archive.lstrip("/"))
if out.exists() and out.read_bytes() != regular:
    raise SystemExit("Different bytes already exist for the immutable build 47 archive")
out.write_bytes(regular)
Path("browser/nepal-browser.apk").write_bytes(regular)
page.write_text(h)
print(f"Staged matching regular files {rs} and Gecko release listing {gs}; review diff and verify live after pushing.")
