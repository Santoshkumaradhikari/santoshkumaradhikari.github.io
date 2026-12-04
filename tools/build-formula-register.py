#!/usr/bin/env python3
"""Build the Formula Register: every formula and method in the Canon, with its
international source, how Nepal uses it, and how it was checked.

    python3 tools/build-formula-register.py

Source of truth: investors-canon/data/formula-register.csv
  chapter, name, formula, world_source, nepal_use, status, check
  status is one of: verified, corrected, tested, nepal-rule, rule-of-thumb, method

Writes investors-canon/formula-register.html. The page shell (header, footer,
scripts) is copied from first-purchase.html, as build-canon-and-world.py does.
"""
import csv, html, re
from collections import Counter, OrderedDict
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
ROOT = REPO / "investors-canon"
CH = ROOT / "chapters"
DATA = ROOT / "data" / "formula-register.csv"
SRC = ROOT / "first-purchase.html"
OUT = ROOT / "formula-register.html"
CHECKED = "4 December 2026 (18 Mangsir 2083)"
DONE_UP_TO = "Chapter 18 (the end of Part III)"

STATUS = OrderedDict([
    ("verified", ("Verified", "The formula matches its standard source, and the numbers in the chapter were recomputed and agree")),
    ("corrected", ("Corrected", "A mistake was found and the chapter text has been fixed")),
    ("tested", ("Tested on Nepal's data", "Run on NEPSE or NRB history; the result, including any failure, is published")),
    ("nepal-rule", ("Nepal's rule", "A rate or limit set by NRB, SEBON, NEPSE or tax law, checked against the rule as it stands")),
    ("rule-of-thumb", ("Rule of thumb", "A useful threshold of the book's own, not yet tested in Nepal")),
    ("method", ("Method, untested here", "The idea matches its source, but it has not yet been measured on NEPSE")),
])


def esc(s):
    return html.escape(s, quote=False)


def tag(s):
    return f'<span class="cw-tag fr-{s}">{STATUS[s][0]}</span>'


def chap_no(stem):
    m = re.match(r"ch-(\d+)(?:-(\d+))?(a?)", stem)
    if stem.startswith("ch-0-"):
        return f"0.{int(m.group(2))}"
    return f"{int(m.group(1))}{m.group(3).upper()}"


def title_of(stem):
    t = (CH / f"{stem}.html").read_text(encoding="utf-8")
    h = re.search(r"<h1[^>]*>(.*?)</h1>", t, re.S).group(1)
    return re.sub(r"<[^>]+>", "", h).strip()


def main():
    rows = OrderedDict()
    with DATA.open(encoding="utf-8") as f:
        for r in csv.DictReader(f):
            if r["status"] not in STATUS:
                raise SystemExit(f"STOP: bad status {r['status']!r} for {r['name']}")
            if not (CH / f"{r['chapter']}.html").exists():
                raise SystemExit(f"STOP: no chapter {r['chapter']}")
            rows.setdefault(r["chapter"], []).append(r)
    allrows = [r for rs in rows.values() for r in rs]
    n = Counter(r["status"] for r in allrows)
    legend = "\n".join(f"    <li>{tag(k)} {v[1]}.</li>" for k, v in STATUS.items())
    summary = ", ".join(f'{n[k]} {STATUS[k][0].lower()}' for k in STATUS if n[k])
    parts = []
    for stem, rs in rows.items():
        body = "\n".join(
            f'    <tr><td><strong>{esc(r["name"])}</strong><br><span class="fr-formula">{esc(r["formula"])}</span></td>'
            f'<td>{esc(r["world_source"])}</td><td>{esc(r["nepal_use"])}</td>'
            f'<td>{tag(r["status"])} {esc(r["check"])}</td></tr>' for r in rs)
        parts.append(
            f'  <h3><a href="chapters/{stem}.html">Chapter {chap_no(stem)} — {esc(title_of(stem))}</a></h3>\n'
            f'  <div style="overflow-x:auto;">\n  <table class="figures cw-table fr-table">\n'
            f'    <tr><th scope="col">Formula or method, as the book uses it</th><th scope="col">International source</th>'
            f'<th scope="col">How Nepal uses it</th><th scope="col">Check</th></tr>\n{body}\n  </table>\n  </div>')
    article = f'''<article class="chapter first-purchase cw-page">
  <div class="chapter-kicker">Nepal Edition · Companion Page</div>
  <h1>The Formula Register</h1>
  <p class="fp-lead">Every formula and method in the Canon, where it comes from, how Nepal's market changes it, and how it was checked. Last updated {CHECKED}; chapters up to {DONE_UP_TO} so far.</p>

  <p>Most of the tools in this book were invented elsewhere: by statisticians, central bankers, accountants and finance researchers. Each one is only as good as two things: whether the book writes it correctly, and whether it still works with Nepal's rules and data. This page checks both, one line at a time, chapter by chapter.</p>
  <p>Think of it like the weights-and-measures stamp on a shopkeeper's scale. The stamp does not tell you what to buy. It tells you the scale reads true, and when it was last checked.</p>

  <div class="callout"><span class="callout-label">What the labels mean</span>
  <ul style="margin:10px 0 0;padding-left:20px;">
{legend}
  </ul>
  <p style="margin:10px 0 0;">"Verified" means correct, not proven profitable. A formula can be written exactly right and still not predict NEPSE. The Canon Score's rules (Chapters 63–66) are checked separately, by 395 reconciliation checks that run every time the site is built.</p>
  </div>

  <h2>So far</h2>
  <p>{len(rows)} chapter pages and {len(allrows)} formulas and methods checked: {summary}. The full list is also a spreadsheet: <a href="data/formula-register.csv">formula-register.csv</a>. Later chapters are added as each part is rechecked.</p>

  <h2>The register</h2>
{chr(10).join(parts)}

  <div class="callout"><span class="callout-label">A note on sources</span>
  <p style="margin:8px 0 0;">Each source is named by its author and year so you can look it up. Nepal's rules are as they stood on the date above; NRB, SEBON and tax rates change, so check the latest notice before acting. Education, not investment advice: the author is not a licensed investment adviser.</p>
  </div>

  <div class="chapter-nav">
    <a href="index.html">← Contents</a>
    <a href="canon-and-the-world.html">The Canon and the World →</a>
  </div>
</article>'''
    t = SRC.read_text(encoding="utf-8")
    title = "The Formula Register"
    desc = ("Every formula and method in The Investor's Canon, with its international source, how Nepal's market "
            "changes it, and how each one was checked.")
    old_title = re.search(r"<title>(.*?)</title>", t).group(1)
    t = t.replace(old_title, title + " — The Investor&#x27;s Canon")
    t = t.replace("Your First Share Purchase: An 8-Step Guide — The Investor's Canon", title + " — The Investor's Canon")
    t = t.replace("Your First Share Purchase: An 8-Step Guide — The Investor&#x27;s Canon", title + " — The Investor&#x27;s Canon")
    od = re.search(r'<meta name="description" content="([^"]*)"', t).group(1)
    t = t.replace(od, html.escape(desc, quote=True))
    t = t.replace("investors-canon/first-purchase.html", "investors-canon/formula-register.html")
    a = t.index('<article class="chapter'); b = t.index("</article>", a) + len("</article>")
    t = t[:a] + article + t[b:]
    OUT.write_text(t, encoding="utf-8")
    print(f"formula-register: {len(rows)} chapters, {len(allrows)} entries, {dict(n)}")


if __name__ == "__main__":
    main()
