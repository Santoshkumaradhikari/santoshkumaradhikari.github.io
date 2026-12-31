// Descriptive statistics and simple OLS with intercept. Local finite bounded data.
const token=/^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?$/;
export function parseData(text,paired=false){
 if(typeof text!=='string'||text.length>1000000)throw Error('Enter at most 1 MB of plain numeric text.');
 if(/^[,;]|[,;]$|[,;]\s*[,;]/.test(text.trim()))throw Error('Missing numeric value between separators.');
 const lines=text.trim().split(/\r?\n/).filter(l=>l.trim());if(!lines.length)throw Error('Enter numeric observations.');
 let rows=paired?lines.map((l,i)=>{const p=l.trim().split(/(?:\s*,\s*|\s+|\s*;\s*)/);if(p.length!==2)throw Error('Row '+(i+1)+' must contain exactly X and Y.');return p}):text.trim().split(/[,;\s]+/).map(v=>[v]);
 if(rows.length>10000||rows.length<2)throw Error('Enter 2–10,000 observations.');
 const num=s=>{if(!token.test(s))throw Error('Invalid number: '+s.slice(0,40));let n=Number(s);if(!Number.isFinite(n)||Math.abs(n)>1e12||(n!==0&&Math.abs(n)<1e-100))throw Error('Values must be finite, at most 10¹² in magnitude, and zero or at least 10⁻¹⁰⁰ in magnitude.');if(n===0&&/[1-9]/.test(s.split(/[eE]/)[0]))throw Error('Number too small for this numeric format.');return n};
 return rows.map(r=>r.map(num));
}
function sum(values){let s=0,c=0;for(const x of values){let y=x-c,t=s+y;c=(t-s)-y;s=t}return s}
const quant=(sorted,p)=>{let i=(sorted.length-1)*p,j=Math.floor(i);return sorted[j]+(sorted[Math.min(j+1,sorted.length-1)]-sorted[j])*(i-j)};
export function describe(v){
 if(!Array.isArray(v)||v.length<2||v.length>10000||v.some(x=>!Number.isFinite(x)||Math.abs(x)>1e12||(x!==0&&Math.abs(x)<1e-100)))throw Error('Enter 2–10,000 bounded numbers.');
 const n=v.length,sorted=[...v].sort((a,b)=>a-b),avg=sum(v)/n,ss=sum(v.map(x=>(x-avg)**2));
 if(!Number.isFinite(ss)||(ss===0&&sorted[0]!==sorted[n-1]))throw Error('Spread outside reliable floating-point range.');
 return {n,mean:avg,min:sorted[0],q1:quant(sorted,.25),median:quant(sorted,.5),q3:quant(sorted,.75),max:sorted[n-1],range:sorted[n-1]-sorted[0],sampleVariance:ss/(n-1),sampleSD:Math.sqrt(ss/(n-1)),populationVariance:ss/n,populationSD:Math.sqrt(ss/n),iqr:quant(sorted,.75)-quant(sorted,.25),meanSE:Math.sqrt(ss/(n-1)/n),ss};
}
export function fit(rows){
 if(rows.length<3)throw Error('Regression needs at least three paired observations.');
 const x=rows.map(r=>r[0]),y=rows.map(r=>r[1]),a=describe(x),b=describe(y),n=x.length;
 if(a.ss===0)throw Error('Regression requires variation in X.');
 const cov=sum(x.map((v,i)=>(v-a.mean)*(y[i]-b.mean))),slope=cov/a.ss,intercept=b.mean-slope*a.mean,pred=x.map(v=>b.mean+slope*(v-a.mean)),residual=y.map((v,i)=>v-pred[i]),sse=sum(residual.map(v=>v*v));
 const r=b.ss===0?null:Math.max(-1,Math.min(1,(cov/Math.sqrt(a.ss))/Math.sqrt(b.ss))),r2=b.ss===0?null:Math.max(0,Math.min(1,1-sse/b.ss));
 if([slope,intercept,sse,...pred,...residual].some(v=>!Number.isFinite(v)))throw Error('Fit outside reliable numeric range.');
 return {n,slope,intercept,r,r2,sse,residualSD:Math.sqrt(sse/(n-2)),rmse:Math.sqrt(sse/n),x:a,y:b,pred,residual};
}
