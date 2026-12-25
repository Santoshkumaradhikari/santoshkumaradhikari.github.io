(function(root,factory){if(typeof module==='object'&&module.exports)module.exports=factory(require('./core.js'));else root.OffersCore=factory(root.FlightCore)})(typeof globalThis!=='undefined'?globalThis:this,function(C){
'use strict';
// Turns flight offers in Duffel's v2 JSON shape into the cards' own format, plus sorting and filters.
// The test generator below returns the same shape, so a live feed can replace it without touching the cards.
const O={};
const str=(x,n)=>typeof x==='string'?x.trim().slice(0,n):'';
const iata=x=>/^[A-Z]{3}$/.test(x)?x:null;
O.minutes=s=>{const m=/^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:\d+S)?)?$/.exec(s||'');if(!m)return null;const n=(+m[1]||0)*1440+(+m[2]||0)*60+(+m[3]||0);return n>0?n:null};
const local=s=>{const m=/^(\d{4}-\d\d-\d\d)T(\d\d):(\d\d)/.exec(s||'');return m&&C.dateOK(m[1])&&+m[2]<24&&+m[3]<60?{date:m[1],time:m[2]+':'+m[3],mins:+m[2]*60+ +m[3],stamp:Date.parse(m[1]+'T'+m[2]+':'+m[3]+':00Z')}:null};
const carrier=c=>c&&str(c.name,80)?{name:str(c.name,80),code:/^[A-Z0-9]{2}$/.test(c.iata_code)?c.iata_code:'',logo:C.safeLink(c.logo_symbol_url||'')}:null;
O.segment=g=>{const from=iata(g?.origin?.iata_code),to=iata(g?.destination?.iata_code),dep=local(g?.departing_at),arr=local(g?.arriving_at),air=carrier(g?.marketing_carrier);if(!from||!to||!dep||!arr||!air)return null;const op=carrier(g.operating_carrier);
 return {from,to,dep,arr,airline:air,operator:op&&op.name!==air.name?op.name:'',flight:air.code+str(g.marketing_carrier_flight_number,6),minutes:O.minutes(g.duration),technical:Array.isArray(g.stops)?g.stops.length:0}};
O.slice=s=>{if(!s||!Array.isArray(s.segments)||!s.segments.length||s.segments.length>6)return null;const segs=s.segments.map(O.segment);if(segs.some(x=>!x))return null;
 const layovers=[];for(let i=1;i<segs.length;i++){const a=segs[i-1],b=segs[i],wait=(b.dep.stamp-a.arr.stamp)/60000;if(wait<0)return null;layovers.push({at:b.from,minutes:wait,change:a.to!==b.from?a.to:''})}
 const first=segs[0],last=segs.at(-1);return {from:first.from,to:last.to,dep:first.dep,arr:last.arr,days:Math.round((Date.parse(last.arr.date)-Date.parse(first.dep.date))/86400000),minutes:O.minutes(s.duration),stops:segs.length-1+segs.reduce((n,x)=>n+x.technical,0),segments:segs,layovers}};
O.parse=(o,s)=>{const price=Number(o?.total_amount);if(!o||!str(o.id,120)||o.total_currency!=='GBP'||!(price>0&&price<1e6)||!Array.isArray(o.slices))return null;
 const slices=o.slices.map(O.slice);if(slices.some(x=>!x)||slices.length!==(s.trip==='return'?2:1)||slices[0].from!==s.origin||slices[0].to!==s.dest||slices[0].dep.date!==s.depart||(slices[1]&&(slices[1].from!==s.dest||slices[1].to!==s.origin||slices[1].dep.date!==s.back)))return null;
 const known=slices.every(x=>x.minutes!==null),names=new Map();for(const x of slices)for(const g of x.segments)names.set(g.airline.name,g.airline);
 // The fare only includes a bag if every passenger has it on every flight.
 const bag=type=>{let min=Infinity;for(const x of o.slices)for(const g of x.segments){if(!Array.isArray(g.passengers)||!g.passengers.length)return null;for(const p of g.passengers){if(!Array.isArray(p.baggages))return null;min=Math.min(min,p.baggages.filter(b=>b.type===type).reduce((n,b)=>n+(Number(b.quantity)||0),0))}}return Number.isFinite(min)?min:null};
 return {id:str(o.id,120),live:o.live_mode===true,price,slices,airlines:[...names.values()],minutes:known?slices.reduce((n,x)=>n+x.minutes,0):null,longest:known?Math.max(...slices.map(x=>x.minutes)):null,stops:Math.max(...slices.map(x=>x.stops)),checked:bag('checked'),cabinBag:bag('carry_on'),expires:Date.parse(o.expires_at)||null}};
O.parseAll=(body,s)=>{const list=body?.data?.offers;if(!Array.isArray(list))throw Error('Unexpected results format.');const seen=new Set(),out=[];for(const o of list.slice(0,500)){const q=O.parse(o,s);if(q&&!seen.has(q.id)){seen.add(q.id);out.push(q)}}return out};
O.score=rows=>{const f=[q=>q.price,q=>q.minutes??Infinity,q=>q.stops],r=f.map(g=>{const v=rows.map(g).filter(Number.isFinite);return [Math.min(...v),Math.max(...v)]}),w=[.5,.35,.15];return new Map(rows.map(q=>[q.id,f.reduce((n,g,i)=>{const v=g(q),[lo,hi]=r[i];return n+w[i]*(Number.isFinite(v)?hi===lo?0:(v-lo)/(hi-lo):1)},0)]))};
O.sort=(rows,mode)=>{const s=mode==='best'?O.score(rows):null,key=q=>mode==='fast'?q.minutes??Infinity:s?s.get(q.id):q.price;return [...rows].sort((a,b)=>{const x=key(a),y=key(b);return x===y?a.price-b.price:x-y})};
O.window=t=>t<360?'night':t<720?'morning':t<1080?'afternoon':'evening';
O.filter=(rows,f)=>rows.filter(q=>(f.stops==='any'||q.stops<=Number(f.stops))&&(!f.price||q.price<=f.price)&&(!f.hours||q.longest!==null&&q.longest<=f.hours*60)&&(!f.depart||f.depart==='any'||O.window(q.slices[0].dep.mins)===f.depart)&&(!f.bag||q.checked>0)&&!q.airlines.some(a=>f.hide&&f.hide.has(a.name)));

// ---- TEST DATA: invented airlines, times and prices. live_mode is always false. ----
const AIR=[['Sample Himalaya Air','X1'],['Testwing Airways','X2'],['Demo Gulf Lines','X3'],['Example Bosphorus','X4'],['Mock Orient Air','X5']];
const HUBS=['DOH','DXB','IST','DEL','FRA','LHR','SIN','JFK','AMS','AUH'];
O.testResponse=(s,A)=>{
 let h=2166136261;for(const c of C.key(s))h=Math.imul(h^c.charCodeAt(0),16777619)>>>0;
 const rnd=()=>{h=(h+0x6D2B79F5)>>>0;let t=Math.imul(h^h>>>15,1|h);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296},pick=a=>a[Math.floor(rnd()*a.length)];
 const dist=(a,b)=>C.distance(A[a],A[b]),direct=dist(s.origin,s.dest),fly=km=>Math.round((km/820*60+35)/5)*5;
 const offset=c=>A[c][2]==='NP'?345:A[c][2]==='IN'?330:['GB','IE','PT'].includes(A[c][2])?0:Math.round(A[c][4]/15)*60; // rough: test data only
 const hubs=HUBS.filter(x=>A[x]&&x!==s.origin&&x!==s.dest).map(x=>[x,dist(s.origin,x)+dist(x,s.dest)]).filter(x=>x[1]<Math.max(direct*1.7,direct+1500)).sort((a,b)=>a[1]-b[1]).slice(0,4).map(x=>x[0]);
 const iso=n=>'PT'+Math.floor(n/60)+'H'+n%60+'M',at=ms=>new Date(ms).toISOString().slice(0,19),place=c=>({iata_code:c,name:A[c][0]});
 const leg=(path,day,air,bags)=>{let clock=Date.parse(day+'T00:00:00Z')+(300+Math.floor(rnd()*200)*5)*60000,total=0;
  const segments=path.slice(1).map((to,i)=>{const from=path[i],mins=fly(dist(from,to));if(i){const wait=70+Math.floor(rnd()*60)*5;clock+=wait*60000;total+=wait}const dep=clock;clock=dep+(mins+offset(to)-offset(from))*60000;total+=mins;const c={name:air[0],iata_code:air[1],logo_symbol_url:null};
   return {origin:place(from),destination:place(to),departing_at:at(dep),arriving_at:at(clock),duration:iso(mins),marketing_carrier:c,operating_carrier:c,marketing_carrier_flight_number:String(100+Math.floor(rnd()*800)),stops:[],passengers:Array.from({length:s.adults},()=>({cabin_class:s.cabin,baggages:[{type:'carry_on',quantity:1},{type:'checked',quantity:bags}]}))}});
  return {origin:place(path[0]),destination:place(path.at(-1)),duration:iso(total),segments}};
 const paths=[];if(direct<5000)paths.push([],[],[]);for(const x of hubs)paths.push([x],[x]);if(hubs.length>1)paths.push([hubs[0],hubs[1]].sort((a,b)=>dist(s.origin,a)-dist(s.origin,b)));if(!paths.length)paths.push([],[]);
 const mult={economy:1,premiumeconomy:1.7,business:3.4,first:5.2}[s.cabin];
 const offers=paths.map((via,i)=>{const air=pick(AIR),bags=rnd()<.6?1:0,slices=[leg([s.origin,...via,s.dest],s.depart,air,bags)];if(s.trip==='return')slices.push(leg([s.dest,...[...via].reverse(),s.origin],s.back,air,bags));
  const price=Math.round((45+direct*.032*(via.length===0?1.25:via.length===1?1:.82))*(.85+rnd()*.55)*mult*slices.length+bags*25)*s.adults;
  return {id:'test_'+i,live_mode:false,total_amount:price.toFixed(2),total_currency:'GBP',slices}});
 return {data:{live_mode:false,offers}};
};
return O;
});
