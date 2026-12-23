"""What dividends pay at today's prices, how long holders waited, and which sectors moved when (Chapters 67, 68, 69; 23 Dec 2026).
1. Cash yield = declared cash dividend for FY 2082/83 (cash-dividends-fy-2082-83.csv) / close of 22 Dec 2026. Cash that only covers the
   5% tax on the bonus (bonus x 5/95) is counted as no cash. Before the 5% dividend tax.
2. Share of start dates that ended in a loss after holding the NEPSE index 1 to 5 years (NRB quarter-ends, Oct 2015 - Jul 2026; no dividends).
3. Median change by sector in five periods. Daily moves beyond 15.5% (rights issues, data errors) are left out; no dividends.
4. IPO listings 2022-2026: length of the first upper-circuit run against the number of listings in the 90 days before.
Usage: python3 dividend_and_rotation_2026.py <path to nepse-data/data/company-wise>
"""
import csv, os, re, statistics as st, sys
from datetime import date
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"; HERE = Path(__file__).parent
rd = lambda f: list(csv.DictReader(l for l in open(HERE / f, encoding="utf-8") if not l.startswith("#")))
def prices(s):
    p = os.path.join(SRC, s + ".csv")
    return list(csv.DictReader(open(p, encoding="utf-8"))) if os.path.exists(p) else []
Y = {}; none = 0; D = rd("cash-dividends-fy-2082-83.csv")
for r in D:
    P = [x for x in prices(r["symbol"]) if x["published_date"] <= "2026-12-22"]
    if not P: continue
    b, c = float(r["bonus"]), float(r["cash"])
    if c <= b * 5 / 95 + 0.02: none += 1; continue
    Y[r["symbol"]] = 100 * c / float(sorted(P, key=lambda x: x["published_date"])[-1]["close"])
v = sorted(Y.values())
print(f"1. {len(D)} companies with a declared dividend: {none} paid no real cash (bonus only); {len(v)} paid cash")
print(f"   cash yield of those {len(v)}: median {st.median(v):.1f}%, highest quarter above {st.quantiles(v, n=4)[2]:.1f}%, above 3.2%: {sum(x > 3.2 for x in v)}")
print("   " + ", ".join(f"{s} {y:.1f}" for s, y in sorted(Y.items(), key=lambda t: -t[1])))
HY = {r["symbol"].strip() for r in rd("real-example-hydro-peers.csv")}; h = [r for r in D if r["symbol"] in HY]
print(f"   hydropower: {len(h)} declared, {sum(r['symbol'] in Y for r in h)} of them with real cash")
Q = [float(r["nepse"]) for r in rd("regime-test-data-2015-2026.csv")]
print("2. Holding the index, start at any quarter-end:")
for k in (4, 8, 12, 16, 20):
    d = [100 * (Q[i+k] / Q[i] - 1) for i in range(len(Q) - k)]
    print(f"   {k//4} years: loss in {sum(x < 0 for x in d)} of {len(d)}; middle result {st.median(d):+.0f}%; worst {min(d):+.0f}%")
G = {"Commercial banks": "ADBL GBIME NMB PCBL NBL PRVU SBL KBL MBL NICA SANIMA CZBIL SCB NABIL EBL SBI HBL NIMB LSL",
 "Development banks": "CORBL EDBL GBBL GRDBL JBBL KSBBL LBBL MDB MLBL MNBBL SADBL SAPDBL SHBL SHINE SINDU",
 "Finance companies": "CFCL GFCL GMFIL GUFL ICFC JFL MFIL MPFL NFS PFL PROFL RLFL SFCL SIFC BFC",
 "Microfinance": "CBBL DDBL SKBBL FMDBL SWBBL MSLB MLBBL NMFBS GMFBS SMFBS NUBL SMATA WNLB KMCDB SLBBL MERO RSDC USLB JSLBB FOWAD NADEP ILBS GILB NICLBSL LLBS ALBSL ACLBSL GLBSL",
 "Life insurance": "ALICL LICN NLIC PLIC RLI SLI NLICL ULI GLICL JLI RNLI HLI ILI CLI GMLI SNLI SRLI PMLI SJLIC",
 "Non-life insurance": "HEI IGI NICL NIL NLG PRIN RBCL SALICO SGIC SICL SIL UAIL PICL PIC",
 "Hydropower": "AHPC AKJCL AKPL API BARUN BPCL CHCL DHPL HPPL HDHPC KPCL NHPC NGPL PMHPL RHPC SHPC SJCL SPDL UMHL UPPER RADHI",
 "Hotels and manufacturing": "SHL TRH OHL CGH CITY KDL BNT HDL SHIVM UNL GCIL SARBTM SONA BNL NLO"}
def move(s, a, b):
    v, n = 1.0, 0
    for r in prices(s):
        try: c = float(r["per_change"])
        except ValueError: continue
        if a < r["published_date"] <= b and c == c:
            n += 1
            if abs(c) <= 15.5: v *= 1 + c / 100
    return 100 * (v - 1) if n >= 60 else None
print("3. Median share by sector (number of shares):")
for lab, a, b in (("Easy money, Jul 2020 - Aug 2021", "2020-07-15", "2021-08-18"), ("Tight money, Aug 2021 - Sep 2022", "2021-08-18", "2022-09-25"),
                  ("Repair, Sep 2022 - Oct 2023", "2022-09-25", "2023-10-31"), ("Falling rates, Oct 2023 - Oct 2024", "2023-10-31", "2024-10-31"),
                  ("Easy money, weak lending, Oct 2024 - Dec 2026", "2024-10-31", "2026-12-22")):
    o = []
    for g, x in G.items():
        z = [m for m in (move(s, a, b) for s in x.split()) if m is not None]
        if len(z) >= 4: o.append((st.median(z), g, len(z)))
    print(f"   {lab}: " + "; ".join(f"{g} {m:+.0f}% ({n})" for m, g, n in sorted(o, reverse=True)))
L = [(date.fromisoformat(r["first_day"]), int(r["circuit_days"])) for r in rd("ipo-study-2022-2026.csv")]
c = [(sum(0 < (d - e).days <= 90 for e, _ in L), n) for d, n in L if d >= date(2022, 4, 20)]
m = st.median(x for x, _ in c)
print(f"4. {len(c)} listings: busy periods (more than {m:g} listings in the 90 days before): median run {st.median(n for x, n in c if x > m):g} days ({sum(x > m for x, _ in c)}); quieter: {st.median(n for x, n in c if x <= m):g} days ({sum(x <= m for x, _ in c)})")
