"""Buying the NEPSE index on a schedule (Chapter 62; 23 Dec 2026).
The same rupees every quarter at the index level in regime-test-data-2015-2026.csv (NRB quarter-ends, Oct 2015 - Jul 2026),
valued at 2,568.75 (close of 22 Dec 2026). No dividends, fund fees or tax. An illustration: the index itself could not be bought.
Usage: python3 regular_investing_test_2026.py
"""
import csv
from pathlib import Path
Q = [(r["month"], float(r["nepse"])) for r in csv.DictReader(open(Path(__file__).with_name("regime-test-data-2015-2026.csv")))]
NOW, T = 2568.75, 2026 + 11.7 / 12
yr = lambda m: int(m[:4]) + (int(m[5:]) - 0.5) / 12
def run(buys):
    cost = len(buys) / sum(1 / p for _, p in buys); lo, hi = -0.9, 1.0
    for _ in range(80):
        r = (lo + hi) / 2
        if sum((1 + r) ** (T - yr(m)) for m, _ in buys) > sum(NOW / p for _, p in buys): hi = r
        else: lo = r
    return f"{len(buys)} buys, average cost {cost:,.0f}, now {100*(NOW/cost-1):+.0f}%, about {100*r:.1f}% a year"
print("every quarter, Oct 2015 - Jul 2026:", run(Q))
print("starting just after the peak, Oct 2021 - Jul 2026:", run([q for q in Q if q[0] >= "2021-10"]))
print("skipping every quarter that ended lower than the one before:", run([q for i, q in enumerate(Q) if i == 0 or q[1] >= Q[i-1][1]]))
print(f"all at once at the closing peak (3,198.60, 18 Aug 2021): {100*(NOW/3198.6-1):+.0f}%")
d = []
for i in range(len(Q) - 8):
    end = Q[i+8][1]; d.append(100 * (end / Q[i][1] - sum(end / Q[i+k][1] for k in range(4)) / 4))
print(f"all at once against spread over four quarters, value two years after the start: all at once ahead in {sum(x > 0 for x in d)} of {len(d)} start dates, by {sum(d)/len(d):.1f} points on average")
