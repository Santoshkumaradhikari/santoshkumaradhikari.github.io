"""Educational performance ledger: exact subperiod TWR and a cautious dated IRR.
Not a broker connection, a trade recommendation, or a Canon Score calculation.
Input CSV fields: date, pre_flow_nav_npr, external_flow_npr, post_flow_nav_npr,
mark_status. Opening row must have zero external flow. Positive external flow =
contribution to the portfolio, negative = withdrawal. Values include the same
portfolio's securities, internal cash, receivables and liabilities net of costs.
Require one reconciled valuation per dated external flow plus final valuation.
Only use verified values; no synthetic fill for unknown or stale marks.
Usage: python portfolio-performance-ledger-v1.py file.csv | --selftest
"""
import csv, json, sys, math
from datetime import date
from decimal import Decimal, InvalidOperation

def number(value):
    try:
        n=Decimal(str(value))
    except (InvalidOperation, ValueError, TypeError):
        raise ValueError("Missing or nonnumeric monetary input") from None
    if not n.is_finite(): raise ValueError("Nonfinite monetary input")
    return n

def dated_irr(flows):
    """Return a single real XIRR only for one ordered cash-flow sign change.
    More complex cash flow can admit multiple roots: withhold a single answer.
    Bracket robustly on the log of (1+r) so negative rates are admissible.
    """
    merged={}
    for dt,amt in flows:merged[dt]=merged.get(dt,Decimal(0))+amt
    nz=[(dt,float(v)) for dt,v in sorted(merged.items()) if v]
    if len(nz)<2: return {"status":"not estimable: insufficient nonzero dates"}
    if any(not math.isfinite(v) for _,v in nz):return {"status":"not estimable: nonfinite amount"}
    changes=sum((a<0)!=(b<0) for (_,a),(_,b) in zip(nz,nz[1:]))
    if changes!=1:return {"status":"not estimable as one unique rate: cash-flow signs require review"}
    times=[(dt-nz[0][0]).days/365 for dt,_ in nz]
    scale=max(abs(v) for _,v in nz)
    def value(y):
        # Scale exponents by maximum to avoid overflow/underflow without changing signs.
        ex=[-y*t for t in times];m=max(ex)
        return math.fsum(v/scale*math.exp(e-m) for (_,v),e in zip(nz,ex))
    lo,hi=-20.,20.
    a,b=value(lo),value(hi)
    if a*b>0:return {"status":"not estimable in numerical bracket"}
    for _ in range(160):
        mid=(lo+hi)/2;c=value(mid)
        if c==0:lo=hi=mid;break
        if (c>0)==(a>0):lo=mid;a=c
        else:hi=mid
    y=(lo+hi)/2;annual=math.expm1(y)
    duration=(nz[-1][0]-nz[0][0]).days
    return {"status":"single sign-change estimate","annualised_xirr_pct":annual*100,
            "period_equivalent_pct":math.expm1(y*duration/365)*100,"day_count":duration}

def compute(rows):
    if len(rows)<2:raise ValueError("Opening and ending valuations required")
    prev=None;opening=None;start=None;peak=Decimal(1);unit_nav=Decimal(1)
    growth=Decimal(1);max_drawdown=Decimal(0);cash_in=Decimal(0);cash_out=Decimal(0);investor_flows=[]
    for row in rows:
        try:d=date.fromisoformat(row["date"])
        except (ValueError,KeyError,TypeError):raise ValueError("Invalid ISO date") from None
        if prev and d<=prev[0]:raise ValueError("Duplicate or unsorted date; reconcile same-day flows")
        # 'verified' is user's attestation of reconciled valuation evidence, not verification by script.
        if row.get("mark_status")!="verified":raise ValueError("Stale, estimated or missing valuation: do not calculate exact TWR")
        before=number(row.get("pre_flow_nav_npr"));flow=number(row.get("external_flow_npr"));after=number(row.get("post_flow_nav_npr"))
        if min(before,after)<=0:raise ValueError("Nonpositive NAV: complete loss/withdrawal needs separate treatment")
        if abs(after-before-flow)>Decimal("0.01"):raise ValueError("Unreconciled before/after flow NAV")
        if prev is None:
            if flow!=0:raise ValueError("Opening valuation must have zero flow")
            opening=before;start=d;investor_flows.append((d,-opening))
        else:
            factor=before/prev[1]
            growth*=factor;unit_nav*=factor;peak=max(peak,unit_nav)
            max_drawdown=max(max_drawdown,1-unit_nav/peak)
            if flow>0:cash_in+=flow
            if flow<0:cash_out-=flow
            investor_flows.append((d,-flow))
        prev=(d,after)
    investor_flows.append((prev[0],prev[1]))
    return {"sample_start":start.isoformat(),"sample_end":prev[0].isoformat(),"opening_nav_npr":str(opening),
            "ending_nav_npr":str(prev[1]),"external_contributions_npr":str(cash_in),"external_withdrawals_npr":str(cash_out),
            "nominal_gain_npr":str(prev[1]+cash_out-opening-cash_in),"period_twr_pct":float((growth-1)*100),
            "observed_flow_adjusted_drawdown_pct":float(max_drawdown*100),
            "xirr":dated_irr(investor_flows),"caution":"Exact TWR only if dates include all external flows and valuations are genuinely complete. Observed drawdown is not a continuous maximum or forecast."}

def selftest():
    base=[
        {"date":"2025-01-01","pre_flow_nav_npr":"100000","external_flow_npr":"0","post_flow_nav_npr":"100000","mark_status":"verified"},
        {"date":"2025-04-01","pre_flow_nav_npr":"110000","external_flow_npr":"20000","post_flow_nav_npr":"130000","mark_status":"verified"},
        {"date":"2025-07-01","pre_flow_nav_npr":"117000","external_flow_npr":"-10000","post_flow_nav_npr":"107000","mark_status":"verified"},
        {"date":"2026-01-01","pre_flow_nav_npr":"128400","external_flow_npr":"0","post_flow_nav_npr":"128400","mark_status":"verified"}]
    r=compute(base)
    assert abs(r["period_twr_pct"]-18.8)<1e-9
    assert abs(r["observed_flow_adjusted_drawdown_pct"]-10)<1e-9
    assert r["nominal_gain_npr"]=="18400"
    assert abs(r["xirr"]["annualised_xirr_pct"]-16.7379818528)<1e-8
    def check_change(k,v,i=1):
        rows=[dict(x) for x in base];rows[i][k]=v
        try:compute(rows)
        except ValueError:return
        raise AssertionError(k)
    for k,v in [("date","2025-01-01"),("mark_status","stale"),("mark_status","unknown"),("external_flow_npr","NaN"),("pre_flow_nav_npr","0"),("post_flow_nav_npr","130100")]:check_change(k,v)
    assert abs(dated_irr([(date(2025,1,1),Decimal(-100)),(date(2026,1,1),Decimal(110))])["annualised_xirr_pct"]-10)<1e-9
    assert abs(dated_irr([(date(2025,1,1),Decimal(-100)),(date(2026,1,1),Decimal(80))])["annualised_xirr_pct"]+20)<1e-9
    assert dated_irr([(date(2025,1,1),Decimal(-100)),(date(2025,4,1),Decimal(50)),(date(2025,7,1),Decimal(-20)),(date(2026,1,1),Decimal(100))])["status"].startswith("not estimable")
    print("13 synthetic portfolio ledger checks passed")

if __name__=="__main__":
    if len(sys.argv)==2 and sys.argv[1]=="--selftest":selftest()
    elif len(sys.argv)==2:
        try:
            with open(sys.argv[1],newline="") as f:print(json.dumps(compute(list(csv.DictReader(f))),indent=2))
        except ValueError as e:raise SystemExit(str(e))
    else:raise SystemExit(__doc__)
