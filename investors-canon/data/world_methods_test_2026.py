"""Three world methods on NEPSE: momentum, low volatility, one-month reversal. Rules: world-methods-hypotheses-2026-12-23.txt
Usage: python3 world_methods_test_2026.py <path to nepse-data/data/company-wise>
Also prints how many companies or years a rank-correlation test needs (power).
"""
import csv, glob, math, os, re, statistics as st, sys
S = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
D = {}
for p in sorted(glob.glob(S + "/*.csv")):
    s = os.path.basename(p)[:-4]
    if re.search(r"\d", s) or s.endswith("PO") or (s.endswith("P") and os.path.exists(f"{S}/{s[:-1]}.csv")): continue
    d = {}
    for r in csv.DictReader(open(p, encoding="utf-8")):
        try: c, a, q = float(r["per_change"]), float(r["traded_amount"] or 0), float(r["close"] or 0)
        except (TypeError, ValueError): continue
        t = r["published_date"]
        if c != c or abs(c) > (15.5 if t >= "2026-04-20" else 10.5): c = None
        d[t] = (c, a, q)
    if len(d) >= 200 and st.median(v[2] for v in d.values()) >= 30: D[s] = d
cnt = {}
for d in D.values():
    for t in d: cnt[t] = cnt.get(t, 0) + 1
days = sorted(t for t, n in cnt.items() if n >= 10)
months = sorted({t[:7] for t in days}); M = {m: [t for t in days if t[:7] == m] for m in months}
def comp(d, ts):
    g = 1.0
    for t in ts:
        x = d.get(t)
        if x and x[0] is not None: g *= 1 + x[0] / 100
    return g - 1
ret = {s: {m: comp(d, M[m]) for m in months if any(t in d for t in M[m])} for s, d in D.items()}
def nw(x, L=6):
    n, m = len(x), st.mean(x); e = [v - m for v in x]
    v = sum(a * a for a in e) / n
    for k in range(1, L + 1): v += 2 * (1 - k / (L + 1)) * sum(e[i] * e[i - k] for i in range(k, n)) / n
    return m / math.sqrt(v / n)
def ann(x):
    g = 1.0
    for v in x: g *= 1 + v
    return g ** (12 / len(x)) - 1
def fall(x):
    g = p = 1.0; w = 0
    for v in x: g *= 1 + v; p = max(p, g); w = min(w, g / p - 1)
    return w
out = {k: {"hi": [], "lo": [], "hin": [], "lon": [], "m": []} for k in "MVR"}; allr = []; sizes = []; prev = {}
for i in range(12, len(months) - 1):
    hold = months[i + 1]
    if hold < "2013-01": continue
    win = months[i - 11:i + 1]; wd = [t for m in win for t in M[m]]; U = []
    for s, d in D.items():
        if hold not in ret[s] or min(d) > M[months[i - 11]][-1]: continue
        tr = [t for t in wd if t in d]
        if len(tr) < len(wd) / 2 or st.median([d[t][1] for t in tr]) < 2e5: continue
        ch = [d[t][0] for t in tr if d[t][0] is not None]
        if len(ch) < 60: continue
        U.append((s, comp(d, [t for m in win[:-1] for t in M[m]]), st.pstdev(ch), ret[s].get(months[i], 0)))
    if len(U) < 30: continue
    sizes.append(len(U)); n = len(U) // 3; allr.append((hold, st.mean(ret[u[0]][hold] for u in U)))
    for k, j in (("M", 1), ("V", 2), ("R", 3)):
        z = sorted(U, key=lambda u: (u[j], u[0])); lo, hi = [u[0] for u in z[:n]], [u[0] for u in z[-n:]]
        o = out[k]; o["m"].append(hold)
        for nm, g in (("lo", lo), ("hi", hi)):
            r = st.mean(ret[s][hold] for s in g); old = prev.get((k, nm), set())
            turn = 1 - len(old & set(g)) / n; prev[(k, nm)] = set(g)
            o[nm].append(r); o[nm + "n"].append(r - turn * 0.01)
print(f"{allr[0][0]} to {allr[-1][0]}: {len(allr)} months, {min(sizes)} to {max(sizes)} shares a month (middle {st.median(sizes):.0f}); average of all shares {100*ann([r for _, r in allr]):+.1f}% a year")
def show(k, name, good, bad, gl, bl):
    o = out[k]; d = [a - b for a, b in zip(o[good], o[bad])]; h = [x for x, m in zip(d, o["m"]) if m < "2020"]; h2 = [x for x, m in zip(d, o["m"]) if m >= "2020"]
    t = nw(d); ok = t >= 2.4 and st.mean(h) > 0 and st.mean(h2) > 0
    w = sorted(range(len(allr)), key=lambda i: allr[i][1])[:len(allr) // 10]
    print(f"\n{name}\n  {gl}: {100*ann(o[good]):+.1f}% a year (after costs {100*ann(o[good+'n']):+.1f}%), worst fall {100*fall(o[good]):.0f}%\n  {bl}: {100*ann(o[bad]):+.1f}% a year (after costs {100*ann(o[bad+'n']):+.1f}%), worst fall {100*fall(o[bad]):.0f}%")
    print(f"  difference {100*st.mean(d):+.2f}% a month, t {t:.2f}; 2013-19 {100*st.mean(h):+.2f}, 2020-26 {100*st.mean(h2):+.2f}; right way in {100*sum(x>0 for x in d)/len(d):.0f}% of months")
    print(f"  in the worst tenth of months: {100*st.mean(o[good][i] for i in w):.1f}% against {100*st.mean(o[bad][i] for i in w):.1f}%")
    print("  verdict:", "SUPPORTED" if ok else "RIGHT SIGN ONLY" if st.mean(d) > 0 else "NOT SUPPORTED")
show("M", "Momentum (12 months without the latest)", "hi", "lo", "past winners", "past losers")
show("V", "Low volatility", "lo", "hi", "calmest third", "wildest third")
show("R", "One-month reversal", "lo", "hi", "last month's losers", "last month's winners")
print("\nHow strong must a link be before a one-date test can see it? (rank correlation, 5% two-sided, Fisher approximation)")
N = st.NormalDist()
def power(rho, n):
    se = 1.03 / math.sqrt(n - 3); z = math.atanh(rho) / se; return 1 - N.cdf(1.96 - z) + N.cdf(-1.96 - z)
for n in (19, 60, 200, 300): print(f"  {n:>3} companies: smallest clear link {math.tanh(1.96*1.03/math.sqrt(n-3)):.2f}; chance of seeing a true link of 0.10: {100*power(.10,n):.0f}%, 0.20: {100*power(.20,n):.0f}%, 0.30: {100*power(.30,n):.0f}%")
for rho in (.10, .20, .30):
    y = next(y for y in range(1, 400) if 1 - N.cdf(1.96 - rho * math.sqrt(y) * math.sqrt(18)) >= .8)
    print(f"  true link {rho:.2f}, 19 banks a year: about {y} separate years for an 80% chance (if banks moved independently; they do not, so longer)")
r, n = -.50, 24; se = 1.03 / math.sqrt(n - 3); print(f"  2021 bank test, link {r:.2f} on {n} banks: 95% range {math.tanh(math.atanh(r)-1.96*se):.2f} to {math.tanh(math.atanh(r)+1.96*se):.2f}")
