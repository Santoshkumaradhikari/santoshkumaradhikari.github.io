import {requireSafeTransform,inspectPdf} from './safety-080.mjs';
/**
 * Nepal Print's local document-tool helpers.
 * pdf-lib is injected; no network, persistence, browser globals or source modification.
 * Values use PDF points (72 per inch) relative to each current crop box's bottom-left,
 * in the unrotated PDF coordinate system.
 */
export const PDF_LIMITS=Object.freeze({inputBytes:100*1024*1024,outputBytes:100*1024*1024,pages:200,files:30,textChars:100000,overlayChars:4000,imageBytes:40*1024*1024});
const fail=s=>{throw new Error(s)};
const n=(v,label,min=0,max=20000)=>{const x=Number(v);if(!Number.isFinite(x)||x<min||x>max)fail('Enter a valid '+label+' ('+min+'–'+max+').');return x};
const integer=(v,label,min,max)=>{const x=n(v,label,min,max);if(!Number.isInteger(x))fail(label+' must be a whole number.');return x};
const octets=(v,max=PDF_LIMITS.inputBytes)=>{let b;if(v instanceof Uint8Array)b=v;else if(v instanceof ArrayBuffer)b=new Uint8Array(v);else fail('Choose a local file.');if(!b.length||b.length>max)fail('File is empty or exceeds the supported size.');return b};
const printable=(s,max=PDF_LIMITS.overlayChars)=>{if(typeof s!=='string'||!s.trim())fail('Enter some text.');if(s.length>max)fail('Text exceeds the supported length.');return s.replace(/\r\n?/g,'\n').replace(/\t/g,'    ').replace(/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/g,'')};
const load=async(lib,bytes)=>{const b=octets(bytes);let doc;try{doc=await lib.PDFDocument.load(b,{updateMetadata:false,ignoreEncryption:false});}catch(e){fail('Could not open the original PDF. Encrypted or damaged PDFs must be unlocked or repaired first.');}if(doc.getPageCount()<1||doc.getPageCount()>1000)fail('Choose a PDF with 1–1000 pages.');return doc};
async function save(doc,updateFieldAppearances=true){
 const out=await doc.save({addDefaultPage:false,updateFieldAppearances});
 if(!out.length||out.length>PDF_LIMITS.outputBytes)fail('The edited PDF exceeds 100 MiB. Try a smaller selection or compact image export.');
 return out;
}
function target(doc,page=1){const index=integer(page,'page number',1,doc.getPageCount())-1;return doc.getPage(index)}
function cropBox(page){const b=page.getCropBox();if(![b.x,b.y,b.width,b.height].every(Number.isFinite)||b.width<1||b.height<1)fail('PDF has an invalid page crop box.');return b}
function fontText(font,text){try{for(const line of text.split(/\r?\n/))font.encodeText(line)}catch(e){fail('This font cannot encode all entered characters. Use Latin-script text or add an image instead.')}return text}
function wrap(font,text,size,width){
 if(!(width>0))fail('The text area is too small.');
 const lines=[];
 for(const paragraph of text.split('\n')){
  if(!paragraph){lines.push('');continue;}
  let line='';
  for(const word of paragraph.split(/\s+/)){
   if(!word)continue;
   let test=line?line+' '+word:word;
   if(font.widthOfTextAtSize(test,size)<=width){line=test;continue;}
   if(line){lines.push(line);line='';}
   if(font.widthOfTextAtSize(word,size)<=width){line=word;continue;}
   for(const ch of word){if(font.widthOfTextAtSize(line+ch,size)>width){if(!line)fail('The text area is too narrow.');lines.push(line);line=ch;}else line+=ch;}
  }
  lines.push(line);
 }
 return lines;
}
const color=(lib,value,fallback='#18304f')=>{const v=value||fallback;if(!/^#[0-9a-f]{6}$/i.test(v))fail('Use a valid colour.');return lib.rgb(parseInt(v.slice(1,3),16)/255,parseInt(v.slice(3,5),16)/255,parseInt(v.slice(5,7),16)/255)};
function origin(box,args,defaultW,defaultH){
 const x=n(args.x??12,'horizontal position',0,box.width),y=n(args.y??12,'vertical position',0,box.height);
 const w=n(args.w??Math.min(defaultW,box.width-x),'width',1,box.width);
 const h=n(args.h??Math.min(defaultH,box.height-y),'height',1,box.height);
 if(x+w>box.width+.0001||y+h>box.height+.0001)fail('The selected area is outside the visible page. Reduce its size or position.');
 return {x:box.x+x,y:box.y+y,w,h};
}
function forbidAcroForm(doc){
 if(doc.getForm().getFields().length)fail('This PDF contains interactive form fields. Fill or flatten a separate copy before rearranging pages; preserving those fields through page-copy operations is not supported.');
}
export async function assertEditSafe(lib,bytes,{forms=true}={}){const doc=await load(lib,bytes);return requireSafeTransform(lib,doc,{forms});}
export async function pageInfo(lib,bytes){
 const doc=await load(lib,bytes);
 return doc.getPages().map((p,i)=>{const b=cropBox(p);return {page:i+1,x:b.x,y:b.y,width:b.width,height:b.height,rotation:((p.getRotation().angle%360)+360)%360}});
}
/** Copy pages in given order, allowing duplicates and relative rotations. A subset removes all other pages. */
export async function organizePdf(lib,bytes,entries){
 const src=await load(lib,bytes);requireSafeTransform(lib,src);forbidAcroForm(src);
 if(!Array.isArray(entries)||entries.length<1||entries.length>PDF_LIMITS.pages)fail('Choose 1–'+PDF_LIMITS.pages+' output pages.');
 const ids=entries.map(x=>integer(typeof x==='number'?x:x.page,'source page',1,src.getPageCount())-1);
 for(const i of ids){const page=src.getPage(i),ann=page.node.get(lib.PDFName.of('Annots'));if(ann){const a=src.context.lookup(ann);if(!(a instanceof lib.PDFArray)||a.size())fail('Pages with annotations or links are not supported in extracted/organized copies. Keep the original.');}}
 const dst=await lib.PDFDocument.create();
 const pages=await dst.copyPages(src,ids);
 for(let i=0;i<pages.length;i++){
  const item=entries[i],r=typeof item==='number'?0:integer(item.rotate??0,'rotation',-360,360);
  if(r%90)fail('Page rotation must be a multiple of 90 degrees.');
  const a=((pages[i].getRotation().angle+r)%360+360)%360;
  pages[i].setRotation(lib.degrees(a));dst.addPage(pages[i]);
 }
 return save(dst);
}
/** Combine PDFs in selection order. This is a new copy, not interactive form merger. */
export async function mergePdfs(lib,files){
 if(!Array.isArray(files)||files.length<1||files.length>PDF_LIMITS.files)fail('Choose 1–'+PDF_LIMITS.files+' PDF files.');
 let input=0;const dst=await lib.PDFDocument.create();
 for(const f of files){
  const b=octets(f);input+=b.length;if(input>PDF_LIMITS.inputBytes)fail('Combined input exceeds 100 MiB.');
  const doc=await load(lib,b);requireSafeTransform(lib,doc);forbidAcroForm(doc);
  if(dst.getPageCount()+doc.getPageCount()>PDF_LIMITS.pages)fail('Combined PDF exceeds '+PDF_LIMITS.pages+' pages.');
  const pp=await dst.copyPages(doc,doc.getPageIndices());for(const p of pp)dst.addPage(p);
 }
 return save(dst);
}
/** Add non-destructive visible overlays to a new PDF copy. Existing text is not rewritten. */
export async function overlayPdf(lib,bytes,args={}){
 const doc=await load(lib,bytes);requireSafeTransform(lib,doc,{forms:true});const p=target(doc,args.page),box=cropBox(p);
 const {kind='text'}=args;
 const a=origin(box,args,kind==='highlight'?120:240,kind==='comment'?80:50);
 if(kind==='highlight'){
  p.drawRectangle({x:a.x,y:a.y,width:a.w,height:a.h,color:color(lib,args.color,'#f5d440'),opacity:0.30});
 }else if(kind==='image'||kind==='signatureImage'){
  const b=octets(args.imageBytes,PDF_LIMITS.imageBytes);
  const mime=String(args.imageType||'').toLowerCase();
  if(!['image/png','image/jpeg','image/jpg','png','jpg','jpeg'].includes(mime))fail('Choose a PNG or JPEG image.');
  let image;try{image=mime.endsWith('png')?await doc.embedPng(b):await doc.embedJpg(b)}catch(e){fail('The selected image is unsupported or damaged.');}
  const scale=Math.min(a.w/image.width,a.h/image.height),w=image.width*scale,h=image.height*scale;
  p.drawImage(image,{x:a.x+(a.w-w)/2,y:a.y+(a.h-h)/2,width:w,height:h});
 }else if(['text','signature','comment'].includes(kind)){
  const font=await doc.embedFont(kind==='signature'?lib.StandardFonts.TimesRomanItalic:lib.StandardFonts.Helvetica);
  const size=n(args.fontSize??(kind==='signature'?20:13),'font size',6,72);
  const text=fontText(font,printable(args.text));
  const pad=kind==='comment'?8:1;
  const lines=wrap(font,text,size,a.w-2*pad),lineHeight=size*1.25;
  const yStart=a.y+a.h-pad-size;
  if(yStart-(lines.length-1)*lineHeight <a.y+pad-.01)fail('Text does not fit this area. Increase height or reduce font size.');
  if(kind==='comment')p.drawRectangle({x:a.x,y:a.y,width:a.w,height:a.h,color:color(lib,'#fff7c7'),borderColor:color(lib,'#ca9826'),borderWidth:1});
  for(let i=0;i<lines.length;i++)if(lines[i])p.drawText(lines[i],{x:a.x+pad,y:yStart-i*lineHeight,font,size,color:color(lib,args.color,kind==='signature'?'#113f86':'#18304f')});
 }else fail('Unknown PDF overlay tool.');
 return save(doc);
}
/** Trim selected pages by adjusting CropBox, preserving their existing content. Not redaction. */
export async function cropPdf(lib,bytes,args={}){
 const doc=await load(lib,bytes);requireSafeTransform(lib,doc);
 const targets=args.page==='all'?doc.getPages():[target(doc,args.page)];
 for(const page of targets){const b=cropBox(page);
  const l=n(args.left??0,'left trim',0,b.width),r=n(args.right??0,'right trim',0,b.width),t=n(args.top??0,'top trim',0,b.height),d=n(args.bottom??0,'bottom trim',0,b.height);
  if(l+r>=b.width-1||t+d>=b.height-1)fail('Crop must leave a visible page area.');
  page.setCropBox(b.x+l,b.y+d,b.width-l-r,b.height-t-d);
 }
 return save(doc);
}
function fieldType(lib,f){
 if(f instanceof lib.PDFTextField)return 'text';
 if(f instanceof lib.PDFCheckBox)return 'checkbox';
 if(f instanceof lib.PDFDropdown)return 'dropdown';
 if(f instanceof lib.PDFOptionList)return 'optionlist';
 if(f instanceof lib.PDFRadioGroup)return 'radio';
 return 'unsupported';
}
function forbidXfa(lib,doc){
 const ref=doc.catalog.get(lib.PDFName.of('AcroForm'));
 if(ref){const a=doc.context.lookup(ref);if(!(a instanceof lib.PDFDict)||a.has(lib.PDFName.of('XFA')))fail('XFA and hybrid XFA forms cannot safely be edited in this app. Keep the original.');}
}
export async function listFormFields(lib,bytes){
 const doc=await load(lib,bytes);forbidXfa(lib,doc);
 return doc.getForm().getFields().slice(0,500).map(f=>{
  const type=fieldType(lib,f),readOnly=Boolean(f.isReadOnly());
  const required=Boolean(f.isRequired()),options=['dropdown','optionlist','radio'].includes(type)?f.getOptions():[];
  const value=type==='text'?f.getText()||'':type==='checkbox'?f.isChecked():type==='radio'?f.getSelected()??null:['dropdown','optionlist'].includes(type)?f.getSelected():null;
  return {name:f.getName(),type,readOnly,required,value,options,multiple:['dropdown','optionlist'].includes(type)&&Boolean(f.isMultiselect())};
 });
}
/** Add values to pre-existing text or checkbox AcroForm fields. Missing fields/unsupported type are errors. */
export async function fillPdf(lib,bytes,values={}){
 const doc=await load(lib,bytes);requireSafeTransform(lib,doc,{forms:true});forbidXfa(lib,doc);const form=doc.getForm();
 if(!values||typeof values!=='object'||Array.isArray(values))fail('Enter form fields first.');
 const entries=Object.entries(values);if(!entries.length||entries.length>500)fail('Choose 1–500 fields to fill.');
 const font=await doc.embedFont(lib.StandardFonts.Helvetica);
 for(const [name,value] of entries){
  let f;try{f=form.getField(name)}catch(e){fail('Field not found: '+name);}
  if(f.isReadOnly())fail('Field is read-only: '+name);
  if(fieldType(lib,f)==='text'){
   if(typeof value!=='string'||value.length>PDF_LIMITS.overlayChars)fail('Enter valid text for '+name+'.');
   if(f.isRequired()&&!value.trim())fail('Required field is empty: '+name);const max=f.getMaxLength();if(max!==undefined&&value.length>max)fail('Text is too long for '+name+'.');
   if(value)fontText(font,value);
   f.setText(value);
   f.updateAppearances(font);
  }else if(fieldType(lib,f)==='checkbox'){
   if(typeof value!=='boolean')fail('Choose checked or unchecked for '+name+'.');
   if(f.isRequired()&&!value)fail('Required checkbox must be checked: '+name);value?f.check():f.uncheck();
  }else if(fieldType(lib,f)==='radio'){
   if(value!==null&&(typeof value!=='string'||!f.getOptions().includes(value)))fail('Invalid radio option: '+name);
   if(value===null){if(f.isRequired())fail('Required field is empty: '+name);f.clear();}else f.select(value);
  }else if(['dropdown','optionlist'].includes(fieldType(lib,f))){
   const chosen=typeof value==='string'?[value]:value;if(!Array.isArray(chosen)||chosen.length>500||chosen.some(v=>typeof v!=='string'||!f.getOptions().includes(v))||new Set(chosen).size!==chosen.length||!f.isMultiselect()&&chosen.length>1)fail('Invalid field option: '+name);
   if(!chosen.length){if(f.isRequired())fail('Required field is empty: '+name);f.clear();}
   else{for(const v of chosen)fontText(font,v);f.select(chosen,false);}
   f.updateAppearances(font);
  }else fail('This field type is not supported: '+name);
 }
 return save(doc);
}
/** Reject source classes whose visible page state may be ambiguous. */
export async function assertRedactionSource(lib,bytes){
 const doc=await load(lib,bytes);requireSafeTransform(lib,doc);
 if(doc.getPageCount()>20)fail('Redaction supports 1–20 pages per document.');
 for(const page of doc.getPages()){const annotations=page.node.get(lib.PDFName.of('Annots'));if(annotations){const list=doc.context.lookup(annotations);if(!(list instanceof lib.PDFArray)||list.size())fail('Redaction of PDFs with annotations or links is not supported. Preserve the original.');}}
 return doc.getPageCount();
}
/** Real PDF annotation dictionaries plus portable normal appearance streams. */
export async function annotationPdf(lib,bytes,args={}){
 const doc=await load(lib,bytes);requireSafeTransform(lib,doc,{forms:true});
 const page=target(doc,args.page),box=cropBox(page),kind=args.kind||'sticky',rect=origin(box,args,kind==='sticky'?22:120,kind==='sticky'?22:20);
 const subtype={sticky:'Text',highlightAnnotation:'Highlight',underline:'Underline',strikeout:'StrikeOut',square:'Square'}[kind];
 if(!subtype)fail('Unsupported annotation type.');
 const text=printable(args.text||'Review note',1000);
 const c=kind==='sticky'||kind==='highlightAnnotation'?[.97,.73,.10]:kind==='underline'?[.08,.38,.83]:kind==='strikeout'?[.8,.13,.2]:[.11,.41,.72];
 const {x,y,w,h}=rect,N=lib.PDFName.of;
 const col=c.join(' '),d=doc.context;
 let commands='q\n'+col+' rg\n'+col+' RG\n';
 let ext;
 if(kind==='highlightAnnotation'){
  const opacity=d.obj({Type:'ExtGState',ca:.32,CA:.32,BM:'Multiply'});
  ext=d.obj({ExtGState:d.obj({HighlightBlend:opacity})});
  commands+='/HighlightBlend gs\n0 0 '+w+' '+h+' re f\n';
 }else if(kind==='underline'||kind==='strikeout'){
  const baseline=kind==='underline'?Math.min(h*.12,2):h/2;
  commands+='1.4 w\n0 '+baseline+' m '+w+' '+baseline+' l S\n';
 }else if(kind==='square'){commands+='1.5 w\n.75 .75 '+Math.max(.1,w-1.5)+' '+Math.max(.1,h-1.5)+' re S\n';}
 else{
  commands+='0 0 '+w+' '+h+' re f\n0.32 0.22 0.02 RG\n1 w\n0.5 0.5 '+Math.max(.1,w-1)+' '+Math.max(.1,h-1)+' re S\n';
  for(const frac of [.3,.5,.7])commands+=w*.2+' '+h*frac+' m '+w*.8+' '+h*frac+' l S\n';
 }
 commands+='Q\n';
 const appearance=d.flateStream(commands,{Type:'XObject',Subtype:'Form',BBox:[0,0,w,h],Resources:ext||d.obj({})});
 const ap=d.register(appearance),dictionary={Type:'Annot',Subtype:subtype,Rect:[x,y,x+w,y+h],C:c,F:4,Contents:lib.PDFHexString.fromText(text),AP:d.obj({N:ap}),P:page.ref};
 if(kind==='sticky'){dictionary.Name='Comment';dictionary.Open=false;}
 if(['highlightAnnotation','underline','strikeout'].includes(kind))dictionary.QuadPoints=[x,y+h,x+w,y+h,x,y,x+w,y];
 const annotRef=d.register(d.obj(dictionary)),existing=page.node.get(N('Annots'));
 let arr=existing?d.lookup(existing):null;if(existing&&!(arr instanceof lib.PDFArray))fail('Page annotation array is invalid.');
 if(!arr){arr=d.obj([]);page.node.set(N('Annots'),arr);}
 arr.push(annotRef);
 return save(doc,false);
}
/** A4 document, resume or flyer with safe pagination; no layout claims for external Office files. */
export async function createTextPdf(lib,args={}){
 const type=args.template||'document';
 if(!['document','resume','flyer'].includes(type))fail('Choose Document, Resume or Flyer.');
 const title=printable(args.title||'Untitled document',250),body=printable(args.text,PDF_LIMITS.textChars);
 const doc=await lib.PDFDocument.create(),regular=await doc.embedFont(lib.StandardFonts.Helvetica),bold=await doc.embedFont(lib.StandardFonts.HelveticaBold);
 fontText(bold,title);fontText(regular,body);
 const W=595.28,H=841.89,M=type==='flyer'?52:46,ink=color(lib,'#17263b'),accent=color(lib,type==='resume'?'#136b60':type==='flyer'?'#2759a8':'#384e83');
 doc.setTitle(title);doc.setCreator('Nepal Print • Local tools');
 const heading=type==='flyer'?32:type==='resume'?28:24;
 let p,y,pageNo=0;const fontSize=type==='flyer'?16:12,lineHeight=fontSize*1.55;
 const titleLines=wrap(bold,title,heading,W-2*M);
 if(titleLines.length>5)fail('Make the document title shorter.');
 function newPage(){
  if(++pageNo>PDF_LIMITS.pages)fail('Document exceeds '+PDF_LIMITS.pages+' pages.');
  p=doc.addPage([W,H]);
  p.drawRectangle({x:0,y:H-12,width:W,height:12,color:accent});
  y=H-M;
  if(pageNo===1){for(const line of titleLines){p.drawText(line,{x:M,y:y-heading,font:bold,size:heading,color:accent});y-=heading*1.25;}y-=10;p.drawLine({start:{x:M,y},end:{x:W-M,y},thickness:1.3,color:accent});y-=22;}
  else{p.drawText('Continued',{x:M,y:y-10,font:bold,size:10,color:accent});y-=32;}
  p.drawText(String(pageNo),{x:W-M-12,y:22,size:9,font:regular,color:accent});
 }
 newPage();
 for(const paragraph of body.split('\n')){
  const lines=wrap(regular,paragraph,fontSize,W-2*M);
  for(const line of lines){if(y-lineHeight<M)newPage();if(line)p.drawText(line,{x:M,y:y-fontSize,font:regular,size:fontSize,color:ink});y-=lineHeight;}
 }
 return save(doc);
}
/** Construct image-only PDF from already rendered PNG/JPEG pages. This explicitly rasterizes source content. */
export async function imagePdf(lib,images,options={}){
 if(!Array.isArray(images)||!images.length||images.length>PDF_LIMITS.pages)fail('Choose 1–'+PDF_LIMITS.pages+' image pages.');
 const doc=await lib.PDFDocument.create();let total=0;
 for(const item of images){
  const b=octets(item.bytes,PDF_LIMITS.imageBytes);total+=b.length;if(total>PDF_LIMITS.inputBytes)fail('Image bytes exceed 100 MiB.');
  const mime=String(item.type||item.mime||'').toLowerCase();let img;
  try{if(mime.endsWith('png'))img=await doc.embedPng(b);else if(['image/jpeg','image/jpg','jpeg','jpg'].includes(mime))img=await doc.embedJpg(b);else fail('Use PNG or JPEG page images.');}catch(e){fail('Image embedding failed: unsupported or damaged page image.');}
  const w=n(item.width??img.width*72/(options.dpi||144),'page width',1,14400),h=n(item.height??img.height*72/(options.dpi||144),'page height',1,14400);
  const p=doc.addPage([w,h]),scale=Math.min(w/img.width,h/img.height),iw=img.width*scale,ih=img.height*scale;
  p.drawImage(img,{x:(w-iw)/2,y:(h-ih)/2,width:iw,height:ih});
 }
 return save(doc);
}

// Minimal standards-based office exports; no untrusted executable content, no external links.
const utf8 = new TextEncoder();
const xmlText = s => String(s).replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\ufffe\uffff]/g,'').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
const docXml = s => '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'+s;
const officeRel = 'http://schemas.openxmlformats.org/officeDocument/2006/relationships/';
const rels = items => docXml('<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'+items.map(([id,type,target])=>'<Relationship Id="'+id+'" Type="'+officeRel+type+'" Target="'+target+'"/>').join('')+'</Relationships>');
const contentTypes=(defaults,overrides)=>docXml('<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">'+[['rels','application/vnd.openxmlformats-package.relationships+xml'],['xml','application/xml'],...defaults].map(([a,b])=>'<Default Extension="'+a+'" ContentType="'+b+'"/>').join('')+overrides.map(([a,b])=>'<Override PartName="/'+a+'" ContentType="'+b+'"/>').join('')+'</Types>');
const crcTable=Uint32Array.from({length:256},(_,n)=>{for(let k=0;k<8;k++) n=(n&1)?(0xedb88320^(n>>>1)):(n>>>1);return n>>>0;});
function crc32(a){let crc=0xffffffff;for(const b of a)crc=crcTable[(crc^b)&255]^(crc>>>8);return (crc^0xffffffff)>>>0;}
function storeZip(entries){
 const limit=100*1024*1024;let offset=0,centralSize=0;const records=[];
 for(const [name,value] of entries){
  const n=utf8.encode(name),data=typeof value==='string'?utf8.encode(value):new Uint8Array(value);
  const crc=crc32(data),l=new Uint8Array(30+n.length),c=new Uint8Array(46+n.length), a=new DataView(l.buffer),b=new DataView(c.buffer);
  a.setUint32(0,0x04034b50,true);a.setUint16(4,20,true);a.setUint16(6,0x800,true);a.setUint16(12,33,true);a.setUint32(14,crc,true);a.setUint32(18,data.length,true);a.setUint32(22,data.length,true);a.setUint16(26,n.length,true);l.set(n,30);
  b.setUint32(0,0x02014b50,true);b.setUint16(4,20,true);b.setUint16(6,20,true);b.setUint16(8,0x800,true);b.setUint16(14,33,true);b.setUint32(16,crc,true);b.setUint32(20,data.length,true);b.setUint32(24,data.length,true);b.setUint16(28,n.length,true);b.setUint32(42,offset,true);c.set(n,46);
  records.push({l,data,c});offset+=l.length+data.length;centralSize+=c.length;
  if(offset+centralSize+22>limit||records.length>1000)throw new Error('Export is too large, reduce the selected pages.');
 }
 const out=new Uint8Array(offset+centralSize+22);let p=0;
 for(const {l,data} of records){out.set(l,p);p+=l.length;out.set(data,p);p+=data.length;}
 for(const {c} of records){out.set(c,p);p+=c.length;}
 const end=new DataView(out.buffer,p);end.setUint32(0,0x06054b50,true);end.setUint16(8,records.length,true);end.setUint16(10,records.length,true);end.setUint32(12,centralSize,true);end.setUint32(16,offset,true);return out;
}
function normalizeTexts(pages) {
 if(!Array.isArray(pages)||pages.length===0||pages.length>200) throw new Error('Choose 1–200 pages.');
 let sum=0;return pages.map((p,i)=>{const page=typeof p==='object'&&p!==null?Number(p.page??i+1):i+1,text=String(typeof p==='object'&&p!==null?p.text??'':p??'');sum+=text.length;if(sum>1000000||!Number.isSafeInteger(page)||page<1)throw new Error('Text export exceeds its limits.');return {page,text};});
}
export function textCsv(pages) {
 const cell=v=>{let s=String(v);if(/^[\s\uFEFF]*[=+\-@]/u.test(s)||/^[\t\r\n]/.test(s))s="'"+s;return '"'+s.replace(/"/g,'""')+'"';};
 return utf8.encode('\uFEFF"Page","Extracted text"\r\n'+normalizeTexts(pages).map(p=>cell(p.page)+','+cell(p.text)).join('\r\n')+'\r\n');
}
export function textDocx(pages) {
 const para=(s,bold=false)=>'<w:p><w:r>'+(bold?'<w:rPr><w:b/></w:rPr>':'')+'<w:t xml:space="preserve">'+xmlText(s)+'</w:t></w:r></w:p>';
 const body=normalizeTexts(pages).map(({page,text})=>para('Page '+page,true)+text.split(/\r?\n/).map(s=>para(s)).join('')).join('');
 const doc=docXml('<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>'+body+'<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr></w:body></w:document>');
 return storeZip([['[Content_Types].xml',contentTypes([],[['word/document.xml','application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml']])],['_rels/.rels',rels([['rId1','officeDocument','word/document.xml']])],['word/document.xml',doc]]);
}

// Standard blank slide master/layout and theme generated with python-pptx.
const slideMasterXml="<?xml version='1.0' encoding='UTF-8' standalone='yes'?>\n<p:sldMaster xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"><p:cSld><p:bg><p:bgRef idx=\"1001\"><a:schemeClr val=\"bg1\"/></p:bgRef></p:bg><p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr><p:sp><p:nvSpPr><p:cNvPr id=\"2\" name=\"Title Placeholder 1\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"title\"/></p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"457200\" y=\"274638\"/><a:ext cx=\"8229600\" cy=\"1143000\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr vert=\"horz\" lIns=\"91440\" tIns=\"45720\" rIns=\"91440\" bIns=\"45720\" rtlCol=\"0\" anchor=\"ctr\"><a:normAutofit/></a:bodyPr><a:lstStyle/><a:p><a:r><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>Click to edit Master title style</a:t></a:r><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp><p:sp><p:nvSpPr><p:cNvPr id=\"3\" name=\"Text Placeholder 2\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"body\" idx=\"1\"/></p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"457200\" y=\"1600200\"/><a:ext cx=\"8229600\" cy=\"4525963\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr vert=\"horz\" lIns=\"91440\" tIns=\"45720\" rIns=\"91440\" bIns=\"45720\" rtlCol=\"0\"><a:normAutofit/></a:bodyPr><a:lstStyle/><a:p><a:pPr lvl=\"0\"/><a:r><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>Click to edit Master text styles</a:t></a:r></a:p><a:p><a:pPr lvl=\"1\"/><a:r><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>Second level</a:t></a:r></a:p><a:p><a:pPr lvl=\"2\"/><a:r><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>Third level</a:t></a:r></a:p><a:p><a:pPr lvl=\"3\"/><a:r><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>Fourth level</a:t></a:r></a:p><a:p><a:pPr lvl=\"4\"/><a:r><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>Fifth level</a:t></a:r><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp><p:sp><p:nvSpPr><p:cNvPr id=\"4\" name=\"Date Placeholder 3\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"dt\" sz=\"half\" idx=\"2\"/></p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"457200\" y=\"6356350\"/><a:ext cx=\"2133600\" cy=\"365125\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr vert=\"horz\" lIns=\"91440\" tIns=\"45720\" rIns=\"91440\" bIns=\"45720\" rtlCol=\"0\" anchor=\"ctr\"/><a:lstStyle><a:lvl1pPr algn=\"l\"><a:defRPr sz=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"><a:tint val=\"75000\"/></a:schemeClr></a:solidFill></a:defRPr></a:lvl1pPr></a:lstStyle><a:p><a:fld id=\"{5BCAD085-E8A6-8845-BD4E-CB4CCA059FC4}\" type=\"datetimeFigureOut\"><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>1/27/13</a:t></a:fld><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp><p:sp><p:nvSpPr><p:cNvPr id=\"5\" name=\"Footer Placeholder 4\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"ftr\" sz=\"quarter\" idx=\"3\"/></p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"3124200\" y=\"6356350\"/><a:ext cx=\"2895600\" cy=\"365125\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr vert=\"horz\" lIns=\"91440\" tIns=\"45720\" rIns=\"91440\" bIns=\"45720\" rtlCol=\"0\" anchor=\"ctr\"/><a:lstStyle><a:lvl1pPr algn=\"ctr\"><a:defRPr sz=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"><a:tint val=\"75000\"/></a:schemeClr></a:solidFill></a:defRPr></a:lvl1pPr></a:lstStyle><a:p><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp><p:sp><p:nvSpPr><p:cNvPr id=\"6\" name=\"Slide Number Placeholder 5\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"sldNum\" sz=\"quarter\" idx=\"4\"/></p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x=\"6553200\" y=\"6356350\"/><a:ext cx=\"2133600\" cy=\"365125\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr vert=\"horz\" lIns=\"91440\" tIns=\"45720\" rIns=\"91440\" bIns=\"45720\" rtlCol=\"0\" anchor=\"ctr\"/><a:lstStyle><a:lvl1pPr algn=\"r\"><a:defRPr sz=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"><a:tint val=\"75000\"/></a:schemeClr></a:solidFill></a:defRPr></a:lvl1pPr></a:lstStyle><a:p><a:fld id=\"{C1FF6DA9-008F-8B48-92A6-B652298478BF}\" type=\"slidenum\"><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>\u2039#\u203a</a:t></a:fld><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp></p:spTree><p:extLst><p:ext uri=\"{BB962C8B-B14F-4D97-AF65-F5344CB8AC3E}\"><p14:creationId xmlns:p14=\"http://schemas.microsoft.com/office/powerpoint/2010/main\" val=\"2209977519\"/></p:ext></p:extLst></p:cSld><p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/><p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst><p:txStyles><p:titleStyle><a:lvl1pPr algn=\"ctr\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"0\"/></a:spcBef><a:buNone/><a:defRPr sz=\"4400\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mj-lt\"/><a:ea typeface=\"+mj-ea\"/><a:cs typeface=\"+mj-cs\"/></a:defRPr></a:lvl1pPr></p:titleStyle><p:bodyStyle><a:lvl1pPr marL=\"342900\" indent=\"-342900\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2022\"/><a:defRPr sz=\"3200\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl1pPr><a:lvl2pPr marL=\"742950\" indent=\"-285750\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2013\"/><a:defRPr sz=\"2800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl2pPr><a:lvl3pPr marL=\"1143000\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2022\"/><a:defRPr sz=\"2400\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl3pPr><a:lvl4pPr marL=\"1600200\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2013\"/><a:defRPr sz=\"2000\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl4pPr><a:lvl5pPr marL=\"2057400\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u00bb\"/><a:defRPr sz=\"2000\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl5pPr><a:lvl6pPr marL=\"2514600\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2022\"/><a:defRPr sz=\"2000\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl6pPr><a:lvl7pPr marL=\"2971800\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2022\"/><a:defRPr sz=\"2000\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl7pPr><a:lvl8pPr marL=\"3429000\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2022\"/><a:defRPr sz=\"2000\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl8pPr><a:lvl9pPr marL=\"3886200\" indent=\"-228600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:spcBef><a:spcPct val=\"20000\"/></a:spcBef><a:buFont typeface=\"Arial\"/><a:buChar char=\"\u2022\"/><a:defRPr sz=\"2000\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl9pPr></p:bodyStyle><p:otherStyle><a:defPPr><a:defRPr lang=\"en-US\"/></a:defPPr><a:lvl1pPr marL=\"0\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl1pPr><a:lvl2pPr marL=\"457200\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl2pPr><a:lvl3pPr marL=\"914400\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl3pPr><a:lvl4pPr marL=\"1371600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl4pPr><a:lvl5pPr marL=\"1828800\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl5pPr><a:lvl6pPr marL=\"2286000\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl6pPr><a:lvl7pPr marL=\"2743200\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl7pPr><a:lvl8pPr marL=\"3200400\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl8pPr><a:lvl9pPr marL=\"3657600\" algn=\"l\" defTabSz=\"457200\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl9pPr></p:otherStyle></p:txStyles></p:sldMaster>";
const slideLayoutXml="<?xml version='1.0' encoding='UTF-8' standalone='yes'?>\n<p:sldLayout xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" type=\"blank\" preserve=\"1\"><p:cSld name=\"Blank\"><p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr><p:sp><p:nvSpPr><p:cNvPr id=\"2\" name=\"Date Placeholder 1\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"dt\" sz=\"half\" idx=\"10\"/></p:nvPr></p:nvSpPr><p:spPr/><p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:fld id=\"{5BCAD085-E8A6-8845-BD4E-CB4CCA059FC4}\" type=\"datetimeFigureOut\"><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>1/27/13</a:t></a:fld><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp><p:sp><p:nvSpPr><p:cNvPr id=\"3\" name=\"Footer Placeholder 2\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"ftr\" sz=\"quarter\" idx=\"11\"/></p:nvPr></p:nvSpPr><p:spPr/><p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp><p:sp><p:nvSpPr><p:cNvPr id=\"4\" name=\"Slide Number Placeholder 3\"/><p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr><p:ph type=\"sldNum\" sz=\"quarter\" idx=\"12\"/></p:nvPr></p:nvSpPr><p:spPr/><p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:fld id=\"{C1FF6DA9-008F-8B48-92A6-B652298478BF}\" type=\"slidenum\"><a:rPr lang=\"en-US\" smtClean=\"0\"/><a:t>\u2039#\u203a</a:t></a:fld><a:endParaRPr lang=\"en-US\"/></a:p></p:txBody></p:sp></p:spTree><p:extLst><p:ext uri=\"{BB962C8B-B14F-4D97-AF65-F5344CB8AC3E}\"><p14:creationId xmlns:p14=\"http://schemas.microsoft.com/office/powerpoint/2010/main\" val=\"1212999818\"/></p:ext></p:extLst></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>";
const slideThemeXml="<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\r\n<a:theme xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" name=\"Office Theme\"><a:themeElements><a:clrScheme name=\"Office\"><a:dk1><a:sysClr val=\"windowText\" lastClr=\"000000\"/></a:dk1><a:lt1><a:sysClr val=\"window\" lastClr=\"FFFFFF\"/></a:lt1><a:dk2><a:srgbClr val=\"1F497D\"/></a:dk2><a:lt2><a:srgbClr val=\"EEECE1\"/></a:lt2><a:accent1><a:srgbClr val=\"4F81BD\"/></a:accent1><a:accent2><a:srgbClr val=\"C0504D\"/></a:accent2><a:accent3><a:srgbClr val=\"9BBB59\"/></a:accent3><a:accent4><a:srgbClr val=\"8064A2\"/></a:accent4><a:accent5><a:srgbClr val=\"4BACC6\"/></a:accent5><a:accent6><a:srgbClr val=\"F79646\"/></a:accent6><a:hlink><a:srgbClr val=\"0000FF\"/></a:hlink><a:folHlink><a:srgbClr val=\"800080\"/></a:folHlink></a:clrScheme><a:fontScheme name=\"Office\"><a:majorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/><a:font script=\"Jpan\" typeface=\"\uff2d\uff33 \uff30\u30b4\u30b7\u30c3\u30af\"/><a:font script=\"Hang\" typeface=\"\ub9d1\uc740 \uace0\ub515\"/><a:font script=\"Hans\" typeface=\"\u5b8b\u4f53\"/><a:font script=\"Hant\" typeface=\"\u65b0\u7d30\u660e\u9ad4\"/><a:font script=\"Arab\" typeface=\"Times New Roman\"/><a:font script=\"Hebr\" typeface=\"Times New Roman\"/><a:font script=\"Thai\" typeface=\"Angsana New\"/><a:font script=\"Ethi\" typeface=\"Nyala\"/><a:font script=\"Beng\" typeface=\"Vrinda\"/><a:font script=\"Gujr\" typeface=\"Shruti\"/><a:font script=\"Khmr\" typeface=\"MoolBoran\"/><a:font script=\"Knda\" typeface=\"Tunga\"/><a:font script=\"Guru\" typeface=\"Raavi\"/><a:font script=\"Cans\" typeface=\"Euphemia\"/><a:font script=\"Cher\" typeface=\"Plantagenet Cherokee\"/><a:font script=\"Yiii\" typeface=\"Microsoft Yi Baiti\"/><a:font script=\"Tibt\" typeface=\"Microsoft Himalaya\"/><a:font script=\"Thaa\" typeface=\"MV Boli\"/><a:font script=\"Deva\" typeface=\"Mangal\"/><a:font script=\"Telu\" typeface=\"Gautami\"/><a:font script=\"Taml\" typeface=\"Latha\"/><a:font script=\"Syrc\" typeface=\"Estrangelo Edessa\"/><a:font script=\"Orya\" typeface=\"Kalinga\"/><a:font script=\"Mlym\" typeface=\"Kartika\"/><a:font script=\"Laoo\" typeface=\"DokChampa\"/><a:font script=\"Sinh\" typeface=\"Iskoola Pota\"/><a:font script=\"Mong\" typeface=\"Mongolian Baiti\"/><a:font script=\"Viet\" typeface=\"Times New Roman\"/><a:font script=\"Uigh\" typeface=\"Microsoft Uighur\"/><a:font script=\"Geor\" typeface=\"Sylfaen\"/></a:majorFont><a:minorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/><a:font script=\"Jpan\" typeface=\"\uff2d\uff33 \uff30\u30b4\u30b7\u30c3\u30af\"/><a:font script=\"Hang\" typeface=\"\ub9d1\uc740 \uace0\ub515\"/><a:font script=\"Hans\" typeface=\"\u5b8b\u4f53\"/><a:font script=\"Hant\" typeface=\"\u65b0\u7d30\u660e\u9ad4\"/><a:font script=\"Arab\" typeface=\"Arial\"/><a:font script=\"Hebr\" typeface=\"Arial\"/><a:font script=\"Thai\" typeface=\"Cordia New\"/><a:font script=\"Ethi\" typeface=\"Nyala\"/><a:font script=\"Beng\" typeface=\"Vrinda\"/><a:font script=\"Gujr\" typeface=\"Shruti\"/><a:font script=\"Khmr\" typeface=\"DaunPenh\"/><a:font script=\"Knda\" typeface=\"Tunga\"/><a:font script=\"Guru\" typeface=\"Raavi\"/><a:font script=\"Cans\" typeface=\"Euphemia\"/><a:font script=\"Cher\" typeface=\"Plantagenet Cherokee\"/><a:font script=\"Yiii\" typeface=\"Microsoft Yi Baiti\"/><a:font script=\"Tibt\" typeface=\"Microsoft Himalaya\"/><a:font script=\"Thaa\" typeface=\"MV Boli\"/><a:font script=\"Deva\" typeface=\"Mangal\"/><a:font script=\"Telu\" typeface=\"Gautami\"/><a:font script=\"Taml\" typeface=\"Latha\"/><a:font script=\"Syrc\" typeface=\"Estrangelo Edessa\"/><a:font script=\"Orya\" typeface=\"Kalinga\"/><a:font script=\"Mlym\" typeface=\"Kartika\"/><a:font script=\"Laoo\" typeface=\"DokChampa\"/><a:font script=\"Sinh\" typeface=\"Iskoola Pota\"/><a:font script=\"Mong\" typeface=\"Mongolian Baiti\"/><a:font script=\"Viet\" typeface=\"Arial\"/><a:font script=\"Uigh\" typeface=\"Microsoft Uighur\"/><a:font script=\"Geor\" typeface=\"Sylfaen\"/></a:minorFont></a:fontScheme><a:fmtScheme name=\"Office\"><a:fillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:gradFill rotWithShape=\"1\"><a:gsLst><a:gs pos=\"0\"><a:schemeClr val=\"phClr\"><a:tint val=\"50000\"/><a:satMod val=\"300000\"/></a:schemeClr></a:gs><a:gs pos=\"35000\"><a:schemeClr val=\"phClr\"><a:tint val=\"37000\"/><a:satMod val=\"300000\"/></a:schemeClr></a:gs><a:gs pos=\"100000\"><a:schemeClr val=\"phClr\"><a:tint val=\"15000\"/><a:satMod val=\"350000\"/></a:schemeClr></a:gs></a:gsLst><a:lin ang=\"16200000\" scaled=\"1\"/></a:gradFill><a:gradFill rotWithShape=\"1\"><a:gsLst><a:gs pos=\"0\"><a:schemeClr val=\"phClr\"><a:tint val=\"100000\"/><a:shade val=\"100000\"/><a:satMod val=\"130000\"/></a:schemeClr></a:gs><a:gs pos=\"100000\"><a:schemeClr val=\"phClr\"><a:tint val=\"50000\"/><a:shade val=\"100000\"/><a:satMod val=\"350000\"/></a:schemeClr></a:gs></a:gsLst><a:lin ang=\"16200000\" scaled=\"0\"/></a:gradFill></a:fillStyleLst><a:lnStyleLst><a:ln w=\"9525\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"><a:shade val=\"95000\"/><a:satMod val=\"105000\"/></a:schemeClr></a:solidFill><a:prstDash val=\"solid\"/></a:ln><a:ln w=\"25400\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln><a:ln w=\"38100\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst><a:outerShdw blurRad=\"40000\" dist=\"20000\" dir=\"5400000\" rotWithShape=\"0\"><a:srgbClr val=\"000000\"><a:alpha val=\"38000\"/></a:srgbClr></a:outerShdw></a:effectLst></a:effectStyle><a:effectStyle><a:effectLst><a:outerShdw blurRad=\"40000\" dist=\"23000\" dir=\"5400000\" rotWithShape=\"0\"><a:srgbClr val=\"000000\"><a:alpha val=\"35000\"/></a:srgbClr></a:outerShdw></a:effectLst></a:effectStyle><a:effectStyle><a:effectLst><a:outerShdw blurRad=\"40000\" dist=\"23000\" dir=\"5400000\" rotWithShape=\"0\"><a:srgbClr val=\"000000\"><a:alpha val=\"35000\"/></a:srgbClr></a:outerShdw></a:effectLst><a:scene3d><a:camera prst=\"orthographicFront\"><a:rot lat=\"0\" lon=\"0\" rev=\"0\"/></a:camera><a:lightRig rig=\"threePt\" dir=\"t\"><a:rot lat=\"0\" lon=\"0\" rev=\"1200000\"/></a:lightRig></a:scene3d><a:sp3d><a:bevelT w=\"63500\" h=\"25400\"/></a:sp3d></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:gradFill rotWithShape=\"1\"><a:gsLst><a:gs pos=\"0\"><a:schemeClr val=\"phClr\"><a:tint val=\"40000\"/><a:satMod val=\"350000\"/></a:schemeClr></a:gs><a:gs pos=\"40000\"><a:schemeClr val=\"phClr\"><a:tint val=\"45000\"/><a:shade val=\"99000\"/><a:satMod val=\"350000\"/></a:schemeClr></a:gs><a:gs pos=\"100000\"><a:schemeClr val=\"phClr\"><a:shade val=\"20000\"/><a:satMod val=\"255000\"/></a:schemeClr></a:gs></a:gsLst><a:path path=\"circle\"><a:fillToRect l=\"50000\" t=\"-80000\" r=\"50000\" b=\"180000\"/></a:path></a:gradFill><a:gradFill rotWithShape=\"1\"><a:gsLst><a:gs pos=\"0\"><a:schemeClr val=\"phClr\"><a:tint val=\"80000\"/><a:satMod val=\"300000\"/></a:schemeClr></a:gs><a:gs pos=\"100000\"><a:schemeClr val=\"phClr\"><a:shade val=\"30000\"/><a:satMod val=\"200000\"/></a:schemeClr></a:gs></a:gsLst><a:path path=\"circle\"><a:fillToRect l=\"50000\" t=\"50000\" r=\"50000\" b=\"50000\"/></a:path></a:gradFill></a:bgFillStyleLst></a:fmtScheme></a:themeElements><a:objectDefaults><a:spDef><a:spPr/><a:bodyPr/><a:lstStyle/><a:style><a:lnRef idx=\"1\"><a:schemeClr val=\"accent1\"/></a:lnRef><a:fillRef idx=\"3\"><a:schemeClr val=\"accent1\"/></a:fillRef><a:effectRef idx=\"2\"><a:schemeClr val=\"accent1\"/></a:effectRef><a:fontRef idx=\"minor\"><a:schemeClr val=\"lt1\"/></a:fontRef></a:style></a:spDef><a:lnDef><a:spPr/><a:bodyPr/><a:lstStyle/><a:style><a:lnRef idx=\"2\"><a:schemeClr val=\"accent1\"/></a:lnRef><a:fillRef idx=\"0\"><a:schemeClr val=\"accent1\"/></a:fillRef><a:effectRef idx=\"1\"><a:schemeClr val=\"accent1\"/></a:effectRef><a:fontRef idx=\"minor\"><a:schemeClr val=\"tx1\"/></a:fontRef></a:style></a:lnDef></a:objectDefaults><a:extraClrSchemeLst/></a:theme>";
const pns=' xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"';
const ppType='application/vnd.openxmlformats-officedocument.presentationml.';
export function imagesPptx(images) {
 if(!Array.isArray(images)||images.length<1||images.length>100)throw new Error('Choose 1–100 page images.');
 let total=0;const slides=[],overrides=[],presentationIds=[],presentationRels=[['rId1','slideMaster','slideMasters/slideMaster1.xml']];
 const cx=12192000,cy=6858000;
 const grp='<p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>';
 for(let i=0;i<images.length;i++){
  const it=images[i],n=i+1,bytes=new Uint8Array(it.bytes),isPng=it.type==='image/png',isJpeg=it.type==='image/jpeg',w=Number(it.width),h=Number(it.height);
  total+=bytes.length;if(!Number.isFinite(w)||!Number.isFinite(h)||w<=0||h<=0||w>30000||h>30000||!bytes.length||total>90*1024*1024||(!isPng&&!isJpeg))throw new Error('Invalid or oversized page image.');
  if(isPng&&!(bytes[0]===137&&bytes[1]===80&&bytes[2]===78&&bytes[3]===71)||isJpeg&&!(bytes[0]===255&&bytes[1]===216))throw new Error('Page image type does not match its data.');
  const scale=Math.min(cx/w,cy/h),sw=Math.round(w*scale),sh=Math.round(h*scale),sx=Math.round((cx-sw)/2),sy=Math.round((cy-sh)/2),ext=isPng?'png':'jpeg',image='img'+n+'.'+ext;
  const pic='<p:pic><p:nvPicPr><p:cNvPr id="2" name="Page '+n+'"/><p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr><p:nvPr/></p:nvPicPr><p:blipFill><a:blip r:embed="rId2"/><a:stretch><a:fillRect/></a:stretch></p:blipFill><p:spPr><a:xfrm><a:off x="'+sx+'" y="'+sy+'"/><a:ext cx="'+sw+'" cy="'+sh+'"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr></p:pic>';
  const body=docXml('<p:sld'+pns+'><p:cSld><p:spTree>'+grp+pic+'</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>');
  slides.push(['ppt/slides/slide'+n+'.xml',body],['ppt/slides/_rels/slide'+n+'.xml.rels',rels([['rId1','slideLayout','../slideLayouts/slideLayout1.xml'],['rId2','image','../media/'+image]])],['ppt/media/'+image,bytes]);
  overrides.push(['ppt/slides/slide'+n+'.xml',ppType+'slide+xml']);presentationIds.push('<p:sldId id="'+(255+n)+'" r:id="rId'+(1+n)+'"/>');presentationRels.push(['rId'+(1+n),'slide','slides/slide'+n+'.xml']);
 }
 const pres=docXml('<p:presentation'+pns+'><p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst><p:sldIdLst>'+presentationIds.join('')+'</p:sldIdLst><p:sldSz cx="'+cx+'" cy="'+cy+'"/><p:notesSz cx="6858000" cy="9144000"/></p:presentation>');
 return storeZip([['[Content_Types].xml',contentTypes([['png','image/png'],['jpeg','image/jpeg']],[['ppt/presentation.xml',ppType+'presentation.main+xml'],['ppt/slideMasters/slideMaster1.xml',ppType+'slideMaster+xml'],['ppt/slideLayouts/slideLayout1.xml',ppType+'slideLayout+xml'],['ppt/theme/theme1.xml','application/vnd.openxmlformats-officedocument.theme+xml'],...overrides])],['_rels/.rels',rels([['rId1','officeDocument','ppt/presentation.xml']])],['ppt/presentation.xml',pres],['ppt/_rels/presentation.xml.rels',rels(presentationRels)],['ppt/slideMasters/slideMaster1.xml',slideMasterXml],['ppt/slideMasters/_rels/slideMaster1.xml.rels',rels([['rId1','slideLayout','../slideLayouts/slideLayout1.xml'],['rId2','theme','../theme/theme1.xml']])],['ppt/slideLayouts/slideLayout1.xml',slideLayoutXml],['ppt/slideLayouts/_rels/slideLayout1.xml.rels',rels([['rId1','slideMaster','../slideMasters/slideMaster1.xml']])],['ppt/theme/theme1.xml',slideThemeXml],...slides]);
}
