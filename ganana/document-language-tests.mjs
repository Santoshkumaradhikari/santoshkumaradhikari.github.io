import assert from 'node:assert/strict';
import {createRequire} from 'node:module';
import {preetiToUnicode,unicodeToPreeti} from './nepali-preeti.mjs';
import {romanizedToUnicode} from './nepali-romanized.mjs';
const require=createRequire(import.meta.url),d=require('./document-core.js');require('./digital-core.js');const c=require('./create-documents-core.js');
let n=0;
for(let [p,u] of [['s','क'],['sf','का'],['ls','कि'],['lsg','किन'],['@)&#','२०७३'],['g]kfn\nxf]','नेपाल\nहो'],['s|d','क्रम']]){assert.equal(preetiToUnicode(p),u);n++}
for(let u of ['संस्कृति','अर्थ','संसार','किताब','पुस्तक','समृद्धि','समाज','नेपाल सरकार','२०७३','कर्म','सम्पत्ति']){assert.equal(preetiToUnicode(unicodeToPreeti(u)),u,u);n++}
for(let [r,u] of [['namaste','नमस्ते'],['aama','आमा'],['mero naam','मेरो नाम'],['{ABC} 12','ABC १२']]){assert.equal(romanizedToUnicode(r),u);n++}
const b={x:10,y:20,width:200,height:300};
for(let a of [0,90,180,270])for(let kind of ['header','footer']){let w=a%180?300:200,h=a%180?200:300,p=d.stampPlacement(b,a,50,10,kind);let x=p.x-b.x,y=p.y-b.y;let [vx,vy]=a===0?[x,y]:a===90?[y,200-x]:a===180?[200-x,300-y]:[300-y,x];assert.equal(vx,(w-50)/2);assert.equal(vy,kind==='header'?h-22:12);n+=2}
assert.equal(d.bates('FILE-',99,6,2),'FILE-000101');assert.equal(d.bates('',999,2,1),'1000');assert.throws(()=>d.bates('',1.5,6,0));assert.throws(()=>d.stampPlacement(b,90,290,10,'header'));n+=4;
let i=c.invoice('Item,1.5,19.99\nOther,2,7.00','13','NPR');
assert.equal(i.subtotal,'43.99');assert.equal(i.tax,'5.72');assert.equal(i.total,'49.71');assert.equal(i.items[1][3],'29.99');n+=4;
assert.equal(c.invoice('test,1,0.05','10','USD').tax,'0.01');n++;
for(let input of ['x,-1,2','x,0,2','x,1,2.999','x,1,1e2','x,1','x,,1','x,1,2\n"bad']){assert.throws(()=>c.invoice(input,'0','NPR'));n++}
for(let k of ['text','csv','cv','letter','card','flyer','invoice']){let v=c.build({kind:k,title:'<script>alert(1)</script>',body:k==='invoice'?'a,1,2':k==='csv'?'A,B\n"<img src=x onerror=alert(1)>",q':'<img src=x onerror=alert(1)>',rate:'0',currency:'NPR'});assert.ok(!v.includes('<script>'));assert.ok(!v.includes('<img'));assert.ok(v.includes('&lt;script&gt;'));n+=3}
assert.equal(c.rows('"a,b","c\nd"')[0][1],'c\nd');n++;
console.log('PASS',n,'independent language, geometry, exact invoice and output-escaping checks');
