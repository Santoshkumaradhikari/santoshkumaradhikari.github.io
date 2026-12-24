"""The Investor's Canon - Record 2 freeze script (Chapter 80, Lessons 80.9-80.10).

Turns the evidence workbook into frozen Canon Scores on the freeze date (rubric 1.6.0, implementation candidate
1.6.1-rc3: js/canon-engine-v1.6.1-rc3.js), and computes the protocol's simple rivals.
Run once, after the close of the freeze date (14 January 2027, 30 Poush 2083):

  python3 record_2_freeze.py <workbook.json> <nepse-data/data/company-wise> <YYYY-MM-DD> <out-folder> [--dry-run]

Rules written into this script (record-2-preregistration-2026-12-02.txt and its two amendments of 23 December 2026, and record-2-calendar-amendment-2026-12-24.txt):
  - price = that bank's closing price on the freeze date; if it did not trade, the last close before it.
  - turnover = 6 calendar months up to the freeze date, divided by all NEPSE trading days in that window (a trading day is
    any date on which any company in the price folder traded);
    trading frequency is sent to the engine as a PERCENTAGE of those days.
  - P/E median = banks with positive EPS; P/B median = banks with positive book value; each needs its own five peers.
    Medians are used unrounded.
  - any input still marked 'gap' is scored by Chapter 64's missing-data rule; unverified pledging takes at most 4 of 6.
  - dividend payout: both readings (running total and the year's own figure) are scored and the lower is kept. With only
    one reading, the missing one is taken at its worst.
  - a real freeze stops if a bank has no recorded answer for a hard limit, or a figure the script cannot do without.
"""
import calendar, csv, glob, hashlib, json, os, statistics, subprocess, sys
from datetime import date, datetime, timedelta, timezone

ENGINE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'js', 'canon-engine-v1.6.1-rc3.js')
# workbook field -> scored part whose evidence status it affects
STATUS_OF = {"roes": "roe", "car": "capital", "tier1": "capital", "cet1": "capital", "breach_3y": "capital",
             "profits": "earnings", "writeback_max": "earnings", "promoter_fall": "promoter", "audit": "audit",
             "board": "board", "free_float": "float", "eps_ttm": "pe", "bvps": "pb", "moat": "moat",
             "concentration": "concentration", "loan_cagr": "growth", "system_cagr": "growth", "deposit_cagr": "growth",
             "gross_npl": "growth", "class_npl": "growth", "adj_npl": "growth", "adj_npl_prev": "growth",
             "restructured": "growth", "eps_series": "eps", "div_cash": "div_record", "div_payout": "div_record",
             "div_payout_running": "div_record", "div_payout_year": "div_record", "div_source": "div_source"}
# the engine itself decides what a gap in these means (it may not change the points)
ENGINE_JUDGES = {"gross_npl", "class_npl", "adj_npl", "adj_npl_prev", "restructured", "writeback_max",
                 "div_payout", "div_payout_running", "div_payout_year"}
RANK = {None: 0, "verified": 0, "estimated": 1, "unavailable": 2, "unverified": 3}
FREEZE_DAY = '2027-01-14'            # calendar amendment approved before scoring
NPT = timezone(timedelta(hours=5, minutes=45))

def scheduled_close(day):
    # The normal NEPSE close is 15:00 Nepal time; verify any official schedule change before freeze.
    return datetime.fromisoformat(day + 'T15:00:00').replace(tzinfo=NPT)
YES_NO = ("problematic", "fraud", "disclaimer", "penalised", "repeated_selling", "restated", "breach_3y", "merger", "credit_peak")
NEEDED = ("car", "tier1", "loan_cagr", "system_cagr", "deposit_cagr", "free_float", "eps_ttm", "bvps")
MAX = {"fin": 20, "gov": 15, "liq": 10, "val": 15, "dur": 15, "gro": 15, "div": 10}


def prices(src, sym):
    with open(os.path.join(src, sym + '.csv')) as fh:
        rows = [(r['published_date'], float(r['close']), float(r['traded_amount'] or 0)) for r in csv.DictReader(fh)]
    return sorted(r for r in rows if r[1] > 0)


def six_months_before(day):
    d = date.fromisoformat(day)
    y, m = (d.year, d.month - 6) if d.month > 6 else (d.year - 1, d.month + 6)
    return date(y, m, min(d.day, calendar.monthrange(y, m)[1])).isoformat()


def full(v):
    return v if v and None not in v else None


def reporting_cash_dps(rec, day):
    """Optional FY 2082/83 gross cash NPR per comparable share, before the freeze.
    This input goes to the reporting-only dividend-yield rival, not Canon scoring.
    """
    e = rec.get("cash_dps_fy8283") or {}
    v, publication = e.get("value"), e.get("published_date")
    if e.get("status") != "verified" or not e.get("source") or not publication or v is None:
        return None
    try:
        import math
        if date.fromisoformat(publication) > date.fromisoformat(day) or isinstance(v, bool): return None
        if publication == day:
            # Same-day evidence needs an explicit, timezone-aware publication timestamp.
            raw_at = e.get("published_at")
            if not isinstance(raw_at, str): return None
            at = datetime.fromisoformat(raw_at.replace("Z", "+00:00"))
            if at.tzinfo is None or at.astimezone(NPT).date().isoformat() != day or at > scheduled_close(day): return None
        x = float(v)
        return x if math.isfinite(x) and x >= 0 else None
    except (TypeError, ValueError): return None


def payout(rec):
    """The registered interim rule: the reading that gives fewer points. Returns payouts and a note."""
    val = lambda k: (rec.get(k) or {}).get('value')
    cash, one, a, b = val('div_cash'), val('div_payout'), val('div_payout_running'), val('div_payout_year')
    if not full(cash):
        return "", "no dividend record"
    out = lambda p: 5 if not p else sum(1 for c, x in zip(cash, p) if c and (x is None or x < 30 or x > 70))
    if a and b:
        return (a if out(a) >= out(b) else b), "both readings scored, lower kept"
    return [None] * 5, "both payout readings not recorded; missing one taken at its worst"


def status_of(rec):
    status = {}
    for k, part in STATUS_OF.items():
        if k in rec:
            st = rec[k].get('status', 'gap')
        elif k in ("div_source", "roes", "profits", "promoter_fall", "audit", "board", "free_float", "moat",
                   "concentration", "eps_series", "div_cash", "breach_3y"):
            st = 'gap'
        else:
            continue
        if st == 'gap':
            if k in ENGINE_JUDGES:
                continue
            st = 'unavailable' if k == 'concentration' else 'unverified'
        if RANK[st] > RANK[status.get(part)]:
            status[part] = st
    return status


def trading_days(src):
    """Every date on which any company in the folder traded: the whole market's calendar, not only the banks'."""
    out = set()
    for p in glob.glob(os.path.join(src, '*.csv')):
        with open(p) as fh:
            out |= {r['published_date'] for r in csv.DictReader(fh) if float(r['traded_amount'] or 0) > 0}
    return sorted(out)


def problems(wb, series, day):
    """Everything that must be settled before a real freeze."""
    out = []
    for b in sorted(wb):
        val = lambda k: (wb[b].get(k) or {}).get('value')
        for k in YES_NO:
            if not isinstance(val(k), bool):
                out.append(f"{b}: check '{k}' has no recorded yes/no answer")
        for k in NEEDED:
            if val(k) is None:
                out.append(f"{b}: '{k}' is missing")
        if val('bvps') == 0:
            out.append(f"{b}: book value is exactly zero; check the figure")
        before = [x for x in series[b] if x[0] <= day]
        if not before:
            out.append(f"{b}: no price on or before {day}")
        elif (date.fromisoformat(day) - date.fromisoformat(before[-1][0])).days > 10:
            out.append(f"{b}: last price is from {before[-1][0]}")
    if day != FREEZE_DAY:
        out.append(f"{day} is not the registered freeze date, {FREEZE_DAY}")
    if not any(d == day and amount > 0 for s in series.values() for d, _, amount in s):
        out.append(f"no bank has positive traded amount on {day}: verify actual exchange session and complete files")
    return out


def build_inputs(wb, series, day, market=None):
    start = six_months_before(day)
    days = [d for d in (market or sorted({d for s in series.values() for d, _, _ in s})) if start < d <= day]
    inputs, notes = {}, {}
    for b in sorted(wb):
        r = {k: v for k, v in wb[b].items() if isinstance(v, dict)}
        val = lambda k: r[k].get('value') if k in r else None
        blank = lambda k: "" if val(k) is None else val(k)
        before = [x for x in series[b] if x[0] <= day]
        price = before[-1][1]
        amt = {d: a for d, _, a in series[b]}
        window = [amt.get(d, 0.0) for d in days]
        pay, notes[b] = payout(r)
        board = val('board') or {}
        inp = {
            "sector": "commercial", "price": price, "price_date": before[-1][0],
            "roes": full(val('roes')) or "", "car": val('car'), "tier1": val('tier1'), "cet1": val('cet1'),
            # Reporting-only: never substitute these for the three-year ROE or payout inputs used by the engine.
            "roe_latest": (val('roes') or [None])[-1],
            "cash_dps_fy8283": reporting_cash_dps(r, day),
            "cash_dps_evidence": r.get("cash_dps_fy8283", {}),
            "breach_3y": bool(val('breach_3y')), "profits": full(val('profits')) or "", "writeback_max": blank('writeback_max'),
            "promoter_fall": blank('promoter_fall'), "repeated_selling": val('repeated_selling') is True,
            "pledged": blank('pledged'), "pledge_unverified": val('pledged') is None,
            "audit": val('audit') or "", "disclaimer": val('disclaimer') is True, "penalised": val('penalised') is True,
            "independents": board.get('independents', ""), "legal_min": board.get('legal_min', ""),
            "late_filings": board.get('late_filings', ""), "tests_met": board.get('tests_met', ""),
            "turnover_avg": sum(window) / len(window), "turnover_median": statistics.median(window),
            "days_traded": 100 * sum(1 for a in window if a > 0) / len(window),
            "block_excluded": blank('block_excluded'), "free_float": val('free_float'),
            "eps_ttm": val('eps_ttm'), "bvps": val('bvps'), "moat": blank('moat'), "concentration": blank('concentration'),
            "loan_cagr": val('loan_cagr'), "system_cagr": val('system_cagr'), "deposit_cagr": val('deposit_cagr'),
            "credit_peak": bool(val('credit_peak')), "system_verified": (r.get('system_cagr') or {}).get('status') == 'verified',
            "gross_npl": val('gross_npl'), "class_npl": val('class_npl'), "adj_npl": val('adj_npl'),
            "adj_npl_prev": val('adj_npl_prev'), "restructured": val('restructured'),
            "eps_series": full(val('eps_series')) or "", "div_cash": full(val('div_cash')) or "", "div_payout": pay,
            "div_source": val('div_source') or "", "merger": bool(val('merger')),
            "problematic": val('problematic') is True, "fraud": val('fraud') is True, "restated": val('restated') is True,
            "status": status_of(r),
        }
        inputs[b] = inp
    pe = {b: i['price'] / i['eps_ttm'] for b, i in inputs.items() if i['eps_ttm'] is not None and i['eps_ttm'] > 0}
    pb = {b: i['price'] / i['bvps'] for b, i in inputs.items() if i['bvps'] is not None and i['bvps'] > 0}
    roe = {b: statistics.mean(i['roes']) for b, i in inputs.items() if i['roes']}
    med = dict(pe=statistics.median(pe.values()) if pe else None, pb=statistics.median(pb.values()) if pb else None,
               roe=statistics.median(roe.values()) if len(roe) >= 5 else None, peers_pe=len(pe), peers_pb=len(pb), peers_roe=len(roe))
    for b, i in inputs.items():
        i.update(pe_now=pe.get(b), pb_now=pb.get(b), median_pe=med['pe'], median_pb=med['pb'], peers_pe=len(pe), peers_pb=len(pb),
                 roe_ge_median=("" if med['roe'] is None or b not in roe else "yes" if roe[b] >= med['roe'] else "no"),
                 npl_ok=("" if i['gross_npl'] is None or i['class_npl'] is None else "yes" if i['gross_npl'] <= i['class_npl'] else "no"))
    return inputs, med, days, notes


def score(inputs):
    js = ("const E=require(process.argv[1]);const I=JSON.parse(require('fs').readFileSync(0,'utf8'));const o={};"
          "for(const k in I){const r=E.scoreCompany(I[k]);o[k]={total:r.total,raw:r.raw,bq:r.bq,sa:r.sa,grade:r.grade,flaggedPts:r.flaggedPts,"
          "dims:r.dims,band:r.band||'Excluded',capReasons:r.capReasons,excluded:r.excluded,provisional:r.provisional,"
          "missingParts:r.missingParts,parts:r.parts};}console.log(JSON.stringify({version:E.VERSION,scores:o}));")
    p = subprocess.run(['node', '-e', js, os.path.abspath(ENGINE)], input=json.dumps(inputs), capture_output=True, text=True)
    if p.returncode:
        sys.exit("The engine refused an input:\n" + p.stderr[-900:])
    return json.loads(p.stdout)


def table(wb, inputs, res):
    rows, exact = [], {}
    for b in sorted(wb):
        s, i = res['scores'][b], inputs[b]
        eq = statistics.mean(s['dims'][k] / m for k, m in MAX.items()) * 100
        roe_last = ((wb[b].get('roes') or {}).get('value') or [None])[-1]
        jgap = ((roe_last / 100 - 0.05) / 0.07) / i['pb_now'] if roe_last is not None and i['pb_now'] else None
        exact[b] = dict(roe_latest=roe_last, gross_npl=i['gross_npl'], pb=i['pb_now'],
                        capital_cushion=None if i['car'] is None else i['car'] - 11)
        rows.append(dict(bank=b, total="" if s['total'] is None else s['total'], before_cap=s['raw'], cap_reasons='; '.join(s['capReasons']),
                         excluded=s['excluded'], business_quality=s['bq'], share_attractiveness=s['sa'], grade=s['grade'],
                         provisional=s['provisional'], flagged_points=s['flaggedPts'], **{k: s['dims'][k] for k in MAX},
                         price=i['price'], price_date=i['price_date'],
                         pe=round(i['pe_now'], 2) if i['pe_now'] else "", pb=round(i['pb_now'], 3) if i['pb_now'] else "",
                         rival_equal_weight=round(eq, 2), rival_justified_gap=round(jgap, 3) if jgap is not None else "",
                         roe_latest=roe_last, gross_npl=i['gross_npl'],
                         capital_cushion=round(i['car'] - 11, 2) if i['car'] is not None else ""))

    def rank(key, high=True):
        got = {b: x[key] for b, x in exact.items() if x[key] is not None}      # ranked on unrounded figures
        place, n = {}, 1
        for v in sorted(set(got.values()), reverse=high):                      # equal figures share the average place
            c = list(got.values()).count(v)
            place[v] = n + (c - 1) / 2
            n += c
        return {b: place[v] for b, v in got.items()}
    rk = [rank('roe_latest'), rank('gross_npl', False), rank('capital_cushion'), rank('pb', False)]
    for r in rows:
        got = [x[r['bank']] for x in rk if r['bank'] in x]
        r['rival_four_number_rank'] = round(statistics.mean(got), 2) if len(got) == 4 else ""
    rows.sort(key=lambda r: (r['total'] == "", -(r['total'] or 0), -r['business_quality'], r['bank']))
    ranked = [r for r in rows if r['total'] != ""]
    n = len(ranked); cut = [round(n / 3), n - round(n / 3)]
    for r in rows:
        r['group'] = 'Excluded'
    for k, r in enumerate(ranked):
        r['group'] = 'Top' if k < cut[0] else 'Bottom' if k >= cut[1] else 'Middle'
    return rows


def main(now=None):
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    if len(args) != 4:
        sys.exit(__doc__)
    path, src, day, out = args
    dry = '--dry-run' in sys.argv
    now = datetime.now(timezone.utc) if now is None else now
    if not dry and (day != FREEZE_DAY or now < scheduled_close(FREEZE_DAY)):
        sys.exit("FREEZE STOPPED: registered 14 January 2027 session has not reached its scheduled Nepal-time close, or date is incorrect.")
    wb = json.load(open(path))['banks']
    series = {b: prices(src, b) for b in sorted(wb)}
    todo = problems(wb, series, day)
    if todo and not dry:
        sys.exit(f"FREEZE STOPPED: {len(todo)} item(s) to settle first; no file was written.\n  - " + "\n  - ".join(todo))
    inputs, med, days, notes = build_inputs(wb, series, day, trading_days(src))
    res = score(inputs)
    rows = table(wb, inputs, res)
    os.makedirs(out, exist_ok=True)
    tag = ('dry-run-' if dry else '') + day
    files = [os.path.join(out, f'record-2-{tag}.{x}') for x in ('csv', 'json')]
    if not dry and any(os.path.exists(f) for f in files):
        sys.exit("FREEZE STOPPED: a frozen record already exists here and must not be overwritten.")
    sha = lambda f: hashlib.sha256(open(f, 'rb').read()).hexdigest()
    meta = dict(record=2, freeze_date=day, freeze_run_time_utc=now.astimezone(timezone.utc).isoformat(), calendar_amendment='record-2-calendar-amendment-2026-12-24.txt', outcome_readings_on_or_after=['2028-01-15','2030-01-15'], dry_run=dry, rubric='1.6.0', implementation=res['version'], engine_sha256=sha(ENGINE),
                   script_sha256=sha(os.path.abspath(__file__)), workbook_sha256=sha(path), medians=med,
                   trading_days_in_window=len(days), payout_notes=notes, unsettled=todo, inputs=inputs, scores=res['scores'],
                price_files_sha256={b: sha(os.path.join(src, b + '.csv')) for b in sorted(wb)},
                source_limits="Turnover is as reported in the price files; block and negotiated trades are not separated unless "
                              "'block_excluded' is recorded for a bank.")
    with open(files[0] + '.part', 'w', newline='') as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0])); w.writeheader(); w.writerows(rows)
    with open(files[1] + '.part', 'w') as fh:
        json.dump(meta, fh, indent=1)
    for x in files:                          # both files appear complete, or not at all
        os.replace(x + '.part', x)
    print(f"{'DRY RUN - not a record. ' if dry else ''}{len(rows)} banks scored, rubric 1.6.0 ({res['version']}); "
          f"{len(todo)} item(s) unsettled; files in {out}")


if __name__ == '__main__':
    main()
