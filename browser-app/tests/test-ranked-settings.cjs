'use strict';
const { chromium }=require('playwright-core');
const path=require('node:path'),fs=require('node:fs'),assert=require('node:assert/strict');
const html=fs.readFileSync(path.join(__dirname,'../gecko-preview/app/src/main/assets/ui/panel.html'),'utf8');
let n=0;function ok(v,label){assert.ok(v,label);n++;}
function eq(a,b,label){assert.deepEqual(a,b,label);n++;}
(async()=>{
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||'/usr/bin/chromium',headless:true,args:['--no-sandbox']});
try{
for(const width of [320,390,768]){
 const page=await browser.newPage({viewport:{width,height:820},colorScheme:width===390?'dark':'light'}),errors=[];
 page.on('pageerror',e=>errors.push(e.message)); await page.route(/^https?:/,r=>r.abort());
 await page.addInitScript(()=>{window.calls=[];window.testState={level:3,version:'test',lab:true,home:false,host:'test.example',set:{strict_privacy:true,block_popups:true,adblock_only:false},lists:{items:[]}};window.NB=new Proxy({state:()=>JSON.stringify(testState)},{get:(o,k)=>k in o?o[k]:(...a)=>{calls.push([k,...a]);return '[]';}})});
 await page.goto('data:text/html;base64,'+Buffer.from(html).toString('base64'));
 await page.evaluate(()=>{UI.show('settings');window.calls=[]});
 eq(await page.locator('#spHome .sp-group').count(),6,'home groups');
 ok(await page.locator('#spHome .rankHero').isVisible(),'legend');
 const checks=await page.evaluate(()=>[...document.querySelectorAll('#settings .sp-page input[data-set]')].map(e=>({k:e.dataset.set,rank:!!e.closest('.row')?.querySelector('.rankTag'),why:!!e.closest('.row')?.querySelector('.rankWhy')})));
 ok(checks.length>=63,'all toggles');ok(checks.every(x=>x.rank&&x.why),JSON.stringify(checks.filter(x=>!x.rank||!x.why)));
 await page.locator('#spFind').fill('extensions');
 eq(await page.locator('#spHome .sp-row:visible').count(),1,'filtered extension link');
 await page.locator('#settings [data-act="extensions"]').click();
 ok((await page.evaluate(()=>calls)).some(c=>c[0]==='action'&&c[1]==='extensions'),'extension opens same native bridge');
 await page.locator('#spFind').fill('');
 await page.locator('#settings [data-sp="privacy"]').click();
 ok(await page.locator('label.row',{has:page.locator('[data-set="strict_privacy"]')}).locator('.rankTag').isVisible(),'ranked detail');
 eq(await page.locator('[data-set="strict_privacy"]').isChecked(),true,'preference preserved');
 await page.locator('#settings .sp-page[data-page="privacy"] [data-sp-back]').click();
 await page.locator('#fc-top').click();
 await page.locator('#fc-search').fill('camera');
 ok(await page.locator('#fc-results').getByText('Camera requests',{exact:true}).isVisible(),'feature search');
 await page.locator('#fc-rank').selectOption('1');
 ok(await page.locator('#fc-results .rank1').count()>0,'essential results');
 eq(await page.locator('#fc-results .rankTag:not(.rank1)').count(),0,'rank filter');
 await page.locator('#fc-rank').selectOption('0');await page.locator('#fc-search').fill('background');
 ok(await page.locator('#fc-results .fcEntry').count()>0,'new and existing features searchable');
 await page.locator('#fc-search').fill('adblock-only');
 ok(await page.locator('#fc-results .fcEntry').count()>0,'adblock-only findable');
 ok((await page.locator('#fc-results').innerText()).includes('Keep OFF'),'clear weakening guidance');
 const bridge=await page.evaluate(()=>calls.filter(c=>['set','setLevel','downloadList','clearRange','setPrivacyDns','setWebrtc'].includes(c[0])));
 eq(bridge,[],'navigation/search/ranks never mutate security');
 const overflow=await page.evaluate(()=>[...document.querySelectorAll('#settings .rankTag,#settings .rankLegend,#settings .sp-row,#settings .rankFilter select')].filter(e=>e.getBoundingClientRect().width>0&&e.getBoundingClientRect().right>innerWidth+1).length);
 eq(overflow,0,'no horizontal overflow');
 eq(errors,[],'no JS errors');await page.close();
}
}finally{await browser.close();}
console.log(n+' grouped settings checks passed');
})().catch(e=>{console.error(e);process.exit(1)});
