'use strict';
(()=>{
const C=window.FlightCore,F=window.FareCore,A=window.AIRPORTS,$=id=>document.getElementById(id),K='nff-imported-fare-packs-v1';
let imported=[];try{const raw=localStorage.getItem(K);if(raw)imported=F.importPack(raw,A)}catch{}
const published=(window.PUBLIC_FARES||[]).map(q=>F.parse(q,A)).filter(Boolean);
const today=()=>new Date().toISOString().slice(0,10);
function el(tag,text,cls){const e=document.createElement(tag);if(text!==undefined)e.textContent=text;if(cls)e.className=cls;return e}
function displayDate(v){return v?new Date(v+'T00:00:00Z').toLocaleDateString('en-GB',{day:'numeric',month:'short',year:'numeric',timeZone:'UTC'}):''}
function fmt(q){return q.origin+' → '+q.dest+(q.trip==='return'?' → '+q.origin:'')+' • '+displayDate(q.depart)+(q.trip==='return'?' – '+displayDate(q.back):'')+' • '+q.adults+' adult'+(q.adults===1?'':'s')+' • '+q.cabin}
function stat(k,v){const x=el('div');x.append(el('small',k),el('strong',v));return x}
function merge(raw){const m=new Map();for(const q of raw){const key=F.key(q),old=m.get(key);if(!old||Date.parse(q.observedAt)>Date.parse(old.observedAt))m.set(key,q)}return [...m.values()]}
function render(){
 const s=window.NFFGetSearch();if(!s)return;
 const scope=$('fareScope').value,stopMode=$('fareStopMode').value,sort=$('fareSort').value;
 const all=merge([...published,...imported]).filter(q=>F.matches(q,s,scope,today()));
 const allowed=all.filter(q=>F.stopState(q,s.stops)==='allowed'),unknown=all.filter(q=>F.stopState(q,s.stops)==='unverified');
 const filtered=stopMode==='all'?all:stopMode==='verified'?allowed:allowed.concat(unknown);
 const rows=F.rank(filtered,sort),stats=F.summary(rows),market=F.summary(all);
 $('fareRoute').textContent=fmt(s);$('fareStats').replaceChildren(...(stats?[stat('LOWEST SHOWN',C.money(stats.min)),stat('MEDIAN SHOWN',C.money(stats.median)),stat('HIGHEST SHOWN',C.money(stats.max))]:[stat('LOWEST','—'),stat('MEDIAN','—'),stat('HIGHEST','—')]));
 const prices=market?('All '+market.count+' stored matches: '+C.money(market.min)+' – '+C.money(market.max)+'. '):'';
 $('fareCoverage').textContent=imported.length?imported.length+' imported · '+published.length+' published':published.length+' published leads';
 $('fareMessage').textContent=prices+rows.length+' displayed · '+allowed.length+' within stop limit · '+unknown.length+' stop detail unknown · '+(all.length-allowed.length-unknown.length)+' outside preference. '+(scope==='flex'?'Each travel date may vary ±7 days. ':scope==='all'?'Travel dates differ. ':'Exact dates only. ')+(stopMode==='all'?'Includes multi-stop and unverified options.':'Choose All prices to see excluded stop options. ')+(rows.length&&sort==='time'&&!rows.some(q=>F.duration(q)!==null)?'No elapsed time confirmed in this selection.':'');
 const list=$('fareCards');list.replaceChildren();
 if(!rows.length){list.append(el('p','No stored fare satisfies these dates and filters. Try Flexible ±7 days, All dates, import a fresh search pack or open live providers below.','empty'));return}
 for(const q of rows){
  const card=el('article',undefined,'fare-row'),top=el('div',undefined,'price-line'),price=el('strong',C.money(q.price)),badges=el('div');
  if(stats.min===q.price)badges.append(el('span','Lowest shown','badge'));
  if(stats.max===q.price&&stats.max!==stats.min)badges.append(el('span','Highest shown','badge warn'));
  const state=F.stopState(q,s.stops);if(state==='excluded')badges.append(el('span','Over stop limit','badge warn'));if(state==='unverified')badges.append(el('span','Stop detail unverified','badge warn'));
  top.append(price,badges);card.append(top,el('h4',q.airlines.join(' + ')),el('p',fmt(q)),el('small',q.source+' · '+(q.evidence==='published-indicative'?'Published indicative fare':q.evidence==='provider-search'?'Imported provider search snapshot':q.evidence==='licensed-live'?'Imported provider API quote':'Imported observation')+' · observed '+new Date(q.observedAt).toLocaleString('en-GB',{dateStyle:'medium',timeStyle:'short'})+(F.stale(q)?' · STALE: recheck':' · snapshot, recheck')));
  const range=el('div',undefined,'fare-range'),bar=el('span');bar.style.width=(stats.max===stats.min?100:Math.max(5,(q.price-stats.min)/(stats.max-stats.min)*100))+'%';range.append(bar);card.append(range);
  card.append(el('p','Stops: '+(q.stopsMax!==null?q.stopsMax+' max per direction':q.stopsTotal!==null?q.stopsTotal+' provider-reported across itinerary; per direction unknown':'Unknown')+' · Elapsed '+C.duration(F.duration(q))));
  if(q.timeDepart||q.timeArrival)card.append(el('small','Provider displayed times: '+(q.timeDepart||'—')+' / '+(q.timeArrival||'—')+' (direction-specific dates and elapsed times not provided).'));
  if(q.rankings.length)card.append(el('small','Provider search groups: '+q.rankings.join(', ')+(q.returnedCount>1?' · '+q.returnedCount+' similar displayed summaries':'')+'. Sort grouping does not verify duration.'));
  const detail=el('details');detail.append(el('summary','Baggage, connection and evidence'),el('p','Required extras: '+(q.fees==='confirmed'?'Reported included; verify checkout':'Unknown; compare checked bag, seats and fees')+'. Ticket protection: '+(q.connection==='protected'?'Reported protected; verify seller':q.connection==='self'?'Separate tickets / self transfer':'Unknown; verify operating carriers, transit and missed-connection terms')+'.'),el('p',q.note||'No full itinerary, fare class or cancellation rules provided. Open source to check.'));
  card.append(detail);
  const actions=el('div',undefined,'actions'),a=el('a','Recheck source','small');a.href=q.sourceUrl;a.target='_blank';a.rel='noopener noreferrer';actions.append(a);card.append(actions);list.append(card)
 }
}
function importRaw(raw){
 try{
  const rows=F.importPack(raw,A);imported=merge([...imported,...rows]).slice(-500);
  let saved=true;try{localStorage.setItem(K,JSON.stringify({schema:'nff-fare-pack-v1',offers:imported}))}catch{saved=false}
  const s=window.NFFGetSearch();const matched=rows.filter(q=>F.matches(q,s,'exact',today())).length;
  if(matched){$('fareScope').value='exact';$('fareStopMode').value='all'}
  $('importStatus').textContent=rows.length+' valid offers imported. '+matched+' match the exact active search. '+(saved?'Saved only on this device.':'Storage unavailable: session only.');render();
  if(matched)$('fareResults').scrollIntoView({block:'start',behavior:'smooth'})
 }catch(e){$('importStatus').textContent='Import failed: '+(e instanceof SyntaxError?'Invalid JSON.':e.message)}
}
window.NepalFlightImport=importRaw;window.NepalFlightImportError=message=>{$('importStatus').textContent=String(message).slice(0,120)};
$('importFares').onclick=()=>{if(window.NepalFlightAndroid&&typeof NepalFlightAndroid.importFares==='function')NepalFlightAndroid.importFares();else $('farePackFile').click()};
$('farePackFile').onchange=async()=>{const f=$('farePackFile').files[0];if(!f)return;if(f.size>1000000){$('importStatus').textContent='File too large.';return}try{importRaw(await f.text())}catch{$('importStatus').textContent='Unable to read file.'}$('farePackFile').value=''};
$('clearFarePacks').onclick=()=>{if(!confirm('Delete imported fare packs from this device? Public published leads remain.'))return;imported=[];try{localStorage.removeItem(K)}catch{}$('importStatus').textContent='Imported fare packs deleted.';render()};
for(const id of ['fareScope','fareSort','fareStopMode'])$(id).addEventListener('change',render);
window.addEventListener('nff-clear-all',()=>{imported=[];try{localStorage.removeItem(K)}catch{}render()});
window.addEventListener('nff-search-change',e=>{$('fareScope').value=e.detail.flex==='flex'?'flex':'exact';render()});
$('fareScope').value=window.NFFGetSearch().flex==='flex'?'flex':'exact';render();
})();
