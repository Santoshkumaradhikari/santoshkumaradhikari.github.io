#!/usr/bin/env python3
"""Record 2, reporting only: more weights, each dimension left out in turn, more one-line rivals, and the reading of the results.
Registered in record-2-amendment-5-2026-12-23.txt before any score exists. Reads the frozen file; changes no score.

    python3 record_2_lab.py models  record-2-2027-01-14.json lab.csv
    python3 record_2_lab.py results record-2-2027-01-14.json lab.csv outcomes.csv
    python3 record_2_lab.py --self-test

outcomes.csv has one line per bank: bank,return_pct,no_adverse_event,worst_fall_pct   (no_adverse_event: 1 = none, 0 = at least one)
"""
import csv, json, math, os, random, statistics as st, sys
from record_2_challengers import rank, CAP

MAX = {"fin": 20, "gov": 15, "liq": 10, "val": 15, "dur": 15, "gro": 15, "div": 10}
WEIGHTS = (100, 90, 80, 70, 30, 20, 10, 0)
def num(v):
    if v in (None, ""): return None
    x = float(v)
    if not math.isfinite(x): raise ValueError("Non-finite numeric input")
    return x


def bank_rows(rows, expected, label):
    """Validate identity before any benchmark or ranking. Blank outcomes stay blank."""
    out = {}
    for row in rows:
        b = row["bank"]
        if b in out: raise ValueError(f"{label}: duplicate bank {b}")
        if b not in expected: raise ValueError(f"{label}: unexpected bank {b}")
        out[b] = row
    if set(out) != set(expected):
        raise ValueError(f"{label}: missing bank(s) {sorted(set(expected) - set(out))}")
    return out


def outcome_rows(f, outcomes):
    raw = bank_rows(outcomes, f["scores"], "outcomes")
    out = {}
    for b, row in raw.items():
        x = {k: num(row.get(k)) for k in ("return_pct", "no_adverse_event", "worst_fall_pct")}
        if x["no_adverse_event"] not in (None, 0, 1):
            raise ValueError(f"{b}: no_adverse_event must be 0, 1 or blank")
        out[b] = x
    return out


def models(s, i):
    """Higher is always better. None = no rank."""
    keys = ["canon", "business", "share"] + [f"w{w}_{100 - w}{e}" for w in WEIGHTS for e in ("", "_capped")] + ["without_" + d for d in MAX]
    if s["excluded"]: return dict.fromkeys(keys + ["roe", "low_pb", "earnings_yield", "dividend_yield"])
    out = {"canon": s["total"], "business": s["bq"], "share": s["sa"]}
    for w in WEIGHTS:
        x = round(w * s["bq"] / 75 + (100 - w) * s["sa"] / 25, 6)
        out[f"w{w}_{100 - w}"] = x
        out[f"w{w}_{100 - w}_capped"] = min(x, CAP) if s["capReasons"] else x
    for d, m in MAX.items(): out["without_" + d] = round(100 * (s["raw"] - s["dims"][d]) / (100 - m), 6)      # before the cap, on a scale of 100
    roes, price, eps, pb = i.get("roes") or [], num(i.get("price")), num(i.get("eps_ttm")), num(i.get("pb_now"))
    # The registered cash dividend yield requires actual cash per share, not EPS times a
    # payout ratio whose denominator is distributable profit. Missing remains missing.
    cash = num(i.get("cash_dps_fy8283"))
    roe_values = [num(v) for v in roes]
    out["roe"] = st.mean(roe_values) if len(roe_values) == 3 and all(v is not None for v in roe_values) else None
    out["low_pb"] = None if pb is None or pb <= 0 else -pb
    out["earnings_yield"] = None if eps is None or price is None or price <= 0 else round(100 * eps / price, 6)
    out["dividend_yield"] = None if cash is None or cash < 0 or price is None or price <= 0 else round(100 * cash / price, 6)
    return out


def build(f):
    m = {b: models(s, f["inputs"][b]) for b, s in f["scores"].items()}
    a, z = (rank({b: m[b][k] for b in m}) for k in ("roe", "earnings_yield"))
    for b in m: m[b]["quality_and_value"] = -(a[b] + z[b]) / 2 if b in a and b in z else None
    return [dict(bank=b, **{k: "" if v is None else v for k, v in m[b].items()}) for b in sorted(m)]


def ranks(v):
    r = rank(dict(enumerate(v))); return [-r[k] for k in range(len(v))]


def link(x, y):
    if len(x) != len(y): raise ValueError("rank arrays need equal length")
    if len(set(x)) < 2 or len(set(y)) < 2: return None
    a, b = ranks(x), ranks(y); ma, mb = st.mean(a), st.mean(b)
    a, b = [v - ma for v in a], [v - mb for v in b]
    # Pearson correlation of average ranks; compatible with Python 3.9 too.
    return max(-1.0, min(1.0, math.fsum(u*v for u,v in zip(a,b)) /
                         math.sqrt(math.fsum(u*u for u in a)*math.fsum(v*v for v in b))))


def read(x, y, turns=10000):
    """Descriptive rank link, exchangeable-label permutation reference and nominal bank-resampling interval."""
    v = link(x, y)
    if v is None: return None
    z = list(y); hits = 0
    for _ in range(turns): random.shuffle(z); hits += abs(link(x, z)) >= abs(v) - 1e-12
    draws = []
    for _ in range(turns // 4):
        k = [random.randrange(len(x)) for _ in x]; w = link([x[a] for a in k], [y[a] for a in k])
        if w is not None: draws.append(w)
    draws.sort(); n = len(draws)
    if not n: return None
    return v, (hits + 1) / (turns + 1), draws[int(.025 * n)], draws[int(.975 * n) - 1]


def holm_three(p):
    """The registered family has three hypotheses even if one is untestable (p=1)."""
    if len(p) != 3: raise ValueError("expected three registered readings")
    order = sorted(range(3), key=lambda k: 1 if p[k] is None else p[k])
    adj, worst = {}, 0
    for n, k in enumerate(order):
        worst = max(worst, min(1, (1 if p[k] is None else p[k]) * (3 - n)))
        if p[k] is not None: adj[k] = worst
    return adj


def results(f, lab, outcomes, turns=10000):
    random.seed(20270115)
    O = outcome_rows(f, outcomes)
    L = bank_rows(lab, f["scores"], "model rows")
    models_present = set(lab[0]) - {"bank"}
    if not {"business", "share", "canon"} <= models_present:
        raise ValueError("model rows: missing registered main columns")
    # Check the published pre-outcome model vector against the frozen inputs before using any returns.
    if models_present == set(build(f)[0]) - {"bank"}:
        expected = build(f)
    elif "quality_value" in models_present:
        from record_2_candidate import build as candidate_build
        expected = candidate_build(f)
    else:
        raise ValueError("model rows: unknown registered model set")
    truth = bank_rows(expected, f["scores"], "recomputed models")
    if models_present != set(expected[0]) - {"bank"}:
        raise ValueError("model rows: missing or unexpected model columns")
    for bank, row in L.items():
        if set(row) != set(truth[bank]) or any(num(row[k]) != num(truth[bank][k]) for k in models_present):
            raise ValueError(f"model rows: {bank} differs from frozen inputs")
    def pair(model, outcome):
        b = [k for k in sorted(L) if num(L[k][model]) is not None and O.get(k, {}).get(outcome) is not None]
        return b, [num(L[k][model]) for k in b], [O[k][outcome] for k in b]
    lines = ["MAIN READINGS, fixed before the freeze (permutation reference and nominal bank-resampling range; Holm correction for all three)"]
    main = [("business", "no_adverse_event", "Business Quality and staying out of trouble"), ("share", "return_pct", "Share Attractiveness and return"), ("canon", "return_pct", "Canon Score and return")]
    got = []
    for m, o, label in main:
        b, x, y = pair(m, o)
        few = o == "no_adverse_event" and min(y.count(0), y.count(1)) < 3
        got.append((label, len(b), None if few or len(b) < 8 else read(x, y, turns)))
    adj = holm_three([r[2][1] if r[2] else None for r in got])
    for k, (label, n, r) in enumerate(got):
        lines.append(f"  {label:<46} {n} banks  " + ("too few cases to say" if r is None else f"link {r[0]:+.2f}, range {r[2]:+.2f} to {r[3]:+.2f}, p {r[1]:.3f}, allowing for three {adj[k]:.3f}"))
    lines += ["", "EVERY MODEL, for information only (the best of many is often luck)", f"  {'':<22}{'return n':>9}{'link: return':>13}{'fall n':>8}{'link: worst fall':>18}{'top - bottom third':>20}{'top beat matched mean':>24}"]
    for m in [k for k in lab[0] if k != "bank"]:
        b, x, y = pair(m, "return_pct")
        if len(b) < 8 or len(set(x)) < 2 or len(set(y)) < 2: lines.append(f"  {m:<22}{len(b):>9}{'not estimable':>15}"); continue
        order = sorted(range(len(b)), key=lambda k: (-x[k], b[k])); t = round(len(b) / 3); avg = st.mean(y)
        top, bottom = [y[k] for k in order[:t]], [y[k] for k in order[-t:]]
        b2, x2, y2 = pair(m, "worst_fall_pct"); w = link(x2, y2) if len(b2) >= 8 else None
        lines.append(f"  {m:<22}{len(b):>9}{link(x, y):>+13.2f}{len(b2):>8}{'' if w is None else format(w, '+.2f'):>18}{st.mean(top) - st.mean(bottom):>+20.1f}{sum(v > avg for v in top):>17} of {t}")
    benchmark = [o["return_pct"] for o in O.values() if o["return_pct"] is not None]
    if len(benchmark) == len(f["scores"]):
        lines.append(f"  {'all banks, equal money':<22} average return {st.mean(benchmark):+.1f}%")
    else:
        lines.append(f"  {'all banks, equal money':<22} unavailable: {len(benchmark)}/{len(f['scores'])} returns")
    lines.append("Model-specific matched samples may differ; return comparisons are not directly comparable across different samples.")
    lines.append("Reference fractions assume interchangeable bank labels; bank resampling ignores shared shocks. Neither is a causal or multi-year inference.")
    return "\n".join(lines)


def self_test():
    r = random.Random(4); f = dict(scores={}, inputs={}); out = []
    for k in range(19):
        d = {q: r.randint(2, m) for q, m in MAX.items()}; raw = sum(d.values()); sa = d["val"] + d["liq"]
        f["scores"][f"B{k:02}"] = dict(total=min(raw, 54) if k == 0 else raw, raw=raw, bq=raw - sa, sa=sa, dims=d, capReasons=["test"] if k == 0 else [], excluded=k == 18)
        f["inputs"][f"B{k:02}"] = dict(roes=[10 + k, 11 + k, 12 + k], price=300, eps_ttm=20 + k, pb_now=1 + k / 10, div_payout=[50] * 5, eps_series=[20] * 5, cash_dps_fy8283=12)
        out.append(dict(bank=f"B{k:02}", return_pct=str(raw), no_adverse_event=str(int(raw - sa > 40)), worst_fall_pct=str(-k)))
    lab = build(f); a, z = lab[0], lab[18]
    s = f["scores"]["B00"]
    assert a["w100_0"] == round(100 * s["bq"] / 75, 6) and a["w0_100"] == round(4 * s["sa"], 6) and a["w100_0_capped"] <= 54
    assert a["without_fin"] == round(100 * (s["raw"] - s["dims"]["fin"]) / 80, 6) and z["canon"] == "" and a["dividend_yield"] == round(100 * 12 / 300, 6)
    text = results(f, lab, out, 400)
    assert "Canon Score and return" in text and "+1.00" not in text.split("\n")[1] and "too few cases" not in text.split("\n")[3]
    assert read([1, 2, 3, 4, 5, 6, 7, 8], [1, 2, 3, 4, 5, 6, 7, 8], 200)[0] == 1 and link([1, 1], [1, 2]) is None
    print("Record 2 lab: self-test passed (invented banks)")


def frozen(path):
    f = json.load(open(path, encoding="utf-8"))
    if f.get("dry_run") or f.get("record") != 2 or f.get("freeze_date") != "2027-01-14": sys.exit("STOPPED: this is not the frozen Record 2 file of 14 January 2027.")
    return f


if __name__ == "__main__":
    a = sys.argv[1:]
    if a == ["--self-test"]: self_test()
    elif len(a) == 3 and a[0] == "models":
        if os.path.exists(a[2]): sys.exit("STOPPED: the output file already exists.")
        rows = build(frozen(a[1]))
        with open(a[2], "w", newline="", encoding="utf-8") as fh: w = csv.DictWriter(fh, list(rows[0])); w.writeheader(); w.writerows(rows)
        print(len(rows), "banks written to", a[2])
    elif len(a) == 4 and a[0] == "results":
        rd = lambda p: list(csv.DictReader(open(p, encoding="utf-8-sig", newline="")))
        print(results(frozen(a[1]), rd(a[2]), rd(a[3])))
    else: sys.exit(__doc__)
