const fs=require("node:fs"),assert=require("node:assert/strict"),vm=require("node:vm");
const read=p=>fs.readFileSync(__dirname+"/../app/src/main/"+p,"utf8");
const ui=read("assets/ui/panel.html"),java=read("java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java");
for(const m of ui.matchAll(/<script[^>]*>([\s\S]*?)<\/script>/gi)) new vm.Script(m[1]);
const keys=java.match(/String\[\] keys = \{("strip_tracking"[\s\S]*?)\};/)[1].replaceAll('"','').split(/,\s*/);
const defs=java.match(/boolean\[\] defs = \{(true, false, true,[\s\S]*?)\};/)[1].split(/,\s*/);
assert.equal(keys.length,defs.length);
assert.equal(new Set(keys).size,keys.length);
for(const k of keys.slice(-9).concat(["cast_controls","https_only"])){
 assert.equal(defs[keys.indexOf(k)],"true");
 assert(ui.includes('data-set="'+k+'"'));
}
assert.equal(defs[keys.indexOf("fingerprint_guard")],"false");
assert.equal(java.match(/OutputStream out = downloadSink/g).length,2);
const paint=ui.match(/function paintCastHub\(\)\{[\s\S]*?\n\}/)[0];
for(const priv of [false,true])for(const cast_controls of [false,true])for(const cast_button of [false,true]){
 const views={},box={},control={};
 const $=id=>views[id]??={querySelector:()=>box,querySelectorAll:()=>[control]};
 vm.runInNewContext(paint+";paintCastHub()",{$,S:{priv,set:{cast_controls,cast_button}}});
 assert.equal(views.castNow.hidden,priv||!cast_controls);
 assert.equal(control.disabled,priv||!cast_controls);
 assert.equal(box.checked,cast_button);
}
console.log("Panel syntax, settings, both download sinks and 8 Cast panel states passed");
