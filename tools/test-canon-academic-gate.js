const assert = require('node:assert/strict');
const G = require('../investors-canon/js/canon-evidence-gate-v1.js');
const today='2026-12-30';
const score={cls:{lender:true},total:88,complete:true,provisional:false,capReasons:[],flaggedPts:0,ceiling:'6%-8%'};
const form={status:{promoter:'verified',audit:'verified'},hard_review:'documented',source_note:'fictional source register',
  price_date:'2026-12-28',cutoff_date:'2026-12-29',prior_breach_review:'no',breach_3y:false,system_verified:true,
  credit_peak_review:'no',credit_peak:false,capital_rules_review:'documented',tests_met:'yes',
  div_cash:[true,true,true,true,true],div_payout:[45,45,45,45,45],price:60,
  money:480000,invested_equity:400000,active:100000,adv20:200000,sector_now:60000,sector_pct:25,
  holding:10000,cash_after_costs:100000,free_float_room:20000,value_estimate:100,
  exposure_review:'documented',lenders_now:130000};
let g=G.evidence(form,score,today);assert.equal(g.state,'screen-only');
assert.equal(G.sizing(form,score,g).max,10000); // 35% of 400k minus existing 130k
for (const changed of [
  {repeated_selling:true,pledged:''},{pledged:'55',promoter_fall:''},
  {audit:'adverse_disclaimer_undisclosed_rpt',status:{audit:'unverified'}},{fraud:true}
]) assert.equal(G.evidence({...form,...changed},score,today).state,'blocked');
for (const changed of [
  {hard_review:''},{source_note:''},{credit_peak_review:''},{prior_breach_review:''},
  {system_verified:false},{capital_rules_review:''},{tests_met:''},
  {div_payout:[45,45,-40,45,45]},{div_payout:[45,45,'',45,45]},
  {price_date:'2026-12-31'},{cutoff_date:'2026-12-31'}
]) assert.equal(G.evidence({...form,...changed},score,today).state,'review');
assert.equal(G.evidence(form,{...score,flaggedPts:101},today).state,'review');
assert.equal(G.evidence(form,{...score,flaggedPts:5},today).state,'review');
assert.equal(G.evidence({...form,moat:'8'}, {...score, cls:{precod:true,hydro:true}},today).state,'review');
assert.equal(G.evidence(form,{...score,total:54},today).state,'blocked');
assert.equal(G.sizing({...form,lenders_now:140000},score,g).max,0);
assert.equal(G.sizing({...form,lenders_now:''},score,g).max,null);
assert.equal(G.sizing({...form,invested_equity:0},score,g).max,null);
assert.equal(G.sizing({...form,value_estimate:90},score,g).max,0);
assert.equal(G.sizing({...form,free_float_room:3000},score,g).max,3000);
assert.equal(G.sizing({...form,cash_after_costs:2000},score,g).max,2000);
assert.equal(G.sizing({...form,exposure_review:''},score,g).max,null);
assert.equal(G.sizing(form,score,{state:'review'}).max,null);
assert.equal(G.sizing({...form,holding:32000,sector_now:60000},score,g).max,0);
for (const total of [undefined,NaN,101,Infinity,55.5,'80',null]) {
  const malformed = {...score,total};
  assert.notEqual(G.evidence(form,malformed,today).state,'screen-only');
  assert.equal(G.sizing(form,malformed,g).max,null);
}
assert.notEqual(G.evidence(form,{...score,capReasons:undefined},today).state,'screen-only');
assert.notEqual(G.evidence(form,{...score,cls:undefined},today).state,'screen-only');
assert.notEqual(G.evidence(form,score,'bad-date').state,'screen-only');
assert.equal(G.sizing(form,{...score,complete:false},g).max,null);
assert.equal(G.sizing(form,{...score,capReasons:['synthetic cap']},g).max,null);
assert.equal(G.sizing(form,{...score,flaggedPts:10},g).max,null);
assert.equal(G.sizing(form,score,null).max,null);
assert.equal(G.sizing(form,{...score,cls:undefined},g).max,null);
console.log('Academic evidence gate: malformed-score and stale-screen checks passed; original engine not modified');
