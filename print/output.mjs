// Original PDFs: retain source bytes if every page is selected in natural order.
// Selected copies retain vector page content, not the original digital signature.
export async function originalPdf(pdfLib, bytes, selected){
  const doc=await pdfLib.PDFDocument.load(bytes,{updateMetadata:false});
  if(doc.isEncrypted)throw Error('This PDF is encrypted; use the authorised custom-layout mode.');
  const count=doc.getPageCount();
  if(!selected.length||selected.some(n=>!Number.isInteger(n)||n<1||n>count))throw Error('Invalid selected page range.');
  if(selected.length===count&&selected.every((n,i)=>n===i+1))return bytes;
  const output=await pdfLib.PDFDocument.create();
  const pages=await output.copyPages(doc,selected.map(n=>n-1));for(const p of pages)output.addPage(p);
  return output.save();
}
export async function sheetPdf(pdfLib, blobs, width, height, stale=()=>false){
  if(!blobs.length||blobs.length>32||!Number.isFinite(width)||!Number.isFinite(height)||width<1||height<1)throw Error('Invalid prepared print job.');
  const pdf=await pdfLib.PDFDocument.create();
  for(const blob of blobs){
    if(stale())throw Error('Settings changed. Prepare again.');
    const image=await pdf.embedPng(await blob.arrayBuffer());
    const page=pdf.addPage([width,height]);page.drawImage(image,{x:0,y:0,width,height});
  }
  if(stale())throw Error('Settings changed. Prepare again.');
  return pdf.save();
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
export async function sendNative(bytes,{action,mime,name,paper,landscape}){
  if(!(bytes instanceof Uint8Array)||bytes.length<1||bytes.length>MAX_TRANSFER)throw Error('Choose a smaller output, up to 100 MB.');
  const id='t'+Date.now()+'-'+(++seq);
  await requestNative({type:'begin',id,action,mime,name,size:bytes.length,paper,landscape});
  try{
    const block=192*1024;
    for(let i=0,part=0;i<bytes.length;i+=block,part++)await requestNative({type:'chunk',id,part,data:base64Block(bytes.subarray(i,i+block))});
    return await requestNative({type:'finish',id});
  }catch(e){try{await requestNative({type:'abort',id})}catch{}throw e;}
}
export function saveBrowser(bytes,name,mime){
  const blob=new Blob([bytes],{type:mime}),url=URL.createObjectURL(blob),a=document.createElement('a');
  a.href=url;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),30000);
}
