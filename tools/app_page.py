#!/usr/bin/env python3
"""Puts a newly signed app on its download page. Usage (in the repository): app_page.py APP VERSION SIGNED.apk
Copies the file to the regular download and to the archive, and updates the button, size, checksum, "what is new" and
version list. Used by tools/sign-apps-on-mac.sh. Stops, with nothing written, if a page does not look as expected."""
import datetime, hashlib, html, pathlib, re, shutil, sys

NEWS = {   # one plain sentence or two: what a person notices
    "ganana": "Search works: the words you type stay when the keyboard opens. Every tab comes back where you left it, the first screen is built once, the tool comes before its explanation, and buttons are bigger. Also corrects calculator checks (0.4.5).",
    "battery": "Switches, theme buttons and filters in Settings are bigger and easier to tap.",
    "ask": "Offline only now also blocks website searches, key tests and downloads. Your AI key is stored encrypted, a new offline model never replaces a working one until it is checked, and clearing the chat also stops answers that are still coming.",
    "budbridge": "Brings the connection, live battery and case pop-up work of the 0.2.2 to 0.2.7 tests into the regular app. Not yet tested with real earbuds.",
    "ember": "Icon requests: you choose which apps to name, and nothing is chosen for you. The app keeps nothing in cloud backups.",
    "radio": "Stations that only have an http link play in the app. Only this website opens inside the app, other sites open in your browser. Fresh offline copies of the radio list and the Patro calendar.",
}
RADIO_BUILD = {"1.6.2": 19}
app, version, apk = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3])
data = apk.read_bytes(); sha = hashlib.sha256(data).hexdigest(); kib = f"{round(len(data) / 1024)} KiB"; size = kib if len(data) < 1024 * 1024 else f"{len(data) / 1e6:.1f} MB"
t = datetime.date.today(); date = f"{t.day} {t:%b %Y}"; news = html.escape(NEWS[app], quote=False); out = {}


def edit(path, *subs):
    s = out.get(path) or pathlib.Path(path).read_text(encoding="utf-8")
    for rx, new in subs:
        s, n = re.subn(rx, lambda m: new(m) if callable(new) else new, s, flags=re.S)
        if n != 1: sys.exit(f"{path}: expected one place for {rx[:70]!r}, found {n}")
    out[path] = s


if app == "radio":
    main, copy = "app/nepal-radio-patro.apk", f"app/versions/nepal-radio-patro-{version}.apk"
    block = f'''<article>
  <div class="vh"><h2>Version {version}</h2><span class="tag">Latest</span></div>
  <p class="meta">Build {RADIO_BUILD[version]} · {date} · {kib}</p>
  <ul>
''' + "".join(f"    <li>{x.strip().rstrip('.')}</li>\n" for x in news.split(". ")) + f'''  </ul>
  <a class="btn" href="/{copy}" download>Download {version}</a>
  <p class="sha">SHA-256: {sha}</p>
</article>
'''
    edit("app/versions/index.html", (r'(?<=</h2>)<span class="tag">Latest</span>', ""), (r"(?=<article>\s*<div class=\"vh\"><h2>Version 1\.6\.0</h2>)", block))
    edit("app/index.html", (r"<b>Radio Patro [\d.]+</b>[^<]*</span>", f"<b>Radio Patro {version}</b>More stations play in the app, and other websites open in your browser.</span>"))
    s = out["app/index.html"]; old, new = "upd-160", "upd-" + version.replace(".", "")
    if s.count(old) != 2: sys.exit("app/index.html: the update note is not as expected")
    out["app/index.html"] = s.replace(old, new)
elif app in ("battery", "budbridge"):
    name = {"battery": "battery-monitor", "budbridge": "budbridge"}[app]; main, copy, page = f"{app}/{name}.apk", f"{app}/versions/{name}-{version}.apk", f"{app}/index.html"
    row = f'<li><a href="/{copy}">{version} Beta APK</a> · {date} · {news}</li>\n        '
    edit(page, (r"Download APK · [\d.]+ Beta", f"Download APK · {version} Beta"), (r'(<p class="apk-meta">Android 8\+ · )[\d.]+ (?:KiB|MB)', lambda m: m[1] + size),
         (r'<p><strong>SHA-256 of the [\d.]+ APK</strong><samp class="sha">[0-9a-f]{64}</samp></p>', f'<p><strong>SHA-256 of the {version} APK</strong><samp class="sha">{sha}</samp></p>'))
    s = out[page]; i = s.index(f'<li><a href="/{app}/versions/{name}-'); out[page] = s[:i] + row + s[i:]
    if app == "battery": edit(page, (r"<strong>[\d.]+ is the current signed download\.</strong>", f"<strong>{version} is the current signed download.</strong>"))
    else: edit(page, (r"Updates [\d.]+ in place", "Updates the app you have"), (r"<p>0\.2\.1 has the 0\.2\.1 Preview.*?</p>", f"<p>{news}</p>"))
else:
    name, label = {"ganana": ("ganana", f"Ganana {version}"), "ask": ("nepal-ask", f"{version} Beta"), "ember": ("ember-icons", version)}[app]
    main, copy, page = f"{app}/{name}.apk", f"{app}/versions/{name}-{version}.apk", f"{app}/index.html"
    edit(page, (r"Download APK · [^<]*</a>", f"Download APK · {label}</a>"),
         (rf'<p class="meta">{name}-[\d.]+\.apk · [\d.]+ (?:KiB|MB)(.*?)<span class="sha">[0-9a-f]{{64}}</span>', lambda m: f'<p class="meta">{name}-{version}.apk · {size}{m[1]}<span class="sha">{sha}</span>'))
    s = out[page]; i = s.index(f'<tr><td><a href="/{app}/versions/{name}-')
    s = s[:i] + f'<tr><td><a href="/{copy}">{version}{" Beta" if app == "ask" else ""}</a></td><td>{date}</td><td>{news}</td></tr>\n    ' + s[i:]
    if app == "ganana":
        s = re.sub(r"<b>Download APK · Ganana [\d.]+</b>", f"<b>Download APK · Ganana {version}</b>", s)
        s = s.replace('  <h2 id="new-title">', f'  <p><b>New in {version}.</b> {news}</p>\n  <h2 id="new-title">', 1) if "<b>New in " not in s else re.sub(r"<p><b>New in [\d.]+\.</b>.*?</p>", f"<p><b>New in {version}.</b> {news}</p>", s, count=1, flags=re.S)
    if app == "ember": s = re.sub(r'(<div class="badges">.*?<span>)[\d.]+ (?:MB|KiB)(</span>)', lambda m: m[1] + size + m[2], s, count=1, flags=re.S)
    out[page] = s

line = {"ganana": ("/ganana/", "Ganana Calculator", "Search works, tabs keep your place"), "battery": ("/battery/", "Battery Monitor", "Smooth scrolling, easier settings"), "ask": ("/ask/", "Nepal Ask", "Encrypted key, stricter offline mode"),
        "budbridge": ("/budbridge/", "BudBridge", "Live battery and case pop-up"), "ember": ("/ember/", "Ember Icons", "You choose what an icon request names"), "radio": ("/app/versions/", "Radio &amp; Patro", "More stations play in the app")}[app]
home = pathlib.Path("index.html").read_text(encoding="utf-8"); li = f'<li><a href="{line[0]}">{line[1]} {version}</a> {line[2]}</li>'
new, n = re.subn(rf'<li><a href="{line[0]}">{re.escape(line[1])} [\d.]+</a>[^<]*</li>', li, home, count=1)
if not n: new, n = re.subn(r'(<ul class="updates">\n)(\s*)', lambda m: m[1] + m[2] + li + "\n" + m[2], home, count=1)
if n != 1: sys.exit("index.html: the list of app updates was not found")
out["index.html"] = new
shutil.copyfile(apk, main); shutil.copyfile(apk, copy)
for path, s in out.items(): pathlib.Path(path).write_text(s, encoding="utf-8")
print(f"   {main}: {version}, {size}")
