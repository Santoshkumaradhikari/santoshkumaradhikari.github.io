"""Part III visuals (Chapters 13-18), used by build-chapter-visuals.py.

Every number here is taken from the chapter text; worked examples with imaginary
numbers say so.
"""


def build(V):
    cards, flow, figure, donut, compare, phases, sources = V.cards, V.flow, V.figure, V.donut, V.compare, V.phases, V.sources
    scale, lanes, timeline, decide, chip = V.scale, V.lanes, V.timeline, V.decide, V.chip

    # ------------------------------------------------------------ Chapter 13
    def ch13():
        rights = cards(
            "What one ordinary share gives you",
            "Four bundles of rights, working at the same time.",
            [("Economic", "Dividends", "cash or bonus shares when approved; rights offers; what is left in a winding-up"),
             ("Governance", "One vote", "per share at the general meeting: directors, accounts, big decisions"),
             ("Information", "Reports", "annual, quarterly and event disclosures; the shareholder register"),
             ("Transfer", "Sell on NEPSE", "through a broker; promoter shares by regulated routes")])
        income = flow(
            "Who is paid first from each year's revenue",
            "Ordinary shareholders get what is left at the very end.",
            [("Revenue", "Money coming in."),
             ("Operating costs", "Wages, supplies, rent, power."),
             ("Interest", "Bank loans, debentures, bonds."),
             ("Tax", "Corporate income tax."),
             ("Preference dividends", "If any preference shares exist."),
             ("Ordinary shareholders", "The residual: net profit.")])
        liq = flow(
            "If the company is wound up",
            "The same order, with more finality.",
            [("Secured creditors", "Paid from their collateral."),
             ("Unsecured creditors", "Next in line."),
             ("Preference shareholders", "Capital and unpaid preference dividends."),
             ("Ordinary shareholders", "Whatever remains — often nothing.")])
        four = cards(
            "Four numbers, four questions",
            "Never confuse them.",
            [("Face value", "Rs 100", "nominal value; used for dividend %, bonus accounting, paid-up capital"),
             ("Book value", "Equity ÷ shares", "what the accounts say each share owns; changes every year"),
             ("Market price", "Last trade", "what buyers and sellers agree today"),
             ("Intrinsic value", "Future cash", "today's value of future cash flows: the target of analysis")])
        yld = cards(
            "Worked example: a \"15% dividend\" is not a 15% yield",
            "Dividends are declared as a percentage of the Rs 100 face value. Yield = dividend in rupees ÷ the price you paid.",
            [("Declared", "15%", "of face value"),
             ("In rupees", "Rs 15", "15% × Rs 100"),
             ("Bought at Rs 550", "2.7% yield", "Rs 15 ÷ Rs 550"),
             ("After 5% tax", "Rs 14.25", "what an individual receives")])
        pb = figure(
            "The same book value, two market prices",
            "An imaginary bank with Rs 250 of book value a share. The accounts did not change; the market's view of its returns did.",
            {"type": "bars", "categories": ["Book value", "Price at ROE 18%", "Price at ROE 10%"], "values": [250, 375, 200], "colors": [9, 1, 2], "unit": "", "decimals": 0,
             "alt": "Book value Rs 250; price Rs 375 (1.5 times book) when ROE is 18%; Rs 200 (0.8 times) when ROE falls to 10%."},
            ["Item", "Rs per share", "P/B"], [["Book value", "250", "—"], ["Price when ROE is 18%", "375", "1.5×"], ["Price when ROE is 10%", "200", "0.8×"]],
            "Source: the worked example in this lesson.")
        jpb = cards(
            "Worked example: the justified price-to-book",
            "Justified P/B = (ROE − g) ÷ (r − g). Here r = 12% (the return shareholders require) and g = 5% (long-run growth).",
            [("ROE 18%", "~1.9×", "(18 − 5) ÷ (12 − 5)"),
             ("ROE 12% (= r)", "1.0×", "earning exactly what owners require"),
             ("ROE 10%", "~0.7×", "(10 − 5) ÷ (12 − 5)")],
            '<p class="cv-flow-note">The formula comes from the Gordon growth model; r and g are judgements, so read the answer as a range.</p>')
        lock = timeline(
            "How long promoters must wait, and the notices that follow",
            "Rules as described in this lesson; check each prospectus.",
            [("At IPO allotment", "Promoter shares locked in."),
             ("3 years", "Lock-in ends for most companies (Securities Registration and Issue Regulation 2073); hydropower as set in the prospectus, recently also 3 years."),
             ("5 years from start of operations", "Earliest promoter sales in banks and financial institutions (BAFIA); big transfers need NRB approval."),
             ("Before selling 15% or more", "Promoters give 5 trading days' public notice (since October 2026)."),
             ("Before selling a 5%+ stake", "Holders tell the company at least 15 days ahead (since August 2026).")])
        demat = timeline(
            "From paper certificates to demat",
            "How Nepal's shares became electronic records.",
            [("2010", "CDS and Clearing Ltd (CDSC) set up, owned by NEPSE."),
             ("Shrawan 2072 (Aug 2015)", "Shares of 22 commercial banks become demat-only."),
             ("Magh 2072 (Jan 2016)", "All NEPSE trading demat-only; unconverted companies halted."),
             ("September 2026", "About 8.1 million demat accounts.")])
        return "ch-13-ordinary-shares.html", [
            ("cv-13-rights", "works in practice.</p>\n", "after", rights),
            ("cv-13-income", "only after any preference dividend obligations are met.</p>\n", "after", income),
            ("cv-13-liq", "which in many insolvencies is nothing at all.</p>\n", "after", liq),
            ("cv-13-yield", "actually sells for five times that price.</p>\n", "after", yld),
            ("cv-13-four", '<h2 id="lesson-13-3-', "before", four),
            ("cv-13-pb", "so it prices the shares below it.</p>\n", "after", pb),
            ("cv-13-jpb", "only when ROE beats the cost of equity.</p>\n", "after", jpb),
            ("cv-13-lock", "and the company must publish the notice through NEPSE.</p>\n", "after", lock),
            ("cv-13-demat", "if they were held in a demat account.</p>\n", "after", demat),
        ]

    # ------------------------------------------------------------ Chapter 14
    def ch14():
        steps = timeline(
            "The road to listing",
            "The ten steps in the table, grouped. SEBON's queue makes the middle part slow.",
            [("Company", "Board decides to go public; appoints an Issue Manager."),
             ("Issue Manager", "Due diligence; drafts the prospectus; files it with SEBON."),
             ("SEBON review", "Questions back and forth: often many months (117 applications queued in November 2026)."),
             ("Subscription", "Window of 4 to 15 working days; apply through MeroShare (ASBA)."),
             ("Allotment", "Lottery if oversubscribed; blocked money released for the unlucky."),
             ("Listing", "First trade on NEPSE, within NEPSE's opening range.")])
        routes = compare(
            "Three ways an IPO is priced in Nepal",
            "Each tells you something different about how much cushion you get.",
            [("Par issue", [("Price", "Rs 100"), ("Set by", "Convention"), ("Your check", "Is the company worth Rs 100? Book value and earnings")], ""),
             ("Fixed premium", [("Price", "Above Rs 100, e.g. Rs 233 (Bhagawati Steel, 2026)"), ("Set by", "Issue Manager, justified to SEBON"), ("Your check", "Is the premium earned by ROE and growth?")], ""),
             ("Book-built", [("Price", "Cut-off minus 10%, e.g. Rs 820.80"), ("Set by", "Institutions' bids"), ("Your check", "The 10% discount is your only cushion")], "")])
        rel = figure(
            "Reliance Spinning Mills: from bids to trading",
            "Rs per share. Institutions bid between Rs 608 and Rs 912; the public paid 10% less than the cut-off; the listing rule opened trading near Rs 300.",
            {"type": "hbars", "categories": ["Bid band, low", "Cut-off (institutions)", "Public price", "First opening price", "May 2026 (about)"], "values": [608, 912, 820.8, 300, 3700],
             "colors": [9, 1, 1, 2, 3], "unit": "", "decimals": 1,
             "alt": "Bids from Rs 608, cut-off Rs 912, public price Rs 820.80, opening near Rs 300, and about Rs 3,700 by May 2026."},
            ["Point", "Rs"], [["Bid band", "608–912"], ["Cut-off", "912"], ["Public price (10% below)", "820.80"], ["First opening price", "about 300"], ["May 2026", "about 3,700"]],
            "Source: the figures in this lesson and Lesson 14.6.")
        dil = cards(
            "Worked example: use the share count after the IPO",
            "Profit stays at Rs 10 crore for now; 5 million new shares are sold at Rs 150.",
            [("Before", "EPS Rs 10", "Rs 10 crore ÷ 10 million shares"),
             ("After", "EPS Rs 6.67", "Rs 10 crore ÷ 15 million shares"),
             ("P/E on old count", "15×", "150 ÷ 10"),
             ("P/E you really pay", "22.5×", "150 ÷ 6.67")])
        jpb = figure(
            "Justified price-to-book at different returns on equity",
            "Justified P/B = (ROE − g) ÷ (r − g), with r = 12% and g = 5%. Above 1× only when ROE beats the 12% shareholders require.",
            {"type": "bars", "categories": ["ROE 9%", "ROE 12%", "ROE 15%", "ROE 19%"], "values": [0.57, 1.0, 1.43, 2.0], "colors": [2, 9, 1, 1], "unit": "×", "decimals": 2,
             "alt": "Justified P/B of 0.57 at 9% ROE, 1.0 at 12%, 1.43 at 15% and 2.0 at 19%."},
            ["ROE", "Justified P/B"], [["9%", "0.57×"], ["12%", "1.00×"], ["15%", "1.43×"], ["19%", "2.00×"]],
            "Source: the formula in this lesson (from the Gordon growth model). A guide to the right range, not a precise answer.")
        quota = donut(
            "Who the public offering is reserved for",
            "A typical non-book-built issue. Project-affected locals usually get a separate offering first.",
            [("General public", 80, 1), ("Reserved: migrant workers 10%, employees up to 5%, mutual funds 5%", 20, 2)], "80%", "general public",
            ["Group", "Typical share"], [["Nepalis working abroad on labour permits", "10% of the public offering"], ["Employees", "up to about 5%"], ["Mutual funds", "5%"], ["General public", "the rest (about 80%)"], ["Qualified institutions", "only in book-built issues (40% in Reliance Spinning Mills)"]],
            "Source: the quota table in this lesson.", decimals=0)
        odds = figure(
            "Your real odds: successful applicants ÷ valid applicants",
            "\"Oversubscribed X times\" counts shares applied for, not people.",
            {"type": "hbars", "categories": ["Madhya Bhotekoshi, 2021 (3.9× oversubscribed)", "Reliance Spinning Mills, 2025 (29×)"], "values": [35.8, 3.5], "colors": [1, 2], "unit": "%", "decimals": 1,
             "alt": "About 36% of applicants got shares in Madhya Bhotekoshi; about 3.5% in Reliance Spinning Mills."},
            ["Issue", "Successful", "Valid applicants", "Odds"], [["Madhya Bhotekoshi (2021)", "819,000", "2.29 million", "about 36% (1 in 3)"], ["Reliance Spinning Mills (2025)", "18,495", "532,888", "about 3.5% (1 in 29)"]],
            "Source: allotment figures as given in this lesson.")
        run = timeline(
            "The usual life of a hot NEPSE listing",
            "From the Canon's study of 67 IPO listings, January 2022 to June 2026.",
            [("First trade", "Capped at three times face value (since early 2026), so about Rs 300 for a Rs 100 share."),
             ("Circuit run", "Locks at the daily limit day after day; median 7 days (9 since February 2026)."),
             ("The turn", "Holders start selling at the limit; the typical run had doubled the price (tripled since February 2026)."),
             ("After the run", "Real price discovery begins; the weeks after were usually down.")])
        after = figure(
            "After the circuit run ended: median returns",
            "All 67 listings, from the close of the last circuit day. Prices only, no dividends or costs.",
            {"type": "hbars", "categories": ["20 trading days", "60 trading days", "120 trading days", "180 trading days"], "values": [-10, -15, 8, 1], "colors": [2, 2, 1, 1], "unit": "%", "decimals": 0,
             "alt": "Median returns of −10% after 20 days, −15% after 60, +8% after 120 and +1% after 180 trading days."},
            ["Trading days after the run", "Median (all 67)", "Share of cases up", "Median (listings since Feb 2026)"],
            [["20", "−10%", "34%", "−20%"], ["60", "−15%", "39%", "−29%"], ["120", "+8%", "56%", "−44% (10 cases)"], ["180", "+1%", "51%", "too few cases"]],
            'Source: the Canon\'s study in this lesson (data downloadable). Worldwide research finds the same shape: cheap at issue, weak afterwards (Jay Ritter, 1991).')
        layers = flow(
            "The six-layer IPO check",
            "Run every layer before applying; then ask if you would buy at the issue price tomorrow.",
            [("1. Business", "Can you explain how it makes money in two sentences?"),
             ("2. Promoters", "Track record, lock-in, related parties."),
             ("3. Financials", "Real profits, sound balance sheet, cash matching profit; grade and rating."),
             ("4. Price", "P/E and P/B after the issue against the sector and the justified range."),
             ("5. Use of money", "Will each rupee earn more than it costs?"),
             ("6. Expected value", "Odds × likely gain against money blocked.")])
        return "ch-14-ipos.html", [
            ("cv-14-steps", "but the public issue opened only in December 2025.</p>\n", "after", steps),
            ("cv-14-routes", "to sell 15 lakh shares at Rs 233.</p>\n", "after", routes),
            ("cv-14-reliance", "can put the first trade far below what you paid.</p>\n", "after", rel),
            ("cv-14-dil", "each plate gets less.</p>\n", "after", dil),
            ("cv-14-jpb", "not a precise answer.</p>\n", "after", jpb),
            ("cv-14-quota", "about 1 applicant in 29 was lucky.</p>\n", "after", quota),
            ("cv-14-odds", "(18,495 of 532,888).</p>\n", "after", odds),
            ("cv-14-run", "priced for a great deal of good news.</p>\n", "after", run),
            ("cv-14-after", "only 10 have been followed for six months.</p>\n", "after", after),
            ("cv-14-layers", "with greater specificity.</p>\n", "after", layers),
        ]

    return [ch13, ch14]
