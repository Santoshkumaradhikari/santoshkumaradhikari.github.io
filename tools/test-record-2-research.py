#!/usr/bin/env python3
"""Adversarial conformance tests of reporting-only Record 2 research on invented observations."""
import copy, importlib.util, pathlib, sys
DATA=pathlib.Path(__file__).resolve().parent.parent/'investors-canon/data'
sys.path.insert(0,str(DATA))
import record_2_lab as L
import record_2_candidate as C
import record_2_freeze as F

def stops(fn, substring):
    try: fn()
    except (ValueError,SystemExit) as err: assert substring in str(err),str(err)
    else: raise AssertionError("expected failure: "+substring)

f={"scores":{},"inputs":{}}
out=[]
for k in range(19):
    bank=f"B{k:02}"
    dims={"fin":10+k%11,"gov":12,"liq":5+k%6,"val":6+k%10,"dur":10,"gro":8,"div":6}
    raw=sum(dims.values());sa=dims["liq"]+dims["val"]
    f["scores"][bank]=dict(raw=raw,total=raw,bq=raw-sa,sa=sa,dims=dims,excluded=False,capReasons=[],parts=[dict(max=100,pts=raw,status="verified")])
    f["inputs"][bank]=dict(roes=[8,9,10+k],roe_latest=10+k,price=300,eps_ttm=30+k,bvps=200+k,pb_now=1.5,car=12+k/10,gross_npl=10-k/2,div_payout=[80]*5,eps_series=[40]*5)
    out.append(dict(bank=bank,return_pct=k,no_adverse_event=k%2,worst_fall_pct=-k))
rows=L.build(f)
assert all(r["dividend_yield"]=="" for r in rows)
f["inputs"]["B00"]["cash_dps_fy8283"]=12
f["inputs"]["B01"]["cash_dps_fy8283"]=0
assert L.build(f)[0]["dividend_yield"]==4.0 and L.build(f)[1]["dividend_yield"]==0
f["inputs"]["B02"]["roes"]=[None,"",30]
assert L.build(f)[2]["roe"]==""
assert C.build(f)[2]["quality_value"]!="" # use separate latest ROE despite incomplete three-year series
f["inputs"]["B03"]["price"]=0
assert C.build(f)[3]["value"]=="" and L.build(f)[3]["earnings_yield"]==""
assert abs(L.holm_three([.01,None,.04])[0]-.03)<1e-12
assert abs(L.holm_three([.01,None,.04])[2]-.08)<1e-12
assert L.link([1,2,3],[3,2,1])==-1
assert L.link([1,1,1],[1,2,3]) is None
stops(lambda:L.num("nan"),"Non-finite")
stops(lambda:L.num("inf"),"Non-finite")
assert F.reporting_cash_dps({"cash_dps_fy8283":{"value":12,"status":"verified","source":"issuer","published_date":"2027-01-14"}},"2027-01-14") is None
assert F.reporting_cash_dps({"cash_dps_fy8283":{"value":12,"status":"verified","source":"issuer","published_date":"2027-01-14","published_at":"2027-01-14T15:00:01+05:45"}},"2027-01-14") is None
assert F.reporting_cash_dps({"cash_dps_fy8283":{"value":12,"status":"verified","source":"issuer","published_date":"2027-01-14","published_at":"2027-01-14T14:59:59+05:45"}},"2027-01-14")==12
assert F.reporting_cash_dps({"cash_dps_fy8283":{"value":0,"status":"verified","source":"issuer","published_date":"2027-01-14","published_at":"2027-01-14T15:00:00+05:45"}},"2027-01-14")==0
assert F.reporting_cash_dps({"cash_dps_fy8283":{"value":12,"status":"verified","source":"issuer","published_date":"2027-01-15"}},"2027-01-14") is None
assert F.reporting_cash_dps({"cash_dps_fy8283":{"value":12,"status":"estimated","source":"news","published_date":"2027-01-14"}},"2027-01-14") is None
rows=L.build(f)
for fn in (lambda x:L.results(f,rows,x,100),lambda x:C.answer(f,x)):
    stops(lambda:fn(out+[out[0]]),"duplicate bank")
    stops(lambda:fn(out+[dict(out[0],bank="OTHER")]),"unexpected bank")
    stops(lambda:fn(out[:-1]),"missing bank")
    invalid=copy.deepcopy(out);invalid[0]["no_adverse_event"]=2
    stops(lambda:fn(invalid),"must be 0, 1 or blank")
tampered=copy.deepcopy(rows);tampered[0]["canon"]+=1
stops(lambda:L.results(f,tampered,out,100),"differs from frozen inputs")
same=[dict(o,return_pct=5) for o in out]
assert "not estimable" in L.results(f,rows,same,100) # constant outcomes do not crash
partial=copy.deepcopy(out);partial[0]["return_pct"]=""
assert "unavailable: 18/19 returns" in L.results(f,rows,partial,100)
stops(lambda:C.answer(f,partial),"every bank needs a return")
gap,p,txt=C.answer(f,out);assert "conditional reference" in txt and 0<=p<=1
print("Research audit: missing cash/ROE, positive denominator, source cutoff, fixed three-test correction, bank identity, model tampering, constant outcomes and incomplete benchmark checks passed (synthetic only).")
