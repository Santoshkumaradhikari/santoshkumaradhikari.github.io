"use strict";
const assert = require("node:assert/strict"), fs=require("node:fs"), path=require("node:path"), vm=require("node:vm");
const root=path.resolve(__dirname,'..'), ext=path.join(root,'gecko-preview/app/src/main/assets/nbext');
let count=0;
function eq(a,b){assert.deepEqual(a,b);count++;}
function ok(v){assert.ok(v);count++;}
const event=()=>({listeners:[],addListener(fn){this.listeners.push(fn);}});
const copy=v=>JSON.parse(JSON.stringify(v));
(async()=>{
  const before=event(), headers=event(), removed=event(), messages=event(), incoming=event(), disconnected=event();
  let calls=0, decision=2, clock=1000, deferred=null;
  const browser={
    runtime:{connectNative:()=>({onMessage:incoming,onDisconnect:disconnected,postMessage(){}}),
      sendNativeMessage(){calls++;return deferred || Promise.resolve(decision);},onMessage:messages},
    webRequest:{onBeforeRequest:before,onHeadersReceived:headers},tabs:{onRemoved:removed},
    scripting:{unregisterContentScripts:async()=>{},registerContentScripts:async()=>{}}
  };
  vm.runInNewContext(fs.readFileSync(path.join(ext,'background.js'),'utf8'),{browser,URL,crypto:globalThis.crypto,Date:{now:()=>clock},setTimeout(){}});
  const conf=(level=1,noImages=false)=>incoming.listeners[0]({type:'config',level,noImages});
  const req={type:'script',tabId:7,documentUrl:'https://example.test/page',url:'https://cdn.example.test/script'};
  const request=async (d=req)=>copy(await before.listeners[0](d));
  conf();eq(await request(),{cancel:true});eq(calls,1);
  eq(await request(),{cancel:true});eq(calls,1);
  decision=0;eq(await request({...req,type:'media'}),{});eq(calls,2);
  eq(await request(),{cancel:true});eq(calls,2);
  clock+=2001;eq(await request(),{});eq(calls,3);
  decision=2;before.listeners[1]({tabId:7,type:'main_frame'});eq(await request(),{cancel:true});eq(calls,4);
  conf();decision=0;eq(await request(),{});eq(calls,5);
  removed.listeners[0](7);decision=2;eq(await request(),{cancel:true});eq(calls,6);
  conf(0);eq(await request(),{});eq(calls,6);
  conf(0,true);eq(await request({...req,type:'image'}),{cancel:true});eq(calls,6);
  conf();let finish;deferred=new Promise(r=>{finish=r;});
  const pending=request();conf();deferred=null;decision=0;finish(2);
  // The old answer (2) must not count any more: the waiting request is asked again and gets the new one (0).
  eq(await pending,{});eq(await request(),{});eq(calls,8);
  eq(await request({...req,type:'main_frame'}),{});eq(calls,8);
  // Isolated document diagnostics: no play(), network, URLs, or page-world messages.
  const inport=event(), output=[];
  const win={addEventListener(){},dispatchEvent(){throw new Error("diagnostics must not message page world");}};win.top=win;
  const element={tagName:'VIDEO',paused:true,readyState:0,error:{code:4,message:'sensitive URL'},videoWidth:0,videoHeight:0,currentSrc:'https://secret.invalid/token'};
  const doc={createElement:()=>({canPlayType:t=>t.includes('avc1')?'probably':t.includes('vp9')?'maybe':''}),
    querySelectorAll:s=>s==='video,audio'?[element]:[{}]};
  const runtime={connectNative:()=>({postMessage:v=>output.push(copy(v)),onMessage:inport}),sendMessage:()=>Promise.resolve({tabId:7})};
  vm.runInNewContext(fs.readFileSync(path.join(ext,'content.js'),'utf8'),{window:win,document:doc,browser:{runtime},
    location:{href:'https://secret.invalid/page'},navigator:{requestMediaKeySystemAccess(){}},MediaSource:{isTypeSupported:t=>t.includes('avc1')}});
  inport.listeners[0]({op:'diagnostics',id:'local-check'});
  const response=output.find(o=>o.id==='local-check').value;
  eq(response.count,1);eq(response.frames,1);eq(response.mse,true);eq(response.eme,true);
  eq(response.codecs,[2,0,1,0,0]);eq(response.mseTypes,[1,0,0,0,0]);
  eq(response.media,[{video:true,paused:true,ready:0,error:4,width:0,height:0}]);
  ok(!JSON.stringify(response).includes('secret'));ok(!JSON.stringify(response).includes('sensitive'));
  const panel=fs.readFileSync(path.join(root,'gecko-preview/app/src/main/assets/ui/panel.html'),'utf8');
  const base=fs.readFileSync(path.join(root,'app/assets/ui/panel.html'),'utf8');
  const menu=s=>s.slice(s.indexOf('<section class="view" id="menu">'),s.indexOf('</section>',s.indexOf('<section class="view" id="menu">')));
  const actions=s=>Array.from(menu(s).matchAll(/data-(?:act|go)="([^"]+)"/g),m=>m[1]).sort();
  eq(actions(panel),actions(base).concat(['nepalprint','playbackhelp','siteperms']).sort());
  for(const title of ['Navigation','Tabs &amp; library','Video &amp; audio','YouTube','Reading &amp; page tools','Page actions','Privacy &amp; site permissions','Browser']) ok(menu(panel).includes(title));
  eq((menu(panel).match(/id="mPlaybackHelp"/g)||[]).length,1);
  eq((panel.match(/data-settings-jump="settings-/g)||[]).length,11);
  ok(panel.indexOf('id="settings-video"')<panel.indexOf('data-set="no_autoplay"'));
  const java=fs.readFileSync(path.join(root,'gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java'),'utf8');
  ok(java.includes('Tab t = makeTab(false, false);  // open only'));
  ok(java.includes('if (!t.session.isOpen()) { t.session.open(runtime); }'));
  ok(java.includes('now - t.lastRecoveryAt < 60000'));
  ok(java.includes('syncTracking(owner, owner.host);\n        pushConfig();'));
  console.log(count+' Gecko stability checks passed (mocked extension, menu inventory and source contracts).');
})().catch(e=>{console.error(e);process.exitCode=1;});
