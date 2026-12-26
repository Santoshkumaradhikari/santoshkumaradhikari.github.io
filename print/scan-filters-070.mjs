import {MiB,MAX_PHOTOS,MAX_OUTPUT,QUALITY,admitPhotos,decodePhoto} from './import-limits-070.mjs';
export const FILTERS=Object.freeze([{id:4,name:'Auto clean'},{id:6,name:'White paper'},{id:7,name:'B&W+'},{id:0,name:'Original'},{id:1,name:'Colour'},{id:2,name:'Grey'},{id:3,name:'B&W'},{id:5,name:'Sharpen'}]);
const clamp=(v,a=0,b=255)=>Math.max(a,Math.min(b,v));
const light=(r,g,b)=>Math.round((r*77+g*150+b*29)/256);
export function scanDimensions(w,h,edge=4096){
 if(!Number.isFinite(w*h)||w<1||h<1)throw Error('Invalid image size.');
 const s=Math.min(1,edge/Math.max(w,h),Math.sqrt(12_000_000/(w*h)));
 return [Math.max(1,Math.floor(w*s)),Math.max(1,Math.floor(h*s))];
}
// Small background grid uses a sampled high percentile, then bilinear correction.
// The browser implementation is a conservative local approximation of native
// document cleaning; it is not the native CameraX/PageLight engine.
function illumination(data,w,h){
 const cols=Math.min(24,Math.max(2,Math.ceil(w/96))),rows=Math.min(24,Math.max(2,Math.ceil(h/96))),grid=new Float32Array(cols*rows);
 for(let gy=0;gy<rows;gy++)for(let gx=0;gx<cols;gx++){
  const x0=Math.floor(gx*w/cols),x1=Math.floor((gx+1)*w/cols),y0=Math.floor(gy*h/rows),y1=Math.floor((gy+1)*h/rows);
  const hist=new Uint32Array(256);let n=0;
  const step=Math.max(1,Math.floor(Math.sqrt(Math.max(1,(x1-x0)*(y1-y0))/150)));
  for(let y=y0;y<y1;y+=step)for(let x=x0;x<x1;x+=step){let i=(y*w+x)*4;hist[light(data[i],data[i+1],data[i+2])]++;n++;}
  let seen=0,q=255;for(let v=0;v<256;v++){seen+=hist[v];if(seen>=n*.86){q=v;break;}}
  grid[gy*cols+gx]=clamp(q,100,255);
 }
 return (x,y)=>{
  const fx=clamp((x+.5)*cols/w-.5,0,cols-1),fy=clamp((y+.5)*rows/h-.5,0,rows-1),ix=Math.floor(fx),iy=Math.floor(fy),jx=Math.min(cols-1,ix+1),jy=Math.min(rows-1,iy+1),u=fx-ix,v=fy-iy;
  return (1-v)*((1-u)*grid[iy*cols+ix]+u*grid[iy*cols+jx])+v*((1-u)*grid[jy*cols+ix]+u*grid[jy*cols+jx]);
 };
}
export function filterPixels(data,w,h,mode,bias=0){
 if(!(data instanceof Uint8ClampedArray)||data.length!==w*h*4||!FILTERS.some(f=>f.id===mode))throw Error('Invalid scan image/filter.');
 bias=clamp(Number(bias)||0,-40,40);
 if(mode===0)return data;
 if(mode===5){
  if(w<3||h<3)return data;
  const prev=new Uint8ClampedArray(w*4),cur=new Uint8ClampedArray(w*4),next=new Uint8ClampedArray(w*4),out=new Uint8ClampedArray(w*4);
  prev.set(data.subarray(0,w*4));cur.set(data.subarray(w*4,w*8));
  const strength=clamp(.26+bias*.005,.06,.46);
  for(let y=1;y<h-1;y++){next.set(data.subarray((y+1)*w*4,(y+2)*w*4));out.set(cur);for(let x=1;x<w-1;x++)for(let c=0;c<3;c++){const p=x*4+c;out[p]=clamp(cur[p]+strength*(4*cur[p]-cur[p-4]-cur[p+4]-prev[p]-next[p]));}data.set(out,y*w*4);prev.set(cur);cur.set(next);}
  return data;
 }
 const bg=[3,4,6,7].includes(mode)?illumination(data,w,h):null;
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const i=(y*w+x)*4,r=data[i],g=data[i+1],b=data[i+2],l=light(r,g,b),sat=Math.max(r,g,b)-Math.min(r,g,b);
  if(mode===2)data[i]=data[i+1]=data[i+2]=l;
  else if(mode===1){for(let c=0;c<3;c++)data[i+c]=clamp((data[i+c]-128)*1.10+128+bias);}
  else{
   const paper=bg(x,y),offset=clamp(238-paper,0,100),corrected=clamp(l+offset);
   if(mode===3||mode===7){
    const threshold=mode===7?clamp(paper-35+bias,75,240):clamp(paper-24+bias,70,245);
    data[i]=data[i+1]=data[i+2]=l>=threshold?255:0;
   }else{
    // Protect coloured stamps and dark strokes. This is a document filter,
    // not a claim that all shadows or photographic lighting can be removed.
    const strength=sat>36?.18:mode===6?1:.82;
    const inkProtect=l<paper*.52?.20:1;
    let shift=offset*strength*inkProtect+bias*.65;
    if(mode===6&&sat<24&&corrected>218)shift+=Math.min(17,255-corrected);
    for(let c=0;c<3;c++)data[i+c]=clamp(data[i+c]+shift);
   }
  }
 }
 return data;
}
export function cropBounds(w,h,trim={}){
 if(!Number.isSafeInteger(w)||!Number.isSafeInteger(h)||w<1||h<1)throw Error('Invalid image size.');
 const amount=k=>Math.max(0,Math.min(40,Number(trim?.[k])||0))/100;
 const x=Math.min(w-1,Math.floor(w*amount('left'))),y=Math.min(h-1,Math.floor(h*amount('top')));
 return [x,y,Math.max(1,w-x-Math.floor(w*amount('right'))),Math.max(1,h-y-Math.floor(h*amount('bottom')))];
}
// Advisory only: sampled luminance, contrast and local detail, not a calibrated blur detector.
export function assessPixels(data,w,h){
 if(!(data instanceof Uint8ClampedArray)||w<3||h<3||data.length!==w*h*4)return {detail:0,dark:0,bright:0,contrast:0,warnings:['Too few pixels to assess detail.']};
 let sum=0,sq=0,dark=0,bright=0,detail=0,n=0;
 const px=(x,y)=>{const i=(y*w+x)*4;return light(data[i],data[i+1],data[i+2]);};
 const step=Math.max(1,Math.floor(Math.min(w,h)/200));
 for(let y=1;y<h-1;y+=step)for(let x=1;x<w-1;x+=step){
  const a=px(x,y);sum+=a;sq+=a*a;dark+=a<35;bright+=a>248;
  detail+=Math.abs(4*a-px(x-1,y)-px(x+1,y)-px(x,y-1)-px(x,y+1));n++;
 }
 const contrast=Math.sqrt(Math.max(0,sq/n-(sum/n)**2)),d=detail/n,warnings=[];
 if(d<2.3&&contrast<30)warnings.push('Low visible detail: check focus or blank page.');
 if(dark/n>.45)warnings.push('Large dark area: check lighting or shadows.');
 if(bright/n>.94)warnings.push('Mostly near-white: check for glare or missing text.');
 return {detail:d,dark:dark/n,bright:bright/n,contrast,warnings};
}
export async function drawFiltered(file,settings,canvas,edge=4096){
 const image=await decodePhoto(file,edge);
 try{
  const [sx,sy,sw,sh]=cropBounds(image.width,image.height,settings.trim),[w,h]=scanDimensions(sw,sh,edge),turn=((settings.turns%4)+4)%4;
  canvas.width=turn%2?h:w;canvas.height=turn%2?w:h;
  const ctx=canvas.getContext('2d',{alpha:false,willReadFrequently:true});ctx.fillStyle='#fff';ctx.fillRect(0,0,canvas.width,canvas.height);
  ctx.save();ctx.translate(canvas.width/2,canvas.height/2);ctx.rotate(turn*Math.PI/2);ctx.drawImage(image,sx,sy,sw,sh,-w/2,-h/2,w,h);ctx.restore();
  if(settings.mode!==0){const pixels=ctx.getImageData(0,0,canvas.width,canvas.height);filterPixels(pixels.data,canvas.width,canvas.height,settings.mode,settings.bias);ctx.putImageData(pixels,0,0);}
  return canvas;
 }finally{image.close();}
}
const $=id=>document.getElementById(id);
export function makeScanReview({onReady,report,lib}){
 const dialog=$('scanReview'),preview=$('scanCanvas'),choices=$('scanFilterButtons');
 let pages=[],index=0,revision=0,busy=false,compare=false,previewRunning=false,previewPending=false,previewValid=false,rejections=[],admission=0;
 const trimKeys=['left','top','right','bottom'];const trimId=k=>'trim'+k[0].toUpperCase()+k.slice(1);
 const selected=()=>pages[index];
 for(const f of FILTERS){const b=document.createElement('button');b.type='button';b.textContent=f.name;b.dataset.mode=String(f.id);b.onclick=()=>{if(!busy){selected().mode=f.id;selected().bias=0;compare=false;render();}};choices.append(b);}
 function refresh(){
  const p=selected();if(!p)return;
  $('scanCaption').textContent=`Photo ${index+1} of ${pages.length} · ${p.file.name} · ${(p.file.size/MiB).toFixed(1)} MiB source`;
  $('scanSelection').textContent=`${pages.length}/${MAX_PHOTOS} photos · ${(pages.reduce((n,p)=>n+p.file.size,0)/MiB).toFixed(1)} MiB selected`;
  $('scanRejected').hidden=!rejections.length;
  $('scanRejected').textContent=rejections.length?`${rejections.length} not added. Review this list or cancel to choose a different batch. ${rejections.slice(0,20).map(r=>r.name+': '+r.reason).join(' • ')}${rejections.length>20?' • '+(rejections.length-20)+' more excluded':''}`:'';
  $('scanAdd').disabled=busy||pages.length>=MAX_PHOTOS;$('scanQualityMode').disabled=busy;

  $('scanPrev').disabled=busy||index===0;$('scanNext').disabled=busy||index===pages.length-1;$('scanRemove').disabled=busy||pages.length===1;
  $('scanBias').value=p.bias;$('scanBias').disabled=busy||p.mode===0||p.mode===2;$('scanBiasValue').textContent=p.bias;
  $('scanCompare').textContent=compare?'Show filtered':'Show original';$('scanCompare').setAttribute('aria-pressed',String(compare));$('scanCompare').disabled=busy;
  $('scanTrimToggle').disabled=busy;$('scanResetTrim').disabled=busy;
  for(const k of trimKeys){const id=trimId(k);$(id).value=p.trim[k];$(id+'Value').textContent=p.trim[k]+'%';$(id).disabled=busy;}
  choices.querySelectorAll('button').forEach(b=>{b.classList.toggle('selected',Number(b.dataset.mode)===p.mode);b.setAttribute('aria-pressed',String(Number(b.dataset.mode)===p.mode));b.disabled=busy;});
  $('scanUse').disabled=busy||!previewValid;$('scanApplyAll').disabled=busy;$('scanRotate').disabled=busy;$('scanCancel').disabled=busy;
 }
 function render(){
  if(!dialog.open||!pages.length)return;
  revision++;previewValid=false;previewPending=true;refresh();$('scanStatus').textContent='Preparing preview…';
  if(!previewRunning)void drainPreview();
 }
 async function drainPreview(){
  if(previewRunning||!previewPending||!dialog.open||!pages.length)return;
  previewRunning=true;previewPending=false;const token=revision,p={...selected(),trim:{...selected().trim}},before=compare;

  const temp=document.createElement('canvas');
  try{await drawFiltered(p.file,{...p,mode:0},temp,1000);
   if(token!==revision||!dialog.open)return;
   const pixels=temp.getContext('2d').getImageData(0,0,temp.width,temp.height),quality=assessPixels(pixels.data,temp.width,temp.height);
   $('scanQuality').textContent=quality.warnings.length?quality.warnings.join(' '):'No obvious exposure or low-detail warning in this preview. Check text manually.';
   if(!before&&p.mode!==0){filterPixels(pixels.data,temp.width,temp.height,p.mode,p.bias);temp.getContext('2d').putImageData(pixels,0,0);}
   preview.width=temp.width;preview.height=temp.height;preview.getContext('2d').drawImage(temp,0,0);$('scanStatus').textContent=before?'Original crop · output will still use selected filter.':'Filtered preview · full-size filter applied when you use the scan.';previewValid=true;refresh();}
  catch{if(token===revision){$('scanStatus').textContent='Could not read '+p.file.name+'. Format or decoder may be unsupported. HEIC/HEIF photos can be opened using the native Android app where supported. Remove this page or cancel.';$('scanUse').disabled=true;}}
  finally{temp.width=temp.height=1;previewRunning=false;if(previewPending&&dialog.open)void drainPreview();}
 }
 $('scanAdd').onclick=()=>{if(!busy)$('scanMoreInput').click();};
 $('scanMoreInput').onchange=e=>{if(!busy){addFiles(e.target.files,true);e.target.value='';}};
 $('scanCompare').onclick=()=>{if(!busy){compare=!compare;render();}};
 $('scanTrimToggle').onclick=()=>{$('scanTrimPanel').hidden=!$('scanTrimPanel').hidden;};
 for(const k of trimKeys)$(trimId(k)).oninput=()=>{if(!busy){selected().trim[k]=Number($(trimId(k)).value);render();}};
 $('scanResetTrim').onclick=()=>{if(!busy){selected().trim={left:0,top:0,right:0,bottom:0};render();}};
 $('scanPrev').onclick=()=>{if(!busy&&index>0){index--;compare=false;render();}};
 $('scanNext').onclick=()=>{if(!busy&&index+1<pages.length){index++;compare=false;render();}};
 $('scanRotate').onclick=()=>{if(!busy){selected().turns=(selected().turns+1)%4;render();}};
 $('scanRemove').onclick=()=>{if(!busy&&pages.length>1){pages.splice(index,1);index=Math.min(index,pages.length-1);render();}};
 $('scanApplyAll').onclick=()=>{if(!busy){const {mode,bias}=selected();for(const p of pages){p.mode=mode;p.bias=bias;}render();}};
 $('scanBias').oninput=()=>{if(!busy){selected().bias=Number($('scanBias').value);render();}};
 $('scanCancel').onclick=()=>{if(!busy)dialog.close();};
 dialog.addEventListener('cancel',event=>{if(busy)event.preventDefault();});
 dialog.addEventListener('close',()=>{revision++;previewPending=false;previewValid=false;pages=[];rejections=[];preview.width=preview.height=1;});
 $('scanUse').onclick=async()=>{
  if(busy||!pages.length||!previewValid)return;busy=true;refresh();const list=pages.slice(),token=revision,canvas=document.createElement('canvas');
  try{
   const pdf=await lib().PDFDocument.create(),letter=$('scanPaper').value==='Letter',quality=QUALITY[$('scanQualityMode').value]||QUALITY.high;let compressedBytes=0;
   for(let i=0;i<list.length;i++){
    if(token!==revision)throw Error('Scan cancelled.');$('scanStatus').textContent=`Applying filter ${i+1} of ${list.length}…`;await new Promise(r=>requestAnimationFrame(()=>r()));
    try{await drawFiltered(list[i].file,list[i],canvas,quality.edge);}catch(e){throw Error("Page "+(i+1)+" ("+list[i].file.name+"): "+(e?.message||"image cannot be decoded")+". Remove this page or try a supported image.");}
    const blob=await new Promise(resolve=>canvas.toBlob(resolve,'image/jpeg',quality.jpeg));if(!blob)throw Error('Could not encode '+list[i].file.name+'.');
    compressedBytes+=blob.size;if(compressedBytes>MAX_OUTPUT-2*MiB)throw Error('The PDF would exceed 100 MiB. Choose Standard or Compact output, or remove some pages. Your selections remain available.');
    const image=await pdf.embedJpg(await blob.arrayBuffer());let size=letter?[612,792]:[595.2756,841.8898];if(canvas.width>canvas.height)size.reverse();
    const page=pdf.addPage(size),scale=Math.min((size[0]-28)/image.width,(size[1]-28)/image.height),w=image.width*scale,h=image.height*scale;page.drawImage(image,{x:(size[0]-w)/2,y:(size[1]-h)/2,width:w,height:h});
    canvas.width=canvas.height=1;
   }
   if(token!==revision)throw Error('Scan cancelled.');const bytes=await pdf.save();if(token!==revision)throw Error('Scan cancelled.');if(bytes.length>MAX_OUTPUT)throw Error('Scan exceeds 100 MiB. Select Standard or Compact, or remove some pages.');
   const ok=await onReady(new File([bytes],'Nepal Print filtered scan.pdf',{type:'application/pdf'}));if(!ok)throw Error('Scan could not be opened. Your reviewed photos and settings have been retained; retry or choose compact output.');dialog.close();
  }catch(e){$('scanStatus').textContent=e.message||'Could not prepare the scan. Try fewer pages.';}
  finally{busy=false;canvas.width=canvas.height=1;if(dialog.open)refresh();}
 };
 async function addFiles(files,append=false){
  if(busy)return;
  const list=Array.from(files||[]);
  if(!list.length)return;
  if(!append&&pages.length){report('Finish or cancel the existing scan review before replacing it.');return;}
  const token=++admission;busy=true;if(dialog.open)refresh();
  try{
   const result=await admitPhotos(list,append?pages.map(p=>p.file):[],{cancelled:()=>token!==admission,progress:(i,n)=>{const msg='Validating photo '+i+' of '+n+' locally…';if(dialog.open)$('scanStatus').textContent=msg;else report(msg);}});
   if(token!==admission)return;
   if(!result.accepted.length&&!append){const reason=result.rejected[0];report(reason?reason.name+': '+reason.reason+'. Choose supported non-empty photos or use the native Android app.':'No photos selected.');return;}
   const next=result.accepted.map(file=>({file,mode:4,bias:0,turns:0,trim:{left:0,top:0,right:0,bottom:0}}));
   if(append){pages.push(...next);rejections.push(...result.rejected);return;}
   pages=next;rejections=result.rejected;index=0;compare=false;$('scanTrimPanel').hidden=true;$('scanQualityMode').value='high';dialog.showModal();
  }catch(e){if(token===admission)report(e.message||'Cannot validate photos.');}
  finally{if(token===admission){busy=false;if(dialog.open)render();}}
 }
 const open=files=>addFiles(files,false);
 open.hasDraft=()=>pages.length>0||busy;
 open.clear=()=>{admission++;revision++;busy=false;pages=[];rejections=[];previewValid=false;previewPending=false;preview.width=preview.height=1;if(dialog.open)dialog.close();};
 return open;
}
