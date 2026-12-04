"""Part VII visuals, first half (Chapters 35-38: tax), used by build-chapter-visuals.py.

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

    # monthly capital gains tax rates for resident individuals on listed shares
    months, lt, st = [], [], []
    for y in range(2018, 2027):
        for m in range(1, 13):
            key = (y, m)
            if key < (2018, 7) or key > (2026, 11):
                continue
            months.append(f"{y}-{m:02d}")
            if key < (2019, 7):
                a, b = 7.5, 7.5
            elif key < (2021, 7):
                a, b = 5, 5
            elif key < (2026, 7):
                a, b = 5, 7.5
            elif key < (2026, 10):
                a, b = 7.5, 10
            else:
                a, b = 3.75, 5
            lt.append(a)
            st.append(b)

    # ------------------------------------------------------------ Chapter 35
    def ch35():
        now = figure(
            "Capital gains tax rates in force since 22 September 2026",
            "Percent of the gain, withheld at settlement.",
            {"type": "hbars", "categories": ["Individual, listed, held over 365 days", "Individual, listed, 365 days or less", "Individual, unlisted", "Company or institution, listed", "Company or institution, unlisted", "Non-resident"], "values": [3.75, 5, 10, 10, 15, 25], "colors": [1, 1, 9, 9, 9, 2], "unit": "%", "decimals": 2,
             "alt": "3.75% for individuals holding listed shares over a year, 5% for a year or less, 10% for unlisted shares, 10% for institutions on listed shares, 15% unlisted, 25% for non-residents."},
            ["Investor and security", "Rate"], [["Resident individual, listed, > 365 days", "3.75%"], ["Resident individual, listed, ≤ 365 days", "5%"], ["Resident individual, unlisted", "10%"], ["Resident company, listed", "10%"], ["Resident company, unlisted", "15%"], ["Non-resident", "25%"]],
            "Source: Cabinet decision in the Nepal Gazette, 22 September 2026, and the Finance Act 2083, as given in this lesson.")
        hist = figure(
            "Four rate changes in seven years",
            "Capital gains tax for resident individuals on listed shares, percent, by month.",
            {"type": "lines", "x": months, "alt": "Rates of 7.5% until mid-2019; 5% from July 2019; 5% long-term and 7.5% short-term from July 2021; 7.5% and 10% from July 2026; 3.75% and 5% from 22 September 2026.",
             "panels": [{"title": "Rate, %", "unit": "%", "zero": True, "decimals": 2, "series": [
                 {"name": "Held 365 days or less", "short": "Short-term", "values": st, "c": 2, "step": True},
                 {"name": "Held more than 365 days", "short": "Long-term", "values": lt, "c": 1, "step": True}]}]},
            ["From", "Long-term", "Short-term"], [["Before FY 2076/77", "7.5%", "7.5%"], ["FY 2076/77 (July 2019)", "5%", "5%"], ["FY 2078/79 (July 2021)", "5%", "7.5%"], ["FY 2083/84 (July 2026)", "7.5%", "10%"], ["22 September 2026", "3.75%", "5%"]],
            "Source: the rate table in this lesson. Monthly readings; the September 2026 cut shows from October.",
            legend=[("Short-term", 2), ("Long-term", 1)])
        wacc = cards(
            "Worked example: Standard Chartered bought three times",
            "WACC = everything paid, including commission, SEBON fee and DP charge ÷ shares.",
            [("100 shares at Rs 600", "Rs 60,227.83", "commission 0.33%, fee, shared DP charge"),
             ("20 shares at Rs 610", "Rs 12,249.92", "commission 0.36%"),
             ("1,000 shares at Rs 620", "Rs 622,040", "commission 0.31%"),
             ("WACC", "Rs 620.11", "Rs 694,517.75 ÷ 1,120")])
        bonus = figure(
            "A 10% bonus lowers your average cost and raises your taxable gain",
            "1,000 shares at an average of Rs 500, then 100 bonus shares entered at Rs 100. Rs per share.",
            {"type": "hbars", "categories": ["Average cost (WACC), before the bonus", "Average cost (WACC), after the bonus", "Taxable gain at Rs 700, before", "Taxable gain at Rs 700, after"], "values": [500, 463.64, 200, 236.36], "colors": [9, 1, 9, 2], "unit": "", "decimals": 2,
             "alt": "Average cost falls from Rs 500 to Rs 463.64; the taxable gain on a Rs 700 sale rises from Rs 200 to Rs 236.36 a share."},
            ["", "Before bonus", "After bonus"], [["Shares", "1,000", "1,100"], ["Pool", "Rs 500,000", "Rs 510,000"], ["WACC", "Rs 500.00", "Rs 463.64"], ["Taxable gain per share at Rs 700", "Rs 200.00", "Rs 236.36"]],
            "Source: the worked example in this lesson. The bonus moves tax to later; it does not remove it.")
        settle = flow(
            "After you click \"sell\": the T+2 timeline",
            "Do the EDIS approval and the WACC check in the same Meroshare session.",
            [("Day T", "Trade on NEPSE."),
             ("T+1, by 9 PM", "Approve EDIS in Meroshare, or pay a 20% penalty on the sale amount."),
             ("T+2", "Settlement: WACC taken, fees deducted, rate chosen by holding period."),
             ("Same day", "Tax withheld and sent to the IRD through CDSC; the rest reaches your bank.")])
        edis = figure(
            "The EDIS penalty dwarfs the tax",
            "A Rs 2 lakh sale with a Rs 20,000 profit, held under a year. Rupees.",
            {"type": "hbars", "categories": ["Capital gains tax at 5%", "Missed EDIS deadline: 20% penalty"], "values": [1000, 40000], "colors": [1, 2], "unit": "", "decimals": 0,
             "alt": "Tax of Rs 1,000 against a Rs 40,000 penalty."},
            ["Item", "Rs"], [["Sale amount", "2,00,000"], ["Profit", "20,000"], ["Tax at 5% of profit", "1,000"], ["Penalty at 20% of sale amount", "40,000"]],
            "Source: the example in this lesson.")
        sunita = cards(
            "Sunita's sale: one average cost, separate clocks",
            "600 shares sold at Rs 650 in late Ashwin 2083, after the September 2026 cut.",
            [("Pooled WACC", "About Rs 421", "Rs 5.82 lakh ÷ 1,380 shares"),
             ("Shares matched", "Oldest first", "from Kartik 2081, about 23 months: long-term"),
             ("Gain", "About Rs 1.36 lakh", "≈ (650 − fees − 421) × 600"),
             ("Tax at 3.75%", "About Rs 5,100", "withheld at settlement")])
        return "ch-35-capital-gains-tax.html", [
            ("cv-35-now", H3("Unlisted shares are different"), "before", now),
            ("cv-35-hist", H3("What the gap is worth now"), "before", hist),
            ("cv-35-wacc", H2("35.4"), "before", wacc),
            ("cv-35-bonus", H3("Bonus shares start their own clock"), "before", bonus),
            ("cv-35-settle", H3("The EDIS deadline: the bigger danger"), "before", settle),
            ("cv-35-edis", H3("Institutions: same deduction, different ending"), "before", edis),
            ("cv-35-sunita", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", sunita),
        ]

    # ------------------------------------------------------------ Chapter 36
    def ch36():
        lak = cards(
            "Lakshmi's dividend, step by step",
            "A 10% dividend on 200 shares of Rs 100 face value.",
            [("Gross dividend", "Rs 2,000", "10% × Rs 100 × 200"),
             ("Withheld (5%)", "Rs 100", "sent to the IRD against her PAN"),
             ("Paid to her bank", "Rs 1,900", "95% of the gross"),
             ("Anything more to pay?", "No", "final for a resident individual")])
        slab = figure(
            "Why final withholding matters: tax on Rs 6 lakh of dividends",
            "The same Rs 6 lakh taxed at the flat 5% against two of the higher income-tax slab rates. Rupees.",
            {"type": "hbars", "categories": ["As dividends (5% final)", "Taxed at a 20% slab", "Taxed at a 30% slab"], "values": [30000, 120000, 180000], "colors": [1, 9, 2], "unit": "", "decimals": 0,
             "alt": "Rs 30,000 at 5% against Rs 1.2 lakh at 20% and Rs 1.8 lakh at 30%."},
            ["Treatment", "Tax on Rs 6 lakh"], [["Dividends, 5% final (Section 92)", "Rs 30,000"], ["Taxed at a 20% slab", "Rs 1,20,000"], ["Taxed at a 30% slab", "Rs 1,80,000"]],
            "Source: arithmetic for the case in this lesson. Which slab applies depends on total income; this shows the size of the difference.")
        bon = cards(
            "Reading a bonus notice: the cash part is tax money",
            "Companies declare a small cash dividend equal to 5% of the whole distribution.",
            [("Citizens Bank", "3.80% + 0.20%", "5% of 4.00 = 0.20"),
             ("Laxmi Sunrise Bank", "5% + 0.26%", "5% of 5.26 ≈ 0.26"),
             ("The rule", "Cash = bonus ÷ 0.95 × 5%", "so the cash covers the tax"),
             ("Your cost per bonus share", "Rs 100", "the face value already taxed")])
        yields = figure(
            "Compare after tax, not before",
            "What you keep, percent a year. Market rates are quoted before tax.",
            {"type": "hbars", "categories": ["Bank debenture, 11% coupon", "Private loan at 14%, taxed at a 30% slab", "Private loan at 14%, taxed at 39%", "Fixed deposit at 9%"], "values": [10.34, 9.8, 8.54, 8.46], "colors": [1, 9, 2, 1], "unit": "%", "decimals": 2,
             "alt": "Debenture 10.34% after tax; private loan 9.80% or 8.54% depending on slab; fixed deposit 8.46%."},
            ["Income", "Before tax", "Tax", "After tax"], [["Debenture coupon", "11%", "6% final", "10.34%"], ["Fixed deposit", "9%", "6% final", "8.46%"], ["Private loan", "14%", "slab rate, self-reported", "9.80% at 30%; 8.54% at 39%"], ["Dividend of \"25 percent\"", "Rs 25 a share", "5% final", "Rs 23.75 a share"]],
            "Source: arithmetic with the rates in this chapter. The private loan also carries far more risk of not being repaid.")
        who = compare(
            "The same deduction, three different endings",
            "A TDS certificate means little until you know who received the money.",
            [("Resident individual", [("Dividend", "5%, final (Section 92)"), ("Interest", "6%, final (Section 92)")], ""),
             ("Company receiving dividends", [("Dividend", "Excluded from income (Section 53(3)); the 5% is the last tax"), ("Interest", "—")], ""),
             ("Company receiving interest", [("Dividend", "—"), ("Interest", "15% withheld as a credit; taxed at 25% (30% for banks and insurers)")], "")])
        check = flow(
            "A once-a-year check after mid-July",
            "Usually the error is in your expectation; occasionally a small company errs.",
            [("1. Meroshare statement", "Dividends and bonus shares by company."),
             ("2. Bank statement", "Each cash dividend = 95% of the declared gross."),
             ("3. Interest certificates", "Each credit net of 6%."),
             ("4. PAN", "Linked to your demat and bank accounts, so TDS lands in your name.")])
        return "ch-36-dividend-interest-tax.html", [
            ("cv-36-lak", H2("36.2"), "before", lak),
            ("cv-36-slab", H3("The narrow exception"), "before", slab),
            ("cv-36-bon", H3("Why this tax matters years later"), "before", bon),
            ("cv-36-yields", H2("36.5"), "before", yields),
            ("cv-36-who", H3("What this means for a Nepali household"), "before", who),
            ("cv-36-check", H3("Do not mix this up with capital gains tax"), "before", check),
        ]

    # ------------------------------------------------------------ Chapter 37
    def ch37():
        doors = compare(
            "Two different doors into your holding",
            "Like goats from the cooperative's herd, or goats bought with your own savings.",
            [("Rights share", [("What happens", "You buy new shares with your own cash"), ("Tax when issued", "None"), ("Your cost", "Price paid plus charges"), ("Tax when sold", "On the gain over your cost")], ""),
             ("Bonus share", [("What happens", "Reserves become shares; you pay nothing"), ("Tax when issued", "5%, treated as a dividend"), ("Your cost", "Rs 100 face value, already taxed"), ("Tax when sold", "On the gain over your cost")], "")])
        steps = figure(
            "Himal Hydro: how each event moves the average cost",
            "WACC after each event, Rs per share (an invented company).",
            {"type": "bars", "categories": ["Purchase", "Rights", "Bonus", "Top-up"], "values": [401.51, 301.04, 282.76, 329.95], "colors": [9, 1, 1, 2], "unit": "", "decimals": 2,
             "alt": "WACC Rs 401.51 after the first purchase, Rs 301.04 after rights, Rs 282.76 after the bonus, Rs 329.95 after the second purchase."},
            ["Event", "Shares added", "Cost added (Rs)", "Total shares", "Total cost (Rs)", "WACC (Rs)"],
            [["200 at Rs 400 + Rs 301 charges", "200", "80,301", "200", "80,301", "401.51"], ["Rights 1:2 at Rs 100 + Rs 10", "100", "10,010", "300", "90,311", "301.04"], ["Bonus 10% at Rs 100", "30", "3,000", "330", "93,311", "282.76"], ["70 at Rs 550 + about Rs 169", "70", "38,669", "400", "131,980", "329.95"]],
            "Source: the worked example in this lesson.")
        gain = figure(
            "Face value or zero: the same sale, two taxable gains",
            "100 bonus shares sold at Rs 620. Taxable gain, rupees.",
            {"type": "bars", "categories": ["Face-value cost", "Zero cost"], "values": [52000, 62000], "colors": [1, 2], "unit": "", "decimals": 0,
             "alt": "Taxable gain Rs 52,000 with a Rs 100 cost against Rs 62,000 with a zero cost."},
            ["", "Face-value cost", "Zero cost"], [["Sale proceeds", "Rs 62,000", "Rs 62,000"], ["Cost", "Rs 10,000", "Rs 0"], ["Taxable gain", "Rs 52,000", "Rs 62,000"], ["Tax already paid when issued", "about Rs 526 (100 × 100 ÷ 0.95 × 5%)", "about Rs 526"]],
            "Source: the Sagarmatha Hydro case in this lesson. The Rs 10,000 difference is value already taxed as a dividend.")
        hist = timeline(
            "The bonus-cost question keeps coming back",
            "Why you should check your own records after every bonus.",
            [("Before 2018", "Brokers used an \"average base price\" from market data."),
             ("Jestha 2075 (June 2018)", "IRD directs face value as the cost of bonus and rights shares."),
             ("Within days", "Investor protests and trading disruption; the directive is postponed and a task force formed."),
             ("Today", "Broker systems still differ; some show bonus shares at zero cost.")])
        renounce = cards(
            "Rights: the cost of what you do",
            "Your three (sometimes four) choices with a rights entitlement.",
            [("Subscribe", "Cost Rs 100.04", "250 shares: (Rs 25,000 + Rs 10) ÷ 250"),
             ("Let it lapse", "No tax", "but your share of the company shrinks"),
             ("Renounce for money", "All of it is gain", "the right cost you nothing"),
             ("Trade on NEPSE", "Not yet", "a SEBON proposal of 19 November 2026")])
        keep = flow(
            "Records to keep for every rights and bonus event",
            "If the wrong number is used at sale, you, not the broker, bear the cost.",
            [("Rights: bank or ASBA debit", "Proves the cash paid."),
             ("Bonus: AGM or board resolution", "Confirms the ratio and face value."),
             ("Bonus: TDS record", "Proves the face value was already taxed."),
             ("Every year before mid-July", "Rebuild your WACC by hand and compare with Meroshare.")])
        return "ch-37-rights-bonus-tax.html", [
            ("cv-37-doors", H2("37.2"), "before", doors),
            ("cv-37-renounce", H2("37.3"), "before", renounce),
            ("cv-37-gain", H2("37.4"), "before", gain),
            ("cv-37-steps", H2("37.5"), "before", steps),
            ("cv-37-hist", H3("The rate has moved twice in 2026"), "before", hist),
            ("cv-37-keep", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", keep),
        ]

    # ------------------------------------------------------------ Chapter 38
    def ch38():
        cliff = figure(
            "The 365-day cliff: selling on day 340 or day 366",
            "Tax on a Rs 8 lakh gain from 2,000 bank shares bought in one go. Rupees.",
            {"type": "bars", "categories": ["Day 340: 5%", "After day 365: 3.75%"], "values": [40000, 30000], "colors": [2, 1], "unit": "", "decimals": 0,
             "alt": "Rs 40,000 tax selling on day 340 against Rs 30,000 after day 365."},
            ["When", "Rate", "Tax"], [["Day 340", "5%", "Rs 40,000"], ["After day 365 (26+ more days)", "3.75%", "Rs 30,000"], ["Saving", "1.25 points", "Rs 10,000"]],
            "Source: the case in this lesson. Count from settlement dates; waiting only makes sense if the investment case still holds.")
        loss = lanes(
            "Two toll booths: why NEPSE does not net your losses",
            "Tax is withheld company by company, sale by sale.",
            [("Company A, sold at a loss", chip("neutral", "No tax"), ["The loss does not reduce tax on any other sale"], "Keep the contract note; any later claim is yours to prove."),
             ("Company B, sold at a gain", chip("watch", "Taxed in full"), ["The broker withholds on B's whole gain the same day"], "No automatic offset, unlike India, the US or the UK.")])
        comm = cards(
            "The commercial-investor line: the IRD's own example",
            "Rs 30 lakh earned from share sales in a year, at the 5% rate then in force.",
            [("Capital gains tax", "Rs 1.5 lakh", "5% of Rs 30 lakh, withheld"),
             ("Non-commercial investor", "Nothing more", "on the remaining Rs 28.5 lakh"),
             ("Commercial investor", "Slab-rate tax", "on top, on the remainder"),
             ("Where the line is", "No number", "frequency, scale, time and set-up decide")])
        assoc = flow(
            "Moving risen shares to a relative does not avoid tax",
            "Section 45: a transfer between associated persons is treated as a sale at market value.",
            [("BO-to-BO transfer to a spouse or child", "No cash changes hands."),
             ("Treated as a sale at market value", "On the day of transfer."),
             ("Tax on the whole built-up gain", "Charged to the giver."),
             ("Receiver's cost resets", "To that day's market value.")],
            "Gift cash before investing instead: cash has no built-up gain.")
        fund = compare(
            "Owning shares directly or through a mutual fund",
            "The fund's advantage is the exemption on internal trading, not \"no tax\".",
            [("Direct shares", [("Internal trading", "Taxed on every sale"), ("Income while holding", "5% final on dividends"), ("Exit", "3.75% or 5% by holding period")], ""),
             ("Mutual fund units", [("Internal trading", "Exempt at fund level (Section 10)"), ("Income while holding", "5% withheld on distributions (15% for institutions)"), ("Exit", "3.75% or 5% on your unit sale")], "")])
        plan = flow(
            "Lawful tax planning on NEPSE comes down to three levers",
            "Rates are flat and final, so deduction-hunting has little to work on.",
            [("Timing", "Cross 365 days when the investment case still holds; follow the Jestha budget."),
             ("Records", "Contract notes, allotments, TDS records, the yearly Meroshare report."),
             ("Structure", "Each person's own money in their own BOID; funds for broad exposure.")])
        return "ch-38-tax-planning.html", [
            ("cv-38-plan", H3("Two features everything else rests on"), "before", plan),
            ("cv-38-cliff", H3("Do not let the tax tail wag the dog"), "before", cliff),
            ("cv-38-loss", H3("Losses are not worthless — but you must do the work"), "before", loss),
            ("cv-38-comm", H3("There is no simple number"), "before", comm),
            ("cv-38-assoc", H3("Keep the two goals separate"), "before", assoc),
            ("cv-38-fund", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", fund),
        ]

    return [ch35, ch36, ch37, ch38]
