#!/usr/bin/env python3
"""Start-of-chapter panel: "Read first", "Used later in" and "Also connected".

"Read first" is the author's list in investors-canon/data/chapter-reading-connections.json.
"Used later in" is that list read backwards. "Also connected" is worked out from references
in the text itself (links, "Chapter 25", "Lesson 59.7", "Chapters 19-23") that the other two
lists do not already show. Titles come from chapters.yml. build.py runs this file on every
build; it is safe to run at any time, because the panel is rewritten in place.
"""
import html, json, re, sys
from collections import Counter
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
from build import parse_chapters_yaml, strip_generated  # noqa: E402
CH = ROOT / "investors-canon" / "chapters"
LIMIT = 5   # also connected
SHOWN = 6   # read first, used later in: the rest go under "more"
PANEL = re.compile(r"<!-- chapter-links:start -->.*?<!-- chapter-links:end -->\n?", re.S)
OLD = re.compile(r"\s*<!-- reading-connections:start -->.*?<!-- reading-connections:end -->", re.S)


def flat(data):
    out = []
    for v in data["volumes"]:
        for p in v["parts"]:
            out += p["chapters"]
    return out


chapters = flat(parse_chapters_yaml((ROOT / "chapters.yml").read_text(encoding="utf-8")))
order = {c["slug"]: i for i, c in enumerate(chapters)}
bynum = {str(c["num"]).upper(): c["slug"] for c in chapters}
title = {c["slug"]: c["title"] for c in chapters}
num = {c["slug"]: str(c["num"]) for c in chapters}
NUM = r"0\.[123]|64[AB]|1[01]\d|[1-9]\d?"


def refs(slug):
    s = (CH / slug).read_text(encoding="utf-8")
    m = re.search(r'<article class="chapter">(.*?)</article>', s, re.S)
    b = strip_generated(OLD.sub("", PANEL.sub("", m.group(1))))
    b = re.sub(r'<nav class="chapter-toc".*?</nav>|<div class="chapter-nav">.*?</div>|<(script|style|svg)\b.*?</\1>', " ", b, flags=re.S)
    c = Counter()
    for t in re.findall(r'href="[^"]*?(ch-[\w-]+\.html)', b):
        if t in order:
            c[t] += 2
    x = html.unescape(re.sub(r"<[^>]+>", " ", b))
    x = re.sub(r"\s+", " ", x)
    for m in re.finditer(r"\bChapters? ((?:%s)(?:(?:, | and |, and | to |–|-)(?:%s))*)(?![\d.]\d|\w)(?! of (?:the|its|that) )" % (NUM, NUM), x):
        t = m.group(1)
        for a, z in re.findall(r"\b(\d+)(?:–|-| to )(\d+)", t):
            if 0 < int(z) - int(a) <= 6:
                for n in range(int(a) + 1, int(z)):
                    if str(n) in bynum: c[bynum[str(n)]] += 1
        for n in re.findall(NUM, t):
            if n in bynum: c[bynum[n]] += 1
    for n in re.findall(r"\bLesson (0\.[123]|64[AB]|\d+)\.\d+", x):
        if n in bynum: c[bynum[n]] += 1
    c.pop(slug, None)
    return c


R = {c["slug"]: refs(c["slug"]) for c in chapters}


data = json.loads((ROOT / "investors-canon" / "data" / "chapter-reading-connections.json").read_text(encoding="utf-8"))
first, gives = data["read_first"], data["gives"]
if set(first) != set(order):
    sys.exit("STOP: chapter-reading-connections.json does not list exactly the chapters in chapters.yml")
for s, ks in first.items():
    for k in ks:
        if k not in order or order[k] >= order[s]:
            sys.exit(f"STOP {s}: 'read first' names {k}, which is not an earlier chapter")
later = {s: sorted((t for t, ks in first.items() if s in ks), key=order.get) for s in order}


missing = {k for ks in first.values() for k in ks} - set(gives)
if missing:
    sys.exit(f"STOP: chapter-reading-connections.json has no 'gives' line for {sorted(missing)[:5]}")


def items(slugs, why=False):
    return "".join(f'<li><a href="{t}">Chapter {num[t]} — {html.escape(title[t], quote=False)}</a>'
                   + (f"<small>{html.escape(gives[t][:1].upper() + gives[t][1:], quote=False)}.</small>" if why else "") + "</li>" for t in sorted(slugs, key=order.get))


def folded(slugs, why=False):
    rest = slugs[SHOWN:]
    return f"<details><summary>{len(rest)} more</summary><ul>{items(rest, why)}</ul></details>" if rest else ""


for c in chapters:
    s = c["slug"]
    linked = Counter(R[s])
    for t, rr in R.items():
        if t != s and rr[s]:
            linked[t] += rr[s]
    also = [t for t in sorted(linked, key=lambda t: (-linked[t], order[t])) if t not in first[s] and t not in later[s]][:LIMIT]
    need = sorted(first[s], key=order.get)
    left = items(need[:SHOWN], True) or "<li>Start here. No earlier chapter is needed.</li>"
    right = items(later[s][:SHOWN]) or "<li>No later chapter needs this one first.</li>"
    extra = f'<div class="chapter-links-also"><p class="chapter-links-t">Also connected</p><ul>{items(also)}</ul></div>\n' if also else ""
    panel = ('<!-- chapter-links:start -->\n<nav class="chapter-links" aria-label="Connected chapters">\n'
             f'<div><p class="chapter-links-t">Read first</p><ul>{left}</ul>{folded(need, True)}</div>\n'
             f'<div><p class="chapter-links-t">Used later in</p><ul>{right}</ul>{folded(later[s])}</div>\n{extra}</nav>\n<!-- chapter-links:end -->\n')
    p = CH / s
    old = p.read_text(encoding="utf-8")
    x = PANEL.sub("", OLD.sub("", old))
    m = re.search(r'<nav class="chapter-toc".*?</nav>\n?', x, re.S)
    if not m: sys.exit(f"STOP {s}: no chapter contents box")
    new = x[:m.end()] + ("" if m.group(0).endswith("\n") else "\n") + panel + x[m.end():]
    if new != old:
        p.write_text(new, encoding="utf-8")
print(f"chapter-links: {len(chapters)} panels; {sum(map(len, first.values()))} read-first links")
