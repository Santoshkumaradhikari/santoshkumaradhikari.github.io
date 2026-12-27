/* Nepal Print reading and study workspace.
 * Entirely local extractive tools: no model API, network, analytics or persistence.
 * This module handles only text the user explicitly adds. */
export const READ_LIMITS = Object.freeze({documents:12,spaces:8,documentChars:750000,sessionChars:2000000,pages:1000,queryChars:240});
export const READING_MODES = Object.freeze([
 ['read','Read & reflow','≡'],['listen','Read aloud','♪'],['search','Ask documents','⌕'],
 ['summary','Summary','▤'],['spaces','Local spaces','▣'],['flashcards','Flashcards','▧'],
 ['quiz','Quiz','✓'],['mindmap','Topic map','◉'],['guide','Study guide','▦'],['storyboard','Storyboard','▷']
]);
const STOP=new Set(('a an the and or but not to of in for by on is are was were be been being this that these those it its as from with have has had can could should would will may might do does did at what how why when which where who whom whose about into out over under one two each such more most some same very also than then there here only their they them your you our we i me my his her he she if so no yes all any use used using based between per first next last many other another through during within without must pdf page document section chapter this these को का की ले लाई मा र वा तर पनि छ छन् थियो थिए हुनेछ लागि बाट देखि सम्म जस्तै यो त्यो के कसरी किन कहाँ कहिले हुने भएको यस त्यस हुन तथा हो होइन एक सबै अधिक केही समेत आफ्नो अनुसार भने गर्दा गर्न गरी बारे प्रति').split(/\s+/));
const clampInt=(n,a,b,other=a)=>Number.isFinite(Number(n))?Math.max(a,Math.min(b,Math.trunc(Number(n)))):other;
const clean=(s)=>String(s??'').normalize('NFC').replace(/[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]/g,'');
const squeeze=(s)=>clean(s).replace(/\s+/g,' ').trim();
const nameOf=(s)=>squeeze(s).slice(0,100)||'Untitled document';
const words=(s)=>clean(s).toLocaleLowerCase().match(/[\p{L}\p{M}\p{N}]{2,}/gu)||[];
export function terms(s){return [...new Set(words(s).filter(t=>t.length>=3&&!STOP.has(t)&&/[\p{L}]/u.test(t)))];}
export function normalizeReadingDocument(raw, maxChars=READ_LIMITS.documentChars) {
 if(!raw||!Array.isArray(raw.pages)) throw Error('Choose a PDF with selectable text first.');
 maxChars=clampInt(maxChars,0,READ_LIMITS.documentChars);
 const pages=[], usedNumbers=new Set(); let length=0,truncated=raw.truncated===true||raw.limited===true, skipped=0;
 for(let i=0;i<raw.pages.length;i++){
  if(i>=READ_LIMITS.pages||length>=maxChars){truncated=true;skipped+=raw.pages.length-i;break;}
  const p=raw.pages[i]??{};
  let no=clampInt(p.number??p.pageNumber??p.page,1,100000,i+1);
  if(usedNumbers.has(no)){no=i+1;while(usedNumbers.has(no))no++;}
  usedNumbers.add(no);
  let text=clean(p.text).replace(/\r\n?/g,'\n').trim();
  if(!text)continue;
  if(text.length>maxChars-length){text=text.slice(0,maxChars-length);truncated=true;}
  if(!text)continue;
  pages.push({number:no,text});length+=text.length;
 }
 return {name:nameOf(raw.name),pages,length,truncated,skipped,totalPages:Math.max(raw.pages.length,clampInt(raw.totalPages,0,100000,raw.pages.length))};
}
/* Keep verbatim, page-bounded quotations. Long source lines are split at word
 * boundaries only to be usable on smaller screens; citations identify page. */
export function passageText(text){
 const result=[];
 const paras=clean(text).split(/\n\s*\n/g);
 let segmenter;try{if(typeof Intl.Segmenter==='function')segmenter=new Intl.Segmenter(undefined,{granularity:'sentence'});}catch{}
 for(const para of paras){
  const normalized=squeeze(para);if(!normalized)continue;
  const chunks=segmenter?[...segmenter.segment(normalized)].map(x=>x.segment):normalized.split(/(?<=[.!?।])\s+/u);
  for(let chunk of chunks){chunk=chunk.trim();if(!chunk)continue;
   while(chunk.length>520){let end=chunk.lastIndexOf(' ',500);if(end<80)end=500;result.push(chunk.slice(0,end).trim());chunk=chunk.slice(end).trim();}
   if(chunk)result.push(chunk);
  }
 }
 return result;
}
const CACHE=new WeakMap(), INDEX_LIMITED=new WeakSet();
export function getPassages(doc) {
 if(CACHE.has(doc))return CACHE.get(doc);
 const passages=[];
 outer: for(const p of doc.pages)for(const t of passageText(p.text)){
  if(t.length<3)continue;
  passages.push({text:t,page:p.number,name:doc.name,id:doc.id??null,terms:terms(t),order:passages.length});
  if(passages.length>12000){passages.pop();INDEX_LIMITED.add(doc);break outer;}
 }
 CACHE.set(doc,passages);return passages;
}
export function indexCoverage(doc){const p=getPassages(doc);return {passages:p.length,limited:INDEX_LIMITED.has(doc),pages:doc.pages.length,totalPages:doc.totalPages??doc.pages.length,textLimited:doc.truncated===true};}
function corpus(docs){const all=[];for(const doc of docs)all.push(...getPassages(doc));return all;}
function priorities(passages){
 const counts=new Map();for(const p of passages)for(const t of p.terms)counts.set(t,(counts.get(t)||0)+1);
 return counts;
}
function rankedWords(passages){
 const c=priorities(passages);
 return [...c.entries()].sort((a,b)=>b[1]-a[1]||a[0].localeCompare(b[0]));
}
function compact(p){return {text:p.text,page:p.page,name:p.name,id:p.id};}
/** Ranked actual quotations; relevance is an overlap heuristic, not an answer generator. */
export function searchSources(docs,question,n=8){
 const q=[...new Set(words(String(question??'').slice(0,READ_LIMITS.queryChars)).filter(t=>!STOP.has(t)))].slice(0,24);
 if(!q.length)return [];
 const pp=corpus(docs),counts=priorities(pp),query=squeeze(question).toLocaleLowerCase();
 return pp.map(p=>{
  const toks=new Set([...p.terms,...words(p.text)]), hits=q.filter(t=>toks.has(t));
  const bonus=query.length>=3&&p.text.toLocaleLowerCase().includes(query)?2:0;
  const score=hits.reduce((a,t)=>a+Math.log(2+(pp.length+1)/((counts.get(t)||0)+1)),0)*(hits.length/q.length)+bonus;
  return {p,score,hits:hits.length};
 }).filter(x=>x.hits).sort((a,b)=>b.score-a.score||b.hits-a.hits||a.p.order-b.p.order).slice(0,clampInt(n,1,25,8)).map(x=>({...compact(x.p),matches:x.hits,queryTerms:q.length}));
}
export function extractiveSummary(docs,n=8){
 const pp=corpus(docs),freq=priorities(pp), candidates=pp.filter(p=>p.text.length>=18&&p.terms.length>=2);
 const seen=new Set(), selected=[];
 const ranked=(candidates.length?candidates:pp).map(p=>{
  const score=p.terms.reduce((a,t)=>a+Math.log1p(freq.get(t)||0),0)/Math.sqrt(Math.max(1,p.terms.length));
  return {p,score:score/(1+Math.max(0,p.text.length-360)/520)};
 }).sort((a,b)=>b.score-a.score||a.p.order-b.p.order);
 // Prefer spread across pages/documents before allowing another quote per page.
 for(const unique of [true,false])for(const {p} of ranked){
  const key=squeeze(p.text).toLocaleLowerCase(),pageKey=String(p.id??p.name)+'|'+p.page;
  if(seen.has(key)||unique&&seen.has(pageKey))continue;
  selected.push(p);seen.add(key);seen.add(pageKey);
  if(selected.length>=clampInt(n,1,25,8))return selected.map(compact);
 }
 return selected.map(compact);
}
function regexEsc(s){return s.replace(/[.*+?^${}()|[\]\\]/g,'\\$&');}
function maskedSentence(p,word){
 const pattern=new RegExp('(^|[^\\p{L}\\p{M}\\p{N}])('+regexEsc(word)+')(?=$|[^\\p{L}\\p{M}\\p{N}])','giu');
 let answer='';const prompt=p.text.replace(pattern,(_,boundary,actual)=>{if(!answer)answer=actual;return boundary+'____';});
 if(!answer||prompt===p.text)return null;
 return {prompt,answer,source:compact(p)};
}
export function makeFlashcards(docs,n=12){
 const pp=corpus(docs),freq=new Map(rankedWords(pp).map((x,i)=>[x[0],i])),result=[],used=new Set(),seenPassages=new Set();
 const main=extractiveSummary(docs,25);
 const ordered=main.map(p=>pp.find(x=>x.text===p.text&&x.page===p.page&&x.id===p.id&&x.name===p.name)).filter(Boolean);
 ordered.push(...pp);
 for(const p of ordered){
  if(p.text.length<18||p.text.length>350||seenPassages.has(p))continue;
  seenPassages.add(p);
  const choices=p.terms.filter(t=>t.length>=4&&!used.has(t)).sort((a,b)=>freq.get(a)-freq.get(b));
  for(const keyword of choices){
   const card=maskedSentence(p,keyword);if(!card)continue;used.add(keyword);result.push(card);break;
  }
  if(result.length>=clampInt(n,1,30,12))break;
 }
 return result;
}
/* Cloze quizzes are scoreable exact-source recall, not generated questions.
 * Distractors are other source terms, chosen deterministically and labelled. */
export function makeQuiz(docs,n=10){
 const all=corpus(docs),pool=rankedWords(all).map(x=>x[0]),cards=makeFlashcards(docs,n),result=[];
 for(let i=0;i<cards.length;i++){
  const card=cards[i], key=card.answer.toLocaleLowerCase();
  const alt=pool.filter(t=>t!==key&&Math.abs(t.length-key.length)<=5&&!card.source.text.toLocaleLowerCase().includes(t)).slice(0,3);
  const options=alt.length>=2?[...alt,key]:[];
  if(options.length){const index=(i*7+1)%options.length;options.splice(options.indexOf(key),1);options.splice(index,0,card.answer);}
  result.push({...card,options});
 }
 return result;
}
export function topicMap(docs,n=6){
 const pp=corpus(docs), result=[];
 for(const [term,count] of rankedWords(pp).slice(0,clampInt(n,1,12,6))){
  const hits=pp.filter(p=>p.terms.includes(term));
  const quote=hits.find(p=>p.text.length>=20)||hits[0];
  if(quote) result.push({term,count,source:compact(quote)});
 }
 return result;
}
export function studyGuide(docs){
 return {keyPassages:extractiveSummary(docs,8),topics:topicMap(docs,8),cards:makeFlashcards(docs,8)};
}
export function storyboard(docs,n=6){
 return extractiveSummary(docs,n).map((p,i)=>({slide:i+1,...p,heading:'Read & recall'}));
}
const e=(document,tag,cls,text)=>{const x=document.createElement(tag);if(cls)x.className=cls;if(text!==undefined)x.textContent=String(text);return x;};
const btn=(document,text,run,cls='rt-button')=>{const x=e(document,'button',cls,text);x.type='button';x.addEventListener('click',run);return x;};
const at=(document,card)=>e(document,'span','rt-source',card.name+' • page '+card.page);
function localDownload(window,document,name,text){
 const blob=new Blob([text],{type:'text/plain;charset=utf-8'}),url=window.URL.createObjectURL(blob);
 const a=e(document,'a');a.href=url;a.download=name.replace(/[^\p{L}\p{N}._ -]/gu,'_').slice(0,110);document.body.append(a);a.click();a.remove();window.setTimeout(()=>window.URL.revokeObjectURL(url),1500);
}
/** Records an original, silent visual recap from bounded source excerpts; no external video service. */
export async function makeRecapVideo(d,slides,{signal,progress=()=>{}}={}){
 const w=d.defaultView,c=d.createElement('canvas');c.width=960;c.height=540;
 if(typeof c.captureStream!=='function'||typeof w.MediaRecorder!=='function')throw Error('This device does not support local video recording. Save the storyboard instead.');
 const mime=['video/webm;codecs=vp8','video/webm;codecs=vp9','video/webm'].find(t=>w.MediaRecorder.isTypeSupported(t));
 if(!mime)throw Error('WebM recording is unavailable on this device.');
 const cards=slides.slice(0,6);if(!cards.length)throw Error('Add source text first.');
 const ctx=c.getContext('2d');if(!ctx)throw Error('Video canvas not available.');
 const wrap=(t,max)=>{const lines=[];let line='';for(const word of String(t).split(/\s+/)){let q=line?line+' '+word:word;if(ctx.measureText(q).width>max&&line){lines.push(line);line=word;}else line=q;}if(line)lines.push(line);return lines;};
 const duration=3000,total=duration*cards.length;
 function draw(ms){
  const index=Math.min(cards.length-1,Math.floor(ms/duration)),p=cards[index];ctx.fillStyle='#101d35';ctx.fillRect(0,0,960,540);
  ctx.fillStyle='#35b3a1';ctx.fillRect(0,0,960,13);ctx.fillStyle='#a9c8ed';ctx.font='700 18px system-ui';ctx.fillText('NEPAL DOCUMENT STUDIO · LOCAL RECAP',55,58);
  ctx.fillStyle='#edf5ff';ctx.font='700 35px system-ui';ctx.fillText('Source passage '+(index+1)+' / '+cards.length,55,126);
  ctx.font='28px system-ui';const text=String(p.text).slice(0,280)+(String(p.text).length>280?'…':'');const lines=wrap(text,850);for(let i=0;i<Math.min(8,lines.length);i++)ctx.fillText(lines[i].slice(0,125),55,190+i*35);
  ctx.font='18px system-ui';ctx.fillStyle='#a9c8ed';ctx.fillText(String(p.name).slice(0,58)+' · page '+p.page,55,490);
  ctx.fillStyle='#29435e';ctx.fillRect(55,510,850,5);ctx.fillStyle='#35b3a1';ctx.fillRect(55,510,850*Math.min(1,ms/total),5);
 }
 draw(0);
 const stream=c.captureStream(12),rec=new w.MediaRecorder(stream,{mimeType:mime,videoBitsPerSecond:1600000}),chunks=[];
 let timer,aborted=false;const stop=()=>{aborted=true;if(rec.state!=='inactive')rec.stop();};
 try{return await new Promise((resolve,reject)=>{
  rec.ondataavailable=e=>{if(e.data?.size)chunks.push(e.data);};
  rec.onerror=()=>reject(Error('Local video recording failed.'));
  rec.onstop=()=>{if(aborted){reject(Error('Video creation cancelled.'));return;}const blob=new Blob(chunks,{type:'video/webm'});if(blob.size<1||blob.size>40*1024*1024){reject(Error('Video output was empty or too large.'));return;}resolve(blob);};
  if(signal?.aborted){reject(Error('Video creation cancelled.'));return;}signal?.addEventListener('abort',stop,{once:true});
  rec.start(500);const start=performance.now();timer=w.setInterval(()=>{const elapsed=Math.min(total,performance.now()-start);draw(elapsed);progress(Math.min(100,Math.floor(elapsed/total*100)));if(elapsed>=total&&rec.state!=='inactive'){w.clearInterval(timer);rec.stop();}},83);
 });}finally{if(timer)w.clearInterval(timer);signal?.removeEventListener('abort',stop);for(const track of stream.getTracks())track.stop();c.width=c.height=1;}
}
export function mountReadingTools(container,{extractText,report=()=>{},saveText,speakNative,stopNative,saveVideo}={}){
 if(!container||typeof extractText!=='function')throw Error('Reading tools need a document text extractor.');
 const d=container.ownerDocument,w=d.defaultView;
 let spaces=[{id:1,name:'My workspace',docs:[]}],sid=1,did=null,mode='read',pageIndex=0,busy=false,stamp=0,disposed=false,nextId=2;
 let quizAt=0,quizResults=[],flashAt=0,revealed=false,slideAt=0,query='',notes='',fontScale=112;
 let videoController=null;let speechToken=0,voiceURI='',speechMode='stopped',speechProgress='',voiceRate=1.0,nativePart=0;
 const box=e(d,'section','rt-panel');box.setAttribute('aria-label','Local reading and study tools');container.append(box);
 const mast=e(d,'div','rt-mast'), intro=e(d,'div','rt-intro');
 intro.append(e(d,'p','rt-eyebrow','DOCUMENT STUDIO • PRIVATE ON THIS DEVICE'),e(d,'h2','rt-title','Read, explore & study'),e(d,'p','rt-note','Use selectable PDF text to read, search and learn. These tools use source excerpts and simple local ranking, not generative AI. Nothing is uploaded.'));
 const clearBtn=btn(d,'Clear session',clear,'rt-button rt-secondary');
 mast.append(intro,clearBtn);box.append(mast);
 const toolbar=e(d,'div','rt-toolbar');
 const loadBtn=btn(d,'＋ Add current PDF',()=>load(),'rt-button rt-primary');
 const stateLabel=e(d,'p','rt-state','No documents added.');stateLabel.setAttribute('role','status');stateLabel.setAttribute('aria-live','polite');
 toolbar.append(loadBtn,stateLabel);box.append(toolbar);
 const selector=e(d,'div','rt-selectors'),spaceSelect=e(d,'select','rt-select'),docSelect=e(d,'select','rt-select');
 const label=(text,input)=>{const l=e(d,'label','rt-label',text);l.append(input);return l;};
 selector.append(label('Session space',spaceSelect),label('Reading document',docSelect));box.append(selector);
 const modes=e(d,'nav','rt-modes');modes.setAttribute('aria-label','Reading and study tools');
 const modeButtons=new Map();
 for(const [key,title,icon] of READING_MODES){
  const b=btn(d,'',()=>switchMode(key));b.className='rt-mode';b.append(e(d,'span','rt-icon',icon),e(d,'span','rt-mode-name',title));b.setAttribute('aria-pressed','false');modes.append(b);modeButtons.set(key,b);
 }
 box.append(modes);
 const body=e(d,'div','rt-body');box.append(body);
 const status=e(d,'p','rt-status');status.setAttribute('role','status');status.setAttribute('aria-live','polite');box.append(status);
 function message(text){status.textContent=String(text);try{report(String(text));}catch{}}
 function space(){return spaces.find(s=>s.id===sid)||spaces[0];}
 function docs(){return space().docs;}
 function activeDoc(){return docs().find(c=>c.id===did)||docs()[0]||null;}
 function resetStudy(){videoController?.abort();videoController=null;pageIndex=0;nativePart=0;quizAt=0;quizResults=[];flashAt=0;revealed=false;slideAt=0;query='';notes='';stopSpeech();}
 function selectDoc(id){did=id;resetStudy();render();}
 function chooseSpace(id){sid=id;did=docs()[0]?.id??null;resetStudy();render();}
 function option(v,t){const x=e(d,'option','',t);x.value=String(v);return x;}
 spaceSelect.addEventListener('change',()=>chooseSpace(Number(spaceSelect.value)));
 docSelect.addEventListener('change',()=>selectDoc(Number(docSelect.value)));
 function selectors(){
  spaceSelect.replaceChildren(...spaces.map(s=>option(s.id,s.name+' ('+s.docs.length+')')));spaceSelect.value=String(sid);
  if(docs().length){if(!activeDoc()||!docs().some(c=>c.id===did))did=docs()[0].id;docSelect.replaceChildren(...docs().map(doc=>option(doc.id,doc.name)));docSelect.value=String(did);}else{docSelect.replaceChildren(option('','No documents'));did=null;}
  docSelect.disabled=!docs().length;loadBtn.disabled=busy;clearBtn.disabled=spaces.length===1&&!spaces[0].docs.length&&!busy;
  const amount=spaces.reduce((s,x)=>s+x.docs.length,0);
  stateLabel.textContent=busy?'Extracting text on your device…':amount?amount+' document'+(amount===1?'':'s')+' in this session • not saved between visits':'No documents added.';
  for(const [key,b] of modeButtons){b.setAttribute('aria-pressed',String(key===mode));b.classList.toggle('rt-active',key===mode);}
 }
 async function load(raw){
  if(disposed||busy)return false;
  if(spaces.reduce((s,x)=>s+x.docs.length,0)>=READ_LIMITS.documents){message('Session is full. Remove a document first.');return false;}
  busy=true;const token=++stamp,spaceId=sid;selectors();message('Reading selectable PDF text locally…');
  try{
   const data=raw??await extractText();
   if(disposed||token!==stamp)return false;
   const remain=READ_LIMITS.sessionChars-spaces.flatMap(s=>s.docs).reduce((n,x)=>n+x.length,0);
   if(remain<=0)throw Error('Session text limit reached. Remove a document first.');
   const doc=normalizeReadingDocument(data,remain);if(!doc.pages.length)throw Error('No selectable text found. Image-only scans need OCR before using these tools.');
   const target=spaces.find(s=>s.id===spaceId);if(!target)return false;
   const duplicate=target.docs.find(x=>x.name===doc.name&&x.length===doc.length&&x.pages.length===doc.pages.length&&x.pages.every((p,i)=>p.number===doc.pages[i].number&&p.text===doc.pages[i].text));
   if(duplicate){sid=spaceId;did=duplicate.id;resetStudy();message('This text is already in the selected space.');return true;}
   doc.id=nextId++;target.docs.push(doc);sid=spaceId;did=doc.id;resetStudy();
   message('Added '+doc.name+' • '+doc.pages.length+' readable page'+(doc.pages.length===1?'':'s')+'.'+(doc.truncated?' Input reached the local text limit; results cover added text only.':''));return true;
  }catch(err){if(!disposed&&token===stamp)message(err?.message||'Unable to read this document.');return false;}
  finally{if(!disposed&&token===stamp){busy=false;render();}}
 }
 function clear(){stamp++;videoController?.abort();videoController=null;busy=false;spaces=[{id:nextId++,name:'My workspace',docs:[]}];sid=spaces[0].id;did=null;resetStudy();render();message('Session cleared. No study text has been retained by this module.');}
 function switchMode(key,scroll=false){
  if(!READING_MODES.some(x=>x[0]===key))key='read';
  if(mode!==key){stopSpeech();quizAt=0;quizResults=[];flashAt=0;revealed=false;slideAt=0;mode=key;notes='';}
  render();if(scroll&&typeof box.scrollIntoView==='function')box.scrollIntoView({block:'start',behavior:'smooth'});
 }
 function sourceCard(p){
  const card=e(d,'article','rt-quote'),q=e(d,'blockquote','',p.text??p.source?.text);const cite=at(d,p.source??p);
  const source=p.source??p;const b=btn(d,'Read source page',()=>{
   const s=spaces.find(x=>x.docs.some(y=>y.id===source.id));const doc=s?.docs.find(x=>x.id===source.id);
   if(!doc)return;
   sid=s.id;did=doc.id;resetStudy();pageIndex=Math.max(0,doc.pages.findIndex(x=>x.number===source.page));mode='read';render();
  },'rt-button rt-small');
  card.append(q,cite,b);return card;
 }
 function empty(text='Add the current PDF to a local space first.'){
  body.append(e(d,'div','rt-empty',text));
 }
 function head(title,description){body.append(e(d,'h3','rt-heading',title),e(d,'p','rt-note',description));}
 function pager(index,count,onChange,nextText='Next',prevText='Previous'){
  const r=e(d,'div','rt-pager');const prev=btn(d,prevText,()=>onChange(index-1)),next=btn(d,nextText,()=>onChange(index+1));prev.disabled=index===0;next.disabled=index>=count-1;
  r.append(prev,e(d,'span','rt-note',(index+1)+' of '+count),next);return r;
 }
 function exportNotes(title,value){
  const coverage=docs().map(x=>({name:x.name,...indexCoverage(x)}));
  value='Coverage: '+coverage.map(c=>c.name+' '+c.pages+'/'+c.totalPages+' readable pages; '+c.passages+' indexed passages'+(c.limited||c.textLimited?' (partial)':'')).join(' | ')+'\n\n'+value;
  const b=btn(d,'Save text copy',async()=>{
   try{if(typeof saveText==='function')await saveText(title+'.txt',value);else localDownload(w,d,title+'.txt',value);message('Text copy prepared.');}
   catch(err){message(err?.message||'Could not save text.');}
  },'rt-button rt-secondary');body.append(b);
 }
 function quotesText(p){return p.map(x=>'['+x.name+' • page '+x.page+']\n'+x.text).join('\n\n');}
 function renderRead(doc){
  head('Reflow reader','A readable text view, not a recreation of the original PDF layout. Tables, figures, scanned pages and some column order may not be reproduced.');
  pageIndex=clampInt(pageIndex,0,doc.pages.length-1);const p=doc.pages[pageIndex];
  const ctrl=e(d,'div','rt-row'), pages=e(d,'select','rt-select');
  pages.replaceChildren(...doc.pages.map((x,i)=>option(i,'Page '+x.number)));pages.value=String(pageIndex);
  pages.addEventListener('change',()=>{pageIndex=Number(pages.value);render()});
  const slider=e(d,'input','rt-range');slider.type='range';slider.min='90';slider.max='190';slider.step='2';slider.value=String(fontScale);
  const article=e(d,'article','rt-reflow');article.style.fontSize=fontScale+'%';article.textContent=p.text;
  slider.addEventListener('input',()=>{fontScale=Number(slider.value);article.style.fontSize=fontScale+'%'});
  ctrl.append(label('Jump to page',pages),label('Text size',slider));body.append(ctrl,article,pager(pageIndex,doc.pages.length,i=>{pageIndex=i;render()},'Next page','Previous page'));
  exportNotes(doc.name+' - extracted text',doc.pages.map(x=>'Page '+x.number+'\n'+x.text).join('\n\n'));
 }
 function synth(){try{return w.speechSynthesis??null;}catch{return null;}}
 function voices(){try{return (synth()?.getVoices?.()||[]).filter(v=>v.localService===true&&v.voiceURI);}catch{return [];}}
 function updateSpeech(){const el=box.querySelector('.rt-speech-status');if(el)el.textContent=speechProgress||'Stopped';}
 function stopSpeech(){
  speechToken++;
  if(speechMode==='native')try{Promise.resolve(stopNative?.()).catch(()=>{});}catch{}
  else if(speechMode!=='stopped')try{synth()?.cancel()}catch{}
  speechMode='stopped';speechProgress='Stopped';updateSpeech();
 }
 function speechChunks(doc,index,remaining=false){
  const pp=remaining?doc.pages.slice(index):[doc.pages[index]];const out=[];
  for(const p of pp){for(const quote of passageText(p.text)){
   // Many devices reject long utterances. Split at words with a modest cap.
   let rest=quote;while(rest.length>240){let k=rest.lastIndexOf(' ',230);if(k<45)k=230;out.push({text:rest.slice(0,k),page:p.number});rest=rest.slice(k).trim();}if(rest)out.push({text:rest,page:p.number});
  }}return out;
 }
 function playSpeech(doc,remaining){
  stopSpeech();
  const voice=voices().find(v=>v.voiceURI===voiceURI),s=synth();
  if(!voice||!s||typeof w.SpeechSynthesisUtterance!=='function'){message('No verified local speech voice is available on this device.');return;}
  const segments=speechChunks(doc,pageIndex,remaining);if(!segments.length){message('There is no readable text on that page.');return;}
  let index=0;const token=++speechToken;speechMode='playing';
  const next=()=>{
   if(disposed||token!==speechToken)return;
   if(index>=segments.length){speechMode='stopped';speechProgress='Finished reading.';updateSpeech();return;}
   const part=segments[index++];
   const u=new w.SpeechSynthesisUtterance(part.text);u.voice=voice;u.lang=voice.lang;u.rate=voiceRate;
   u.onend=()=>next();
   u.onerror=()=>{if(token===speechToken){stopSpeech();speechProgress='Speech could not continue. Check installed offline voices.';updateSpeech();}};
   speechProgress='Reading page '+part.page+' • segment '+index+' of '+segments.length;updateSpeech();
   try{s.speak(u);}catch{stopSpeech();message('This WebView or browser cannot play local speech.');}
  };
  next();
 }
 function renderNativeListen(doc){
  pageIndex=clampInt(pageIndex,0,doc.pages.length-1);const p=doc.pages[pageIndex],pages=e(d,'select','rt-select');
  pages.replaceChildren(...doc.pages.map((x,i)=>option(i,'Page '+x.number)));pages.value=String(pageIndex);
  pages.addEventListener('change',()=>{stopSpeech();pageIndex=Number(pages.value);nativePart=0;render();});
  const parts=[];let rest=p.text;
  while(rest.length>3500){let end=rest.lastIndexOf(' ',3450);if(end<250)end=3450;parts.push(rest.slice(0,end));rest=rest.slice(end).trim();}
  if(rest)parts.push(rest);
  nativePart=clampInt(nativePart,0,parts.length-1);
  const text=parts[nativePart];body.append(label('Page to read',pages),e(d,'p','rt-note','Android offline voice bridge • Select each part manually. Playback delivery is managed by the device.'));
  const preview=e(d,'article','rt-reflow');preview.textContent=text;preview.style.maxHeight='14rem';body.append(preview);
  const actions=e(d,'div','rt-row');
  actions.append(btn(d,'Play selected part',async()=>{
   stopSpeech();const token=++speechToken;speechMode='native';speechProgress='Requested page '+p.number+' • part '+(nativePart+1);updateSpeech();
   try{
    const result=await speakNative(text);
    if(disposed||token!==speechToken)return;
    if(result===false||result?.ok===false)throw Error(result?.message||'No local Android voice available.');
    speechProgress='Sent selected text to Android local speech. Use Stop to end playback.';updateSpeech();
   }catch(err){if(token===speechToken){stopSpeech();speechProgress=err?.message||'Android voice could not start.';updateSpeech();message(speechProgress);}}
  },'rt-button rt-primary'),btn(d,'Stop',stopSpeech));body.append(actions,pager(nativePart,parts.length,i=>{stopSpeech();nativePart=i;render()},'Next part','Previous part'));
  const info=e(d,'p','rt-speech-status',speechProgress||'Stopped');info.setAttribute('role','status');body.append(info);
 }
 function renderListen(doc){
  head('Read aloud','Speech only uses voices that your device marks as local (offline). Cloud speech voices are not offered. Install a suitable offline voice in your system settings if one is missing.');
  const list=voices();
  if((!list.length||typeof w.SpeechSynthesisUtterance!=='function')&&typeof speakNative==='function'&&typeof stopNative==='function'){
   renderNativeListen(doc);return;
  }
  if(!list.length||typeof w.SpeechSynthesisUtterance!=='function'){empty('No local speech voice is available in this browser or WebView. You can still use the text reader.');return;}
  const voice=e(d,'select','rt-select');voice.replaceChildren(...list.map(v=>option(v.voiceURI,v.name+' • '+v.lang)));
  if(!list.some(v=>v.voiceURI===voiceURI))voiceURI=list[0].voiceURI;voice.value=voiceURI;voice.addEventListener('change',()=>{stopSpeech();voiceURI=voice.value;});
  pageIndex=clampInt(pageIndex,0,doc.pages.length-1);const pages=e(d,'select','rt-select');pages.replaceChildren(...doc.pages.map((p,i)=>option(i,'Page '+p.number)));pages.value=String(pageIndex);pages.addEventListener('change',()=>{stopSpeech();pageIndex=Number(pages.value)});
  const speed=e(d,'select','rt-select');speed.replaceChildren(...[.75,1,1.25,1.5].map(k=>option(k,k+'×')));speed.value=String(voiceRate);speed.addEventListener('change',()=>{stopSpeech();voiceRate=Number(speed.value)});
  const row=e(d,'div','rt-row');row.append(label('Local voice',voice),label('Start page',pages),label('Speed',speed));body.append(row);
  const actions=e(d,'div','rt-row');
  actions.append(btn(d,'Play selected page',()=>playSpeech(doc,false),'rt-button rt-primary'),btn(d,'Read remaining pages',()=>playSpeech(doc,true)),btn(d,'Pause / resume',()=>{
   try{const s=synth();if(speechMode==='playing'){s.pause();speechMode='paused';speechProgress='Paused';}else if(speechMode==='paused'){s.resume();speechMode='playing';speechProgress='Reading…';}updateSpeech();}catch{stopSpeech();}
  }),btn(d,'Stop',stopSpeech));
  const info=e(d,'p','rt-speech-status',speechProgress||'Stopped');info.setAttribute('role','status');
  body.append(actions,info);
 }
 function renderSpaces(){
  head('Document spaces','Create local session folders and add the current PDF to your selected space. Study includes all documents in that space. These groups are not synced or kept after a reload.');
  const row=e(d,'div','rt-row'),input=e(d,'input','rt-input');input.type='text';input.maxLength=80;input.placeholder='e.g. Work or exam revision';
  function create(student=false){
   if(spaces.length>=READ_LIMITS.spaces){message('Session space limit reached. Remove an unused space.');return;}
   const val=student?'Student Space':squeeze(input.value).slice(0,80);if(!val){message('Enter a space name.');return;}
   const s={id:nextId++,name:val,docs:[]};spaces.push(s);chooseSpace(s.id);message('Created local '+val+'.');
  }
  row.append(label('New space name',input),btn(d,'Create space',()=>create(false),'rt-button rt-primary'),btn(d,'New Student Space',()=>create(true)));body.append(row);
  const cards=e(d,'div','rt-list');
  for(const s of spaces){
   const card=e(d,'article','rt-space'),title=e(d,'h4','',s.name),actions=e(d,'div','rt-row');
   actions.append(btn(d,s.id===sid?'Selected':'Open',()=>chooseSpace(s.id),'rt-button rt-small'));
   if(s.docs.length)actions.append(btn(d,'Remove space',()=>{
    // Explicit action removes only local session data, never original files.
    spaces=spaces.filter(x=>x!==s);if(!spaces.length)spaces=[{id:nextId++,name:'My workspace',docs:[]}];if(sid===s.id)chooseSpace(spaces[0].id);else render();message('Local space removed. Original files are unchanged.');
   },'rt-button rt-small rt-secondary'));
   else if(spaces.length>1)actions.append(btn(d,'Remove empty space',()=>{spaces=spaces.filter(x=>x!==s);if(sid===s.id)chooseSpace(spaces[0].id);else render();},'rt-button rt-small rt-secondary'));
   card.append(title,e(d,'p','rt-note',s.docs.length+' document'+(s.docs.length===1?'':'s')+' • '+(s.id===sid?'current space':'session space')),actions);
   for(const doc of s.docs){
    const item=e(d,'div','rt-doc-row'),details=e(d,'div');details.append(e(d,'strong','',doc.name),e(d,'p','rt-note',doc.pages.length+' readable pages'+(doc.truncated?' • capped text':'')));
    const open=btn(d,'Read',()=>{sid=s.id;did=doc.id;resetStudy();mode='read';render()},'rt-button rt-small');
    const remove=btn(d,'Remove',()=>{s.docs=s.docs.filter(x=>x!==doc);if(did===doc.id){did=null;resetStudy();}render();message('Removed session text. Original PDF is unchanged.');},'rt-button rt-small rt-secondary');item.append(details,open,remove);card.append(item);
   }cards.append(card);
  }body.append(cards);
 }
 function renderSearch(){
  head('Ask your documents','Find relevant source quotations in the current session space. This is local keyword search, not an AI answer or an analysis of meaning. Always read the cited page.');
  const row=e(d,'div','rt-row'),input=e(d,'input','rt-input');input.type='search';input.maxLength=READ_LIMITS.queryChars;input.value=query;input.placeholder='What does the document say about…?';
  const results=e(d,'div','rt-list');
  function run(){
   query=input.value;results.replaceChildren();const hits=searchSources(docs(),query,10);
   if(!query.trim()){results.append(e(d,'p','rt-empty','Enter a topic or question.'));return;}
   if(!hits.length){results.append(e(d,'p','rt-empty','No matching source passages. Try a shorter keyword or add another PDF.'));return;}
   results.append(e(d,'p','rt-note',hits.length+' relevant excerpt'+(hits.length===1?'':'s')+' • ranked by query words, not semantic understanding.'));
   for(const p of hits)results.append(sourceCard(p));
   notes=quotesText(hits);
  }
  input.addEventListener('keydown',ev=>{if(ev.key==='Enter'){ev.preventDefault();run();}});row.append(label('Search question',input),btn(d,'Find passages',run,'rt-button rt-primary'));body.append(row,results);if(query)run();
 }
 function renderSummary(){
  head('Extractive summary','Highlight important original passages from all documents in this space using local term frequency. This cannot infer missing facts or generate a new summary.');
  const hits=extractiveSummary(docs(),10);if(!hits.length){empty('Not enough selectable text to summarise.');return;}
  for(const p of hits)body.append(sourceCard(p));exportNotes(space().name+' - source summary',quotesText(hits));
 }
 function renderFlashcards(){
  head('Flashcards','Practise recalling words missing from exact source sentences. These are automated cloze cards, so check source context.');
  const cards=makeFlashcards(docs(),16);
  if(!cards.length){empty('Not enough source text to create flashcards. Add a text-rich PDF.');return;}
  flashAt=clampInt(flashAt,0,cards.length-1);const c=cards[flashAt];const card=e(d,'article','rt-lesson');
  card.append(e(d,'p','rt-eyebrow','COMPLETE THE SOURCE SENTENCE'),e(d,'p','rt-prompt',c.prompt));
  if(revealed){card.append(e(d,'p','rt-answer','Answer: '+c.answer),sourceCard(c.source));}
  const reveal=btn(d,revealed?'Hide answer':'Reveal answer',()=>{revealed=!revealed;render()},'rt-button rt-primary');reveal.setAttribute('aria-expanded',String(revealed));
  card.append(reveal);body.append(card,pager(flashAt,cards.length,i=>{flashAt=i;revealed=false;render()}));
  exportNotes(space().name+' - flashcards',cards.map((q,j)=>'Card '+(j+1)+'\n'+q.prompt+'\nAnswer: '+q.answer+'\n'+q.source.name+' • page '+q.source.page).join('\n\n'));
 }
 function renderQuiz(){
  head('Source quiz','Fill-the-blank recall using actual document sentences. Questions test exact words, not broad knowledge or comprehension.');
  const questions=makeQuiz(docs(),12);if(!questions.length){empty('Add a selectable-text study source to make quiz questions.');return;}
  quizAt=clampInt(quizAt,0,questions.length-1);const q=questions[quizAt],answer=quizResults[quizAt];
  const card=e(d,'article','rt-lesson');card.append(e(d,'p','rt-eyebrow','QUESTION '+(quizAt+1)+' / '+questions.length),e(d,'p','rt-prompt',q.prompt));
  const input=e(d,'input','rt-input');input.maxLength=100;input.type='text';input.placeholder='Your missing word';
  function submit(value){if(!value.trim()||quizResults[quizAt])return;quizResults[quizAt]={value,correct:squeeze(value).toLocaleLowerCase()===squeeze(q.answer).toLocaleLowerCase()};render();}
  if(!answer){
   if(q.options.length>=3){const options=e(d,'div','rt-quiz-options');for(const val of q.options)options.append(btn(d,val,()=>submit(val)));card.append(options);}
   else{input.addEventListener('keydown',ev=>{if(ev.key==='Enter'){ev.preventDefault();submit(input.value);}});card.append(label('Your answer',input),btn(d,'Check answer',()=>submit(input.value),'rt-button rt-primary'));}
  }else{card.append(e(d,'p','rt-answer',answer.correct?'Correct!':'Review the source — your answer was '+answer.value+'.'),e(d,'p','rt-note','Source word: '+q.answer),sourceCard(q.source));}
  const done=quizResults.filter(Boolean).length,correct=quizResults.filter(x=>x?.correct).length;body.append(card,e(d,'p','rt-score',correct+' correct • '+done+' answered of '+questions.length),pager(quizAt,questions.length,i=>{quizAt=i;render()}),btn(d,'Restart quiz',()=>{quizResults=[];quizAt=0;render()},'rt-button rt-secondary'));
 }
 function renderMap(){
  head('Topic map','Explore recurring words and related source excerpts. The links indicate repeated terms in text, not verified causal or semantic relationships.');
  const nodes=topicMap(docs(),8);if(!nodes.length){empty('No useful source terms found.');return;}
  const hub=e(d,'div','rt-hub',space().name+' • '+docs().length+' sources');
  const grid=e(d,'div','rt-map');
  for(const node of nodes){const card=e(d,'article','rt-node'),detail=e(d,'details');detail.append(e(d,'summary','',node.term+' • '+node.count+' passages'),sourceCard(node.source));card.append(detail);grid.append(card);}
  body.append(hub,grid);
 }
 function renderGuide(){
  head('Study guide','A structured, source-grounded revision sheet: recurring topics, key original passages and self-test prompts.');
  const g=studyGuide(docs());if(!g.keyPassages.length){empty('Not enough readable source text.');return;}
  body.append(e(d,'h4','rt-subheading','Study these topics'));
  const topics=e(d,'ul','rt-topic-list');for(const t of g.topics)topics.append(e(d,'li','',t.term+' • '+t.count+' passages ('+t.source.name+', p. '+t.source.page+')'));body.append(topics,e(d,'h4','rt-subheading','Essential source passages'));
  for(const p of g.keyPassages.slice(0,6))body.append(sourceCard(p));
  body.append(e(d,'h4','rt-subheading','Test yourself'));
  for(const card of g.cards){const details=e(d,'details','rt-review');details.append(e(d,'summary','',card.prompt),e(d,'p','rt-answer','Answer: '+card.answer),at(d,card.source));body.append(details);}
  exportNotes(space().name+' - study guide','Topics\n'+g.topics.map(t=>'- '+t.term+' ('+t.count+' passages)').join('\n')+'\n\nSource passages\n'+quotesText(g.keyPassages)+'\n\nRecall prompts\n'+g.cards.map(c=>c.prompt+'\nAnswer: '+c.answer+' • '+c.source.name+', p. '+c.source.page).join('\n\n'));
 }
 function renderStoryboard(){
  head('Visual recap','Slide-by-slide reading recap from source excerpts. Where supported, export a silent local WebM video. No AI narration or online video generation.');
  const slides=storyboard(docs(),8);if(!slides.length){empty('Not enough source text for a storyboard.');return;}
  slideAt=clampInt(slideAt,0,slides.length-1);const slide=slides[slideAt],stage=e(d,'article','rt-slide');
  stage.append(e(d,'p','rt-eyebrow','RECAP • '+slide.slide+' / '+slides.length),e(d,'h4','',slide.heading),e(d,'blockquote','',slide.text),at(d,slide));
  body.append(stage,pager(slideAt,slides.length,i=>{slideAt=i;render()},'Next slide','Previous slide'));
  exportNotes(space().name+' - recap storyboard',slides.map(s=>'Slide '+s.slide+'\n'+s.text+'\n'+s.name+' • page '+s.page).join('\n\n'));
  if(typeof saveVideo==='function'&&typeof w.MediaRecorder==='function'&&typeof d.createElement('canvas').captureStream==='function'){
   const state=e(d,'p','rt-note','Creates up to 18 seconds from six source passages. Keep this view open.');
   const make=btn(d,'Create silent recap video',async()=>{
    if(videoController)return;const controller=new AbortController(),generation=stamp;videoController=controller;make.disabled=true;cancel.disabled=false;
    try{const blob=await makeRecapVideo(d,slides,{signal:controller.signal,progress:p=>state.textContent='Recording locally · '+p+'%'});
     if(controller.signal.aborted||generation!==stamp||disposed)return;await saveVideo('Nepal Print recap.webm',blob,controller.signal);if(controller.signal.aborted||generation!==stamp||disposed)return;state.textContent='Silent video saved or ready for download.';message('Local video recap created.');
    }catch(e){if(!controller.signal.aborted&&generation===stamp&&!disposed){state.textContent=e?.message||'Unable to generate video.';message(state.textContent);}}
    finally{if(videoController===controller)videoController=null;make.disabled=false;cancel.disabled=true;}
   },'rt-button rt-primary');
   const cancel=btn(d,'Cancel video',()=>videoController?.abort());cancel.disabled=true;body.append(make,cancel,state);
  }else body.append(e(d,'p','rt-note','Video recording is unavailable here; the storyboard can still be saved.'));

 }
 function render(){
  if(disposed)return;if(mode!=='storyboard'&&videoController)videoController.abort();selectors();body.replaceChildren();
  if(mode==='spaces'){renderSpaces();return;}
  const doc=activeDoc();if(!doc){head(READING_MODES.find(x=>x[0]===mode)?.[1]||'Reader','Add a PDF to begin local reading and study.');empty();return;}
  const coverage=docs().map(x=>({name:x.name,...indexCoverage(x)}));
  body.append(e(d,'p','rt-note',coverage.map(c=>c.name+': '+c.pages+' readable / '+c.totalPages+' source pages; '+c.passages+' indexed passages'+(c.limited?' (index capped)':'')).join(' • ')));
  if(coverage.some(x=>x.textLimited||x.limited))body.append(e(d,'p','rt-warning','One or more sources reached a local text or passage limit. Search, summary, quiz and other study results cover only indexed text, not the complete PDF.'));
  switch(mode){
   case 'read':renderRead(doc);break;
   case 'listen':renderListen(doc);break;
   case 'search':renderSearch();break;
   case 'summary':renderSummary();break;
   case 'flashcards':renderFlashcards();break;
   case 'quiz':renderQuiz();break;
   case 'mindmap':renderMap();break;
   case 'guide':renderGuide();break;
   case 'storyboard':renderStoryboard();break;
  }
 }
 const onVoices=()=>{if(!disposed&&mode==='listen'&&speechMode==='stopped')render();};
 try{synth()?.addEventListener('voiceschanged',onVoices);}catch{}
 const onHide=()=>{stopSpeech();videoController?.abort();};w?.addEventListener?.('pagehide',onHide);
 render();
 return {load:(raw)=>load(raw),clear,stop:()=>{stopSpeech();videoController?.abort();},open:(key)=>switchMode(key,true),dispose:()=>{videoController?.abort();disposed=true;stamp++;stopSpeech();try{synth()?.removeEventListener('voiceschanged',onVoices);}catch{};w?.removeEventListener?.('pagehide',onHide);spaces=[];box.remove();}};
}
