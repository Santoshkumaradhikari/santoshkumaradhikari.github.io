import * as pdfTools from './pdf-tools-060.mjs';
import {mountReadingTools} from './reading-tools-060.mjs';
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
 ['fill','Fill forms','Complete supported PDF form fields.','Edit','violet','▤'],
 ['sign','Fill & sign','Draw or type a visible signature.','Edit','violet','✎'],
 ['comment','Add comment','Place a visible note or highlight.','Edit','gold','☷'],
 ['filter','Edit image','Crop, rotate and enhance imported photos.','Edit','teal','✧'],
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
 let category='All',query='',expanded=false,working=false,recent=[],starred=new Set(),fileFilter='Recent';
 const currentId=()=>api.getSource()?.file||null;
 function report(t){setMessage(t);api.report(t);}
 const reading=mountReadingTools(reader,{extractText:()=>api.extractText(),report:api.report,saveText:(name,text)=>api.saveBytes(new TextEncoder().encode(text),name,'text/plain'),speakNative:api.speakNative,stopNative:api.stopNative,saveVideo:async(name,blob)=>api.saveBytes(new Uint8Array(await blob.arrayBuffer()),name,'video/webm')});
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
  files.replaceChildren(el('h2','Session files'),el('p','Recently opened or created files are held only for this session. No cloud storage.','hint'));
  const row=el('div',undefined,'recent-tabs');for(const mode of ['Recent','Starred','On device']){const b=button(mode,()=>{fileFilter=mode;renderFiles();});b.setAttribute('aria-pressed',String(fileFilter===mode));row.append(b);}files.append(row);
  if(fileFilter==='On device'){files.append(button('Open a file from this device',()=>api.openPicker(),'primary'));return;}
  const list=fileFilter==='Starred'?recent.filter(f=>starred.has(f)):recent;if(!list.length)files.append(el('p','No files in this view yet. Open or create a PDF.','hint'));
  for(const f of list){const item=el('div',undefined,'recent-row'),details=el('div');details.append(el('strong',f.name),el('p',`${(f.size/1024/1024).toFixed(2)} MiB · ${f.type||'File'}`,'hint'));item.append(details,button(starred.has(f)?'★':'☆',()=>{if(starred.has(f))starred.delete(f);else starred.add(f);renderFiles();}),button('Open',async()=>{await api.openFile(f);switchNav('home');}));files.append(item);}
  files.append(button('Clear session files',()=>{recent=[];starred.clear();renderFiles();api.report('Session file list cleared.');}));
 }
 function render(){
  root.replaceChildren();const hero=el('div',undefined,'tool-hero'),head=el('div');head.append(el('p','DOCUMENT WORKSPACE','eyebrow'),el('h2',expanded?'All document tools':'What would you like to do?'),el('p',expanded?'Choose a category or search. Operations create copies.':'Start with a quick action, or explore every tool.','hint'));hero.append(head,el('span','LOCAL FIRST','tool-badge'));root.append(hero);
  if(expanded){const tab=el('div',undefined,'tool-categories');for(const c of categories){let b=button(c,()=>{category=c;render();});b.setAttribute('aria-pressed',String(category===c));tab.append(b);}root.append(tab);const search=el('div',undefined,'tools-search'),inp=el('input');inp.type='search';inp.placeholder='Search document tools';inp.setAttribute('aria-label','Search document tools');inp.value=query;inp.oninput=()=>{query=inp.value;drawGrid();};search.append(inp);root.append(search);}
  const grid=el('div',undefined,'tool-grid');root.append(grid);
  function drawGrid(){grid.replaceChildren();let list=expanded?tools.filter(t=>(category==='All'||t[3]===category)&&(!query||t.slice(1,4).join(' ').toLowerCase().includes(query.toLowerCase()))):tools.filter(t=>['scan','create','merge','sign','read','print'].includes(t[0]));for(const t of list){const [id,title,desc,cat,accent,icon]=t,b=button('',()=>open(id),'tool-card');b.dataset.accent=accent;b.append(el('span',icon,'tool-symbol'),el('strong',title),el('small',desc),el('span',id==='password'&&!api.native?'ANDROID ONLY':cat,'tool-cap'));grid.append(b);}if(!list.length)grid.append(el('p','No matching tools.','hint'));}
  drawGrid();const more=el('div',undefined,'tool-more');more.append(button(expanded?'Show quick actions':'View all tools',()=>{expanded=!expanded;query='';category='All';render();},'primary'),el('small','No subscriptions or cloud processing are required by these local tools.','hint'));root.append(more);
 }
 $('toolClose').onclick=()=>{if(!working)dialog.close();};dialog.addEventListener('cancel',e=>{if(working)e.preventDefault();});dialog.addEventListener('close',()=>{content.replaceChildren();setMessage('');});
 async function run(fn){if(working)return;working=true;$('toolClose').disabled=true;for(const b of content.querySelectorAll('button'))b.disabled=true;setMessage('Working on a new local copy…');try{await fn();}catch(e){report(e?.message||'This operation was not available for the current file.');}finally{working=false;$('toolClose').disabled=false;for(const b of content.querySelectorAll('button'))b.disabled=false;}}
 function sourcePdf(){const s=api.getSource();if(!s||s.kind!=='pdf'||!s.file)throw Error('Open a PDF first, then choose this tool.');return s;}
 async function bytes(s=sourcePdf()){if(s.editAllowed===false)throw Error('This PDF restricts editing. Use an unrestricted copy you are authorized to edit.');return new Uint8Array(await s.file.arrayBuffer());}
 function inputSource(form){const s=api.getSource();form.append(el('p',s?.file?('Current source: '+s.file.name):'Open a PDF first.','hint'));form.append(button('Open PDF',()=>{dialog.close();api.openPicker();}));return s;}
 function addFields(form,fields){const map={};for(const [k,label,type,v,o] of fields){const [w,i]=FIELD(k,label,type,v,o);form.append(w);map[k]=i;}return map;}
 function action(form,label,fn){const group=el('div',undefined,'tool-actions');group.append(button(label,()=>run(fn),'primary'));form.append(group);}
 async function result(data,name){if(!(data instanceof Uint8Array))throw Error('No PDF was produced.');const clean=name.replace(/[^\p{L}\p{N} ._-]/gu,' ').slice(0,85).replace(/\.pdf$/i,'')+'.pdf';dialog.close();await api.openFile(new File([data],clean,{type:'application/pdf'}));api.report('A new PDF copy is open. Save original or prepare to print.');}
 function drawSignature(canvas){
  const ctx=canvas.getContext('2d');canvas.width=720;canvas.height=240;ctx.strokeStyle='#14233b';ctx.lineWidth=5;ctx.lineCap='round';let point=null,marked=false;
  function xy(e){const r=canvas.getBoundingClientRect();return [(e.clientX-r.left)*canvas.width/r.width,(e.clientY-r.top)*canvas.height/r.height];}
  canvas.addEventListener('pointerdown',e=>{point=xy(e);canvas.setPointerCapture(e.pointerId);e.preventDefault();});
  canvas.addEventListener('pointermove',e=>{if(!point)return;const n=xy(e);ctx.beginPath();ctx.moveTo(...point);ctx.lineTo(...n);ctx.stroke();point=n;marked=true;});
  for(const n of ['pointerup','pointercancel'])canvas.addEventListener(n,()=>{point=null;});
  return {clear(){ctx.clearRect(0,0,canvas.width,canvas.height);marked=false;},async image(){if(!marked)return null;const b=await new Promise(r=>canvas.toBlob(r,'image/png'));return new Uint8Array(await b.arrayBuffer());}};
 }
 async function open(id){
  if(working)return;
  if(readModes.has(id)){root.hidden=true;files.hidden=true;reader.hidden=false;reading.open(id==='student'?'spaces':id);return;}
  if(id==='scan'){api.scan();return;}if(id==='filter'){api.importPhotos();return;}if(id==='print'){api.scrollPrint();return;}if(id==='calibrate'){api.calibrate();return;}if(id==='share'){api.saveOriginal();return;}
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
  if(id==='organize'){form.append(el('p','Enter pages in the new order. Leave out pages to delete them from the copy. Rotation applies to the selected pages.','hint'));const f=addFields(form,[['order','Pages in desired order','text',s.count>1?'1-'+Math.min(s.count,100):'1'],['rotate','Rotate selected pages','select',[['0','Keep orientation'],['90','90° clockwise'],['180','180°'],['270','270° clockwise']]]]);action(form,'Create organized copy',async()=>result(await pdfTools.organizePdf(api.lib(),await bytes(s),parseOrder(f.order.value,s.count).map(page=>({page,rotate:Number(f.rotate.value)}))),'Organized document'));return;}
  const cur=Math.max(1,Math.min(s.count,api.currentPage()||1));
  if(id==='crop'){form.append(el('p','Trim page edges in millimetres. Cropping hides content; it is not secure redaction.','hint'));const f=addFields(form,[['page','Page number','number',cur,{min:1,max:s.count}],...['left','bottom','right','top'].map(k=>[k,k+' (mm)','number',0,{min:0,max:250,step:.5}])]);action(form,'Crop page',async()=>result(await pdfTools.cropPdf(api.lib(),await bytes(s),Object.fromEntries(Object.entries(f).map(([k,v])=>[k,k==='page'?Number(v.value):Number(v.value)*72/25.4]))),'Cropped document'));return;}
  if(id==='fill'){form.append(el('p','Supported AcroForm text and checkbox fields. For a flat scan, use Add text and Fill & sign.','hint'));try{const defs=(await pdfTools.listFormFields(api.lib(),await bytes(s))).filter(f=>!f.readOnly&&['text','checkbox'].includes(f.type));if(!defs.length){form.append(el('p','No supported interactive form fields. Use the visible text overlay tool.','hint'));form.append(button('Add text',()=>{dialog.close();setTimeout(()=>open('addtext'),0);}));return;}const map=Object.create(null);for(const def of defs){const name=def.name;const [w,i]=FIELD(name,name,def.type==='checkbox'?'checkbox':'text',def.type==='checkbox'?'':String(def.value??''));if(def.type==='checkbox')i.checked=Boolean(def.value);form.append(w);map[name]=i;}action(form,'Fill PDF copy',async()=>{const values=Object.create(null);for(const [k,i]of Object.entries(map))values[k]=i.type==='checkbox'?i.checked:i.value;await result(await pdfTools.fillPdf(api.lib(),await bytes(s),values),'Completed form');});}catch(e){report(e.message);}return;}
  if(id==='password'){if(!api.native){form.append(el('p','Password encryption is available inside the signed Android app. This browser workspace cannot encrypt PDFs with its local engine.','tool-limited'));return;}const f=addFields(form,[['pass','Opening password','password','',{minLength:8,maxLength:64,autocomplete:'new-password'}],['again','Confirm password','password','',{minLength:8,maxLength:64,autocomplete:'new-password'}]]);form.append(el('p','Keep your password safe. A new encrypted PDF is saved; the source stays unchanged.','hint'));action(form,'Encrypt and save copy',async()=>{if(f.pass.value.length<8||f.pass.value!==f.again.value)throw Error('Use at least eight characters and enter the same password twice.');const pw=f.pass.value;f.pass.value=f.again.value='';await api.protect(await bytes(s),pw);dialog.close();});return;}
  if(id==='compress'){form.append(el('p','Compression replaces PDF pages with JPEG images. Searchable text, vector graphics, annotations and forms may be lost; the original is unchanged.','tool-limited'));const f=addFields(form,[['range','Pages in desired order','text','1-'+Math.min(s.count,32)],['quality','Image quality','select',[['.9','High (JPEG 90 · up to 180 dpi)'],['.75','Balanced (JPEG 75 · up to 140 dpi)'],['.55','Compact (JPEG 55 · up to 100 dpi)']]]]);action(form,'Create image-compressed copy',async()=>{const pages=parseOrder(f.range.value,s.count);if(pages.length>32)throw Error('Compress at most 32 pages per batch.');const q=Number(f.quality.value),items=[];for(let i=0;i<pages.length;i++){setMessage('Rendering '+(i+1)+' of '+pages.length);items.push(await api.renderPage(s,pages[i],q===.9?180:q===.75?140:100,q));}const out=await pdfTools.imagePdf(api.lib(),items);await result(out,'Image-compressed document');});return;}
  if(id==='export'){
   form.append(el('p','Extract selectable text to TXT, Word or CSV; render page images to JPEG or PowerPoint. Word/CSV are text-only, not exact layout or table reconstruction. PowerPoint uses page images (not editable text). Scans without selectable text need Nepal Scan OCR.','hint'));
   const f=addFields(form,[['page','Page to export as JPEG','number',cur,{min:1,max:s.count}],['dpi','JPEG quality','select',[['150','150 dpi'],['300','Up to 300 dpi']]],['pptRange','PowerPoint page range','text','1-'+Math.min(s.count,20)]]);
   action(form,'Save selected page as JPEG',async()=>{if(s.allowPrint===false||s.highQuality===false)throw Error('This PDF restricts print/export.');const item=await api.renderPage(s,Number(f.page.value),Number(f.dpi.value),.93);await api.saveBytes(item.bytes,'Nepal Print page '+f.page.value+'.jpg','image/jpeg');});
   action(form,'Save document text (TXT)',async()=>{const doc=await api.extractText(s);const text=doc.pages.map(x=>'Page '+x.number+'\n'+x.text).join('\n\n');if(!text.trim())throw Error('No selectable text. Use Nepal Scan OCR.');await api.saveBytes(new TextEncoder().encode((doc.limited?'Partial export · first '+doc.pages.length+' of '+doc.totalPages+' pages\n\n':'')+text),'Nepal Print extracted text.txt','text/plain');});
   action(form,'Save text-only Word (.docx)',async()=>{const doc=await api.extractText(s);if(doc.limited)report('Export limited to available '+doc.pages.length+' pages.');await api.saveBytes(pdfTools.textDocx(doc.pages.map(p=>({page:p.number,text:p.text}))),doc.limited?'Nepal Print partial text.docx':'Nepal Print text.docx','application/vnd.openxmlformats-officedocument.wordprocessingml.document');});
   action(form,'Save spreadsheet (.csv)',async()=>{const doc=await api.extractText(s);const data=pdfTools.textCsv(doc.pages.map(p=>({page:p.number,text:p.text})));await api.saveBytes(typeof data==='string'?new TextEncoder().encode(data):data,doc.limited?'Nepal Print partial text.csv':'Nepal Print text.csv','text/csv');});
   action(form,'Save page-image PowerPoint (.pptx)',async()=>{if(s.allowPrint===false||s.highQuality===false)throw Error('This PDF restricts print/export.');const selected=parseOrder(f.pptRange.value,s.count);if(selected.length>20)throw Error('Choose at most 20 slides per export.');const images=[];for(let i=0;i<selected.length;i++){setMessage('Rendering slide '+(i+1)+' of '+selected.length);images.push(await api.renderPage(s,selected[i],150,.88));}await api.saveBytes(pdfTools.imagesPptx(images),'Nepal Print pages.pptx','application/vnd.openxmlformats-officedocument.presentationml.presentation');});return;
  }
  if(['addtext','image','sign','comment'].includes(id)){
   form.append(el('p','Add a visible overlay to a new PDF copy. Existing PDF text is not rewritten. Coordinates are millimetres from the bottom-left of an unrotated page. A visible signature is not a certificate-based digital signature.','hint'));
   const defs=[['page','Page number','number',cur,{min:1,max:s.count}],['x','Left (mm)','number',15,{min:0,max:600,step:1}],['y','Bottom (mm)','number',25,{min:0,max:600,step:1}],['w','Width (mm)','number',70,{min:2,max:600,step:1}],['h','Height (mm)','number',20,{min:2,max:600,step:1}]];
   if(id==='image')defs.push(['img','JPEG or PNG image','file','',{accept:'image/jpeg,image/png'}]);else if(id==='comment'){defs.push(['kind','Mark style','select',[['comment','Visible note'],['highlight','Highlight rectangle']]],['text','Comment text','text','Review note',{maxLength:400}]);}else defs.push(['text',id==='sign'?'Typed signature (or draw below)':'Text to add','textarea','',{maxLength:1000}]);const f=addFields(form,defs);
   let ink=null;if(id==='sign'){const canvas=el('canvas',undefined,'tool-signature');canvas.setAttribute('aria-label','Draw your signature');ink=drawSignature(canvas);form.append(canvas,button('Clear drawing',()=>ink.clear()));}
   const pic=el('img',undefined,'tool-placement');pic.alt='Page positioning preview. Tap to choose lower-left placement.';form.append(el('p','Tap the preview to position the overlay. Review the resulting PDF before saving. Coordinates on rotated/cropped pages may need manual adjustment.','hint'),pic);
   let previewUrl=null;const updatePreview=async()=>{try{const item=await api.renderPage(s,Number(f.page.value),65,.8);if(previewUrl)URL.revokeObjectURL(previewUrl);previewUrl=URL.createObjectURL(new Blob([item.bytes],{type:'image/jpeg'}));pic.src=previewUrl;pic.onclick=e=>{const r=pic.getBoundingClientRect();f.x.value=Math.round((e.clientX-r.left)/r.width*item.width/72*25.4);f.y.value=Math.round((r.bottom-e.clientY)/r.height*item.height/72*25.4);};}catch{}};f.page.onchange=updatePreview;dialog.addEventListener('close',()=>{if(previewUrl)URL.revokeObjectURL(previewUrl);},{once:true});void updatePreview();
   action(form,'Apply to PDF copy',async()=>{const kind=id==='addtext'?'text':id==='comment'?f.kind.value:id;const options={page:Number(f.page.value),kind,x:Number(f.x.value)*72/25.4,y:Number(f.y.value)*72/25.4,w:Number(f.w.value)*72/25.4,h:Number(f.h.value)*72/25.4,text:f.text?.value||''};if(id==='image'){const file=f.img.files[0];if(!file||file.size>20*1024*1024)throw Error('Choose a PNG or JPEG up to 20 MiB.');options.imageBytes=new Uint8Array(await file.arrayBuffer());options.imageType=file.type;}if(ink){const drawn=await ink.image();if(drawn){options.kind='image';options.imageBytes=drawn;options.imageType='image/png';}}await result(await pdfTools.overlayPdf(api.lib(),await bytes(s),options),'Edited document');});return;
  }
 }
 render();switchNav('home');return {track,open,clear:()=>{reading.clear();recent=[];starred.clear();renderFiles();}};
}
