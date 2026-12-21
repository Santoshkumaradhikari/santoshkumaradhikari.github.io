const {chromium}=require("playwright-core");
const assert=require("node:assert/strict");
const {readFileSync}=require("node:fs");
(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||undefined,args:["--no-sandbox"]});
  try{
    for(const width of [320,390,760]){
      const page=await browser.newPage({viewport:{width,height:840}});
      const rows=[{key:10,i:0,title:"News",url:"https://news.example/story?privateToken=one",priv:false,cur:true},
        {key:20,i:1,title:"Work",url:"https://work.example/",priv:false,cur:false},
        {key:30,i:2,title:"<img src=x onerror=alert(1)>",url:"https://other.example/",priv:false,cur:false},
        {key:40,i:3,title:"Secret",url:"https://private.example/path",priv:true,cur:false}];
      await page.route("http://tabs.example/",route=>route.fulfill({contentType:"text/html",body:readFileSync("browser-app/gecko-preview/app/src/main/assets/ui/panel.html")}));
      await page.addInitScript(data=>{
        window.studioRows=data;window.studioCalls=[];window.studioHistoryReads=0;
        window.NB=new Proxy({
          state:()=>JSON.stringify({priv:false,set:{},level:1}),
          tabs:()=>JSON.stringify(window.studioRows),
          closed:()=>{window.studioHistoryReads++;return '[{"i":0,"title":"Regular history","url":"https://previous.example/"}]';},
          studioOpen:(...args)=>window.studioCalls.push(["open",...args]),
          studioClose:(...args)=>window.studioCalls.push(["close",...args])
        },{get:(o,k)=>k in o?o[k]:(()=> "[]")});
      },rows);
      await page.goto("http://tabs.example/");
      await page.evaluate(()=>UI.show("tabs"));
      const n=()=>page.locator(".studio-tab").count();
      assert.equal(await n(),3);
      assert.equal(await page.locator("#tabList img").count(),0);
      assert.equal(await page.locator("#tabList").textContent().then(s=>s.includes("privateToken")),false);
      assert.equal(await page.locator("#tabList").textContent().then(s=>s.includes("Secret")),false);
      assert.equal(await page.evaluate(()=>document.querySelector("#tabsV").scrollWidth<=innerWidth),true);
      await page.locator("#studioList").click();
      assert.equal(await page.locator("#tabList").evaluate(el=>getComputedStyle(el).gridTemplateColumns.split(" ").length),1);
      await page.locator("#studioGrid").click();
      assert.equal(await page.locator("#tabList").evaluate(el=>getComputedStyle(el).gridTemplateColumns.split(" ").length),width>=640?3:2);
      await page.locator("#studioSearch").fill("NEWS.EXAMPLE");
      assert.equal(await n(),1);
      await page.locator("[data-studio-open]").click();
      assert.deepEqual(await page.evaluate(()=>studioCalls.at(-1)),["open",10,false]);
      await page.locator("#studioMore").click();
      await page.locator("#studioSelect").click();
      await page.locator("#studioSelectShown").click();
      await page.locator("#studioCloseSelected").click();
      assert.match(await page.locator("#studioConfirmText").textContent(),/1 regular tab/);
      await page.locator("#studioCancel").click();
      assert.equal(await page.evaluate(()=>studioCalls.length),1);
      await page.locator("#studioCloseSelected").click();
      await page.locator("#studioApply").click();
      assert.deepEqual(await page.evaluate(()=>studioCalls.at(-1)),["close","10",false]);
      await page.locator("#studioPrivate").click();
      assert.equal(await n(),1);
      assert.equal(await page.locator("#studioSearch").inputValue(),"");
      assert.equal(await page.evaluate(()=>studioHistoryReads),0);
      await page.locator("#studioMore").click();
      assert.equal(await page.locator("#studioRecent").isVisible(),false);
      await page.locator("#studioClosePane").click();
      assert.match(await page.locator("#studioConfirmText").textContent(),/1 private tab/);
      await page.locator("#studioApply").click();
      assert.deepEqual(await page.evaluate(()=>studioCalls.at(-1)),["close","40",true]);
      await page.locator("#studioNormal").click();
      await page.locator("#studioMore").click();
      await page.locator("#studioRecent").click();
      assert.match(await page.locator("#closedBox").textContent(),/Regular history/);
      await page.locator("#studioPrivate").click();
      assert.equal(await page.locator("#closedBox").textContent(),"");
      await page.close();
    }
    console.log("Tab Studio passed at 320, 390 and 760 CSS pixels.");
  }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
