(function(root,factory){if(typeof module==='object'&&module.exports)module.exports=factory(require('./core.js'));else root.StudioCore=factory(root.FlightCore)})(typeof globalThis==='undefined'?globalThis:this,function(C){
'use strict';const S={};
S.shift=(date,n)=>{if(!C.dateOK(date)||!Number.isInteger(n)||Math.abs(n)>365)return null;const d=new Date(date+'T00:00:00Z');d.setUTCDate(d.getUTCDate()+n);return d.toISOString().slice(0,10)};
S.dateRows=(s,window,fixed,today,feed)=>{
 if(!C.dateOK(s.depart)||!C.dateOK(today)||!['return','oneway'].includes(s.trip)||s.trip==='return'&&(!C.dateOK(s.back)||s.back<s.depart)||![3,7,14].includes(window))return [];
 const matches=Array.isArray(feed?.offers)&&Number.isFinite(feed.updatedAt)&&feed.updatedAt<=Date.now()+600000&&Date.now()-feed.updatedAt<=4*86400000&&s.cabin==='economy'?feed.offers.filter(x=>x.kind==='cached'&&x.market!=='us'&&x.price>0&&(!['0','1','2'].includes(s.stops)||Number.isInteger(x.stops)&&x.stops<=Number(s.stops))&&x.slices?.[0]?.from===s.origin&&x.slices[0].to===s.dest&&x.slices.length===(s.trip==='return'?2:1)):[];const result=[];
 for(let n=-window;n<=window;n++){const depart=S.shift(s.depart,n),back=s.trip==='return'?(fixed?s.back:S.shift(s.back,n)):'';if(depart<today||back&&back<depart)continue;const rates=matches.filter(q=>q.slices[0].dep.date===depart&&(!back||q.slices[1].dep.date===back)).map(q=>q.price);result.push({depart,back,offset:n,price:rates.length?Math.min(...rates):null});}
 return result;
};
S.cost=(values)=>{if(!Array.isArray(values)||values.length!==6)return null;const nums=values.map(v=>typeof v==='number'?v:typeof v==='string'&&v.trim()?Number(v):NaN);if(nums.some(v=>!Number.isFinite(v)||v<0||v>1e6)||nums[0]<=0)return null;return nums.reduce((a,b)=>a+Math.round(b*100),0)/100};
S.compare=(a,b)=>{const x=S.cost(a),y=S.cost(b);return {a:x,b:y,delta:x===null||y===null?null:Math.round(Math.abs(x-y)*100)/100,cheaper:x===null||y===null?null:x===y?'equal':x<y?'a':'b'}};
return S;
});

