export const MiB=1024*1024;
export const MAX_PHOTOS=100,MAX_PHOTO=100*MiB,MAX_BATCH=512*MiB,MAX_OUTPUT=100*MiB;
export const QUALITY=Object.freeze({high:{edge:4096,jpeg:.96},standard:{edge:3200,jpeg:.91},compact:{edge:2400,jpeg:.83}});
/** Never silently omit items: rejected entries are returned with identifiable reason. */
export function selectPhotos(files,existing=[]){
 const accepted=[],rejected=[];
 let count=existing.length,total=existing.reduce((n,f)=>n+f.size,0);
 for(const f of Array.from(files||[])){
  let reason='';
  if(!Number.isSafeInteger(f.size)||f.size<1)reason='Empty or unreadable file';
  else if(f.size>MAX_PHOTO)reason='Larger than 100 MiB';
  else if(count>=MAX_PHOTOS)reason='100-photo session is full';
  else if(total+f.size>MAX_BATCH)reason='512 MiB session capacity reached';
  if(reason)rejected.push({name:String(f.name||'Unnamed photo').slice(0,100),reason});
  else{accepted.push(f);count++;total+=f.size;}
 }
 return {accepted,rejected,total,count};
}
const ascii=(d,start,n)=>{let s='';for(let i=0;i<n;i++)s+=String.fromCharCode(d.getUint8(start+i));return s;};
const valid=(w,h)=>Number.isInteger(w)&&Number.isInteger(h)&&w>0&&h>0&&w<=60000&&h<=60000;
function exifOrientation(d,base,end){
 try{
  if(base+8>end)return 1;
  const order=d.getUint16(base),le=order===0x4949;if(!le&&order!==0x4d4d)return 1;
  if(d.getUint16(base+2,le)!==42)return 1;
  const p=base+d.getUint32(base+4,le);if(p<base||p+2>end)return 1;
  const count=d.getUint16(p,le);for(let i=0;i<Math.min(count,512);i++){
   const e=p+2+i*12;if(e+12>end)break;
   if(d.getUint16(e,le)===0x112&&d.getUint16(e+2,le)===3&&d.getUint32(e+4,le)===1){const o=d.getUint16(e+8,le);return o>=1&&o<=8?o:1;}
  }
 }catch{}
 return 1;
}
/** Bounded metadata inspection before asking browser decoder for a scaled bitmap. JPEG/PNG/WebP. */
export function imageHeader(buffer){
 const d=new DataView(buffer),n=d.byteLength;let w=0,h=0,orientation=1;
 try{
  if(n>=24&&d.getUint32(0)===0x89504e47&&ascii(d,12,4)==='IHDR'){w=d.getUint32(16);h=d.getUint32(20);}
  else if(n>=30&&ascii(d,0,4)==='RIFF'&&ascii(d,8,4)==='WEBP'){
   const tag=ascii(d,12,4);
   if(tag==='VP8X'){w=1+d.getUint8(24)+d.getUint8(25)*256+d.getUint8(26)*65536;h=1+d.getUint8(27)+d.getUint8(28)*256+d.getUint8(29)*65536;}
   else if(tag==='VP8L'&&d.getUint8(20)===47){const b=d.getUint32(21,true);w=(b&0x3fff)+1;h=((b>>>14)&0x3fff)+1;}
   else if(tag==='VP8 '&&d.getUint8(23)===0x9d&&d.getUint8(24)===1&&d.getUint8(25)===0x2a){w=d.getUint16(26,true)&0x3fff;h=d.getUint16(28,true)&0x3fff;}
  }else if(n>=4&&d.getUint16(0)===0xffd8){
   for(let p=2;p+3<n;){
    if(d.getUint8(p++)!==255)break;while(p<n&&d.getUint8(p)===255)p++;
    if(p>=n)break;const m=d.getUint8(p++);
    if(m===0xda||m===0xd9)break;
    if(m===1||m>=0xd0&&m<=0xd7)continue;
    if(p+2>n)break;const len=d.getUint16(p);if(len<2||p+len>n)break;
    if(m===0xe1&&len>=16&&ascii(d,p+2,6)==='Exif\0\0')orientation=exifOrientation(d,p+8,p+len);
    if([0xc0,0xc1,0xc2,0xc3,0xc5,0xc6,0xc7,0xc9,0xca,0xcb,0xcd,0xce,0xcf].includes(m)&&len>=8){h=d.getUint16(p+3);w=d.getUint16(p+5);}
    p+=len;
   }
  }
 }catch{return null;}
 if(!valid(w,h))return null;
 return orientation>=5?{w:h,h:w,orientation}:{w,h,orientation};
}
export function decodedSize(w,h,edge,pixels=12_000_000){
 if(!valid(w,h))throw Error('Invalid image dimensions.');
 const s=Math.min(1,edge/Math.max(w,h),Math.sqrt(pixels/(w*h)));
 return [Math.max(1,Math.floor(w*s)),Math.max(1,Math.floor(h*s))];
}
/** Reduce decoder allocation for large sources, retaining aspect ratio and no upscaling. */
export async function decodePhoto(file,edge=4096){
 const meta=imageHeader(await file.slice(0,4*MiB).arrayBuffer());
 if(!meta)throw Error('Unsupported or malformed JPEG, PNG or WebP header. HEIC needs native Android import.');
 // A browser can allocate the original during resize. Refuse extremely large
 // inputs before asking it to decode; native sampled decoding is preferred.
 if(meta.w*meta.h>24_000_000||Math.max(meta.w,meta.h)>16000)throw Error('Image exceeds the browser safe decoder limit (24 MP / 16000 px). Use native Android sampled import.');
 const [resizeWidth,resizeHeight]=decodedSize(meta.w,meta.h,edge);
 const needsResize=resizeWidth!==meta.w||resizeHeight!==meta.h;
 const image=await createImageBitmap(file,needsResize?{imageOrientation:'from-image',resizeWidth,resizeHeight,resizeQuality:'high'}:{imageOrientation:'from-image'});
 if(!image||!Number.isFinite(image.width*image.height)||image.width<1||image.height<1||image.width*image.height>12_000_000||Math.max(image.width,image.height)>edge){image?.close?.();throw Error('Browser did not honor bounded decode. Use native Android import.');}
 return image;
}
/** Serial preflight checks actual decoding; header checks alone are not admission. */
export async function admitPhotos(files,existing=[],{decode=decodePhoto,progress=()=>{},cancelled=()=>false}={}){
 const selected=selectPhotos(files,existing),accepted=[],rejected=[...selected.rejected];
 for(const f of selected.accepted){
  if(cancelled())throw Error('Photo selection cancelled.');
  try{
   progress(accepted.length+rejected.length+1,selected.accepted.length+selected.rejected.length);
   const bm=await decode(f,512);bm.close?.();if(cancelled())throw Error('Photo selection cancelled.');accepted.push(f);
  }catch(e){if(cancelled())throw e;rejected.push({name:String(f.name||'Unnamed photo').slice(0,100),reason:e?.message||'Unreadable image'});}
 }
 return {accepted,rejected,total:existing.reduce((n,f)=>n+f.size,0)+accepted.reduce((n,f)=>n+f.size,0),count:existing.length+accepted.length};
}
