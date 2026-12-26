const {chromium}=require('playwright-core'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');let n=0;function eq(a,b){assert.deepEqual(a,b);n++}
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||'/usr/bin/chromium',headless:true,args:['--no-sandbox']});try{
for(const native of [false,true]){
const p=await b.newPage({viewport:{width:360,height:800}});await p.addInitScript((native)=>{const D=Date;Date=class extends D{constructor(...a){super(...(a.length?a:['2026-12-26T12:00:00Z']))}static now(){return new D('2026-12-26T12:00:00Z').getTime()}};window.calls=[];window.open=(...a)=>calls.push(a);if(native)window.NepalFlightAndroid={openLiveSearch:u=>calls.push(['old',u]),openSelectedComparison:(s,i)=>calls.push([i,JSON.parse(s)]),loadFares:()=>{}}},native);
const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.route('https://flights.test/**',r=>{const name=new URL(r.request().url()).pathname.slice(1)||'index.html';const f=path.join(__dirname,'../flights',name);return fs.existsSync(f)&&fs.statSync(f).isFile()?r.fulfill({body:fs.readFileSync(f),contentType:name.endsWith('.js')?'application/javascript':name.endsWith('.css')?'text/css':'text/html'}):r.fulfill({status:404,body:''})});
await p.goto('https://flights.test/');const check=i=>p.locator('input[name=liveProviders][value="'+i+'"]');
eq(await p.locator('input[name=liveProviders]').count(),8);
eq(await p.locator('input[name=liveProviders]:checked').count(),1);
await p.locator('#depart').fill('2027-02-23');await p.locator('#back').fill('2027-03-16');
await p.locator('#clearProviders').click();eq(await p.locator('#findFlights').isDisabled(),true);
await check(2).check();await check(3).check();eq(await p.locator('#providerCount').innerText(),'2 of 8 selected');
await p.locator('#findFlights').click();if(native){let c=await p.evaluate(()=>calls.at(-1));eq(c[0],2);eq(c[1].map(Boolean),[false,false,true,true,false,false,false,false]);eq(new URL(c[1][2]).host,'www.google.com');eq(new URL(c[1][3]).pathname,'/transport/flights/man/ktm/270223/270316/');}
else{eq(await p.locator('#multiHub').isVisible(),true);eq(await p.locator('#multiLinks a').count(),2);eq(await p.locator('#multiLinks a').first().getAttribute('href').then(u=>new URL(u).host),'www.google.com');eq(await p.locator('#multiLinks a').last().getAttribute('href').then(u=>new URL(u).pathname),'/transport/flights/man/ktm/270223/270316/');}
await p.locator('#selectAllProviders').click();eq(await p.locator('input[name=liveProviders]:checked').count(),8);await p.locator('#findFlights').click();
if(native){const c=await p.evaluate(()=>calls.at(-1));eq(c[0],0);eq(c[1].filter(Boolean).length,8);eq(c[1][0],'https://santoshkumaradhikari.com.np/flights/live-search.html?flightSearch=MAN2302KTM16031&auto=1');}
else {eq(await p.locator('#multiLinks a').count(),8);eq(await p.locator('#multiLinks a').first().getAttribute('href'),'https://santoshkumaradhikari.com.np/flights/live-search.html?flightSearch=MAN2302KTM16031&auto=1');await p.locator('#multiHub').screenshot({path:'/tmp/flight-multi-hub.png'});}
await p.locator('#clearProviders').click();await check(4).check();await p.locator('#findFlights').click();let c=await p.evaluate(()=>calls.at(-1));if(native){eq(c[0],4);eq(c[1].filter(Boolean).length,1);eq(new URL(c[1][4]).host,'www.kayak.co.uk')}else eq(new URL(c[0]).host,'www.kayak.co.uk');
await p.reload();eq(await p.locator('input[name=liveProviders]:checked').count(),1);eq(await check(4).isChecked(),true);
eq(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);eq(errors,[]);await p.locator('.provider-picker').screenshot({path:'/tmp/flight-multi-picker.png'});await p.close();
}console.log(n+' multi-provider UI checks passed')}finally{await b.close()}})().catch(e=>{console.error(e);process.exit(1)});
