"""Figures behind Case Studies 9 to 11 (Chapters 91-93; 23 Dec 2026), from daily NEPSE prices and the companies' own reports.
Prices are raw closes. Usage: python3 case_study_checks_9_11_2026.py <path to nepse-data/data/company-wise>
"""
import csv, os, sys
from datetime import date
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"; END = "2026-12-22"
def load(s):
    o = {}
    for r in csv.DictReader(open(os.path.join(SRC, s + ".csv"), encoding="utf-8")):
        try: o[r["published_date"]] = (float(r["close"]), float(r["per_change"] or "nan"))
        except ValueError: pass
    return dict(sorted(o.items()))
at = lambda p, d: [(k, v[0]) for k, v in p.items() if k <= d][-1]
def irr(flows):
    lo, hi = -0.9, 5.0; t0 = flows[0][0]
    f = lambda r: sum(c / (1 + r) ** ((t - t0).days / 365.25) for t, c in flows)
    for _ in range(200):
        m = (lo + hi) / 2
        if f(m) > 0: lo = m
        else: hi = m
    return 100 * m
u = load("UPPER"); px = at(u, END)[1]; hi = max(u, key=lambda d: u[d][0])
print(f"Ch 91 Upper Tamakoshi: first close {next(iter(u))} Rs {next(iter(u.values()))[0]:.0f}; highest close {hi} Rs {u[hi][0]:.0f}; {END} Rs {px:.1f}")
D = date(2026, 12, 22)
def case(n, d, c):
    fl = [(d, -100 * c), (date(2023, 10, 9), -10000), (D, 200 * px)]
    print(f"   {n}: 100 shares at Rs {c:.0f} plus 100 rights shares at Rs 100 = Rs {100*c+10000:,.0f}; now 200 shares = Rs {200*px:,.0f} ({100*(200*px/(100*c+10000)-1):+.0f}%), {irr(fl):+.1f}% a year; no dividend was paid")
case("public issue, Nov 2018", date(2018, 11, 27), 100); f0 = next(iter(u)); case("first trading day", date.fromisoformat(f0), u[f0][0]); case("highest close", date.fromisoformat(hi), u[hi][0])
q1, q1p, fy = 1655.94, 1674.69, 925.93; t = fy + q1 - q1p; sh = 211.8
print(f"   profit (Rs million): year to mid-Jul 2026 {fy}, of which first quarter {q1p}, other three quarters {fy-q1p:.0f}; first quarter 2083/84 {q1}; last twelve months {t:.0f} = EPS {t/sh:.2f}, P/E {px/(t/sh):.1f}; P/E on 'annualised' Q1 EPS 31.27: {px/31.27:.1f}")
ebit = 6080.31; intr = 5152.28; dep = 3614.61; loan = 66574.76 + 1848.12
print(f"   operating profit / finance cost = {ebit/intr:.2f}; loans Rs {loan/1000:.1f} arba; one percentage point of interest = Rs {loan/100:.0f} million = {100*loan/100/fy:.0f}% of the year's profit; ROE {100*fy/9421.07:.1f}%")
print(f"   cost, like with like (Rs arba): first plan 35 + 14 interest = 49; CEO July 2021 53 + 32 = 85 ({100*(85/49-1):+.0f}%), construction {100*(53/35-1):+.0f}%, interest {100*(32/14-1):+.0f}%; final 89 against 49 {100*(89/49-1):+.0f}%; 89 against 35 {100*(89/35-1):+.0f}%")
n = load("NLIC"); p = at(n, END)[1]
print(f"Ch 92 Nepal Life (Rs million, company reports): year 2080/81 claims paid {14995.6-260.9:.0f} net of reinsurance = {100*(14995.6-260.9)/40110.2:.0f}% of net premium 40,110; addition to policy liabilities 34,728; total shown as 'net benefits and claims' 49,463")
print(f"   year 2082/83 claims paid {21579.2-427.4:.0f} = {100*(21579.2-427.4)/53454:.0f}% of premium 53,454; addition to liabilities 41,691")
t = 465.45 + 153.5 - 215.5; print(f"   price Rs {p:.0f}; EPS 2082/83 Rs 4.91, P/E {p/4.91:.0f}; last twelve months profit {t:.0f} = EPS {t/94.802:.2f}, P/E {p/(t/94.802):.0f}; P/B {p/127.78:.2f}")
s = load("SHL"); p = at(s, END)[1]; b = at(s, "2026-12-15")[1]
t = 781.86 + 142.38 - 123.59; print(f"Ch 93 Soaltee: last close with the dividend 15 Dec 2026 Rs {b:.0f}, {END} Rs {p:.0f} after 20% bonus; cash dividend Rs 1.68 = {100*1.684/b:.2f}% of the price; EPS last twelve months Rs {t/117.515:.2f}, P/E {b/(t/117.515):.0f}")
print(f"   room revenue 647.47 of operating revenue 2,926.76 = {100*647.47/2926.76:.0f}%; RevPAR check {0.6104*10378:.0f}; RevPAR change on the year {100*(6334/5625-1):+.1f}%; 105 of 280 rooms closed for renovation = {100*105/280:.0f}%")
print("   if room revenue were halved with nothing else changed, operating revenue would fall " + f"{50*647.47/2926.76:.0f}%")
