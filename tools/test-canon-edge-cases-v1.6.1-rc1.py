"""Regression checks of boundary and peer-count behaviour against rubric 1.6.0."""
from pathlib import Path
import json
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "investors-canon/data"))
import canon_score_reference_v1_6_1_rc1 as R

cases = [
    ("pre-COD zero book", "valuation_points", {"pb": None, "pre_cod": True, "book_negative": True}, 0),
    ("pre-COD negative book", "valuation_points", {"pb": -.25, "pre_cod": True, "book_negative": True}, 0),
    ("exact 15% CAGR", "revenue_points", {"revenue": [3200000, 3680000, 4232000, 4866800, 5596820, 6436343]}, 8),
    ("just below 15% CAGR", "revenue_points", {"revenue": [3200000, 3680000, 4232000, 4866800, 5596820, 6436300]}, 6),
    ("exact 8% CAGR", "revenue_points", {"revenue": [100*(1.08)**i for i in range(6)]}, 6),
    ("five cash years with absent payout", "dividend_consistency", {"real_cash": [True]*5, "payout": []}, 4),
    ("one missing payout", "dividend_consistency", {"real_cash": [True]*5, "payout": [50]*4}, 6),
    ("two missing payouts", "dividend_consistency", {"real_cash": [True]*5, "payout": [50]*3}, 4),
]
for name, fn, inputs, expected in cases:
    actual = getattr(R, fn)(**inputs)
    assert actual == expected, (name, expected, actual)
print(f"Python boundary checks: {len(cases)} passed")
js = r"""
const assert = require('node:assert/strict');
const E = require('./investors-canon/js/canon-engine-v1.6.1-rc1.js');
const cases = JSON.parse(process.argv[1]);
for (const [name, fn, input, expected] of cases) assert.equal(E[fn](input), expected, name);
const base = {sector:'other',price:100,eps_ttm:20,bvps:200,median_pe:20,median_pb:2,peers_pe:8,peers_pb:3,roe_ge_median:'yes',cash_conversion:0.8};
function part(inp, key) { return E.scoreCompany(inp).parts.find(p => p.key === key); }
assert.equal(part(base,'pe').pts,8);
assert.equal(part(base,'pb').pts,5);
assert.equal(part(base,'pb').flagged,true);
assert.equal(part({...base,peers_pb:''},'pb').flagged,true);
assert.equal(part({...base,median_pe:0},'pe').status,'missing');
assert.equal(part({...base,price:-1},'pe').status,'missing');
assert.equal(part({...base,price:Infinity},'pe').status,'missing');
assert.equal(part({...base,sector:'hydro_precod',bvps:-10},'pb').pts,0);
assert.equal(part({sector:'commercial',tier1:2,cet1:2},'capital').pts,0);
assert.ok(E.scoreCompany({sector:'commercial',tier1:2,cet1:2}).capReasons.includes('capital below the minimum in a layer'));
assert.throws(()=>E.scoreCompany({sector:'other',moat:1000}));
assert.throws(()=>E.scoreCompany({sector:'other',moat:Infinity}));
assert.equal(part({...base,roe_ge_median:''},'pe').pts,6);
assert.equal(part({...base,roe_ge_median:''},'pe').flagged,true);
assert.equal(part({...base,cash_conversion:''},'pe').pts,6);
assert.equal(part({sector:'commercial',turnover_avg:10000000},'turnover').pts,1);
assert.equal(part({sector:'commercial',turnover_avg:10000000},'turnover').flagged,true);
assert.equal(part({sector:'commercial',turnover_avg:10000000,turnover_median:8000000,days_traded:100},'turnover').pts,5);
assert.throws(()=>E.scoreCompany({sector:'commercial',free_float:101}));
assert.throws(()=>E.scoreCompany({sector:'commercial',days_traded:101}));
assert.equal(part({sector:'commercial',div_cash:[true,true,true,true,true],div_payout:[]},'div_record').flagged,true);
console.log('JavaScript: '+cases.length+' boundary checks and 21 whole-company checks passed');
"""
subprocess.run(["node", "-e", js, json.dumps(cases)], cwd=ROOT, check=True)
