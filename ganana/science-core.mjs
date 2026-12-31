import {elements} from './element-data.mjs';
const bySymbol=new Map(elements.map(x=>[x.symbol,x]));
const subs='₀₁₂₃₄₅₆₇₈₉';
export function parseFormula(input){if(typeof input!=='string'||input.length>200)throw Error('Formula must contain at most 200 characters.');let s=input.trim().replace(/[₀₁₂₃₄₅₆₇₈₉]/g,c=>String(subs.indexOf(c)));if(!s||!/^[A-Za-z0-9()\[\]·]+$/.test(s))throw Error('Use element symbols, integer subscripts, parentheses/brackets and middle dot (·) for hydrates. No charges, decimals or isotopes.');let i=0,all=new Map();
function count(){let m=/^[0-9]+/.exec(s.slice(i));if(!m)return 1;let n=Number(m[0]);if(!Number.isSafeInteger(n)||n<1||n>100000||m[0][0]==='0')throw Error('Subscripts must be integers from 1 to 100,000, without leading zeros.');i+=m[0].length;return n}
function add(to,from,k){for(let [a,b] of from){let v=(to.get(a)||0)+b*k;if(!Number.isSafeInteger(v)||v>1000000)throw Error('Atom-count limit exceeded.');to.set(a,v)}}
function group(close,depth){if(depth>16)throw Error('Too many nested groups.');let r=new Map();while(i<s.length){let c=s[i];if(c===close||!close&&c==='·')break;if(c==='('||c==='['){i++;let child=group(c==='('?')':']',depth+1);if(s[i]!== (c==='('?')':']'))throw Error('Unmatched group delimiter.');i++;add(r,child,count())}else{let m=/^[A-Z][a-z]?/.exec(s.slice(i));if(!m||!bySymbol.has(m[0]))throw Error('Invalid or unknown element near position '+(i+1)+'.');i+=m[0].length;add(r,new Map([[m[0],1]]),count())}}if(!r.size)throw Error('Empty formula or group.');return r}
add(all,group(null,0),1);while(i<s.length){if(s[i++]!=='·')throw Error('Invalid hydrate separator.');let k=count();add(all,group(null,0),k)}let total=[...all.values()].reduce((a,b)=>a+b,0);if(total>1000000)throw Error('Total atom-count limit exceeded.');return [...all].map(([symbol,count])=>({symbol,count,element:bySymbol.get(symbol)}))}
export function molarMass(s){let parts=parseFormula(s),missing=parts.filter(x=>x.element.weight===null).map(x=>x.symbol),mass=missing.length?null:parts.reduce((a,x)=>a+x.count*x.element.weight,0);return {parts,missing,mass}}
const numeric=(v,label)=>{if(typeof v==='string'&&!v.trim()||v===null||typeof v==='boolean')throw Error(label+' is required.');let n=Number(v);if(!Number.isFinite(n))throw Error(label+' must be a finite number.');return n};
export const cToF=c=>c*9/5+32, fToC=f=>(f-32)*5/9;
function fahrenheit(temp,unit){temp=numeric(temp,'Temperature');if(unit==='C')return cToF(temp);if(unit==='F')return temp;throw Error('Unknown temperature unit.')}
export function windChill(temp,unit,speed,speedUnit){let t=fahrenheit(temp,unit),v=numeric(speed,'Wind speed');if(speedUnit==='kmh')v/=1.609344;else if(speedUnit==='ms')v*=3600/1609.344;else if(speedUnit!=='mph')throw Error('Unknown speed unit.');if(t>50+1e-9||t< -50-1e-9||v<=3||v>60)throw Error('This educational model uses −50 to 50°F and wind speed above 3 to 60 mph.');let u=v**.16,f=35.74+.6215*t-35.75*u+.4275*t*u;return {f,c:fToC(f)}}
export function heatIndex(temp,unit,humidity){let t=fahrenheit(temp,unit),r=numeric(humidity,'Relative humidity');if(t<50-1e-9||t>112+1e-9||r<0||r>100)throw Error('Use 50–112°F and relative humidity 0–100%.');let simple=.5*(t+61+(t-68)*1.2+r*.094),f=(simple+t)/2,method='Simple NWS estimate';if(f>=80){method='Rothfusz regression';f=-42.379+2.04901523*t+10.14333127*r-.22475541*t*r-.00683783*t*t-.05481717*r*r+.00122874*t*t*r+.00085282*t*r*r-.00000199*t*t*r*r;if(r<13&&t>=80&&t<=112)f-=(13-r)/4*Math.sqrt(Math.max(0,(17-Math.abs(t-95))/17));else if(r>85&&t>=80&&t<=87)f+=(r-85)/10*(87-t)/5;}if(f>140)throw Error('Extreme input combination: outside this tool’s conservative heat-index display range. Consult your weather service.');return {f,c:fToC(f),method}}
export function dewPoint(temp,unit,humidity){let t=fToC(fahrenheit(temp,unit)),r=numeric(humidity,'Relative humidity');if(t< -40-1e-9||t>50+1e-9||r<=0||r>100)throw Error('Use −40 to 50°C and RH greater than 0%, up to 100%.');let g=Math.log(r/100)+17.625*t/(243.04+t),c=243.04*g/(17.625-g);if(c< -40-1e-8)throw Error('Calculated dew point is below this approximation’s −40°C bound.');return {c,f:cToF(c)}}
function date(s){if(typeof s!=='string'||!/^\d{4}-\d{2}-\d{2}$/.test(s))throw Error('Enter a Gregorian date.');let y=Number(s.slice(0,4));if(y<1900||y>2100)throw Error('Years 1900–2100 only.');let t=Date.parse(s+'T00:00:00Z');if(!Number.isFinite(t)||new Date(t).toISOString().slice(0,10)!==s)throw Error('Invalid Gregorian date.');return t}
export function civilDays(start,end){let a=date(start),b=date(end),days=(b-a)/86400000;return {days,inclusive:Math.abs(days)+1,startDay:['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'][new Date(a).getUTCDay()],endDay:['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'][new Date(b).getUTCDay()]}}
export const periodicRows=[
[1,,,,,,,,,,,,,,,,,2],
[3,4,,,,,,,,,,,5,6,7,8,9,10],
[11,12,,,,,,,,,,,13,14,15,16,17,18],
[19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36],
[37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54],
[55,56,'57–71',72,73,74,75,76,77,78,79,80,81,82,83,84,85,86],
[87,88,'89–103',104,105,106,107,108,109,110,111,112,113,114,115,116,117,118],
[null,null,null,...Array.from({length:15},(_,i)=>57+i)],
[null,null,null,...Array.from({length:15},(_,i)=>89+i)]
];
export function shaftPower(torque,rpm){torque=numeric(torque,'Torque (N·m)');rpm=numeric(rpm,'Speed (rpm)');if(torque<0||torque>10000000||rpm<0||rpm>1000000)throw Error('Use non-negative torque and speed within the displayed bounds.');let w=torque*2*Math.PI*rpm/60;return {kw:w/1000,hp:w/745.6998715822702,ps:w/735.49875}}
