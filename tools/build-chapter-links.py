#!/usr/bin/env python3
"""Start-of-chapter panel: "Builds on" and "Used later in".

Built only from references that already exist in the chapter text (links, "Chapter 25",
"Lesson 59.7", "Chapters 19-23"). Nothing is invented: if a chapter names no earlier
chapter, the panel says so. Safe to run any time; the panel is rewritten in place.
"""
import html, re, sys
from collections import Counter
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
from build import parse_chapters_yaml, iter_chapters  # noqa: E402
CH = ROOT / "investors-canon" / "chapters"
LIMIT = 5
PANEL = re.compile(r"<!-- chapter-links:start -->.*?<!-- chapter-links:end -->\n?", re.S)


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
NUM = r"0\.[123]|64A|1[01]\d|[1-9]\d?"


def refs(slug):
    s = (CH / slug).read_text(encoding="utf-8")
    m = re.search(r'<article class="chapter">(.*?)</article>', s, re.S)
    b = PANEL.sub("", m.group(1))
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
    for n in re.findall(r"\bLesson (0\.[123]|64A|\d+)\.\d+", x):
        if n in bynum: c[bynum[n]] += 1
    c.pop(slug, None)
    return c


R = {c["slug"]: refs(c["slug"]) for c in chapters}


def items(pairs):
    top = sorted(sorted(pairs, key=lambda p: (-p[1], order[p[0]]))[:LIMIT], key=lambda p: order[p[0]])
    return "".join(f'<li><a href="{t}">Chapter {num[t]} — {html.escape(title[t], quote=False)}</a></li>' for t, _ in top)


empty = [0, 0]
for c in chapters:
    s = c["slug"]
    before = [(t, n) for t, n in R[s].items() if order[t] < order[s]]
    after = Counter({t: n for t, n in R[s].items() if order[t] > order[s]})
    for t, rr in R.items():
        if order[t] > order[s] and rr[s]:
            after[t] += rr[s]
    left = items(before) or "<li>No earlier chapter is needed.</li>" if before or order[s] < 3 else "<li>This chapter names no earlier chapter. Read it in book order.</li>"
    right = items(after.items()) or "<li>No later chapter refers to this one.</li>"
    empty[0] += not before; empty[1] += not after
    panel = ('<!-- chapter-links:start -->\n<nav class="chapter-links" aria-label="Connected chapters">\n'
             f'<div><p class="chapter-links-t">Builds on</p><ul>{left}</ul></div>\n'
             f'<div><p class="chapter-links-t">Used later in</p><ul>{right}</ul></div>\n</nav>\n<!-- chapter-links:end -->\n')
    p = CH / s
    x = PANEL.sub("", p.read_text(encoding="utf-8"))
    m = re.search(r'<nav class="chapter-toc".*?</nav>\n?', x, re.S)
    if not m: sys.exit(f"STOP {s}: no chapter contents box")
    p.write_text(x[:m.end()] + ("" if m.group(0).endswith("\n") else "\n") + panel + x[m.end():], encoding="utf-8")
print(f"chapter-links: {len(chapters)} panels; {empty[0]} name no earlier chapter, {empty[1]} have no later use")
if "--show" in sys.argv:
    for c in chapters:
        s = c["slug"]; print(num[s], "<-", {num[t]: n for t, n in R[s].most_common(9)})
