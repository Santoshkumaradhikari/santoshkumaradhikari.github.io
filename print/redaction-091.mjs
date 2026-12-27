/** Irreversible selected-region raster copy; never draw an overlay onto source PDF bytes. */
export const REDACTION_MAX_PAGES=20,REDACTION_MAX_REGIONS=128;
export function normalizeRedactions(regions,totalPages){
 if(!Number.isInteger(totalPages)||totalPages<1||totalPages>REDACTION_MAX_PAGES)throw Error('Choose a document with 1–20 pages for redaction.');
 if(!Array.isArray(regions)||!regions.length||regions.length>REDACTION_MAX_REGIONS)throw Error('Mark between 1 and 128 regions to remove.');
 return regions.map(r=>{
  if(!r||!['page','x','y','width','height'].every(k=>typeof r[k]==='number'&&Number.isFinite(r[k])))throw Error('Invalid redaction region.');
  const {page,x,y,width,height}=r;
  if(!Number.isInteger(page)||page<1||page>totalPages||x<0||y<0||x>=1||y>=1||width<.002||height<.002||x+width>1+1e-9||y+height>1+1e-9)throw Error('Redaction region must be inside the displayed page and at least 0.2% of its width and height.');
  return {page,x,y,width:Math.min(width,1-x),height:Math.min(height,1-y)};
 });
}
/** Outward pixel rounding + guard pixel margin ensures no partial-edge pixels remain. */
export function pixelRedaction(rect,width,height,pad=2){
 if(!Number.isInteger(width)||!Number.isInteger(height)||width<1||height<1||width*height>6_500_000)throw Error('Unsafe redaction raster dimensions.');
 const x=Math.max(0,Math.floor(rect.x*width)-pad),y=Math.max(0,Math.floor(rect.y*height)-pad),right=Math.min(width,Math.ceil((rect.x+rect.width)*width)+pad),bottom=Math.min(height,Math.ceil((rect.y+rect.height)*height)+pad);
 return {x,y,width:right-x,height:bottom-y};
}
export function burnRedactions(ctx,width,height,regions){
 if(!ctx)throw Error('Local redaction canvas is unavailable.');
 ctx.save();try{
  ctx.setTransform(1,0,0,1,0,0);ctx.globalAlpha=1;ctx.globalCompositeOperation='source-over';ctx.filter='none';ctx.shadowColor='transparent';ctx.fillStyle='#000000';
  for(const r of regions){const bounds=pixelRedaction(r,width,height);ctx.fillRect(bounds.x,bounds.y,bounds.width,bounds.height);}
 }finally{ctx.restore();}
}
/** No original PDF catalog, source streams, metadata, links or attachments enter output.
 * All pages are rendered afresh; redactions are burned into encoder input pixels.
 * renderPage must encode a new lossless PNG after replacing regions. */
export async function createRedactedCopy({totalPages,regions,renderPage,createImagePdf,guard=()=>{},progress=()=>{}}){
 const marks=normalizeRedactions(regions,totalPages),images=[];let total=0;
 for(let page=1;page<=totalPages;page++){
  guard();progress(page,totalPages);
  const item=await renderPage(page,marks.filter(r=>r.page===page));guard();
  if(!item||item.type!=='image/png'||!(item.bytes instanceof Uint8Array)||!item.bytes.length)throw Error('Redaction must use a fresh lossless page image.');
  total+=item.bytes.length;if(total>98*1024*1024)throw Error('Redacted copy exceeds safe output budget. Open a smaller PDF.');
  images.push(item);
 }
 const output=await createImagePdf(images);guard();if(!(output instanceof Uint8Array)||!output.length||output.length>100*1024*1024)throw Error('Redacted output exceeds 100 MiB or is invalid.');
 return output;
}
