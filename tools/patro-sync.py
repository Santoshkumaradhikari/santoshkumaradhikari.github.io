#!/usr/bin/env python3
"""One versioned Patro dataset for the website and every app that shows Nepali dates.

The website (patro/data.js + the holiday notices in patro/index.html + patro/sait.json) is the only source.
This script:
  1. builds patro/patro.txt (widgets, notifications, new-tab date) with the website's own day logic
     (tools/build-patro-txt.js runs the real /patro/ page in headless Chromium);
  2. writes patro/data-version.json: a version id plus SHA-256 of every input and output;
  3. copies patro.txt to Nepal Browser (regular and Gecko) and rebuilds Nepal Ask's patro.json;
  4. stamps the version into the "Data version" note on patro/index.html.

  python3 tools/patro-sync.py            # rebuild and copy everything
  python3 tools/patro-sync.py --check    # fail if any copy differs from patro/data-version.json

App builds that bundle pages (Nepal Radio & Patro) copy patro/ and patro/patro.txt from the same commit, and
their build checks the copies against data-version.json. Run this after every change to the Patro data or
holiday list, then cut app releases so offline copies catch up.
"""
import hashlib
import json
import re
import shutil
import subprocess
import sys
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
P = ROOT / "patro"
VERSION_FILE = P / "data-version.json"
COPIES = [ROOT / "browser-app/app/assets/patro.txt",
          ROOT / "browser-app/gecko-preview/app/src/main/assets/patro.txt"]
MARK = re.compile(r'(<li id="dataVersion">).*?(</li>)', re.S)


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def official_block(html):
    """The holiday notice data inside the page, without the version note (which would be circular)."""
    m = re.search(r"const OFFICIAL_YEAR = .*?const OFFD", html, re.S)
    if not m:
        sys.exit("patro/index.html: OFFICIAL holiday list not found")
    return m.group(0).encode("utf-8")


def note(v):
    return ('<li id="dataVersion"><b>Data version ' + v["version"] + ':</b> the same calendar data, holiday list and saait '
            'list are used by this page, the Nepal Radio &amp; Patro app (offline pages, widgets and the date notification), '
            'Nepal Browser&#8217;s new-tab date and Nepal Ask. An app shows this version until its next update, even if this '
            'page changes. <a href="/patro/data-version.json">Checksums</a>.</li>')


def check():
    v = json.loads(VERSION_FILE.read_text())
    html = (P / "index.html").read_text(encoding="utf-8")
    problems = []
    if hashlib.sha256(official_block(html)).hexdigest() != v["inputs"]["holiday-list"]:
        problems.append("patro/index.html holiday list changed since data-version.json")
    for name in ("data.js", "sait.json"):
        if sha(P / name) != v["inputs"][name]:
            problems.append(f"patro/{name} changed since data-version.json")
    if sha(P / "patro.txt") != v["outputs"]["patro.txt"]:
        problems.append("patro/patro.txt does not match data-version.json")
    for c in COPIES:
        if not c.exists() or sha(c) != v["outputs"]["patro.txt"]:
            problems.append(f"{c.relative_to(ROOT)} differs from patro/patro.txt")
    m = MARK.search(html)
    if not m or m.group(0) != note(v):
        problems.append("patro/index.html data version note is missing or out of date")
    if problems:
        sys.exit("Patro data out of sync:\n  " + "\n  ".join(problems) + "\nRun python3 tools/patro-sync.py")
    print(f"Patro data {v['version']}: website and app copies agree.")


def build():
    subprocess.run(["node", str(ROOT / "tools/build-patro-txt.js"), str(ROOT), str(P / "patro.txt")], check=True)
    subprocess.run([sys.executable, str(ROOT / "ask-app/tools/build-assets.py")], check=True, cwd=ROOT)
    html = (P / "index.html").read_text(encoding="utf-8")
    inputs = {"data.js": sha(P / "data.js"), "sait.json": sha(P / "sait.json"),
              "holiday-list": hashlib.sha256(official_block(html)).hexdigest()}
    outputs = {"patro.txt": sha(P / "patro.txt"),
               "ask patro.json": sha(ROOT / "ask-app/app/src/main/assets/patro.json")}
    old = json.loads(VERSION_FILE.read_text()) if VERSION_FILE.exists() else {}
    if old.get("inputs") == inputs and old.get("outputs") == outputs:
        v = old
    else:
        digest = hashlib.sha256(json.dumps([inputs, outputs], sort_keys=True).encode()).hexdigest()[:8]
        v = {"version": f"{date.today().isoformat()}.{digest}", "inputs": inputs, "outputs": outputs,
             "covers": "BS 2080-2095 in patro.txt; BS 1983-2183 in data.js",
             "used by": ["/patro/", "Nepal Radio & Patro (offline pages, widgets, notification)",
                         "Nepal Browser (new-tab date)", "Nepal Ask (dates and festivals)"]}
    VERSION_FILE.write_text(json.dumps(v, indent=2, ensure_ascii=False) + "\n")
    for c in COPIES:
        c.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(P / "patro.txt", c)
    if MARK.search(html):
        html = MARK.sub(lambda _: note(v), html)
    else:
        anchor = "<li><b>Month lengths and forecast boundary:</b>"
        if html.count(anchor) != 1:
            sys.exit("patro/index.html: place for the data version note not found")
        html = html.replace(anchor, note(v) + "\n      " + anchor)
    (P / "index.html").write_text(html, encoding="utf-8")
    print("Patro data version", v["version"])
    check()


if __name__ == "__main__":
    check() if "--check" in sys.argv else build()
