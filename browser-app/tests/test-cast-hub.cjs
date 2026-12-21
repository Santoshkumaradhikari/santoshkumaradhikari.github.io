const {chromium}=require("playwright-core");
const assert=require("node:assert/strict");
const {readFileSync}=require("node:fs");

(async()=>{
  const html=readFileSync("browser-app/gecko-preview/app/src/main/assets/ui/panel.html","utf8");
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||undefined,args:["--no-sandbox"]});
  try {
    for (const [width,colorScheme] of [[320,"light"],[390,"dark"],[760,"light"]]) {
      const page=await browser.newPage({viewport:{width,height:844},colorScheme});
      page.setDefaultTimeout(4500);
      await page.route("https://cast-hub.example/",route=>route.fulfill({contentType:"text/html",body:html}));
      await page.addInitScript(()=>{
        window.castMode={priv:false,set:{cast_controls:false},level:1};
        window.castCalls=[];
        window.NB=new Proxy({
          state:()=>JSON.stringify(window.castMode),
          action:a=>{
            window.castCalls.push(a);
            if(a==="cast") UI.show("castHub");
            if(a==="cast_enable"){ window.castMode.set.cast_controls=true; UI.refresh(); }
          }
        },{get:(o,k)=>k in o?o[k]:(()=> "[]")});
      });
      await page.goto("https://cast-hub.example/");
      await page.evaluate(()=>UI.show("menu"));
      const entry=page.getByRole("button",{name:"Cast & mirror",exact:true});
      assert.equal(await entry.isVisible(),true);
      await entry.click();
      const hub=page.locator("#castHub");
      assert.equal(await hub.isVisible(),true);
      const direct=page.getByRole("button",{name:"Open media Cast"});
      const android=page.getByRole("button",{name:"Open Android Cast settings"});
      const home=page.getByRole("button",{name:"Open Google Home"});
      for(const action of [direct,android,home]) assert.equal(await action.isDisabled(),true);
      await page.getByRole("button",{name:"Enable Cast controls"}).click();
      for(const action of [direct,android,home]) { assert.equal(await action.isEnabled(),true); await action.click(); }
      assert.deepEqual(await page.evaluate(()=>window.castCalls),["cast","cast_enable","cast_direct","mirror_android","mirror_home"]);
      assert.equal(await hub.evaluate(e=>e.scrollWidth<=e.clientWidth),true);
      await page.evaluate(()=>{window.castMode.set.secure_regular=true; UI.refresh();});
      await page.getByText(/screenshot protection is on/).waitFor();
      await page.evaluate(()=>{window.castMode.priv=true; UI.show("menu");});
      assert.equal(await entry.isVisible(),false);
      await page.evaluate(()=>UI.show("castHub"));
      assert.equal(await direct.isDisabled(),true);
      assert.equal(await android.isDisabled(),true);
      assert.equal(await home.isDisabled(),true);
      assert.match(await hub.getByRole("status").textContent(),/private tabs/);
      await page.close();
    }
    console.log("Cast hub UI: opt-in, 3 separate routes, secure/private behavior and layout passed at 320, 390, and 760 CSS pixels.");
  } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1;});
