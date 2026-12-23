"""Market facts behind Case Studies 3 to 8 (Chapters 85-90; 23 Dec 2026), from daily NEPSE prices and NRB's monthly statistics.
Prices are raw closes. "With bonus shares" compounds NEPSE's own daily % change, which allows for bonus and rights shares; cash dividends are left out.
Usage: python3 case_study_checks_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, statistics as st, sys
from collections import defaultdict
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"; HERE = os.path.dirname(os.path.abspath(__file__))
def load(s):
    o = {}
    for r in csv.DictReader(open(os.path.join(SRC, s + ".csv"), encoding="utf-8")):
        try: o[r["published_date"]] = tuple(float(r[k] or "nan") for k in ("close", "per_change", "traded_amount", "traded_quantity"))
        except ValueError: pass
    return dict(sorted(o.items()))
def grow(p, a, b):
    v = 1.0
    for d, x in p.items():
        if a < d <= b and x[1] == x[1]: v *= 1 + x[1] / 100
    return v
at = lambda p, d: [(k, v[0]) for k, v in p.items() if k <= d][-1]
END = "2026-12-22"
p = load("API"); cum = at(p, "2023-07-06")[1]; t = (10 * cum + 4 * 100) / 14
print(f"Ch 87 Api Power: last close with the right (6 Jul 2023) Rs {cum:.0f}; theoretical price {t:.1f}; first close after Rs {at(p, '2023-07-09')[1]:.0f}; "
      f"value per new share {t-100:.1f}, per old share {cum-t:.1f}; on 200 rights Rs {200*(t-100):,.0f}")
d0, c0 = at(p, "2023-11-10"); g = grow(p, d0, END)
print(f"   new shares listed 10 Nov 2023; close {d0} Rs {c0:.0f}; 22 Dec 2026 Rs {at(p, END)[1]:.0f}; with bonus shares x{g:.2f}, so one new share of Rs 100 stands for Rs {c0*g:.0f}")
p = load("BHCL"); L = list(p.items())
print(f"Ch 88 Bikash Hydropower: first days in the file: " + "; ".join(f"{d} Rs {v[0]:.1f}, {v[3]:.0f} shares" for d, v in L[:9]))
print(f"   highest close Rs {max(v[0] for v in p.values()):.0f}; 22 Dec 2026 Rs {at(p, END)[1]:.0f}")
p = load("CBBL"); a = at(p, "2026-08-27")
print(f"Ch 85 Chhimek: 27 Aug 2026 Rs {a[1]:.0f}; 22 Dec 2026 Rs {at(p, END)[1]:.1f}; change with bonus shares {100*(grow(p, a[0], END)-1):+.0f}%")
p = load("KRBL")
w = [v[2] / 1e5 for d, v in p.items() if "2024-05-26" <= d <= "2024-11-25"]
print(f"Ch 89 Karnali Development Bank: end of Jan 2024 Rs {at(p, '2024-01-31')[1]:.0f}, end of Apr Rs {at(p, '2024-04-30')[1]:.0f}, last close {at(p, END)[0]} Rs {at(p, END)[1]:.0f}; "
      f"six months to 25 Nov 2024: average turnover Rs {st.mean(w):.0f} lakh a day, middle day Rs {st.median(w):.0f} lakh")
A = {os.path.basename(f)[:-4]: load(os.path.basename(f)[:-4]) for f in glob.glob(os.path.join(SRC, "*.csv")) if os.path.basename(f)[:-4] not in ("HEIP", "HIDCLP", "NIMBPO", "RBCLPO", "RRHP", "SLBBLP")}
m = []; U, D, N = defaultdict(int), defaultdict(int), defaultdict(int)
for q in A.values():
    for d, v in q.items():
        if v[1] == v[1]: N[d] += 1; U[d] += 9.5 <= v[1] <= 10.5; D[d] += -10.5 <= v[1] <= -9.5
    w = [v[1] for d, v in q.items() if "2020-07-01" < d <= "2021-08-18" and v[1] == v[1]]
    if len(w) > 200:
        x = 1.0
        for c in w:
            if abs(c) <= 15.5: x *= 1 + c / 100
        m.append(x - 1)
print(f"Ch 90 July 2020 - 18 Aug 2021: {len(m)} shares; {sum(x > 0 for x in m)} rose, {sum(x >= 1 for x in m)} at least doubled; middle {100*st.median(m):+.0f}%")
for a, b in (("2020-07-01", "2020-12-31"), ("2021-01-01", "2021-03-31"), ("2021-04-01", "2021-06-30"), ("2021-07-01", "2021-08-18"), ("2021-08-19", "2021-12-31"), ("2022-01-01", "2022-12-31")):
    k = [d for d in N if a <= d <= b and N[d] >= 50]; n = sum(N[d] for d in k)
    print(f"   {a} to {b}: closes at the upper limit {100*sum(U[d] for d in k)/n:.1f}% of share-days ({sum(U[d] for d in k)}), days with 12 or more {sum(U[d] >= 12 for d in k)} of {len(k)}; at the lower limit {100*sum(D[d] for d in k)/n:.2f}% ({sum(D[d] for d in k)})")
R = [r for r in csv.DictReader(l for l in open(os.path.join(HERE, "nrb-share-and-power-loans-2019-2026.csv"), encoding="utf-8") if not l.startswith("#"))]
print("   loans against shares (Rs arba; share of all credit): " + "; ".join(f"{r['date']} {int(r['margin_nature_loan'])/1000:.1f} ({100*int(r['margin_nature_loan'])/int(r['total_credit']):.1f}%)" for r in R))
