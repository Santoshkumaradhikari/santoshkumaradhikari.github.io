#!/usr/bin/env python3
"""Build the chapter visuals: key-number cards, data charts and flow diagrams.

    python3 tools/build-chapter-visuals.py

Each visual is written between <!-- cv:ID --> and <!-- /cv:ID --> markers at a fixed
anchor in its chapter, and is rebuilt from scratch on every run, so the script can be
run again safely. Charts are drawn in the browser by js/canon-charts.js from a JSON spec
inside the figure; every chart also carries its numbers as a table ("See the numbers")
and names its source, so the page still reads correctly without JavaScript.
Data comes from the files in investors-canon/data/ wherever a file exists.
"""
import csv, html, json, re, sys
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
CH = REPO / "investors-canon" / "chapters"
DATA = REPO / "investors-canon" / "data"
SCRIPT = '<script src="../js/canon-charts.js" defer></script>'


def esc(s):
    return html.escape(str(s), quote=False)


def table(head, rows):
    th = "".join(f'<th scope="col">{esc(h)}</th>' for h in head)
    body = "".join("<tr>" + "".join(f"<td>{esc(c)}</td>" for c in r) + "</tr>" for r in rows)
    return f'<div style="overflow-x:auto;"><table class="figures"><tr>{th}</tr>{body}</table></div>'


def figure(title, sub, spec, head, rows, source, legend=None, bands=None):
    leg = ""
    if legend or bands:
        leg = '<div class="cv-legend">' + "".join(
            f'<span><span class="cv-key cv-b{c}"></span>{esc(n)}</span>' for n, c in (legend or [])) + "".join(
            f'<span><span class="cv-swatch cv-sw-{p}"></span>{esc(n)}</span>' for n, p in (bands or [])) + "</div>"
    return (f'<figure class="cv-figure">\n<figcaption>{esc(title)}</figcaption>\n<p class="cv-sub">{sub}</p>\n{leg}'
            f'<div class="cv-chart"></div>\n'
            f'<script type="application/json" class="cv-spec">{json.dumps(spec, ensure_ascii=False)}</script>\n'
            f'<details><summary>See the numbers</summary>{table(head, rows)}</details>\n'
            f'<p class="cv-source">{source}</p>\n</figure>')


def cards(title, sub, items, foot=""):
    cs = "".join(f'<div class="cv-card"><div class="cv-card-label">{esc(l)}</div><div class="cv-card-num">{esc(n)}</div>'
                 f'<div class="cv-card-note">{esc(t)}</div></div>' for l, n, t in items)
    return (f'<div class="cv-figure" role="group" aria-label="{esc(title)}">\n<p class="cv-head">{esc(title)}</p>\n'
            f'<p class="cv-sub">{sub}</p>\n<div class="cv-cards">{cs}</div>{foot}\n</div>')


def flow(title, sub, steps, note=""):
    li = "".join(f"<li><strong>{esc(a)}</strong>{esc(b)}</li>" for a, b in steps)
    n = f'<p class="cv-flow-note">{note}</p>' if note else ""
    return (f'<div class="cv-figure" role="group" aria-label="{esc(title)}">\n<p class="cv-head">{esc(title)}</p>\n'
            f'<p class="cv-sub">{sub}</p>\n<ol class="cv-flow">{li}</ol>{n}\n</div>')


def donut(title, sub, slices, center, center_label, head, rows, source, unit="%", decimals=1):
    spec = {"type": "donut", "slices": [{"name": n, "value": v, "c": c} for n, v, c in slices], "unit": unit,
            "decimals": decimals, "center": center, "centerLabel": center_label,
            "alt": "; ".join(f"{n} {v}{unit}" for n, v, c in slices)}
    leg = "".join(f'<span><span class="cv-key cv-sq cv-b{c}"></span>{esc(n)}: <strong>{v}{unit}</strong></span>' for n, v, c in slices)
    return (f'<figure class="cv-figure">\n<figcaption>{esc(title)}</figcaption>\n<p class="cv-sub">{sub}</p>\n'
            f'<div class="cv-donut-wrap"><div class="cv-chart"></div><div class="cv-legend">{leg}</div></div>\n'
            f'<script type="application/json" class="cv-spec">{json.dumps(spec, ensure_ascii=False)}</script>\n'
            f'<details><summary>See the numbers</summary>{table(head, rows)}</details>\n<p class="cv-source">{source}</p>\n</figure>')


def compare(title, sub, cols, source=""):
    """cols: [(heading, [(label, value), ...], note)]"""
    body = ""
    for h, pairs, note in cols:
        dl = "".join(f"<dt>{esc(a)}</dt><dd>{esc(b)}</dd>" for a, b in pairs)
        body += f"<div><h4>{esc(h)}</h4><dl>{dl}</dl>" + (f"<p>{note}</p>" if note else "") + "</div>"
    src = f'<p class="cv-source">{source}</p>' if source else ""
    return (f'<div class="cv-figure" role="group" aria-label="{esc(title)}">\n<p class="cv-head">{esc(title)}</p>\n'
            f'<p class="cv-sub">{sub}</p>\n<div class="cv-compare">{body}</div>{src}\n</div>')


def phases(title, sub, items, note=""):
    """items: [(phase, [(label, text), ...])]"""
    li = ""
    for ph, parts in items:
        li += f"<li><strong>{esc(ph)}</strong>" + "".join(f"<span><em>{esc(a)}</em>{esc(b)}</span>" for a, b in parts) + "</li>"
    n = f'<p class="cv-cycle-note">{note}</p>' if note else ""
    return (f'<figure class="cv-figure">\n<figcaption>{esc(title)}</figcaption>\n<p class="cv-sub">{sub}</p>\n'
            f'<ol class="cv-phases">{li}</ol>{n}\n</figure>')


def sources(title, sub, items):
    """items: [(name, text, when)]"""
    body = "".join(f"<div><b>{esc(a)}</b>{b}<i>{esc(c)}</i></div>" for a, b, c in items)
    return (f'<div class="cv-figure" role="group" aria-label="{esc(title)}">\n<p class="cv-head">{esc(title)}</p>\n'
            f'<p class="cv-sub">{sub}</p>\n<div class="cv-sources">{body}</div>\n</div>')


def group(title, sub, inner, note="", source=""):
    n = f'<p class="cv-flow-note">{note}</p>' if note else ""
    s = f'<p class="cv-source">{source}</p>' if source else ""
    return (f'<div class="cv-figure" role="group" aria-label="{esc(title)}">\n<p class="cv-head">{esc(title)}</p>\n'
            f'<p class="cv-sub">{sub}</p>\n{inner}{n}{s}\n</div>')


def scale(title, sub, lo, hi, marks, ends, note="", source=""):
    """marks: [(value, label_html, strong, 'up'|'down')]; a number line with labelled points."""
    body = ""
    for v, lab, strong, side in marks:
        pc = round((v - lo) / (hi - lo) * 100, 2)
        body += (f'<span class="cv-scale-mark{" cv-strong" if strong else ""}" style="left:{pc}%"></span>'
                 f'<span class="cv-scale-lab cv-{side}" style="left:{pc}%">{lab}</span>')
    alt = "; ".join(re.sub(r"<[^>]+>", "", lab) for v, lab, s, d in marks)
    inner = (f'<div class="cv-scale" role="img" aria-label="{esc(alt)}">{body}</div>'
             f'<div class="cv-scale-ends"><span>{esc(ends[0])}</span><span>{esc(ends[1])}</span></div>')
    return group(title, sub, inner, note, source)


def lanes(title, sub, items, note="", source=""):
    """items: [(name, chip_html, [steps], foot_text)]"""
    body = ""
    for name, chip, steps, foot in items:
        li = "".join(f"<li>{esc(s)}</li>" for s in steps)
        body += (f'<div class="cv-lane"><div class="cv-lane-head"><b>{esc(name)}</b>{chip}</div>'
                 f'<ol>{li}</ol><p>{foot}</p></div>')
    return group(title, sub, f'<div class="cv-lanes">{body}</div>', note, source)


def timeline(title, sub, items, note="", source=""):
    """items: [(when, html)]"""
    li = "".join(f"<li><time>{esc(w)}</time>{h}</li>" for w, h in items)
    return group(title, sub, f'<ol class="cv-timeline">{li}</ol>', note, source)


def decide(title, sub, items, note=""):
    """items: [(question_html, chip_html, no_text)]"""
    li = "".join(f'<li><span>{q}</span>{c}<span class="cv-no">{esc(n)}</span></li>' for q, c, n in items)
    return group(title, sub, f'<ol class="cv-decide">{li}</ol>', note)


def chip(kind, text):
    return f'<span class="cv-chip cv-chip-{kind}">{esc(text)}</span>'


def mlabel(m):
    y, mo = m.split("-")
    return ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"][int(mo) - 1] + " " + y


# ---------------------------------------------------------------- Chapter 0.1
def ch_0_1():
    rows = sorted(csv.DictReader((DATA / "regime-test-data-2015-2026.csv").open()), key=lambda r: r["month"])
    x = [r["month"] for r in rows]
    f = lambda k: [float(r[k]) for r in rows]
    hist = figure(
        "Eleven years of NRB data: NEPSE, lending, deposits and the interbank rate",
        "Quarter-end readings, mid-October 2015 to mid-July 2026 (44 quarters). Credit growth peaked "
        "<em>after</em> both NEPSE tops (32% in January 2017, 31.7% in October 2021). Move a finger or the "
        "mouse across the chart to read any quarter.",
        {"type": "lines", "x": x, "alt": "Three small charts sharing one time axis: NEPSE index, credit and deposit growth, and the interbank rate, 2015 to 2026.",
         "marks": [{"x": "2016-07", "label": "Top 2016"}, {"x": "2021-07", "label": "Top 2021"}],
         "panels": [
             {"title": "NEPSE index", "unit": "", "decimals": 1, "series": [{"name": "NEPSE", "values": f("nepse"), "c": 1}]},
             {"title": "Growth over 12 months, %", "unit": "%", "zero": True, "decimals": 1,
              "series": [{"name": "Loans to private sector", "short": "Loans", "values": f("cg"), "c": 1},
                         {"name": "Deposits", "short": "Deposits", "values": f("dg"), "c": 2}]},
             {"title": "Interbank rate, %", "unit": "%", "zero": True, "decimals": 2,
              "series": [{"name": "Interbank rate", "values": f("ib"), "c": 1}]}]},
        ["Quarter", "NEPSE", "Loan growth %", "Deposit growth %", "Interbank %"],
        [[mlabel(r["month"]), r["nepse"], r["cg"], r["dg"], r["ib"]] for r in rows],
        'Source: NRB, Current Macroeconomic and Financial Situation reports, compiled in '
        '<a href="/investors-canon/data/regime-test-data-2015-2026.csv">regime-test-data-2015-2026.csv</a> (the same file Chapter 80 tests).',
        legend=[("Loans to private sector", 1), ("Deposits", 2)])
    glance = cards(
        "Where the cycle stands",
        "Latest NRB readings: mid-October 2026, published 19 November 2026. Each figure is dated in Lesson 0.1.5's dashboard.",
        [("Loan growth", "8.3%", "a year; inside the 8–10% watch zone"),
         ("Deposit growth", "13.7%", "a year; the liquidity gear is still fast"),
         ("CD ratio", "~73%", "of a 90% ceiling (commercial banks, mid-July 2026)"),
         ("Interbank rate", "2.75%", "sitting on NRB's corridor floor"),
         ("Bad loans (NPL)", "5.82%", "all BFIs, preliminary; not yet past the peak"),
         ("NEPSE", "~2,650", "13 November 2026")])
    loop = flow(
        "The margin-loan loop",
        "How easy credit feeds on itself, one step at a time.",
        [("1. Cheap credit", "Banks lend freely against shares, at low rates."),
         ("2. Investors borrow", "Borrowed money buys more shares."),
         ("3. Prices rise", "Extra buying pushes share prices up."),
         ("4. Collateral grows", "The pledged shares are now worth more."),
         ("5. More borrowing", "Banks allow bigger loans, and step 2 repeats.")],
        "When credit tightens, the circle turns the other way: prices fall, margin calls arrive, and forced "
        "selling pushes prices down further (Chapter 0.2).")
    mult = flow(
        "From a wage abroad to a loan at home",
        "The deposit-to-credit pipeline, using the example above.",
        [("Remittance", "A worker in Malaysia sends home Rs 25,000."),
         ("Deposit", "His family banks Rs 15,000; the shopkeeper banks the Rs 10,000 they spend."),
         ("Room to lend", "Each Rs 100 of new deposits lets banks lend up to about Rs 90 (the 90% CD ceiling)."),
         ("Loan", "The loan is paid to contractors, traders and suppliers."),
         ("Deposit again", "They bank it, and the chain repeats; money spent on imports leaks out.")],
        "The ceiling is a limit, not a forecast: in mid-July 2026 commercial banks had lent only about 73% of "
        "their deposits, because borrowers were not asking for loans.")
    gears = figure(
        "The two gears in FY 2082/83 (2025/26)",
        "Deposits grew more than twice as fast as loans: spare cash with nowhere to go.",
        {"type": "hbars", "categories": ["Deposits", "Loans to private sector"], "values": [13.9, 6.5],
         "colors": [2, 1], "unit": "%", "decimals": 1,
         "alt": "Deposit growth 13.9 percent against loan growth 6.5 percent in FY 2082/83."},
        ["Growth in FY 2082/83 (year to mid-July 2026)", "%"], [["Deposits", "13.9"], ["Loans to private sector (BFIs)", "6.5"]],
        "Source: NRB, Current Macroeconomic and Financial Situation, annual data for FY 2082/83.")
    npl = figure(
        "Bad loans keep rising long after the squeeze",
        "System NPL ratio at mid-July each year. Tightening began in 2021/22; the reported ratio was still rising four years later.",
        {"type": "bars", "categories": ["2022", "2024", "2025", "2026"], "values": [1.3, 3.9, 4.6, 5.7],
         "unit": "%", "decimals": 1, "c": 1, "alt": "NPL ratio 1.3% in 2022, 3.9% in 2024, 4.6% in 2025 and 5.7% in 2026."},
        ["Mid-July", "System NPL ratio %"], [["2022", "1.3"], ["2024", "3.9"], ["2025", "4.6"], ["2026", "5.7"]],
        "Source: NRB banking statistics as quoted in this chapter; mid-July 2023 is left out, so the bars are not evenly spaced in time.")

    old_phase_table = ('  <div style="overflow-x:auto;">\n  <table class="figures">\n    <tr><th>Market Phase</th><th>Credit Growth (YoY)</th><th>NEPSE Index Behaviour</th><th>Earliest Signal to Watch</th></tr>\n    <tr><td>Early recovery</td><td>Low but starting to rise</td><td>Base forming, early gains</td><td>Interbank rate falling, deposit growth strong</td></tr>\n    <tr><td>Expansion</td><td>Rising fast, 15–20%</td><td>Strong uptrend</td><td>Credit growth speeding up</td></tr>\n    <tr><td>Late boom</td><td>Very high, 20–30%+</td><td>Rally losing steam, or already past its peak</td><td>CD ratio near the ceiling, interbank rate starting to rise</td></tr>\n    <tr><td>Tightening</td><td>Slowing, often still above 10%</td><td>Correction under way</td><td>Interbank rate high, NRB tightening</td></tr>\n    <tr><td>Contraction and repair</td><td>Low, below 10%</td><td>Sharp fall, then sideways</td><td>Bad loans rising; watch for funding costs to fall</td></tr>\n  </table>\n  </div>\n  <p>Table 0.1.2 — How the Phases Usually Line Up (Illustrative). "YoY" means year on year: growth compared with the same month a year earlier.</p>')
    phase = phases(
        "How the phases usually line up (illustrative)",
        "A simplified guide from past Nepali cycles, not an exact law. \"Credit growth\" is year on year: lending now compared with the same month a year earlier. After repair, the circle starts again.",
        [("1. Early recovery", [("Credit growth", "Low but starting to rise"), ("NEPSE", "Base forming, early gains"), ("Earliest signal", "Interbank rate falling, deposit growth strong")]),
         ("2. Expansion", [("Credit growth", "Rising fast, 15–20%"), ("NEPSE", "Strong uptrend"), ("Earliest signal", "Credit growth speeding up")]),
         ("3. Late boom", [("Credit growth", "Very high, 20–30%+"), ("NEPSE", "Rally losing steam, or already past its peak"), ("Earliest signal", "CD ratio near the ceiling, interbank rate starting to rise")]),
         ("4. Tightening", [("Credit growth", "Slowing, often still above 10%"), ("NEPSE", "Correction under way"), ("Earliest signal", "Interbank rate high, NRB tightening")]),
         ("5. Contraction and repair", [("Credit growth", "Low, below 10%"), ("NEPSE", "Sharp fall, then sideways"), ("Earliest signal", "Bad loans rising; watch for funding costs to fall")])],
        "Figure 0.1.2. Chapter 0.3 turns these into four phases with a fixed decision rule.")
    pie = donut(
        "Financial firms are about half of NEPSE",
        "Share of total market value, mid-March 2026. When banks and insurers move, the index moves with them.",
        [("Commercial banks", 24.2, 1), ("Other financial firms (development banks, finance companies, microfinance, insurers)", 28.0, 2), ("Hydropower, manufacturing, hotels, investment and others", 47.8, 9)],
        "52%", "financial firms",
        ["Sector, mid-March 2026", "Share of market value"],
        [["Commercial banks", "24.2%"], ["Development banks", "4.7%"], ["Finance companies", "1.8%"], ["Microfinance", "8.1%"], ["Insurance (life and non-life)", "13.4%"], ["Hydropower, investment, manufacturing, hotels, others", "about 48%"]],
        'Source: ShareSansar analysis of NEPSE data for mid-March 2026, as used in <a href="/investors-canon/chapters/ch-07-nepse-reality.html">Chapter 7</a>, Lesson 7.6. Weights change with prices.')
    rally = compare(
        "Two rallies, two different engines",
        "Readings near the end of each run-up, from the same NRB data file as the chart above.",
        [("2020–21: a credit-led boom", [("Loan growth", "27.3% (mid-July 2021)"), ("Deposit growth", "21.4%"), ("Interbank rate", "4.12%, rising"), ("Lending limit", "Pressing against NRB's limit"), ("What ended it", "NRB's limits and dearer money")],
          "Banks lent heavily, much of it against shares and land."),
         ("2024–26: a liquidity-led rally", [("Loan growth", "6.5% (FY 2082/83)"), ("Deposit growth", "13.9%"), ("Interbank rate", "2.75%, on the floor"), ("CD ratio", "About 73%, far below the ceiling"), ("The open question", "Will profits and lending catch up?")],
          "Spare deposits, with low fixed-deposit rates, went looking for a better return.")],
        "Source: NRB quarterly data (regime-test-data-2015-2026.csv) and NRB's FY 2082/83 annual figures.")
    prov = figure(
        "What lifted bank profits in FY 2082/83: lower provisions, not more lending",
        "Commercial banks' provisions for bad loans, Rs arba. The cut drove almost all of the rise in combined net profit, to about Rs 69.8 arba, while net interest income rose only about 1%.",
        {"type": "hbars", "categories": ["FY 2081/82", "FY 2082/83"], "values": [44.7, 37.3], "unit": "", "decimals": 1, "c": 1,
         "alt": "Provisions fell from about Rs 44.7 arba to Rs 37.3 arba."},
        ["Year", "Provisions (Rs arba)"], [["FY 2081/82 (2024/25)", "44.7"], ["FY 2082/83 (2025/26)", "37.3"]],
        "Source: commercial banks' unaudited results for FY 2082/83, as summarised in this lesson.")
    docs_old = ("  <p>• <strong>NRB’s Current Macroeconomic and Financial Situation</strong> — published every month, about five to six weeks after the month ends, with a full-year edition each August. This is the most important regular document in Nepali investing. It puts remittances, deposit growth, private-sector credit growth, interbank rates and reserves in one place.</p>\n"
                "  <p>• <strong>The Monetary Policy Statement</strong> — announced each July for the coming fiscal year. NRB reviews it around Mangsir (November–December), again around Falgun (February–March), and once more before the year ends. Every change to the CD ratio, margin lending or the interest rate corridor discussed in this Canon was announced in one of these. The interest rate corridor is the band NRB sets around its policy rate, inside which it tries to keep the interbank rate. At present the floor is 2.75 percent and the ceiling 5.75 percent — like the two banks of a river that keep the water in its channel.</p>\n"
                "  <p>• <strong>NRB’s banking statistics and the quarterly results of listed banks</strong> — for NPL ratios, provisions and net interest margins, bank by bank.</p>\n")
    docs = sources(
        "The documents that matter",
        "All three are free on NRB's website and on listed banks' own sites.",
        [("NRB's Current Macroeconomic and Financial Situation", "The most important regular document in Nepali investing: remittances, deposit growth, private-sector credit growth, interbank rates and reserves in one place.", "Monthly, about five to six weeks after the month ends; full-year edition each August"),
         ("The Monetary Policy Statement", "Every change to the CD ratio, margin lending or the interest rate corridor discussed in this Canon was announced in one of these. The corridor is the band NRB sets around its policy rate, inside which it tries to keep the interbank rate: at present a 2.75% floor and a 5.75% ceiling, like the two banks of a river that keep the water in its channel.", "Each July, with reviews around Mangsir, Falgun and before the year ends"),
         ("NRB banking statistics and listed banks' quarterly results", "NPL ratios, provisions and net interest margins, bank by bank.", "Quarterly")])
    return "ch-0-1-credit-cycle.html", [
        ("cv-0-1-glance", "start here.\n  </div>\n", "after", glance),
        ("cv-0-1-history", "<p>The test uses a correlation.", "before", hist),
        ("cv-0-1-phases", old_phase_table, "replace", phase),
        ("cv-0-1-pie", "the way a trailer follows wherever the tractor pulling it goes.</p>\n", "after", pie),
        ("cv-0-1-loop", "When credit tightens, the same loop runs backwards.</p>\n", "after", loop),
        ("cv-0-1-rally", "<h3>The Stress Test: What 2024–26 Added to the Evidence</h3>\n", "after", rally),
        ("cv-0-1-docs", docs_old, "replace", docs),
        ("cv-0-1-multiplier", "Its fuel comes from outside Nepal.</p>\n", "after", mult),
        ("cv-0-1-gears", "Watch the second gear.\n  </div>\n", "after", gears),
        ("cv-0-1-npl", "because its borrowers have the thinnest cushion of formal income.</p>\n", "after", npl),
        ("cv-0-1-prov", "Part VI looks at how to tell the difference. The two cycles are related but not identical. Track them separately.</p>\n", "after", prov),
    ]


# ---------------------------------------------------------------- Chapter 0.2
def ch_0_2():
    rows = {r["month"]: r for r in csv.DictReader((DATA / "regime-test-data-2015-2026.csv").open())}
    q = sorted(m for m in rows if m >= "2023-07")
    g = lambda k: [float(rows[m][k]) for m in q]
    glance = cards(
        "NRB's settings now",
        "The numbers this chapter works from. Each is dated in the text below.",
        [("Policy rate", "4.25%", "since December 2025, down from 5.5% before July 2024"),
         ("Corridor", "2.75–5.75%", "floor (deposit collection) to ceiling (bank rate)"),
         ("Interbank rate", "2.75%", "on the floor, mid-October 2026"),
         ("Average lending rate", "~6.3%", "commercial banks, mid-October 2026; 7.50% a year earlier"),
         ("CD ratio", "~73%", "of a 90% ceiling, commercial banks, mid-July 2026"),
         ("Share-loan caps", "Removed", "Rs 20 crore (July 2024) and Rs 25 crore (October 2025)")])
    old_t1 = ('  <div style="overflow-x:auto;">\n  <table class="figures">\n    <tr><th>Channel</th><th>NRB Instrument</th><th>Primary Transmission</th><th>Key Metric to Watch</th><th>Speed</th></tr>\n    <tr><td>Interest Rate Channel</td><td>Policy rate, bank rate, corridor</td><td>Cost of money changes → NIM → bank EPS</td><td>Interbank rate, NIM, lending rates</td><td>Medium (3–6 months)</td></tr>\n    <tr><td>Credit Channel</td><td>CD ratio, credit growth targets</td><td>How much banks can lend → business borrowing → profits</td><td>CD ratio, credit growth %</td><td>Medium (2–5 months)</td></tr>\n    <tr><td>Margin Loan Channel</td><td>Margin lending caps, collateral rules</td><td>Money available to buy shares → demand on NEPSE → prices</td><td>Margin loan balances, broker margin approvals</td><td>Fast (weeks to 2 months)</td></tr>\n    <tr><td>Project Finance Channel</td><td>Liquidity conditions, sector rules</td><td>Hydropower loans → construction → COD timing</td><td>Project loan growth, COD announcements</td><td>Slow (2–5 years)</td></tr>\n  </table>\n  </div>\n  <p>Table 0.2.1 — The Four Transmission Channels at a Glance. NIM is the net interest margin, the gap between what a bank earns on loans and pays on deposits. EPS is earnings per share. COD is the commercial operation date, the day a power plant starts selling electricity.</p>')
    t1 = lanes(
        "Table 0.2.1 — The four transmission channels at a glance",
        "Each lane runs from the NRB tool on the left to what it finally moves on the right. The label shows how fast it usually works.",
        [("Interest rate channel", chip("neutral", "Medium · 3–6 months"), ["Cost of money changes", "NIM", "Bank EPS"],
          "<em>NRB tool:</em> policy rate, bank rate, corridor. <em>Watch:</em> interbank rate, NIM, lending rates."),
         ("Credit channel", chip("neutral", "Medium · 2–5 months"), ["How much banks can lend", "Business borrowing", "Profits"],
          "<em>NRB tool:</em> CD ratio, credit growth targets. <em>Watch:</em> CD ratio, credit growth %."),
         ("Margin loan channel", chip("watch", "Fast · weeks to 2 months"), ["Money available to buy shares", "Demand on NEPSE", "Prices"],
          "<em>NRB tool:</em> margin lending caps, collateral rules. <em>Watch:</em> margin loan balances, broker margin approvals."),
         ("Project finance channel", chip("neutral", "Slow · 2–5 years"), ["Hydropower loans", "Construction", "COD timing"],
          "<em>NRB tool:</em> liquidity conditions, sector rules. <em>Watch:</em> project loan growth, COD announcements.")],
        "NIM is the net interest margin, the gap between what a bank earns on loans and pays on deposits. EPS is earnings "
        "per share. COD is the commercial operation date, the day a power plant starts selling electricity.")
    chain = flow(
        "The master chain, link by link",
        "No link is instant. The market prices the early links quickly and the late links slowly.",
        [("1. NRB decides", "A rate, a ratio or a lending rule changes."),
         ("2. Banks respond", "They reprice deposits and loans, or lend more or less."),
         ("3. Money changes", "The amount of credit and spare cash in the system moves."),
         ("4. Businesses feel it", "Borrowing gets easier or harder, cheaper or dearer."),
         ("5. Profits move", "Company profits and cash flows follow, after a delay."),
         ("6. Prices move", "What investors will pay for those profits changes, and NEPSE with it.")],
        "The gap between steps 1 and 6 is the careful investor's edge.")
    corridor = scale(
        "An upside-down corridor",
        "NRB's corridor, mid-October 2026. The interbank rate should sit near the policy rate in the middle. It sits on the floor instead: the system is full of spare cash.",
        2.0, 6.5,
        [(2.75, "Floor <b>2.75%</b>", False, "down"), (2.75, "Interbank <b>2.75%</b>", True, "up"),
         (4.25, "Policy rate <b>4.25%</b>", False, "down"), (5.75, "Ceiling <b>5.75%</b>", False, "down")],
        ("← Easy money", "Tight money →"),
        source="Source: NRB monetary policy (mid-term review, December 2025) and NRB's Current Macroeconomic and Financial Situation, mid-October 2026.")
    rates = figure(
        "Both sides of the bank got cheaper together",
        "Commercial banks' average rates, a year apart. The gap between them narrowed from 3.65 to about 3.2 points, so cheaper deposits did not widen margins.",
        {"type": "hbars", "categories": ["Lending, mid-Oct 2025", "Lending, mid-Oct 2026", "Deposits, mid-Oct 2025", "Deposits, mid-Oct 2026"],
         "values": [7.50, 6.3, 3.85, 3.1], "colors": [9, 1, 9, 2], "unit": "%", "decimals": 2,
         "alt": "Average lending rate fell from 7.50 to about 6.3 percent; average deposit rate from 3.85 to about 3.1 percent."},
        ["Commercial banks' average rate", "mid-Oct 2025", "mid-Oct 2026"],
        [["Lending rate", "7.50%", "about 6.3%"], ["Deposit rate", "3.85%", "about 3.1%"], ["Gap (lending minus deposit)", "3.65 points", "about 3.2 points"]],
        "Source: NRB, Current Macroeconomic and Financial Situation, mid-October 2026 (published 19 November 2026). Grey bars are the year-earlier readings.",
        legend=[("A year earlier", 9), ("Lending, now", 1), ("Deposits, now", 2)])
    nim = cards(
        "Worked example: how a small margin change moves profit",
        "An imaginary bank with round numbers, not any real bank. It has Rs 100 arba of assets and a 3.5% net interest margin.",
        [("Net interest income", "Rs 3.5 arba", "3.5% of Rs 100 arba; about 74% of operating income"),
         ("Pre-provision profit", "Rs 2.9 arba", "plus Rs 1.2 arba other income, minus Rs 1.8 arba costs"),
         ("Margin +0.10 point", "+3.4%", "Rs 0.10 arba more on Rs 2.9 arba"),
         ("Margin +0.30 point", "+10.3%", "Rs 0.30 arba more on Rs 2.9 arba"),
         ("After provisions", "+15%", "the same Rs 0.30 arba on Rs 2.0 arba, if provisions take Rs 0.9 arba")],
        '<p class="cv-flow-note">Provisions are taken out first, so the same rupee gain is a bigger share of what is left. Tax takes the same share of both, so it does not change the percentage.</p>')
    cd = scale(
        "The credit ceiling no longer binds",
        "Commercial banks' credit-to-deposit (CD) ratio against NRB's 90% ceiling. About seventeen points of room are unused.",
        50, 100,
        [(73, "Now <b>~73%</b>", True, "up"), (90, "2021/22: pressed here", False, "up"), (90, "Ceiling <b>90%</b>", False, "down")],
        ("← More room to lend", "No room →"),
        "Meanwhile deposits grew 13.9% and loans 6.5% in FY 2082/83: banks can lend, but borrowers are not yet asking.",
        "Source: NRB banking statistics, mid-July 2026; FY 2082/83 annual data.")
    old_margin = ("<p>Four changes have reshaped this channel:</p>\n"
                  "  <p>• The cap for institutions removed (July 2024): NRB scrapped the Rs 20 crore ceiling on loans against shares to institutional investors. It accepted that margin trading through brokers — a growing list of broker companies approved to run margin lending — was a better route than blunt caps.</p>\n"
                  "  <p>• The cap for individuals removed (October 2025): NRB also scrapped the Rs 25 crore ceiling on share-backed loans to one person. Banks' general risk limits on lending to a single borrower still apply.</p>\n"
                  "  <p>• Risk-based limits (FY 2083/84 or 2026/27): the latest monetary policy said share-lending limits should depend on how strong each institution is. Expect well-capitalised banks and brokers to get more margin capacity than weak ones. The channel is being handed to the institutions least likely to break it.</p>\n"
                  "  <p>• Cheap money: with the interbank rate near 2.7 percent and lending rates around 6.3 percent, borrowing to buy shares is cheaper than it was even during the 2020–21 boom.</p>\n")
    margin = timeline(
        "Four changes have reshaped this channel",
        "From fixed caps to limits based on each institution's strength.",
        [("July 2024", "<strong>The cap for institutions removed.</strong> NRB scrapped the Rs 20 crore ceiling on loans against shares to institutional investors. It accepted that margin trading through brokers — a growing list of broker companies approved to run margin lending — was a better route than blunt caps."),
         ("October 2025", "<strong>The cap for individuals removed.</strong> NRB also scrapped the Rs 25 crore ceiling on share-backed loans to one person. Banks' general risk limits on lending to a single borrower still apply."),
         ("FY 2083/84 (2026/27)", "<strong>Risk-based limits.</strong> The latest monetary policy said share-lending limits should depend on how strong each institution is. Expect well-capitalised banks and brokers to get more margin capacity than weak ones. The channel is being handed to the institutions least likely to break it."),
         ("Now", "<strong>Cheap money.</strong> With the interbank rate near 2.7 percent and lending rates around 6.3 percent, borrowing to buy shares is cheaper than it was even during the 2020–21 boom.")])
    hydro_pie = donut(
        "How a run-of-river project is usually paid for",
        "A typical split. Each project's prospectus gives its own.",
        [("Bank loans", 70, 1), ("Shareholders' money", 30, 2)], "70%", "borrowed",
        ["Source of money", "Typical share"], [["Bank loans", "about 70%"], ["Shareholders' money (equity)", "about 30%"]],
        'Source: the typical structure described in this lesson. <a href="/investors-canon/chapters/ch-72-hydropower-sector-playbook.html">Chapter 72</a> builds the full model.',
        decimals=0)
    hydro = flow(
        "When NRB tightens: the slow chain",
        "Why a policy change shows up in hydropower profits years later.",
        [("1. Spare cash dries up", "Banks have less to lend."),
         ("2. Project loans get scarce", "Or more expensive."),
         ("3. Construction slows", "To the pace at which shareholders can pay in."),
         ("4. COD slips", "The plant starts selling power later than promised."),
         ("5. No revenue, more interest", "A year's delay on a 50 MW plant is a year with no sales."),
         ("6. Profit miss", "It reaches the listed company years after the policy.")],
        "Easy money runs the same chain forwards: today's cheap loans become tomorrow's COD schedule.")
    loop = flow(
        "The feedback loop on the way down",
        "Step 5 leads back to step 2, and the circle turns again.",
        [("1. Prices fall", "For any reason."),
         ("2. Collateral shrinks", "Pledged shares are worth less."),
         ("3. Margin calls", "Banks ask for more security or part repayment."),
         ("4. Forced selling", "Borrowers sell into a falling market to raise cash."),
         ("5. Prices fall further", "And the collateral shrinks again.")],
        "On the way up the loop runs in reverse: higher prices, more collateral, more borrowing, more buying.")
    loose = compare(
        "Which loop is running? A fall in a loose system and in a tight one",
        "The same size of drop can heal or feed on itself. The difference is in the money, not the price.",
        [("Loose system: 2025–26", [("Interbank rate", "At or below the 2.75% floor"), ("CD ratio", "About 73%, far from 90%"), ("NRB", "Soaking up spare cash"), ("Margin calls", "No clear spike"), ("What happened", "3,002 → ~2,490, back to ~2,960, then mid-2,500s")],
          "It healed: a slip on a dry hillside."),
         ("Tight system: 2021–22", [("Interbank rate", "Above the corridor's middle"), ("CD ratio", "Pressed against 90%"), ("NRB", "Tightening"), ("Margin calls", "A chain of forced selling"), ("What happened", "Near 3,200 → about 1,815 (−43%)")],
          "It fed on itself: a slip on a monsoon-soaked hillside.")],
        'Source: NRB data and NEPSE closes as given in this chapter and <a href="/investors-canon/chapters/ch-0-3-liquidity-regimes.html">Chapter 0.3</a>.')
    ease = figure(
        "The 2023–26 easing, in order: prices first, lending last",
        "Quarter-end readings, mid-July 2023 to mid-July 2026. Marks show policy-rate cuts (the December 2025 cut is shown at the mid-January 2026 reading). "
        "NEPSE rose about 22% in one quarter (2,240 to 2,743, mid-July to mid-October 2024). Loan growth took three years to creep from 3.8% to 6.5%.",
        {"type": "lines", "x": q, "alt": "NEPSE jumped in 2024 while loan growth rose only slowly from 3.8 to 6.5 percent; deposit growth stayed at 10 to 15 percent.",
         "marks": [{"x": "2024-07", "label": "5.0%"}, {"x": "2025-07", "label": "4.5%"}, {"x": "2026-01", "label": "4.25%"}],
         "panels": [
             {"title": "NEPSE index", "unit": "", "decimals": 1, "series": [{"name": "NEPSE", "values": g("nepse"), "c": 1}]},
             {"title": "Growth over 12 months, %", "unit": "%", "zero": True, "decimals": 1,
              "series": [{"name": "Loans to private sector", "short": "Loans", "values": g("cg"), "c": 1},
                         {"name": "Deposits", "short": "Deposits", "values": g("dg"), "c": 2}]}]},
        ["Quarter", "NEPSE", "Loan growth %", "Deposit growth %"],
        [[mlabel(m), rows[m]["nepse"], rows[m]["cg"], rows[m]["dg"]] for m in q],
        'Source: NRB, Current Macroeconomic and Financial Situation reports, compiled in '
        '<a href="/investors-canon/data/regime-test-data-2015-2026.csv">regime-test-data-2015-2026.csv</a>. Quarter-end closes miss the intra-quarter highs above 3,000.',
        legend=[("Loans to private sector", 1), ("Deposits", 2)])
    return "ch-0-2-nrb-transmission.html", [
        ("cv-0-2-glance", "with much better odds than guessing.\n  </div>\n", "after", glance),
        ("cv-0-2-chain", "and only slowly notices the later ones.</p>\n", "after", chain),
        ("cv-0-2-channels", old_t1, "replace", t1),
        ("cv-0-2-corridor", "<p>For a share investor, an upside-down corridor", "before", corridor),
        ("cv-0-2-rates", "the bigger swing in bank profits often comes from provisions.</p>\n", "after", rates),
        ("cv-0-2-nim", "but it moves her total profit by 10 percent.</p>\n", "after", nim),
        ("cv-0-2-cd", "between money coming into banks and money going out as loans.</p>\n", "after", cd),
        ("cv-0-2-margin", old_margin, "replace", margin),
        ("cv-0-2-hydro-pie", "but the interest clock keeps running.</p>\n", "after", hydro_pie),
        ("cv-0-2-hydro", "Today's easy money becomes tomorrow's COD schedule.</p>\n", "after", hydro),
        ("cv-0-2-loop", "which makes it sway even more.</p>\n", "after", loop),
        ("cv-0-2-loose", "compared with one on a hillside soaked by monsoon rain.</p>\n", "after", loose),
        ("cv-0-2-ease", "<p>The lesson is in the order:", "before", ease),
    ]


# ---------------------------------------------------------------- Chapter 0.3
def ch_0_3():
    qrows = list(csv.DictReader((DATA / "regime-test-quarterly-2015-2026.csv").open()))
    x = [r["quarter (mid-month)"] for r in qrows]
    acted = [r["phase acted on"] for r in qrows]
    names = {"1": ("Expansion", "p1"), "2": ("Compression", "p2"), "3": ("Repair", "p3"), "4": ("Recovery", "p4")}
    bands, i = [], 0
    while i < len(x):
        j = i
        while j + 1 < len(x) and acted[j + 1] == acted[i]:
            j += 1
        nm, p = names[acted[i]]
        bands.append({"from": x[i], "to": x[j], "c": p, "label": nm, "name": "Phase acted on: " + nm})
        i = j + 1
    share = [float(r["share of active part in stocks"].rstrip("%")) for r in qrows]
    rule = [round(float(r["cycle rule value (start=1)"]) * 100, 1) for r in qrows]
    hold = [round(float(r["buy-and-hold value"]) * 100, 1) for r in qrows]
    glance = cards(
        "Where the framework says we are",
        "November 2026, from NRB data to mid-October 2026 (published 19 November 2026).",
        [("The rule's verdict", "Phase 3", "Repair: bad loans rose about a point in the year to mid-July 2026"),
         ("The author's judgement", "Late Phase 4", "a recovery waiting for credit growth, in a transition zone"),
         ("The number to watch", "8.3%", "credit growth; 8–10% is the watch zone, 15% the Phase 1 line"),
         ("The early-warning light", "2.75%", "interbank rate; above 4.25% would mean Compression")])
    old_t1 = ('  <div style="overflow-x:auto;">\n  <table class="figures">\n    <tr><th>Regime</th><th>Duration (Typical)</th><th>Dominant NRB Stance</th><th>NEPSE Tendency</th><th>Primary Risk</th></tr>\n    <tr><td>Phase 1: Expansion</td><td>18–36 months</td><td>Easy to neutral</td><td>Uptrend, rising trading volume</td><td>Too much borrowing late in the phase</td></tr>\n    <tr><td>Phase 2: Compression</td><td>6–18 months</td><td>Tightening</td><td>Correction, big swings</td><td>A chain of margin calls</td></tr>\n    <tr><td>Phase 3: Balance Sheet Repair</td><td>12–24 months</td><td>Tight to neutral</td><td>Sideways to weak</td><td>Bad loans keep surfacing late</td></tr>\n    <tr><td>Phase 4: Recovery</td><td>6–18 months (the current one has run longer)</td><td>Neutral to easy</td><td>Prices start to re-rate upward</td><td>Mistaking a rebound for a full boom</td></tr>\n  </table>\n  </div>\n  <p>Table 0.3.1 — The Four-Phase Liquidity Regime Framework Overview. These durations are rough guides from past Nepali cycles, not fixed rules.</p>')
    t1 = phases(
        "Table 0.3.1 — The four phases at a glance",
        "The cycle runs 1 → 2 → 3 → 4, then starts again.",
        [("1. Expansion", [("Typical length", "18–36 months"), ("NRB stance", "Easy to neutral"), ("NEPSE", "Uptrend, rising trading volume"), ("Main risk", "Too much borrowing late in the phase")]),
         ("2. Compression", [("Typical length", "6–18 months"), ("NRB stance", "Tightening"), ("NEPSE", "Correction, big swings"), ("Main risk", "A chain of margin calls")]),
         ("3. Balance sheet repair", [("Typical length", "12–24 months"), ("NRB stance", "Tight to neutral"), ("NEPSE", "Sideways to weak"), ("Main risk", "Bad loans keep surfacing late")]),
         ("4. Recovery", [("Typical length", "6–18 months (the current one has run longer)"), ("NRB stance", "Neutral to easy"), ("NEPSE", "Prices start to re-rate upward"), ("Main risk", "Mistaking a rebound for a full boom")])],
        "These durations are rough guides from past Nepali cycles, not fixed rules.")
    hist = figure(
        "Eleven years of the decision rule, quarter by quarter",
        "Shading shows the phase the rule acted on (it waits for two readings in a row). It cut the active part to half in January 2022, before most of the 2022 fall. "
        "It never moved in the long 2016–19 slide. It has sat in Repair since January 2024 while bad loans rose. Rs 100 grew to Rs 275 following the settings, against Rs 229 "
        "fully invested — almost all of the gap from one crash. Move a finger or the mouse across the chart to read any quarter.",
        {"type": "lines", "x": x, "bands": bands,
         "alt": "NEPSE, the share of the active part held in stocks, and the value of Rs 100 under the phase settings and fully invested, 2015 to 2026, shaded by phase.",
         "panels": [
             {"title": "NEPSE index", "unit": "", "decimals": 1, "series": [{"name": "NEPSE", "values": [float(r["NEPSE"]) for r in qrows], "c": 1}]},
             {"title": "Active part held in shares, %", "unit": "%", "zero": True, "decimals": 1,
              "series": [{"name": "Active part in shares", "short": "In shares", "values": share, "c": 1, "step": True}]},
             {"title": "What Rs 100 became", "unit": "", "decimals": 1,
              "series": [{"name": "Following the phase settings", "short": "Settings", "values": rule, "c": 1},
                         {"name": "Staying fully invested", "short": "Invested", "values": hold, "c": 2}]}]},
        ["Quarter", "Phase acted on", "Active part in shares", "Rs 100 with settings", "Rs 100 fully invested", "NEPSE"],
        [[mlabel(r["quarter (mid-month)"]), names[r["phase acted on"]][0], r["share of active part in stocks"], f"{v:.1f}", f"{h:.1f}", r["NEPSE"]]
         for r, v, h in zip(qrows, rule, hold)],
        'Source: <a href="/investors-canon/data/regime-test-quarterly-2015-2026.csv">regime-test-quarterly-2015-2026.csv</a>, the output of the test in '
        '<a href="/investors-canon/chapters/ch-80-calibrating-scoring-model.html">Chapter 80</a>, Lesson 80.8. Money taken out of shares earns the treasury-bill rate; dividends are left out. '
        'A look back by someone who knew the history, not a test on unseen data.',
        legend=[("Following the phase settings", 1), ("Staying fully invested", 2)],
        bands=[("Expansion", "p1"), ("Compression", "p2"), ("Repair", "p3")])
    now = compare(
        "Late 2026: the boxes are spread across two phases",
        "When the signs you tick belong to different phases, you are in a transition.",
        [("Looks like Phase 1 or 4", [("Deposit growth", "13.9% (FY 2082/83); 13.7% mid-Oct"), ("CD ratio", "About 73% of a 90% ceiling"), ("Interbank rate", "2.75%, on the corridor floor"), ("Cash", "Record remittances; NRB soaking up cash")], ""),
         ("Does not", [("Credit growth", "6.5% (FY); 8.3% mid-Oct: below the 15% line"), ("Bad loans (NPL)", "5.66%, up from about 4.6%: still rising")],
          "The transition rules in Section 0.3.7 apply.")],
        "Source: NRB, Current Macroeconomic and Financial Situation, FY 2082/83 annual and mid-October 2026.")
    crash = cards(
        "The 2021–22 compression in four numbers",
        "A market full of borrowed money hit a funding limit. That was enough.",
        [("Peak", "3,198.60", "August 2021"),
         ("Low", "~1,815", "late September 2022: a 43% fall"),
         ("Fully invested", "−36%", "quarter-end, mid-July 2021 to mid-October 2022"),
         ("With the phase settings", "−16%", "active part halved in January 2022 (Chapter 80)")])
    exits = decide(
        "The three exit signals from Repair, late 2026",
        "Repair ends when all three line up. Two have arrived; the first has not.",
        [("<strong>1. The NPL ratio peaks</strong> (stops rising, even if it stays high)", chip("bad", "Not yet"), "5.66% in mid-July 2026, up from about 4.6% a year earlier"),
         ("<strong>2. Policy language turns from discipline to revival</strong>", chip("good", "Yes"), "FY 2083/84 monetary policy, July 2026: bad-loan management and loan revival"),
         ("<strong>3. Funding costs drop</strong>", chip("good", "Yes"), "From 2024, as 10–11% fixed deposits renewed near 5%")],
        "These signals are a journal judgement. The phase itself still comes only from the decision rule in Section 0.3.7.")
    legs = compare(
        "A one-legged recovery, or the start of a compression?",
        "What separated the 2025–26 falls from a real squeeze.",
        [("What 2025–26 showed", [("Interbank rate", "At or just below the 2.75% floor"), ("CD ratio", "About 73%, far from 90%"), ("NRB", "Soaking up cash"), ("Credit growth", "6.5–8.3%: the missing leg")],
          "A recovery digesting its gains."),
         ("What a compression would show", [("Interbank rate", "Above the corridor's middle (now 4.25%)"), ("CD ratio", "Near the 90% ceiling"), ("NRB", "Draining cash, tightening"), ("Margin calls", "Spiking, with forced selling")],
          "The decision rule's first line: Phase 2.")])
    credit = scale(
        "The one number that would end the debate: credit growth",
        "Private-sector credit growth, year on year. 8–10% for two quarters is the early warning; 15% moves the rule to Phase 1.",
        0, 25,
        [(6.5, "FY 2082/83: <b>6.5%</b>", False, "down"), (8.3, "Now: <b>8.3%</b>", True, "up"), (15, "<b>15%</b>: Phase 1", False, "up")],
        ("← Weak lending", "Boom lending →"),
        source="Source: NRB, Current Macroeconomic and Financial Situation, mid-October 2026.")
    capex_flow = flow(
        "How government spending becomes bank deposits",
        "Capital spending joins remittances in filling the banks.",
        [("Budget", "The government pays for roads, bridges and power lines."),
         ("Contractors", "Payments go to contractors and suppliers."),
         ("Workers", "They pay workers and their own suppliers."),
         ("Deposits", "The money lands in bank accounts."),
         ("Room to lend", "Banks can lend more, as in Chapter 0.1.")],
        "Much of the year's capital spending is crammed into Asar, so June brings a burst of cash that seasonal reading must allow for.")
    capex = cards(
        "The room the government has now",
        "End of FY 2082/83 (mid-July 2026) and the FY 2083/84 targets.",
        [("FX reserves", "19.6 months", "of imports of goods and services"),
         ("Remittances", "Rs 23.63 kharba", "a record (Rs 2,363 billion)"),
         ("Average inflation", "~3%", "FY 2082/83; 6.37% year on year by mid-October 2026"),
         ("Budget growth target", "7%", "FY 2083/84"),
         ("NRB inflation aim", "~5.5%", "FY 2083/84 monetary policy")],
        '<p class="cv-flow-note">Watch actual monthly capital spending, not the announced budget.</p>')
    rule = decide(
        "The decision rule as a flowchart, with November 2026's readings",
        "Check in order. The first \"Yes\" decides the phase.",
        [("<strong>1. Is the interbank rate above the middle of NRB's corridor?</strong>", chip("bad", "Yes → Phase 2 Compression"), "Now: 2.75% against a 4.25% middle. No, go to 2."),
         ("<strong>2. Is private-sector credit growth 15% a year or more?</strong>", chip("good", "Yes → Phase 1 Expansion"), "Now: 8.3%. No, go to 3."),
         ("<strong>3. Is the mid-July NPL ratio at least 0.2 points above a year before?</strong>", chip("watch", "Yes → Phase 3 Repair"), "Now: 5.66% against about 4.6%, up about 1 point. Yes: the rule stops here."),
         ("<strong>4. Otherwise</strong>", chip("neutral", "Phase 4 Recovery"), "Not reached this time.")],
        "Verdict: Phase 3 (Repair). Change phase only when two quarterly readings in a row agree, and keep the old phase if a reading is missing or late.")
    pos = cards(
        "The active part, phase by phase (Lesson 59.7)",
        "Share of the active part's normal target held in shares. The steady part — the monthly SIP — keeps buying in every phase.",
        [("Phase 1 · Expansion", "100%", "never more"),
         ("Phase 2 · Compression", "50%", "trim, weakest scores first; repay margin loans"),
         ("Phase 3 · Repair", "50 → 75%", "rebuild; buy only scores of 70+"),
         ("Phase 4 · Recovery", "75 → 100%", "in half-steps, as credit growth confirms")])
    return "ch-0-3-liquidity-regimes.html", [
        ("cv-0-3-glance", "will be doing the wrong thing for much of the time.\n  </div>\n", "after", glance),
        ("cv-0-3-phases", old_t1, "replace", t1),
        ("cv-0-3-history", "Section 0.3.7 explains one important fall it missed.</p>\n", "after", hist),
        ("cv-0-3-now", "The transition rules in Section 0.3.7 exist for exactly this situation.</p>\n", "after", now),
        ("cv-0-3-crash", "as the credit squeeze cut into company profits.</p>\n", "after", crash),
        ("cv-0-3-exits", "while banks' reported bad loans still looked worse every year.</p>\n", "after", exits),
        ("cv-0-3-legs", "Do not yet position for a boom.</p>\n", "after", legs + "\n" + credit),
        ("cv-0-3-capex-flow", "That creates a burst of cash around June that seasonal analysis must allow for.</p>\n", "after", capex_flow),
        ("cv-0-3-capex", "actual capital spending, not announcements.</p>\n", "after", capex),
        ("cv-0-3-rule", "<strong>Recovery (Phase 4)</strong> in every other case.</p>\n", "after", rule),
        ("cv-0-3-position", "so some money is always coming free.</p>\n", "after", pos),
    ]


sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import chapter_visuals_part1  # noqa: E402
import chapter_visuals_part2  # noqa: E402
import chapter_visuals_part2b  # noqa: E402
import chapter_visuals_part3  # noqa: E402
import chapter_visuals_part4  # noqa: E402
import chapter_visuals_part5  # noqa: E402
import chapter_visuals_part6  # noqa: E402
import chapter_visuals_part7  # noqa: E402
import chapter_visuals_part7b  # noqa: E402
import chapter_visuals_part8  # noqa: E402
import chapter_visuals_part9  # noqa: E402
import chapter_visuals_part10  # noqa: E402

CHAPTERS = [ch_0_1, ch_0_2, ch_0_3] + chapter_visuals_part1.build(sys.modules[__name__]) + chapter_visuals_part2.build(sys.modules[__name__]) + chapter_visuals_part2b.build(sys.modules[__name__]) + chapter_visuals_part3.build(sys.modules[__name__]) + chapter_visuals_part4.build(sys.modules[__name__]) + chapter_visuals_part5.build(sys.modules[__name__]) + chapter_visuals_part6.build(sys.modules[__name__]) + chapter_visuals_part7.build(sys.modules[__name__]) + chapter_visuals_part7b.build(sys.modules[__name__]) + chapter_visuals_part8.build(sys.modules[__name__]) + chapter_visuals_part9.build(sys.modules[__name__]) + chapter_visuals_part10.build(sys.modules[__name__])


def find(s, anchor):
    """The anchor as written, or with curly apostrophes if the page uses them."""
    if s.count(anchor) == 0 and "'" in anchor and s.count(anchor.replace("'", "\u2019")) == 1:
        return anchor.replace("'", "\u2019")
    return anchor


def apply(fname, items):
    p = CH / fname
    s = p.read_text(encoding="utf-8")
    for vid, anchor, where, block in items:
        wrapped = f"<!-- cv:{vid} -->\n{block}\n<!-- /cv:{vid} -->\n"
        if where == "replace":
            mk = re.compile(r"<!-- cv:%s -->.*?<!-- /cv:%s -->\n" % (vid, vid), re.S)
            if mk.search(s):
                s = mk.sub(lambda m: wrapped, s, count=1)
            elif s.count(anchor) == 1:
                s = s.replace(anchor, wrapped, 1)
            else:
                sys.exit(f"STOP {fname} {vid}: replace anchor found {s.count(anchor)} times")
            continue
        s = re.sub(r"<!-- cv:%s -->.*?<!-- /cv:%s -->\n?" % (vid, vid), "", s, flags=re.S)
        anchor = find(s, anchor)
        if s.count(anchor) != 1:
            sys.exit(f"STOP {fname} {vid}: anchor found {s.count(anchor)} times")
        wrapped = f"<!-- cv:{vid} -->\n{block}\n<!-- /cv:{vid} -->\n"
        s = s.replace(anchor, anchor + wrapped if where == "after" else wrapped + anchor, 1)
    if SCRIPT not in s:
        s = s.replace('<script src="../js/search.js" defer></script>', SCRIPT + '\n<script src="../js/search.js" defer></script>', 1)
    p.write_text(s, encoding="utf-8")
    return len(items)


def main():
    n = 0
    for build in CHAPTERS:
        fname, items = build()
        n += apply(fname, items)
        print(f"  {fname}: {len(items)} visuals")
    print(f"chapter visuals: {n} built")


if __name__ == "__main__":
    main()
