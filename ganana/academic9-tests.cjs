const A=require('node:assert/strict'),T=require('./toolkit.js'),G=require('./graph-core.js');let n=0;
const c=(id,...args)=>T.calculate(id,args).map(x=>x.value),eq=(a,b)=>{A.deepEqual(a,b);n++},near=(a,b)=>{A.ok(Math.abs(a-b)<=1e-9*Math.max(1,Math.abs(b)),a+' ≉ '+b);n++},bad=f=>{A.throws(f);n++};
eq(T.tools.length,197);
let m=c('emi-sip-compare',1200,0,12,0);eq(m,[100,1200,0,1200,1200,0]);let neg=c('emi-sip-compare',1200,0,12,-20);A.ok(neg[4]<1200);n++;
eq(c('debt-snowball',100,0,20,50,0,10,0,0,0,30),[5,0,0,5,0,0]);bad(()=>c('debt-snowball',100,10,20,50,0,10,0,0,0,29));let ds=c('debt-snowball',1000,24,1,0,0,0,0,0,0,1);eq(ds[0],'Not paid after 1200 months');A.ok(ds[2]>1000);n++;
near(c('lease-scenario',25000,3000,12000,36,1800,30,300)[2],11800/36+30);bad(()=>c('lease-scenario',100,10,100,12,0,0,0));
let b=c('biweekly-mortgage',1200,0,1);eq(b.slice(0,3),[100,50,24]);near(b[5],0);
eq(c('home-budget',1000,0,1,3000,0,20),[12000,15000,15000,3000,12000]);eq(c('home-budget',1000,0,1,3000,0,100)[2],3000);bad(()=>c('home-budget',100,0,1,100,101,20));
near(c('credit-interest-days',2000,24,30,'365')[0],39.45205479452055);bad(()=>c('credit-interest-days',100,10,30,'1'));
eq(c('remittance-compare',500,5,190,2,188),[94050,93624,426,'A']);bad(()=>c('remittance-compare',10,11,1,0,1));
eq(c('rebate-vs-rate',1200,120,0,0,12,0,0),[90,100,1080,1200,-120]);bad(()=>c('rebate-vs-rate',100,100,0,0,12,0,0));
near(c('construction-loan-interest',1200,12,12)[3],78);near(c('parcel-weight',40,30,20,4,5000,2)[0],4.8);
eq(c('gpa-scale',3,4),[75]);bad(()=>c('gpa-scale',5,4));eq(c('mechanical-energy',2,3,4,10,20,1),[9,80,10,99]);
eq(c('linear-equation',0,2,2),['All real numbers']);eq(c('linear-equation',0,2,3),['No solution']);eq(c('linear-equation',2,3,11),[4]);eq(c('linear-system',2,1,5,1,-1,1),[2,1,0,0]);bad(()=>c('linear-system',1,2,3,2,4,6));
eq(c('sqrt-real',0),[0,0]);eq(c('sqrt-real',144),[12,-12]);bad(()=>c('sqrt-real',-1));
eq(c('mean-z-test',52,50,10,100,'0.05')[2],'Reject null mean');eq(c('mean-z-test',50,50,10,100,'0.05')[2],'Do not reject null mean');
eq(c('carbon-scenario',100,.2,2),[40,.04]);eq(c('raid-capacity','RAID 6',6,2).slice(0,2),[12,8]);bad(()=>c('raid-capacity','RAID 10',5,2));eq(c('advertising-cpm',100,40000),[2.5,.0025]);near(c('cloud-cost',100,.1,10,.02,20,.08,0)[3],11.8);
function p(type,props={}){return G.validate({type,a:0,b:1,c:0,d:0,xmin:-5,xmax:5,ymin:-10,ymax:26,...props});}
for(let x=-500;x<=500;x++){near(G.value(p('polynomial'),x/100),(x/100)**2);}
let s=G.sample(p('polynomial'));eq(s.rows.length,401);near(s.rows[0].y,25);near(s.rows[200].y,0);near(s.rows[400].y,25);eq(s.segments.length,1);
let r=p('reciprocal',{a:1,b:.013});s=G.sample(r);eq(s.segments.length,2);A.ok(s.segments[0].at(-1).x<r.b&&s.segments[1][0].x>r.b);n++;eq(G.value(r,r.b),null);
for(let v of G.plotSegments(r,s.segments)){A.ok(v.every(Number.isFinite)&&v[0]>=60-1e-6&&v[0]<=740+1e-6&&v[1]>=40-1e-6&&v[1]<=340+1e-6&&v[2]>=60-1e-6&&v[2]<=740+1e-6&&v[3]>=40-1e-6&&v[3]<=340+1e-6);n++;}
eq(G.value(p('logarithm',{a:1}),0),null);near(G.value(p('logarithm',{a:1}),Math.E),1);near(G.value(p('sine',{a:1}),Math.PI/2),1);near(G.value(p('cosine',{a:1}),Math.PI),-1);near(G.value(p('exponential',{a:1}),1),Math.E);bad(()=>p('sine',{b:1000}));bad(()=>p('polynomial',{xmin:2,xmax:1}));bad(()=>p('polynomial',{a:'alert(1)'}));bad(()=>p('logarithm',{b:0}));
console.log(n+' new academic calculation/graph checks passed');
