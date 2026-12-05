"""Part I visuals (Chapters 1-6), used by build-chapter-visuals.py.

Every number here is taken from the chapter text or from investors-canon/data/;
each figure names its source.
"""
import csv


def build(V):
    """V is the build-chapter-visuals module (helpers and paths)."""
    cards, flow, figure, donut, compare, phases, sources = V.cards, V.flow, V.figure, V.donut, V.compare, V.phases, V.sources
    scale, lanes, timeline, decide, chip, mlabel = V.scale, V.lanes, V.timeline, V.decide, V.chip, V.mlabel
    data = {r["month"]: r for r in csv.DictReader((V.DATA / "regime-test-data-2015-2026.csv").open())}
    NRB = "Source: NRB, Current Macroeconomic and Financial Situation"
    CSVLINK = '<a href="/investors-canon/data/regime-test-data-2015-2026.csv">regime-test-data-2015-2026.csv</a>'

    # ------------------------------------------------------------ Chapter 1
    def ch1():
        glance = cards(
            "NRB's settings at a glance",
            "The numbers this chapter teaches you to read. Each is dated in the lessons below.",
            [("Policy rate", "4.25%", "since December 2025; unchanged in July 2026"),
             ("Corridor", "2.75–5.75%", "deposit facility floor to bank-rate ceiling"),
             ("CRR", "4%", "of deposits kept at NRB, earning nothing"),
             ("SLR", "12% / 10%", "commercial banks / development banks and finance companies"),
             ("CD ceiling", "90%", "commercial banks were at about 73% in mid-July 2026"),
             ("Import cover", "17.2 months", "mid-October 2026; NRB treats about 7 as adequate")])
        inputs = sources(
            "The five dials NRB reads before writing the statement",
            "With the latest reading for each, as of the NRB report published 19 November 2026.",
            [("Reserves and the balance of payments", "Measured in months of import cover.", "Now: 17.2 months (mid-October 2026)"),
             ("Inflation, compared with India's", "The rupee is pegged at Rs 1.60 to IRs 1, so Nepal imports India's money conditions.", "Now: 6.37% in Nepal; RBI repo raised to 5.50% (October 2026)"),
             ("Remittance growth", "Remittances fund much of the growth in bank deposits.", "Now: Rs 23.63 kharba in FY 2082/83; +27.2% in the first quarter of FY 2083/84"),
             ("Private-sector credit growth", "Compared with the growth of the economy.", "Now: 8.3% year on year (mid-October 2026)"),
             ("Bank health", "Bad-loan (NPL) ratios and capital adequacy.", "Now: NPL 5.82% for all BFIs (mid-October, preliminary)")])
        tight = compare(
            "The same statement in a tight year and an easy year",
            "Headline settings of two monetary policy statements, three years apart.",
            [("FY 2022/23 (2079/80): defending reserves", [("Policy rate", "Raised to 7.0%"), ("CRR", "Raised from 3% to 4%"), ("Credit growth ceiling", "12.6%, cut from 19%"), ("Inflation", "Had jumped from about 4.4% to 8.6%"), ("Import cover", "Below NRB's 7-month line")], ""),
             ("FY 2025/26 (2082/83): encouraging credit", [("Policy rate", "4.5%, then 4.25% (December 2025)"), ("CRR", "Kept at 4%"), ("Credit growth projection", "About 12%"), ("Inflation ceiling", "5%"), ("Growth assumed", "6%")], "")],
            "Source: NRB monetary policy statements for FY 2022/23 and FY 2025/26, as summarised in this lesson.")
        q = ["2022-07", "2022-10", "2023-01", "2023-04", "2023-07", "2023-10", "2024-01", "2024-04", "2024-07", "2024-10",
             "2025-01", "2025-04", "2025-07", "2025-10", "2026-01", "2026-04", "2026-07", "2026-10"]
        pol = [7.0] * 4 + [6.5] * 2 + [5.5] * 2 + [5.0] * 4 + [4.5] * 2 + [4.25] * 4
        ceil = [8.5] * 4 + [7.5] * 2 + [7.0] * 2 + [6.5] * 4 + [6.0] * 2 + [5.75] * 4
        floor = [5.5] * 4 + [4.5, None] + [3.0] * 6 + [2.75] * 6
        ib = [float(data[m]["ib"]) if m in data else 2.75 for m in q]
        corr = figure(
            "The corridor came down, and the interbank rate fell through its floor",
            "NRB's corridor and the interbank rate at each quarter-end, mid-July 2022 to mid-October 2026. A setting announced in a July policy is shown from that July's reading; the floor in mid-October 2023 is left blank because the date of its cut to 3% is not given here. In mid-October 2022 the interbank rate touched the 8.5% ceiling; since 2025 it has sat on or below the floor.",
            {"type": "lines", "x": q, "alt": "Corridor ceiling, policy rate and floor stepping down from 8.5, 7 and 5.5 percent in 2022 to 5.75, 4.25 and 2.75 percent in 2026, with the interbank rate falling from 8.5 percent to the floor.",
             "panels": [{"title": "Percent a year", "unit": "%", "zero": True, "decimals": 2, "series": [
                 {"name": "Ceiling (bank rate)", "short": "Ceiling", "values": ceil, "c": 9, "step": True},
                 {"name": "Policy rate", "short": "Policy", "values": pol, "c": 1, "step": True},
                 {"name": "Floor (deposit facility)", "short": "Floor", "values": floor, "c": 9, "step": True},
                 {"name": "Interbank rate", "short": " ", "values": ib, "c": 2}]}]},
            ["Quarter", "Ceiling %", "Policy rate %", "Floor %", "Interbank %"],
            [[mlabel(m), c, p, ("—" if f is None else f), i] for m, c, p, f, i in zip(q, ceil, pol, floor, ib)],
            f"Source: corridor settings from the table above; interbank rate from NRB's Current Macroeconomic and Financial Situation reports, compiled in {CSVLINK} (mid-October 2026 from the November 2026 report).",
            legend=[("Policy rate", 1), ("Interbank rate", 2), ("Ceiling and floor", 9)])
        ratios = cards(
            "What happens to Rs 100 of new deposits at a commercial bank",
            "The reserve rules come off the top before a single loan is made.",
            [("CRR", "Rs 4", "kept at NRB, earning nothing"),
             ("SLR", "Rs 12", "in cash, treasury bills and bonds; the CRR cash counts toward it"),
             ("Locked away", "about Rs 12", "the CRR sits inside the SLR, so the two are not added"),
             ("CD ceiling", "Rs 90", "the most loans allowed per Rs 100 of deposits"),
             ("Actually lent", "~Rs 73", "commercial banks' CD ratio, mid-July 2026")],
            '<p class="cv-flow-note">Banks can lend more than "deposits minus reserves" because their own capital also funds loans. That is why the 90% ceiling, not the reserve ratios, is usually the limit that bites.</p>')
        room = cards(
            "Worked example: how much can this bank grow its loans?",
            "An imaginary commercial bank, round numbers. The formula: room to lend = 90% × next year's deposits − today's loans.",
            [("Today", "Rs 200 arba", "deposits, with Rs 170 arba of loans (CD 85%)"),
             ("Next year", "Rs 220 arba", "deposits after 10% growth"),
             ("Loan ceiling", "Rs 198 arba", "90% of Rs 220 arba"),
             ("Room to lend", "Rs 28 arba", "about 16% loan growth"),
             ("If CD were 89%", "Rs 20 arba", "loans of Rs 178 arba leave only about 11% growth")],
            '<p class="cv-flow-note">The same deposit growth gives much less loan growth to a bank already near the ceiling.</p>')
        omo = compare(
            "Adding cash or soaking it up: NRB's two sets of tools",
            "Which side NRB is using in a given week is a live signal of money conditions.",
            [("Adding cash (when banks are short)", [("Repo", "Lends to banks against securities, usually 14 days"), ("Purchases", "Buys government securities outright"), ("SLF", "Overnight loans at the 5.75% bank rate")], ""),
             ("Soaking up cash (when banks are flush)", [("Reverse repo", "Borrows from banks, including deposit auctions"), ("NRB bonds", "Rs 200 arba of one-year bonds, Poush 2082"), ("SDF", "Overnight deposits at the 2.75% floor")], "This is the side NRB has been using through 2025–26.")])
        links = timeline(
            "The five links from NRB's desk to NEPSE's ticker",
            "Each link has its own delay. Link 5 runs alongside link 4, not after it.",
            [("Days to a few weeks", "<strong>1. Money market.</strong> The interbank rate and treasury-bill yields move toward the new policy rate."),
             ("One to two quarters", "<strong>2. Deposit rates.</strong> Fixed deposits reprice only as they mature: commercial banks' average fell from 3.85% to about 3.1% in the year to mid-October 2026."),
             ("A step behind deposits", "<strong>3. Loan rates.</strong> Base rates follow the cost of funds, usually each quarter: average lending rate 7.5% → about 6.3%."),
             ("Two to four quarters", "<strong>4. Company results.</strong> Bank margins, hydropower interest costs and insurers' investment income change."),
             ("Within weeks", "<strong>5. Money into shares.</strong> Lower deposit rates and cheaper margin loans pull savings into NEPSE.")])
        banks = cards(
            "Commercial banks in FY 2082/83 (2025/26): profit up, margins flat",
            "Unaudited combined results. Lower provisions, not more interest income, lifted profit.",
            [("Net interest income", "Rs 192.4 arba", "up only about 1%"),
             ("Provisions", "Rs 37.3 arba", "down from about Rs 44.7 arba"),
             ("Net profit", "Rs 69.8 arba", "+32% on the restated Rs 52.8 arba"),
             ("Last year's first figure", "Rs 71.5 arba", "unaudited, August 2025; cut later, most likely by audit provisions")])
        speed = compare(
            "Two channels, two speeds",
            "Rallies driven mainly by the fast channel, without support from the slow one, are more fragile.",
            [("The fast channel: money moving", [("Speed", "Within weeks"), ("How", "Lower deposit rates and cheaper margin loans pull savings into shares"), ("Risk", "Reverses sharply if money tightens again")], ""),
             ("The slow channel: profits", [("Speed", "Two to four quarters"), ("How", "Bank margins (depending on timing), hydropower interest costs, company profits"), ("Risk", "Arrives late, and may be smaller than prices assumed")], "")])
        res = scale(
            "Reserves: how much room NRB has",
            "Foreign exchange reserves in months of imports of goods and services.",
            0, 25,
            [(6.9, "2022: <b>6.9</b>", False, "up"), (7, "NRB line: <b>~7</b>", False, "down"),
             (17.2, "Oct 2026: <b>17.2</b>", True, "up"), (19.6, "Jul 2026: <b>19.6</b>", False, "down")],
            ("← Pressure to tighten", "Room to ease →"),
            source=f"{NRB}: mid-July 2022 (6.9 months), mid-July 2026 (19.6) and mid-October 2026 (17.2).")
        return "ch-01-nrb-monetary-policy.html", [
            ("cv-1-glance", '<h2 id="lesson-1-2-', "before", glance),
            ("cv-1-inputs", "<p>The statement opens with a few headline numbers", "before", inputs),
            ("cv-1-tight", "came a year earlier, in the FY 2025/26 or 2082/83 statement.)</p>\n", "after", tight),
            ("cv-1-corridor", "<p>This path is not a technical footnote.", "before", corr),
            ("cv-1-ratios", "<p>The credit-to-deposit (CD) ratio ceiling deserves special attention", "before", ratios),
            ("cv-1-room", '<h2 id="lesson-1-5-', "before", room),
            ("cv-1-omo", "<p>Whether NRB is adding or absorbing cash in a given week", "before", omo),
            ("cv-1-links", "but the farthest fields only days later.</p>\n", "after", links),
            ("cv-1-banks", "The gap most likely reflects extra provisions added during audits.)</p>\n", "after", banks),
            ("cv-1-speed", "<p>Remittances are the background to all of this", "before", speed),
            ("cv-1-reserves", "as it was forced to entering FY 2022/23 (2079/80).</p>\n", "after", res),
        ]

    # ------------------------------------------------------------ Chapter 2
    def ch2():
        gdp = figure(
            "Credit-to-GDP: lending as a share of the economy",
            "Private-sector credit as a percentage of GDP at selected points. NRB research puts the 1990–2025 average at about 45%. The jump from 2019 to 2022 was the fastest three-year rise on record.",
            {"type": "bars", "categories": ["Early 1990s", "2007", "2009", "2012", "2019", "2022", "2024*"],
             "values": [11, 43.5, 56, 45.8, 75.3, 95.03, 92.11], "unit": "%", "decimals": 1, "colors": [1, 1, 1, 1, 1, 2, 9],
             "alt": "Credit-to-GDP about 11% in the early 1990s, 43.5% in 2007, 56% in 2009, 45.8% in 2012, 75.3% in 2019, 95.03% in 2022 and 92.11% in 2024."},
            ["Year", "Credit-to-GDP"], [["Early 1990s", "about 11%"], ["2007", "about 43.5%"], ["2009", "about 56%"], ["2012", "about 45.8%"], ["2019", "75.3%"], ["2022", "95.03% (record)"], ["2024", "92.11% (World Bank)"]],
            "Source: NRB research covering 1990–2025, as quoted in this lesson; *2024 is the World Bank's figure, a different source. The years are not evenly spaced.")
        chans = lanes(
            "Four channels from bank credit to share prices",
            "All four run at once, which is why a bank-heavy market is the credit cycle traded on a screen.",
            [("1. Direct", chip("watch", "Fastest"), ["Margin loans", "Share buying", "Prices"], "Bank money flows straight into shares."),
             ("2. Wealth", chip("neutral", "Medium"), ["Cheap credit", "Land prices rise", "Owners feel richer", "Savings into shares"], "Nepali banks lend heavily against property."),
             ("3. Earnings", chip("neutral", "Slow"), ["Loan growth", "Bank profits", "Index earnings"], "Banks are the biggest weights in NEPSE."),
             ("4. Liquidity", chip("neutral", "Medium"), ["Idle deposits", "Bank and customer money", "Shares"], "Money banks cannot lend well drifts into the market.")])
        cycles = compare(
            "Nepal's three credit cycles side by side",
            "Each left a fingerprint on NEPSE. The last two ended at NRB's lending limits.",
            [("1994–96: liberalisation", [("Fuel", "New joint-venture banks competing for loans"), ("Credit-to-GDP growth", "20.9%, 29.2%, 16.4% a year"), ("NEPSE", "Only began trading in 1994"), ("How it ended", "A bad-loan problem by the decade's end")], ""),
             ("2007–10: land and housing", [("Fuel", "Remittance deposits, post-conflict recovery"), ("Credit-to-GDP", "43.5% → 56% (2009)"), ("NEPSE", "Peak ~1,175 (Aug 2008) → ~292 (Jun 2011), about −75%"), ("How it ended", "NRB real-estate caps")], ""),
             ("2020–22: pandemic cash", [("Fuel", "Rate cuts, refinancing, trapped remittances"), ("Credit-to-GDP", "75.3% → 95.03%"), ("NEPSE", "~1,189 → 3,198.60 → ~1,815 (−43%)"), ("How it ended", "The 90% CD ceiling and dearer money")], "")],
            "Source: NRB research and NEPSE closes as given in this lesson.")
        ltv = scale(
            "How far banks may lend against your shares",
            "The loan-to-value (LTV) ceiling: the most a bank may lend as a share of a pledged share's value.",
            40, 90,
            [(50, "Before Dec 2018: <b>50%</b>", False, "down"), (65, "Dec 2018: <b>65%</b>", False, "up"),
             (70, "2020–21: <b>70%</b>", False, "down"), (80, "July 2026: <b>up to 80%</b>", True, "up")],
            ("← Less borrowing power", "More borrowing power →"),
            "The shares did not become any safer at each step; the system simply became able to lend more against them.",
            "Source: NRB margin-lending directives, as listed in the table below.")
        mroom = donut(
            "The system-wide margin-loan ceiling, mid-2025",
            "With the per-borrower cap gone, each bank's limit of 40% of core capital is the only firm brake.",
            [("Already lent", 120, 1), ("Still available", 120, 9)], "Rs 240", "arba ceiling",
            ["Item", "Rs arba"], [["Core capital of the 20 commercial banks (estimate)", "about 600"], ["Ceiling at 40%", "about 240"], ["Already lent", "about 120"], ["Still available", "about 120"]],
            "Source: estimates for mid-2025 as quoted in this lesson.", unit=" arba", decimals=0)
        mgrowth = figure(
            "Margin loans more than doubled in three years",
            "Margin loans across the banking system, Rs arba. Still only about 2.7% of all bank loans, but concentrated in a few large shares.",
            {"type": "bars", "categories": ["Mid-Jul 2023", "Mid-Jul 2025*", "Mid-Jun 2026"], "values": [76.5, 140.4, 162.9], "unit": "", "decimals": 1, "colors": [1, 9, 1],
             "alt": "Margin loans rose from about Rs 76.5 arba in mid-July 2023 to about Rs 162.9 arba in mid-June 2026."},
            ["Date", "Margin loans (Rs arba)"], [["Mid-July 2023", "about 76.5"], ["Mid-July 2025 (derived)", "about 140"], ["Mid-June 2026", "about 162.9"]],
            "Source: NRB data as quoted in this lesson. *Mid-July 2025 is worked back from the reported 16% rise in the last eleven months, so treat it as approximate.")
        mcall = cards(
            "Worked example: how far can prices fall before a margin call?",
            "Imaginary numbers. Each bank sets its own call level; 80% is used here only to show the arithmetic.",
            [("Shares pledged", "Rs 10 lakh", "market value on the day of the loan"),
             ("Loan at 70%", "Rs 7 lakh", "the usual maximum loan-to-value"),
             ("Call level", "80%", "loan ÷ value that triggers a call (illustrative)"),
             ("Call when value is", "Rs 8.75 lakh", "Rs 7 lakh ÷ 0.80"),
             ("Fall that triggers it", "12.5%", "1 − 70 ÷ 80")],
            '<p class="cv-flow-note">Formula: price fall that triggers a call = 1 − (starting loan-to-value ÷ call level). Borrow at 50% instead of 70% and the same call level needs a 37.5% fall. Nepal sizes the loan on the lower of the 180-day average and the latest price, so after a rally the cushion is bigger (see below).</p>')
        coll = donut(
            "What secures Nepal's bank loans",
            "Share of all outstanding bank credit by type of security, first half of FY 2025/26 (2082/83).",
            [("Land and buildings", 63.9, 1), ("Current assets (stock, receivables)", 15.0, 2), ("Everything else", 21.1, 9)], "63.9%", "backed by property",
            ["Security", "Share of credit"], [["Land and buildings", "63.9%"], ["Current assets", "15.0%"], ["Other security (worked out as the remainder)", "21.1%"]],
            "Source: NRB first-half FY 2025/26 release, as quoted in this lesson.")
        sect = figure(
            "Where new credit went, first half of FY 2025/26 (2082/83)",
            "Growth by loan type in six months. Margin loans (orange) grew nearly twice as fast as loans to industry, and more than twice the 3.6% for all private-sector credit.",
            {"type": "hbars", "categories": ["Consumption", "Margin (shares)", "Trust receipts (imports)", "Hire purchase", "Construction", "Transport, communication", "Industrial production", "Agriculture", "Overdraft"],
             "values": [9.1, 8.3, 7.8, 7.3, 7.2, 6.2, 4.4, -1.1, -3.3], "colors": [1, 2, 1, 1, 1, 1, 1, 9, 9], "unit": "%", "decimals": 1,
             "alt": "Consumption 9.1%, margin 8.3%, trust receipts 7.8%, hire purchase 7.3%, construction 7.2%, transport 6.2%, industry 4.4%, agriculture −1.1%, overdraft −3.3%."},
            ["Loan type", "Growth, H1 FY 2025/26"], [["Consumption-related", "9.1%"], ["Margin (share collateral)", "8.3%"], ["Import trust receipts", "7.8%"], ["Hire purchase", "7.3%"], ["Construction", "7.2%"], ["Transport, communication, public services", "6.2%"], ["Industrial production", "4.4%"], ["Agriculture", "−1.1%"], ["Overdraft", "−3.3%"]],
            "Source: NRB first-half FY 2025/26 release (the table above). Grey bars are contractions.")
        who = donut(
            "Who holds Nepal's bank credit",
            "Outstanding credit by type of borrower, first half of FY 2025/26 (2082/83).",
            [("Businesses (non-financial firms)", 62.7, 1), ("Individuals and households", 37.3, 2)], "62.7%", "businesses",
            ["Borrower", "Share of credit"], [["Businesses", "62.7%"], ["Individuals and households", "37.3%"]],
            "Source: NRB first-half FY 2025/26 release, as quoted in this lesson.")
        target = figure(
            "Credit growth against NRB's 12% target",
            "Year-on-year private-sector credit growth. Banks stayed cautious through FY 2025/26 and only began to turn up in FY 2026/27.",
            {"type": "hbars", "categories": ["NRB target, FY 2025/26", "Mid-Jan 2026", "Full year FY 2025/26", "Mid-Sep 2026", "Mid-Oct 2026"],
             "values": [12.0, 6.7, 6.5, 7.3, 8.3], "colors": [9, 1, 1, 1, 1], "unit": "%", "decimals": 1,
             "alt": "Target 12%; actual 6.7% in mid-January 2026, 6.5% for the year, 7.3% in mid-September and 8.3% in mid-October 2026."},
            ["Reading", "Credit growth"], [["NRB target for FY 2025/26", "12.0%"], ["Mid-January 2026 (point to point)", "6.7%"], ["FY 2025/26 (BFIs)", "6.5%"], ["Mid-September 2026", "7.3%"], ["Mid-October 2026", "8.3%"]],
            f"{NRB}, as quoted in this lesson.")
        lenders = figure(
            "Smaller lenders feel a slowdown first",
            "Loan growth in the first half of FY 2025/26 (2082/83), by type of lender.",
            {"type": "hbars", "categories": ["Commercial banks", "Development banks", "Finance companies"], "values": [3.7, 2.9, 1.2], "c": 1, "unit": "%", "decimals": 1,
             "alt": "Commercial banks 3.7%, development banks 2.9%, finance companies 1.2%."},
            ["Lender", "Six-month loan growth"], [["Commercial banks", "3.7%"], ["Development banks", "2.9%"], ["Finance companies", "1.2%"]],
            f"{NRB}, first half of FY 2025/26.")
        checks = decide(
            "The three checks, with today's readings",
            "Run them each time NRB publishes new figures, at least every quarter.",
            [("<strong>1. Credit growth against NRB's target</strong>", chip("watch", "Still cautious"), "8.3% (mid-October 2026) against a 12% target: rallies less likely to be fuelled by credit."),
             ("<strong>2. CD ratio against the 90% ceiling, with the interbank rate</strong>", chip("good", "Plenty of room"), "About 72–73% and an interbank rate on the 2.75% floor: no squeeze in sight."),
             ("<strong>3. Margin loans against all credit</strong>", chip("watch", "Margin growing faster"), "8.3% against 3.6% in the first half of FY 2025/26: an outsized share of new credit going into shares.")])
        return "ch-02-credit-policy-impact.html", [
            ("cv-2-gdp", "including share-market bubbles, tend to form.</p>\n", "after", gdp),
            ("cv-2-channels", "making it cheaper and easier to hold shares.</p>\n", "after", chans),
            ("cv-2-cycles", "the same limits that had let the boom run so far in the first place.</p>\n", "after", cycles),
            ("cv-2-ltv", "<p>The table below traces the four parameters", "before", ltv),
            ("cv-2-room", "and Siddhartha Bank the least.</p>\n", "after", mroom),
            ("cv-2-mgrowth", "<p>Every investor who uses margin should know exactly how a margin call works", "before", mgrowth),
            ("cv-2-mcall", "given how much margin rules were loosened between 2024 and 2026.</p>\n", "after", mcall),
            ("cv-2-collateral", "and land prices tend to rise and fall together.</p>\n", "after", coll),
            ("cv-2-sectors", "<p>This table comes from NRB", "before", sect),
            ("cv-2-who", "than growth in industrial or export lending.</p>\n", "after", who),
            ("cv-2-target", "but turning up.</p>\n", "after", target + "\n" + lenders),
            ("cv-2-checks", "once the credit cycle turns.</p>\n", "after", checks),
        ]

    # ------------------------------------------------------------ Chapter 3
    def ch3():
        ann = compare(
            "Two effects that market chatter mixes up",
            "On NEPSE the first move can go one way and the later, real move the other.",
            [("Announcement effect", [("When", "The day or week of the news"), ("Driven by", "Mood and expectations"), ("On NEPSE", "Real but shallow; often partly reversed in 1–3 sessions"), ("Moves on", "Only the surprise part of the decision")], ""),
             ("Transmission effect", [("When", "One to twelve months"), ("Driven by", "Actual changes in bank cash, loans and rates"), ("On NEPSE", "Usually decides the lasting move"), ("Shows up in", "Interbank rate, CD ratio, margin loans")], "")])
        chain = flow(
            "From circular to share price: five links",
            "Every extra link is a place where the signal can be delayed or weakened.",
            [("1. NRB acts", "Policy rate, CRR, corridor, margin-lending directives."),
             ("2. Banks adopt it", "Credit manuals, board approval, clarifications: usually weeks."),
             ("3. Credit changes", "Margin loans (direct) and borrowing costs (indirect)."),
             ("4. Numbers move", "Interbank rate, CD ratio, margin loans outstanding."),
             ("5. Index moves", "Now reflecting the real change, not just the headline.")])
        cal = timeline(
            "NRB's policy calendar",
            "The July statement gets the attention; the reviews and stand-alone directives have often moved NEPSE more.",
            [("Mid-July (Shrawan)", "<strong>Yearly Monetary Policy.</strong> Sets the corridor, the CRR and the year's priorities. Trading and price swings rise through late Asar."),
             ("Around Mangsir", "<strong>First-quarter review.</strong> December 2025's cut the policy rate to 4.25%."),
             ("Around Falgun", "<strong>Mid-term review.</strong>"),
             ("Around Baisakh", "<strong>Third-quarter review.</strong>"),
             ("Any time", "<strong>Stand-alone directives.</strong> Margin terms, loan-to-value limits, risk weights; can arrive with little warning (for example 19 October 2023 and 15 July 2026).")])
        route = compare(
            "Market route and paper route",
            "Why a Fed decision is priced in minutes and an NRB margin rule in weeks.",
            [("US Federal Reserve", [("Changes", "A target rate"), ("Travels through", "Treasury bonds and futures, traded all day"), ("Reaches prices", "Within minutes"), ("Who acts", "Everyone, at once")], ""),
             ("Nepal Rastra Bank", [("Changes", "Often a written directive"), ("Travels through", "Circular → compliance → credit manual → branch"), ("Reaches prices", "Days to months"), ("Who acts", "Each bank, at its own pace")], "")])
        qrows = sorted(m for m in data)
        ep = figure(
            "NEPSE through seven NRB episodes, 2015–2026",
            "Quarter-end closes. Numbered marks: 1 capital-rule peak (Jul 2016); 2 pandemic easing (Jul 2020); 3 the \"4/12\" margin caps (Aug 2021); 4 the July 2022 rate rise; 5 the October 2023 margin directive; 6 margin ceiling scrapped (Oct 2025); 7 the 80% LTV directive (Jul 2026). Quarter-end readings miss intra-quarter peaks and troughs such as 1,881 (July 2016) and 3,198.60 (August 2021).",
            {"type": "lines", "x": qrows, "alt": "NEPSE quarter-end index 2015 to 2026 with seven NRB policy episodes marked.",
             "marks": [{"x": "2016-07", "label": "1"}, {"x": "2020-07", "label": "2"}, {"x": "2021-07", "label": "3"}, {"x": "2022-07", "label": "4"},
                       {"x": "2023-10", "label": "5"}, {"x": "2025-10", "label": "6"}, {"x": "2026-07", "label": "7"}],
             "panels": [{"title": "NEPSE index", "unit": "", "decimals": 1, "series": [{"name": "NEPSE", "values": [float(data[m]["nepse"]) for m in qrows], "c": 1}]}]},
            ["Quarter", "NEPSE"], [[mlabel(m), data[m]["nepse"]] for m in qrows],
            f"Source: NEPSE quarter-end closes as compiled in {CSVLINK}; episode dates from Table 3.1.")
        cats = ["Commercial banks", "Development banks", "Finance companies", "Microfinance", "Life insurance", "Non-life insurance", "Hydropower"]
        s22 = figure(
            "After the July 2022 tightening: next two months",
            "Median price change of large companies in each sector. Hydropower (orange) fell second-hardest, behind four life insurers.",
            {"type": "hbars", "categories": cats, "values": [-9.8, -11.1, -13.8, -11.3, -19.1, -10.2, -18.2], "colors": [1, 1, 1, 1, 1, 1, 2], "unit": "%", "decimals": 1,
             "alt": "All sectors fell: life insurance −19.1%, hydropower −18.2%, finance −13.8%, microfinance −11.3%, development banks −11.1%, non-life −10.2%, commercial banks −9.8%."},
            ["Sector", "Change"], [[c, f"{v}%"] for c, v in zip(cats, [-9.8, -11.1, -13.8, -11.3, "−19.1 (4 companies)", -10.2, -18.2])],
            "Source: Table 3.2 (prices not adjusted for bonus shares).")
        s24 = figure(
            "After the July 2024 rate cut and margin easing: to 15 August 2024",
            "Hydropower (orange), the most indebted sector, jumped most; microfinance, weighed down by bad loans, least.",
            {"type": "hbars", "categories": cats, "values": [36.6, 27.7, 38.2, 18.4, 25.6, 24.6, 56.5], "colors": [1, 1, 1, 9, 1, 1, 2], "unit": "%", "decimals": 1,
             "alt": "Hydropower +56.5%, finance +38.2%, commercial banks +36.6%, development banks +27.7%, life +25.6%, non-life +24.6%, microfinance +18.4%."},
            ["Sector", "Change"], [[c, f"+{v}%"] for c, v in zip(cats, [36.6, 27.7, 38.2, 18.4, 25.6, 24.6, 56.5])],
            "Source: Table 3.2 (prices not adjusted for bonus shares).")
        fric = sources(
            "Five reasons policy reaches NEPSE slowly",
            "Each adds delay; together they explain the lags in Table 3.1.",
            [("Banks hold almost all credit", "No deep bond or commercial-paper market to reprice at once.", "Slow route only"),
             ("Rules travel on paper", "Dozens of banks apply each circular at their own pace.", "Days to months"),
             ("Thin free float, retail traders", "Information spreads slowly, then mood moves all at once.", "Overreaction, then partial reversal"),
             ("Price bands and T+2", "A 15% daily limit per share; money recycles only after settlement.", "Several sessions"),
             ("Politics and budgets", "A new government or budget in the same window blurs cause and effect.", "Muddy signals")])
        counter = timeline(
            "From NRB circular to the margin you can actually get",
            "Why borrowing ahead of a relaxation is risky.",
            [("Day 0", "NRB publishes the circular. Check its effective date."),
             ("Days to weeks", "Each bank's compliance team interprets it; some ask NRB for written clarification."),
             ("Weeks", "The credit manual is revised and the board approves it."),
             ("Six to eight weeks", "Brokers and banks update systems, recalculate collateral values and tell clients their new limits."),
             ("Only then", "You can borrow more, if your shares pass any qualifying test, such as the July 2026 product paper.")])
        six = decide(
            "Worked example: the 15 July 2026 directive through the six-point check",
            "Using only the facts in this chapter.",
            [("<strong>1. Effective date?</strong>", chip("good", "Clear"), "Amendment dated 15 July 2026; each bank then had to publish its product paper."),
             ("<strong>2. Rate part and directive part the same way?</strong>", chip("good", "Same way"), "Rates unchanged in July 2026; the directive eased margin lending."),
             ("<strong>3. Has liquidity actually moved?</strong>", chip("good", "Already loose"), "Interbank rate at or near the 2.75% floor; plenty of cash."),
             ("<strong>4. How long did this type take before?</strong>", chip("neutral", "Weeks"), "Margin easing acting on a primed market: the fast end of Table 3.1."),
             ("<strong>5. Which sector first?</strong>", chip("neutral", "Banks"), "Commercial banks rose most, +5.7% in two weeks (Table 3.2)."),
             ("<strong>6. Anything else in the same window?</strong>", chip("neutral", "None noted"), "No budget or change of government in those two weeks.")],
            "Result: NEPSE rose from 2,576.29 (14 July) to about 2,697 (28 July 2026), +4.7%.")
        live = cards(
            "The live points, November 2026",
            "Signals pulling in different directions.",
            [("Capital gains tax", "5% / 3.75%", "listed shares held ≤365 days / longer, from 22 September 2026"),
             ("NEPSE after the tax cut", "2,613", "28 September 2026: a tax cut does not override liquidity"),
             ("Nepal inflation", "6.37%", "mid-October 2026"),
             ("RBI repo rate", "5.50%", "raised in October 2026")])
        return "ch-03-nrb-policy-transmission.html", [
            ("cv-3-effects", "<p>In simple form, the chain runs like this.", "before", ann),
            ("cv-3-chain", "rather than just a reaction to a headline.</p>\n", "after", chain),
            ("cv-3-calendar", "can arrive with little warning.</p>\n", "after", cal),
            ("cv-3-route", "rate-sensitive instruments that trade continuously.</p>\n", "after", route),
            ("cv-3-episodes", "<p>Table 3.1 draws these episodes together", "before", ep),
            ("cv-3-sectors", "<p>Three patterns stand out.", "before", s22 + "\n" + s24),
            ("cv-3-frictions", "will read every future NRB announcement more accurately than one who does not.</p>\n", "after", fric),
            ("cv-3-counter", "They are left over-committed against a policy that has not yet delivered.</p>\n", "after", counter),
            ("cv-3-six", '<h2 id="lesson-3-6-', "before", six),
            ("cv-3-live", "Use the six-point check above when it arrives.</p>\n", "after", live),
        ]

    # ------------------------------------------------------------ Chapter 4
    def ch4():
        ca = figure(
            "How remittances turn a huge trade gap into a surplus, FY 2025/26 (2082/83)",
            "Current-account pieces, Rs arba. Exports covered only 15% of goods imports; remittances alone were bigger than the whole trade gap.",
            {"type": "hbars", "categories": ["Goods exports", "Goods imports", "Remittances", "Everything else (net)", "Current account"],
             "values": [315, -2096, 2363, 342, 924], "colors": [1, 2, 1, 9, 3], "unit": "", "decimals": 0,
             "alt": "Exports +315, imports −2,096, remittances +2,363, other items +342, current account surplus +924, all in Rs arba."},
            ["Item", "Rs arba"], [["Goods exports", "+315"], ["Goods imports", "−2,096"], ["Trade deficit", "−1,781"], ["Remittances", "+2,363"], ["Services, income and other transfers (worked out as the remainder)", "+342"], ["Current account surplus", "+924"]],
            f"{NRB}, annual data for FY 2025/26. \"Everything else\" is worked out as the remainder, not an NRB line.")
        peg = compare(
            "Why the peg makes reserves matter so much",
            "Under a float, a deficit partly fixes itself. Under Nepal's peg, the valve is switched off.",
            [("Floating currency", [("Deficit appears", "The currency falls"), ("Then", "Imports dearer, exports cheaper"), ("Reserves", "Largely untouched"), ("Central bank", "Can leave rates alone")], ""),
             ("Nepal's peg (Rs 1.60 = IRs 1)", [("Deficit appears", "NRB sells foreign currency at the fixed rate"), ("Then", "Reserves fall"), ("Reserves", "Take the whole hit"), ("Central bank", "Must squeeze credit and imports")], "")])
        rem = figure(
            "Remittance growth: strong, but slowing",
            "Year-on-year growth. The rupee figure runs ahead of the dollar figure because a weaker rupee turns each dollar into more rupees.",
            {"type": "hbars", "categories": ["FY 2025/26, in rupees", "FY 2025/26, in dollars", "Q1 FY 2025/26, rupees", "Q1 FY 2026/27, rupees", "Q1 FY 2026/27, dollars"],
             "values": [37.1, 28.1, 35.4, 27.2, 16.7], "colors": [1, 2, 9, 1, 2], "unit": "%", "decimals": 1,
             "alt": "FY 2025/26 growth 37.1% in rupees and 28.1% in dollars; first quarter FY 2026/27 27.2% in rupees and 16.7% in dollars, against 35.4% a year earlier."},
            ["Period", "Growth"], [["FY 2025/26, rupees", "37.1%"], ["FY 2025/26, dollars", "28.1%"], ["First quarter FY 2025/26, rupees", "35.4%"], ["First quarter FY 2026/27, rupees", "27.2%"], ["First quarter FY 2026/27, dollars", "16.7%"]],
            f"{NRB}, as quoted in this lesson.", legend=[("In rupees", 1), ("In dollars", 2), ("A year earlier", 9)])
        dates = ["Jun 2022", "Mar 2026", "Jun 2026", "Jul 2026", "Sep 2026", "Oct 2026"]
        resv = figure(
            "Reserves kept rising…",
            "Foreign exchange reserves, USD billion (approximate).",
            {"type": "bars", "categories": ["Jun 2022", "Apr 2024", "Mar 2026", "Jun 2026", "Jul 2026", "Sep 2026", "Oct 2026"], "values": [9.6, 14.4, 23.1, 24.7, 25.3, 26.5, 27.4], "c": 1, "unit": "", "decimals": 1,
             "alt": "Reserves rose from about 9.6 billion dollars in mid-June 2022 to about 27.4 billion in mid-October 2026."},
            ["Mid-month", "USD billion", "Rs billion"], [["June 2022", "~9.6", "~1,176"], ["April 2024", "~14.4", "~1,912"], ["March 2026", "~23.1", "~3,414"], ["June 2026", "~24.7", "~3,756"], ["July 2026", "~25.3", "~3,898"], ["September 2026", "~26.5", "~4,066"], ["October 2026", "~27.4", "~4,161"]],
            "Source: Table 4.1.")
        cover = figure(
            "…while import cover dipped, because imports grew faster",
            "Months of imports of goods and services that reserves could pay for. NRB treats about 7 months as the safe minimum.",
            {"type": "bars", "categories": dates, "values": [6.6, 18.5, 19.1, 19.6, 17.8, 17.2], "colors": [2, 1, 1, 1, 1, 1], "unit": "", "decimals": 1,
             "alt": "Import cover 6.6 months in June 2022, then 18.5, 19.1, 19.6, 17.8 and 17.2 months in 2026."},
            ["Mid-month", "Months of goods and services imports"], [["June 2022", "6.6"], ["March 2026", "18.5"], ["June 2026", "19.1"], ["July 2026", "19.6"], ["September 2026", "17.8"], ["October 2026", "17.2"]],
            "Source: Table 4.1 (April 2024 left out because only the goods-only figure, 15.0, is given).")
        formula = cards(
            "The import-cover formula, worked backwards",
            "Import cover = reserves ÷ average monthly import bill. Turn it round and the latest figures show how fast the import bill grew.",
            [("Mid-July 2026", "Rs 199 arba", "a month: Rs 3,898 arba ÷ 19.6 months"),
             ("Mid-October 2026", "Rs 242 arba", "a month: Rs 4,161 arba ÷ 17.2 months"),
             ("Change", "+22%", "in the monthly import bill used for the ratio"),
             ("Safe line", "7 months", "NRB; the IMF's traditional rule of thumb is 3")],
            '<p class="cv-flow-note">Like a household emergency fund: the same savings cover fewer months when monthly spending rises.</p>')
        sc = scale(
            "Import cover against NRB's line",
            "Months of imports of goods and services.",
            0, 25,
            [(6.6, "Jun 2022: <b>6.6</b>", False, "up"), (7, "NRB safe line: <b>7</b>", False, "down"),
             (17.2, "Oct 2026: <b>17.2</b>", True, "up"), (19.6, "Jul 2026: <b>19.6</b>", False, "down")],
            ("← Danger", "Comfort →"), source="Source: Table 4.1.")
        stress = compare(
            "The classic stress pattern, and today's",
            "A widening deficit paid for by weakening inflows drains reserves fastest.",
            [("FY 2021/22 (2078/79): reserves drained", [("Trade deficit", "Up about 25%"), ("Remittances", "Up 4.8% (Rs 1,007 billion)"), ("Grants", "Rs 26.8 → 14.1 arba"), ("Import cover", "6.6 months (June), 6.9 (July)")], "Deficit growing far faster than inflows."),
             ("FY 2025/26 (2082/83): reserves rebuilt", [("Trade deficit", "Up 16.6%, to Rs 1,781 billion"), ("Remittances", "Up 37.1% (Rs 2,363 billion)"), ("Current account", "Surplus of Rs 924 arba"), ("Import cover", "19.6 months (July)")], "Inflows growing faster than the deficit — for now.")],
            "Source: NRB annual data as quoted in this lesson.")
        chain = flow(
            "The 2022 chain, from oil price to NEPSE",
            "Under the peg, the shock lands on reserves, then on credit, then on shares.",
            [("1. Outside shock", "Oil costs up about 89%; remittance growth under 4%; grants collapse."),
             ("2. Reserves fall", "To 6.6 months of import cover by mid-June 2022."),
             ("3. Import bans", "Vehicles and luxury goods, late April to 6 December 2022."),
             ("4. NRB tightens", "Repo 5.5% → 7%, bank rate 7% → 8.5%, CRR 3% → 4%, credit target 19% → 12.6%."),
             ("5. Banks squeeze", "Already at the 90% CD ceiling; margin loans cut first."),
             ("6. NEPSE falls further", "From near 2,000 (July 2022) to about 1,815 (25 September 2022), 43% below the peak.")])
        watch = decide(
            "The five-signal watchlist, with mid-October 2026 readings",
            "Three or more worsening together is a much stronger signal than any one alone. Two are now pointing the wrong way.",
            [("<strong>1. Import cover</strong>", chip("good", "Safe, but dipping"), "17.2 months, from 19.6 in July; still 2.5 times the 7-month line."),
             ("<strong>2. Remittance growth</strong>", chip("watch", "Slowing"), "27.2% in rupees, 16.7% in dollars, from 35.4% a year earlier."),
             ("<strong>3. Trade deficit growth against remittance growth</strong>", chip("bad", "Imports faster"), "Goods imports +38.2% against remittances +27.2%."),
             ("<strong>4. Corridor and CRR</strong>", chip("good", "Unchanged"), "Policy rate 4.25%, CRR 4%; but the RBI raised its rate in October 2026."),
             ("<strong>5. Interbank rate and CD ratio</strong>", chip("good", "Loose"), "Interbank 2.75% (the floor); CD ratio about 73%.")])
        return "ch-04-external-sector.html", [
            ("cv-4-ca", "Lesson 4.2 explores it fully.</p>\n", "after", ca),
            ("cv-4-peg", "more abruptly than in countries with floating currencies.</p>\n", "after", peg),
            ("cv-4-rem", "turns into more rupees at home.</p>\n", "after", rem),
            ("cv-4-reserves", "<p>The path in that table is the most important chart", "before", resv + "\n" + cover),
            ("cv-4-formula", "Average Monthly Merchandise and Services Import Bill</p>\n", "after", formula),
            ("cv-4-scale", "<p>By mid-June 2022, eleven months into", "before", sc),
            ("cv-4-stress", "not on what Nepal produces and sells.</p>\n", "after", stress),
            ("cv-4-chain", "in some variant, in a future cycle.</p>\n", "after", chain),
            ("cv-4-watch", "and the five-indicator watchlist exists for exactly this moment.</p>\n", "after", watch),
        ]

    # ------------------------------------------------------------ Chapter 5
    def ch5():
        chans = lanes(
            "Four channels from India to NEPSE",
            "The rest of this chapter takes them one at a time.",
            [("Rates (Lesson 5.2)", chip("neutral", "Months"), ["RBI rate", "Pressure on NRB", "Nepali rates", "Bank and hydropower shares"], "Under the peg, Nepal's rates cannot stray far from India's for long."),
             ("Trade (Lesson 5.3)", chip("neutral", "Quarters"), ["Indian prices and rupee", "Import bill", "Reserves", "NRB stance"], "India supplies about 60% of imports."),
             ("Remittances (Lesson 5.4)", chip("neutral", "1–2 quarters"), ["Earnings abroad", "Bank deposits", "Room to lend", "Margin and IPO money"], "Gulf money swings with the dollar; India money does not."),
             ("Capital flows (Lesson 5.5)", chip("watch", "Can be sudden"), ["Informal money", "Land and shares", "A thin market"], "A bucket of water barely changes a lake, but floods a teacup.")])
        peg = cards(
            "The peg in one worked example",
            "NPR per US dollar = 1.60 × INR per US dollar. Imaginary move in the Indian rupee, to show the arithmetic.",
            [("Fixed rate", "1.60", "Nepali rupees per Indian rupee, since February 1993"),
             ("If INR is 85 per $", "Rs 136", "per dollar for Nepal (85 × 1.60)"),
             ("If INR falls to 90 per $", "Rs 144", "per dollar for Nepal (90 × 1.60)"),
             ("Result", "+5.9%", "Nepal's dollar import bill in rupees, with no Nepali decision at all")])
        trinity = decide(
            "The impossible trinity: Nepal can have only two",
            "A country cannot keep a fixed exchange rate, free movement of money and an independent monetary policy all at once.",
            [("<strong>Fixed exchange rate</strong>", chip("good", "Chosen"), "Rs 1.60 per Indian rupee, defended with reserves."),
             ("<strong>Free movement of money</strong>", chip("watch", "Hard to stop"), "Capital controls exist on paper, but the 1,751 km border is open."),
             ("<strong>Independent monetary policy</strong>", chip("bad", "Largely given up"), "NRB sets its own rates, but within limits the RBI largely sets.")])
        q = ["2024-10", "2025-01", "2025-04", "2025-07", "2025-10", "2026-01", "2026-04", "2026-07", "2026-10"]
        rbi = [6.50, 6.50, 6.00, 5.50, 5.50, 5.25, 5.25, 5.25, 5.50]
        nrb = [5.00, 5.00, 5.00, 4.50, 4.50, 4.25, 4.25, 4.25, 4.25]
        rates = figure(
            "The RBI and NRB eased together, then the RBI turned",
            "Policy rates in force at each mid-quarter reading, mid-October 2024 to mid-October 2026. The RBI's four cuts (125 basis points) and NRB's two (75) ran the same way; in October 2026 the RBI raised its rate and NRB had not yet moved.",
            {"type": "lines", "x": q, "alt": "RBI repo rate falling from 6.50 to 5.25 percent and rising to 5.50 in October 2026; NRB policy rate falling from 5.00 to 4.25 percent.",
             "panels": [{"title": "Policy rate, %", "unit": "%", "zero": False, "decimals": 2, "series": [
                 {"name": "RBI repo rate", "short": "RBI", "values": rbi, "c": 2, "step": True},
                 {"name": "NRB policy rate", "short": "NRB", "values": nrb, "c": 1, "step": True}]}]},
            ["Mid-month", "RBI repo %", "NRB policy rate %"], [[mlabel(m), f"{a:.2f}", f"{b:.2f}"] for m, a, b in zip(q, rbi, nrb)],
            "Source: RBI and NRB policy decisions as given in this lesson and Chapter 1 (RBI cuts in February, April, June and December 2025; rise in October 2026).",
            legend=[("RBI repo rate", 2), ("NRB policy rate", 1)])
        share = figure(
            "How much of Nepal's trade runs through India",
            "India's share, FY 2025/26 (2082/83). Petroleum comes 100% from India.",
            {"type": "hbars", "categories": ["Nepal's exports", "Nepal's total trade", "Nepal's imports"], "values": [81, 62, 60], "c": 1, "unit": "%", "decimals": 0,
             "alt": "India buys about 81% of Nepal's exports, is about 62% of total trade and supplies about 60% of imports."},
            ["Measure", "India's share"], [["Exports sold to India", "about 81%"], ["Total trade", "about 62%"], ["Imports from India", "roughly 60%"], ["Petroleum products", "100%"]],
            "Source: the trade snapshot table above.")
        q1 = figure(
            "First quarter of FY 2026/27: imports outran remittances",
            "Growth on the same three months a year earlier.",
            {"type": "hbars", "categories": ["Goods imports", "Trade deficit", "Remittances"], "values": [38.2, 34.7, 27.2], "colors": [2, 2, 1], "unit": "%", "decimals": 1,
             "alt": "Goods imports up 38.2%, trade deficit up 34.7% to about Rs 532 billion, remittances up 27.2%."},
            ["Item", "Growth"], [["Goods imports", "+38.2%"], ["Trade deficit (to about Rs 532 billion)", "+34.7%"], ["Remittances", "+27.2%"]],
            f"{NRB}, mid-October 2026.")
        rer = cards(
            "Worked example: the real exchange rate",
            "Imaginary inflation rates, to show how a fixed rate can still drift. Relative price change = (1 + Nepal inflation)ⁿ ÷ (1 + India inflation)ⁿ.",
            [("Nepal inflation", "6% a year", "for five years"),
             ("India inflation", "4% a year", "for five years"),
             ("Nepali prices", "+33.8%", "1.06⁵"),
             ("Indian prices", "+21.7%", "1.04⁵"),
             ("Nepal dearer by", "about 10%", "with the rate board still showing 1.60")])
        rem = compare(
            "Two kinds of remittance money",
            "Do not treat NRB's total as one number when judging bank liquidity.",
            [("From the Gulf and Malaysia", [("Currency", "Dollars and Gulf currencies"), ("When the rupee weakens", "Each dollar buys more rupees"), ("Swings with", "Oil budgets, the dollar, hiring"), ("Counted", "Mostly through banks")], "Bigger, more volatile."),
             ("From India", [("Currency", "Indian rupees, at the fixed 1.60"), ("When the rupee weakens", "No change: the peg fixes it"), ("Swings with", "Indian job markets and border rules"), ("Counted", "Partly cash and hundi: understated")], "Steadier, but harder to see.")])
        dash = cards(
            "The five-row India dashboard",
            "Read these five together each quarter before reading any NEPSE company's results.",
            [("RBI repo rate", "5.50%", "raised in October 2026, after four cuts in 2025"),
             ("Rupee against the dollar", "Check", "level and quarterly change; Nepal's moves with it exactly"),
             ("India's inflation", "Check", "headline and core, published monthly"),
             ("NRB import cover", "17.2 months", "mid-October 2026"),
             ("Nepal's trade deficit", "~Rs 532 billion", "first three months of FY 2026/27, +34.7%")])
        return "ch-05-india-economy.html", [
            ("cv-5-channels", "it lists the Indian indicators to watch as early signals for NEPSE.</p>\n", "after", chans),
            ("cv-5-peg", "defending the Nepali rupee too.</p>\n", "after", peg),
            ("cv-5-trinity", "is the trinity's casualty.</p>\n", "after", trinity),
            ("cv-5-rates", "will show how it responds.</p>\n", "after", rates),
            ("cv-5-trade", "<p>Trade dependence reaches NEPSE through several concrete business channels.", "before", share + "\n" + q1),
            ("cv-5-rer", "A gap that stays positive for several years is a headwind for those sectors.</p>\n", "after", rer),
            ("cv-5-remit", "how stable bank deposit growth will be in different currency conditions.</p>\n", "after", rem),
            ("cv-5-dash", "colours informal money moving into and out of Nepal.</p>\n", "after", dash),
        ]

    # ------------------------------------------------------------ Chapter 6
    def ch6():
        pipes = lanes(
            "The four pipes that carry global shocks to NEPSE",
            "None of them is foreign money buying or selling Nepali shares.",
            [("Remittances", chip("neutral", "Quarters"), ["Gulf, Malaysian, Korean jobs", "Money sent home", "Bank deposits"], "Nepal's real \"foreign flow\"."),
             ("Oil", chip("neutral", "Weeks"), ["Crude price", "NOC import bill", "Reserves"], "Every litre is imported, in dollars, through India."),
             ("The peg", chip("neutral", "Weeks"), ["Fed and dollar", "Indian rupee", "Nepali rupee and NRB"], "Nepal imports India's money conditions."),
             ("Bank lending", chip("watch", "Decides it"), ["NRB tightens", "Margin loans harder", "Forced selling"], "The last pipe turns a shock into a NEPSE fall.")])
        chain = flow(
            "From a global event to a NEPSE fall",
            "Each link adds a delay, which is what gives a careful investor time.",
            [("1. Global event", "Changes remittances, the oil bill or the value of the Indian rupee."),
             ("2. Reserves", "The change shows up in the balance of payments and NRB's reserves."),
             ("3. NRB acts", "Policy rate, CRR, CD ceiling; in extreme cases import or loan curbs."),
             ("4. Banks tighten", "Less margin lending; forced selling by borrowers.")])
        oil = flow(
            "Why a Fed decision reaches a petrol pump in Kathmandu",
            "Two boats tied together: when the bigger one moves, the smaller one goes with it.",
            [("Fed raises rates", "The dollar strengthens."),
             ("Indian rupee weakens", "India's oil costs more; the RBI may tighten."),
             ("Nepali rupee follows", "Fixed at Rs 1.60 per Indian rupee."),
             ("Oil bill rises", "More rupees per dollar, and often more dollars per barrel."),
             ("Reserves squeezed", "Import cover falls; NRB loses room.")])
        belt = flow(
            "The transmission belt, as a margin borrower feels it",
            "The forced sale has nothing to do with any company's profits.",
            [("Months earlier", "A Gulf site, an OPEC+ meeting or a Fed statement."),
             ("NRB defends reserves", "Rates, CRR, CD ceiling or margin limits tightened."),
             ("Your bank acts", "Asks for more security, raises the rate, or will not renew."),
             ("You sell", "Into a falling market, with other borrowers selling the same shares.")])
        shocks = compare(
            "Two global shocks, opposite NEPSE results",
            "What decides NEPSE's direction is Nepali bank liquidity, not world mood.",
            [("2022: oil and the Fed", [("Effect on bank money", "Tightened"), ("NRB", "Rates up, CRR up, import bans"), ("NEPSE", "3,198.60 → about 1,815 (−43%)")], "A global shock that drained bank cash."),
             ("2020: the pandemic", [("Effect on bank money", "Loosened"), ("NRB", "Rate cuts, refinancing; savings trapped at home"), ("NEPSE", "About 1,200 → above 3,220 intraday in 14 months")], "A global shock that flooded bank cash.")])
        fuel = figure(
            "The 2026 oil shock at the pump in Kathmandu",
            "Nepal Oil Corporation's prices, Rs per litre, January and May 2026.",
            {"type": "hbars", "categories": ["Petrol, January", "Petrol, May", "Diesel, January", "Diesel, May"], "values": [137, 219, 139, 207], "colors": [9, 2, 9, 2], "unit": "", "decimals": 0,
             "alt": "Petrol rose from about Rs 137 to Rs 219 a litre, diesel from about Rs 139 to Rs 207."},
            ["Fuel", "January 2026", "May 2026", "Change"], [["Petrol", "about Rs 137", "Rs 219", "+60%"], ["Diesel", "about Rs 139", "Rs 207", "+49%"]],
            "Source: NOC price changes as given in this lesson.", legend=[("January 2026", 9), ("May 2026", 2)])
        jobs = figure(
            "New Gulf job approvals halved",
            "Approvals for Nepalis to work in the Gulf, from the start of the war to mid-September, against the same period a year earlier (thousands).",
            {"type": "hbars", "categories": ["Year earlier", "2026"], "values": [228.165, 109.249], "colors": [9, 2], "unit": "k", "decimals": 1,
             "alt": "228,165 approvals a year earlier against 109,249 in 2026, a fall of about 52 percent."},
            ["Period", "Approvals"], [["Same period a year earlier", "228,165"], ["Start of the war to mid-September 2026", "109,249"], ["Change", "−52%; UAE −59%, Saudi Arabia −57%"]],
            "Source: Department of Foreign Employment figures as given in this lesson.")
        links = decide(
            "The 2026 shock, link by link (November 2026)",
            "A global shock becomes a NEPSE shock only when it reaches Nepali bank liquidity.",
            [("<strong>1. Oil</strong>", chip("bad", "Hit"), "Brent near $120 in March, about $100 in the autumn; petrol Rs 137 → 219."),
             ("<strong>2. Gulf jobs and remittances</strong>", chip("watch", "Jobs hit, money not yet"), "Approvals −52%; remittance growth slowing to 27.2%."),
             ("<strong>3. Reserves and inflation</strong>", chip("watch", "Pressure building"), "Import cover 19.6 → 17.2 months; inflation 6.37%."),
             ("<strong>4. World interest rates</strong>", chip("bad", "Hit"), "Fed up in September (3.75–4.00%), RBI up in October (5.50%)."),
             ("<strong>5. NRB and bank liquidity</strong>", chip("good", "Not yet"), "Rates held; interbank at or below the 2.75% floor."),
             ("<strong>6. NEPSE</strong>", chip("good", "No crash"), "About 2,960 in late March; about 2,650 in mid-November.")])
        check = decide(
            "The monthly event-risk checklist, November 2026",
            "If several worsen together, cut borrowed positions before the index shows it.",
            [("<strong>1. Fed rate path and the dollar</strong>", chip("bad", "Worse"), "A rise in September 2026."),
             ("<strong>2. Oil moved more than 10% in a month?</strong>", chip("watch", "High, steady"), "Still near $100 a barrel."),
             ("<strong>3. Foreign-job approvals</strong>", chip("bad", "Worse"), "Gulf approvals halved in 2026."),
             ("<strong>4. Remittance growth and import cover</strong>", chip("watch", "Slowing"), "27.2% growth; 17.2 months of cover."),
             ("<strong>5. NRB rates, CRR, CD ceiling, margin limits</strong>", chip("good", "No change"), "Nothing tightened yet."),
             ("<strong>6. Interbank rate</strong>", chip("good", "Loose"), "At the 2.75% floor in mid-October 2026.")])
        stress = cards(
            "Worked example: a Nepal stress test",
            "Loss = sum of (share of the portfolio in each sector × that sector's fall). The bad case is Nepal's own 2021–22 squeeze.",
            [("Bad but possible case", "2021–22 again", "median share: banks −42%, hydropower −59%, microfinance −42%"),
             ("Your portfolio", "60 / 40", "banks / hydropower"),
             ("Portfolio loss", "−49%", "0.60 × 42% + 0.40 × 59%"),
             ("Swap 30 points of banks for microfinance", "−49%", "no help: the sectors fell together"),
             ("Swap them for fixed deposits", "−36%", "0.30 × 42% + 0.40 × 59%")],
            '<p class="cv-flow-note">Source: sector-falls-2021-2022.csv (linked in the text above), NEPSE daily data from 18 August 2021 to 25 September 2022. A checklist tells you what to watch; a stress test tells you whether you could live with it.</p>')
        return "ch-06-global-macro-risk.html", [
            ("cv-6-pipes", "Lesson 6.5 follows that shock link by link.</p>\n", "after", pipes),
            ("cv-6-chain", "who are forced to sell and turn a dip into a rout.</p>\n", "after", chain),
            ("cv-6-oil", "how many rupees NOC pays for a barrel of crude.</p>\n", "after", oil),
            ("cv-6-belt", "or in a Fed statement.</p>\n", "after", belt),
            ("cv-6-shocks", "can lift NEPSE even while the rest of the world sells.</p>\n", "after", shocks),
            ("cv-6-fuel", "Here is how far the shock had travelled down each link by November 2026.</p>\n", "after", fuel + "\n" + jobs),
            ("cv-6-links", "<p>This is exactly what the chapter predicts.", "before", links),
            ("cv-6-check", "<p>International risk managers go one step further", "before", check),
            ("cv-6-stress", "while selling is still easy.</p>\n", "after", stress),
        ]

    return [ch1, ch2, ch3, ch4, ch5, ch6]
