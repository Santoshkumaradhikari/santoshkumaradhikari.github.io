#!/usr/bin/env python3
"""Build the selected Formula Register with explicit coverage limits.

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
CHECKED = "24 December 2026 (9 Poush 2083)"

STATUS = OrderedDict([
    ("verified", ("Verified", "A previously stated formula or calculation check was performed; see its exact scope")),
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
    m = re.match(r"ch-(\d+)(?:-(\d+))?([ab]?)", stem)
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
  <p class="fp-lead">This register lists {sum(len(v) for v in rows.values())} formulas and methods from {len(rows)} chapter pages, with their sources and how each was checked. It lists the main formulas, not every sum in every example. The other {len(list(CH.glob("*.html"))) - len(rows)} chapter pages have no individually selected row here; no absence of calculations or errors is implied. The earlier 24 December 2026 register was revised on 30 December with targeted corrections, preserving the original checks’ scope.</p>

  <p>Most of the listed tools were developed by statisticians, central bankers, accountants and finance researchers. For each listed row, this page names a source, describes the Nepal application, and records the stated check. A row's status applies only to that row; it is not a quality certificate for the whole chapter or book.</p>
  <p>Think of it like the weights-and-measures stamp on a shopkeeper's scale. This register is more like a record of checks than a certification stamp; numerical agreement does not establish assumptions or execution.</p>

  <div class="callout"><span class="callout-label">What the labels mean</span>
  <ul style="margin:10px 0 0;padding-left:20px;">
{legend}
  </ul>
  <p style="margin:10px 0 0;">"Verified" means the listed formula and example were checked as described; it does not mean the method is profitable or predictive. A formula can be written correctly and still fail on NEPSE. The separate 395-case rubric reconciliation covers specified computational cases. Later edge-case testing has identified implementation and evidence-control issues; it is not independent scoring or predictive validation.</p>
  </div>

  <h2>So far</h2>
  <p>{len(rows)} chapter pages and {len(allrows)} selected formulas and methods are listed: {summary}. The full listed set is also a spreadsheet: <a href="data/formula-register.csv">formula-register.csv</a>. If you find a formula that is missing or wrong, please report it.</p>

  <h2>Which chapters are covered</h2>
  <p>A <a href="data/formula-chapter-coverage.csv">list of all {len(list(CH.glob("*.html")))} chapter pages</a> shows how many rows each has, or why it needs none. A second <a href="data/formula-lesson-candidates.csv">list of 781 section candidates (778 numbered lessons and 3 other headings)</a> was made by a word search for signs of a calculation. It is a guide to where to look, not a check of each lesson.</p>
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
    desc = ("A selected, partial register of formulas and methods from The Investor's Canon, covering the whole book, "
            "with coverage limits stated clearly.")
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
