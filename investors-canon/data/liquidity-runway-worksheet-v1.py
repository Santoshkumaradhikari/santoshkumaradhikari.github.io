#!/usr/bin/env python3
"""Educational deterministic liquidation stress worksheet; NO exchange connection,
trade execution, recommendation, prediction or actual fills. User-supplied fictional
future scenario rows; do not use observed future data in a historical signal.
Date of hypothetical available cash is separate from session/T+2 clearing.
"""
import argparse,csv,json,sys
from datetime import date
from decimal import Decimal as D,ROUND_FLOOR,InvalidOperation
def dec(v):
    try:x=D(str(v))
    except (InvalidOperation,TypeError,ValueError):raise ValueError("Invalid number") from None
    if not x.is_finite() or x<0:raise ValueError("Negative or nonfinite number")
    return x
def integer(v):
    x=dec(v)
    if x!=x.to_integral_value():raise ValueError("Fractional quantity")
    return int(x)
def day(v):
    try:return date.fromisoformat(v)
    except (ValueError,TypeError):raise ValueError("Invalid date") from None
def scenario(rows, holding, cap, limit, deadline, rate, flat):
    h=integer(holding);l=dec(limit);fee=dec(rate);ff=dec(flat);p=dec(cap);end=day(deadline)
    if h<1 or l<=0 or not 0<p<=D(".10") or fee>=1:raise ValueError("Invalid scenario inputs")
    prev=None;remaining=h;fills=[];gross=D(0);net=D(0);cash_by=D(0)
    for r in rows:
        dt=day(r["session"]);avail=day(r["assumed_cash_available_on"])
        if prev and dt<=prev:raise ValueError("Duplicate/nonascending session dates")
        if avail<=dt:raise ValueError("Available-cash date must follow session; verify clearing/broker calendar")
        prev=dt;vol=integer(r["assumed_volume_shares"]);depth=integer(r["assumed_eligible_bid_depth_shares"])
        bid=dec(r["assumed_bid_price_npr"])
        if depth and bid<=0:raise ValueError("Positive depth requires price")
        # Conservative single-price, eligible opposing depth supplied by user;
        # no fill when bid below hypothetical sell limit/volume or depth zero.
        take=min(remaining,depth,int((D(vol)*p).to_integral_value(rounding=ROUND_FLOOR))) if bid>=l else 0
        if not take:continue
        v=bid*take;fee_n=v*fee+ff
        if fee_n>v:raise ValueError("Costs exceed gross hypothetical proceeds")
        n=v-fee_n;gross+=v;net+=n;remaining-=take
        if avail<=end:cash_by+=n
        fills.append({"session":dt.isoformat(),"quantity":take,"price":str(bid),"net_before_other_tax_npr":str(n),"assumed_cash_available_on":avail.isoformat()})
    return {"participation":str(p),"holding":h,"scenario_filled":h-remaining,"unsold":remaining,"scenario_gross_npr":str(gross),"scenario_net_before_other_tax_npr":str(net),"scenario_net_by_deadline_before_other_tax_npr":str(cash_by),"last_scenario_trade":fills[-1]["session"] if fills else None,"fills":fills,"warning":"These are assumed eligible depth, prices, costs and available-cash dates, not observed execution. Taxes not separately modeled; check legal terms, exact fee schedule, price bands, lot, queue, T+2 clearing and actual broker/bank cash date. No guarantee of sale or usable cash."}
def selftest():
    r=[dict(session="2027-01-03",assumed_cash_available_on="2027-01-06",assumed_volume_shares="8000",assumed_eligible_bid_depth_shares="300",assumed_bid_price_npr="90"),dict(session="2027-01-04",assumed_cash_available_on="2027-01-07",assumed_volume_shares="6000",assumed_eligible_bid_depth_shares="1000",assumed_bid_price_npr="100"),dict(session="2027-01-05",assumed_cash_available_on="2027-01-10",assumed_volume_shares="4000",assumed_eligible_bid_depth_shares="0",assumed_bid_price_npr="0")]
    def run(rows=r,holding=1000,p=".10",limit="95",end="2027-01-07",rate=".01",flat="10"):return scenario(rows,holding,p,limit,end,rate,flat)
    q=run();assert q["scenario_filled"]==600 and q["unsold"]==400 and D(q["scenario_net_by_deadline_before_other_tax_npr"])==D("59390")
    assert run(p=".05")["scenario_filled"]==300 and run(p=".01")["scenario_filled"]==60
    assert run(end="2027-01-06")["scenario_net_by_deadline_before_other_tax_npr"]=="0"
    assert run(limit="101")["scenario_filled"]==0
    assert run(holding=3)["scenario_filled"]==3
    for bad in ({"p":"0"},{"p":".11"},{"holding":"1.5"},{"limit":"0"},{"rate":"NaN"},{"flat":"999999"},{"rows":[r[0],r[0]]},{"rows":[dict(r[0],assumed_cash_available_on="2027-01-03")]},{"rows":[dict(r[0],assumed_volume_shares="-1")]},{"rows":[dict(r[0],assumed_bid_price_npr="0")]}):
        try:run(**bad)
        except ValueError:continue
        raise AssertionError(bad)
    print("16 synthetic liquidation scenario checks passed")
def main():
    if sys.argv[1:]==["--selftest"]:selftest();return
    a=argparse.ArgumentParser(description=__doc__);a.add_argument("csv");a.add_argument("--holding",required=True);a.add_argument("--limit",required=True);a.add_argument("--deadline",required=True);a.add_argument("--fee-rate",required=True);a.add_argument("--flat-per-fill",required=True)
    v=a.parse_args()
    try:
        with open(v.csv,newline="",encoding="utf-8-sig") as f:rows=list(csv.DictReader(f))
        if not rows:raise ValueError("Missing scenario rows")
        print(json.dumps([scenario(rows,v.holding,p,v.limit,v.deadline,v.fee_rate,v.flat_per_fill) for p in (".01",".05",".10")],indent=2))
    except (ValueError,KeyError) as e:raise SystemExit(str(e))
if __name__=="__main__":main()
