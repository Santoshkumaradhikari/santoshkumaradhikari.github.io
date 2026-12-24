#!/usr/bin/env python3
"""Synthetic implementation tests. Nothing here is a real issuer or return."""
import copy, importlib.util
from decimal import Decimal
from pathlib import Path
p=Path(__file__).resolve().parent.parent/"investors-canon/data/checklist-64b-v0.3-reference.py"
spec=importlib.util.spec_from_file_location("checklist",p)
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
n=0
def test(got, expected):
    global n
    assert got==expected,(got,expected)
    n+=1
def result(x): return m.classify(x)["issuer_result"]
def update(d, **kw): return dict(d,**kw)
f=dict(scope=m.NF,nrb_problematic=False,final_management_or_controller_fraud=False,
       price=240,ttm_eps=10,verified_peer_pes=[17,24,35,40,60],
       ebit=40,gross_interest=10,audit_opinion="unmodified",material_going_concern_uncertainty=False,
       rpt_reviewer_1=m.PASS,rpt_reviewer_2=m.PASS,rpt_verified_adverse_finding=False,
       promoter_scope="applicable",pledged_promoter_shares=5,total_promoter_shares=100,
       annual_net_profit=[8,10,12],annual_cfo=[8,9,10])
a=update(f,scope=m.A,price=390,ttm_eps=30,verified_peer_pes=[11,13,15,17,19,21],
         bvps=325,roe_pct=14,ke_pct=12,g_pct=5,gross_npl_pct="2.8",class_npl_pct=4,
         npl_prior={"npl":"27.104","loans":968,"writeoffs":4},npl_now={"npl":"27.16","loans":970,"writeoffs":2},
         capital_requirements_verified=True,capital_regime="CAF2015",
         capital_minima_pct={"total":11,"tier1":"8.5","cet1":7},
         capital_actual_pct={"total":"12.4","tier1":"9.2","cet1":8},
         pledged_promoter_shares=8)
b=update(a,price=99,ttm_eps=9,bvps=110,roe_pct=12,gross_npl_pct="5.2",
         npl_prior={"npl":"45.6","loans":950,"writeoffs":2},npl_now={"npl":"48.828","loans":939,"writeoffs":9},
         capital_actual_pct={"total":"11.9","tier1":9,"cet1":"7.5"},pledged_promoter_shares=12)
c=update(a,price=165,ttm_eps=11,bvps=150,roe_pct=13,gross_npl_pct="3.4",
         npl_prior={"npl":"32.776","loans":964,"writeoffs":2},npl_now={"npl":"32.776","loans":964,"writeoffs":2},
         capital_actual_pct={"total":"11.3","tier1":"8.8","cet1":"7.2"},pledged_promoter_shares=5)
d=update(f,price=220,verified_peer_pes=[12,22,30,38,50],ebit=60,annual_cfo=[7,8,9],pledged_promoter_shares=None)
e=update(d,price=380,ebit=80,annual_cfo=[10,11,12],pledged_promoter_shares=0)
test([result(i) for i in (a,b,c,d,e,f)],["Study further","Reject","Reject","Wait","Not short-listed","Study further"])
# Safety failure dominates missing evidence and failed price; otherwise missing dominates price.
test(result(update(e, audit_opinion="adverse", pledged_promoter_shares=None)),"Reject")
test(result(update(e, pledged_promoter_shares=None)),"Wait")
test(result(update(f, nrb_problematic=True, ttm_eps=None)),"Reject")
test(result(update(f, nrb_problematic=None)),"Wait")
test(result(update(f, scope="outside")),"Outside scope")
test(result(update(f, scope=None)),"Wait")
test(result(update(f, ttm_eps=0)),"Not short-listed")
test(result(update(f, price=350)),"Not short-listed")
test(result(update(f, verified_peer_pes=[4,5,6,7])),"Wait")
test(result(update(a, bvps=-1)),"Not short-listed")
test(result(update(a, ke_pct=5)),"Wait")
test(result(update(a, ke_pct=13)),"Not short-listed")
test(m.justified_pb(14,12,5),Decimal(9)/7)
test(m.justified_pb(14,13,5),Decimal("1.125"))
test(m.justified_pb(10,5,5),None)
test(m.justified_pb(10,12,11),None)
test(m.graham_number(20,150),Decimal(67500).sqrt())
test(m.graham_number(-20,-150),None)
test(m.adjusted_npl_pct(7,190,1),Decimal(8)/191*100)
test(m.adjusted_npl_pct(7,200,3),Decimal(10)/203*100)
test(m.adjusted_npl_pct(7,200,None),None)
test(result(update(a, gross_npl_pct=4)),"Reject")
test(result(update(a, npl_now={"npl":3,"loans":100,"writeoffs":None})),"Wait")
test(result(update(a, capital_requirements_verified=False)),"Wait")
test(result(update(a, capital_actual_pct={"total":12,"tier1":9})),"Wait")
test(result(update(a, capital_actual_pct={"total":12,"tier1":8,"cet1":None})),"Reject")
test(result(update(a, capital_actual_pct={"total":"11.5","tier1":"8.5","cet1":7})),"Study further")
test(result(update(a, capital_actual_pct={"total":"11.4999","tier1":"8.5","cet1":7})),"Reject")
test(result(update(f, ebit=30)),"Study further")
test(result(update(f, ebit="29.999")),"Reject")
test(result(update(f, ebit=0,gross_interest=0,no_interest_bearing_obligations_verified=True)),"Study further")
test(result(update(f, gross_interest=0,no_interest_bearing_obligations_verified=None)),"Wait")
test(result(update(f, ebit=-1,gross_interest=0,no_interest_bearing_obligations_verified=True)),"Reject")
test(result(update(f, material_going_concern_uncertainty=True)),"Reject")
test(result(update(f, audit_opinion="unmodified_eom")),"Study further")
test(result(update(f, rpt_reviewer_2=m.FAIL)),"Wait")
test(result(update(f, rpt_verified_adverse_finding=True,rpt_reviewer_2=None)),"Reject")
test(result(update(f, pledged_promoter_shares=25)),"Reject")
test(result(update(f, pledged_promoter_shares="24.9999")),"Study further")
test(result(update(f, pledged_promoter_shares=0,total_promoter_shares=0)),"Wait")
test(result(update(f, promoter_scope="verified_no_structure",pledged_promoter_shares=None,total_promoter_shares=None)),"Study further")
test(result(update(f, annual_cfo=[5,5,5])),"Study further")
test(result(update(f, annual_cfo=[5,5,"4.9999"])),"Reject")
test(result(update(f, annual_net_profit=[1,0,-1],annual_cfo=None)),"Reject")
test(result(update(f, annual_cfo=[5,5,None])),"Wait")
L=100000
for mid,adv,want in ((8*L,10*L,8*L),(2*L,10*L,2*L),(0,L,0),(40*L,46*L,40*L),(60000,90000,60000),(5*L,6*L,5*L),(25*L,24*L,24*L)):
    test(m.applicable_turnover(mid,adv),Decimal(want))
test(m.applicable_turnover(None,99),None)
test(m.applicable_turnover(99,None),None)
test(m.applicable_turnover(-1,99),None)
# No jump: one more rupee of either input never moves the figure by more than one rupee.
for mid,adv in ((2*L,4*L),(2*L,2*L),(5*L,3*L),(0,L)):
    base=m.applicable_turnover(mid,adv)
    test(0<=m.applicable_turnover(mid+1,adv)-base<=1,True)
    test(0<=m.applicable_turnover(mid,adv+1)-base<=1,True)
x=dict(median6_npr=3500000,adv20_npr=3800000,turnover_data_complete=True,currently_tradeable=True,valuation_and_canon_permission_verified=True,
       equity_sleeve_npr=2000000,issuer_holding_npr=80000,sector_holding_npr=480000,remaining_canon_allowance_npr=100000,cash_net_fees_npr=100000)
def amount(y,res="Study further"): return m.additional_exposure(res,y)["additional_npr"]
test(amount(x),Decimal(20000))
test(amount(update(x,sector_holding_npr=500000)),Decimal(0))
test(amount(update(x,issuer_holding_npr=100000)),Decimal(0))
test(amount(update(x,remaining_canon_allowance_npr=0)),Decimal(0))
test(amount(update(x,cash_net_fees_npr=1000)),Decimal(1000))
test(amount(update(x,currently_tradeable=False)),Decimal(0))
test(amount(update(x,adv20_npr=None)),Decimal(0))
test(amount(update(x,turnover_data_complete=False)),Decimal(0))
test(amount(update(x,valuation_and_canon_permission_verified=False)),Decimal(0))
test(amount(x,"Reject"),Decimal(0))
test(amount(update(x,issuer_holding_npr=0,sector_holding_npr=0)),Decimal(100000))
test(amount(update(x,issuer_holding_npr=0,sector_holding_npr=0,median6_npr=60000,adv20_npr=90000)),Decimal(30000))
test(amount(update(x,equity_sleeve_npr=4000000,issuer_holding_npr=0,sector_holding_npr=0,median6_npr=500000,adv20_npr=600000,remaining_canon_allowance_npr=200000,cash_net_fees_npr=200000)),Decimal(200000))
# Existing cap, exact boundaries and blocked incomplete inputs
# Practice question 3 and Bank A as printed in the chapter
test(amount(update(x,equity_sleeve_npr=4000000,issuer_holding_npr=50000,sector_holding_npr=900000,median6_npr=500000,adv20_npr=600000,remaining_canon_allowance_npr=300000,cash_net_fees_npr=300000)),Decimal(100000))
test(amount(update(x,issuer_holding_npr=0,sector_holding_npr=0,median6_npr=4000000,adv20_npr=4600000,remaining_canon_allowance_npr=2000000,cash_net_fees_npr=2000000)),Decimal(100000))
for k in ("equity_sleeve_npr","issuer_holding_npr","sector_holding_npr","cash_net_fees_npr","remaining_canon_allowance_npr"):
    test(amount(update(x,**{k:None})),Decimal(0))
print(f"PASS: {n} version 0.3 synthetic boundary, example, precedence and execution assertions; no market performance tested.")
