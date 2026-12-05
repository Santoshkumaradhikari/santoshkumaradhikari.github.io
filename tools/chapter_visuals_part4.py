"""Part IV visuals (Chapters 19-23: governance), used by build-chapter-visuals.py.

Every number here is taken from the chapter text; worked examples with imaginary
numbers say so.
"""


def build(V):
    cards, flow, figure, donut, compare = V.cards, V.flow, V.figure, V.donut, V.compare
    scale, lanes, timeline, decide, chip = V.scale, V.lanes, V.timeline, V.decide, V.chip

    # ------------------------------------------------------------ Chapter 19
    def ch19():
        types = compare(
            "Two kinds of agency risk",
            "Who might use the company for themselves, and at whose cost.",
            [("Type I: big, widely owned markets", [("Owners", "Millions of small shareholders"), ("Who controls", "Hired managers"), ("The worry", "Managers run the company for themselves"), ("Board question", "Is it independent of the managers?")], ""),
             ("Type II: the usual NEPSE case", [("Owners", "A promoter family plus small public holders"), ("Who controls", "The controlling owners"), ("The worry", "Owners take value from small shareholders"), ("Board question", "Is it independent of the controlling owners?")], "Like the eldest brother holding the joint family's cash box.")])
        layers = flow(
            "Four layers of rules",
            "Every listed company sits under the first three; banks and financial institutions add the fourth.",
            [("Companies Act, 2063", "The basic law for all companies: boards, audit committees, directors' shareholdings."),
             ("Securities Act, 2063", "The law for shares and the market; gives SEBON its powers; bans insider trading."),
             ("SEBON's governance directive, 2074", "Four-year board terms, chair and CEO separate, no loans to directors' families."),
             ("NRB rules under BAFIA, 2073 (banks only)", "Qualifications, supervision and real penalties: often the strongest layer.")])
        board = cards(
            "The Companies Act's numbers",
            "Rules for a public company; banks also follow BAFIA.",
            [("Board size", "3–11", "directors (banks: 5–7 under BAFIA)"),
             ("Independent directors", "1 or 2", "one on a board of seven or fewer; two on a larger board (Section 86)"),
             ("Audit committee", "3 or more", "if paid-up capital is Rs 30 million or more (Section 164)"),
             ("Directors' shares", "Reported", "passed to the exchange and published (Section 100)")])
        nic = timeline(
            "NIC Asia Bank, 2025: governance failure at a big bank",
            "The steps as reported; a case of NRB's extra layer at work.",
            [("January 2025", "NRB's supervision report: higher interest for directors and linked parties, backdated deposits, breaches of loan-classification rules. CEO, chairman and two directors warned."),
             ("Later in 2025", "A follow-up report says the bank had not fully complied."),
             ("17 September 2025", "The chief executive resigns, about a year before his term ends.")])
        eps = timeline(
            "When the rules did not bite in time",
            "Three Nepali episodes from this lesson.",
            [("2009–2011", "Bank and finance-company crisis: more than 200 institutions by 2011; fixed-asset lending above 70% of commercial-bank loans at the peak."),
             ("2024", "Cooperative collapse: a parliamentary probe finds about 40 cooperatives misused roughly Rs 87 arba."),
             ("2025", "NIC Asia Bank: NRB warnings, then the CEO's resignation.")])
        check = flow(
            "The annual-report governance checklist",
            "Eight checks, in the same order, for every company, every year.",
            [("1. Board independence", "In substance: surnames, addresses, past business."),
             ("2. Audit committee", "Did it describe real work?"),
             ("3. Related parties", "Named counterparties and amounts, or vague totals?"),
             ("4. Terms and roles", "Chair and CEO separate; the same circle rotating?"),
             ("5. Directors' dealings", "Net buyers or sellers; trades before news?"),
             ("6. Regulatory history", "Any NRB or SEBON action?"),
             ("7. The auditor", "Tenure and any qualified or emphasis paragraphs."),
             ("8. Dividends vs profits", "A lasting gap with no stated reason?")])
        use = cards(
            "Use the governance reading twice",
            "Pay less and hold less when governance is weak.",
            [("Price", "Lower multiple", "profits are less likely to reach you"),
             ("Size", "Smaller position", "a sudden governance loss is more likely"),
             ("Canon Score", "15 of 100", "points for Governance and Promoter Behaviour"),
             ("Hard limit", "Below 5 → 54", "a governance total under 5 caps the whole score at 54")])
        return "ch-19-governance-landscape.html", [
            ("cv-19-types", '  <h2 id="lesson-19-2-', "before", types),
            ("cv-19-layers", "  <h3>What the Companies Act requires</h3>", "before", layers),
            ("cv-19-board", "  <h3>The Securities Act and SEBON's governance directive</h3>", "before", board),
            ("cv-19-nic", '  <h2 id="lesson-19-4-', "before", nic),
            ("cv-19-episodes", "  <h3>Insider trading and leaked news</h3>", "before", eps),
            ("cv-19-check", '  <h2 id="lesson-19-6-', "before", check),
            ("cv-19-use", "  <h3>Keep re-checking</h3>", "before", use),
        ]

    # ------------------------------------------------------------ Chapter 20
    def ch20():
        lock = timeline(
            "When promoter shares can be sold, and the notices that come first",
            "Rules as described in Chapters 9, 13 and this chapter.",
            [("Most companies", "Locked for 3 years from IPO allotment (Securities Registration and Issue Regulation, 2073)."),
             ("Hydropower", "As set in the prospectus; recent listings show 3 years from public allotment."),
             ("Banks and financial institutions", "No sale for at least 5 years from the start of operations; large transfers need NRB approval."),
             ("30 days before lock-in ends", "The company must announce it."),
             ("Before selling 15% or more", "Promoters give 5 trading days' notice (since October 2026).")])
        split = compare(
            "When promoter and small-shareholder interests line up, and when they split",
            "Start from incentives, not morals.",
            [("They line up", [("Stake", "Large, locked and hard to sell"), ("Horizon", "Decades; the family name is on it"), ("Result", "Small holders ride with a committed owner")], ""),
             ("They split", [("Related parties", "Company business steered to the promoter's other firms"), ("Management", "CEO rewarded for loyalty"), ("Pledging", "Shares pawned for a personal loan; a lender can sell")], "")])
        rights = figure(
            "How a 1-for-1 rights issue can shift control",
            "Imaginary company: promoters 51%, public 49%. Promoters take all their rights; the public takes only half, and the rest is auctioned.",
            {"type": "bars", "categories": ["Before", "Outsiders buy", "Promoters buy"], "values": [51, 51, 63.3], "colors": [9, 1, 2], "unit": "%", "decimals": 1,
             "alt": "Promoter share 51% before; still 51% if outsiders buy the auctioned shares; 63.3% if promoters buy them."},
            ["Case", "Promoter shares (of 100 before, 200 after)", "Promoter share"], [["Before", "51 of 100", "51%"], ["Outsiders buy the 24.5 auctioned shares", "102 of 200", "51%"], ["Promoters buy them", "126.5 of 200", "63.3%"], ["A public holder who did not subscribe", "1% before", "0.5% after"]],
            "Source: arithmetic for an imaginary company. The auction is open to everyone (Chapter 15); check the shareholding report to see who actually bought.")
        ncc = timeline(
            "Nepal Credit and Commerce Bank, 2014: when promoter groups fight",
            "A board deadlock that ended in an NRB takeover.",
            [("Late 2013 – early 2014", "Two promoter factions, one holding 51%, clash; the board cannot meet for three months."),
             ("4 February 2014", "NRB suspends the board and puts a three-member NRB team in charge."),
             ("The order", "Raise paid-up capital to Rs 2 billion.")])
        sig = lanes(
            "Promoter trades: weigh buying more than selling",
            "Insiders sell for many reasons but buy for one (Josef Lakonishok and Inmoo Lee, 2001).",
            [("Weigh heavily", chip("good", "Buying"), ["Market purchases or approved transfers; full take-up of rights; a stake that is steady or rising"], "Confidence at today's price."),
             ("Ask why", chip("watch", "Selling"), ["OTC sales with no stated reason; large or repeated sales; sales just before bad news; heavy selling right after lock-in ends"], "Often a cash need, sometimes a warning.")])
        flags = decide(
            "The three red flags in this lesson",
            "Each one is hard to see; treat a credible sign as a serious warning.",
            [("<strong>Promoter shares pledged against personal debt</strong>", chip("bad", "Most dangerous"), "A lender can sell whatever the company's results; often seen only as unexplained selling."),
             ("<strong>Promoter shares sold far below recent deals</strong>", chip("watch", "Ask who and why"), "A distressed sale, or a cheap transfer inside the group."),
             ("<strong>Related-party contracts with no price check</strong>", chip("watch", "Discount profits"), "No tendering, market comparison or independent review mentioned.")],
            "In the Canon Score, 0 of 6 on the pledging check caps the total at 54 (Chapter 64).")
        return "ch-20-promoter-behaviour.html", [
            ("cv-20-lock", "  <h3>Weak enforcement and patchy information</h3>", "before", lock),
            ("cv-20-split", "  <h3>Rights issues: where the split becomes measurable</h3>", "before", split),
            ("cv-20-rights", '  <h2 id="lesson-20-3-', "before", rights),
            ("cv-20-ncc", "  <h3>Timing a rights issue</h3>", "before", ncc),
            ("cv-20-signals", '  <h2 id="lesson-20-5-', "before", sig),
            ("cv-20-flags", '  <h2 id="lesson-20-6-', "before", flags),
        ]

    # ------------------------------------------------------------ Chapter 21
    def ch21():
        law = flow(
            "Nepal's insider-trading law in four sections",
            "Securities Act, 2063.",
            [("Section 91", "Dealing, or causing others to deal, on unpublished price-sensitive information; or passing it on."),
             ("Section 92", "Who is deemed to have it: insiders, professional advisers, and anyone in contact with either."),
             ("Section 93", "When information counts as public, for example once published under exchange rules."),
             ("Section 101", "Fine equal to the amount involved, up to one year in prison, or both.")])
        pen = compare(
            "The law in force against the 2024 bill",
            "This book could not confirm that the bill became law; treat the 2063 Act as in force.",
            [("Securities Act, 2063 (in force)", [("Fine", "Equal to the amount in controversy"), ("Prison", "Up to 1 year"), ("Hand back gains", "Not stated"), ("Bank records", "No special power")], ""),
             ("2024 amendment bill (not confirmed)", [("Fine", "Reportedly up to Rs 3 crore"), ("Prison", "Up to 3 years"), ("Hand back gains", "Yes (disgorgement)"), ("Bank records", "SEBON could ask NRB")], "")])
        cases = timeline(
            "Cases and steps, one at a time",
            "Dated episodes from this lesson.",
            [("September 2021", "Sarbottam Cement: SEBON chairman suspended, NEPSE CEO resigns over shares held through relatives."),
             ("March 2023", "Ridi Power chairman charged; Rs 32.3 million sought (the gain alleged), plus jail."),
             ("April 2023", "Nepal Hydro Developer's former chairman fined Rs 75,000 and barred as a director for 10 years."),
             ("August 2024", "Securities (First Amendment) Bill registered."),
             ("December 2024", "SEBON probes trading in Karnali Development Bank."),
             ("September 2025", "House dissolved; about 30 bills lapse. The bill's fate is unconfirmed."),
             ("FY 2026/27", "SEBON plans AI-based market surveillance.")])
        roads = lanes(
            "Three roads for inside information",
            "How unpublished news travels on NEPSE.",
            [("Promoters and the board", chip("watch", "First to know"), ["Unaudited figures, board minutes and regulator letters"], "Known weeks or months before the market."),
             ("Brokers", chip("watch", "See the orders"), ["Which accounts are buying, before any news explains why"], "Covered by Section 92's third group."),
             ("Tips and social media", chip("bad", "Last and loudest"), ["Facebook, Viber, Telegram and TikTok; cropped 'screenshots'; 15–25% rumour moves"], "By now the source cannot be traced.")])
        rum = cards(
            "Worked example: why the last buyer of a rumour loses",
            "Imaginary share. A rise and a fall of the same rupees are not the same percentage.",
            [("Before the rumour", "Rs 500", "quiet trading"),
             ("Rumour spike", "Rs 600", "+20% in a few days"),
             ("No news comes", "Rs 500", "back in one panicky session"),
             ("Bought at the top", "−16.7%", "Rs 100 ÷ Rs 600")])
        defend = flow(
            "Your defence is behaviour, not information",
            "Six habits from this lesson.",
            [("Trade on published news only", "Board notices, AGM decisions, NEPSE and SEBON circulars."),
             ("Size for information risk", "Smaller positions in thin, promoter-heavy shares."),
             ("Do not chase unexplained moves", "Wait for the confirmed cause."),
             ("Use the calendar", "AGM season, results, lock-in expiries."),
             ("Avoid big bets on tiny floats", "That is where insiders do most damage."),
             ("Record and report", "SEBON does act on complaints.")])
        spikes = cards(
            "After a volume spike: 3,235 NEPSE cases",
            "Days when a share traded at least 5× its usual (median) day and jumped 5% or more, January 2015 to November 2026.",
            [("Cases", "3,235", "in 274 shares"),
             ("20 trading days later", "−0.5%", "median change from the spike day's close"),
             ("Lower than the spike close", "52%", "a coin toss"),
             ("Against the typical share", "−0.7 points", "same year, same 20 days")],
            '<p class="cv-flow-note">Source: volume-spikes-2015-2026.csv (NEPSE daily data). We cannot see the news behind each day, so these are unusual-trading days, not proven insider trades.</p>')
        return "ch-21-insider-trading.html", [
            ("cv-21-spikes", "The rule stands: wait for published facts.</p>\n", "after", spikes),
            ("cv-21-law", '  <h2 id="lesson-21-2-', "before", law),
            ("cv-21-penalty", "  <p>Even with tougher penalties", "before", pen),
            ("cv-21-cases", '  <h2 id="lesson-21-3-', "before", cases),
            ("cv-21-roads", '  <h2 id="lesson-21-4-', "before", roads),
            ("cv-21-rumour", '  <h2 id="lesson-21-5-', "before", rum),
            ("cv-21-defend", '  <h2 id="lesson-21-6-', "before", defend),
        ]

    # ------------------------------------------------------------ Chapter 22
    def ch22():
        web = cards(
            "Four names on your screen, one family behind them",
            "An imaginary portfolio, to show what a promoter map can reveal.",
            [("Commercial bank", "Family A", "largest promoter block"),
             ("Life insurer", "Family A", "through a family trust"),
             ("Hydropower company", "Family A", "promoter in the prospectus"),
             ("Trading company", "Family A", "same directors on the board")])
        circ = flow(
            "Circular financing: the same rupee counted twice",
            "A simplified chain. Each step can be legal and disclosed; together they inflate \"new capital\".",
            [("Company A (group bank)", "Lends Rs 10 crore to Company B."),
             ("Company B (group hydropower)", "Uses the loan to buy rights shares in Company C."),
             ("Company C (group insurer)", "Reports Rs 10 crore of fresh paid-up capital."),
             ("The result", "One rupee of credit appears as a loan at A and as capital at C.")],
            "Ask where promoters' \"full subscription\" money came from, and put the group's pledge disclosures side by side.")
        rules = timeline(
            "Rules on connected lending and holdings",
            "Some loosened, one fix unconfirmed, one system-level step.",
            [("2014", "Basel large-exposures standard: banks treat connected companies as one borrower."),
             ("August 2024", "BAFIA amendment proposes separating large bank shareholders from borrowing (the \"1 percent\" rule)."),
             ("September 2025", "House dissolved; the proposal's fate is unconfirmed."),
             ("8 October 2025", "NRB scraps the Rs 25 crore share-loan cap and cuts banks' minimum holding period for shares to six months."),
             ("November 2025", "D-SIB framework for the ten largest banks: up to 1% extra capital."),
             ("From 2027", "D-SIB extra capital phased in.")])
        steps = flow(
            "Seven steps before you buy a group company",
            "Turn the promoter map into a decision.",
            [("1. Name the group", "Family, trust or holding company."),
             ("2. List its companies", "Listed and unlisted; often five or more."),
             ("3. Read every related-party note", "Loans, guarantees, pledges between them."),
             ("4. Check pledges", "Is the lender inside the group?"),
             ("5. Find the weakest link", "Construction risk, bad loans, thin capital."),
             ("6. Trace the path to you", "Directors, loans, trust, margin calls."),
             ("7. Do not add up the parts", "The same money may be counted more than once.")])
        div = donut(
            "Five shares, three bets",
            "Imaginary portfolio of five equal holdings in five sectors. Grouped by promoter, three trace back to one family.",
            [("Family A (bank, insurer, hydropower)", 60, 2), ("Group B", 20, 1), ("Group C", 20, 3)], "60%", "in one family",
            ["Grouped by", "Largest single exposure"], [["NEPSE sector", "20% (five sectors × 20%)"], ["Promoter group", "60% (Family A)"]],
            "Source: an illustration of this lesson. Banks cap connected borrowers as one (Basel, 2014); cap your holdings by promoter group the same way.", decimals=0)
        return "ch-22-conglomerate-crossholdings.html", [
            ("cv-22-web", '  <h2 id="lesson-22-2-', "before", web),
            ("cv-22-circ", "  <h3>3. Overstated group value</h3>", "before", circ),
            ("cv-22-rules", '  <h2 id="lesson-22-5-', "before", rules),
            ("cv-22-steps", '  <h2 id="lesson-22-6-', "before", steps),
            ("cv-22-div", "  <h3>How Sure Are We?</h3>", "before", div),
        ]

    # ------------------------------------------------------------ Chapter 23
    def ch23():
        docs = flow(
            "The same five documents, every time",
            "A disclosure-buildable scorecard uses only what any investor can get.",
            [("Annual report", "Board, related parties, auditor's report, directors' pay."),
             ("AGM notice and minutes", "Board choices, dividends, rights issues."),
             ("SEBON governance report", "Board, risk management, internal controls in one format."),
             ("NEPSE disclosures", "Results, notices, promoter holdings."),
             ("Audited accounts", "The notes, the opinion, the dates.")])
        bands = scale(
            "Six rows, 0 to 2 each: the grade bands",
            "Total out of 12.",
            0, 12,
            [(1.5, "<b>D</b> 0–3", False, "down"), (5, "<b>C</b> 4–6", False, "down"), (8, "<b>B</b> 7–9", False, "down"), (11, "<b>A</b> 10–12", False, "down"), (9, "Bank X: <b>9</b>", True, "up")],
            ("← Serious red flags", "Strong disclosure →"),
            "A 2 on any row means no red flag was found in what was disclosed, not that the company is confirmed clean.")
        bx = figure(
            "Bank X, row by row",
            "An invented bank. Points out of 2 for each row; total 9 of 12, the top of band B.",
            {"type": "hbars", "categories": ["Board independence", "Related-party transparency", "Promoter trend", "Disclosure timeliness", "Dividend and rights history", "Audit"], "values": [1, 2, 2, 1, 2, 1], "colors": [2, 1, 1, 2, 1, 2], "unit": "", "decimals": 0,
             "alt": "Board 1, related parties 2, promoter trend 2, disclosure 1, dividends and rights 2, audit 1: total 9."},
            ["Row", "Points", "Why"], [["Board independence", "1", "One independent of seven; promoters dominate"], ["Related-party transparency", "2", "Itemised; audit committee reviewed"], ["Promoter trend", "2", "60% → 58%, from a required public issue"],
                                       ["Disclosure timeliness", "1", "One AGM about two months late, with a reason"], ["Dividend and rights history", "2", "Explained mix; par rights issue explained"], ["Audit", "1", "Third straight appointment; no rotation plan"], ["Total", "9", "Band B"]],
            "Source: the worked example in this lesson.")
        size = lanes(
            "Turning a grade into a decision",
            "Example rules. Set them before you score, not after.",
            [("A and B", chip("good", "Normal size"), ["Size on financial merits; re-score every year"], "Name the weaknesses to watch."),
             ("C", chip("watch", "Half size"), ["Cap at about half the size, or pay less: 1.3× book becomes 1.0–1.1×"], "A lower multiple is usually a fair discount."),
             ("D", chip("bad", "No new money"), ["No new buying; review existing holdings for exit"], "0 on both related parties and promoter trend: automatic pass.")])
        two = compare(
            "This scorecard and the Canon Score: two distances, same evidence",
            "Score each with its own rules; do not convert one into the other.",
            [("This chapter's scorecard", [("Scale", "6 rows × 0–2 = 12"), ("Output", "Grade A to D"), ("Use", "First reading; a site visit's rough notes"), ("Pledging", "Not scored")], ""),
             ("Canon Score, Chapter 64", [("Scale", "15 of 100 points: 6 + 5 + 4"), ("Output", "Points in the official score"), ("Use", "Official sizing (Chapters 64 and 66)"), ("Hard limit", "Governance below 5 caps the total at 54")], "")])
        return "ch-23-governance-scoring.html", [
            ("cv-23-docs", '  <h2 id="lesson-23-3-', "before", docs),
            ("cv-23-bands", '  <h2 id="lesson-23-4-', "before", bands),
            ("cv-23-bankx", '  <h2 id="lesson-23-5-', "before", bx),
            ("cv-23-size", '  <h2 id="lesson-23-6-', "before", size),
            ("cv-23-two", '  <h2 id="lesson-23-6-', "before", two),
        ]

    return [ch19, ch20, ch21, ch22, ch23]
