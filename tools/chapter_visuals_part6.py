"""Part VI visuals (Chapters 29-34: sector accounting), used by build-chapter-visuals.py.

Every number here is taken from the chapter text; worked examples with imaginary
numbers say so.
"""


def build(V):
    cards, flow, figure, donut, compare = V.cards, V.flow, V.figure, V.donut, V.compare
    scale, lanes, timeline, decide, chip = V.scale, V.lanes, V.timeline, V.decide, V.chip

    def H2(n):
        return f'  <h2 id="lesson-{n.replace(".", "-")}-'

    def H3(t):
        return f"  <h3>{t}</h3>"

    # ------------------------------------------------------------ Chapter 29
    def ch29():
        interest = timeline(
            "When a Nepali bank may count interest as income",
            "From a rule about overdue days to a rule about NFRS 9 stages.",
            [("2019 guideline", "Stop counting interest once a loan is non-performing (over three months overdue); park it in suspense."),
             ("July 2025 guidance note (from FY 2081/82)", "Stage 1 and 2 loans count interest at the loan rate; Stage 3 loans count only cash received."),
             ("From FY 2083/84", "Stage 3 interest moves to an effective-interest method on the loan's value after expected losses.")])
        prov = figure(
            "Minimum provision by loan class",
            "Percent of each loan set aside, by how long payment is overdue.",
            {"type": "hbars", "categories": ["Pass: up to 1 month", "Watchlist: 1–3 months or stress signs", "Substandard: 3–6 months", "Doubtful: 6–12 months", "Loss: over 12 months"], "values": [1, 5, 25, 50, 100], "colors": [9, 9, 2, 2, 2], "unit": "%", "decimals": 0,
             "alt": "Pass 1%, Watchlist 5%, Substandard 25%, Doubtful 50%, Loss 100%."},
            ["Class", "Trigger", "Provision"], [["Pass", "up to 1 month overdue", "1%"], ["Watchlist", "1–3 months; or 3 years of negative cash flow; or other stress", "5%"], ["Substandard", "3–6 months", "25%"], ["Doubtful", "6–12 months", "50%"], ["Loss", "over 12 months", "100%"], ["Restructured", "depends on the reason and the class", "about 12.5% up to the full class rate"]],
            "Source: NRB Unified Directives as given in this lesson.", legend=[("Performing", 9), ("Non-performing", 2)])
        bridge = cards(
            "Worked example: the regulatory reserve bridge",
            "Imaginary bank. Two provisioning systems run on the same loans; the gap is locked away from dividends.",
            [("NRB classification provision", "Rs 100 crore", "mechanical, by overdue bucket"),
             ("NFRS 9 expected credit loss", "Rs 70 crore", "model-based, used in the audited accounts"),
             ("Moved to regulatory reserve", "Rs 30 crore", "out of distributable retained earnings"),
             ("Reported profit", "Unchanged", "but Rs 30 crore less can be paid out")])
        relief = cards(
            "The NFRS 9 transition relief on core capital",
            "Relief against the first-day impact of expected credit loss on CET1 capital.",
            [("Year 1 (FY 2081/82)", "About 80%", "of the impact relieved"),
             ("Year 4 (FY 2084/85)", "About 20%", "the last year of relief"),
             ("After that", "0%", "the full impact hits capital"),
             ("The trap", "A steady ratio", "can be held up by a shrinking concession")])
        car = figure(
            "Capital adequacy: distance from the floor",
            "Total capital as a percent of risk-weighted assets. The 11% minimum includes the 2.5-point conservation buffer.",
            {"type": "hbars", "categories": ["Minimum with buffer", "Himalayan Bank, 2022 (lowest compliant)", "Sector average, mid-October 2026", "Sector average, mid-July 2026", "Standard Chartered, 2022 (highest)"], "values": [11, 11.61, 12.48, 12.85, 15.90], "colors": [9, 2, 1, 1, 3], "unit": "%", "decimals": 2,
             "alt": "Minimum 11%; Himalayan Bank 11.61% in 2022; sector average 12.48% in October 2026 and 12.85% in July 2026; Standard Chartered 15.90% in 2022."},
            ["Reading", "Total CAR"], [["Base minimum (without buffer)", "8.5%"], ["Minimum with 2.5-point buffer", "11%"], ["Himalayan Bank, Chaitra 2078", "11.61%"], ["20 commercial banks, mid-July 2026 (simple average)", "12.85%"], ["Sector, mid-October 2026", "12.48%"], ["Standard Chartered, Chaitra 2078", "15.90%"], ["NIC Asia Tier 1, mid-July 2026 (Tier 1 minimum 8.5% with buffer, 6% base)", "6.27%"]],
            "Source: the figures in this lesson (NRB, bank reports, Sharesansar).")
        npl = figure(
            "Commercial-bank bad loans are rising",
            "Non-performing loans as a percent of total loans.",
            {"type": "bars", "categories": ["Mid-Aug 2025", "Mid-Jul 2026", "Mid-Oct 2026"], "values": [4.62, 5.44, 5.57], "colors": [9, 2, 2], "unit": "%", "decimals": 2,
             "alt": "NPL ratio 4.62% in mid-August 2025, 5.44% in mid-July 2026 and 5.57% in mid-October 2026."},
            ["Date", "NPL ratio", "Note"], [["Mid-August 2025", "4.62%", "sector"], ["Mid-July 2026", "5.44%", "simple average of 20 banks (NRB's size-weighted figure: 5.56%)"], ["Mid-October 2026", "5.57%", "sector"]],
            "Source: the figures in this lesson. Series differ slightly in method; read the direction.")
        karnali = timeline(
            "Karnali Development Bank: the ladder NRB climbed",
            "Too little capital and worsening loans fed each other.",
            [("Before 2024", "Loan quality slides quarter after quarter; capital erodes."),
             ("November 2024", "Placed under Prompt Corrective Action for failing to keep required capital."),
             ("Late 2024", "40.85% of loans non-performing; depositors cannot be repaid."),
             ("December 2024", "NRB takes control under Section 86(B) of the NRB Act, 2002.")])
        card = flow(
            "A six-line bank scorecard",
            "Track each line over eight quarters.",
            [("1. Capital", "CAR and Tier 1, and the distance to 11% and 8.5%."),
             ("2. Bad loans", "NPL ratio and its yearly trend."),
             ("3. Margin", "NIM = net interest income ÷ average earning assets."),
             ("4. Regulatory reserve", "As a share of total reserves."),
             ("5. Restructured loans", "As a share of all loans."),
             ("6. Liquidity", "CD ratio against the 90% ceiling; net liquid assets.")])
        return "ch-29-banking-accounting.html", [
            ("cv-29-interest", H3("A practical cross-check"), "before", interest),
            ("cv-29-prov", H3("Restructured loans"), "before", prov),
            ("cv-29-bridge", H3("The transition relief"), "before", bridge),
            ("cv-29-relief", H2("29.5"), "before", relief),
            ("cv-29-car", H3("What happens when capital runs short"), "before", car),
            ("cv-29-karnali", H3("Sector loan quality"), "before", karnali),
            ("cv-29-npl", H2("29.6"), "before", npl),
            ("cv-29-card", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", card),
        ]

    # ------------------------------------------------------------ Chapter 30
    def ch30():
        cap = figure(
            "The 2015 capital jump, by class",
            "How many times the minimum paid-up capital was multiplied (national level), with about two years to comply.",
            {"type": "bars", "categories": ["A: banks", "B: development", "C: finance"], "values": [4, 3.9, 2.7], "colors": [9, 1, 2], "unit": "×", "decimals": 1,
             "alt": "Commercial banks 4 times (Rs 2 to 8 arba); development banks about 3.9 times (Rs 64 crore to Rs 2.5 arba); finance companies about 2.7 times (Rs 30 to 80 crore)."},
            ["Class", "Before", "After", "Multiple"], [["A", "Rs 2 arba", "Rs 8 arba", "4×"], ["B (national)", "about Rs 64 crore", "Rs 2.5 arba", "about 3.9×"], ["C (national)", "about Rs 30 crore", "Rs 80 crore", "about 2.7×"]],
            "Source: NRB Monetary Policy FY 2072/73 (2015/16), as given in this lesson.")
        cons = figure(
            "Merge or disappear: the number of institutions",
            "Licensed institutions at the peak (about 2012) and in mid-March 2022.",
            {"type": "hbars", "categories": ["A: commercial banks, about 2012", "A: commercial banks, March 2022", "B: development banks, about 2012", "B: development banks, March 2022", "C: finance companies, about 2012", "C: finance companies, March 2022"],
             "values": [32, 27, 88, 17, 77, 17], "colors": [9, 1, 9, 2, 9, 2], "unit": "", "decimals": 0,
             "alt": "Commercial banks 32 to 27; development banks 88 to 17; finance companies 77 to 17."},
            ["Class", "About 2012", "Mid-March 2022", "Fall"], [["A", "32", "27", "about 16%"], ["B", "88", "17", "about 81%"], ["C", "77", "17", "about 78%"], ["All three", "197", "61", "239 institutions merged or acquired; 177 licences cancelled"]],
            "Source: NRB Research Department, \"Optimal Number of Banks and Financial Institutions in Nepal\".", legend=[("About 2012", 9), ("March 2022", 2)])
        fund = lanes(
            "Two kinds of depositor",
            "Why B and C institutions' funding is costlier and less loyal.",
            [("Household salary account", chip("good", "Sticky"), ["Rarely moves for one extra percentage point; cheap current and savings money"], "Mostly with commercial banks."),
             ("Institutional placement", chip("watch", "Flighty"), ["Managed for yield; not renewed the moment a better rate or a risk appears"], "A bigger share of B and C funding.")])
        prob = cards(
            "The 2016–2017 \"problematic institutions\" template",
            "The signature to look for in any development bank or finance company.",
            [("In the boom", "Fast loan growth", "often in property or margin lending"),
             ("Concentration", "A few big borrowers", "or one sector"),
             ("Funding", "Costly institutional money", "that leaves at the first sign of trouble"),
             ("NRB's exit bar", "25%", "of the new minimum capital, then two more years to comply")])
        screen = flow(
            "The four-line screen for a B or C share",
            "Two or more bad lines deserve a valuation discount before you open the income statement.",
            [("1. Fixed deposits", "As a share of deposits; above about 60–65% needs scrutiny."),
             ("2. Merger history", "How many predecessors; years since the last merger."),
             ("3. Loan concentration", "Agriculture, hydropower, property or margin lending."),
             ("4. Capital buffer", "Points above the minimum, not pass or fail.")])
        return "ch-30-development-bank-finance.html", [
            ("cv-30-cap", H3("Merge or disappear"), "before", cap),
            ("cv-30-cons", H3("Named examples"), "before", cons),
            ("cv-30-fund", H3("The \"problematic institutions\" episode"), "before", fund),
            ("cv-30-prob", H2("30.5"), "before", prob),
            ("cv-30-screen", H2("30.6"), "before", screen),
        ]

    # ------------------------------------------------------------ Chapter 31
    def ch31():
        group = flow(
            "How group lending replaces collateral",
            "The Grameen model, as most Nepali MFIs use it.",
            [("Centre", "About 20–40 members, mostly women."),
             ("Groups", "Of five to eight inside each centre."),
             ("Meetings", "Weekly or fortnightly, with a field officer."),
             ("Joint liability", "If one member fails to pay, the group covers it or all lose access to credit.")],
            "One default is an early warning for the rest of the group: like one leaking joint in a shared water tank.")
        quota = donut(
            "Commercial banks' directed lending quota",
            "Share of the loan book NRB directs to priority areas. Banks meet the deprived-sector part mostly by lending in bulk to MFIs.",
            [("Agriculture", 10, 1), ("Tourism, small business, energy, IT, local-material exporters", 20, 3), ("Deprived sector (mostly via MFIs)", 5, 2), ("Other lending", 65, 9)], "35%", "directed",
            ["Area", "Share of loans"], [["Agriculture", "about 10%"], ["Tourism, small business, energy, IT and exporters using local raw materials", "about 20%"], ["Deprived sector", "at least 5%"], ["Total directed", "about 35%"]],
            "Source: NRB rules as given in this lesson.", decimals=0)
        rates = timeline(
            "How NRB has capped microfinance pricing",
            "Each change squeezes or widens MFI margins.",
            [("2016", "Spread capped at 7 points over cost of funds."),
             ("Until Shrawan 2082", "Flat 15% maximum lending rate; a November 2023 NRB study called it unworkable for small MFIs."),
             ("From 17 July 2025 (new loans)", "Own base rate + at most 3 points; also no more than banks' average base rate + 9 points. Old loans stay capped at 15%."),
             ("December 2025", "Collateral-backed microfinance loan limit raised from Rs 7 lakh to Rs 15 lakh.")])
        npl = figure(
            "Microfinance bad loans: a system coming apart",
            "Non-performing loans as a percent of loans.",
            {"type": "hbars", "categories": ["Retail MFIs, Asar 2081 (mid-2024)", "Retail MFIs, Asar 2082 (mid-2025)", "Wholesale MFIs, Asar 2082", "Whole sector, about July 2025", "Whole sector, mid-April 2026"], "values": [6.17, 7.25, 2.93, 7, 11.32], "colors": [9, 2, 1, 9, 2], "unit": "%", "decimals": 2,
             "alt": "Retail MFIs 6.17% then 7.25%; wholesale MFIs 2.93%; whole sector about 7% rising to 11.32% by mid-April 2026."},
            ["Measure", "Value"], [["Retail MFI NPL, Asar-end 2081", "6.17%"], ["Retail MFI NPL, Asar-end 2082", "7.25% (about 17.5% higher)"], ["Wholesale MFI NPL, Asar-end 2082", "2.93%"], ["Sector NPL, mid-April 2026", "11.32% (from about 7% nine months earlier)"], ["Sector bad loans, mid-April 2026", "about Rs 54.08 arba (+74% in a year)"], ["Loans without physical collateral", "about 85%"]],
            "Source: NRB data as given in this lesson.")
        loss = cards(
            "Worked example: the loss-adjusted NPL ratio",
            "Imaginary MFI. (NPLs + write-offs) ÷ (average loans + write-offs) compares lenders with different write-off habits.",
            [("Reported NPLs", "Rs 8 crore", "on average loans of Rs 100 crore"),
             ("Written off this year", "Rs 3 crore", "removed from the books"),
             ("Reported NPL ratio", "8.0%", "8 ÷ 100"),
             ("Loss-adjusted", "10.7%", "(8 + 3) ÷ (100 + 3)")])
        price = cards(
            "Worked example: pricing a new microfinance loan",
            "The rules from Shrawan 1, 2082 (17 July 2025).",
            [("MFI's own base rate", "11%", "cost of funds, running costs, loss risk"),
             ("Maximum spread", "+3 points", "on new loans"),
             ("Maximum rate", "14%", "if also under banks' average base rate + 9"),
             ("Old loans", "15% cap", "until they mature or are renewed")])
        five = flow(
            "A five-line table for every MFI you follow",
            "Two MFIs with the same ROE can be very different investments.",
            [("1. Funding", "Wholesale share and lender concentration."),
             ("2. True loan quality", "Loss-adjusted NPL ratio against the sector's 11.32%."),
             ("3. Pricing", "Base rate and spread against the 3-point ceiling."),
             ("4. Crossholding", "Bank promoter stakes against the 10% and 51% thresholds."),
             ("5. Centres", "Repayment trend by centre and group, if disclosed.")])
        return "ch-31-microfinance-accounting.html", [
            ("cv-31-group", H3("Why joint liability matters for the numbers"), "before", group),
            ("cv-31-quota", H3("Three consequences"), "before", quota),
            ("cv-31-rates", H3("What this means for profitability"), "before", rates),
            ("cv-31-price", H2("31.4"), "before", price),
            ("cv-31-loss", H3("How bad it has become"), "before", loss),
            ("cv-31-npl", H2("31.5"), "before", npl),
            ("cv-31-five", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", five),
        ]

    # ------------------------------------------------------------ Chapter 32
    def ch32():
        lives = compare(
            "The two lives of a hydropower balance sheet",
            "The commercial operation date (COD) is the dividing line.",
            [("Before COD: construction", [("Balance sheet", "Capital work in progress grows"), ("Interest", "Added to the plant's cost (NAS 23)"), ("Depreciation", "None yet"), ("Income statement", "Almost empty")], ""),
             ("After COD: operation", [("Balance sheet", "Plant and equipment"), ("Interest", "Charged to profit"), ("Depreciation", "Begins"), ("Income statement", "PPA revenue, interest, depreciation")], "")])
        ut = donut(
            "Upper Tamakoshi: what the Rs 76 arba plant is made of",
            "Capital work in progress at commissioning, Rs arba. Almost a third of it is interest added during the delays.",
            [("Construction paid by loans", 41.70, 2), ("Construction paid by share capital", 10.59, 1), ("Interest capitalised during construction", 24, 9)], "~76", "Rs arba",
            ["Part", "Rs arba"], [["Loans (EPF, Nepal Telecom, CIT, Rastriya Beema Sansthan)", "41.70"], ["Share capital", "10.59"], ["Revised construction cost (loans + capital)", "52.29"], ["Interest capitalised", "about 24"], ["Total at commissioning", "about 76"], ["Original construction estimate", "49.29"]],
            "Source: the figures in this lesson. Capitalised interest is about 49% of the original construction budget.", unit="", decimals=1)
        tariff = figure(
            "Dry-season rates: standard run-of-river against storage",
            "Rs per kWh. Every row keeps the same ratio: the dry rate is 75% above the wet rate.",
            {"type": "hbars", "categories": ["Run-of-river template (Balephi)", "ERC illustrative storage, years 1–15", "Dudhkoshi Storage, developer's ask", "Budhi Gandaki Storage, developer's ask"], "values": [8.40, 9.95, 18.67, 22.12], "colors": [9, 1, 2, 2], "unit": "", "decimals": 2,
             "alt": "Dry-season rates of Rs 8.40 run-of-river, Rs 9.95 ERC illustrative storage, Rs 18.67 Dudhkoshi and Rs 22.12 Budhi Gandaki."},
            ["Project", "Wet (Rs/kWh)", "Dry (Rs/kWh)", "Rises"], [["Run-of-river template (Balephi, 2015)", "4.80", "8.40", "3% × 7 from month 13 after COD"], ["ERC illustrative storage, years 1–15", "5.69", "9.95", "soft-loan assumptions"], ["ERC illustrative storage, years 16–50", "4.83", "8.46", "flat"], ["Dudhkoshi (670 MW), ask", "10.67", "18.67", "3% × 8"], ["Budhi Gandaki (1,200 MW), ask", "12.64", "22.12", "3% × 8"]],
            "Source: the tariff table in this lesson. Storage asks are about double the ERC model because they assume ordinary 10–11% bank loans.")
        roy = figure(
            "Worked example: the royalty step-up at year 16",
            "Imaginary 10 MW plant earning Rs 50 crore a year. Royalty per year, Rs crore.",
            {"type": "bars", "categories": ["Years 1–15", "Years 16–30"], "values": [1.1, 6], "colors": [1, 2], "unit": "", "decimals": 1,
             "alt": "Royalty of Rs 1.1 crore a year in years 1 to 15, rising to Rs 6 crore a year from year 16."},
            ["Part", "Years 1–15", "Years 16–30"], [["Capacity royalty (10,000 kW)", "× Rs 100 = Rs 10 lakh", "× Rs 1,000 = Rs 1 crore"], ["Energy royalty (on Rs 50 crore)", "2% = Rs 1 crore", "10% = Rs 5 crore"], ["Total", "Rs 1.1 crore", "Rs 6 crore"]],
            "Source: arithmetic with the typical royalty rates in this lesson. Check each licence's own terms.")
        clock = timeline(
            "Two clocks that turn against the company together",
            "Typical terms; Finance Acts and licence dates change the details.",
            [("Years 1–10", "100% income-tax rebate; royalty Rs 100 per kW and about 2% of revenue."),
             ("Years 11–15", "50% rebate on the 20% generator tax rate; royalty unchanged."),
             ("Year 16 onward", "Full tax; royalty about Rs 1,000 per kW and 10% of revenue."),
             ("For shareholders", "5% tax on dividends; 3.75% or 5% capital gains tax (since 22 September 2026).")])
        ipo = cards(
            "The IPO \"net worth\" bar and the queue",
            "An administrative bar, not in the Securities Act, that hits construction-phase companies hardest.",
            [("Bar applied", "About Rs 90", "real net worth per share"),
             ("Stuck in the queue", "Rs 66.23 arba", "planned issues by 98 companies"),
             ("Removed from the queue", "14", "hydropower companies"),
             ("Sector delay costs", "About Rs 108 arba", "IPPAN estimate, October 2025")])
        six = flow(
            "Six questions before buying a hydropower share",
            "All answerable from the annual report and the PPA.",
            [("1. Before or after COD?", "Completion percentage and revised target date."),
             ("2. The PPA", "Wet and dry rates, rises, take-or-pay or take-and-pay."),
             ("3. Capitalised interest", "Against the original construction budget."),
             ("4. Asset accounting", "Plant, intangible or financial asset; write-off method."),
             ("5. Tax and royalty", "Current band, and the year each turns."),
             ("6. Debt and governance", "Foreign currency, latest AGM date, rating actions.")])
        ttm = cards(
            "One monsoon quarter × 4 flatters hydropower",
            "49 listed hydropower companies with first-quarter FY 2083/84 results (Shrawan–Asoj, the wet season), read 1 December 2026.",
            [("Annualised quarter ÷ last 12 months", "1.8×", "median, 35 companies profitable on both"),
             ("Median P/E on the annualised quarter", "about 25", "what many websites show"),
             ("Median P/E on TTM EPS", "about 46", "the last four quarters added together"),
             ("Profitable only when annualised", "10 of 49", "no profit or a loss over 12 months")],
            '<p class="cv-flow-note">Source: real-example-hydro-peers.csv (company tearsheets on nepsetrading.com). Use TTM EPS for hydropower; never one quarter multiplied by four.</p>')
        return "ch-32-hydropower-accounting.html", [
            ("cv-32-ttm", "hotels in the trekking months.</p>\n", "after", ttm),
            ("cv-32-lives", H2("32.2"), "before", lives),
            ("cv-32-ut", H2("32.3"), "before", ut),
            ("cv-32-tariff", H3("Take-or-pay versus take-and-pay"), "before", tariff),
            ("cv-32-roy", H3("The tax holiday"), "before", roy),
            ("cv-32-clock", H3("Construction-phase concessions"), "before", clock),
            ("cv-32-ipo", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", ipo),
            ("cv-32-six", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", six),
        ]

    # ------------------------------------------------------------ Chapter 33
    def ch33():
        csm = cards(
            "Worked example: why growth can lower NFRS 17 profit",
            "Imaginary life insurer. Profit on new policies sits in the contractual service margin (CSM) and is released as cover is given.",
            [("Expected profit on this year's new policies", "Rs 100 crore", "known today"),
             ("Booked today", "Almost nil", "held as a CSM liability"),
             ("Released each year", "About Rs 10 crore", "if cover runs evenly over 10 years"),
             ("Like a school", "Fees in Baisakh", "earned month by month as it teaches")])
        div = flow(
            "How a listed insurer's dividend is now decided",
            "Tightened from the fourth quarter of FY 2025/26.",
            [("1. Two sets of accounts", "One under NFRS 17, one under the Financial Statement Directive, 2023."),
             ("2. Take the lower profit", "Dividends only from the smaller figure."),
             ("3. Lock the excess", "Higher NFRS 17 retained earnings go to a regulatory reserve."),
             ("4. NIA approval", "Needed to release that reserve.")])
        bands = scale(
            "Risk-based solvency: the warning lights",
            "Solvency ratio, percent. The target is 130% for both life and non-life insurers.",
            20, 150,
            [(45, "<b>45%</b>", False, "down"), (70, "<b>70%</b>", False, "down"), (100, "<b>100%</b>", False, "down"), (130, "Target <b>130%</b>", True, "up")],
            ("← Danger", "Comfort →"),
            "100–130%: a plan, and possibly no cash dividends. 70–100%: limits on new business, investments and dividends. 45–70%: new business can be stopped. Below 45%: the licence is at risk. Full enforcement is reported for mid-July 2027.")
        nonlife = figure(
            "Non-life insurers' solvency, mid-July 2026",
            "Times the requirement. The target is 1.30; the average was 4.35.",
            {"type": "hbars", "categories": ["Sanima GIC", "Prabhu", "Neco", "IGI Prudential", "Shikhar", "Himalayan Everest", "United Ajod", "Nepal Insurance", "NLG", "National", "Siddhartha Premier", "Rastriya Beema Company", "Sagarmatha Lumbini", "The Oriental"],
             "values": [5.85, 5.48, 5.06, 5.06, 4.74, 4.38, 4.29, 4.28, 4.24, 4.00, 3.85, 3.62, 3.31, 2.73], "c": 1, "unit": "×", "decimals": 2,
             "alt": "Solvency ratios from 5.85 for Sanima GIC to 2.73 for The Oriental; average 4.35 against a 1.30 target."},
            ["Insurer", "Solvency ratio"], [["Sanima GIC", "5.85"], ["Prabhu", "5.48"], ["Neco", "5.06"], ["IGI Prudential", "5.06"], ["Shikhar", "4.74"], ["Himalayan Everest", "4.38"], ["United Ajod", "4.29"], ["Nepal Insurance", "4.28"], ["NLG", "4.24"], ["National", "4.00"], ["Siddhartha Premier", "3.85"], ["Rastriya Beema Company", "3.62"], ["Sagarmatha Lumbini", "3.31"], ["The Oriental", "2.73"], ["Average of 14", "4.35"]],
            "Source: Beema Post, 8 September 2026, as given in this lesson. The 14 figures average exactly 4.35.")
        life = figure(
            "Life insurers sit much closer to the target",
            "Average solvency ratios, times the requirement, mid-July 2026.",
            {"type": "hbars", "categories": ["Target (life and non-life)", "Life insurers, lowest (about)", "Life insurers, average", "Life insurers, highest (IME Life)", "Non-life insurers, average"], "values": [1.30, 1.32, 1.84, 2.59, 4.35], "colors": [9, 2, 1, 1, 3], "unit": "×", "decimals": 2,
             "alt": "Target 1.30; life insurers' lowest about 1.32, average 1.84, highest 2.59; non-life average 4.35."},
            ["Group", "Solvency ratio"], [["Target (both)", "1.30"], ["Life: Asian Life and Himalayan Life", "about 1.32–1.36"], ["Life average (down from 2.31)", "1.84"], ["Life: IME Life (highest)", "2.59"], ["Non-life average", "4.35"]],
            "Source: Beema Post and Clickmandu, September 2026, as given in this lesson.")
        merge = figure(
            "Suryajyoti Life: a merger driven by a capital floor",
            "Paid-up capital, Rs crore, against the Rs 500 crore minimum for life insurers.",
            {"type": "bars", "categories": ["Surya Life", "Jyoti Life", "Together", "Minimum"], "values": [255, 242, 497, 500], "colors": [1, 1, 3, 9], "unit": "", "decimals": 0,
             "alt": "Surya Life Rs 255 crore and Jyoti Life Rs 242 crore made Rs 497 crore together, just short of the Rs 500 crore minimum."},
            ["Company", "Paid-up capital"], [["Surya Life", "about Rs 255 crore"], ["Jyoti Life", "about Rs 242 crore"], ["Together", "about Rs 497 crore"], ["Life minimum", "Rs 500 crore (Rs 5 arba)"]],
            "Source: the case in this lesson. Joint operation from Poush 7, 2079 (about 22 December 2022).")
        return "ch-33-insurance-accounting.html", [
            ("cv-33-csm", H3("A difficult transition"), "before", csm),
            ("cv-33-div", H2("33.3"), "before", div),
            ("cv-33-bands", H3("Where insurers stand"), "before", bands),
            ("cv-33-nonlife", "  <p>Two lessons follow.", "before", nonlife),
            ("cv-33-life", H3("Capital floors and forced mergers"), "before", life),
            ("cv-33-merge", H2("33.6"), "before", merge),
        ]

    # ------------------------------------------------------------ Chapter 34
    def ch34():
        weights = figure(
            "A small corner of NEPSE",
            "Share of market value in one widely cited snapshot (about 219 listed companies).",
            {"type": "hbars", "categories": ["Commercial banks", "Insurance", "Microfinance", "Hydropower", "Manufacturing", "Hotels", "Trading"], "values": [37.7, 15.3, 9.5, 8.4, 3.7, 1.5, 0.5], "colors": [9, 9, 9, 9, 1, 1, 1], "unit": "%", "decimals": 1,
             "alt": "Commercial banks 37.7%, insurance 15.3%, microfinance 9.5%, hydropower 8.4%, manufacturing 3.7%, hotels 1.5%, trading 0.5%."},
            ["Sector", "Share of market value"], [["Commercial banks", "37.7%"], ["Insurance", "15.3%"], ["Microfinance", "9.5%"], ["Hydropower", "8.4%"], ["Manufacturing", "3.7%"], ["Hotels", "1.5%"], ["Trading", "0.5%"], ["This chapter's three sectors", "5.7%"]],
            "Source: the snapshot cited in this lesson. NEPSE now has 302 listed companies; the order has not changed.")
        fifo = figure(
            "Worked example: FIFO flatters margins when prices rise",
            "Imaginary cement trader: 100 old bags at Rs 500 and 100 new bags at Rs 600 in stock; it sells 100 bags at Rs 800.",
            {"type": "bars", "categories": ["FIFO", "Weighted average"], "values": [37.5, 31.3], "colors": [2, 1], "unit": "%", "decimals": 1,
             "alt": "Gross margin 37.5% under FIFO against 31.3% under weighted average."},
            ["Method", "Cost per bag sold", "Cost of 100 bags", "Gross margin"], [["FIFO (oldest first)", "Rs 500", "Rs 50,000", "(80,000 − 50,000) ÷ 80,000 = 37.5%"], ["Weighted average", "Rs 550", "Rs 55,000", "(80,000 − 55,000) ÷ 80,000 = 31.3%"]],
            "Source: arithmetic for an imaginary company. The FIFO advantage ends when the cheap old stock runs out.")
        ccc = figure(
            "Worked example: the cash conversion cycle",
            "In days: inventory days + receivable days − payable days. Typical values from the lesson's ranges.",
            {"type": "bars", "categories": ["Manufacturer", "Trader"], "values": [115, 0], "colors": [2, 1], "unit": "", "decimals": 0,
             "alt": "A manufacturer's cycle of 115 days against about zero for a trader."},
            ["Part", "Manufacturer", "Trader"], [["Days inventory (DIO = inventory ÷ COGS × 365)", "100", "30"], ["Days sales (DSO = receivables ÷ revenue × 365)", "60", "20"], ["Days payable (DPO = payables ÷ COGS × 365)", "−45", "−50"], ["Cash conversion cycle", "115", "0"]],
            "Source: illustrative mid-range values from this lesson's table, not one company's figures.")
        rev = cards(
            "Worked example: why RevPAR beats occupancy",
            "Imaginary 100-room hotel. RevPAR = occupancy × average daily rate (ADR).",
            [("Hotel A", "70% × Rs 15,000", "RevPAR Rs 10,500"),
             ("Hotel B", "90% × Rs 11,000", "RevPAR Rs 9,900"),
             ("Fuller is not richer", "A earns more", "per available room"),
             ("Per night, 100 rooms", "Rs 10.5 vs 9.9 lakh", "room revenue")])
        hotels = figure(
            "One shock, very different results: listed hotels in FY 2025/26",
            "Net profit or loss, Rs crore, after the September 2025 unrest.",
            {"type": "hbars", "categories": ["Soaltee Hotel", "Oriental Hotels (Radisson)", "City Hotel (Hyatt Centric)", "Taragaon Regency (Hyatt)", "All eight listed hotels"], "values": [76.11, -4.75, -17, -70.57, -25.6], "colors": [1, 2, 2, 2, 9], "unit": "", "decimals": 2,
             "alt": "Soaltee profit Rs 76.11 crore; Oriental loss Rs 4.75 crore; City Hotel loss Rs 17 crore; Taragaon loss Rs 70.57 crore; all eight together a loss of Rs 25.6 crore."},
            ["Company", "FY 2025/26 result", "Note"], [["Soaltee Hotel", "+Rs 76.11 crore", "revenue Rs 3.14 arba; EPS Rs 6.48"], ["Oriental Hotels", "−Rs 4.75 crore", "revenue just over Rs 1 arba"], ["City Hotel", "−Rs 17 crore", "revenue Rs 53 crore"], ["Taragaon Regency", "−Rs 70.57 crore", "closed nearly a year"], ["Eight listed hotels", "−Rs 25.6 crore", "from +Rs 1.02 arba; revenue −14.5% (Rs 7.29 → 6.23 arba)"]],
            "Source: the figures in this lesson. Tourist arrivals were a record 1,209,357 in the same year.")
        rpt = decide(
            "Three questions for a family-group manufacturer",
            "Read the related-party note (NAS 24) in full before trusting reported profit.",
            [("<strong>How much buying or selling goes through related companies, and did it change?</strong>", chip("watch", "Transfer pricing"), "Margin can be moved to the private side of the group."),
             ("<strong>Are related-party loans and advances growing faster than operating cash?</strong>", chip("bad", "Financing affiliates"), "Minority shareholders may be funding the family's other firms."),
             ("<strong>Do fees, royalties and pay rise with profit?</strong>", chip("watch", "Shrinking share"), "Revenue grows, but less reaches public shareholders.")])
        return "ch-34-manufacturing-trading-hotel.html", [
            ("cv-34-weights", H3("Why the sector stays small"), "before", weights),
            ("cv-34-fifo", H3("Write-downs and their reversal"), "before", fifo),
            ("cv-34-ccc", H3("Why manufacturers are slower"), "before", ccc),
            ("cv-34-rev", H3("Seasons, and shocks"), "before", rev),
            ("cv-34-hotels", H2("34.6"), "before", hotels),
            ("cv-34-rpt", H3("A governance checklist for this sector"), "before", rpt),
        ]

    return [ch29, ch30, ch31, ch32, ch33, ch34]
