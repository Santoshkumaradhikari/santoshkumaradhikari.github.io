'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const root = path.resolve(__dirname, '..');
let checked = 0;
function eq(actual, expected) { assert.deepEqual(actual, expected); checked++; }

for (const file of ['app/assets/ui/panel.html', 'gecko-preview/app/src/main/assets/ui/panel.html']) {
  const panel = fs.readFileSync(path.join(root,file),'utf8');
  const html = panel.match(/<div class="card" id="menuAdControls">([\s\S]*?)\n  <\/div>/)[1];
  eq([...html.matchAll(/data-set="([^"]+)"/g)].map(m=>m[1]),['yt_ads_enabled','netflix_mute']);
  eq([...html.matchAll(/data-level="([^"]+)"/g)].map(m=>m[1]),['6','0']);
  const listeners = {}, ids = new Map(), writes = [];
  let prefs = { home:false, level:1, siteOn:true, set:{yt_ads_enabled:true, yt_skip:false, netflix_mute:true, yt_sponsors:false} };
  const get = id => {
    if (!ids.has(id)) ids.set(id,{ id, dataset:{}, addEventListener(){}, classList:{add(){},remove(){},toggle(){}}, setAttribute(k,v){this[k]=v;} });
    return ids.get(id);
  };
  const yt = get('yt'); yt.dataset.set = 'yt_ads_enabled';
  const nf = get('nf'); nf.dataset.set = 'netflix_mute';
  const max = get('max'); max.dataset.level = '6';
  const off = get('off'); off.dataset.level = '0';
  get('menuAdControls').querySelectorAll = () => [yt,nf];
  const document = {
    body:get('body'), getElementById:get, querySelector(){return null;},
    addEventListener(k,f){ (listeners[k] ??= []).push(f); },
    querySelectorAll(s){return s==='[data-level]'?[max,off]:[];}
  };
  const window = {addEventListener(){}, NB:{state:()=>JSON.stringify(prefs),
    set(k,v){writes.push([k,v]); prefs.set[k]=v;},
    setLevel(n){writes.push(['level',n]);prefs.level=n;}
  }};
  vm.runInNewContext(panel.match(/<script>([\s\S]*?)<\/script>/)[1],{document,window,setTimeout(){},setInterval(){}});
  const tap = el => listeners.click.forEach(f=>f({target:{closest:s=>s==='[data-level]'?el:null}}));
  const change = (el,value) => { el.checked=value; listeners.change.forEach(f=>f({target:el})); };
  window.UI.show('menu');
  eq([yt.checked,nf.checked],[true,true]);
  change(yt,false); window.UI.show('menu');
  eq(writes.shift(),['yt_ads_enabled',false]); eq([yt.checked,nf.checked],[false,true]);
  eq(prefs.set.yt_skip,false); eq(prefs.set.yt_sponsors,false);
  change(nf,false); change(yt,true); window.UI.show('menu');
  eq(writes.splice(0),[['netflix_mute',false],['yt_ads_enabled',true]]); eq([yt.checked,nf.checked],[true,false]);
  tap(max); eq(writes.shift(),['level',6]); eq(max['aria-pressed'],'true'); eq(off['aria-pressed'],'false');
  eq(/Pro Max|Lockdown/.test(get('menuAdStatus').textContent),true);
  tap(off); eq(writes.shift(),['level',0]); eq(off['aria-pressed'],'true');
  eq(/Shields are off/.test(get('menuAdStatus').textContent),true);
  prefs.level=6; prefs.pausedHere=true; window.UI.show('menu');
  eq(/paused or off/.test(get('menuAdStatus').textContent),true);
  eq([yt.checked,nf.checked],[true,false]); eq(writes,[]);
}
for (const [edition,base] of [['BrowserActivity','src/np/com/santoshkumaradhikari/browser'],['GeckoBrowserActivity','gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko']]) {
  const src=fs.readFileSync(path.join(root,base,edition+'.java'),'utf8');
  const keys=src.match(/String\[\] keys = \{("strip_tracking"[\s\S]*?)\};/)[1].match(/"[^"]+"/g);
  const defs=src.match(/boolean\[\] defs = \{([^}]+)\};/)[1].replace(/on\("save_history", true\)/g,'hist').split(',').map(s=>s.trim());
  eq(keys.length,defs.length);
  eq(defs[keys.indexOf('"yt_ads_enabled"')],'true');
  eq(defs[keys.indexOf('"yt_sponsors"')],'false');
  eq(/boolean cards = youtubeAds &&/.test(src),true);
  eq(/boolean skip = youtubeAds &&/.test(src),true);
  eq(/"netflix.com"\) \? shields && on\("netflix_mute", true\) : youtubeAds && on\("yt_mute", true\)/.test(src),true);
  eq(src.split('!on("yt_ads_enabled", true)').length-1,2);
  eq(/if \("yt_ads_enabled".equals\(key\) \|\| "netflix_mute".equals\(key\)/.test(src),true);
}
console.log(checked+' Ad Controls checks passed (mocked Android bridge and source contracts).');
