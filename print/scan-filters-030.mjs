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
export async function drawFiltered(file,settings,canvas,edge=4096){
 const image=await createImageBitmap(file);
 try{
  const [w,h]=scanDimensions(image.width,image.height,edge),turn=((settings.turns%4)+4)%4;
  canvas.width=turn%2?h:w;canvas.height=turn%2?w:h;
  const ctx=canvas.getContext('2d',{alpha:false,willReadFrequently:true});ctx.fillStyle='#fff';ctx.fillRect(0,0,canvas.width,canvas.height);
  ctx.save();ctx.translate(canvas.width/2,canvas.height/2);ctx.rotate(turn*Math.PI/2);ctx.drawImage(image,-w/2,-h/2,w,h);ctx.restore();
  if(settings.mode!==0){const pixels=ctx.getImageData(0,0,canvas.width,canvas.height);filterPixels(pixels.data,canvas.width,canvas.height,settings.mode,settings.bias);ctx.putImageData(pixels,0,0);}
  return canvas;
 }finally{image.close();}
}
const $=id=>document.getElementById(id);
export function makeScanReview({onReady,report,lib}){
 const dialog=$('scanReview'),preview=$('scanCanvas'),choices=$('scanFilterButtons');
 let pages=[],index=0,revision=0,busy=false;
 const selected=()=>pages[index];
 for(const f of FILTERS){const b=document.createElement('button');b.type='button';b.textContent=f.name;b.dataset.mode=String(f.id);b.onclick=()=>{if(!busy){selected().mode=f.id;selected().bias=0;render();}};choices.append(b);}
 function refresh(){
  const p=selected();if(!p)return;
  $('scanCaption').textContent=`Photo ${index+1} of ${pages.length} · ${p.file.name}`;
  $('scanPrev').disabled=busy||index===0;$('scanNext').disabled=busy||index===pages.length-1;$('scanRemove').disabled=busy||pages.length===1;
  $('scanBias').value=p.bias;$('scanBias').disabled=busy||p.mode===0||p.mode===2;$('scanBiasValue').textContent=p.bias;
  choices.querySelectorAll('button').forEach(b=>{b.classList.toggle('selected',Number(b.dataset.mode)===p.mode);b.setAttribute('aria-pressed',String(Number(b.dataset.mode)===p.mode));b.disabled=busy;});
  $('scanUse').disabled=busy;$('scanApplyAll').disabled=busy;$('scanRotate').disabled=busy;$('scanCancel').disabled=busy;
 }
 async function render(){
  if(!dialog.open||!pages.length)return;const token=++revision,p=selected();refresh();$('scanStatus').textContent='Preparing preview…';$('scanUse').disabled=true;
  const temp=document.createElement('canvas');
  try{await drawFiltered(p.file,{...p},temp,1000);if(token!==revision||!dialog.open)return;preview.width=temp.width;preview.height=temp.height;preview.getContext('2d').drawImage(temp,0,0);$('scanStatus').textContent='Preview only · full-size filter applied when you use the scan.';refresh();}
  catch{if(token===revision){$('scanStatus').textContent='This photo could not be read. Remove it or cancel.';$('scanUse').disabled=true;}}
  finally{temp.width=temp.height=1;}
 }
 $('scanPrev').onclick=()=>{if(!busy&&index>0){index--;render();}};
 $('scanNext').onclick=()=>{if(!busy&&index+1<pages.length){index++;render();}};
 $('scanRotate').onclick=()=>{if(!busy){selected().turns=(selected().turns+1)%4;render();}};
 $('scanRemove').onclick=()=>{if(!busy&&pages.length>1){pages.splice(index,1);index=Math.min(index,pages.length-1);render();}};
 $('scanApplyAll').onclick=()=>{if(!busy){const {mode,bias}=selected();for(const p of pages){p.mode=mode;p.bias=bias;}render();}};
 $('scanBias').oninput=()=>{if(!busy){selected().bias=Number($('scanBias').value);render();}};
 $('scanCancel').onclick=()=>{if(!busy)dialog.close();};
 dialog.addEventListener('cancel',event=>{if(busy)event.preventDefault();});
 dialog.addEventListener('close',()=>{revision++;pages=[];preview.width=preview.height=1;});
 $('scanUse').onclick=async()=>{
  if(busy||!pages.length)return;busy=true;refresh();const list=pages.slice(),canvas=document.createElement('canvas');
  try{
   const pdf=await lib().PDFDocument.create(),letter=$('scanPaper').value==='Letter';
   for(let i=0;i<list.length;i++){
    $('scanStatus').textContent=`Applying filter ${i+1} of ${list.length}…`;await new Promise(r=>requestAnimationFrame(()=>r()));
    await drawFiltered(list[i].file,list[i],canvas,4096);
    const blob=await new Promise(resolve=>canvas.toBlob(resolve,'image/jpeg',.96));if(!blob)throw Error('Could not encode scan.');
    const image=await pdf.embedJpg(await blob.arrayBuffer());let size=letter?[612,792]:[595.2756,841.8898];if(canvas.width>canvas.height)size.reverse();
    const page=pdf.addPage(size),scale=Math.min((size[0]-28)/image.width,(size[1]-28)/image.height),w=image.width*scale,h=image.height*scale;page.drawImage(image,{x:(size[0]-w)/2,y:(size[1]-h)/2,width:w,height:h});
    canvas.width=canvas.height=1;
   }
   const bytes=await pdf.save();if(bytes.length>60*1024*1024)throw Error('Scan is larger than 60 MB. Use fewer pages.');
   dialog.close();await onReady(new File([bytes],'Nepal Print filtered scan.pdf',{type:'application/pdf'}));
  }catch(e){$('scanStatus').textContent=e.message||'Could not prepare the scan. Try fewer pages.';}
  finally{busy=false;canvas.width=canvas.height=1;if(dialog.open)refresh();}
 };
 return files=>{
  if(busy)return;const list=Array.from(files||[]);
  if(!list.length)return;
  if(list.length>40||list.some(f=>f.size<1||f.size>28*1024*1024)||list.reduce((a,f)=>a+f.size,0)>160*1024*1024){report('Choose up to 40 supported photos, no more than 28 MB each / 160 MB total.');return;}
  pages=list.map(file=>({file,mode:4,bias:0,turns:0}));index=0;dialog.showModal();render();
 };
}
