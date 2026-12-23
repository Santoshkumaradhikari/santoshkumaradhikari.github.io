#!/usr/bin/env python3
"""Record 2, reporting only: the quality-and-value rival, three ways to treat a red flag, the score from known facts only, and the
main question. Registered in record-2-amendment-6-2026-12-23.txt before any score exists. Reads the frozen file; changes no score.

    python3 record_2_candidate.py models  record-2-2027-01-15.json candidate.csv
    python3 record_2_candidate.py answer  record-2-2027-01-15.json outcomes.csv
    python3 record_2_candidate.py --self-test

outcomes.csv is the same file record_2_lab.py reads. "record_2_lab.py results" also accepts candidate.csv for the rank links.
"""
import csv, itertools, os, statistics as st, sys
from record_2_challengers import rank
from record_2_lab import frozen, num, outcome_rows

MEANINGFUL = 3.0      # points a year; below this an advantage would not pay for the work and the risk


def place(values):
    """Percentile among the banks that have a figure: 100 = best, 0 = worst. Equal figures share a place."""
    r = rank(values); n = len(r)
    return {b: 100 * (n - x) / (n - 1) for b, x in r.items()} if n > 1 else {}


def average(*parts):
    """Only banks with every figure: an unknown stays unknown and is never replaced by an average."""
    return {b: st.mean(p[b] for p in parts) for b in parts[0] if all(b in p for p in parts)}


def build(f):
    S, I = f["scores"], f["inputs"]; use = [b for b in sorted(S) if not S[b]["excluded"]]
    get = lambda fn: {b: fn(I[b]) for b in use}
    def ratio(i, key):
        a, p = num(i.get(key)), num(i.get("price")); return None if a is None or p is None or p <= 0 else a / p
    quality = average(place(get(lambda i: num(i.get("roe_latest")) if "roe_latest" in i else num(i["roes"][-1]) if i.get("roes") else None)), place(get(lambda i: None if num(i.get("gross_npl")) is None else -num(i["gross_npl"]))), place(get(lambda i: num(i.get("car")))))
    value = average(place(get(lambda i: ratio(i, "eps_ttm"))), place(get(lambda i: ratio(i, "bvps"))))
    qv = average(quality, value); rows = []
    for b in sorted(S):
        s = S[b]; known = [p for p in s["parts"] if p["status"] in ("verified", "estimated")]; top = sum(p["max"] for p in known)
        clear = not s["capReasons"] and not s["excluded"]
        rows.append(dict(bank=b, canon=s["total"], business=s["bq"], share=s["sa"], quality=quality.get(b), value=value.get(b), quality_value=qv.get(b),
                         canon_flag_only=None if s["excluded"] else s["raw"], canon_flag_excludes=s["total"] if clear else None,
                         quality_value_flag_excludes=qv.get(b) if clear else None,
                         known_facts_only=None if s["excluded"] or top < 60 else round(100 * sum(p["pts"] for p in known) / top, 6)))
    return [{k: "" if v is None else round(v, 6) if isinstance(v, float) else v for k, v in r.items()} for r in rows]


def answer(f, outcomes):
    S = f["scores"]; R = {b: r["return_pct"] for b, r in outcome_rows(f, outcomes).items()}
    if any(R[b] is None for b in S): sys.exit("STOPPED: every bank needs a return; a merged bank is followed at its swap ratio.")
    order = sorted((b for b in S if not S[b]["excluded"]), key=lambda b: (-S[b]["total"], -S[b]["bq"], b)); k = round(len(order) / 3)
    if k < 1: sys.exit("STOPPED: too few eligible banks to form a top third.")
    top, every = order[:k], sorted(S); mean = st.mean(R[b] for b in every); gap = st.mean(R[b] for b in top) - mean
    ways = [st.mean(R[b] for b in c) - mean for c in itertools.combinations(every, k)]
    p = sum(w >= gap - 1e-9 for w in ways) / len(ways)
    return gap, p, "\n".join([
        f"The Canon's top {k} banks: {', '.join(top)}", f"Average return {gap + mean:+.1f}%, all {len(every)} banks {mean:+.1f}%: advantage {gap:+.1f} points",
        f"Of all {len(ways):,} ways to choose {k} banks uniformly from the frozen universe, {p:.1%} did as well or better (conditional reference, not a causal or multi-year p-value)",
        "One record is one observation. " + ("The advantage is large enough to matter, if it repeats." if gap >= MEANINGFUL else f"It is below the {MEANINGFUL:g} points a year fixed beforehand as large enough to matter.")])


def self_test():
    f = dict(scores={}, inputs={}); out = []
    for k in range(9):
        b = f"B{k}"; parts = [dict(max=60, pts=30, status="verified"), dict(max=40, pts=40, status="unverified")]
        f["scores"][b] = dict(total=90 - k, raw=90 - k, bq=70, sa=20 - k, parts=parts, capReasons=["test"] if k == 1 else [], excluded=k == 8)
        f["inputs"][b] = dict(roes=[1, 2, 20 - k], gross_npl="" if k == 2 else k, car=20 - k, eps_ttm=30 - k, bvps=300 - k, price=300)
        out.append(dict(bank=b, return_pct=str(10 - k)))
    r = {x["bank"]: x for x in build(f)}
    assert r["B0"]["quality_value"] == 100 and r["B2"]["quality"] == "" and r["B2"]["quality_value"] == "" and r["B2"]["value"] != ""
    assert r["B1"]["canon_flag_excludes"] == "" and r["B1"]["canon_flag_only"] == 89 and r["B0"]["known_facts_only"] == 50 and r["B8"]["quality"] == ""
    gap, p, text = answer(f, out); assert round(gap, 6) == 3 and abs(p - 1 / 84) < 1e-9 and "large enough" in text      # the best 3 of 9: one way in 84
    assert place({"a": 1, "b": 1, "c": 5}) == {"a": 25, "b": 25, "c": 100}
    print("Record 2 candidate: self-test passed (invented banks)")


if __name__ == "__main__":
    a = sys.argv[1:]
    if a == ["--self-test"]: self_test()
    elif len(a) == 3 and a[0] == "models":
        if os.path.exists(a[2]): sys.exit("STOPPED: the output file already exists.")
        rows = build(frozen(a[1]))
        with open(a[2], "w", newline="", encoding="utf-8") as fh: w = csv.DictWriter(fh, list(rows[0])); w.writeheader(); w.writerows(rows)
        print(len(rows), "banks written to", a[2])
    elif len(a) == 3 and a[0] == "answer": print(answer(frozen(a[1]), list(csv.DictReader(open(a[2], encoding="utf-8-sig", newline=""))))[2])
    else: sys.exit(__doc__)
