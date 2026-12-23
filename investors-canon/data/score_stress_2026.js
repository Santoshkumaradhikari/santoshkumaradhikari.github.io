/* Stress test of Canon Score 1.6.0. Questions: score-stress-rules-2026-12-23.txt. Invented companies only.
   Run: node score_stress_2026.js */
const path = require('path'), fs = require('fs'), E = require(path.join(__dirname, '../js/canon-engine.js'));
const bank = { sector: 'commercial', price: 500, roes: [16, 16, 16], car: 14, tier1: 12, cet1: 11, breach_3y: false, profits: [10, 11, 12, 13, 14, 15],
  writeback_max: 5, promoter_fall: 0, pledged: 0, audit: 'clean', independents: 2, legal_min: 1, late_filings: 0, tests_met: 'yes', turnover_avg: 9e6,
  turnover_median: 8e6, days_traded: 100, free_float: 45, eps_ttm: 50, bvps: 400, median_pe: 20, median_pb: 2, peers: 19, roe_ge_median: 'yes', npl_ok: 'yes',
  moat: 8, concentration: 15, loan_cagr: 8, system_cagr: 8, deposit_cagr: 8, system_verified: true, gross_npl: 2, class_npl: 5, adj_npl: 2, adj_npl_prev: 2, restructured: 1,
  eps_series: [10, 11, 12, 13, 14, 15], div_cash: [true, true, true, true, true], div_payout: [40, 40, 40, 40, 40], div_source: 'genuine' };
const S = x => E.scoreCompany({ ...bank, ...x }), P = (...a) => console.log(...a), pad = (s, n) => String(s).padEnd(n);
const line = (n, r) => P('  ' + pad(n, 66) + pad('total ' + r.total, 11) + pad('business ' + r.bq + '/75', 17) + pad('share ' + r.sa + '/25', 14) + 'most allowed ' + r.ceiling);
P('Canon Score ' + E.VERSION); P('\n1. Highest total each kind of company can reach');
const other = { de: 0.5, cover: 9, cash_conversion: 1, revenue: [100, 116, 135, 157, 182, 211] };
for (const [n, x] of [['Commercial bank', {}], ['Development bank, finance company or microfinance', { sector: 'mfi' }], ['Manufacturing, hotel, trading', { sector: 'other', ...other }],
  ['Hydropower, operating', { sector: 'hydro', ...other }], ['Hydropower, not yet producing', { sector: 'hydro_precod', ...other }],
  ['Life insurer', { sector: 'life', ...other, solvency: 250, solvency_official: true, gain_max: 5 }], ['Any bank whose pledging cannot be verified', { pledged: '', pledge_unverified: true }]]) line(n, S(x));
P('\n2. Everything perfect except one bad part');
const loss = [10, 11, -5, 12, -8, 1];
const collapse = { roes: [2, 2, 2], profits: loss, roe_ge_median: 'no', eps_series: loss, moat: 5, div_cash: [true, false, true, false, true], div_payout: [40, '', 40, '', 40], div_source: 'partly' };
const npl = { gross_npl: 11, class_npl: 5, adj_npl: 11, adj_npl_prev: 7, npl_ok: 'no', moat: 5 };
/* After the first run these cases were made consistent: poor returns or bad loans also lose the full moat mark, and loss years pay no dividend. */
const badParts = [['Bad loans 11%, average 5%, and rising', npl],
  ['The same, and loans grown 12 points too fast', { ...npl, loan_cagr: 20, deposit_cagr: 14, restructured: 9 }],
  ['Returns collapse: ROE 2%, two loss years in five', collapse],
  ['The same, and capital exactly at the legal minimum', { ...collapse, car: 11, tier1: 8.5, cet1: 7 }],
  ['Governance 5 of 15, just above the cap line', { pledged: 40, audit: 'qualified_limited', late_filings: 3 }],
  ['Governance 4 of 15, just below it', { pledged: 40, audit: 'qualified_limited', late_filings: 3, penalised: true }],
  ['Hardly trades: Rs 1 lakh a day, 5% float', { turnover_avg: 1e5, turnover_median: 1e5, free_float: 5 }],
  ['Weak business: no moat, 65% in one sector', { moat: 0, concentration: 65 }],
  ['Never pays a dividend, no reason given', { div_cash: [false, false, false, false, false], div_payout: ['', '', '', '', ''], div_source: 'partly' }],
  ['Capital 0.1 point under the minimum', { car: 10.9 }]];
for (const [n, x] of badParts) { const r = S(x); line(n, r); if (r.missingParts.length) P('     missing: ' + r.missingParts); }
P('\n3. The same perfect bank at a higher price (sector P/E 20, P/B 2)');
for (const k of [1, 1.5, 2, 3, 5, 10]) line(k + ' times the price: P/E ' + 10 * k + ', P/B ' + 1.25 * k, S({ price: 500 * k }));
P('\n4. Points moved by a tiny change in one figure');
const edge = (n, a, b) => { const x = S(a), y = S(b); P('  ' + pad(n, 66) + x.total + ' -> ' + y.total + '  (' + (y.total - x.total) + ')'); };
edge('CAR 11.0% -> 10.9%', { car: 11 }, { car: 10.9 }); edge('Pledged shares 50% -> 50.1%', { pledged: 50 }, { pledged: 50.1 });
edge('Unexplained promoter fall 5.0 -> 5.1 points', { promoter_fall: 5 }, { promoter_fall: 5.1 });
edge('One sale judged "unexplained and repeated"', {}, { repeated_selling: true });
edge('Loan growth 5.0 -> 5.1 points above the system, credit peak', { loan_cagr: 13, deposit_cagr: 13, credit_peak: true }, { loan_cagr: 13.1, deposit_cagr: 13.1, credit_peak: true });
edge('Largest loan sector 20.0% -> 20.1%', { concentration: 20 }, { concentration: 20.1 }); edge('Lowest ROE year 10.0% -> 9.9%', { roes: [18, 17, 10] }, { roes: [18, 17, 9.9] });
edge('ROE just under the sector median, share 21% cheaper', {}, { roe_ge_median: 'no' });
P('\n5. Ordinary errors in the inputs: 4,000 invented banks, each measured again 25 times with small errors');
let s = 20261223; const U = () => { s |= 0; s = s + 0x6D2B79F5 | 0; let t = Math.imul(s ^ s >>> 15, 1 | s); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const G = (m, d) => m + d * Math.sqrt(-2 * Math.log(1 - U())) * Math.cos(6.283185307 * U()), pick = a => a[Math.floor(U() * a.length)];
const draw = () => { const roe = G(11, 4), pe = G(1, .3), e = [10]; for (let i = 0; i < 5; i++) e.push(e[i] * (1 + G(.05, .22))); const g = G(9, 4), npl = Math.max(.5, G(4.5, 1.5));
  return { roes: [G(roe, 1.5), G(roe, 1.5), G(roe, 1.5)], medroe: 11, car: Math.max(11.3, G(13, 1)), t: 2.3, c: 1, profits: e, eps_series: e, writeback_max: 5 + 30 * U(), promoter_fall: U() < .7 ? 0 : 6 * U(), pledged: '', pledge_unverified: true,
    audit: pick(['clean', 'clean', 'emphasis', 'restated_or_large_rpt']), independents: pick([1, 1, 2]), late_filings: pick([0, 0, 0, 1, 2]), tests_met: pick(['yes', 'no']), turnover_avg: 1e6 * Math.exp(G(2.2, 1)), free_float: G(42, 7),
    price: 300, eps_ttm: 300 / 20 / pe, bvps: 300 / 1.5 / G(pe, .15), median_pe: 20, median_pb: 1.5, moat: pick([8, 5, 5]), concentration: G(24, 6), loan_cagr: g, deposit_cagr: G(g, 2), gross_npl: npl, class_npl: 4.5, adj_npl: npl + .2, adj_npl_prev: npl + G(.1, .4), restructured: 4 * U(),
    div_cash: [0, 0, 0, 0, 0].map(() => U() < .8), div_payout: [0, 0, 0, 0, 0].map(() => G(48, 18)), div_source: pick(['genuine', 'genuine', 'partly']), system_cagr: 9 }; };
const score = z => S({ ...z, tier1: z.car - z.t, cet1: z.car - z.t - z.c, turnover_median: z.turnover_avg * .8, roe_ge_median: (z.roes[0] + z.roes[1] + z.roes[2]) / 3 >= z.medroe ? 'yes' : 'no', npl_ok: z.gross_npl <= z.class_npl ? 'yes' : 'no' });
const noisy = z => ({ ...z, roes: z.roes.map(v => G(v, .5)), medroe: G(z.medroe, .5), car: Math.max(11.01, G(z.car, .2)), promoter_fall: z.promoter_fall ? Math.max(0, G(z.promoter_fall, .3)) : 0, turnover_avg: z.turnover_avg * Math.exp(G(0, .2)), free_float: G(z.free_float, 2),
  eps_ttm: z.eps_ttm * G(1, .03), bvps: z.bvps * G(1, .03), median_pe: z.median_pe * G(1, .1), median_pb: z.median_pb * G(1, .1), concentration: G(z.concentration, 3), loan_cagr: G(z.loan_cagr, 1), system_cagr: G(z.system_cagr, .5), deposit_cagr: G(z.deposit_cagr, 1),
  gross_npl: G(z.gross_npl, .2), class_npl: G(z.class_npl, .2), adj_npl: G(z.adj_npl, .2), adj_npl_prev: G(z.adj_npl_prev, .2), div_payout: z.div_payout.map(v => G(v, 5)) });
const B = t => t >= 85 ? 4 : t >= 70 ? 3 : t >= 55 ? 2 : t >= 45 ? 1 : 0; let d2 = 0, n = 0, ch = 0, big = 0, tot = [], near = 0, nearCh = 0, order = 0, pairs = 0, prev = null;
for (let i = 0; i < 4000; i++) { const z = draw(), a = score(z).total; if (score(z).missingParts.length) throw score(z).missingParts; tot.push(a); let first = null;
  for (let j = 0; j < 25; j++) { const b = score(noisy(z)).total; if (j === 0) first = b; d2 += (b - a) ** 2; n++; if (B(a) !== B(b)) ch++; if (Math.abs(b - a) >= 5) big++; if (Math.min(...[45, 55, 70, 85].map(q => Math.abs(a - q))) <= 3) { near++; if (B(a) !== B(b)) nearCh++; } }
  if (prev && Math.abs(prev[0] - a) >= 1 && Math.abs(prev[0] - a) <= 5) { pairs++; if ((prev[0] - a) * (prev[1] - first) <= 0) order++; } prev = [a, first]; }
tot.sort((a, b) => a - b); P(`  invented banks score ${tot[200]} to ${tot[3800]} (middle 90%), middle ${tot[2000]}`);
P(`  typical error of a total: ${Math.sqrt(d2 / n).toFixed(1)} points; off by 5 or more in ${(100 * big / n).toFixed(0)}%; lands in another band in ${(100 * ch / n).toFixed(0)}%, and in ${(100 * nearCh / near).toFixed(0)}% when the true total is within 3 points of a line`);
P(`  two banks 1 to 5 points apart: measured again, they tie or change places in ${(100 * order / pairs).toFixed(0)}%`);
P('\n6. Two careful graders, same company, different judgement calls');
line('Generous: moat proven, sales explained, clean, reason given', S({ pledged: '', pledge_unverified: true }));
line('One step stricter on moat, audit note and dividend reason', S({ pledged: '', pledge_unverified: true, moat: 5, audit: 'emphasis', div_source: 'partly' }));
line('Also: promoter sales called repeated and unexplained', S({ pledged: '', pledge_unverified: true, moat: 5, audit: 'emphasis', div_source: 'partly', repeated_selling: true }));
P('\n7. A company where nothing can be verified');
const st = {}; ['roe', 'capital', 'earnings', 'promoter', 'audit', 'board', 'turnover', 'float', 'pe', 'pb', 'moat', 'concentration', 'growth', 'eps', 'div_record', 'div_source'].forEach(k => st[k] = 'unverified');
{ const r = E.scoreCompany({ sector: 'commercial', status: st }); P('  no figures at all, every part marked unverified: total ' + r.total + ', evidence grade ' + r.grade + ', most allowed ' + r.ceiling);
  const q = S({ status: st }); P('  perfect figures, every part unverified:         total ' + q.total + ', evidence grade ' + q.grade + ', most allowed ' + q.ceiling); }
P('\n8. What separated the 24 banks of August 2021 (public file, old measurable core)');
const rows = fs.readFileSync(path.join(__dirname, 'bank-score-test-2021.csv'), 'utf8').trim().split(/\r?\n/).filter(l => l[0] !== '#').slice(1).map(l => l.replace(/"[^"]*"/g, '').split(',')), col = i => rows.map(r => +r[i]);
const mean = a => a.reduce((x, y) => x + y) / a.length, cov = (a, b) => { const m = mean(a), k = mean(b); return mean(a.map((v, i) => (v - m) * (b[i] - k))); }, sum = rows.map(r => +r[2] + +r[3] + +r[4] + +r[5]);
[['Financial strength', 2, 20], ['Liquidity', 3, 10], ['Valuation', 4, 15], ['Growth', 5, 15]].forEach(([n, i, m]) => P('  ' + pad(n + ' (' + m + ' points)', 32) + pad('on paper ' + Math.round(100 * m / 60) + '%', 15) + pad('in fact ' + Math.round(100 * cov(col(i), sum) / cov(sum, sum)) + '% of the differences', 34) + 'range ' + Math.min(...col(i)) + ' to ' + Math.max(...col(i))));
