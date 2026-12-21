'use strict';
const assert=require('node:assert/strict'), fs=require('node:fs'), path=require('node:path'), vm=require('node:vm');
const root=path.resolve(__dirname,'..');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
const panel=read('gecko-preview/app/src/main/assets/ui/panel.html'), base=read('app/assets/ui/panel.html');
const java=read('gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko/Shields.java');
const sources=[...java.split('public static final String[][] LISTS = {')[1].split('};')[0].matchAll(/\{"([^"]+)"/g)].map(m=>m[1]);
let count=0;const eq=(a,b)=>{assert.deepEqual(a,b);count++};const ok=a=>{assert.ok(a);count++};
const settings=s=>s.split('<section class="view solid" id="settings">')[1].split('</section>')[0];
const keys=s=>[...settings(s).matchAll(/data-set="([^"]+)"/g)].map(m=>m[1]).sort();
eq(keys(panel),keys(base).concat(["block_camera","block_mic","block_location","secure_regular","https_only","fingerprint_guard","strict_privacy","hardware_lockdown","extreme_fingerprint","tor_private","amp_redirect","debounce","forget_all","allow_fb","allow_x","allow_linkedin","adblock_only"]).sort());eq(sources.length,34);
const levels=[...panel.matchAll(/<button[^>]*data-level="([0-6])"[^>]*>/g)].map(m=>({dataset:{level:m[1]},attrs:{},setAttribute(k,v){this.attrs[k]=v}}));
eq(levels.map(b=>+b.dataset.level).sort((a,b)=>a-b),[0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,6]);
const inputs=keys(panel).map(k=>({dataset:{set:k}}));
const calls=[], listeners={}, nodes=new Map();
const el=id=>{if(!nodes.has(id)) nodes.set(id,{id,innerHTML:'',dataset:{},addEventListener(){},classList:{add(){},remove(){},toggle(){}},setAttribute(){},querySelectorAll(){return []}});return nodes.get(id);};
const library=el('lists'), groups=()=>[...library.innerHTML.matchAll(/<details class="filter-group" data-filter-tier="([^"]+)"([^>]*)>([\s\S]*?)<\/details>/g)];
let open=['0','2'];library.querySelectorAll=s=>s==='details[open]'?open.map(i=>({dataset:{filterTier:i}})):[];
const state={level:1,home:false,siteOn:true,set:{https_first:true,block_3p:true},lists:{items:sources.map((id,i)=>({id,name:id,lic:'Test',has:i<10,previous:i===0,held:i===1,size:123,at:1})),builtin:30,total:50}};
const document={body:el('body'),getElementById:el,querySelector(){return null},querySelectorAll(s){return s==='[data-level]'?levels:s==='[data-set]'?inputs:[]},addEventListener(k,f){(listeners[k]??=[]).push(f)}};
const window={addEventListener(){},NB:{state:()=>JSON.stringify(state),setLevel(n){calls.push(['level',n]);state.level=n},set(k,v){calls.push(['set',k,v]);state.set[k]=v},downloadList(id){calls.push(['download',id])},removeList(id){calls.push(['remove',id])},rollback(id){calls.push(['rollback',id])}}};
vm.runInNewContext(panel.match(/<script>([\s\S]*?)<\/script>/)[1],{window,document,setTimeout(){},setInterval(){}});
window.UI.show('settings');
for(let i=0;i<7;i++){
 const b=levels.find(b=>+b.dataset.level===i);
 listeners.click.forEach(f=>f({target:{closest:s=>s==='[data-level]'?b:null}}));
 ok(el('levelTitle').textContent.startsWith(i+' · '));ok(el('levelDescription').textContent.length>30);ok(el('levelRisk').textContent.length>20);
 eq(levels.filter(b=>b.attrs['aria-pressed']==='true').map(b=>+b.dataset.level),levels.filter(b=>+b.dataset.level===i).map(b=>+b.dataset.level));
}
eq(calls,[0,1,2,3,4,5,6].map(i=>['level',i]));
eq(groups().map(m=>[m[1],[...m[3].matchAll(/data-dl="/g)].length]),[['0',10],['1',8],['2',10],['3',6]]);
eq(groups().filter(m=>m[2].includes('open')).map(m=>m[1]),['0','2']);
eq([...library.innerHTML.matchAll(/data-dl="([^"]+)"/g)].map(m=>m[1]).sort(),[...sources].sort());
for(const [selector,key,id,expected] of [['[data-dl]','dl','trackerdb','download'],['[data-rm]','rm','easylist','remove'],['[data-rollback]','rollback','easylist','rollback']]){
 ok(library.innerHTML.includes('data-'+key+'="'+id+'"'));
 const b={dataset:{[key]:id}};
 listeners.click.forEach(f=>f({target:{closest:s=>s===selector?b:null}}));
 eq(calls.at(-1),[expected,id]);
}
window.UI.refresh();eq(groups().filter(m=>m[2].includes('open')).map(m=>m[1]),['0','2']);
const input=inputs.find(i=>i.dataset.set==='https_first');eq(input.checked,true);input.checked=false;listeners.change.forEach(f=>f({target:input}));eq(calls.at(-1),['set','https_first',false]);
state.lists.items.push({id:'future',name:'Future & <source>',lic:'Test',has:false});window.UI.refresh();
ok(library.innerHTML.includes('Other filter sources'));ok(library.innerHTML.includes('Future &amp; &lt;source&gt;'));ok(library.innerHTML.includes('data-dl="future"'));
state.lists.items=[];window.UI.refresh();ok(library.innerHTML.includes('status is unavailable'));
console.log(count+' privacy grouping checks passed (generated HTML + mocked Android bridge).');
