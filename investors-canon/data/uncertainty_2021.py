"""How sure can anyone be about the 2021 bank results?  (23 December 2026)
Same data and rules as simple_rivals_2021.py. For each rule and date: the rank link, how often a random order does as well or
better in either direction (p), the same after allowing for the number of comparisons (Holm), and a 95% range from redrawing banks.
Outcomes were already known, so this can weaken a claim but cannot prove one. Usage: python3 uncertainty_2021.py
"""
import contextlib, io, os, random, runpy, statistics as st
here = os.path.dirname(os.path.abspath(__file__))
with contextlib.redirect_stdout(io.StringIO()):
    g = runpy.run_path(os.path.join(here, "simple_rivals_2021.py"))
B, R, H, rho, ranks, f = (g[k] for k in ("B", "R", "H", "rho", "ranks", "f"))
random.seed(83)
def values(rule, U):
    return [rule(r) for r in U] if rule else [sum(t) for t in zip(*(ranks([R[i][1](r) for r in U]) for i in (3, 4, 6)))]
out = []
for h in H:
    U = [r for r in B if r[h]]; y = [f(r, h) for r in U]; ry = ranks(y)
    for name, rule in R:
        x = values(rule, U); rx = ranks(x); v = st.correlation(rx, ry); hits = 0; z = ry[:]
        for _ in range(10000): random.shuffle(z); hits += abs(st.correlation(rx, z)) >= abs(v) - 1e-12
        boot = []
        while len(boot) < 4000:
            k = [random.randrange(len(U)) for _ in U]
            a, b = [x[i] for i in k], [y[i] for i in k]
            if len(set(a)) > 1 and len(set(b)) > 1: boot.append(rho(a, b))
        boot.sort(); out.append([h, name, len(U), v, (hits + 1) / 10001, boot[100], boot[-101]])
order = sorted(range(len(out)), key=lambda i: out[i][4]); worst = 0
for place, i in enumerate(order): worst = max(worst, min(1, out[i][4] * (len(out) - place))); out[i].append(worst)
print(f"{len(out)} comparisons: {len(R)} rules on {len(H)} dates. A result is hard to explain by luck when 'after allowing for all' is under 0.05.")
last = None
for h, name, n, v, p, lo, hi, adj in out:
    if h != last: print(f"\n{h}, {n} banks\n{'':<54}{'link':>7}{'p':>8}{'after allowing for all':>25}{'95% range':>18}"); last = h
    print(f"{name:<54}{v:>+7.2f}{p:>8.3f}{adj:>25.2f}{f'{lo:+.2f} to {hi:+.2f}':>18}")
