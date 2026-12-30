"""Dated research-integrity companion, 30 December 2026.

Metadata-only coverage check for an independently established 12- or 36-month
path. Does not read or accept prices, wealth, sale outcomes or prospective
scores. Does not compute events, change the frozen reference, define a horizon,
or certify the external exchange calendar. Missing/unverified stays unknown.
Use on synthetic dates or approved non-outcome metadata only.
"""
from datetime import date
import json
import sys

FIELDS = {"horizon_months","entry_date","end_date","expected_sessions",
          "observed_sessions","calendar_source","calendar_verified",
          "horizon_definition_verified","corporate_action_method",
          "cost_method","metadata_verified"}

def day(x):
    if not isinstance(x,str): return None
    try:
        d=date.fromisoformat(x)
        return d if d.isoformat()==x else None
    except ValueError: return None

def missing(issues):
    return {"status":"unknown; coverage not established","issues":issues}

def check_metadata(record):
    if not isinstance(record,dict): return missing(["Metadata must be an object"])
    if set(record)-FIELDS:
        return missing(["Unsupported fields; only date and methodology metadata accepted"])
    issues=[]
    if type(record.get("horizon_months")) is not int or record["horizon_months"] not in (12,36):
        issues.append("Expected registered horizon of 12 or 36 months")
    entry,end=day(record.get("entry_date")),day(record.get("end_date"))
    if entry is None or end is None or end<=entry: issues.append("Missing or invalid entry/end dates")
    # Reference protocol says first available session at/after anniversary.
    anniversary=None
    if entry is not None and type(record.get("horizon_months")) is int and record["horizon_months"] in (12,36):
        try: anniversary=entry.replace(year=entry.year+record["horizon_months"]//12)
        except ValueError: issues.append("Leap-day anniversary convention requires prior registered evidence")
        if anniversary is not None and end is not None and end<anniversary:
            issues.append("End precedes the registered anniversary")
    for k in ("calendar_verified","horizon_definition_verified","metadata_verified"):
        if record.get(k) is not True: issues.append(k+" not independently established")
    for k in ("calendar_source","corporate_action_method","cost_method"):
        if not isinstance(record.get(k),str) or not record[k].strip(): issues.append(k+" missing")
    lists={}
    for k in ("expected_sessions","observed_sessions"):
        a=record.get(k)
        if not isinstance(a,list) or not a:
            issues.append(k+" missing or empty"); continue
        d=[day(x) for x in a]
        if any(x is None for x in d):
            issues.append(k+" contains invalid dates"); continue
        if sorted(set(d))!=d:
            issues.append(k+" is not strictly ordered and unique"); continue
        if entry is not None and end is not None and (d[0]!=entry or d[-1]!=end):
            issues.append(k+" does not cover both registered endpoints")
        lists[k]=d
    if anniversary is not None and len(lists.get("expected_sessions",[]))>=2:
        if lists["expected_sessions"][-2]>=anniversary:
            issues.append("Expected end is not the first supplied session on/after anniversary")
    if len(lists)==2 and lists["expected_sessions"]!=lists["observed_sessions"]:
        issues.append("Observed metadata does not match every expected trading session")
    if len(lists.get("expected_sessions",[]))<3:
        issues.append("No credible multi-session calendar; a two-point path is not coverage")
    if issues: return missing(issues)
    return {"status":"metadata matches supplied calendar; independent source review still required",
            "issues":[],"session_count":len(lists["expected_sessions"])}

def selftest():
    from copy import deepcopy
    # Dates are invented schedule metadata, not an actual exchange calendar.
    dates=["2001-01-01","2001-01-02","2001-12-31","2002-01-01"]
    x={"horizon_months":12,"entry_date":dates[0],"end_date":dates[-1],
       "expected_sessions":dates,"observed_sessions":dates,
       "calendar_source":"synthetic fixture","calendar_verified":True,
       "horizon_definition_verified":True,"metadata_verified":True,
       "corporate_action_method":"synthetic method","cost_method":"synthetic method"}
    assert not check_metadata(x)["issues"]
    for k,v in [
        ("observed_sessions",[dates[0],dates[-1]]),
        ("observed_sessions",dates[:3]),
        ("observed_sessions",dates[:2]+[dates[1]]+dates[2:]),
        ("observed_sessions",list(reversed(dates))),
        ("observed_sessions",[dates[0],"2001-02-30"]+dates[2:]),
        ("expected_sessions",[]),("calendar_verified",False),
        ("horizon_definition_verified",False),("metadata_verified",False),
        ("horizon_months",1),("horizon_months",True),("cost_method",""),
        ("corporate_action_method",""),("calendar_source",""),("end_date","2001-01-01"),
        ("entry_date",None),("price",[]),("outcome",[]) ]:
        q=deepcopy(x);q[k]=v
        assert check_metadata(q)["status"].startswith("unknown"),k
    q=dict(x,end_date="2001-01-03",expected_sessions=["2001-01-01","2001-01-02","2001-01-03"],observed_sessions=["2001-01-01","2001-01-02","2001-01-03"])
    assert check_metadata(q)["status"].startswith("unknown")
    q=dict(x,end_date="2002-01-02",expected_sessions=dates+["2002-01-02"],observed_sessions=dates+["2002-01-02"])
    assert check_metadata(q)["status"].startswith("unknown")
    assert check_metadata(None)["issues"]
    print("22 synthetic metadata checks passed; no wealth, returns, outcomes or scores read")

if __name__=="__main__":
    if sys.argv[1:]==["--selftest"]: selftest()
    elif len(sys.argv)==2:
        with open(sys.argv[1],encoding="utf-8") as f: print(json.dumps(check_metadata(json.load(f)),indent=2))
    else: raise SystemExit("Supply --selftest or a metadata-only JSON file")
