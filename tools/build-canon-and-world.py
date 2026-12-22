#!/usr/bin/env python3
"""Build "The Canon and the World": each chapter's main methods set beside the
best-known international method, with a verdict on which to use in Nepal.

    python3 tools/build-canon-and-world.py

Source of truth: investors-canon/data/canon-and-the-world.csv
  chapter, canon_method, international_counterpart, verdict, why, text_change
  verdict is one of: canon, world, both, same

What it writes:
  1. a box near the end of every chapter that has rows (between
     <!-- canon-world:start --> and <!-- canon-world:end -->, rebuilt each run);
  2. investors-canon/canon-and-the-world.html, the whole list in one place.
The page shell (header, footer, scripts) is copied from first-purchase.html.
"""
import csv, html, re
from collections import Counter, OrderedDict
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
ROOT = REPO / "investors-canon"
CH = ROOT / "chapters"
DATA = ROOT / "data" / "canon-and-the-world.csv"
SRC = ROOT / "first-purchase.html"
OUT = ROOT / "canon-and-the-world.html"
PAGE = "/investors-canon/canon-and-the-world.html"
START, END = "<!-- canon-world:start -->", "<!-- canon-world:end -->"
CHECKED = "6 December 2026 (20 Mangsir 2083)"

VERDICT = {
    "canon": ("Canon's way", "Use the Canon's way in Nepal"),
    "world": ("World's way", "Use the international way; the chapter text now does"),
    "both": ("Use both", "Use both together"),
    "same": ("Same method", "The Canon already uses the international method"),
}
VOLUMES = [("Volume 1: Foundations", 0, 23), ("Volume 2: Analysis", 24, 49),
           ("Volume 3: Execution", 50, 82), ("Volume 4: Mastery", 83, 118)]


def esc(s):
    return html.escape(s, quote=False)


def tag(v):
    return f'<span class="cw-tag cw-{v}">{VERDICT[v][0]}</span>'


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


def box(stem, rows):
    body = "\n".join(
        f'      <tr><td>{esc(r["canon_method"])}</td><td>{esc(r["international_counterpart"])}</td>'
        f'<td>{tag(r["verdict"])} {esc(r["why"])}</td></tr>' for r in rows)
    return (f'{START}\n  <section class="cw-box" id="canon-world-{stem}" aria-labelledby="canon-world-{stem}-h">\n'
            f'    <h3 id="canon-world-{stem}-h">The Canon and the World</h3>\n'
            f'    <p>How this chapter\'s main methods compare with the best-known international ones, and which to use in Nepal. '
            f'The whole book\'s list is on <a href="{PAGE}">The Canon and the World</a>.</p>\n'
            f'    <div style="overflow-x:auto;">\n    <table class="figures cw-table">\n'
            f'      <tr><th scope="col">This chapter\'s method</th><th scope="col">Best-known international method</th>'
            f'<th scope="col">Which to use in Nepal, and why</th></tr>\n{body}\n    </table>\n    </div>\n  </section>\n{END}')


def inject(stem, rows):
    p = CH / f"{stem}.html"
    t = p.read_text(encoding="utf-8")
    t = re.sub(r"[ \t]*" + re.escape(START) + r".*?" + re.escape(END) + r"\s*", "", t, flags=re.S)
    b = "  " + box(stem, rows) + "\n\n  "
    for anchor in ('<div class="recap">', '<div class="sources-note">', '<div class="chapter-nav">'):
        if t.count(anchor) == 1:
            t = re.sub(r"[ \t]*" + re.escape(anchor), lambda m: b + anchor, t, count=1)
            break
    else:
        raise SystemExit(f"STOP: no single insertion point in {stem}")
    p.write_text(t, encoding="utf-8")
    title = re.search(r"<h1[^>]*>(.*?)</h1>", t, re.S).group(1)
    return re.sub(r"<[^>]+>", "", title).strip()


def page(rows, titles):
    allrows = [r for rs in rows.values() for r in rs]
    n = Counter(r["verdict"] for r in allrows)
    changed = []
    seen_changes = set()
    for row in allrows:
        note = row["text_change"].strip()
        key = (row["chapter"], note)
        if note and key not in seen_changes:
            changed.append(row)
            seen_changes.add(key)
    vols = []
    for name, lo, hi in VOLUMES:
        stems = [s for s in rows if lo <= chap_num(s) <= hi]
        if not stems:
            vols.append(f'  <h2>{name}</h2>\n  <p>Coming next: this volume is being compared now.</p>')
            continue
        parts = [f'  <h2 id="{name.split(":")[0].lower().replace(" ", "-")}">{name}</h2>']
        for s in stems:
            body = "\n".join(
                f'<tr><td>{esc(r["canon_method"])}</td><td>{esc(r["international_counterpart"])}</td>'
                f'<td>{tag(r["verdict"])} {esc(r["why"])}</td></tr>' for r in rows[s])
            parts.append(
                f'  <h3><a href="chapters/{s}.html#canon-world-{s}">Chapter {chap_no(s)} — {esc(titles[s])}</a></h3>\n'
                f'  <div style="overflow-x:auto;">\n  <table class="figures cw-table">\n'
                f'  <tr><th scope="col">The Canon\'s method</th><th scope="col">Best-known international method</th>'
                f'<th scope="col">Which to use in Nepal, and why</th></tr>\n{body}\n  </table>\n  </div>')
        vols.append("\n".join(parts))
    changes = "\n".join(
        f'    <li><a href="chapters/{r["chapter"]}.html">Chapter {chap_no(r["chapter"])}</a>: {esc(r["text_change"])}</li>'
        for r in changed)
    legend = "\n".join(f'    <li>{tag(k)} {v[1]}.</li>' for k, v in VERDICT.items())
    done = len(rows)
    article = f'''<article class="chapter first-purchase cw-page">
  <div class="chapter-kicker">Nepal Edition · Companion Page</div>
  <h1>The Canon and the World</h1>
  <p class="fp-lead">Each chapter's main methods beside the best-known international method for the same job, and which one to use in Nepal. Last checked {CHECKED}.</p>

  <p>Almost nothing in this book was invented from nothing. Most of its methods are international ideas — from central banking, accounting, finance research and market regulation — adapted to Nepal. A few are the Canon's own. This page puts each chapter's main methods side by side with the best-known international method for the same job, names the source, and says which one a Nepali investor should use, and why.</p>
  <p>Think of it like a recipe book that tells you where each dish came from. Dal bhat cooked in Kathmandu is not the same as dal cooked in Delhi, and the local version may suit local kitchens better. But it helps to know the original, so you can tell when the local cook has improved it and when a step was simply skipped.</p>

  <div class="callout"><span class="callout-label">How to read the verdicts</span>
  <ul style="margin:10px 0 0;padding-left:20px;">
{legend}
  </ul>
  <p style="margin:10px 0 0;">"Best" means best for an individual investor in Nepal today, with the data Nepal actually publishes. A method can be the stronger one in theory and still lose here because it needs data that does not exist yet. Where the international method was clearly better, the chapter's teaching has been changed to use it. The Canon Score's rules (Chapter 64) are not changed by this page; any change to them goes through the rubric process in Chapter 80.</p>
  </div>

  <h2>So far</h2>
  <p>{done} of 122 chapter pages compared, {len(allrows)} methods in all: {n["world"]} where the international way is better (and the text now uses it), {n["both"]} where the two work best together, {n["canon"]} where the Canon's way suits Nepal better, and {n["same"]} where the Canon already uses the international method. The full list is also a spreadsheet: <a href="data/canon-and-the-world.csv">canon-and-the-world.csv</a>. For the arithmetic behind each formula, and how it fits Nepal's rules, see the companion <a href="formula-register.html">Formula Register</a>.</p>

  <h2>Where the text changed</h2>
  <ul>
{changes}
  </ul>

{chr(10).join(vols)}

  <div class="callout"><span class="callout-label">A note on sources</span>
  <p style="margin:8px 0 0;">Each international method is named by its author and year so you can look it up. The names show where an idea comes from; they are not a claim that the Canon copied any text. Education, not investment advice: the author is not a licensed investment adviser.</p>
  </div>

  <div class="chapter-nav">
    <a href="index.html">← Contents</a>
    <a href="how-the-canon-is-tested.html">How the Canon is tested →</a>
  </div>
</article>'''
    t = SRC.read_text(encoding="utf-8")
    title = "The Canon and the World"
    desc = ("Every main method in The Investor's Canon set beside the best-known international method for the same job, "
            "with a plain verdict on which a Nepali investor should use, and why.")
    old_title = re.search(r"<title>(.*?)</title>", t).group(1)
    t = t.replace(old_title, title + " — The Investor&#x27;s Canon")
    t = t.replace("Your First Share Purchase: An 8-Step Guide — The Investor's Canon", title + " — The Investor's Canon")
    t = t.replace("Your First Share Purchase: An 8-Step Guide — The Investor&#x27;s Canon", title + " — The Investor&#x27;s Canon")
    od = re.search(r'<meta name="description" content="([^"]*)"', t).group(1)
    t = t.replace(od, html.escape(desc, quote=True))
    t = t.replace("investors-canon/first-purchase.html", "investors-canon/canon-and-the-world.html")
    a = t.index('<article class="chapter'); b = t.index("</article>", a) + len("</article>")
    t = t[:a] + article + t[b:]
    OUT.write_text(t, encoding="utf-8")
    return done, len(allrows), n


def main():
    raise SystemExit("STOP: the chapters are now the source for these tables. Edit the table in the chapter, then run "
                     "tools/sync-summary-tables.py. This older builder would put withdrawn text back into the chapters.")
    rows = load()
    for s in rows:
        if not (CH / f"{s}.html").exists():
            raise SystemExit(f"STOP: no chapter {s}")
    titles = {s: inject(s, rs) for s, rs in rows.items()}
    done, total, n = page(rows, titles)
    print(f"canon-and-the-world: {done} chapters, {total} methods, {dict(n)}")


if __name__ == "__main__":
    main()
