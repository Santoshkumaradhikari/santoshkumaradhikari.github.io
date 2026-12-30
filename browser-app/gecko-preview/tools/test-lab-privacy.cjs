'use strict';
const assert = require('node:assert/strict'), fs=require('node:fs'), vm=require('node:vm'), path=require('node:path');
const root=path.join(__dirname,'../app/src/main'), src=fs.readFileSync(path.join(root,'assets/nbext/background.js'),'utf8');
const j=fs.readFileSync(path.join(root,'java/np/com/santoshkumaradhikari/browser/gecko/GeckoBrowserActivity.java'),'utf8');
let checks=0;
const check=(x,msg)=>{assert.ok(x,msg);checks++};
const ctx={URL, Map, Set, Promise, console, Date, port:null, config:{lab:true,level:3}, proxyListener:null, log:[]};
let state={peerConnectionEnabled:true,networkPredictionEnabled:true}, fail=false;
const net=Object.fromEntries(Object.keys(state).map(k=>[k,{set:async ({value})=>{if(fail)throw Error('unavailable'); state[k]=value;},get:async()=>({value:state[k]}),clear:async()=>{state[k]=true;}}]));
ctx.browser={privacy:{network:net},proxy:{onRequest:{addListener:f=>{ctx.proxyListener=f;}}}};
vm.createContext(ctx);
const run=(s)=>vm.runInContext(s,ctx);
run(src.slice(src.indexOf('let torOn = null'),src.indexOf('// WebRTC IP handling')));
run(src.slice(src.indexOf('function hostOf'),src.indexOf('// Nepal Shield: stand-in')));
run(src.slice(src.indexOf('let circuitSecret'),src.indexOf('// Requests from a page')));
run(src.slice(src.indexOf('function safeRewrite'),src.indexOf('function remember')));
async function test(){
  check(ctx.proxyListener!=null,'proxy registered');
  for(const d of [{tabId:7,incognito:true},{tabId:-1,incognito:false},{tabId:undefined}]){
    const v=ctx.proxyListener(d); check(Array.isArray(v)&&v.length===2&&v[0].type==='socks'&&v[0].proxyDNS&&v[1]===null,'no fallback for private/unknown request');
  }
  check(ctx.proxyListener({tabId:4,incognito:false}).type==='direct','known regular direct');
  run('port={postMessage:m=>log.push(m)};syncTor({tor:true,torPort:9050})');
  await run('torWork');
  check(ctx.log.at(-1).ready===true,'verified Tor privacy controls');
  check(!state.peerConnectionEnabled&&!state.networkPredictionEnabled,'peer and prediction disabled');
  check(ctx.proxyListener({tabId:3,incognito:true})[1]===null,'terminal no fallback');
  run('syncTor({tor:false}); syncTor({tor:true})'); await run('torWork');
  check(ctx.log.at(-1).on&&ctx.log.at(-1).ready&&!state.peerConnectionEnabled,'rapid toggle latest wins');
  run('syncTor({tor:false})'); await run('torWork');
  check(ctx.proxyListener({tabId:3,incognito:true}).type==='direct','off explicitly direct');
  check(state.peerConnectionEnabled&&state.networkPredictionEnabled,'settings restored');
  fail=true;run('syncTor({tor:true})');await run('torWork');
  check(ctx.log.at(-1).ready===false,'failed privacy API never reports readiness');
  check(ctx.proxyListener({tabId:3,incognito:true})[1]===null,'failed privacy API keeps no-fallback routing');
  const safe=(a,b)=>ctx.safeRewrite(a,b);
  check(safe('https://a.test/v?x=1&utm_source=abc','https://a.test/v?x=1'),'only remove parameters');
  check(safe('https://a.test/v?x=1&x=2&t=30#part','https://a.test/v?x=2&t=30#part'),'preserves ordered duplicate subset');
  for(const b of ['https://a.test/w?x=1','http://a.test/v?x=1','https://b.test/v?x=1','https://a.test/v?x=2','https://a.test/v?x=1#part','https://a.test/v?x=1&new=1','https://a.test/v?utm_source=abc&x=1']){
    check(!safe('https://a.test/v?x=1&utm_source=abc',b),'deny unsafe rewrite '+b);
  }
  check(!safe('https://a.test/v?token=abc&utm_source=1','https://a.test/v?token=abc'),'protect token-bearing links');
  check(/documentEpoch, d.incognito === true, page, d.type, method, d.url/.test(src),'cache key method + private + document');
  check(src.includes('epoch === policyEpoch && documentEpoch === tabEpoch(d.tabId)'),'stale decisions not published');
  check(src.includes('d.incognito === true || d.tabId < 0 || !port'),'private media not forwarded');
  check(j.includes('t == null || t.priv || m.optBoolean("incognito")'),'unknown tabs cannot use local CNAME lookup with Tor');
  check(j.includes('m.optBoolean("ready")'),'native checks protection readiness');
  check(j.includes('t.priv && on("tor_private", false) && !torConfirmed'),'Tor navigation blocked until acknowledged');
  check(j.includes('External app blocked in Tor private tab'),'no external app handoff from Tor navigation');
  const dns=fs.readFileSync(path.join(root,'java/np/com/santoshkumaradhikari/browser/gecko/CnameUncloak.java'),'utf8');
  check(dns.indexOf('android.os.Build.VERSION.SDK_INT < 29') < dns.indexOf('Api29.query(host)'),'explicit SDK gate before DNS helper');
  check(dns.includes('@androidx.annotation.RequiresApi(29)') && dns.indexOf('class Api29') < dns.indexOf('android.net.DnsResolver.getInstance()'),'new API isolated in guarded nested class');
  console.log('Lab JS and bridge: '+checks+' checks passed (mocked WebExtension API; not a live network test)');
}
test().catch(e=>{console.error(e);process.exit(1)});
