(function(root,factory){if(typeof module==='object'&&module.exports)module.exports=factory(require('./core.js'));else root.LiveCompareCore=factory(root.FlightCore)})(typeof globalThis!=='undefined'?globalThis:this,function(C){
'use strict';const L={};
const DAY=864e5; L.shift=(d,n)=>C.dateOK(d)&&Number.isInteger(n)&&Math.abs(n)<=14?new Date(Date.parse(d+'T00:00:00Z')+n*DAY).toISOString().slice(0,10):null;
L.total=o=>o.outbound.minutes+(o.inbound?.minutes||0); L.longest=o=>Math.max(o.outbound.minutes,o.inbound?.minutes||0); L.stops=o=>Math.max(o.outbound.connections,o.inbound?.connections||0);
L.airlines=o=>[...new Set([o.outbound,o.inbound].filter(Boolean).flatMap(l=>l.segments.map(s=>s.carrier||s.code||'Airline not reported')))];
L.transfer=o=>[o.outbound,o.inbound].filter(Boolean).some(l=>l.airportChange===true||l.segments.some((s,i)=>i>0&&s.from!==l.segments[i-1].to));
L.waits=l=>l.segments.slice(1).map((s,i)=>({airport:s.from,from:l.segments[i].to,minutes:Math.round((Date.parse(s.departureUtc)-Date.parse(l.segments[i].arrivalUtc))/60000)}));
L.validReturn=o=>!o.inbound||Date.parse(o.inbound.segments[0].departureUtc)>=Date.parse(o.outbound.segments.at(-1).arrivalUtc);
L.validId=o=>typeof o.offerId==='string'&&/^[A-Za-z0-9_.:-]{1,160}$/.test(o.offerId);
// Same ID must never resolve to conflicting booking rows. Exact duplicates are suppressed.
L.unique=rows=>{const map=new Map(),conflict=new Set();for(const o of rows){if(!L.validId(o))continue;const old=map.get(o.offerId);if(old&&JSON.stringify(old)!==JSON.stringify(o))conflict.add(o.offerId);else if(!old)map.set(o.offerId,o)}return [...map.values()].filter(o=>!conflict.has(o.offerId))};
L.filter=(rows,f)=>rows.filter(o=>(!f.hours||L.longest(o)<=f.hours*60)&&(!f.budget||o.price<=f.budget)&&(!f.airline||L.airlines(o).includes(f.airline))&&(!f.checked||Number.isInteger(o.checkedBaggage)&&o.checkedBaggage>0)&&(!f.carry||Number.isInteger(o.carryOnBaggage)&&o.carryOnBaggage>0)&&(!f.sameAirport||!L.transfer(o))&&(!f.protectedOnly||o.connectionProtection==='protected'));
// Balanced is explicitly a comparison preference, 60% price / 30% elapsed time / 10% stops.
L.sort=(rows,mode)=>{let score;if(mode==='balanced'&&rows.length){const f=[o=>o.price,L.total,L.stops],w=[.6,.3,.1],ranges=f.map(fn=>{const a=rows.map(fn);return[Math.min(...a),Math.max(...a)]});score=o=>f.reduce((sum,fn,i)=>{const[lo,hi]=ranges[i];return sum+w[i]*(hi===lo?0:(fn(o)-lo)/(hi-lo))},0)}const key=score||(mode==='time'?L.total:mode==='max'?L.longest:o=>o.price);return [...rows].sort((a,b)=>key(a)-key(b)||a.price-b.price||L.total(a)-L.total(b)||a.offerId.localeCompare(b.offerId))};
L.scout=(s,A,today)=>{if(!C.validSearch(s,A,today))return [];const out=[];for(const n of [-3,-1,1,3]){const depart=L.shift(s.depart,n),back=s.trip==='return'?L.shift(s.back,n):'';const q={...s,depart,back};if(C.validSearch(q,A,today))out.push({label:(n>0?'+':'')+n+' day'+(Math.abs(n)===1?'':'s'),search:q})}const uk=['MAN','LHR','LGW','BHX','EDI','GLA','LBA'];if(s.origin==='KTM'&&uk.includes(s.dest)){for(const code of uk.filter(c=>c!==s.dest))if(A[code])out.push({label:'Arrive '+code,search:{...s,dest:code}})}else if(s.dest==='KTM'&&uk.includes(s.origin)){for(const code of uk.filter(c=>c!==s.origin))if(A[code])out.push({label:'Depart '+code,search:{...s,origin:code}})}return out};
return L;
});
