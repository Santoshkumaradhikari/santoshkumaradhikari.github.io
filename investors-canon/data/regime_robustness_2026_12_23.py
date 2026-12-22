"""Stress test of the four-phase rule (Chapter 0.3, Lesson 80.8). Run: python3 regime_robustness_2026_12_23.py

Exploratory and written on 23 December 2026, after the 2015-2026 results were known. It asks how fragile
the published result is. It does not choose new settings, and nothing in it changes the rule.
"""
import itertools, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
import regime_test_2015_2026 as R

rows = R.rows
N = [float(r["nepse"]) for r in rows]
cash = [float(r["tb"]) / 400 for r in rows]
base = R.run()
W = [o["w"] for o in base]
n = len(rows)


def grow(w, cost=0.0):
    """Rs 1 over the test. w = share held each quarter; cost is paid on each change of setting."""
    v, out = 1.0, [1.0]
    for i in range(n - 1):
        change = abs(w[i] - w[i - 1]) if i else 0
        v *= (1 - cost * change) * (1 + w[i] * (N[i + 1] / N[i] - 1) + (1 - w[i]) * cash[i])
        out.append(v)
    return out


def line(name, path):
    print(f"{name:<46} Rs 100 -> Rs {100 * path[-1]:.0f}; worst fall {100 * R.dd(path):.0f}%")


rule = grow(W)
assert abs(rule[-1] - base[-1]["v"]) < 1e-9
avg = sum(W[:-1]) / (n - 1)
print("1. AGAINST SIMPLER CHOICES")
line("The rule", rule)
line("Always 100% in shares", grow([1.0] * n))
line(f"Always {100 * avg:.0f}% (the rule's own average)", grow([avg] * n))
line("Always 75%", grow([0.75] * n))
line("Always 50%", grow([0.5] * n))

print("\n2. WHERE THE GAIN CAME FROM (rule / 100% in shares)")
at = {r["month"]: i for i, r in enumerate(rows)}
for a, b in (("2015-10", "2021-07"), ("2021-07", "2022-10"), ("2022-10", "2026-07")):
    print(f"   {a} to {b}: {100 * (rule[at[b]] / rule[at[a]] - 1):+.0f}% / {100 * (N[at[b]] / N[at[a]] - 1):+.0f}%")

print("\n3. SAME MOVES, OTHER DATES (the pattern of settings shifted around the 43 quarters)")
w = W[:-1]
shifted = [grow(w[k:] + w[:k] + [1])[-1] for k in range(1, len(w))]
print(f"   {sum(x >= rule[-1] for x in shifted)} of {len(shifted)} other start dates did as well; middle result Rs {100 * sorted(shifted)[len(shifted) // 2]:.0f}")

print("\n4. TRADING COSTS ON EACH CHANGE OF SETTING")
for c in (0.005, 0.01, 0.02):
    line(f"   {100 * c:.1f}% of what is traded", grow(W, c))


def phase_with(credit, npl, shift):
    def f(r):
        ib, cg = float(r["ib"]), float(r["cg"])
        mid = R.corridor_mid(r["month"], ib)
        if (ib >= 5 + shift) if mid is None else ib > mid + shift:
            return 2
        if cg >= credit:
            return 1
        y = R.npl_latest(r["month"])
        return 3 if R.NPL[y] - R.NPL[y - 1] >= npl - 1e-9 else 4
    return f


print("\n5. OTHER CUT-OFFS: credit 10/12/15/18/20%, bad loans +0.1/0.2/0.3/0.5/0.8, interbank line moved -1 to +1 point")
keep, res = R.phase, []
for c, p, s in itertools.product((10, 12, 15, 18, 20), (0.1, 0.2, 0.3, 0.5, 0.8), (-1, -0.5, 0, 0.5, 1)):
    R.phase = phase_with(c, p, s)
    res.append((R.run()[-1]["v"], s))
R.phase = keep
v = sorted(x for x, _ in res)
bh = N[-1] / N[0]
print(f"   {len(v)} versions: Rs {100 * v[0]:.0f} to Rs {100 * v[-1]:.0f}; {sum(x > bh for x in v)} beat staying fully invested (Rs {100 * bh:.0f})")
for s in (-1, -0.5, 0, 0.5, 1):
    z = [x for x, k in res if k == s]
    print(f"   interbank line {s:+.1f} point: Rs {100 * min(z):.0f} to Rs {100 * max(z):.0f}")

print("\n6. WHICH PHASES THE RULE HAS ACTUALLY USED (quarters acted on)")
for k, name in ((1, "Expansion"), (2, "Compression"), (3, "Repair"), (4, "Recovery")):
    print(f"   {name}: {sum(o['phase'] == k for o in base[:-1])}")
print("   single readings of Recovery, never two in a row:", ", ".join(o["month"] for o in base if o["reading"] == 4))
