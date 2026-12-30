const fs=require("node:fs"),assert=require("node:assert/strict"),vm=require("node:vm");
const read=p=>fs.readFileSync(__dirname+"/../app/src/main/"+p,"utf8");
const ui=read("assets/ui/panel.html"),java=read("java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java");
for(const m of ui.matchAll(/<script[^>]*>([\s\S]*?)<\/script>/gi)) new vm.Script(m[1]);
const keys=java.match(/String\[\] keys = \{("strip_tracking"[\s\S]*?)\};/)[1].replaceAll('"','').split(/,\s*/);
const defs=java.match(/boolean\[\] defs = \{(true, false, true,[\s\S]*?)\};/)[1].split(/,\s*/);
assert.equal(keys.length,defs.length);
assert.equal(new Set(keys).size,keys.length);
const ON=["video_speed","video_timeline","video_player","video_fit","video_restore","buffer_downloads","show_rate","cast_full","save_full","resume_downloads","cookie_reject","referrer_trim","limit_prefetch","temp_permissions","cast_controls","https_only"];
const OFF=["private_lock","private_default","clear_idle","utc_time","screen_guard","font_guard","safer_js","letterbox","parallel_downloads"];
for(const k of OFF){assert.equal(defs[keys.indexOf(k)],"false",k);assert(ui.includes('data-set="'+k+'"'),k);}
for(const k of ON){
 assert.equal(defs[keys.indexOf(k)],"true");
 assert(ui.includes('data-set="'+k+'"'));
}
assert.equal(defs[keys.indexOf("fingerprint_guard")],"false");
// API26–28 keep the legacy sink; API29+ stages new and continued transfers using the same preference.
const parts=read("java/np/com/santoshkumaradhikari/browser/gecko/PrivateDownloadParts.java");
assert.equal((java.match(/OutputStream out = downloadSink/g)||[]).length,1);
assert.equal((java.match(/PrivateDownloadParts\.append\(/g)||[]).length,2);
assert(java.includes('on("buffer_downloads", true) ? new java.io.BufferedOutputStream'));
assert.equal((parts.match(/Shields\.prefs\(c\)\.getBoolean\("buffer_downloads", true\) \? new BufferedOutputStream/g)||[]).length,2);
assert(parts.includes("raw.getFD().sync()"));
// Every reader of a switch must use the default that Settings shows, in every class of the app.
const dir="java/np/com/santoshkumaradhikari/browser/gecko/";
for(const f of fs.readdirSync(__dirname+"/../app/src/main/"+dir).filter(x=>x.endsWith(".java")))
 for(const m of read(dir+f).matchAll(/(?:\bon|getBoolean)\("([a-z0-9_]+)",\s*(true|false)\)/g))
  if(ON.concat(OFF).includes(m[1])) assert.equal(m[2],defs[keys.indexOf(m[1])],f+": "+m[1]);
// Every switch shown in Settings is one the app accepts, and has a rank and a reason.
const extra=["daily_update","extreme_fingerprint","tor_private"];
for(const [,k] of ui.matchAll(/data-set="([a-z0-9_]+)"/g)) assert(keys.includes(k)||extra.includes(k),"unknown switch "+k);
for(const k of ON.concat(OFF)) if(k!=="cast_controls") assert(new RegExp('"'+k+'":\\[\\d,"[^"]+"\\]').test(ui),"rank "+k);
assert.equal((java.match(/on\("daily_update", true\)/g)||[]).length,2);assert(!java.includes('"daily_update", false'));
assert(/"daily_update":\[\d,"[^"]+"\]/.test(ui));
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
