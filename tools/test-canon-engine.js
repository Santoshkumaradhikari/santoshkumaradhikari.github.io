#!/usr/bin/env node
/* Runs the published Canon Score 1.6.0 test cases against the website's
   JavaScript engine (investors-canon/js/canon-engine.js):
       node tools/test-canon-engine.js
   Every case must give the same answer as the Python reference calculation. */
var path = require('path'), fs = require('fs');
var E = require(path.join(__dirname, '..', 'investors-canon', 'js', 'canon-engine.js'));
var cases = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'investors-canon', 'data', 'canon-score-test-cases-v1.6.0.json'), 'utf8')).cases;
var bad = 0;
cases.forEach(function (c) {
  var got = E[c.function](c.inputs);
  var ok = JSON.stringify(got) === JSON.stringify(c.expected);
  if (!ok) { bad++; console.log('FAIL', c.id, c.function, 'expected', JSON.stringify(c.expected), 'got', JSON.stringify(got)); }
});
/* whole-company check added 1 Dec 2026: "pledging not verified" keeps its own limit of 4 of 6 (spec 1.6.0);
   the generic middle-row cap of 2 must not be applied on top of it */
var pu = E.scoreCompany({ sector: Object.keys(E.CLASSES)[0], promoter_fall: 0, pledge_unverified: true })
  .parts.filter(function (p) { return p.key === 'promoter'; })[0];
if (!pu || pu.pts !== 4 || !pu.flagged) { bad++; console.log('FAIL pledge-unverified: expected 4 and flagged, got', JSON.stringify(pu)); }
console.log((cases.length - bad) + ' of ' + cases.length + ' cases pass, plus the pledging check');
process.exit(bad ? 1 : 0);
