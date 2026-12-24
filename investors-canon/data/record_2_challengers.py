#!/usr/bin/env python3
"""Challenger models for Record 2, worked out from the frozen file only. Registered in record-2-amendment-3-2026-12-23.txt.

    python3 record_2_challengers.py record-2-2027-01-14.json challengers.csv
    python3 record_2_challengers.py --self-test

Reporting only: no challenger changes a Canon Score or the pass and fail rules. Refuses a dry run and never overwrites.
"""
import csv, json, os, sys

MAX_BQ, MAX_SA, CAP = 75, 25, 54
SEVERE = 'promoter/pledging check scored 0'
MODELS = ["canon", "w60_40", "w50_50", "w40_60", "w25_75", "no_cap", "checks_equal", "selling_ordinary", "slow_loan_growth"]


def models(s, i):
    """s = one bank's frozen score, i = its frozen inputs. Higher is always better."""
    if s['excluded']:
        return {m: None for m in MODELS}
    weigh = lambda b: round(b * s['bq'] / MAX_BQ + (100 - b) * s['sa'] / MAX_SA, 6)
    out = {"canon": s['total'], "w60_40": weigh(60), "w50_50": weigh(50), "w40_60": weigh(40), "w25_75": weigh(25), "no_cap": s['raw']}
    if len(s['parts']) != 16:
        raise SystemExit("expected 16 checks for a bank, found %d" % len(s['parts']))
    out["checks_equal"] = round(100 * sum(p['pts'] / p['max'] for p in s['parts']) / 16, 6)
    # repeated selling scores 2 of 6 (or less, if the fall or the pledge alone gives less) and is no longer severe by itself
    old = next(p['pts'] for p in s['parts'] if p['key'] == 'promoter')
    new, reasons = old, list(s['capReasons'])
    if i.get('repeated_selling'):
        fall, pledge = i.get('promoter_fall'), i.get('pledged')
        a = 6 if fall in (None, "") else 0 if fall > 5 else 2 if fall >= 3 else 4 if fall >= 1 else 6
        b = 6 if pledge in (None, "") else 6 if pledge < 10 else 4 if pledge < 25 else 2 if pledge <= 50 else 0
        new = min(2, a, b)
        if new > 0:
            reasons = [r for r in reasons if r != SEVERE and not r.startswith('governance total')]
            if s['dims']['gov'] - old + new < 5:
                reasons.append('governance total under 5 of 15')
    t = s['raw'] - old + new
    out["selling_ordinary"] = min(t, CAP) if reasons else t
    g = i.get('loan_cagr')
    out["slow_loan_growth"] = None if g in (None, "") else -g
    return out


def rank(values):
    """1 = best; equal values share the average place; a missing value gets no rank."""
    got = {b: v for b, v in values.items() if v is not None}
    return {b: sum(w > v for w in got.values()) + (sum(w == v for w in got.values()) + 1) / 2 for b, v in got.items()}


def build(frozen):
    m = {b: models(s, frozen['inputs'][b]) for b, s in frozen['scores'].items()}
    r = {k: rank({b: m[b][k] for b in m}) for k in MODELS}
    return [dict(bank=b, **{k: "" if m[b][k] is None else m[b][k] for k in MODELS},
                 **{"rank_" + k: r[k].get(b, "") for k in MODELS}) for b in sorted(m)]


def self_test():
    def bank(pts, bq, sa, sell=False, fall=0, pledged="", reasons=(), g=9, gov=10):
        parts = [dict(key='promoter', pts=pts, max=6)] + [dict(key=str(n), pts=2, max=4) for n in range(15)]
        raw = bq + sa
        return (dict(total=min(raw, CAP) if reasons else raw, raw=raw, bq=bq, sa=sa, dims=dict(gov=gov), parts=parts, capReasons=list(reasons), excluded=False),
                dict(repeated_selling=sell, promoter_fall=fall, pledged=pledged, loan_cagr=g))
    a, b = bank(6, 60, 20), bank(0, 54, 20, True, reasons=[SEVERE], g=4)
    x, y = models(*a), models(*b)
    assert (x['canon'], x['no_cap'], x['w50_50'], x['selling_ordinary']) == (80, 80, 80, 80)
    assert (y['canon'], y['no_cap'], y['selling_ordinary']) == (54, 74, 76)
    assert models(*bank(0, 54, 20, True, reasons=[SEVERE, 'capital below the minimum in a layer']))['selling_ordinary'] == 54
    assert models(*bank(0, 54, 20, True, fall=6, reasons=[SEVERE]))['selling_ordinary'] == 54      # a large fall stays severe
    assert models(*bank(0, 54, 20, True, pledged=60, reasons=[SEVERE]))['selling_ordinary'] == 54  # a heavy pledge stays severe
    assert models(*bank(0, 40, 20, True, reasons=[SEVERE], gov=2))['selling_ordinary'] == 54       # governance still under 5
    assert round(models(*bank(3, 75, 0))['w25_75'], 6) == 25 and round(models(*bank(3, 75, 0))['checks_equal'], 6) == 50
    rows = build(dict(scores=dict(A=a[0], B=b[0], C=a[0]), inputs=dict(A=a[1], B=b[1], C=a[1])))
    assert [r['rank_canon'] for r in rows] == [1.5, 3, 1.5] and [r['rank_slow_loan_growth'] for r in rows] == [2.5, 1, 2.5]
    print("Record 2 challengers: self-test passed (invented banks)")


if __name__ == '__main__':
    if sys.argv[1:] == ['--self-test']:
        self_test(); sys.exit()
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    frozen = json.load(open(sys.argv[1], encoding='utf-8'))
    if frozen.get('dry_run') or frozen.get('record') != 2 or frozen.get('freeze_date') != '2027-01-14':
        sys.exit("STOPPED: this is not the frozen Record 2 file of 14 January 2027.")
    if os.path.exists(sys.argv[2]):
        sys.exit("STOPPED: the output file already exists.")
    rows = build(frozen)
    with open(sys.argv[2], 'w', newline='', encoding='utf-8') as fh:
        w = csv.DictWriter(fh, list(rows[0])); w.writeheader(); w.writerows(rows)
    print(len(rows), "banks,", len(MODELS), "models written to", sys.argv[2])
