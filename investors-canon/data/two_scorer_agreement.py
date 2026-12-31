#!/usr/bin/env python3
"""How closely do two independent scorers agree?  Rules: two-scorer-instructions-record-2.txt

    python3 two_scorer_agreement.py first.csv second.csv
    python3 two_scorer_agreement.py --self-test
"""
import csv, hashlib, math, sys
from pathlib import Path


# Record 2 intake repair, 31 December 2026. The blank form and the scoring,
# weighting, cap, agreement and interpretation rules are unchanged.
TEMPLATE = Path(__file__).resolve().with_name("two-scorer-form-record-2.csv")
TEMPLATE_SHA256 = "d621b30d31301cb9aff8910a5e3f55b42a82afa871ca474dec813b65326008e3"
FIELDS = ("bank", "check", "name", "max_points", "points",
          "cap_applies_yes_no", "reason_and_page")


def rows(path):
    """Read the exact submission schema; fail rather than drop malformed cells."""
    try:
        with open(path, encoding="utf-8-sig", newline="") as fh:
            reader = csv.DictReader(fh, strict=True)
            if reader.fieldnames != list(FIELDS):
                raise SystemExit(f"{path}: header must match the blank Record 2 form")
            for line, row in enumerate(reader, 2):
                if None in row or any(row[f] is None for f in FIELDS):
                    raise SystemExit(f"{path}: row {line}: wrong number of columns")
                yield line, {f: row[f].strip() for f in FIELDS}
    except (OSError, UnicodeError, csv.Error) as e:
        raise SystemExit(f"{path}: cannot read CSV: {e}") from e


def template():
    """The published, unchanged blank form defines the expected keys and maxima."""
    try:
        digest = hashlib.sha256(TEMPLATE.read_bytes()).hexdigest()
    except OSError as e:
        raise SystemExit(f"Missing canonical blank form beside this script: {TEMPLATE}") from e
    if digest != TEMPLATE_SHA256:
        raise SystemExit("Canonical blank form fingerprint differs. Download the original archived template.")
    expected = {}
    limits = {}
    for _, r in rows(TEMPLATE):
        k = r["bank"], r["check"]
        if k in expected:
            raise SystemExit("Canonical template has a duplicate key.")
        c = k[1]
        m = None if c == "cap" else int(r["max_points"])
        expected[k] = r["name"], m
        if c != "cap":
            if c in limits and limits[c] != m:
                raise SystemExit("Canonical template maxima disagree.")
            limits[c] = m
    banks = {b for b, _ in expected}
    if len(banks) != 19 or len(limits) != 16 or sum(limits.values()) != 100:
        raise SystemExit("Canonical template does not match the 19-bank, sixteen-check rubric.")
    if set(expected) != {(b, c) for b in banks for c in [*limits, "cap"]}:
        raise SystemExit("Canonical template does not contain all 323 distinct keys.")
    return expected, limits


def read(path):
    expected, limits = template()
    points, caps, seen = {}, {}, set()
    for line, r in rows(path):
        b, c = r["bank"], r["check"]
        k = b, c
        loc = f"{path}: row {line}, {b}/{c}"
        if k not in expected:
            raise SystemExit(f"{loc}: unexpected bank or check")
        if k in seen:
            raise SystemExit(f"{loc}: duplicate entry")
        seen.add(k)
        name, m = expected[k]
        if r["name"] != name:
            raise SystemExit(f"{loc}: check name does not match canonical form")
        if c == "cap":
            if r["max_points"] or r["points"]:
                raise SystemExit(f"{loc}: cap row must not contain points or maximum")
            v = r["cap_applies_yes_no"].lower()
            if v not in ("yes", "no"):
                raise SystemExit(f"{loc}: write yes or no for the cap")
            caps[b] = v == "yes"
            continue
        try:
            p, submitted_max = float(r["points"]), float(r["max_points"])
        except ValueError:
            raise SystemExit(f"{loc}: points or maximum missing/not numeric")
        if not math.isfinite(submitted_max) or submitted_max != m:
            raise SystemExit(f"{loc}: maximum must equal canonical {m}")
        if not math.isfinite(p) or not 0 <= p <= m:
            raise SystemExit(f"{loc}: points must be finite and in 0 to {m}")
        if r["cap_applies_yes_no"]:
            raise SystemExit(f"{loc}: cap decision belongs on the cap row")
        if not r["reason_and_page"]:
            raise SystemExit(f"{loc}: cite the reason/source/page, or explicit missing disposition per instructions")
        points[k] = p
    missing = set(expected) - seen
    if missing:
        sample = ", ".join(f"{b}/{c}" for b, c in sorted(missing)[:8])
        raise SystemExit(f"{path}: missing {len(missing)} canonical entries ({sample}); no agreement calculated")
    return points, caps, limits


def kappa(x, y, top):
    """Weighted kappa: 1 = always agree, 0 = no better than chance; far-apart answers count more. None if nobody varies."""
    n = len(x); seen = sum((a - b) ** 2 for a, b in zip(x, y)) / n
    chance = sum((a - b) ** 2 for a in x for b in y) / n ** 2
    return None if chance == 0 else 1 - seen / chance


def compare(one, two):
    (p, pc, lim), (q, qc, other_lim) = one, two
    if lim != other_lim or set(pc) != set(qc):
        raise SystemExit("The two forms do not use the same canonical checks and banks.")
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
    elif len(sys.argv) == 3:
        one, two = read(sys.argv[1]), read(sys.argv[2])
        print("Intake passed: 19 banks × 16 checks + one cap per bank (323 entries per form).")
        print("Reasons present; source accuracy, independence and receipt timing require custodian review.")
        show(*compare(one, two))
    else: sys.exit(__doc__)
