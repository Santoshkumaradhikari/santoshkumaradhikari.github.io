"""Record 2 evidence-only integrity preflight, 30 December 2026.
No score, ranking or outcome is computed; the registered freeze script is untouched.
Use: python3 record_2_preflight.py <workbook.json> [--prices <as-of-price-folder>]
Use --self-test for invented examples only.
"""
import argparse, csv, hashlib, json, math
from datetime import date, datetime, time, timedelta, timezone
from pathlib import Path

BANKS = frozenset("ADBL CZBIL EBL GBIME HBL KBL LSL MBL NABIL NBL NICA NIMB NMB PCBL PRVU SANIMA SBI SBL SCB".split())
DAY = date(2027, 1, 14)
NPT = timezone(timedelta(hours=5, minutes=45))
CLOSE = datetime.combine(DAY, time(15), NPT)
FLAGS = frozenset("problematic fraud disclaimer penalised repeated_selling restated breach_3y merger credit_peak".split())
REQUIRED = frozenset("car tier1 loan_cagr system_cagr deposit_cagr free_float eps_ttm bvps".split())
NUMBERS = REQUIRED | frozenset("cet1 gross_npl class_npl adj_npl adj_npl_prev restructured writeback_max promoter_fall pledged block_excluded concentration".split())
PERCENT = frozenset("free_float gross_npl class_npl adj_npl adj_npl_prev pledged concentration".split())
ARRAYS = {"roes": 3, "profits": 6, "eps_series": 6, "div_cash": 5, "div_payout": 5,
          "div_payout_running": 5, "div_payout_year": 5}
AUDIT = frozenset("clean emphasis restated_or_large_rpt qualified_limited qualified_serious_or_going_concern adverse_disclaimer_undisclosed_rpt".split())
CATEGORIES = {"audit": AUDIT, "div_source": frozenset(("genuine", "partly", "capital"))}
SCORED = FLAGS | NUMBERS | ARRAYS.keys() | CATEGORIES.keys() | {"board", "moat"}
GAPS = {"gap", "unavailable", "unverified"}


def unique(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate JSON key: " + key)
        result[key] = value
    return result


def number(value):
    return type(value) in (int, float) and math.isfinite(value)


def dated(record):
    raw = record.get("published_date")
    try:
        published = date.fromisoformat(raw)
    except (ValueError, TypeError):
        return False
    # A same-day item needs an explicit timezone and publication at or before close.
    if published > DAY:
        return False
    stamp = record.get("published_at")
    if stamp or published == DAY:
        try:
            moment = datetime.fromisoformat(stamp.replace("Z", "+00:00"))
            return (moment.tzinfo is not None and moment.utcoffset() is not None
                    and moment.astimezone(NPT).date() == published and moment <= CLOSE)
        except (ValueError, TypeError, AttributeError):
            return False
    return True


def valid_value(field, v):
    if field in FLAGS:
        return type(v) is bool
    if field in NUMBERS:
        if not number(v):
            return False
        if field in PERCENT and not 0 <= v <= 100:
            return False
        if field == "bvps" and v == 0:
            return False
        if field == "block_excluded" and v < 0:
            return False
        return True
    if field in ARRAYS:
        if type(v) is not list or len(v) != ARRAYS[field]:
            return False
        if field == "div_cash":
            return all(x is None or type(x) is bool for x in v)
        return all(x is None or (number(x) and (not field.startswith("div_payout") or x >= 0)) for x in v)
    if field in CATEGORIES:
        return isinstance(v, str) and v in CATEGORIES[field]
    if field == "moat":
        return (type(v) in (int, float, str) and str(v) in {"0", "2", "5", "8", "0.0", "2.0", "5.0", "8.0"})
    if field == "board":
        return (isinstance(v, dict) and all(type(v.get(k)) is int and v[k] >= 0
                for k in ("independents", "legal_min", "late_filings"))
                and v.get("tests_met") in (None, "yes", "no", ""))
    return False


def inspect(workbook):
    problems, gaps = [], []
    banks = workbook.get("banks") if isinstance(workbook, dict) else None
    if not isinstance(workbook, dict) or workbook.get("record") != 2 or type(banks) is not dict:
        return ["Not a Record 2 workbook"], []
    if set(banks) != BANKS:
        problems.append("Universe differs from registered 19-bank manifest")
    for bank, record in banks.items():
        if bank not in BANKS or not isinstance(record, dict):
            problems.append(f"{bank}: unknown bank or malformed record")
            continue
        for field in sorted(SCORED):
            r = record.get(field)
            mandatory = field in REQUIRED or field in FLAGS
            if r is None:
                (problems if mandatory else gaps).append(f"{bank}/{field}: absent")
                continue
            if type(r) is not dict:
                problems.append(f"{bank}/{field}: field is not an evidence record")
                continue
            status, value = r.get("status"), r.get("value")
            if status in GAPS:
                # A stale value marked gap must not enter the locked original engine.
                if mandatory or value is not None:
                    problems.append(f"{bank}/{field}: unsupported mandatory answer or non-null value marked gap")
                else:
                    gaps.append(f"{bank}/{field}: {status}")
                continue
            if status not in ("verified", "estimated") or (field in FLAGS and status != "verified"):
                problems.append(f"{bank}/{field}: invalid status or unverified required flag")
                continue
            if not isinstance(r.get("source"), str) or not r["source"].strip() or not dated(r):
                problems.append(f"{bank}/{field}: missing source or invalid point-in-time publication evidence")
            if not valid_value(field, value):
                problems.append(f"{bank}/{field}: malformed or out-of-domain value")
            if isinstance(value, list) and None in value:
                gaps.append(f"{bank}/{field}: partial list, missing elements explicitly shown")
            # Missing separately required CET1 and institution-specific capital evidence
            # remain review items; software cannot certify regulatory compliance.
        for field in ("cet1", "pledged", "audit", "board"):
            r = record.get(field)
            if not isinstance(r, dict) or r.get("status") != "verified":
                gaps.append(f"{bank}/{field}: reviewer must resolve applicable evidence or document missing-data treatment")
    return problems, gaps


def prices(folder):
    errors, hashes, close_seen = [], {}, False
    fs = sorted(folder.glob("*.csv"))
    if not BANKS <= {p.stem for p in fs}:
        errors.append("Price folder lacks at least one registered bank")
    for p in fs:
        if p.is_symlink():
            errors.append(f"{p.name}: symlink not allowed"); continue
        hashes[p.name] = hashlib.sha256(p.read_bytes()).hexdigest()
        seen = set()
        last = None
        with p.open(encoding="utf-8-sig", newline="") as f:
            for r in csv.DictReader(f):
                try:
                    d = date.fromisoformat(r["published_date"])
                    c, a = float(r["close"]), float(r["traded_amount"] or 0)
                    if d in seen or d > DAY or not number(c) or not number(a) or c <= 0 or a < 0:
                        raise ValueError
                    seen.add(d)
                    last = max(d, last) if last else d
                    close_seen |= p.stem in BANKS and d == DAY and a > 0
                except (ValueError, TypeError, KeyError):
                    errors.append(f"{p.name}: duplicate, post-cutoff or invalid price/amount row")
                    break
        if p.stem in BANKS and (last is None or (DAY-last).days > 10):
            errors.append(f"{p.name}: absent or stale close")
    if not close_seen:
        errors.append("No bank with positive amount on the freeze day")
    return errors, hashes


def self_test():
    def ev(value, status="verified", published="2027-01-13"):
        return dict(value=value, status=status, source="invented fixture", published_date=published)
    def wb():
        return {"record": 2, "banks": {b: {**{k: ev(False) for k in FLAGS},
                   **{k: ev(10) for k in REQUIRED}} for b in BANKS}}
    assert not inspect(wb())[0]
    def fail(change):
        x = wb(); change(x); assert inspect(x)[0]
    fail(lambda x: x["banks"].pop("ADBL"))
    fail(lambda x: x["banks"].update(FAKE_BANK=x["banks"]["ADBL"]))
    fail(lambda x: x["banks"]["ADBL"].update(car=ev(float("inf"))))
    fail(lambda x: x["banks"]["ADBL"].update(car=ev(12,"gap")))
    fail(lambda x: x["banks"]["ADBL"].update(car=ev(12,published="2027-01-15")))
    fail(lambda x: x["banks"]["ADBL"].update(car=ev(12,published="2027-01-14")))
    fail(lambda x: x["banks"]["ADBL"].update(car={"value":12,"status":"verified"}))
    fail(lambda x: x["banks"]["ADBL"].update(fraud=ev(False,"estimated")))
    fail(lambda x: x["banks"]["ADBL"].update(fraud=ev("false")))
    fail(lambda x: x["banks"]["ADBL"].update(div_payout=ev([40,40,-1,40,40])))
    fail(lambda x: x["banks"]["ADBL"].update(roes=ev([10,20])))
    fail(lambda x: x["banks"]["ADBL"].update(bvps=ev(0)))
    fail(lambda x: x["banks"]["ADBL"].update(free_float=ev(101)))
    x=wb(); x["banks"]["ADBL"]["car"]=dict(ev(12,published="2027-01-14"),published_at="2027-01-14T14:55:00+05:45")
    assert not inspect(x)[0]
    x["banks"]["ADBL"]["car"]["published_at"]="2027-01-14T15:01:00+05:45"
    assert inspect(x)[0]
    try: json.loads('{"banks":{},"banks":{}}',object_pairs_hook=unique)
    except ValueError: pass
    else: raise AssertionError("duplicate JSON key accepted")
    from tempfile import TemporaryDirectory
    with TemporaryDirectory() as tmp:
        folder=Path(tmp)
        good="published_date,close,traded_amount\n2027-01-14,100,1000\n"
        for bank in BANKS: (folder/(bank+".csv")).write_text(good)
        errors, hashes=prices(folder); assert not errors and len(hashes)==19
        p=folder/"ADBL.csv"
        for content in (
            good+"2027-01-14,101,2000\n",
            good+"2027-01-15,101,2000\n",
            good.replace("100,1000", "nan,1000"),
            good.replace("100,1000", "100,-1")
        ):
            p.write_text(content); assert prices(folder)[0]
        p.unlink(); assert prices(folder)[0]
    print("Record 2 preflight: 23 synthetic checks passed; no scores or actual price data used")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("workbook", type=Path, nargs="?")
    parser.add_argument("--prices", type=Path)
    parser.add_argument("--self-test", action="store_true")
    a = parser.parse_args()
    if a.self_test: self_test(); return
    if not a.workbook: parser.error("workbook path required")
    if a.workbook.is_symlink(): parser.error("workbook must not be a symlink")
    raw = a.workbook.read_bytes()
    try:
        w = json.loads(raw, object_pairs_hook=unique)
    except ValueError as exc:
        parser.error(str(exc))
    errors, gaps = inspect(w)
    if a.prices:
        if datetime.now(NPT) < CLOSE:
            parser.error("Actual freeze-day price inspection is not permitted before registered close")
        extra, hashes = prices(a.prices); errors += extra
        print("Price archive SHA256 manifest:", json.dumps(hashes, sort_keys=True))
    else:
        errors.append("Price archive not checked; run final preflight after registered close")
    print("Workbook SHA256:", hashlib.sha256(raw).hexdigest())
    print(f"Blocking checks: {len(errors)}; explicit gap/review items: {len(gaps)}")
    for row in errors: print("BLOCK:",row)
    for row in gaps: print("REVIEW:",row)
    if errors: raise SystemExit("NOT READY; no score calculated")
    print("Mechanical preflight only passed; independent source/flag, protocol and calendar review still required.")


if __name__ == "__main__":
    main()
