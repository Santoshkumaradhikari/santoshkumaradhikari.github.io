"""Do two plain ideas, good and cheap, order banks as well as the old Canon score?  Rules: quality-value-rules-2026-12-23.txt
Usage: python3 quality_value_2026.py <path to nepse-data/data/company-wise>
"""
import csv, os, statistics as st, sys
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, here)
import bank_fundamentals_2020_2021 as F
S = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"

def ranks(v):
    s = sorted(range(len(v)), key=lambda i: v[i]); o = [0.0] * len(v); i = 0
    while i < len(s):
        j = i
        while j + 1 < len(s) and v[s[j + 1]] == v[s[i]]: j += 1
        for q in range(i, j + 1): o[s[q]] = (i + j) / 2
        i = j + 1
    return o
def place(d): k = sorted(d); r = ranks([d[b] for b in k]); return {b: 100 * x / (len(k) - 1) for b, x in zip(k, r)}
def mean(*ds): return {b: st.mean(d[b] for d in ds) for b in ds[0]}
def link(a, b): k = sorted(set(a) & set(b)); return st.correlation(ranks([a[x] for x in k]), ranks([b[x] for x in k])), len(k)

def series(b):
    out = {}
    for r in csv.DictReader(open(f"{S}/{b}.csv", encoding="utf-8")):
        try: c = float(r["per_change"])
        except (TypeError, ValueError): continue
        t = r["published_date"]
        out[t] = c if c == c and abs(c) <= (15.5 if t >= "2026-04-20" else 10.5) else 0.0
    return out
def returns(banks, start, end):
    D = {b: series(b) for b in banks}; days = sorted({t for d in D.values() for t in d if start < t <= end}); g = {b: 1.0 for b in banks}
    for t in days:
        live = [b for b in banks if max(D[b]) >= t]; avg = st.mean(D[b].get(t, 0.0) for b in live)
        for b in banks: g[b] *= 1 + (D[b].get(t, 0.0) if b in live else avg) / 100
    return {b: 100 * (x - 1) for b, x in g.items()}

def show(title, models, banks, start, ends):
    R = {e: returns(banks, start, e) for e in ends}
    print(f"\n{title}, {len(banks)} banks\n  {'':<44}" + "".join(f"to {e}  " for e in ends))
    for n, m in models:
        print(f"  {n:<44}" + "".join(f"{link(m, R[e])[0]:>+10.2f}   " for e in ends))
    qv = dict(models)["Quality and value (QV)"]; order = sorted(qv, key=lambda b: (-qv[b], b)); t = round(len(order) / 3)
    for n, grp in (("best third by QV", order[:t]), ("worst third by QV", order[-t:]), ("all banks", order)):
        print(f"  average return, {n:<28}" + "".join(f"{st.mean(R[e][b] for b in grp):>+9.0f}%   " for e in ends))
    return R

A = {b: v for b, v in F.Q4_7677.items() if os.path.exists(f"{S}/{b}.csv")}
roe = place({b: v[6] / (v[2] + v[3]) for b, v in A.items()}); ey = place({b: 1 / v[13] for b, v in A.items()}); bp = place({b: v[12] / (v[11] * v[13]) for b, v in A.items()})
val = mean(ey, bp); m20 = [("Quality: ROE", roe), ("Value: earnings yield and book-to-price", val), ("Quality and value (QV)", mean(roe, val))]
show("16 August 2020", m20, sorted(A), "2020-08-16", ["2021-08-18", "2022-09-25"])

C = {b: v for b, v in F.Q4_7778.items() if os.path.exists(f"{S}/{b}.csv")}
roe = place({b: v[5] / (v[2] + v[3]) for b, v in C.items()}); npl = place({b: -v[9] for b, v in C.items()}); car = place({b: v[12] for b, v in C.items()})
ey = place({b: 1 / v[11] for b, v in C.items()}); bp = place({b: v[10] / (v[8] * v[11]) for b, v in C.items()}); val, full = mean(ey, bp), mean(roe, npl, car)
old = {r["Bank"]: float(r["Canon score (measurable core, out of 100)"]) for r in csv.DictReader(open(os.path.join(here, "bank-score-test-2021.csv"), encoding="utf-8"))}
m21 = [("Quality: ROE", roe), ("Quality: ROE, bad loans and capital", full), ("Value: earnings yield and book-to-price", val), ("Quality and value (QV)", mean(roe, val)),
       ("QV with the fuller quality", mean(full, val)), ("Low bad loans alone", npl), ("Old Canon score (24 banks)", old)]
show("19 August 2021", m21, sorted(C), "2021-08-19", ["2022-09-25", "2026-12-22"])
