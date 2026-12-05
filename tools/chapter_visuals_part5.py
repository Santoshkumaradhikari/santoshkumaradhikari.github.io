"""Part V visuals (Chapters 24-28: financial statements), used by build-chapter-visuals.py.

Every number here is taken from the chapter text; worked examples with imaginary
numbers say so.
"""


def build(V):
    cards, flow, figure, donut, compare = V.cards, V.flow, V.figure, V.donut, V.compare
    scale, lanes, timeline, decide, chip = V.scale, V.lanes, V.timeline, V.decide, V.chip

    def H2(n):
        return f'  <h2 id="lesson-{n.replace(".", "-")}-'

    # ------------------------------------------------------------ Chapter 24
    def ch24():
        tiers = cards(
            "Nepal's accounting rulebook in three tiers",
            "\"NFRS\" in Kathmandu usually means all three. Listed companies must use the full set.",
            [("NFRS proper", "~17", "standards matching IFRS 1 to IFRS 17"),
             ("Nepal Accounting Standards", "~24", "matching the older IAS 1 to IAS 41"),
             ("Interpretations", "Rulings", "settle unclear points"),
             ("Smaller private firms", "NFRS for SMEs", "a simpler set; watch unlisted sister companies")])
        when = timeline(
            "When Nepal's current rules started",
            "Dates from the Accounting Standards Board's table and the regulators.",
            [("1997 (2053 BS)", "ICAN set up under the Chartered Accountants Act."),
             ("Mid-July 2020", "NFRS 2018: most standards start (Shrawan 2077)."),
             ("Mid-July 2021", "NFRS 9 (financial instruments), NFRS 15 (revenue) and NFRS 16 (leases) start."),
             ("17 July 2024", "NFRS 17 (insurance contracts): the ASB's listed date."),
             ("Mid-2025", "NRB amends its NFRS 9 / ECL guideline; July 2025 guidance note on interest income."),
             ("FY 2082/83", "Listed insurers publish their first NFRS 17 accounts.")])
        stages = flow(
            "NRB's fixed rules for the three loan stages",
            "NFRS 9 sorts loans by how much their risk has grown; NRB ties the stages to days overdue.",
            [("Stage 1", "Current, or overdue up to one month."),
             ("Stage 2", "Overdue more than one month, up to three months."),
             ("Stage 3 (non-performing)", "Overdue more than three months; upgraded only after a period of regular payment.")],
            "Day-count cut-offs, the collateral cut (commonly about 25%) and the floor loss rate (commonly about 45%) change; check each bank's policy note.")
        dist = figure(
            "Reported profit is not the same as distributable profit",
            "Simplified, imaginary bank. Rs crore. Real banks also move money to smaller funds (staff training, CSR and others).",
            {"type": "hbars", "categories": ["Profit for the year", "Less: general reserve (20%)", "Less: regulatory reserve (paper gains)", "Left for dividends"], "values": [100, -20, -15, 65], "colors": [9, 2, 2, 1], "unit": "", "decimals": 0,
             "alt": "Profit Rs 100 crore; minus Rs 20 crore general reserve; minus Rs 15 crore regulatory reserve; Rs 65 crore left for dividends."},
            ["Step", "Rs crore"], [["Profit for the year (after tax and staff bonus)", "100"], ["General reserve, about 20% of profit", "−20"], ["Regulatory reserve: fair-value gains, deferred tax and similar", "−15"], ["Distributable profit", "65"]],
            "Source: an illustration of this lesson's rules. Read the statement of changes in equity for the real figures.")
        div = flow(
            "How a bank's dividend reaches you",
            "The board's proposal is not the final word.",
            [("1. Board proposes", "Cash, bonus or both, from distributable profit."),
             ("2. Disclosed at once", "Price-sensitive news; the share often moves."),
             ("3. NRB reviews", "Capital, bad loans and other measures must support it."),
             ("4. AGM approves", "Shareholders vote."),
             ("5. Book closure and payment", "Only now is it certain.")])
        five = flow(
            "The five-point check before any ratio",
            "Run it on every NEPSE annual report.",
            [("1. Audit opinion", "Clean, qualified, emphasis of matter or disclaimer?"),
             ("2. Key Audit Matters", "Impairment, valuation, related parties?"),
             ("3. Regulatory reserve (banks)", "Gap between reported and distributable profit."),
             ("4. Related-party note", "Check each name against the promoter list."),
             ("5. Accounting policies", "Compare with last year, word by word.")])
        return "ch-24-reading-financial-statements.html", [
            ("cv-24-tiers", "  <h3>Not every company follows the same rules", "before", tiers),
            ("cv-24-when", "  <h3>Why Nepal runs behind", "before", when),
            ("cv-24-stages", "  <h3>The regulatory reserve", "before", stages),
            ("cv-24-dist", "  <h3>Two more Nepali features", "before", dist),
            ("cv-24-div", "  <h3>Extra governance rules", "before", div),
            ("cv-24-five", "  <h3>3. The financial statements", "before", five),
        ]

    # ------------------------------------------------------------ Chapter 25
    def ch25():
        lev = cards(
            "Why a small loan loss is a big equity loss for a bank",
            "Loans of about eleven times equity, as in a typical Nepali bank.",
            [("Equity", "Rs 100", "the owners' cushion"),
             ("Loans", "Rs 1,100", "11 times equity"),
             ("Loans lose 2%", "−Rs 22", "2% × Rs 1,100"),
             ("Equity left", "Rs 78", "22% of the owners' money gone, before tax"),
             ("After 30% tax", "≈ Rs 85", "about 15% gone if the loss is deductible: 22 × 0.70")])
        prov = figure(
            "NRB's minimum provisions by loan class",
            "Percent of the loan set aside. Substandard, Doubtful and Loss are non-performing loans.",
            {"type": "hbars", "categories": ["Pass (up to 1 month overdue)", "Watchlist (1–3 months)", "Substandard (3–6 months)", "Doubtful (6–12 months)", "Loss (over 12 months)"], "values": [1, 5, 25, 50, 100], "colors": [9, 9, 2, 2, 2], "unit": "%", "decimals": 0,
             "alt": "Pass 1%, Watchlist 5%, Substandard 25%, Doubtful 50%, Loss 100%."},
            ["Class", "Overdue", "Minimum provision"], [["Pass", "up to 1 month", "1% (since March 2025)"], ["Watchlist", "1–3 months, or early warning signs", "5%"], ["Substandard", "3–6 months", "25%"], ["Doubtful", "6–12 months", "50%"], ["Loss", "over 12 months", "100%"]],
            "Source: NRB Unified Directives as given in this lesson. The pass rate has moved: 1.25% → 1.20% → 1.10% → 1.0%.", legend=[("Performing", 9), ("Non-performing", 2)])
        cap = cards(
            "How much capital a commercial bank must hold",
            "NRB's Basel III-based rules, as a share of risk-weighted assets.",
            [("Total capital minimum", "8.5%", "before the buffer"),
             ("Conservation buffer", "+2.5%", "on top"),
             ("Total to hold", "About 11%", "more for the largest banks"),
             ("Close to the floor?", "Little room", "rights issues, slower lending or dividend limits follow")])
        rev = figure(
            "Worked example: how a revaluation reserve changes the ratios",
            "Imaginary company: equity Rs 100 crore, of which Rs 30 crore is a land revaluation; profit Rs 12 crore; debt Rs 80 crore. No cash changed.",
            {"type": "hbars", "categories": ["ROE, reported", "ROE, cost basis", "Debt ÷ equity, reported", "Debt ÷ equity, cost basis"], "values": [12, 17.1, 80, 114.3], "colors": [9, 1, 9, 2], "unit": "%", "decimals": 1,
             "alt": "Return on equity 12% reported but 17.1% on cost-based equity; debt to equity 80% reported but 114% on cost-based equity."},
            ["Measure", "With revaluation (equity 100)", "Without (equity 70)"], [["Return on equity", "12 ÷ 100 = 12%", "12 ÷ 70 = 17.1%"], ["Debt ÷ equity", "80 ÷ 100 = 0.80×", "80 ÷ 70 = 1.14×"]],
            "Source: arithmetic for an imaginary company. Revaluation flatters debt ratios and book value, and lowers ROE, without a rupee of new cash.")
        hydro = timeline(
            "A hydropower balance sheet through its life",
            "What dominates the balance sheet at each stage.",
            [("Construction", "Capital work in progress, funded by project loans at 70:30 or 80:20 debt to equity."),
             ("Commercial operation", "Work in progress becomes fixed assets; depreciation begins."),
             ("Running years", "NEA receivables appear and swing with the seasons; read their ageing (0–3, 3–6 months, older)."),
             ("Watch", "Short-term loans funding long-lived assets: refinancing risk when banks tighten.")])
        check = flow(
            "The six-point balance-sheet check",
            "All six use only public reports.",
            [("1. Receivables vs revenue", "Growing faster means profit not yet cash."),
             ("2. Revaluation reserve", "As a share of equity; recompute ratios without it."),
             ("3. Contingent liabilities", "As a multiple of net worth, especially for related parties."),
             ("4. Loan quality (BFIs)", "Watchlist plus NPL over eight quarters; capital above the minimum."),
             ("5. Short-term debt share", "Of total borrowing."),
             ("6. Promoter holding", "Trend over four quarters.")])
        return "ch-25-balance-sheet.html", [
            ("cv-25-lev", "  <h3>Profit is easier to dress up", "before", lev),
            ("cv-25-prov", "  <h3>Why under-provisioning catches up", "before", prov),
            ("cv-25-cap", "  <h3>Finance companies, microfinance and insurers", "before", cap),
            ("cv-25-rev", H2("25.5"), "before", rev),
            ("cv-25-hydro", "  <h3>Manufacturing and trading: related parties and off-balance-sheet risks", "before", hydro),
            ("cv-25-check", "  <h3>How Sure Are We? Sorting the Claims in This Chapter", "before", check),
        ]

    # ------------------------------------------------------------ Chapter 26
    def ch26():
        susp = lanes(
            "Where a bank's interest income goes",
            "NRB's July 2025 guidance ties interest to each loan's NFRS 9 stage at the end of the last quarter.",
            [("Stage 1 and Stage 2 loans", chip("good", "Counted as due"), ["Pass, Watchlist and restructured loans still being repaid: interest is income as it falls due"], "Rising bad loans cut this stream automatically."),
             ("Stage 3 loans", chip("watch", "Suspense"), ["Substandard, Doubtful and Loss: interest goes to a suspense account and counts only when cash arrives"], "Like a shopkeeper's separate notebook for doubtful dues.")])
        season = donut(
            "The PPA year: eight wet months, four dry months",
            "Dry-season power earns a much higher rate, but a run-of-river plant makes most of its power in the wet months.",
            [("Wet season: Baisakh to Mangsir (mid-April to mid-December), lower rate", 8, 1), ("Dry season: Poush to Chaitra (mid-December to mid-April), higher rate", 4, 2)], "8 : 4", "months",
            ["Season", "Months", "Rate"], [["Wet (Baisakh–Mangsir)", "8", "Lower"], ["Dry (Poush–Chaitra)", "4", "Much higher"]],
            "Source: the PPA terms described in this lesson. Compare like quarters with like, never Asar with Magh.", unit="", decimals=0)
        dep = figure(
            "Same plant, two depreciation policies",
            "Imaginary Rs 300 crore plant. Yearly charge, Rs crore: physical life (40 years) against a 30-year concession term.",
            {"type": "bars", "categories": ["40 years", "30 years"], "values": [7.5, 10], "colors": [1, 2], "unit": "", "decimals": 1,
             "alt": "Rs 7.5 crore a year over 40 years against Rs 10 crore a year over 30 years."},
            ["Policy", "Years", "Yearly charge"], [["Property, plant and equipment", "40", "Rs 7.5 crore"], ["Service concession (IFRIC 12)", "30", "Rs 10 crore"], ["Difference in reported profit", "", "Rs 2.5 crore a year, same cash"]],
            "Source: arithmetic for an imaginary plant. Read the depreciation policy note before comparing hydropower P/E ratios.")
        ins = figure(
            "Worked example: an insurer's two results",
            "Imaginary non-life insurer, Rs crore. The insurance itself loses money; investments carry the profit.",
            {"type": "hbars", "categories": ["Net premium", "Net claims", "Commission and management expenses", "Underwriting result", "Investment income", "Profit before tax"], "values": [100, -65, -40, -5, 20, 15], "colors": [9, 2, 2, 2, 1, 1], "unit": "", "decimals": 0,
             "alt": "Net premium 100; claims −65; expenses −40; underwriting result −5; investment income +20; profit 15."},
            ["Line", "Rs crore"], [["Net premium", "100"], ["Net claims incurred", "−65"], ["Commission and management expenses", "−40"], ["Underwriting result", "−5 (combined ratio 105%)"], ["Investment income", "+20"], ["Profit before tax", "15"]],
            "Source: arithmetic for an imaginary insurer. Combined ratio = (claims + expenses) ÷ premium; above 100% means the insurance business loses money.")
        bonus = figure(
            "A 25% bonus: EPS falls, profit does not",
            "Imaginary company with a flat profit of Rs 2,500. EPS in Rs, before (100 shares) and after the bonus (125 shares).",
            {"type": "bars", "categories": ["100 shares", "125 shares"], "values": [25, 20], "colors": [9, 1], "unit": "", "decimals": 0,
             "alt": "EPS Rs 25 on 100 shares; Rs 20 on 125 shares after a 25% bonus; profit unchanged at Rs 2,500."},
            ["", "Shares", "Profit", "EPS"], [["Last year", "100", "Rs 2,500", "Rs 25"], ["After a 25% bonus", "125", "Rs 2,500", "Rs 20"], ["Ex-bonus price check", "Rs 500 ÷ 1.10 ≈ Rs 455 for a 10% bonus", "", ""]],
            "Source: the worked examples in this lesson. Restated EPS (NAS 33) divides last year's profit by the new share count.")
        flags = flow(
            "Seven ways an income statement is dressed up",
            "Most are within NFRS judgement; strip them out to find sustainable profit.",
            [("1. Delayed downgrades", "Weak loans kept in Watchlist; evergreening."),
             ("2. Provision smoothing", "Cheerier models or released provisions."),
             ("3. One-off income", "Non-banking asset sales, settlements in \"other income\"."),
             ("4. Long capitalisation", "Hydropower trial runs that never end."),
             ("5. Reserving assumptions", "Insurers' mortality, lapse or IBNR changes."),
             ("6. Timing of bonus and rights", "Dilution given less prominence."),
             ("7. Related-party deals", "Profit shifted around the group.")])
        return "ch-26-income-statement.html", [
            ("cv-26-susp", "  <h3>Fees and other income", "before", susp),
            ("cv-26-season", "  <h3>Royalty", "before", season),
            ("cv-26-dep", "  <h3>Finance cost", "before", dep),
            ("cv-26-ins", H2("26.5"), "before", ins),
            ("cv-26-bonus", "  <h3>Rights issues are different", "before", bonus),
            ("cv-26-flags", "  <h3>The three sectors side by side", "before", flags),
        ]

    # ------------------------------------------------------------ Chapter 27
    def ch27():
        sig = compare(
            "The four cash-flow signatures",
            "Read the three signs together. + is cash in, − is cash out.",
            [("Mature, self-funding", [("Operating", "+ (large)"), ("Investing", "− (modest)"), ("Financing", "− (repay, dividends)")], ""),
             ("Growing", [("Operating", "+ (rising)"), ("Investing", "− (heavy)"), ("Financing", "+ (new money)")], ""),
             ("Construction", [("Operating", "≈ 0"), ("Investing", "− (very heavy)"), ("Financing", "+ (strong)")], "Normal for hydropower being built."),
             ("Distressed", [("Operating", "− while profit holds"), ("Investing", "− or + (selling assets)"), ("Financing", "+ short-term plugs, or − if lenders refuse")], "")])
        rec = figure(
            "Himal Industries: from Rs 450 million of profit to Rs 225 million of cash",
            "An invented manufacturer. Rs million, in the order of the reconciliation.",
            {"type": "hbars", "categories": ["Net profit after tax", "Depreciation", "Provision for doubtful debts", "More money owed by customers", "More stock", "More supplier credit", "Interest income moved out", "Operating cash flow"],
             "values": [450, 180, 60, -320, -210, 90, -25, 225], "colors": [9, 1, 1, 2, 2, 1, 2, 9], "unit": "", "decimals": 0,
             "alt": "Profit 450, plus depreciation 180 and provisions 60, minus receivables 320 and inventory 210, plus payables 90, minus interest 25: operating cash 225."},
            ["Line", "Rs million"], [["Net profit after tax", "450"], ["Add: depreciation and amortisation", "+180"], ["Add: provision for doubtful debts", "+60"], ["Less: increase in receivables", "−320"], ["Less: increase in inventory", "−210"], ["Add: increase in payables", "+90"], ["Less: interest income moved to investing", "−25"], ["Operating cash flow", "225"]],
            "Source: the worked example in this lesson. Cash conversion = 225 ÷ 450 = 0.5.")
        conv = scale(
            "Cash conversion ratio: operating cash flow ÷ net profit",
            "Three-year average, for a non-financial company.",
            0, 1.3,
            [(0.25, "Weak <b>&lt;0.5</b>", False, "down"), (0.5, "Himal: <b>0.5</b>", True, "up"), (0.9, "Healthy <b>0.8–1.0+</b>", False, "down")],
            ("← Profit on paper", "Profit as cash →"),
            "Not for banks: their operating cash swings with deposits and loans (Lesson 27.5).")
        hyd = timeline(
            "A hydropower project's cash, stage by stage",
            "Four to seven years from financial closure to commercial operation.",
            [("Construction", "Operating ≈ 0; investing deeply negative; financing strongly positive (loans, equity, IPO)."),
             ("Commercial operation", "Operating cash should turn positive and settle near what capacity, river flow and PPA rates imply."),
             ("Dry months (Poush–Chaitra)", "Weak cash is normal; the same weakness in a monsoon quarter is a signal."),
             ("Red flag", "Debt still rising after the operation date with no matching operating cash.")])
        bank = lanes(
            "Why a bank's cash flow statement looks upside down",
            "Under NAS 7, operating activities are the main revenue-earning activities. For a bank, that is deposits and loans.",
            [("Factory", chip("neutral", "Textbook"), ["Operating: customers minus suppliers, staff, tax; investing: plant; financing: loans and shares"], "Cash conversion ratio works."),
             ("Bank", chip("watch", "Different"), ["Operating: change in deposits and loans, interest in and out; financing: debentures, rights money, dividends"], "Instead compare interest collected with interest booked.")])
        fcf = cards(
            "Two numbers from a three-line table",
            "Profit, operating cash flow and capital spending, from each audited annual report.",
            [("Cash conversion", "CFO ÷ profit", "below 0.5 for years: investigate"),
             ("Free cash flow", "CFO − capex", "positive and growing: self-funding"),
             ("Look back", "3–5 years", "one year proves little"),
             ("Sloan (1996)", "Accruals", "profit far ahead of cash tends to disappoint")])
        return "ch-27-cash-flow-statement.html", [
            ("cv-27-sig", H2("27.3"), "before", sig),
            ("cv-27-rec", "  <h3>Two Nepali wrinkles", "before", rec),
            ("cv-27-conv", H2("27.4"), "before", conv),
            ("cv-27-hyd", H2("27.5"), "before", hyd),
            ("cv-27-bank", "  <h3>Three better tests for banks", "before", bank),
            ("cv-27-fcf", "  <h3>Do not over-mechanise", "before", fcf),
        ]

    # ------------------------------------------------------------ Chapter 28
    def ch28():
        ever = flow(
            "Evergreening: how a bad loan learns to look good",
            "Like a cousin who borrows from you to repay what he already owes you.",
            [("1. Borrower stops paying", "Interest falls overdue."),
             ("2. Bank lends again", "A new facility, often to a related company."),
             ("3. New money pays old interest", "On paper, interest was \"received\"."),
             ("4. Loan stays performing", "No downgrade, no big provision, profit intact."),
             ("5. The truth", "No repayment came in, and the bank's exposure grew.")])
        cov = figure(
            "Worked example: a steady NPL ratio can hide falling cover",
            "Imaginary bank over three years. Provision coverage = provisions held ÷ non-performing loans.",
            {"type": "bars", "categories": ["Year 1", "Year 2", "Year 3"], "values": [90, 75, 60], "colors": [9, 2, 2], "unit": "%", "decimals": 0,
             "alt": "Provision coverage falling from 90% to 75% to 60% while the NPL ratio stays at 3%."},
            ["Year", "Loans (Rs arba)", "NPL ratio", "NPLs (Rs arba)", "Provisions (Rs arba)", "Coverage"],
            [["1", "100", "3%", "3.0", "2.7", "90%"], ["2", "120", "3%", "3.6", "2.7", "75%"], ["3", "140", "3%", "4.2", "2.5", "60%"]],
            "Source: arithmetic for an imaginary bank. Check this together with restructured loans and uncollected interest.")
        four = decide(
            "Four linked signs of evergreening",
            "No single ratio settles it; look at them together over several years.",
            [("<strong>Loans growing much faster than deposits and interest income?</strong>", chip("watch", "If yes"), "More reliance on roll-overs, especially in a few large groups."),
             ("<strong>Restructured loans rising while the NPL ratio is flat?</strong>", chip("bad", "If yes"), "Almost a textbook signature."),
             ("<strong>Interest receivable or suspense rising faster than interest income?</strong>", chip("watch", "If yes"), "Income on paper, not in cash."),
             ("<strong>Provision coverage falling as loans grow?</strong>", chip("bad", "If yes"), "Not keeping up with real credit risk.")],
            "NRB's own review of about ten major banks found credit risk under-reported: treat headline NPLs as a floor.")
        aud = scale(
            "Reading the audit opinion: from clean to no opinion",
            "Any departure from the standard clean wording is a deliberate signal.",
            -0.7, 4.7,
            [(0, "<b>Clean</b>", False, "down"), (1, "<b>Emphasis</b> of matter", False, "up"), (2, "<b>Qualified</b>", False, "down"), (3, "<b>Adverse</b>", False, "up"), (4, "<b>Disclaimer</b>", True, "down")],
            ("← Least concern", "Most serious →"),
            "A repeated emphasis on the same issue, or an auditor change outside the BAFIA rotation cycle right after a qualification, deserves a close look.")
        rpt = cards(
            "Checking a non-bank company's related parties",
            "Trace every named party against the promoter shareholding list and company records.",
            [("Terms missing", "Red flag", "a name without value or pricing basis"),
             ("Related receivables", "Growing faster", "than total receivables"),
             ("Guarantees", "For promoter firms", "should be in the contingent-liabilities note"),
             ("Direction flips", "Customer → creditor", "cash cycled round the group")])
        top = decide(
            "The checklist's \"High\" flags",
            "High means: demand better answers before investing, not proof of wrongdoing.",
            [("<strong>Restructured loans up, NPL ratio flat or falling</strong>", chip("bad", "High"), "Banks, development banks, finance companies."),
             ("<strong>Provision coverage falling while loans grow</strong>", chip("bad", "High"), "Five-year trend in the provision notes."),
             ("<strong>Related-party receivables outgrowing the total, terms undisclosed</strong>", chip("bad", "High"), "All listed companies."),
             ("<strong>Loans concentrated in a few large groups</strong>", chip("bad", "High"), "Large-exposure disclosure; registration checks."),
             ("<strong>Auditor changed outside the rotation cycle, vague reason</strong>", chip("bad", "High"), "Multi-year auditor history.")])
        return "ch-28-red-flags.html", [
            ("cv-28-ever", "  <h3>Interest capitalisation", "before", ever),
            ("cv-28-cov", H2("28.3"), "before", cov),
            ("cv-28-four", H2("28.3"), "before", four),
            ("cv-28-rpt", H2("28.4"), "before", rpt),
            ("cv-28-aud", "  <h3>Frequent auditor changes", "before", aud),
            ("cv-28-top", "  <h3>Two final habits", "before", top),
        ]

    return [ch24, ch25, ch26, ch27, ch28]
