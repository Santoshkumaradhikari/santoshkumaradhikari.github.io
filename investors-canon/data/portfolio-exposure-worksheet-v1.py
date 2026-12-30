"""Educational portfolio exposure review, not the official score or trade authority.
CSV: as_of_date,position_id,asset_type,issuer,sector,lender_flag,value_npr,
mark_date,mark_status. Asset_type is equity, fixed_income, cash or other.
For funds, supply disjoint attributed look-through rows (including cash) in
place of the parent; reconcile to fund value first. A positive row's issuer,
sector and lender_flag must be documented for equity. Pass whole portfolio
and applicable verified equity-sleeve benchmark with --total and --equity.
Mark_status 'verified' is a reviewer attestation; actual facts are not checked.
No order sizes, ceiling entitlement, trade or cash-flow adjustments calculated.
"""
import argparse,csv,json,sys
from collections import defaultdict
from datetime import date
from decimal import Decimal, InvalidOperation
D=Decimal

def num(v):
    try:n=D(str(v))
    except (InvalidOperation,TypeError,ValueError):raise ValueError("Missing/invalid value") from None
    if not n.is_finite() or n<0:raise ValueError("Invalid nonfinite or negative value")
    return n

def pct(v,b):
    return float(100*v/b) if b else None

def review(rows,total,equity):
    t,e=num(total),num(equity)
    if t<=0 or e>t:raise ValueError("Invalid whole/equity denominators")
    if not rows:raise ValueError("Empty ledger")
    issuers,sectors=defaultdict(lambda:D(0)),defaultdict(lambda:D(0));lenders=D(0);observed_total=D(0);observed_e=D(0);ids=set();dates=set()
    for r in rows:
        pid=r.get("position_id","").strip()
        if not pid or pid in ids:raise ValueError("Missing or duplicate position ID; avoid double counting")
        ids.add(pid)
        try:asof=date.fromisoformat(r["as_of_date"]);mark=date.fromisoformat(r["mark_date"])
        except (ValueError,TypeError,KeyError):raise ValueError("Invalid date") from None
        dates.add(asof)
        if r.get("mark_status")!="verified" or mark!=asof:raise ValueError("Missing, stale or unmatched marks")
        v=num(r.get("value_npr"));kind=r.get("asset_type")
        if kind not in {"equity","fixed_income","cash","other"}:raise ValueError("Unknown asset type")
        observed_total+=v
        if kind!="equity":continue
        issuer=r.get("issuer","").strip().upper();sector=r.get("sector","").strip().casefold()
        if not issuer or not sector or sector in {"unknown","unclassified"}:raise ValueError("Unresolved equity look-through")
        lender=r.get("lender_flag")
        if lender not in {"yes","no"}:raise ValueError("Unknown lender classification")
        observed_e+=v;issuers[issuer]+=v;sectors[sector]+=v
        if lender=="yes":lenders+=v
    if len(dates)!=1:raise ValueError("Mixed observation dates")
    if abs(observed_total-t)>D(".01") or abs(observed_e-e)>D(".01"):raise ValueError("Ledger fails whole/equity denominator reconciliation")
    def metrics(values):return {k:{"npr":str(v),"total_pct":pct(v,t),"equity_pct":pct(v,e)} for k,v in sorted(values.items())}
    return {"as_of":next(iter(dates)).isoformat(),"total_npr":str(t),"equity_npr":str(e),"equity_pct_of_total":pct(e,t),
            "issuer_exposures":metrics(issuers),"sector_exposures":metrics(sectors),"aggregate_lenders":metrics({"lenders":lenders}),
            "caution":"Coverage and grouping supplied by reviewer; no verified score, eligible entry size or trade authority. Apply all current official and personal constraints separately; unknown holdings or pending orders need review."}

def selftest():
    def row(i,k,issuer,sector,lender,v):return {"as_of_date":"2026-12-30","mark_date":"2026-12-30","mark_status":"verified","position_id":i,"asset_type":k,"issuer":issuer,"sector":sector,"lender_flag":lender,"value_npr":v}
    a=[row("d1","equity","EXAMPLEBANK","bank","yes","35000"),row("f1","equity","EXAMPLEBANK","bank","yes","5000"),row("d2","equity","EXAMPLEHYDRO","hydro","no","20000"),row("f2","cash","","","","40000")]
    r=review(a,100000,60000)
    assert r["equity_pct_of_total"]==60
    assert r["issuer_exposures"]["EXAMPLEBANK"]["npr"]=="40000"
    assert round(r["issuer_exposures"]["EXAMPLEBANK"]["equity_pct"],4)==66.6667
    assert r["aggregate_lenders"]["lenders"]["total_pct"]==40
    def check_change(k,v,i=0):
        rows=[dict(r) for r in a];rows[i][k]=v
        try:review(rows,100000,60000)
        except ValueError:return
        raise AssertionError(k)
    for k,v in [("position_id","f1"),("mark_status","stale"),("mark_date","2026-12-29"),("value_npr","Infinity"),("value_npr","34500"),("sector","unknown"),("issuer",""),("lender_flag","?"),("asset_type","unclassified")]:check_change(k,v)
    print("13 synthetic exposure worksheet checks passed")

if __name__=="__main__":
    if len(sys.argv)==2 and sys.argv[1]=="--selftest":selftest()
    else:
        p=argparse.ArgumentParser(description=__doc__);p.add_argument("csv");p.add_argument("--total",required=True);p.add_argument("--equity",required=True);a=p.parse_args()
        try:
            with open(a.csv,newline="") as f:print(json.dumps(review(list(csv.DictReader(f)),a.total,a.equity),indent=2))
        except ValueError as e:raise SystemExit(str(e))
