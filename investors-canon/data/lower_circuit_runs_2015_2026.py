"""Every three-day LOWER-circuit run on NEPSE, Jan 2015 to Nov 2026, and what followed (Chapter 12; Nepal fit check, 5 Dec 2026).
Mirror image of upper-circuit-runs-2015-2026.csv. A lower-circuit day = NEPSE's own daily % change within 1 point of the
limit (-10% before 20 Apr 2026, -15% from then). First 120 trading days after listing excluded; funds and debentures
(median price under Rs 30, or symbols ending in D, MF or Fund names) excluded. Returns from the close of the third day,
built from NEPSE's daily % changes (these allow for bonus-share book closures). A run is counted once, on its third day.
Usage: python3 lower_circuit_runs_2015_2026.py <path to nepse-data/data/company-wise>
"""
import csv, os, re, statistics as st, sys
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
out = []
for fn in sorted(os.listdir(SRC)):
    s = fn[:-4]
    if re.search(r"(D\d*|MF|F\d|GF|SF)$", s): continue
    rows = []
    for x in csv.DictReader(open(os.path.join(SRC, fn))):
        try: rows.append((x["published_date"], float(x["per_change"]), float(x["close"])))
        except ValueError: pass
    if len(rows) < 200 or st.median(c for _, _, c in rows) < 30: continue
    run = 0
    for i, (d, pc, c) in enumerate(rows):
        lim = 15 if d >= "2026-04-20" else 10
        hit = pc <= -(lim - 1)
        run = run + 1 if hit else 0
        if run == 3 and i >= 120 and d >= "2015-01-01" and abs(pc) < 40:
            def fwd(n):
                if i + n >= len(rows): return None
                v = 1.0
                for _, p, _ in rows[i + 1:i + n + 1]:
                    if abs(p) > 40: return None
                    v *= 1 + p / 100
                return (v - 1) * 100
            out.append([s, d, c, fwd(5), fwd(20), fwd(60), fwd(120)])
p = Path(__file__).with_name("lower-circuit-runs-2015-2026.csv")
with p.open("w", newline="") as f:
    w = csv.writer(f); w.writerow(["symbol", "third_circuit_day", "close_rs", "return_5d_pct", "return_20d_pct", "return_60d_pct", "return_120d_pct"])
    for r in out: w.writerow([r[0], r[1], r[2]] + ["" if v is None else f"{v:.1f}" for v in r[3:]])
print(f"{len(out)} runs in {len(set(r[0] for r in out))} companies")
for k, lab in [(3, "5 days"), (4, "20 days"), (5, "60 days"), (6, "120 days")]:
    v = [r[k] for r in out if r[k] is not None]
    print(f"  after {lab:8s}: n={len(v)} median {st.median(v):+.1f}%  share lower than day 3: {sum(x < 0 for x in v)/len(v)*100:.0f}%  more than 20% lower: {sum(x < -20 for x in v)/len(v)*100:.0f}%")
yrs = {}
for r in out: yrs.setdefault(r[1][:4], 0); yrs[r[1][:4]] += 1
print("  by year:", yrs)
