const check=(c,m)=>{if(!c)throw Error(m)};
export function evaluateRegex(pattern,flags,text){
 check(typeof pattern==='string'&&pattern.length<=500,'Pattern limit: 500 characters.');
 check(typeof text==='string'&&text.length<=100000,'Input limit: 100,000 characters.');
 check(typeof flags==='string'&&/^[gimsuy]*$/.test(flags)&&new Set(flags).size===flags.length,'Use unique flags from g, i, m, s, u, y.');
 const r=new RegExp(pattern,flags),matches=[];let total=0,truncated=false;
 const save=(m)=>{const captures=Array.from(m,x=>x===undefined?null:String(x));total+=captures.reduce((n,x)=>n+(x?.length||0),0);if(total>200000||matches.length>=1000){truncated=true;return false}matches.push({index:m.index,match:captures[0],groups:captures.slice(1)});return true};
 if(!r.global){const m=r.exec(text);if(m)save(m);return {matches,truncated}}
 let m;while((m=r.exec(text))!==null){if(!save(m))break;if(m[0]===''){const p=r.lastIndex;r.lastIndex=p+(r.unicode&&p<text.length&&text.codePointAt(p)>0xffff?2:1)}}
 return {matches,truncated};
}
