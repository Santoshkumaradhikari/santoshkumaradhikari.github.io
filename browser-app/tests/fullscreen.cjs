// Run with Playwright installed and CHROME pointing to a Chrome executable.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
(async () => {
  const browser = await chromium.launch({executablePath:process.env.CHROME, headless:true});
  try {
    const page = await browser.newPage({viewport:{width:1024,height:472}});
    await page.setContent(`<style>body{margin:0;background:#382219}
    #player{position:relative;width:100vw;height:100vh;overflow:hidden}
    #wrapper{position:absolute;width:100%;height:0}
    video{position:absolute;width:100vw;height:100vh;object-fit:contain}
    #cc{position:absolute;right:20px;top:20px}</style>
    <div id="player"><div id="wrapper"><video muted playsinline></video></div><button id="cc">CC</button></div>`);
    await page.evaluate(async () => {
      window.NBMedia={state(){}};
      const c=document.createElement('canvas'); c.width=640;c.height=360;
      const ctx=c.getContext('2d');
      function draw(){
        ctx.fillStyle='#00e850';ctx.fillRect(0,0,640,360);
        ctx.fillStyle='blue';ctx.fillRect(Math.floor(performance.now()/20)%160,0,15,40);
        requestAnimationFrame(draw);
      }
      draw();
      const v=document.querySelector('video');
      v.srcObject=c.captureStream(25);
      await v.play();
      document.querySelector('#cc').onclick=()=>document.querySelector('#player').requestFullscreen();
    });
    await page.addScriptTag({path:process.env.MEDIA_JS || 'browser-app/app/assets/media.js'});
    await page.click('#cc');
    await page.waitForFunction(()=>!!document.fullscreenElement);
    const modes=['fit','crop','stretch','custom','fit'];
    const failures=[];
    const start = await page.evaluate(()=>document.querySelector('video').currentTime);
    for(const portrait of [false,true]){
      if(portrait){
        // Headless Chromium can't resize a full-screen window: leave full screen, rotate, then enter it again.
        await page.evaluate(()=>document.exitFullscreen());
        await page.waitForFunction(()=>!document.fullscreenElement);
        await page.setViewportSize({width:472,height:1024});
        await page.click('#cc');
        await page.waitForFunction(()=>!!document.fullscreenElement);
      }
      for(const mode of modes){
        await page.evaluate(m=>window.__nbMedia.fit(m,m==='custom'?1.5:1,true),mode);
        const png=await page.screenshot();
        const state=await page.evaluate(async data=>{
          const image=new Image(); image.src='data:image/png;base64,'+data;await image.decode();
          const c=document.createElement('canvas');c.width=image.width;c.height=image.height;
          const ctx=c.getContext('2d');ctx.drawImage(image,0,0);
          const green=ctx.getImageData(c.width/2,c.height/2,1,1).data[1];
          const video=document.querySelector('video');
          return {green,height:video.getBoundingClientRect().height,cc:document.elementFromPoint(innerWidth-30,30).id==='cc',time:video.currentTime};
        },png.toString('base64'));
        if(state.green<180||!state.cc||state.height<=0) failures.push({portrait,mode,...state});
      }
    }
    console.log('10 rendered states, failures:',failures.length,failures.slice(0,2));
    assert.equal(failures.length,0);
    assert(await page.evaluate(()=>document.querySelector('video').currentTime)>start);
    await page.evaluate(()=>document.exitFullscreen());
    await page.waitForFunction(()=>!document.fullscreenElement);
    assert(await page.evaluate(()=>!document.querySelector('video').paused));
  } finally {await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
