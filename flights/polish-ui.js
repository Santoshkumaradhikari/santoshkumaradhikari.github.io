'use strict';
(()=>{
 const C=window.FlightCore,A=window.AIRPORTS,$=id=>document.getElementById(id);
 if(!C||!A||!$('tripPlanner')||!window.NFFApplyTrip)return;
 const key='nff-travel-workspace-v1',today=()=>new Date().toISOString().slice(0,10);
 const picks=()=>Array.from(document.querySelectorAll('input[name=liveProviders]'));
 let book={saved:[],recent:[]};
 const safe=t=>t&&t.search?.origin&&t.search?.dest&&C.validSearch(t.search,A,'0001-01-01')&&Array.isArray(t.providers)&&t.providers.length>0&&t.providers.length<=8&&new Set(t.providers).size===t.providers.length&&t.providers.every(i=>Number.isInteger(i)&&i>=0&&i<8)&&Number.isFinite(t.when);
 try{const b=JSON.parse(localStorage.getItem(key)||'null');if(b){for(const k of ['saved','recent'])if(Array.isArray(b[k]))book[k]=b[k].filter(safe).slice(0,12)}}catch{}
 function write(){try{localStorage.setItem(key,JSON.stringify(book));return true}catch{return false}}
 const show=(s)=>{$('tripActionStatus').textContent=s};
 const el=(tag,text,cls)=>{const e=document.createElement(tag);if(text!==undefined)e.textContent=text;if(cls)e.className=cls;return e};
 function providers(){return picks().filter(p=>p.checked).map(p=>Number(p.value))}
 function snapshot(){const s=window.NFFStudioPreview();if(!s.origin||!s.dest||!C.validSearch(s,A,today())||!providers().length)return null;return {search:{origin:s.origin,dest:s.dest,depart:s.depart,back:s.trip==='return'?s.back:'',trip:s.trip,adults:s.adults,cabin:s.cabin,stops:s.stops,flex:s.flex},providers:providers(),when:Date.now()}}
 function identity(t){return C.key(t.search)+'|'+t.search.stops+'|'+t.search.flex+'|'+t.providers.join(',')}
 function upsert(k,t){book[k]=[t,...book[k].filter(x=>identity(x)!==identity(t))].slice(0,12);const ok=write();render();return ok}
 function preview(){
  const s=window.NFFStudioPreview(),box=$('journeyPreview');box.replaceChildren();
  if(!s.origin||!s.dest||s.origin===s.dest)return;
  box.append(el('span',s.origin+' → '+s.dest));
  let dist=C.distance(A[s.origin],A[s.dest]);if(Number.isFinite(dist))box.append(el('span',Math.round(dist).toLocaleString('en-GB')+' km direct estimate'));
  if(s.trip==='return'&&C.dateOK(s.depart)&&C.dateOK(s.back)&&s.depart<=s.back){const days=Math.round((Date.parse(s.back)-Date.parse(s.depart))/86400000);box.append(el('span',days+' night'+(days===1?'':'s')))}else if(s.trip==='oneway')box.append(el('span','One way'));
  box.append(el('span',providers().length+' provider'+(providers().length===1?'':'s')));
 }
 function restore(t){
  let s=t.search;if(!C.validSearch(s,A,today())){show('Saved dates have passed. Set new dates before restoring.');return false}
  if(!window.NFFApplyTrip(s))return false;
  picks().forEach(p=>p.checked=t.providers.includes(Number(p.value)));
  picks()[0].dispatchEvent(new Event('change',{bubbles:true}));
  show('Trip restored. Select Find flights to search current prices.');$('searchForm').scrollIntoView({block:'start',behavior:'smooth'});return true;
 }
 function render(){
  for(const [k,id,count] of [['saved','savedTrips','savedCount'],['recent','recentTrips','recentCount']]){
   $(count).textContent=String(book[k].length);const box=$(id);box.replaceChildren();
   if(!book[k].length){box.append(el('p',k==='saved'?'No saved trips yet. Save a search to find it here.':'No recent live search requests.','hint'));continue}
   book[k].forEach(t=>{const s=t.search,row=el('div',undefined,'trip-entry'),open=el('button'),remove=el('button','Remove','small');open.type='button';remove.type='button';const stale=!C.validSearch(s,A,today());
    open.append(el('strong',s.origin+' → '+s.dest),el('small',s.depart+(s.trip==='return'?' – '+s.back:' · One way')+' · '+s.adults+' adult'+(s.adults===1?'':'s')+' · '+t.providers.length+' provider'+(t.providers.length===1?'':'s')));
    if(stale)open.append(el('small','Dates passed · remove or enter a new search','trip-stale'));
    open.setAttribute('aria-label','Restore '+s.origin+' to '+s.dest+' '+s.depart);open.disabled=stale;open.onclick=()=>restore(t);remove.setAttribute('aria-label','Remove '+s.origin+' to '+s.dest+' '+s.depart);remove.onclick=()=>{book[k]=book[k].filter(x=>identity(x)!==identity(t));write();render()};row.append(open,remove);box.append(row);
   });
  }
 }
 for(const b of document.querySelectorAll('[data-route]'))b.onclick=()=>{const [origin,dest]=b.dataset.route.split(',');const s={...window.NFFStudioPreview(),origin,dest};if(window.NFFApplyTrip(s)){show('Route selected. Check dates and providers.');preview()}};
 const apply=()=>{const s=window.NFFStudioPreview();if(!window.NFFApplyTrip(s)){show('Choose valid airports and future dates first.');return false}return true};
 $('saveTrip').onclick=()=>{const t=snapshot();if(!t){show('Choose valid airports, dates and at least one provider.');return}show(upsert('saved',t)?'Trip saved on this device.':'Saved for this session only; local storage is unavailable.')};
 $('copyTrip').onclick=async()=>{const t=snapshot();if(!t){show('Choose valid airports, dates and at least one provider.');return}const s=t.search,val=s.origin+' → '+s.dest+' | '+s.depart+(s.trip==='return'?' to '+s.back:' one way')+' | '+s.adults+' adult(s) | '+s.cabin+' | stops: '+s.stops+' | '+t.providers.length+' provider(s)';try{if(window.NepalFlightAndroid?.copySearch){NepalFlightAndroid.copySearch(val);show('Itinerary copied.')}else{await navigator.clipboard.writeText(val);show('Itinerary copied.')}}catch{show(val)}};
 $('openAlerts').onclick=()=>{if(apply())window.NFFNavigate('alerts')};
 for(const b of document.querySelectorAll('[data-jump]'))b.onclick=()=>{let v=b.dataset.jump;if(v==='dates'){if(apply())$('tripStudio').scrollIntoView({block:'start',behavior:'smooth'})}else if(v==='sources'||apply())window.NFFNavigate(v)};
 $('clearRecent').onclick=()=>{book.recent=[];write();render();show('Recent searches cleared.')};
 $('searchForm').addEventListener('submit',()=>{const t=snapshot();if(t)upsert('recent',t)},true);
 for(const event of ['input','change'])$('searchForm').addEventListener(event,preview);
 for(const id of ['selectAllProviders','clearProviders'])$(id).addEventListener('click',preview);
 window.addEventListener('nff-search-change',preview);$('reverse').addEventListener('click',preview);
 window.addEventListener('nff-clear-all',()=>{book={saved:[],recent:[]};try{localStorage.removeItem(key)}catch{}render();preview();show('Trip workspace cleared.')});
 window.NFFRecordIgnav=()=>{const t=snapshot();if(t)upsert('recent',t);};
 window.NFFPlannerRecords=()=>({saved:book.saved,recent:book.recent});
 preview();render();
})();
