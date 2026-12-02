#!/usr/bin/env python3
"""Build investors-canon/first-purchase-real-example.html — the First Purchase
checklist worked on two real NEPSE companies with published figures.
Every score on the page comes from js/canon-engine.js (rubric 1.6.0), run on the
inputs in investors-canon/data/real-example-*.json; this script re-runs the
engine with node and refuses to build if a printed score disagrees.
    python3 tools/build-real-example.py
The page shell (header, footer, scripts) is copied from first-purchase.html.
"""
import html, json, re, subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "investors-canon"
SRC = ROOT / "first-purchase.html"
OUT = ROOT / "first-purchase-real-example.html"
DATA = ROOT / "data"
CHECKED = "1 December 2026"

# ---- the scores printed on the page; the build stops if the engine disagrees
EXPECT = {
    "ebl": {"total": 76, "bq": 59, "sa": 17, "grade": "D", "flaggedPts": 35,
            "dims": {"fin": 18, "gov": 11, "liq": 10, "val": 7, "dur": 10, "gro": 12, "div": 8}},
    "chcl": {"total": 54, "bq": 36, "sa": 18, "grade": "C", "flaggedPts": 15,
             "dims": {"fin": 10, "gov": 8, "liq": 10, "val": 8, "dur": 5, "gro": 5, "div": 8}},
}


def engine_check():
    js = r"""
const E=require(process.argv[1]);const fs=require('fs');const out={};
for (const k of ['ebl','chcl']){
  const f=JSON.parse(fs.readFileSync(process.argv[2]+'/real-example-'+k+'.json','utf8')).inputs;
  const o=Object.assign({},f);const c=E.CLASSES[f.sector]||{};
  if(!c.lender){['car','tier1','cet1','writeback_max','loan_cagr','system_cagr','deposit_cagr','gross_npl','class_npl','adj_npl','adj_npl_prev','restructured'].forEach(x=>delete o[x]);o.npl_ok='yes';}
  if(c.hydro){o.single_buyer=!!f.single_buyer;} o.system_verified=!!f.system_verified;
  const r=E.scoreCompany(o);
  out[k]={total:r.total,bq:r.bq,sa:r.sa,grade:r.grade,flaggedPts:r.flaggedPts,dims:r.dims,
          parts:r.parts.map(p=>({key:p.key,pts:p.pts,max:p.max,status:p.status}))};
}
console.log(JSON.stringify(out));"""
    res = subprocess.run(["node", "-e", js, str(ROOT / "js" / "canon-engine.js"), str(DATA)],
                         capture_output=True, text=True, check=True)
    got = json.loads(res.stdout)
    for k, exp in EXPECT.items():
        for key, val in exp.items():
            if got[k][key] != val:
                raise SystemExit(f"engine disagrees for {k}.{key}: page says {val}, engine says {got[k][key]}")
    return got


def table(head, rows, cls="figures"):
    th = "".join(f"<th>{h}</th>" for h in head)
    body = "\n".join("<tr>" + "".join(f"<td>{c}</td>" for c in r) + "</tr>" for r in rows)
    return f'<div style="overflow-x:auto;">\n<table class="{cls}">\n<thead><tr>{th}</tr></thead>\n<tbody>\n{body}\n</tbody>\n</table>\n</div>'


def callout(label, body):
    return f'<div class="callout callout-check"><div class="callout-label">{label}</div>{body}</div>'


def score_rows(parts, notes):
    names = {"roe": "Three-year average ROE", "capital": "Capital cushion", "earnings": "Earnings record",
             "promoter": "Promoter holding and pledging", "audit": "Audit opinion and related parties",
             "board": "Disclosure and board", "turnover": "Daily turnover", "float": "Free float",
             "pe": "P/E against the sector", "pb": "P/B against the sector", "moat": "Moat",
             "concentration": "Concentration", "growth": "Growth", "eps": "EPS growth",
             "div_record": "Dividend record", "div_source": "Dividend source"}
    rows = []
    for p in parts:
        st = p["status"]
        badge = "" if st == "verified" else f' <span class="rx-flag">{html.escape(st)}</span>'
        rows.append([names[p["key"]], f'<strong>{p["pts"]}</strong> / {p["max"]}{badge}', notes[p["key"]]])
    return rows


def main():
    got = engine_check()
    E, C = got["ebl"], got["chcl"]

    ebl_notes = {
        "roe": "13.93%, 16.20% and 15.14% (FY 2080/81 to 2082/83): average 15.09%, no year under 10%.",
        "capital": "CAR 11.78% against 11%; Tier 1 9.45% against 8.5%; CET1 9.45% against 7%. Only 0.78 points of room.",
        "earnings": "Profit grew in all five comparisons, FY 2077/78 to 2082/83; write-backs were small (2.2% of profit at most).",
        "promoter": "Promoters steady at 59.23% since 2021; pledging not published, so at most 4 (estimated).",
        "audit": "FY 2081/82: clean with an emphasis of matter; FY 2082/83 opinion not read (estimated).",
        "board": "One independent director, the legal minimum; only some quarterly filing dates checked (estimated).",
        "turnover": "Rs 2.46 crore a day on average, median Rs 2.15 crore, traded every day (14 May to 13 Nov 2026).",
        "float": "Public shareholders hold 40.77%; locked-in shares not identified (estimated).",
        "pe": "20.11 ÷ 19.56 = 1.03: in line with other banks.",
        "pb": "2.95 ÷ 1.57 = 1.88: far above other banks.",
        "moat": "ROE above the bank median in 4 of 5 years and NPL among the two lowest every year; early years use a proxy (estimated).",
        "concentration": "No sector-wise loan table we could read: middle row.",
        "growth": "Loans grew 12.82% a year against the system's 7.30%: 5.5 points faster.",
        "eps": "Earnings per share (same share count) rose in all five years.",
        "div_record": "Real cash every year, but the cash payout was under 30% of profit in three years.",
        "div_source": "Paid from profit; the board said why it kept more this year (capital).",
    }
    chcl_notes = {
        "roe": "6.33%, 6.06% and 6.20%: average 6.2%, under the 7% line.",
        "capital": "No interest-bearing debt on the last balance sheet.",
        "earnings": "Profit flat or lower in three of five comparisons.",
        "promoter": "NEA steady at 51%; pledging not published, so at most 4 (estimated).",
        "audit": "NEA is owner and only buyer, and cash is lent to subsidiaries; opinion not read: middle row.",
        "board": "Board make-up not found: middle row.",
        "turnover": "About Rs 2.2 crore a day over six months (less since the flood).",
        "float": "Public shareholders hold 49%.",
        "pe": "59.76 ÷ 50.23 = 1.19, on earnings made before the flood.",
        "pb": "2.67 ÷ 3.89 = 0.69 looks cheap, but ROE is below the sector's, so it is not earned.",
        "moat": "A licence and a PPA, but no proof row can be met while the plant is stopped.",
        "concentration": "One buyer (NEA): 0 by Chapter 64's rule.",
        "growth": "Revenue grew 0.69% a year over five years.",
        "eps": "EPS rose in only two of five years.",
        "div_record": "Real cash every year; payout outside 30–70% in two years.",
        "div_source": "Paid from profit, history only: the Q1 report says future dividends are under pressure.",
    }

    article = f'''<article class="chapter first-purchase rx-page">
  <div class="chapter-kicker">Nepal Edition · Practical Guide · Real data checked {CHECKED}</div>
  <h1>A Real Example: Two NEPSE Companies Through the Checklist</h1>
  <p class="fp-lead">The <a href="first-purchase.html">guide</a> teaches with made-up companies. This page uses two real ones: <strong>Everest Bank (EBL)</strong> and <strong>Chilime Hydropower (CHCL)</strong>. Every figure comes from their own reports, Nepal Rastra Bank (NRB) or NEPSE prices, and every source is listed at the end. Neither company ends with "Buy", and that is the lesson.</p>

  <nav class="fw-jump" aria-label="On this page"><span class="fw-jump-label">On this page</span> <a href="#setup">Ramesh and the season</a> <a href="#ebl">Everest Bank</a> <a href="#chcl">Chilime</a> <a href="#compare">Side by side</a> <a href="#records">Decision records</a> <a href="#lessons">Lessons</a> <a href="#sources">Sources</a> <a href="#nepali">नेपालीमा</a></nav>

  {callout("Read this first", '<p>This is a worked example of a method, not advice to buy or sell any share. Prices are from 30 November and 1 December 2026; company results are for the quarter to mid-October 2026 (Q1 of FY 2083/84) and earlier years. Numbers change every quarter. Before you act, check the latest filings yourself, and remember that the Canon\'s author is not a licensed investment adviser.</p>')}

  <h2 id="why">Why practise on real companies?</h2>
  <p>Learning to drive starts on an empty practice ground. Then you must drive on a real road, with potholes, buses and rain. The guide's Bank A and Hydro D are the practice ground. Real companies are the road. Their numbers are messy:</p>
  <ul>
    <li><strong>Two versions of one year.</strong> A company first publishes an <em>unaudited</em> figure (not yet checked by its auditor). Months later, the audited figure can differ.</li>
    <li><strong>Pages you cannot read.</strong> Some reports are scanned images, or typed in an old Nepali font, so a key page may be unreadable online.</li>
    <li><strong>Data websites make mistakes.</strong> While preparing this page, one popular site showed a hydropower company's newest quarter as an exact copy of the quarter before. Always go back to the company's own report.</li>
  </ul>
  <p>The checklist has a rule for each of these. A figure you could not check is marked <strong>unverified</strong> and scores no more than the middle row. It is like gold without a hallmark: you may still buy it, but you pay as if it were lower grade.</p>

  <h2 id="setup">Ramesh and the season (Steps 1 and 2)</h2>
  <p>We keep the guide's teaching character, <strong>Ramesh</strong>, a teacher in Pokhara. He is made up; the two companies are real. He has Rs 2 lakh for shares: Rs 1 lakh in a monthly mutual-fund SIP (the steady part) and Rs 1 lakh for shares he chooses (the active part). Step 1 is the same as in the guide: emergency money set aside, no costly loans, no need for this money for five years.</p>
  <p><strong>Step 2 uses real NRB data.</strong> <a href="chapters/ch-0-3-liquidity-regimes.html">Chapter 0.3</a> reads the money season with a fixed rule, checked in this order:</p>
  {table(["The rule asks", "Latest reading", "So"], [
      ["Is the interbank rate above the middle of NRB's corridor (4.25%)?", "2.75% (mid-October 2026)", "No: not Phase 2 (Compression)"],
      ["Is private-sector credit growing 15% a year or more?", "8.3% (mid-October 2026); 6.5% in FY 2082/83", "No: not Phase 1 (Expansion)"],
      ["Did the banks' bad-loan (NPL) ratio rise 0.2 points or more in the year to mid-July?", "5.66% in mid-July 2026, up from about 4.6%", "Yes: <strong>Phase 3 (Repair)</strong>"],
  ])}
  <p>The August 2026 check (mid-July data) and the November 2026 check (mid-October data) both say Phase 3, so the two checks agree. In Phase 3 the active part is rebuilt from 50% toward 75%, and <strong>only companies scoring 70 or more are bought</strong>. Ramesh may use <strong>Rs 50,000</strong> of his Rs 1 lakh now. The rest stays in a fixed deposit.</p>

  <h2 id="ebl">Company 1: Everest Bank Limited (EBL)</h2>
  <p>Everest Bank is a commercial bank. Punjab National Bank of India holds 20% of it. <strong>How it earns money, in one sentence:</strong> it takes deposits at about 3% and lends them at a higher rate, and keeps the difference after costs and bad loans. That passes the first gate in Step 3.</p>

  <h3>Step 3: Is it worth studying?</h3>
  {table(["Check", "Real figure", "Result"], [
      ["Listed and trading on NEPSE", "Yes, symbol EBL", "Pass"],
      ["Six-month average daily turnover at least Rs 2 lakh", "Rs 2.46 crore a day, traded on all 115 days (14 May to 13 Nov 2026)", "Pass, and 5 points"],
      ["Circuit-trap pattern (limit hits on tiny volume)", "No: a normal 52-week range of Rs 607–741", "Pass"],
      ["Red flags: pledge sales, auditor disclaimer, NRB 'problematic' notice, capital below the minimum", "None found in NEPSE, SEBON or NRB notices; capital is above the minimum", "Pass"],
  ])}

  <h3>Step 4: Can we trust the people?</h3>
  <ul>
    <li><strong>Promoters</strong> (the founding owners) have held <strong>59.23%</strong> since February 2021, when shareholders approved turning 88,10,826 promoter shares into ordinary public shares. A fall approved by the AGM is explained, so it does not count against the bank. Nothing has changed since. But no public list shows whether promoter shares are pledged (given to a lender as security), so the rule allows at most 4 of 6, marked <em>estimated</em>.</li>
    <li><strong>Unaudited against audited profit.</strong> FY 2081/82 was first reported at Rs 4.92 arba; the audit made it Rs 4.84 arba, 1.6% lower. FY 2080/81 moved the other way by less than 0.1%. Small, two-way changes are a good sign. Compare Nabil's 17% cut in the same year (<a href="chapters/ch-83-case-study-commercial-bank.html">Chapter 83</a>).</li>
    <li><strong>Audit opinion.</strong> For FY 2081/82 the auditor gave a clean ("unmodified") opinion with an <em>emphasis of matter</em>: a note drawing attention to how the bank estimates future loan losses (<a href="chapters/ch-64a-two-banks-scored.html">Chapter 64A</a>). The FY 2082/83 opinion page is a scanned image we could not read, so 4 of 5 is <em>estimated</em>.</li>
    <li><strong>Board.</strong> Six directors, one of them independent (not linked to the owners or managers), the minimum the banking law asks for. The AGMs were held 2½ to 3½ months after each year end, well inside the six-month limit. Only some quarterly filing dates were checked: 3 of 4, <em>estimated</em>.</li>
  </ul>
  <p><strong>Governance: {E["dims"]["gov"]} of 15.</strong> Good, but three of its parts rest on evidence we could not fully read.</p>

  <h3>Step 5: Are the numbers healthy?</h3>
  <p><strong>Return on equity (ROE)</strong> means the profit earned on each Rs 100 of the owners' money. Each year is profit ÷ the average of opening and closing equity.</p>
  {table(["Fiscal year", "Profit (Rs crore)", "Equity at year end (Rs crore)", "ROE"], [
      ["2079/80", "336.2", "2,537.2", "—"],
      ["2080/81", "370.3", "2,780.5", "13.93%"],
      ["2081/82", "484.0", "3,194.0", "16.20%"],
      ["2082/83", "507.9", "3,517.9", "15.14%"],
  ])}
  <p>The average is 15.09%, with no year under 10%: <strong>8 of 8</strong>.</p>
  <p><strong>Capital cushion.</strong> The capital adequacy ratio (CAR) is the bank's own money as a share of its risky loans. It is the bank's airbag. A commercial bank needs at least 11% in total, 8.5% in Tier 1 (the best-quality capital) and 7% in common equity (CET1).</p>
  {table(["Layer", "EBL, mid-October 2026", "Minimum", "Room"], [
      ["Total capital (CAR)", "11.78%", "11%", "0.78 points"],
      ["Tier 1", "9.45%", "8.5%", "0.95 points"],
      ["Common equity (CET1)", "9.45%", "7%", "2.45 points"],
  ])}
  <p>All layers pass, but the total has only 0.78 points of room, down from 12.77% a year earlier: <strong>5 of 7</strong>. The board itself kept this year's dividend lower because capital was under stress. Watch this number every quarter.</p>
  <p><strong>Earnings record.</strong> Profit rose in each of the last five years: Rs 177, 254, 336, 370, 484 and 508 crore (FY 2077/78 to 2082/83). <strong>5 of 5.</strong> Bad loans (NPL) are just <strong>0.50%</strong> of loans, against 5.56% for all commercial banks, and the bank has set aside about three times the bad loans as provisions. The credit-to-deposit (CD) ratio is 75.43%, far below NRB's 90% ceiling.</p>
  <p><strong>Financial strength: {E["dims"]["fin"]} of 20.</strong></p>

  <h3>Step 6: Is it a good business?</h3>
  <ul>
    <li><strong>Moat</strong> (what protects the business from rivals): full marks need proof. Everest's ROE beat the median bank in 4 of the last 5 years, and its NPL was the lowest or second-lowest of all commercial banks every year. The early years use a rougher industry average, so <strong>8 of 8</strong> is <em>estimated</em> (<a href="chapters/ch-64a-two-banks-scored.html">Chapter 64A</a>).</li>
    <li><strong>Concentration.</strong> The rule wants the biggest loan sector's share. We could not read it. What we could read: the top 20 borrower groups hold <strong>30.51%</strong> of all loans. That is a lot of eggs in 20 baskets. <strong>2 of 7</strong> (unverified).</li>
    <li><strong>Growth.</strong> CAGR means the average yearly growth over several years. EBL's loans grew 12.82% a year from mid-July 2021 to mid-July 2026; all commercial banks grew 7.30%. Growing much faster than the system can mean winning customers, or lending too easily. The rule gives <strong>5 of 8</strong> for a gap of 5–10 points. EPS (profit per share, on the same share count) rose every year: <strong>7 of 7</strong>.</li>
    <li><strong>Dividends.</strong> Real cash every year for five years. But the cash paid was only 18–37% of profit, under the preferred 30–70% in three years: <strong>4 of 6</strong>. The source is ordinary profit: <strong>4 of 4</strong>.</li>
    <li><strong>Liquidity.</strong> Rs 2.46 crore traded a day, every day, and 40.77% held by the public: <strong>10 of 10</strong>.</li>
  </ul>
  <p><strong>Evidence grade: {E["grade"]}.</strong> Six parts worth {E["flaggedPts"]} points rest on figures that public pages do not fully show: pledged shares, the latest audit opinion, all filing dates, locked-in shares, the early years of the moat test, and the loan split by sector. Over 20 points makes grade D. The score is then <strong>provisional</strong>, like a doctor's report that says "subject to the blood test". For a first purchase, the checklist's answer to grade D is <strong>Not enough evidence</strong>.</p>

  <h3>Step 7: Is today's price sensible?</h3>
  <p>We compared EBL with all <strong>19 listed commercial banks</strong>, on prices from 30 November and 1 December 2026, using the trailing twelve months' earnings (TTM: the last four quarters added together) and the latest book value.</p>
  {table(["", "EBL", "Median of the banks", "EBL ÷ median", "Points"], [
      ["P/E (price ÷ yearly profit per share)", "718 ÷ 35.70 = 20.11", "19.56 (18 banks with a profit)", "1.03", "6 of 8"],
      ["P/B (price ÷ book value per share)", "718 ÷ 243.01 = 2.95", "1.57 (all 19 banks)", "1.88", "1 of 7"],
  ])}
  <p><strong>Valuation: {E["dims"]["val"]} of 15.</strong> On earnings EBL looks like other banks. On book value it costs almost twice as much. A better business deserves a higher price, but how much higher? The <strong>justified P/B</strong> answers that: (ROE − growth) ÷ (cost of equity − growth). The Canon uses a 12% cost of equity for banks (the return shareholders need for the risk).</p>
  {table(["Case", "ROE", "Growth for ever", "Justified P/B", "Value a share"], [
      ["Bear (things get worse)", "12%", "5%", "1.00×", "Rs 243"],
      ["Base", "14.5%", "6%", "1.42×", "<strong>Rs 344</strong>"],
      ["Bull (things go well)", "16%", "7%", "1.80×", "Rs 437"],
  ])}
  <p>As a cross-check, <a href="chapters/ch-64a-two-banks-scored.html">Chapter 64A</a>'s residual-income model, a different method, gives about Rs 330 at the same 12% cost of equity. Even the bull case is well below Rs 718. To justify Rs 718 the bank would need to grow about <strong>10.7% a year for ever</strong> while keeping a 14.5% ROE. That is a very hopeful assumption.</p>

  <h3>The Canon Score: {E["total"]} (Strong, provisional)</h3>
  {table(["Part", "Points", "Why"], score_rows(E["parts"], ebl_notes))}
  <p>Business Quality {E["bq"]} of 75 + Share Attractiveness {E["sa"]} of 25 = <strong>{E["total"]}</strong>: the <strong>Strong</strong> band (70–84). No hard rule fires. Because the score is provisional, its position ceiling drops one band, to 1.5–3% of share money. <a href="chapters/ch-64a-two-banks-scored.html">Chapter 64A</a> scored Everest at 74 on 23 November 2026 from full-year figures; here, with the first-quarter reports and the board's stated reason for keeping profit, it is 76. <a href="canon-score-engine.html#load=real-ebl">Open these exact inputs in the Score Engine</a>.</p>

  <h3>Step 8: The three checks before any purchase</h3>
  {table(["Check", "Real figure", "Result"], [
      ["Price: at least 35% below our value", "Value Rs 344; most we may pay is 65% of that, <strong>Rs 224</strong>. Price Rs 718.", "<strong>Fails: Wait</strong>"],
      ["Earnings yield against fixed deposits", "35.70 ÷ 718 = 4.97%, against an average fixed-deposit rate of 4.95% at commercial banks", "About equal: no reward for the extra risk"],
      ["Is the sector overheated?", "Bank median P/E 19.6, against the 15–16 the book uses as the banks' long-run level (about 1.26×)", "Not overheated (under 1.5×), on an approximate base"],
      ["Own liquidity (Chapter 56)", "Ramesh's most, Rs 6,000 (3% of Rs 2 lakh), against Rs 1.7 crore traded a day", "Pass: he could sell in minutes"],
      ["Season", "Phase 3 needs a score of 70 or more; EBL scores 76", "Pass"],
  ])}
  {callout("Answer for Everest Bank: Not enough evidence, and the price says Wait", '<p>A well-run bank with clean loans and a strong score. But 35 points rest on figures we could not check, so for a first purchase the answer is <strong>Not enough evidence</strong>. And even with full evidence, the price fails: Rs 718 against a most-we-may-pay of <strong>Rs 224</strong>, so the next answer would be <strong>Wait</strong>. <strong>What would change it:</strong> reading the printed FY 2082/83 annual report (audit opinion, loan split by sector, shareholding note) to bring the unchecked points to 20 or fewer; then a price near Rs 224, or a value that rises because ROE stays high while capital is rebuilt. Ramesh buys none for now.</p>')}

  <h2 id="chcl">Company 2: Chilime Hydropower Company Limited (CHCL)</h2>
  <p>Chilime runs a 22.1 MW run-of-river plant on the Chilime Khola in Rasuwa. It has sold electricity since 25 August 2003. The Nepal Electricity Authority (NEA) owns 51% and is also its only buyer. <strong>How it earns money:</strong> the river turns its turbines, and NEA pays an agreed price for each unit, under a power purchase agreement (PPA).</p>
  <p><strong>What changed.</strong> On 26 August 2026 (Bhadra 10, 2083) a flash flood on the Bhotekoshi buried the plant's area in silt and boulders. Six employees died in the powerhouse. Generation has been <strong>completely stopped</strong> since that day. The government's preliminary estimate of Chilime's damage is <strong>Rs 7.13 arba</strong>. The company's Q1 report says it is pursuing an insurance claim, while a Ratopati report says NEA's destroyed projects, Chilime included, were not insured. No restart date has been given; the power producers' association says damaged plants could take about two years to rebuild. The checklist says to re-score at once after "a disaster at a plant". So we do.</p>
  {table(["Q1 (mid-July to mid-October)", "FY 2082/83", "FY 2083/84"], [
      ["Revenue (Rs crore)", "35.31", "11.43 (−67.6%)"],
      ["Net profit (Rs crore)", "20.58", "0.92"],
      ["EPS for the quarter (Rs)", "9.38", "0.39"],
      ["Share price", "Rs 475.10 on 25 August 2026", "Rs 329.90 on 1 December 2026 (−30.6%)"],
  ])}

  <h3>Steps 3 to 7, quickly</h3>
  <ul>
    <li><strong>Step 3 passes.</strong> It trades about Rs 2.2 crore a day on six-month averages (less since the flood), with 49% in public hands and no circuit trap or red-flag notice.</li>
    <li><strong>Step 4: {C["dims"]["gov"]} of 15.</strong> NEA's 51% has not changed. But NEA is both owner and only buyer, and most of the company's cash has been lent to its subsidiaries; the Q1 report says it will not come back soon. The pledge data could not be found (at most 4, estimated), and the audit opinion and the board make-up could not be read (two middle rows).</li>
    <li><strong>Step 5: {C["dims"]["fin"]} of 20.</strong> No interest-bearing debt (7 of 7). But ROE has averaged only 6.2% (1 of 8), and profit was flat or lower in three of the last five years (2 of 5). Profit (Rs crore, FY 2077/78 to 2082/83): 66.8, 75.4, 69.5, 67.9, 67.7, 72.0.</li>
    <li><strong>Step 6.</strong> One buyer means concentration scores 0, as for every Nepali hydropower company. Revenue grew just 0.69% a year in five years (3 of 8), because the river and the plant set a ceiling. Dividends had real cash every year (8 of 10).</li>
    <li><strong>Step 7.</strong> We compared Chilime with <strong>96 listed hydropower companies</strong> (70 with a profit). The sector is expensive: its median P/E is <strong>50</strong>, an earnings yield of only 2%. Chilime's P/B of 2.67 looks cheap against the median of 3.89, but its ROE is below the sector's, so the "discount" is not earned. Its P/E of 59.8 rests on profits made <em>before</em> the flood.</li>
  </ul>

  <h3>The Canon Score: {C["total"]} (Weak, watch list)</h3>
  {table(["Part", "Points", "Why"], score_rows(C["parts"], chcl_notes))}
  <p>Business Quality {C["bq"]} + Share Attractiveness {C["sa"]} = <strong>{C["total"]}</strong>, under 55: <strong>no new money</strong>. Evidence grade {C["grade"]}. <a href="canon-score-engine.html#load=real-chcl">Open these inputs in the Score Engine</a>.</p>

  <h3>Step 7's value estimate cannot be made</h3>
  <p>The checklist needs our own value estimate before any purchase. For Chilime today, the two biggest numbers in that estimate are unknown:</p>
  <ul>
    <li><strong>When will it earn again?</strong> No restart date. Every year without generation is a year of almost no revenue.</li>
    <li><strong>Who pays to rebuild?</strong> If Chilime pays the government's preliminary Rs 7.13 arba itself, with no insurance, that is about <strong>Rs 75 a share</strong>, 61% of its book value of Rs 123. If insurance pays, the cost could be small.</li>
  </ul>
  <p>A shopkeeper whose shop has collapsed cannot value the business from last year's sales. The honest answer is that we do not know yet.</p>
  {callout("Answer for Chilime: Not enough evidence", '<p>The evidence gate fails: no value estimate can be defended until the restart date, the rebuilding cost and the insurance answer are known. Even then, the score of 54 is under 55, and Phase 3 allows only 70 or more. <strong>A 30% fall is not, by itself, a reason to buy.</strong> Look again when the company publishes a restart plan and an insurance figure, and re-score with the first full quarter after generation resumes.</p>')}

  <h2 id="compare">Side by side</h2>
  {table(["", "Everest Bank (EBL)", "Chilime Hydropower (CHCL)"], [
      ["Price, date", "Rs 718, 30 Nov 2026", "Rs 329.90, 1 Dec 2026"],
      ["Canon Score", f'{E["total"]} (Strong, provisional)', f'{C["total"]} (Weak, watch list)'],
      ["Business Quality / Share Attractiveness", f'{E["bq"]} / {E["sa"]}', f'{C["bq"]} / {C["sa"]}'],
      ["Evidence grade (points unverified)", f'{E["grade"]} ({E["flaggedPts"]})', f'{C["grade"]} ({C["flaggedPts"]})'],
      ["Strongest point", "Clean loans (NPL 0.50%), ROE 15%", "No debt; dividends every year"],
      ["Weakest point", "Price: P/B 1.9× the sector; thin capital room", "Plant stopped by the flood; low ROE"],
      ["Our value estimate", "Rs 344 (bear 243, bull 437)", "Cannot be made yet"],
      ["Season (Phase 3 needs 70+)", "76: passes", "54: fails"],
      ["What stops the purchase", "Evidence grade D, then the price", "No value estimate possible, then score and season"],
      ["Answer", "<strong>Not enough evidence</strong> (then Wait on price)", "<strong>Not enough evidence</strong> (and no new money at 54)"],
  ])}
  <p><strong>Ramesh's decision.</strong> He buys neither. His Rs 50,000 for this season stays in a fixed deposit, and his monthly SIP keeps buying as before. Waiting is a decision too. Had he skipped the checklist, he might have bought Chilime because it "fell 30%", or Everest Bank because it is "a good bank". Both are real businesses; neither is offered at a price, or with evidence, that the Canon accepts today.</p>

  <h3>What to type into the checklist calculator</h3>
  {table(["Calculator box", "Everest Bank", "Chilime"], [
      ["Financial strength / Governance / Durability / Growth / Dividends", f'{E["dims"]["fin"]} / {E["dims"]["gov"]} / {E["dims"]["dur"]} / {E["dims"]["gro"]} / {E["dims"]["div"]}', f'{C["dims"]["fin"]} / {C["dims"]["gov"]} / {C["dims"]["dur"]} / {C["dims"]["gro"]} / {C["dims"]["div"]}'],
      ["Liquidity / Valuation", f'{E["dims"]["liq"]} / {E["dims"]["val"]}', f'{C["dims"]["liq"]} / {C["dims"]["val"]}'],
      ["Unverified parts (full points)", str(E["flaggedPts"]), str(C["flaggedPts"])],
      ["Share money / active part now", "200,000 / 50,000", "200,000 / 50,000"],
      ["20-day turnover / already in sector (with fund)", "17,000,000 / 40,000", "8,500,000 / 10,000"],
      ["Season / value / price", "Phase 3 / 344 / 718", "Phase 3 / (leave empty) / 329.90"],
  ])}
  <p>The <a href="first-purchase-checklist.html#calculator">checklist calculator</a> then gives the same answers: <em>Not enough evidence</em> for Everest Bank (35 unverified points make grade D) and for Chilime (its value-estimate gate is left unticked). Change Everest's unverified points to 20 or fewer and the calculator moves on to the price check: <em>Wait</em>, with Rs 223.8 as the most that would pass.</p>

  <h2 id="records">Decision records</h2>
  {table(["Record line", "Everest Bank (EBL)", "Chilime (CHCL)"], [
      ["Company and symbol", "Everest Bank Limited, EBL", "Chilime Hydropower Company Limited, CHCL"],
      ["Price and its date", "Rs 718, 30 November 2026", "Rs 329.90, 1 December 2026"],
      ["Score before any cap; hard rules", f'{E["total"]}; none fired', f'{C["total"]}; none fired'],
      ["BQ + SA = total; band; grade", f'{E["bq"]} + {E["sa"]} = {E["total"]}; Strong, provisional; D', f'{C["bq"]} + {C["sa"]} = {C["total"]}; Weak (watch list); C'],
      ["Value method; bear / base / bull; margin", "Justified P/B; Rs 243 / 344 / 437; price is 109% above base value", "None defensible yet (restart, cost and insurance unknown)"],
      ["Earnings yield vs deposits; overheating", "4.97% vs 4.95%; banks not overheated", "1.67% (pre-flood profits) vs 4.95%; sector P/E 50"],
      ["Days to sell, normal / stressed", "Under a day / under a day", "Under a day / under a day"],
      ["Sector exposure before and after", "Rs 40,000 in banks via the fund; unchanged", "Rs 10,000 in hydropower via the fund; unchanged"],
      ["Round-trip cost; holding period", "Not bought", "Not bought"],
      ["Answer", "<strong>Not enough evidence</strong>; then Wait on price", "<strong>Not enough evidence</strong>"],
      ["Amount; which limit binds", "Rs 0 (at most Rs 6,000 later: the band ceiling, one band down)", "Rs 0"],
      ["Main reason to buy", "Clean loans, steady profit growth, high ROE", "Long record and no debt, once running"],
      ["Main way this could fail", "Paying 2.95× book for 15% ROE; capital room under 1 point", "Long shutdown; rebuilding paid by shareholders"],
      ["What would prove me wrong", "ROE falls under 12%, or CAR nears 11%", "No restart plan by the next two quarters"],
      ["Why not the others", "Most banks are cheaper but weaker; none passes all checks", "Most hydropower trades at P/E near 50"],
      ["Sources and date checked", f"Listed below; checked {CHECKED}", f"Listed below; checked {CHECKED}"],
      ["Review date", "After the Q2 report (mid-January 2027 quarter end)", "When a restart plan or insurance decision is published, and after the Q2 report"],
  ], cls="figures decision-record")}

  <h2 id="lessons">Seven lessons from real data</h2>
  <ol>
    <li><strong>A good business is not a good purchase at any price.</strong> Everest Bank passed almost every quality check and still failed the price check by a wide margin.</li>
    <li><strong>A fall is not a discount.</strong> Chilime fell 30% because its plant stopped. The checklist asked what the business earns now, not what the price used to be.</li>
    <li><strong>"Cheap for the sector" can still be dear.</strong> Hydropower's median P/E of 50 means an earnings yield of about 2%, under the fixed-deposit rate.</li>
    <li><strong>Evidence decides whether you may act.</strong> Everest scores 76, but 35 of its points rest on things public web pages do not show. Most of them sit in the printed annual report and in CDSC records. Reading them is part of the work, not an extra.</li>
    <li><strong>One river is one risk.</strong> Chilime's other plants nearby were hit by the same storm. Diversification means different rivers, regions and businesses, not just different company names.</li>
    <li><strong>Check data sites against the filing.</strong> Websites copy figures wrongly. The company's own quarterly report is the source.</li>
    <li><strong>"Not now" is a full answer.</strong> Both answers here protect Ramesh's money and keep it ready for a better price.</li>
  </ol>

  <h2 id="method">How the numbers were worked out</h2>
  <ul>
    <li><strong>Peer medians.</strong> Price, trailing EPS and book value for every listed commercial bank (19) and hydropower company (96 with a filed statement) were read from NEPSE Trading's company pages on 1 December 2026. The P/E median leaves out loss-makers; the P/B median keeps every company with positive book value. Download the tables: <a href="data/real-example-bank-peers.csv">banks</a>, <a href="data/real-example-hydro-peers.csv">hydropower</a>. A few hydropower companies may still be building their plants; the median barely moves if they are removed.</li>
    <li><strong>Turnover.</strong> Everest's figure is the Canon's own calculation from daily NEPSE data (<a href="chapters/ch-64a-two-banks-scored.html">Chapter 64A</a>). Chilime's is six-month average volume × the 180-day average price, an estimate; the Canon's full-year FY 2025/26 average for Chilime is Rs 2.34 crore. Both are far above the Rs 50 lakh line, so the estimate does not change any score.</li>
    <li><strong>Everest Bank's EPS series</strong> is each year's profit ÷ today's 14.41 crore shares, so bonus shares do not distort it. FY 2078/79 profit is the unaudited Q4 figure; the other years are audited.</li>
    <li><strong>Chilime's FY 2080/81 profit and revenue</strong> were worked back from the next year's growth rates (up 0.16% and 0.81%). Its FY 2080/81 closing equity is estimated from the year before plus profit, less the cash dividend.</li>
    <li><strong>Loan growth</strong> compares Everest Bank's net loans with NRB's total loans and advances of all commercial banks, mid-July 2021 to mid-July 2026.</li>
  </ul>

  <h2 id="sources">Sources (checked {CHECKED})</h2>
  <ul class="rx-sources">
    <li>Everest Bank, <a href="https://everestbankltd.com/financial-reports/1st-quarterly-financial-report-of-fiscal-year-2083-84/">Q1 FY 2083/84 financial report</a>, <a href="https://everestbankltd.com/financial-reports/capital-adequacy-table-1st-quarter-ashwin-2083-of-fy-2083-84/">capital adequacy table</a> and <a href="https://everestbankltd.com/financial-reports/disclosure-under-basel-iii-1st-quarter-ashwin-2083-84/">Basel III disclosure</a>.</li>
    <li>Everest Bank, <a href="https://everestbankltd.com/financial-reports/32nd-annual-report-2025-2026/">32nd Annual Report, FY 2082/83</a>; <a href="https://everestbankltd.com/wp-content/uploads/2025/08/4th-Quarterly-Financial-Report-of-Fiscal-Year-2081-82.pdf">Q4 FY 2081/82</a> and <a href="https://everestbankltd.com/wp-content/uploads/2024/08/4th-Quarterly-Financial-Report-of-Fiscal-Year-2080-81.pdf">Q4 FY 2080/81</a> reports.</li>
    <li>Everest Bank dividends and shares: <a href="https://sharehubnepal.com/company/EBL/dividend-history">ShareHub dividend history</a>; <a href="https://www.sharesansar.com/newsdetail/everest-bank-approves-15-dividend-at-its-32nd-agm-2026-10-01">32nd AGM</a>; <a href="https://www.sharesansar.com/newsdetail/8810826-promoter-shares-of-everest-bank-ebl-converted-to-ordinary-shares-2021-02-24">2021 promoter-share conversion</a>; <a href="https://www.sharesansar.com/announcementdetail/everest-bank-limited-has-posted-a-net-profit-of-rs-254-billion-and-published-its-4th-quarter-company-analysis-of-the-fiscal-year-207879-2022-07-28">FY 2078/79 Q4 profit</a>.</li>
    <li>Chilime: <a href="https://nepsetrading.com/announcements/chilime-hydropower-company-1st-quarter-financial-statement">Q1 FY 2083/84 statement</a>; <a href="https://nepsetrading.com/announcements/chilime-hydropower-fourth-quarter-financial-statement">Q4 FY 2082/83 statement</a>; ShareSansar Q4 reports for <a href="https://www.sharesansar.com/newsdetail/chilime-hydropower-reported-incline-in-net-profit-by-1493-to-stand-at-rs-767-crores-in-q4-hows-the-overall-profitability-2022-08-15">FY 2078/79</a>, <a href="https://www.sharesansar.com/newsdetail/chcl-earns-rs-6945-crores-until-q4-of-fy-79-80-attributes-decline-in-net-profits-to-decreased-water-flow-in-river-2023-08-14">FY 2079/80</a> and <a href="https://www.sharesansar.com/newsdetail/chilime-hydropower-records-rs-72-crore-q4-profit-as-revenue-grows-372-2026-08-11">FY 2082/83</a>; <a href="https://nepsetrading.com/news/chilime-hydropower-sees-revenue-and-profit-growth-eps-falls">FY 2081/82</a>; <a href="https://sharehubnepal.com/company/CHCL/dividend-history">dividend history</a>.</li>
    <li>The flood: <a href="https://english.onlinekhabar.com/damaged-hydropower-projects-rebuild-wait.html">OnlineKhabar, 4 November 2026</a>; <a href="https://english.onlinekhabar.com/flood-hydropower-public-investments.html">OnlineKhabar, 20 September 2026</a>; <a href="https://english.ratopati.com/story/81660/trillions-of-rupees-lost-while-saving-premiums-floods-teach-nea-a-costly-lesson">Ratopati, 30 September 2026</a>; <a href="https://nepsetrading.com/blog/natural-disaster-strikes-chilime-hydropower-production-halt-plunges-revenue">NEPSE Trading</a>.</li>
    <li>NRB: <a href="https://www.nrb.org.np/contents/uploads/2026/08/Asar_2083_Publish-1.pdf">Banking &amp; Financial Statistics, mid-July 2026</a>; <a href="https://nrb.org.np/bfr/2078-03-mid-jul-2021">mid-July 2021</a>; <a href="https://www.nrb.org.np/contents/uploads/2026/08/Current-Macroeconomic-and-Financial-Situation-English-2.pdf">Current Macroeconomic and Financial Situation, FY 2025/26</a>; the season reading in <a href="chapters/ch-0-3-liquidity-regimes.html">Chapter 0.3</a>.</li>
    <li>Prices and peer figures: NEPSE Trading company pages, for example <a href="https://nepsetrading.com/stockanalysis/tearsheet/EBL">EBL</a> and <a href="https://nepsetrading.com/stockanalysis/tearsheet/CHCL">CHCL</a>; commercial-bank Q1 overview from <a href="https://www.sharesansar.com/newsdetail/unveiling-q1-208384-a-comprehensive-analysis-of-leading-commercial-banks-and-key-financial-insights-2026-11-03">ShareSansar</a>.</li>
  </ul>

  <h2 id="nepali">नेपालीमा छोटो सार</h2>
  <p>यो पृष्ठमा दुई वास्तविक कम्पनी, एभरेष्ट बैंक र चिलिमे हाइड्रोपावरलाई पहिलो खरिद चेकलिस्टका आठै चरणबाट जाँचिएको छ। एभरेष्ट बैंक राम्रो बैंक हो: खराब कर्जा ०.५० प्रतिशत, नाफा हरेक वर्ष बढेको र स्कोर ७६ छ। तर ३५ अङ्क सार्वजनिक रूपमा जाँच्न नसकिने तथ्यमा आधारित भएकाले पहिलो खरिदका लागि उत्तर "प्रमाण अपुग" हो। प्रमाण पुगे पनि अहिलेको मूल्य रु ७१८ हाम्रो अनुमानित मूल्य रु ३४४ भन्दा धेरै माथि भएकाले त्यसपछिको उत्तर "पर्खनुहोस्" हुन्छ। चिलिमेको आयोजना २०८३ भदौ १० को बाढीले बन्द भएको छ। कहिले सुरु हुने, पुनर्निर्माणको खर्च कसले बेहोर्ने र बिमा मिल्ने हो कि होइन भन्ने थाहा नभएकाले उत्तर "प्रमाण अपुग" हो। सेयर ३० प्रतिशत घटेकै कारणले सस्तो भएको होइन।</p>

  <div class="chapter-nav">
    <a href="first-purchase-checklist.html">← Complete Checklist</a>
    <a href="canon-score-engine.html">Canon Score Engine →</a>
  </div>
</article>'''

    t = SRC.read_text(encoding="utf-8")
    title = "A Real Example: Two NEPSE Companies Through the Checklist"
    desc = ("The First Purchase checklist worked on two real NEPSE companies, Everest Bank and Chilime Hydropower, "
            "with published figures, peer medians, Canon Scores, value estimates and the final answer for each.")
    old_title = re.search(r"<title>(.*?)</title>", t).group(1)
    t = t.replace(old_title, html.escape(title, quote=False) + " — The Investor&#x27;s Canon")
    t = t.replace("Your First Share Purchase: An 8-Step Guide — The Investor's Canon", title + " — The Investor's Canon")
    od = re.search(r'<meta name="description" content="([^"]*)"', t).group(1)
    t = t.replace(od, html.escape(desc, quote=True))
    t = t.replace("investors-canon/first-purchase.html", "investors-canon/first-purchase-real-example.html")
    a = t.index('<article class="chapter'); b = t.index("</article>", a) + len("</article>")
    t = t[:a] + article + t[b:]
    style = ('<style>.rx-page .rx-flag{display:inline-block;margin-left:6px;padding:1px 7px;border-radius:999px;'
             'font:600 11px/1.6 var(--sans);background:color-mix(in srgb,var(--np-marigold) 22%,transparent);color:var(--ink)}'
             '.rx-page td{vertical-align:top}.rx-sources li{margin-bottom:8px}'
             '.rx-page p a,.rx-page li a,.rx-page td a{color:var(--np-sky);text-underline-offset:2px}</style>')
    t = t.replace("</head>", style + "\n</head>", 1)
    OUT.write_text(t, encoding="utf-8")
    print(f"first-purchase-real-example.html: EBL {got['ebl']['total']}, CHCL {got['chcl']['total']}")


if __name__ == "__main__":
    main()
