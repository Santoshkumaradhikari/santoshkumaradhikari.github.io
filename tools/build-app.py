#!/usr/bin/env python3
"""Build the reading app's data (investors-canon/app/) from the published pages.

The app holds no copy of the book. It reads the same chapter pages as the website, so this
script only writes four generated files and stamps the service worker:

  app/book.json     volumes, parts, chapters, lessons, tools, and a fingerprint per file to save offline
  app/find.json     the word index behind the app's offline search
  app/content.css   css/style.css, with its dark colours switched by the app instead of the device
  app/charts.js     js/canon-charts.js
  sw.js             SHELL_VERSION line only

build.py runs it last. Running it twice changes nothing.
"""
from __future__ import annotations

import hashlib
import html
import importlib.util
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CANON = ROOT / "investors-canon"
APP = CANON / "app"

_spec = importlib.util.spec_from_file_location("canon_build", ROOT / "build.py")
_build = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_build)

# id, page, name in the app, one line, group
TOOLS = [
    ("score", "canon-score-engine.html", "Canon Score calculator", "Enter a company’s figures and see its score out of 100.", "Use"),
    ("checklist", "first-purchase-checklist.html", "Buying checklist", "Tick through every check before you buy a share.", "Use"),
    ("first-purchase", "first-purchase.html", "Your first purchase", "An 8-step guide for a first share.", "Use"),
    ("example", "first-purchase-real-example.html", "A worked example", "Two NEPSE companies taken through the checklist.", "Use"),
    ("glossary", "glossary.html", "Glossary", "Every term in plain English, most with the Nepali word.", "Look up"),
    ("formulas", "formula-register.html", "Formula register", "The main formulas, their sources and how they were checked.", "Look up"),
    ("framework", "framework.html", "The framework", "The whole system in four pictures.", "Look up"),
    ("study-guide", "study-guide.html", "Study guide", "What to read first, and in what order.", "Look up"),
    ("proven", "what-is-proven.html", "What is proven", "Which parts are proven, accepted or only judgement.", "Check the book"),
    ("tests", "how-the-canon-is-tested.html", "How it is tested", "Every test, including the ones that failed.", "Check the book"),
    ("nepal-fit", "nepal-fit-check.html", "Nepal fit check", "Whether each method suits NEPSE.", "Check the book"),
    ("world", "canon-and-the-world.html", "The Canon and the world", "Each method beside international practice.", "Check the book"),
]
# files used by those pages that no <link> or <script> tag names relative to the page
ROOT_ASSETS = ["site-navigation.css", "site-navigation.js"]
# saved as well when a browser keeps the book: the website's own contents pages and what they load.
# Kept apart from "files" because Android app 1.0.0 can only keep the files it was built with.
WEB_ONLY = ["index.html", "explore.html", "css/home.css", "js/canon-charts.js", "js/offline.js", "research-lab.html",
            "data/real-example-ebl.json", "data/real-example-chcl.json"]
SKIP_ASSETS = {"analytics.js"}
# the newest Android app on the website (canon-android/); older copies offer the update
ANDROID = 1
SHELL = ["index.html", "base.css", "app.css", "app.js", "content.css", "charts.js", "manifest.webmanifest"]

STOP = set("a an and are as at be been but by can do does for from had has have how if in into is it its may more most "
           "no not of on one only or other our so such than that the their them then there these they this those to too "
           "was we were what when which who will with would you your".split())
WORD = re.compile(r"[a-z]+|\d+(?:\.\d+)?|[\u0900-\u097f]+")
DARK = "@media (prefers-color-scheme: dark)"


def text(fragment: str) -> str:
    fragment = re.sub(r"<(script|style)\b.*?</\1>", " ", fragment, flags=re.S)
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", fragment))).strip()


def words(s: str):
    s = s.lower().replace("’", "").replace("'", "")
    return [w for w in WORD.findall(s) if w not in STOP and (len(w) > 1 or w.isdigit())]


def digest(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()[:10]


def put(p: Path, s: str) -> bool:
    if p.exists() and p.read_text(encoding="utf-8") == s:
        return False
    p.write_text(s, encoding="utf-8")
    return True


def b36(n: int) -> str:
    out = ""
    while True:
        n, r = divmod(n, 36)
        out = "0123456789abcdefghijklmnopqrstuvwxyz"[r] + out
        if not n:
            return out


def sentence_case(s: str) -> str:
    """Part titles are stored in capitals; the app shows them in sentence case."""
    keep = {"NEPSE", "NRB", "NEPAL", "IPO", "IPOS", "SEBON", "ESG", "PART", "DCF", "I", "II", "SIP", "AI"}
    out = []
    for i, w in enumerate(s.split()):
        core = re.sub(r"[^A-Z]", "", w)
        if core in ("NEPAL", "NEPALI", "CANON"):
            out.append(w.capitalize())
        elif core == "PART" and i:
            out.append("Part")
        elif core == "IPOS":
            out.append(w[:-1] + "s")
        elif core in keep:
            out.append(w)
        else:
            out.append(w.lower())
    s = " ".join(out)
    return re.sub(r"[a-z]", lambda m: m[0].upper(), s, count=1) if s[:1].islower() else s


def switch_dark(css: str) -> str:
    """Turn '@media (prefers-color-scheme: dark){sel{}}' into 'html[data-dark] sel{}'."""
    css = re.sub(r"/\*.*?\*/", "", css, flags=re.S)
    out, i = [], 0
    while True:
        j = css.find(DARK, i)
        if j < 0:
            out.append(css[i:])
            break
        out.append(css[i:j])
        k = css.index("{", j) + 1
        depth, start = 1, k
        while depth:
            depth += {"{": 1, "}": -1}.get(css[k], 0)
            k += 1
        body = css[start:k - 1]

        def scope(m):
            sels = []
            for sel in m[1].split(","):
                sel = sel.strip()
                if sel.startswith(":root"):
                    sels.append("html[data-dark]" + sel[5:])
                elif sel.startswith("html"):
                    sels.append("html[data-dark]" + sel[4:])
                else:
                    sels.append("html[data-dark] " + sel)
            return ",".join(sels) + "{" + m[2] + "}"

        if re.search(r"@|:is\(|:where\(|:not\([^)]*,", body):
            raise SystemExit("build-app: a dark-mode rule in style.css is too complex to convert")
        out.append(re.sub(r"\s*([^{}]+?)\s*\{([^{}]*)\}", scope, body))
        i = k
    if "prefers-color-scheme" in "".join(out):
        raise SystemExit("build-app: style.css has a colour-scheme rule this script does not know")
    return re.sub(r"\n\s*\n+", "\n", "".join(out)).strip() + "\n"


def main():
    data = _build.parse_chapters_yaml((ROOT / "chapters.yml").read_text(encoding="utf-8"))
    volumes, chapters, docs, posting, files = [], [], [], defaultdict(list), []

    def index(title: str, body: str, chapter_title: str = ""):
        n = len(docs) - 1
        count = Counter(words(body))
        strong = set(words(title))
        for w in set(count) | strong | set(words(chapter_title)):
            c = count[w]
            level = 0 if c < 2 else 1 if c < 5 else 2 if c < 12 else 3
            posting[w].append((n, level + (4 if w in strong else 0)))

    for v in data["volumes"]:
        parts = []
        for p in v["parts"]:
            first = len(chapters)
            for c in p["chapters"]:
                page = (CANON / "chapters" / c["slug"]).read_text(encoding="utf-8")
                article = re.search(r'<article class="chapter">(.*?)</article>', page, re.S)[1]
                heads = list(re.finditer(r'<h2[^>]*\bid="([^"]+)"[^>]*>(.*?)</h2>', article, re.S))
                if not heads:
                    raise SystemExit(f"build-app: no lessons found in {c['slug']}")
                n = len(chapters)
                lessons = [[h[1], text(h[2])] for h in heads]
                chapters.append({"s": c["slug"][:-5], "n": str(c["num"]), "t": c["title"],
                                 "m": c["minutes"], "l": lessons})
                intro = re.sub(r"<nav\b.*?</nav>", " ", article[:heads[0].start()], flags=re.S)
                docs.append([n, -1])
                index(c["title"], text(intro))
                for i, h in enumerate(heads):
                    end = heads[i + 1].start() if i + 1 < len(heads) else len(article)
                    docs.append([n, i])
                    index(lessons[i][1], text(article[h.end():end]), c["title"])
            parts.append({"r": p["roman"], "t": sentence_case(p["title"]), "c": [first, len(chapters)]})
        volumes.append({"t": sentence_case(v["label"].split(":", 1)[-1].strip()), "p": parts})

    # glossary terms sit in the same index, after the lessons
    gloss, page = [], (CANON / "glossary.html").read_text(encoding="utf-8")
    for m in re.finditer(r'<article class="gl-term[^"]*" id="([^"]+)"(.*?)</article>', page, re.S):
        name = text(re.search(r"<h3>(.*?)</h3>", m[2], re.S)[1])
        np = re.search(r'data-np="([^"]*)"', m[2])
        full = re.search(r'data-full="([^"]*)"', m[2])
        meaning = text(re.search(r'<p class="gl-def"[^>]*>(.*?)</p>', m[2], re.S)[1])
        np, full = (html.unescape(x[1]) if x else "" for x in (np, full))
        gloss.append([m[1], name, np, meaning])
        docs.append([-1, len(gloss) - 1])
        index(" ".join((name, full, np)), meaning)

    # everything "Save for offline" keeps on the device
    wanted = [CANON / "chapters" / (c["s"] + ".html") for c in chapters]
    assets = [ROOT / a for a in ROOT_ASSETS]
    for _, name, *_ in TOOLS:
        p = CANON / name
        wanted.append(p)
        for tag in re.findall(r"<(?:link|script)\b[^>]*>", p.read_text(encoding="utf-8")):
            u = re.search(r'\b(?:href|src)="([^"?#]+\.(?:css|js))(?:\?[^"]*)?"', tag)
            if not u or "//" in u[1]:
                continue
            q = (ROOT / u[1].lstrip("/")) if u[1].startswith("/") else (p.parent / u[1]).resolve()
            if q.name not in SKIP_ASSETS and q not in assets:
                assets.append(q)
    for p in wanted + assets:
        files.append(["/" + p.relative_to(ROOT).as_posix(), digest(p), p.stat().st_size])

    web = [["/" + p.relative_to(ROOT).as_posix(), digest(p), p.stat().st_size] for p in (CANON / w for w in WEB_ONLY)]

    dates = re.findall(r'"content_date": "([\d-]+)"', (ROOT / ".canon-cache.json").read_text(encoding="utf-8"))
    book = {"version": hashlib.sha256(json.dumps(files).encode()).hexdigest()[:10],
            "updated": max(dates) if dates else "", "android": ANDROID, "volumes": volumes, "chapters": chapters,
            "tools": [{"id": i, "u": u, "t": t, "d": d, "g": g} for i, u, t, d, g in TOOLS], "files": files, "web": web}
    packed = {}
    for w in sorted(posting):
        prev, out = 0, []
        for n, level in posting[w]:
            out.append(b36((n - prev) * 8 + level))
            prev = n
        packed[w] = " ".join(out)
    find = {"version": book["version"], "docs": docs, "gloss": gloss, "words": packed}

    dump = lambda o: json.dumps(o, ensure_ascii=False, separators=(",", ":")) + "\n"
    put(APP / "book.json", dump(book))
    put(APP / "find.json", dump(find))
    put(APP / "content.css", "/* Made by tools/build-app.py from css/style.css. Edit that file, not this one. */\n"
        + switch_dark((CANON / "css/style.css").read_text(encoding="utf-8")))
    put(APP / "charts.js", (CANON / "js/canon-charts.js").read_text(encoding="utf-8"))

    # any change to the app's own files makes a new service worker, which is how phones learn of it
    shell = sorted(APP / f for f in SHELL) + sorted((APP / "fonts").glob("*.woff2")) + sorted((APP / "icons").glob("*.png"))
    stamp = hashlib.sha256("".join(digest(p) for p in shell).encode()).hexdigest()[:10]
    listing = json.dumps([p.relative_to(APP).as_posix() for p in shell if p.name != "index.html"])
    sw = CANON / "sw.js"
    s = sw.read_text(encoding="utf-8")
    s = re.sub(r'^const SHELL_VERSION = .*$', f'const SHELL_VERSION = "{stamp}";', s, count=1, flags=re.M)
    s = re.sub(r'^const SHELL_FILES = .*$', lambda _: f"const SHELL_FILES = {listing};", s, count=1, flags=re.M)
    put(sw, s)
    print(f"  ✓ app: {len(chapters)} chapters, {sum(len(c['l']) for c in chapters)} lessons, {len(gloss)} terms, "
          f"{len(files)} files to save ({sum(f[2] for f in files) / 1e6:.1f} MB)")


if __name__ == "__main__":
    main()
