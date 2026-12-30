'use strict';
const A=require('node:assert/strict'), T=require('./toolkit.js'), G=require('./land-core.js'), D=require('./digital-core.js'), P=require('./document-core.js'), proj4=require('./proj4-2.15.0.js');
let checks=0;
const eq=(a,b)=>{A.deepEqual(a,b);checks++}, near=(a,b,e=1e-8)=>{A.ok(Math.abs(a-b)<=e*Math.max(1,Math.abs(b)),a+' ≉ '+b);checks++}, fail=f=>{A.throws(f);checks++};
const c=(id,...args)=>T.calculate(id,args).map(x=>x.value);
async function run(){
for(let t of T.tools){let v=t.fields.map(x=>x.value),r=T.calculate(t.id,v);A.ok(r.length>0&&r.every(x=>typeof x.value!=='number'||Number.isFinite(x.value)));checks++;let i=t.fields.findIndex(x=>!x.values);if(i>=0){let b=[...v];b[i]='';fail(()=>T.calculate(t.id,b));b[i]=Infinity;fail(()=>T.calculate(t.id,b));b[i]=t.fields[i].min-1;fail(()=>T.calculate(t.id,b));}}
near(T.areaUnits.ropani/T.areaUnits['ft²'],5476);near(T.areaUnits.bigha/T.areaUnits['ft²'],72900);near(T.areaUnits.ropani/T.areaUnits.aana,16);near(T.areaUnits.bigha/T.areaUnits.dhur,400);
near(c('land-price',4,'aana',100000,'aana')[0],400000);near(c('triangle',3,4,5)[0],6);fail(()=>c('triangle',1,1,3));near(c('right-triangle',3,4)[0],5);near(c('rectangle',3,4)[0],12);near(c('four-sides',10,15,10,15)[0],150);fail(()=>c('four-sides',1,1,1,4));
near(c('slope',3,4)[0],400/3);near(c('circle',1)[2],Math.PI);near(c('temperature',32,'F')[0],0);fail(()=>c('temperature',-274,'C'));
near(c('drainage',.65,115,15)[0],.65*115*15/360);near(c('hydro',2,20,85)[0],9.80665*40);near(c('electric',12,6)[0],2);near(c('steel',12,12,10,7850)[1],Math.PI*.012**2/4*120*7850);fail(()=>c('brick',2,3,7,230,75,10,5));fail(()=>c('far',100,200,300));
near(c('loan',1200,0,12)[0],100);near(c('loan',100000,12,12)[0],8884.878867834);near(c('compound',100,10,2,1)[0],121);near(c('sip',100,0,12,0)[0],1200);near(c('vat',113,13,'Tax inclusive')[0],100);near(c('profit',80,100)[1],20);near(c('profit',80,100)[2],25);fail(()=>c('breakeven',1,10,10));near(c('rental',100000,1000,2000)[2],10);
near(c('bond',1000,8,8,5,2)[0],1000);fail(()=>c('bond',1000,8,8,5.25,2));near(c('wacc',100,100,10,5,20)[0],7);near(c('payoff',1000,0,100,0)[0],10);fail(()=>c('payoff',1000,120,10,0));near(c('bmi',70,175)[0],70/1.75**2);near(c('gfr',1,45,'Male')[0],142*Math.max(1/.9,1)**-1.2*.9938**45);near(c('binomial',2,1,.5)[0],.5);eq(c('gcd-lcm',24,36),['12','72']);
let g=G.measure([[0,0],[0,1]],'Open path');near(g.distance,111319.49079327357);near(g.bearing,90);near(g.midpoint[1],.5);let m=G.measure([[0,0],[0,.001],[.001,.001],[.001,0]],'Closed parcel');near(m.area,12309.072079001264);near(G.planar([[0,0],[3,0],[3,4],[0,4]]).area,12);eq(G.planar([[0,0],[3,0],[3,4],[0,4]]).perimeter,14);fail(()=>G.planar([[0,0],[3,4],[3,0],[0,4]]));fail(()=>G.parse('91,0'));fail(()=>G.measure([[0,0],[0,1],[1,1]],'Closed parcel'));near(G.measure([[27.7,85.3]],'Radius circle',100).area,Math.PI*100**2,.0003);
for(let lat of [26,27.7172,28,30])for(let lon of [80.2,82.1,84.3,85.324,87.2]){let z=Math.floor((lon+180)/6)+1,def='+proj=utm +zone='+z+' +datum=WGS84 +units=m +no_defs',p=proj4('EPSG:4326',def,[lon,lat]),r=proj4(def,'EPSG:4326',p);near(r[0],lon,1e-10);near(r[1],lat,1e-10)}
eq(P.ranges('3,1-2',5),[2,0,1]);eq(P.ranges('',3),[0,1,2]);fail(()=>P.ranges('1,1',4));fail(()=>P.ranges('0',3));fail(()=>P.ranges('1-4',3));fail(()=>P.ranges('',3,false));eq(P.fit(100,50,200,200,'Contain (no distortion)'),{x:0,y:50,w:200,h:100});eq(P.fit(100,50,200,200,'Cover (centre crop)'),{x:-100,y:0,w:400,h:200});
eq(D.parseCsv('a,b\n"1,2","x""y"'),[['a','b'],['1,2','x"y']]);eq(D.parseCsv('a,b\r\n"one\nline",2'),[['a','b'],['one\nline','2']]);fail(()=>D.parseCsv('"oops'));fail(()=>D.parseCsv('"a"x'));eq(D.words('१२३४५६७८'),'one crore twenty-three lakh forty-five thousand six hundred seventy-eight');eq(D.words('0'),'zero');eq(D.words('-100000'),'minus one lakh');eq(D.parseBase('ff',16),255n);fail(()=>D.parseBase('2',2));near(D.irr([-1000,1100],.1).irrPercentPerPeriod,10);eq(D.irr([-100,230,-132],.1).irr,null);near(D.stats([1,2,3]).sampleSD,1);eq(await D.run('nepali','0123456789'),'०१२३४५६७८९');eq(await D.run('western','१२३'),'123');eq(await D.run('b64-decode',await D.run('b64-encode','नमस्ते 🌏')),'नमस्ते 🌏');eq(await D.run('sha256','abc'),'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad');eq(await D.run('csv-tsv','a,b\n1,2'),'a\tb\n1\t2');eq(JSON.parse(await D.run('grades','3.5,3\n3,4')).weightedGPA,22.5/7);
let a=D.random(128,'abcdef012345');eq(a.length,128);A.ok(/^[a-f0-9]+$/.test(a));checks++;
// Seeded independent consistency tests over varied parcel/survey and financial inputs.
let seed=9;let rnd=()=>((seed=(1664525*seed+1013904223)>>>0)/2**32);
for(let i=0;i<150;i++){let a=1+rnd()*100,b=1+rnd()*100;near(G.planar([[0,0],[a,0],[a,b],[0,b]]).area,a*b);let p=100+rnd()*1e5,r=rnd()*20,n=1+Math.floor(rnd()*240),j=r/1200;near(c('loan',p,r,n)[0],p*j/(1-Math.pow(1+j,-n)),1e-7);let x=100+rnd()*100,y=100+rnd()*100;near(c('rectangle',x,y)[2],2*(x+y));}
near(c('surface-area','Rectangular box',2,3,4)[0],52);near(c('surface-area','Sphere',2,3,4)[0],16*Math.PI);
near(c('map-scale',5,100,25)[0],5);near(c('map-scale',5,100,25)[1],25);near(c('excavation',10,2,1,1.5,25)[0],22.5);
near(c('aggregate',40,100,1600,5)[0],4.2);near(c('board-foot',2,6,8,10)[0],80);
near(c('tank','Rectangular',2,1.5,1.8,1.2)[0],5400);fail(()=>c('tank','Rectangular',2,1.5,1.8,2));
near(c('tire',205,55,16,205,55,16)[2],0);near(c('heat-unit',3600,'BTU/h')[0],1055.05585262);
near(c('levelling',100,1.5,1.2)[1],100.3);near(c('power-three-phase',400,1,1)[1],400*Math.sqrt(3)/1000);near(c('resistor-series',10,10,10)[1],10/3);
near(c('loan-eligibility',100,0,12)[0],1200);near(c('refinance',1200,0,12,0,12,10)[3],-10);
near(c('rent-v-buy',1200,0,0,12,100,0,1)[0],1200);near(c('rent-v-buy',1200,0,0,12,100,0,1)[1],1200);
near(c('apr',1200,0,100,12)[1],0);fail(()=>c('apr',100,100,10,12));
near(c('debt-consolidation',100,0,10,200,0,10,0,10,7)[4],-7);
near(c('annuity-pv',100,0,12)[0],1200);near(c('retirement-fund',100,1300,0,1)[0],100);
near(c('real-return',10,5)[0],(1.1/1.05-1)*100);near(c('salary-hike',100,115,12)[2],180);
near(c('gratuity-scenario',100,2,.5,20)[1],80);near(c('cgt-scenario',150,100,10,10)[1],4);near(c('cgt-scenario',90,100,0,10)[1],0);
near(c('dividend',100,5,20)[0],5);eq(c('valuation',100,0,-1).slice(0,2),['Not meaningful','Not meaningful']);
near(c('dcf',10,10,5)[0],200);fail(()=>c('dcf',10,5,5));near(c('sales-growth',100,121,2)[1],10);
near(c('education-mcq',35,10,5,2,.5)[0],65);near(c('marks-needed',75,100,100,80)[0],85);
near(c('macro',2000,50,20,30)[0],250);fail(()=>c('macro',2000,50,50,30));near(c('met-energy',70,30,4)[0],147);near(c('protein-scenario',70,1.2)[0],84);
near(c('work-rate',6,4)[1],2.4);near(c('average-speed',60,1,120,2)[2],60);near(c('angles',180,'degrees')[1],Math.PI);
near(c('time-unit',1,'weeks')[3],7);near(c('volume-unit',1,'US gal')[0],3.785411784);
near(c('force',10,2,90)[1],196.133);near(c('poisson',3,0)[0],Math.exp(-3));near(c('geometric-probability',.3,3)[0],.147);
near(c('stat-two-proportions',55,100,40,100)[2],(.55-.4)/Math.sqrt(.475*.525*.02));fail(()=>c('stat-two-proportions',1,2,0,1));
near(c('odds',25)[1],1/3);near(c('matrix2',4,7,2,6)[0],10);fail(()=>c('matrix2',1,2,2,4));near(c('distance2',0,0,3,4)[0],5);near(c('percentage-of',500,125,20)[0],25);
eq(await D.run('line-numbers','a\nb'),'1: a\n2: b');eq(await D.run('remove-blank-lines','a\n \nb'),'a\nb');eq(await D.run('normalize','e\u0301','','NFC'),'é');eq(await D.run('slug','Hello World!'),'hello-world');
eq(JSON.parse(await D.run('url-info','https://example.org/a?x=1')).hostname,'example.org');
eq((await D.run('sha512','abc')).slice(0,16),'ddaf35a193617aba');eq(await D.run('hmac256','The quick brown fox jumps over the lazy dog','key'),'f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8');
let ht=await D.run('csv-html','a,b\n"<script>",x');A.ok(ht.includes('&lt;script&gt;')&&!ht.includes('<script>'));checks++;
eq(JSON.parse(await D.run('ipv4-subnet','192.168.1.10/24')).usableHostCount,254);eq(JSON.parse(await D.run('ipv4-subnet','10.0.0.0/31')).usableHostCount,2);eq(JSON.parse(await D.run('ipv4-subnet','10.0.0.1/32')).broadcast,null);eq(JSON.parse(await D.run('ipv4-subnet','0.0.0.0/0')).addressCount,4294967296);
near(JSON.parse(await D.run('color','#000','#fff')).contrastRatio,21);eq(JSON.parse(await D.run('color','#777777','#777777')).normalTextAA,false);
near(JSON.parse(await D.run('regression','1,2\n2,4\n3,6')).slope,2);
let amort=D.parseCsv(await D.run('amort-schedule','1200,0,12,0'));eq(amort.length,13);near(Number(amort[12][4]),0);
near(JSON.parse(await D.run('work-hours','22:00,06:00','','30')).netHours,7.5);
eq(JSON.parse(await D.run('median-mode','1,2,2,3')).modes,[2]);near(JSON.parse(await D.run('weighted-mean','75,2\n85,3')).weightedMean,81);
await A.rejects(()=>D.run('ipv4-subnet','256.0.0.1/8'));checks++;await A.rejects(()=>D.run('regression','1,2\n1,3'));checks++;
await A.rejects(()=>D.run('work-hours','09:00,10:00','','61'));checks++;
for(let i=0;i<100;i++){let a=rnd()*1000+1,b=rnd()*1000+1,p=rnd()*100;near(c('percentage-of',a,b,p)[0]*a/100,b);near(c('volume-unit',a,'m³')[0],a*1000);near(c('cgt-scenario',a,b,0,p)[1],Math.max(0,a-b)*p/100)}
console.log('PASS',checks,'checks across',T.tools.length,'calculator forms plus geometry, UTM, digital and document logic');
}
run().catch(e=>{console.error(e);process.exit(1)});
