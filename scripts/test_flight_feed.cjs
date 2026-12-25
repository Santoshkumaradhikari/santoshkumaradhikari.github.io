const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');const O=require('../flights/offers-core.js');
const w={};vm.runInNewContext(fs.readFileSync(__dirname+'/../flights/airports.js','utf8'),{window:w});const A=w.AIRPORTS;let n=0;const eq=(a,b,m)=>{assert.deepEqual(a,b,m);n++};
const now=Date.parse('2027-01-10T12:00:00Z'),s={origin:'MAN',dest:'KTM',trip:'return',depart:'2027-02-23',back:'2027-03-16',adults:1,cabin:'economy',stops:'any',flex:'flex'};
const row=x=>({o:'MAN',d:'KTM',dep:'2027-02-23T08:10+00:00',ret:'2027-03-16T09:30+05:45',p:512,a:'QR',f:'28',s:1,sb:1,t:800,tb:900,l:'/search/MAN2302KTM16031?t=QR1',...x}),feed=(offers,x)=>({schema:1,kind:'cached',currency:'GBP',updatedAt:'2027-01-10T04:41:00Z',offers,...x});
const q=O.parseFeed(feed([row()]),A,now).offers[0];eq([q.price,q.kind,q.airlines[0].name,q.stops,q.minutes],[512,'cached','Qatar Airways',1,1700]);
eq([q.slices[0].arr.time,q.slices[0].days],['03:15',1],'Kathmandu arrival uses +05:45');eq([q.slices[1].arr.time,q.slices[1].days],['18:45',0]);
eq(O.parseFeed(feed([row({ret:'2027-04-02T09:30+05:45',tb:600})]),A,now).offers[0].slices[1].arr.time,'14:45','UK summer time');
eq(O.parseFeed(feed([row({t:null,s:null})]),A,now).offers[0].slices[0].arr,null);eq(O.filter(O.parseFeed(feed([row({s:null})]),A,now).offers,{stops:'1'}).length,0,'unknown stops never pass a stop filter');
for(const bad of [{p:0},{o:'XXX'},{a:'<b>'},{l:'//evil.example/a'},{l:'https://evil.example'},{dep:'x'}])eq(O.parseFeed(feed([row(bad)]),A,now).offers.length,0);
for(const x of [{currency:'USD'},{updatedAt:'2027-01-01T00:00:00Z'},{updatedAt:'2027-02-01T00:00:00Z'},{offers:null},{schema:2}]){assert.throws(()=>O.parseFeed(feed([row()],x),A,now));n++}
const all=O.parseFeed(feed([row(),row({dep:'2027-02-26T08:10+00:00',p:400}),row({dep:'2027-05-01T08:10+00:00',ret:'2027-05-20T09:30+05:45',p:300}),row({ret:undefined,p:200}),row({o:'LHR'})]),A,now).offers,t='2027-01-10';
eq([O.nearby(all,s,t).scope,O.nearby(all,s,t).rows.length],['near',2]);eq([O.nearby(all,{...s,flex:'exact'},t).scope,O.nearby(all,{...s,flex:'exact'},t).rows.length],['exact',1]);eq(O.nearby(all,{...s,flex:'exact',depart:'2027-02-24'},t).scope,'other');eq(O.nearby(all,{...s,trip:'oneway'},t).rows.map(x=>x.price),[200]);eq(O.nearby(all,{...s,origin:'JFK'},t).scope,'none');
console.log(n+' free fare feed checks passed');
