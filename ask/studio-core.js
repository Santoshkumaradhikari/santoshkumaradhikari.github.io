(function(global){"use strict";
const str=(x,n)=>{if(typeof x!=="string"&&typeof x!=="number")throw Error("Expected text or number");const v=String(x).trim();if(!v||v.length>n)throw Error("Text length");return v};
const num=x=>{if(typeof x!=="number"||!Number.isFinite(x)||Math.abs(x)>1e100)throw Error("Invalid number");return x};
const arr=(x,min,max)=>{if(!Array.isArray(x)||x.length<min||x.length>max)throw Error("Array size");return x};
function parse(s){if(s.length>24000)throw Error("Visual exceeds size limit");const x=JSON.parse(s),v={type:x.type,title:str(x.title,160),note:str(x.note,600)};
switch(v.type){case "table":v.labels=arr(x.columns,2,6).map(x=>str(x,80));v.rows=arr(x.rows,1,30).map(r=>arr(r,v.labels.length,v.labels.length).map(x=>str(x,300)));break;
case "bar":case "line":case "pie":v.labels=arr(x.labels,2,20).map(x=>str(x,100));v.values=arr(x.values,v.labels.length,v.labels.length).map(num);v.total=v.values.reduce((a,b)=>a+b,0);if(v.type==="pie"&&(v.total<=0||v.values.some(n=>n<0)))throw Error("Pie values must be nonnegative, with positive total");break;
case "map":v.points=arr(x.points,1,20).map(p=>{const lat=num(p.lat),lon=num(p.lon);if(Math.abs(lat)>90||Math.abs(lon)>180)throw Error("Coordinates out of range");return {label:str(p.label,100),lat,lon}});break;
case "diagram":v.labels=arr(x.labels,2,12).map(x=>str(x,160));break;default:throw Error("Unsupported visual type")}return v}
function extract(s){const visuals=[];let count=0;const text=s.replace(/^\s*```nepal-visual[ \t]*\r?\n([\s\S]*?)^\s*```[ \t]*(?:\r?\n|$)/gm,(_,j)=>{try{if(count++>=2)throw Error();visuals.push(parse(j));return "\n"}catch(e){return "\n[Visual data rejected: invalid or excess specification.]\n"}});return{text:text.trim(),visuals}}
function rows(v){if(v.type==="table")return [v.labels,...v.rows];if(v.type==="diagram")return [["Step","Description"],...v.labels.map((s,i)=>[i+1,s])];if(v.type==="map")return [["Place","Latitude","Longitude"],...v.points.map(p=>[p.label,p.lat,p.lon])];return [["Category","Value",...(v.type==="pie"?["Share (%)"]:[])],...v.labels.map((s,i)=>[s,v.values[i],...(v.type==="pie"?[100*v.values[i]/v.total]:[])])]}
function csv(v){return rows(v).map(row=>row.map(x=>{let s=String(x);if(typeof x==="string"&&/^\s*[=+\-@\t\r]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"'}).join(",")).join("\r\n")}
function route(keys,auto){const p=["gemini","groq","router"].filter(k=>keys[k]);return auto?p:p.slice(0,1)}
function retry(status){return [401,402,403,404,408,429].includes(status)||status>=500&&status<=599}
const api={parse,extract,rows,csv,route,retry};if(typeof module!=="undefined")module.exports=api;else global.AskStudio=api;
})(globalThis);
