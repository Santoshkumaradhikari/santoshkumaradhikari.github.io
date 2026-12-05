"""Part VII visuals, second half (Chapters 39-41: ratios), used by build-chapter-visuals.py.

Every number here is taken from the chapter text or the Canon's published data; worked examples with
imaginary numbers say so.
"""


def build(V):
    cards, flow, figure = V.cards, V.flow, V.figure

    def H2(n):
        return f'  <h2 id="lesson-{n.replace(".", "-")}-'

    def H3(t):
        return f"  <h3>{t}</h3>"

    # ------------------------------------------------------------ Chapter 39
    def ch39():
        sect = [("Life insurance", 63.80), ("Microfinance", 47.13), ("Finance companies", 42.13), ("General insurance", 40.24),
                ("Hotels and tourism", 38.05), ("Development banks", 36.19), ("Hydropower", 18.37), ("Commercial banks", 13.06),
                ("Manufacturing", 11.79)]
        sectors = figure(
            "Average P/E by sector",
            "Illustrative sector averages from the table above. The order matters more than the exact level, which drifts.",
            {"type": "hbars", "categories": [s for s, _ in sect], "values": [v for _, v in sect],
             "colors": [2, 2, 2, 2, 2, 2, 1, 1, 1], "unit": "×", "decimals": 1,
             "alt": "Life insurance about 64, microfinance 47, finance companies 42, general insurance 40, hotels 38, development banks 36, hydropower 18, commercial banks 13, manufacturing 12."},
            ["Sector", "Average P/E"], [[s, f"{v:.2f}"] for s, v in sect],
            "Source: the sector table in Lesson 39.2.")
        thirds = figure(
            "Low P/E did not protect at the 2021 peak",
            "24 commercial banks split into thirds by one-year P/E on 19 August 2021; median price change to the end of 2022.",
            {"type": "hbars", "categories": ["Lowest P/E third", "Middle third", "Highest P/E third"], "values": [-38.9, -44.0, -23.6],
             "colors": [2, 9, 1], "unit": "%", "decimals": 0,
             "alt": "The cheapest-looking third fell 39%, the middle third 44% and the highest-P/E third 24%."},
            ["Group (8 banks each)", "Median change, 19 Aug 2021 to end-2022"], [["Lowest one-year P/E", "−39%"], ["Middle", "−44%"], ["Highest one-year P/E", "−24%"]],
            "Source: bank-score-test-2021.csv (Chapter 80, Lesson 80.7). A small sample: read it as a warning, not a law.")
        peers = figure(
            "NEPSE against its neighbours on P/E",
            "Market P/E, early 2026. Capital controls and few alternatives keep Nepali prices high, so compare NEPSE mainly with its own history.",
            {"type": "hbars", "categories": ["NEPSE (Nepal)", "Nifty 50 (India)", "MSCI Emerging Markets", "Vietnam", "MSCI Frontier Markets",
                                             "Sri Lanka (CSE)", "Bangladesh (DSE)", "Pakistan (KSE-100)", "Kenya (NSE)"],
             "values": [38, 20, 18.8, 16, 13.3, 11, 10.1, 8.7, 7.3], "colors": [2, 9, 9, 9, 9, 9, 9, 9, 9], "unit": "×", "decimals": 1,
             "alt": "NEPSE about 38 times earnings, India about 20, emerging markets 18.8, Vietnam about 16, frontier markets 13.3, Sri Lanka about 11, Bangladesh 10.1, Pakistan 8.7, Kenya 7.3."},
            ["Market", "P/E (×)"], [["NEPSE", "≈38"], ["Nifty 50", "≈20"], ["MSCI EM", "18.8"], ["Vietnam", "15–16.8"], ["MSCI Frontier", "13.3"],
                                    ["Sri Lanka", "10.6–11.3"], ["Bangladesh", "10.1"], ["Pakistan", "8.7"], ["Kenya", "7.3"]],
            "Source: the peer table in Lesson 39.6; ranges shown at about their middle.")
        return "ch-39-valuation-ratios.html", [
            ("cv-39-sectors", H2("39.3"), "before", sectors),
            ("cv-39-thirds", "or do not use P/E at all.</p>\n", "after", thirds),
            ("cv-39-peers", H3("Why NEPSE stays so expensive"), "before", peers),
        ]

    # ------------------------------------------------------------ Chapter 40
    def ch40():
        dupont = cards(
            "DuPont: one bank's ROE taken apart",
            "Illustrative Bank Ltd from the table above (Rs crore). ROE = margin × asset turnover × equity multiplier.",
            [("Net profit margin", "25.3%", "240 ÷ 950"),
             ("Asset turnover", "5.1%", "950 ÷ 18,500"),
             ("Equity multiplier", "10.0×", "18,500 ÷ 1,850"),
             ("ROE", "12.9%", "25.3% × 5.1% × 10.0"),
             ("ROA check", "1.3%", "240 ÷ 18,500")],
            '<p class="cv-flow-note">Most of a Nepali bank\'s ROE comes from leverage: the same 1.3% ROA becomes 12.9% on ten times equity.</p>')
        hydro = flow(
            "A hydropower company's ROE through its life",
            "Typical ranges from the table in Lesson 40.3.",
            [("Before COD", "About 0–2%, from interest on idle money; says nothing about future profit."),
             ("Years 1–2 after COD", "Often 2–8%, volatile: ramp-up, defects, dry-season shortfalls."),
             ("Mature, year 3 on", "Roughly 8–20% or more, still seasonal quarter by quarter (use TTM, Chapter 32).")])
        return "ch-40-profitability-ratios.html", [
            ("cv-40-dupont", H2("40.3"), "before", dupont),
            ("cv-40-hydro", H3("Leverage again"), "before", hydro),
        ]

    # ------------------------------------------------------------ Chapter 41
    def ch41():
        npl = [("Everest", 0.61), ("Standard Chartered", 1.81), ("Nepal SBI", 2.53), ("Siddhartha", 3.71), ("Nabil", 4.37),
               ("Rastriya Banijya", 4.48), ("Himalayan", 7.68), ("NIMB", 8.41), ("Prabhu", 8.84), ("NIC Asia", 8.85)]
        nplfig = figure(
            "The spread between banks is the real story",
            "NPL ratio, third quarter of FY 2025/26, selected commercial banks.",
            {"type": "hbars", "categories": [b for b, _ in npl], "values": [v for _, v in npl],
             "colors": [1, 1, 1, 9, 9, 9, 2, 2, 2, 2], "unit": "%", "decimals": 2,
             "alt": "From 0.61% at Everest to 8.85% at NIC Asia."},
            ["Bank", "NPL ratio"], [[b, f"{v:.2f}%"] for b, v in npl],
            "Source: the bank table in Lesson 41.1.")
        texas = cards(
            "Worked example: the Texas ratio",
            "The bank in the worked example above, with Rs 1 arba of non-banking assets (land taken from borrowers). Rs arba.",
            [("Bad loans", "8.40", "non-performing loans"),
             ("Non-banking assets", "1.00", "repossessed property"),
             ("Core equity", "24.00", "the owners' cushion"),
             ("Provisions", "5.30", "already set aside"),
             ("Texas ratio", "≈32%", "9.40 ÷ 29.30; above 100% is the danger line")])
        car = [("Standard Chartered", 6.82), ("Prabhu", 2.90), ("NIMB", 2.73), ("NIC Asia", 2.42), ("ADBL", 2.36), ("Nepal Bank", 2.06),
               ("Global IME", 1.97), ("NMB", 1.03), ("Nabil", 0.94), ("Rastriya Banijya", 0.84), ("Siddhartha", 0.77), ("Himalayan", 0.16)]
        carfig = figure(
            "How far each bank sits above the 11% capital minimum",
            "Total CAR minus 11%, percentage points, mid-July 2025 (Asar-end 2082). A thin cushion can freeze dividends.",
            {"type": "hbars", "categories": [b for b, _ in car], "values": [v for _, v in car],
             "colors": [1] + [9] * 6 + [2] * 5, "unit": " pts", "decimals": 2,
             "alt": "Standard Chartered 6.82 points above the minimum; Himalayan only 0.16."},
            ["Bank", "Cushion above 11%"], [[b, f"+{v:.2f}"] for b, v in car],
            "Source: the CAR table in Lesson 41.2.")
        solv = [("Nepal Insurance", 4.32), ("Neco", 4.06), ("Shikhar", 3.67), ("IGI Prudential", 3.42), ("Himalayan Everest", 3.32),
                ("Siddhartha Premier", 3.18), ("Sagarmatha Lumbini", 2.54), ("United Ajod", 2.19), ("Prabhu", 1.94), ("NLG", 1.73), ("Oriental", 1.60)]
        solvfig = figure(
            "Non-life insurers' solvency ratios",
            "Available capital ÷ required capital, earlier period from the table above. The target is 1.30; all shown are above it.",
            {"type": "hbars", "categories": [b for b, _ in solv], "values": [v for _, v in solv],
             "colors": [1] * 6 + [9] * 5, "unit": "×", "decimals": 2,
             "alt": "From 4.32 at Nepal Insurance to 1.60 at Oriental, all above the 1.30 target."},
            ["Insurer", "Solvency ratio"], [[b, f"{v:.2f}"] for b, v in solv],
            "Source: the solvency table in Lesson 41.3. Compare non-life with non-life only.")
        return "ch-41-asset-quality-ratios.html", [
            ("cv-41-npl", H3("Provision coverage: the second half of the story"), "before", nplfig),
            ("cv-41-texas", H3("Watchlist loans: the early warning"), "before", texas),
            ("cv-41-car", H3("CAR as a valuation screen"), "before", carfig),
            ("cv-41-solv", H2("41.4"), "before", solvfig),
        ]

    return [ch39, ch40, ch41]
