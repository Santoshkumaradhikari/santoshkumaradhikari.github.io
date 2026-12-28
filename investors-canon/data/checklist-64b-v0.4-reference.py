"""Chapter 64B v0.4, deterministic reference for VERIFIED inputs only.
No live data, broker integration, recommendation, or independent validation.
All monetary values share a documented same-unit basis; ratios ending _pct are
percentage points (e.g. 5.71). Use decimal strings for exact printed inputs.
Missing is None; never set unknown observations to 0/False. The reviewer must
verify point-in-time evidence, source dates, peer universe, class routing,
independent governance assessments, and exclusions outside this module.
"""
from decimal import Decimal, InvalidOperation
from statistics import median

VERSION = "0.4"
PASS, FAIL, WAIT, NA = "Pass", "Fail", "Not verified", "N/A"
A, B, C, D, NF = "class_a", "class_b", "class_c", "class_d", "nonfinancial"
LENDERS = {A, B, C, D}
SCOPE = LENDERS | {NF}


def num(x):
    if x is None or isinstance(x, bool):
        return None
    try:
        n = Decimal(str(x))
        return n if n.is_finite() else None
    except (InvalidOperation, ValueError, TypeError):
        return None


def combine(*states):
    """A verified failure remains visible even if another subcheck is unknown."""
    if FAIL in states:
        return FAIL
    if WAIT in states:
        return WAIT
    return PASS if PASS in states else NA


def comparison(x, y, test, valid=lambda v: v >= 0):
    x, y = num(x), num(y)
    if x is None or y is None or not valid(x) or not valid(y):
        return WAIT
    return PASS if test(x, y) else FAIL


def positive_ratio(n, d):
    n, d = num(n), num(d)
    if n is None or d is None or n < 0 or d <= 0:
        return None
    return n / d


def adjusted_npl_pct(npl, loans, writeoffs):
    npl, loans, writeoffs = map(num, (npl, loans, writeoffs))
    if any(x is None for x in (npl, loans, writeoffs)):
        return None
    if loans <= 0 or not 0 <= npl <= loans or writeoffs < 0:
        return None
    return (npl + writeoffs) / (loans + writeoffs) * 100


def graham_number(eps, bvps):
    eps, bvps = num(eps), num(bvps)
    return (Decimal("22.5") * eps * bvps).sqrt() if eps is not None and bvps is not None and eps > 0 and bvps > 0 else None


def justified_pb(roe_pct, ke_pct, g_pct):
    roe, ke, g = map(num, (roe_pct, ke_pct, g_pct))
    if any(x is None for x in (roe, ke, g)) or roe <= 0 or not 0 <= g <= roe or ke <= g:
        return None
    return (roe - g) / (ke - g)


def price_check(x, scope):
    price, eps = num(x.get("price")), num(x.get("ttm_eps"))
    peers = x.get("verified_peer_pes")
    med = None
    # Only valid positive, comparable P/Es of frozen peer universe may be supplied.
    if isinstance(peers, list) and len(peers) >= 5:
        v = [num(p) for p in peers]
        if all(p is not None and p > 0 for p in v):
            med = median(v)
    if eps is not None and eps <= 0:
        pe_state = FAIL
    elif price is None or price <= 0 or eps is None or med is None:
        pe_state = WAIT
    else:
        pe_state = PASS if price / eps < med else FAIL
    if x.get("price_evidence_verified") is not True:
        pe_state = WAIT
    if scope not in (A, B):
        return pe_state
    bv = num(x.get("bvps"))
    j = justified_pb(x.get("roe_pct"), x.get("ke_pct"), x.get("g_pct"))
    if bv is not None and bv <= 0:
        pb_state = FAIL
    elif bv is None or price is None or price <= 0 or j is None:
        pb_state = WAIT
    else:
        pb_state = PASS if price / bv <= j else FAIL
    # An incomplete price input is not a completed screen.
    return WAIT if WAIT in (pe_state, pb_state) else combine(pe_state, pb_state)


def loan_check(x):
    gross = comparison(x.get("gross_npl_pct"), x.get("class_npl_pct"),
                       lambda a,b: a < b, lambda a: 0 <= a <= 100)
    def proxy(period):
        part = x.get(period)
        return adjusted_npl_pct(part.get("npl"), part.get("loans"), part.get("writeoffs")) if isinstance(part, dict) else None
    trend = comparison(proxy("npl_now"), proxy("npl_prior"), lambda a,b: a <= b)
    return combine(gross, trend)


def strength_check(x, scope):
    if scope in LENDERS:
        # Caller must verify complete applicable minimums and buffers, not merely
        # paste a historical baseline; requirements are not inferred from ratios.
        if x.get("capital_requirements_verified") is not True:
            return WAIT
        req, actual = x.get("capital_minima_pct"), x.get("capital_actual_pct")
        if not isinstance(req, dict):
            return WAIT
        actual = actual if isinstance(actual, dict) else {}
        regime = x.get("capital_regime")
        required = {"total", "tier1", "cet1"} if regime == "CAF2015" else {"total", "core"} if regime in ("CAF2007","CLASS_D") else set()
        coherent = (scope == A and regime == "CAF2015" or scope == B and regime in ("CAF2015","CAF2007") or scope == C and regime == "CAF2007" or scope == D and regime == "CLASS_D")
        if not coherent:
            return WAIT
        states = []
        for layer in required | set(req):
            value, minimum = num(actual.get(layer)), num(req.get(layer))
            states.append(WAIT if value is None or minimum is None or minimum <= 0 else
                          PASS if value >= minimum + (Decimal("0.5") if layer == "total" else 0) else FAIL)
        return combine(*states)
    ebit, interest = num(x.get("ebit")), num(x.get("gross_interest"))
    if ebit is None or interest is None or interest < 0:
        return WAIT
    if interest == 0:
        if x.get("no_interest_bearing_obligations_verified") is not True:
            return WAIT
        return PASS if ebit >= 0 else FAIL
    return PASS if ebit >= 3 * interest else FAIL


def governance_check(x):
    opinion = x.get("audit_opinion")
    gc = x.get("material_going_concern_uncertainty")
    audit = (FAIL if opinion in ("qualified","adverse","disclaimer") or gc is True
             else PASS if opinion in ("unmodified","unmodified_eom") and gc is False else WAIT)
    r1, r2 = x.get("rpt_reviewer_1"), x.get("rpt_reviewer_2")
    rpt = (FAIL if x.get("rpt_verified_adverse_finding") is True or r1 == r2 == FAIL
           else PASS if r1 == r2 == PASS and x.get("rpt_verified_adverse_finding") is False else WAIT)
    ids = [x.get(k) for k in ("reviewer_1_id","reviewer_2_id")]
    if x.get("rpt_verified_adverse_finding") is not True and (
            not all(isinstance(i,str) and i.strip() for i in ids)
            or ids[0].strip().casefold()==ids[1].strip().casefold()
            or x.get("independent_reviews_verified") is not True):
        rpt = WAIT
    if x.get("promoter_scope") == "verified_no_structure":
        pledge = NA
    elif x.get("promoter_scope") == "applicable":
        if (ratio := positive_ratio(x.get("pledged_promoter_shares"),x.get("total_promoter_shares"))) is not None and ratio <= 1:
            pledge = PASS if ratio < Decimal("0.25") else FAIL
        else:
            pledge = WAIT
    else:
        pledge = WAIT
    return combine(audit, rpt, pledge)


def cash_check(x):
    def total(key):
        v=x.get(key)
        if not isinstance(v,list) or len(v)!=3:
            return None
        v=list(map(num,v))
        return None if any(n is None for n in v) else sum(v,Decimal(0))
    p,c=total("annual_net_profit"),total("annual_cfo")
    if p is not None and p<=0:
        return FAIL
    if p is None or c is None:
        return WAIT
    return PASS if c>=Decimal("0.5")*p else FAIL


def classify(x):
    scope=x.get("scope")
    if scope=="outside":
        return {"issuer_result":"Outside scope","checks":{}}
    if scope not in SCOPE:
        return {"issuer_result":"Wait","checks":{"scope":WAIT}}
    excluded = [x.get("nrb_problematic"), x.get("final_management_or_controller_fraud")]
    veto = FAIL if any(v is True for v in excluded) else PASS if all(v is False for v in excluded) else WAIT
    checks={"exclusion":veto,"1_price":price_check(x,scope),
            "2_bad_loans":loan_check(x) if scope in LENDERS else NA,
            "3_strength":strength_check(x,scope),"4_governance":governance_check(x),
            "5_cash":cash_check(x) if scope==NF else NA}
    safety=combine(*(v for k,v in checks.items() if k!="1_price"))
    if x.get("cutoff_evidence_verified") is not True:
        checks["evidence"]=WAIT
    result=("Reject" if safety==FAIL else "Wait" if WAIT in checks.values()
            else "Not short-listed" if checks["1_price"]==FAIL else "Study further")
    return {"issuer_result":result,"checks":checks}


def applicable_turnover(median6, adv20):
    """A normal day: the lower of the six-month median day and the last 20
    sessions' mean. Version 0.2 used the six-month mean unless it exceeded twice
    the median, so a tiny change in the mean could halve the limit."""
    b,c=map(num,(median6,adv20))
    if any(v is None or v<0 for v in (b,c)):
        return None
    return min(b,c)


def additional_exposure(issuer_result, x):
    """An exposure ceiling, not a trade. Require all independent gates verified.
    cash_net_fees reserves costs; remaining_canon_allowance incorporates
    Chapters 60/66 (and any other binding limits).
    """
    def blocked(reason): return {"execution":reason,"additional_npr":Decimal(0)}
    if issuer_result!="Study further":
        return blocked("Issuer not eligible")
    L=applicable_turnover(x.get("median6_npr"),x.get("adv20_npr"))
    if x.get("turnover_data_complete") is not True or x.get("currently_tradeable") is not True or L is None or L <= 0:
        return blocked("Liquidity missing, zero or blocked")
    if x.get("stress_review_complete") is not True:
        return blocked("Stress review incomplete")
    if x.get("valuation_and_canon_permission_verified") is not True:
        return blocked("Other gates unresolved")
    E,H_i,H_s,A,C=map(num,(x.get(k) for k in ("equity_sleeve_npr","issuer_holding_npr","sector_holding_npr","remaining_canon_allowance_npr","cash_net_fees_npr")))
    if any(v is None or v<0 for v in (E,H_i,H_s,A,C)) or E<=0 or not H_i<=H_s<=E or C>E-H_s:
        # C > E-H_s cannot be uncommitted cash if total includes covered holdings.
        return blocked("Portfolio evidence invalid or missing")
    h={"issuer_headroom":Decimal("0.05")*E-H_i,
       "sector_headroom":Decimal("0.25")*E-H_s,
       "liquidity_headroom":Decimal("0.5")*L-H_i,
       "other_canon":A,"cash_net_fees":C}
    cap=max(Decimal(0),min(h.values()))
    return {"execution":"Numerical ceiling only" if cap>0 else "No remaining headroom",
            "additional_npr":cap,"headrooms_npr":h,"applicable_turnover_npr":L}


def drawdown_pct(wealth):
    """Complete ordered net wealth series from entry. Missing paths stay unknown."""
    if not isinstance(wealth,list) or len(wealth)<2:
        return None
    values=list(map(num,wealth))
    if any(v is None or v<0 for v in values) or values[0]<=0:
        return None
    peak=values[0]
    worst=Decimal(0)
    for v in values[1:]:
        peak=max(peak,v)
        worst=max(worst,(peak-v)*100/peak)
    return worst


def event_summary(paths):
    """Pass every issuer, including None for missing or unexecutable paths."""
    dd=[drawdown_pct(path) for path in paths]
    events=sum(v is not None and v>=30 for v in dd)
    missing=dd.count(None)
    n=len(dd)
    return dict(total=n,unknown=missing,events=events,
                observed_rate=Decimal(events)/(n-missing) if n>missing else None,
                full_cohort_bounds=(Decimal(events)/n,Decimal(events+missing)/n) if n else None)
