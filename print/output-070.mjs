import {requireSafeTransform,boundedBytes,outputBudget} from './safety-070.mjs';
// Original PDFs: retain source bytes if every page is selected in natural order.
// Selected copies retain vector page content, not the original digital signature.
export async function originalPdf(pdfLib, bytes, selected){
  const doc=await pdfLib.PDFDocument.load(bytes,{updateMetadata:false});
  if(doc.isEncrypted)throw Error('This PDF is encrypted; use the authorised custom-layout mode.');
  const count=doc.getPageCount();
  if(!selected.length||selected.some(n=>!Number.isInteger(n)||n<1||n>count))throw Error('Invalid selected page range.');
  if(selected.length===count&&selected.every((n,i)=>n===i+1))return boundedBytes(bytes);
  requireSafeTransform(pdfLib,doc);
  for(const n of selected){const ann=doc.getPage(n-1).node.get(pdfLib.PDFName.of('Annots'));if(ann){const a=doc.context.lookup(ann);if(!(a instanceof pdfLib.PDFArray)||a.size())throw Error('Selected pages contain annotations or links; a vector subset may retain hidden objects. Use an authorized image-only copy instead.');}}

  const output=await pdfLib.PDFDocument.create();
  const pages=await output.copyPages(doc,selected.map(n=>n-1));for(const p of pages)output.addPage(p);
  return boundedBytes(await output.save());
}
export async function sheetPdf(pdfLib, blobs, width, height, stale=()=>false){
  if(!blobs.length||blobs.length>32||!Number.isFinite(width)||!Number.isFinite(height)||width<1||height<1)throw Error('Invalid prepared print job.');
  const pdf=await pdfLib.PDFDocument.create();let total=0;
  for(const blob of blobs){
    if(stale())throw Error('Settings changed. Prepare again.');
    total=outputBudget(total,blob.size);const image=await pdf.embedPng(await blob.arrayBuffer());
    const page=pdf.addPage([width,height]);page.drawImage(image,{x:0,y:0,width,height});
  }
  if(stale())throw Error('Settings changed. Prepare again.');
  return boundedBytes(await pdf.save());
}
export const MAX_TRANSFER=100*1024*1024;
export function safeFilename(name, extension='.pdf'){
  let n=String(name||'Nepal Print').replace(/[\\/\u0000-\u001f\u007f]/g,' ').trim().slice(0,75)||'Nepal Print';
  if(!n.toLowerCase().endsWith(extension))n+=extension;return n;
}
export function nativeBridge(){
  return typeof globalThis.NepalPrintNative?.postMessage==='function';
}
let waiting=new Map(), seq=0;
if(nativeBridge())globalThis.NepalPrintNative.onmessage=e=>{
  let reply;try{reply=JSON.parse(e.data)}catch{return;}
  const pending=waiting.get(reply.request);if(!pending)return;waiting.delete(reply.request);clearTimeout(pending.timer);
  if(reply.ok)pending.resolve(reply.detail);else pending.reject(Error(reply.detail||'Android operation failed.'));
};
export function requestNative(message){
  if(!nativeBridge())return Promise.reject(Error('Native printing is not available in this browser.'));
  const request='r'+(++seq);return new Promise((resolve,reject)=>{
    const timer=setTimeout(()=>{waiting.delete(request);reject(Error('Android file transfer timed out. Try again.'));},30000);
    waiting.set(request,{resolve,reject,timer});
    try{globalThis.NepalPrintNative.postMessage(JSON.stringify({...message,request}));}
    catch(e){clearTimeout(timer);waiting.delete(request);reject(e);}
  });
}
export function base64Block(bytes){
  let s='';for(let i=0;i<bytes.length;i+=8192)s+=String.fromCharCode(...bytes.subarray(i,i+8192));return btoa(s);
}
export async function sendNative(bytes,{action,mime,name,paper,landscape,wMm,hMm,password,language}){
  if(!(bytes instanceof Uint8Array)||bytes.length<1||bytes.length>MAX_TRANSFER)throw Error('Choose a smaller output, up to 100 MB.');
  const id='t'+Date.now()+'-'+(++seq);
  await requestNative({type:'begin',id,action,mime,name,size:bytes.length,paper,landscape,wMm,hMm,...(action==='protect'?{password}:action==='ocr'?{language}:{} )});
  try{
    const block=192*1024;
    for(let i=0,part=0;i<bytes.length;i+=block,part++)await requestNative({type:'chunk',id,part,data:base64Block(bytes.subarray(i,i+block))});
    return await requestNative({type:'finish',id});
  }catch(e){try{await requestNative({type:'abort',id})}catch{}throw e;}
}
export function saveBrowser(bytes,name,mime){
  boundedBytes(bytes);const blob=new Blob([bytes],{type:mime}),url=URL.createObjectURL(blob),a=document.createElement('a');
  a.href=url;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),30000);
}

// Convert screen top-left coordinates into PDF bottom-left coordinates. The
// source /Rotate is clockwise but PDF drawing transformations are CCW.
export function vectorPlacement(cell,height,angle){
  const x=cell.x,y=height-cell.y-cell.h,w=cell.w,h=cell.h;
  switch(((angle%360)+360)%360){
    case 0:return{x,y,width:w,height:h,rotation:0};
    case 90:return{x,y:y+h,width:h,height:w,rotation:-90};
    case 180:return{x:x+w,y:y+h,width:w,height:h,rotation:180};
    case 270:return{x:x+w,y,width:h,height:w,rotation:90};
    default:throw Error('Unsupported page rotation.');
  }
}
export function preflight(job,requestedDpi,restricted=false){
  const density=Math.min((restricted?Math.min(requestedDpi,150):requestedDpi)/72,Math.sqrt(45_000_000/(job.w*job.h*job.sheets.length)),Math.sqrt(16_000_000/(job.w*job.h)),8192/job.w,8192/job.h);
  let clipped=0,blank=0,placed=0;
  for(const side of job.sheets)for(const c of side){
    if(!c.n){blank++;continue;}placed++;
    if(c.x<c.box.x-.01||c.y<c.box.y-.01||c.x+c.w>c.box.x+c.box.w+.01||c.y+c.h>c.box.y+c.box.h+.01)clipped++;
  }
  return {dpi:Math.floor(density*72+.0001),clipped,blank,placed,sides:job.sheets.length};
}
export async function vectorLayout(lib,bytes,job,sizes,stale=()=>false){
  const src=await lib.PDFDocument.load(bytes,{updateMetadata:false});
  if(src.isEncrypted)throw Error('Encrypted source.');
  requireSafeTransform(lib,src);
  const pdf=await lib.PDFDocument.create(), embedded=new Map();
  const distinct=[...new Set(job.sheets.flat().map(c=>c.n).filter(Boolean))];
  for(const n of distinct){
    if(stale())throw Error('Settings changed.');
    const p=src.getPage(n-1);
    // Page embedding does not reproduce annotation appearances, form widgets,
    // or unusual page units. Use the raster renderer for these cases.
    const annotations=p.node.get(lib.PDFName.of('Annots'));if(annotations){const a=src.context.lookup(annotations);if(!(a instanceof lib.PDFArray)||a.size()>0)throw Error('Annotations or forms require image output.');}
    const unit=p.node.get(lib.PDFName.of('UserUnit'));
    if(unit&&unit.asNumber?.()!==1)throw Error('Unusual PDF page units.');
    const crop=p.getCropBox(),media=p.getMediaBox(),angle=((p.getRotation().angle%360)+360)%360;
    if(![0,90,180,270].includes(angle)||crop.width<=0||crop.height<=0||crop.x<media.x-.01||crop.y<media.y-.01||crop.x+crop.width>media.x+media.width+.01||crop.y+crop.height>media.y+media.height+.01)throw Error('Complex page geometry.');
    const expected=sizes.get(n),width=angle===90||angle===270?crop.height:crop.width,height=angle===90||angle===270?crop.width:crop.height;
    if(!expected||Math.abs(width-expected.w)>.1||Math.abs(height-expected.h)>.1)throw Error('PDF render dimensions differ.');
    const form=await pdf.embedPage(p,{left:crop.x,bottom:crop.y,right:crop.x+crop.width,top:crop.y+crop.height});
    embedded.set(n,{form,angle});
  }
  for(const cells of job.sheets){
    if(stale())throw Error('Settings changed.');
    const page=pdf.addPage([job.w,job.h]);
    page.drawRectangle({x:0,y:0,width:job.w,height:job.h,color:lib.rgb(1,1,1)});
    for(const c of cells){
      if(!c.n)continue;
      const {form,angle}=embedded.get(c.n),b=c.box;
      page.pushOperators(lib.pushGraphicsState(),lib.rectangle(b.x,job.h-b.y-b.h,b.w,b.h),lib.clip(),lib.endPath());
      const place=vectorPlacement(c,job.h,angle);
      page.drawPage(form,{x:place.x,y:place.y,width:place.width,height:place.height,rotate:lib.degrees(place.rotation)});
      page.pushOperators(lib.popGraphicsState());
      if(c.border)page.drawRectangle({x:b.x,y:job.h-b.y-b.h,width:b.w,height:b.h,borderWidth:.6,borderColor:lib.rgb(.35,.38,.45)});
    }
  }
  if(stale())throw Error('Settings changed.');
  return boundedBytes(await pdf.save());
}
export async function calibrationPdf(lib){
  const pdf=await lib.PDFDocument.create(),font=await pdf.embedFont(lib.StandardFonts.Helvetica),bold=await pdf.embedFont(lib.StandardFonts.HelveticaBold),mm=72/25.4;
  const page=pdf.addPage([210*mm,297*mm]),ink=lib.rgb(.07,.16,.26),blue=lib.rgb(.08,.3,.8);
  const text=(s,x,y,size=11,f=font)=>page.drawText(s,{x:x*mm,y:y*mm,size,font:f,color:ink});
  const line=(x1,y1,x2,y2,c=ink)=>page.drawLine({start:{x:x1*mm,y:y1*mm},end:{x:x2*mm,y:y2*mm},thickness:.7,color:c});
  text('NEPAL PRINT  /  CALIBRATION LAB',16,273,11,bold);text('Print at actual size (100%)',16,259,24,bold);
  text('A4 portrait. Disable fit, shrink and borderless scaling.',16,248);
  text('Measure the 100 mm horizontal and vertical rulers.',16,241);
  line(25,211,125,211,blue);
  for(let i=0;i<=100;i+=5){line(25+i,211,25+i,211+(i%10===0?6:3),blue);if(i%10===0)text(String(i),23+i,220,8);}
  line(25,90,25,190,blue);
  for(let i=0;i<=100;i+=5){line(25,90+i,25+(i%10===0?6:3),90+i,blue);if(i%10===0)text(String(i),13,89+i,8);}
  page.drawRectangle({x:55*mm,y:125*mm,width:50*mm,height:50*mm,borderWidth:1,borderColor:blue});text('50 × 50 mm square'.replace('×','x'),57,119);
  text('Colour / line quality',120,183,11,bold);
  [lib.rgb(.08,.3,.8),lib.rgb(.12,.65,.4),lib.rgb(.95,.64,.15),lib.rgb(.15,.15,.15)].forEach((c,i)=>page.drawRectangle({x:120*mm,y:(165-i*15)*mm,width:48*mm,height:10*mm,color:c}));
  text('8 pt text: sample 1234567890',55,105,8);text('10 pt text: sample 1234567890',55,98,10);
  text('If a ruler measures 98 mm, the printed scale is 98%.',16,66);
  text('Check printer paper size, scaling and printable margins before retrying.',16,58);
  text('This is a calibration aid, not a hardware accuracy certification.',16,43);
  for(const [x,y] of [[8,8],[202,8],[8,289],[202,289]]){line(x-3,y,x+3,y,blue);line(x,y-3,x,y+3,blue);}
  return boundedBytes(await pdf.save());
}
