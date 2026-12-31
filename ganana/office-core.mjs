// Restricted, read-only OOXML package loader. ZIP parsing is bounded and CRC checked.
export const LIMITS=Object.freeze({input:32*1024*1024,entries:2048,xml:8*1024*1024,total:32*1024*1024,chars:1_000_000,parts:100,cells:10000});
const fail=m=>{throw Error(m)},need=(c,m)=>{if(!c)fail(m)};
const decoder=new TextDecoder('utf-8',{fatal:true});
let crctable=Array.from({length:256},(_,n)=>{for(let i=0;i<8;i++)n=(n&1)?0xedb88320^(n>>>1):n>>>1;return n>>>0});
export function crc32(data){let c=0xffffffff;for(let b of data)c=crctable[(c^b)&255]^(c>>>8);return(c^0xffffffff)>>>0}
const validName=s=>s.length>0&&s.length<=512&&!/[\\\0-\x1f:?#%]/.test(s)&&!s.startsWith('/')&&s.split('/').every((t,i,a)=>t!=='.'&&t!=='..'&&(t!==''||i===a.length-1));
export function zipPackage(bytes){
 need(bytes instanceof Uint8Array&&bytes.length>=22&&bytes.length<=LIMITS.input,'Select a ZIP-based Office file up to 32 MiB.');
 const d=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength),length=bytes.length;
 const bound=(p,n)=>{need(Number.isSafeInteger(p)&&Number.isSafeInteger(n)&&p>=0&&n>=0&&p+n<=length,'Truncated or invalid ZIP offset.');return p};
 const u16=p=>d.getUint16(bound(p,2),true),u32=p=>d.getUint32(bound(p,4),true);
 let tail=-1;for(let p=length-22;p>=Math.max(0,length-65557);p--){if(u32(p)===0x06054b50&&p+22+u16(p+20)===length){tail=p;break}}
 need(tail>=0,'No classic ZIP directory. Encrypted or legacy Office files are unsupported.');
 const count=u16(tail+10),size=u32(tail+12),dir=u32(tail+16);
 need(u16(tail+4)===0&&u16(tail+6)===0&&u16(tail+8)===count&&count>0&&count<=LIMITS.entries&&dir+size===tail,'Multi-disk, ZIP64, oversized or invalid ZIP directory.');
 const entries=new Map(),ranges=[];let p=dir;
 for(let i=0;i<count;i++){
  need(p+46<=tail&&u32(p)===0x02014b50,'Invalid central directory entry.');
  const flags=u16(p+8),method=u16(p+10),crc=u32(p+16),packed=u32(p+20),unpacked=u32(p+24),n=u16(p+28),x=u16(p+30),comment=u16(p+32),disk=u16(p+34),off=u32(p+42);
  need(p+46+n+x+comment<=tail&&disk===0&&packed!==0xffffffff&&unpacked!==0xffffffff&&off!==0xffffffff,'ZIP64 or invalid directory entry.');
  const raw=bytes.subarray(p+46,p+46+n),name=decoder.decode(raw);
  need(validName(name)&&!entries.has(name),'Unsafe or duplicate ZIP entry name.');
  need((flags&~0x80e)===0&&[0,8].includes(method),'Encrypted ZIP entry or unsupported compression/flags.');
  need(off+30<=dir&&u32(off)===0x04034b50,'Invalid local ZIP header.');
  const nn=u16(off+26),xx=u16(off+28),start=off+30+nn+xx;
  need(start+packed<=dir&&u16(off+6)===flags&&u16(off+8)===method&&nn===n&&raw.every((b,j)=>bytes[off+30+j]===b),'ZIP central/local headers disagree.');
  if(!(flags&8))need(u32(off+14)===crc&&u32(off+18)===packed&&u32(off+22)===unpacked,'ZIP size or CRC headers disagree.');
  let end=start+packed;if(flags&8){if(u32(end)===0x08074b50)end+=4;need(end+12<=dir&&u32(end)===crc&&u32(end+4)===packed&&u32(end+8)===unpacked,'Invalid ZIP data descriptor.');end+=12}
  if(method===0)need(packed===unpacked,'Stored ZIP size mismatch.');
  ranges.push([off,end]);entries.set(name,{name,method,crc,packed,unpacked,start});p+=46+n+x+comment;
 }
 need(p===tail,'Central directory size mismatch.');ranges.sort((a,b)=>a[0]-b[0]);for(let i=1;i<ranges.length;i++)need(ranges[i-1][1]<=ranges[i][0],'Overlapping ZIP entries.');
 need(![...entries.keys()].some(n=>/vbaProject|activeX|macrosheets/i.test(n)),'Macro-enabled or active-content Office packages are not supported.');
 let readBytes=0;const cache=new Map();
 async function read(name){
  if(cache.has(name))return cache.get(name);let e=entries.get(name);need(e,'Required package part missing: '+name);need(e.unpacked<=LIMITS.xml&&(readBytes+=e.unpacked)<=LIMITS.total,'Office XML extraction size limit exceeded.');
  const packed=bytes.subarray(e.start,e.start+e.packed);let out;
  if(e.method===0)out=packed.slice();else{
   let stream;try{stream=new Blob([packed]).stream().pipeThrough(new DecompressionStream('deflate-raw'))}catch{fail('This browser does not support local ZIP deflate.')}
   const reader=stream.getReader();out=new Uint8Array(e.unpacked);let pos=0;try{while(true){const {done,value}=await reader.read();if(done)break;need(pos+value.length<=out.length,'Inflated ZIP data exceeds declared size.');out.set(value,pos);pos+=value.length}need(pos===out.length,'Inflated ZIP size mismatch.')}catch(err){await reader.cancel().catch(()=>{});throw err}
  }
  need(crc32(out)===e.crc,'ZIP part failed checksum.');cache.set(name,out);return out;
 }
 return {names:[...entries.keys()],has:n=>entries.has(n),read};
}
const W='http://schemas.openxmlformats.org/wordprocessingml/2006/main',S='http://schemas.openxmlformats.org/spreadsheetml/2006/main',P='http://schemas.openxmlformats.org/presentationml/2006/main',A='http://schemas.openxmlformats.org/drawingml/2006/main',R='http://schemas.openxmlformats.org/officeDocument/2006/relationships',REL='http://schemas.openxmlformats.org/package/2006/relationships',CT='http://schemas.openxmlformats.org/package/2006/content-types';
const all=(el,ns,n)=>Array.from(el.getElementsByTagNameNS(ns,n));
const children=(el,ns,n)=>Array.from(el.children).filter(e=>e.namespaceURI===ns&&e.localName===n);
const first=(el,ns,n)=>children(el,ns,n)[0];
const content=(el,ns,n)=>all(el,ns,n).map(e=>e.textContent).join('');
function xml(bytes){
 let s=decoder.decode(bytes);need(!/<!\s*(?:DOCTYPE|ENTITY)/i.test(s),'DTD or entity declaration is not supported.');
 const doc=new DOMParser().parseFromString(s,'application/xml');need(doc.documentElement&&doc.documentElement.localName!=='parsererror'&&!doc.getElementsByTagName('parsererror').length,'Invalid Office XML.');return doc.documentElement;
}
const safePart=(base,target)=>{
 need(typeof target==='string'&&target.length<=512&&!/[\\\0-\x1f:?#%]/.test(target),'Unsupported internal part path.');
 const parts=target.startsWith('/')?[]:base.split('/').slice(0,-1);
 for(let piece of target.replace(/^\//,'').split('/')){if(piece==='..'){need(parts.length,'Part path escapes package.');parts.pop()}else if(piece!=='.'&&piece!=='')parts.push(piece)}
 const out=parts.join('/');need(validName(out)&&!out.endsWith('/'),'Invalid internal part.');return out;
};
async function rels(zip,part){
 const path=part?part.split('/').slice(0,-1).concat('_rels',part.split('/').at(-1)+'.rels').join('/'):'_rels/.rels';const doc=xml(await zip.read(path));need(doc.namespaceURI===REL&&doc.localName==='Relationships','Not an OPC relationships part.');
 const map=new Map();for(let e of children(doc,REL,'Relationship')){const id=e.getAttribute('Id'),type=e.getAttribute('Type'),target=e.getAttribute('Target'),mode=e.getAttribute('TargetMode');need(id&&type&&target&&!map.has(id),'Invalid package relationship.');map.set(id,{type,target:mode==='External'?null:safePart(part,target),external:mode==='External'});}return map;
}
export async function extractOffice(bytes,extension){
 const z=zipPackage(bytes),ct=xml(await z.read('[Content_Types].xml'));need(ct.namespaceURI===CT&&ct.localName==='Types','Not an OOXML content type part.');
 need(![...all(ct,CT,'Override'),...all(ct,CT,'Default')].some(e=>/macroEnabled|vbaProject|activeX/i.test(e.getAttribute('ContentType')||'')),'Macro-enabled or active-content Office packages are not supported.');
 const rootR=await rels(z,''),main=[...rootR.values()].filter(v=>v.type===R+'/officeDocument');
 need(main.length===1&&main[0].target,'No supported internal Office main part.');const part=main[0].target,root=xml(await z.read(part));
 const kind=root.namespaceURI===W&&root.localName==='document'?'docx':root.namespaceURI===S&&root.localName==='workbook'?'xlsx':root.namespaceURI===P&&root.localName==='presentation'?'pptx':null;
 need(kind&&kind===extension,'File extension and Office document type do not match, or unsupported OOXML namespace.');
 let chars=0,cells=0,blocks=0;
 const limit=value=>{let v=String(value??'');chars+=v.length;need(chars<=LIMITS.chars,'Extracted text exceeds 1 million characters.');return v};
 const sections=[];
 const add=(title,items)=>{need(sections.length<LIMITS.parts,'Too many content sections (max 100).');sections.push({title:limit(title),items})};
 const paragraph=t=>{need(++blocks<=20000,'Too many text blocks.');return {type:'text',text:limit(t)}};
 const table=(rows)=>{cells+=rows.reduce((n,r)=>n+r.length,0);need(cells<=LIMITS.cells,'Too many extracted cells (max 10,000).');return {type:'table',rows:rows.map(r=>r.map(limit))}};
 if(kind==='docx'){
  const body=first(root,W,'body');need(body,'Word main body missing.');const items=[];
  const wtext=e=>{let out=[],stack=[e];while(stack.length){let node=stack.pop();if(node.namespaceURI===W){if(node.localName==='del'||node.localName==='instrText')continue;if(node.localName==='t'){out.push(node.textContent);continue}if(node.localName==='tab'){out.push('\t');continue}if(['br','cr'].includes(node.localName)){out.push('\n');continue}}for(let child of Array.from(node.children).reverse())stack.push(child)}return out.join('')};
  for(let child of Array.from(body.children)){if(child.namespaceURI!==W)continue;
   if(child.localName==='p')items.push(paragraph(wtext(child)));
   if(child.localName==='tbl'){let rows=children(child,W,'tr').map(row=>children(row,W,'tc').map(cell=>children(cell,W,'p').map(wtext).join('\n')));if(rows.length)items.push(table(rows));}
  }
  add('Document body',items);
 }else if(kind==='xlsx'){
  const relationships=await rels(z,part),sheets=first(root,S,'sheets');need(sheets,'Workbook sheet list missing.');let strings=[];
  const sst=[...relationships.values()].find(r=>r.type===R+'/sharedStrings');if(sst?.target){const x=xml(await z.read(sst.target));need(x.namespaceURI===S&&x.localName==='sst','Invalid shared strings.');strings=children(x,S,'si').map(si=>content(si,S,'t'));need(strings.length<=100000,'Shared string count exceeds limit.')}
  for(let sh of children(sheets,S,'sheet')){let r=relationships.get(sh.getAttributeNS(R,'id'));need(r?.target&&r.type===R+'/worksheet','Only internal worksheet parts are supported.');
   const x=xml(await z.read(r.target));need(x.namespaceURI===S&&x.localName==='worksheet','Invalid worksheet part.');
   const data=first(x,S,'sheetData'),rows=[['Cell','Stored value (not formatted)','Formula text (not calculated)']];
   if(data)for(let row of children(data,S,'row'))for(let c of children(row,S,'c')){
    need(rows.length<=LIMITS.cells,'Too many worksheet cells.');const ref=c.getAttribute('r')||'(unspecified)',type=c.getAttribute('t')||'n',v=first(c,S,'v')?.textContent??'',f=first(c,S,'f');let text=v;
    if(type==='s'){need(/^\d+$/.test(v)&&Number(v)<strings.length,'Invalid shared string reference.');text=strings[Number(v)]}else if(type==='inlineStr')text=content(c,S,'t');else if(type==='b'){need(v==='0'||v==='1','Invalid boolean cell.');text=v==='1'?'TRUE':'FALSE'}
    rows.push([ref,text,f?'='+f.textContent:'']);
   }
   add(sh.getAttribute('name')||'Unnamed sheet',[table(rows)]);
  }
 }else{
  const relationships=await rels(z,part),list=first(root,P,'sldIdLst');need(list,'Presentation slide list missing.');let index=0;
  for(let s of children(list,P,'sldId')){let r=relationships.get(s.getAttributeNS(R,'id'));need(r?.target&&r.type===R+'/slide','Invalid slide relationship.');const x=xml(await z.read(r.target));need(x.namespaceURI===P&&x.localName==='sld','Invalid slide part.');let items=all(x,A,'p').map(p=>paragraph(content(p,A,'t')));add('Slide '+(++index),items)}
 }
 need(sections.length>0,'No supported content parts found.');return {kind,sections,chars,cells,limits:'Text/table approximation; not original layout, no formulas evaluated, no external resources loaded.'};
}
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
export function printable(result){
 return '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="default-src \'none\'; style-src \'unsafe-inline\'; base-uri \'none\'; form-action \'none\'"><title>Ganana Office text review</title><style>body{font:14px/1.5 system-ui,sans-serif;margin:24px;color:#111}p,td{white-space:pre-wrap;overflow-wrap:anywhere}table{border-collapse:collapse;width:100%;table-layout:fixed}td{border:1px solid #888;padding:5px;vertical-align:top}section{margin-bottom:25px}h2{break-after:avoid}tr{break-inside:avoid}header{border-bottom:1px solid #888;margin-bottom:20px}</style></head><body><header><h1>Ganana Office text review</h1><p>'+esc(result.kind.toUpperCase()+' · '+result.limits)+'</p><p>Review hidden or omitted content and print using your browser (Save as PDF).</p></header>'+result.sections.map(s=>'<section><h2>'+esc(s.title)+'</h2>'+s.items.map(x=>x.type==='text'?'<p>'+esc(x.text)+'</p>':'<table>'+x.rows.map(r=>'<tr>'+r.map(c=>'<td>'+esc(c)+'</td>').join('')+'</tr>').join('')+'</table>').join('')+'</section>').join('')+'</body></html>';
}
