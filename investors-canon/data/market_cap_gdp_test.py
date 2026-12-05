"""Does NEPSE's market-value-to-GDP ratio say anything about the next year? (Chapter 7; Nepal fit check, 5 Dec 2026)
Compares the book's old fixed lines (above 80% = ask questions, below 40% = may be cheap) with a relative reading:
the ratio divided by its own average of the previous five fiscal years. Price returns, mid-July to mid-July.
The 0.9 and 1.4 cut-offs were chosen AFTER looking at these data, and there are only 16 yearly readings.
Run: python3 market_cap_gdp_test.py
"""
import csv, statistics as st
from pathlib import Path
rows = [r for r in csv.DictReader(l for l in Path(__file__).with_name("market-cap-gdp-nepal-2004-2024.csv").open() if not l.startswith("#"))]
ratio = {int(r["ad_year_end"]): float(r["mcap_pct_gdp"]) for r in rows if r["mcap_pct_gdp"]}
idx = {int(r["ad_year_end"]): float(r["nepse_close_mid_july"]) for r in rows if r["nepse_close_mid_july"]}
res = []
for y in sorted(ratio):
    if y - 5 in ratio and y in idx and y + 1 in idx:
        avg5 = st.mean(ratio[y - k] for k in range(1, 6))
        res.append((y, ratio[y], avg5, ratio[y] / avg5, (idx[y + 1] / idx[y] - 1) * 100))
print("year  ratio  5yr-avg  relative  NEPSE next year")
for y, r, a, rel, nx in res:
    print(f"{y}  {r:5.1f}  {a:6.1f}   {rel:5.2f}    {nx:+6.1f}%")
def zone(name, test):
    z = [nx for _, r, _, rel, nx in res if test(r, rel)]
    if z: print(f"{name:34s} times {len(z):2d}  up next year {sum(x > 0 for x in z)}  median {st.median(z):+.1f}%")
    else: print(f"{name:34s} times  0")
print()
zone("old line: above 80%", lambda r, rel: r > 80)
zone("old line: below 40%", lambda r, rel: r < 40)
zone("relative: at or below 0.9x", lambda r, rel: rel <= 0.9)
zone("relative: between", lambda r, rel: 0.9 < rel < 1.4)
zone("relative: at or above 1.4x", lambda r, rel: rel >= 1.4)
