"""What happens after a sudden volume spike with a big price jump on NEPSE? (Chapter 21; Nepal fit check, 5 Dec 2026)
Event: a day when a share's traded value is at least 5 times its median day over the previous 60 trading days AND its
price rises 5% or more (NEPSE's own daily % change), Jan 2015 to Nov 2026. First 120 trading days after listing,
funds and debentures (median price under Rs 30) excluded; at most one event per share per 20 trading days.
Returns from that day's close over the next 5, 20 and 60 trading days, built from NEPSE's daily % changes (these
allow for bonus-share book closures). Benchmark: the same horizon for every share-day in the same calendar year.
We cannot see the news, so 'spike' here means unusual trading, not proven insider trading.
Usage: python3 volume_spikes_2015_2026.py <path to nepse-data/data/company-wise>
"""
import csv, os, statistics as st, sys, random
from pathlib import Path
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
random.seed(1)
ev, base = [], {}
for fn in sorted(os.listdir(SRC)):
    rows = []
    for x in csv.DictReader(open(os.path.join(SRC, fn))):
        try: rows.append((x["published_date"], float(x["per_change"]), float(x["close"]), float(x["traded_amount"])))
        except ValueError: pass
    if len(rows) < 300 or st.median(r[2] for r in rows) < 30: continue
    def fwd(i, n):
        if i + n >= len(rows): return None
        v = 1.0
        for r in rows[i + 1:i + n + 1]:
            if abs(r[1]) > 40 or r[1] != r[1]: return None
            v *= 1 + r[1] / 100
        return (v - 1) * 100
    last = -99
    for i in range(120, len(rows)):
        d, pc, c, amt = rows[i]
        if d < "2015-01-01" or pc != pc: continue
        if random.random() < 0.05:
            f = fwd(i, 20)
            if f is not None: base.setdefault(d[:4], []).append(f)
        win = [r[3] for r in rows[i - 60:i] if r[3] > 0]
        if len(win) < 30 or i - last < 20: continue
        if amt >= 5 * st.median(win) and 5 <= pc < 40:
            ev.append((fn[:-4], d, pc, amt / st.median(win), fwd(i, 5), fwd(i, 20), fwd(i, 60)))
            last = i
p = Path(__file__).with_name("volume-spikes-2015-2026.csv")
with p.open("w", newline="") as f:
    w = csv.writer(f); w.writerow(["symbol", "date", "day_change_pct", "turnover_x_median", "ret_5d_pct", "ret_20d_pct", "ret_60d_pct"])
    for e in ev: w.writerow([e[0], e[1], f"{e[2]:.1f}", f"{e[3]:.1f}"] + ["" if v is None else f"{v:.1f}" for v in e[4:]])
print(f"{len(ev)} spike days in {len(set(e[0] for e in ev))} shares")
for k, lab in [(4, "5 days"), (5, "20 days"), (6, "60 days")]:
    v = [e[k] for e in ev if e[k] is not None]
    print(f"  after {lab:7s}: median {st.median(v):+.1f}%  lower than spike close: {sum(x < 0 for x in v)/len(v)*100:.0f}%  n={len(v)}")
# year-matched benchmark for 20 days
gap = []
for e in ev:
    if e[5] is not None and e[1][:4] in base: gap.append(e[5] - st.median(base[e[1][:4]]))
print(f"  20 days, against the median share-day of the same year: median gap {st.median(gap):+.1f} points; behind in {sum(g < 0 for g in gap)/len(gap)*100:.0f}% of cases")
