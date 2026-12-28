#!/usr/bin/env python3
"""Build investors-canon/how-the-canon-is-tested.html — the two questions every
reader should ask of the Canon ("Is it correct?" and "Does it work?"), the
ladder of tests ranked by strength, and every test run so far with its result.
    python3 tools/build-testing-page.py
Counts printed on the page (chapters re-checked, evidence-register rows, engine
test cases) are recomputed from the repository each time; the build stops if
they disagree with the sentences written below.
The page shell (header, footer, scripts) is copied from first-purchase.html.
"""
import csv, html, json, re, subprocess
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
ROOT = REPO / "investors-canon"
SRC = ROOT / "first-purchase.html"
OUT = ROOT / "how-the-canon-is-tested.html"
CHECKED = "2 December 2026 (16 Mangsir 2083)"

# ---- numbers printed on the page; the build stops if the repository disagrees
EXPECT = {"chapters": 122, "rechecked": 122, "first_check_only": 0, "first_check_vol3": 0, "first_check_vol4": 0,
          "register_rows": 577, "engine_cases": 106}


def counts():
    dates = {}
    for f in sorted((ROOT / "chapters").glob("ch-*.html")):
        m = re.search(r"Last verified\s*([^<]*)", f.read_text(encoding="utf-8"))
        n = int(re.match(r"ch-(\d+)", f.name).group(1))
        dates[f.name] = (n, m.group(1).strip() if m else "")
    first = {k: v[0] for k, v in dates.items() if v[1].startswith("29 Aug 2026")}
    vol = lambda k: 1 if k <= 23 else 2 if k <= 49 else 3 if k <= 82 else 4
    rows = 0
    for f in sorted((ROOT / "data").glob("evidence-register-*.csv")):
        rows += sum(1 for _ in csv.DictReader(l for l in f.open(encoding="utf-8") if not l.startswith("#")))
    cases = len(json.loads((ROOT / "data" / "canon-score-test-cases-v1.6.0.json").read_text(encoding="utf-8"))["cases"])
    test = subprocess.run(["node", str(REPO / "tools" / "test-canon-engine.js")], capture_output=True, text=True)
    if test.returncode != 0:
        raise SystemExit("STOP: engine tests fail:\n" + test.stdout)
    got = {"chapters": len(dates), "rechecked": len(dates) - len(first), "first_check_only": len(first),
           "first_check_vol3": sum(1 for k in first.values() if vol(k) == 3), "first_check_vol4": sum(1 for k in first.values() if vol(k) == 4),
           "register_rows": rows, "engine_cases": cases}
    if got != EXPECT:
        raise SystemExit(f"STOP: page text is out of date.\n expected {EXPECT}\n found    {got}")
    return got


def table(head, rows):
    th = "".join(f'<th scope="col">{h}</th>' for h in head)
    body = "\n".join("<tr>" + "".join(f"<td>{c}</td>" for c in r) + "</tr>" for r in rows)
    return f'<div style="overflow-x:auto;">\n<table class="figures">\n<thead><tr>{th}</tr></thead>\n<tbody>\n{body}\n</tbody>\n</table>\n</div>'


def callout(label, body):
    return f'<div class="callout"><span class="callout-label">{label}</span>{body}</div>'


def tag(kind):
    word = {"done": "Done", "part": "Partly", "started": "Started", "no": "Not yet", "fixed": "Fixed today"}[kind]
    return f'<span class="ct-tag ct-{kind}">{word}</span>'


C80 = "chapters/ch-80-calibrating-scoring-model.html"


def main():
    n = counts()
    ladder = [
        ("1", "<strong>Real results over several market cycles</strong>, after costs, against simple rivals", "The rules really earn more than simple methods", "Works", tag("no") + " One full NEPSE cycle takes about 4–7 years."),
        ("2", f'<strong>Frozen forward record.</strong> Scores locked today, judged later, pass and fail rules written first', "The score predicts a future no one had seen", "Works", tag("started") + f' Record 1: 19 banks frozen 17 Nov 2026, judged on or after 12 Nov 2027 (<a href="{C80}#lesson-80-9-a-forward-record-scores-frozen-on-17-november-2026">80.9</a>). Record 2: all commercial banks, to be frozen by 14 Jan 2027 (30 Poush 2083).'),
        ("3", "<strong>Independent repeat.</strong> Someone else reruns the published scripts, or uses different data", "The result is not the author's bias or one dataset's quirk", "Works", tag("no") + " Scripts and data are public, so anyone can now do it."),
        ("4", "<strong>Historical test with hypotheses written first</strong>", "A rule matches history, with less room to bend it", "Works", tag("done") + f' Twice: the liquidity rules (<a href="{C80}#lesson-80-11-back-testing-the-liquidity-rules-on-every-listed-share">80.11</a>) and the first valuation test (<a href="data/sensitivity-valuation-hypotheses-2026-12-02.txt">2 Dec 2026</a>).'),
        ("5", "<strong>Historical test judged with hindsight</strong>", "The rule is not obviously wrong", "Works", tag("done") + f' Banks at the 2021 peak (<a href="{C80}#lesson-80-7-the-first-real-test-scoring-the-banks-at-the-2021-peak">80.7</a>), cycle settings 2015–2026 (<a href="{C80}#lesson-80-8-testing-the-cycle-settings-quarter-by-quarter">80.8</a>), circuit chasing (<a href="chapters/ch-12-microstructure-failures.html">Chapter 12</a>).'),
        ("6", "<strong>Sensitivity test.</strong> Move each cut-off a little (ROE 12% to 11% or 13%) and see if the verdict flips", "The answer does not hang on one lucky number", "Works", tag("part") + f' Done for the bank tests on 2 Dec 2026 (<a href="{C80}#lesson-80-7-the-first-real-test-scoring-the-banks-at-the-2021-peak">80.7</a>, <a href="{C80}#lesson-80-9-a-forward-record-scores-frozen-on-17-november-2026">80.9</a>): both verdicts held. Not yet run on the cycle settings.'),
        ("7", "<strong>Blind case scoring.</strong> Score real companies before looking at what happened", "The method gives the same answer each time it is used", "Both", tag("done") + f' Four situations (<a href="{C80}#lesson-80-3-three-real-situations-scored-blind">80.3</a>), EBL and NICA (Chapter 64A), EBL and Chilime (<a href="first-purchase-real-example.html">real example</a>).'),
        ("8", "<strong>Consistency check.</strong> Do the chapters, checklist and engine all say the same thing?", "No rule contradicts another", "Correct", tag("fixed") + ' A rules audit on 1 Dec 2026 found 14 contradictions or outdated rules and fixed them; the 6 judgement calls were decided on 2 Dec 2026 (<a href="data/rules-audit-2026-12-01.csv">audit log</a>).'),
        ("9", "<strong>Calculation tests.</strong> The engine matches the hand-worked answers", "The arithmetic is right", "Correct", tag("done") + f' {n["engine_cases"]} of {n["engine_cases"]} <a href="data/canon-score-test-cases-v1.6.0.json">published test cases</a> pass, plus a pledging check; the website engine and the Python reference agree.'),
        ("10", "<strong>Fact check against primary sources</strong> (NRB, SEBON, NEPSE, IRD)", "Every number is true and dated", "Correct", tag("done") + f' All {n["rechecked"]} of {n["chapters"]} chapter pages re-checked since November 2026 (the last 45 line by line on 2 Dec 2026). New errors can still turn up; report them.'),
        ("11", "<strong>Reader test.</strong> Can a new investor use the checklist and reach the same answer?", "The book teaches clearly", "Correct", tag("no")),
        ("12", "<strong>Expert opinion</strong>", "Someone respected agrees", "Neither, on its own", tag("part") + f' Outside reviews, including AI reviews, were used to find mistakes; no named expert has reviewed the whole book. <a href="{C80}#lesson-80-10-two-standards-of-proof-the-validation-protocol">80.10</a> says approval is not proof anyway.'),
    ]

    scoreboard = [
        (f'<a href="{C80}#lesson-80-7-the-first-real-test-scoring-the-banks-at-the-2021-peak">Bank score at the 2021 peak</a>', "24 banks scored as of 19 Aug 2021", "Highest-scoring third fell 41% by the end of 2022; lowest-scoring third fell 26%. No reliable link over five years.", "Failed. The score is not a crash shield; Growth and Valuation rules were changed (version 1.2), but that change is unproven."),
        (f'<a href="{C80}#lesson-80-8-testing-the-cycle-settings-quarter-by-quarter">Cycle settings (four phases)</a>', "44 NRB quarter-end readings, 2015–2026", "Rs 100 became Rs 275, against Rs 229 fully invested. Crash loss of 16% instead of 36% in 2021–22. Missed the 2016–18 fall.", "Helped, with hindsight. One crash caught, one missed."),
        ('<a href="chapters/ch-12-microstructure-failures.html">"Do not chase circuits"</a>', "145 three-day upper-circuit runs, 2015–2026", "A month later the median share was about 4.5% lower and 62% were down.", "Supported. Buying after three upper circuits is a coin toss with a heavy downside."),
        (f'<a href="{C80}#lesson-80-11-back-testing-the-liquidity-rules-on-every-listed-share">Liquidity score (Dimension 3)</a>', "301 shares, 1,707 share-years, 2012–2025", "Sorts shares by how fast you can sell. Busy shares did not fall less.", "Supported for speed. Not a safety score."),
        (f'<a href="{C80}#lesson-80-11-back-testing-the-liquidity-rules-on-every-listed-share">ADV rule (Chapter 56)</a>', "21,763 share-months, 2012–2026", "Sold within 5 days only 39% of the time; within 10 days, 80%.", "Failed its 5-day promise. Now described as a 10-day exit; a quarter of the average is being tested for 5 days."),
        (f'<a href="{C80}#lesson-80-7-the-first-real-test-scoring-the-banks-at-the-2021-peak">Sensitivity of the 2021 bank test</a>', "10,012 versions of the score, 24 banks", "The crash link stayed negative in every version; the five-year link stayed weak.", "Robust. The 2021 failure was not bad luck with cut-offs."),
        ('<a href="chapters/ch-66-using-canon-score-portfolio.html">35% margin of safety on banks</a>', "26, 24 and 19 banks, 2020, 2021 and 2026", "No bank qualified at any cost of equity from 10% to 14% with any margin from 20% to 35%; prices imply about 7–8% for the typical bank.", "Decided 2 Dec 2026: keep 12% (provisional, with 10–14% shown) and 35%. In practice the rule has never let a bank through; next check uses ROE averaged over a cycle."),
        ('<a href="chapters/ch-66-using-canon-score-portfolio.html">Cheap on P/B</a>', "Banks, Aug 2020 and Aug 2021", "Cheaper half rose 111% vs 62% from 2020; no difference from 2021.", "Mixed. Two dates only."),
        (f'<a href="{C80}#lesson-80-9-a-forward-record-scores-frozen-on-17-november-2026">Forward Record 1</a>', "19 banks, frozen 17 Nov 2026", "Not known yet.", "Judged on or after 12 Nov 2027."),
    ]

    nextsteps = [
        ("By 14 Jan 2027 (30 Poush 2083)", 'Freeze Record 2: every commercial bank, all seven dimensions, rubric version labelled. The method was fixed on 2 December 2026 (<a href="data/record-2-preregistration-2026-12-02.txt">method</a>, <a href="data/record-2-gaps.csv">evidence still to collect</a>, <a href="data/record-2-calendar-amendment-2026-12-24.txt">calendar correction</a>, <a href="data/primary-source-progress-2026-12-24.txt">source audit</a>).', "2"),
        ("December 2026 – November 2027", 'Test the quarter-of-average size for a 5-day exit on new monthly data (<a href="data/forward-tests-registered-2026-12-02.txt">FT-1</a>).', "2"),
        ("December 2026 – December 2027", 'Test whether positions sized by the Checklist 64B limit sell within ten trading days: pass at 80%, judged in December 2027 (<a href="data/forward-test-3-registered-2026-12-28.txt">FT-3</a>).', "2"),
        ("From the mid-January 2027 NRB reading", 'Run a candidate rule for leaving Phase 3 (Repair) in the shadow of the current rule; judged after at least eight quarters (<a href="data/forward-tests-registered-2026-12-02.txt">FT-2</a>).', "2"),
        ("Next", "Re-score the case studies worked in August 2026 (Chapters 83–93) and the Chapter 100 walkthrough under the current rubric, beside the old scores. The re-check of 2 Dec 2026 fixed their facts and sums but left the scores as they were.", "7–8"),
        ("Next", "Write and publish the rubric 1.7.0 package decided on 2 Dec 2026 (dividend payout on the year's own distributable profit; bank cost of equity 12% with a 10–14% range), with new test cases, then re-score Case Study 64A beside the old score.", "8–9"),
        ("Next", "Write a documented method for the bank cost of equity (NPR risk-free rate, equity, country and bank risk) and test the margin of safety with ROE averaged over a cycle.", "4–6"),
        ("Next", "Collect more years of book value per share (2016–2026), so the valuation tests have more than two dates; run the sensitivity check on the cycle settings.", "4–6"),
        ("Next", "Test the 35% margin of safety against what it costs: write the test first, then follow every bank the rule rejected against the fixed-deposit money kept instead.", "4"),
        ("Next", "Score the 2021 banks and Record 1 again with each underlying figure given one scoring home only, and compare the order with the current score (Chapter 64's shared-figure map).", "6"),
        ("Any time", "Invite readers to rerun the 80.11 script and to try the checklist on a company of their own.", "3, 11"),
        ("12 Nov 2027 onward", "Judge Record 1 by the rules written in Lesson 80.9 and publish the result, pass or fail.", "2"),
    ]

    article = f'''<article class="chapter first-purchase ct-page">
  <div class="chapter-kicker">Nepal Edition · How the Canon Is Tested · Checked {CHECKED}</div>
  <h1>Is the Canon Correct? Does It Work?</h1>
  <p class="fp-lead">Every investing book should face two questions. They sound alike, but they are different, and they need different tests. This page gives the honest answer to each today, ranks every kind of test from strongest to weakest, and lists every test the Canon has run, including the ones it failed.</p>

  <nav class="fw-jump" aria-label="On this page"><span class="fw-jump-label">On this page</span> <a href="#two">Two questions</a> <a href="#answers">Short answers</a> <a href="#ladder">The test ladder</a> <a href="#scoreboard">Every test so far</a> <a href="#fixed">Found and fixed</a> <a href="#next">Next tests</a> <a href="#you">What it means for you</a> <a href="#nepali">नेपालीमा</a></nav>

  <h2 id="two">Two questions, not one</h2>
  <ul>
    <li><strong>Is the book correct?</strong> This is the <em>textbook</em> question. Are the facts true, the sums right and the rules consistent? A school maths book can be perfectly correct.</li>
    <li><strong>Do the rules work?</strong> This is the <em>model</em> question. Do companies with higher Canon Scores really give better results, after costs, than simple rivals? A correct book can still teach rules that do not work.</li>
  </ul>
  <p>Think of a new rice seed sold in Chitwan. First you check the packet is honest: the right variety, the right weight. That is the "correct" question. Then you ask whether it gives a better harvest. You can sprout a few seeds in a tray, plant a test plot using last year's weather records, plant it next season when no one knows the weather, ask farmers in other districts to grow it, and finally watch real harvests for several years. Each step is harder to fool than the one before. The Canon is tested the same way.</p>

  <h2 id="answers">The short answers, today</h2>
  <div class="ct-answers">
    <div class="ct-answer">
      <div class="ct-q">Is the book correct?</div>
      <div class="ct-a">Checked page by page. Still open to correction.</div>
      <p>{n["rechecked"]} of the {n["chapters"]} chapter pages (the 121 chapters plus the Chapter 64A case study) were re-checked against primary sources from November 2026. The checks are recorded line by line in {n["register_rows"]} rows of public <a href="explore.html#data">evidence registers</a>: what was claimed, the source, and what was corrected. The Score Engine passes all {n["engine_cases"]} published test cases. The last 45 pages, which had carried only their first check of 29 August 2026, were read line by line on 2 December 2026. A full check is not a guarantee: new errors can still turn up, and the case-study scores from August 2026 have not yet been re-scored under the current rubric.</p>
    </div>
    <div class="ct-answer">
      <div class="ct-q">Do the rules work?</div>
      <div class="ct-a">Not proven yet.</div>
      <p>Some rules passed historical tests (do not chase upper circuits; the liquidity score as a measure of selling speed). Some failed (the 2021 bank score was not a crash shield; the ADV rule's 5-day promise). The cycle settings helped once and missed once. None of this is proof, because every test so far looked at the past. Proof can only come from frozen forward records; the first is judged in November 2027.</p>
    </div>
  </div>
  {callout("Until then", "<p>Every Canon Score in this book is a <strong>teaching result</strong>. It shows you what to look at and how to think. It cannot yet tell you what to buy. This is education, not investment advice, and the author is not a licensed investment adviser.</p>")}

  <h2 id="ladder">The test ladder, strongest first</h2>
  <p>The higher a test sits, the harder it is to fool, and usually the longer it takes. The column "Answers" shows which of the two questions each test can answer.</p>
  {table(["Rank", "Test", "What it proves", "Answers", "Canon status"], ladder)}
  <p>Levels 8 to 12 can show the book is <strong>correct</strong>. Only levels 1 to 6 can show the rules <strong>work</strong>. Level 7 sits between them. Why do backward-looking tests (levels 4 and 5) rank below forward ones? Because the people who wrote the rules already knew roughly what happened in NEPSE's past. It is like setting an exam after seeing the answers: even with the best intentions, the questions bend toward them. <a href="chapters/ch-79-backtesting-mindset.html">Chapter 79</a> explains this trap.</p>

  <h2 id="scoreboard">Every test so far, including the failures</h2>
  {table(["Test", "Data", "What happened", "Verdict"], scoreboard)}
  <p>A book that reports only its wins is selling, not teaching. Two of the first five finished historical tests failed, and the failures changed the book: the bank rules were rewritten (version 1.2) and the ADV rule is now described honestly as a 10-day exit. The sensitivity check of 2 December 2026 showed the bank failure was real, not bad luck with cut-offs, and the first valuation test found that the margin of safety, as the book computes it, has never let a bank through.</p>

  <h2 id="fixed">Found and fixed: the rules audit of 1 December 2026</h2>
  <p>Writing this page meant checking that the rules agree with each other (level 8). Every rule threshold was searched across all 130 pages and compared with the chapter that governs it, and every simple worked sum was recomputed by a script. The sums were clean. The rules were not: 14 problems were found and fixed. Six judgement calls were then decided with the author on 2 December 2026: three were applied at once (one PAR30 line for microfinance; 8 percent as the most you may buy into one share and 12 percent as the point to trim; a yearly review of the liquidity bands), two became forward tests, and one set the order for re-checking the remaining chapters. All 20 are listed in the <a href="data/rules-audit-2026-12-01.csv">audit log</a>. The most important:</p>
  <ul>
    <li><strong>Two exit rules that disagreed.</strong> Chapter 81 taught a mechanical price stop (sell at 15 percent below cost, 10 percent for thin shares), "supported" by a test on made-up prices. The First Purchase guide says a falling price alone starts a review, never an automatic sale. Made-up prices cannot support a rule, and in Chapter 81's own example the 10 percent trigger also fired on a locked lower-circuit day. Chapter 81 now says so and points to the guide's rule.</li>
    <li><strong>A pre-buy checklist looser than the book.</strong> Chapter 101 let a share through at fair value with no margin of safety, and suggested a minimum score of 60–65. The Canon needs a price at least 35 percent below value, and a score of 55 (70 in Phase 3). Fixed.</li>
    <li><strong>Portfolio limits that broke the book's own caps.</strong> Chapter 94's example held 55 percent in lenders against Chapter 61's 35 percent cap and suggested a 45 percent sector limit; Chapter 52 gave two different sector caps on the same page; Chapter 103 quoted Chapter 61 wrongly. Fixed.</li>
    <li><strong>Old scores with no warning.</strong> Eight case studies (Chapters 86–93) and the Chapter 100 walkthrough were worked in August 2026 under older rules. Each now carries a dated "Which rulebook?" note; the scores themselves were not changed.</li>
    <li><strong>An engine bug.</strong> When promoter pledging cannot be verified, the rules allow at most 4 of 6 points. The Score Engine said "at most 4" on screen but gave 2. Fixed, with a test that guards it, and logged as row 64-243 of the <a href="data/evidence-register-ch64.csv">Chapter 64 evidence register</a>. No published score changed.</li>
  </ul>
  <p><strong>Second pass, 2 December 2026: every formula and definition.</strong> All 316 formula statements on the site and all 346 glossary definitions were compared with standard finance practice and with the book's own Nepal conventions. The great majority are correct: P/E, P/B, ROE, CAR, NPL, TERP, CAGR, DCF, the dividend discount model, the justified P/B and the ADV arithmetic all match the standard forms, and every simple worked sum checks out. Nine problems were fixed; four small ones are left open for a source check. All 13 are in the <a href="data/formula-definition-audit-2026-12-02.csv">formula and definition log</a>. The most useful fixes: the justified P/E was recommended for hydropower even though it assumes profit grows forever while a hydropower licence ends; Chapter 57's free float disagreed with Chapter 64's; and a case study compared Chilime's P/E with a hydropower median of "high teens" when the measured median is about 50.</p>
  <p><strong>Third pass, 2 December 2026: Volume 4 line by line.</strong> Chapters 99 to 104 were read in full and every worked sum was recomputed. Most sums were right; the problems were rules that had drifted from the chapters that govern them, and stories that contradicted themselves. 28 fixes in all, and one wording question left open,, logged in <a href="data/volume4-recheck-round1-2026-12-02.csv">round 1</a> and <a href="data/volume4-recheck-round2-2026-12-02.csv">round 2</a>. Examples: a hydropower model charged NRs 60 million of royalty where the law gives about NRs 22 million; a performance table claimed a 42.6 percent year that its own cash flows did not support; a checklist said the Canon Score measures price momentum (it does not); and a tracker example said bonus shares raise a holding's weight, which the same chapter correctly says they do not.</p>
  <p><strong>Fourth pass, 2 December 2026: Volumes 1 to 3.</strong> First a machine sweep of all 86 pages: every simple worked sum, every link, every lesson reference, and every rule and rate that has changed in 2026 (the Monday-to-Friday week, the new capital gains tax, NRB's rates, the Canon's caps). It found one wrong reference and no stale rules. Then Chapters 54 to 58 were read line by line. Their sums were all right; the fixes were a wrong record-turnover day, out-of-date turnover figures, and an exit ladder that sold on price alone, against the Canon's own exit rule. All findings are in the <a href="data/volumes1-3-recheck-round1-2026-12-02.csv">Volumes 1 to 3 log</a>.</p>
  <p><strong>Fifth pass, 2 December 2026: the book's 55 original ideas.</strong> Each idea that is the Canon's own (not standard finance) was compared across every page, the Score Engine, the glossary, the checklist and the First Purchase guide. Most agree everywhere. Eight kinds of drift were fixed, across 13 pages: two chapters still taught per-share stop-losses as automatic sales; two gave looser limits than the Canon (10 to 20 percent a share; up to 35 or 40 percent a sector); five places still promised a 5-day ADV exit; a dividend chapter mixed two definitions of payout; two case studies had no note on the new score split; the First Purchase guide was unclear on grade D; and Chapter 80 used an old company count. See the <a href="data/original-ideas-consistency-check-2026-12-02.csv">log</a>.</p>
  <p><strong>Outside audit, 2 December 2026.</strong> An AI audit of the live book page made 22 claims. Each was checked: 9 led to fixes (the clearest: Chapter 64 did not say which "distributable profit" to use for the dividend payout, so two careful scorers could differ by 2 points; it now says to work both and score the lower), 2 were added as new tests, 2 remain open, and 9 were already handled or did not hold (for example, the Explore page was already current, and the cash paid with a bonus issue really is withheld for the bonus tax). See the <a href="data/external-audit-response-2026-12-02.csv">response log</a>.</p>
  <p><strong>Two decisions for rubric 1.7.0, 2 December 2026.</strong> The dividend payout will be measured against the year\'s own distributable profit, not the running total. Banks keep a 12% cost of equity as a provisional base, shown beside 10% to 14%, and the 35% margin of safety stays; the rate is never lowered just to let a bank through. Both are in the <a href="data/canon-score-1.7.0-decisions-2026-12-02.txt">decision register</a>; 1.6.0 stays in force until the 1.7.0 package is published and tested.</p>
  <p><strong>Sixth pass, 2 December 2026: the last 17 Volume 3 pages.</strong> Chapters 60, 61, 63 and 68 to 82 (Chapter 80 had already been re-checked) were read in full, and every worked sum was recomputed. 48 fixes in all, logged in <a href="data/volume3-recheck-first-check-pages-2026-12-02.csv">the Volume 3 log</a>. Most were drift from rules that changed in 2026: an exit test still promised a sale within a week when the back-test found about ten trading days; a rebalancing example and a lender cap that no longer matched the Canon\'s current limits; an insurance capital rule replaced by the new directive. Some were stories that did not add up: a liquidity case whose share counts did not match (Chapter 76), a backtest log that mixed English years with Nepali months (Chapter 79), and an exit table whose realistic loss was smaller than its paper loss (Chapter 81). A few were plain facts: a Nepali citizenship certificate does not expire, a cement company called listed is not yet listed, and a share must be bought early enough to settle (T+2) before book close. Every Volume 1 to 3 page has now had a second check.</p>
  <p><strong>Seventh pass, 2 December 2026: the last 28 Volume 4 pages.</strong> Chapters 84, 86 to 98 and 105 to 118 were read in full, and every worked sum was recomputed. 65 fixes in all, logged in <a href="data/volume4-recheck-first-check-pages-2026-12-02.csv">the Volume 4 log</a>. In the case studies most sums were right; the problems were stories that scored a decision with figures from after it (Chapters 87 and 88), a results half of the score given out of 40 instead of 60 (Chapters 91 to 93), dates that did not fit (Upper Tamakoshi shares could not be traded before March 2019; the record 1,209,357 tourist arrivals were for a fiscal year, not calendar 2025), and index levels that disagreed with Volume 1 (Chapters 90, 106 and 109). In the later chapters the most common fix was the circuit rule: several pages said a share at its limit stops trading, when on NEPSE it keeps trading at the limit. Every chapter page has now had a second check.</p>
  <p><strong>Eighth pass, 3 December 2026: Volume 1 read again, line by line.</strong> All 26 Volume 1 pages (Chapters 0.1 to 0.3 and 1 to 23) were read in full a second time, every worked sum was recomputed, and dated facts were re-checked where they had moved. 22 fixes on 15 pages, logged in <a href="data/second-read-vol1-2026-12-03.csv">the Volume 1 second-read log</a>. The biggest: the 2020 pandemic low was given as about 1,166 in April 2020, but NEPSE did not trade in April 2020 (it was shut from 22 March to 29 June, apart from two days in May); the low close was about 1,189 on 29 June. Other fixes made pages agree with each other: the interbank rate at NRB's 2.75 percent floor, out-of-hours orders within 15 percent of the previous close, the margin-loan cap history, hydropower lock-ins, and dates of NRB's October 2025 easing. Volumes 2 to 4 follow, one volume at a time.</p>
  <p><strong>Ninth pass, 3 December 2026: Volume 2 read again, line by line.</strong> All 26 Volume 2 pages (Chapters 24 to 49) were read in full a second time and every worked sum was recomputed, including the DCF, dividend-discount, hydropower cash-flow and bank-ratio examples. 17 fixes on 13 pages, logged in <a href="data/second-read-vol2-2026-12-03.csv">the Volume 2 second-read log</a>. The biggest: Chapter 38 said mutual fund payouts to individuals were tax-free, but 5 percent is withheld (commonly 15 percent for institutions), as Chapters 16 and 36 already said. Others made pages agree with each other or with their own tables: the financial sector is about half of NEPSE's market value, not two-thirds; NEPSE's P/E is about three and a half to four and a half times its neighbours', not two to five; the hydropower tariff seasons match Chapter 26; a closed-end fund example now sits inside the August 2026 range of discounts; and an unsourced bank story in Chapter 29 is now clearly marked as an illustration. Volumes 3 and 4 follow.</p>
  <p><strong>Tenth pass, 3 December 2026: Volume 3 read again, line by line.</strong> All 34 Volume 3 pages (Chapters 50 to 82, with 64a) were read in full a second time and every worked sum was recomputed, including the exit-rule price sequences, the calibration growth rates and the drift scorecard. 25 fixes on 14 pages, logged in <a href="data/second-read-vol3-2026-12-03.csv">the Volume 3 second-read log</a>. The biggest: the 2020 pandemic low was given as 1,166 in April 2020, but NEPSE did not trade in April 2020 and the low close was about 1,189 on 29 June 2020; Buffett's warning about expecting returns 'above the level of 25' percent had been printed as 125; and unconfirmed financial-literacy figures were replaced with the measured knowledge score. Others made pages agree with each other: T-bill yields now run 'roughly 1% to 6%', as the October 2026 auctions showed; NIC Asia is 'one of Nepal's largest' banks, not the largest; and rubric 1.6.0 is described, like 1.5.0, as having no out-of-sample record. The Volume 2 log also had one row saying NEPSE trades Sunday to Thursday; it now says Monday to Friday. Volume 4 follows.</p>
  <p><strong>Eleventh pass, 3 December 2026: Volume 4 read again, line by line.</strong> All 36 Volume 4 pages (Chapters 83 to 118) were read in full a second time and every worked sum was recomputed, including the eleven case-study scores, the hydropower model, the XIRR log and the portfolio tables. 21 fixes on 14 pages, plus one in Chapter 82, logged in <a href="data/second-read-vol4-2026-12-03.csv">the Volume 4 second-read log</a>. The biggest: Chapters 90 and 106 still gave the 2020 pandemic low as 1,166 in April 2020, when NEPSE did not trade that month and the low close was about 1,189 on 29 June 2020. Two changes made in the 2 December check were themselves wrong and have been reversed: the lending limit that bound in 2022 was the 90 percent CD ratio, not the old 85 percent CCD ratio (Chapter 0.2), and the worked memo company's market value is Rs 5.83 arba, not Rs 58.3 crore. Others made pages agree with each other: bank margin-loan limits sit with NRB and broker margin-trading rules with SEBON, in Chapters 107 and 110 as in Chapter 0.2; the 12 percent trim line is credited to Chapter 61; the budget on Jestha 15 comes about seven weeks before the fiscal year starts; and Part XVI is called by its real name. With this pass, all four volumes have been read line by line twice.</p>
  <p><strong>Twelfth pass, 3 December 2026: an outside review checked.</strong> An AI-written outside review of the book made 25 specific points. Each was checked against the site and against official or news sources. Seven held and were fixed, ten did not hold, and eight are questions of method or advice left to the author; all 25 are in <a href="data/outside-review-check-2026-12-03.csv">the outside-review log</a>. The biggest fix: Chapter 13 called the Rs 100 face value a legal standard, but the Companies Act 2063 (Section 27(2)) sets a public company's face value at Rs 50 or a higher amount divisible by 10; Rs 100 is the usual practice. Chapter 9 now says NEPSE has no <em>working</em> market makers, since SEBON's 2064 regulation already provides for them. The liquidity back-test is now described as a constant-cost scenario, and the data index links validation protocol 1.1, which names rubric 1.6.0. Points that did not hold include the 20 percent close-out (the seller does pay the buyer) and the market pause (it is 15 minutes, not 5).</p>
  <p><strong>Thirteenth pass, 4 December 2026: the First Purchase guide checked.</strong> An outside audit of <a href="first-purchase.html">Your First Share Purchase</a> listed 48 items. Each was checked against the guide and Chapter 64's rulebook: 15 were fixed, 12 safe improvements were added that change no score, 10 were already in the guide, 3 were not errors, and 8 would change the rubric and are left for the author; all are in <a href="data/first-purchase-audit-check-2026-12-04.csv">the First Purchase audit log</a>. The most important: the worked example's only purchase, Hydro D, had a value of Rs 360 that its own made-up figures could not support. Built year by year, the value is about Rs 104, so the price check fails and the example now ends in Wait, with a correction note. The guide's short scoring tables now carry Chapter 64's missing conditions (revenue, EPS, dividend and earned-discount rules), and it now explains selling, whole-share quantities, room-left sizing and the order of the four answers.</p>


  <h2 id="next">Next tests, with dates</h2>
  {table(["When", "Test", "Ladder level"], nextsteps)}

  <h2 id="you">What this means for you</h2>
  <ul>
    <li><strong>Use the Canon as a textbook now.</strong> Its facts are dated and sourced, and its sums are tested. If you find a figure that disagrees with NRB, SEBON or NEPSE, trust the primary source and <a href="https://santoshkumaradhikari.com.np/">say so</a>.</li>
    <li><strong>Do not treat a high score as a promise.</strong> The 2021 bank test is the warning: the highest scores fell the most in the crash.</li>
    <li><strong>Check the dates.</strong> Each chapter shows when it was last verified. Every chapter page has now had at least one re-check since November 2026; if a figure has changed since its date, trust the primary source.</li>
    <li><strong>Test it yourself.</strong> The scripts and data are public. A rule you have checked yourself is worth more than one you were told to trust.</li>
  </ul>

  <h2 id="nepali">नेपालीमा छोटो सार</h2>
  <p>कुनै पनि लगानी पुस्तकलाई दुई प्रश्न सोध्नुपर्छ। पहिलो, किताब सही छ कि छैन: तथ्य, हिसाब र नियम ठीक छन् कि छैनन्। दोस्रो, नियमले काम गर्छ कि गर्दैन: बढी Canon Score भएका कम्पनीले साधारण विधिभन्दा राम्रो नतिजा दिन्छन् कि दिँदैनन्। पहिलो प्रश्नको उत्तर: सबै पृष्ठ जाँचिएका छन्, तर अझै गल्ती भेटिन सक्छ। १२२ वटै अध्याय पृष्ठ नोभेम्बर २०२६ देखि प्राथमिक स्रोतसँग फेरि जाँचिए; अन्तिम ४५ पृष्ठ २ डिसेम्बर २०२६ मा लाइन-लाइन पढिए। दोस्रो प्रश्नको उत्तर: अझै प्रमाणित भएको छैन। सर्किट पछ्याएर नकिन्ने नियम र कारोबारको अङ्क इतिहासमा ठीक देखिए। तर २०२१ को बैंक स्कोर र ADV नियमको ५ दिने वाचा असफल भए। साँचो प्रमाण अग्रिम रूपमा जमाइएका रेकर्डबाट मात्र आउँछ। पहिलो रेकर्डको नतिजा नोभेम्बर २०२७ मा आउनेछ। त्यसैले अहिलेसम्म हरेक स्कोर सिकाइका लागि हो, लगानी सल्लाह होइन। लेखक इजाजतप्राप्त लगानी सल्लाहकार होइनन्।</p>

  <div class="chapter-nav">
    <a href="index.html">← Contents</a>
    <a href="{C80}#lesson-80-11-back-testing-the-liquidity-rules-on-every-listed-share">Latest test: Lesson 80.11 →</a>
  </div>
</article>'''

    t = SRC.read_text(encoding="utf-8")
    title = "Is the Canon Correct? Does It Work?"
    desc = ("How The Investor's Canon is tested: the honest answer to whether the book is correct and whether its rules work, "
            "twelve kinds of test ranked by strength, and every test run so far, including the failures.")
    old_title = re.search(r"<title>(.*?)</title>", t).group(1)
    t = t.replace(old_title, html.escape(title, quote=False) + " — The Investor&#x27;s Canon")
    t = t.replace("Your First Share Purchase: An 8-Step Guide — The Investor's Canon", title + " — The Investor's Canon")
    od = re.search(r'<meta name="description" content="([^"]*)"', t).group(1)
    t = t.replace(od, html.escape(desc, quote=True))
    t = t.replace("investors-canon/first-purchase.html", "investors-canon/how-the-canon-is-tested.html")
    a = t.index('<article class="chapter'); b = t.index("</article>", a) + len("</article>")
    t = t[:a] + article + t[b:]
    style = ('<style>.ct-page p a,.ct-page li a,.ct-page td a{color:var(--np-sky);text-underline-offset:2px}'
             '.ct-page td{vertical-align:top}'
             '.ct-answers{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:16px;margin:20px 0}'
             '.ct-answer{background:var(--bg-card);border:1px solid var(--rule);border-top:4px solid var(--np-blue);border-radius:12px;padding:18px 20px}'
             '.ct-answer+.ct-answer{border-top-color:var(--np-crimson)}'
             '.ct-q{font:600 13px/1.4 var(--sans);letter-spacing:.04em;text-transform:uppercase;color:var(--ink-soft)}'
             '.ct-a{font-family:var(--display);font-size:24px;line-height:1.25;margin:6px 0 8px;color:var(--ink)}'
             '.ct-answer p{margin:0;font-size:16px}'
             '.ct-tag{display:inline-block;margin-right:4px;padding:1px 8px;border-radius:999px;font:600 11px/1.7 var(--sans);white-space:nowrap}'
             '.ct-done{background:color-mix(in srgb,var(--np-green) 22%,transparent);color:var(--ink)}'
             '.ct-fixed{background:color-mix(in srgb,var(--np-teal) 24%,transparent);color:var(--ink)}'
             '.ct-part,.ct-started{background:color-mix(in srgb,var(--np-marigold) 26%,transparent);color:var(--ink)}'
             '.ct-no{background:color-mix(in srgb,var(--np-crimson) 18%,transparent);color:var(--ink)}</style>')
    t = t.replace("</head>", style + "\n</head>", 1)
    OUT.write_text(t, encoding="utf-8")
    print(f"how-the-canon-is-tested.html written: {n}")


if __name__ == "__main__":
    main()
