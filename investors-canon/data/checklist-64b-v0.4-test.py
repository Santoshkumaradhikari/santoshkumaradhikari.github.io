"""python3 checklist-64b-v0.4-test.py checklist-64b-v0.4-reference.py"""
import runpy,sys
r=runpy.run_path(sys.argv[1])
count=0
def verify(actual,expected):
    global count
    if actual!=expected:
        raise AssertionError((actual,expected))
    count+=1
x=dict(scope="nonfinancial",nrb_problematic=False,final_management_or_controller_fraud=False,
       cutoff_evidence_verified=True,price_evidence_verified=True,price=240,ttm_eps=20,
       verified_peer_pes=[10,12,15,18,20],ebit=60,gross_interest=20,
       annual_net_profit=[10]*3,annual_cfo=[5]*3,audit_opinion="unmodified",
       material_going_concern_uncertainty=False,rpt_reviewer_1="Pass",rpt_reviewer_2="Pass",
       rpt_verified_adverse_finding=False,reviewer_1_id="a",reviewer_2_id="b",
       independent_reviews_verified=True,promoter_scope="applicable",
       pledged_promoter_shares=24,total_promoter_shares=100)
def result(**kw):
    return r["classify"]({**x,**kw})["issuer_result"]
verify(result(),"Study further")
verify(result(verified_peer_pes=[8,11,12,16,20]),"Not short-listed")
verify(result(cutoff_evidence_verified=None),"Wait")
verify(result(price_evidence_verified=False),"Wait")
verify(result(pledged_promoter_shares=25),"Reject")
verify(result(pledged_promoter_shares=None),"Wait")
verify(result(annual_net_profit=[-20,10,10]),"Reject")
verify(result(annual_cfo=[4,5,5]),"Reject")
verify(result(ebit=59,ttm_eps=None),"Reject")
verify(result(material_going_concern_uncertainty=True),"Reject")
verify(result(reviewer_2_id=" A "),"Wait")
verify(result(rpt_reviewer_2="Fail"),"Wait")
verify(result(rpt_verified_adverse_finding=True,reviewer_2_id=None),"Reject")
verify(result(audit_opinion="qualified",annual_cfo=None,ttm_eps=-1),"Reject")
verify(result(scope="outside"),"Outside scope")
n=dict(npl=7,loans=200,writeoffs=3)
b=dict(scope="class_a",roe_pct=14,g_pct=5,ke_pct=12,bvps=200,
       npl_now=n,npl_prior=n,gross_npl_pct=3.5,class_npl_pct=4,
       capital_regime="CAF2015",capital_requirements_verified=True,
       capital_minima_pct=dict(total=11,tier1=8.5,cet1=7),
       capital_actual_pct=dict(total=11.5,tier1=8.5,cet1=7))
def bank(**kw):
    return result(**{**b,**kw})
verify(bank(),"Study further")
verify(bank(ke_pct=13),"Not short-listed")
verify(bank(ke_pct=5,ttm_eps=-1),"Wait")
verify(bank(capital_requirements_verified=False),"Wait")
verify(bank(capital_actual_pct=dict(total=12,tier1=8.2)),"Reject")
verify(bank(npl_prior=dict(npl=7,loans=190,writeoffs=1)),"Reject")
verify(bank(class_npl_pct=3.5),"Reject")
verify(bank(npl_prior=None),"Wait")
e=dict(median6_npr=4000000,adv20_npr=4600000,turnover_data_complete=True,
       currently_tradeable=True,valuation_and_canon_permission_verified=True,stress_review_complete=True,
       equity_sleeve_npr=2000000,issuer_holding_npr=80000,sector_holding_npr=460000,
       remaining_canon_allowance_npr=100000,cash_net_fees_npr=100000)
def cap(label="Study further",**kw):
    return r["additional_exposure"](label,{**e,**kw})["additional_npr"]
verify(cap(),20000)
verify(cap("Wait"),0)
verify(cap(adv20_npr=180000),10000)
verify(cap(stress_review_complete=False),0)
verify(cap(currently_tradeable=False),0)
verify(cap(median6_npr=None),0)
verify(cap(median6_npr=0),0)
verify(cap(remaining_canon_allowance_npr=500),500)
verify(r["drawdown_pct"]([100,150,105,180]),30)
verify(r["drawdown_pct"]([100,0]),100)
verify(r["drawdown_pct"]([100,None,95]),None)
verify(r["event_summary"]([[100,70],[100,72],None,None])["full_cohort_bounds"],(.25,.75))
verify(r["event_summary"]([])["observed_rate"],None)
print(count,"synthetic checks passed")
