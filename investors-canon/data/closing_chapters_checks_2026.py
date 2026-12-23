"""Checks for the closing chapters (23 Dec 2026).
1. Hydropower and all shares, by Nepali year (Chapter 117's audit story). Middle = median of the shares' own changes over the period.
2. 70 percent in shares and 30 percent in deposits in a fall of 43 percent (Chapter 118).
3. Money invested early against late, at 6.6 percent a year (measured result of regular buying, 2015-2026, before dividends).
Days beyond the daily limit left out; no dividends; a share must have traded on at least 60% of the days.
Usage: python3 closing_chapters_checks_2026.py <path to nepse-data/data/company-wise>   (needs real-example-hydro-peers.csv in this folder)
"""
import csv, glob, os, re, statistics as st, sys
S = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
HY = {r["symbol"].strip() for r in csv.DictReader(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "real-example-hydro-peers.csv"), encoding="utf-8"))}
F = {}
for p in glob.glob(S + "/*.csv"):
    s = os.path.basename(p)[:-4]
    if re.search(r"\d", s) or s.endswith("PO") or (s.endswith("P") and os.path.exists(f"{S}/{s[:-1]}.csv")): continue
    q, k = {}, []
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: c, v = float(r["per_change"]), float(r["close"])
        except (TypeError, ValueError): continue
        k.append(v)
        if abs(c) <= (15.5 if r["published_date"] >= "2026-04-20" else 10.5): q[r["published_date"]] = c
    if k and st.median(k) >= 30: F[s] = q
def med(N, a, b):
    D = len({d for q in F.values() for d in q if a <= d <= b}); v = []
    for s in N:
        x = [c for d, c in F.get(s, {}).items() if a <= d <= b]
        if len(x) >= .6 * D:
            g = 1.0
            for c in x: g *= 1 + c / 100
            v.append(100 * (g - 1))
    return f"{st.median(v):+4.0f}% ({len(v)})"
print("1. Middle hydropower share, and middle of all shares (number of shares)")
P = [(f"year {2057+y-2000}", f"{y}-04-14", f"{y+1}-04-13") for y in range(2019, 2026)]
P += [("2077 Magh-Chaitra", "2021-01-14", "2021-04-13"), ("2078 Baisakh-Shrawan", "2021-04-14", "2021-08-16"), ("2078 Bhadra-Chaitra", "2021-08-17", "2022-04-13"), ("2078 Poush-Chaitra", "2021-12-16", "2022-04-13"), ("2080 Baisakh-Ashwin", "2023-04-14", "2023-10-17"), ("2080 Kartik-Poush", "2023-10-18", "2024-01-14"), ("2080 Poush", "2023-12-17", "2024-01-14"), ("2080 Magh-Chaitra", "2024-01-15", "2024-04-12"), ("2081 Baisakh-Shrawan", "2024-04-13", "2024-08-16"), ("2081 Bhadra-Chaitra", "2024-08-17", "2025-04-13"), ("2081 Poush-Chaitra", "2024-12-16", "2025-04-13")]
for n, a, b in P: print(f"   {n:<21} hydropower {med(HY,a,b)}, all {med(F,a,b)}")
print(f"2. Index -43%: 70% in shares and 30% in deposits: {-.7*43.3:.0f}%")
f = lambda y: 1.066 ** y; i = 1.066 ** (1/12) - 1; fv = lambda n: ((1+i)**(12*n)-1)/i
print(f"3. Rs 1 lakh for 40 years: Rs {f(40):.1f} lakh; for 10 years: Rs {f(10):.2f} lakh; needed at 55 to match one lakh at 25: Rs {f(30):.1f} lakh")
