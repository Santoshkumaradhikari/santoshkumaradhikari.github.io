#!/usr/bin/env python3
"""Tests of data/record_2_freeze.py on invented prices (no real score is computed or shown)."""
import copy, csv, importlib.util, json, statistics, subprocess, sys, tempfile
from datetime import date, timedelta
from pathlib import Path
DATA = Path(__file__).resolve().parent.parent / "investors-canon" / "data"
spec = importlib.util.spec_from_file_location("freeze", DATA / "record_2_freeze.py")
F = importlib.util.module_from_spec(spec); spec.loader.exec_module(F)
DAY = "2027-01-14"
real = json.load(open(DATA / "record-2-evidence-workbook.json"))
wb = real["banks"]
days = [d for d in (date(2026, 7, 1) + timedelta(n) for n in range(199)) if d.weekday() < 5]
series = {b: [(d.isoformat(), 300.0 + 10 * k, 6e6) for j, d in enumerate(days) if b != "EBL" or j % 10 < 3] for k, b in enumerate(sorted(wb))}
assert F.six_months_before("2027-01-14") == "2026-07-14" and F.six_months_before("2026-08-31") == "2026-02-28"
inp, med, win, _ = F.build_inputs(wb, series, DAY)
assert F.score(inp) == F.score({b: {k:v for k,v in i.items() if k not in ("roe_latest","cash_dps_fy8283","cash_dps_evidence")} for b,i in inp.items()})
assert 25 < inp["EBL"]["days_traded"] < 35 and inp["NABIL"]["days_traded"] == 100          # F06: a percentage
w = copy.deepcopy(wb); w["NABIL"]["eps_ttm"]["value"] = -4; w["NBL"]["bvps"]["value"] = -10   # F12: separate peer groups
i2, m2, _, _ = F.build_inputs(w, series, DAY)
assert (m2["peers_pe"], m2["peers_pb"]) == (med["peers_pe"] - 1, med["peers_pb"] - 1) and i2["NABIL"]["pe_now"] is None
assert med["pe"] == statistics.median(i["price"] / i["eps_ttm"] for i in inp.values() if i["eps_ttm"] > 0)
year, run = [50] * 5, [20] * 5                                                              # F10: lower of two readings
rec = {"div_cash": {"value": [True] * 5}, "div_payout_year": {"value": year}, "div_payout_running": {"value": run}}
assert F.payout(rec)[0] == run and F.payout({"div_cash": rec["div_cash"], "div_payout": {"value": year}})[0] == [None] * 5
w = copy.deepcopy(wb)                                                                       # F11: governance and capital inputs reach the engine
for k in ("problematic", "penalised", "repeated_selling", "restated"): w["SCB"][k] = {"value": True, "status": "verified"}
w["SCB"]["writeback_max"] = {"value": 40, "status": "verified"}
w["SBI"]["fraud"] = {"value": True, "status": "verified"}
i3, _, _, _ = F.build_inputs(w, series, DAY); r3 = F.score(i3)["scores"]
assert "problematic" in " ".join(r3["SCB"]["capReasons"]) and r3["SCB"]["total"] <= 54 and r3["SCB"]["provisional"]
assert i3["SCB"]["writeback_max"] == 40 and r3["SBI"]["excluded"]
rows = F.table(w, i3, F.score(i3)); assert next(r for r in rows if r["bank"] == "SBI")["group"] == "Excluded" and len(rows) == 19
assert inp["ADBL"]["status"]["capital"] == "unverified" and inp["ADBL"]["status"]["div_source"] == "unverified"
assert all(b["cet1"]["value"] is None and b["cet1"]["status"] == "gap" for k, b in wb.items() if k != "EBL")   # NRB prints Tier 1 only
assert wb["EBL"]["cet1"]["value"] == wb["EBL"]["tier1"]["value"]                                    # its own report shows no Additional Tier 1
assert all(b["gross_npl"]["status"] == "verified" and b["class_npl"]["value"] == 5.71 for b in wb.values())
with tempfile.TemporaryDirectory() as t:                                                    # a real freeze must stop; a dry run must not
    t = Path(t); (t / "p").mkdir()
    for b, s in series.items():
        with open(t / "p" / f"{b}.csv", "w", newline="") as fh:
            c = csv.writer(fh); c.writerow(["published_date", "close", "traded_amount"]); c.writerows(s)
    def run_it(book, *x):
        # Exercise the production path at a simulated timestamp in a temporary directory, never real future data.
        shim = "import sys; from datetime import datetime, timezone; sys.path.insert(0,sys.argv.pop(1)); import record_2_freeze as f; f.main(datetime(2027,1,14,10,0,tzinfo=timezone.utc))"
        return subprocess.run([sys.executable, "-c", shim, str(DATA), str(book), str(t / "p"), DAY, str(t / "o"), *x], capture_output=True, text=True)
    early = "import sys; from datetime import datetime, timezone; sys.path.insert(0,sys.argv.pop(1)); import record_2_freeze as f; f.main(datetime(2027,1,14,9,0,tzinfo=timezone.utc))"
    a = subprocess.run([sys.executable,"-c",early,str(DATA),str(DATA / "record-2-evidence-workbook.json"),str(t / "p"),DAY,str(t / "o")],capture_output=True,text=True)
    assert a.returncode and "has not reached" in a.stderr and not (t / "o").exists()
    a = run_it(DATA / "record-2-evidence-workbook.json")
    assert a.returncode and "FREEZE STOPPED" in a.stderr and not (t / "o").exists()
    a = run_it(DATA / "record-2-evidence-workbook.json", "--dry-run"); assert a.returncode == 0, a.stderr
    ready = copy.deepcopy(real)
    for b in ready["banks"].values():
        for k in F.YES_NO: b[k] = {"value": False, "status": "verified"}
    json.dump(ready, open(t / "ready.json", "w"))
    a = run_it(t / "ready.json"); assert a.returncode == 0, a.stderr
    a = run_it(t / "ready.json"); assert a.returncode and "already exists" in a.stderr
    assert sorted(p.name for p in (t / "o").iterdir() if "dry" not in p.name) == ["record-2-2027-01-14.csv", "record-2-2027-01-14.json"]
    m = json.load(open(t / "o" / "record-2-2027-01-14.json")); assert len(m["price_files_sha256"]) == 19 and m["scores"]["EBL"]["parts"]
    ch = [sys.executable, str(DATA / "record_2_challengers.py")]                                             # amendment 3: challengers read the frozen file only
    assert subprocess.run(ch + ["--self-test"], capture_output=True).returncode == 0
    a = subprocess.run(ch + [str(t / "o" / "record-2-2027-01-14.json"), str(t / "ch.csv")], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    assert len((t / "ch.csv").read_text().splitlines()) == 20
    a = subprocess.run(ch + [str(t / "o" / "record-2-2027-01-14.json"), str(t / "ch.csv")], capture_output=True, text=True); assert a.returncode and "already exists" in a.stderr
    fa = [sys.executable, str(DATA / "record_2_factorial.py")]                                               # amendment 4
    a = subprocess.run(fa + ["--self-test"], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    a = subprocess.run(fa + [str(t / "o" / "record-2-2027-01-14.json"), str(t / "fa.csv")], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    assert len((t / "fa.csv").read_text().splitlines()) == 20
    ag = [sys.executable, str(DATA / "two_scorer_agreement.py")]                                             # two-scorer kit
    a = subprocess.run(ag + ["--self-test"], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    la = [sys.executable, str(DATA / "record_2_lab.py")]                                                     # amendment 5
    a = subprocess.run(la + ["--self-test"], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    a = subprocess.run(la + ["models", str(t / "o" / "record-2-2027-01-14.json"), str(t / "lab.csv")], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    banks = [r["bank"] for r in csv.DictReader(open(t / "lab.csv"))]; assert len(banks) == 19
    (t / "out.csv").write_text("bank,return_pct,no_adverse_event,worst_fall_pct\n" + "".join(f"{b},{k},{k % 2},{-k}\n" for k, b in enumerate(banks)))   # invented results
    a = subprocess.run(la + ["results", str(t / "o" / "record-2-2027-01-14.json"), str(t / "lab.csv"), str(t / "out.csv")], capture_output=True, text=True); assert a.returncode == 0 and "Canon Score and return" in a.stdout, a.stderr
    ca = [sys.executable, str(DATA / "record_2_candidate.py")]                                               # amendment 6
    a = subprocess.run(ca + ["--self-test"], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    a = subprocess.run(ca + ["models", str(t / "o" / "record-2-2027-01-14.json"), str(t / "ca.csv")], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    assert len((t / "ca.csv").read_text().splitlines()) == 20
    a = subprocess.run(ca + ["answer", str(t / "o" / "record-2-2027-01-14.json"), str(t / "out.csv")], capture_output=True, text=True); assert a.returncode == 0 and "ways to choose" in a.stdout, a.stderr
    a = subprocess.run(la + ["results", str(t / "o" / "record-2-2027-01-14.json"), str(t / "ca.csv"), str(t / "out.csv")], capture_output=True, text=True); assert a.returncode == 0, a.stderr
    (t / "p" / "ZZZ.csv").write_text("published_date,close,traded_amount\n2027-01-10,5,5\n")                  # F20: any company's trade makes a market day
    assert "2027-01-10" in F.trading_days(str(t / "p"))
assert any("not the registered freeze date" in p for p in F.problems(wb, series, "2027-01-15"))              # F19
assert any("no bank has positive traded amount" in p for p in F.problems(wb,{b:[(d,c,0 if d==DAY else a) for d,c,a in rows] for b,rows in series.items()},DAY))
x = {b: dict(i, car=12.001 if b == "NABIL" else 12.004 if b == "SCB" else i["car"]) for b, i in inp.items()}    # F21: ranks use unrounded figures
q = {r["bank"]: r for r in F.table(wb, x, F.score(inp))}; assert q["NABIL"]["capital_cushion"] == q["SCB"]["capital_cushion"]
subprocess.run([sys.executable, str(Path(__file__).resolve().parent / "test-record-2-research.py")], check=True)
print("Record 2 freeze script: unit, peer, payout, hard-limit, stop and no-overwrite checks passed (invented prices)")
