const fs=require('fs'),vm=require('vm'),assert=require('assert/strict');
const source=fs.readFileSync('browser-app/app/assets/media.js','utf8');
let nodes=[],observer,timer,events={},states=[],styles={};
function node(tag,parentElement){
 const classList=new Set();
 classList.remove=classList.delete;
 return {tagName:tag,parentElement,nodeType:1,classList,querySelector:()=>null};
}
const root=node('HTML'),body=node('BODY',root),parent=node('DIV',body);
const doc={documentElement:root,head:{appendChild:e=>styles[e.id]=e},getElementById:id=>styles[id],
 querySelectorAll:s=>s==='video,audio'?nodes:nodes.filter(n=>n.classList.has('__nbfit')),
 createElement:node,addEventListener:(k,f)=>events[k]=f,contains:m=>nodes.includes(m)};
const ctx={window:{NBMedia:{state:s=>states.push(s)}},document:doc,MutationObserver:class{constructor(f){observer=f}observe(){}},setTimeout:f=>timer=f};
const v={...node('VIDEO',parent),paused:false,ended:false,videoWidth:640,videoHeight:360,currentTime:5,duration:60,
currentSrc:'https://example.org/clip.mp4?sig=123',playbackRate:1,play(){this.paused=false},pause(){this.paused=true}};
nodes=[v];
vm.runInNewContext(source,ctx);
const api=ctx.window.__nbMedia;
let n=0; function check(x){assert.ok(x,'case '+(n+1));n++}
check(states[0]==='1,1,1,640,360,0,1,1');
check(api.src()===v.currentSrc);
check(api.pip(true));check(api.pip(true));check(parent.classList.has('__nbparent'));
api.fit('zoom');check(styles.__nbpipcss.textContent.includes('scale(1.25)'));
api.seek(-10);check(v.currentTime===0);
v.currentTime=57;api.seek(10);check(v.currentTime===60);
v.duration=Infinity;v.currentTime=31;v.seekable={length:2,start:i=>[0,30][i],end:i=>[10,35][i]};
api.seek(-10);check(v.currentTime===30);api.seek(10);check(v.currentTime===35);
api.toggle();check(v.paused);api.toggle();check(!v.paused);
api.rate(1.5);events.ratechange();timer();check(states.at(-1).endsWith(',1.5'));
const next={...v,videoWidth:1920,...node('VIDEO',parent)};
nodes.push(next);check(api.best()===v);
nodes=[next];observer([{removedNodes:[v],addedNodes:[next]}]);timer();
check(next.classList.has('__nbpipv')&&!v.classList.has('__nbpipv'));
api.pip(false);check(!parent.classList.has('__nbparent')&&!root.classList.has('__nbpip'));
api.fit('fit');check(!styles.__nbfitcss || styles.__nbfitcss.textContent==='');
for (const url of ['blob:abc','https://x/a.m3u8','https://x/stream?b=.mp4','https://x/x.mpd','https://x/stream']){next.currentSrc=url;check(api.src()==='')}
nodes=[{...next,tagName:'AUDIO',currentSrc:'https://x/a.mp4'}];check(!api.pip(true));check(api.src()==='');
nodes=[];events.emptied();timer();check(states.at(-1)==='0,0,0,0,0,0,0,1');
const listeners = new Set();
ctx.window.addEventListener = (type) => listeners.add(type);
ctx.window.removeEventListener = (type) => listeners.delete(type);
doc.removeEventListener = (type) => delete events[type];
doc.hidden = true;
const originalFocus = doc.hasFocus = () => false;
api.background(true);
api.background(true);
check(!doc.hidden && doc.hasFocus());
check(listeners.size === 3 && !!events.freeze);
api.background(false);
check(doc.hidden && doc.hasFocus === originalFocus && !('visibilityState' in doc));
check(listeners.size === 0 && !events.freeze);
nodes = [v];
v.ended = false;
v.paused = false;
api.pip(true);
v.ended = true;
v.paused = true;
next.paused = false;
nodes.push(next);
events.ended();timer();
check(api.best() === next);
check(!v.classList.has('__nbpipv') && next.classList.has('__nbpipv'));
api.pip(false);
check(!next.classList.has('__nbpipv'));
nodes = [v]; v.duration = 60; v.currentTime = 60;
api.play();check(v.currentTime === 0 && !v.paused);
const viewportEvents = {};
ctx.window.visualViewport = {
  width: 857, height: 482, offsetLeft: 0, offsetTop: 0,
  addEventListener: (event,fn) => viewportEvents[event] = fn,
  removeEventListener: event => delete viewportEvents[event]
};
v.ended = false;
api.pip(true);
const css = () => styles.__nbpipcss.textContent;
check(css().includes('width:857px') && css().includes('height:482px'));
Object.assign(ctx.window.visualViewport,{width:473,height:266,offsetLeft:12,offsetTop:24});
viewportEvents.resize();
check(css().includes('width:473px') && css().includes('height:266px'));
check(css().includes('left:12px') && css().includes('top:24px'));
ctx.window.visualViewport.offsetLeft = 18;
viewportEvents.scroll();
check(css().includes('left:18px'));
const newParent = node('DIV',body);
v.parentElement = newParent;
api.pip(true);
check(!parent.classList.has('__nbparent') && newParent.classList.has('__nbparent'));
v.paused = true;
v.currentTime = 15;
api.resumePip();
check(!v.paused && v.currentTime === 15);
v.paused = v.ended = true;
api.resumePip();
check(v.paused);
v.ended = false;
v.error = {};
api.resumePip();
check(v.paused);
v.error = null;
api.pip(false);
check(Object.keys(viewportEvents).length === 0 && !listeners.has('resize'));
check(!newParent.classList.has('__nbparent'));
api.resumePip();
check(v.paused);
console.log(n+' media helper checks passed');
