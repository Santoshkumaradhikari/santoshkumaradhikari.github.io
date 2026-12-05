"""Part II visuals (Chapters 7-12), used by build-chapter-visuals.py.

Every number here is taken from the chapter text or from investors-canon/data/;
each figure names its source.
"""
import csv


def build(V):
    cards, flow, figure, donut, compare, phases, sources = V.cards, V.flow, V.figure, V.donut, V.compare, V.phases, V.sources
    scale, lanes, timeline, decide, chip, mlabel = V.scale, V.lanes, V.timeline, V.decide, V.chip, V.mlabel
    data = {r["month"]: r for r in csv.DictReader((V.DATA / "regime-test-data-2015-2026.csv").open())}
    CSVLINK = '<a href="/investors-canon/data/regime-test-data-2015-2026.csv">regime-test-data-2015-2026.csv</a>'

    # ------------------------------------------------------------ Chapter 7
    def ch7():
        three = cards(
            "What a stock exchange does: three jobs",
            "Miss any one of them and the rest of the market stops making sense.",
            [("1. Ownership", "Owner, not lender", "a share is a slice of what the company owns minus what it owes; losses can be total"),
             ("2. Price discovery", "Price, then time", "the best price fills first, the earliest order at that price first; the last trade is the market price"),
             ("3. Capital formation", "IPOs and rights", "companies raise money without a repayment schedule; investors share the risk and the reward")])
        q = sorted(data)
        bands = [{"from": "2015-10", "to": "2016-10", "c": "p1", "label": "Bull", "name": "Bull market"},
                 {"from": "2017-01", "to": "2019-10", "c": "p2", "label": "Fall", "name": "2016–19 fall (new shares, then tighter money)"},
                 {"from": "2020-07", "to": "2021-07", "c": "p1", "label": "Bull", "name": "Pandemic liquidity bull"},
                 {"from": "2021-10", "to": "2022-10", "c": "p2", "label": "Fall", "name": "2021–22 credit squeeze"},
                 {"from": "2023-01", "to": "2026-07", "c": "p4", "label": "Recovery", "name": "Easing and recovery"}]
        hist = figure(
            "NEPSE's bulls and falls, 2015–2026",
            "Quarter-end closes, shaded by phase. Quarter-ends miss the true turning points: 1,881 (27 July 2016), 1,100.58 (3 March 2019), about 1,189 (29 June 2020), 3,198.60 (18 August 2021) and 1,815.14 (25 September 2022). Move a finger or the mouse across the chart to read any quarter.",
            {"type": "lines", "x": q, "bands": bands, "alt": "NEPSE quarter-end index from 2015 to 2026, shaded into two bull markets, two falls and a recovery.",
             "panels": [{"title": "NEPSE index", "unit": "", "decimals": 1, "series": [{"name": "NEPSE", "values": [float(data[m]["nepse"]) for m in q], "c": 1}]}]},
            ["Quarter", "NEPSE"], [[mlabel(m), data[m]["nepse"]] for m in q],
            f"Source: NEPSE quarter-end closes compiled in {CSVLINK}; turning points from this lesson.",
            bands=[("Bull", "p1"), ("Fall", "p2"), ("Recovery", "p4")])
        size = cards(
            "NEPSE's scale, in four comparisons",
            "Approximate figures from the table below. Not a ranking: a reminder that tools built for giant markets need adjusting here.",
            [("NYSE daily turnover", "≈ NEPSE's value", "about $20 billion a day, against NEPSE's whole $23–34 billion"),
             ("BSE listings", "~18×", "about 5,400 companies, against NEPSE's 302"),
             ("NEPSE daily turnover", "$30–60 million", "roughly Rs 4–8 arba a day"),
             ("Institutions' share of trading", "~15–20%", "on NEPSE, against 65–80% in the big markets (rough estimate)")])
        own = donut(
            "Who owns the exchange itself",
            "Shareholders of Nepal Stock Exchange Ltd, 2025. The state side holds about 79%; about 89% counting the Employees Provident Fund.",
            [("Government, RBB and NRB", 79.39, 1), ("Employees Provident Fund", 10.0, 2), ("Banks, institutions, brokers", 10.6, 9)], "79%", "state side",
            ["Shareholder", "Stake"], [["Government of Nepal (Ministry of Finance)", "58.66%"], ["Rastriya Banijya Bank", "11.23%"], ["Employees Provident Fund", "10.00%"], ["Nepal Rastra Bank", "9.50%"], ["Other banks, institutions and brokers", "10.60%"]],
            "Source: the ownership table above (2025). SEBON owns no shares.", decimals=1)
        ff = cards(
            "Worked example: headline value against tradable value",
            "Market cap counts every share. Only the free float can actually be bought.",
            [("Headline market cap", "Rs 50 arba", "all shares × price"),
             ("Free float", "30–40%", "the rest held by government, promoters or locked in"),
             ("Tradable value", "Rs 15–20 arba", "what the market can really buy and sell"),
             ("Result", "Much thinner", "than the headline suggests: harder to enter and exit")])
        sect = figure(
            "Where NEPSE's value sits, mid-March 2026",
            "Share of total market value. Financial companies together were about 52%.",
            {"type": "hbars", "categories": ["Hydro, manufacturing, others", "Commercial banks", "Insurance (life and non-life)", "Microfinance", "Development banks", "Finance companies"],
             "values": [47.8, 24.2, 13.4, 8.1, 4.7, 1.8], "colors": [9, 1, 1, 1, 1, 1], "unit": "%", "decimals": 1,
             "alt": "Commercial banks 24.2%, insurance 13.4%, microfinance 8.1%, development banks 4.7%, finance companies 1.8%, everything else about 48%."},
            ["Sector", "Share of market value"], [["Commercial banks", "24.2%"], ["Development banks", "4.7%"], ["Finance companies", "1.8%"], ["Microfinance", "8.1%"], ["Insurance", "13.4%"], ["Hydropower, investment, manufacturing, hotels, others", "about 48%"]],
            "Source: ShareSansar analysis of NEPSE data for mid-March 2026, as in the table below. Weights change with prices.")
        idx = cards(
            "How the index number is made, and what moves it",
            "Index = today's total market value ÷ base market value × 100 (base 12 February 1994). The base is adjusted for new listings and new shares.",
            [("Commercial banks −5%", "Index −1.2%", "24.2% weight × 5%"),
             ("All financial firms −5%", "Index −2.6%", "52% weight × 5%"),
             ("A new listing", "No jump", "the base is adjusted, so only price changes move the index")])
        float_cmp = compare(
            "Two ways to weight an index",
            "NEPSE's headline index counts every share; world index makers count only what the public can buy. A closely held firm is one mostly owned by the government or promoters.",
            [("Full market cap (NEPSE Index today)", [("Counts", "Every listed share"), ("Closely held firm", "Full weight"), ("Used by", "NEPSE's headline index")], ""),
             ("Free float (MSCI, FTSE, S&P, Nifty 50)", [("Counts", "Only shares the public can trade"), ("Closely held firm", "Smaller weight"), ("In Nepal", "NEPSE's Float Index; SEBON's proposed Benchmark Index")], "")])
        hydro = figure(
            "Hydropower: how much is built against how much is possible",
            "Megawatts. Ranges are shown at their midpoints.",
            {"type": "hbars", "categories": ["Installed by 2025", "Economically feasible", "Gross potential"], "values": [3000, 42500, 77500], "colors": [2, 1, 9], "unit": " MW", "decimals": 0,
             "alt": "Installed capacity a little over 3,000 MW, against about 42,000 to 43,000 MW economically feasible and 72,000 to 83,000 MW gross potential."},
            ["Measure", "Megawatts"], [["Installed capacity (2025)", "over 3,000"], ["Economically feasible", "about 42,000–43,000"], ["Gross potential", "about 72,000–83,000"]],
            "Source: national studies as quoted in this lesson.")
        subs = lanes(
            "What drives each sub-index",
            "The headline index hides these differences; each sub-index is its own barometer.",
            [("Banking", chip("watch", "NRB-driven"), ["Policy rate and corridor", "CD-ratio limit", "Bad loans", "Margins"], "Reacts first to margin rules: +5.7% in two weeks after July 2026."),
             ("Hydropower", chip("neutral", "Weather and NEA"), ["Generation by season", "PPA tariffs", "Grid expansion", "Exports to India"], "Can trade 40–50% away from its cash-flow value."),
             ("Microfinance", chip("bad", "Most volatile"), ["Rural incomes", "NRB rate caps", "Loan restructuring"], "Rate cap now banks' average base rate + 9 points (about 15%)."),
             ("Insurance", chip("neutral", "Regulator-driven"), ["Investment returns", "Claims", "Capital rules, mergers"], "Regulated by the Nepal Insurance Authority."),
             ("Manufacturing", chip("neutral", "Thin trading"), ["Import competition", "Energy costs", "Brand strength"], "Some shares do not trade every day.")])
        bulls = compare(
            "Two bull markets, built the same way",
            "Both were retail-driven and fed by easy money; the second was faster and more digital.",
            [("2014–16", [("Run", "~755 (Mar 2014) → ~1,881 (Jul 2016)"), ("Length", "About 28 months"), ("Fuel", "Low rates, post-quake aid, CDSC demat"), ("What ended it", "Flood of rights and bonus shares, then tighter money")], ""),
             ("2020–21", [("Run", "~1,189 (Jun 2020) → 3,198.60 (Aug 2021)"), ("Length", "About 14 months"), ("Fuel", "Rate cuts, trapped remittances, MeroShare and social media"), ("What ended it", "90% CD ceiling, margin caps, rate rises")], "")])
        lengths = figure(
            "How long NEPSE's big phases have lasted",
            "Months from turning point to turning point. Two of each is a small sample, so treat the range as a guide.",
            {"type": "hbars", "categories": ["Bull 2014–16", "Fall 2016–19", "Bull 2020–21", "Fall 2021–22"], "values": [28, 32, 14, 13], "colors": [3, 2, 3, 2], "unit": " months", "decimals": 0,
             "alt": "Bull 2014–16 about 28 months; fall 2016–19 about 32 months; bull 2020–21 about 14 months; fall 2021–22 about 13 months."},
            ["Phase", "From", "To", "Months"], [["Bull", "March 2014", "July 2016", "about 28"], ["Fall", "July 2016", "March 2019", "about 32"], ["Bull", "June 2020", "August 2021", "about 14"], ["Fall", "August 2021", "September 2022", "about 13"]],
            "Source: turning points given in this chapter.", legend=[("Bull", 3), ("Fall", 2)])
        entry = cards(
            "Worked example: the same bank at two prices",
            "Imaginary bank with a book value of Rs 200 a share. Suppose its price-to-book (P/B) drifts back to 1.8× over time.",
            [("Bought at 1.2× book", "Rs 240", "at a cycle trough"),
             ("Bought at 3.0× book", "Rs 600", "at a cycle peak"),
             ("Later price at 1.8×", "Rs 360", "same bank, same quality"),
             ("Result", "+50% vs −40%", "the entry price decided the outcome")])
        check = decide(
            "The cycle checklist, with readings for late 2026",
            "Four questions answered from this book's data; the rest you check yourself each quarter.",
            [("<strong>Where is NRB in its cycle?</strong>", chip("neutral", "Paused"), "Rates held in July 2026 after two years of cuts; inflation 6.37%."),
             ("<strong>Interbank rate within the corridor?</strong>", chip("good", "At the floor"), "2.75% in mid-October 2026."),
             ("<strong>CD ratio against the 90% ceiling?</strong>", chip("good", "Plenty of room"), "About 73% (commercial banks, mid-July 2026)."),
             ("<strong>Are margin loans growing fast?</strong>", chip("watch", "Yes"), "More than doubled in three years, to about Rs 162.9 arba (Chapter 2).")],
            "Also check: the pipeline of new shares, social-media mood, the banking sub-index's P/E and P/B against five years, IPO oversubscription, and NRB's words about \"asset price inflation\".")
        mcgdp = figure(
            "Market value ÷ GDP, against its own five-year average",
            "1.0 means the ratio equals its average over the previous five fiscal years. Each label gives NEPSE's change over the following year.",
            {"type": "hbars", "categories": ['Mid-2009: next year −36%', 'Mid-2010: next year −24%', 'Mid-2011: next year +7%', 'Mid-2012: next year +33%', 'Mid-2013: next year +100%', 'Mid-2014: next year −7%', 'Mid-2015: next year +79%', 'Mid-2016: next year −8%', 'Mid-2017: next year −23%', 'Mid-2018: next year +4%', 'Mid-2019: next year +8%', 'Mid-2020: next year +112%', 'Mid-2021: next year −30%', 'Mid-2022: next year +4%', 'Mid-2023: next year +7%', 'Mid-2024: next year +25%'], "values": [2.51, 1.09, 0.58, 0.67, 0.88, 1.27, 1.4, 2.36, 1.46, 0.85, 0.8, 0.9, 1.8, 1.05, 1.02, 1.05], "colors": [2, 9, 3, 3, 3, 9, 2, 2, 2, 3, 3, 3, 2, 9, 9, 9], "unit": "×", "decimals": 2,
             "alt": "Readings of 1.4 times or more in 2009, 2015, 2016, 2017 and 2021 were followed by falls in four of five years; readings of 0.9 or less in 2011–2013 and 2018–2020 were all followed by rises."},
            ["Reading", "Ratio ÷ its five-year average", "NEPSE over the next year"], [['Mid-July 2009', '2.51', '−36%'], ['Mid-July 2010', '1.09', '−24%'], ['Mid-July 2011', '0.58', '+7%'], ['Mid-July 2012', '0.67', '+33%'], ['Mid-July 2013', '0.88', '+100%'], ['Mid-July 2014', '1.27', '−7%'], ['Mid-July 2015', '1.40', '+79%'], ['Mid-July 2016', '2.36', '−8%'], ['Mid-July 2017', '1.46', '−23%'], ['Mid-July 2018', '0.85', '+4%'], ['Mid-July 2019', '0.80', '+8%'], ['Mid-July 2020', '0.90', '+112%'], ['Mid-July 2021', '1.80', '−30%'], ['Mid-July 2022', '1.05', '+4%'], ['Mid-July 2023', '1.02', '+7%'], ['Mid-July 2024', '1.05', '+25%']],
            "Source: market-cap-gdp-nepal-2004-2024.csv and market_cap_gdp_test.py in this book's data folder. The 0.9 and 1.4 cut-offs were chosen after seeing these data.",
            legend=[("1.4× or more", 2), ("0.9× or less", 3), ("Between", 9)])
        return "ch-07-nepse-reality.html", [
            ("cv-7-mcgdp", "cash-based rule missed.</p>\n", "after", mcgdp),
            ("cv-7-three", "covery, and the process of capital formation.</p>\n", "after", three),
            ("cv-7-history", "obal risk appetite in the conventional sense.</p>\n", "after", hist),
            ("cv-7-size", "<p>Scale: The Liquidity Chasm", "before", size),
            ("cv-7-own", "oversees the exchange without being an owner.</p>\n", "after", own),
            ("cv-7-float", "e illiquid than the headline figure suggests.</p>\n", "after", ff),
            ("cv-7-sectors", "ven if hydropower and manufacturing are flat.</p>\n", "after", sect),
            ("cv-7-index", "itself move the index; only price changes do.</p>\n", "after", idx),
            ("cv-7-floatcmp", "res; when you judge the market, look at both.</p>\n", "after", float_cmp),
            ("cv-7-hydro", " plants already generating and selling power.</p>\n", "after", hydro),
            ("cv-7-subs", "lding and managing a portfolio intelligently.</p>\n", "after", subs),
            ("cv-7-bulls", "eryone else is sure the rally will never end.</p>\n", "after", bulls),
            ("cv-7-lengths", " banking, which is directly regulated by NRB.</p>\n", "after", lengths),
            ("cv-7-entry", "f the bank's underlying quality is identical.</p>\n", "after", entry),
            ("cv-7-check", "enge that the rest of this book will address.</p>\n", "after", check),
        ]

    # ------------------------------------------------------------ Chapter 8
    def ch8():
        who = sources(
            "Who controls what in Nepal's share market",
            "Several institutions share the job, and their boundaries overlap.",
            [("SEBON", "Registers and supervises brokers, merchant bankers, funds and listed companies; approves IPOs; enforces disclosure.", "Moves NEPSE through: issue approvals, directives, enforcement"),
             ("Nepal Rastra Bank", "Regulates banks — the biggest listed sector and almost the only margin lenders.", "Moves NEPSE through: rates, CRR, CD ceiling, margin rules"),
             ("NEPSE", "Runs the exchange: listing, the trading system, price bands and suspensions.", "Moves NEPSE through: circuit breakers, listings, suspensions"),
             ("CDSC", "Holds shares electronically, nets each day's trades and settles them on T+2; runs MeroShare.", "Moves NEPSE through: settlement speed and reliability"),
             ("Nepal Insurance Authority", "Regulates insurers: capital, products, investment limits.", "Moves NEPSE through: insurance sub-index"),
             ("Nepal Electricity Authority", "The only domestic buyer of private hydropower.", "Moves NEPSE through: PPA rates, grid, exports")])
        nrb = lanes(
            "Four ways NRB moves NEPSE without regulating it",
            "NRB does not supervise the share market, yet it is the strongest force in it.",
            [("1. Credit and liquidity", chip("neutral", "Weeks to months"), ["Policy rate, CRR", "Bank money", "Margin loans and savings", "Buying pressure"], "Liquidity shows up first; credit growth confirms later."),
             ("2. The CD ratio switch", chip("watch", "Sudden"), ["Banks near 90%", "Lending slows at once", "Margin calls", "Selling spreads"], "2021–22: 3,198.60 → 1,815.14."),
             ("3. Shares against deposits", chip("neutral", "Months"), ["FD rates", "Earnings yield comparison", "Savers switch"], "FD rates 10–12% in 2022–23; about 4.1% in Ashwin 2083."),
             ("4. Margin rules", chip("watch", "Fast"), ["Loan-to-value limit", "Borrower caps", "Borrowed buying power"], "The main factor in how much borrowed money the market carries.")])
        ey = cards(
            "Worked example: why FD rates change what shares are worth",
            "Earnings yield = 1 ÷ P/E: the profit you buy with each rupee. Compare it with what a fixed deposit pays.",
            [("Share at 20× earnings", "5% yield", "1 ÷ 20"),
             ("FD in 2022–23", "~11%", "a safe 11% beats an uncertain 5%"),
             ("FD in Ashwin 2083", "~4.1%", "now the share's 5% looks better"),
             ("P/E that matches an 11% FD", "~9×", "1 ÷ 0.11 — why prices fell as rates rose")],
            '<p class="cv-flow-note">Shares also carry risk and can grow, so investors want more than the FD rate; the comparison shows the direction of the pull, not an exact price.</p>')
        fd = figure(
            "Fixed-deposit rates, then and now",
            "What a safe alternative to shares paid.",
            {"type": "hbars", "categories": ["2022–23 (cash squeeze)", "Ashwin 2083 (Sep–Oct 2026)"], "values": [11, 4.1], "colors": [2, 1], "unit": "%", "decimals": 1,
             "alt": "Fixed deposits paid around 11% in 2022–23 and about 4.1% in Ashwin 2083."},
            ["Period", "FD rate"], [["2022–23", "about 10–12% (11% used here)"], ["Ashwin 2083 (individuals, commercial-bank average)", "about 4.1%"]],
            "Source: rates as given in this lesson.")
        cd = scale(
            "The CD ratio as a warning light",
            "Rough rule of thumb from this lesson: below about 80% banks have room; above about 85–87% the market is fragile.",
            60, 95,
            [(73, "Now: <b>~73%</b>", True, "up"), (80, "Room below <b>80%</b>", False, "down"), (86, "Fragile <b>85–87%</b>", False, "up"), (90, "Cap <b>90%</b>", False, "down")],
            ("← Room to lend", "No room →"),
            "Room is not appetite: at 73% loans still grew only about 8% a year.",
            "Source: NRB banking statistics, mid-July 2026; thresholds are this book's rough estimates.")
        margin = timeline(
            "Margin-loan limits since 2021",
            "Almost every change after 2022 gave the market more borrowing room.",
            [("FY 2021/22", "<strong>\"4/12\" caps.</strong> Rs 4 crore per bank, Rs 12 crore across all banks."),
             ("July 2022", "Per-bank cap dropped; the Rs 12 crore combined cap stays."),
             ("Then, step by step", "Combined cap raised to Rs 15 crore, then Rs 25 crore (July 2025)."),
             ("October 2025", "<strong>Combined cap removed.</strong> Only each bank's 40%-of-core-capital limit binds."),
             ("July 2026", "<strong>Up to 80% loan-to-value</strong> for shares that score well in a bank's published product paper; 70% for others.")])
        life = timeline(
            "From your order to your shares: one trade's journey",
            "T is the trade day; only business days count.",
            [("Day T, 11 am – 3 pm", "Your broker's TMS sends the order; NEPSE's system matches it by price, then time."),
             ("Day T, after the close", "NEPSE sends the day's trade file to CDSC."),
             ("Clearing", "CDSC nets each broker's buys and sells into one amount of shares and one amount of cash."),
             ("Day T+2", "Settlement: the buyer's demat is credited, the seller's debited, and cash moves through the settlement banks.")])
        net = cards(
            "Worked example: netting",
            "Like friends settling a trekking bill: each pays or receives only the difference.",
            [("Broker A's clients bought", "10,000", "NABIL shares in one day"),
             ("Broker A's clients sold", "6,000", "NABIL shares the same day"),
             ("Net to receive", "4,000", "one transfer instead of two")])
        funnel = figure(
            "Eight million demat accounts, far fewer traders",
            "Millions of accounts, September 2026. Many demat accounts exist only to apply for IPOs.",
            {"type": "hbars", "categories": ["Demat accounts", "Active on MeroShare", "Trading accounts with brokers"], "values": [8.1, 5.1, 3.6], "c": 1, "unit": " million", "decimals": 1,
             "alt": "About 8.1 million demat accounts, 5.1 million active on MeroShare and 3.6 million trading accounts."},
            ["Measure", "Millions"], [["Demat accounts", "about 8.1"], ["Active on MeroShare", "about 5.1"], ["Trading accounts", "about 3.6"]],
            "Source: CDSC figures as given in this lesson.")
        circuit = figure(
            "Five days at the lower circuit",
            "Value left of Rs 100 if a share falls the full 15% limit on five trading days in a row. Each day it is only \"at its limit\"; together it has lost about 56%.",
            {"type": "bars", "categories": ["Start", "Day 1", "Day 2", "Day 3", "Day 4", "Day 5"], "values": [100, 85, 72.3, 61.4, 52.2, 44.4], "colors": [9, 2, 2, 2, 2, 2], "unit": "", "decimals": 1,
             "alt": "Rs 100 falls to 85, 72.3, 61.4, 52.2 and 44.4 over five 15% falls."},
            ["Day", "Value (Rs)"], [["Start", "100.0"], ["Day 1", "85.0"], ["Day 2", "72.3"], ["Day 3", "61.4"], ["Day 4", "52.2"], ["Day 5", "44.4 (0.85⁵)"]],
            "Source: arithmetic on the 15% daily price band in force since April 2026.")
        ipo = flow(
            "How an IPO reaches your demat account",
            "Each step has a gatekeeper.",
            [("Company", "Decides to raise money from the public."),
             ("Merchant banker", "Due diligence; writes the prospectus; advises on price."),
             ("SEBON", "Approves the prospectus and the issue."),
             ("You apply", "Through MeroShare and your bank (ASBA)."),
             ("Allotment", "By lottery if oversubscribed, usually 10 shares each, via CDSC."),
             ("NEPSE listing", "Approved by NEPSE; trading begins.")])
        rights = cards(
            "Worked example: the 1:1 rights issue in this lesson",
            "Market price Rs 700; one new share at Rs 500 for each share held; you own 100 shares. Price after the issue (in theory) = (700 + 500) ÷ 2 = Rs 600.",
            [("Before", "Rs 70,000", "100 shares × Rs 700"),
             ("Subscribe", "Rs 120,000", "200 shares × Rs 600 = Rs 70,000 + the Rs 50,000 you paid in: no loss"),
             ("Do nothing", "Rs 60,000", "100 shares × Rs 600: you lose Rs 10,000 (about 14%)"),
             ("Sell the right?", "Not possible", "rights cannot be traded on NEPSE; lapsed shares are auctioned for the company")])
        cal = timeline(
            "The disclosure calendar",
            "Nepal's fiscal year ends in mid-July (Asar).",
            [("Within 30 days of each quarter-end", "Quarterly results: income statement, balance sheet, key ratios."),
             ("As they happen", "Material events: dividends, rights and bonus decisions, big contracts, regulator action, court orders."),
             ("At least 5 trading days before", "A promoter's sale of 15% or more of their holding (SEBON rule, October 2026)."),
             ("21 days before the AGM", "AGM notice with the agenda."),
             ("Within 6 months of the year-end", "AGM with audited accounts and the annual report (banks also need NRB's approval first).")])
        ipf = compare(
            "What the Investor Protection Fund covers",
            "A safety net against broker failure, not against investment losses.",
            [("Covers", [("Broker insolvency", "Broker cannot return your cash or shares"), ("Broker fraud", "Client money or shares misused"), ("Limit", "Up to a set amount per investor")], ""),
             ("Does not cover", [("Market falls", "Prices dropping"), ("Bad choices", "A share you picked that lost money"), ("Bad advice", "Tips that went wrong")], "Like deposit insurance: it covers the bank failing, not your investment choice.")])
        bfi = donut(
            "Why a banking law matters to share investors",
            "Share of NEPSE's total market value, mid-March 2026. Banks and financial institutions under BAFIA were about 38.8%.",
            [("Banks and financial institutions (BAFIA)", 38.8, 1), ("Insurers (Insurance Act 2079)", 13.4, 2), ("Hydropower, manufacturing, others", 47.8, 9)], "38.8%", "under BAFIA",
            ["Group", "Share of market value"], [["Commercial banks", "24.2%"], ["Development banks", "4.7%"], ["Finance companies", "1.8%"], ["Microfinance", "8.1%"], ["Insurance", "13.4%"], ["Others", "about 48%"]],
            "Source: Chapter 7's sector table.")
        pol = compare(
            "Why the system leans toward approval and away from enforcement",
            "The people helped by strict regulation are many and scattered; the people hurt are few and organised.",
            [("Reject a weak IPO", [("Who is angry", "Promoters, their bankers, political friends"), ("Who is grateful", "Investors who never knew they were saved"), ("Pressure on SEBON", "Strong, organised")], ""),
             ("Approve it", [("Who is pleased", "Promoters and new investors"), ("Who pays later", "Small investors, if it fails"), ("Pressure on SEBON", "None at the time")], "")])
        nea = cards(
            "NEA's way out: selling power abroad",
            "Export income in foreign currency could strengthen NEA and leave room for fairer prices to private producers.",
            [("India", "~Rs 6 arba", "earned in one month reported in October 2026"),
             ("Bangladesh", "40–60 MW", "sent through India's grid"),
             ("Target", "10,000 MW", "to India within ten years (agreement of January 2024)")])
        return "ch-08-regulatory-architecture.html", [
            ("cv-8-who", "pposed to how their mandates say they should.</p>\n", "after", who),
            ("cv-8-nrb", "r decisions flow into equity market outcomes.</p>\n", "after", nrb),
            ("cv-8-cd", " 1,815.14 (25 September 2022; 9 Ashwin 2079).</p>\n", "after", cd),
            ("cv-8-ey", "an suddenly look expensive at the same price.</p>\n", "after", ey + "\n" + fd),
            ("cv-8-margin", "how much borrowed money the market can carry.</p>\n", "after", margin),
            ("cv-8-funnel", "of people who actually trade is much smaller.</p>\n", "after", funnel),
            ("cv-8-net", " person just pays or receives the difference.</p>\n", "after", net),
            ("cv-8-life", "ly confirmed which bank or banks do it today.</p>\n", "after", life),
            ("cv-8-circuit", "the position for days until sentiment shifts.</p>\n", "after", circuit),
            ("cv-8-ipo", "e company on what price to set for the issue.</p>\n", "after", ipo),
            ("cv-8-rights", "lect the dilution and the lower rights price.</p>\n", "after", rights),
            ("cv-8-calendar", "forced to write down those capitalised costs.</p>\n", "after", cal),
            ("cv-8-ipf", "ing, not a bad investment you chose yourself.</p>\n", "after", ipf),
            ("cv-8-bfi", "tors, even though it is not a securities law.</p>\n", "after", bfi),
            ("cv-8-politics", "in enemies, the system leans toward approval.</p>\n", "after", pol),
            ("cv-8-nea", "ojects and briefly cut exports to Bangladesh.</p>\n", "after", nea),
        ]

    # ------------------------------------------------------------ Chapter 9
    def ch9():
        mix = donut(
            "Who does the trading on NEPSE",
            "Estimated share of daily trading. In most developed markets the split is roughly the other way round.",
            [("Retail investors (est.)", 82.5, 1), ("Institutions (est.)", 17.5, 2)], "~80–85%", "retail",
            ["Group", "Share of trading (estimate)"], [["Retail investors", "about 80–85%"], ["Institutions (CIT, EPF, insurers, mutual funds)", "about 15–20%"], ["Developed markets, retail", "typically 15–25%"]],
            "Source: rough estimates as given in this lesson; the midpoint of each range is drawn.", decimals=1)
        bonus = cards(
            "Worked example: the bonus-share illusion",
            "A 50% bonus gives 3 shares for every 2. The company is worth the same, so the price adjusts: new price = old price ÷ 1.5.",
            [("Before", "100 × Rs 1,000", "Rs 1,00,000 of shares"),
             ("After the bonus", "150 shares", "50 new shares credited"),
             ("Price after", "~Rs 667", "Rs 1,000 ÷ 1.5"),
             ("Value after", "Rs 1,00,000", "more pieces, no more roti")])
        inst = figure(
            "The institutions, by rough size",
            "Rs arba. Only CIT and the Social Security Fund have a single published figure here; the others are given as ranges in the table.",
            {"type": "hbars", "categories": ["CIT (2025–26)", "Social Security Fund", "All mutual funds"], "values": [300, 117, 87], "c": 1, "unit": "", "decimals": 0,
             "alt": "CIT about Rs 300 arba, Social Security Fund about Rs 117 arba collected, all mutual funds together about Rs 87 arba."},
            ["Institution", "Size", "Main equity focus"], [["Citizen Investment Trust", "about Rs 300 arba", "Large banks"], ["Employees Provident Fund", "several hundred arba (larger than CIT)", "Minimal"], ["Social Security Fund", "about Rs 117 arba collected", "Mostly bank deposits"], ["Life insurers (sector)", "hundreds of arba", "Large banks and hydro"], ["All mutual funds", "about Rs 87 arba", "Index-like bank holdings"]],
            "Source: figures as given in this chapter.")
        nav = cards(
            "Worked example: buying Rs 12 of shares for Rs 11.20",
            "Discount to NAV = (NAV − market price) ÷ NAV.",
            [("NAV per unit", "Rs 12.00", "what the fund's holdings are worth"),
             ("Price on NEPSE", "Rs 11.20", "what a unit trades for"),
             ("Discount", "6.7%", "(12 − 11.20) ÷ 12; near the August 2026 median"),
             ("Range in August 2026", "5–13%", "every closed-end fund checked traded below NAV (Chapter 16)")],
            '<p class="cv-flow-note">The gap closes fully only when the fund matures, and a falling portfolio can wipe it out.</p>')
        oc = compare(
            "Closed-end and open-end funds",
            "About 46 closed-end and 14 open-end schemes in mid-2026.",
            [("Closed-end", [("How you buy and sell", "On NEPSE, from other investors"), ("Price", "Set by the market; often below NAV"), ("NAV published", "At least weekly")], ""),
             ("Open-end", [("How you buy and sell", "From and back to the fund"), ("Price", "Always NAV"), ("NAV published", "Every working day")], "")])
        comm = figure(
            "Broker commission falls as the trade gets bigger",
            "Maximum commission rate by trade value, in force since 14 May 2024 (1 Jestha 2081).",
            {"type": "bars", "categories": ["Up to 50k", "50k–5 lakh", "5–20 lakh", "20 lakh–1 crore", "Above 1 crore"], "values": [0.36, 0.33, 0.31, 0.27, 0.24], "c": 1, "unit": "%", "decimals": 2,
             "alt": "0.36% up to Rs 50,000, 0.33% to Rs 5 lakh, 0.31% to Rs 20 lakh, 0.27% to Rs 1 crore, 0.24% above."},
            ["Trade value (Rs)", "Maximum commission"], [["Up to 50,000", "0.36%"], ["50,001–5,00,000", "0.33%"], ["5,00,001–20,00,000", "0.31%"], ["20,00,001–1,00,00,000", "0.27%"], ["Above 1,00,00,000", "0.24%"]],
            "Source: SEBON commission schedule, as in the table above.")
        cost = cards(
            "Worked example: what one round trip costs",
            "Buy Rs 1 lakh of a share, sell it later for Rs 1.2 lakh, held more than a year. Excludes the small CDSC fee.",
            [("Buy commission", "Rs 330", "0.33% of Rs 1,00,000"),
             ("Sell commission", "Rs 396", "0.33% of Rs 1,20,000"),
             ("SEBON fees", "Rs 33", "0.015% on each side"),
             ("Capital gains tax", "~Rs 722", "3.75% of the gain after costs (about Rs 19,241)"),
             ("You keep", "~Rs 18,520", "of the Rs 20,000 price gain")])
        classes = sources(
            "The four broker classes in SEBON's 2083 policy",
            "A framework only: rupee capital amounts and the transition period are still to be set.",
            [("Class A — stock dealers", "May also underwrite share issues and serve large institutions.", "Highest capital"),
             ("Class B — full-service brokers", "Trading plus wider client services.", "High capital"),
             ("Class C — trading brokers", "Mainly carry out clients' orders.", "Lower capital"),
             ("Class D — specialists", "For example bonds or institutional trades.", "By specialism")])
        bhr = cards(
            "Bhrikuti Stock Broking, April 2026",
            "Why the question is \"how strong and honest is my broker?\", not \"how many brokers are there?\"",
            [("Owed to investors", "Rs 5.11 arba", "about Rs 5.11 billion"),
             ("Clients frozen", "~80,000", "their trading suspended"),
             ("What went wrong", "No collateral", "one trader allowed big unsecured trades, using other clients' money"),
             ("Your shares", "Safe in demat", "the damage was to cash and unsettled trades")])
        fii = flow(
            "Why foreign funds stay away",
            "The rules allow them on paper; four frictions keep them out in practice.",
            [("Register with SEBON", "As a foreign investor."),
             ("Special bank account", "Non-resident account with a Nepali bank."),
             ("Ownership caps", "Draft rules use about 30% per company; lower in some sectors."),
             ("Capital controls", "Money in and out needs NRB-overseen paperwork: the biggest barrier.")],
            "As of late 2026, foreign portfolio buying on NEPSE's secondary market is still not operational.")
        nrn = cards(
            "Worked example: an NRN's return in two currencies",
            "Imaginary rates. Your return at home depends on the share and on the rupee.",
            [("Invest", "$1,000", "at Rs 140 per dollar = Rs 1,40,000"),
             ("NEPSE gain", "+20%", "Rs 1,40,000 → Rs 1,68,000"),
             ("Rupee weakens", "Rs 150 per $", "when you take the money home"),
             ("In dollars", "$1,120", "+12%, not +20%, before tax")])
        prom = donut(
            "Who controls a typical commercial bank",
            "Promoter and public shares in the usual commercial-bank structure. With 51%, promoters can pass any ordinary resolution.",
            [("Promoters", 51, 1), ("Public", 49, 2)], "51%", "promoters",
            ["Group", "Typical share"], [["Promoter shareholders", "51%"], ["Public shareholders", "49%"]],
            "Source: this lesson. Other sectors vary.", decimals=0)
        spread = cards(
            "Worked example: the cost of a 3% spread",
            "With no market maker, the gap between the best buy and sell prices can be 2–5% in thin shares.",
            [("Best buyer", "Rs 97", "the bid"),
             ("Best seller", "Rs 100", "the ask"),
             ("Buy then sell at once", "−3%", "plus trading costs, before the price has moved at all")])
        disc = cards(
            "Worked example: the liquidity discount",
            "A sound hydropower share valued from its cash flows at Rs 300 may trade at Rs 220 because it is hard to sell.",
            [("Cash-flow value", "Rs 300", "DCF estimate"),
             ("Market price", "Rs 220", "27% below"),
             ("If the gap closes", "+36%", "Rs 220 → Rs 300"),
             ("The catch", "Slow exits", "you may have to sell at a similar discount")])
        return "ch-09-market-participants.html", [
            ("cv-9-mix", "ather than careful study of company accounts.</p>\n", "after", mix),
            ("cv-9-bonus", "careful investors can spot and sometimes use.</p>\n", "after", bonus),
            ("cv-9-inst", "ted risk-taking and ensuring diversification.</p>\n", "after", inst),
            ("cv-9-nav", "sell a claim on Rs 12 of assets for Rs 11.20?</p>\n", "after", nav),
            ("cv-9-oc", "of schemes launched by private fund managers.</p>\n", "after", oc),
            ("cv-9-comm", "ost grounds alone favours buying and holding.</p>\n", "after", comm + "\n" + cost),
            ("cv-9-classes", "ransition period whose length is not yet set.</p>\n", "after", classes),
            ("cv-9-bhrikuti", "k your demat holdings in MeroShare regularly.</p>\n", "after", bhr),
            ("cv-9-fii", "nvestors on demand — will stay wary of NEPSE.</p>\n", "after", fii),
            ("cv-9-nrn", "culation and their risk management framework.</p>\n", "after", nrn),
            ("cv-9-promoter", "bjection of all public shareholders combined.</p>\n", "after", prom),
            ("cv-9-spread", "now; the real price could be quite different.</p>\n", "after", spread),
            ("cv-9-discount", "market mechanism to close that gap is absent.</p>\n", "after", disc),
        ]

    return [ch7, ch8, ch9]
