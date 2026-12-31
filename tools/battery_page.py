#!/usr/bin/env python3
"""Makes a newly signed Battery Monitor the regular download on /battery/ and in the home page's app updates.
Usage: battery_page.py VERSION APK SHA256   (called by sign-battery-on-mac.sh)"""
import datetime, os, re, sys
version, apk, sha = sys.argv[1:4]
size = "%d KiB" % round(os.path.getsize(apk) / 1024)
today = datetime.date.today(); date = f"{today.day} {today:%b %Y}"
page = "battery/index.html"; s = open(page, encoding="utf-8").read()

def once(pattern, new, flags=re.S):
    global s
    s, n = re.subn(pattern, lambda m: new, s, flags=flags)
    if n != 1: sys.exit(f"{page}: expected one place for {pattern[:60]!r}, found {n}")

once(r"Download APK · [\d.]+ Beta", f"Download APK · {version} Beta")
once(r'<p class="apk-meta">Android 8\+ · [^<]*</p>', f'<p class="apk-meta">Android 8+ · {size} · Free, no ads</p>')
once(r"<!-- regular:start -->.*?<!-- regular:end -->", f"""<!-- regular:start -->
    <p><strong>{version} is the current signed download.</strong> It updates the app you have and keeps your settings and history.</p>
    <p>The Now screen no longer rebuilds itself every 3 seconds, so it scrolls without the jerk. It also has the measurement and charging-display work from the 0.2.7 and 0.2.8 tests. You can now remove those test apps.</p>
    <p>Use it for trends, not an exact capacity or health reading. Automated tests passed; physical-phone and lab accuracy tests are still pending, and no version has a published lab-validated accuracy figure.</p>
    <!-- regular:end -->""")
once(r"<!-- smooth-test:start -->.*?<!-- smooth-test:end -->\n?", "")
once(r'<p><strong>SHA-256 of the [\d.]+ APK</strong><samp class="sha">[0-9a-f]{64}</samp></p>', f'<p><strong>SHA-256 of the {version} APK</strong><samp class="sha">{sha}</samp></p>')
row = f'<li><a href="/battery/versions/battery-monitor-{version}.apk">{version} Beta APK</a> · {date} · Smooth scrolling: the Now screen updates in place. Includes the 0.2.7 measurements and the 0.2.8 charging display.</li>'
if f"battery-monitor-{version}.apk\"" not in s: once(r'(?=<li><a href="/battery/versions/battery-monitor-0\.2\.6\.apk">)', row + "\n        ")
open(page, "w", encoding="utf-8").write(s)
home = open("index.html", encoding="utf-8").read()
new = re.sub(r'(<li><a href="/battery/">Battery Monitor )[\d.]+</a>[^<]*</li>', lambda m: f"{m[1]}{version}</a> Smooth scrolling; updates the app you have</li>", home, count=1)
if new != home: open("index.html", "w", encoding="utf-8").write(new)
print(f"   {page}: {version}, {size}")
