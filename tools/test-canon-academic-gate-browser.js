const {chromium}=require('playwright-core');
const {spawn}=require('node:child_process');
const assert=require('node:assert/strict');
const path=require('node:path');
const server=spawn('python3',['-m','http.server','8787','--bind','127.0.0.1'],{cwd:path.resolve(__dirname,'..'),stdio:'ignore'});
const base='http://127.0.0.1:8787/';
(async()=>{
 let b;
 try{
  let ready=false;
  for(let i=0;i<30;i++){
    try{if((await fetch(base+'investors-canon/canon-score-engine.html')).ok){ready=true;break;}}catch{}
    await new Promise(r=>setTimeout(r,200));
  }
  assert.ok(ready,'local fixture server failed');
  b=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true,args:['--no-sandbox']});
  const context=await b.newContext();
  await context.route('**/*',route=>route.request().url().startsWith(base)?route.continue():route.abort());
  const p=await context.newPage();let errors=[];p.on('pageerror',e=>errors.push(String(e)));
  await p.goto(base+'investors-canon/canon-score-engine.html');
  const evidenceSelects=p.locator('[data-status]');
  assert.equal(await evidenceSelects.count(),16);
  assert.ok((await evidenceSelects.evaluateAll(es=>es.map(e=>e.value))).every(v=>v==='unverified'));
  assert.match(await p.locator('.ce-summary').innerText(),/No score yet/);
  assert.match(await p.locator('.ce-result').innerText(),/No score yet/);
  assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  assert.equal(await p.locator('[data-k="system_verified"]').isChecked(),false);
  const blankDownload=p.waitForEvent('download');
  await p.locator('[data-act="export"]').click();
  const blankFile=await blankDownload;
  const blankData=JSON.parse(require('node:fs').readFileSync(await blankFile.path(),'utf8'));
  assert.equal(blankData.result,null);
  assert.equal(blankData.academic_evidence_review.state,'review');
  // Actual legacy saved blank from v2: old HTML auto-checked system_verified.
  await p.evaluate(()=>localStorage.setItem('canon-engine-v1.6.1-rc1',JSON.stringify({last:'Legacy blank',companies:{'Legacy blank':{sector:'commercial',system_verified:true,status:{}}}})));
  await p.reload();
  assert.equal(await p.locator('#ce-company').inputValue(),'Legacy blank');
  assert.equal(await p.locator('[data-k="system_verified"]').isChecked(),true);
  assert.match(await p.locator('.ce-summary').innerText(),/No score yet/);
  assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  const legacyDownload=p.waitForEvent('download');
  await p.locator('[data-act="export"]').click();
  const legacyData=JSON.parse(require('node:fs').readFileSync(await (await legacyDownload).path(),'utf8'));
  assert.equal(legacyData.result,null);
  await p.locator('[data-k="price"]').fill('500');
  assert.match(await p.locator('.ce-summary').innerText(),/No score yet/);
  await p.locator('[data-k="car"]').fill('12');
  assert.match(await p.locator('.ce-summary').innerText(),/1 of 16 parts have entered inputs/);
  await p.locator('[data-act="example"]').click();
  const answer=()=>p.locator('.ce-answer').innerText();
  assert.match(await answer(),/unresolved evidence|Blocked for new money/);
  assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  const fill=async(k,v)=>{await p.locator('[data-k="'+k+'"]').fill(v);};
  const sel=async(k,v)=>{await p.locator('[data-k="'+k+'"]').selectOption(v);};
  const previousDay=new Date(Date.now()-86400000*2).toISOString().slice(0,10);
  await fill('source_note','Invented test evidence only');
  await fill('price_date',previousDay); await fill('cutoff_date',previousDay);
  await sel('hard_review','documented');await sel('prior_breach_review','no');await sel('credit_peak_review','no');
  await sel('capital_rules_review','documented');await sel('exposure_review','documented');
  for(const [k,v] of Object.entries({invested_equity:200000,cash_after_costs:100000,free_float_room:10000,lenders_now:40000,value_estimate:1000,sector_pct:25}))await fill(k,String(v));
  assert.match(await answer(),/Educational screen only, not a buy decision/);
  assert.match(await p.locator('.ce-size').innerText(),/Illustrative remaining purchase room: Rs 10,000/);
  await p.locator('[data-k="repeated_selling"]').check();
  assert.match(await answer(),/Blocked for new money/);
  assert.match(await p.locator('.ce-result').innerText(),/repeated promoter selling/);
  await p.locator('[data-k="repeated_selling"]').uncheck();
  await p.locator('[data-k="div_payout"][data-i="0"]').fill('-40');
  assert.match(await p.locator('.ce-result').innerText(),/negative payout percentage/);
  assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  await fill('car','999');assert.match(await p.locator('.ce-size').innerText(),/invalid input|No actionable ceiling/);
  // Malformed import must not convert a string "false" to checked, replace the current record, or show stale capacity.
  const upload=async(inputs,company='Imported')=>{
    const rubric=await p.evaluate(()=>window.CanonEngine.VERSION);
    await p.locator('.ce-bar input[type="file"]').setInputFiles({name:'evidence.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify({rubric,company,inputs}))});
  };
  await p.locator('[data-act="example"]').click();
  const before=await p.locator('[data-k="car"]').inputValue();
  await upload({car:13.4,repeated_selling:"false"});
  await p.waitForFunction(()=>document.querySelector('.ce-answer').innerText.includes('Expected true or false'));
  assert.equal(await p.locator('[data-k="car"]').inputValue(),before);
  assert.equal(await p.locator('[data-k="repeated_selling"]').isChecked(),false);
  assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  await upload(null);
  await p.waitForFunction(()=>document.querySelector('.ce-answer').innerText.includes('not a Canon Score Engine file'));
  assert.equal(await p.locator('[data-k="car"]').inputValue(),before);
  await upload({sector:'commercial',car:12,repeated_selling:false,status:{}},'__proto__');
  await p.waitForFunction(()=>document.querySelector('#ce-company').value==='__proto__');
  assert.equal(await p.locator('[data-k="car"]').inputValue(),'12');
  assert.ok((await evidenceSelects.evaluateAll(es=>es.map(e=>e.value))).every(v=>v==='unverified'));
  assert.equal(await p.locator('[data-k="repeated_selling"]').isChecked(),false);
  assert.match(await p.locator('.ce-summary').innerText(),/1 of 16 parts have entered inputs/);
  assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  await p.reload();
  assert.equal(await p.locator('#ce-company').inputValue(),'__proto__');
  assert.equal(await p.locator('[data-k="car"]').inputValue(),'12');
  for(const example of ['real-ebl','real-chcl']){
    await p.goto(base+'investors-canon/canon-score-engine.html#load='+example);
    await p.waitForFunction(name=>document.querySelector('#ce-company').value.startsWith('Historical inputs, candidate re-score: ') && document.querySelector('#ce-company').value.includes(name),example==='real-ebl'?'Everest Bank':'Chilime Hydropower');
    assert.ok((await evidenceSelects.evaluateAll(es=>es.map(e=>e.value))).includes('unverified'));
    assert.match(await p.locator('.ce-size').innerText(),/No actionable ceiling/);
  }
  assert.equal(errors.length,0,errors.join('\n'));
  console.log('Headless UI smoke passed: example, evidence review, capped room, hard flag, invalid payout, invalid score, no stale ceiling, no JS errors.');
 }finally{if(b)await b.close();server.kill();}
})().catch(e=>{console.error(e);process.exit(1);});
