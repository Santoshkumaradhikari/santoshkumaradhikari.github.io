"""Part II visuals, second half (Chapters 10-12), used by build-chapter-visuals.py.

Every number here is taken from the chapter text; worked examples with imaginary
numbers say so.
"""


def build(V):
    cards, flow, figure, donut, compare, phases, sources = V.cards, V.flow, V.figure, V.donut, V.compare, V.phases, V.sources
    scale, lanes, timeline, decide, chip = V.scale, V.lanes, V.timeline, V.decide, V.chip

    # ------------------------------------------------------------ Chapter 10
    def ch10():
        path = flow(
            "From your order to settled shares",
            "Every NEPSE trade follows the same path.",
            [("You decide", "Through your broker, or yourself on TMS."),
             ("Order book", "Your order joins NEPSE's central book."),
             ("Matching", "Best price first; at the same price, earliest first."),
             ("Trade", "A buy price at or above a sell price makes a match."),
             ("Clearing", "CDSC nets each broker's trades."),
             ("Settlement", "Shares and cash move on T+2.")])
        day = timeline(
            "A NEPSE trading day (Monday to Friday since April 2026)",
            "Nepal Standard Time, UTC+5:45. NEPSE can adjust times by notice.",
            [("10:30–10:45", "<strong>Pre-open.</strong> Enter, change or cancel orders within ±5% of the previous close. No trades."),
             ("After 10:45", "<strong>Opening auction.</strong> Pre-open orders match at one price: the one at which the most shares can trade."),
             ("11:00–15:00", "<strong>Continuous trading.</strong> Orders match one by one, best price then earliest time."),
             ("After 15:00", "<strong>After Market Orders.</strong> Queue tomorrow's order within 15% of the previous close; it lasts one day.")])
        spread = cards(
            "Worked example: comparing spreads on shares of different prices",
            "Relative spread = (best ask − best bid) ÷ the midpoint between them.",
            [("Bid Rs 490, ask Rs 500", "2.0%", "10 ÷ 495"),
             ("Bid Rs 990, ask Rs 1,000", "1.0%", "10 ÷ 995: the same Rs 10 gap, half the cost"),
             ("Buy at the ask, sell at the bid", "−2.0%", "lost at once on the first share, before any price move")])
        book = cards(
            "Worked example: a market order in a thin order book",
            "Imaginary sellers waiting in the book. You want 1,000 shares \"at market\"; the best ask shows Rs 500.",
            [("200 shares at Rs 500", "Rs 1,00,000", "the best ask"),
             ("100 shares at Rs 505", "Rs 50,500", "next level up"),
             ("700 shares at Rs 520", "Rs 3,64,000", "the rest of the book"),
             ("Average price paid", "Rs 514.50", "2.9% above the Rs 500 you saw"),
             ("With a Rs 500 limit order", "200 shares", "filled at your price; the rest waits")])
        orders = compare(
            "Market order or limit order",
            "Almost all NEPSE orders are limit orders, and for good reason.",
            [("Market order", [("You fix", "Quantity only"), ("You get", "Speed, if anyone is selling"), ("The risk", "Fills far from the last price in thin shares"), ("Use it", "Rarely, in deep bank shares")], ""),
             ("Limit order", [("You fix", "Quantity and your worst price"), ("You get", "Price certainty"), ("The risk", "It may not fill"), ("Use it", "Almost always")], "")])
        limits = cards(
            "NEPSE's price limits at a glance",
            "In force since 20 April 2026 (7 Baisakh 2083).",
            [("One share, one day", "±15%", "from the previous close (was ±10%)"),
             ("Pre-open orders", "±5%", "from the previous close (was ±2%)"),
             ("After Market Orders", "±15%", "of the previous close"),
             ("Whole market: 5%", "15-minute halt", "if the index moves 5% in the first two hours"),
             ("Whole market: 8%", "Day halt", "trading stops for the rest of the session")])
        ipo = figure(
            "Reliance Spinning Mills: an opening-rule surprise, February 2026",
            "Rs per share. The opening range was capped at three times face value, far below what IPO investors had paid; it took 12 rising days to close the gap.",
            {"type": "hbars", "categories": ["Large investors' bid price", "Public IPO price", "First opening price", "After 12 days at +10%"], "values": [912, 820.8, 300, 941.5],
             "colors": [9, 1, 2, 3], "unit": "", "decimals": 1,
             "alt": "Large investors paid Rs 912, the public Rs 820.80; the share opened near Rs 300 and after twelve 10% rises reached about Rs 941."},
            ["Price", "Rs", "How it is worked out"],
            [["Large investors (book-built)", "912.00", "bids"], ["Public", "820.80", "912 × 0.90"], ["Opening price", "about 300", "3 × Rs 100 face value"], ["After 12 rises of 10%", "about 941", "300 × 1.10¹²; the 10% band applied before April 2026"]],
            "Source: the figures in this lesson; the last bar is arithmetic, not a quoted price.")
        t2 = timeline(
            "T+2, day by day",
            "T is the trade day; only business days count.",
            [("T (Monday)", "Trade done. Seller: approve EDIS in MeroShare the same day."),
             ("T+1 (Tuesday)", "Buyer pays the broker by its deadline; seller's EDIS must be in before the broker's cut-off."),
             ("T+2 (Wednesday)", "CDSC moves shares to the buyer and money to the seller."),
             ("T+3 (Thursday)", "Money still missing? Ask your broker: SEBON expects payment within T+2.")])
        close = cards(
            "Worked example: what a missed EDIS costs",
            "Imaginary sale. If the shares are not delivered by T+2, the sale becomes a close-out.",
            [("You sell", "Rs 1,00,000", "of shares, but forget EDIS"),
             ("You pay", "Rs 20,000", "20% of the trade value"),
             ("Buyer receives", "Rs 15,000", "three-quarters"),
             ("Government", "Rs 5,000", "a quarter, as windfall-gains tax"),
             ("FY 2082/83", "20,280 cases", "about Rs 99 million paid by sellers")])
        short = flow(
            "How short selling works (not allowed on NEPSE)",
            "The rice-sack version from this lesson.",
            [("Borrow", "A neighbour lends you a sack of rice."),
             ("Sell", "You sell it today for Rs 3,000."),
             ("Buy back", "Later you buy another sack for Rs 2,500."),
             ("Return", "You give the neighbour his sack and keep Rs 500, minus the borrowing fee.")],
            "If the price rises instead, your loss has no ceiling. NEPSE has no share lending, so every sell order must match shares already in the seller's demat account.")
        bonus = cards(
            "Worked example: a 20% bonus issue, with its tax",
            "100 shares at Rs 1,000. Tax is 5% of the bonus shares' face value, paid from a small cash dividend that is itself taxed.",
            [("Shares after", "120", "20 new for every 100"),
             ("Price after", "~Rs 833", "Rs 1,000 ÷ 1.2"),
             ("Value after", "Rs 1,00,000", "unchanged"),
             ("Cash dividend needed", "1.05%", "20 × 5 ÷ 95 of paid-up capital, all of it to the tax office")])
        rights = cards(
            "Worked example: the 1:4 rights issue in this lesson",
            "You hold 100 shares; one new share at Rs 100 for every four held. Assume an imaginary market price of Rs 200. Price after (in theory) = (4 × 200 + 1 × 100) ÷ 5.",
            [("Your right", "25 shares", "at Rs 100 each = Rs 2,500"),
             ("Price after", "Rs 180", "(800 + 100) ÷ 5"),
             ("Subscribe", "Rs 22,500", "125 × Rs 180 = Rs 20,000 + the Rs 2,500 paid in"),
             ("Let it lapse", "Rs 18,000", "100 × Rs 180: Rs 2,000 lost, and rights cannot be sold")])
        div = timeline(
            "From profit to cash dividend",
            "The order of events; dates come in NEPSE and company notices.",
            [("Board meeting", "Directors propose a dividend (and any bonus)."),
             ("AGM", "Shareholders approve it."),
             ("Book closure / record date", "Be on the register by then: buy early enough for your trade to settle (T+2)."),
             ("Payment", "Cash, after 5% tax, to the bank account linked to your BOID; bonus shares later to MeroShare.")])
        return "ch-10-trading-mechanics.html", [
            ("cv-10-path", "creating an auditable trail of all market activity.</p>\n", "after", path),
            ("cv-10-day", "Before that, NEPSE traded Sunday through Thursday.</p>\n", "after", day),
            ("cv-10-orders", "you do not wish to trade outside your comfort zone.</p>\n", "after", orders),
            ("cv-10-spread", "Understanding the spread is the first lesson in trading cost awareness.</p>\n", "after", spread),
            ("cv-10-book", "</a> looks at this liquidity problem in depth.</p>\n", "after", book),
            ("cv-10-ipo", "so always check NEPSE's latest notice.</p>\n", "after", ipo),
            ("cv-10-limits", "gets out of control.</p>\n", "after", limits),
            ("cv-10-close", "you owe the buyer for the trouble.</p>\n", "after", close),
            ("cv-10-t2", "removing a common cause of failed deliveries.</p>\n", "after", t2),
            ("cv-10-short", "because there is no limit to how high a price can go.</p>\n", "after", short),
            ("cv-10-div", "typically to your bank account linked through your BOID.</p>\n", "after", div),
            ("cv-10-bonus", "and it goes to the tax office, not your bank account.</p>\n", "after", bonus),
            ("cv-10-rights", "regardless of the current market price.</p>\n", "after", rights),
        ]

    # ------------------------------------------------------------ Chapter 11
    def ch11():
        risks = lanes(
            "Three kinds of liquidity risk",
            "Each ends in the same place: unable to sell at a fair price, or in fair time.",
            [("Market-wide", chip("watch", "Whole market"), ["Politics, panic, quiet seasons", "Turnover collapses", "Everything is hard to sell"], "Late 2022: quietest days only Rs 400–500 million for the whole market."),
             ("Stock-specific", chip("watch", "Your share"), ["A thin counter", "Few trades", "Easy in, hard out"], "FY 2025/26: the median security traded about Rs 10 million a day; 56 traded under Rs 1 million."),
             ("Position-size", chip("watch", "Your holding"), ["Holding large against daily turnover", "Selling moves the price", "Slow, costly exit"], "Rs 2 million a day is liquid for Rs 2 lakh, illiquid for Rs 1 crore.")])
        years = figure(
            "NEPSE's yearly turnover",
            "Rs billion (arba) traded in a fiscal year.",
            {"type": "bars", "categories": ["FY 2020/21", "FY 2024/25", "FY 2025/26"], "values": [1454, 2124, 1597], "colors": [9, 1, 1], "unit": "", "decimals": 0,
             "alt": "Rs 1,454 billion in FY 2020/21, Rs 2,124 billion in FY 2024/25 and Rs 1,597 billion in FY 2025/26."},
            ["Fiscal year", "Turnover (Rs billion)"], [["2077/78 (2020/21)", "1,454"], ["2081/82 (2024/25)", "2,124"], ["2082/83 (2025/26)", "1,597"]],
            "Source: NEPSE yearly totals as given in this lesson.")
        daily = figure(
            "A day's trading, from the record to the quietest",
            "Rs billion (arba) traded in one day.",
            {"type": "hbars", "categories": ["Record day, 15 Aug 2024", "Average day, FY 2025/26", "Average day, FY 2026/27 to mid-Nov", "Quietest days, late 2022"], "values": [29.95, 7.0, 4.6, 0.45],
             "colors": [9, 1, 1, 2], "unit": "", "decimals": 2,
             "alt": "Record Rs 29.95 billion; average Rs 7 billion in FY 2025/26; Rs 4.6 billion so far in FY 2026/27; quietest days in late 2022 about Rs 0.4–0.5 billion."},
            ["Day", "Rs billion"], [["Record, 15 August 2024", "29.95"], ["Average, FY 2025/26", "about 7"], ["Average, FY 2026/27 to mid-November", "about 4.6"], ["Quietest days, September–October 2022", "about 0.4–0.5"]],
            "Source: the Canon's calculation from public daily data, checked against NEPSE totals (Lesson 11.2).")
        share = cards(
            "Rs 7 billion a day, shared out",
            "About 350 shares, funds and debentures traded in FY 2025/26 (2082/83).",
            [("Average per security", "Rs 20 million", "Rs 7,000 million ÷ 350, pulled up by the busiest names"),
             ("Median security", "Rs 10 million", "the typical one: half the average"),
             ("Very thin", "56", "securities under Rs 1 million a day"),
             ("Not even daily", "34", "traded on fewer than half of all days")])
        amihud = cards(
            "Worked example: the Amihud measure",
            "Imaginary shares, each trading Rs 50 lakh a day. Amihud = average of (size of the day's price change ÷ rupees traded).",
            [("Share A", "5% move", "on Rs 50 lakh: 10% per Rs 1 crore traded"),
             ("Share B", "0.5% move", "on Rs 50 lakh: 1% per Rs 1 crore traded"),
             ("Result", "A is 10× thinner", "same turnover, ten times the price impact")])
        flt = donut(
            "How much of NEPSE's value can actually trade",
            "Mid-July 2026, Rs trillion. Promoter, government and locked-in shares cannot be bought on the market.",
            [("Floated (tradable)", 1.50, 1), ("Not floated", 2.96, 9)], "~34%", "tradable",
            ["Measure", "Rs trillion (kharba)"], [["Total market value", "4.46 (44.6 kharba)"], ["Floated market value", "1.50 (15 kharba)"], ["Not floated", "2.96 (worked out)"]],
            "Source: NEPSE figures as given in this lesson.", unit=" tn", decimals=2)
        sect = figure(
            "Daily trading in some named shares, FY 2025/26 (2082/83)",
            "Rs million a day. Banks trade every day in size; the typical security trades far less.",
            {"type": "hbars", "categories": ["Global IME Bank", "NABIL Bank", "Chhimek / Sana Kisan (each)", "Median security", "Thin securities (56)"], "values": [40, 32, 25, 10, 1],
             "colors": [1, 1, 1, 9, 2], "unit": "", "decimals": 0,
             "alt": "Global IME about Rs 40 million a day, NABIL about Rs 32 million, the two big microfinance names Rs 20–30 million each, the median security Rs 10 million, and 56 securities under Rs 1 million."},
            ["Share or group", "Rs million a day"], [["Global IME Bank", "about 40"], ["NABIL Bank", "about 32"], ["Chhimek, Sana Kisan (each)", "about 20–30"], ["Median security", "about 10"], ["56 thinnest securities", "under 1"]],
            "Source: the Canon's calculation (Lesson 11.2). Hydropower is the busiest sector in total, but varies hugely by company.")
        exit_ = figure(
            "How long Rs 3 crore takes to sell",
            "Trading sessions, selling 10% of the share's average daily turnover each session.",
            {"type": "hbars", "categories": ["Bank at Rs 32 million a day", "Same bank, turnover down a third", "Hydropower at Rs 2 million a day"], "values": [9.4, 14.1, 150], "colors": [1, 2, 2], "unit": " sessions", "decimals": 0,
             "alt": "About 9 sessions for the bank in normal times, about 14 when turnover falls by a third, and 150 sessions for the small hydropower share."},
            ["Case", "Calculation", "Sessions"], [["Bank, normal", "30 ÷ (10% × 32)", "about 9–10"], ["Bank, quiet", "30 ÷ (10% × 21.3)", "about 14–15"], ["Small hydropower", "30 ÷ (10% × 2)", "150 (seven to eight months)"]],
            "Source: the examples in this lesson.")
        size = scale(
            "Days to exit, and what they mean",
            "Days to exit = your position ÷ (10% of median daily turnover); plan for up to double.",
            0, 50,
            [(5, "New buy limit: <b>5</b>", True, "up"), (10, "Liquid up to <b>10</b>", False, "down"), (30, "Manageable to <b>30</b>", False, "up"), (40, "Illiquid past <b>30–40</b>", False, "down")],
            ("← Easy to adjust", "Long-term holder →"),
            "Chapter 56 caps a new position at 5 sessions — half of one day's average turnover. The bands describe what you already hold.")
        asym = compare(
            "Why getting in is easier than getting out",
            "Entry and exit happen in opposite moods.",
            [("Buying", [("Usually when", "The share or sector is in favour"), ("Order book", "Sellers available"), ("Volume", "Above average"), ("Cost", "Modest, if you are patient")], ""),
             ("Selling", [("Usually when", "News or mood has turned"), ("Order book", "Sellers pile up, buyers vanish"), ("Volume", "Can fall as sellers multiply"), ("Cost", "Wide spreads, lower prices, lost time")], "Plan the exit before you buy.")])
        cal = timeline(
            "NEPSE's liquidity calendar",
            "Seasons matter, but money conditions matter more.",
            [("Shrawan (from mid-July)", "New fiscal year and NRB's monetary policy; can go either way."),
             ("Bhadra to Chaitra", "Dividend season: results, AGMs, bonus and cash dividends; trading tends to rise."),
             ("Mid-October to December", "Dashain, Tihar and Chhath: often a lull."),
             ("Any time", "Big IPOs and rights issues block investors' cash and can dampen trading."),
             ("Asar (to mid-July)", "Banks close their books; sometimes quiet, not always (July 2025 rallied).")])
        social = flow(
            "The social-media liquidity cycle",
            "A volume spike from excitement is not lasting liquidity.",
            [("Rising prices", "Stories of quick gains spread."),
             ("New money", "First-time investors pile in; volume and prices rise."),
             ("Peak excitement", "Best moment for long-term holders to sell into the demand."),
             ("Turn", "Panic posts, exits; volume and prices fall together.")])
        return "ch-11-liquidity-problem.html", [
            ("cv-11-risks", "Same share, same market — two completely different experiences.</p>\n", "after", risks),
            ("cv-11-years", "— the all-time high.</p>\n", "after", years),
            ("cv-11-daily", "because that decides whether your position can be managed.</p>\n", "after", daily),
            ("cv-11-share", "most stalls sell only a little each day.</p>\n", "after", share),
            ("cv-11-amihud", "not instead of it.</p>\n", "after", amihud),
            ("cv-11-float", "roughly one-third.</p>\n", "after", flt),
            ("cv-11-sect", "or an extended period of patient, gradual selling.</p>\n", "after", sect),
            ("cv-11-exit", "while hoping conditions improve.</p>\n", "after", exit_),
            ("cv-11-size", "the share is too illiquid, or both.</p>\n", "after", size),
            ("cv-11-asym", "it will be easy to get out.</p>\n", "after", asym),
            ("cv-11-cal", "rights issues, discussed below.</p>\n", "after", cal),
            ("cv-11-social", "for now, the filter has to be your own.</p>\n", "after", social),
        ]

    # ------------------------------------------------------------ Chapter 12
    def ch12():
        costs = cards(
            "The three hidden costs of a trade",
            "The commission is the one you see; these are usually bigger.",
            [("1. Spread", "2–5%", "in thin shares: lost at once if you buy at the ask and sell at the bid"),
             ("2. Market impact", "Your own order", "pushes the price against you before it fills"),
             ("3. Adverse selection", "Their knowledge", "the seller may know something you do not")])
        conc = cards(
            "More brokers, but concentrated",
            "Even with more than 90 brokers, a few handle much of the trading, and many share the same plumbing.",
            [("Top ten brokers", "~44%", "of turnover on one ordinary day, October 2025"),
             ("One data centre", "72 of 92", "brokers' servers; its failure halted trading for a day (September 2026)"),
             ("Charge sheets", "86", "defendants named in the largest case, June 2026 (they deny the charges)")])
        queue = cards(
            "Worked example: price-time priority",
            "Two buyers at the same price, one seller. Imaginary times.",
            [("Buyer A", "Rs 400 at 10:59:58", "reaches the engine first: filled"),
             ("Buyer B", "Rs 400 at 11:00:03", "same price, later: waits"),
             ("The catch", "Arrival time", "is when the order reaches the engine, not when you pressed the button")])
        spoof = timeline(
            "How spoofing works",
            "Every step can be done by hand in a thin order book.",
            [("Step 1", "A big sell order appears at Rs 450, visible on the market-depth screen."),
             ("Step 2", "Buyers see \"heavy resistance\" and hold back."),
             ("Step 3", "Meanwhile the operator quietly buys lower down."),
             ("Step 4", "The big order vanishes; buyers rush in."),
             ("Step 5", "The operator sells to them.")],
            "Never read a large standing order as proof of real supply or demand.")
        wash = compare(
            "Real volume or wash-traded volume?",
            "Clues, not proof. Always ask first: what is the news?",
            [("Usually real", [("Trades", "Many, of varied sizes"), ("Timing", "Spread through the day"), ("Price path", "Ups and downs"), ("News", "A clear reason: results, dividend, approval")], ""),
             ("Warning signs", [("Trades", "Suspiciously uniform sizes"), ("Timing", "Bunched at set times"), ("Price path", "Unnaturally smooth rise"), ("News", "None you can find")], "Unexplained volume means higher risk, not proven manipulation.")])
        ramp = phases(
            "The four phases of a price ramp",
            "Each phase sets a trap for buyers who arrive late.",
            [("1. Quiet accumulation", [("Operators", "Buy small lots over weeks"), ("Price", "Flat or drifting down"), ("You see", "A boring share")]),
             ("2. Ignition", [("Operators", "Wash trades, planted stories"), ("Price", "+3%, +5%, then upper circuit"), ("You see", "A volume spike and a story")]),
             ("3. Controlled rally", [("Operators", "Keep buying, quietly start selling"), ("Price", "Several upper circuits"), ("You see", "\"Irresistible demand\"")]),
             ("4. Distribution", [("Operators", "Sell the rest into a final surge"), ("Price", "Peaks, then support is pulled"), ("You see", "Losses with no buyers")])],
            "Not every multi-day rally is a ramp: a rule, real news or a genuine re-rating can look the same. The test is always: what has changed in the business?")
        runs = figure(
            "How upper circuits compound",
            "Cumulative rise after consecutive upper-circuit days at the 15% band (since April 2026).",
            {"type": "bars", "categories": ["Day 1", "Day 2", "Day 3", "Day 4", "Day 5"], "values": [15.0, 32.3, 52.1, 74.9, 101.1], "colors": [1, 1, 2, 2, 2], "unit": "%", "decimals": 1,
             "alt": "Rises of 15%, 32.3%, 52.1%, 74.9% and 101.1% after one to five upper circuits."},
            ["Days at the upper circuit", "Cumulative rise"], [["1", "15.0% (1.15)"], ["2", "32.3% (1.15²)"], ["3", "52.1% (1.15³)"], ["4", "74.9% (1.15⁴)"], ["5", "101.1% (1.15⁵)"]],
            "Source: arithmetic on the 15% band. Orange marks the days the Canon's study says latecomers usually buy.")
        study = cards(
            "What happened after three upper circuits in a row",
            "145 cases in 86 companies, 2015 to November 2026 (the Canon's calculation from public daily data).",
            [("Ended on day three", "101 of 145", "seven in ten runs stopped the day latecomers buy"),
             ("One month later", "−4.5%", "median; about 5 points behind the typical share; 62% down"),
             ("Six months later", "30%", "of cases more than 20% below the day-three price"),
             ("Verdict", "Coin toss", "with a heavy downside, not an edge")])
        ladder = flow(
            "Who knows what, and how early",
            "Information flows down; each tier trades before the next one hears.",
            [("Promoters and management", "Know results, dividends and approvals weeks ahead."),
             ("Connected brokers", "Informal signals and unusual activity."),
             ("Institutions", "Research staff; read and act on disclosures fast."),
             ("Retail investors", "Last, after every tier above has acted.")],
            "December 2024: the day after NRB declared Karnali Development Bank problematic, its shares hit the upper circuit on about Rs 201 million of trading; SEBON opened an insider-trading inquiry.")
        traps = compare(
            "The two circuit traps",
            "Mirror images: one sells to eager buyers, the other buys from frightened sellers.",
            [("Upper-circuit trap", [("Operator", "Lifts the price to the limit, holds back supply"), ("You see", "A locked circuit, a growing buy queue"), ("Then", "Operator sells into the queue at the peak")], ""),
             ("Lower-circuit trap", [("Operator", "Sells hard to the lower limit"), ("You see", "Freefall; you cannot sell"), ("Then", "Operator buys your panic orders cheaply")], "A lower circuit can also be real bad news: check the business first.")])
        return "ch-12-microstructure-failures.html", [
            ("cv-12-costs", "You pay not just for the share but for your own ignorance.</p>\n", "after", costs),
            ("cv-12-conc", "that ordinary clients do not see.</p>\n", "after", conc),
            ("cv-12-queue", "The later buyer waits.</p>\n", "after", queue),
            ("cv-12-spoof", "The operator sells into their demand.</p>\n", "after", spoof),
            ("cv-12-wash", "the natural ups and downs that real two-sided interest creates.</p>\n", "after", wash),
            ("cv-12-ramp", "each phase of the ramp creates both risks and traps for uninformed buyers.</p>\n", "after", ramp),
            ("cv-12-runs", "(1.15 × 1.15 × 1.15).</p>\n", "after", runs),
            ("cv-12-study", '<h2 id="lesson-12-8-', "before", study),
            ("cv-12-ladder", "after it has already been acted on by every tier above them.</p>\n", "after", ladder),
            ("cv-12-traps", "at the expense of retail investors who sold in panic.</p>\n", "after", traps),
        ]

    return [ch10, ch11, ch12]
