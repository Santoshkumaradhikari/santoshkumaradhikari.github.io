'use strict';
(()=>{
 const $=id=>document.getElementById(id),C=window.FlightCore,A=window.AIRPORTS;
 if(!C||!A||!$('ignavSearch'))return;
 const base='https://nepal-flight-fare-gateway.iridescentpigeon8.chatgpt.site/',ttl=30*60*1000;
 let nonce=0,active=null,observed=0,rows=[],limit=10,pending=null;
 const el=(tag,txt,cls)=>{const n=document.createElement(tag);if(txt!==undefined)n.textContent=txt;if(cls)n.className=cls;return n};
 const duration=n=>Number.isFinite(n)?Math.floor(n/60)+'h '+(n%60)+'m':'Unknown';
 function summary(q){return q.origin+' → '+q.destination+' · '+q.departure_date+(q.return_date?' to '+q.return_date:' · One way')+' · '+q.adults+' adult'+(q.adults===1?'':'s')+' · '+q.cabin_class.replace('_',' ')}
 function current(){const s=window.NFFStudioPreview?.();if(!s||!s.origin||!s.dest||!C.validSearch(s,A,new Date().toISOString().slice(0,10)))return null;return{origin:s.origin,destination:s.dest,departure_date:s.depart,...(s.trip==='return'?{return_date:s.back}:{}),adults:s.adults,cabin_class:s.cabin==='premiumeconomy'?'premium_economy':s.cabin,...(s.stops!=='any'?{max_stops:Number(s.stops)}:{}),...($('ignavCarry').value==='1'?{carry_on_bags:s.adults}:{}),...($('ignavChecked').value==='1'?{checked_bags:s.adults}:{})}}
 const same=(a,b)=>!!a&&!!b&&['origin','destination','departure_date','return_date','adults','cabin_class','max_stops','carry_on_bags','checked_bags'].every(k=>a[k]===b[k]);
 const fresh=()=>Number.isFinite(observed)&&observed<=Date.now()+60000&&Date.now()-observed<=ttl;
 function request(kind,body){if(pending)return Promise.reject(Error('A live request is already running.'));const id=++nonce;return new Promise((resolve,reject)=>{const timer=setTimeout(()=>{if(pending?.id===id){pending=null;reject(Error('Live request timed out. Try again later.'))}},60000);pending={id,resolve,reject,timer};try{if(typeof window.NepalFlightAndroid?.ignavRequest==='function'){NepalFlightAndroid.ignavRequest(kind,JSON.stringify(body),id)}else{fetch(base+kind,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body),cache:'no-store',credentials:'omit',signal:AbortSignal.timeout(55000)}).then(r=>r.json()).then(j=>finish(id,j)).catch(()=>finish(id,{error:'Live search unavailable. Use your other providers.'}))}}catch{finish(id,{error:'Could not start live request.'})}})}
 function finish(id,j){if(!pending||pending.id!==id)return;const p=pending;pending=null;clearTimeout(p.timer);if(j&&typeof j.error==='string')p.reject(Error(j.error));else p.resolve(j)}
 window.NFFIgnavResult=(id,raw)=>{try{finish(id,JSON.parse(raw))}catch{finish(id,{error:'Unexpected response from live search.'})}};
 function dateLabel(s){return typeof s==='string'?s.slice(0,10)+' '+s.slice(11,16):'—'}
 function sellerUrl(s){try{const u=new URL(s),h=u.hostname.toLowerCase().replace(/\.$/,'');return u.protocol==='https:'&&!u.username&&!u.password&&!u.port&&/^([a-z0-9](?:[a-z0-9-]*[a-z0-9])?\.)+[a-z]{2,63}$/.test(h)&&!/(?:^|\.)(?:localhost|local|internal|test|invalid|onion|home|lan|arpa)$/.test(h)&&u.href.length<=4096?u.href:null}catch{return null}}
 function legOK(l,from,to,day,cabin,stops){
 const dt=s=>typeof s==='string'&&/^\d{4}-\d{2}-\d{2}[T ](?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,3})?)?(?:Z|[+-](?:0\d|1[0-4]):[0-5]\d)?$/.test(s)&&C.dateOK(s.slice(0,10));
 const utc=s=>dt(s)&&/(?:Z|\+00:00)$/.test(s)&&Number.isFinite(Date.parse(s));
 if(!l||!Number.isInteger(l.minutes)||l.minutes<1||l.minutes>7000||!Array.isArray(l.segments)||l.segments.length<1||l.segments.length>8||l.connections!==l.segments.length-1||(stops!==undefined&&l.connections>stops))return false;
 const ss=l.segments;if(ss[0].from!==from||ss.at(-1).to!==to||!dt(ss[0].depart)||ss[0].depart.slice(0,10)!==day)return false;
 if(!ss.every((s,i)=>s&&/^[A-Z]{3}$/.test(s.from)&&/^[A-Z]{3}$/.test(s.to)&&dt(s.depart)&&dt(s.arrive)&&utc(s.departureUtc)&&utc(s.arrivalUtc)&&Date.parse(s.arrivalUtc)>Date.parse(s.departureUtc)&&(!s.cabin||s.cabin===cabin)&&(!i||Date.parse(s.departureUtc)>=Date.parse(ss[i-1].arrivalUtc))))return false;
 return Math.abs(l.minutes-Math.round((Date.parse(ss.at(-1).arrivalUtc)-Date.parse(ss[0].departureUtc))/60000))<=5;
 }
 function makeLeg(l,label){const d=el('section',undefined,'ignav-leg'),grid=el('div',undefined,'ignav-leg-grid'),first=l.segments[0],last=l.segments.at(-1),start=el('div'),mid=el('div'),end=el('div');d.append(el('small',label,'hint'));start.append(el('strong',first.depart.slice(11,16)),el('span',first.from+' · '+first.depart.slice(0,10)));mid.append(el('strong',duration(l.minutes)),el('span',l.connections===0?'Nonstop':l.connections+' stop'+(l.connections===1?'':'s')));end.append(el('strong',last.arrive.slice(11,16)),el('span',last.to+' · '+last.arrive.slice(0,10)));grid.append(start,mid,end);d.append(grid,el('p',[...new Set(l.segments.map(s=>s.carrier||s.code||'Airline not reported'))].join(' · '),'hint'));const detail=el('details'),sum=el('summary','Flight and connection details');detail.append(sum);for(const s of l.segments){detail.append(el('p',(s.carrier||s.code||'Airline')+' '+(s.code||'')+(s.flight||'')+' · '+s.from+' '+dateLabel(s.depart)+' → '+s.to+' '+dateLabel(s.arrive),'hint'))}if(l.airportChange)detail.append(el('p','Airport change required. Verify transfer arrangements.','fc-note'));d.append(detail);return d}
 async function sellerLinks(row,box,button){if(!fresh()||!active||!row.offerId){box.textContent='Offer has expired or is missing an ID. Search again.';return}button.disabled=true;button.textContent='Checking sellers…';box.textContent='Fetching booking options. This may use one free request.';try{const data=await request('links',{search:active,offerId:row.offerId});if(!Array.isArray(data?.groups)||!data.groups.length)throw Error('No seller options returned.');box.replaceChildren(el('p',data.note||'Confirm price and itinerary at checkout.','hint'));for(const group of data.groups){box.append(el('h4','Purchase: '+(group.legs||[]).join(' + ')));for(const l of (group.links||[])){const url=sellerUrl(l.url);if(!url)continue;const a=el('a',l.seller+(Number.isFinite(l.price)&&l.price>0?' · '+C.money(l.price):' · Check price'));a.href=url;a.target='_blank';a.rel='noopener noreferrer';a.append(el('small',(l.specificity==='exact_flight'?'Preselected flight':l.specificity==='search_results'?'Route search results':'Check itinerary')+(l.fareName?' · '+l.fareName:'')));box.append(a)}}button.textContent='Seller options loaded';}catch(e){box.textContent=e.message;button.textContent='Check sellers again';button.disabled=false}}
 function draw(){
  if(!active)return;const box=$('ignavList');box.replaceChildren();$('ignavRoute').textContent=summary(active);
  if(!fresh()){$('ignavFresh').textContent='This price observation is older than 30 minutes. Search again before relying on it.';$('ignavCount').textContent='Expired';$('ignavMore').hidden=true;return}
  const mode=$('ignavSort').value,max=Number($('ignavHours').value),durationTotal=o=>o.outbound.minutes+(o.inbound?.minutes||0),longest=o=>Math.max(o.outbound.minutes,o.inbound?.minutes||0);
  const sorted=rows.filter(o=>!max||longest(o)<=max*60).sort((a,b)=>(mode==='time'?durationTotal(a)-durationTotal(b):mode==='max'?longest(a)-longest(b):a.price-b.price)||a.price-b.price);
  $('ignavCount').textContent=sorted.length+' of '+rows.length+' options';
  $('ignavFresh').textContent='Provider observation: '+new Date(observed).toLocaleString('en-GB')+'. Up to 30 minutes old; seller checkout may differ.'+(active.checked_bags||active.carry_on_bags?' Bags were requested; inclusion and total price are not independently verified.':' Bags and extra fees may not be included.');
  if(!sorted.length)box.append(el('p','No matching options in this response. Change the duration filter or try another provider.','empty'));
  for(const row of sorted.slice(0,limit)){
   const card=el('article',undefined,'ignav-card'),head=el('div',undefined,'ignav-head'),price=el('div'), badge=el('span',row.priceStatus==='verified'?'Provider-verified quote (not checkout verified)':'Provider estimate','badge');
   price.append(el('strong',C.money(row.price)),el('p','Reported total · '+active.adults+' adult'+(active.adults===1?'':'s'),'hint'));head.append(price,badge);card.append(head,makeLeg(row.outbound,'Outbound'));if(row.inbound)card.append(makeLeg(row.inbound,'Return'));
   const bags=(Number.isInteger(row.checkedBaggage)?'Checked bags reported: '+row.checkedBaggage:'Checked baggage unknown')+' · '+(Number.isInteger(row.carryOnBaggage)?'Carry-on reported: '+row.carryOnBaggage:'Carry-on unknown');card.append(el('p',bags+' · Connection protection unknown','hint'));
   const button=el('button','Check sellers & booking links','primary'),links=el('div',undefined,'ignav-links');button.type='button';button.disabled=!row.offerId;button.onclick=()=>sellerLinks(row,links,button);card.append(button,links);box.append(card);
  }
  $('ignavMore').hidden=sorted.length<=limit;
 }
 $('ignavSort').onchange=$('ignavHours').onchange=()=>{limit=10;draw()};$('ignavMore').onclick=()=>{limit+=10;draw()};
 $('ignavSearch').onclick=async()=>{
  const q=current();if(!q){$('ignavStatus').textContent='Choose valid airports and dates.';return}
  if(pending){$('ignavStatus').textContent='A live request is already running.';return}
  if(!window.NFFApplyTrip(window.NFFStudioPreview()))return;
  active=null;rows=[];observed=0;$('ignavResults').hidden=true;$('ignavSearch').disabled=true;$('ignavStatus').textContent='Searching Ignav… one shared free request may be used.';
  try{const j=await request('search',q);if(!same(j?.search,q)||j.source!=='Ignav'||!Array.isArray(j.offers)||!Number.isFinite(Date.parse(j.observedAt)))throw Error('Unverified search response.');if(!same(q,current()))throw Error('Search fields changed. Start a new search.');
   active=q;observed=Date.parse(j.observedAt);rows=j.offers.filter(o=>o&&o.currency==='GBP'&&Number.isFinite(o.price)&&o.price>0&&legOK(o.outbound,q.origin,q.destination,q.departure_date,q.cabin_class,q.max_stops)&&(q.return_date?legOK(o.inbound,q.destination,q.origin,q.return_date,q.cabin_class,q.max_stops):!o.inbound));limit=10;$('ignavHours').value='0';$('ignavSort').value='price';$('ignavResults').hidden=false;draw();$('ignavStatus').textContent=rows.length+' validated provider options returned · '+(j.offers.length-rows.length)+' rejected inconsistent or incomplete option(s)'+(j.cache?' · recently cached':'')+'.';$('ignavResults').scrollIntoView({block:'start',behavior:'smooth'});
  }catch(e){$('ignavStatus').textContent=e.message}finally{$('ignavSearch').disabled=false}
 };
 for(const ev of ['change','input'])$('searchForm').addEventListener(ev,()=>{if(active&&!same(active,current())){$('ignavResults').hidden=true;active=null;rows=[]}});
 window.addEventListener('nff-clear-all',()=>{$('ignavResults').hidden=true;active=null;rows=[];$('ignavStatus').textContent=''});
})();
