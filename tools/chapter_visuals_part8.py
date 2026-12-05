"""Part VIII visuals (Chapters 42-44: project finance and hydropower), used by build-chapter-visuals.py.

Every number is taken from the chapter text or the Canon's data files; imaginary examples say so.
"""


def build(V):
    cards, flow, figure, compare, timeline = V.cards, V.flow, V.figure, V.compare, V.timeline

    def H2(n):
        return f'  <h2 id="lesson-{n.replace(".", "-")}-'

    def H3(t):
        return f"  <h3>{t}</h3>"

    def ch42():
        deal = flow(
            "How a Nepali hydropower deal is put together",
            "The steps in Lesson 42.2, from licence to the first repayment.",
            [("SPV and licences", "One company, one project, one stretch of river; survey and generation licences."),
             ("Project contracts", "PPA with the NEA (20–35 years), EPC contract, land and government agreements, insurance."),
             ("Borrowing", "Usually 70:30 to 75:25 debt to equity; a bank syndicate lends against the project."),
             ("Construction", "Interest-only or added to the loan for 3–5 years; loan released against verified milestones."),
             ("COD", "The hinge: the loan converts to repayments sized to seasonal cash."),
             ("Operation", "DSCR covenant of about 1.2–1.3×; cash runs through the escrow waterfall before any dividend.")])
        risk = compare(
            "The two lives of a project loan",
            "Lesson 42.5: risk and loan terms change at the commercial operation date.",
            [("Before COD: construction risk", [("Earns", "Nothing"), ("Main risks", "Delay, cost overrun, geology, floods"),
                                               ("Lender's comfort", "Sponsor guarantees, independent engineer, milestone payments")], ""),
             ("After COD: operating risk", [("Earns", "PPA tariff × output"), ("Main risks", "River flow, machine breakdowns, NEA payment delays"),
                                            ("Lender's comfort", "DSCR covenant, escrow, debt service reserve, insurance")], "")])
        return "ch-42-project-finance.html", [
            ("cv-42-deal", H3("Step 3: how much is borrowed"), "before", deal),
            ("cv-42-risk", H3("How lenders bridge the gap"), "before", risk),
        ]

    def ch43():
        tariff = figure(
            "Two prices for the same electricity",
            "Typical recent run-of-river PPA, NPR per kWh, before escalation.",
            {"type": "bars", "categories": ["Dry season (Poush–Chaitra)", "Wet season (Baisakh–Mangsir)"], "values": [8.40, 4.80],
             "colors": [2, 1], "unit": "", "decimals": 2, "alt": "Dry-season tariff NPR 8.40, wet-season NPR 4.80: the dry rate is about 75% higher."},
            ["Season", "NPR per kWh"], [["Dry", "8.40"], ["Wet", "4.80"]],
            "Source: Lesson 43.2. The dry rate is about 75% higher for the same electricity.")
        esc = cards(
            "Escalation stops: why it matters",
            "Dry-season tariff of NPR 8.40 rising 3% a year for the first eight years, then frozen.",
            [("Year 8 dry tariff", "NPR 10.33", "8.40 × 1.03⁷, then fixed"),
             ("If it never stopped: year 30", "NPR 19.80", "8.40 × 1.03²⁹ — the common modelling error"),
             ("30-year revenue overstated by", "about 32%", "47.6 tariff-years against 36.0")])
        dscr = figure(
            "Himal Khola Hydropower: DSCR in the first eight years",
            "Imaginary 25 MW plant on the P90 case, level debt service of NPR 480 million. The tightest year is the first.",
            {"type": "bars", "categories": ["Y1", "Y2", "Y3", "Y4", "Y5", "Y6", "Y7", "Y8"], "values": [1.28, 1.32, 1.35, 1.39, 1.43, 1.47, 1.51, 1.55],
             "colors": [2, 1, 1, 1, 1, 1, 1, 1], "unit": "×", "decimals": 2,
             "alt": "DSCR rises from 1.28 in year 1 to 1.55 in year 8 as escalation lifts revenue."},
            ["Year", "DSCR"], [[f"Year {i}", f"{v:.2f}x"] for i, v in enumerate([1.28, 1.32, 1.35, 1.39, 1.43, 1.47, 1.51, 1.55], 1)],
            "Source: the worked DSCR table in Lesson 43.5. A typical covenant floor is 1.20–1.30x.")
        rate = figure(
            "Same plant, different interest rate",
            "Year 1 DSCR of the same project when its NPR 4.4 billion, 15-year loan floats with Nepal's rate cycle.",
            {"type": "hbars", "categories": ["8% (low-rate year, like 2026)", "10.5%", "13% (the 2023 peak)"], "values": [1.20, 1.03, 0.90],
             "colors": [1, 9, 2], "unit": "×", "decimals": 2,
             "alt": "DSCR 1.20 at 8%, 1.03 at 10.5% and 0.90 at 13%, when cash no longer covers the payment."},
            ["Loan rate", "Debt service (NPR mn)", "Year 1 DSCR"], [["8%", "514", "1.20x"], ["10.5%", "595", "1.03x"], ["13%", "681", "0.90x"]],
            "Source: Lesson 43.5. Commercial banks' average lending rate: about 13.0% (March 2023), 6.3% (mid-October 2026).")
        return "ch-43-hydropower-financial-model.html", [
            ("cv-43-tariff", H3("Escalation: a raise that stops"), "before", tariff),
            ("cv-43-esc", H3("The PPA is also the lender's safety net"), "before", esc),
            ("cv-43-dscr", H3("Two things to notice"), "before", dscr),
            ("cv-43-rate", "is a bet on rates staying low.</p>\n", "after", rate),
        ]

    def ch44():
        priced = cards(
            "Hydropower on NEPSE, 1 December 2026",
            "96 listed hydropower companies, from company tearsheets (real-example-hydro-peers.csv).",
            [("Median return on book, last 12 months", "4.3%", "TTM EPS ÷ book value per share"),
             ("Loss or no profit over 12 months", "27 of 97", "companies"),
             ("Median price-to-book", "3.9×", "not one below book"),
             ("P/B when ROE ≥ 12%", "4.3×", "18 companies"),
             ("P/B when ROE < 5%", "3.6×", "50 companies"),
             ("Justified P/B at 4.3% ROE", "≈0.36×", "4.3 ÷ 12, no growth, finite licence")],
            '<p class="cv-flow-note">The market barely separated strong earners from weak ones. Value each plant on the cash it can earn before its PPA ends.</p>')
        steps = flow(
            "Valuing a hydropower share in four steps",
            "Lesson 44.6, with the Nepal fixes from Chapters 17 and 32.",
            [("Cash to equity, year by year", "Seasons, royalty step-up at year 15, end of the tax holiday, loan repayments."),
             ("Discount it", "Cost of equity by Chapter 17's method: rupee yield − 3.06 + beta × 8.89% (about 11–13%)."),
             ("Little or no terminal value", "The PPA has an end date; value what the licence allows."),
             ("Cross-check", "TTM EPS, never one quarter × 4; EV/EBITDA against peers with similar remaining PPA terms.")])
        return "ch-44-evaluating-hydropower-stock.html", [
            ("cv-44-priced", H3("EV/EBITDA: a fairer comparison"), "before", priced),
            ("cv-44-steps", H3("The P/E trap, hydropower version"), "before", steps),
        ]

    return [ch42, ch43, ch44]
