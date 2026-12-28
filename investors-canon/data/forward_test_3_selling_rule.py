"""FT-3: forward test of the Checklist 64B selling rule. Rules: forward-test-3-registered-2026-12-28.txt

Usage:  python3 forward_test_3_selling_rule.py <nepse-data/data/company-wise> [first sizing month] [output folder]
The registered test starts at 2026-12 and covers twelve sizing months. Any other start is a rehearsal and gives no verdict.
Needs pandas, numpy, liquidity_backtest_2012_2026.py and selling_rule_64b_2026_12_28.py in the same folder.
"""
import os
import sys

import numpy as np
import pandas as pd

from liquidity_backtest_2012_2026 import CAP_DAYS, adjusted, days_to_sell, load_universe
from selling_rule_64b_2026_12_28 import limits

START = sys.argv[2] if len(sys.argv) > 2 else "2026-12"
OUT = sys.argv[3] if len(sys.argv) > 3 else "."
REGISTERED = START == "2026-12"
MONTHS, PASS_MARK, EXIT_DAYS, MIN_MARKET_DAYS = 12, 80.0, 10, 180


def main():
    series = {s: adjusted(d)[0] for s, d in load_universe().items()}
    cal = pd.DatetimeIndex([x for x in sorted(set().union(*[set(s.date) for s in series.values()]))
                            if x >= pd.Timestamp("2011-01-01")])
    pos = {d: i for i, d in enumerate(cal)}
    amt, idx = pd.DataFrame(0.0, index=cal, columns=sorted(series)), pd.DataFrame(np.nan, index=cal, columns=sorted(series))
    first, last = {}, {}
    for sym, s in series.items():
        last[sym] = s.date.max()
        s = s[s.date >= cal[0]].set_index("date")
        amt.loc[s.index, sym], idx.loc[s.index, sym] = s.amt.values, s.idx.values
        first[sym] = s.index.min() if len(s) else None
    ew = (1 + idx.pct_change(fill_method=None).mean(axis=1, skipna=True).fillna(0)).cumprod()
    month_ret = ew.groupby(cal.to_period("M")).last().pct_change()
    rows, unfinished = [], []
    for m in pd.period_range(START, periods=MONTHS, freq="M"):
        days = cal[cal.to_period("M") == m]
        # the month must be over, and ten later market days must exist, before its positions can be judged
        if not len(days) or cal[-1].to_period("M") <= m or pos[days[-1]] + EXIT_DAYS >= len(cal):
            unfinished.append(str(m))
            continue
        ti = pos[days[-1]]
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
            row = {"sizing_day": t.date(), "symbol": sym, "stress": int(month_ret.get(m + 1, 0) <= -0.10),
                   "last_data": last[sym].date()}
            for r in ("new", "old"):
                row[f"limit_{r}_rs"] = round(L[r])
                row[f"days_{r}"] = days_to_sell(a[ti + 1:], L[r]) if L[r] > 0 else ""
            rows.append(row)
    print("FT-3" if REGISTERED else "REHEARSAL, not the registered test", "| data to", cal[-1].date(), "| months not finished:", unfinished or "none")
    if not rows:
        print("Nothing can be judged yet.")
        return
    B = pd.DataFrame(rows)
    B.to_csv(os.path.join(OUT, f"forward-test-3-from-{START}.csv"), index=False)
    if unfinished and REGISTERED:
        print("No result is shown until all twelve months are finished.")
        return
    ok = B[B.limit_new_rs > 0]
    rate = lambda g, c, n: (pd.to_numeric(g[c]) <= n).mean() * 100
    market_days = int(((cal > B.sizing_day.astype("datetime64[ns]").min()) & (cal <= B.sizing_day.astype("datetime64[ns]").max())).sum())
    main_rate = rate(ok, "days_new", EXIT_DAYS)
    x = pd.DataFrame({"m": ok.sizing_day, "k": pd.to_numeric(ok.days_new) <= EXIT_DAYS}).groupby("m").k.agg(["sum", "count"]).values
    pick = np.random.default_rng(64).integers(0, len(x), (5000, len(x)))
    lo, hi = np.percentile(x[pick, 0].sum(1) / x[pick, 1].sum(1) * 100, [2.5, 97.5])
    print(f"Positions {len(ok)}, shares {ok.symbol.nunique()}, market days {market_days}; limit zero in {100 * (B.limit_new_rs == 0).mean():.1f}%")
    print(f"MAIN: sold within {EXIT_DAYS} market days {main_rate:.1f}% (95% range {lo:.1f} to {hi:.1f}, resampling months)")
    if REGISTERED:
        print("VERDICT:", "NO VERDICT, too few market days" if market_days < MIN_MARKET_DAYS else "PASS" if main_rate >= PASS_MARK else "FAIL")
    print("\nDescribed only, no pass mark:")
    print(f"  64B rule   within 5 days {rate(ok, 'days_new', 5):.1f}%   middle days {pd.to_numeric(ok.days_new).median():.0f}")
    print(f"  Chapter 56 within 5 days {rate(ok, 'days_old', 5):.1f}%   within 10 days {rate(ok, 'days_old', 10):.1f}%")
    print(f"  64B limit as a share of the Chapter 56 limit, middle: {(ok.limit_new_rs / ok.limit_old_rs).median():.2f}")
    for name, g in (("ordinary months", ok[ok.stress == 0]), ("stress months", ok[ok.stress == 1])):
        if len(g):
            print(f"  {name}: {len(g)} positions, within 10 days {rate(g, 'days_new', 10):.1f}%")
    ended = ok[(pd.to_numeric(ok.days_new) > CAP_DAYS) & (pd.to_datetime(ok.last_data) < cal[-1] - pd.Timedelta(days=30))]
    print("  not sold and data ended:", ", ".join(sorted(set(ended.symbol))) or "none")


if __name__ == "__main__":
    main()
