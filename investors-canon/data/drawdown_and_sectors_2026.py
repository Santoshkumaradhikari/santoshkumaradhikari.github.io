"""Drawdown rules, sectors that fall together, and single-company falls (Chapters 97 and 100; 23 Dec 2026).
1. A portfolio drawdown rule tested on the average NEPSE share (equal weight, monthly rebalanced, only companies that traded throughout), 2015 - Dec 2026.
2. Correlation of monthly sector returns (median share of each sector), Jan 2018 - Nov 2026.
3. How often one share lost half its value in a year, and how often it did so while the middle share did not.
4. What 2021-22 would have done to Chapter 100's portfolio, using the median fall of each sector, and to closed-end mutual funds.
5. Timeline for Chapter 97's example: median fall of banks, hydropower and life insurers from 1 Sep 2021.
Daily % changes are NEPSE's own (they allow for bonus-share book closures); days beyond the daily limit are left out (rights issues and data errors, not market moves). No dividends.
Usage: python3 drawdown_and_sectors_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, re, statistics as st, sys
from collections import defaultdict
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
BANK = set("NABIL GBIME EBL LSL NIMB SBL SCB KBL PCBL SANIMA NICA NMB ADBL SBI HBL NBL PRVU CZBIL MBL".split())
LIFE = set("ALICL LICN NLIC RNLI HLI ILI CLI GMLI SNLI SRLI PMLI SJLIC".split())
NONLIFE = set("SICL NICL PRIN IGI HEI NIL RBCL SPIL SGIC UAIL NLG SALICO PICL SIC LGIL EIC HGI AIL UIC IGIIL PIC".split())
HOTEL = set("SHL OHL TRH CGH CITY KDL".split()); TRADE = set("STC BBC".split()); MANU = set("UNL BNT BNL HDL SHIVM NLO GCIL SONA SARBTM".split())
HYDRO = {r["symbol"].strip() for r in csv.DictReader(open(Path(__file__).with_name("real-example-hydro-peers.csv"), encoding="utf-8"))}
MF = re.compile(r"(LBSL|MBSL|LBBL|LBS)$|^(CBBL|DDBL|SKBBL|FMDBL|SWBBL|MSLB|MLBBL|NMFBS|GMFBS|SMFBS|NUBL|SMATA|WNLB|KMCDB|SLBBL|MERO|RSDC|USLB|JSLBB|SMB|FOWAD|SHLB|UNLB|NADEP|ILBS|GILB|NMLBBL|GBLBS|SABBL|ANLB|HLBSL|SWMF|NESDO)$")
def sector(s):
    for n, S in (("Banks", BANK), ("Hydropower", HYDRO), ("Life insurance", LIFE), ("Non-life", NONLIFE), ("Hotels", HOTEL), ("Trading", TRADE), ("Manufacturing", MANU)):
        if s in S: return n
    return "Microfinance" if MF.search(s) else "Other"
F, FUND = {}, {}
for p in sorted(glob.glob(os.path.join(SRC, "*.csv"))):
    s = os.path.basename(p)[:-4]; q = {}
    if s in ("SCBD", "NIFRAGED", "SHINED", "HEIP"): continue
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: c, k = float(r["per_change"]), float(r["close"])
        except ValueError: continue
        if c == c and k == k and abs(c) <= (15.5 if r["published_date"] >= "2026-04-20" else 10.5): q[r["published_date"]] = (c, k)
    if len(q) < 60: continue
    m = st.median(v[1] for v in q.values())
    if m < 30 and s not in HOTEL: FUND[s] = q
    elif not re.search(r"\d", s) and m >= 30: F[s] = q
F = {s: q for s, q in F.items() if not ((s.endswith("PO") and s[:-2] in F) or (s.endswith("P") and s[:-1] in F))}
def grow(q, a, b):
    v = 1.0; n = 0
    for d, x in q.items():
        if a < d <= b: v *= 1 + x[0] / 100; n += 1
    return v if n else None
def med(names, a, b, need=0.6):
    days = len({d for q in F.values() for d in q if a < d <= b}); v = []
    for s in names:
        q = F.get(s) or FUND.get(s); n = sum(a < d <= b for d in q)
        if n >= need * days: v.append(100 * (grow(q, a, b) - 1))
    return (st.median(v), len(v)) if v else (None, 0)
SEC = defaultdict(list)
for s in F: SEC[sector(s)].append(s)
months = [f"{y}-{m:02d}" for y in range(2014, 2027) for m in range(1, 13) if f"{y}-{m:02d}" >= "2014-12"]
def mret(q):
    v = {}
    for d, x in q.items(): v[d[:7]] = v.get(d[:7], 1.0) * (1 + x[0] / 100)
    return {k: x - 1 for k, x in v.items()}
M = {s: mret(q) for s, q in F.items()}
# 1
full = [s for s in F if all(m in M[s] for m in months[1:] if m not in ("2020-04", "2020-05", "2020-06"))]
print(f"1. Average of {len(full)} shares that traded every month, Jan 2015 - Dec 2026, monthly. Money moved out earns 7% a year; selling costs 1%.")
R = [st.mean(M[s].get(m, 0) for s in full) for m in months[1:]]
def run(limit, back, frac=.25):
    e, f, peak, unit, hit, mdd, top = 1.0, 0.0, 1.0, 1.0, 0, 0, 1.0; out = False
    for r in R:
        e *= 1 + r; f *= 1.07 ** (1 / 12); unit *= 1 + r; peak = max(peak, unit); dd = unit / peak - 1
        if limit and not out and dd <= -limit: x = e * frac; e -= x; f += x * .99; out = True; hit += 1
        elif out and back is not None and dd >= -back: e += f * .99; f = 0; out = False
        t = e + f; top = max(top, t); mdd = min(mdd, t / top - 1)
    return e + f, mdd, hit
for l, b, n in ((None, None, "Hold throughout"), (.15, .05, "Move a quarter out at -15%, back when within 5% of the peak"), (.25, .05, "Move a quarter out at -25%, back when within 5% of the peak"), (.25, None, "Move a quarter out at -25%, never go back"), (.30, .05, "Move a quarter out at -30%, back when within 5% of the peak")):
    v, d, h = run(l, b); print(f"   {n}: Rs 1 became {v:.2f}, worst fall {100*d:.0f}%, rule used {h} times")
u = p = 1.0; below = defaultdict(int)
for r in R:
    u *= 1 + r; p = max(p, u)
    for k in (15, 25, 35): below[k] += u / p - 1 <= -k / 100
print("   months spent below the last peak by at least: " + ", ".join(f"{k}% {100*v/len(R):.0f}%" for k, v in below.items()))
# 2
K = ["Banks", "Microfinance", "Life insurance", "Non-life", "Hydropower", "Hotels", "Manufacturing", "Trading"]; mm = [m for m in months if "2018-01" <= m <= "2026-11" and m not in ("2020-04", "2020-05", "2020-06")]
S = {k: [st.median([M[s][m] for s in SEC[k] if m in M[s]] or [0]) for m in mm] for k in K}
print(f"2. Correlation of monthly sector returns, {len(mm)} months"); print("   " + " " * 15 + " ".join(f"{k[:7]:>7}" for k in K))
for a in K: print(f"   {a:<15}" + " ".join(f"{st.correlation(S[a], S[b]):7.2f}" for b in K))
# 3
print("3. Twelve-month change, shares with a full year")
for y in range(2015, 2027):
    a, b = (f"{y-1}-12-31", f"{y}-12-31") if y < 2026 else ("2025-12-22", "2026-12-22")
    days = len({d for q in F.values() for d in q if a < d <= b}); v = [grow(q, a, b) - 1 for s, q in F.items() if sum(a < d <= b for d in q) >= .6 * days]
    m = st.median(v); print(f"   {y}: {len(v)} shares, middle {100*m:+.0f}%; lost half or more {sum(x <= -.5 for x in v)}; lost 40% or more {sum(x <= -.4 for x in v)}; 40 points worse than the middle share {sum(x <= m - .4 for x in v)}")
# 4
a, b = "2021-08-18", "2022-09-25"; fm, fn = med(list(FUND), a, b); W = {"Banks": 16, "Dev": 4, "Life insurance": 8, "Non-life": 7, "Hydropower": 10, "Microfinance": 8, "Manufacturing": 10, "Trading": 7, "Fund": 18}
X = {"Banks": -42, "Dev": -52, "Life insurance": -48, "Non-life": -53, "Hydropower": -59, "Microfinance": -42, "Manufacturing": -28, "Trading": -53, "Fund": fm}
t = sum(W[k] * X[k] / 100 for k in W); print(f"4. Closed-end funds ({fn}), 18 Aug 2021 - 25 Sep 2022: median price change {fm:.0f}%. Chapter 100 portfolio: {t:.0f}% with its 12% cash, shares and fund alone {t/.88:.0f}%; share of money in shares for a fall of 25%: {25/(-t/.88)*100:.0f}%")
# 5
for z in ("2022-01-14", "2022-03-15", "2022-09-25", "2023-06-30"): print(f"5. from 1 Sep 2021 to {z}: " + ", ".join(f"{k} {med(SEC[k], '2021-09-01', z)[0]:+.0f}%" for k in ("Banks", "Hydropower", "Life insurance")))
def mix(b): return sum(w * med(SEC[k], "2021-09-01", b)[0] for k, w in (("Banks", .4), ("Hydropower", .4), ("Life insurance", .2)))
seen = set()
for b in sorted({d for d in F["NABIL"] if "2021-12-01" < d < "2022-10-01"})[::3]:
    x = mix(b)
    for t in (22, 25, 27):
        if x <= -t and t not in seen: seen.add(t); print(f"   a mix of 40% banks, 40% hydropower, 20% life insurers was first about {t}% down on {b}")
for z in ("2022-12-29", "2023-12-31", "2024-12-31", "2026-12-22"): print(f"   to {z}: " + ", ".join(f"{k} {med(SEC[k], '2021-09-01', z)[0]:+.0f}%" for k in ("Banks", "Hydropower", "Life insurance")) + f"; the mix {mix(z):+.0f}%")
q = F["NRIC"]; D = sorted(q); w = [(100 * (grow(q, D[i-5], D[i]) - 1), D[i]) for i in range(5, len(D))]; print("   Nepal Reinsurance, worst five-day changes: " + ", ".join(f"{x:.0f}% to {d}" for x, d in sorted(w)[:3]))
