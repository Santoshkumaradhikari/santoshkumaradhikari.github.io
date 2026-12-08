"""Part IX visuals (Chapters 45-49: valuation), used by build-chapter-visuals.py.

Every number is taken from the chapter text; the worked examples are imaginary companies and say so.
"""


def build(V):
    cards, flow, figure, compare = V.cards, V.flow, V.figure, V.compare

    def H2(n):
        return f'  <h2 id="lesson-{n.replace(".", "-")}-'

    def H3(t):
        return f"  <h3>{t}</h3>"

    def ch45():
        lenses = compare(
            "Four lenses, and where each fits on NEPSE",
            "Lessons 45.4 and 45.5: match the method to the business.",
            [("DCF", [("Best for", "Steady cash businesses; hydropower over its licence life"), ("Watch", "The discount rate and terminal value")], ""),
             ("Comparables", [("Best for", "A quick check against true peers"), ("Watch", "Thin, mood-driven NEPSE peer prices")], ""),
             ("Dividend discount", [("Best for", "Banks and mature payers — Nepal's dividend culture"), ("Watch", "Bonus shares and NRB's payout rules")], ""),
             ("Book value / NAV", [("Best for", "Banks, insurers, closed-end funds"), ("Watch", "Old historical cost in hydropower and hotels")], "")])
        return "ch-45-philosophy-valuation.html", [
            ("cv-45-lenses", H2("45.5"), "before", lenses),
        ]

    def ch46():
        coe = cards(
            "Cost of equity, Nepal's way",
            "Lesson 46.3: take Nepal's default spread off the rupee yield, then add Nepal's premium times beta. Illustrative inputs.",
            [("Long-term rupee yield", "7.0%", "smoothed, multi-quarter"),
             ("Less default spread", "−3.06", "Ba3; already inside the rupee yield"),
             ("Riskless rupee rate", "≈3.9%", "7.0 − 3.06"),
             ("Nepal premium", "8.89%", "mature 4.23 + country 4.65"),
             ("Beta 1.0", "≈12.8%", "beta 0.8 ≈ 11%; beta 1.3 ≈ 15.5%"),
             ("What NEPSE prices imply", "7–8%", "median bank, November 2026 (Chapter 13)")])
        parts = figure(
            "Where Himalaya Foods' value comes from",
            "Present value of each part at an 11% cost of equity, NPR crore. Imaginary company.",
            {"type": "hbars", "categories": ["Year 1", "Year 2", "Year 3", "Year 4", "Year 5", "Terminal value (after Year 5)"],
             "values": [10.81, 12.17, 13.16, 13.17, 12.46, 185.16], "colors": [1, 1, 1, 1, 1, 2], "unit": "", "decimals": 2,
             "alt": "Five forecast years add NPR 61.78 crore; the terminal value adds NPR 185.16 crore, about 75% of the NPR 246.94 crore total."},
            ["Part", "Present value (NPR crore)"], [["Years 1–5", "61.78"], ["Terminal value", "185.16"], ["Total", "246.94 (NPR 82.30 a share)"]],
            "Source: the worked example in Lesson 46.5.")
        sens = figure(
            "One company, many values",
            "Himalaya Foods' value per share (NPR) at three discount rates, with 4% terminal growth; the table below adds 2% and 6%.",
            {"type": "bars", "categories": ["9%", "11% (base)", "13%"], "values": [116.4, 82.3, 63.4], "colors": [9, 1, 9], "unit": "", "decimals": 1,
             "alt": "NPR 116.4 at 9%, 82.3 at 11% and 63.4 at 13%."},
            ["Discount rate", "g 2%", "g 4%", "g 6%"], [["9%", "88.1", "116.4", "182.5"], ["11%", "67.7", "82.3", "108.7"], ["13%", "54.7", "63.4", "77.0"]],
            "Source: the sensitivity table in Lesson 46.6. Four points on each rate move the answer from about NPR 55 to 183.")
        return "ch-46-dcf-valuation.html", [
            ("cv-46-coe", H3("When you use FCFF: WACC"), "before", coe),
            ("cv-46-parts", H3("What to notice"), "before", parts),
            ("cv-46-sens", H3("The spread is striking"), "before", sens),
        ]

    def ch47():
        jpb = cards(
            "Worked example: a bank's justified P/B",
            "Justified P/B = (ROE − g) ÷ (Ke − g), with the book's working cost of equity and a growth rate inside Nepal's 4–6% range.",
            [("Sustainable ROE", "16%", "what the bank earns on its equity"),
             ("Long-run growth", "5%", "at or below nominal GDP"),
             ("Cost of equity", "12%", "this book's working rate"),
             ("Justified P/B", "≈1.57×", "(16 − 5) ÷ (12 − 5)"),
             ("If it trades at", "2.0×", "the market assumes more ROE, more growth or less risk")])
        return "ch-47-relative-valuation-comps.html", [
            ("cv-47-jpb", H3("Why some banks trade at 2.5x and others at 0.9x"), "before", jpb),
        ]

    def ch48():
        ends = figure(
            "Give a hydropower plant an end date",
            "Trishuli Ridge Hydropower (imaginary), value per share at 13%: the same first five years, two different endings.",
            {"type": "hbars", "categories": ["6% growth forever (wrong)", "Flat, ends with the PPA (year 30)"],
             "values": [174.48, 110.80], "colors": [2, 1], "unit": "", "decimals": 2,
             "alt": "Rs 174.48 if dividends grow forever, Rs 110.80 if they stop growing and end with the PPA: about 57% more under the wrong assumption."},
            ["Ending assumed", "Value per share (Rs)"], [["6% growth forever", "174.48"], ["Flat to year 30, then nothing", "110.80"]],
            "Source: Lesson 48.5. Years 1–5 are worth Rs 43.69 either way.")
        gordon = cards(
            "Gordon growth: the Himalayan Ridge Bank example",
            "Imaginary bank. Value = next year's dividend ÷ (required return − growth).",
            [("Next year's dividend", "Rs 15", "D1"),
             ("Required return", "12%", "the book's working rate"),
             ("Growth forever", "5%", "inside Nepal's 4–6% range"),
             ("Value per share", "Rs 214.29", "15 ÷ (0.12 − 0.05)")])
        return "ch-48-dividend-discount-model.html", [
            ("cv-48-gordon", H2("48.2"), "before", gordon),
            ("cv-48-ends", H2("48.6"), "before", ends),
        ]

    def ch49():
        pb = figure(
            "Price-to-book against justified P/B",
            "Illustrative banks from the table above, at a 12% cost of equity and 5% growth.",
            {"type": "hbars", "categories": ["Bank A: market", "Bank A: justified (ROE 18%)", "Bank B: market", "Bank B: justified (ROE 11%)"],
             "values": [2.72, 1.86, 1.40, 0.86], "colors": [2, 1, 2, 1], "unit": "×", "decimals": 2,
             "alt": "Bank A trades at 2.72 times book against a justified 1.86; Bank B at 1.40 against 0.86."},
            ["Bank", "Market P/B", "Justified P/B"], [["Bank A (ROE 18%)", "2.72×", "≈1.9×"], ["Bank B (ROE 11%)", "1.40×", "≈0.9×"]],
            "Source: the second table in Lesson 49.6. Justified P/B = (ROE − 5%) ÷ (12% − 5%).")
        return "ch-49-book-value-nav.html", [
            ("cv-49-pb", H3("How Sure Are We? Sorting the Claims in This Chapter"), "before", pb),
        ]

    return [ch45, ch46, ch47, ch48, ch49]
