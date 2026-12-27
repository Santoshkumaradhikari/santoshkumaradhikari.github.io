/* Test actual calculate/suggest functions in a minimal simulated DOM. */
const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs'),path=require('node:path');
const src=fs.readFileSync(path.join(__dirname,'../investors-canon/js/checklist.js'),'utf8');
const body=src.slice(src.indexOf('  function num(k)'),src.indexOf('  /* ---------- events ---------- */'));
const good={fin:18,gov:13,dur:13,gro:13,div:8,liq:10,val:14,unv:0,money:100000,active:100000,adv:200000,sector:10000,holding:0,order:5000,secpct:25,phase:1,value:100,price:60,cap:false,hot:false,fraud:'none',restated:false,cash:50000,fundheld:0};
function test(changes={}) {
 const data={...good,...changes};
 const ctx={page:{querySelector(sel){const k=sel.match(/data-calc="([^"]+)"/)?.[1];return {value:data[k]===undefined?'':String(data[k]),checked:!!data[k]}}},result:{},answerBox:{},preOrderBoxes:Array(102),boxes:Array(106)};
 vm.createContext(ctx);vm.runInContext(body,ctx);
 const calc=ctx.calculate();ctx.suggest(102,[],[],[],[],calc);return {calc,text:ctx.answerBox.innerHTML};
}
assert.match(test().text,/All entered pre-order checks pass/);
assert.equal(test({holding:3000}).calc.max,5000);
assert.match(test({holding:3000,order:5001}).text,/exceeds/);
assert.match(test({adv:0}).text,/No room/);
assert.match(test({adv:undefined}).text,/Not enough execution evidence/);
assert.match(test({sector:undefined}).text,/Not enough execution evidence/);
assert.match(test({active:undefined}).text,/Not enough execution evidence/);
assert.match(test({order:undefined}).text,/Not enough execution evidence/);
assert.match(test({price:-10}).text,/Not enough evidence/);
assert.match(test({price:0}).text,/Not enough evidence/);
assert.equal(test({unv:-1}).calc,null);
assert.equal(test({unv:101}).calc,null);
assert.equal(test({fin:18.5}).calc,null);
assert.match(test({cap:true,fin:undefined}).text,/Reject for now/);
assert.match(test({phase:2}).text,/season check fails/);
assert.match(test({phase:3,fin:1,gro:1}).text,/season check fails|under 55/);
assert.match(test({value:100,price:70}).text,/margin of safety/);
assert.match(test({secpct:100}).text,/Not enough execution evidence/);
/* audit of 23 December 2026: C01 to C06 */
for (const [x,why] of [[{price:80},/35% below/],[{value:undefined},/value estimate/],[{phase:''},/season is not chosen/],[{unv:21},/grade D/],[{restated:true},/restated/],[{fraud:'open'},/still open/],[{fraud:''},/fraud check is not done/],[{fraud:'final'},/excludes/],[{cap:true},/hard rule/],[{phase:2},/season does not allow/]]) {
 const c=test(x).calc; assert.equal(c.executable,0); assert.match(c.blocks.join(';'),why);
}
assert.equal(test().calc.executable,test().calc.max);
assert.match(test({fraud:'final'}).text,/excluded/i);
assert.match(test({fraud:'final',cap:true}).text,/excluded/i);
assert.match(test({fraud:'open'}).text,/Not enough evidence/);
assert.match(test({fraud:''}).text,/fraud check/);
assert.match(test({restated:true}).text,/Not enough evidence/);
assert.match(test({secpct:undefined}).text,/Not enough execution evidence/);
assert.match(test({cash:undefined}).text,/Not enough execution evidence/);
assert.equal(test({fundheld:2000}).calc.max,6000);
assert.equal(test({adv:14000,fundheld:5000,sector:10000,holding:1000}).calc.max,2000);
assert.equal(test({adv:4000,fundheld:5000}).calc.max,2000);
assert.equal(test({price:65}).calc.mos>=0.35-1e-12,true);
assert.match(test({price:65.01}).text,/margin of safety/);
{const c=test({money:100000,value:103.8,price:67.4,cash:6000}).calc;assert.equal(c.shares,88);}
{const c=test({fin:20,gov:15,dur:15,gro:15,div:10,liq:10,val:15,cap:true}).calc;assert.deepEqual([c.before,c.total],[100,54]);}
console.log('Checklist audit cases C01 to C06 pass');
console.log('18 checklist regression assertions pass');

// Bounded arithmetic: impossible precision and overflow do not hang the calculator.
assert.equal(test({price:1e-9}).calc.executable,0);
assert.equal(test({value:1e308,price:1}).calc.executable,0);
assert.equal(test({money:1e308,active:1e308,cash:1e308,adv:1e308,price:0.01,value:100}).calc.executable,0);
console.log("bounded shares / overflow regression passed");
