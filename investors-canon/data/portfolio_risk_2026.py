"""Selling into a falling share, sector turnover, and how many shares are enough (Chapters 56, 58, 60, 61; 23 Dec 2026).
1. Turnover on days a share closed at its lower limit (daily limit less one point), against the median of its previous 20 sessions.
2. Median daily turnover by sector, last 60 sessions (days without a trade count as zero).
3. Risk of random equal-weight portfolios of n shares, monthly returns Jan 2018 - Nov 2026.
4. Median fall of the sectors not covered by sector-falls-2021-2022.csv, 18 Aug 2021 - 25 Sep 2022, and what that year would have done to the example portfolios of Chapters 60 and 61.
5. Median fall by sector, 27 Jul 2016 - 1 Jul 2018, leaving out days beyond the 10% limit (rights issues, not market moves).
6. Median change in the year after September 2022.
7. Turnover during runs at the upper limit (upper-circuit-runs-2015-2026.csv; Chapter 65).
Daily % changes are NEPSE's own (they allow for bonus-share book closures); moves above 40% are treated as data errors.
Dividends are not included, and only companies that survived the whole period are in part 3.
Usage: python3 portfolio_risk_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, random, re, statistics as st, sys
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
BANK = set("NABIL GBIME EBL LSL NIMB SBL SCB KBL PCBL SANIMA NICA NMB ADBL SBI HBL NBL PRVU CZBIL MBL".split())
LIFE = set("ALICL LICN NLIC RNLI HLI ILI CLI GMLI SNLI SRLI PMLI SJLIC".split())
BONDS = {"SCBD", "NIFRAGED", "SHINED", "HEIP"}
HYDRO = {r["symbol"].strip() for r in csv.DictReader(open(Path(__file__).with_name("real-example-hydro-peers.csv"), encoding="utf-8"))}
F = {}
for p in sorted(glob.glob(os.path.join(SRC, "*.csv"))):
    s = os.path.basename(p)[:-4]; rows = []
    if re.search(r"\d", s) or s in BONDS: continue
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: rows.append((r["published_date"], float(r["per_change"]), float(r["close"]), float(r["traded_amount"])))
        except ValueError: continue
        if any(x != x for x in rows[-1][1:]): rows.pop()
    rows = sorted(set(rows))
    if len(rows) >= 60 and st.median(r[2] for r in rows) >= 30: F[s] = rows
F = {s: R for s, R in F.items() if not ((s.endswith("PO") and s[:-2] in F) or (s.endswith("P") and s[:-1] in F))}
def sector(s):
    if s in BANK: return "Commercial banks"
    if s in HYDRO: return "Hydropower"
    if s in LIFE: return "Life insurance"
    if re.search(r"(LBSL|MBSL|LBBL|LBS)$|^(CBBL|DDBL|SKBBL|FMDBL|SWBBL|MSLB|MLBBL|NMFBS|GMFBS|SMFBS|NUBL|SMATA|WNLB|KMCDB|SLBBL|MERO|RSDC|USLB|JSLBB|SMB|FOWAD|SHLB|UNLB|NADEP|ILBS|GILB|NMLBBL|GBLBS|SABBL|ANLB|HLBSL|SWMF|NESDO)$", s): return "Microfinance"
    return "Other"
out = []
R1, after, two = [], {5: [], 20: []}, [0, 0]
for s, R in F.items():
    for i in range(60, len(R)):
        d, c, _, a = R[i]
        if d < "2015" or abs(c) > 40: continue
        lim = 15 if d >= "2026-04-20" else 10
        if c > -(lim - 1): continue
        m = st.median(x[3] for x in R[i-20:i])
        if m <= 0: continue
        R1.append(a / m)
        for k in after:
            q = R[i+1:i+k+1]
            if len(q) == k and all(abs(x[1]) <= 40 for x in q):
                v = 1.0
                for x in q: v *= 1 + x[1] / 100
                after[k].append((v - 1) * 100)
        if i + 1 < len(R):
            l2 = 15 if R[i+1][0] >= "2026-04-20" else 10; two[0] += 1; two[1] += R[i+1][1] <= -(l2 - 1)
R1.sort(); n = len(R1)
out.append(f"1. {n:,} lower-limit closes since 2015. Turnover that day against the share's normal (median of 20 sessions): "
           f"median {R1[n//2]:.2f} times; at or above normal {100*sum(r>=1 for r in R1)/n:.0f}%; under half {100*sum(r<.5 for r in R1)/n:.0f}%; under a quarter {100*sum(r<.25 for r in R1)/n:.0f}%; under a tenth {100*sum(r<.1 for r in R1)/n:.0f}%")
out.append(f"   at the lower limit again the next session: {100*two[1]/two[0]:.0f}%")
for k, v in after.items(): out.append(f"   {k} sessions later: median {st.median(v):+.1f}%, lower in {100*sum(x < 0 for x in v)/len(v):.0f}%")
DAYS = sorted({x[0] for R in F.values() for x in R}); W = DAYS[-60:]
sec = {}
for s, R in F.items():
    m = {d: a for d, _, _, a in R if d >= W[0]}
    if len(m) < 5 or R[-1][0] < DAYS[-10]: continue
    sec.setdefault(sector(s), []).append(st.median(m.get(d, 0) for d in W))
out.append(f"2. Typical daily turnover, Rs lakh, {W[0]} to {W[-1]}: lowest quarter / middle / highest quarter")
for k, v in sec.items():
    q = st.quantiles(v, n=4); out.append(f"   {k} ({len(v)}): {q[0]/1e5:.0f} / {q[1]/1e5:.0f} / {q[2]/1e5:.0f}")
months = [f"{y}-{m:02d}" for y in range(2018, 2027) for m in range(1, 13) if f"{y}-{m:02d}" <= "2026-11"]
M = {}
for s, R in F.items():
    v = dict.fromkeys(months, None); bad = False
    for d, c, _, _ in R:
        k = d[:7]
        if k in v:
            if abs(c) > 40: bad = True; break
            v[k] = (1.0 if v[k] is None else v[k]) * (1 + c / 100)
    miss = sum(x is None for x in v.values())
    if not bad and miss <= 6: M[s] = [(x or 1.0) - 1 for x in v.values()]
def risk(names):
    r = [st.mean(M[s][i] for s in names) for i in range(len(months))]
    v = pk = 1.0; dd = 0
    for x in r: v *= 1 + x; pk = max(pk, v); dd = max(dd, 1 - v / pk)
    return st.stdev(r) * 100, dd * 100
random.seed(60)
allm = sorted(M); banks = [s for s in allm if s in BANK]
sd_all = risk(allm)
out.append(f"3. {len(allm)} shares with a full record ({len(banks)} commercial banks), {len(months)} months. Average of 2,000 random picks: typical monthly swing (standard deviation), worst fall on month-end values")
for lab, pool, ns in (("any sector", allm, (1, 3, 5, 8, 12, 18, 25, 40)), ("banks only", banks, (1, 3, 5, 8, 12))):
    for k in ns:
        if k > len(pool): continue
        z = [risk(random.sample(pool, k)) for _ in range(2000)]
        out.append(f"   {k:2d} shares, {lab}: {st.mean(a for a,_ in z):.1f}%, {st.mean(b for _,b in z):.0f}%")
out.append(f"   all {len(allm)}: {sd_all[0]:.1f}%, {sd_all[1]:.0f}%")
G = {"Finance companies": "CFCL GFCL GMFIL GUFL ICFC JFL MFIL MPFL NFS PFL PROFL RLFL SFCL SIFC BFC",
 "Development banks": "CORBL EDBL GBBL GRDBL JBBL KSBBL LBBL MDB MLBL MNBBL SADBL SAPDBL SHBL SHINE SINDU",
 "Non-life insurance": "HEI IGI NICL NIL NLG PRIN RBCL SALICO SGIC SICL SIL UAIL PICL PIC",
 "Hotels and manufacturing": "SHL TRH OHL CGH CITY KDL BNT HDL SHIVM UNL GCIL SARBTM SONA BNL NLO",
 "Trading": "STC BBC"}
H = {"Commercial banks": "ADBL GBIME NMB PCBL NBL PRVU SBL KBL MBL NICA SANIMA CZBIL SCB NABIL EBL SBI HBL NIMB LSL",
 "Microfinance": "CBBL DDBL SKBBL FMDBL SWBBL MSLB MLBBL NMFBS GMFBS SMFBS NUBL SMATA WNLB KMCDB SLBBL MERO RSDC USLB JSLBB FOWAD NADEP ILBS GILB NICLBSL LLBS ALBSL ACLBSL GLBSL",
 "Hydropower": "AHPC AKJCL AKPL API BARUN BPCL CHCL DHPL HPPL HDHPC KPCL NHPC NGPL PMHPL RHPC SHPC SJCL SPDL UMHL UPPER RADHI",
 "Life insurance": "ALICL LICN NLIC PLIC RLI SLI NLICL ULI GLICL JLI"}
def fall(s, a, b, cap):
    v, n = 1.0, 0
    p = os.path.join(SRC, s + ".csv")
    if not os.path.exists(p): return None
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: c = float(r["per_change"])
        except ValueError: continue
        if a < r["published_date"] <= b and c == c:
            n += 1
            if abs(c) > 40 and not cap: return None
            if cap and abs(c) > cap: continue
            v *= 1 + c / 100
    return (v - 1) * 100 if n >= 100 else None
def med(names, *w):
    z = [x for x in (fall(s, *w) for s in names.split()) if x is not None]
    return st.median(z), len(z)
X = {"Commercial banks": -42, "Hydropower": -59, "Life insurance": -48, "Microfinance": -42}  # sector-falls-2021-2022-summary.txt
out.append("4. Median share, 18 Aug 2021 - 25 Sep 2022 (commercial banks -42%, hydropower -59%, life insurance -48%, microfinance -42% are in sector-falls-2021-2022-summary.txt)")
for g, s in G.items():
    m, k = med(s, "2021-08-18", "2022-09-25", 0); X[g] = m; out.append(f"   {g} ({k}): {m:.0f}%")
def port(w): return sum(X[g] * p / 100 for g, p in w.items())
A = {"Commercial banks": 25, "Finance companies": 15, "Hydropower": 25, "Life insurance": 7.5, "Non-life insurance": 7.5, "Hotels and manufacturing": 10, "Microfinance": 10}
B = {"Commercial banks": 22, "Development banks": 5, "Finance companies": 3, "Microfinance": 5, "Life insurance": 7, "Non-life insurance": 6, "Hydropower": 18, "Hotels and manufacturing": 10, "Trading": 4}
out.append(f"   Chapter 61 example (40% banks and finance): {port(A):.0f}%")
out.append(f"   Chapter 60 fourteen-name example: {port(B):.0f}% with its 20% cash; the shares alone {port(B)/0.8:.0f}%")
out.append("5. Median share, 27 Jul 2016 - 1 Jul 2018")
for g, s in {**H, **G}.items():
    if g == "Trading": continue
    m, k = med(s, "2016-07-27", "2018-07-01", 10.6); out.append(f"   {g} ({k}): {m:.0f}%")
out.append("6. Median share, 25 Sep 2022 - 30 Sep 2023")
for g in ("Microfinance", "Finance companies", "Commercial banks"):
    m, k = med({**H, **G}[g], "2022-09-25", "2023-09-30", 0); out.append(f"   {g} ({k}): {m:+.0f}%")
U = list(csv.DictReader(l for l in open(Path(__file__).with_name("upper-circuit-runs-2015-2026.csv"), encoding="utf-8") if not l.startswith("#")))
z = []
for x in U:
    R = F.get(x["symbol"], []); k = [i for i, r in enumerate(R) if r[0] == x["third_circuit_day"]]
    if k and k[0] >= 12:
        m = st.median(r[3] for r in R[max(0, k[0]-22):k[0]-2])
        if m > 0: z.append(R[k[0]][3] / m)
out.append(f"7. Runs of three or more days at the upper limit: {len(U)}, of which hydropower {sum(x['symbol'] in HYDRO for x in U)}. Turnover on the third day against normal: median {st.median(z):.1f} times ({len(z)} runs); median change 20 sessions later {st.median(float(x['return_20d_pct']) for x in U if x['return_20d_pct']):.1f}%")
print("\n".join(out))
