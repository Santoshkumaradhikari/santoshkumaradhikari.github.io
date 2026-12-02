"""The Investor's Canon - liquidity rules back-test, 2012-2026 (Chapter 80, Lesson 80.11).

Tests two published rules against every ordinary share in the open nepse-data dataset:
  R1  Canon Score Dimension 3 turnover bands (rubric 1.6.0)
  R2  Chapter 56 ADV rule: largest position = 0.5 x 20-day average daily traded value
The hypotheses were written first: liquidity-backtest-hypotheses-2026-12-01.txt

Usage:  python3 liquidity_backtest_2012_2026.py <path to nepse-data/data/company-wise> <output folder>
Needs:  pandas, numpy.  Runs in about a minute.
"""
import glob
import os
import re
import sys

import numpy as np
import pandas as pd

SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
OUT = sys.argv[2] if len(sys.argv) > 2 else "."

POSITION = 500_000          # Rs 5 lakh
PARTICIPATION = 0.10        # sell at most 10% of a day's traded value
BUY_COST = 0.0033 + 0.00015  # broker + SEBON fee
SELL_COST = 0.0033 + 0.00015
DP_FEE = 25
CGT = 0.05
CAP_DAYS = 60               # exit counts stop at 60 market days (reported as "more than 60")
PRICE_FROM = 2019          # cohorts before this use prices the dataset cannot adjust reliably (see hypotheses addendum)
ERAS = [("2012-2018", 2012, 2018), ("2019-2021", 2019, 2021), ("2022-2025", 2022, 2025)]


# ---------------------------------------------------------------- universe
def load_universe():
    raw = {}
    for f in sorted(glob.glob(os.path.join(SRC, "*.csv"))):
        sym = os.path.basename(f)[:-4]
        if any(c.isdigit() for c in sym):            # debentures and numbered funds
            continue
        d = pd.read_csv(f, usecols=["published_date", "close", "per_change", "traded_amount"])
        d = d[d.close > 0].copy()
        if d.empty or d.close.median() < 30:            # mutual funds trade near Rs 10
            continue
        raw[sym] = d
    for sym in list(raw):                               # promoter shares: XXXP / XXXPO when XXX is listed
        m = re.match(r"^(.*?)(PO|P)$", sym)
        if m and m.group(1) in raw:
            del raw[sym]
    return raw


def adjusted(d):
    """Daily table with a bonus/rights-adjusted price index (idx)."""
    d = d.sort_values("published_date").reset_index(drop=True)
    d["date"] = pd.to_datetime(d.published_date)
    idx = np.empty(len(d))
    adj_days = 0
    for i in range(len(d)):
        if i == 0:
            idx[i] = d.close[i]
            continue
        raw = d.close[i] / d.close[i - 1] - 1
        pch = d.per_change[i] / 100 if pd.notna(d.per_change[i]) else None
        if pch == 0 and abs(raw) > 0.005:               # before about 2018 the dataset often stores 0 = missing
            pch = None
        gap = (d.date[i] - d.date[i - 1]).days
        limit = -0.16 if d.date[i] >= pd.Timestamp("2026-04-20") else -0.11
        # bonus / rights day: the price drops mechanically; NEPSE's own % change is measured from the adjusted base
        if pch is not None and raw < pch - 0.015 and gap <= 10:
            idx[i] = idx[i - 1] * (1 + pch)
            adj_days += 1
        elif pch is None and raw < limit:               # fall bigger than the circuit limit = adjustment day
            idx[i] = idx[i - 1]
            adj_days += 1
        else:
            idx[i] = idx[i - 1] * (1 + raw)
    d["idx"] = idx
    d["amt"] = d.traded_amount.fillna(0).astype(float)
    return d[["date", "close", "idx", "amt"]], adj_days


def r1_score(avg, med, share_days):
    def band(x):
        if x >= 5e6:
            return 5
        if x >= 1e6:
            return 3
        if x >= 2e5:
            return 1
        return 0
    base = med if avg > 2 * med else avg               # block-trade check
    s = band(base)
    if share_days < 0.5:                                # thin trading
        s = min(s, 1)
    return s


def days_to_sell(amounts, need):
    cum = 0.0
    for k, a in enumerate(amounts[:CAP_DAYS], start=1):
        cum += PARTICIPATION * a
        if cum >= need:
            return k
    return CAP_DAYS + 1


def after_cost_return(gross):
    shares_value = POSITION / (1 + BUY_COST)
    proceeds = shares_value * gross * (1 - SELL_COST) - DP_FEE
    gain = proceeds - POSITION
    net = proceeds - CGT * max(gain, 0.0)
    return net / POSITION - 1


def main():
    raw = load_universe()
    series, adj_count = {}, 0
    for sym, d in raw.items():
        s, n = adjusted(d)
        series[sym] = s
        adj_count += n

    # market calendar = every date on which at least one ordinary share traded, from 2011
    cal = sorted(set().union(*[set(s.date) for s in series.values()]))
    cal = pd.DatetimeIndex([x for x in cal if x >= pd.Timestamp("2011-01-01")])
    pos = {d: i for i, d in enumerate(cal)}

    # wide tables on the market calendar
    amt = pd.DataFrame(0.0, index=cal, columns=sorted(series))
    idx = pd.DataFrame(np.nan, index=cal, columns=sorted(series))
    first = {}
    for sym, s in series.items():
        s = s[s.date >= cal[0]].set_index("date")
        amt.loc[s.index, sym] = s.amt.values
        idx.loc[s.index, sym] = s.idx.values
        first[sym] = s.index.min() if len(s) else None
    last_date = {sym: series[sym].date.max() for sym in series}
    idx_ff = idx.ffill()

    # equal-weight market proxy (adjusted), for stress months
    daily = idx.pct_change(fill_method=None)
    ew = (1 + daily.mean(axis=1, skipna=True).fillna(0)).cumprod()
    month_ret = ew.groupby(cal.to_period("M")).last().pct_change()

    # ------------------------------------------------------------ test A: annual cohorts by R1 score
    rows = []
    for year in range(2012, 2026):
        t = cal[cal >= pd.Timestamp(f"{year}-07-16")][0]
        ti = pos[t]
        end = cal[cal >= t + pd.DateOffset(years=1)]
        if not len(end):
            continue
        ei = pos[end[0]]
        win6 = cal[(cal > t - pd.DateOffset(months=6)) & (cal <= t)]
        for sym in amt.columns:
            f = first[sym]
            if f is None or pos.get(f, 10**9) > ti - 250:      # at least 250 market days of history
                continue
            if last_date[sym] < cal[ti]:
                continue
            a6 = amt.loc[win6, sym]
            avg, med = a6.mean(), a6.median()
            share_days = (a6 > 0).mean()
            score = r1_score(avg, med, share_days)
            p0 = idx_ff.iloc[ti][sym]
            if not np.isfinite(p0):
                continue
            survived = last_date[sym] >= cal[ei]
            path = idx_ff.iloc[ti:ei + 1][sym]
            gross = path.iloc[-1] / p0 if survived else np.nan
            worst = path.min() / p0 - 1
            worst_i = ti + int(np.argmin(path.values))   # before PRICE_FROM: lowest unadjusted-risk point is approximate
            fut = amt[sym].values
            if year < PRICE_FROM:                           # adjusted % change missing in the dataset: price outcomes not judged
                gross, worst, survived_price = np.nan, np.nan, False
            else:
                survived_price = survived
            rows.append({
                "cohort": year, "date": t.date(), "symbol": sym, "r1_score": score,
                "avg6m_rs_m": round(avg / 1e6, 3), "median6m_rs_m": round(med / 1e6, 3),
                "share_days_traded": round(share_days, 3),
                "return_12m_pct": round((gross - 1) * 100, 2) if survived_price else "",
                "after_cost_return_pct": round(after_cost_return(gross) * 100, 2) if survived_price else "",
                "worst_fall_pct": round(worst * 100, 2) if year >= PRICE_FROM else "",
                "days_to_sell_5lakh_at_end": days_to_sell(fut[ei:], POSITION) if survived else "",
                "days_to_sell_5lakh_at_worst": days_to_sell(fut[worst_i + 1:], POSITION),
            })
    A = pd.DataFrame(rows)
    A.to_csv(os.path.join(OUT, "liquidity-backtest-cohorts-2012-2025.csv"), index=False)

    # ------------------------------------------------------------ test B: ADV rule, monthly
    brow = []
    months = pd.period_range("2012-01", "2026-10", freq="M")
    for m in months:
        mdays = cal[cal.to_period("M") == m]
        if not len(mdays):
            continue
        ti = pos[mdays[0]] - 1                          # size on the last day before the month
        if ti < 20 or ti + 1 >= len(cal):
            continue
        stress = bool(month_ret.get(m, 0) <= -0.10)
        for sym in amt.columns:
            f = first[sym]
            if f is None or pos.get(f, 10**9) > ti - 250 or last_date[sym] < cal[min(ti + 60, len(cal) - 1)]:
                continue
            last20 = amt[sym].values[ti - 19:ti + 1]
            adv, med = last20.mean(), np.median(last20)
            if adv <= 0:
                continue
            fut = amt[sym].values[ti + 1:]
            p_adv = 0.5 * adv
            d_adv = days_to_sell(fut, p_adv)
            cal_days = (cal[min(ti + d_adv, len(cal) - 1)] - cal[ti]).days if d_adv <= CAP_DAYS else ""
            five = PARTICIPATION * fut[:5].sum() / adv
            d_med = days_to_sell(fut, 0.5 * med) if med > 0 else ""
            brow.append({"month": str(m), "symbol": sym, "stress_month": int(stress),
                         "adv20_rs_m": round(adv / 1e6, 4), "median20_rs_m": round(med / 1e6, 4),
                         "days_to_sell_adv_sized": d_adv, "calendar_days_adv_sized": cal_days,
                         "days_to_sell_median_sized": d_med, "five_day_capacity_x_adv20": round(five, 4)})
    B = pd.DataFrame(brow)
    B.to_csv(os.path.join(OUT, "adv-rule-backtest-monthly-2012-2026.csv"), index=False)

    # ------------------------------------------------------------ summaries
    out = []
    def era_of(y):
        for name, a, b in ERAS:
            if a <= y <= b:
                return name
    A["era"] = A.cohort.map(era_of)
    for (era, sc), g in A.groupby(["era", "r1_score"]):
        r = pd.to_numeric(g.after_cost_return_pct, errors="coerce").dropna()
        de = pd.to_numeric(g.days_to_sell_5lakh_at_end, errors="coerce").dropna()
        wf = pd.to_numeric(g.worst_fall_pct, errors="coerce").dropna()
        out.append({"test": "A", "era": era, "group": f"score {sc}", "n": len(g),
                    "median_days_to_sell_at_end": de.median(),
                    "median_days_to_sell_at_worst": g.days_to_sell_5lakh_at_worst.median(),
                    "share_over_5_days_at_worst_pct": round((g.days_to_sell_5lakh_at_worst > 5).mean() * 100, 1),
                    "median_worst_fall_pct": round(wf.median(), 1) if len(wf) else "",
                    "share_fell_over_40pct_pct": round((wf <= -40).mean() * 100, 1) if len(wf) else "",
                    "median_after_cost_return_pct": round(r.median(), 1) if len(r) else "",
                    "mean_after_cost_return_pct": round(r.mean(), 1) if len(r) else "",
                    "n_with_return": len(r)})
    B["year"] = B.month.str[:4].astype(int)
    for st, g in B.groupby("stress_month"):
        gm = g[g.days_to_sell_median_sized != ""]
        out.append({"test": "B", "era": "2012-2026", "group": "stress months" if st else "ordinary months",
                    "n": len(g),
                    "adv_sized_within_5_days_pct": round((g.days_to_sell_adv_sized <= 5).mean() * 100, 1),
                    "adv_sized_within_10_days_pct": round((g.days_to_sell_adv_sized <= 10).mean() * 100, 1),
                    "adv_sized_median_days": g.days_to_sell_adv_sized.median(),
                    "median_sized_within_5_days_pct": round((pd.to_numeric(gm.days_to_sell_median_sized) <= 5).mean() * 100, 1)})
    B["era"] = B.year.map(lambda y: era_of(min(y, 2025)) if y >= 2012 else None)
    for era, g in B[B.stress_month == 0].groupby("era"):
        gm = g[g.days_to_sell_median_sized != ""]
        out.append({"test": "B", "era": era, "group": "ordinary months", "n": len(g),
                    "adv_sized_within_5_days_pct": round((g.days_to_sell_adv_sized <= 5).mean() * 100, 1),
                    "adv_sized_within_10_days_pct": round((g.days_to_sell_adv_sized <= 10).mean() * 100, 1),
                    "adv_sized_median_days": g.days_to_sell_adv_sized.median(),
                    "median_sized_within_5_days_pct": round((pd.to_numeric(gm.days_to_sell_median_sized) <= 5).mean() * 100, 1)})
    # exploratory (written after the results): what size WOULD have been sold within 5 days 80% of the time?
    for era, g in [("2012-2026", B[B.stress_month == 0])] + list(B[B.stress_month == 0].groupby("era")):
        out.append({"test": "B-exploratory", "era": era, "group": "size sold in 5 days, 80% of the time (x ADV20)",
                    "n": len(g), "adv_sized_median_days": round(g.five_day_capacity_x_adv20.quantile(0.20), 3)})
    m20 = B[(B.month == "2020-03")]
    out.append({"test": "B", "era": "2020-03", "group": "COVID halt month: median calendar days to sell", "n": len(m20),
                "adv_sized_median_days": pd.to_numeric(m20.calendar_days_adv_sized, errors="coerce").median()})
    S = pd.DataFrame(out)
    S.to_csv(os.path.join(OUT, "liquidity-backtest-summary.csv"), index=False)
    print("shares in universe:", len(series), "| bonus/rights adjustment days:", adj_count)
    print("stress months:", [str(m) for m, r in month_ret.items() if r <= -0.10])
    print("cohort rows:", len(A), "| ADV rows:", len(B))
    pd.set_option("display.width", 250)
    print(S.to_string())


if __name__ == "__main__":
    main()
