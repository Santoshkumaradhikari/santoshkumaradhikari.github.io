/* Test actual calculate/suggest functions in a minimal simulated DOM. */
const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs'),path=require('node:path');
const src=fs.readFileSync(path.join(__dirname,'../investors-canon/js/checklist.js'),'utf8');
const body=src.slice(src.indexOf('  function num(k)'),src.indexOf('  /* ---------- events ---------- */'));
const good={fin:18,gov:13,dur:13,gro:13,div:8,liq:10,val:14,unv:0,money:100000,active:100000,adv:200000,sector:10000,holding:0,order:5000,secpct:25,phase:1,value:100,price:60,cap:false,hot:false};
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
console.log('18 checklist regression assertions pass');
