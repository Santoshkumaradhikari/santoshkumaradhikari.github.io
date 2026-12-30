'use strict';
(function(root){
function ranges(s,n,allowBlank=true){if(!Number.isInteger(n)||n<1||n>300)throw Error('Page count outside allowed range.');if(!s.trim()){if(!allowBlank)throw Error('Enter page numbers.');return Array.from({length:n},(_,i)=>i)}let out=[];for(let a of s.split(',')){let m=a.trim().match(/^(\d+)(?:\s*-\s*(\d+))?$/);if(!m)throw Error('Use page numbers or ranges, separated by commas.');let x=Number(m[1]),y=Number(m[2]||m[1]);if(x<1||y>n||x>y)throw Error('Page range must be within 1–'+n+'.');for(let i=x;i<=y;i++){if(out.includes(i-1))throw Error('Duplicate page number.');out.push(i-1)}}return out}
function fit(sourceWidth,sourceHeight,width,height,mode){if(![sourceWidth,sourceHeight,width,height].every(x=>Number.isFinite(x)&&x>0))throw Error('Invalid dimensions.');if(mode==='Stretch')return {x:0,y:0,w:width,h:height};const r=mode==='Cover (centre crop)'?Math.max(width/sourceWidth,height/sourceHeight):Math.min(width/sourceWidth,height/sourceHeight),w=sourceWidth*r,h=sourceHeight*r;return {x:(width-w)/2,y:(height-h)/2,w,h}}
function stampPlacement(box,angle,width,size,location){
 if(![0,90,180,270].includes(angle)||![box.x,box.y,box.width,box.height,width,size].every(Number.isFinite)||width<0||size<=0)throw Error('Invalid page geometry.');
 let w=angle%180?box.height:box.width,h=angle%180?box.width:box.height;
 if(width>w-24||h<2*size+24)throw Error('Text does not fit inside the visible page; shorten it or use smaller type.');
 let x=(w-width)/2,y=location==='header'?h-12-size:12;
 if(angle===0)return{x:box.x+x,y:box.y+y};
 if(angle===90)return{x:box.x+box.width-y,y:box.y+x};
 if(angle===180)return{x:box.x+box.width-x,y:box.y+box.height-y};
 return{x:box.x+y,y:box.y+box.height-x};
}
function bates(prefix,start,pad,index){if(!/^[\x20-\x7e]{0,30}$/.test(prefix)||!Number.isSafeInteger(start)||start<1||!Number.isInteger(pad)||pad<1||pad>12||!Number.isInteger(index)||index<0||start+index>999999999999)throw Error('Invalid Bates series.');return prefix+String(start+index).padStart(pad,'0')}
function escapeHtml(s){return String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}
root.GananaDocs={ranges,fit,stampPlacement,bates,escapeHtml};if(typeof module!=='undefined')module.exports=root.GananaDocs;
})(typeof globalThis!=='undefined'?globalThis:window);
