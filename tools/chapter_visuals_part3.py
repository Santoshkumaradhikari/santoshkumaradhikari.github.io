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

    # ------------------------------------------------------------ Chapter 15
    def ch15():
        rule = timeline(
            "Why Nepal's banks kept asking shareholders for money",
            "The capital rule that set off a decade of rights issues, bonus shares, FPOs and mergers.",
            [("Before 2015", "Minimum paid-up capital for a commercial bank: Rs 2 arba."),
             ("July 2015", "NRB's monetary policy quadruples it to <strong>Rs 8 arba</strong>, to be met within two years."),
             ("2015–2017", "Rights issues, bonus shares, FPOs and mergers, in large amounts and in a short time."),
             ("2026", "20 licensed commercial banks, down from 30 in 2015."),
             ("19 November 2026", "SEBON plans to let rights entitlements trade on NEPSE (a proposal, not yet working).")])
        terp = figure(
            "Bank X: why the price falls after a 1-for-2 rights issue",
            "TERP = (N × market price + R × rights price) ÷ (N + R). Like mixing 100 litres of milk worth Rs 400 with 50 litres bought at Rs 100.",
            {"type": "bars", "categories": ["Before", "Rights price", "TERP"], "values": [400, 100, 300], "colors": [9, 2, 1], "unit": "", "decimals": 0,
             "alt": "Market price Rs 400, rights price Rs 100, theoretical ex-rights price Rs 300."},
            ["Item", "Rs per share"], [["Market price before (100 million shares)", "400"], ["Rights price (50 million new shares)", "100"], ["TERP: (40,000 + 5,000) ÷ 150 million", "300"]],
            "Source: the worked example in this lesson (an imaginary bank).")
        wealth = figure(
            "Doing nothing costs Rs 200",
            "An investor with two Bank X shares and Rs 100 in cash. Wealth in rupees, before costs and market moves.",
            {"type": "bars", "categories": ["Before the issue", "Subscribes", "Lets it lapse"], "values": [900, 900, 700], "colors": [9, 1, 2], "unit": "", "decimals": 0,
             "alt": "Wealth Rs 900 before; Rs 900 after subscribing; Rs 700 after letting the entitlement lapse."},
            ["Choice", "Shares", "Cash", "Total wealth"], [["Before", "2 × Rs 400 = 800", "100", "900"], ["Subscribes", "3 × Rs 300 = 900", "0", "900"], ["Lets it lapse", "2 × Rs 300 = 600", "100", "700"]],
            "Source: the wealth table in this lesson.")
        price = figure(
            "The cheaper the rights price, the more the entitlement is worth",
            "A share at Rs 500, a 1-for-2 issue, and three possible rights prices. Value of the right per old share = market price − TERP.",
            {"type": "bars", "categories": ["Rs 100", "Rs 250", "Rs 400"], "values": [133.33, 83.33, 33.33], "colors": [1, 1, 9], "unit": "", "decimals": 2,
             "alt": "Entitlement worth Rs 133.33 per old share at a Rs 100 rights price, Rs 83.33 at Rs 250 and Rs 33.33 at Rs 400."},
            ["Rights price", "TERP", "Value of the right per old share"], [["Rs 100 (par)", "Rs 366.67", "Rs 133.33"], ["Rs 250 (the lesson's example)", "Rs 416.67", "Rs 83.33"], ["Rs 400", "Rs 466.67", "Rs 33.33"]],
            "Source: the TERP formula in this lesson; the Rs 100 and Rs 400 cases are added for comparison.")
        nhpc = cards(
            "Worked example: NEPSE's adjusted price for NHPC, June 2023",
            "Adjusted price = (last price + rights price × ratio) ÷ (1 + ratio). The same idea as TERP.",
            [("Last price", "Rs 223.10", "before book closure"),
             ("Add", "0.5 × Rs 100", "a 50% rights issue at par"),
             ("Divide by 1.5", "Rs 182.07", "the formula's answer"),
             ("Reported", "Rs 182.7", "most likely a typing slip")])
        ask = decide(
            "Before you subscribe: five questions",
            "Answer them in order. A \"no\" points to the action on the right.",
            [("<strong>1. Would I still buy this company at TERP?</strong>", chip("watch", "If no"), "Let it lapse and rethink the whole holding."),
             ("<strong>2. Will the new money earn more than it costs?</strong>", chip("watch", "If no"), "Dilution is likely to destroy value."),
             ("<strong>3. Is the price at TERP sensible (P/B, P/E)?</strong>", chip("watch", "If no"), "Subscribe in part, or not at all."),
             ("<strong>4. Can I pay without borrowing or straining?</strong>", chip("watch", "If no"), "Consider selling some old shares to fund part."),
             ("<strong>5. Is this the best use of the money?</strong>", chip("watch", "If no"), "A bond, deposit or other share may beat it.")],
            "Entitlements are not yet traded on NEPSE, so anything you do not use is usually lost to you.")
        fpo = figure(
            "Four Nepali FPOs: how far below the market they were priced",
            "Discount of the FPO price to the market price quoted for each issue. Nepal Bank's discount vanished before the issue closed.",
            {"type": "hbars", "categories": ["Standard Chartered, 2017 (Rs 1,290 vs 1,970)", "Himalayan Bank, 2025 (Rs 157 vs ~235)", "NMB Bank, 2018 (Rs 333 vs 405)", "Nepal Bank, 2018 (Rs 280 vs ~314 in June)", "Nepal Bank at close (Rs 280 vs ~280)"],
             "values": [34.5, 33.2, 17.8, 10.8, 0], "colors": [1, 1, 1, 9, 2], "unit": "%", "decimals": 1,
             "alt": "Discounts of about 34.5% for Standard Chartered, 33% for Himalayan Bank, 17.8% for NMB Bank, 10.8% for Nepal Bank in June and nothing by the close."},
            ["Issue", "FPO price", "Market price", "Discount", "What happened"],
            [["Standard Chartered (2017)", "1,290", "1,970", "34.5%", "10.7× oversubscribed"], ["Himalayan Bank (2025)", "157", "about 230–240", "about 33%", "about 1.7 million applicants; lottery"],
             ["NMB Bank (2018)", "333", "405", "17.8%", "all valid applicants allotted"], ["Nepal Bank (2018)", "280", "about 314 → 280", "about 11% → 0%", "only 53% taken up"]],
            "Source: the FPO table in this lesson. Raw closing prices, not adjusted for later bonus shares.")
        hbl = figure(
            "Himalayan Bank: the same share, two kinds of buyer",
            "Rs per share, July 2025 and a year later. FPO buyers were ahead; market buyers at the same time were behind.",
            {"type": "bars", "categories": ["FPO price", "Market then", "A year later"], "values": [157, 240, 200], "colors": [1, 2, 9], "unit": "", "decimals": 0,
             "alt": "FPO price Rs 157, market price about Rs 240 at the time, about Rs 200 a year later."},
            ["Buyer", "Paid", "A year later", "Change"], [["FPO applicant who was allotted", "Rs 157", "about Rs 200", "about +27%"], ["Market buyer", "about Rs 240", "about Rs 200", "about −17%"]],
            "Source: the FPO table in this lesson. A discount protects those who get the cheap shares; it does not make the company a good investment.")
        eva = cards(
            "Worked example: does the new money earn its keep?",
            "Economic value added = (return on the new money − cost of equity) × the new money. Here a bank raises Rs 1 arba and shareholders need 12%.",
            [("Earns Rs 15 crore a year", "15%", "Rs 15 crore ÷ Rs 100 crore"),
             ("Value added", "+Rs 3 crore", "(15% − 12%) × Rs 100 crore, each year"),
             ("If it earns only 7%", "−Rs 5 crore", "(7% − 12%) × Rs 100 crore, each year"),
             ("The test", "Beat ~12%", "read what the prospectus says the money is for")])
        then = figure(
            "Nepal's commercial banks: then and now",
            "Percent, except the lending–deposit gap, which is in percentage points. Earlier readings from 2012/13 to 2016; now is mid-July 2026.",
            {"type": "hbars", "categories": ["Return on equity, then", "Return on equity, now", "Lending–deposit gap, then", "Lending–deposit gap, now", "Tier 1 capital, then", "Tier 1 capital, now", "Bad loans, then", "Bad loans, now"],
             "values": [24.4, 9.6, 5.2, 3.4, 14.1, 10.0, 3.3, 5.7], "colors": [9, 2, 9, 2, 9, 2, 9, 2], "unit": "", "decimals": 1,
             "alt": "Return on equity 24.4% then, 9.6% now; lending-deposit gap 5.2 points then, 3.4 now; Tier 1 capital 14.1% then, 10.0% now; bad loans 3.3% then, 5.7% now."},
            ["Indicator", "Earlier", "Mid-July 2026"], [["Return on equity", "24.4% (FY 2012/13)", "9.6%"], ["Lending rate − deposit rate", "11.4 − 6.2 = 5.2 points (2016)", "6.6 − 3.2 = 3.4 points"],
                                                        ["Tier 1 capital ratio", "14.1% (2016)", "10.0%"], ["Bad loans", "3.3% (2015)", "about 5.7%"]],
            "Source: the case-study table in this lesson. Definitions differ slightly between sources: read direction and size, not precise values.",
            legend=[("Earlier", 9), ("Mid-July 2026", 2)])
        idx = figure(
            "Nine years of bank shares against the whole market",
            "Change in the index, July 2017 to July 2026.",
            {"type": "bars", "categories": ["Commercial-bank index", "NEPSE index"], "values": [1, 64], "colors": [2, 1], "unit": "%", "decimals": 0,
             "alt": "Commercial-bank share index up about 1%; NEPSE up about 64%."},
            ["Index", "July 2017 to July 2026"], [["Commercial banks", "+1%"], ["NEPSE", "+64%"]],
            "Source: the case-study table in this lesson (ShareSansar, August 2026). Price indices; dividends not included.")
        return "ch-15-rights-issues-fpos.html", [
            ("cv-15-rule", "20 licensed in 2026.</p>\n", "after", rule),
            ("cv-15-terp", "Rights shares work the same way.</p>\n", "after", terp),
            ("cv-15-wealth", "give the right to one new share.</p>\n", "after", wealth),
            ("cv-15-price", "closer to the market price.</p>\n", "after", price),
            ("cv-15-nhpc", "the amount being raised and the wider market.</p>\n", "after", nhpc),
            ("cv-15-ask", "better return for its risk than those alternatives.</p>\n", "after", ask),
            ("cv-15-fpo", "  <p>Two lessons stand out.", "before", fpo),
            ("cv-15-hbl", "not adjusted for later bonus shares.)</p>\n", "after", hbl),
            ("cv-15-eva", "can beat about 12 percent.</p>\n", "after", eva),
            ("cv-15-then", "not as a precise series.</em></p>\n", "after", then),
            ("cv-15-index", "but not the only one.</p>\n", "after", idx),
        ]

    # ------------------------------------------------------------ Chapter 16
    def ch16():
        deal = lanes(
            "Two ways to get in and out",
            "The savings cooperative and the dhukuti: who you deal with decides the price you get.",
            [("Open-ended fund", chip("good", "Deal with the manager"), ["Subscribe: the manager creates new units", "Redeem: the manager cancels your units", "Price linked to NAV, within 90%–110% of it", "Sellers pay a 0.03% SEBON fee"], "Units are dealt with through the manager under the scheme terms."),
             ("Closed-ended fund", chip("watch", "Trade on NEPSE"), ["Fixed units from the IPO", "Buy or sell through a broker", "Price set by buyers and sellers", "Wind-up distribution follows cancellation approval"], "No premium appeared among the 42 matched August 2026 observations; this was not a full-market census.")],
            source="Source: Regulations 27 and 31–32 in the published 2067 English translation; the August 2026 price/NAV observation is the 42-row sample in Lesson 16.3.")
        nav = cards(
            "Worked example: working out NAV per unit",
            "An imaginary scheme. NAV = (portfolio at market value + cash and receivables − liabilities) ÷ units.",
            [("Shares and bonds", "Rs 95 crore", "at today's market prices"),
             ("Plus cash, less liabilities", "+Rs 6 − Rs 1 crore", "bank balance; fees owed"),
             ("Net assets", "Rs 100 crore", "what unit holders own"),
             ("÷ 8 crore units", "NAV Rs 12.50", "per unit")])
        fees = cards(
            "Three bodies, three fee caps",
            "Yearly maximums under Regulation 23, charged on the NAV at the end of each fiscal year.",
            [("Fund Supervisor", "0.5%", "watches over the manager and depository"),
             ("Fund Manager", "2%", "invests, values the fund, reports"),
             ("Depository", "0.5%", "holds the assets and unit records"),
             ("All three", "up to 3%", "audit, legal and listing costs come on top")])
        count = donut(
            "About 60 operating schemes in mid-2026",
            "Most of Nepal's fund money sits in closed-end schemes listed on NEPSE.",
            [("Closed-end, listed on NEPSE", 46, 1), ("Open-ended, dealt with the manager", 14, 2)], "60", "schemes",
            ["Type", "Schemes"], [["Closed-end, listed on NEPSE", "46"], ["Open-ended", "14"], ["Matured by May 2026", "14 (not counted above)"]],
            "Source: the industry figures in this lesson.", unit="", decimals=0)
        aum = figure(
            "Fund assets grew six-fold but are still small",
            "Rs arba held in shares, bank balances and bonds.",
            {"type": "bars", "categories": ["2019", "Shrawan 2083 (mid-2026)"], "values": [13.6, 87], "colors": [9, 1], "unit": "", "decimals": 1,
             "alt": "About Rs 13.6 arba in 2019 and Rs 87 arba in mid-2026, about 2% of NEPSE's market value."},
            ["When", "Fund assets", "NEPSE market value", "Share"], [["2019", "about Rs 13.6 arba", "—", "—"], ["Mid-2026", "about Rs 87 arba", "about Rs 4,460 arba", "about 2%"]],
            "Source: the industry figures in this lesson.")
        disc = scale(
            "Every closed-end scheme traded below NAV in August 2026",
            "Discount to NAV for the 42 schemes the Canon could match. None traded at a premium.",
            -3, 16,
            [(0.1, "Smallest <b>0.1%</b>", False, "down"), (4.5, "<b>4.5%</b>", False, "up"), (6.7, "Median <b>6.7%</b>", True, "down"),
             (8.7, "<b>8.7%</b>", False, "up"), (13.0, "Largest <b>13.0%</b>", False, "down")],
            ("← Close to NAV", "Deep discount →"),
            "Half the schemes sat between 4.5% and 8.7%. Smallest: Sunrise First Mutual Fund. Largest: Citizens Santulit Yojana. A one-month snapshot, not a history.",
            "Source: the Canon's snapshot in this lesson (ShareSansar NAV report for Shrawan 2083; NEPSE prices to 16 August 2026; data downloadable).")
        dex = cards(
            "Worked example: discount and potential gain are not the same number",
            "Discount = (NAV − price) ÷ NAV. Gain if it closes = (NAV − price) ÷ price.",
            [("NAV", "Rs 12.50", "per unit"),
             ("Market price", "Rs 10.80", "on NEPSE"),
             ("Discount", "13.6%", "Rs 1.70 ÷ Rs 12.50"),
             ("Gain if it fully closes", "15.7%", "Rs 1.70 ÷ Rs 10.80")])
        split = figure(
            "A narrowing discount cannot rescue a falling portfolio",
            "NAV falls from Rs 100 to Rs 90; the discount narrows from 15% to 10%. 1 + price return = (NAV change) × (price-to-NAV change).",
            {"type": "hbars", "categories": ["Portfolio (NAV)", "Discount narrowing", "Your price return"], "values": [-10, 5.9, -4.7], "colors": [2, 1, 2], "unit": "%", "decimals": 1,
             "alt": "Portfolio down 10%, discount narrowing adds 5.9%, price return minus 4.7%."},
            ["Part", "Start", "End", "Change"], [["NAV", "Rs 100", "Rs 90", "−10%"], ["Price ÷ NAV", "0.85", "0.90", "+5.9%"], ["Price", "Rs 85", "Rs 81", "0.90 × 1.059 − 1 = −4.7%"]],
            "Source: the worked example in this lesson. The parts multiply; they do not simply add.")
        scen = figure(
            "Buying at Rs 11.90: three ways the next two years could go",
            "NAV starts at Rs 14.20 (a 16.2% discount). Price returns only: no dividends, costs or tax.",
            {"type": "hbars", "categories": ["Bull", "Base", "Bear"], "values": [31.3, 9.8, -18.9], "colors": [1, 9, 2], "unit": "%", "decimals": 1,
             "alt": "Bull case plus 31.3%, base case plus 9.8%, bear case minus 18.9%."},
            ["Scenario", "NAV", "Discount", "End price", "Return"], [["Bull", "+10% to Rs 15.62", "closes", "Rs 15.62", "+31.3%"], ["Base", "flat at Rs 14.20", "halves to about 8%", "about Rs 13.06", "+9.8%"], ["Bear", "−15% to Rs 12.07", "widens to 20%", "about Rs 9.66", "−18.9%"]],
            "Source: the scenario table in this lesson.")
        pay = figure(
            "Maturity payouts vary widely",
            "Rs per unit paid when two schemes matured, against the Rs 10 issue price.",
            {"type": "hbars", "categories": ["Siddhartha Investment Growth Scheme 1", "Issue price", "NIBL Pragati Fund"], "values": [21.77, 10, 9.58], "colors": [1, 9, 2], "unit": "", "decimals": 2,
             "alt": "Siddhartha Investment Growth Scheme 1 paid Rs 21.77 a unit; NIBL Pragati Fund paid Rs 9.58, below the Rs 10 issue price."},
            ["Scheme", "Payout per unit"], [["Siddhartha Investment Growth Scheme 1", "Rs 21.77"], ["NIBL Pragati Fund", "Rs 9.58"], ["Issue price", "Rs 10"]],
            "Source: matured-scheme figures in this lesson (schemes matured by May 2026). Dividends paid during the schemes' lives are extra.")
        gap = figure(
            "A 1% fee difference over 20 years",
            "Rs 5 lakh invested at a 10% gross return a year: value after 20 years, Rs lakh.",
            {"type": "bars", "categories": ["Invested", "2% fees", "1% fees"], "values": [5, 23.3, 28.0], "colors": [9, 2, 1], "unit": "", "decimals": 1,
             "alt": "Rs 5 lakh grows to about Rs 23.3 lakh with 2% fees and Rs 28.0 lakh with 1% fees after 20 years."},
            ["Year", "1% fees (9% net), Rs lakh", "2% fees (8% net), Rs lakh"], [[str(y), f"{5 * 1.09 ** y:.1f}", f"{5 * 1.08 ** y:.1f}"] for y in (0, 5, 10, 15, 20)],
            "Source: the arithmetic in this lesson. A gap of about Rs 4.7 lakh: 17% less wealth from one extra percentage point a year.")
        sip = figure(
            "Rupee-cost averaging: Rs 2,000 a month buys more units when NAV is low",
            "Units bought each month at NAVs of Rs 10, Rs 8 and Rs 12. Average cost Rs 9.73 against an average NAV of Rs 10.00.",
            {"type": "bars", "categories": ["Month 1", "Month 2", "Month 3"], "values": [200, 250, 166.67], "colors": [9, 1, 2], "unit": "", "decimals": 0,
             "alt": "200 units at NAV Rs 10, 250 units at Rs 8 and 166.67 units at Rs 12."},
            ["Month", "NAV", "Invested", "Units"], [["1", "Rs 10", "Rs 2,000", "200"], ["2", "Rs 8", "Rs 2,000", "250"], ["3", "Rs 12", "Rs 2,000", "166.67"], ["Total", "average Rs 10.00", "Rs 6,000", "616.67 (cost Rs 9.73 each)"]],
            "Source: the worked example in this lesson. Not a guarantee of profit; in a steadily rising market a lump sum usually does better.")
        steps = flow(
            "The Nepal mutual fund decision, step by step",
            "Write down your answer at each step.",
            [("1. Legitimate?", "On SEBON's lists; current scheme document."),
             ("2. Right structure?", "Open-ended or closed-ended, for your needs."),
             ("3. What does it own?", "Holdings, concentration, cash and debt."),
             ("4. Real performance?", "Total return against a fitting benchmark, over varied conditions where reliable data permit."),
             ("5. Right price?", "Discount against its own history and peers."),
             ("6. Total cost?", "Expenses, trading, your charges, tax."),
             ("7. Decide", "Apply, Watch or Reject.")])
        return "ch-16-mutual-funds.html", [
            ("cv-16-deal", "a closed-ended fund is the dhukuti.</p>\n", "after", deal),
            ("cv-16-nav", "  <h3>Closed-Ended Funds</h3>", "before", nav),
            ("cv-16-fees", "charged on the NAV at the end of each fiscal year.</p>\n", "after", fees),
            ("cv-16-aum", "the place to check the current picture.</p>\n", "after", aum),
            ("cv-16-count", "the place to check the current picture.</p>\n", "after", count),
            ("cv-16-disc", "which this book has not yet built.</em></p>\n", "after", disc),
            ("cv-16-dex", "  <p>Why Discounts Persist: The Structural Explanations</p>", "before", dex),
            ("cv-16-split", "measured from different starting points.)</p>\n", "after", split),
            ("cv-16-scen", "  <h3>Risks of Discount Investing</h3>", "before", scen),
            ("cv-16-pay", '  <h2 id="lesson-16-4-', "before", pay),
            ("cv-16-gap", "(about Rs 23.3 lakh against Rs 28.0 lakh).</p>\n", "after", gap),
            ("cv-16-sip", "  <p>Building the First Portfolio: A Principles-Based Approach</p>", "before", sip),
            ("cv-16-steps", "  <h3>The Investor's Progression</h3>", "before", steps),
        ]

    # ------------------------------------------------------------ Chapter 17
    def ch17():
        anat = cards(
            "What a debenture promises, in four numbers",
            "A typical listed bank debenture. Read the prospectus and trust deed for the real terms.",
            [("Face value", "Rs 1,000", "repaid at maturity"),
             ("Coupon 10%", "Rs 100 a year", "10% × Rs 1,000, on the face value"),
             ("Maturity", "5–10 years", "most bank issues run ten"),
             ("Rating", "e.g. BBB+", "an agency's opinion, not a guarantee")])
        queue = flow(
            "Who is paid first when a company is wound up",
            "Insolvency Act, 2063, Section 57. Secured creditors first deal with their own collateral, and claim only any shortfall (Section 54).",
            [("1. Insolvency officials", "Their costs and fees; loans taken during the process."),
             ("2. Workers", "Unpaid wages, then leave, gratuity and provident fund."),
             ("3. Other accepted debts", "Where unsecured debenture holders stand."),
             ("4. Interest on debts", "Only if money is left."),
             ("5. Preference shareholders", ""),
             ("6. Ordinary shareholders", "Whatever remains, often nothing.")],
            "Banks are usually resolved under NRB law instead, and a subordinated bank debenture ranks behind every depositor.")
        turn = figure(
            "Debenture trading jumped about tenfold in 2025/26",
            "Turnover of the 23 debentures in the Canon's dataset, Rs arba. Press figures for the whole market show the same jump.",
            {"type": "bars", "categories": ["2023/24", "2024/25", "2025/26"], "values": [0.76, 1.05, 11.45], "colors": [9, 9, 1], "unit": "", "decimals": 2,
             "alt": "Turnover of Rs 0.76 arba in 2023/24, Rs 1.05 arba in 2024/25 and Rs 11.45 arba in 2025/26."},
            ["Fiscal year", "Canon's 23 debentures", "Whole market (press, citing NEPSE)"], [["2023/24 (2080/81)", "Rs 0.76 arba", "—"], ["2024/25 (2081/82)", "Rs 1.05 arba", "Rs 3.33 arba"], ["2025/26 (2082/83)", "Rs 11.45 arba", "Rs 34.26 arba"]],
            "Source: the Canon's calculation (data downloadable) and The Annapurna Express, August 2026.")
        rates = figure(
            "Why an old 10% debenture looks so attractive",
            "Rates in mid-October 2026, against the coupon on Kumari Bank's 10% debenture of 2090.",
            {"type": "hbars", "categories": ["91-day treasury bill", "Interbank rate", "Commercial-bank deposit rate (average)", "Old debenture coupon"], "values": [1.01, 2.75, 3.07, 10], "colors": [9, 9, 9, 1], "unit": "%", "decimals": 2,
             "alt": "91-day bill 1.01%, interbank 2.75%, average deposit rate 3.07%, debenture coupon 10%."},
            ["Rate", "Mid-October 2026", "A year earlier"], [["91-day treasury bill", "1.01%", "1.91%"], ["Interbank rate", "2.75%", "—"], ["Average commercial-bank deposit rate", "3.07%", "3.85%"], ["Kumari Bank debenture coupon", "10%", "10%"]],
            "Source: NRB figures as given in this chapter. The coupon is on face value; the yield a buyer earns depends on the price paid (Lesson 17.4).")
        pv = figure(
            "Where a bond's price comes from",
            "Present value of each payment from an 8% five-year bond at a 10% yield. Rs, adding up to Rs 924.18.",
            {"type": "hbars", "categories": ["Year 1: Rs 80", "Year 2: Rs 80", "Year 3: Rs 80", "Year 4: Rs 80", "Year 5: Rs 1,080"], "values": [72.73, 66.12, 60.11, 54.64, 670.60], "colors": [1, 1, 1, 1, 2], "unit": "", "decimals": 2,
             "alt": "Present values 72.73, 66.12, 60.11, 54.64 and 670.60, totalling 924.18."},
            ["Payment", "Divided by", "Present value"], [["Rs 80 in year 1", "1.10", "72.73"], ["Rs 80 in year 2", "1.10²", "66.12"], ["Rs 80 in year 3", "1.10³", "60.11"], ["Rs 80 in year 4", "1.10⁴", "54.64"], ["Rs 1,080 in year 5", "1.10⁵", "670.60"], ["Price", "", "924.18"]],
            "Source: the worked example in this lesson.")
        curve = figure(
            "The inverse rule: higher yields, lower prices",
            "The same 8% five-year bond priced at five market yields. Rs per Rs 1,000 of face value.",
            {"type": "bars", "categories": ["4%", "6%", "8%", "10%", "12%"], "values": [1178.07, 1084.25, 1000, 924.18, 855.81], "colors": [1, 1, 9, 2, 2], "unit": "", "decimals": 0,
             "alt": "Price Rs 1,178 at 4%, Rs 1,084 at 6%, Rs 1,000 at 8%, Rs 924 at 10% and Rs 856 at 12%."},
            ["Market yield", "Price", "Compared with par"], [["4%", "1,178.07", "Premium"], ["6%", "1,084.25", "Premium"], ["8%", "1,000.00", "Par"], ["10%", "924.18", "Discount"], ["12%", "855.81", "Discount"]],
            "Source: the table in this lesson; the 4% and 12% prices are added with the same formula.")
        kum = figure(
            "Kumari Bank's 10% debenture: the higher the price, the lower your yield",
            "Approximate yield to maturity at traded prices of Rs 1,040, Rs 1,216 and Rs 1,460 (yearly coupons assumed; accrued interest ignored).",
            {"type": "bars", "categories": ["Aug 2024", "May 2026", "Sep 2026"], "values": [9.3, 6.1, 2.7], "colors": [1, 9, 2], "unit": "%", "decimals": 1,
             "alt": "Yield about 9.3% at Rs 1,040, 6.1% at Rs 1,216 and 2.7% at Rs 1,460."},
            ["Date", "Price", "Years left", "Yield to maturity"], [["August 2024", "Rs 1,040", "9", "9.3%"], ["May 2026", "Rs 1,216", "7", "6.1%"], ["September 2026", "Rs 1,460", "7", "2.7%"]],
            "Source: the Canon's calculation in this lesson (data downloadable). The May price came from a trade of three units.")
        dur = figure(
            "Duration is a good guide for small moves, convexity for big ones",
            "Price change of the 8% five-year bond when its yield rises from 10%.",
            {"type": "hbars", "categories": ["+1 point: duration estimate", "+1 point: exact", "+3 points: duration estimate", "+3 points: with convexity", "+3 points: exact"], "values": [-3.89, -3.79, -11.68, -10.77, -10.83], "colors": [9, 1, 9, 9, 1], "unit": "%", "decimals": 2,
             "alt": "For +1 point: duration estimate −3.89%, exact −3.79%. For +3 points: duration estimate −11.68%, with convexity −10.77%, exact −10.83%."},
            ["Yield rise", "Duration estimate", "Duration + convexity", "Exact"], [["+1 point", "−3.89%", "−3.79%", "−3.79%"], ["+3 points", "−11.68%", "−10.77%", "−10.83%"]],
            "Source: the table in this lesson. Modified duration 3.89; convexity about 20.1.")
        req = cards(
            "Worked example: the yield you should demand",
            "Illustration only. Required yield = government yield + credit spread + extra for subordination and thin trading.",
            [("Government, 7 years", "4%", "the starting point"),
             ("Credit risk, BBB+ bank", "+1.5 points", "an estimate, stated openly"),
             ("Subordination, liquidity", "+1 point", "behind depositors; few trades"),
             ("Required vs offered", "6.5% vs 2.7%", "Kumari Bank's debenture at Rs 1,460 looks expensive")])
        ecl = cards(
            "Worked example: expected credit loss",
            "Illustration only. Expected loss = chance of default × loss if it happens × amount at stake.",
            [("Chance of default", "2% a year", "your judgement"),
             ("Loss if it happens", "60%", "after a 40% recovery"),
             ("Expected loss", "Rs 1,200 a year", "0.02 × 0.60 × Rs 1,00,000"),
             ("Against the extra yield", "1.2 of 2.5 points", "the rest must pay for illiquidity, tax and bad cases")])
        erp = cards(
            "How Damodaran builds Nepal's equity risk premium",
            "January 2026 table. One method on one date, designed mainly for US-dollar valuations.",
            [("Default spread for Ba3", "3.06%", "from the sovereign rating"),
             ("× share-to-bond volatility", "× about 1.52", "emerging-market average"),
             ("Country risk premium", "4.66%", "3.06% × 1.52"),
             ("+ mature-market premium 4.23%", "8.89%", "total for Nepal")])
        pe = figure(
            "Higher government yields, lower fair P/E",
            "Fair P/E at three government yields, for a no-growth company paying out all profits: fair P/E = 1 ÷ cost of equity. Cost of equity = (yield − 3.06 default spread) + beta 1.0 × 8.89%.",
            {"type": "bars", "categories": ["5%", "6%", "7%"], "values": [9.2, 8.5, 7.8], "colors": [1, 9, 2], "unit": "×", "decimals": 1,
             "alt": "Fair P/E of 9.2 at a 5% government yield, 8.5 at 6% and 7.8 at 7%."},
            ["Government yield", "Cost of equity", "Fair P/E"], [["5%", "10.8%", "9.2×"], ["6%", "11.8%", "8.5×"], ["7%", "12.8%", "7.8×"]],
            "Source: the CAPM table in this lesson (Damodaran's local-currency method). Two points on the government yield cut the fair price by about a sixth.")
        cyc = timeline(
            "Rate cycles and NEPSE, 2019–2026",
            "Each step fits the chain from NRB to share prices, but each also had other causes.",
            [("2019–20", "NRB eases; deposit rates fall and liquidity surges."),
             ("2020–21", "Bull market: NEPSE reaches 3,198.60 in August 2021."),
             ("2021–22", "NRB tightens; some banks offer 10%–12% deposits; bill yields climb; NEPSE falls."),
             ("2025–26", "Deposits near 3%; money pours into debentures; turnover up tenfold, prices above face value.")])
        return "ch-17-debentures-bonds.html", [
            ("cv-17-anat", "  <h3>Seniority: Not All Debentures Stand in the Same Place in the Queue</h3>", "before", anat),
            ("cv-17-queue", "depends on the exact terms of the debenture.</p>\n", "after", queue),
            ("cv-17-turn", "Download the Canon's debenture data (CSV)</a>.</p>\n", "after", turn),
            ("cv-17-rates", "still pays a decent return.</p>\n", "after", rates),
            ("cv-17-pv", "= Rs 924.18</p>\n", "after", pv),
            ("cv-17-curve", "Always match the calculation to the actual payment schedule.</p>\n", "after", curve),
            ("cv-17-kumari", "the yield at the price you pay is.</p>\n", "after", kum),
            ("cv-17-dur", "move most when rates change.</p>\n", "after", dur),
            ("cv-17-req", "would look expensive.</p>\n", "after", req),
            ("cv-17-ecl", "the sleepless nights.</p>\n", "after", ecl),
            ("cv-17-erp", "so it has been removed.</p>\n", "after", erp),
            ("cv-17-pe", "bond–equity link in one table.</p>\n", "after", pe),
            ("cv-17-cycles", "treat them as illustrations, not proof.</p>\n", "after", cyc),
        ]

    # ------------------------------------------------------------ Chapter 18
    def ch18():
        ladder = flow(
            "From announcement to something you can buy",
            "Seven stages. Most of Nepal's new instruments were at stage 2 or 3 in November 2026.",
            [("1. Talked about", "Ignore for decisions."),
             ("2. Named as a goal", "Budget, roadmap or policy."),
             ("3. Rules drafted", "Concept paper or draft out for comment."),
             ("4. Systems built", "NEPSE, CDSC, brokers test."),
             ("5. Approved", "Final rules; licences."),
             ("6. Live", "Real trades happen."),
             ("7. Mature", "Steady trading, tight prices.")])
        ap = lanes(
            "How an ETF keeps its price close to its shares",
            "Authorised participants act like a rice trader moving grain between the Terai and Kathmandu.",
            [("ETF price above its shares", chip("watch", "Premium"), ["Buy the underlying shares", "Swap them for new ETF units", "Sell the units on the exchange"], "Extra units push the price down."),
             ("ETF price below its shares", chip("watch", "Discount"), ["Buy ETF units cheaply", "Hand them back for the shares", "Sell the shares"], "Fewer units push the price up.")],
            "If the underlying shares are hard to trade, this breaks down, and the ETF behaves like a closed-end fund (Chapter 16).")
        reit = cards(
            "Worked example: a REIT's yield can change from both sides",
            "Imaginary unit. Yield = yearly payout ÷ unit price. Payouts are not guaranteed.",
            [("Today", "8%", "Rs 80 ÷ Rs 1,000"),
             ("Price falls to Rs 800", "10%", "same payout, cheaper unit"),
             ("Payout cut to Rs 60", "6%", "Rs 60 ÷ Rs 1,000"),
             ("Payout rules abroad", "90%", "of taxable income (US) or distributable cash (India)")])
        marg = cards(
            "Worked example: how far a price can fall before a margin call",
            "Imaginary. Rs 1 lakh of shares: you pay Rs 30,000 (30%), the broker lends Rs 70,000. Your share = (value − loan) ÷ value.",
            [("Start", "30%", "Rs 30,000 ÷ Rs 1,00,000"),
             ("Margin call at 20%", "Value Rs 87,500", "a 12.5% fall: Rs 17,500 ÷ Rs 87,500"),
             ("Forced sale at 15% (one report)", "Value Rs 82,353", "a 17.6% fall"),
             ("The loan stays", "Rs 70,000", "every rupee of loss comes out of your part")])
        bonus = cards(
            "Worked example: a 20% bonus does not make you richer",
            "Imaginary holding. NEPSE adjusts the price: price before ÷ 1.20.",
            [("Before", "100 × Rs 1,000", "= Rs 1,00,000"),
             ("Bonus", "+20 shares", "20% more shares"),
             ("After", "120 × Rs 833.33", "= Rs 1,00,000"),
             ("You gain only if", "profits grow", "on the larger capital")])
        status = decide(
            "Nepal's missing instruments, November 2026",
            "Where each stands on the seven-stage ladder. Check SEBON's notices for later steps.",
            [("<strong>Broker margin trading</strong>", chip("good", "Live, partly"), "In force since 13 Feb 2026; 31 brokers licensed by June; full operation targeted by mid-January 2027."),
             ("<strong>Intraday trading; new benchmark index; alternative investment funds</strong>", chip("watch", "Drafts"), "Concept papers and draft rules out for comment, September–November 2026."),
             ("<strong>Securities lending; covered short selling</strong>", chip("watch", "Proposal"), "Concept paper, July 2026: margin lending first, then lending, then short selling."),
             ("<strong>ETFs; REITs and InvITs</strong>", chip("neutral", "Goal"), "Named in the October 2026 draft fund policy and the November committee's mandate."),
             ("<strong>Commodity futures</strong>", chip("neutral", "Law, no licence"), "Act of 2074; no exchange licensed; roadmap plans gold, silver, tea and coffee."),
             ("<strong>Equity derivatives</strong>", chip("neutral", "Goal"), "Roadmap phase two, 2028–2030; \"gradually\" in the committee's mandate.")])
        when = timeline(
            "A busy year of announcements",
            "The steps of 2026, in order. Almost all are drafts or plans.",
            [("13 Feb 2026", "Broker margin trading directive, 2082 takes effect."),
             ("July 2026", "SEBON's 10-year Capital Market Development Roadmap; concept paper on lending and short selling (about 31 July)."),
             ("18 Aug 2026", "Draft Margin Lending Regulation for comment."),
             ("24 Sep 2026", "Concept paper on intraday trading."),
             ("16 Oct 2026", "Draft Collective Investment Fund Policy (ETFs, REITs); working paper on a free-float benchmark index."),
             ("2 Nov 2026", "Seven-member instruments committee formed."),
             ("5 and 18 Nov 2026", "Draft intraday trading regulation; draft Alternative Investment Fund Regulations."),
             ("2028–2030", "Roadmap's second phase for new products such as derivatives.")])
        return "ch-18-what-doesnt-exist.html", [
            ("cv-18-ladder", "It is not a product you can use.</p>\n", "after", ladder),
            ("cv-18-ap", "  <h3>Nepal's Position</h3>\n  <p>As of November 2026, no ETF", "before", ap),
            ("cv-18-reit", "  <h3>Nepal's Position</h3>\n  <p>As of November 2026, Nepal has no REITs", "before", reit),
            ("cv-18-margin", "combine their own margin with loans from brokers.</p>\n", "after", marg),
            ("cv-18-bonus", "on its larger capital.</p>\n", "after", bonus),
            ("cv-18-status", "  <h3>How Sure Are We?</h3>", "before", status),
            ("cv-18-when", "  <h3>How Sure Are We?</h3>", "before", when),
        ]

    return [ch13, ch14, ch15, ch16, ch17, ch18]
