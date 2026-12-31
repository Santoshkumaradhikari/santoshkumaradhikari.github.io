'use strict';
(function(root){
const MAX_BYTES=50*1024*1024;
const bytes=v=>v instanceof Uint8Array?v:new Uint8Array(v);
const ascii=(b,o,n)=>String.fromCharCode(...b.subarray(o,o+n));
const prefix=(b,v,o=0)=>v.every((x,i)=>b[o+i]===x);
function signature(v){let b=bytes(v);
 if(prefix(b,[137,80,78,71,13,10,26,10]))return 'PNG';
 if(prefix(b,[255,216,255]))return 'JPEG';
 if(ascii(b,0,6)==='GIF87a'||ascii(b,0,6)==='GIF89a')return 'GIF';
 if(ascii(b,0,4)==='RIFF'&&ascii(b,8,4)==='WEBP')return 'WebP';
 if(ascii(b,0,4)==='RIFF'&&ascii(b,8,4)==='WAVE')return 'WAVE';
 if(ascii(b,0,2)==='BM')return 'BMP';
 if(prefix(b,[0,0,1,0]))return 'ICO';
 if(prefix(b,[73,73,42,0])||prefix(b,[77,77,0,42]))return 'TIFF';
 if(ascii(b,0,5)==='%PDF-')return 'PDF';
 if(prefix(b,[80,75,3,4])||prefix(b,[80,75,5,6])||prefix(b,[80,75,7,8]))return 'ZIP family (possibly Office or APK)';
 if(prefix(b,[31,139,8]))return 'GZIP';
 if(ascii(b,0,4)==='OggS')return 'Ogg container';
 if(ascii(b,0,4)==='fLaC')return 'FLAC';
 if(ascii(b,0,3)==='ID3')return 'ID3-tagged audio (codec not established)';
 if(ascii(b,4,4)==='ftyp')return 'ISO base media family (e.g. MP4/HEIF)';
 if(prefix(b,[127,69,76,70]))return 'ELF executable/container';
 if(ascii(b,0,2)==='MZ')return 'MZ executable family';
 return 'Unknown from supported leading signatures';
}
async function digest(v,algorithm='SHA-256'){let b=bytes(v);if(b.byteLength>MAX_BYTES)throw Error('File exceeds 50 MiB.');if(!['SHA-256','SHA-384','SHA-512'].includes(algorithm))throw Error('Unsupported digest.');if(!root.crypto?.subtle)throw Error('Web Crypto is unavailable in this browser.');return Array.from(new Uint8Array(await root.crypto.subtle.digest(algorithm,b)),x=>x.toString(16).padStart(2,'0')).join('')}
function verifyDigest(actual,expected){let s=String(expected).trim().toLowerCase();if(!/^[0-9a-f]+$/.test(s)||s.length!==actual.length)throw Error('Enter a hexadecimal digest of the selected algorithm’s length.');return actual===s}
function parseExif(v){let b=bytes(v),d=new DataView(b.buffer,b.byteOffset,b.byteLength),little=ascii(b,0,2)==='II';if(b.length<8||(!little&&ascii(b,0,2)!=='MM')||d.getUint16(2,little)!==42)throw Error('Invalid TIFF header.');
 const u16=o=>d.getUint16(o,little),u32=o=>d.getUint32(o,little);let tags={},seen=new Set(),warnings=[],gps=false;
 function visit(off,kind,depth=0){if(depth>3||!off||seen.has(off))return;if(off<8||off+2>b.length)throw Error('EXIF directory outside block.');seen.add(off);let n=u16(off);if(n>512||off+2+n*12+4>b.length)throw Error('Invalid EXIF directory size.');
 const named=kind==='main'?{271:'cameraMake',272:'cameraModel',274:'orientation',305:'software',306:'dateTime',315:'artist',33432:'copyright'}:{36867:'dateTimeOriginal',36868:'dateTimeDigitized',42036:'lensModel',42033:'bodySerialNumber'};
 for(let i=0;i<n;i++){let o=off+2+i*12,tag=u16(o),type=u16(o+2),count=u32(o+4);
 if(kind==='main'&&tag===34853){gps=true;continue}if(kind==='main'&&tag===34665&&type===4&&count===1){visit(u32(o+8),'exif',depth+1);continue}
 let name=named[tag];if(!name)continue;if(type===2&&count>0&&count<=4096){let p=count<=4?o+8:u32(o+8);if(p+count>b.length)throw Error('EXIF string outside block.');tags[name]=new TextDecoder('utf-8',{fatal:false}).decode(b.subarray(p,p+count)).replace(/\0.*$/s,'').trim()}else if(type===3&&count===1)tags[name]=u16(o+8)
 }
 }visit(u32(4),'main');return{fields:tags,gpsDirectoryPresent:gps,warnings}
}
function inspectImage(v){let b=bytes(v),kind=signature(b),d=new DataView(b.buffer,b.byteOffset,b.byteLength),info={format:kind,metadataMarkers:[],exif:[],warnings:[]},add=s=>{if(!info.metadataMarkers.includes(s))info.metadataMarkers.push(s)},exif=x=>{add('EXIF');try{info.exif.push(parseExif(x))}catch(e){info.warnings.push('EXIF block could not be fully read: '+e.message)}};
 if(kind==='PNG'){let o=8,count=0,ended=false;while(o+12<=b.length&&count++<50000){let n=d.getUint32(o),t=ascii(b,o+4,4),p=o+8;if(n>b.length-p-4){info.warnings.push('Truncated PNG chunk.');break}if(t==='IHDR'&&n===13){info.width=d.getUint32(p);info.height=d.getUint32(p+4)}if(['tEXt','iTXt','zTXt','tIME','iCCP','pHYs','acTL'].includes(t))add(t);if(t==='eXIf')exif(b.subarray(p,p+n));o=p+n+4;if(t==='IEND'){ended=true;break}}if(!ended)info.warnings.push('IEND not seen.');else if(o<b.length)info.warnings.push('Trailing bytes after IEND.');}
 else if(kind==='JPEG'){let o=2,count=0;while(o+2<=b.length&&count++<50000){if(b[o]!==255){info.warnings.push('Unexpected JPEG marker boundary.');break}while(o<b.length&&b[o]===255)o++;if(o>=b.length)break;let m=b[o++];if(m===218){info.warnings.push('Inspection stops at first scan; metadata after image scan not inspected.');break}if(m===217)break;if(m===1||m>=208&&m<=215)continue;if(o+2>b.length)break;let n=d.getUint16(o);if(n<2||o+n>b.length){info.warnings.push('Truncated JPEG segment.');break}let p=o+2;if(m===225){if(ascii(b,p,6)==='Exif\0\0')exif(b.subarray(p+6,o+n));else add('APP1 (other/XMP candidate)')}if(m===226)add('APP2 (ICC/other)');if(m===237)add('APP13 (IPTC/other)');if(m===254)add('COM comment');if([192,193,194,195,197,198,199,201,202,203,205,206,207].includes(m)&&n>=7){info.height=d.getUint16(p+1);info.width=d.getUint16(p+3)}o+=n}}
 else if(kind==='WebP'){let o=12,count=0,end=Math.min(b.length,8+(b.length>=8?d.getUint32(4,true):0));if(end<b.length)info.warnings.push('Trailing bytes outside RIFF size.');while(o+8<=end&&count++<50000){let t=ascii(b,o,4),n=d.getUint32(o+4,true),p=o+8;if(n>end-p){info.warnings.push('Truncated WebP chunk.');break}if(t==='VP8X'&&n>=10){info.width=1+b[p+4]+(b[p+5]<<8)+(b[p+6]<<16);info.height=1+b[p+7]+(b[p+8]<<8)+(b[p+9]<<16)}if(t==='EXIF')exif(b.subarray(p+(ascii(b,p,6)==='Exif\0\0'?6:0),p+n));if(['XMP ','ICCP','ANIM'].includes(t))add(t.trim());o=p+n+(n&1)}}
 else if(kind==='TIFF')exif(b);else if(kind==='GIF'&&b.length>=10){info.width=d.getUint16(6,true);info.height=d.getUint16(8,true);info.warnings.push('GIF metadata not inventoried.');}else info.warnings.push('Metadata inspection limited to JPEG, PNG, WebP and selected TIFF tags.');
 info.limitations='Selected metadata indicators only; no CRC validation, full file validation or privacy guarantee.';return info
}
function dimensions(w,h,max=4000){if(!Number.isInteger(w)||!Number.isInteger(h)||w<1||h<1||w>max||h>max||w*h>16e6)throw Error('Dimensions outside supported range.')}
function bmp24(v,w,h){dimensions(w,h);let a=bytes(v);if(a.length!==4*w*h)throw Error('RGBA byte count mismatch.');let row=Math.ceil(w*3/4)*4,b=new Uint8Array(54+row*h),d=new DataView(b.buffer);b[0]=66;b[1]=77;d.setUint32(2,b.length,true);d.setUint32(10,54,true);d.setUint32(14,40,true);d.setInt32(18,w,true);d.setInt32(22,h,true);d.setUint16(26,1,true);d.setUint16(28,24,true);d.setUint32(34,row*h,true);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){let i=(y*w+x)*4,j=54+(h-1-y)*row+x*3,k=a[i+3]/255;b[j]=Math.round(a[i+2]*k+255*(1-k));b[j+1]=Math.round(a[i+1]*k+255*(1-k));b[j+2]=Math.round(a[i]*k+255*(1-k))}return b
}
function icoPng(v,w,h){dimensions(w,h,256);let a=bytes(v),i=inspectImage(a);if(i.format!=='PNG'||i.width!==w||i.height!==h||i.warnings.length)throw Error('ICO requires a complete PNG matching the icon dimensions.');let b=new Uint8Array(22+a.length),d=new DataView(b.buffer);d.setUint16(2,1,true);d.setUint16(4,1,true);b[6]=w===256?0:w;b[7]=h===256?0:h;d.setUint16(10,1,true);d.setUint16(12,32,true);d.setUint32(14,a.length,true);d.setUint32(18,22,true);b.set(a,22);return b}
function comparePages(a,b){if(!Array.isArray(a)||!Array.isArray(b)||a.length>300||b.length>300||[...a,...b].some(x=>typeof x!=='string')||[...a,...b].reduce((s,x)=>s+x.length,0)>2000000)throw Error('Invalid or excessively large PDF text.');const norm=s=>s.normalize('NFC').replace(/\s+/gu,' ').trim();let out=[];for(let i=0;i<Math.max(a.length,b.length);i++){let x=i<a.length?norm(a[i]):null,y=i<b.length?norm(b[i]):null;out.push({page:i+1,status:x===null?'missing in first':y===null?'missing in second':x===y?(x?'same selectable text':'both no selectable text'):'different selectable text',firstCharacters:x?.length??null,secondCharacters:y?.length??null})}return {firstPageCount:a.length,secondPageCount:b.length,differingPages:out.filter(x=>!x.status.startsWith('same')&&!x.status.startsWith('both')).length,emptyBothPages:out.filter(x=>x.status.startsWith('both')).length,pages:out,limitations:'Page-by-page text comparison only, normalises whitespace and NFC. Not visual, layout, OCR, signature or redaction verification.'}}
root.GananaFiles={signature,digest,verifyDigest,inspectImage,parseExif,bmp24,icoPng,comparePages,MAX_BYTES};if(typeof module!=='undefined')module.exports=root.GananaFiles;
})(typeof globalThis!=='undefined'?globalThis:window);
