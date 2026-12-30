"""Five-name sector-classification sensitivity (30 Dec 2026; separate from the frozen published original).

This reproduces the same historical price-return calculation with five known development-bank symbols
removed from the regex-selected microfinance group and assigned to a separate group.
Not a complete official point-in-time classification; historical original and results remain unchanged.

Average pairwise correlation of monthly returns, Jan 2015 - Nov 2026, between shares
   in the same sector and in different sectors.
Returns are built from NEPSE's own daily % changes (these allow for bonus-share book closures); days with a move above
40% are treated as data errors and the share-period is skipped. Dividends are not included.
Usage: python3 share_correlation_classification_sensitivity_2026.py <path to nepse-data/data/company-wise>
"""
import csv, os, re, statistics as st, sys, itertools, random
from collections import defaultdict
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
G = {
 "Banks": "ADBL GBIME NMB PCBL NBB NBL NCCB PRVU SBL SRBL BOKL KBL MBL NICA SANIMA LBL MEGA CZBIL CCBL SCB NABIL CBL EBL SBI HBL".split(),
 "Hydropower": "AHPC AKJCL AKPL API BARUN BPCL CHCL DHPL HPPL HDHPC KPCL NHPC NGPL PMHPL RHPC SHPC SJCL SPDL UMHL UPPER UPCL NHDL RADHI GHL KKHC LEC JOSHI RURU SSHL MHNL PPCL".split(),
 "Life insurance": "ALICL LICN NLIC PLIC RLI SLI NLICL ULI GLICL JLI".split(),
}
syms = sorted(f[:-4] for f in os.listdir(SRC) if f.endswith(".csv"))
G["Microfinance"] = [s for s in syms if re.search(r"(LBSL|MBSL|BBL|LBS|MF)$", s) and s not in G["Banks"]]
# Identified in independent audit Pass 16 using the NRB licensed-BFI list.
DEVELOPMENT = {"GBBL", "JBBL", "KSBBL", "LBBL", "MNBBL"}
G["Development banks"] = sorted(DEVELOPMENT.intersection(syms))
G["Microfinance"] = [s for s in G["Microfinance"] if s not in DEVELOPMENT]
assert not (set(G["Microfinance"]) & DEVELOPMENT)
data = {}
for g, ss in G.items():
    for s in ss:
        p = os.path.join(SRC, s + ".csv")
        if not os.path.exists(p): continue
        rows = []
        for x in csv.DictReader(open(p)):
            try: c = float(x["per_change"])
            except ValueError: continue
            if c == c: rows.append((x["published_date"], c))
        data[(g, s)] = rows
def ret(rows, a, b):
    v, n = 1.0, 0
    for d, c in rows:
        if a <= d < b:
            if abs(c) > 40: return None
            v *= 1 + c / 100; n += 1
    return v - 1 if n > 60 else None
print("Five-name classification sensitivity: monthly price returns, Jan 2015 - Nov 2026")
months = [f"{y}-{m:02d}" for y in range(2015, 2027) for m in range(1, 13) if f"{y}-{m:02d}" <= "2026-11"]
mret = {}
for k, rows in data.items():
    byM = defaultdict(lambda: 1.0); bad = set()
    for d, c in rows:
        if d < "2015-01-01": continue
        if abs(c) > 40: bad.add(d[:7]); continue
        byM[d[:7]] *= 1 + c / 100
    series = [byM[m] - 1 if (m in byM and m not in bad) else None for m in months]
    if sum(v is not None for v in series) >= 100: mret[k] = series
def corr(x, y):
    pr = [(a, b) for a, b in zip(x, y) if a is not None and b is not None]
    if len(pr) < 60: return None
    xa, ya = zip(*pr); mx, my = st.mean(xa), st.mean(ya)
    num = sum((a - mx) * (b - my) for a, b in pr); den = (sum((a - mx) ** 2 for a in xa) * sum((b - my) ** 2 for b in ya)) ** .5
    return num / den if den else None
keys = list(mret)
within, across = defaultdict(list), []
for k1, k2 in itertools.combinations(keys, 2):
    c = corr(mret[k1], mret[k2])
    if c is None: continue
    (within[k1[0]] if k1[0] == k2[0] else across).append(c)
for g, v in within.items(): print(f"  within {g:15s}: average {st.mean(v):.5f} ({len(v)} pairs)")
print(f"  across sectors        : average {st.mean(across):.5f} ({len(across)} pairs)")
