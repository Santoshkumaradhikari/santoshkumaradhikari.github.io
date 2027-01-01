'use strict';
const $=id=>document.getElementById(id);
const DATA_URL='https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/patro-news-data/latest.json';
const CAT={general:'General / समाचार',politics:'Politics / राजनीति',business:'Business & finance / अर्थ',sports:'Sports / खेलकुद',world:'World / विश्व',local:'Local & provinces / प्रदेश',health:'Health / स्वास्थ्य',education:'Education / शिक्षा',technology:'Technology / प्रविधि',culture:'Culture & entertainment / संस्कृति',travel:'Travel / पर्यटन',environment:'Environment & weather / वातावरण',society:'Society / समाज'};
const KEYS=Object.keys(CAT), VERSION=1, STORAGE='patro.news.v1';
const CACHE='patro.news.snapshot.v1';
let newsView='latest';
const nativeAlerts=(()=>{try{return typeof window.NRPApp?.openNewsAlerts==='function'&&Number(window.NRPApp.api())>=4;}catch(_){return false;}})();
if(nativeAlerts){$('webAlerts').hidden=true;$('nativeAlerts').hidden=false;$('nativeAlertButton').onclick=()=>{try{window.NRPApp.openNewsAlerts();}catch(_){toast('Native alert settings unavailable.');}};}
let sources=[],byId=new Map(),snapshot=null,items=[],statuses=new Map(),fresh=false,loading=false,race=false,reg=null,limit=20,savedOnly=false,toastTimer;
const defaults=()=>({viewCats:[...KEYS],viewSources:[],alertCats:[...KEYS],alertSources:[],mode:'off',seen:[],newIds:[],saved:[],baseline:false,sourcesInitialised:false,pending:[],overflow:0});
let prefs=defaults(), persisted=true;
try{const p=JSON.parse(localStorage.getItem(STORAGE)||'null');if(p&&p.version===VERSION)prefs={...prefs,...p};}catch(_){persisted=false;}
function save(){try{localStorage.setItem(STORAGE,JSON.stringify({...prefs,version:VERSION}));}catch(_){persisted=false;}}
function text(tag,value,cls){const n=document.createElement(tag);if(cls)n.className=cls;n.textContent=value;return n;}
function toast(t){$('toast').textContent=t;$('toast').hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>$('toast').hidden=true,5000);}
function selected(key,val){return Array.isArray(prefs[key])&&prefs[key].includes(val);}
function uniq(a,valid){return [...new Set((Array.isArray(a)?a:[]).filter(x=>valid(x)))];}
function normalize(){
 for(const k of ['viewCats','alertCats'])prefs[k]=uniq(prefs[k],x=>KEYS.includes(x));
 for(const k of ['viewSources','alertSources'])prefs[k]=uniq(prefs[k],x=>byId.has(x));
 if(!prefs.sourcesInitialised){prefs.viewSources=sources.map(s=>s.id);prefs.alertSources=sources.map(s=>s.id);prefs.sourcesInitialised=true;}
 for(const k of ['seen','newIds','saved'])prefs[k]=uniq(prefs[k],x=>typeof x==='string'&&/^[a-f0-9]{24}$/.test(x)).slice(0,k==='seen'?3000:1200);
 if(!['off','summary','each'].includes(prefs.mode))prefs.mode='off';
 prefs.pending=(Array.isArray(prefs.pending)?prefs.pending:[]).filter(x=>x&&/^[a-f0-9]{24}$/.test(x.id)&&byId.has(x.source)&&typeof x.title==='string'&&x.title.length<=220).slice(0,2000);
 save();
}
function checkedList(id,values){const box=$(id);box.replaceChildren();for(const [key,label,extra] of values){const lab=document.createElement('label');const c=document.createElement('input');c.type='checkbox';c.checked=selected(id,key);c.value=key;c.addEventListener('change',()=>{const set=new Set(prefs[id]);c.checked?set.add(key):set.delete(key);prefs[id]=[...set];changed(id);});lab.append(c,text('span',label));if(extra)lab.append(text('small',extra));box.append(lab);}}
function setupChoices(){let cats=Object.entries(CAT);let src=sources.map(s=>[s.id,s.name,s.lang==='ne'?'ने':'EN']);for(const k of ['viewCats','alertCats'])checkedList(k,cats);for(const k of ['viewSources','alertSources'])checkedList(k,src);populateSelect('category','All topics',cats);populateSelect('source','All publishers',src);$('alertMode').value=prefs.mode;headerPrefs();}
function populateSelect(id,label,values){const el=$(id),old=el.value;el.replaceChildren();const opt=new Option(label,'all');el.add(opt);for(const [k,v] of values)el.add(new Option(v,k));if([...el.options].some(o=>o.value===old))el.value=old;}
function changed(key){if(key.startsWith('alert')){prefs.pending=[];prefs.overflow=0;baseline();}save();limit=20;headerPrefs();render();}
function headerPrefs(){$('viewSummary').textContent=prefs.viewCats.length+' topics · '+prefs.viewSources.length+' portals';$('alertState').textContent=prefs.mode==='off'?'Off':prefs.mode==='summary'?'Summary':'Each';$('permission').textContent=!persisted?'Local storage unavailable; preferences are session-only.':!('Notification'in window)?'Device notifications unavailable here; in-page news still works.':Notification.permission==='granted'?'Browser permission granted. Alerts run only while this page is open. '+prefs.pending.length+' queued'+(prefs.overflow?' · '+prefs.overflow+' could not be queued (limit reached)':'')+'.':Notification.permission==='denied'?'Notifications denied by your browser; change its site permission if desired.':'Permission not requested. Choose alerts and tap Enable device alerts.';}
function safeURL(value,source){try{const u=new URL(value),home=new URL(source.home),feed=new URL(source.feed);const hk=x=>x.hostname.toLowerCase().replace(/^www\./,'');return u.protocol==='https:'&&!u.username&&!u.password&&!u.port&&[hk(home),hk(feed)].includes(hk(u))?u.href:null;}catch(_){return null;}}
function validDate(s){return typeof s==='string'&&Number.isFinite(Date.parse(s));}
function validSnapshot(raw){if(!raw||raw.schema!==1||!validDate(raw.updatedAt)||Date.parse(raw.updatedAt)>Date.now()+1200000||!Array.isArray(raw.items)||!Array.isArray(raw.sources))throw Error('Invalid feed');let seen=new Set();const clean=[];for(const x of raw.items.slice(0,2000)){const src=byId.get(x?.source);if(!src||!x||!/^[a-f0-9]{24}$/.test(x.id)||seen.has(x.id)||typeof x.title!=='string'||!x.title.trim()||!safeURL(x.url,src)||!validDate(x.firstSeen))continue;seen.add(x.id);clean.push({id:x.id,source:src.id,title:x.title.slice(0,220),url:safeURL(x.url,src),lang:src.lang,category:KEYS.includes(x.category)?x.category:'general',published:validDate(x.published)&&Date.parse(x.published)<=Date.now()+1200000?x.published:null,firstSeen:x.firstSeen});}return{updatedAt:raw.updatedAt,items:clean,sources:raw.sources.filter(s=>byId.has(s?.id)&&['ok','stale','unavailable'].includes(s.state)).map(s=>({id:s.id,state:s.state,checkedAt:s.checkedAt,lastSuccess:s.lastSuccess,count:Number(s.count)||0}))};}
function fmt(d){if(!validDate(d))return 'Date unavailable';return new Intl.DateTimeFormat('en-GB',{timeZone:'Asia/Kathmandu',day:'numeric',month:'short',hour:'2-digit',minute:'2-digit',hourCycle:'h23'}).format(new Date(d))+' NPT';}
function matches(x,mode){return selected(mode+'Cats',x.category)&&selected(mode+'Sources',x.source);}
function baseline(){if(!snapshot||!fresh)return;prefs.seen=[...new Set([...snapshot.items.filter(x=>statuses.get(x.source)?.state==='ok').map(x=>x.id),...prefs.seen])].slice(0,3000);prefs.baseline=true;}
async function showNotice(title,body,story){if(nativeAlerts||!('Notification'in window)||Notification.permission!=='granted'||!reg)return false;try{await reg.showNotification(title,{body,tag:story?'patro-news-'+story:'patro-news-summary',renotify:false,icon:'/patro/icon-192.png',data:story?{story}:{} });return true;}catch(_){return false;}}
let draining=false;
async function drain(){if(nativeAlerts||draining||prefs.mode==='off'||document.visibilityState!=='visible'||!prefs.pending.length||!persisted)return;draining=true;
 try{if(prefs.mode==='each'){for(let i=0;i<25&&prefs.pending.length&&prefs.mode==='each';i++){const a=prefs.pending[0];if(!await showNotice(byId.get(a.source).name,a.title,a.id))break;
   if(prefs.pending[0]?.id!==a.id)break;prefs.pending.shift();save();if(!persisted)break;
  }}else {const batch=prefs.pending.slice();if(await showNotice('Nepali Patro · '+batch.length+' new headline'+(batch.length===1?'':'s'),batch[0].title)){const ids=new Set(batch.map(x=>x.id));prefs.pending=prefs.pending.filter(x=>!ids.has(x.id));save();}}}
 finally{draining=false;headerPrefs();}}
function updateNews(raw){
 try{localStorage.setItem(CACHE,JSON.stringify({schema:1,...raw}));}catch(_){}
 const prior=new Set(prefs.seen),initial=!prefs.baseline;
 snapshot=raw;items=raw.items.slice().sort((a,b)=>Date.parse(b.published||b.firstSeen)-Date.parse(a.published||a.firstSeen));statuses=new Map(raw.sources.map(x=>[x.id,x]));
 fresh=Date.now()-Date.parse(raw.updatedAt)<=45*60000;
 if(fresh){
  const healthy=items.filter(x=>statuses.get(x.source)?.state==='ok'),arrived=initial?[]:healthy.filter(x=>!prior.has(x.id)),queued=new Set(prefs.pending.map(x=>x.id)),defer=new Set();
  prefs.newIds=[...new Set([...arrived.filter(x=>matches(x,'view')).map(x=>x.id),...prefs.newIds])].slice(0,1200);
  if(!nativeAlerts&&prefs.mode!=='off'&&prefs.baseline){for(const a of arrived.filter(x=>matches(x,'alert'))){if(queued.has(a.id))continue;if(prefs.pending.length>=2000){defer.add(a.id);continue;}prefs.pending.push({id:a.id,source:a.source,title:a.title});queued.add(a.id);}}
  prefs.overflow=defer.size;
  prefs.seen=[...new Set([...healthy.filter(x=>!defer.has(x.id)).map(x=>x.id),...prefs.seen])].slice(0,3000);
  if(healthy.length)prefs.baseline=true;
  save();
 }
 // A stale snapshot never marks unseen stories consumed; already durable queued notices may still be requested.
 renderHealth();headerPrefs();render();void drain();
}
async function getJSON(url){const ac=new AbortController(),timer=setTimeout(()=>ac.abort(),12000);try{const r=await fetch(url,{cache:'no-store',signal:ac.signal,credentials:'omit',referrerPolicy:'no-referrer'});if(!r.ok)throw Error('HTTP '+r.status);return await r.json();}finally{clearTimeout(timer);}}
async function refresh(){if(loading)return;loading=true;$('refresh').disabled=true;$('fresh').textContent='Checking publisher feed snapshot…';try{let data;
 try{data=validSnapshot(await getJSON(DATA_URL+'?t='+Math.floor(Date.now()/60000)));}catch(_){
  let options=[];try{options.push(validSnapshot(JSON.parse(localStorage.getItem(CACHE)||'null')));}catch(_){}
  try{options.push(validSnapshot(await getJSON('initial.json')));}catch(_){}
  if(!options.length)throw Error('No saved feed');data=options.sort((a,b)=>Date.parse(b.updatedAt)-Date.parse(a.updatedAt))[0];
 }
 // Never replace a newer snapshot with older fallback data.
 if(snapshot&&Date.parse(data.updatedAt)<Date.parse(snapshot.updatedAt))data=snapshot;
 updateNews(data);
 }catch(_){$('fresh').textContent='Feed unavailable. Try again later.';if(snapshot)renderHealth()}finally{loading=false;$('refresh').disabled=false;}}
function renderHealth(){
 const ok=Array.from(statuses.values()).filter(x=>x.state==='ok').length;
 $('fresh').textContent=(fresh?'Feed snapshot refreshed ':'Older snapshot · last collected ')+fmt(snapshot.updatedAt)+' · '+ok+'/'+sources.length+' feeds responding. Updates are not instantaneous.';
 $('portalCount').textContent=new Set(sources.map(x=>x.id.replace(/-en$/,''))).size;
 $('feedCount').textContent=sources.length+' RSS editions';$('itemCount').textContent=items.length;$('healthSummary').textContent=ok+'/'+sources.length;
 const h=$('health');h.replaceChildren();for(const s of sources){const a=statuses.get(s.id);const row=text('div','','healthRow');row.append(text('span',s.name),text('span',a? (a.state==='ok'?'Responded':a.state==='stale'?'Cached':'Unavailable')+' · '+a.count:'Unknown'));h.append(row);}
}
function headlineKey(title){return title.normalize('NFKC').toLocaleLowerCase().replace(/[^\p{L}\p{N}\p{M}]+/gu,' ').trim();}
function newsOrder(rows,view,now=Date.now()){
 if(view==='latest')return rows;
 const day=now-24*3600000;
 const recent=rows.filter(x=>validDate(x.published)&&Date.parse(x.published)>=day&&Date.parse(x.published)<=now+1200000&&statuses.get(x.source)?.state==='ok'&&fresh);
 // Deterministic topic/publisher diversity, not a claim of editorial importance or popularity.
 const seenTitles=new Set(),selected=[],rest=[],portalCounts=new Map(),topicCounts=new Map();
 for(const x of recent){const key=headlineKey(x.title);if(!key||seenTitles.has(key))continue;seenTitles.add(key);const portal=x.source.replace(/-en$/,'');const max=view==='brief'?1:2;if((portalCounts.get(portal)||0)<max&&(topicCounts.get(x.category)||0)<(view==='brief'?2:4)){selected.push(x);portalCounts.set(portal,(portalCounts.get(portal)||0)+1);topicCounts.set(x.category,(topicCounts.get(x.category)||0)+1);}else rest.push(x);}
 return view==='brief'?selected.slice(0,12):[...selected,...rest].slice(0,60);
}
function render(){
 const query=$('search').value.trim().toLowerCase(),cat=$('category').value,src=$('source').value,lang=$('lang').value;
 let filtered=items.filter(x=>matches(x,'view')&&(!savedOnly||prefs.saved.includes(x.id))&&(cat==='all'||cat===x.category)&&(src==='all'||src===x.source)&&(lang==='all'||lang===x.lang)&&(!query||(x.title+' '+byId.get(x.source).name+' '+CAT[x.category]).toLowerCase().includes(query)));
 if(!savedOnly)filtered=newsOrder(filtered,newsView);
 const highlight=new URL(location.href).searchParams.get('story');if(highlight&&/^[a-f0-9]{24}$/.test(highlight)){const x=items.find(x=>x.id===highlight);if(x&&!filtered.some(i=>i.id===highlight))filtered.unshift(x);}
 const n=prefs.newIds.filter(id=>items.some(x=>x.id===id&&matches(x,'view'))).length;$('newCount').textContent=n;
 $('resultCount').textContent=filtered.length+' matching '+(filtered.length===1?'headline':'headlines');$('empty').hidden=filtered.length>0;
 const list=$('items');list.replaceChildren();for(const x of filtered.slice(0,limit)){
  const s=byId.get(x.source),row=text('li','','story');row.id='story-'+x.id;
  const copy=document.createElement('div'),meta=text('div','','meta');meta.append(text('span',s.name,'tag'),text('span',CAT[x.category]),text('span',x.published?fmt(x.published):'Date unavailable · observed '+fmt(x.firstSeen)));
  if(prefs.newIds.includes(x.id))meta.append(text('span','NEW','new'));if(!fresh||statuses.get(x.source)?.state!=='ok')meta.append(text('span','Cached','state'));
  const a=text('a',x.title);a.href=x.url;a.target='_blank';a.rel='noopener noreferrer';a.addEventListener('click',()=>{prefs.newIds=prefs.newIds.filter(v=>v!==x.id);save();});
  copy.append(meta,a);const saved=prefs.saved.includes(x.id),b=text('button',saved?'★':'☆','saveBtn');b.type='button';b.setAttribute('aria-label',saved?'Remove saved headline':'Save headline');b.setAttribute('aria-pressed',String(saved));b.onclick=()=>{prefs.saved=saved?prefs.saved.filter(v=>v!==x.id):[x.id,...prefs.saved];save();render();};row.append(copy,b);if(x.id===highlight)row.style.borderLeft='3px solid var(--gold)';list.append(row);
 }$('more').hidden=filtered.length<=limit;
}
for(const [id,view,explanation] of [['latestView','latest','Newest matching headlines first.'],['topView','top','Recent published headlines across a range of publishers and topics; not an editorial or popularity ranking.'],['briefView','brief','Up to 12 diverse, recently published headlines from the last 24 hours. Cached or undated items are excluded.']])$(id).onclick=()=>{newsView=view;for(const k of ['latestView','topView','briefView'])$(k).setAttribute('aria-pressed',String(k===id));$('viewExplanation').textContent=explanation;limit=20;render();};
$('refresh').onclick=()=>refresh();$('more').onclick=()=>{limit+=20;render()};for(const id of ['search','category','source','lang'])$(id).addEventListener(id==='search'?'input':'change',()=>{limit=20;render()});
$('saved').onclick=()=>{savedOnly=!savedOnly;$('saved').setAttribute('aria-pressed',String(savedOnly));limit=20;render();};$('clearNew').onclick=()=>{prefs.newIds=[];save();render()};
document.querySelectorAll('[data-bulk]').forEach(b=>b.onclick=()=>{const [key,value]=b.dataset.bulk.split(':');prefs[key]=value==='all'?(key.endsWith('Cats')?[...KEYS]:sources.map(x=>x.id)):[];setupChoices();changed(key);});
$('alertMode').onchange=()=>{prefs.mode=$('alertMode').value;prefs.pending=[];prefs.overflow=0;baseline();save();headerPrefs()};
$('enableAlerts').onclick=async()=>{if(prefs.mode==='off'){prefs.mode='summary';$('alertMode').value='summary';}if(!prefs.baseline)baseline();save();if(!('Notification'in window)||!('serviceWorker'in navigator)){headerPrefs();toast('Device notifications are unavailable in this browser.');return;}try{const state=await Notification.requestPermission();if(state==='granted'){await navigator.serviceWorker.register('sw.js');reg=await Promise.race([navigator.serviceWorker.ready,new Promise((_,reject)=>setTimeout(()=>reject(Error('Service worker not ready')),5000))]);toast('Device alerts enabled while this page is open.');void drain();}}catch(_){toast('Notification permission could not be enabled.');}headerPrefs();};
$('testAlert').onclick=async()=>{if(await showNotice('Nepali Patro test','Your browser notification test. This is not a new article.'))toast('Test notification requested.');else toast('Enable device alerts first.');};
$('theme').onclick=()=>{let mode=document.documentElement.dataset.theme;if(!mode)mode=matchMedia('(prefers-color-scheme:dark)').matches?'dark':'light';mode=mode==='dark'?'light':'dark';document.documentElement.dataset.theme=mode;try{localStorage.setItem('nfm-theme',mode)}catch(_){}};try{const t=localStorage.getItem('nfm-theme');if(['light','dark'].includes(t))document.documentElement.dataset.theme=t;}catch(_){}
(async()=>{try{sources=await getJSON('sources.json');if(!Array.isArray(sources))throw Error('Source catalogue');byId=new Map(sources.map(s=>[s.id,s]));normalize();setupChoices();if('serviceWorker'in navigator){navigator.serviceWorker.register('sw.js').then(()=>navigator.serviceWorker.ready).then(r=>{reg=r;headerPrefs()}).catch(()=>{});}await refresh();setInterval(()=>{if(document.visibilityState==='visible')refresh();},60000);document.addEventListener('visibilitychange',()=>{if(document.visibilityState==='visible')refresh()});}catch(_){$('fresh').textContent='Could not load publisher catalogue.';}})();
