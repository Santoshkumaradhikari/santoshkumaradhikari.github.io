#!/usr/bin/env python3
"""Ask every outside web address in the book whether it still answers. Needs the internet; run it on your own computer.

    python3 tools/check-links.py            writes link-check.csv in the current folder

"ok" means a page came back, not that it still says what the book says. Many sites refuse programs (403, 429): open those by hand.
"""
import csv, html, re, ssl, sys, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.parse import quote, urlsplit

CANON = Path(__file__).resolve().parent.parent / "investors-canon"
SKIP = ("fonts.googleapis.com", "fonts.gstatic.com", "gc.zgo.at", "santoshcanon.goatcounter.com", "schema.org", "santoshkumaradhikari.com.np")


def collect():
    found = {}
    for p in sorted([*CANON.glob("*.html"), *(CANON / "chapters").glob("*.html")]):
        if p.name == "book.html": continue
        for u in re.findall(r'<a\b[^>]*?href="(https?://[^"]+)"', p.read_text(encoding="utf-8")):
            u = html.unescape(u).split("#")[0]
            if urlsplit(u).hostname not in SKIP: found.setdefault(u, set()).add(p.stem)
    return found


def ask(u):
    req = urllib.request.Request(quote(u, safe=":/?&=%#+,;@!$'()*~[]"), headers={"User-Agent": "Mozilla/5.0 (link check for santoshkumaradhikari.com.np)"})
    for turn in (1, 2):
        try:
            with urllib.request.urlopen(req, timeout=25) as r: return "ok", r.status, r.geturl() if r.geturl().rstrip("/") != u.rstrip("/") else ""
        except urllib.error.HTTPError as e:
            if e.code in (401, 403, 405, 406, 429, 503): return "refuses programs: open by hand", e.code, ""
            return "broken", e.code, ""
        except (ssl.SSLError, urllib.error.URLError, OSError, ValueError) as e:
            if turn == 2: return "no answer: open by hand", type(e).__name__, str(e)[:120]
            time.sleep(3)


if __name__ == "__main__":
    links = collect(); print(len(links), "outside addresses")
    if "--count" in sys.argv: sys.exit()
    with ThreadPoolExecutor(6) as pool: got = list(pool.map(ask, links))
    rows = sorted(zip(got, links.items()), key=lambda r: r[0][0] == "ok")
    with open("link-check.csv", "w", encoding="utf-8", newline="") as fh:
        w = csv.writer(fh); w.writerow(["result", "code", "moved_to_or_error", "address", "pages"])
        for (a, b, c), (u, pages) in rows: w.writerow([a, b, c, u, "; ".join(sorted(pages))])
    for k in sorted({g[0] for g in got}): print(f"{sum(g[0] == k for g in got):5}  {k}")
    print("Written: link-check.csv")
