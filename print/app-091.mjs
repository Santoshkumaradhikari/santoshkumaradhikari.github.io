import {createVisiblePageCopy} from './visible-pages-091.mjs';
import {photoPageSize,DEFAULT_PHOTO_PPI} from './photo-size-091.mjs';
import {burnRedactions} from './redaction-091.mjs';
import {pdfPermissions,authorize,boundedBytes,outputBudget} from './safety-091.mjs';
import {mountToolCentre} from './tool-centre-091.mjs';
import {decodePhoto,imageHeader,MiB} from './import-limits-091.mjs';
import {PRESETS,cleanPreset,storePreset,loadPreset,forgetPreset} from './presets-091.mjs';
import {PAPER, selectedPages, makePlan, MAX_SHEETS} from './layout-091.mjs';
import {makeScanReview} from './scan-filters-091.mjs';
import {originalPdf,sheetPdf,safeFilename,nativeBridge,requestNative,sendNative,saveBrowser,vectorLayout,preflight,calibrationPdf} from './output-091.mjs';

const $=id=>document.getElementById(id), radio=n=>document.querySelector(`input[name="${n}"]:checked`).value;
const MAX_FILE=100*1024*1024, MAX_PDF_PAGES=1000, MAX_BITMAP=6_400_000, MAX_OUTPUT_PIXELS=45_000_000;
const preview=$('canvas'), stage=$('stage'), printSheets=$('printSheets'), dialog=$('unlock');
const status=(message)=>{$('status').textContent=message;$('workspaceStatus').textContent=message;};
let documentCentre;
let source, openTask, pendingTask, openSeq=0, revision=0, plan, sheet=0, previewVersion=0, updateTimer, jobUrls=[], jobStyle, ready=false, busy=false, outputBusy=false, preparedBlobs=[], preparedPdf=null, preparedKind=null, preparedUrl=null;
const jsRoot=new URL('./',import.meta.url);
const destroy=task=>{if(task) Promise.resolve(task.destroy()).catch(()=>{});};
const clamp=(v,min,max,fallback)=>v===''?fallback:Math.min(max,Math.max(min,Number(v)||0));
const num=(id,min,max,fallback)=>clamp($(id).value,min,max,fallback);
const opts=()=>({qualityMode:$('qualityMode').value,paper:$('paper').value,paperW:num('paperW',40,600,210),paperH:num('paperH',40,600,297),orientation:$('orientation').value,range:radio('range'),expression:$('pages').value,current:Number($('current').value)||1,subset:$('subset').value,reverse:$('reverse').checked,mode:radio('mode'),scaling:$('scaling').value,scale:num('scale',10,400,100),tileScale:num('tileScale',100,300,150),overlap:num('overlap',0,20,5),nup:Number($('nup').value),borders:$('borders').checked,margin:num('margin',0,30,10),dpi:Number($('dpi').value),gray:$('gray').checked});
let binaryData;
class PdfDataFactory {
  async fetch({kind,filename}) {
    binaryData ??= fetch(new URL('pdf-data.bin',jsRoot))
      .then(response=>{if(!response.ok)throw Error('PDF support files are unavailable.');return response.arrayBuffer();})
      .then(bytes=>{const length=new DataView(bytes).getUint32(0);
        if(length<2||length>65536||length>bytes.byteLength-4)throw Error('Invalid PDF support data.');
        return {bytes,start:4+length, map:JSON.parse(new TextDecoder().decode(new Uint8Array(bytes,4,length)))};
      }).catch(error=>{binaryData=null;throw error;});
    const {bytes,start,map}=await binaryData;
    const entry=map[kind+'/'+filename];
    if(!Array.isArray(entry))throw Error('Missing PDF support resource.');
    return new Uint8Array(bytes.slice(start+entry[0],start+entry[0]+entry[1]));
  }
}
function dropJob(){
  for(const url of jobUrls) URL.revokeObjectURL(url);
  jobUrls=[]; preparedBlobs=[];preparedPdf=null;preparedKind=null;if(preparedUrl)URL.revokeObjectURL(preparedUrl);preparedUrl=null;$('qualityResult').textContent='Not prepared';$('preparedSave').disabled=true; printSheets.replaceChildren(); jobStyle?.remove();jobStyle=null;
  ready=false;$('print').hidden=true;$('prepare').hidden=false;
}
function stopOpen(){
  $('photoSizeSettings').hidden=true;$('visibleSave').disabled=true;
  openSeq++; if(dialog.open) dialog.close('cancel');
  destroy(pendingTask);pendingTask=null;destroy(openTask);openTask=null;
  source?.image?.close?.();source=null;
  $('current').replaceChildren();$('file').value='';$('fileInfo').textContent='No document open';
  $('original').disabled=$('current').disabled=$('clear').disabled=$('vectorSave').disabled=$('vectorPrint').disabled=true;stage.classList.add('empty-stage');
}
function displayOpts(){
  const o=opts();
  $('customPaper').hidden=o.paper!=='Custom';$('customRange').hidden=o.range!=='custom';
  $('sizeOpts').hidden=o.mode!=='size';$('scaleWrap').hidden=o.scaling!=='custom';
  $('posterOpts').hidden=o.mode!=='poster';$('multipleOpts').hidden=o.mode!=='multiple';$('bookletHelp').hidden=o.mode!=='booklet';
}
function goToPreview(){document.querySelector('.preview').scrollIntoView({block:'start',behavior:'auto'});}
$('jumpPreview').onclick=goToPreview;
function blankPreview(){
  plan=null;$('preflight').textContent='Open a document to inspect paper, geometry and print quality.';stage.classList.add('empty-stage');preview.hidden=true;preview.width=1;preview.height=1;$('empty').hidden=false;
  $('prev').disabled=$('next').disabled=$('prepare').disabled=true;$('sheetInfo').textContent='No sheets';
}
function changed(){
  displayOpts();revision++;previewVersion++;plan=null;dropJob();$('prepare').disabled=true;
  clearTimeout(updateTimer);updateTimer=setTimeout(rebuild,110);
}
function reset(){
  for(const [id,value] of Object.entries({paper:'A4',paperW:210,paperH:297,orientation:'auto',subset:'all',pages:'',scaling:'shrink',scale:100,tileScale:150,overlap:5,nup:2,margin:10,dpi:150,qualityMode:'auto'})) $(id).value=value;
  for(const id of ['reverse','borders','gray']) $(id).checked=false;
  document.querySelector('input[name=mode][value=size]').checked=true;
  document.querySelector('input[name=range][value=all]').checked=true;
  sheet=0;changed();
}
function updateSource(){
  $('photoSizeSettings').hidden=source.kind!=='image';
  if(source.kind==='image'){$('photoPpi').value=String(DEFAULT_PHOTO_PPI);updatePhotoSize();}
  $('visibleSave').disabled=source.kind!=='pdf'||source.allowCopy===false||source.allowPrint===false||source.highQuality===false||source.signed||source.hasForms;
  const frag=document.createDocumentFragment();
  for(let n=1;n<=source.count;n++) frag.append(new Option(String(n),String(n)));
  $('current').replaceChildren(frag); $('current').disabled=$('clear').disabled=false;
  $('original').disabled=!source.file;const vector=source.kind==='pdf'&&source.allowPrint&&source.highQuality;$('vectorSave').disabled=!vector||source.allowCopy===false;$('vectorPrint').disabled=!vector;stage.classList.remove('empty-stage');$('fileInfo').textContent=`${source.name} · ${source.count} ${source.count===1?'page':'pages'}`;
  sheet=0;changed();if(source.file)documentCentre?.track(source.file);
}
async function readFile(file) {
  const me=++openSeq;
  if(dialog.open)dialog.close('cancel');
  destroy(pendingTask);pendingTask=null;
  if(!file||file.size===0||file.size>MAX_FILE){status('Choose a non-empty file up to 100 MiB. Previous document retained.');return false;}
  let candidate,task;

  status('Opening locally…');
  try{
    if(/\.pdf$/i.test(file.name)||file.type==='application/pdf'){
      const pdfjs=await import('./pdf.mjs');if(me!==openSeq) return false;
      pdfjs.GlobalWorkerOptions.workerSrc=new URL('pdf.worker.mjs',jsRoot).href;
      const data=new Uint8Array(await file.arrayBuffer());
      if(me!==openSeq)return false;
      task=pdfjs.getDocument({data,BinaryDataFactory:PdfDataFactory,useWorkerFetch:false,cMapPacked:true,useWasm:false,isEvalSupported:false,enableXfa:false,maxImageSize:32_000_000});
      pendingTask=task;
      task.onPassword=(submit,code)=>{
        if(me!==openSeq)return false;
        $('passwordHint').textContent=code===2?'That password didn’t unlock the PDF. Try again.':'Enter the PDF’s password. It stays on this device.';
        $('password').value='';dialog.returnValue='cancel';dialog.showModal();$('password').focus();
        dialog.addEventListener('close',()=>{
          const value=$('password').value;$('password').value='';
          if(me!==openSeq)return false;
          if(dialog.returnValue==='unlock'&&value){submit(value);return;}
          destroy(task);if(pendingTask===task)pendingTask=null;status('PDF opening cancelled. Previous document retained.');
        },{once:true});
      };
      const pdf=await task.promise;
      if(me!==openSeq)return false;
      if(pdf.numPages>MAX_PDF_PAGES) throw Error('This PDF has over 1,000 pages. Open a smaller document.');
      if(pdf.isPureXfa)throw Error('This PDF uses an XFA form. Open it in a reader that supports XFA.');
      const permissions=await pdf.getPermissions();
      if(me!==openSeq)return false;
      const rights=pdfPermissions(permissions,pdfjs.PermissionFlag);
      const metadata=await pdf.getMetadata();
      const first=await pdf.getPage(1),view=first.getViewport({scale:1});
      if(!Number.isFinite(view.width*view.height)||view.width<1||view.height<1||view.width>20000||view.height>20000)throw Error('This PDF has unsupported page dimensions.');
      if(me!==openSeq)return false;
      const signed=Boolean(metadata?.info?.IsSignaturesPresent),hasForms=Boolean(metadata?.info?.IsAcroFormPresent||metadata?.info?.IsXFAPresent);
      candidate={kind:'pdf',pdf,count:pdf.numPages,name:file.name,file,sizes:new Map([[1,{w:view.width,h:view.height}]]),...rights,signed,hasForms,scanImage:file.name==='Nepal Print filtered scan.pdf'};
    } else if(/\.(?:jpe?g|png|webp)$/i.test(file.name)||/^(image\/(jpeg|png|webp))$/.test(file.type)) {
      const image=await decodePhoto(file,4096);
      if(me!==openSeq){image.close();return false;}

      const sourceMeta=imageHeader(await file.slice(0,4*MiB).arrayBuffer());if(me!==openSeq){image.close();return false;}
      const photoPixels={w:sourceMeta?.w||image.width,h:sourceMeta?.h||image.height};
      candidate={kind:'image',image,count:1,name:file.name,file,photoPixels,sizes:new Map([[1,photoPageSize(photoPixels.w,photoPixels.h)]])};
    } else throw Error('Open a PDF, JPEG, PNG or WebP file.');
    if(me!==openSeq){candidate?.image?.close?.();return false;}
    // Commit only after the candidate has passed parsing, permissions and geometry checks.
    const oldTask=openTask,oldSource=source;
    source=candidate;openTask=task||null;pendingTask=null;
    destroy(oldTask);oldSource?.image?.close?.();
    updateSource();return source.file===file;
  }catch(err){
    candidate?.image?.close?.();destroy(task);
    if(pendingTask===task)pendingTask=null;
    if(me!==openSeq)return false;
    status((err?.message?.startsWith('This ')?err.message:'Could not open this file. Check the format, password or whether it is damaged.')+' Previous document retained.');
    return false;
  }
}

function updatePhotoSize(){
 if(source?.kind!=='image')return;
 const p=source.photoPixels,ppi=Number($('photoPpi').value);
 try{const size=photoPageSize(p.w,p.h,ppi);source.sizes.set(1,size);$('photoSizeInfo').textContent=p.w+' × '+p.h+' source px · '+(size.w/72*25.4).toFixed(1)+' × '+(size.h/72*25.4).toFixed(1)+' mm at '+ppi+' PPI (user-selected, not measured). Decoded '+source.image.width+' × '+source.image.height+' px; printer calibration still needed.';$('photoPpi').setCustomValidity('');changed();}
 catch(e){$('photoPpi').setCustomValidity(e.message);$('photoPpi').reportValidity();}
}
$('photoPpi').addEventListener('change',updatePhotoSize);
function demo(){
  stopOpen();source={kind:'sample',count:4,name:'Sample print guide',sizes:new Map(Array.from({length:4},(_,i)=>[i+1,{w:595.28,h:841.89}]))};
  updateSource();
}
async function rebuild(){
  const mine=revision,o=opts(),doc=source;
  if(!doc){blankPreview();return;}
  try{
    const p=selectedPages(o,doc.count);
    const maxPages=o.mode==='booklet'?MAX_SHEETS*2:o.mode==='multiple'?MAX_SHEETS*o.nup:MAX_SHEETS;
    if(p.length>maxPages)throw Error(`Select a smaller range (up to ${maxPages} document pages in this layout).`);
    for(const n of p){
      if(doc.sizes.has(n))continue;
      const v=(await doc.pdf.getPage(n)).getViewport({scale:1});
      if(mine!==revision)return;
      if(!Number.isFinite(v.width*v.height)||v.width<1||v.height<1||v.width>20000||v.height>20000)throw Error('A page has unsupported dimensions.');
      doc.sizes.set(n,{w:v.width,h:v.height});
    }
    if(mine!==revision)return;
    plan=makePlan(o,p,doc.sizes);const info=preflight(plan,o.dpi,doc.highQuality===false);$('preflight').textContent=`${plan.wMm} × ${plan.hMm} mm · ${info.sides} sides · ${info.placed} page placements${info.blank?' · '+info.blank+' blank booklet positions':''}${info.clipped?' · '+info.clipped+' clipped/tiled placements':''} · raster quality up to ${info.dpi} dpi.`;sheet=Math.min(sheet,plan.sheets.length-1);
    status(doc.allowPrint===false?'Preview only: this PDF restricts printing.':`${p.length} document ${p.length===1?'page':'pages'} • ${plan.sheets.length} output ${plan.sheets.length===1?'side':'sides'}`);
    showPreview();
  }catch(e){if(mine===revision){blankPreview();status(e.message||'Could not prepare this page range.');}}
}
function drawSample(ctx,n,w,h){
  ctx.save();ctx.scale(w/595.28,h/841.89);ctx.fillStyle='#fff';ctx.fillRect(0,0,596,843);
  ctx.fillStyle='#173f9e';ctx.fillRect(48,52,56,9);ctx.font='bold 14px system-ui';ctx.fillText('NEPAL PRINT  /  SAMPLE',48,90);
  ctx.fillStyle='#171d2b';ctx.font='bold 36px system-ui';ctx.fillText(['A better print','Check your margins','Choose a layout','Ready for paper'][n-1],48,158);
  ctx.fillStyle='#525d70';ctx.font='16px system-ui';ctx.fillText('This is a synthetic document for checking output.',48,210);
  for(let i=0;i<6;i++){ctx.fillStyle=i%2===0?'#dbe7ff':'#ebf1fb';ctx.fillRect(48,244+39*i,425-21*i,15);}
  ctx.fillStyle='#173f9e'; ctx.fillRect(48,510,136,90);ctx.fillStyle='#43a78a';ctx.fillRect(197,510,136,90);ctx.fillStyle='#e8a352';ctx.fillRect(346,510,136,90);
  ctx.fillStyle='#525d70';ctx.font='16px system-ui';ctx.fillText(`Print workspace  •  Page ${n} of 4`,48,780);ctx.restore();
}
const context=c=>c.getContext('2d',{alpha:false});
async function renderSheet(doc,job,i,density,gray,invalid){
  const temp=document.createElement('canvas');temp.width=Math.max(1,Math.floor(job.w*density));temp.height=Math.max(1,Math.floor(job.h*density));
  const out=context(temp);out.fillStyle='#fff';out.fillRect(0,0,temp.width,temp.height);out.scale(temp.width/job.w,temp.height/job.h);
  for(const cell of job.sheets[i]){
    if(invalid())throw Error('Cancelled');
    const {n,box}=cell;if(!n)continue;
    out.save();out.beginPath();out.rect(box.x,box.y,box.w,box.h);out.clip();
    out.filter=gray?'grayscale(100%)':'none';
    if(doc.kind==='image')out.drawImage(doc.image,cell.x,cell.y,cell.w,cell.h);
    else if(doc.kind==='sample') {
      const sample=document.createElement('canvas');sample.width=596;sample.height=843;drawSample(context(sample),n,596,843);
      out.drawImage(sample,cell.x,cell.y,cell.w,cell.h);
    }else{
      const p=await doc.pdf.getPage(n);if(invalid())throw Error('Cancelled');
      const base=p.getViewport({scale:1}), d=density*cell.w/base.width;
      const scale=Math.min(d,Math.sqrt(MAX_BITMAP/(base.width*base.height)),4096/base.width,4096/base.height);
      const v=p.getViewport({scale});
      const image=document.createElement('canvas');image.width=Math.max(1,Math.ceil(v.width));image.height=Math.max(1,Math.ceil(v.height));
      await p.render({canvasContext:context(image),canvas:image,viewport:v,intent:'print',background:'#ffffff'}).promise;
      if(invalid())throw Error('Cancelled');
      out.drawImage(image,cell.x,cell.y,cell.w,cell.h);image.width=1;image.height=1;
    }
    out.restore();
    if(cell.border){out.strokeStyle='#596274';out.lineWidth=.6;out.strokeRect(box.x,box.y,box.w,box.h);}
  }
  return temp;
}
async function showPreview(){
  if(!plan||!source)return;
  const token=++previewVersion, i=sheet, job=plan;
  $('paperInfo').textContent=`${opts().paper} · ${job.wMm>job.hMm?'Landscape':'Portrait'}`;
  $('sheetInfo').textContent=`Side ${i+1} of ${job.sheets.length}`;
  $('prev').disabled=i===0;$('next').disabled=i>=job.sheets.length-1;
  try{
    const result=await renderSheet(source,job,i,Math.min(1.6,Math.max(0.3,Math.min((stage.clientWidth-38)/job.w,(stage.clientHeight-38)/job.h))*(devicePixelRatio||1)),opts().gray,()=>token!==previewVersion);
    if(token!==previewVersion){result.width=result.height=1;return;}
    preview.width=result.width;preview.height=result.height;
    const fit=Math.min((stage.clientWidth-38)/job.w,(stage.clientHeight-38)/job.h);
    preview.style.width=`${Math.max(1,Math.floor(fit*job.w))}px`;preview.style.height=`${Math.max(1,Math.floor(fit*job.h))}px`;
    context(preview).drawImage(result,0,0);result.width=1;result.height=1;
    stage.classList.remove('empty-stage');preview.hidden=false;$('empty').hidden=true;$('prepare').disabled=busy||source.allowPrint===false;
  }catch(e){if(token===previewVersion){blankPreview();status('This document page could not be rendered.');}}
}
async function prepare(){
  if(!plan||!source||busy||source.allowPrint===false)return;
  const token=revision,job=plan,doc=source,o=opts();
  busy=true;$('prepare').disabled=true;
  dropJob();
  const info=preflight(job,o.dpi,doc.highQuality===false),density=info.dpi/72;
  let fallback='';
  if(o.qualityMode!=='raster'&&doc.kind==='pdf'&&doc.highQuality===true&&!o.gray&&!doc.signed&&!doc.hasForms&&doc.allowCopy!==false){
    try{
      status('Preparing vector-quality layout…');
      const bytes=await vectorLayout(lib(),new Uint8Array(await doc.file.arrayBuffer()),job,doc.sizes,()=>token!==revision);
      if(token!==revision)throw Error('Settings changed.');
      preparedPdf=boundedBytes(bytes);preparedKind='vector';ready=true;
      preparedUrl=URL.createObjectURL(new Blob([bytes],{type:'application/pdf'}));
      $('prepare').hidden=true;$('print').hidden=false;$('preparedSave').disabled=doc.allowCopy===false||doc.highQuality===false||doc.signed||doc.hasForms;
      $('print').textContent=native?'Print vector PDF':'Open vector PDF to print';
      $('qualityResult').textContent=doc.scanImage?'Scan images retained · no extra raster conversion':'Vector layout · retained PDF page content';
      status(`Ready · ${job.sheets.length} ${doc.scanImage?'scan-layout':'vector-layout'} sides. Preview before printing.`);
      busy=false;return;
    }catch(e){fallback='Vector unavailable for this PDF; using image-rendered sheets. ';if(token!==revision){busy=false;$('prepare').disabled=!plan||source?.allowPrint===false;return;}}
  }else if(o.qualityMode==='raster')fallback='Image compatibility selected. ';
  else if(o.gray)fallback='Grayscale uses image-rendered sheets. ';
  else if(doc.kind==='image')fallback='Photo source: image-rendered sheets. ';
  else if(doc.kind==='sample')fallback='Sample: image-rendered sheets. ';
  else fallback='PDF cannot use vector layout; image-rendered sheets. ';
  if(doc.signed||doc.hasForms)fallback='Visual printing only: signatures and interactive form structure are not preserved in raster print sheets. ';
  if(job.sheets.length>32){busy=false;$('prepare').disabled=false;status('This job requires raster rendering. Select up to 32 output sides per batch, or use original PDF quality to retain all pages.');return;}
  let bytesTotal=0;const urls=[],blobs=[],frag=document.createDocumentFragment();
  try{
    for(let i=0;i<job.sheets.length;i++){
      if(token!==revision)throw Error('Cancelled');
      status(`Preparing side ${i+1} of ${job.sheets.length}…`);
      const c=await renderSheet(doc,job,i,density,o.gray,()=>token!==revision);
      const blob=await new Promise(resolve=>c.toBlob(resolve,'image/png'));
      c.width=1;c.height=1;if(!blob)throw Error('Image encoding failed');
      bytesTotal=outputBudget(bytesTotal,blob.size);blobs.push(blob);const url=URL.createObjectURL(blob);urls.push(url);
      const image=new Image();image.src=url;image.alt='';await image.decode();
      const div=document.createElement('div');div.className='print-sheet';div.style.width=`${job.wMm}mm`;div.style.height=`${job.hMm-.20}mm`;div.append(image);frag.append(div);
    }
    if(token!==revision)throw Error('Cancelled');
    jobUrls=urls;preparedBlobs=blobs;preparedKind='raster';printSheets.replaceChildren(frag);
    jobStyle=document.createElement('style');
    jobStyle.textContent=`@page { size:${job.wMm}mm ${job.hMm}mm; margin:0; }`;
    document.head.append(jobStyle);
    ready=true;$('qualityResult').textContent=`Image layout · up to ${info.dpi} dpi${native?'':' · browser sheets 0.2 mm shorter'}; calibrate physical output`;$('print').textContent='Open print dialog';$('preparedSave').disabled=doc.allowCopy===false||doc.highQuality===false||doc.signed||doc.hasForms;$('prepare').hidden=true;$('print').hidden=false;$('print').focus();
    const used=Math.floor(density*72+0.0001);
    status(`${fallback}Ready to print ${job.sheets.length} ${job.sheets.length===1?'side':'sides'}${used<o.dpi?` · up to ${used} dpi sheet resolution`:''}. Choose the matching paper size in the system dialog.`);
  }catch(e){for(const u of urls)URL.revokeObjectURL(u);if(token===revision)status('Could not prepare this batch. Try fewer pages or Draft quality.');}
  finally{busy=false;$('prepare').disabled=!plan||source?.allowPrint===false;}
}
function applyPreset(raw){
 const prefs=cleanPreset(raw);
 for(const [id,val] of Object.entries(prefs)){
  if(id==='mode')document.querySelector('input[name=mode][value='+val+']').checked=true;
  else if(typeof val==='boolean')$(id).checked=val;
  else $(id).value=String(val);
 }
 sheet=0;changed();status('Layout preset applied. Review paper size and layout before printing.');
}
const presetStore=()=>{try{return window.localStorage;}catch{return null;}};
for(const button of document.querySelectorAll('[data-preset]'))button.onclick=()=>applyPreset(PRESETS[button.dataset.preset]);
$('presetSave').onclick=()=>status(storePreset(presetStore(),opts())?'Saved layout preferences on this device.':'Local layout storage is unavailable.');
$('presetLoad').onclick=()=>{const p=loadPreset(presetStore());if(p)applyPreset(p);else status('No saved layout yet.');};
$('presetForget').onclick=()=>status(forgetPreset(presetStore())?'Saved layout removed.':'Local storage is unavailable.');
$('settings').addEventListener('input',()=>{sheet=0;changed();});
$('current').addEventListener('change',()=>{sheet=0;changed();});
$('prev').onclick=()=>{if(sheet>0){sheet--;showPreview();}};
$('next').onclick=()=>{if(plan&&sheet+1<plan.sheets.length){sheet++;showPreview();}};
$('file').onchange=(e)=>{const file=e.target.files[0];if(file){e.target.value='';readFile(file);}};
$('demo').onclick=demo;
$('clear').onclick=()=>{stopOpen();changed();status('Document closed.');};
$('reset').onclick=reset;
$('prepare').onclick=prepare;
const native=nativeBridge();
$('vectorPrint').hidden=!native;
if(native){document.documentElement.classList.add('native-print');for(const id of ['apkLink','sourceLink','scanLink','releaseNote','previousLink','proofLink','benchmarkLink'])$(id).hidden=true;}
const scanReady=async file=>{
 if(!await readFile(file))return false;
 // A scan is a new document. Do not carry the previous job's grayscale, range, poster or booklet settings into it.
 const size=source.sizes.get(1),short=Math.min(size.w,size.h),long=Math.max(size.w,size.h);
 reset();$('paper').value=Math.abs(short-612)<3&&Math.abs(long-792)<3?'Letter':'A4';
 $('margin').value='0';$('orientation').value='auto';changed();
 // Browser review closes immediately after this callback; native review is already dismissed.
 requestAnimationFrame(()=>goToPreview());return true;
};
const scanReview=makeScanReview({onReady:scanReady,report:status,lib:()=>lib()});
if(native){$('batchScan').hidden=false;$('scanHelp').textContent='In-app high-detail camera and automatic/manual crop, eight filters, per-page review and batch capture. Use Scan to return straight to this print workspace.';}
$('cameraScan').onclick=()=>{if(native)requestNative({type:'capture',batch:false}).catch(e=>status(e.message));else $('cameraInput').click();};
$('batchScan').onclick=()=>requestNative({type:'capture',batch:true}).catch(e=>status(e.message));
$('importScan').onclick=()=>{if(native)requestNative({type:'scanImport'}).catch(e=>status(e.message));else $('scanInput').click();};
for(const id of ['cameraInput','scanInput'])$(id).onchange=e=>{scanReview(e.target.files);e.target.value='';};
const lib=()=>{if(!globalThis.PDFLib)throw Error('PDF export support is unavailable. Reload the app.');return globalThis.PDFLib;};
const fileMime=file=>['application/pdf','image/jpeg','image/png','image/webp'].includes(file.type)?file.type:(/\.pdf$/i.test(file.name)?'application/pdf':/\.png$/i.test(file.name)?'image/png':/\.webp$/i.test(file.name)?'image/webp':'image/jpeg');
async function outputTask(fn){
  if(outputBusy||busy)return;outputBusy=true;
  try{await fn();}catch(e){status(e?.message||'Could not prepare the output.');}
  finally{outputBusy=false;}
}
async function outputBytes(bytes,name,mime,action,paper='A4',landscape=false,wMm=210,hMm=297){
  boundedBytes(bytes);if(native){await sendNative(bytes,{action,name,mime,paper,landscape,wMm,hMm});status(action==='share'?'Android sharing chooser opened. No send is confirmed.':'Android dialog opened. Completion is not yet confirmed.');}
  else{if(action==='print')throw Error('Use the browser print dialog or download the PDF.');saveBrowser(bytes,name,mime);status('Download requested. Check your browser downloads to confirm.');}
}
async function preparedBytes(){
  if(!ready||!plan)throw Error('Prepare your custom layout first.');if(preparedPdf)return preparedPdf;if(!preparedBlobs.length)throw Error('Prepare your custom layout first.');
  const token=revision,job=plan,blobs=preparedBlobs;
  if(!preparedPdf){status('Creating prepared PDF…');const result=await sheetPdf(lib(),blobs,job.w,job.h,()=>token!==revision);if(token!==revision)throw Error('Settings changed. Prepare again.');preparedPdf=result;}
  return preparedPdf;
}
async function originalBytes(action){
  const doc=source,token=revision,o=opts();
  if(!doc||doc.kind!=='pdf'||!doc.allowPrint||!doc.highQuality)throw Error('Original quality is unavailable for this file.');if(action==='save')authorize(doc,'copy');
  let pages=selectedPages(o,doc.count);
  if(doc.count>MAX_PDF_PAGES)throw Error('Open a smaller PDF.');
  if(pages.length!==doc.count||pages.some((n,i)=>n!==i+1)){authorize(doc,'saveLayout');if(action==='save'&&!confirm('Vector page extraction can retain hidden confidential resources. It does not securely remove omitted content. Continue with the vector copy? For privacy use Save selected visible pages only.'))return;}
  status('Preparing original-quality PDF…');
  let bytes;try{bytes=await originalPdf(lib(),new Uint8Array(await doc.file.arrayBuffer()),pages);}catch(e){throw Error('Original-quality output is not available for this PDF. It may be encrypted or unsupported. Try the custom-layout option if printing is allowed.');}
  if(token!==revision||doc!==source)throw Error('Settings changed. Try again.');
  await outputBytes(bytes,safeFilename(doc.name.replace(/\.pdf$/i,'')+' - original quality'),'application/pdf',action,o.paper,o.orientation==='landscape'||(o.orientation==='auto'&&Boolean(plan&&plan.w>plan.h)),o.paperW,o.paperH);
}
$('vectorSave').onclick=()=>outputTask(()=>originalBytes('save'));
$('visibleSave').onclick=()=>outputTask(async()=>{
 const doc=source,token=revision;
 authorize(doc,'compress');authorize(doc,'saveLayout');
 if(doc.kind!=='pdf')throw Error('Open a PDF.');
 const pages=selectedPages(opts(),doc.count);
 if(pages.length>20)throw Error('Select at most 20 pages for a visible-only copy.');
 if(!confirm('Create a new image-only copy with '+pages.length+' selected pages? Only the rendered visible pixels will be included. Text, vector, forms, links, attachments and original metadata will not be imported. Inspect all output pages before sharing.'))return;
 const {assertEditSafe,imagePdf}=await import('./pdf-tools-091.mjs');await assertEditSafe(lib(),new Uint8Array(await doc.file.arrayBuffer()),{forms:false});
 const guard=()=>{if(token!==revision||doc!==source)throw Error('The document or selection changed. Retry.');};
 const out=await createVisiblePageCopy({pages,totalPages:doc.count,renderPage:n=>renderToolPage(doc,n,200,.95,[]),
   createImagePdf:images=>imagePdf(lib(),images),guard,progress:(n,total)=>status('Rendering visible page '+n+' of '+total)});
 guard();
 await outputBytes(out,safeFilename(doc.name.replace(/\.pdf$/i,'')+' - visible pages only'),'application/pdf','save');
});
$('vectorPrint').onclick=()=>outputTask(()=>originalBytes('print'));
$('preparedSave').onclick=()=>outputTask(async()=>{authorize(source,'saveLayout');if(preparedKind==='vector'&&!confirm('A vector layout can retain hidden source resources or content outside clipped areas. It is not redaction. Continue with vector output? Use image-only output or the dedicated redaction tool for a safer visible copy.'))return;if(source.kind==='pdf')await (await import('./pdf-tools-091.mjs')).assertEditSafe(lib(),new Uint8Array(await source.file.arrayBuffer()),{forms:false});const name=source?.name||'Nepal Print';const bytes=await preparedBytes();await outputBytes(bytes,safeFilename(name.replace(/\.[^.]+$/,'')+' - print layout'),'application/pdf','save');});
$('print').onclick=()=>{
 if(!ready)return;
 if(native){outputTask(async()=>{const o=opts(),job=plan,bytes=await preparedBytes();await outputBytes(bytes,'Nepal Print layout.pdf','application/pdf','print',o.paper,job.w>job.h,job.wMm,job.hMm);});return;}
 if(preparedKind==='vector'&&preparedUrl){const opened=window.open(preparedUrl,'_blank');if(!opened)status('Browser blocked the PDF viewer. Use Save prepared PDF and print that file.');return;}
 if(typeof window.print==='function'){try{window.print();}catch{status('This browser could not open the print dialog. Save the prepared PDF instead.');}}else status('This browser does not expose a print dialog. Save the prepared PDF instead.');
};
$('original').onclick=()=>outputTask(async()=>{if(!source?.file)return;authorize(source,'copy');const file=source.file,bytes=new Uint8Array(await file.arrayBuffer());await outputBytes(bytes,file.name,fileMime(file),'save');});
$('calibrate').onclick=()=>outputTask(async()=>{status('Creating A4 calibration sheet…');const bytes=await calibrationPdf(lib());if(!await readFile(new File([bytes],'Nepal-Print-Calibration-A4.pdf',{type:'application/pdf'})))throw Error('Calibration document could not be opened.');$('paper').value='A4';$('orientation').value='portrait';$('scaling').value='actual';$('margin').value='0';document.querySelector('input[name=mode][value=size]').checked=true;document.querySelector('input[name=range][value=all]').checked=true;$('subset').value='all';$('reverse').checked=false;$('gray').checked=false;$('qualityMode').value='auto';changed();});
window.nepalPrintImport=async(url,name,mime)=>{
 if(!native)return;
 try{const response=await fetch(url);if(!response.ok)throw Error();const blob=await response.blob();const file=new File([blob],name,{type:mime});const ok=name==='Nepal Print filtered scan.pdf'?await scanReady(file):await readFile(file);if(!ok)throw Error('Import not committed');await requestNative({type:'releaseIncoming',token:new URL(url).pathname.split('/').pop()});}
 catch{status('Could not complete the shared import. Your existing document is retained; use Android recovery to retry.');}
};
window.nepalPrintSaveResult=detail=>{if(detail&&typeof detail.ok==='boolean')status(detail.ok?String(detail.detail||'Saved successfully.'):String(detail.detail||'Save not confirmed. Android recovery keeps the staged output.'));};
async function extractDocText(doc=source){
 if(!doc||doc.kind!=='pdf')throw Error('Open a PDF with selectable text. For scanned images, read text in Nepal Scan OCR.');
 if(doc.allowCopy===false)throw Error('This PDF restricts text extraction.');
 const pages=[];let total=0;
 for(let number=1;number<=Math.min(100,doc.count);number++){
  if(source!==doc)throw Error('The open document changed. Add it again.');
  const p=await doc.pdf.getPage(number),textContent=await p.getTextContent();let text='';
  for(const item of textContent.items){if(typeof item.str==='string')text+=item.str+(item.hasEOL?'\n':' ');}
  total+=text.length;if(total>250000){if(!pages.length)throw Error('The extracted text is too large. Choose a shorter PDF.');break;}
  pages.push({number,text:text.trim()});
 }
 if(!pages.some(p=>p.text.trim()))throw Error('No selectable text found. Use OCR in Nepal Scan first.');
 return {name:doc.name,pages,limited:pages.length<doc.count,totalPages:doc.count};
}
async function renderToolPage(doc,num,dpi=150,jpeg=.9,redactions=null){
 if(!doc||doc.kind!=='pdf'||doc.allowPrint===false||!Number.isInteger(num)||num<1||num>doc.count)throw Error('Choose an allowed PDF page number.');
 if(doc.highQuality===false)dpi=Math.min(150,dpi);
 const p=await doc.pdf.getPage(num),base=p.getViewport({scale:1}),scale=Math.min(dpi/72,Math.sqrt(6_400_000/(base.width*base.height)),4096/base.width,4096/base.height),view=p.getViewport({scale});
 const c=document.createElement('canvas');c.width=Math.max(1,Math.ceil(view.width));c.height=Math.max(1,Math.ceil(view.height));try{await p.render({canvasContext:context(c),canvas:c,viewport:view,intent:'print',background:'#fff'}).promise;
 if(redactions!==null)burnRedactions(context(c),c.width,c.height,redactions);
 const mime=redactions!==null?'image/png':'image/jpeg';const b=await new Promise(r=>c.toBlob(r,mime,jpeg));if(!b)throw Error('Could not encode page.');
 const raw=p.getViewport({scale:1,rotation:0});return {bytes:new Uint8Array(await b.arrayBuffer()),type:mime,width:base.width,height:base.height,cropWidth:raw.width/(p.userUnit||1),cropHeight:raw.height/(p.userUnit||1),rotation:p.rotate};}finally{c.width=c.height=1;}
}
documentCentre=mountToolCentre({
 native,lib,report:status,speakNative:native?(text,language)=>requestNative({type:'speak',text,language:language||(/[\u0900-\u097f]/.test(text)?'ne':'en')}):null,stopNative:native?()=>requestNative({type:'stopSpeech'}):null,getSource:()=>source,currentPage:()=>Number($('current').value)||1,
 openFile:readFile,openPicker:()=>$('file').click(),scan:()=>$('cameraScan').click(),importPhotos:()=>$('importScan').click(),
 extractText:extractDocText,renderPage:renderToolPage,renderRedactionPage:(doc,num,regions)=>renderToolPage(doc,num,200,.95,regions),
 saveBytes:(b,n,m)=>outputBytes(b,n,m,'save'),
 saveOriginal:()=>$('original').click(),
 shareOriginal:()=>outputTask(async()=>{if(!source?.file)throw Error('Open a document first.');authorize(source,'copy');const f=source.file;await outputBytes(new Uint8Array(await f.arrayBuffer()),f.name,fileMime(f),native?'share':'save');}),
 clearWorkspace:()=>{stopOpen();changed();scanReview.clear?.();status('Current browser workspace cleared. Saved copies unchanged.'+(native?' Use Android Recover > Clear all recovery copies to delete native drafts and staged outputs.':''));},scrollPrint:goToPreview,calibrate:()=>$('calibrate').click(),
 ocr:native?async(b,language)=>sendNative(b,{action:'ocr',name:'Nepal Print searchable OCR.pdf',mime:'application/pdf',paper:'A4',landscape:false,wMm:210,hMm:297,language}):null,
 protect:async(b,password)=>{if(!native)throw Error('Encryption is available only in the Android app.');boundedBytes(b);await sendNative(b,{action:'protect',name:'Nepal Print protected.pdf',mime:'application/pdf',paper:'A4',landscape:false,wMm:210,hMm:297,password});status('Choose where to save the encrypted copy.');}
});

let sizeTimer;window.addEventListener('resize',()=>{clearTimeout(sizeTimer);sizeTimer=setTimeout(showPreview,120);});
window.addEventListener('beforeunload',e=>{if(scanReview.hasDraft?.()||documentCentre?.hasUnsaved?.()){e.preventDefault();e.returnValue='';}});
window.addEventListener('keydown',e=>{if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='p'&&!dialog.open){e.preventDefault();if(ready)$('print').click();else if(plan&&!busy)prepare();}});
reset();
