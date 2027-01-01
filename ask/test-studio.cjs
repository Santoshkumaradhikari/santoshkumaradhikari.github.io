const assert=require("node:assert/strict"),C=require("./studio-core");let n=0;
const check=(x,msg)=>{assert.ok(x,msg);n++},eq=(a,b)=>{assert.deepEqual(a,b);n++};
const v=(type,x)=>JSON.stringify({type,title:"Demo",note:"Hypothetical data",...x});
eq(C.parse(v("pie",{labels:["A","B"],values:[1,3]})).total,4);
eq(C.rows(C.parse(v("pie",{labels:["A","B"],values:[1,3]})))[2],["B",3,75]);
for(const x of [v("pie",{labels:["A","B"],values:[-1,3]}),v("pie",{labels:["A","B"],values:[0,0]}),v("bar",{labels:["A","B"],values:[1]}),v("bar",{labels:["A","B"],values:["1",2]}),v("map",{points:[{label:"A",lat:91,lon:0}]}),v("table",{columns:["A","B"],rows:[[1]]}),v("html",{code:"<script>alert(1)</script>"})]){assert.throws(()=>C.parse(x));n++}
eq(C.route({gemini:"a",router:"b"},false),["gemini"]);eq(C.route({gemini:"a",router:"b"},true),["gemini","router"]);eq(C.route({},true),[]);
check(C.retry(429));check(!C.retry(400));check(!C.retry(451));check(C.csv(C.parse(v("table",{columns:["A","B"],rows:[["=1+3",2]]}))).includes("'=1+3"));
const f="```nepal-visual\n"+v("line",{labels:["A","B"],values:[1,3]})+"\n```\n";
eq(C.extract("Intro\n"+f+f+f).visuals.length,2);check(C.extract("Intro\n"+f).text.includes("Intro"));
console.log(n+" visual and route checks passed");
