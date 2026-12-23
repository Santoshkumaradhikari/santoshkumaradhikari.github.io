"""Do the Canon's numbers matter? Questions: settings-test-rules-2026-12-23.txt
Usage: python3 settings_test_2026.py <path to nepse-data/data/company-wise>"""
import csv, glob, os, random, re, statistics as st, sys
H = os.path.dirname(os.path.abspath(__file__)); S = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
def ranks(v):
    s = sorted(range(len(v)), key=lambda i: v[i]); o = [0.0] * len(v); i = 0
    while i < len(s):
        j = i
        while j + 1 < len(s) and v[s[j + 1]] == v[s[i]]: j += 1
        for q in range(i, j + 1): o[s[q]] = (i + j) / 2
        i = j + 1
    return o
rho = lambda a, b: st.correlation(ranks(a), ranks(b))
B = list(csv.DictReader(open(os.path.join(H, "bank-score-test-2021.csv"), encoding="utf-8")))
K = list(B[0]); bus = [(float(r[K[2]]) + float(r[K[5]])) / 35 for r in B]; sha = [(float(r[K[3]]) + float(r[K[4]])) / 25 for r in B]
print("1. 2021 bank data: link of each weighting with later return")
for w in (75, 60, 50, 40, 25):
    x = [round(w * a + (100 - w) * b, 9) for a, b in zip(bus, sha)]
    print(f"   business {w} / share {100 - w}: to end-2022 {rho(x, [float(r[K[-3]]) for r in B]):+.2f}, to 13 Nov 2026 {rho(x, [float(r[K[-1]]) for r in B]):+.2f}")
R = {}
for p in sorted(glob.glob(S + "/*.csv")):
    s = os.path.basename(p)[:-4]
    if re.search(r"\d", s) or s.endswith("PO") or (s.endswith("P") and os.path.exists(f"{S}/{s[:-1]}.csv")): continue
    m, cl = {}, []
    for r in csv.DictReader(open(p, encoding="utf-8")):
        t = r["published_date"]
        if not "2018-01" <= t[:7] <= "2026-11": continue
        try: c = float(r["per_change"]); cl.append(float(r["close"] or 0))
        except (TypeError, ValueError): continue
        m.setdefault(t[:7], 1.0)
        if c == c and abs(c) <= (15.5 if t >= "2026-04-20" else 10.5): m[t[:7]] *= 1 + c / 100
    if cl and st.median(cl) >= 30: R[s] = m
allm = sorted({k for m in R.values() for k in m}); cnt = {k: sum(k in m for m in R.values()) for k in allm}  # months with almost no trading (pandemic closure) are skipped
mo = [k for k in allm if cnt[k] >= 100]; U = [s for s, m in R.items() if all(k in m for k in mo)]
print(f"\n2. Largest holding: {len(U)} shares with a trade in every one of {len(mo)} trading months, {mo[0]} to {mo[-1]}")
def run(b, every, cost=0.005):
    w = {s: 1 / len(b) for s in b}; v = 1 - cost; path = []
    for i, k in enumerate(mo):
        if i and i % every == 0:
            T = sum(w.values()); ch = sum(abs(x / T - 1 / len(b)) for x in w.values()); v *= 1 - ch * cost; w = {s: 1 / len(b) for s in b}
        T = sum(w.values()); w = {s: x * R[s][k] for s, x in w.items()}; v *= sum(w.values()) / T; path.append(v)
    return path
def stats(p):
    r = [a / b - 1 for a, b in zip(p[1:], p)]; pk = 1; d = 0
    for x in p: pk = max(pk, x); d = min(d, x / pk - 1)
    return p[-1], st.pstdev(r) * 12 ** .5, d
random.seed(2026)
for cap, n in ((3, 33), (5, 20), (8, 12), (10, 10), (12, 8)):
    z = [stats(run(random.sample(U, n), 12)) for _ in range(2000)]; e = sorted(q[0] for q in z)
    print(f"   cap {cap:>2}% ({n:>2} shares): yearly swing {100*st.mean(q[1] for q in z):.0f}%, worst fall {100*st.median(q[2] for q in z):.0f}%, Rs 1 became {e[1000]:.2f} (unlucky tenth {e[200]:.2f}, lucky tenth {e[1800]:.2f}); one holding falling 80% costs {cap*.8:.1f}% of everything")
print("\n3. How often to rebalance all these shares in equal amounts")
for nm, k in (("monthly", 1), ("quarterly", 3), ("half-yearly", 6), ("yearly", 12)):
    e, s, d = stats(run(U, k)); print(f"   {nm:<12} Rs 1 became {e:.2f}, yearly swing {100*s:.0f}%, worst fall {100*d:.0f}%")
print("\n4. Banks that qualify, by margin of safety (cost of equity 12%, growth 5%)")
sys.argv = [sys.argv[0], S]; sys.path.insert(0, H)
import canon_mos_calibration as C
snaps = [("16 Aug 2020", C.snapshot("2020-08-16", {s: (v[11], v[12]) for s, v in C.B.Q4_7677.items()})),
         ("19 Aug 2021", C.snapshot("2021-08-19", {s: (v[8], v[10]) for s, v in C.B.Q4_7778.items()})), ("13 Nov 2026", C.today())]
for n, rows in snaps:
    q = [r["price"] / (r["bvps"] * max(1e-9, (r["roe"] - .05) / .07)) if r["roe"] > .05 else 99 for r in rows]
    print(f"   {n}: " + ", ".join(f"{m}% -> {sum(x <= 1 - m / 100 for x in q)}" for m in (0, 10, 20, 25, 30, 35, 40)) + f" of {len(q)}; cheapest bank {min(q):.1f} times its value")
print("\n5. Luck: the best of eleven models with no skill at all, 19 banks")
best = []
for _ in range(20000):
    a = list(range(19)); r = []
    for _ in range(11): random.shuffle(a); r.append(st.correlation(range(19), a))
    best.append(max(r))
best.sort(); print(f"   the luckiest shows a link of {best[10000]:+.2f} in a typical year, and more than {best[18000]:+.2f} one year in ten (models that resemble each other give somewhat less)")
