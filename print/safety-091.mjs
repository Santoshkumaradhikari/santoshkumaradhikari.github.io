export const MAX_BYTES=100*1024*1024;
export const MAX_INPUT_PAGES=1000;
/** Fail closed when permission extraction is unavailable. */
export function pdfPermissions(permissions,flags){
 const has=f=>permissions===null||Boolean(f!==undefined&&(permissions?.includes?.(f)||permissions?.has?.(f)));
 return {allowPrint:has(flags.PRINT)||has(flags.PRINT_HIGH_QUALITY),highQuality:has(flags.PRINT_HIGH_QUALITY),allowCopy:has(flags.COPY),editAllowed:has(flags.MODIFY_CONTENTS)};
}
export function authorize(s,op){
 if(!s)throw Error('Open a document first.');
 if(op==='print'&&s.allowPrint===false)throw Error('This PDF does not permit printing.');
 if(['imageExport','copy','edit','compress','saveLayout'].includes(op)&&s.allowCopy===false)throw Error('This PDF restricts copying or extraction.');
 if(['imageExport','compress','saveLayout'].includes(op)&&(s.allowPrint===false||s.highQuality===false))throw Error('This PDF restricts high-quality print/export.');
 if(['edit','compress'].includes(op)&&s.editAllowed===false)throw Error('This PDF restricts editing.');
 if(['edit','compress','saveLayout'].includes(op)&&s.signed)throw Error('Digitally signed PDFs cannot be rewritten. Save the exact original or print it as an explicitly permitted visual copy.');
 if(['compress','saveLayout'].includes(op)&&s.hasForms)throw Error('This document contains form fields. Save the original to retain interactive fields; transformed export is blocked.');
 return true;
}
export function boundedBytes(bytes,max=MAX_BYTES){
 if(!(bytes instanceof Uint8Array)||bytes.length<1||bytes.length>max)throw Error('Output exceeds 100 MiB or is empty. Choose fewer pages or compact quality.');
 return bytes;
}
export function outputBudget(total,next,limit=MAX_BYTES-2*1024*1024){
 if(!Number.isSafeInteger(total)||!Number.isSafeInteger(next)||total<0||next<0||total+next>limit)throw Error('Output exceeds the safe 100 MiB budget. Choose fewer pages or compact quality.');
 return total+next;
}
/** Inspect the loaded PDF object graph for signature-related dictionaries, including
 * indirect objects and inline fields. Conservatively block unsigned signature fields too. */
export function inspectPdf(lib,doc){
 const name=k=>lib.PDFName.of(k),seen=new Set(),stack=[doc.catalog,...doc.context.enumerateIndirectObjects().map(([,v])=>v)];
 let signed=false,hasForms=false,visited=0;
 while(stack.length){
  const node=stack.pop();if(!node||seen.has(node))continue;seen.add(node);
  if(++visited>250000)throw Error('PDF object graph exceeds the safe inspection limit.');
  if(node instanceof lib.PDFDict){
   if(node.get(name('FT'))?.toString()==='/Sig'||node.get(name('Type'))?.toString()==='/Sig'||node.has(name('ByteRange'))||node.has(name('DocMDP')))signed=true;
   for(const [,value] of node.entries()){if(value instanceof lib.PDFDict||value instanceof lib.PDFArray)stack.push(value);}
  }else if(node instanceof lib.PDFArray){for(let i=0;i<node.size();i++){const v=node.get(i);if(v instanceof lib.PDFDict||v instanceof lib.PDFArray)stack.push(v);}}
 }
 const a=doc.catalog.get(name('AcroForm'));if(a){const dict=doc.context.lookup(a);if(dict instanceof lib.PDFDict){const fields=doc.context.lookup(dict.get(name('Fields')));hasForms=Boolean(fields instanceof lib.PDFArray&&fields.size()>0)||dict.has(name('XFA'));}else hasForms=true;}
 return {signed,hasForms};
}
export function requireSafeTransform(lib,doc,{forms=false}={}){
 const info=inspectPdf(lib,doc);
 if(info.signed)throw Error('This PDF has a digital signature or signature field. Keep the original.');
 if(!forms&&info.hasForms)throw Error('This PDF contains interactive forms. Transforming or selecting pages would lose fields.');
 return info;
}
/** Convert point within rotated display rectangle to a position relative to unrotated CropBox. */
export function displayToCrop(u,v,width,height,rotation){
 if(![u,v,width,height].every(Number.isFinite)||u<0||u>1||v<0||v>1||width<=0||height<=0)throw Error('Invalid page position.');
 switch(((rotation%360)+360)%360){
 case 0:return {x:u*width,y:(1-v)*height};
 case 90:return {x:v*width,y:u*height};
 case 180:return{x:(1-u)*width,y:v*height};
 case 270:return{x:(1-v)*width,y:(1-u)*height};
 default:throw Error('Unsupported rotation.');
 }
}
