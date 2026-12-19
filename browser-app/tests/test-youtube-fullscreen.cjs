'use strict';
const assert=require('node:assert/strict'), fs=require('node:fs'), vm=require('node:vm');
const files='browser-app/gecko-preview/app/src/main/';
const src=fs.readFileSync(files+'assets/nbext/content.js','utf8');
const start=src.indexOf('  let youtubeFullscreenPrompt;'), end=src.indexOf('  function mediaDiagnostics()',start);
assert(start>=0 && end>start);
function fixture({host='www.youtube.com',path='/watch',allowed=true,loaded=true,open=false,reject=false}={}){
  const state={count:0,buttons:[],timers:[]};
  const location={hostname:host,protocol:'https:',pathname:path,href:'https://'+host+path+'?v=abcdefghijk'};
  const makeButton=()=>({style:{},getClientRects:()=>[1],focus(){},setAttribute(){},addEventListener(_,f){this.click=f;},remove(){this.removed=true}});
  const player={isConnected:true,querySelector:()=>loaded?{videoWidth:1920}:null,getClientRects:()=>[1],
      requestFullscreen(){state.count++;return reject?Promise.reject(Error('denied')):Promise.resolve();}};
  const document={fullscreenEnabled:allowed,fullscreenElement:open?player:null,querySelector:()=>player,
      createElement:makeButton,body:{append:b=>state.buttons.push(b)}};
  const ctx=vm.createContext({location,document,setTimeout:f=>state.timers.push(f)});
  vm.runInContext(src.slice(start,end),ctx);
  return {state,location,run:()=>vm.runInContext('youtubeFullscreen()',ctx)};
}
(async()=>{
  const f=fixture();
  assert.equal(f.run(),'ready'); assert.equal(f.state.count,0);
  const first=f.state.buttons[0]; first.click({isTrusted:false}); assert.equal(f.state.count,0);
  assert.equal(f.run(),'ready');assert(first.removed);
  const button=f.state.buttons[1];button.click({isTrusted:true});assert.equal(f.state.count,1);
  await new Promise(setImmediate);assert(button.removed);
  assert.equal(fixture({host:'fake.youtube.com'}).run(),'unavailable');
  assert.equal(fixture({path:'/feed'}).run(),'unavailable');
  assert.equal(fixture({allowed:false}).run(),'unavailable');
  assert.equal(fixture({loaded:false}).run(),'missing');
  assert.equal(fixture({open:true}).run(),'already');
  const old=fixture();old.run();old.location.href+='&navigation=1';
  old.state.buttons[0].click({isTrusted:true});assert.equal(old.state.count,0);assert(old.state.buttons[0].removed);
  const bad=fixture({reject:true});bad.run();bad.state.buttons[0].click({isTrusted:true});
  await new Promise(setImmediate);assert.match(bad.state.buttons[0].textContent,/unavailable/);
  const android=fs.readFileSync(files+'java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java','utf8');
  assert(android.includes('onFullScreen(GeckoSession s, boolean active)'));
  assert(android.includes('put("op","youtube-fullscreen")'));
  console.log('YouTube fullscreen fixtures passed (no network or Android device).');
})().catch(e=>{console.error(e);process.exitCode=1;});
