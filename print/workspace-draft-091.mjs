// Unsaved derived outputs only. No input document is copied unless the user opts in.
// This storage is not a vault; on a hosted website the whole origin can read it.
const DB='nepal-print-output-recovery-v1', STORE='drafts';
export const LIMIT=100*1024*1024, TOTAL=200*1024*1024, COUNT=3;
export function draftFits(rows,size){
 return Number.isSafeInteger(size)&&size>0&&size<=LIMIT&&rows.length<COUNT&&rows.reduce((n,r)=>n+r.size,0)+size<=TOTAL;
}
const response=req=>new Promise((resolve,reject)=>{req.onsuccess=()=>resolve(req.result);req.onerror=()=>reject(req.error||Error('Recovery storage unavailable.'));});
async function transaction(mode,fn){
 if(!globalThis.indexedDB)throw Error('This browser has no local recovery storage.');
 const req=indexedDB.open(DB,1);req.onupgradeneeded=()=>req.result.createObjectStore(STORE,{keyPath:'id'});
 const db=await response(req);
 try{
  const tx=db.transaction(STORE,mode),done=new Promise((resolve,reject)=>{tx.oncomplete=resolve;tx.onabort=()=>reject(tx.error||Error('Recovery storage write aborted.'));tx.onerror=()=>reject(tx.error||Error('Recovery storage operation failed.'));});
  let result;try{result=await fn(tx.objectStore(STORE));}catch(e){try{tx.abort()}catch{};await done.catch(()=>{});throw e;}
  await done;return result;
 }finally{db.close();}
}
export const listDrafts=async()=> (await transaction('readonly',s=>response(s.getAll()))).sort((a,b)=>b.date-a.date);
export async function stageDraft(file){
 if(!(file instanceof Blob)||file.type!=='application/pdf')throw Error('Choose a PDF recovery copy.');
 return transaction('readwrite',async s=>{
  const rows=await response(s.getAll());if(!draftFits(rows,file.size))throw Error('Recovery storage full (3 copies / 200 MiB). Export or discard older recovery copies first.');
  const row={id:crypto.randomUUID(),date:Date.now(),name:String(file.name||'Recovered document.pdf').slice(0,180),size:file.size,blob:file};
  await response(s.add(row));return row;
 });
}
export const discardDraft=id=>transaction('readwrite',s=>response(s.delete(id)));
export const clearDrafts=()=>transaction('readwrite',s=>response(s.clear()));
