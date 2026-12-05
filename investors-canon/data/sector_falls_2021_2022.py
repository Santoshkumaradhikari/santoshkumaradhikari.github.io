"""How far each NEPSE sector fell in the 2021-22 liquidity squeeze (Chapter 6, Lesson 6.6; Nepal fit check of 4 Dec 2026).

Return of each share from the index peak (18 Aug 2021) to 25 Sep 2022, built by compounding the daily % changes NEPSE
publishes (these allow for bonus-share book closures; checked on NABIL). Shares with a daily move above 40% are skipped
as data errors. The median share of each sector is the figure used in the chapter's stress test.

Usage: python3 sector_falls_2021_2022.py <path to nepse-data/data/company-wise>   (writes sector-falls-2021-2022.csv)
"""
import csv, os, re, statistics as st, sys
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
A, B = "2021-08-18", "2022-09-25"
GROUPS = {
    "Commercial banks": "ADBL GBIME NMB PCBL NBB NBL NCCB PRVU SBL SRBL BOKL KBL MBL NICA SANIMA LBL MEGA CZBIL CCBL SCB NABIL CBL EBL SBI HBL".split(),
    "Hydropower": "AHPC AKJCL AKPL API BARUN BPCL CHCL DHPL HPPL HDHPC KPCL NHPC NGPL PMHPL RHPC SHPC SJCL SPDL UMHL UPPER UPCL NHDL RADHI GHL KKHC LEC JOSHI RURU SSHL MHNL PPCL".split(),
    "Life insurance": "ALICL LICN NLIC PLIC RLI SLI NLICL ULI GLICL JLI".split(),
}
syms = sorted(f[:-4] for f in os.listdir(SRC) if f.endswith(".csv"))
GROUPS["Microfinance"] = [s for s in syms if re.search(r"(LBSL|MBSL|BBL|LBS|MF)$", s) and s not in GROUPS["Commercial banks"]]

def ret(s):
    p = os.path.join(SRC, s + ".csv")
    if not os.path.exists(p): return None
    v, n = 1.0, 0
    for x in csv.DictReader(open(p)):
        if A < x["published_date"] <= B:
            try: c = float(x["per_change"])
            except ValueError: continue
            if c != c: continue
            if abs(c) > 40: return None
            v *= 1 + c / 100; n += 1
    return v - 1 if n > 50 else None

out = Path(__file__).with_name("sector-falls-2021-2022.csv")
with out.open("w", newline="") as f:
    w = csv.writer(f); w.writerow(["sector", "symbol", "return_18aug2021_to_25sep2022_pct"])
    for g, ss in GROUPS.items():
        r = [(s, ret(s)) for s in ss]; r = [(s, x) for s, x in r if x is not None]
        for s, x in r: w.writerow([g, s, f"{x*100:.1f}"])
        xs = [x for _, x in r]
        print(f"{g:17s} n={len(xs):3d}  median {st.median(xs)*100:+.0f}%  25th-75th {st.quantiles(xs, n=4)[0]*100:+.0f}% to {st.quantiles(xs, n=4)[2]*100:+.0f}%  fell >30%: {sum(x < -0.3 for x in xs)}/{len(xs)}")
print("NEPSE index, 18 Aug 2021 (3,198.60) to 25 Sep 2022 (about 1,815): about -43%")
