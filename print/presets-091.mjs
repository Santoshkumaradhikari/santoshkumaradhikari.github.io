/** Only layout preferences; no documents, filenames, or page ranges. */
const base={paper:'A4',paperW:210,paperH:297,orientation:'auto',mode:'size',scaling:'shrink',scale:100,tileScale:150,overlap:5,nup:2,margin:10,dpi:150,qualityMode:'auto',gray:false,borders:false};
export const PRESETS=Object.freeze({
 everyday:base,
 precision:{...base,orientation:'portrait',scaling:'actual',margin:0,dpi:300},
 inkSaver:{...base,gray:true,dpi:100,mode:'multiple',nup:2,borders:true},
 booklet:{...base,mode:'booklet',orientation:'landscape',margin:5,dpi:300},
 photo:{...base,paper:'Custom',paperW:100,paperH:150,scaling:'fit',margin:3,dpi:300},
 poster:{...base,mode:'poster',tileScale:200,overlap:8,dpi:200}
});
const enums={paper:['A3','A4','A5','A6','B5','Letter','Legal','Tabloid','Custom'],orientation:['auto','portrait','landscape'],mode:['size','multiple','booklet','poster'],scaling:['shrink','fit','actual','custom'],qualityMode:['auto','raster'],dpi:[100,150,200,300,600],nup:[2,4,6,9]};
const ranges={paperW:[40,600],paperH:[40,600],scale:[10,400],tileScale:[100,300],overlap:[0,20],margin:[0,30]};
export function cleanPreset(raw){
 const p={...base};if(!raw||typeof raw!=='object')return p;
 for(const [key,allowed] of Object.entries(enums))if(allowed.includes(raw[key]))p[key]=raw[key];
 for(const [key,[lo,hi]] of Object.entries(ranges))if(typeof raw[key]==='number'&&Number.isFinite(raw[key]))p[key]=Math.min(hi,Math.max(lo,raw[key]));
 for(const key of ['gray','borders'])if(typeof raw[key]==='boolean')p[key]=raw[key];
 return p;
}
export function storePreset(storage,raw){try{storage.setItem('nepal-print-layout-v1',JSON.stringify(cleanPreset(raw)));return true;}catch{return false;}}
export function loadPreset(storage){try{const data=storage.getItem('nepal-print-layout-v1');return data?cleanPreset(JSON.parse(data)):null;}catch{return null;}}
export function forgetPreset(storage){try{storage.removeItem('nepal-print-layout-v1');return true;}catch{return false;}}
