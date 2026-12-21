'use strict';
const { chromium } = require('playwright-core');
const { readFileSync } = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const root = path.resolve(__dirname, '..');
const html = readFileSync(path.join(root,'gecko-preview/app/src/main/assets/ui/panel.html'),'utf8');
const regular = readFileSync(path.join(root,'app/assets/ui/panel.html'),'utf8');
const data = require('../gecko-preview/tools/feature-centre.json');
const rows = data.flatMap(g=>g[3]);
let checks=0;
const eq=(a,b)=>{assert.deepEqual(a,b);checks++;};
const ok=(a)=>{assert.ok(a);checks++;};
eq(rows.length,50);
eq(new Set(rows.map(r=>r[1])).size,50);
eq(data.length,6);
ok(!regular.includes('fc-categories'));
(async()=>{
const browser=await chromium.launch({...(process.env.CHROMIUM_PATH?{executablePath:process.env.CHROMIUM_PATH}:{}),headless:true,args:['--no-sandbox']});
try {
 for(const [width,scheme] of [[320,'dark'],[378,'light'],[412,'dark'],[768,'light']]){
  const page=await browser.newPage({viewport:{width,height:820},colorScheme:scheme});
  const errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  const requests=[];
  page.on('request',r=>{if(r.url().startsWith('http'))requests.push(r.url());});
  await page.route(/^https?:/,r=>r.abort());
  await page.addInitScript(()=>{
    window.calls=[];
    window.testState={level:2,version:'Feature test',home:false,siteOn:true,set:{strict_privacy:true,https_first:true,save_history:true},lists:{items:[]}};
    window.NB=new Proxy({state:()=>JSON.stringify(testState)},{get:(o,k)=>k in o?o[k]:(...args)=>{window.calls.push([k,...args]); return k==='batteryFree'?true:'[]';}});
  });
  await page.goto('data:text/html;base64,'+Buffer.from(html).toString('base64'));
  await page.evaluate(()=>{UI.show('settings');window.calls=[];});
  eq(await page.locator('.fcCategory').count(),7);
  eq(await page.locator('.fcRow').count(),10);
  eq(await page.locator('#fc-status').textContent(),'10 of 50 features');
  ok(await page.getByRole('heading',{name:'Feature Centre',exact:true}).isVisible());
  for (const [key,title,desc,entries] of data) {
    await page.locator('.fcCategory').filter({hasText:title}).click();
    eq(await page.locator('.fcRow').count(),entries.length);
  }
  await page.locator('.fcCategory').filter({hasText:'All features'}).click();
  eq(await page.locator('.fcRow').count(),50);
  const misses=await page.evaluate(items=>items.filter(x=>document.querySelectorAll('#settings '+x[1].replace(/^#settings /,'')).length!==1).map(x=>x[0]),rows);
  eq(misses,[]);
  if(width===378){
    for(const [title,selector] of rows){
      const row=page.locator('.fcRow').filter({has:page.getByText(title,{exact:true})});
      await row.click();
      const matched=await page.locator('#settings '+selector.replace(/^#settings /,'')).evaluate(e=>e===document.activeElement||e.disabled===true);
      ok(matched);
      eq(await page.locator('.fcTarget').count(),1);
      await page.locator('#fc-top').click();
      eq(await page.locator('.fcTarget').count(),0);
    }
  }
  const q=page.locator('#fc-search');
  await q.fill('fingerprint');ok(await page.locator('.fcRow').count()>=2);
  await q.fill('zzzzzz');eq(await page.locator('.fcRow').count(),0);
  ok((await page.locator('#fc-status').textContent()).includes('No matching features'));
  await q.press('Escape');eq(await q.inputValue(),'');
  await q.fill('https');ok(await page.getByRole('button',{name:/HTTPS only/}).isVisible());
  await page.locator('#fc-clear').click();eq(await page.locator('.fcRow').count(),50);
  ok(await page.evaluate(()=>document.querySelector('#settings').scrollWidth<=innerWidth+1));
  const mutations=await page.evaluate(()=>calls.filter(x=>!['quick','bookmarks','history','batteryFree'].includes(x[0])));
  eq(mutations,[]);
  eq(requests,[]);
  eq(errors,[]);
  await page.close();
 }
 console.log(checks+' Feature Centre checks passed (real generated HTML; mock bridge).');
}finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
