const {chromium}=require("playwright-core");
const assert=require("node:assert/strict");
const {readFileSync}=require("node:fs");
(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||undefined,args:["--no-sandbox"]});
  try{
    for(const width of [320,390,760]){
      const page=await browser.newPage({viewport:{width,height:840}});
      page.setDefaultTimeout(4500);
      const rows=[{key:10,i:0,title:"News",group:"Morning reads",used:400,url:"https://news.example/story?privateToken=one",priv:false,cur:true},
        {key:20,i:1,title:"Work",group:"Morning reads",used:100,inactive:true,url:"https://work.example/",priv:false,cur:false},
        {key:30,i:2,title:"<img src=x onerror=alert(1)>",url:"https://other.example/",priv:false,cur:false},
        {key:40,i:3,title:"Secret",url:"https://private.example/path",priv:true,cur:false}];
      await page.route("http://tabs.example/",route=>route.fulfill({contentType:"text/html",body:readFileSync("browser-app/gecko-preview/app/src/main/assets/ui/panel.html")}));
      await page.addInitScript(data=>{
        window.studioRows=data;window.studioCalls=[];window.studioHistoryReads=0;window.studioPictures=false;window.studioProtected=false;window.studioPictureRequests=[];
        window.pictureFixture="/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAKABADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwCKiiiv0M+EP//Z";
        window.NB=new Proxy({
          state:()=>JSON.stringify({priv:false,set:{},level:1}),
          tabs:()=>JSON.stringify(window.studioRows),
          studioTabs:pictures=>{
            studioPictureRequests.push(pictures);
            return JSON.stringify(studioRows.map(x=>({...x,picture:pictures?(x.key===20?'"><img src=x>':pictureFixture):undefined})));
          },
          studioPicturesEnabled:()=>studioPictures&&!studioProtected,
          studioPicturesProtected:()=>studioProtected,
          studioSetPictures:enable=>{studioPictures=enable;UI.refresh();},
          closed:()=>{window.studioHistoryReads++;return '[{"i":0,"title":"Regular history","url":"https://previous.example/"}]';},
          studioCanUndo:()=>window.undo===true,
          studioUndo:()=>{window.undo=false;studioCalls.push(["undo"]);UI.refresh();},
          studioSetGroup:(...args)=>{studioCalls.push(["group",...args]);studioRows.filter(r=>!r.priv&&args[0].split(",").includes(String(r.key))).forEach(r=>r.group=args[1]);UI.refresh();},
          studioOpen:(...args)=>window.studioCalls.push(["open",...args]),
          studioClose:(...args)=>{studioCalls.push(["close",...args]);window.undo=!args[1]&&!args[0].includes(",");UI.refresh();}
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
      let tabRect=await page.locator("[data-studio-open='10'] .studio-art").boundingBox();
      assert.ok((await page.locator("#studioNew").boundingBox()).y>740);
      assert.equal(await page.locator("[data-group]").count(),1);
      await page.locator("[data-group]").click();
      assert.equal(await n(),1);
      await page.locator("[data-group]").click();
      assert.equal(await n(),3);
      await page.locator("#studioSearch").fill("morning reads");
      assert.equal(await n(),2);
      await page.locator("#studioSearch").fill("");
      await page.locator("#studioInactive").click();
      assert.equal(await n(),1);
      assert.match(await page.locator("#tabsTitle").textContent(),/Inactive/);
      await page.locator("#studioJump").click();
      assert.equal(await n(),3);
      await page.locator("#studioMore").click();
      const toggle=page.locator("#studioPictures");
      assert.match(await toggle.textContent(),/Off/);
      assert.equal(await page.locator("#studioThumbnailShortcut").textContent(),"Previews off");
      await toggle.click();
      await page.locator("#tabList img").first().waitFor();
      assert.equal(await page.locator("#tabList img").count(),2);
      assert.match(await page.locator("#tabList img").first().getAttribute("src"),/^data:image\/jpeg;base64,/);
      await page.waitForFunction(()=>document.querySelector("#tabList img")?.naturalWidth===16);
      assert.equal(await page.locator("[data-studio-open='20'] img").count(),0);
      assert.equal(await page.locator("[data-studio-open='10'] .studio-art").boundingBox().then(b=>b.height),tabRect.height);
      const closeBox=await page.locator("[data-studio-close='10']").boundingBox();
      assert.ok(closeBox.y>=tabRect.y+tabRect.height && closeBox.width>=48 && closeBox.height>=48);

      await toggle.click();
      assert.equal(await page.locator("#tabList img").count(),0);
      await toggle.click();
      await page.locator("#studioList").click();
      assert.equal(await page.locator("#tabList img").count(),0);
      assert.equal(await page.evaluate(()=>studioPictureRequests.at(-1)),false);
      assert.equal(await page.locator("#tabList").evaluate(el=>getComputedStyle(el).gridTemplateColumns.split(" ").length),1);
      await page.locator("#studioMore").click();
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
      assert.equal(await page.locator("#studioUndo").isVisible(),true);
      await page.locator("#studioUndo").click();
      assert.deepEqual(await page.evaluate(()=>studioCalls.at(-1)),["undo"]);
      await page.locator("#studioMore").click();
      await page.locator("#studioSelect").click();
      await page.locator("#studioSelectShown").click();
      await page.locator("#studioGroupSelected").click();
      await page.locator("#studioGroupName").fill("पढाइ <example>");
      await page.getByRole("button",{name:"Move tabs",exact:true}).click();
      assert.deepEqual(await page.evaluate(()=>studioCalls.at(-1)),["group","10","पढाइ <example>"]);
      assert.equal(await page.locator("[data-group]").first().getAttribute("data-group"),"पढाइ <example>");
      await page.locator("#studioPrivate").click();
      assert.equal(await n(),1);
      assert.equal(await page.locator("#studioSearch").inputValue(),"");
      assert.equal(await page.evaluate(()=>studioHistoryReads),0);
      assert.equal(await page.locator("#tabList img").count(),0);
      assert.equal(await page.evaluate(()=>studioPictureRequests.at(-1)),false);
      await page.locator("#studioMore").click();
      assert.equal(await page.locator("#studioRecent").isVisible(),false);
      assert.equal(await page.locator("#studioInactive").isVisible(),false);
      assert.equal(await page.locator("#studioThumbnailShortcut").isVisible(),false);
      assert.equal(await page.locator("#studioUndo").isVisible(),false);
      await page.locator("#studioClosePane").click();
      assert.match(await page.locator("#studioConfirmText").textContent(),/1 private tab/);
      await page.locator("#studioApply").click();
      assert.deepEqual(await page.evaluate(()=>studioCalls.at(-1)),["close","40",true]);
      await page.locator("#studioNormal").click();
      await page.locator("#studioMore").click();
      await page.evaluate(()=>{window.studioProtected=true;UI.refresh();});
      assert.equal(await toggle.isDisabled(),true);
      assert.equal(await page.locator("#tabList img").count(),0);
      await page.locator("#studioRecent").click();
      assert.match(await page.locator("#closedBox").textContent(),/Regular history/);
      await page.locator("#studioPrivate").click();
      assert.equal(await page.locator("#closedBox").textContent(),"");
      await page.locator("#studioNormal").click();
      await page.evaluate(()=>{
        studioRows.length=0;
        for(let i=1;i<=54;i++)studioRows.push({key:i,title:'Research '+i,url:'https://example.org/'+i,cur:i===54,priv:false});
        UI.refresh();
      });
      assert.equal(await n(),54);
      await page.locator("#studioJump").click();
      assert.equal(await page.evaluate(()=>document.activeElement.dataset.studioOpen),"54");
      assert.ok((await page.locator("[data-studio-open='54']").boundingBox()).y<840);
      assert.ok((await page.locator("#studioNew").boundingBox()).y>740);
      await page.addStyleTag({content:"html { font-size: 150%; font-family: sans-serif; }"});
      const overflow=await page.evaluate(()=>{
        const shell=document.querySelector("#tabsV");
        const guts=shell.querySelector(".studio-scroll");
        return {shell:shell.scrollWidth,viewport:innerWidth,guts:guts.scrollWidth,gutsView:guts.clientWidth};
      });
      assert.ok(overflow.shell<=overflow.viewport && overflow.guts<=overflow.gutsView,JSON.stringify({width,...overflow}));
      await page.close();
    }
    console.log("Tab Studio passed at 320, 390 and 760 CSS pixels.");
  }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
