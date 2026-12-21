"use strict";
// Local browser UI test: the actual generated HTML with a fake Android bridge.
// No external site requests, actual app settings, or filter downloads.
const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"), path = require("node:path");
const root = path.resolve(__dirname,"..");
const assets = "gecko-preview/app/src/main/assets/ui/panel.html";
const html = fs.readFileSync(path.join(root,assets),"utf8");
const base=fs.readFileSync(path.join(root,"app/assets/ui/panel.html"),"utf8");
const shields=fs.readFileSync(path.join(root,"gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko/Shields.java"),"utf8");
const ids=Array.from(shields.split("public static final String[][] LISTS = {")[1].split("};")[0].matchAll(/\{"([^"]+)"/g),x=>x[1]);
let count=0; function eq(a,b){assert.deepEqual(a,b);count++}
function ok(a){assert.ok(a);count++}
const settings=s=>s.split('<section class="view solid" id="settings">')[1].split("</section>")[0];
const keys=s=>[...settings(s).matchAll(/data-set="([^"]+)"/g)].map(m=>m[1]).sort();
eq(keys(html),keys(base).concat(["block_camera","block_mic","block_location","secure_regular","https_only","fingerprint_guard","strict_privacy","hardware_lockdown","extreme_fingerprint"]).sort()); eq(ids.length,34);
(async()=>{
 const browser=await chromium.launch({...(process.env.CHROMIUM_PATH?{executablePath:process.env.CHROMIUM_PATH}:{}),headless:true,args:["--no-sandbox"]});
 try {
 for(const [width,scheme] of [[320,"dark"],[378,"dark"],[412,"light"]]){
   const page=await browser.newPage({viewport:{width,height:819},colorScheme:scheme});
   const errors=[];page.on("pageerror",e=>errors.push(String(e)));
   await page.addInitScript(({ids})=>{
     window.calls=[];
     window.testState={level:1,version:"UI test",home:false,siteOn:true,set:{block_3p:true,https_first:true,save_history:true},lists:{items:ids.map((id,i)=>({id,name:id,lic:"Test",has:i<10,size:100,at:1,previous:i===0,held:i===1})),builtin:30,total:50}};
     window.NB=new Proxy({state:()=>JSON.stringify(window.testState),
       setLevel(n){calls.push(["level",n]);testState.level=n},
       set(k,v){calls.push(["set",k,v]);testState.set[k]=v},
       quick:()=>"[]",bookmarks:()=>"[]",history:()=>"[]",
       downloadList(id){calls.push(["download",id])},removeList(id){calls.push(["remove",id])},rollback(id){calls.push(["rollback",id])}
     },{get:(o,k)=>k in o?o[k]:()=>{}});
   },{ids});
   // data URL loads only this local test document without network.
   await page.goto("data:text/html;base64,"+Buffer.from(html).toString("base64"));
   await page.evaluate(()=>UI.show("settings"));
   eq(await page.locator("#lv2 .level-group").count(),3);
   for(let i=0;i<7;i++){
     await page.locator('#lv2 [data-level="'+i+'"]').click();
     eq(await page.locator("#lv2 [aria-pressed=true]").count(),1);
     eq(await page.locator("#lv2 [aria-pressed=true]").getAttribute("data-level"),String(i));
     ok((await page.locator("#levelTitle").textContent()).startsWith(i+" · "));
   }
   eq(await page.evaluate(()=>calls.filter(c=>c[0]==="level").map(c=>c[1])),[0,1,2,3,4,5,6]);
   eq(await page.evaluate(()=>calls.filter(c=>c[0]==="set")),[]);
   eq(await page.locator("#lv1 [aria-pressed=true]").getAttribute("data-level"),"6");
   eq(await page.locator("#lists .filter-group").count(),4);
   eq(await page.locator("#lists [data-dl]").count(),34);
   eq((await page.locator("#lists [data-dl]").evaluateAll(els=>els.map(e=>e.dataset.dl))).sort(),[...ids].sort());
   for(let i=0;i<4;i++){
     const group=page.locator('[data-filter-tier="'+i+'"]');
     await group.locator("summary").click();
     eq(await group.locator("[data-dl]").count(),[10,8,10,3][i]);
   }
   await page.locator('[data-dl="trackerdb"]').click();
   await page.locator('[data-rm="easylist"]').click();
   await page.locator('[data-rollback="easylist"]').click();
   eq(await page.evaluate(()=>calls.filter(c=>["download","remove","rollback"].includes(c[0]))),[["download","trackerdb"],["remove","easylist"],["rollback","easylist"]]);
   await page.evaluate(()=>UI.refresh());
   eq(await page.locator("#lists details[open]").count(),4);
   await page.locator('[data-settings-jump="settings-security"]').click();
   ok(await page.locator('[data-set="https_first"]').isChecked());
   await page.locator('[data-set="https_first"]').uncheck();
   eq(await page.evaluate(()=>calls.slice(-1)[0]),["set","https_first",false]);
   ok(await page.evaluate(()=>document.getElementById("settings").scrollWidth<=innerWidth+1));
   eq(errors,[]);
   await page.close();
 }
 console.log(count+" privacy grouping checks passed (mobile Chromium, mock Android bridge, light/dark, 320–412 CSS px).");
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
