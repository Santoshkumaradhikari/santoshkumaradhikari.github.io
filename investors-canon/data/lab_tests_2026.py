"""The research lab's first three tests. Rules: lab-tests-rules-2026-12-23.txt
Usage: python3 lab_tests_2026.py <path to nepse-data/data/company-wise>
"""
import csv, itertools, math, os, statistics as st, sys
here = os.path.dirname(os.path.abspath(__file__))
S = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"

print("TEST 1. Weights and parts, banks of 19 August 2021")
B = list(csv.DictReader(open(os.path.join(here, "bank-score-test-2021.csv"), encoding="utf-8")))
H = {"end-2022": "Return 19 Aug 2021 to end-2022 %", "13 Nov 2026": "Return 19 Aug 2021 to 13 Nov 2026 %"}
P = {"Financial strength": 20, "Liquidity": 10, "Growth": 15, "Valuation": 15}
def ranks(v):
    s = sorted(range(len(v)), key=lambda i: v[i]); o = [0.0] * len(v); i = 0
    while i < len(s):
        j = i
        while j + 1 < len(s) and v[s[j + 1]] == v[s[i]]: j += 1
        for q in range(i, j + 1): o[s[q]] = (i + j) / 2
        i = j + 1
    return o
def link(score, col):
    U = [r for r in B if r[col]]; x = [round(score(r), 9) for r in U]
    return st.correlation(ranks(x), ranks([float(r[col]) for r in U])) if len(set(x)) > 1 else float("nan")
p = lambda r, k: float(r[f"{k} /{P[k]}"])
business = lambda r: (p(r, "Financial strength") + p(r, "Growth")) / 35
share = lambda r: (p(r, "Liquidity") + p(r, "Valuation")) / 25      # as in Chapter 64
print("  business/share      to " + "    to ".join(H))
for w in (100, 90, 80, 75, 70, 60, 50, 40, 30, 20, 10, 0):
    print(f"  {w:>3}/{100 - w:<3}{'(Canon)' if w == 75 else '':<9}" + "".join(f"{link(lambda r: w * business(r) + (100 - w) * share(r), c):>+12.2f}" for c in H.values()))
whole = {h: link(lambda r: sum(p(r, k) for k in P), c) for h, c in H.items()}
print("  all four parts     " + "".join(f"{v:>+12.2f}" for v in whole.values()))
for out in P:
    v = {h: link(lambda r: sum(p(r, k) for k in P if k != out), c) for h, c in H.items()}
    d = [v[h] - whole[h] for h in H]
    say = "helped" if max(d) < -.05 else "hurt" if min(d) > .05 else "no clear answer"
    print(f"  without {out:<18}" + "".join(f"{v[h]:>+9.2f} ({v[h] - whole[h]:+.2f})" for h in H) + f"   {say}")

# prices: the clean-up and monthly returns of world_methods_test_2026.py
src = open(os.path.join(here, "world_methods_test_2026.py"), encoding="utf-8").read()
g = {"__name__": "w"}; sys.argv = ["w", S]; exec(src[:src.index("def nw(")], g)
D, days, months, M, comp, ret = (g[k] for k in ("D", "days", "months", "M", "comp", "ret"))
rows = []                                   # one entry a month: [(share, signals, next month's return)]
for i in range(12, len(months) - 1):
    hold = months[i + 1]
    if hold < "2013-01" or hold > "2026-12": continue
    win = months[i - 11:i + 1]; wd = [t for m in win for t in M[m]]; U = []
    for s, d in D.items():
        if hold not in ret[s] or min(d) > M[win[0]][-1]: continue
        tr = [t for t in wd if t in d]
        if len(tr) < len(wd) / 2 or st.median([d[t][1] for t in tr]) < 2e5: continue
        ch = [d[t][0] for t in tr if d[t][0] is not None]
        if len(ch) < 60: continue
        last3 = [t for m in win[-3:] for t in M[m]]; c3 = [d[t][0] for t in last3 if t in d and d[t][0] is not None]
        level = top = 1.0
        for x in ch: level *= 1 + x / 100; top = max(top, level)
        sig = {f"return of {k} month{'s' if k > 1 else ''}": comp(d, [t for m in win[-k:] for t in M[m]]) for k in (1, 3, 6, 12)}
        sig["swing over 12 months"] = st.pstdev(ch); sig["swing over 3 months"] = st.pstdev(c3) if len(c3) > 9 else st.pstdev(ch)
        sig["turnover over 3 months"] = sum(d[t][1] for t in last3 if t in d) / len(last3); sig["closeness to the 12-month high"] = level / top
        U.append((s, sig, ret[s][hold]))
    if len(U) >= 30: rows.append((hold, U))
alive = {s for s, d in D.items() if max(d) >= "2026-12-01"}

def describe(x):
    n = len(x); w = 1.0; peak = 1.0; worst = 0
    for v in x: w *= 1 + v; peak = max(peak, w); worst = min(worst, w / peak - 1)
    rf = 1.05 ** (1 / 12) - 1; e = [v - rf for v in x]; down = math.sqrt(sum(min(0, v) ** 2 for v in e) / n)
    return w ** (12 / n) - 1, st.stdev(x) * math.sqrt(12), worst, st.mean(e) / st.stdev(x) * math.sqrt(12), st.mean(e) / down * math.sqrt(12)
full = [st.mean(u[2] for u in U) for _, U in rows]; todays = [st.mean(u[2] for u in U if u[0] in alive) for _, U in rows]
gone = {u[0] for _, U in rows for u in U} - alive
print(f"\nTEST 2. Companies that disappeared: {rows[0][0]} to {rows[-1][0]}, {len(rows)} months; {len({u[0] for _, U in rows for u in U})} shares used, {len(gone)} of them no longer trading")
print(f"  {'':<34}{'a year':>9}{'swing':>8}{'worst fall':>12}{'Sharpe':>9}{'Sortino':>9}")
for n, x in (("all shares of the time", full), ("only shares still trading today", todays)):
    a = describe(x); print(f"  {n:<34}{a[0]:>+9.1%}{a[1]:>8.0%}{a[2]:>12.0%}{a[3]:>9.2f}{a[4]:>9.2f}")
print(f"  using today's list adds {100 * (describe(todays)[0] - describe(full)[0]):+.1f} points a year")
big = [i for i, (_, U) in enumerate(rows) if sum(u[0] not in alive for u in U) >= 5]
print(f"  in the {len(big)} months with at least 5 shares that later disappeared: all {st.mean(full[i] for i in big):+.2%} a month, today's list {st.mean(todays[i] for i in big):+.2%}")

print("\nTEST 3. Choosing the winner after the fact: sixteen simple rules")
names, R = [], []
for key in rows[0][1][0][1]:
    for side, high in (("high", True), ("low", False)):
        names.append(f"{side} {key}"); r = []
        for _, U in rows:
            z = sorted(U, key=lambda u: (u[1][key], u[0]), reverse=high); r.append(st.mean(u[2] for u in z[:len(z) // 3]))
        R.append(r)
quality = lambda x: st.mean(x) / st.stdev(x)
def place(v, k): return 1 + sum(a > v[k] for a in v)
cut = int(len(rows) * .6); early = [quality(r[:cut]) for r in R]; late = [quality(r[cut:]) for r in R]
order = sorted(range(16), key=lambda k: -early[k])
print(f"  a) best to {rows[cut - 1][0]}: {names[order[0]]}; its place from {rows[cut][0]} on: {place(late, order[0])} of 16")
for k in order[:5]: print(f"     {names[k]:<40} early place {place(early, k):>2}, later place {place(late, k):>2}; {describe(R[k][:cut])[0]:+.1%} a year, then {describe(R[k][cut:])[0]:+.1%}")
print(f"     {'all the shares together':<40} {'':>30}  {describe(full[:cut])[0]:+.1%} a year, then {describe(full[cut:])[0]:+.1%}")
print(f"     link between early and later places of the sixteen: {st.correlation(ranks(early), ranks(late)):+.2f}")
n = len(rows); blocks = [range(n * b // 12, n * (b + 1) // 12) for b in range(12)]
low, where = 0, []
for c in itertools.combinations(range(12), 6):
    a = [i for b in c for i in blocks[b]]; z = [i for b in range(12) if b not in c for i in blocks[b]]
    q = [quality([r[i] for i in a]) for r in R]; k = q.index(max(q)); o = place([quality([r[i] for i in z]) for r in R], k)
    where.append(o); low += o > 8
print(f"  b) {len(where)} ways of splitting: the past winner lands in the lower half {low / len(where):.0%} of the time; its middle place is {st.median(where):g} of 16")
