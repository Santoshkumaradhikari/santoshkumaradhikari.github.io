// Real browser CSS/layout smoke with a synthetic 1080×1920 portrait video element.
// Pass an absolute/relative path to the packaged media.js; no external page or stream is contacted.
const fs=require('fs'),os=require('os'),path=require('path'),cp=require('child_process'),assert=require('assert/strict');
const source=fs.readFileSync(process.argv[2]||'browser-app/gecko-preview/app/src/main/assets/nbext/media.js','utf8');
const dir=fs.mkdtempSync(path.join(os.tmpdir(),'pip-layout-'));
const page=path.join(dir,'fixture.html');
const fixture='<!doctype html><meta name=viewport content="width=device-width, initial-scale=1"><style>html,body{margin:0} #wrapper{scale:.5;translate:30px 0;overflow:hidden;contain:paint;filter:blur(1px);width:300px;height:400px} video{width:300px;height:400px;scale:.5;object-fit:cover}</style><div id=wrapper><video id=video></video></div><output id=result>not run</output><script>window.NBMedia={state(){}};Object.defineProperties(video,{videoWidth:{value:1080},videoHeight:{value:1920},paused:{value:false}});</script><script>'+source.replace(/<\/script/gi,'<\\/script')+'</script><script>try{let checks=[];const ok=(k,v)=>{if(!v)throw Error(k);checks.push(k)};window.__nbMedia.pip(true);let b=video.getBoundingClientRect(),s=getComputedStyle(video),p=getComputedStyle(wrapper);ok("contain",s.objectFit==="contain");ok("video scale reset",s.scale==="none");ok("parent scale reset",p.scale==="none");ok("parent translation reset",p.translate==="none");ok("complete viewport",Math.abs(b.width-visualViewport.width)<2 && Math.abs(b.height-visualViewport.height)<2);window.__nbMedia.pip(false);ok("restored",getComputedStyle(video).scale==="0.5" && getComputedStyle(wrapper).scale==="0.5");result.textContent="PIP_CSS_BROWSER_PASS "+checks.length}catch(e){result.textContent="PIP_CSS_BROWSER_FAIL "+e.message}</script>';
fs.writeFileSync(page,fixture);
try{
 const r=cp.spawnSync(process.env.CHROMIUM||'chromium',['--headless','--no-sandbox','--disable-gpu','--disable-dev-shm-usage','--no-first-run','--no-default-browser-check','--disable-background-networking','--user-data-dir='+path.join(dir,'profile'),'--window-size=400,700','--dump-dom','file://'+page],{encoding:'utf8',timeout:30000});
 const message=r.stdout.match(/<output id="result">([^<]+)<\/output>/)?.[1]||r.stderr.slice(-500);
 assert.match(message,/^PIP_CSS_BROWSER_PASS /);console.log(message);
}finally{fs.rmSync(dir,{recursive:true,force:true})}
