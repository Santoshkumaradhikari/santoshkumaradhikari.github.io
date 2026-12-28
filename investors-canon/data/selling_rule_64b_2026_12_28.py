"""Checklist 64B selling rule - historical test, 2012-2026.

Rules written first: selling-rule-64b-rules-2026-12-28.txt
Data: https://github.com/Aabishkar2/nepse-data at commit 0fde53f0 (to 30 November 2026)
Usage:  python3 selling_rule_64b_2026_12_28.py <nepse-data/data/company-wise> <output folder>
Needs pandas and numpy, and liquidity_backtest_2012_2026.py in the same folder.
"""
import os
import sys

import numpy as np
import pandas as pd

from liquidity_backtest_2012_2026 import CAP_DAYS, adjusted, days_to_sell, load_universe

OUT = sys.argv[2] if len(sys.argv) > 2 else "."
ERAS = [("2012-2018", 2012, 2018), ("2019-2021", 2019, 2021), ("2022-2026", 2022, 2026)]
RULES = ("new", "v02", "old")


def limits(six_months, last20):
    """Largest position under each rule, in rupees."""
    mean6, med6, adv = six_months.mean(), np.median(six_months), last20.mean()
    return {"new": 0.5 * min(med6, adv),
            "v02": 0.5 * min(med6 if mean6 > 2 * med6 else mean6, adv),
            "old": 0.5 * adv}


def build():
    series = {s: adjusted(d)[0] for s, d in load_universe().items()}
    cal = pd.DatetimeIndex([x for x in sorted(set().union(*[set(s.date) for s in series.values()]))
                            if x >= pd.Timestamp("2011-01-01")])
    pos = {d: i for i, d in enumerate(cal)}
    amt = pd.DataFrame(0.0, index=cal, columns=sorted(series))
    idx = pd.DataFrame(np.nan, index=cal, columns=sorted(series))
    first, last = {}, {}
    for sym, s in series.items():
        last[sym] = s.date.max()
        s = s[s.date >= cal[0]].set_index("date")
        amt.loc[s.index, sym], idx.loc[s.index, sym] = s.amt.values, s.idx.values
        first[sym] = s.index.min() if len(s) else None
    ew = (1 + idx.pct_change(fill_method=None).mean(axis=1, skipna=True).fillna(0)).cumprod()
    month_ret = ew.groupby(cal.to_period("M")).last().pct_change()
    rows = []
    for m in pd.period_range("2012-01", "2026-10", freq="M"):
        days = cal[cal.to_period("M") == m]
        if not len(days):
            continue
        ti = pos[days[0]] - 1
        if ti < 20:
            continue
        t = cal[ti]
        lo = int(cal.searchsorted(t - pd.DateOffset(months=6), side="right"))
        for sym in amt.columns:
            f = first[sym]
            if f is None or pos.get(f, 10 ** 9) > ti - 250 or last[sym] < t:
                continue
            a = amt[sym].values
            last20 = a[ti - 19:ti + 1]
            if last20.mean() <= 0:
                continue
            L = limits(a[lo:ti + 1], last20)
            row = {"month": str(m), "symbol": sym, "stress_month": int(month_ret.get(m, 0) <= -0.10),
                   "data_ended_within_60_days": int(last[sym] < cal[min(ti + 60, len(cal) - 1)])}
            for r in RULES:
                row[f"limit_{r}_rs"] = round(L[r])
                row[f"days_{r}"] = days_to_sell(a[ti + 1:], L[r]) if L[r] > 0 else ""
            rows.append(row)
    return pd.DataFrame(rows)


def share(days, n):
    return (pd.to_numeric(days) <= n).mean() * 100


def year_range(g, col, n, reps=5000):
    """95% range for a success rate, resampling whole years."""
    x = pd.DataFrame({"y": g.month.str[:4], "ok": pd.to_numeric(g[col]) <= n}).groupby("y").ok.agg(["sum", "count"]).values
    pick = np.random.default_rng(64).integers(0, len(x), (reps, len(x)))
    v = x[pick, 0].sum(1) / x[pick, 1].sum(1) * 100
    return np.percentile(v, [2.5, 97.5])


def main():
    B = build()
    B.to_csv(os.path.join(OUT, "selling-rule-64b-monthly-2012-2026.csv"), index=False)
    say = print
    say(f"Share-months {len(B)}, shares {B.symbol.nunique()}, {B.month.min()} to {B.month.max()}; stress share-months {B.stress_month.sum()}")
    ok = B[B.limit_new_rs > 0]
    say(f"NEW limit is zero in {100 * (B.limit_new_rs == 0).mean():.1f}% of share-months; the rest is judged below\n")
    y = ok.month.str[:4].astype(int)
    groups = [("All ordinary months", ok[ok.stress_month == 0])]
    groups += [(f"  {n}", ok[(ok.stress_month == 0) & y.between(a, b)]) for n, a, b in ERAS]
    groups += [("Stress months", ok[ok.stress_month == 1])]
    groups += [("Ordinary, data-ended shares left out", ok[(ok.stress_month == 0) & (ok.data_ended_within_60_days == 0)])]
    say(f"{'':38}{'n':>7} | " + " | ".join(f"{r.upper():^31}" for r in RULES))
    say(f"{'':38}{'':>7} | " + " | ".join(f"{'<=5d':>6}{'<=10d':>7}{'<=20d':>7}{'mid':>5}{'>60d':>6}" for _ in RULES))
    for name, g in groups:
        say(f"{name:38}{len(g):7d} | " + " | ".join(
            f"{share(g['days_' + r], 5):6.1f}{share(g['days_' + r], 10):7.1f}{share(g['days_' + r], 20):7.1f}"
            f"{pd.to_numeric(g['days_' + r]).median():5.0f}{100 - share(g['days_' + r], CAP_DAYS):6.1f}" for r in RULES))
    g = groups[0][1]
    say("\n95% ranges, NEW, ordinary months, resampling whole years")
    for n in (5, 10, 20):
        a, b = year_range(g, "days_new", n)
        say(f"  within {n:2d} days: {share(g.days_new, n):.1f}% ({a:.1f} to {b:.1f})")
    d = pd.to_numeric(g.days_new)
    say(f"  days needed for 80 / 90 / 95 / 99 in 100 positions: {' / '.join(str(int(v)) for v in d.quantile([.8, .9, .95, .99], interpolation='higher'))}  (61 = more than 60)")
    ratio = g.limit_new_rs / g.limit_old_rs
    say(f"\nNEW limit as a share of OLD: middle {ratio.median():.2f}, quarter of cases below {ratio.quantile(.25):.2f}, at or above 0.99 in {100 * (ratio > .99).mean():.0f}%")
    say(f"NEW limit against V02: lower in {100 * (g.limit_new_rs < g.limit_v02_rs - 1).mean():.0f}%, higher in {100 * (g.limit_new_rs > g.limit_v02_rs + 1).mean():.1f}%, middle ratio {(g.limit_new_rs / g.limit_v02_rs).median():.2f}")
    say("\nBy six-month middle-day size (ordinary months; NEW)")
    for name, a, b in (("NEW limit under Rs 1 lakh", 0, 1e5), ("Rs 1 lakh to under 5 lakh", 1e5, 5e5), ("Rs 5 lakh to under 25 lakh", 5e5, 25e5), ("Rs 25 lakh or more", 25e5, 1e15)):
        h = g[(g.limit_new_rs >= a) & (g.limit_new_rs < b)]
        say(f"  {name:28}{len(h):7d}  <=5d {share(h.days_new, 5):5.1f}  <=10d {share(h.days_new, 10):5.1f}  <=20d {share(h.days_new, 20):5.1f}")
    say("\nWorst and best years, NEW within 10 days (ordinary months)")
    yy = g.assign(y=g.month.str[:4], k=pd.to_numeric(g.days_new) <= 10).groupby("y").k.agg(["mean", "size"])
    say("  " + ", ".join(f"{i} {100 * r['mean']:.0f}%" for i, r in yy.iterrows()))


if __name__ == "__main__":
    main()
