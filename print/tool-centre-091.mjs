import {listDrafts,stageDraft,discardDraft,clearDrafts} from './workspace-draft-091.mjs';
import {normalizeRedactions,createRedactedCopy} from './redaction-091.mjs';
import {listLocalFiles,keepLocalFile,removeLocalFile,clearLocalFiles} from './local-library-091.mjs';
import {authorize,boundedBytes,outputBudget,displayToCrop} from './safety-091.mjs';
import * as pdfTools from './pdf-tools-091.mjs';
import {mountReadingTools} from './reading-tools-091.mjs';
const $=id=>document.getElementById(id);
const categories=['All','Read','Create','Edit','Convert','Study','Privacy','Print'];
const tools=[
 ['scan','New scan','Capture documents or import photos.','Create','teal','▧'],
 ['create','Create PDF','Write text or build a new document.','Create','rose','＋'],
 ['resume','Create résumé','A clean editable text-based résumé template.','Create','teal','▤'],
 ['flyer','Create flyer','Create a designed one-page flyer from text.','Create','violet','▥'],
 ['voice','Voice to PDF','Dictate with your keyboard, review and save.','Create','violet','◉'],
 ['merge','Combine files','Merge selected unencrypted PDFs in order.','Edit','violet','▣'],
 ['organize','Organize pages','Extract, reorder, rotate or remove pages.','Edit','teal','▦'],
 ['crop','Crop pages','Trim a page visually, keeping original file.','Edit','blue','⌗'],
 ['addtext','Edit PDF · Add text','Place text on a new copy of the PDF.','Edit','rose','T'],
 ['image','Add image','Place an image on a PDF page.','Edit','gold','▧'],
 ['fill','Fill forms','Complete real text, checkbox, choice and radio fields.','Edit','violet','▤'],
 ['sign','Fill & sign','Draw or type a visible signature.','Edit','violet','✎'],
 ['comment','Add comment & markup','Create standard PDF notes, highlights, underlines or strikeouts.','Edit','gold','☷'],
 ['redact','Redact sensitive regions','Permanently replace selected page pixels in a fresh image-only copy.','Privacy','rose','▰'],
 ['filter','Edit image','Crop, rotate and enhance imported photos.','Edit','teal','✧'],
 ['ocr','Searchable OCR copy','Recognize Latin or Devanagari text in image-only PDFs. Android app only.','Convert','teal','⌕'],
 ['compress','Compress PDF','Image-based compression; may reduce fidelity.','Convert','teal','↔'],
 ['export','Export PDF','Export text to TXT, Word/CSV; images to JPEG/PPTX.','Convert','blue','⇥'],
 ['read','Reflow reading','Read selectable text at comfortable width.','Read','blue','≡'],
 ['listen','Read aloud','Use a supported local speech voice.','Read','blue','♪'],
 ['search','Document Q&A','Find matching source passages with page citations.','Study','violet','?'],
 ['summary','Summary','Extract important source sentences, not generative AI.','Study','violet','≋'],
 ['spaces','Document Spaces','Group documents in the current session.','Study','violet','▣'],
 ['student','Student Space','Study several local documents together.','Study','blue','▤'],
 ['flashcards','Flashcards','Practise recall using source passages.','Study','gold','▱'],
 ['quiz','Quiz','Practise from source text and check answers.','Study','teal','?'],
 ['mindmap','Mind map','View linked themes and references.','Study','gold','⌘'],
 ['storyboard','Video recap','Source-based storyboard and silent video where supported.','Study','teal','▷'],
 ['guide','Study guide','Build a source-linked study outline.','Study','rose','◇'],
 ['password','Set password','Encrypt a new PDF copy in Android.','Privacy','violet','▣'],
 ['share','Share or save copy','Export a file and choose its destination.','Privacy','teal','⇧'],
 ['print','Print workspace','All page layout, quality and printer controls.','Print','blue','▤'],
 ['calibrate','Print calibration','100 mm vector measurement test.','Print','gold','⊕']
];
function el(tag,text,cls){const a=document.createElement(tag);if(text!==undefined)a.textContent=text;if(cls)a.className=cls;return a;}
function button(text,action,cls){const b=el('button',text,cls);b.type='button';b.onclick=action;return b;}
const FIELD=(name,label,type='text',value='',opts={})=>{let wrap=el('label',label),input=el(type==='textarea'?'textarea':type==='select'?'select':'input');if(type!=='textarea'&&type!=='select')input.type=type;input.name=name;Object.assign(input,opts);if(type==='select'){for(const [v,t]of value)input.append(new Option(t,v));}else if(type!=='file')input.value=value;wrap.append(input);return [wrap,input];};
const readModes=new Set(['read','listen','search','summary','spaces','student','flashcards','quiz','mindmap','storyboard','guide']);
export function parseOrder(value,count){
 const list=[];for(const part of String(value).split(',')){const m=part.trim().match(/^(\d+)(?:\s*[-–]\s*(\d+))?$/);if(!m)throw Error('Enter pages in order, e.g. 3,1-2.');let a=Number(m[1]),b=Number(m[2]||m[1]);if(a<1||b<1||a>count||b>count||b<a)throw Error('Page selection is outside the PDF.');for(let i=a;i<=b;i++){list.push(i);if(list.length>100)throw Error('Choose no more than 100 pages.');}}
 return list;
}
export function mountToolCentre(api){
 const root=$('documentTools'),reader=$('documentReading'),files=$('documentFiles'),dialog=$('documentToolDialog'),content=$('toolContent'),message=$('toolStatus');
 const setMessage=t=>{message.textContent=t;message.classList.toggle('tool-status',Boolean(t));};
 let category='All',query='',expanded=false,working=false,recent=[],starred=new Set(),fileFilter='Recent',libraryGeneration=0,libraryQuery='';
 let unsaved=false,recoveryEnabled=false;
 try{recoveryEnabled=localStorage.getItem('nepal-print-derived-recovery-opt-in')==='yes';}catch{}
 const risk=api.native?'A local recovery copy remains in this app’s WebView storage until discarded. It is not an encrypted vault.':'A local recovery copy remains in browser storage until discarded. Scripts on this entire website origin can read it. It is not an encrypted vault. Avoid storing sensitive documents.';
 function setRecovery(v){recoveryEnabled=v;try{localStorage.setItem('nepal-print-derived-recovery-opt-in',v?'yes':'no');}catch{}}

 const currentId=()=>api.getSource()?.file||null;
 function report(t){setMessage(t);api.report(t);}
 const reading=mountReadingTools(reader,{extractText:()=>api.extractText(),report:api.report,saveText:(name,text)=>api.saveBytes(new TextEncoder().encode(text),name,'text/plain'),speakNative:api.speakNative,stopNative:api.stopNative,saveVideo:async(name,blob,signal)=>{const bytes=new Uint8Array(await blob.arrayBuffer());if(signal?.aborted)return;await api.saveBytes(bytes,name,'video/webm');}});
 function switchNav(n){
  if(n!=='spaces')reading.stop?.();  document.querySelectorAll('[data-doc-nav]').forEach(b=>b.setAttribute('aria-current',b.dataset.docNav===n?'page':'false'));
  files.hidden=n!=='files';reader.hidden=n!=='spaces';root.hidden=n==='files'||n==='spaces';
  if(n==='create'){category='Create';expanded=true;render();root.scrollIntoView({block:'start'});}
  if(n==='tools'){category='All';expanded=true;render();root.scrollIntoView({block:'start'});}
  if(n==='home'){category='All';expanded=false;render();root.scrollIntoView({block:'start'});}
  if(n==='files'){renderFiles();files.scrollIntoView({block:'start'});}
  if(n==='spaces'){reading.open('spaces');reader.scrollIntoView({block:'start'});}
 }
 document.querySelectorAll('[data-doc-nav]').forEach(b=>b.onclick=()=>switchNav(b.dataset.docNav));
 function track(file){if(!file)return;recent=recent.filter(f=>f!==file);recent.unshift(file);while(recent.length>12||recent.reduce((a,f)=>a+f.size,0)>200*1024*1024&&recent.length>1){starred.delete(recent.pop());}if(!files.hidden)renderFiles();}
 function renderFiles(){
  const token=++libraryGeneration;
  files.replaceChildren(el('h2','Session files'),el('p','Recently opened or created files are held only for this session. No cloud storage.','hint'));
  const row=el('div',undefined,'recent-tabs');for(const mode of ['Recent','Starred','On device','Saved on device','Recover unsaved']){const b=button(mode,()=>{fileFilter=mode;renderFiles();});b.setAttribute('aria-pressed',String(fileFilter===mode));row.append(b);}files.append(row);
  if(fileFilter==='Recover unsaved'){
  files.append(el('p','Optional recovery of newly created PDF results only, up to 3 copies / 200 MiB. Never a substitute for exported files. '+risk,'tool-limited'));
  const label=el('label','Automatically keep newly created PDF results for recovery '),check=el('input');check.type='checkbox';check.checked=recoveryEnabled;check.onchange=()=>{if(check.checked&&!confirm(risk+' Enable recovery?')){check.checked=false;return;}setRecovery(check.checked);};label.prepend(check);files.append(label);
  const area=el('div');files.append(area);
  files.append(button('Delete all recovery copies',async()=>{if(confirm('Delete recovery copies? Verify exported files first.')){try{await clearDrafts();renderFiles();}catch(e){report(e.message);}}}));
  files.append(button('I verified all saved copies; clear session unsaved warnings',()=>{if(confirm('Only clear this warning if your important results are saved and verified. This does not delete files.')){unsaved=false;renderFiles();}}));
  area.append(el('p','Loading recovery copies…','hint'));
  listDrafts().then(rows=>{if(token!==libraryGeneration)return;area.replaceChildren();if(!rows.length)area.append(el('p','No recovery copies.','hint'));for(const r of rows){const line=el('div',undefined,'recent-row');line.append(el('span',r.name+' · '+(r.size/1024/1024).toFixed(2)+' MiB'),button('Reopen',async()=>{const f=new File([r.blob],r.name,{type:'application/pdf'});if(await api.openFile(f)){unsaved=true;switchNav('home');report('Recovered copy open. Export it and verify the saved file.');}}),button('Discard',async()=>{if(confirm('Remove this recovery copy?')){try{await discardDraft(r.id);renderFiles();}catch(e){report(e.message);}}}));area.append(line);}}).catch(e=>{if(token===libraryGeneration)area.replaceChildren(el('p',e.message,'tool-limited'));});
  return;
 }
 if(fileFilter==='On device'){files.append(button('Open a file from this device',()=>api.openPicker(),'primary'));return;}
  if(fileFilter==='Saved on device'){
   files.append(el('p','Optional private device library. Only files you explicitly keep are copied into browser storage (up to 20 files / 200 MiB). This is not a separately encrypted vault. On the public website, scripts anywhere on this same website origin can read library copies, not just this Print page. Storage may be cleared by the OS/browser. Do not store sensitive documents here; keep important files outside this workspace. No sync.','tool-limited'));
   const search=el('input');search.type='search';search.placeholder='Search saved file names';search.value=libraryQuery;search.setAttribute('aria-label','Search saved file names');files.append(search);
   const actionRow=el('div',undefined,'tool-actions'),list=el('div');files.append(actionRow,list);
   actionRow.append(button('Keep copy of current document',async()=>{try{const doc=api.getSource();if(!doc?.file)throw Error('Open a file first.');authorize(doc,'copy');if(!api.native&&!confirm('Keep an unencrypted local copy? Scripts on this entire website origin can read it. Avoid storing sensitive documents.'))return;await keepLocalFile(doc.file);api.report('An explicit device-local library copy was saved.');renderFiles();}catch(e){api.report(e.message);}},'primary'),button('Delete all saved copies',async()=>{if(!confirm('Delete all Nepal Print local library copies? Files saved outside Nepal Print remain unchanged.'))return;try{await clearLocalFiles();api.report('Local library cleared.');renderFiles();}catch(e){api.report(e.message);}}));
   let rows=[];function paint(){if(token!==libraryGeneration)return;list.replaceChildren();const wanted=rows.filter(f=>f.name.toLowerCase().includes(libraryQuery.toLowerCase()));if(!wanted.length)list.append(el('p','No matching saved copies.','hint'));
    for(const f of wanted){const item=el('div',undefined,'recent-row'),details=el('div');const icon=el('span',f.type.startsWith('image/')?'▧':'▤','tool-symbol');icon.setAttribute('aria-hidden','true');details.append(el('strong',f.name),el('p',(f.size/1024/1024).toFixed(2)+' MiB · '+new Date(f.date).toLocaleDateString(),'hint'));item.append(icon,details,button('Open',async()=>{const file=new File([f.blob],f.name,{type:f.type});if(await api.openFile(file))switchNav('home');}),button('Remove copy',async()=>{if(!confirm('Remove this local library copy?'))return;try{await removeLocalFile(f.id);renderFiles();}catch(e){api.report(e.message);}}));list.append(item);}}
   search.oninput=()=>{libraryQuery=search.value;paint();};
   list.append(el('p','Loading local library…','hint'));listLocalFiles().then(x=>{rows=x;paint();}).catch(e=>{if(token===libraryGeneration)list.replaceChildren(el('p',e.message,'tool-limited'));});return;
  }

  const list=fileFilter==='Starred'?recent.filter(f=>starred.has(f)):recent;if(!list.length)files.append(el('p','No files in this view yet. Open or create a PDF.','hint'));
  for(const f of list){const item=el('div',undefined,'recent-row'),details=el('div');details.append(el('strong',f.name),el('p',`${(f.size/1024/1024).toFixed(2)} MiB · ${f.type||'File'}`,'hint'));item.append(details,button(starred.has(f)?'★':'☆',()=>{if(starred.has(f))starred.delete(f);else starred.add(f);renderFiles();}),button('Open',async()=>{if(await api.openFile(f))switchNav('home');}));files.append(item);}
  files.append(button('Clear file list only',()=>{recent=[];starred.clear();renderFiles();api.report('Session file list cleared. Open document and study spaces remain.');}));
  files.append(button('Clear entire workspace',()=>{if(!confirm('Clear current document, recents, stars, study spaces and browser scan drafts? Persistent local library/recovery copies and files already saved on your device are unchanged.'+(api.native?' Android drafts and staged files can separately be cleared in Recover.':'')+''))return;reading.clear();recent=[];starred.clear();unsaved=false;api.clearWorkspace?.();renderFiles();}));
 }
 function render(){
  root.replaceChildren();const hero=el('div',undefined,'tool-hero'),head=el('div');head.append(el('p','DOCUMENT WORKSPACE','eyebrow'),el('h2',expanded?'All document tools':'What would you like to do?'),el('p',expanded?'Choose a category or search. Operations create copies.':'Start with a quick action, or explore every tool.','hint'));hero.append(head,el('span','LOCAL FIRST','tool-badge'));root.append(hero);
  if(expanded){const tab=el('div',undefined,'tool-categories');for(const c of categories){let b=button(c,()=>{category=c;render();});b.setAttribute('aria-pressed',String(category===c));tab.append(b);}root.append(tab);const search=el('div',undefined,'tools-search'),inp=el('input');inp.type='search';inp.placeholder='Search document tools';inp.setAttribute('aria-label','Search document tools');inp.value=query;inp.oninput=()=>{query=inp.value;drawGrid();};search.append(inp);root.append(search);}
  const grid=el('div',undefined,'tool-grid');root.append(grid);
  function drawGrid(){grid.replaceChildren();let list=expanded?tools.filter(t=>(category==='All'||t[3]===category)&&(!query||t.slice(1,4).join(' ').toLowerCase().includes(query.toLowerCase()))):tools.filter(t=>['scan','create','merge','sign','read','print'].includes(t[0]));for(const t of list){const [id,title,desc,cat,accent,icon]=t,b=button('',()=>open(id),'tool-card');b.dataset.accent=accent;b.append(el('span',icon,'tool-symbol'),el('strong',title),el('small',desc),el('span',['password','ocr'].includes(id)&&!api.native?'ANDROID ONLY':cat,'tool-cap'));grid.append(b);}if(!list.length)grid.append(el('p','No matching tools.','hint'));}
  drawGrid();const more=el('div',undefined,'tool-more');more.append(button(expanded?'Show quick actions':'View all tools',()=>{expanded=!expanded;query='';category='All';render();},'primary'),el('small','No subscriptions or cloud processing are required by these local tools.','hint'));root.append(more);
 }
 $('toolClose').onclick=()=>{if(!working)dialog.close();};dialog.addEventListener('cancel',e=>{if(working)e.preventDefault();});dialog.addEventListener('close',()=>{content.replaceChildren();setMessage('');});
 async function run(fn){if(working)return;working=true;$('toolClose').disabled=true;for(const b of content.querySelectorAll('button'))b.disabled=true;setMessage('Working on a new local copy…');try{await fn();}catch(e){report(e?.message||'This operation was not available for the current file.');}finally{working=false;$('toolClose').disabled=false;for(const b of content.querySelectorAll('button'))b.disabled=false;}}
 function sourcePdf(){const s=api.getSource();if(!s||s.kind!=='pdf'||!s.file)throw Error('Open a PDF first, then choose this tool.');return s;}
 async function bytes(s=sourcePdf(),forms=true){authorize(s,'edit');const b=new Uint8Array(await s.file.arrayBuffer());await pdfTools.assertEditSafe(api.lib(),b,{forms});return b;}
 function inputSource(form){const s=api.getSource();form.append(el('p',s?.file?('Current source: '+s.file.name):'Open a PDF first.','hint'));form.append(button('Open PDF',()=>{dialog.close();api.openPicker();}));return s;}
 function addFields(form,fields){const map={};for(const [k,label,type,v,o] of fields){const [w,i]=FIELD(k,label,type,v,o);form.append(w);map[k]=i;}return map;}
 function action(form,label,fn){const group=el('div',undefined,'tool-actions');group.append(button(label,()=>run(fn),'primary'));form.append(group);}
 async function result(data,name){boundedBytes(data);const clean=name.replace(/[^\p{L}\p{N} ._-]/gu,' ').slice(0,85).replace(/\.pdf$/i,'')+'.pdf';const file=new File([data],clean,{type:'application/pdf'});if(!await api.openFile(file)||api.getSource()?.file!==file)throw Error('New copy could not be opened. Previous document and tool remain available.');unsaved=true;
 let recovery='Not stored for recovery. Enable recovery in Files → Recover unsaved if wanted.';
 if(recoveryEnabled){try{await stageDraft(file);recovery='A local recovery copy was kept (Files → Recover unsaved).';}catch(e){recovery=e.message+' Save now.';}}
 dialog.close();api.report('A new PDF copy is open. Save original and verify the file before leaving. '+recovery);
 }
 function drawSignature(canvas){
  const ctx=canvas.getContext('2d');canvas.width=720;canvas.height=240;ctx.strokeStyle='#14233b';ctx.lineWidth=5;ctx.lineCap='round';let point=null,marked=false;
  function xy(e){const r=canvas.getBoundingClientRect();return [(e.clientX-r.left)*canvas.width/r.width,(e.clientY-r.top)*canvas.height/r.height];}
  canvas.addEventListener('pointerdown',e=>{point=xy(e);canvas.setPointerCapture(e.pointerId);e.preventDefault();});
  canvas.addEventListener('pointermove',e=>{if(!point)return;const n=xy(e);ctx.beginPath();ctx.moveTo(...point);ctx.lineTo(...n);ctx.stroke();point=n;marked=true;});
  for(const n of ['pointerup','pointercancel'])canvas.addEventListener(n,()=>{point=null;});
  return {clear(){ctx.clearRect(0,0,canvas.width,canvas.height);marked=false;},async image(){if(!marked)return null;const b=await new Promise(r=>canvas.toBlob(r,'image/png'));return new Uint8Array(await b.arrayBuffer());}};
 }
 function redactionForm(form,s,cur){
  form.append(el('p','Permanent pixel redaction makes a fresh, image-only PDF of ALL source pages (up to 20). Mark every sensitive region on the displayed pages. It destroys searchable text, original PDF objects, metadata, links and attachments in the new file. It cannot detect confidential text automatically or remove copies elsewhere. Original stays unchanged.','tool-limited'));
  if(s.count>20){form.append(el('p','Redaction is limited to 20 pages. Open a smaller source.','tool-limited'));return;}
  const fields=addFields(form,[['page','Page to mark','select',Array.from({length:s.count},(_,i)=>[String(i+1),'Page '+(i+1)])]]);fields.page.value=String(cur);
  const instructions=el('p','Drag over a sensitive area, or enter its position and size below. Use the displayed page orientation. Inspect each marked page.','hint');
  const canvas=el('canvas',undefined,'redaction-preview');canvas.setAttribute('aria-label','Page preview for marking redaction regions');form.append(instructions,canvas);
  const coords=el('div',undefined,'tool-fields'),v={};for(const [key,title,value] of [['x','Left (%)',10],['y','Top (%)',10],['width','Width (%)',20],['height','Height (%)',10]]){const [label,input]=FIELD(key,title,'number',value,{min:0,max:100,step:.1});v[key]=input;coords.append(label);}form.append(coords);
  const list=el('ol',undefined,'redaction-list'),marker=el('p','No regions marked.','hint');marker.setAttribute('role','status');
  const confirmBox=el('input');confirmBox.type='checkbox';const confirmation=el('label','I checked every marked region and understand all output pages become image-only; the original and other saved copies are unchanged.');confirmation.prepend(confirmBox);
  let marks=[],base=null,generation=0,drag=null,workingPreview=false;
  const current=()=>Number(fields.page.value);
  const updateList=()=>{confirmBox.checked=false;list.replaceChildren();marker.textContent=marks.length+' redaction region'+(marks.length===1?'':'s')+' across '+new Set(marks.map(r=>r.page)).size+' of '+s.count+' pages.';
   marks.forEach((r,i)=>{const li=el('li');li.append(el('span','Page '+r.page+' · '+Math.round(r.x*1000)/10+'%, '+Math.round(r.y*1000)/10+'% · '+Math.round(r.width*1000)/10+' × '+Math.round(r.height*1000)/10+'%'),button('Go to',()=>{fields.page.value=String(r.page);void updatePreview();}),button('Remove',()=>{marks.splice(i,1);updateList();paint();}));list.append(li);});
  };
  function paint(draft=null){if(!base)return;const ctx=canvas.getContext('2d',{alpha:false});ctx.drawImage(base,0,0,canvas.width,canvas.height);
   for(const r of [...marks.filter(r=>r.page===current()),...(draft?[draft]:[])]){ctx.fillStyle='rgba(0,0,0,.85)';ctx.fillRect(r.x*canvas.width,r.y*canvas.height,r.width*canvas.width,r.height*canvas.height);ctx.strokeStyle='#ffda62';ctx.lineWidth=3;ctx.strokeRect(r.x*canvas.width,r.y*canvas.height,r.width*canvas.width,r.height*canvas.height);}
  }
  async function updatePreview(){const token=++generation,page=current();workingPreview=true;base=null;canvas.width=1;canvas.height=1;marker.textContent='Loading page '+page+'…';
   try{const item=await api.renderPage(s,page,100,.9);if(token!==generation||!dialog.open||api.getSource()!==s)return;
    const blob=new Blob([item.bytes],{type:'image/jpeg'}),bm=await createImageBitmap(blob);
    if(token!==generation||!dialog.open){bm.close();return;}
    base=document.createElement('canvas');base.width=bm.width;base.height=bm.height;base.getContext('2d').drawImage(bm,0,0);bm.close();canvas.width=base.width;canvas.height=base.height;paint();updateList();
   }catch(e){if(token===generation)marker.textContent='Page preview unavailable: '+(e.message||'could not render');}
   finally{if(token===generation)workingPreview=false;}
  }
  function mark(r){if(workingPreview||!base){report('Wait for a readable page preview first.');return;}try{const next=normalizeRedactions([...marks,r],s.count);marks=next;updateList();paint();}catch(e){report(e.message);}}
  function fromInputs(){return {page:current(),x:Number(v.x.value)/100,y:Number(v.y.value)/100,width:Number(v.width.value)/100,height:Number(v.height.value)/100};}
  const pt=e=>{const r=canvas.getBoundingClientRect();return{x:Math.max(0,Math.min(1,(e.clientX-r.left-canvas.clientLeft)/canvas.clientWidth)),y:Math.max(0,Math.min(1,(e.clientY-r.top-canvas.clientTop)/canvas.clientHeight))};};
  const spanning=(a,b)=>({page:current(),x:Math.min(a.x,b.x),y:Math.min(a.y,b.y),width:Math.abs(b.x-a.x),height:Math.abs(b.y-a.y)});
  canvas.addEventListener('pointerdown',e=>{if(working||workingPreview||!base)return;drag=pt(e);canvas.setPointerCapture?.(e.pointerId);e.preventDefault();});
  canvas.addEventListener('pointermove',e=>{if(drag)paint(spanning(drag,pt(e)));});
  canvas.addEventListener('pointerup',e=>{if(!drag)return;const r=spanning(drag,pt(e));drag=null;if(r.width>=.002&&r.height>=.002){for(const k of Object.keys(v))v[k].value=String(Math.round(r[k]*1000)/10);mark(r);}else paint();});
  canvas.addEventListener('pointercancel',()=>{drag=null;paint();});
  fields.page.onchange=()=>{drag=null;void updatePreview();};
  form.append(button('Add region from percentages',()=>mark(fromInputs())),marker,list,confirmation);
  dialog.addEventListener('close',()=>{generation++;marks=[];drag=null;if(base){base.width=base.height=1;base=null;}canvas.width=canvas.height=1;},{once:true});
  action(form,'Create permanently redacted image PDF',async()=>{
   if(workingPreview||!base)throw Error('Wait for the page preview first.');
   if(!confirmBox.checked)throw Error('Confirm that you reviewed the marked regions and understand the image-only output.');
   authorize(s,'compress');const data=await bytes(s,false);await pdfTools.assertRedactionSource(api.lib(),data);
   const fixed=normalizeRedactions(marks,s.count),guard=()=>{if(api.getSource()!==s)throw Error('The source changed. Redaction cancelled.');};
   const output=await createRedactedCopy({totalPages:s.count,regions:fixed,renderPage:(page,regions)=>api.renderRedactionPage(s,page,regions),createImagePdf:items=>pdfTools.imagePdf(api.lib(),items),guard,progress:(n,total)=>setMessage('Removing selected pixels · page '+n+' of '+total)});
   guard();await result(output,'Redacted image copy');
  });
  void updatePreview();
 }
 async function open(id){
  if(working)return;
  if(readModes.has(id)){root.hidden=true;files.hidden=true;reader.hidden=false;reading.open(id==='student'?'spaces':id);return;}
  if(id==='scan'){api.scan();return;}if(id==='filter'){api.importPhotos();return;}if(id==='print'){api.scrollPrint();return;}if(id==='calibrate'){api.calibrate();return;}if(id==='share'){(api.shareOriginal||api.saveOriginal)();return;}
  $('toolDialogTitle').textContent=tools.find(t=>t[0]===id)?.[1]||'Document tool';content.replaceChildren();setMessage('');const form=el('div',undefined,'tool-form');content.append(form);dialog.showModal();
  if(['create','resume','flyer','voice'].includes(id)){
   const sample=id==='resume'?'CONTACT\nName · Email · Phone\n\nPROFILE\nA short professional profile\n\nEXPERIENCE\nRole · Organisation · Dates\n\nEDUCATION\nQualification · Institution\n\nSKILLS\nRelevant skills':id==='flyer'?'EVENT OR BUSINESS\nDate and time\nLocation\nDetails and contact':'';
   form.append(el('p',id==='voice'?'Use the microphone on your device keyboard to dictate into the text field. Your keyboard provider controls speech processing. Review the transcript before creating the PDF.':'Edit the template or start fresh. Supported fonts are limited to Latin characters in this version.','hint'));
   const f=addFields(form,[['title','Document title','text',id==='resume'?'My résumé':id==='flyer'?'My flyer':'My document',{maxLength:100}],['text','Document text','textarea',sample,{maxLength:24000}]]);
   action(form,'Create PDF',async()=>result(await pdfTools.createTextPdf(api.lib(),{title:f.title.value,text:f.text.value,template:id==='resume'?'resume':id==='flyer'?'flyer':'document'}),f.title.value||'New document'));return;
  }
  if(id==='merge'){
   form.append(el('p','Select two or more PDFs. They will be combined in listed order; originals are untouched. Encrypted and signed PDFs may not be supported.','hint'));const f=addFields(form,[['docs','PDF files','file','',{accept:'application/pdf,.pdf',multiple:true}]]);const order=el('ol');form.append(order);let selected=[];function drawOrder(){order.replaceChildren();selected.forEach((file,i)=>{const row=el('li');row.append(el('span',file.name+' '),button('↑',()=>{if(i>0){[selected[i-1],selected[i]]=[selected[i],selected[i-1]];drawOrder();}}),button('↓',()=>{if(i+1<selected.length){[selected[i+1],selected[i]]=[selected[i],selected[i+1]];drawOrder();}}));order.append(row);});}f.docs.onchange=()=>{selected=Array.from(f.docs.files);drawOrder();};
   action(form,'Combine into PDF',async()=>{if(selected.length<2||selected.length>20)throw Error('Choose 2–20 PDFs.');if(selected.reduce((a,f)=>a+f.size,0)>100*1024*1024)throw Error('Choose PDFs with total size up to 100 MiB.');const inputs=[];for(const f of selected)inputs.push(new Uint8Array(await f.arrayBuffer()));await result(await pdfTools.mergePdfs(api.lib(),inputs),'Combined documents');});return;
  }
  const s=inputSource(form);if(!s||s.kind!=='pdf'||!s.file){form.append(el('p','This tool works with an open PDF. For photos choose New scan or Edit image.','hint'));return;}
  if(id==='organize'){
   form.append(el('p','Enter the exact pages to retain. A vector subset can retain hidden resources; this is not secure redaction. Annotated pages or interactive forms cannot be selected in vector mode. Use image-only Compression to retain visible pixels only.','tool-limited'));
   const f=addFields(form,[['order','Pages in desired order','text',s.count<=100?(s.count>1?'1-'+s.count:'1'):''],['rotate','Rotate selected pages','select',[['0','Keep orientation'],['90','90° clockwise'],['180','180°'],['270','270° clockwise']]]]);
   const scope=el('p',s.count>100?'This PDF has '+s.count+' pages. Choose an explicit range of up to 100; no pages are preselected.':'All '+s.count+' pages initially selected.','hint');form.append(scope);
   const confirmed=el('input');confirmed.type='checkbox';const conf=el('label','I understand omitted pages are absent from the copy, and this is not secure redaction.');conf.prepend(confirmed);form.append(conf);
   const show=()=>{confirmed.checked=false;try{const sel=parseOrder(f.order.value,s.count),omitted=s.count-new Set(sel).size;scope.textContent=sel.length+' output pages · '+omitted+' source pages omitted.';}catch{scope.textContent='Enter an explicit valid range (maximum 100).';}};f.order.oninput=show;
   action(form,'Create organized copy',async()=>{const sel=parseOrder(f.order.value,s.count);if(new Set(sel).size<s.count&&!confirmed.checked)throw Error('Confirm the explicit omitted-page count before creating a subset.');await result(await pdfTools.organizePdf(api.lib(),await bytes(s,false),sel.map(page=>({page,rotate:Number(f.rotate.value)}))),'Organized document');});return;
  }
  const cur=Math.max(1,Math.min(s.count,api.currentPage()||1));
  if(id==='redact'){try{authorize(s,'compress');await pdfTools.assertRedactionSource(api.lib(),await bytes(s,false));if(dialog.open&&api.getSource()===s)redactionForm(form,s,cur);}catch(e){report(e.message);}return;}
  if(id==='crop'){form.append(el('p','Trim page edges in millimetres. Cropping hides content; it is not secure redaction.','hint'));const f=addFields(form,[['page','Page number','number',cur,{min:1,max:s.count}],...['left','bottom','right','top'].map(k=>[k,k+' (mm)','number',0,{min:0,max:250,step:.5}])]);action(form,'Crop page',async()=>result(await pdfTools.cropPdf(api.lib(),await bytes(s),Object.fromEntries(Object.entries(f).map(([k,v])=>[k,k==='page'?Number(v.value):Number(v.value)*72/25.4]))),'Cropped document'));return;}
  if(id==='fill'){
   form.append(el('p','Fill existing AcroForm text, checkbox, dropdown, choice list and radio fields. Original document remains unchanged; this is not a new field designer. Required fields are checked and unsupported fields are preserved. Latin-script text current limitation.','hint'));
   try{
    const all=await pdfTools.listFormFields(api.lib(),await bytes(s)),defs=all.filter(f=>!f.readOnly&&['text','checkbox','dropdown','optionlist','radio'].includes(f.type));
    form.append(el('p',defs.length+' supported editable fields · '+(all.length-defs.length)+' read-only or unsupported.','hint'));
    if(!defs.length){form.append(el('p','No supported interactive form fields. Use the visible text overlay tool.','hint'),button('Add text',()=>{dialog.close();setTimeout(()=>open('addtext'),0);}));return;}
    const map=Object.create(null);
    for(const def of defs){
     const name=def.name,title=name+(def.required?' (required)':'');let label,input;
     if(['dropdown','optionlist','radio'].includes(def.type)){
      const multiple=def.multiple,options=def.options.map((v,i)=>[String(i),v]);
      if(!multiple)options.unshift(['','No selection']);[label,input]=FIELD(name,title,'select',options);input.multiple=multiple;if(multiple)input.size=Math.min(6,Math.max(2,def.options.length));
      const selected=Array.isArray(def.value)?def.value:def.value===null?[]:[def.value];
      for(const op of input.options)op.selected=op.value===''?!selected.length:selected.includes(def.options[Number(op.value)]);
      map[name]=()=>def.type==='radio'?(input.value===''?null:def.options[Number(input.value)]):Array.from(input.selectedOptions).filter(x=>x.value!=='').map(x=>def.options[Number(x.value)]);
     }else{
      [label,input]=FIELD(name,title,def.type==='checkbox'?'checkbox':'text',def.type==='checkbox'?'':String(def.value??''));if(def.type==='checkbox')input.checked=Boolean(def.value);
      map[name]=()=>input.type==='checkbox'?input.checked:input.value;
     }
     const read=map[name];map[name]={read,initial:JSON.stringify(read()),required:def.required};form.append(label);
    }
    action(form,'Fill interactive PDF copy',async()=>{const values=Object.create(null);for(const [k,item] of Object.entries(map)){const value=item.read();if(item.required&&(value===null||value===false||typeof value==='string'&&!value.trim()||Array.isArray(value)&&!value.length))throw Error('Required field is empty: '+k);if(JSON.stringify(value)!==item.initial)values[k]=value;}if(!Object.keys(values).length)throw Error('No field values changed.');await result(await pdfTools.fillPdf(api.lib(),await bytes(s),values),'Completed form');});
   }catch(e){report(e.message);}return;
  }
  if(id==='ocr'){
   if(!api.native||typeof api.ocr!=='function'){form.append(el('p','Searchable OCR conversion is available in the Android app. Browser processing has no OCR engine.','tool-limited'));return;}
   form.append(el('p','Create a new searchable copy of a scanned, image-only PDF. Supports 1–20 pages and Latin or Devanagari script. OCR is approximate; verify recognized text against original images. Encrypted, signed, annotated, interactive form and already searchable PDFs are not accepted. Originals stay unchanged.','tool-limited'));
   const f=addFields(form,[['script','Text script','select',[['latin','Latin (English and similar scripts)'],['devanagari','Devanagari (Nepali and similar scripts)']]]]);
   action(form,'Recognize and save searchable copy',async()=>{if(s.count>20)throw Error('Choose an image-only PDF with at most 20 pages.');authorize(s,'compress');await api.ocr(await bytes(s,false),f.script.value);dialog.close();api.report('Android OCR processing started. Wait for the save dialog or completion result.');});return;
  }
  if(id==='password'){if(!api.native){form.append(el('p','Password encryption is available inside the signed Android app. This browser workspace cannot encrypt PDFs with its local engine.','tool-limited'));return;}const f=addFields(form,[['pass','Opening password','password','',{minLength:8,maxLength:64,autocomplete:'new-password'}],['again','Confirm password','password','',{minLength:8,maxLength:64,autocomplete:'new-password'}]]);form.append(el('p','Keep your password safe. A new encrypted PDF is saved; the source stays unchanged.','hint'));action(form,'Encrypt and save copy',async()=>{if(f.pass.value.length<8||f.pass.value!==f.again.value)throw Error('Use at least eight characters and enter the same password twice.');const pw=f.pass.value;f.pass.value=f.again.value='';await api.protect(await bytes(s),pw);dialog.close();});return;}
  if(id==='compress'){form.append(el('p','Compression replaces PDF pages with JPEG images. Searchable text, vector graphics, annotations and forms may be lost; the original is unchanged.','tool-limited'));const f=addFields(form,[['range','Pages in desired order','text',s.count<=32?'1-'+s.count:''],['quality','Image quality','select',[['.9','High (JPEG 90 · up to 180 dpi)'],['.75','Balanced (JPEG 75 · up to 140 dpi)'],['.55','Compact (JPEG 55 · up to 100 dpi)']]]]);const scope=el('p',s.count>32?'Select explicit pages (up to 32); remaining pages will not be in the output.':'All source pages selected by default.','hint');form.append(scope);const confirmed=el('input');confirmed.type='checkbox';const conf=el('label','I understand this image-only copy contains only visible rendered pixels of selected pages; searchable text, annotations, attachments and metadata are not retained. Inspect every resulting page.');conf.prepend(confirmed);form.append(conf);f.range.oninput=()=>{confirmed.checked=false;try{const sel=parseOrder(f.range.value,s.count);scope.textContent=sel.length+' output pages · '+(s.count-new Set(sel).size)+' source pages omitted.';}catch{scope.textContent='Enter an explicit valid range.';}};
  action(form,'Create image-compressed copy',async()=>{authorize(s,'compress');await bytes(s,false);const pages=parseOrder(f.range.value,s.count);if(!confirmed.checked)throw Error('Confirm the image-only copy and selected page scope.');if(pages.length>32)throw Error('Compress at most 32 pages per batch.');const q=Number(f.quality.value),items=[];let total=0;for(let i=0;i<pages.length;i++){setMessage('Rendering '+(i+1)+' of '+pages.length);const item=await api.renderPage(s,pages[i],q===.9?180:q===.75?140:100,q);total=outputBudget(total,item.bytes.length);items.push(item);}const out=await pdfTools.imagePdf(api.lib(),items);await result(out,'Image-compressed document');});return;}
  if(id==='export'){
   form.append(el('p','Extract selectable text to TXT, Word or CSV; render page images to JPEG or PowerPoint. Word/CSV are text-only, not exact layout or table reconstruction. PowerPoint uses page images (not editable text). Scans without selectable text need Nepal Scan OCR.','hint'));
   const f=addFields(form,[['page','Page to export as JPEG','number',cur,{min:1,max:s.count}],['dpi','JPEG quality','select',[['150','150 dpi'],['300','Up to 300 dpi']]],['pptRange','PowerPoint page range','text','1-'+Math.min(s.count,20)]]);
   action(form,'Save selected page as JPEG',async()=>{authorize(s,'imageExport');const item=await api.renderPage(s,Number(f.page.value),Number(f.dpi.value),.93);await api.saveBytes(item.bytes,'Nepal Print page '+f.page.value+'.jpg','image/jpeg');});
   action(form,'Save document text (TXT)',async()=>{const doc=await api.extractText(s);const text=doc.pages.map(x=>'Page '+x.number+'\n'+x.text).join('\n\n');if(!text.trim())throw Error('No selectable text. Use Nepal Scan OCR.');await api.saveBytes(new TextEncoder().encode((doc.limited?'Partial export · first '+doc.pages.length+' of '+doc.totalPages+' pages\n\n':'')+text),'Nepal Print extracted text.txt','text/plain');});
   action(form,'Save text-only Word (.docx)',async()=>{const doc=await api.extractText(s);if(doc.limited)report('Export limited to available '+doc.pages.length+' pages.');await api.saveBytes(pdfTools.textDocx(doc.pages.map(p=>({page:p.number,text:p.text}))),doc.limited?'Nepal Print partial text.docx':'Nepal Print text.docx','application/vnd.openxmlformats-officedocument.wordprocessingml.document');});
   action(form,'Save spreadsheet (.csv)',async()=>{const doc=await api.extractText(s);const data=pdfTools.textCsv(doc.pages.map(p=>({page:p.number,text:p.text})));await api.saveBytes(typeof data==='string'?new TextEncoder().encode(data):data,doc.limited?'Nepal Print partial text.csv':'Nepal Print text.csv','text/csv');});
   action(form,'Save page-image PowerPoint (.pptx)',async()=>{authorize(s,'imageExport');const selected=parseOrder(f.pptRange.value,s.count);if(selected.length>20)throw Error('Choose at most 20 slides per export.');const images=[];let total=0;for(let i=0;i<selected.length;i++){setMessage('Rendering slide '+(i+1)+' of '+selected.length);const item=await api.renderPage(s,selected[i],150,.88);total=outputBudget(total,item.bytes.length);images.push(item);}await api.saveBytes(pdfTools.imagesPptx(images),'Nepal Print pages.pptx','application/vnd.openxmlformats-officedocument.presentationml.presentation');});return;
  }
  if(['addtext','image','sign','comment'].includes(id)){
   form.append(el('p',id==='comment'?'Add standard PDF annotations (notes, highlights, underlines, strikeouts and squares), or a visible overlay. Compatible PDF readers can inspect annotation text. Coordinates are millimetres from the unrotated CropBox.':'Add a visible overlay to a new PDF copy. Existing PDF text is not rewritten. Coordinates are millimetres from the bottom-left of an unrotated page. A visible signature is not a certificate-based digital signature.','hint'));
   const defs=[['page','Page number','number',cur,{min:1,max:s.count}],['x','Left (mm)','number',15,{min:0,max:600,step:1}],['y','Bottom (mm)','number',25,{min:0,max:600,step:1}],['w','Width (mm)','number',70,{min:2,max:600,step:1}],['h','Height (mm)','number',20,{min:2,max:600,step:1}]];
   if(id==='image')defs.push(['img','JPEG or PNG image','file','',{accept:'image/jpeg,image/png'}]);else if(id==='comment'){defs.push(['kind','Mark style','select',[['sticky','PDF sticky note'],['highlightAnnotation','PDF highlight'],['underline','PDF underline'],['strikeout','PDF strikeout'],['square','PDF rectangle'],['comment','Visible note overlay'],['highlight','Visible highlight overlay']]],['text','Comment text','text','Review note',{maxLength:400}]);}else defs.push(['text',id==='sign'?'Typed signature (or draw below)':'Text to add','textarea','',{maxLength:1000}]);const f=addFields(form,defs);
   let ink=null;if(id==='sign'){const canvas=el('canvas',undefined,'tool-signature');canvas.setAttribute('aria-label','Draw your signature');ink=drawSignature(canvas);form.append(canvas,button('Clear drawing',()=>ink.clear()));}
   const pic=el('img',undefined,'tool-placement');pic.alt='Page positioning preview. Tap to choose lower-left placement.';form.append(el('p','Tap the preview to position the overlay. Review the resulting PDF before saving. Placement is relative to the unrotated CropBox; the preview maps taps through rotation. Review exact results before saving.','hint'),pic);
   let previewUrl=null,previewGen=0;
   const updatePreview=async()=>{const token=++previewGen,page=Number(f.page.value);pic.removeAttribute('src');pic.onclick=null;
    if(previewUrl){URL.revokeObjectURL(previewUrl);previewUrl=null;}
    try{const item=await api.renderPage(s,page,65,.8);if(token!==previewGen||!dialog.open||Number(f.page.value)!==page||api.getSource()!==s)return;
     previewUrl=URL.createObjectURL(new Blob([item.bytes],{type:'image/jpeg'}));pic.src=previewUrl;
     pic.onclick=e=>{if(token!==previewGen||Number(f.page.value)!==page)return;const r=pic.getBoundingClientRect();const point=displayToCrop(Math.max(0,Math.min(1,(e.clientX-r.left)/r.width)),Math.max(0,Math.min(1,(e.clientY-r.top)/r.height)),item.cropWidth,item.cropHeight,item.rotation);f.x.value=Math.round(point.x/72*25.4);f.y.value=Math.round(point.y/72*25.4);};
    }catch(e){if(token===previewGen)pic.alt='Preview unavailable: '+(e.message||'cannot render page');}};
   f.page.onchange=updatePreview;dialog.addEventListener('close',()=>{previewGen++;if(previewUrl)URL.revokeObjectURL(previewUrl);},{once:true});void updatePreview();

   action(form,'Apply to PDF copy',async()=>{const kind=id==='addtext'?'text':id==='comment'?f.kind.value:id;const options={page:Number(f.page.value),kind,x:Number(f.x.value)*72/25.4,y:Number(f.y.value)*72/25.4,w:Number(f.w.value)*72/25.4,h:Number(f.h.value)*72/25.4,text:f.text?.value||''};if(id==='image'){const file=f.img.files[0];if(!file||file.size>20*1024*1024)throw Error('Choose a PNG or JPEG up to 20 MiB.');options.imageBytes=new Uint8Array(await file.arrayBuffer());options.imageType=file.type;}if(ink){const drawn=await ink.image();if(drawn){options.kind='image';options.imageBytes=drawn;options.imageType='image/png';}}const isAnnotation=['sticky','highlightAnnotation','underline','strikeout','square'].includes(kind);await result(await (isAnnotation?pdfTools.annotationPdf:pdfTools.overlayPdf)(api.lib(),await bytes(s),options),isAnnotation?'Annotated document':'Edited document');});return;
  }
 }
 render();switchNav('home');return {track,open,hasUnsaved:()=>unsaved,clear:()=>{reading.clear();recent=[];starred.clear();renderFiles();}};
}
