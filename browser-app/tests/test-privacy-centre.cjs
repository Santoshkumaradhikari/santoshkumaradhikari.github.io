'use strict';
const assert=require('node:assert/strict'), fs=require('node:fs'), path=require('node:path'), vm=require('node:vm');
const root=path.resolve(__dirname,'..');
const panel=fs.readFileSync(path.join(root,'gecko-preview/app/src/main/assets/ui/panel.html'),'utf8');
const java=fs.readFileSync(path.join(root,'gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java'),'utf8');
let count=0;function eq(a,b){assert.deepEqual(a,b);count++}function ok(a){assert.ok(a);count++}
const entries=[...panel.matchAll(/data-protection="([^"]+)" data-value="([^"]*)"/g)].map(x=>({dataset:{protection:x[1],value:x[2]},textContent:''}));
eq(entries.length,81);eq((panel.match(/data-privacy-group>/g)||[]).length,7);
let rows=[{textContent:'Camera permissions'},{textContent:'DNS'}];
let group={querySelectorAll:()=>rows,open:false};
const inputs=['block_camera','block_mic','block_location','secure_regular','https_only','fingerprint_guard'].map(k=>({dataset:{set:k}}));
const nodes=new Map(),listeners={},calls=[];
const el=id=>{if(!nodes.has(id)) nodes.set(id,{id,dataset:{},value:'',innerHTML:'',textContent:'',addEventListener(){},classList:{add(){},remove(){},toggle(){}},querySelectorAll(){return []}});return nodes.get(id)};
const status={level:3,set:{block_3p:true,https_first:true,js:true,save_history:true},lists:{items:[]},privacyDns:'default',dnsStatus:'Engine default; not measured',fingerprintStatus:'Engine default; not measured'};
const document={body:el('body'),getElementById:el,querySelector(){return null},querySelectorAll(s){return s==='[data-protection]'?entries:s==='[data-privacy-group]'?[group]:s==='[data-set]'?inputs:[]},addEventListener(k,f){(listeners[k]??=[]).push(f)}};
const window={addEventListener(){},NB:{state:()=>JSON.stringify(status),set(k,v){calls.push([k,v]);status.set[k]=v},setPrivacyDns(k){calls.push(['dns',k]);status.privacyDns=k;status.dnsStatus='Engine reports encrypted DNS only; leak test required'}}};
const context=vm.createContext({window,document,setTimeout(){},setInterval(){}});
vm.runInContext(panel.match(/<script>([\s\S]*?)<\/script>/)[1],context);
window.UI.show('settings');eq(el('privacyLevelStatus').textContent,'Maximum');eq(el('privacyCookieStatus').textContent,'On (configured)');eq(el('privacyHttpsStatus').textContent,'HTTPS-first');
ok(entries.filter(e=>e.dataset.protection==='planned').every(e=>e.textContent.includes('Not implemented')));
ok(entries.filter(e=>e.dataset.protection==='verify').every(e=>e.textContent==='Needs verification'));
for(const i of inputs){i.checked=true;listeners.change.forEach(f=>f({target:i}));eq(calls.at(-1),[i.dataset.set,true]);}
eq(el('privacyHttpsStatus').textContent,'HTTPS-only requested');
const dns={id:'privacyDns',dataset:{},value:'quad9'};listeners.change.forEach(f=>f({target:dns}));
eq(calls.at(-1),['dns','quad9']);ok(el('dnsReadback').textContent.includes('Applying'));
window.UI.refresh();ok(el('dnsReadback').textContent.includes('leak test required'));
el('privacyFilter').value='dns';vm.runInContext('filterPrivacyCatalogue()',context);eq(rows.map(r=>!!r.hidden),[true,false]);eq(group.open,true);eq(el('privacyMatches').textContent,'1 protections');
el('privacyFilter').value='missing';vm.runInContext('filterPrivacyCatalogue()',context);ok(group.hidden);
el('privacyFilter').value='';vm.runInContext('filterPrivacyCatalogue()',context);eq(rows.map(r=>!!r.hidden),[false,false]);
for(const key of inputs.map(e=>e.dataset.set)){ok(java.includes('"'+key+'"'));}
ok(java.includes('GeckoRuntimeSettings.HTTPS_ONLY : GeckoRuntimeSettings.ALLOW_ALL'));
ok(java.includes('if (on("https_only", false)) { toast'));
ok(java.includes('&& !on("https_only", false)'));
ok(java.includes('on("secure_regular", false) || cur != null && cur.priv'));
ok(java.includes('for (String p : perms) if (blockedAndroidPermission(p))'));
ok(java.includes('PrivacyEngineOptions.blocksMedia(v, a'));
ok(java.includes('p.permission == PERMISSION_GEOLOCATION && on("block_location", false)'));
console.log(count+' privacy centre UI and source contract checks passed.');
