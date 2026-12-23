"""Who trades and who does not on NEPSE (Chapters 50, 54, 55; 23 Dec 2026).
1. Median daily turnover of every ordinary share, last 60 sessions (days without a trade count as zero).
2. Turnover of the same companies, summer 2021 against summer 2022.
3. When the money traded in the 2020-22 boom and bust.
4. Daily price movement (standard deviation of daily log changes, last 120 sessions).
Left out of 1 and 4: funds (price under Rs 20), debentures (digits in the symbol, or named below) and promoter shares.
Hydropower symbols come from real-example-hydro-peers.csv; the 19 commercial banks are listed below.
Usage: python3 liquidity_pyramid_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, math, os, re, statistics as st, sys
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
BANK = set("NABIL GBIME EBL LSL NIMB SBL SCB KBL PCBL SANIMA NICA NMB ADBL SBI HBL NBL PRVU CZBIL MBL".split())
BONDS = {"SCBD", "NIFRAGED", "SHINED", "HEIP"}  # HEIP is a promoter share
HYDRO = {r["symbol"].strip() for r in csv.DictReader(open(Path(__file__).with_name("real-example-hydro-peers.csv"), encoding="utf-8"))}
F = {}
for p in glob.glob(os.path.join(SRC, "*.csv")):
    rows = []
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: rows.append((r["published_date"], float(r["close"]), float(r["traded_quantity"]), float(r["traded_amount"])))
        except ValueError: pass
    F[os.path.basename(p)[:-4]] = sorted(set(rows))
DAYS = sorted({x[0] for R in F.values() for x in R}); W = DAYS[-60:]
med, tot, idle, shares = {}, {}, {}, {}
for s, R in F.items():
    m = {d: (c, q, a) for d, c, q, a in R if d >= W[0]}
    if len(m) < 5 or R[-1][0] < DAYS[-10]: continue
    if re.search(r"\d", s) or s in BONDS or st.mean(v[0] for v in m.values()) < 20: continue
    if (s.endswith("PO") and s[:-2] in F) or (s.endswith("P") and s[:-1] in F): continue
    a = [m[d][2] if d in m else 0 for d in W]
    med[s], tot[s], idle[s] = st.median(a), sum(a), a.count(0)
    shares[s] = st.median([m[d][1] if d in m else 0 for d in W])
T = sum(tot.values()); rank = sorted(tot, key=lambda s: -tot[s])
out = [f"Window {W[0]} to {W[-1]}; {len(med)} ordinary shares"]
for n in (20, 50): out.append(f"busiest {n}: {100*sum(tot[s] for s in rank[:n])/T:.1f}% of turnover")
out.append(f"quieter half: {100*sum(tot[s] for s in rank[len(rank)//2:])/T:.1f}%")
out.append(f"in the busiest 20: {len(set(rank[:20]) & BANK)} banks, {len(set(rank[:20]) & HYDRO)} hydropower")
h = [s for s in rank if s in HYDRO]; out.append(f"six busiest hydropower names: {100*sum(tot[s] for s in h[:6])/sum(tot[s] for s in h):.1f}% of hydropower turnover")
for lab, lo, hi in (("Tier 1 (Rs 1 crore+)", 1e7, 1e18), ("Tier 2 (Rs 20 lakh-1 crore)", 2e6, 1e7), ("Tier 3 (under Rs 20 lakh)", -1, 2e6)):
    g = [s for s in med if lo <= med[s] < hi]
    out.append(f"{lab}: {len(g)} companies, {len(set(g)&BANK)} banks, {len(set(g)&HYDRO)} hydropower, {100*sum(tot[s] for s in g)/T:.1f}% of turnover, median shares a day {st.median(shares[s] for s in g):,.0f}")
out.append(f"under Rs 10 lakh on a typical day: {sum(v < 1e6 for v in med.values())}; days without a trade, UNL: {idle.get('UNL')}")
def mid(s, a, b):
    v = {d: x for d, _, _, x in F[s] if a <= d <= b}
    return st.median([v.get(d, 0) for d in DAYS if a <= d <= b]) if len(v) > 5 else None
yr = [(mid(s, "2025-09-10", "2025-12-22"), med[s]) for s in med]; thin = [p for p in yr if p[0] and p[0] < 2e6]
out.append(f"in Tier 3 a year earlier: {len(thin)}; still there: {sum(p[1] < 2e6 for p in thin)}")
rat = []
for s, R in F.items():
    if re.search(r"\d", s) or not R or R[-1][1] <= 25: continue
    a, b = mid(s, "2021-06-01", "2021-08-31"), mid(s, "2022-06-01", "2022-08-31")
    if a and b is not None: rat.append(b / a)
out.append(f"summer 2022 / summer 2021 turnover, {len(rat)} companies: median {st.median(rat):.2f}; fell more than 70%: {100*sum(r < .3 for r in rat)/len(rat):.0f}%")
M = {}
for R in F.values():
    for d, _, _, x in R: M[d] = M.get(d, 0) + x
allv = sum(v for d, v in M.items() if "2020-07-01" <= d <= "2022-09-30")
for lab, a, b in (("Jul-Oct 2020", "2020-07-01", "2020-10-31"), ("Jun-Sep 2021", "2021-06-01", "2021-09-30"), ("Jun-Sep 2022", "2022-06-01", "2022-09-30")):
    out.append(f"{lab}: {100*sum(v for d, v in M.items() if a <= d <= b)/allv:.1f}% of all turnover, Jul 2020-Sep 2022")
fy = {d: v for d, v in M.items() if "2025-07-17" <= d <= "2026-07-16"}
for lab, G in (("hydropower", HYDRO), ("commercial banks", BANK)):
    out.append(f"FY 2025/26, {lab}: {100*sum(x for s in G if s in F for d, _, _, x in F[s] if d in fy)/sum(fy.values()):.1f}% of turnover")
def vol(s):
    c = [x[1] for x in F[s]][-121:]
    return st.pstdev([math.log(b / a) for a, b in zip(c, c[1:]) if abs(b / a - 1) < .16])
byday = sorted(med, key=lambda s: -med[s])
out.append(f"daily movement: commercial banks {100*st.median(vol(s) for s in BANK if s in med):.2f}%, 50 thinnest companies {100*st.median(vol(s) for s in byday[-50:]):.2f}%")
txt = "\n".join(out) + "\n"; print(txt)
Path(__file__).with_name("liquidity-pyramid-results-2026.txt").write_text(txt, encoding="utf-8")
