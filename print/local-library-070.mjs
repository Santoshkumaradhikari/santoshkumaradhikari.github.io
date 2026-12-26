// Explicit device-local copies only; no background persistence or sync.
export const LIBRARY_LIMIT=200*1024*1024,LIBRARY_COUNT=20;
const DB='nepal-print-local-files-v1',STORE='files';
export const libraryFits=(rows,size)=>Number.isSafeInteger(size)&&size>0&&size<=100*1024*1024&&rows.length<LIBRARY_COUNT&&rows.reduce((n,r)=>n+r.size,0)+size<=LIBRARY_LIMIT;
const response=req=>new Promise((resolve,reject)=>{req.onsuccess=()=>resolve(req.result);req.onerror=()=>reject(req.error||Error('Local storage unavailable.'));});
async function openDb(){
 if(!globalThis.indexedDB)throw Error('Private device storage is unavailable in this browser.');
 const req=indexedDB.open(DB,1);req.onupgradeneeded=()=>{if(!req.result.objectStoreNames.contains(STORE))req.result.createObjectStore(STORE,{keyPath:'id'});};return response(req);
}
async function transact(mode,fn){
 const db=await openDb();
 try{
  const tx=db.transaction(STORE,mode),done=new Promise((resolve,reject)=>{tx.oncomplete=resolve;tx.onabort=()=>reject(tx.error||Error('Local storage operation aborted.'));tx.onerror=()=>reject(tx.error||Error('Local storage operation failed.'));});
  let result;
  try{result=await fn(tx.objectStore(STORE));}catch(e){try{tx.abort()}catch{};await done.catch(()=>{});throw e;}
  await done;return result;
 }finally{db.close();}
}
export async function listLocalFiles(){
 const items=await transact('readonly',store=>response(store.getAll()));
 return items.sort((a,b)=>b.date-a.date);
}
export async function keepLocalFile(file){
 if(!file||!(file instanceof Blob))throw Error('Open a local file first.');
 return transact('readwrite',async store=>{
  const rows=await response(store.getAll());
  if(!libraryFits(rows,file.size))throw Error('Local library is full (20 files / 200 MiB). Remove saved copies first.');
  const id=globalThis.crypto?.randomUUID?.()||Date.now()+'-'+Math.random().toString(36).slice(2);
  const value={id,name:String(file.name||'Document').slice(0,180),type:file.type||'application/octet-stream',size:file.size,date:Date.now(),blob:file};
  await response(store.add(value));return value;
 });
}
export const removeLocalFile=id=>transact('readwrite',store=>response(store.delete(id)));
export const clearLocalFiles=()=>transact('readwrite',store=>response(store.clear()));
