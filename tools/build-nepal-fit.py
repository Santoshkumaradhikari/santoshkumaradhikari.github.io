#!/usr/bin/env python3
"""Build "The Nepal Fit Check": for each chapter, every main concept, formula and rule, with a verdict on
whether it is the best version for NEPSE, and the Nepal evidence behind that verdict.

    python3 tools/build-nepal-fit.py

Source of truth: investors-canon/data/nepal-fit-review.csv
  chapter, tool, verdict, why, text_change, checked (the date that chapter was checked)
  verdict is one of: keep, changed, added, limits, unproven

Writes:
  1. a box in every chapter that has rows, just before "The Canon and the World" box (between
     <!-- nepal-fit:start --> and <!-- nepal-fit:end -->, rebuilt each run);
  2. investors-canon/nepal-fit-check.html, the whole list in one place.
The page shell is copied from first-purchase.html, as for The Canon and the World.
"""
import csv, html, re
from collections import Counter, OrderedDict
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
ROOT = REPO / "investors-canon"
CH = ROOT / "chapters"
DATA = ROOT / "data" / "nepal-fit-review.csv"
SRC = ROOT / "first-purchase.html"
OUT = ROOT / "nepal-fit-check.html"
PAGE = "/investors-canon/nepal-fit-check.html"
START, END = "<!-- nepal-fit:start -->", "<!-- nepal-fit:end -->"
CW = "<!-- canon-world:start -->"
CHECKED = "8 December 2026 (22 Mangsir 2083)"
DONE_UP_TO = "Chapter 53"

VERDICT = OrderedDict([
    ("keep", ("Keep", "Retained in the editorial review; evidence and limitations vary")),
    ("changed", ("Changed for Nepal", "Replaced in the chapter with a version that fits Nepal better")),
    ("added", ("Added for Nepal", "A new Nepal tool added to the chapter")),
    ("limits", ("Keep, with limits", "Right for Nepal, but read it with the limits stated")),
    ("unproven", ("Not proven yet", "A sensible idea not yet tested on Nepali data; use it as a guide only")),
])
VOLUMES = [("Volume 1: Foundations", 0, 23), ("Volume 2: Analysis", 24, 49),
           ("Volume 3: Execution", 50, 82), ("Volume 4: Mastery", 83, 118)]


def esc(s):
    return html.escape(s, quote=False)


def tag(v):
    return f'<span class="nf-tag nf-{v}">{VERDICT[v][0]}</span>'


def chap_no(stem):
    m = re.match(r"ch-(\d+)(?:-(\d+))?(a?)", stem)
    if stem.startswith("ch-0-"):
        return f"0.{int(m.group(2))}"
    return f"{int(m.group(1))}{m.group(3).upper()}"


def chap_num(stem):
    return int(re.match(r"ch-(\d+)", stem).group(1))


def load():
    rows = OrderedDict()
    with DATA.open(encoding="utf-8") as f:
        for r in csv.DictReader(f):
            if r["verdict"] not in VERDICT:
                raise SystemExit(f"STOP: bad verdict {r['verdict']!r} in {r['chapter']}")
            rows.setdefault(r["chapter"], []).append(r)
    return rows


def table(rows):
    body = "\n".join(f'      <tr><td>{esc(r["tool"])}</td><td>{tag(r["verdict"])}</td><td>{esc(r["why"])}</td></tr>' for r in rows)
    return (f'    <div style="overflow-x:auto;">\n    <table class="figures nf-table">\n'
            f'      <tr><th scope="col">Concept, formula or rule</th><th scope="col">Verdict</th>'
            f'<th scope="col">Why, for Nepal, and the evidence</th></tr>\n{body}\n    </table>\n    </div>')


def box(stem, rows):
    n = Counter(r["verdict"] for r in rows)
    ch = n["changed"] + n["added"]
    if ch == 1:
        lead = f"One of this chapter's {len(rows)} main tools was changed or added for Nepal; the rest were retained; evidence and limitations vary by row."
    elif ch > 1:
        lead = f"{ch} of this chapter's {len(rows)} main tools were changed or added for Nepal; the rest were retained; evidence and limitations vary by row."
    else:
        lead = f"All {len(rows)} of this chapter's main tools were retained in the editorial review; see evidence and limitations below."
    return (f'{START}\n  <section class="nf-box" id="nepal-fit-{stem}" aria-labelledby="nepal-fit-{stem}-h">\n'
            f'    <h3 id="nepal-fit-{stem}-h">Nepal Fit Check</h3>\n'
            f'    <p>How do the selected tools fit Nepal’s market and rules? These editorial classifications are not comparative performance tests. Checked on {rows[0]["checked"] or CHECKED}. {lead} '
            f'The whole book\'s list is on <a href="{PAGE}">The Nepal Fit Check</a>.</p>\n'
            f'{table(rows)}\n  </section>\n{END}')


def inject(stem, rows):
    p = CH / f"{stem}.html"
    t = p.read_text(encoding="utf-8")
    t = re.sub(r"[ \t]*" + re.escape(START) + r".*?" + re.escape(END) + r"\s*", "", t, flags=re.S)
    b = "  " + box(stem, rows) + "\n"
    for anchor in (CW, '<div class="recap">', '<div class="sources-note">'):
        if t.count(anchor) == 1:
            t = re.sub(r"[ \t]*" + re.escape(anchor), lambda m: b + "  " + anchor, t, count=1)
            break
    else:
        raise SystemExit(f"STOP: no single insertion point in {stem}")
    p.write_text(t, encoding="utf-8")
    title = re.search(r"<h1[^>]*>(.*?)</h1>", t, re.S).group(1)
    return re.sub(r"<[^>]+>", "", title).strip()


def page(rows, titles):
    allrows = [r for rs in rows.values() for r in rs]
    n = Counter(r["verdict"] for r in allrows)
    changed = [r for r in allrows if r["text_change"].strip()]
    vols = []
    for name, lo, hi in VOLUMES:
        stems = [s for s in rows if lo <= chap_num(s) <= hi]
        if not stems:
            vols.append(f'  <h2>{name}</h2>\n  <p>Coming next: this volume is being checked now.</p>')
            continue
        parts = [f'  <h2 id="{name.split(":")[0].lower().replace(" ", "-")}">{name}</h2>']
        for s in stems:
            parts.append(f'  <h3><a href="chapters/{s}.html#nepal-fit-{s}">Chapter {chap_no(s)} — {esc(titles[s])}</a></h3>\n{table(rows[s])}')
        vols.append("\n".join(parts))
    changes = "\n".join(f'    <li><a href="chapters/{r["chapter"]}.html#nepal-fit-{r["chapter"]}">Chapter {chap_no(r["chapter"])}</a>: '
                        f'{esc(r["text_change"])}</li>' for r in changed)
    legend = "\n".join(f'    <li>{tag(k)} {v[1]}.</li>' for k, v in VERDICT.items())
    article = f'''<article class="chapter first-purchase cw-page">
  <div class="chapter-kicker">Nepal Edition · Companion Page</div>
  <h1>The Nepal Fit Check</h1>
  <p class="fp-lead">How do selected concepts, formulas and rules fit Nepal’s market and data? Chapter by chapter, with the Nepali evidence. Last checked {CHECKED}; chapters up to {DONE_UP_TO} so far.</p>

  <p>A rule can be true in New York and wrong in Kathmandu. NEPSE is small, trades thinly, is full of banks and lenders, has almost no foreign money, caps each share's daily move, and rises and falls with the cash in Nepal's banks. So every tool in this book was asked one question: what fits Nepal’s available data, and under what conditions?</p>
  <p>Where a better Nepal version exists, the chapter's text was changed to use it. Where Nepali data showed that an obvious "fix" would have done worse, the original stays, and the test is shown. Think of a tailor fitting a coat bought abroad: some seams are taken in, some are left alone because they already fit, and the customer is shown the measurements either way.</p>

  <div class="callout"><span class="callout-label">How to read the verdicts</span>
  <ul style="margin:10px 0 0;padding-left:20px;">
{legend}
  </ul>
  <p style="margin:10px 0 0;">No label establishes comparative performance, regulatory approval or independent accreditation. A change made after looking at past data is labelled as such: it can show that a fix would have helped before, not that it will help again. Education, not investment advice.</p>
  </div>

  <h2>So far</h2>
  <p>{len(rows)} chapter pages checked, {len(allrows)} tools in all: {n["keep"]} retained in the editorial comparison, {n["changed"]} changed for Nepal, {n["added"]} added, {n["limits"]} kept with stated limits, and {n["unproven"]} not proven yet. The full list is also a spreadsheet: <a href="data/nepal-fit-review.csv">nepal-fit-review.csv</a>. See also <a href="canon-and-the-world.html">The Canon and the World</a> and the <a href="formula-register.html">Formula Register</a>.</p>

  <h2>What changed in the text</h2>
  <ul>
{changes}
  </ul>

{chr(10).join(vols)}

  <div class="chapter-nav">
    <a href="index.html">← Contents</a>
    <a href="canon-and-the-world.html">The Canon and the World →</a>
  </div>
</article>'''
    t = SRC.read_text(encoding="utf-8")
    title = "The Nepal Fit Check"
    desc = ("Every concept, formula and rule in The Investor's Canon checked for NEPSE: kept, changed or added for Nepal, "
            "with the Nepali evidence behind each verdict.")
    for old in ("Your First Share Purchase: An 8-Step Guide — The Investor's Canon",
                "Your First Share Purchase: An 8-Step Guide — The Investor&#x27;s Canon"):
        t = t.replace(old, title + (" — The Investor&#x27;s Canon" if "&#x27;" in old else " — The Investor's Canon"))
    old_title = re.search(r"<title>(.*?)</title>", t).group(1)
    t = t.replace(old_title, title + " — The Investor&#x27;s Canon")
    od = re.search(r'<meta name="description" content="([^"]*)"', t).group(1)
    t = t.replace(od, html.escape(desc, quote=True))
    t = t.replace("investors-canon/first-purchase.html", "investors-canon/nepal-fit-check.html")
    a = t.index('<article class="chapter'); b = t.index("</article>", a) + len("</article>")
    t = t[:a] + article + t[b:]
    OUT.write_text(t, encoding="utf-8")
    return len(allrows), n


def main():
    raise SystemExit("STOP: the chapters are now the source for these tables. Edit the table in the chapter, then run "
                     "tools/sync-summary-tables.py. This older builder would put withdrawn text back into the chapters.")
    rows = load()
    for s in rows:
        if not (CH / f"{s}.html").exists():
            raise SystemExit(f"STOP: no chapter {s}")
    titles = {s: inject(s, rs) for s, rs in rows.items()}
    total, n = page(rows, titles)
    print(f"nepal-fit: {len(rows)} chapters, {total} tools, {dict(n)}")


if __name__ == "__main__":
    main()
