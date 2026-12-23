"""Does NEPSE follow the calendar of Chapter 113? (23 Dec 2026). Daily company files, 2013 - 22 Dec 2026.
1. Daily turnover in the ten sessions before Dashain against the forty before them, and in the twenty sessions after Tihar.
2. By Nepali month (start dates approximated to within a day): median share's change, and turnover against that fiscal year's average.
3. New companies by the month of their first trade.
Median share = median of all shares' daily changes, compounded; days beyond the daily limit left out; no dividends. Promoter shares, debentures and funds left out of part 2 and 3.
Usage: python3 calendar_checks_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, re, statistics as st, sys
from collections import defaultdict
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
T, C, first = defaultdict(float), defaultdict(list), {}
for p in glob.glob(os.path.join(SRC, "*.csv")):
    s = os.path.basename(p)[:-4]; rows = []
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: a, c, k = float(r["traded_amount"] or 0), float(r["per_change"] or "nan"), float(r["close"] or 0)
        except ValueError: continue
        rows.append((r["published_date"], a, c, k))
    if not rows: continue
    rows.sort(); med = st.median(x[3] for x in rows); eq = not re.search(r"\d", s) and med >= 30 and not s.endswith("PO") and not (s.endswith("P") and os.path.exists(os.path.join(SRC, s[:-1] + ".csv")))
    for d, a, c, k in rows:
        T[d] += a
        if eq and c == c and abs(c) <= (15.5 if d >= "2026-04-20" else 10.5): C[d].append(c)
    if eq: first[s] = rows[0][0]
D = sorted(d for d in T if T[d] > 0 and d >= "2013-01-01")
DASH = "2013-10-14 2014-10-03 2015-10-22 2016-10-11 2017-09-30 2018-10-19 2019-10-08 2020-10-26 2021-10-15 2022-10-05 2023-10-24 2024-10-12 2025-10-02 2026-10-21".split()
print("1. Average daily turnover: ten sessions before Dashain, and twenty after Tihar, against the forty sessions before those ten")
A, B, G = [], [], []
for v in DASH:
    y, m, d = map(int, v.split("-")); from datetime import date, timedelta
    cut = (date(y, m, d) - timedelta(days=3)).isoformat(); aft = (date(y, m, d) + timedelta(days=24)).isoformat()
    pre = [x for x in D if x < cut]; post = [x for x in D if x > aft][:20]
    if len(pre) < 50 or len(post) < 20: continue
    base = st.mean(T[x] for x in pre[-50:-10]); a = st.mean(T[x] for x in pre[-10:]) / base - 1; b = st.mean(T[x] for x in post) / base - 1
    g = 1.0
    for x in pre[-10:]: g *= 1 + st.median(C[x]) / 100
    A.append(a); B.append(b); G.append(g - 1); print(f"   {v[:4]}: before {100*a:+.0f}%, after {100*b:+.0f}%; median share in the ten sessions {100*(g-1):+.1f}%")
print(f"   before Dashain lower in {sum(x < 0 for x in A)} of {len(A)} years, middle {100*st.median(A):+.0f}%; after Tihar lower than the base in {sum(x < 0 for x in B)}, middle {100*st.median(B):+.0f}%; median share fell in {sum(x < 0 for x in G)} of {len(G)}")
S = [("Shrawan", "07-17"), ("Bhadra", "08-17"), ("Ashwin", "09-17"), ("Kartik", "10-18"), ("Mangsir", "11-17"), ("Poush", "12-16"), ("Magh", "01-15"), ("Falgun", "02-13"), ("Chaitra", "03-14"), ("Baisakh", "04-14"), ("Jestha", "05-15"), ("Ashad", "06-15")]
def key(d):
    md = d[5:]; y = int(d[:4]); srt = sorted(S, key=lambda x: x[1]); n = [x for x in srt if x[1] <= md]; m = (n[-1] if n else srt[-1])[0]
    if not n: y -= 1
    return m, (int(d[:4]) if md >= "07-17" else int(d[:4]) - 1)
R, V, N = defaultdict(lambda: 1.0), defaultdict(list), defaultdict(int)
for d in D:
    k = key(d); R[k] *= 1 + st.median(C[d]) / 100 if C[d] else 1; V[k].append(T[d])
FY = defaultdict(list)
for (m, y), v in V.items(): FY[y] += v
for s, d in first.items():
    if "2015-07-17" <= d <= "2026-07-16": N[key(d)[0]] += 1
print("2. and 3. By month: middle change of the median share, years up of all, turnover against the year's average, companies first traded (Jul 2015 - Jul 2026)")
for m, _ in S:
    r = [100 * (R[k] - 1) for k in R if k[0] == m and len(V[k]) >= 8]; t = [100 * (st.mean(V[k]) / st.mean(FY[k[1]]) - 1) for k in V if k[0] == m and len(V[k]) >= 8 and k[1] <= 2025]
    print(f"   {m:<8} {st.median(r):+5.1f}%, up {sum(x > 0 for x in r)} of {len(r)}; turnover {st.median(t):+4.0f}%; listings {N[m]}")
h1 = sum(N[m] for m, _ in S[:6]); print(f"   listings Shrawan-Poush {h1}, Magh-Ashad {sum(N.values())-h1}")
