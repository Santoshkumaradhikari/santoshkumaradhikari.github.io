"""The Investor's Canon - sensitivity test of the 2021 bank test (Lesson 80.7) and stability of Forward Record 1 (Lesson 80.9).
Hypotheses written first: sensitivity-valuation-hypotheses-2026-12-02.txt (parts A and B).

  python3 canon_sensitivity_2021.py <nepse-data/data/company-wise>

The scoring code is the same as the scripts behind Lessons 80.7 (rubric 1.1) and 80.9 (rubric 1.2); every cut-off is
a parameter so it can be moved. Baselines are checked against the published results before anything is varied.
"""
import csv, json, math, random, statistics as st, sys
from datetime import date
from pathlib import Path
HERE = Path(__file__).parent
sys.path.insert(0, str(HERE))
import bank_fundamentals_2020_2021 as B
import record_1_inputs_2026_11_17 as R

PRICES = Path(sys.argv[1])
SCORE_DATE, CRASH_END, END = "2021-08-19", "2022-12-30", "2026-11-13"


# ---------- bonus/rights-adjusted prices, mergers followed (as in Lesson 80.7)
def load(sym):
    out, idx, prev = [], None, None
    for r in csv.DictReader(open(PRICES / f"{sym}.csv")):
        c = float(r["close"])
        if prev is None:
            idx = c
        else:
            raw = c / prev - 1
            try:
                pch = float(r["per_change"]) / 100
            except ValueError:
                pch = None
            idx *= 1 + (pch if pch is not None and not math.isnan(pch) and abs(raw - pch) > 0.015 else raw)
        out.append((r["published_date"], c, idx, float(r["traded_amount"] or 0)))
        prev = c
    return out


SER = {}
def ser(s):
    if s not in SER:
        SER[s] = load(s)
    return SER[s]
def before(s, d):
    x = [r for r in ser(s) if r[0] <= d]
    return x[-1] if x else None
def after(s, d):
    x = [r for r in ser(s) if r[0] >= d]
    return x[0] if x else None


def value(sym, start, d, allow_after=False):
    s0 = before(sym, start)
    if s0 is None:
        return None
    last = ser(sym)[-1]
    if d <= last[0]:
        x = before(sym, d)
        if x[0] < d and allow_after:
            y = after(sym, d)
            if y and y[0] <= last[0]:
                x = y
        if x[0] < d and not allow_after and (date.fromisoformat(d) - date.fromisoformat(x[0])).days > 5:
            return None
        return x[2] / s0[2]
    acq, ratio = B.MERGERS[sym]
    shares = last[2] / last[1] / (s0[2] / s0[1])
    a0 = after(acq, last[0]); a = before(acq, d)
    if a is None or a0 is None or a[0] < a0[0]:
        a = a0
    return shares * ratio * a0[1] * (a[2] / a0[2]) / s0[1]


def spearman(x, y):
    def rank(v):
        o = sorted(range(len(v)), key=lambda i: v[i]); r = [0.0] * len(v); i = 0
        while i < len(v):
            j = i
            while j + 1 < len(v) and v[o[j + 1]] == v[o[i]]:
                j += 1
            for k in range(i, j + 1):
                r[o[k]] = (i + j) / 2 + 1
            i = j + 1
        return r
    rx, ry = rank(x), rank(y); mx, my = st.mean(rx), st.mean(ry)
    num = sum((a - mx) * (b - my) for a, b in zip(rx, ry))
    den = math.sqrt(sum((a - mx) ** 2 for a in rx) * sum((b - my) ** 2 for b in ry))
    return num / den if den else 0.0


BASE = dict(roe=(15, 10, 7), car=(13, 11.5, 11), rel=(0.8, 1.1, 1.5), loan=(15, 8, 0), adv=(5e6, 1e6, 2e5),
            sysgap=(5, 10))


def band_roe(P, avg, ys, neg_floor=False):
    a, b, c = P["roe"]
    if neg_floor and min(ys) < 0: return 1
    if avg >= a and min(ys) >= b: return 8
    return 6 if avg >= b else 4 if avg >= c else 1
def band_car(P, c):
    a, b, d = P["car"]
    return 7 if c >= a else 5 if c >= b else 3 if c >= d else 0
def band_rel(P, x, top, mid, low, worst):
    a, b, c = P["rel"]
    return top if x <= a else mid if x <= b else low if x <= c else worst
def band_adv(P, v):
    a, b, c = P["adv"]
    return 5 if v >= a else 3 if v >= b else 1 if v >= c else 0
def band_float(f): return 5 if f >= 40 else 3 if f >= 25 else 1 if f >= 10 else 0


# ---------- 2021: rubric 1.1, measurable core
U21 = [s for s in B.Q4_7778 if before(s, SCORE_DATE)[0] == SCORE_DATE]
PRICE21 = {s: before(s, SCORE_DATE)[1] for s in U21}
ADV21 = {}
for s in U21:
    w = [x[3] for x in ser(s) if "2021-02-19" <= x[0] <= SCORE_DATE]
    ADV21[s] = sum(w) / len(w)


def score21(P, wts=(1, 1, 1, 1)):
    pe = {s: PRICE21[s] / B.Q4_7778[s][8] for s in U21}; pb = {s: PRICE21[s] / B.Q4_7778[s][10] for s in U21}
    mpe, mpb = st.median(pe.values()), st.median(pb.values())
    out = {}
    for s in U21:
        n, o = B.Q4_7778[s], B.Q4_7677[s]
        ys = [o[11] / o[12] * 100, n[8] / n[10] * 100]
        rises = sum(1 for a, b in zip([o[7], o[6], n[5]], [o[6], n[5]]) if b > a)
        fin = band_roe(P, sum(ys) / 2, ys) + band_car(P, n[12]) + {2: 5, 1: 3, 0: 2}[rises]
        liq = band_adv(P, ADV21[s]) + band_float(100 - B.PROMOTER_PCT.get(s, 51.0))
        val = band_rel(P, pe[s] / mpe, 8, 6, 3, 1) + band_rel(P, pb[s] / mpb, 7, 5, 3, 1)
        g = (n[0] / o[0] - 1) * 100; a, b, c = P["loan"]
        grw = (8 if g >= a else 6 if g >= b else 3 if g >= c else 0) + {2: 7, 1: 4, 0: 0}[rises]
        out[s] = wts[0] * fin + wts[1] * liq + wts[2] * val + wts[3] * grw
    return out


CRASH = {s: value(s, SCORE_DATE, CRASH_END, True) for s in U21}
FIVE = {s: value(s, SCORE_DATE, END) for s in U21}


def rho21(sc, ret):
    k = [s for s in U21 if ret[s]]
    return spearman([sc[s] for s in k], [ret[s] for s in k])


# ---------- 2026: rubric 1.2, Forward Record 1
L26 = [s for s in R.FY8283 if s != "RBBL"]
SYS_LG = (sum(v[2] for v in R.FY8283.values()) / sum(v[3] for v in R.FY8182.values()) - 1) * 100
P26 = {s: before(s, "2026-11-13")[1] for s in L26}
ADV26 = {}
for s in L26:
    w = [float(x[3]) for x in ser(s) if "2026-05-13" <= x[0] <= "2026-11-13"]
    ADV26[s] = sum(w) / len(w)


def score26(P):
    roe_y = {}
    for s in L26:
        np_, np_r, loans, dep, eps, nwps, car, cap = R.FY8283[s]; cap1, np1, dep1, loans1, nwps1 = R.FY8182[s]
        roe_y[s] = [np_r / (nwps1 * cap1 / 100) * 100, np_ / (nwps * cap / 100) * 100]
    ravg = {s: sum(v) / 2 for s, v in roe_y.items()}; mroe = st.median(ravg.values())
    pe = {s: P26[s] / R.FY8283[s][4] if R.FY8283[s][4] > 0 else None for s in L26}
    pb = {s: P26[s] / R.FY8283[s][5] for s in L26}
    mpe = st.median(v for v in pe.values() if v); mpb = st.median(pb.values())
    out = {}
    for s in L26:
        np_, np_r, loans, dep, eps, nwps, car, cap = R.FY8283[s]; cap1, np1, dep1, loans1, nwps1 = R.FY8182[s]
        profits = [R.NP8081[s], np_r, np_]
        rises = sum(1 for a, b in zip(profits, profits[1:]) if b > a); losses = sum(1 for p in profits if p < 0)
        eq = {2: 5, 1: 3, 0: 2}[rises]
        if losses == 1: eq = min(eq, 3)
        if losses >= 2: eq = 1
        fin = band_roe(P, ravg[s], roe_y[s], True) + band_car(P, min(car, R.CAR_Q1[s])) + eq
        liq = band_adv(P, ADV26[s]) + band_float(100 - R.PROMOTER_PCT.get(s, 51.0))
        earned = ravg[s] >= mroe
        def v(x, top, mid, low, worst):
            if x is None: return worst
            if x <= P["rel"][0]: return top if earned else mid
            return mid if x <= P["rel"][1] else low if x <= P["rel"][2] else worst
        val = v(pe[s] / mpe if pe[s] else None, 8, 6, 3, 1) + v(pb[s] / mpb, 7, 5, 3, 1)
        lg = (loans / loans1 - 1) * 100; dg = (dep / dep1 - 1) * 100; gap = lg - SYS_LG; a, b = P["sysgap"]
        i = 0 if abs(gap) <= a else 1 if abs(gap) <= b else 2
        if lg < 0 and SYS_LG > 0: i = 2
        if lg - dg > 5: i = min(i + 1, 2)
        grw = [8, 5, 2][i] + {2: 7, 1: 4, 0: 0}[rises]
        out[s] = fin + liq + val + grw
    return out


def groups26(sc):
    order = sorted(L26, key=lambda s: (-sc[s], s))
    return {s: ("Top" if k < 6 else "Middle" if k < 13 else "Bottom") for k, s in enumerate(order)}


def variants():
    yield "baseline", dict(BASE)
    for key, steps in [("roe", [(-1, -1, -1), (1, 1, 1)]), ("car", [(-.5, -.5, -.5), (.5, .5, .5)]),
                       ("rel", [(-.1, -.1, -.1), (.1, .1, .1)]), ("loan", [(-3, -3, -3), (3, 3, 3)]),
                       ("sysgap", [(-1, -1), (1, 1)])]:
        for d in steps:
            P = dict(BASE); P[key] = tuple(round(a + b, 3) for a, b in zip(BASE[key], d))
            yield f"{key} {'down' if d[0] < 0 else 'up'}", P
    for m, lab in [(0.5, "down"), (2, "up")]:
        P = dict(BASE); P["adv"] = tuple(a * m for a in BASE["adv"]); yield f"adv {lab}", P


def main():
    lines = []
    say = lambda t: (print(t), lines.append(t))
    base21 = score21(BASE)
    pub = {r["Bank"]: int(r["Canon score (measurable core, out of 100)"]) for r in csv.DictReader(open(HERE / "bank-score-test-2021.csv"))}
    diff = [s for s in U21 if base21[s] + 33 != pub[s]]
    say(f"Baseline 2021: {len(U21)} banks; scores matching the published file: {len(U21) - len(diff)} of {len(U21)} {diff or ''}")
    say(f"  crash rho {rho21(base21, CRASH):+.2f} (published -0.50), five-year rho {rho21(base21, FIVE):+.2f}")
    frozen = json.load(open(HERE / "record-1-frozen-2026-11-17.json")) if (HERE / "record-1-frozen-2026-11-17.json").exists() else None
    base26 = score26(BASE); g0 = groups26(base26)
    say(f"Baseline 2026: Record 1 groups reproduced: {sum(1 for s in L26 if frozen is None or g0[s] == frozen['groups'][s])} of {len(L26)}")

    say("\nA1 + B. One cut-off moved at a time")
    say(f"{'variant':12}{'crash rho':>11}{'5-yr rho':>10}{'Record 1 same group':>22}")
    a1_crash, a1_five, stay = [], [], []
    for name, P in variants():
        s21 = score21(P); c, f = rho21(s21, CRASH), rho21(s21, FIVE)
        g = groups26(score26(P)); same = sum(1 for s in L26 if g[s] == g0[s]) / len(L26)
        if name != "baseline":
            a1_crash.append(c); a1_five.append(f); stay.append(same)
        say(f"{name:12}{c:+11.2f}{f:+10.2f}{same * 100:21.0f}%")

    say("\nA2. 10,000 random weightings of the four measured parts (each 0.5x to 1.5x)")
    rng = random.Random(20261202); a2c, a2f = [], []
    for _ in range(10000):
        w = [rng.uniform(0.5, 1.5) for _ in range(4)]; s21 = score21(BASE, w)
        a2c.append(rho21(s21, CRASH)); a2f.append(rho21(s21, FIVE))
    q = lambda v, p: sorted(v)[int(p * (len(v) - 1))]
    say(f"  crash rho: negative in {sum(1 for x in a2c if x < 0) / len(a2c) * 100:.1f}%; middle 90% from {q(a2c, .05):+.2f} to {q(a2c, .95):+.2f}")
    say(f"  5-yr rho: between -0.30 and +0.30 in {sum(1 for x in a2f if -0.3 <= x <= 0.3) / len(a2f) * 100:.1f}%; middle 90% from {q(a2f, .05):+.2f} to {q(a2f, .95):+.2f}")

    say("\nA3. Each part left out")
    for k, nm in enumerate(["Financial strength", "Liquidity", "Valuation", "Growth"]):
        w = [1, 1, 1, 1]; w[k] = 0; s21 = score21(BASE, w)
        say(f"  without {nm:19} crash rho {rho21(s21, CRASH):+.2f}   5-yr rho {rho21(s21, FIVE):+.2f}")

    say("\nA3b. Each part on its own (added after the run; not part of the written hypotheses)")
    for k, nm in enumerate(["Financial strength", "Liquidity", "Valuation", "Growth"]):
        w = [0, 0, 0, 0]; w[k] = 1; s21 = score21(BASE, w)
        say(f"  {nm:19} alone: crash rho {rho21(s21, CRASH):+.2f}   5-yr rho {rho21(s21, FIVE):+.2f}")

    allc = a1_crash + a2c; allf = a1_five + a2f
    s1 = sum(1 for x in allc if x < 0) / len(allc); s2 = sum(1 for x in allf if -0.3 <= x <= 0.3) / len(allf)
    s3 = st.mean(stay)
    say("\nVerdicts against the hypotheses written first")
    say(f"  S1 crash link negative in {s1 * 100:.1f}% of variants -> {'ROBUST (>=90%)' if s1 >= .9 else 'FRAGILE (<50%)' if s1 < .5 else 'PARTLY ROBUST'}")
    say(f"  S2 five-year link within +-0.30 in {s2 * 100:.1f}% -> {'ROBUST (>=80%)' if s2 >= .8 else 'NOT ROBUST'}")
    say(f"  S3 Record 1: on average {s3 * 100:.0f}% of banks keep their group (worst variant {min(stay) * 100:.0f}%) -> {'STABLE (>=80%)' if s3 >= .8 else 'FRAGILE'}")
    (HERE / "sensitivity-results-2026-12-02.txt").write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
