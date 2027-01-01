// Regression tests for the packaged Gecko extension. No network or real YouTube media is used.
const fs = require('fs'), vm = require('vm'), assert = require('assert/strict');
const source = fs.readFileSync(process.argv[2] || 'browser-app/gecko-preview/app/src/main/assets/nbext/media.js', 'utf8');
let clock = 0, id = 0, queue = [], events = {}, viewportEvents = {}, styles = {}, checks = 0;
function check(condition, title) { assert.ok(condition,title); checks++; }
function style() {
  const map = new Map();
  return {getPropertyValue:k=>map.get(k)?.[0] || '',getPropertyPriority:k=>map.get(k)?.[1] || '',
    setProperty:(k,v,p='')=>map.set(k,[v,p]),removeProperty:k=>{
      // CSSOM removeProperty('inset') clears every inset longhand even when
      // getPropertyValue('inset') returned empty (e.g. only left/top defined).
      if(k==='inset') ['left','top','right','bottom'].forEach(name=>map.delete(name));
      map.delete(k);
    }};
}
function node(tagName,parentElement) {
  return {tagName,parentElement,isConnected:true,nodeType:1,style:style(),classList:Object.assign(new Set(),{remove:Set.prototype.delete,contains:Set.prototype.has}),
    querySelector:()=>null,getBoundingClientRect:()=>({left:0,top:0,width:360,height:640})};
}
const root=node('HTML'),body=node('BODY',root),parent=node('DIV',body);
const video=Object.assign(node('VIDEO',parent),{videoWidth:1080,videoHeight:1920,paused:false,ended:false,currentTime:4,duration:60,
  currentSrc:'https://example.test/clip.mp4',playbackRate:1,muted:false,closest:()=>parent,play(){this.paused=false},pause(){this.paused=true}});
video.style.setProperty('object-fit','contain');
video.style.setProperty('scale','none','important');
parent.style.setProperty('height','640px');
const doc={body,documentElement:root,head:{appendChild:e=>styles[e.id]=e},getElementById:id=>styles[id],
  querySelector:()=>null,querySelectorAll:s=>s==='video,audio'?[video]:[],createElement:node,
  addEventListener:(k,f)=>events[k]=f,removeEventListener:k=>delete events[k],contains:m=>m===video};
function later(fn,ms=0){queue.push({fn,time:clock+ms,id:++id});return id;}
function tick(ms) {
  const end=clock+ms; let next;
  while((next=queue.sort((a,b)=>a.time-b.time).find(t=>t.time<=end))) {
    queue=queue.filter(t=>t!==next);clock=next.time;next.fn();
  } clock=end;
}
const winEvents={}, win={NBMedia:{state(){}},location:{hostname:'m.youtube.com',pathname:'/shorts/example'},innerWidth:360,innerHeight:640,
  addEventListener:(k,f)=>winEvents[k]=f,removeEventListener:k=>delete winEvents[k],
  setTimeout:later,clearTimeout:i=>queue=queue.filter(t=>t.id!==i),
  dispatchEvent:e=>{if(winEvents[e.type])winEvents[e.type](e)},
  visualViewport:{width:360,height:640,offsetLeft:0,offsetTop:0,
    addEventListener:(k,f)=>viewportEvents[k]=f,removeEventListener:k=>delete viewportEvents[k]}};
class Event {constructor(type){this.type=type;this.stopped=false}stopImmediatePropagation(){this.stopped=true}}
vm.runInNewContext(source,{window:win,document:doc,MutationObserver:class{observe(){}},setTimeout:later,clearTimeout:win.clearTimeout,Event});
const media=win.__nbMedia;
const resize=()=>{let e=new Event('resize');win.dispatchEvent(e);return e};
const css=()=>styles.__nbpipcss.textContent;
const change=(w,h)=>{win.innerWidth=win.visualViewport.width=w;win.innerHeight=win.visualViewport.height=h;};
function enter(){media.preparePip();change(180,320);const blocked=resize();media.enterPip();return blocked;}
function exit(){change(360,640);media.pip(false);tick(1600)}
check(enter().stopped,'pre-PiP resize must not reach page sizing handler');
check(css().includes('scale:none!important')&&css().includes('object-fit:contain!important'),'portrait video must contain and reset independent scale');
check(css().includes('translate:none!important;rotate:none!important;zoom:1!important'),'clipping ancestor transforms must be reset');
check(css().includes('width:180px!important;height:320px!important'),'portrait viewport dimensions');
change(240,400);viewportEvents.resize();check(css().includes('width:240px!important;height:400px!important'),'resize updates viewport');
win.visualViewport.width=NaN;viewportEvents.resize();check(css().includes('width:240px!important'),'invalid viewport falls back to layout viewport');
video.style.setProperty('object-fit','cover');video.style.setProperty('scale','2');parent.style.setProperty('height','320px');
exit();check(video.style.getPropertyValue('object-fit')==='contain','same Shorts item restores object-fit even if outer rect unchanged');
check(video.style.getPropertyValue('scale')==='none'&&video.style.getPropertyPriority('scale')==='important','restore original independent scale and priority');
check(parent.style.getPropertyValue('height')==='640px','restore parent size');
check(!root.classList.has('__nbpip')&&!video.classList.has('__nbpipv')&&Object.keys(viewportEvents).length===0&&css()==='','exit clears classes, styles and viewport listeners');
video.style.setProperty('left','-11px'); enter();
video.style.setProperty('left','0px'); exit();
check(video.style.getPropertyValue('left')==='-11px','restore horizontal position when only offset changed');
check(video.style.getPropertyValue('right')==='','do not introduce an unset inset longhand');
enter();video.currentSrc='https://example.test/new.mp4';video.style.setProperty('scale','1.5');exit();
check(video.style.getPropertyValue('scale')==='1.5','do not restore stale style when source changes');
enter();win.location.pathname='/shorts/another';video.style.setProperty('scale','1.2');exit();
check(video.style.getPropertyValue('scale')==='1.2','same element reused on another Shorts route is not restored');
media.preparePip();change(180,320);check(resize().stopped,'prevent premature capture on aborted entry');
change(360,640);media.cancelPrepare();tick(1600);check(!resize().stopped,'cancel restores resize event delivery');
media.preparePip();tick(4500);check(!resize().stopped,'lost cancellation expires the resize guard');tick(1600);
media.fit('zoom',1.25);enter();check(css().includes('transform:scale(1.25)'),'explicit selected zoom remains supported');exit();
check(!root.classList.has('__nbpip'),'repeat exit leaves normal browser UI');
console.log('PIP_SHORTS_REGRESSION_PASS '+checks);
