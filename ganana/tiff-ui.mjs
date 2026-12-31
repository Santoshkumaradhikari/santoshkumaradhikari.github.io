import {LIMITS,encodeTiff,decodeTiff} from './tiff-core.mjs';
const $=id=>document.getElementById(id);let oldURL=null;
function reset(){if(oldURL)URL.revokeObjectURL(oldURL);oldURL=null;$('tiff-output').replaceChildren();$('tiff-status').textContent='';$('tiff-table').replaceChildren()}
function file(){const f=$('tiff-file').files[0];if(!f||!f.size||f.size>LIMITS.bytes)throw Error('Choose one non-empty file, up to 64 MiB.');return f}
function dpi(){const n=Number($('tiff-dpi').value);if(!Number.isSafeInteger(n)||n<72||n>300)throw Error('Enter a whole-number DPI from 72 to 300.');return n}
function indices(text,count){if(!text.trim()){if(count>LIMITS.pages)throw Error('Select at most 12 pages.');return Array.from({length:count},(_,i)=>i+1)}const out=new Set();for(const s of text.trim().split(',')){const m=/^\s*(\d+)\s*(?:-\s*(\d+)\s*)?$/.exec(s);if(!m)throw Error('Use page numbers like 1,3-5.');let a=Number(m[1]),b=Number(m[2]||m[1]);if(!Number.isSafeInteger(a)||!Number.isSafeInteger(b)||a<1||a>b||b>count||b-a>=LIMITS.pages)throw Error('Invalid page range.');for(let p=a;p<=b;p++){out.add(p);if(out.size>LIMITS.pages)throw Error('Select at most 12 pages.')}}return [...out].sort((a,b)=>a-b)}
function offer(data,name,mime,details){const blob=new Blob([data],{type:mime});oldURL=URL.createObjectURL(blob);const a=document.createElement('a');a.href=oldURL;a.download=name;a.className='button primary';a.textContent='Download '+name+' ('+blob.size.toLocaleString()+' bytes)';$('tiff-output').append(a);$('tiff-status').textContent=details}
function table(rows){const table=document.createElement('table'),head=table.createTHead().insertRow();for(const t of ['Page','Pixels','Resolution used (PPI)','PDF size (mm)']){const th=document.createElement('th');th.scope='col';th.textContent=t;head.append(th)}const body=table.createTBody();for(const r of rows){let tr=body.insertRow();for(const x of r){tr.insertCell().textContent=x}}$('tiff-table').append(table)}
function pixelCeil(v){const r=Math.round(v);return Math.abs(v-r)<=Number.EPSILON*Math.max(1,Math.abs(v))*8?r:Math.ceil(v)}
function canvas(w,h){const c=document.createElement('canvas');c.width=w;c.height=h;const ctx=c.getContext('2d',{alpha:false,willReadFrequently:true});if(!ctx)throw Error('Canvas is unavailable.');return [c,ctx]}
async function png(c){return new Uint8Array(await (await new Promise((resolve,reject)=>c.toBlob(b=>b?resolve(b):reject(Error('PNG encoding unavailable.')),'image/png'))).arrayBuffer())}
async function fromPdf(f,resolution){
 const lib=await import('/print/pdf.mjs');lib.GlobalWorkerOptions.workerSrc='/print/pdf.worker.mjs';
 const input=new Uint8Array(await f.arrayBuffer());await PDFLib.PDFDocument.load(input,{ignoreEncryption:false,updateMetadata:false});
 let task=lib.getDocument({data:input,isEvalSupported:false,enableXfa:false}),doc,pages=[],rows=[],total=0;
 try{doc=await task.promise;if(await doc.getPermissions()!==null)throw Error('Protected or permission-restricted PDFs are not supported.');
  for(const no of indices($('tiff-range').value,doc.numPages)){let p=await doc.getPage(no),c=null;try{
    const viewport=p.getViewport({scale:resolution/72}),w=pixelCeil(viewport.width),h=pixelCeil(viewport.height);
    if(w<1||h<1||w>LIMITS.side||h>LIMITS.side||w*h>LIMITS.pagePixels||(total+=w*h)>LIMITS.totalPixels)throw Error('Pixel limit exceeded; select fewer pages or lower DPI.');
    let ctx;[c,ctx]=canvas(w,h);ctx.fillStyle='white';ctx.fillRect(0,0,w,h);
    await p.render({canvasContext:ctx,canvas:c,viewport,background:'rgb(255,255,255)'}).promise;
    const rgba=ctx.getImageData(0,0,w,h).data,rgb=new Uint8Array(w*h*3);for(let i=0,j=0;i<rgba.length;i+=4){rgb[j++]=rgba[i];rgb[j++]=rgba[i+1];rgb[j++]=rgba[i+2]}
    pages.push({width:w,height:h,rgb,dpi:resolution});rows.push([no,w+' × '+h,resolution,(w/resolution*25.4).toFixed(2)+' × '+(h/resolution*25.4).toFixed(2)]);
   }finally{if(c)c.width=c.height=1;p.cleanup()}}
  const out=encodeTiff(pages);table(rows);offer(out,'ganana-pages.tiff','image/tiff',pages.length+' raster page(s), uncompressed TIFF RGB8. Original PDF unchanged; text, links, forms and vector structure are not retained.');
 }finally{await task.destroy()}
}
async function toPdf(f,resolution){
 let pages=decodeTiff(new Uint8Array(await f.arrayBuffer())),out=await PDFLib.PDFDocument.create(),rows=[];
 const selected=indices($('tiff-range').value,pages.length);
 for(const no of selected){const p=pages[no-1],use=$('tiff-size').value==='embedded',dx=use?p.dpiX:resolution,dy=use?p.dpiY:resolution;
  if(!dx||!dy||![dx,dy].every(x=>Number.isFinite(x)&&x>=36&&x<=1200))throw Error('Page '+no+' lacks a usable embedded resolution (36–1200 PPI). Choose entered resolution instead.');
  const pw=p.width/dx*72,ph=p.height/dy*72;if(pw>14400||ph>14400||pw<1||ph<1)throw Error('PDF page dimensions outside supported range.');
  const [c,ctx]=canvas(p.width,p.height);try{const im=ctx.createImageData(p.width,p.height);for(let i=0,j=0;i<im.data.length;i+=4){im.data[i]=p.rgb[j++];im.data[i+1]=p.rgb[j++];im.data[i+2]=p.rgb[j++];im.data[i+3]=255}ctx.putImageData(im,0,0);const image=await out.embedPng(await png(c)),page=out.addPage([pw,ph]);page.drawImage(image,{x:0,y:0,width:pw,height:ph});rows.push([no,p.width+' × '+p.height,dx.toFixed(2)+' × '+dy.toFixed(2),(pw*25.4/72).toFixed(2)+' × '+(ph*25.4/72).toFixed(2)])}finally{c.width=c.height=1}}
 const data=await out.save();if(data.length>LIMITS.bytes)throw Error('Output PDF exceeds 64 MiB.');table(rows);offer(data,'ganana-tiff-pages.pdf','application/pdf',selected.length+' page(s); lossless PNG embedding of decoded RGB pixels. Physical size follows selected resolution, not a measurement of the original. TIFF metadata and colour profiles are not retained.');
}
$('tiff-mode').onchange=()=>{reset();const isPdf=$('tiff-mode').value==='pdf-tiff';$('tiff-file').accept=isPdf?'.pdf,application/pdf':'.tif,.tiff,image/tiff';$('tiff-file').value='';$('tiff-size').disabled=isPdf;$('tiff-size').value='entered'};
for(const id of ['tiff-file','tiff-dpi','tiff-range','tiff-size'])$(id).addEventListener('input',reset);
$('tiff-go').onclick=async()=>{reset();const controls=[...$('tiff-work').querySelectorAll('button,input,select')],saved=controls.map(c=>c.disabled);controls.forEach(c=>c.disabled=true);$('tiff-status').textContent='Converting on this device…';try{const f=file(),res=dpi();if(!window.PDFLib)throw Error('PDF library failed to load. Reload and try again.');if($('tiff-mode').value==='pdf-tiff')await fromPdf(f,res);else await toPdf(f,res)}catch(e){reset();$('tiff-status').textContent=e.message||'Conversion failed.'}finally{controls.forEach((c,i)=>c.disabled=saved[i])}};
