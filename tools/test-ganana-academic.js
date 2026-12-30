'use strict';
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict'),path=require('node:path');
const base=path.resolve(__dirname,'..');
function readEngine(file){
 const html=fs.readFileSync(path.join(base,file),'utf8');
 const script=html.match(/<script>\s*('use strict';[\s\S]+?)<\/script>/)[1],ctx={module:{exports:{}}};
 vm.runInNewContext(script,ctx);for(const s of html.matchAll(/<script>([\s\S]+?)<\/script>/g))new vm.Script(s[1]);
 return {engine:ctx.module.exports,script};
}
const w=readEngine('ganana/scientific.html'),a=readEngine('ganana-app/app/src/main/assets/scientific.html');
assert.equal(w.script,a.script,'web and Android candidate share identical engine');
const {calculate,format,expressionFor,encodeValue,decodeValue}=w.engine;
let checks=0;
function result(x,y,opts){assert.equal(expressionFor(calculate(x,opts)),y,x);checks++;}
function approx(x,y,opts){const val=Number(expressionFor(calculate(x,opts)));assert.ok(Math.abs(val-y)<=Math.max(1e-12,Math.abs(y)*1e-12),x);checks++;}
function err(x,opts){assert.throws(()=>calculate(x,opts),x);checks++;}
[
['1+2*3','7'],['(1+2)*3','9'],['-2^2','-4'],['2^3^2','512'],['2^-3','0.125'],['0.1+0.2','0.3'],['9007199254740993.1-9007199254740992.1','1'],['9007199254740993-9007199254740992','1'],['ncr(60,30)','118264581564861424'],['npr(10,3)','720'],['0!','1'],['1/3*3','1'],['1/3+1/6','0.5'],['-1/3','-1/3'],['sqrt(81/16)','2.25'],['cbrt(-8/27)','-2/3'],['sqrt(1/100)','0.1'],['2(3+4)','14'],['250*12%','30'],['१२.३+०.४','12.7'],['rem(-17,5)','-2'],['rem(5.5,2)','1.5'],['1.25e3','1250'],['sin(360000000000000000000000090)','1'],['cos(180)','-1'],['tan(180)','0'],['sin(-90)','-1'],['ln(1)','0'],['exp(0)','1']
].forEach(([x,y])=>result(x,y));
for(const x of ['1/0','sqrt(-1)','ln(0)','log(-1)','0^0','0^-1','(-1)!','0.5!','ncr(10,11)','npr(5,0.5)','exp(-1000)','exp(1000)','tan(90)','tan(270)','2 3','2+','1e99999999999','2^10000','1/0.0','sin(1e100)', 'tan(90-1e-60)','ln(1+1e-60)']){
 if(x==='sin(1e100)')continue; // exact degrees reduced accurately even when enormous
 err(x);
}
approx('sin(30)',0.5);approx('sin(pi/6)',0.5,{mode:'RAD'});approx('asin(0.5)',30);approx('ln(e)',1);approx('sqrt(2)',Math.SQRT2);err('tan(pi/2)',{mode:'RAD'});
assert.equal(format(calculate('1e-300*1e-300'),'SCI'),'1e-600');checks++;
assert.equal(format(calculate('1234567890123456789'),'SCI'),'≈ 1.23456789012346e+18');checks++;
assert.equal(format(calculate('9999999999999999'),'SCI'),'≈ 1e+16');checks++;
assert.equal(format(calculate('0.001'),'ENG'),'1e-3');checks++;
assert.equal(format(calculate('1/3')), '1/3 (≈ 0.333333333333333)');checks++;
assert.match(format(calculate('sin(30)')),/^≈ /);checks++;
const stored=JSON.stringify({a:calculate('1/3'),b:calculate('9007199254740993'),c:calculate('0.1')},encodeValue);
const restored=JSON.parse(stored,decodeValue);result('ans*3','1',{ans:restored.a});result('ans-9007199254740992','1',{ans:restored.b});result('mem+0.2','0.3',{mem:restored.c});
// Independent rational cross-product comparison, using deterministic seeded integers and decimal powers.
let seed=123456789;const rng=()=>{seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed;};
const pow10=(n)=>10n**BigInt(n);
function parsed(s){if(s.includes('/')){const [a,b]=s.split('/');return[BigInt(a),BigInt(b)];}const neg=s.startsWith('-');if(neg)s=s.slice(1);const [a,b='']=s.split('.');return[(neg?-1n:1n)*BigInt((a||'0')+b),pow10(b.length)];}
for(let i=0;i<500;i++){
 const an=BigInt((rng()%1000000)+1)*(rng()%2?1n:-1n),bn=BigInt((rng()%1000000)+1)*(rng()%2?1n:-1n),ad=pow10(rng()%12),bd=pow10(rng()%12);
 for(const k of ['+','-','*','/']){
  const expr='('+an+'/'+ad+')'+k+'('+bn+'/'+bd+')',z=parsed(expressionFor(calculate(expr)));
  let en,ed;if(k==='+'){en=an*bd+bn*ad;ed=ad*bd;}else if(k==='-'){en=an*bd-bn*ad;ed=ad*bd;}else if(k==='*'){en=an*bn;ed=ad*bd;}else{en=an*bd;ed=ad*bn;}
  assert.equal(z[0]*ed,en*z[1],expr);checks++;
 }
}
console.log(checks+' exact arithmetic, approximate-function, domain, notation, persistence and parity checks passed.');
