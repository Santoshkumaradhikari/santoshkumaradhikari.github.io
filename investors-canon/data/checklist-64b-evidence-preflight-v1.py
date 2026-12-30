"""Separate academic evidence preflight for 64B v0.4 (30 Dec 2026).

This checks input coherence only. Does not score, calculate trades, alter the
frozen reference or consume prospective records. Caller must independently
verify source provenance and timing; self-attestation does not authenticate it.
Usage: python3 checklist-64b-evidence-preflight-v1.py input.json
"""
import json, sys
from decimal import Decimal, InvalidOperation

LENDERS = {"class_a","class_b","class_c","class_d"}

def number(x):
    if x is None or isinstance(x,bool): return None
    try:
        n=Decimal(str(x))
        return n if n.is_finite() else None
    except (InvalidOperation, ValueError, TypeError): return None

def preflight(x):
    if not isinstance(x,dict):
        return {"status":"Wait for evidence review","issues":["Input record not an object"]}
    issues=[]
    def add(s): issues.append(s)
    if x.get("cutoff_evidence_verified") is not True:
        add("Cutoff evidence not verified")
    if x.get("scope") not in LENDERS | {"nonfinancial","outside"}:
        add("Scope unresolved")
    if x.get("scope") == "outside":
        return {"status":"Outside scope","issues":issues}
    if x.get("price_evidence_verified") is not True:
        add("Price-series evidence not verified")
    price,eps=number(x.get("price")),number(x.get("ttm_eps"))
    if price is None or price <= 0 or eps is None:
        add("Missing/invalid price or comparable EPS")
    peers=x.get("verified_peer_pes")
    if eps is not None and eps > 0:
        if not isinstance(peers,list) or len(peers)<5 or any(number(a) is None or number(a)<=0 for a in peers):
            add("Comparable peer evidence missing/invalid")
    if x.get("scope") in LENDERS:
        regime=x.get("capital_regime")
        layers={"CAF2015":("cet1","tier1","total"),"CAF2007":("core","total"),"CLASS_D":("core","total")}.get(regime)
        if x.get("capital_requirements_verified") is not True or layers is None:
            add("Capital framework or requirements not verified")
        route={"class_a":{"CAF2015"},"class_b":{"CAF2015","CAF2007"},"class_c":{"CAF2007"},"class_d":{"CLASS_D"}}
        if regime not in route[x["scope"]]:
            add("Capital framework does not match class")
        if layers:
            for k in ("capital_actual_pct","capital_minima_pct"):
                v=x.get(k)
                if not isinstance(v,dict):
                    add(k+" not complete"); continue
                nums=[number(v.get(key)) for key in layers]
                if any(n is None or n<0 or (k=="capital_minima_pct" and n==0) for n in nums):
                    add(k+" has missing/invalid layers")
                elif any(a>b for a,b in zip(nums,nums[1:])):
                    add(k+" inconsistent nested capital layers")
        gross=number(x.get("gross_npl_pct"))
        cohort=number(x.get("class_npl_pct"))
        if gross is None or not 0<=gross<=100 or cohort is None or not 0<=cohort<=100:
            add("Gross NPL or class comparator missing/invalid")
        for key in ("npl_now","npl_prior"):
            v=x.get(key)
            if not isinstance(v,dict):
                add(key+" missing"); continue
            loan,npl,wo=(number(v.get(k)) for k in ("loans","npl","writeoffs"))
            if any(a is None for a in (loan,npl,wo)) or loan<=0 or not 0<=npl<=loan or wo<0:
                add(key+" invalid denominator or balances"); continue
            # Tolerance is a diagnostic rounding allowance, not an adopted score rule.
            if key=="npl_now" and gross is not None and abs(100*npl/loan-gross)>Decimal("0.05"):
                add("Reported gross NPL inconsistent with current gross balances (>0.05pp)")
    return {"status":"Wait for evidence review" if issues else "Coherence checks passed; human evidence verification still required","issues":issues}

def selftest():
    from copy import deepcopy
    base={"scope":"class_a","cutoff_evidence_verified":True,"price_evidence_verified":True,"price":"100","ttm_eps":"10","verified_peer_pes":[8,9,10,11,12],"capital_requirements_verified":True,"capital_regime":"CAF2015","capital_actual_pct":{"cet1":"8","tier1":"9","total":"12"},"capital_minima_pct":{"cet1":"7","tier1":"8.5","total":"11"},"gross_npl_pct":5,"class_npl_pct":6,"npl_now":{"npl":10,"loans":200,"writeoffs":1},"npl_prior":{"npl":11,"loans":200,"writeoffs":1}}
    assert not preflight(base)["issues"]
    cases=[("capital_actual_pct",{"cet1":30,"tier1":20,"total":11.5}),("capital_minima_pct",{"cet1":7,"tier1":8.5,"total":1}),("gross_npl_pct",1),("npl_now",{"npl":30,"loans":200,"writeoffs":0}),("npl_prior",None),("price",None),("ttm_eps",False),("verified_peer_pes",[1,2]),("cutoff_evidence_verified",False),("capital_regime","CLASS_D"),("scope","unknown"),("price_evidence_verified",False)]
    for k,v in cases:
        x=deepcopy(base);x[k]=v
        assert preflight(x)["status"]=="Wait for evidence review", k
    assert preflight(None)["issues"]
    print("14 synthetic preflight assertions passed; original 64B reference untouched")

if __name__=="__main__":
    if len(sys.argv)==2 and sys.argv[1]=="--selftest":selftest()
    elif len(sys.argv)==2:
        with open(sys.argv[1]) as f: print(json.dumps(preflight(json.load(f)),indent=2))
    else:raise SystemExit("Supply one input JSON file or --selftest")
