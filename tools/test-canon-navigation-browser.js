const {chromium}=require('playwright-core');
const {spawn}=require('node:child_process');
const assert=require('node:assert/strict');
const path=require('node:path');
const base='http://127.0.0.1:8796/';
const server=spawn('python3',['-m','http.server','8796','--bind','127.0.0.1'],{cwd:path.resolve(__dirname,'..'),stdio:'ignore'});
(async()=>{
 let browser;
 try{
  for(let i=0;i<40;i++){try{if((await fetch(base+'investors-canon/')).ok)break;}catch{}await new Promise(r=>setTimeout(r,200));}
  browser=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true,args:['--no-sandbox']});
  for(const width of [390,1280]){
   const ctx=await browser.newContext({viewport:{width,height:850}});await ctx.route('**/*',r=>r.request().url().startsWith(base)?r.continue():r.abort());
   const p=await ctx.newPage(),errors=[];p.on('pageerror',e=>errors.push(String(e)));
   const root=base+'investors-canon/';
   await p.goto(root);await p.locator('.nav-search-btn').click();
   let input=p.locator('.canon-search-input'),results=p.locator('.canon-search-result'),hint=p.locator('.canon-search-hint');
   assert.match(await hint.innerText(),/123 chapter pages · 778 numbered lessons · 3 supplements/);
   assert.equal(await results.count(),60);await p.locator('.canon-search-more').click();assert.equal(await results.count(),120);await p.locator('.canon-search-more').click();assert.equal(await results.count(),123);
   await input.fill('64B');assert.match(await results.first().getAttribute('href'),/ch-64b-simple-safety-checklist\.html$/);
   await input.fill('64A');assert.match(await results.first().getAttribute('href'),/ch-64a-two-banks-scored\.html$/);
   await input.fill('0.2');assert.match(await results.first().innerText(),/Four Transmission Channels/);
   await input.fill('६४B.१');assert.match(await results.first().getAttribute('href'),/ch-64b-simple-safety-checklist\.html#/);
   await p.locator('.canon-search-scope').selectOption('lessons');await input.fill('practice questions');assert.match(await results.first().getAttribute('href'),/#practice-questions$/);
   await input.fill('not-a-real-result-123456789');assert.equal(await results.count(),0);
   await input.press('Escape');assert.equal(await p.locator('.canon-search-overlay').isVisible(),false);assert.equal(await p.locator('.nav-search-btn').evaluate(e=>e===document.activeElement),true);
   // Every primary nav target loads and renders without horizontal document overflow.
   for(const target of ['framework.html','study-guide.html','first-purchase.html','glossary.html','explore.html','book.html']){
     const resp=await p.goto(root+target);assert.equal(resp.status(),200,target);assert.equal(await p.locator('main h1').count(),1,target);
     assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+2),target+' horizontal overrun at '+width);
     await p.locator('.nav-search-btn').click();await input.fill('64B.1');assert.match(await results.first().getAttribute('href'),/64b|64B/);
     await input.press('Escape');
   }
   await p.goto(root+'book.html');await p.locator('.nav-search-btn').click();await input.fill('64A');assert.equal(await results.first().getAttribute('href'),'#ch-64A');await results.first().click();
   assert.equal(new URL(p.url()).hash,'#ch-64A');assert.equal(await p.locator('.canon-search-overlay').isVisible(),false);
   await p.goto(root+'chapters/ch-64b-simple-safety-checklist.html');await p.locator('.nav-search-btn').click();await input.fill('64A');assert.equal(await results.first().getAttribute('href'),'ch-64a-two-banks-scored.html');await input.press('Escape');
   await p.goto(root+'explore.html');assert.ok(await p.locator('#academic-edition').isVisible());assert.match(await p.locator('.tour-stats').innerText(),/351/);
   // Existing site-wide menu opens from All pages; no new destination or account required.
   await p.locator('a[data-sna-open]').click();assert.equal(await p.locator('#site-menu details').evaluate(e=>e.open),true);
   await p.goto(root+'glossary.html');assert.equal(await p.locator('article.gl-term').count(),351);
   // Test transport failure, not a third-party translation or private data transfer.
   await p.locator('.nav-translate-btn').click();await p.waitForFunction(()=>document.querySelector('.canon-translation-notice')?.textContent.includes('unavailable'));
   assert.match(await p.locator('.canon-translation-notice').innerText(),/original English/);assert.equal(await p.locator('.nav-translate-btn').innerText(),'EN');await p.locator('.nav-translate-btn').click();
   await p.waitForFunction(()=>document.querySelector('.nav-translate-btn')?.textContent==='नेपाली');
   assert.equal(errors.length,0,errors.join('\n'));await ctx.close();
   console.log('Navigation browser tests passed at '+width+'px');
  }
 }finally{if(browser)await browser.close();server.kill();}
})().catch(e=>{console.error(e);process.exitCode=1;});
