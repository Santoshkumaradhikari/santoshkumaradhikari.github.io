"""Do price stops work on real NEPSE shares?  (Chapters 79, 81, 82; 23 Dec 2026)
Rules, written before the first run:
- Shares: every ordinary share in the price files with trading on at least 80% of market days in the 60 sessions before the buying day.
- Buying day: first session of each month, January 2019 - December 2025. Price: that day's close. One year (240 of the share's sessions) of holding.
- Returns use NEPSE's own daily % change, so bonus and rights adjustments are not losses. A window with a daily move beyond 15.5% is left out.
- Hold: sell after 240 sessions.
- Stop 15 / Stop 10: the first close 15% / 10% or more below the buying price is the signal; sell at the next session's close.
  If that session closed at the lower limit (-9.5% or worse; -14.5% from 20 Apr 2026) or had no trades, wait for the next session that did not.
- Average rule: second close in a row below the 50-session average is the signal; sold the same way.
- After selling, the money earns nothing. No re-entry. No dividends, commission or tax (these would hurt the stops a little more: they sell earlier).
- Thin share: middle daily turnover in the 60 sessions before buying below Rs 10 lakh.
- Promoter shares (six symbols ending in P or PO) are left out.
- Overlapping windows and shares that move together: thousands of rows are NOT thousands of independent tests.
Second part (Chapter 82): how large a top-minus-bottom-fifth gap do RANDOM scores give in one quarter?  500 random rankings for each quarter 2019-2026.
Fourth part (Chapter 84): return on equity of listed hydropower companies, from real-example-hydro-peers.csv.
Third part: middle share's usual daily move, by year.
Usage: python3 stop_loss_test_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, random, statistics as st, sys
from collections import defaultdict
SRC = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
def load(f):
    o = {}
    for r in csv.DictReader(open(f, encoding="utf-8")):
        try: o[r["published_date"]] = (float(r["per_change"] or "nan"), float(r["traded_amount"] or 0), float(r["close"]))
        except ValueError: pass
    return o
A = {os.path.basename(f)[:-4]: load(f) for f in glob.glob(os.path.join(SRC, "*.csv")) if os.path.basename(f)[:-4] not in ("HEIP", "HIDCLP", "NIMBPO", "RBCLPO", "RRHP", "SLBBLP")}
days = sorted({d for p in A.values() for d in p if d >= "2018-07-01"}); pos = {d: i for i, d in enumerate(days)}
cnt = defaultdict(int)
for p in A.values():
    for d in p: cnt[d] += 1
days = [d for d in days if cnt[d] >= 50]; pos = {d: i for i, d in enumerate(days)}
firsts = [d for i, d in enumerate(days) if i and d[:7] != days[i-1][:7] and "2019-01" <= d[:7] <= "2025-12"]
R = []
for s, p in A.items():
    D = [d for d in sorted(p) if d in pos]; ix = {d: i for i, d in enumerate(D)}
    lvl = [1.0]
    for d in D[1:]: lvl.append(lvl[-1] * (1 + (p[d][0] if p[d][0] == p[d][0] else 0) / 100))
    cum = [0.0]
    for x in lvl: cum.append(cum[-1] + x)
    for b in firsts:
        if b not in ix: continue
        i = ix[b]
        if i < 60 or i + 240 >= len(D): continue
        if pos[b] - pos[D[i-60]] > 75: continue
        ch = [p[d][0] for d in D[i-60:i+241]]
        if any(x != x or abs(x) > 15.5 for x in ch): continue
        turn = st.median(p[d][1] for d in D[i-60:i])
        def sell(sig):
            j = sig + 1
            while j < i + 240:
                lim = -14.5 if D[j] >= "2026-04-20" else -9.5
                if p[D[j]][0] > lim and p[D[j]][1] > 0: break
                j += 1
            return j
        out = {"hold": lvl[i+240] / lvl[i] - 1}; end = lvl[i+240]
        for nm, k in (("stop15", .85), ("stop10", .90)):
            sig = next((j for j in range(i+1, i+240) if lvl[j] <= k * lvl[i] + 1e-12), None)
            if sig is None: out[nm] = out["hold"]; out[nm+"_f"] = None
            else:
                j = sell(sig); out[nm] = lvl[j] / lvl[i] - 1; out[nm+"_f"] = (end / lvl[j] - 1, j - sig)
        below = lambda j: lvl[j] < (cum[j+1] - cum[j-49]) / 50
        sig = next((j for j in range(i+1, i+240) if below(j) and below(j-1)), None)
        out["ma50"] = out["hold"] if sig is None else lvl[sell(sig)] / lvl[i] - 1
        out["y"], out["thin"], out["sym"] = b[:4], turn < 1e6, s; R.append(out)
def line(lab, X):
    q = lambda n: sorted(x[n] for x in X)
    print(f"{lab} ({len(X):,})")
    for n, t in (("hold", "Hold one year"), ("stop15", "Stop at -15%"), ("stop10", "Stop at -10%"), ("ma50", "50-day average rule")):
        v = q(n); print(f"   {t:20s} middle {100*st.median(v):+6.1f}%  average {100*st.mean(v):+6.1f}%  worst tenth below {100*v[len(v)//10]:+6.1f}%  made money {100*sum(x > 0 for x in v)/len(v):3.0f}%")
print("1. One year from the first session of each month, 2019-2025"); line("All cases", R)
for a, b, t in (("2019", "2019", "Bought in 2019"), ("2020", "2020", "Bought in 2020"), ("2021", "2021", "Bought in 2021"), ("2022", "2022", "Bought in 2022"), ("2023", "2023", "Bought in 2023"), ("2024", "2025", "Bought in 2024-2025")):
    line(t, [r for r in R if a <= r["y"] <= b])
line("Thin shares", [r for r in R if r["thin"]])
for nm in ("stop15", "stop10"):
    for lab, X in (("all", R), ("thin", [r for r in R if r["thin"]])):
        f = [r for r in X if r[nm+"_f"]]
        print(f"2. {nm}, {lab}: fired in {100*len(f)/len(X):.0f}% of cases; middle loss when sold {100*st.median(r[nm] for r in f):.1f}%, worst tenth {100*sorted(r[nm] for r in f)[len(f)//10]:.1f}%; "
              f"lost more than 30% {100*sum(r[nm] < -.30 for r in f)/len(f):.1f}% of the time; "
              f"sold the next session {100*sum(r[nm+'_f'][1] == 1 for r in f)/len(f):.0f}%; price higher at the end of the year than at the sale {100*sum(r[nm+'_f'][0] > 0 for r in f)/len(f):.0f}%")
random.seed(23)
qs = [d for i, d in enumerate(days) if i and (int(d[5:7]) - 1) // 3 != (int(days[i-1][5:7]) - 1) // 3 and d >= "2019-01-01"]
G = []; act = []
for a, b in zip(qs, qs[1:]):
    ret = []
    for s, p in A.items():
        w = [p[d][0] for d in days[pos[a]+1:pos[b]+1] if d in p]
        if len(w) < 0.8 * (pos[b] - pos[a]) or any(x != x or abs(x) > 15.5 for x in w): continue
        v = 1.0
        for x in w: v *= 1 + x / 100
        ret.append(100 * (v - 1))
    if len(ret) < 50: continue
    k = len(ret) // 5; act.append(len(ret))
    for _ in range(500):
        random.shuffle(ret); G.append(st.mean(ret[:k]) - st.mean(ret[-k:]))
G.sort(); ab = sorted(abs(x) for x in G)
print(f"3. Random scores, {len(act)} quarters, {min(act)}-{max(act)} shares: gap between top and bottom fifth is larger than {ab[len(ab)//2]:.1f} points (either way) half the time, and larger than {ab[int(len(ab)*.95)]:.1f} points one time in twenty")
print("4. Middle share's usual daily move (middle of |daily change|), by year:")
for y in range(2019, 2027):
    m = [st.median(abs(p[d][0]) for d in p if d[:4] == str(y) and p[d][0] == p[d][0]) for p in A.values() if sum(d[:4] == str(y) for d in p) >= 100]
    print(f"   {y}: {st.median(m):.2f}% ({len(m)} shares)")
C = {r["symbol"].strip(): float(r["eps_ttm"]) / float(r["book_value_per_share"]) * 100 for r in csv.DictReader(l for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "real-example-hydro-peers.csv"), encoding="utf-8") if not l.startswith("#")) if r["eps_ttm"] not in ("", "-") and r["book_value_per_share"] not in ("", "-") and float(r["book_value_per_share"]) > 0}
v = list(C.values())
print(f"5. Return on equity of {len(v)} listed hydropower companies (last four quarters' EPS / book value, 1 Dec 2026): middle {st.median(v):.1f}%; middle of the {sum(x > 0 for x in v)} that made a profit {st.median(x for x in v if x > 0):.1f}%; above 6.7%: {sum(x > 6.7 for x in v)}")
