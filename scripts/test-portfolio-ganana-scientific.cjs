const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const path=process.argv[2]||'ganana/scientific.html',s=fs.readFileSync(path,'utf8'),m={exports:{}};
const match=s.match(/<script>\s*'use strict';[\s\S]*?<\/script>/);
assert(match,'scientific script found');
vm.runInNewContext(match[0].slice(8,-9),{module:m});
const t=m.exports;let n=0;
function eq(q,x){assert.equal(t.calculate(q),x,q);n++}
for(const [q,x] of [['1+2*3',7],['-2^2',-4],['ncr(60,30)',118264581564861424n],['9007199254740993-9007199254740992',1],['5!',120],['2pi',2*Math.PI],['1/2',.5],['2^-3',.125],['3(4+5)',27],['1.25*2',2.5],['2^64',18446744073709551616n],['(10000000000000000+1)-10000000000000000',1],['८+२',10]])eq(q,x);
for(const q of ['1e-300*1e-300','1/0','tan(90)','0^0','2^99999999','1e-999','sqrt(-1)','ncr(2,3)']){assert.throws(()=>t.calculate(q),undefined,q);n++}
assert.equal(t.format(118264581564861424n),'118264581564861424');n++;
assert.equal(t.calculate('ans+1',{ans:118264581564861424n}),118264581564861425n);n++;
assert.equal(t.format(9007199254740991),'9007199254740991');n++;
assert(s.includes("script-src 'self' 'unsafe-inline'")&&s.includes("style-src 'self' 'unsafe-inline'"),'local nav CSP');
console.log(n+' Ganana scientific regression cases passed');
