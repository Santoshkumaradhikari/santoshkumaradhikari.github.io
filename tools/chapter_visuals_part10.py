"""Part X visuals (Chapters 50-53: investor behaviour), used by build-chapter-visuals.py.

Index levels are the ones checked elsewhere in the book; correlations come from data/share_correlation_2015_2026.py.
"""


def build(V):
    cards, flow, figure, timeline = V.cards, V.flow, V.figure, V.timeline

    def H2(n):
        return f'  <h2 id="lesson-{n.replace(".", "-")}-'

    def H3(t):
        return f"  <h3>{t}</h3>"

    def ch50():
        cycles = timeline(
            "NEPSE's booms and busts at a glance",
            "Index levels checked elsewhere in this book. The booms ran on cheap bank money; the busts came when it tightened: in 2008, in 2016–17 (together with a flood of new shares) and in 2021–22 (Chapter 0.3).",
            [("Aug 2008", "Peak of about <strong>1,175</strong> after a bank-share and margin boom."),
             ("2008–2011", "A long slide as credit tightened."),
             ("27 Jul 2016", "Peak of <strong>1,881.45</strong> after post-earthquake liquidity and bank capital raising."),
             ("Mar 2019", "About <strong>1,100</strong>: a 41% fall over two and a half years, as banks issued shares to meet NRB's higher capital rule."),
             ("18 Aug 2021", "All-time high of <strong>3,198.60</strong> on pandemic-era cheap money and record margin loans."),
             ("Sep 2022", "About <strong>1,815</strong>: a 43% fall in thirteen months."),
             ("Jul 2025", "<strong>3,002.07</strong>, just short of the old high."),
             ("Nov 2026", "About <strong>2,650</strong>; the 2021 peak not yet regained.")])
        margin = cards(
            "Three questions before a margin loan",
            "Lesson 50.3: answer each with a number, on paper, before you borrow.",
            [("1. When is the call?", "Price fall", "use Chapter 2's 180-day formula"),
             ("2. Can I pay it?", "Cash", "within the notice period, without forced sales"),
             ("3. What does waiting cost?", "Interest", "two years of interest against the expected return")])
        return "ch-50-why-nepali-investors-lose.html", [
            ("cv-50-cycles", H2("50.3"), "before", cycles),
            ("cv-50-margin", H2("50.4"), "before", margin),
        ]

    def ch51():
        corr = figure(
            "How closely NEPSE shares move together",
            "Average correlation of monthly price changes between two shares, January 2015 to November 2026. 1 = always in step; 0 = unrelated.",
            {"type": "hbars", "categories": ["Two life insurers", "Two hydropower shares", "Two commercial banks", "Two microfinance shares", "Shares from different sectors"],
             "values": [0.78, 0.66, 0.63, 0.63, 0.46], "colors": [2, 2, 2, 2, 1], "unit": "", "decimals": 2,
             "alt": "Life insurers 0.78, hydropower 0.66, banks 0.63, microfinance 0.63; shares from different sectors 0.46."},
            ["Pair", "Average correlation", "Pairs measured"], [["Life insurance", "0.78", "6"], ["Hydropower", "0.66", "120"], ["Commercial banks", "0.63", "171"],
                                                              ["Microfinance", "0.63", "105"], ["Different sectors", "0.46", "1,029"]],
            "Source: share-correlation-results-2015-2026.txt (NEPSE daily data; bonus-adjusted price changes, dividends left out).")
        floor = cards(
            "Spreading out helps, but only so far",
            "Share of one holding's ups and downs that a basket still carries: √(average correlation + (1 − correlation) ÷ number of shares).",
            [("Five bank shares", "≈84%", "√(0.63 + 0.37 ÷ 5)"),
             ("Five shares, different sectors", "≈75%", "√(0.46 + 0.54 ÷ 5)"),
             ("Every share on NEPSE", "≈68%", "√0.46 — the floor"),
             ("Fixed deposits", "outside", "the only part that does not move with NEPSE")])
        return "ch-51-core-behavioural-biases.html", [
            ("cv-51-corr", H3("How much does spreading out really help on NEPSE?"), "after", corr),
            ("cv-51-floor", "that is the only part that does not move with NEPSE.</p>\n", "after", floor),
        ]

    def ch52():
        wait = figure(
            "How long NEPSE took to win back its peaks",
            "Years from each peak until the index passed it again, price only. The 2021 wait is still running.",
            {"type": "hbars", "categories": ["2008 peak (about 1,175)", "2016 peak (1,881)", "2021 peak (3,198.60) — not yet regained"],
             "values": [7.3, 4.4, 5.3], "colors": [2, 1, 2], "unit": " yrs", "decimals": 1,
             "alt": "About 7 years after 2008, about 4.5 years after 2016, and more than 5 years and counting after 2021."},
            ["Peak", "Passed again", "Wait"], [["Aug 2008", "around end-2015", "about 7 years"], ["Jul 2016", "around the turn of 2021", "about 4½ years"],
                                               ["Aug 2021", "not by Dec 2026", "5+ years, still running"]],
            "Source: index levels in Chapters 0.3, 7 and 50; quarter-end readings fix the crossing dates only roughly.")
        buckets = flow(
            "Bucket money by the date you need it",
            "Lesson 52.4, set to NEPSE's recovery times.",
            [("Within 2 years", "Fixed deposits, treasury bills, good debentures; essentially no shares."),
             ("2 to 5 years", "At most about a quarter in shares."),
             ("5 to 7 years", "A balanced mix, perhaps 30–50% in shares."),
             ("7 years or more", "The largest share in equities, as your written policy allows.")])
        return "ch-52-building-investor-temperament.html", [
            ("cv-52-wait", "you do not plant it for next year's fruit.</p>\n", "after", wait),
            ("cv-52-buckets", H2("52.5"), "before", buckets),
        ]

    def ch53():
        breaker = cards(
            "A two-tier personal circuit breaker",
            "Lesson 53.3's worked format. Decide the numbers on a calm day and write them down.",
            [("Per position", "−20%", "from entry: halt, no averaging down, re-run the checklist within 48 hours"),
             ("Whole portfolio", "−10%", "from the monthly high: no new positions for three weeks"),
             ("NEPSE's own limits", "15% / 5% / 8%", "per-share daily limit; index pause; index halt for the day")])
        return "ch-53-behavioural-training-exercises.html", [
            ("cv-53-breaker", H2("53.4"), "before", breaker),
        ]

    return [ch50, ch51, ch52, ch53]
