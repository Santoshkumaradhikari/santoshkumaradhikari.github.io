(function(root,factory){if(typeof module==='object'&&module.exports)module.exports=factory(require('./core.js'));else root.FareIntelligence=factory(root.FlightCore)})(typeof globalThis!=='undefined'?globalThis:this,function(C){
'use strict';const I={};I.history=(body,s,market,today)=>{if(!body||!Array.isArray(body.history)||!C.dateOK(today)||s.cabin!=='economy'||!['default','us'].includes(market))return [];const seen=new Map(),cut=new Date(Date.parse(today+'T00:00:00Z')-59*864e5).toISOString().slice(0,10);for(const x of body.history.slice(-8000)){if(x?.o!==s.origin||x.d!==s.dest||x.dep!==s.depart||x.ret!==(s.trip==='return'?s.back:'')||x.market!==market||!C.dateOK(x.day)||x.day<cut||x.day>today||typeof x.p!=='number'||!(x.p>0&&x.p<100000)||!Number.isInteger(x.n)||x.n<1||x.n>3000)continue;seen.set(x.day,{day:x.day,price:x.p,count:x.n})}return [...seen.values()].sort((a,b)=>a.day.localeCompare(b.day))};
I.watch=(s,opts,A,today)=>{if(!C.validSearch(s,A,today)||s.cabin!=='economy'||!Number.isFinite(opts.cap)||opts.cap<1||opts.cap>100000||![0,3,7,14].includes(opts.flex)||![-1,0,1,2,3].includes(opts.stops)||![0,1080,1440,2160].includes(opts.minutes)||!['default','us'].includes(opts.market))return null;return {origin:s.origin,dest:s.dest,depart:s.depart,back:s.trip==='return'?s.back:'',...opts}};
// Cache coverage is not live availability. Use the same 24h limit as Android's watch.
I.readiness=(body,w,now=Date.now())=>{
 const unavailable={status:'unavailable',route:0,dates:0,eligible:0,matching:0};
 if(!w||!body||body.schema!==1||body.kind!=='cached'||body.currency!=='GBP'||!Array.isArray(body.offers))return unavailable;
 const stamp=Date.parse(body.updatedAt);if(!Number.isFinite(stamp)||stamp>now+600000||now-stamp>86400000)return unavailable;
 const today=new Date(now).toISOString().slice(0,10),valid=x=>C.dateOK(x),date=x=>typeof x==='string'?x.slice(0,10):'',gap=(a,b)=>Math.abs(Date.parse(a+'T00:00:00Z')-Date.parse(b+'T00:00:00Z'))/864e5;
 const num=x=>typeof x==='number'&&Number.isInteger(x)&&x>=0;
 const route=body.offers.slice(0,3000).filter(q=>q?.o===w.origin&&q.d===w.dest&&(q.market||'default')===w.market&&Boolean(q.ret)===Boolean(w.back)&&typeof q.p==='number'&&q.p>0&&q.p<100000&&valid(date(q.dep))&&date(q.dep)>=today&&(!q.ret||valid(date(q.ret))&&date(q.ret)>=date(q.dep)));
 const dates=route.filter(q=>gap(date(q.dep),w.depart)<=w.flex&&(!w.back||gap(date(q.ret),w.back)<=w.flex));
 const eligible=dates.filter(q=>(w.stops<0||num(q.s)&&q.s<=w.stops&&(!w.back||num(q.sb)&&q.sb<=w.stops))&&(!w.minutes||num(q.t)&&q.t>0&&q.t<=w.minutes&&(!w.back||num(q.tb)&&q.tb>0&&q.tb<=w.minutes)));
 const matching=eligible.filter(q=>q.p<=w.cap);
 return {status:!route.length?'no-route':!dates.length?'no-dates':!eligible.length?'no-filters':!matching.length?'above-target':'matching',route:route.length,dates:dates.length,eligible:eligible.length,matching:matching.length};
};
I.coverage=(body,s,market)=>{if(!body?.quality||!body.quality.coverage)return null;const london=new Set(['LHR','LGW','STN','LTN','LCY','SEN']),code=c=>london.has(c)?'LON':c,k=code(s.origin)+'-'+code(s.dest)+'|'+market,q=body.quality.coverage[k];if(!q||![q.requested,q.successful,q.usable].every(Number.isInteger)||q.requested<0||q.successful<0||q.successful>q.requested||q.usable<0)return null;return q};return I;
});

