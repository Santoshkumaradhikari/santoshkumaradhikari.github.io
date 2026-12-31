#!/usr/bin/env python3
"""Make mentions of other chapters and lessons clickable, and keep old lesson addresses alive.

In each lesson, the first mention of another chapter ("Chapter 25") links to that chapter, and
the first mention of one of its lessons ("Lesson 59.7") links straight to that lesson. Only
words already in the text become links; no wording changes. The links carry class="xref", are
removed and rebuilt on every run, and are ignored by build.py when it decides whether a
chapter's text has changed. Links written by hand are never touched.

Old lesson addresses come from data/legacy-lesson-anchors.json. build.py runs this file after
build-chapter-links.py.   --check  reports what is out of date and changes nothing.
"""
import html, json, re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
from build import parse_chapters_yaml, strip_generated  # noqa: E402
from label_tables import label  # noqa: E402  (column names for phones; removed by strip_generated)
CH = ROOT / "investors-canon" / "chapters"
N = r"(?:0\.[123]|64[AB]|1[01]\d|[1-9]\d?)"
SEP = r"(?:, and |, | and | to | through | or |–|-)"
CHAP = rf"\bChapters? (?P<c>{N}(?:{SEP}{N})*)(?![\d.]\d|\w)"
LESS = rf"\bLessons? (?P<l>{N}\.\d+(?:{SEP}{N}\.\d+)*)(?!\w|\.\d)"
MENTION = re.compile(CHAP + "|" + LESS)
# "Companies Act, 2063, Chapter 4" or "Unified Directives (Chapters 2, 22" is a law, not this book
LAW = re.compile(r"(?:(?:Act|Rules|Regulations?|Directives?|Bylaws?),? ?(?:\d{4},? ?)?\(?)$")
SKIP = {"a", "h1", "h2", "h3", "h4", "h5", "h6", "script", "style", "svg", "nav", "button", "code", "pre", "summary", "label", "title"}

slugs = [c["slug"] for v in parse_chapters_yaml((ROOT / "chapters.yml").read_text(encoding="utf-8"))["volumes"] for p in v["parts"] for c in p["chapters"]]
num = {c["slug"]: str(c["num"]) for v in parse_chapters_yaml((ROOT / "chapters.yml").read_text(encoding="utf-8"))["volumes"] for p in v["parts"] for c in p["chapters"]}
by = {n: s for s, n in num.items()}
legacy = json.loads((ROOT / "investors-canon/data/legacy-lesson-anchors.json").read_text(encoding="utf-8"))["anchors"]


def lesson_ids(page):
    out = {}
    for i in re.findall(r'<h2 id="([^"]+)"', page):
        m = re.match(r"lesson-(\d+|64[ab])-(\d+)(?:-|$)", i) or re.match(r"(0-\d)-(\d+)(?:-|$)", i)
        if m:
            out[m[1].replace("-", ".").upper() + "." + m[2]] = i
    return out


def link_article(art, own, lessons, unknown):
    parts = re.split(r"(<!--.*?-->|<[^>]+>)", art, flags=re.S)
    depth, seen, before = [], set(), ""
    # chapters already linked by hand in each lesson
    hand, k = [set()], 0
    for t in parts[1::2]:
        if t.startswith("<h2"):
            hand.append(set())
        m = re.match(r'<a\b[^>]*href="(ch-[\w-]+\.html)(#[^"]*)?"', t)
        if m and m[1] in num:
            hand[-1].add(m[1] + (m[2] or ""))
    count = [0, 0]
    seen = set(hand[0])
    for i, t in enumerate(parts):
        if i % 2:
            m = re.match(r"<(/?)([a-zA-Z][\w]*)", t)
            if m:
                tag = m[2].lower()
                if tag == "h2" and not m[1]:
                    k += 1
                    seen = set(hand[k])
                if tag in SKIP:
                    if m[1]:
                        if tag in depth:
                            depth.remove(tag)
                    elif not t.endswith("/>"):
                        depth.append(tag)
            continue
        if depth or not t.strip():
            before = (before + t)[-60:]
            continue

        def one(m):
            if m["c"] and LAW.search(html.unescape(before + t[:m.start()])):
                return m[0]
            items = re.findall(N + (r"\.\d+" if m["l"] else ""), m["c"] or m["l"])
            href = {}
            for x in items:
                if m["l"]:
                    c, s = x.rsplit(".", 1)[0], by.get(x.rsplit(".", 1)[0])
                    if c == own:
                        continue
                    if not s or x not in lessons[s]:
                        unknown.append((own, m[0]))
                        continue
                    key = s + "#" + lessons[s][x]
                else:
                    s = by.get(x)
                    if x == own:
                        continue
                    if not s:
                        unknown.append((own, m[0]))
                        continue
                    key = s
                if key in seen:
                    continue
                seen.add(key)
                href[x] = key
                count[bool(m["l"])] += 1
            if not href:
                return m[0]
            if len(items) == 1:
                return f'<a class="xref" href="{href[items[0]]}">{m[0]}</a>'
            head = m[0][:m[0].index(" ") + 1]
            return head + re.sub(N + (r"\.\d+" if m["l"] else ""), lambda y: f'<a class="xref" href="{href.pop(y[0])}">{y[0]}</a>' if y[0] in href else y[0], m[0][len(head):])
        new = MENTION.sub(one, t)
        before = (before + t)[-60:]
        parts[i] = new
    return "".join(parts), count


pages = {s: strip_generated((CH / s).read_text(encoding="utf-8")) for s in slugs}
lessons = {s: lesson_ids(p) for s, p in pages.items()}
total, unknown, stale = [0, 0], [], []
for s in slugs:
    page = pages[s]
    m = re.search(r'(<article class="chapter">)(.*?)(</article>)', page, re.S)
    art, count = link_article(m[2], num[s], lessons, unknown)
    for old, new in legacy.get(s, {}).items():
        if f'id="{old}"' in page:
            sys.exit(f"STOP {s}: old address {old} is in use")
        if f'<h2 id="{new}"' not in art:
            sys.exit(f"STOP {s}: {old} should lead to {new}, which is not a lesson there any more. Update legacy-lesson-anchors.json")
        art = art.replace(f'<h2 id="{new}"', f'<span class="old-anchor" id="{old}"></span><h2 id="{new}"', 1)
    out = page[:m.start(2)] + art + page[m.end(2):]
    total = [a + b for a, b in zip(total, count)]
    out = label(out)
    if out != (CH / s).read_text(encoding="utf-8"):
        stale.append(s)
        if "--check" not in sys.argv:
            (CH / s).write_text(out, encoding="utf-8")
if unknown:
    print("STOP: the text names chapters or lessons that do not exist:", *sorted(set(unknown))[:20], sep="\n  ")
    sys.exit(1)
print(f"link-chapters: {total[0]} chapter links, {total[1]} lesson links, {sum(map(len, legacy.values()))} old lesson addresses kept")
if "--check" in sys.argv and stale:
    sys.exit(f"out of date: {len(stale)} chapters, for example {stale[:3]}")
