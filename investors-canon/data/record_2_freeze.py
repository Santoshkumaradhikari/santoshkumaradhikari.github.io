"""The Investor's Canon - Record 2 freeze script (Chapter 80, Lessons 80.9-80.10).

Turns the evidence workbook into frozen Canon Scores on the freeze date, with the website's own
Score Engine (js/canon-engine.js, rubric 1.6.0), and computes the protocol's simple rivals.
Run once, after the close of the freeze date (15 January 2027, 1 Magh 2083):

  python3 record_2_freeze.py <workbook.json> <nepse-data/data/company-wise> <YYYY-MM-DD> <out-folder> [--dry-run]

Rules written into this script (see record-2-preregistration-2026-12-02.txt):
  - price = that bank's closing price on the freeze date; if it did not trade, the last close before it.
  - turnover = 6 calendar months up to the freeze date, divided by all NEPSE trading days in that window.
  - P/E and P/B medians = medians of the 19 banks on the freeze date (EPS of the latest four quarters, latest book value).
  - any input still marked 'gap' on the freeze date is scored by Chapter 64's missing-data rule ('unverified', middle row),
    except pledging, which uses Chapter 64's own limit for unverified pledging (at most 4 of 6).
  - nothing is filled in by guess; nothing is changed after the freeze.
"""
import csv, glob, hashlib, json, os, statistics, subprocess, sys
from datetime import date, timedelta

WB, SRC, DAY, OUT = sys.argv[1:5]
DRY = '--dry-run' in sys.argv
ENGINE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'js', 'canon-engine.js')
STATUS_OF = {"roes": "roe", "car": "capital", "tier1": "capital", "cet1": "capital", "profits": "earnings",
             "promoter_fall": "promoter", "audit": "audit", "board": "board", "free_float": "float",
             "moat": "moat", "concentration": "concentration", "loan_cagr": "growth", "eps_series": "eps",
             "div_cash": "div_record", "div_payout": "div_source"}


def prices(sym):
    rows = list(csv.DictReader(open(os.path.join(SRC, sym + '.csv'))))
    return [(r['published_date'], float(r['close']), float(r['traded_amount'] or 0)) for r in rows if float(r['close']) > 0]


def main():
    wb = json.load(open(WB))['banks']
    banks = sorted(wb)
    series = {b: prices(b) for b in banks}
    start = (date.fromisoformat(DAY) - timedelta(days=183)).isoformat()
    days = sorted({d for s in series.values() for d, _, _ in s if start < d <= DAY})
    inputs = {}
    for b in banks:
        r = {k: v for k, v in wb[b].items() if k != 'bank'}
        val = lambda k: r[k]['value'] if k in r else None
        before = [x for x in series[b] if x[0] <= DAY]
        price = before[-1][1]
        amt = {d: a for d, _, a in series[b]}
        window = [amt.get(d, 0.0) for d in days]
        status = {}
        for k, part in STATUS_OF.items():
            st = r.get(k, {}).get('status', 'gap')
            if st == 'gap':
                status[part] = 'unavailable' if k == 'concentration' else 'unverified'
            elif st == 'estimated' and status.get(part) != 'unverified':
                status[part] = 'estimated'
        roes = val('roes')
        inp = {
            "sector": "commercial", "price": price, "price_date": before[-1][0],
            "roes": roes if roes and None not in roes else "", "car": val('car'), "tier1": val('tier1'), "cet1": val('cet1'),
            "breach_3y": bool(val('breach_3y')), "profits": val('profits') if val('profits') and None not in val('profits') else "",
            "promoter_fall": val('promoter_fall') if val('promoter_fall') is not None else "",
            "pledged": val('pledged') if val('pledged') is not None else "", "pledge_unverified": val('pledged') is None,
            "audit": val('audit') or "", "independents": (val('board') or {}).get('independents', ""),
            "legal_min": (val('board') or {}).get('legal_min', ""), "late_filings": (val('board') or {}).get('late_filings', ""),
            "turnover_avg": sum(window) / len(window), "turnover_median": statistics.median(window),
            "days_traded": sum(1 for a in window if a > 0), "free_float": val('free_float'),
            "eps_ttm": val('eps_ttm'), "bvps": val('bvps'), "moat": val('moat') or "", "concentration": val('concentration') or "",
            "loan_cagr": val('loan_cagr'), "system_cagr": val('system_cagr'), "deposit_cagr": val('deposit_cagr'),
            "credit_peak": bool(val('credit_peak')), "system_verified": True,
            "gross_npl": val('gross_npl'), "class_npl": val('class_npl'),
            "eps_series": val('eps_series') or "", "div_cash": val('div_cash') or "", "div_payout": val('div_payout') or "",
            "merger": bool(val('merger')), "status": status,
        }
        inp['pe_now'] = price / inp['eps_ttm'] if inp['eps_ttm'] and inp['eps_ttm'] > 0 else None
        inp['pb_now'] = price / inp['bvps']
        inputs[b] = inp
    med_pe = statistics.median([i['pe_now'] for i in inputs.values() if i['pe_now']])
    med_pb = statistics.median([i['pb_now'] for i in inputs.values()])
    roe_avg = {b: statistics.mean(i['roes']) for b, i in inputs.items() if i['roes']}
    med_roe = statistics.median(roe_avg.values()) if len(roe_avg) >= 5 else None
    for b, i in inputs.items():
        i.update(median_pe=round(med_pe, 2), median_pb=round(med_pb, 3), peers=len(inputs),
                 roe_ge_median=("" if med_roe is None or b not in roe_avg else "yes" if roe_avg[b] >= med_roe else "no"),
                 npl_ok=("" if i['gross_npl'] is None else "yes" if i['gross_npl'] <= i['class_npl'] else "no"))
    js = ("const E=require(%r);const I=JSON.parse(require('fs').readFileSync(0,'utf8'));const o={};"
          "for(const k in I){const r=E.scoreCompany(I[k]);o[k]={total:r.total,bq:r.bq,sa:r.sa,grade:r.grade,flaggedPts:r.flaggedPts,"
          "dims:r.dims,band:r.band,capped:r.capped||null};}console.log(JSON.stringify({version:E.VERSION,scores:o}));") % ENGINE
    res = json.loads(subprocess.run(['node', '-e', js], input=json.dumps(inputs), capture_output=True, text=True, check=True).stdout)
    MAX = {"fin": 20, "gov": 15, "liq": 10, "val": 15, "dur": 15, "gro": 15, "div": 10}
    rows = []
    for b in banks:
        s, i = res['scores'][b], inputs[b]
        eq = statistics.mean(s['dims'][k] / m for k, m in MAX.items()) * 100
        roe_last = (wb[b]['roes']['value'] or [None])[-1]
        jgap = ((roe_last / 100 - 0.05) / 0.07) / i['pb_now'] if roe_last is not None else None
        rows.append(dict(bank=b, total=s['total'], business_quality=s['bq'], share_attractiveness=s['sa'], grade=s['grade'],
                         flagged_points=s['flaggedPts'], **{k: s['dims'][k] for k in MAX}, price=i['price'], price_date=i['price_date'],
                         pe=round(i['pe_now'], 2) if i['pe_now'] else "", pb=round(i['pb_now'], 3),
                         rival_equal_weight=round(eq, 2), rival_justified_gap=round(jgap, 3) if jgap is not None else "",
                         roe_latest=roe_last, gross_npl=i['gross_npl'], capital_cushion=round(i['car'] - 11, 2)))
    def rank(key, high=True):
        vals = [r for r in rows if r[key] not in ("", None)]
        order = sorted(vals, key=lambda r: r[key], reverse=high)
        return {r['bank']: n + 1 for n, r in enumerate(order)}
    rk = [rank('roe_latest'), rank('gross_npl', False), rank('capital_cushion'), rank('pb', False)]
    for r in rows:
        got = [x[r['bank']] for x in rk if r['bank'] in x]
        r['rival_four_number_rank'] = round(statistics.mean(got), 2) if len(got) == 4 else ""
    rows.sort(key=lambda r: (-r['total'], -r['business_quality'], r['bank']))
    n = len(rows); cut = [round(n / 3), n - round(n / 3)]
    for k, r in enumerate(rows):
        r['group'] = 'Top' if k < cut[0] else 'Bottom' if k >= cut[1] else 'Middle'
    os.makedirs(OUT, exist_ok=True)
    tag = ('dry-run-' if DRY else '') + DAY
    with open(os.path.join(OUT, f'record-2-{tag}.csv'), 'w', newline='') as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0])); w.writeheader(); w.writerows(rows)
    meta = dict(record=2, freeze_date=DAY, dry_run=DRY, rubric=res['version'],
                engine_sha256=hashlib.sha256(open(ENGINE, 'rb').read()).hexdigest(),
                workbook_sha256=hashlib.sha256(open(WB, 'rb').read()).hexdigest(),
                medians=dict(pe=round(med_pe, 2), pb=round(med_pb, 3), roe=med_roe), trading_days_in_window=len(days),
                inputs=inputs)
    json.dump(meta, open(os.path.join(OUT, f'record-2-{tag}.json'), 'w'), indent=1)
    print(f"{'DRY RUN - not a record. ' if DRY else ''}{n} banks scored with rubric {res['version']}; "
          f"median P/E {med_pe:.2f}, P/B {med_pb:.3f}; files in {OUT}")


if __name__ == '__main__':
    main()
