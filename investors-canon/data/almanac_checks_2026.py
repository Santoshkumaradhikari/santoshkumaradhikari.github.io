"""Small calculations behind Chapters 103, 104 and 106 (23 Dec 2026). Usage: python3 almanac_checks_2026.py
Index closes are those used elsewhere in the book (Chapters 0.3, 3, 7, 50 and 106) and NRB's mid-quarter readings (regime-test-data-2015-2026.csv).
"""
import csv, os, statistics as st
from datetime import date
H = os.path.dirname(os.path.abspath(__file__))
L = [("Aug 2008", date(2008, 8, 31), 1175), ("Jun 2011", date(2011, 6, 15), 292), ("27 Jul 2016", date(2016, 7, 27), 1881.45), ("3 Mar 2019", date(2019, 3, 3), 1100.58), ("18 Aug 2021", date(2021, 8, 18), 3198.60),
     ("25 Sep 2022", date(2022, 9, 25), 1815), ("29 Jul 2025", date(2025, 7, 29), 3002.07), ("22 Dec 2026", date(2026, 12, 22), 2568.75)]
print("1. Legs of the index (price only)")
for (a, d, x), (b, e, y) in zip(L, L[1:]): print(f"   {a} {x:,.0f} to {b} {y:,.0f}: {100*(y/x-1):+.0f}% in {(e-d).days/365.25:.1f} years")
r = (2568.75 / 1175) ** (365.25 / (date(2026, 12, 22) - date(2008, 8, 31)).days) - 1; print(f"   peak of 2008 to 22 Dec 2026: {100*r:.1f}% a year")
R = list(csv.DictReader(open(os.path.join(H, "regime-test-data-2015-2026.csv"), encoding="utf-8")))
print("2. Interbank rate by month of reading, 2015-2026")
for m, n in (("01", "mid-January"), ("04", "mid-April"), ("07", "mid-July"), ("10", "mid-October")):
    v = [float(x["ib"]) for x in R if x["month"].endswith("-" + m) and x["ib"]]; print(f"   {n}: average {st.mean(v):.2f}%, middle {st.median(v):.2f}% ({len(v)} years)")
ch = []
for a, b in zip(R, R[1:]):
    if b["month"].endswith("-07") and a["ib"] and b["ib"]: ch.append((b["month"], float(b["ib"]) - float(a["ib"])))
print("   mid-April to mid-July, change in points: " + ", ".join(f"{m[:4]} {c:+.2f}" for m, c in ch))
def xirr(f):
    lo, hi = -.9, 5
    for _ in range(200):
        m = (lo + hi) / 2
        if sum(c / (1 + m) ** ((d - f[0][0]).days / 365) for d, c in f) > 0: lo = m
        else: hi = m
    return 100 * m
F = [(date(2023, 1, 15), -500000, 2149.4), (date(2023, 7, 10), -150000, 2097.1), (date(2024, 2, 5), -80000, 2120.6), (date(2024, 8, 20), -60000, 3000.81), (date(2025, 3, 12), 40000, 2662.1)]
u = sum(-c / x for _, c, x in F); v = u * 2597.8; end = date(2026, 8, 25)
print(f"3. Sunil's cash flows put into the index (nearest published reading): units {u:.1f}, value at 2,597.80 Rs {v:,.0f}, XIRR {xirr([(d, c) for d, c, _ in F] + [(end, v)]):.1f}%; his own {xirr([(d, c) for d, c, _ in F] + [(end, 1150000)]):.1f}%")
W = [("lenders", 27, 42), ("hydropower", 24, 59), ("insurers", 11, 50), ("hotels", 6, 28)]
print(f"4. Chapter 103 buckets with the middle falls of 2021-22: {sum(w*f for _, w, f in W)/100:.1f} points from {sum(w for _, w, _ in W)}% of the portfolio; ceilings at 3% budget: 50% -> {3/.5:.1f}, 60% -> {3/.6:.1f}, 70% -> {3/.7:.1f}")
g = 22000 * .3 / 1.3; print(f"5. Trimming Rs 22,000 with a 30% gain (Rs {g:,.0f}): tax 5% {g*.05:.0f}, 3.75% {g*.0375:.0f}; commission 0.36% {22000*.0036:.0f}, SEBON 0.015% {22000*.00015:.0f}, DP 25")
print(f"6. Unaudited to audited profit: Soaltee 2082/83 761.1 to 781.9 ({100*(781.86/761.11-1):+.1f}%); Nepal Life 2081/82 603.3 to 547.7 ({100*(547.69/603.26-1):+.1f}%)")
print(f"7. Middle bank P/E from P/B and ROE: Aug 2020 {1.64/.105:.0f}, Aug 2021 {2.83/.106:.0f}")
