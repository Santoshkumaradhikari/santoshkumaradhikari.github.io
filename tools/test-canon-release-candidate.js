/* Candidate regression, deterministic company bound checks, historical input replay. */
const E=require('../investors-canon/js/canon-engine-v1.6.1-rc1.js'),O=require('../investors-canon/js/canon-engine.js');
const assert=require('node:assert/strict');
const C=require('../investors-canon/data/canon-score-test-cases-v1.6.0.json').cases;
for(const c of C)assert.deepEqual(E[c.function](c.inputs),c.expected,c.id);
console.log('Candidate JavaScript original cases: '+C.length+'/'+C.length);
let seed=173n;const rand=()=>{seed=(seed*1664525n+1013904223n)%4294967296n;return Number(seed)/4294967296}; 
for(let i=0;i<2000;i++){
 let sector=Object.keys(E.CLASSES)[Math.floor(rand()*Object.keys(E.CLASSES).length)];
 let x={sector,roes:[10,20,30],car:rand()*20,tier1:rand()*15,cet1:rand()*10,profits:[1,2,3,4,5,6],promoter_fall:rand()*10,pledged:rand()*100,independents:1,legal_min:1,free_float:rand()*100,turnover_avg:1e7*rand(),turnover_median:1e7*rand(),days_traded:100*rand(),price:50,eps_ttm:5,bvps:35,median_pe:10,median_pb:1,peers_pe:10,peers_pb:10,roe_ge_median:'yes',npl_ok:'yes',cash_conversion:0.8,moat:[0,2,5,8][i%4],concentration:rand()*100,eps_series:[10,11,12,13,14,15],div_cash:[true,true,true,true,true],div_payout:[30,40,50,60,70],div_source:'genuine',fraud:i%100===0,solvency:rand()*200,solvency_official:true,de:rand()*3,cover:rand()*5};
 let r=E.scoreCompany(x);
 assert.ok(Number.isInteger(r.raw)&&r.raw>=0&&r.raw<=100&&r.bq<=75&&r.sa<=25&&r.parts.every(p=>p.pts>=0&&p.pts<=p.max));
 if(r.capReasons.length&&r.total!==null)assert.ok(r.total<=54);
 if(x.fraud)assert.equal(r.total,null);
}
console.log('2,000 deterministic whole-company bounds/hard-cap cases passed');
for(let company of ['ebl','chcl']){
 let d=require('../investors-canon/data/real-example-'+company+'.json'),a=O.scoreCompany(d.inputs),b=E.scoreCompany(d.inputs);
 console.log(company, 'original', a.raw,a.total,a.grade,'candidate',b.raw,b.total,b.grade,'changed parts',b.parts.filter(p=>a.parts.find(q=>q.key===p.key).pts!==p.pts).map(p=>[p.key,a.parts.find(q=>q.key===p.key).pts,p.pts]));
}

/* the current candidate, 1.6.1-rc3, and the Record 2 freeze script */
require('./test-canon-rc3.js');
for(const f of ['test-canon-rc3-reference.py','test-record-2-freeze.py']){
 const run=require('child_process').spawnSync('python3',[__dirname+'/'+f],{encoding:'utf8'});
 process.stdout.write(run.stdout||'');if(run.status){process.stderr.write(run.stderr||'');process.exit(1)}
}
