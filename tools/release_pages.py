#!/usr/bin/env python3
"""Put a signed APK on its download page.

Used by tools/release-apps.sh. For one app it:
  - copies the APK to /<dir>/<name>.apk (the "Download APK" button) and /<dir>/versions/<name>-<version>.apk,
  - updates the button label, the size and SHA-256 line under it (and the size badge, if the page has one),
  - adds a row to the page's Versions table, unless that version is already listed.

usage: release_pages.py <app-key> <signed.apk> <version>
"""
import hashlib
import html
import os
import re
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# label: what the button and table call the version ("0.2.4 Beta"). date: shown in the Versions table.
APPS = {
    "battery": dict(
        dir="battery", name="battery-monitor", suffix=" Beta",
        notes="Fix: the charging screen crashed on Android 8.0 and 8.1; it now shows over the lock screen on every "
              "supported Android version. Battery history is no longer copied into cloud backups or to a new phone, "
              "because it describes this phone's battery. Small fixes found by Android's code checks.",
    ),
    "budbridge": dict(
        dir="budbridge", name="budbridge", suffix=" Beta",
        notes="New low-battery alert: choose 10, 20 or 30 % in Settings. It warns once, and again only after the "
              "earbuds have charged. New home-screen widget with left, right and case battery. Starts reliably after "
              "the phone restarts or the app updates. Still not tested with real earbuds.",
    ),
    "ember": dict(
        dir="ember", name="ember-icons", suffix="",
        notes="New icon gallery: browse and search every Ember icon. The icon picker (for launchers that let you "
              "choose an icon) has search and sharper icons. Request icons: share the list of your apps that have no "
              "Ember icon. Themed app icon on Android 13+. The coverage check no longer freezes the screen.",
    ),
    "ganana": dict(
        dir="ganana", name="ganana", suffix="",
        notes="203 more calculators in four groups, all offline: Financial (75: mortgage, refinance, rent vs buy, auto "
              "loan, investment, TVM, IRR, bond, retirement, 401(k) and other US tools, debt payoff, depreciation, price, "
              "remittance comparison), Fitness & Health (30: calories, body fat, macros, ovulation, period, eGFR, BAC), "
              "Math (38: scientific, fractions, matrices, statistics, geometry) and Other (60: time card, concrete and "
              "house cost, BTU, voltage drop, subnet, passwords, weather, fuel and tire size). Search finds them all.",
    ),
    "ask": dict(
        dir="ask", name="nepal-ask", suffix=" Beta",
        notes="Answers appear inside the app. Online: Google Gemini with Google Search and source links (free key), "
              "another AI service with your key, or Wikipedia with no key. The offline AI downloads by itself on "
              "Wi-Fi, sized to your phone. Online answers are saved for use offline. Copy, share, ask again, and a "
              "Stop button for the offline AI. Follow-up questions keep the conversation.",
    ),
}

DATE = os.environ.get("RELEASE_DATE", "")


def size_text(n):
    return f"{round(n / 1024)} KiB" if n < 1024 * 1024 else f"{n / 1e6:.1f} MB"


def main():
    key, apk, version = sys.argv[1], sys.argv[2], sys.argv[3]
    app = APPS[key]
    d, name = app["dir"], app["name"]
    label = version + app["suffix"]
    os.makedirs(os.path.join(ROOT, d, "versions"), exist_ok=True)
    shutil.copyfile(apk, os.path.join(ROOT, d, name + ".apk"))
    shutil.copyfile(apk, os.path.join(ROOT, d, "versions", f"{name}-{version}.apk"))
    data = open(apk, "rb").read()
    sha = hashlib.sha256(data).hexdigest()
    size = size_text(len(data))

    page = os.path.join(ROOT, d, "index.html")
    s = open(page, encoding="utf-8").read()

    s, n = re.subn(r"Download APK · [^<]*</a>", f"Download APK · {label}</a>", s, count=1)
    if n != 1:
        sys.exit(f"{page}: no 'Download APK' button found")
    meta = (f'<p class="meta">{name}-{version}.apk · {size} · SHA-256 '
            f'<span class="sha">{sha}</span></p>')
    s, n = re.subn(r'<p class="meta">[^\n]*?</p>', meta, s, count=1)
    if n != 1:
        sys.exit(f"{page}: no size line under the button")
    # Size badge in the page header, if the page shows one (Ember does).
    s = re.sub(r"(<div class=\"badges\">.*?<span>)\d+(?:\.\d+)? (?:MB|KiB)(</span>)",
               lambda m: m.group(1) + size + m.group(2), s, count=1)

    link = f'/{d}/versions/{name}-{version}.apk"'
    if link not in s:
        row = (f'<tr><td><a href="/{d}/versions/{name}-{version}.apk">{html.escape(label)}</a></td>'
               f"<td>{html.escape(DATE)}</td><td>{html.escape(app['notes'], quote=False)}</td></tr>")
        first = s.find(f'<tr><td><a href="/{d}/versions/')
        if first >= 0:
            line_start = s.rfind("\n", 0, first) + 1
            indent = s[line_start:first]
            s = s[:first] + row + "\n" + indent + s[first:]
        elif "<!-- versions -->" in s:
            s = s.replace("<!-- versions -->", row + "\n    <!-- versions -->", 1)
        else:
            sys.exit(f"{page}: no Versions table found")

    open(page, "w", encoding="utf-8").write(s)
    print(f"  page: /{d}/  {label} · {size} · SHA-256 {sha}")


if __name__ == "__main__":
    main()
