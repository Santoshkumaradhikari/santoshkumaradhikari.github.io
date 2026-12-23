#!/usr/bin/env python3
"""How closely do two independent scorers agree?  Rules: two-scorer-instructions-record-2.txt

    python3 two_scorer_agreement.py first.csv second.csv
    python3 two_scorer_agreement.py --self-test
"""
import csv, sys


def read(path):
    points, caps, limits = {}, {}, {}
    with open(path, encoding="utf-8-sig", newline="") as fh:
        for r in csv.DictReader(fh):
            b, c = r["bank"].strip(), r["check"].strip()
            if c == "cap":
                v = r["cap_applies_yes_no"].strip().lower()
                if v not in ("yes", "no"): raise SystemExit(f"{path}: {b}: write yes or no for the cap")
                caps[b] = v == "yes"
                continue
            try: p, m = float(r["points"]), float(r["max_points"])
            except ValueError: raise SystemExit(f"{path}: {b}, {c}: points are missing or not a number")
            if not 0 <= p <= m: raise SystemExit(f"{path}: {b}, {c}: {p:g} is outside 0 to {m:g}")
            if (b, c) in points: raise SystemExit(f"{path}: {b}, {c} appears twice")
            points[b, c] = p; limits[c] = m
    if set(caps) != {b for b, _ in points}: raise SystemExit(f"{path}: every bank needs a cap line")
    return points, caps, limits


def kappa(x, y, top):
    """Weighted kappa: 1 = always agree, 0 = no better than chance; far-apart answers count more. None if nobody varies."""
    n = len(x); seen = sum((a - b) ** 2 for a, b in zip(x, y)) / n
    chance = sum((a - b) ** 2 for a in x for b in y) / n ** 2
    return None if chance == 0 else 1 - seen / chance


def compare(one, two):
    (p, pc, lim), (q, qc, _) = one, two
    if set(p) != set(q): raise SystemExit("The two forms do not cover the same banks and checks.")
    banks = sorted(pc); checks = list(lim); rows = []
    for c in checks:
        x, y = [p[b, c] for b in banks], [q[b, c] for b in banks]
        rows.append((c, sum(a == b for a, b in zip(x, y)) / len(banks), sum(abs(a - b) for a, b in zip(x, y)) / len(banks), kappa(x, y, lim[c])))
    total = lambda pts, cap, b: (lambda t: min(t, 54) if cap[b] else t)(sum(pts[b, c] for c in checks))
    return rows, [(b, total(p, pc, b), total(q, qc, b), pc[b] != qc[b]) for b in banks]


def show(rows, totals):
    print(f"{'check':<16}{'same answer':>12}{'average gap':>13}{'weighted kappa':>16}")
    for c, same, gap, k in rows:
        print(f"{c:<16}{same:>12.0%}{gap:>13.2f}{'not defined' if k is None else format(k, '.2f'):>16}{'   needs clearer wording' if same < .8 else ''}")
    print(f"\n{'bank':<10}{'first':>8}{'second':>8}{'gap':>7}")
    for b, x, y, cap in totals: print(f"{b:<10}{x:>8g}{y:>8g}{abs(x - y):>7g}{'   only one applied the 54 cap' if cap else ''}")
    d = sum(abs(x - y) for _, x, y, _ in totals) / len(totals)
    print(f"\nAverage gap between totals: {d:.1f} points.{' Read the score as a range, not a number.' if d > 5 else ''}")


def self_test():
    lim = {"a": 8, "b": 92}
    one = ({("X", "a"): 8, ("Y", "a"): 0, ("X", "b"): 80, ("Y", "b"): 40}, {"X": False, "Y": False}, lim)
    rows, tot = compare(one, one)
    assert all(r[1] == 1 and r[2] == 0 and r[3] == 1 for r in rows) and tot[0] == ("X", 88, 88, False)
    two = ({("X", "a"): 0, ("Y", "a"): 8, ("X", "b"): 80, ("Y", "b"): 40}, {"X": True, "Y": False}, lim)
    rows, tot = compare(one, two)
    assert rows[0][1] == 0 and rows[0][3] == -1 and tot == [("X", 88, 54, True), ("Y", 40, 48, False)]
    assert kappa([3, 3], [3, 3], 8) is None
    print("Two-scorer agreement: self-test passed (invented forms)")


if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]: self_test()
    elif len(sys.argv) == 3: show(*compare(read(sys.argv[1]), read(sys.argv[2])))
    else: sys.exit(__doc__)
