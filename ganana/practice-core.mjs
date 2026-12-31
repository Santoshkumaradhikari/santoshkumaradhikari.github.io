// Original, reproducible educational exercises. No borrowed exam questions.
export const SOURCES=Object.freeze({
 algebra:['OpenStax College Algebra 2e §4.1 (linear functions)','https://openstax.org/books/college-algebra-2e/pages/4-1-linear-functions'],
 percent:['OpenStax Prealgebra 2e §6.1 (percent)','https://openstax.org/books/prealgebra-2e/pages/6-1-understand-percent'],
 geometry:['OpenStax Prealgebra 2e appendix C (geometric formulas)','https://openstax.org/books/prealgebra-2e/pages/c-geometric-formulas'],
 equations:['OpenStax College Algebra, ch. 2 concepts','https://openstax.org/books/college-algebra/pages/2-key-concepts'],
 stats:['OpenStax Introductory Statistics, ch. 2 terms','https://openstax.org/books/introductory-statistics/pages/2-key-terms'],
 probability:['OpenStax Introductory Statistics 2e §4.2','https://openstax.org/books/introductory-statistics-2e/pages/4-2-mean-or-expected-value-and-standard-deviation'],
 power:['OpenStax College Physics 2e §7.7','https://openstax.org/books/college-physics-2e/pages/7-7-power'],
 electricity:['OpenStax University Physics vol. 2 ch. 9 summary','https://openstax.org/books/university-physics-volume-2/pages/9-summary'],
 pressure:['OpenStax College Physics 2e §11.3','https://openstax.org/books/college-physics-2e/pages/11-3-pressure'],
 density:['OpenStax College Physics 2e ch. 11 summary','https://openstax.org/books/college-physics-2e/pages/11-section-summary'],
 torque:['OpenStax College Physics 2e §9.2','https://openstax.org/books/college-physics-2e/pages/9-2-the-second-condition-for-equilibrium'],
 si:['BIPM SI Brochure, 9th edition','https://www.bipm.org/en/publications/si-brochure'],
 physics:['OpenStax University Physics vol. 1 ch. 7 summary','https://openstax.org/books/university-physics-volume-1/pages/7-summary'],
 census:['Nepal National Population and Housing Census 2021, national report, key results','https://censusnepal.cbs.gov.np/results/files/result-folder/National%20Report_English.pdf#page=16'],
 heritage:['UNESCO World Heritage: Kathmandu Valley','https://whc.unesco.org/en/list/121'],
 lumbini:['UNESCO World Heritage: Lumbini','https://whc.unesco.org/en/list/666'],
 un:['United Nations Treaty Series: Nepal membership, 14 December 1955','https://treaties.un.org/doc/source/docs/nepal.pdf#page=2'],
 mountains:['Nepal Ministry of Foreign Affairs, 2026 keynote address','https://www.mofa.gov.np/content/1859/keynote-address-by-hon--mr-shisir-khanal-/'],
});
// Mulberry32: seeded pseudorandom generator for repeatable practice only.
export function rng(seed){if(!Number.isInteger(seed)||seed<0||seed>0xffffffff)throw Error('Seed must be a whole number from 0 to 4294967295.');let state=seed>>>0;return()=>{let t=state=(state+0x6D2B79F5)>>>0;t=Math.imul(t^(t>>>15),t|1);t^=t+Math.imul(t^(t>>>7),t|61);return((t^(t>>>14))>>>0)/4294967296}}
const int=(r,a,b)=>a+Math.floor(r()*(b-a+1));
const shuffle=(r,list)=>{let out=[...list];for(let i=out.length-1;i>0;i--){const j=int(r,0,i);[out[i],out[j]]=[out[j],out[i]]}return out};
const fmt=n=>Number.isInteger(n)?String(n):String(Number(n.toFixed(6)));
export const templates={
 linear:r=>{let a=int(r,2,10),x=int(r,2,15),b=int(r,1,20),c=a*x+b;return {q:`Solve ${a}x + ${b} = ${c}.`,v:x,unit:'',params:{a,x,b,c},ex:`Subtract ${b} from both sides, then divide by ${a}: (${c} − ${b}) ÷ ${a} = ${x}.`,source:'equations'}},
 slope:r=>{let x=int(r,-5,5),y=int(r,-9,9),dx=int(r,1,8),m=int(r,2,7),dy=m*dx;return {q:`A line passes through (${x}, ${y}) and (${x+dx}, ${y+dy}). What is its slope?`,v:m,unit:'',params:{x,y,dx,dy},ex:`Change in y ÷ change in x = ${dy} ÷ ${dx} = ${m}.`,source:'algebra'}},
 evaluate:r=>{let m=int(r,2,9),b=int(r,-8,8),x=int(r,2,11),v=m*x+b;return {q:`For f(x) = ${m}x ${b<0?'−':'+'} ${Math.abs(b)}, find f(${x}).`,v,unit:'',params:{m,b,x},ex:`Substitute x = ${x}: ${m} × ${x} ${b<0?'−':'+'} ${Math.abs(b)} = ${v}.`,source:'algebra'}},
 percent:r=>{let original=int(r,4,40)*100,rate=int(r,2,25),v=original*rate/100;return {q:`What is ${rate}% of ${original}?`,v,unit:'',params:{original,rate},ex:`Percent means per hundred: ${original} × ${rate}/100 = ${v}.`,source:'percent'}},
 mean:r=>{let m=int(r,8,60),d=int(r,1,7),v=m;return {q:`Find the arithmetic mean of ${m-d}, ${m}, ${m+d}.`,v,unit:'',params:{a:[m-d,m,m+d]},ex:`Sum = ${3*m}; divide by 3 observations = ${v}.`,source:'stats'}},
 variance:r=>{let m=int(r,8,60),d=int(r,1,8),v=d*d;return {q:`Find the sample variance (denominator n − 1) of ${m-d}, ${m}, ${m+d}.`,v,unit:'',params:{a:[m-d,m,m+d]},ex:`Mean = ${m}. Squared deviations sum to ${2*d*d}; divide by 3 − 1 to obtain ${v}.`,source:'stats'}},
 median:r=>{let m=int(r,8,60),d=int(r,1,7);return {q:`Find the median of ${m+d*3}, ${m-d}, ${m}, ${m-d*2}, ${m+d}.`,v:m,unit:'',params:{a:[m+d*3,m-d,m,m-d*2,m+d]},ex:`Sort the five values: ${[m-d*2,m-d,m,m+d,m+d*3].join(', ')}. The third value is ${m}.`,source:'stats'}},
 expectation:r=>{let a=int(r,2,15)*2,b=a+int(r,1,14)*2,v=(a+b)/2;return {q:`A random outcome pays ${a} points with probability 0.5 and ${b} points with probability 0.5. What is the expected payoff?`,v,unit:'points',params:{a,b},ex:`Probability-weighted total = 0.5 × ${a} + 0.5 × ${b} = ${v} points.`,source:'probability'}},
 power:r=>{let t=int(r,2,30),v=int(r,10,120),e=t*v;return {q:`A device transfers ${e} J in ${t} s at a constant rate. Find the power.`,v,unit:'W',params:{e,t},ex:`Power = energy ÷ time = ${e}/${t} = ${v} W.`,source:'power'}},
 resistance:r=>{let i=int(r,1,8),v=int(r,2,15),u=i*v;return {q:`An ideal ohmic resistor carries ${i} A with ${u} V across it. Find its resistance.`,v,unit:'Ω',params:{u,i},ex:`Ohm’s law: R = V/I = ${u}/${i} = ${v} Ω.`,source:'electricity'}},
 electricpower:r=>{let u=int(r,3,24),i=int(r,1,10),v=u*i;return {q:`A steady DC load draws ${i} A at ${u} V. What is its electrical power?`,v,unit:'W',params:{u,i},ex:`DC power P = VI = ${u} × ${i} = ${v} W.`,source:'electricity'}},
 kinetic:r=>{let mass=int(r,1,8)*2,speed=int(r,2,10),v=mass*speed*speed/2;return {q:`A ${mass} kg object moves at ${speed} m/s (non-relativistic). What is its kinetic energy?`,v,unit:'J',params:{mass,speed},ex:`½mv² = 0.5 × ${mass} × ${speed}² = ${v} J.`,source:'physics'}},
 density:r=>{let volume=int(r,2,9),v=int(r,2,15)*100,mass=volume*v;return {q:`A homogeneous sample has mass ${mass} kg and volume ${volume} m³. Find density.`,v,unit:'kg/m³',params:{mass,volume},ex:`Density = mass/volume = ${mass}/${volume} = ${v} kg/m³.`,source:'density'}},
 pressure:r=>{let area=int(r,1,10),v=int(r,2,15)*100,force=area*v;return {q:`A uniform perpendicular force of ${force} N acts on an area of ${area} m². Find the average pressure.`,v,unit:'Pa',params:{area,force},ex:`Pressure = perpendicular force/area = ${force}/${area} = ${v} Pa.`,source:'pressure'}},
 torque:r=>{let arm=int(r,1,8),force=int(r,10,80),v=arm*force;return {q:`A ${force} N force acts perpendicular to a rigid lever at ${arm} m from its pivot. Find the torque magnitude.`,v,unit:'N·m',params:{arm,force},ex:`Torque magnitude = rF sin 90° = ${arm} × ${force} = ${v} N·m. This is only an idealised mechanics exercise.`,source:'torque'}},
 prefix:r=>{let k=int(r,1,40),v=k*1000;return {q:`Express ${k} km in metres.`,v,unit:'m',params:{k},ex:`The SI prefix kilo means 10³; ${k} × 1000 = ${v} m.`,source:'si'}},
 area:r=>{let l=int(r,2,15),w=int(r,2,12),v=l*w;return {q:`An ideal rectangular floor measures ${l} m by ${w} m. What is its area, ignoring openings?`,v,unit:'m²',params:{l,w},ex:`Rectangular area = length × width = ${l} × ${w} = ${v} m².`,source:'geometry'}},
 volume:r=>{let l=int(r,2,10),w=int(r,2,7),h=int(r,1,5),v=l*w*h;return {q:`Find the geometric volume of an ideal rectangular box ${l} m long, ${w} m wide and ${h} m high.`,v,unit:'m³',params:{l,w,h},ex:`Volume = length × width × height = ${l} × ${w} × ${h} = ${v} m³. No design or material wastage is included.`,source:'geometry'}},
};
const gk=[
 ['What was Nepal’s recorded population on the 2021 census day?','29,164,578',['26,494,504','31,000,000','27,500,000'],'The national report counts 29,164,578 people on 25 November 2021; this is not a current population estimate.','census'],
 ['What was the reported total population in Nepal’s 2011 census?','26,494,504',['29,164,578','25,000,000','24,000,000'],'The 2021 national report compares its total with 26,494,504 in 2011.','census'],
 ['What population density did the 2021 Nepal census report?','198 people/km²',['95 people/km²','298 people/km²','150 people/km²'],'The report gives a national density of 198 persons per square kilometre.','census'],
 ['What average household size was reported in Nepal’s 2021 census?','4.37 persons',['4.88 persons','5.75 persons','3.20 persons'],'The national report states 4.37 for 2021, against 4.88 for 2011.','census'],
 ['How many districts did the Nepal 2021 census describe?','77',['75','76','80'],'The national report’s key results describe 77 districts.','census'],
 ['Which district had the lowest population in the 2021 census?','Manang',['Kathmandu','Kaski','Chitwan'],'The national report records Manang at 5,658 inhabitants in 2021.','census'],
 ['Which UNESCO World Heritage property comprises seven monument zones?','Kathmandu Valley',['Lumbini','Chitwan National Park','Sagarmatha National Park'],'UNESCO describes seven monument areas in the Kathmandu Valley property.','heritage'],
 ['Which site is inscribed by UNESCO as the birthplace of the Lord Buddha?','Lumbini',['Kathmandu Valley','Chitwan','Pokhara'],'UNESCO’s official property name identifies Lumbini as the birthplace.','lumbini'],
 ['When did Nepal become a member of the United Nations?','14 December 1955',['24 October 1945','25 November 2021','14 December 1965'],'UN General Assembly resolution 995 (X) admitted Nepal on 14 December 1955.','un'],
 ['According to Nepal’s Ministry of Foreign Affairs 2026 address, how many of the world’s fourteen highest mountains are in Nepal?','Eight',['Four','Ten','Fourteen'],'The cited 2026 address identifies eight of the fourteen highest mountains.','mountains']
];
export const TOPICS=Object.freeze({math:['linear','slope','evaluate','percent'],statistics:['mean','variance','median','expectation'],physics:['power','resistance','electricpower','kinetic'],engineering:['density','pressure','torque','prefix','area','volume'],nepal:gk.map((_,i)=>'gk'+i)});
export function question(id,r){
 if(/^gk\d+$/.test(id)){let item=gk[Number(id.slice(2))];if(!item)throw Error('Unknown question');let [q,c,wrong,ex,source]=item,options=shuffle(r,[c,...wrong]);return {id,q,options,correct:options.indexOf(c),ex,source}}
 if(!templates[id])throw Error('Unknown template');const p=templates[id](r),value=fmt(p.v);
 // Integer answers with distractors on both sides where possible.
 const delta=Math.max(1,Math.ceil(Math.abs(p.v)/8));
 const label=n=>fmt(n)+(p.unit?' '+p.unit:'');
 const allowed=p.v>=2*delta?[-2,-1,1,2,3]:[-1,1,2,3];
 const offsets=shuffle(r,allowed).slice(0,3);
 const options=shuffle(r,[label(p.v),...offsets.map(k=>label(p.v+k*delta))]);
 return {id,q:p.q,options,correct:options.indexOf(label(p.v)),ex:p.ex,source:p.source,params:p.params,answer:value};
}
export function makeSession(topic,count,seed){
 if(!['mixed',...Object.keys(TOPICS)].includes(topic)||![5,10,15,20].includes(count))throw Error('Choose a topic and supported question count.');
 if(topic==='nepal'&&count>gk.length)throw Error('Nepal knowledge has 10 questions; select 5 or 10.');
 const r=rng(seed),pool=topic==='mixed'?Object.values(TOPICS).flat():TOPICS[topic],out=[],seen=new Set();
 for(let rounds=0;out.length<count&&rounds<100;rounds++){
  for(const id of shuffle(r,pool)){let q=question(id,r);if(seen.has(q.q))continue;seen.add(q.q);out.push(q);if(out.length===count)break}
 }
 if(out.length!==count)throw Error('Cannot generate enough distinct questions. Choose fewer.');return out;
}
export function summarize(questions,answers){if(questions.length!==answers.length||answers.some(x=>x!==null&&(!Number.isInteger(x)||x<0||x>3)))throw Error('Invalid responses');const correct=answers.filter((x,i)=>x===questions[i].correct).length,skipped=answers.filter(x=>x===null).length;return {total:questions.length,correct,incorrect:questions.length-correct-skipped,skipped,percent:correct/questions.length*100}}
