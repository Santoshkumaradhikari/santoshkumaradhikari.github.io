"""How many yearly records would show that the Canon's top third of banks earns more than all banks together?  (23 December 2026)
Uses only how far apart bank returns were in past years, never a Record 2 score.  Usage: python3 main_question_power_2026.py <company-wise folder>
"""
import glob, math, os, random, statistics as st, sys
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, here)
S = sys.argv[1]; src = open(os.path.join(here, "quality_value_2026.py"), encoding="utf-8").read()
g = {"__name__": "x", "__file__": os.path.join(here, "x.py")}; sys.argv = ["x", S]; exec(src[:src.index("def show(")], g)
NOW = "ADBL CZBIL EBL GBIME HBL KBL LSL MBL NABIL NBL NICA NIMB NMB PCBL PRVU SANIMA SBI SBL SCB".split()
D = {b: g["series"](b) for b in NOW if os.path.exists(f"{S}/{b}.csv")}; print(f"{len(D)} banks")
spread = []
for y in range(2014, 2026):
    a, z = f"{y}-01-15", f"{y + 1}-01-15"; r = []
    for d in D.values():
        t = [k for k in d if a < k <= z]
        if len(t) < 120: continue
        x = 1.0
        for k in t: x *= 1 + d[k] / 100
        r.append(100 * (x - 1))
    if len(r) >= 12: spread.append(st.stdev(r)); print(f"  {a} to {z}: {len(r)} banks, returns spread {st.stdev(r):.0f} points around their average")
s = st.median(spread); se = s * math.sqrt(1 / 6 - 1 / 19)
print(f"middle spread {s:.0f} points; luck alone moves the average of any 6 of 19 banks by about {se:.1f} points either way in a year")
for gap in (2, 3, 5, 8):
    n = next(n for n in range(1, 500) if gap * math.sqrt(n) / se >= 1.645 + 0.842)
    print(f"  true advantage of {gap} points a year: about {n} yearly records for an 80% chance of seeing it (one-sided 5%)")
