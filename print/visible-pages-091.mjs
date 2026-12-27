import {boundedBytes,outputBudget} from './safety-091.mjs';
/** Visible-only export deliberately takes rendered lossless PNGs, never source PDF objects. */
export async function createVisiblePageCopy({pages,totalPages,renderPage,createImagePdf,guard=()=>{},progress=()=>{}}){
 if(!Number.isInteger(totalPages)||totalPages<1||!Array.isArray(pages)||pages.length<1||pages.length>20||new Set(pages).size!==pages.length||pages.some(n=>!Number.isInteger(n)||n<1||n>totalPages))throw Error('Choose 1–20 distinct available pages.');
 const images=[];let total=0;
 for(let i=0;i<pages.length;i++){
  guard();progress(i+1,pages.length);
  const item=await renderPage(pages[i]);guard();
  if(!item||item.type!=='image/png'||!(item.bytes instanceof Uint8Array)||!item.bytes.length)throw Error('Visible-only export requires fresh lossless page images.');
  total=outputBudget(total,item.bytes.length);images.push(item);
 }
 const result=await createImagePdf(images);guard();return boundedBytes(result);
}
