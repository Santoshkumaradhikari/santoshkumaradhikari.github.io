// Restricted TIFF 6.0 baseline subset: classic, strips, top-left, 8-bit gray/RGB.
export const LIMITS=Object.freeze({pages:12,pagePixels:8_000_000,totalPixels:16_000_000,side:10000,bytes:64*1024*1024});
const check=(condition,message)=>{if(!condition)throw Error(message)};
const whole=(v,min,max)=>Number.isSafeInteger(v)&&v>=min&&v<=max;
const dims=(w,h)=>{check(whole(w,1,LIMITS.side)&&whole(h,1,LIMITS.side)&&w*h<=LIMITS.pagePixels,'Image dimensions or per-page pixel limit exceeded.');return w*h};
const even=n=>(n+1)&~1;
// Each page has packed RGB8 bytes and integer resolution in pixels/inch.
export function encodeTiff(pages){
 check(Array.isArray(pages)&&pages.length>=1&&pages.length<=LIMITS.pages,'Select 1–12 pages.');
 let cursor=8,total=0;
 const specs=pages.map(p=>{
  let {width:w,height:h,rgb,dpi}=p;let pixels=dims(w,h);total+=pixels;
  check(total<=LIMITS.totalPixels,'Total pixel limit exceeded.');
  check(rgb instanceof Uint8Array&&rgb.length===pixels*3,'Expected packed RGB8 pixels.');
  check(whole(dpi,72,300),'DPI must be a whole number from 72 to 300.');
  const rows=Math.max(1,Math.floor(8192/(w*3))),strips=Math.ceil(h/rows),tags=14;
  const ifd=cursor;cursor=even(cursor+2+tags*12+4);
  const bits=cursor;cursor+=6;
  const xres=cursor;cursor+=8;const yres=cursor;cursor+=8;
  const offsets=strips>1?cursor:0;if(strips>1)cursor+=strips*4;
  const counts=strips>1?cursor:0;if(strips>1)cursor+=strips*4;
  const data=[];for(let s=0;s<strips;s++){const n=Math.min(rows,h-s*rows)*w*3;data.push({offset:cursor,count:n,from:s*rows*w*3});cursor=even(cursor+n)}
  check(cursor<=LIMITS.bytes,'Encoded TIFF exceeds 64 MiB.');
  return {w,h,rgb,dpi,rows,strips,ifd,bits,xres,yres,offsets,counts,data,tags};
 });
 const bytes=new Uint8Array(cursor),d=new DataView(bytes.buffer),u16=(o,v)=>d.setUint16(o,v,true),u32=(o,v)=>d.setUint32(o,v,true);
 bytes[0]=bytes[1]=73;u16(2,42);u32(4,specs[0].ifd);
 for(let k=0;k<specs.length;k++){
  const s=specs[k];u16(s.ifd,s.tags);let offset=s.ifd+2;
  const tag=(id,type,count,value)=>{u16(offset,id);u16(offset+2,type);u32(offset+4,count);if(type===3&&count===1)u16(offset+8,value);else u32(offset+8,value);offset+=12};
  tag(256,4,1,s.w);tag(257,4,1,s.h);tag(258,3,3,s.bits);tag(259,3,1,1);tag(262,3,1,2);tag(273,4,s.strips,s.offsets||s.data[0].offset);tag(274,3,1,1);tag(277,3,1,3);tag(278,4,1,s.rows);tag(279,4,s.strips,s.counts||s.data[0].count);tag(282,5,1,s.xres);tag(283,5,1,s.yres);tag(284,3,1,1);tag(296,3,1,2);u32(offset,specs[k+1]?.ifd||0);
  for(let i=0;i<3;i++)u16(s.bits+2*i,8);for(let o of [s.xres,s.yres]){u32(o,s.dpi);u32(o+4,1)}
  s.data.forEach((t,i)=>{if(s.strips>1){u32(s.offsets+4*i,t.offset);u32(s.counts+4*i,t.count)}bytes.set(s.rgb.subarray(t.from,t.from+t.count),t.offset)});
 }
 return bytes;
}
export function decodeTiff(bytes){
 check(bytes instanceof Uint8Array&&bytes.length>=8&&bytes.length<=LIMITS.bytes,'Choose a TIFF up to 64 MiB.');
 const d=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength),le=bytes[0]===73&&bytes[1]===73,be=bytes[0]===77&&bytes[1]===77;
 check(le||be,'Invalid TIFF byte-order marker.');
 const range=(o,n)=>{check(whole(o,0,bytes.length)&&whole(n,0,bytes.length)&&o+n<=bytes.length,'Invalid or truncated TIFF offset.');return o};
 const u16=o=>d.getUint16(range(o,2),le),u32=o=>d.getUint32(range(o,4),le);
 check(u16(2)===42,'Only classic TIFF 6.0 is supported, not BigTIFF.');
 let ifd=u32(4);check(ifd!==0,'No TIFF image directory.');let total=0;const seen=new Set(),pages=[];
 while(ifd){
  check(pages.length<LIMITS.pages,'Maximum 12 TIFF pages.');check(ifd>=8&&ifd%2===0&&!seen.has(ifd),'Invalid or cyclic TIFF directories.');seen.add(ifd);
  const n=u16(ifd);check(n>0&&n<=1024,'Invalid TIFF directory size.');range(ifd,2+12*n+4);
  const tags=new Map();for(let i=0;i<n;i++){const o=ifd+2+i*12,k=u16(o);check(!tags.has(k),'Duplicate TIFF tag.');tags.set(k,{type:u16(o+2),count:u32(o+4),field:o+8});}
  const nums=(tag,needed=false)=>{const t=tags.get(tag);if(!t){check(!needed,'Required TIFF tag '+tag+' missing.');return null}check([3,4].includes(t.type)&&whole(t.count,1,LIMITS.side*3),'Unsupported TIFF field for tag '+tag+'.');let size=t.type===3?2:4,offset=size*t.count<=4?t.field:u32(t.field);range(offset,size*t.count);let read=t.type===3?u16:u32;return Array.from({length:t.count},(_,i)=>read(offset+i*size))};
  const one=(tag,def)=>{const a=nums(tag,def===undefined);if(!a)return def;check(a.length===1,'Expected scalar TIFF tag '+tag+'.');return a[0]};
  const rat=tag=>{const t=tags.get(tag);if(!t)return null;check(t.type===5&&t.count===1,'Unsupported TIFF resolution field.');const o=u32(t.field);const a=u32(o),b=u32(o+4);check(b!==0&&a!==0,'Invalid TIFF resolution.');return a/b};
  const w=one(256),h=one(257),pixels=dims(w,h);total+=pixels;check(total<=LIMITS.totalPixels,'Total pixel limit exceeded.');
  const compression=one(259,1),photo=one(262),spp=one(277,1),orient=one(274,1),planar=one(284,1),fill=one(266,1),predict=one(317,1);
  check(compression===1,'Compressed TIFF is not supported (LZW, JPEG, CCITT, PackBits, ZIP).');
  check(orient===1&&planar===1&&fill===1&&predict===1,'Only top-left, chunky TIFF without prediction is supported.');
  check(![322,323,324,325,330,338].some(t=>tags.has(t)),'Tiled, subimage or extra-channel TIFF is not supported.');
  check((photo===2&&spp===3)||([0,1].includes(photo)&&spp===1),'Only 8-bit RGB or grayscale TIFF is supported.');
  const bits=nums(258,true);check(bits.length===spp&&bits.every(x=>x===8),'Only 8-bit samples are supported.');
  const format=nums(339);check(!format||(format.length===spp&&format.every(x=>x===1)),'Only unsigned integer samples are supported.');
  const rows=one(278,0xffffffff);check(rows>=1,'Invalid rows per strip.');
  const strips=Math.ceil(h/rows),offsets=nums(273,true),counts=nums(279,true);check(offsets.length===strips&&counts.length===strips,'Unexpected TIFF strip count.');
  const rgb=new Uint8Array(pixels*3);let target=0;
  for(let i=0;i<strips;i++){
   const expected=Math.min(rows,h-i*rows)*w*spp;check(counts[i]===expected,'Unsupported strip padding or incorrect byte count.');range(offsets[i],expected);check(offsets[i]>=8,'Invalid TIFF strip offset.');
   const data=bytes.subarray(offsets[i],offsets[i]+expected);
   if(spp===3){rgb.set(data,target);target+=data.length}else{for(const val of data){const c=photo===0?255-val:val;rgb[target++]=c;rgb[target++]=c;rgb[target++]=c}}
  }
  const unit=one(296,2),xr=rat(282),yr=rat(283),factor=unit===2?1:unit===3?2.54:null;
  pages.push({width:w,height:h,rgb,dpiX:factor&&xr?xr*factor:null,dpiY:factor&&yr?yr*factor:null});
  ifd=u32(ifd+2+12*n);
 }
 return pages;
}
