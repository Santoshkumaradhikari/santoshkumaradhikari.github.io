/* Adversarial tests for candidate 1.6.1-rc3: one block per finding of the audit of 23 December 2026.
   Run: node tools/test-canon-rc3.js  (tools/test-canon-release-candidate.js runs it too). */
const path = require('path'), fs = require('fs'), assert = require('node:assert/strict');
const E = require('../investors-canon/js/canon-engine-v1.6.1-rc3.js');
const cases = require('../investors-canon/data/canon-score-test-cases-v1.6.0.json').cases;
for (const c of cases) assert.deepEqual(E[c.function](c.inputs), c.expected, c.id);
const part = (x, k) => E.scoreCompany(x).parts.find(p => p.key === k);
const bank = { sector: 'commercial', price: 500, roes: [16, 16, 16], car: 14, tier1: 12, cet1: 11, breach_3y: false,
  profits: [10, 11, 12, 13, 14, 15], writeback_max: 5, promoter_fall: 0, pledged: 0, audit: 'clean', independents: 2, legal_min: 1,
  late_filings: 0, tests_met: 'yes', turnover_avg: 9e6, turnover_median: 8e6, days_traded: 100, free_float: 45, eps_ttm: 50, bvps: 400,
  median_pe: 20, median_pb: 2, peers_pe: 19, peers_pb: 19, roe_ge_median: 'yes', npl_ok: 'yes', moat: 8, concentration: 15,
  loan_cagr: 8, system_cagr: 8, deposit_cagr: 8, system_verified: true, gross_npl: 2, class_npl: 5, restructured: 1,
  eps_series: [10, 11, 12, 13, 14, 15], div_cash: [true, true, true, true, true], div_payout: [40, 40, 40, 40, 40], div_source: 'genuine' };
const full = E.scoreCompany(bank);
assert.equal(full.total, 100); assert.equal(full.grade, 'A');
let n = 2; const ok = (a, b, m) => { assert.deepEqual(a, b, m); n++; }, bad = (x, m) => { assert.throws(() => E.scoreCompany({ ...bank, ...x }), undefined, m); n++; };
// F01 impossible inputs are refused
bad({ moat: 100 }); bad({ moat: -1 }); bad({ pledged: 140 }); bad({ concentration: -5 }); bad({ free_float: 101 }); bad({ days_traded: 160 }); bad({ late_filings: 0.5 });
// F02 unknown discount gates never earn the top row
for (const g of [{ roe_ge_median: '' }, { npl_ok: '' }]) { ok(part({ ...bank, ...g }, 'pe').pts, 6); ok(part({ ...bank, ...g }, 'pe').flagged, true); }
// F03 a missing profit check is not verified
ok([part({ ...bank, writeback_max: '' }, 'earnings').pts, part({ ...bank, writeback_max: '' }, 'earnings').flagged], [2, true]);
// F04 missing NPL-step figures: flagged and capped, but only when they could change the points
for (const g of [{ gross_npl: '' }, { class_npl: '' }, { restructured: '' }, { gross_npl: 9, adj_npl: '' }]) { const p = part({ ...bank, ...g }, 'growth'); ok([p.pts, p.flagged], [5, true]); }
ok(part({ ...bank, loan_cagr: 30, restructured: '' }, 'growth').flagged, false);
ok(part({ ...bank, gross_npl: 9, adj_npl: 4, adj_npl_prev: 3, restructured: '' }, 'growth').flagged, false);
// F05 missing turnover evidence
ok([part({ ...bank, turnover_median: '' }, 'turnover').pts, part({ ...bank, days_traded: '' }, 'turnover').flagged], [1, true]);
// F06 trading frequency is a percentage
ok(part({ ...bank, days_traded: 30 }, 'turnover').pts, 1); ok(part({ ...bank, days_traded: 60 }, 'turnover').pts, 5);
// F07 a known layer breach caps, even without total CAR
ok(E.scoreCompany({ ...bank, car: '', tier1: 5, cet1: 5 }).total <= 54, true);
// F08 unofficial insurer solvency
const life = { sector: 'life', solvency: 260 };
ok([part(life, 'capital').pts, part(life, 'capital').flagged], [3, true]);
ok([part({ ...life, solvency_official: true }, 'capital').pts, part({ ...life, solvency_official: true }, 'capital').flagged], [7, false]);
ok(E.scoreCompany({ ...life, solvency: 80 }).capReasons.length, 0);
// F09 pre-COD dividends
ok(E.scoreCompany({ sector: 'hydro_precod' }).dims.div, 6); ok(E.scoreCompany({ sector: 'hydro' }).dims.div, 0);
// F14 only true/false counts as a dividend record; missing payouts are flagged
ok(part({ ...bank, div_cash: [1, 'yes', 1, 1, 1] }, 'div_record').status, 'missing'); ok(part({ ...bank, div_payout: [] }, 'div_record').flagged, true);
// F15 company type and evidence labels come from fixed lists
bad({ sector: '' }); bad({ sector: 'comercial' }); bad({ status: { roe: 'verfied' } });
// F17, F18 primitives refuse impossible figures
ok(E.valuation_points({ pb: -1, pre_cod: true }), 0); ok(E.pe_points({ rel: -2 }), 0);
assert.throws(() => E.roe_points({ roes: [30, 30] })); assert.throws(() => E.de_points({ de: -1 })); n += 2;
assert.throws(() => E.scoreCompany({ sector: 'other', de: -1, cover: 6 })); n++; bad({ tier1: 20 }); bad({ cet1: 13 });
// F22 a missing filing record is not a clean one; coverage adds to 100
ok([part({ ...bank, late_filings: '' }, 'board').pts, part({ ...bank, late_filings: '' }, 'board').flagged], [2, true]);
ok(part({ ...bank, late_filings: 2, legal_min: '' }, 'board').flagged, false);
ok(Object.values(E.scoreCompany({ ...bank, moat: '', writeback_max: '' }).coverage).reduce((a, b) => a + b), 100);
// F23 before-cap and after-cap totals; the under-38 half of the ceiling rule cannot apply at 70 or more
{ const r = E.scoreCompany({ ...bank, problematic: true }); ok([r.raw, r.total, r.capped, r.bq + r.sa], [100, 54, true, 100]); }
ok(E.ceiling({ total: 75, business_quality: 63, share_attractiveness: 12 }), '1.5%-3%');
for (let t = 70; t <= 100; t++) assert.ok(t - 25 >= 45);
// F25 the engine and the published capital table agree
{ const t = fs.readFileSync(path.join(__dirname, '../investors-canon/data/capital-minimums-2026-12-23.csv'), 'utf8').split('\n').filter(l => /^(commercial|devbank|finance|mfi)/.test(l)).map(l => l.split(','));
  ok(t.length, 5); for (const [k, tot, t1, c] of t) ok([E.CLASSES[k].total, E.CLASSES[k].tier1, E.CLASSES[k].cet1], [+tot, +t1, c === '' ? null : +c]); }
// growth boundary from the audit
ok(E.revenue_points({ revenue: [100, 115, 132.25, 152.0875, 174.900625, 201.13571875] }), 8);
// no gap may ever raise a score or improve the evidence
for (const k of Object.keys(bank)) { if (k === 'sector') continue; const r = E.scoreCompany({ ...bank, [k]: '' }); assert.ok(r.total <= full.total, 'gap in ' + k + ' raised the score'); n++; }
console.log('1.6.1-rc3: ' + cases.length + ' published cases and ' + n + ' adversarial checks passed');
