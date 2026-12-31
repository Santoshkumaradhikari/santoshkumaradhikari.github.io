(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.GananaNepal=api;})(globalThis,()=>{'use strict';
const fail=m=>{throw new Error(m);};
const digits=v=>String(v).replace(/[०-९]/g,c=>String(c.charCodeAt(0)-0x966)).trim();
const dateOK=s=>typeof s==='string'&&/^\d{4}-\d{2}-\d{2}$/.test(s)&&Number.isFinite(Date.parse(s+'T00:00:00Z'))&&new Date(s+'T00:00:00Z').toISOString().slice(0,10)===s;
const dayNepal=(now=new Date())=>new Date(now.getTime()+345*60000).toISOString().slice(0,10);
function rational(v,max=6){const s=digits(v);if(!new RegExp('^\\d{1,13}(?:\\.\\d{1,'+max+'})?$').test(s))fail('Enter a non-negative decimal with up to '+max+' decimal places.');let [a,b='']=s.split('.');return [BigInt(a+b),10n**BigInt(b.length)];}
function validateRates(b,today=dayNepal()){
 if(!b||!dateOK(b.date)||!dateOK(today)||b.date>today||!Array.isArray(b.rates)||!b.rates.length||b.rates.length>100)fail('No valid dated exchange-rate snapshot.');
 const seen=new Set(),rows=b.rates.map(r=>{if(!r||!/^([A-Z]{3})$/.test(r.iso3)||r.iso3==='NPR'||seen.has(r.iso3)||typeof r.name!=='string'||!r.name.trim()||r.name.length>100||!Number.isSafeInteger(r.unit)||r.unit<1||r.unit>10000)fail('Invalid or duplicate currency row.');seen.add(r.iso3);
 const buy=rational(r.buy),sell=rational(r.sell);if(buy[0]<=0n||sell[0]<=0n||buy[0]*sell[1]>sell[0]*buy[1])fail('Invalid buying or selling rate.');
 return {iso3:r.iso3,name:r.name,unit:r.unit,buy:String(r.buy),sell:String(r.sell)};});
 const days=Math.round((Date.parse(today)-Date.parse(b.date))/86400000);
 return {date:b.date,rows,days,fresh:days===0};
}
function rounded(n,d){const q=(n*100n*2n+d)/(2n*d);return (q/100n)+'.'+String(q%100n).padStart(2,'0');}
function convert(v,from,to,snapshot){let [n,d]=rational(v);if(from===to)fail('Select two different currencies.');const find=code=>snapshot.rows.find(r=>r.iso3===code);let legs=[];
 if(from!=='NPR'){let r=find(from);if(!r)fail('Source currency unavailable.');const [a,b]=rational(r.buy);n*=a;d*=b*BigInt(r.unit);legs.push(from+' → NPR at buying rate '+r.buy+' per '+r.unit+' '+from);}
 if(to!=='NPR'){let r=find(to);if(!r)fail('Destination currency unavailable.');const [a,b]=rational(r.sell);n*=b*BigInt(r.unit);d*=a;legs.push('NPR → '+to+' at selling rate '+r.sell+' per '+r.unit+' '+to);}
 return {value:rounded(n,d),to,legs,roundedTo:2};}
function postalSearch(rows,q='',province='',district=''){const s=digits(q).toLowerCase();return rows.filter(r=> (!province||r[2]===province)&&(!district||r[0].slice(0,3)===district)&&(!s||(/^\d{7}$/.test(s)?s.slice(0,5)===r[0]&&+s.slice(5)>=1&&+s.slice(5)<=r[1]:[r[0],r[2],r[3],r[4],r[5],r[6]].some(x=>x.toLowerCase().includes(s)))));}
function wardCode(row,ward){let s=digits(ward);if(!/^\d{1,2}$/.test(s)||+s<1||+s>row[1])fail('Enter a ward between 1 and '+row[1]+'.');return row[0]+s.padStart(2,'0');}
const AREAS=[['Kathmandu Valley','01'],['Pokhara','061'],['Chitwan','056'],['Lumbini','071']];
function phoneFormat(area,number){const code=digits(area),num=digits(number);if(!AREAS.some(r=>r[1]===code))fail('Choose a listed area.');if(!/^\d+$/.test(num)||code.length+num.length!==9)fail('Enter the local subscriber number without spaces or country/area code.');return {national:code+num,international:'+977'+code.slice(1)+num};}
function timeConvert(value,direction){if(!/^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}$/.test(value)||!dateOK(value.slice(0,10))||value.slice(0,4)<'1986'||+value.slice(11,13)>23||+value.slice(14)>59)fail('Use a valid date and time from 1986 onwards.');if(!['utc-nepal','nepal-utc'].includes(direction))fail('Select time conversion direction.');const m=direction==='utc-nepal'?345:-345;const date=new Date(Date.parse(value+':00Z')+m*60000);if(date.getUTCFullYear()<1986||date.getUTCFullYear()>9999)fail('Result outside supported range.');return date.toISOString().slice(0,16).replace('T',' ')+' '+(m>0?'NPT (UTC+05:45)':'UTC');}
return {digits,dayNepal,dateOK,validateRates,convert,postalSearch,wardCode,AREAS,phoneFormat,timeConvert};
});
