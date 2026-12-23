"""Does the 2021 bank score order banks better than simple one-line rivals?  (23 December 2026)
Exploratory: the outcomes were already known when this was written, so it can suggest, not prove. Old measurable-core score, not rubric 1.6.0.
Data: bank-score-test-2021.csv (24 banks, 19 August 2021). No cash dividends. Usage: python3 simple_rivals_2021.py
A positive number means: ranked better, later earned more. Chance range: 95% of 20,000 random orders fall inside it (seed fixed).
"""
import csv, os, random, statistics as st
B = list(csv.DictReader(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "bank-score-test-2021.csv"), encoding="utf-8")))
f = lambda r, k: float(r[k])
def ranks(v):
    s = sorted(range(len(v)), key=lambda i: v[i]); o = [0.0] * len(v); i = 0
    while i < len(s):
        j = i
        while j + 1 < len(s) and v[s[j + 1]] == v[s[i]]: j += 1
        for q in range(i, j + 1): o[s[q]] = (i + j) / 2
        i = j + 1
    return o
rho = lambda a, b: st.correlation(ranks(a), ranks(b))
PART = (("Financial strength /20", 20), ("Liquidity /10", 10), ("Valuation /15", 15), ("Growth /15", 15))
R = [("Canon score, 2021 measurable core", lambda r: f(r, "Canon score (measurable core, out of 100)")),
     ("Same four parts, equal weight", lambda r: sum(f(r, k) / m for k, m in PART)),
     ("Lowest P/E", lambda r: -f(r, "P/E on 19 Aug 2021")), ("Lowest P/B", lambda r: -f(r, "P/B on 19 Aug 2021")),
     ("Highest ROE", lambda r: f(r, "ROE % (2-yr avg)")), ("Highest capital ratio", lambda r: f(r, "CAR %")),
     ("Slowest loan growth", lambda r: -f(r, "Loan growth FY77/78 %")),
     ("Average rank of low P/B, high ROE, slow loan growth", None)]
H = [k for k in B[0] if k.startswith("Return")]
print(f"{'':<54}" + "".join(f"{h.replace('Return 19 Aug 2021 to ', '').rstrip(' %'):>14}" for h in H))
for n, g in R:
    out = []
    for h in H:
        U = [r for r in B if r[h]]
        x = [g(r) for r in U] if g else [sum(t) for t in zip(*(ranks([R[i][1](r) for r in U]) for i in (3, 4, 6)))]
        out.append(rho(x, [f(r, h) for r in U]))
    print(f"{n:<54}" + "".join(f"{v:>+14.2f}" for v in out))
random.seed(2021)
for h in H:
    n = sum(1 for r in B if r[h]); a = list(range(n)); z = []
    for _ in range(20000): b = a[:]; random.shuffle(b); z.append(st.correlation(a, b))
    z.sort(); print(f"chance range, {n} banks to {h.replace('Return 19 Aug 2021 to ', '').rstrip(' %')}: {z[500]:+.2f} to {z[-500]:+.2f}")
