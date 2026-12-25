'use strict';
(()=>{
const C=window.FlightCore,O=window.OffersCore,A=window.AIRPORTS,$=id=>document.getElementById(id),native=!!window.NepalFlightAndroid;
// Test cards show in the Android preview, or on the website only with ?cards=1, so visitors never meet them by accident.
if(!native&&new URLSearchParams(location.search).get('cards')!=='1')return;
window.NFFCards=true;
const el=(tag,text,cls)=>{const e=document.createElement(tag);if(text!==undefined)e.textContent=text;if(cls)e.className=cls;return e};
const money=n=>new Intl.NumberFormat('en-GB',{style:'currency',currency:'GBP',maximumFractionDigits:Number.isInteger(n)?0:2}).format(n);
const day=v=>new Date(v+'T00:00:00Z').toLocaleDateString('en-GB',{weekday:'short',day:'numeric',month:'short',timeZone:'UTC'});
const stopsText=n=>n===0?'Direct':n+' stop'+(n===1?'':'s');
let all=[],mode='best',shown=8,key='';const hide=new Set();
function logo(a){const box=el('span',undefined,'fc-logo'),n=[...a.name].reduce((h,c)=>(h*31+c.charCodeAt(0))%360,7);box.style.setProperty('--h',n);box.setAttribute('aria-hidden','true');const initials=a.name.split(/\s+/).slice(0,2).map(x=>x[0]).join('');box.textContent=initials;
 if(a.logo){const i=new Image();i.alt='';i.referrerPolicy='no-referrer';i.onload=()=>{box.classList.add('has-img');box.replaceChildren(i)};i.src=a.logo}return box}
function end(t,code,plus){const x=el('div',undefined,'fc-end'),b=el('strong',t);if(plus){const s=el('sup',(plus>0?'+':'')+plus);s.setAttribute('aria-label',plus>0?'arrives '+plus+' day'+(plus===1?'':'s')+' later':'arrives the day before');b.append(s)}x.append(b,el('span',code));return x}
function row(s,label){const r=el('div',undefined,'fc-leg');if(label)r.append(el('p',label+' · '+day(s.dep.date),'fc-label'));
 const g=el('div',undefined,'fc-times'),mid=el('div',undefined,'fc-mid'),line=el('div',undefined,'fc-line');for(let i=0;i<s.stops;i++)line.append(el('i'));
 mid.append(el('span',s.minutes===null?'Duration unknown':C.duration(s.minutes)),line,el('span',stopsText(s.stops)+(s.layovers.length?' · '+s.layovers.map(l=>l.at).join(', '):''),s.stops?'':'fc-direct'));
 g.append(end(s.dep.time,s.from),mid,end(s.arr.time,s.to,s.days));r.append(g);return r}
function details(q){const d=el('details');d.append(el('summary','Flight details'));for(const s of q.slices){d.append(el('h5',s.from+' → '+s.to+' · '+day(s.dep.date)));s.segments.forEach((g,i)=>{if(i){const l=s.layovers[i-1];d.append(el('p',C.duration(l.minutes)+' wait in '+(A[l.at]?A[l.at][0]:l.at)+(l.change?' · change airport from '+l.change:'')+(l.minutes<90?' · short connection':''),'fc-wait'))}
  d.append(el('p',g.dep.time+' '+g.from+' → '+g.arr.time+' '+g.to+(g.minutes?' · '+C.duration(g.minutes):'')),el('small',g.airline.name+' '+g.flight+(g.operator?' · operated by '+g.operator:'')))})}
 d.append(el('p','Times are local to each airport.','hint'));return d}
function card(q,tags,s){const c=el('article',undefined,'fc-card'),head=el('div',undefined,'fc-head'),who=el('div',undefined,'fc-air');who.append(...q.airlines.slice(0,2).map(logo),el('b',q.airlines.map(a=>a.name).join(' + ')));head.append(who);
 const badges=el('div',undefined,'fc-tags');for(const t of tags)badges.append(el('span',t,'badge'));if(!q.live)badges.append(el('span','TEST','badge warn'));head.append(badges);
 c.append(head,...q.slices.map((x,i)=>row(x,q.slices.length>1?(i?'Return':'Outbound'):'Outbound')));
 const foot=el('div',undefined,'fc-foot'),left=el('div'),right=el('div',undefined,'fc-price');
 left.append(el('small',q.checked===null?'Bags: not stated':q.checked>0?'✓ Checked bag included':'No checked bag'));
 right.append(el('strong',money(q.price)),el('small',(q.live?'':'test price · ')+(s.adults===1?'1 adult':s.adults+' adults, total')));
 foot.append(left,right);c.append(foot,details(q));return c}
function filters(){return {stops:$('fcStops').value,price:Number($('fcPrice').value)>=Number($('fcPrice').max)?0:Number($('fcPrice').value),hours:Number($('fcHours').value)>=Number($('fcHours').max)?0:Number($('fcHours').value),depart:$('fcDepart').value,bag:$('fcBag').checked,hide}}
function draw(){const s=window.NFFGetSearch(),f=filters(),rows=O.filter(all,f);
 $('fcPriceOut').textContent=f.price?'up to '+money(f.price):'any';$('fcHoursOut').textContent=f.hours?'up to '+f.hours+'h each way':'any';
 const active=[f.stops!=='any',f.price,f.hours,f.depart!=='any',f.bag,hide.size].filter(Boolean).length;$('fcFilterCount').textContent=active?' ('+active+')':'';
 for(const [m,id] of [['best','fcBest'],['cheap','fcCheap'],['fast','fcFast']]){const top=O.sort(rows,m)[0],b=$(id);b.setAttribute('aria-pressed',String(m===mode));b.classList.toggle('on',m===mode);b.querySelector('small').textContent=top?money(top.price)+(top.minutes===null?'':' · '+C.duration(Math.round(top.minutes/top.slices.length))):'—'}
 $('fcCount').textContent=rows.length+' of '+all.length+' test flights'+(s.trip==='return'?' · times in the tabs are the average each way':'');
 const list=$('fcList');list.replaceChildren();
 if(!rows.length){const e=el('div',undefined,'empty');e.append(el('p',f.stops==='0'?'No direct test flights on this route.':'No test flights match these filters.'));const b=el('button','Clear filters','small');b.type='button';b.onclick=reset;e.append(b);list.append(e)}
 const min=Math.min(...rows.map(q=>q.price)),quick=Math.min(...rows.map(q=>q.minutes??Infinity));
 for(const q of O.sort(rows,mode).slice(0,shown))list.append(card(q,[q.price===min&&'Cheapest',q.minutes===quick&&'Fastest'].filter(Boolean),s));
 $('fcMore').hidden=rows.length<=shown}
function reset(){hide.clear();$('fcStops').value='any';$('fcDepart').value='any';$('fcBag').checked=false;$('fcPrice').value=$('fcPrice').max;$('fcHours').value=$('fcHours').max;airlines();draw()}
function airlines(){const box=$('fcAirlines');box.replaceChildren();const names=[...new Set(all.flatMap(q=>q.airlines.map(a=>a.name)))].sort();for(const n of names){const l=el('label',undefined,'check'),i=el('input');i.type='checkbox';i.checked=!hide.has(n);i.onchange=()=>{i.checked?hide.delete(n):hide.add(n);draw()};l.append(i,el('span',n));box.append(l)}}
function load(){const s=window.NFFGetSearch(),k=C.key(s);$('fcRoute').textContent=A[s.origin][0].split(',')[0]+' → '+A[s.dest][0].split(',')[0];$('fcDates').textContent=day(s.depart)+(s.trip==='return'?' – '+day(s.back):' · one way')+' · '+s.adults+' adult'+(s.adults===1?'':'s')+' · '+$('cabin').selectedOptions[0].textContent;
 if(k!==key){key=k;all=O.parseAll(O.testResponse(s,A),s);shown=8;hide.clear();
  const p=all.map(q=>q.price),h=all.map(q=>Math.ceil((q.longest??0)/60));$('fcPrice').min=Math.floor(Math.min(...p)/10)*10;$('fcPrice').max=Math.ceil(Math.max(...p)/10)*10;$('fcPrice').value=$('fcPrice').max;$('fcHours').min=Math.min(...h);$('fcHours').max=Math.max(...h);$('fcHours').value=$('fcHours').max;$('fcDepart').value='any';$('fcBag').checked=false;airlines()}
 $('fcStops').value=s.stops;draw()}
for(const [m,id] of [['best','fcBest'],['cheap','fcCheap'],['fast','fcFast']])$(id).onclick=()=>{mode=m;shown=8;draw()};
for(const id of ['fcStops','fcDepart','fcBag'])$(id).addEventListener('change',draw);for(const id of ['fcPrice','fcHours'])$(id).addEventListener('input',draw);
$('fcMore').onclick=()=>{shown+=8;draw()};$('fcReset').onclick=reset;$('fcReal').onclick=()=>window.NFFOpenLive();
window.addEventListener('nff-search-change',load);window.addEventListener('nff-clear-all',load);
$('flightCards').hidden=false;load();
})();
