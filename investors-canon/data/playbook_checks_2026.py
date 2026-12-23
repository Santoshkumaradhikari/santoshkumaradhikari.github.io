"""Checks behind the playbook chapters (73, 75, 76, 77; 23 Dec 2026).
1. Does turnover depend on the weekday?  Each day's market turnover / that week's average (weeks with 4+ sessions).
2. What follows a first upper-limit day?  Rise of 9.5% or more (14.5% or more from 20 Apr 2026, when the limit became 15%), the day before not at the limit.
   Compared with every tenth ordinary day. Windows with a daily move beyond 15.5% (rights issues, data errors) are left out. No dividends or costs.
3. Real-economy shares: middle daily turnover, 21 Sep - 22 Dec 2026, and the largest position Chapter 56 allows (half a day's turnover).
4. IPOs: lowest close in the first 250 sessions for the 62 listings of ipo-study-2022-2026.csv.
5. IPO lottery odds from published allotment results.
Usage: python3 playbook_checks_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, statistics as st, sys
from collections import defaultdict
from datetime import date
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"; HERE = Path(__file__).parent
def load(s):
    o = {}
    for r in csv.DictReader(open(os.path.join(SRC, s + ".csv"), encoding="utf-8")):
        try: o[r["published_date"]] = tuple(float(r[k] or "nan") for k in ("close", "per_change", "traded_amount", "traded_quantity"))
        except ValueError: pass
    return dict(sorted(o.items()))
A = {Path(f).stem: load(Path(f).stem) for f in glob.glob(os.path.join(SRC, "*.csv"))}
tot = defaultdict(float)
for p in A.values():
    for d, v in p.items():
        if v[2] == v[2]: tot[d] += v[2]
def weekdays(a, b):
    wk, W = defaultdict(dict), defaultdict(list)
    for d, t in tot.items():
        if a <= d < b and t > 0:
            y = date.fromisoformat(d); wk[y.toordinal() - (y.weekday() + 1) % 7][y.strftime("%a")] = t
    for x in wk.values():
        if len(x) >= 4:
            for k, t in x.items(): W[k].append(t * len(x) / sum(x.values()))
    return ", ".join(f"{k} {st.median(W[k]):.2f} ({len(W[k])})" for k in ("Sun", "Mon", "Tue", "Wed", "Thu", "Fri") if len(W[k]) > 5)
print("1. Middle turnover against the week's average (number of days):")
print("   Sunday-Thursday week, Jan 2023 - Mar 2026: " + weekdays("2023-01-01", "2026-04-01"))
print("   Monday-Friday week, 20 Apr - 22 Dec 2026:  " + weekdays("2026-04-20", "2026-12-23"))
L, B = defaultdict(list), defaultdict(list)
for p in A.values():
    D = list(p)
    for i in range(61, len(D) - 20):
        if D[i] < "2015-01-01": continue
        ch, prev, lim = p[D[i]][1], p[D[i-1]][1], 14.5 if D[i] >= "2026-04-20" else 9.5
        w = [p[D[i+j]][1] for j in range(1, 21)]
        if ch != ch or any(x != x or abs(x) > 15.5 for x in w): continue
        hit = lim <= ch <= 15.5 and prev < lim
        if not hit and i % 10: continue
        v = 1.0
        for j, x in enumerate(w, 1):
            v *= 1 + x / 100
            if j in (1, 5, 20): (L if hit else B)[j].append(100 * (v - 1))
print("2. After the close, middle result (share of cases that were up):")
for lab, X in (("first upper-limit day", L), ("other days", B)):
    print(f"   {lab} ({len(X[1])}): " + "; ".join(f"{k} sessions {st.median(X[k]):+.1f}% ({100*sum(x > 0 for x in X[k])/len(X[k]):.0f}% up)" for k in (1, 5, 20)))
print("3. Real-economy shares, 21 Sep - 22 Dec 2026: turnover a day (Rs lakh), shares a day, largest position under Chapter 56 (Rs lakh)")
rows = []
for s in "SHIVM GCIL SARBTM PCIL SONA HDL SAGAR BNT UNL OMPL RSML SAIL SHL TRH OHL CGH CITY KDL".split():
    D = [d for d in A[s] if "2026-09-21" <= d <= "2026-12-22"]
    rows.append((st.median(A[s][d][2] for d in D) / 1e5, s, st.median(A[s][d][3] for d in D)))
for t, s, q in sorted(rows, reverse=True): print(f"   {s}: {t:.0f}, {q:.0f}, {t/2:.1f}")
R = [r["symbol"] for r in csv.DictReader(l for l in open(HERE / "ipo-study-2022-2026.csv", encoding="utf-8") if not l.startswith("#"))]
m = sorted((min(v[0] for v in list(A[s].values())[:250]), s) for s in R)
print(f"4. {len(m)} listings: lowest close in the first 250 sessions was above Rs 100 in {sum(x > 100 for x, _ in m)}; the three lowest: " + ", ".join(f"{s} Rs {x:.0f}" for x, s in m[:3]))
O = (("Palpa Cement, Feb 2026", 2376705, 450000), ("Sanigad Hydro, Jun 2026", 2727515, 467400), ("Bikash Hydropower, Jul 2025 (Chapter 88)", 2056202 - 94465, 294276), ("Beni Hydropower, 2026", 2305233, 86320))
c = []
print("5. IPO lottery, general public:")
for n, a, w in O:
    q = w / a; f = 1 - (1 - q) ** 3; c.append(f); print(f"   {n}: {a:,} valid, {w:,} winners, 1 in {a/w:.1f}; a family of three wins at least once {100*f:.0f}% of the time")
print(f"   average for the four: {100*st.mean(c):.0f}%, or about {22*st.mean(c):.0f} of 22 issues")
