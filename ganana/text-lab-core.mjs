// Deliberately limited lexical HTML extraction, never builds an HTML DOM.
const check=(ok,msg)=>{if(!ok)throw Error(msg)};
const entities=Object.freeze({amp:'&',lt:'<',gt:'>',quot:'"',apos:"'",nbsp:' ',copy:'©',reg:'®',ndash:'–',mdash:'—',hellip:'…',bull:'•',euro:'€',pound:'£'});
export function decodeEntities(s){return s.replace(/&(#x[\da-fA-F]{1,6}|#\d{1,7}|[A-Za-z][A-Za-z0-9]{1,20});/g,(whole,key)=>{if(key.startsWith('#')){let n=key[1]?.toLowerCase()==='x'?parseInt(key.slice(2),16):Number(key.slice(1));return n>0&&n<=0x10ffff&&!(n>=0xd800&&n<=0xdfff)?String.fromCodePoint(n):'�'}return Object.hasOwn(entities,key)?entities[key]:whole})}
const rawTags=new Set(['script','style','textarea','title','xmp','iframe','noscript']);
const skip=new Set(['script','style','head','iframe','object','embed','template','noscript','svg','math','canvas','audio','video','title','textarea','xmp','plaintext']);
const blocks=new Set(['p','div','article','section','main','header','footer','aside','nav','blockquote','ul','ol','table','tr','pre','figure','figcaption','dl','dt','dd']);
const escapeMd=s=>s.replace(/[&<>]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;'}[c])).replace(/[\\`*_{}\[\]()#+.!|~=-]/g,c=>'\\'+c);
// A quote-aware lexical tag reader. Unknown attributes and URL values are never used.
function readTag(s,start){let i=start+1,quote='';for(;i<s.length;i++){let c=s[i];if(quote){if(c===quote)quote='';continue}if(c==='"'||c==="'"){quote=c;continue}if(c==='>')return {end:i+1,body:s.slice(start+1,i)};if(c==='<')throw Error('Malformed tag: nested < before >.');}throw Error('Unterminated HTML tag.')}
export function htmlExtract(source,mode='text'){
 check(typeof source==='string'&&source.length<=200000,'HTML source must be at most 200,000 characters.');check(['text','markdown'].includes(mode),'Unsupported output mode.');
 const md=mode==='markdown',chunks=[],ignored=[];let i=0,count=0,output=0;
 const put=s=>{output+=s.length;check(output<=800000,'Extracted text limit exceeded.');chunks.push(s)};
 const line=()=>put('\n'),text=s=>{let v=decodeEntities(s).replace(/[\t\n\r\f ]+/g,' ');put(md?escapeMd(v):v)};
 while(i<source.length){
  if(source[i]!=='<'){let j=source.indexOf('<',i);if(j<0)j=source.length;if(!ignored.length)text(source.slice(i,j));i=j;continue}
  if(source.startsWith('<!--',i)){let j=source.indexOf('-->',i+4);check(j>=0,'Unterminated HTML comment.');i=j+3;continue}
  if(!/^<\/?[A-Za-z]|^<![A-Za-z]/.test(source.slice(i,i+4))){if(!ignored.length)text('<');i++;continue}
  const tag=readTag(source,i);i=tag.end;check(++count<=25000,'Too many HTML tokens.');
  if(/^!doctype\b/i.test(tag.body))continue;
  let m=/^(\/?)\s*([a-zA-Z][a-zA-Z0-9:-]*)(?:\s|\/|$)/.exec(tag.body);if(!m){if(!ignored.length)text('<'+tag.body+'>');continue}
  const closing=m[1]==='/',name=m[2].toLowerCase(),selfClose=/\/\s*$/.test(tag.body);
  if(ignored.length){
   if(closing&&name===ignored.at(-1))ignored.pop();
   else if(!closing&&name==='plaintext')break;
   else if(!closing&&rawTags.has(name)){const re=new RegExp('</'+name+'(?=[\\s/>])','ig');re.lastIndex=i;const hit=re.exec(source);if(!hit)break;i=readTag(source,hit.index).end;}
   else if(!closing&&!selfClose&&skip.has(name)&&name!=='embed')ignored.push(name);continue;
  }
  if(skip.has(name)){
   if(!closing&&name==='plaintext')break;
   if(!closing&&!['embed'].includes(name)){
    // Raw-text elements ignore apparent markup until their closing tag.
    if(rawTags.has(name)){
      const re=new RegExp('</'+name+'(?=[\\s/>])','ig');re.lastIndex=i;const hit=re.exec(source);if(!hit)break;const close=readTag(source,hit.index);i=close.end;
    }else if(!selfClose)ignored.push(name);
   }
   continue;
  }
  if(name==='br'||name==='hr'){line();continue}
  if(/^h[1-6]$/.test(name)){line();if(!closing&&md)put('#'.repeat(Number(name[1]))+' ');continue}
  if(name==='li'){line();if(!closing)put(md?'- ':'• ');continue}
  if(blocks.has(name)){line();continue}
  if(['td','th'].includes(name)&&closing){put(md?'  ':'\t');continue}
  // All other tags are discarded, including link targets, image sources and event handlers.
 }
 return {text:chunks.join('').replace(/[ \t]+\n/g,'\n').replace(/\n[ \t]+/g,'\n').replace(/\n{3,}/g,'\n\n').trim(),tokens:count,mode,limitations:'Lexical approximation, not browser-rendered text; hidden content may appear and complex/malformed structures may be omitted. Attributes and resource URLs ignored.'};
}
const stop=new Set(('a an and are as at be by for from has have he her his i in is it its of on or our she that the their them this to was we were will with you your').split(' '));
const words=s=>s.toLocaleLowerCase('en').match(/[\p{L}\p{M}\p{N}]+/gu)||[];
export function extractive(text,count=3){
 check(typeof text==='string'&&text.length<=100000&&text.trim(),'Enter non-empty text up to 100,000 characters.');check(Number.isInteger(count)&&count>=1&&count<=10,'Choose 1–10 sentences.');
 let s;
 if(typeof Intl.Segmenter==='function')s=Array.from(new Intl.Segmenter(undefined,{granularity:'sentence'}).segment(text),x=>x.segment.trim()).filter(Boolean);
 else s=text.match(/[^.!?।\n]+[.!?।]?/gu)?.map(x=>x.trim()).filter(Boolean)||[];
 check(s.length&&s.length<=3000,'Enter between 1 and 3,000 identifiable sentences.');
 const tokens=s.map(t=>words(t).filter(w=>!stop.has(w)&&w.length>1)),freq=new Map();for(const a of tokens)for(const w of a)freq.set(w,(freq.get(w)||0)+1);
 const scores=tokens.map((a,i)=>({i,score:a.length?[...new Set(a)].reduce((sum,w)=>sum+(freq.get(w)||0),0)/Math.sqrt(a.length):0}));
 const chosen=scores.sort((a,b)=>b.score-a.score||a.i-b.i).slice(0,count).sort((a,b)=>a.i-b.i);
 return {sentences:chosen.map(x=>s[x.i]),indices:chosen.map(x=>x.i+1),total:s.length,method:'Frequency-based extractive heuristic; original sentences only, source order retained. Not an AI or factual verification.'};
}
export function printableText(text){check(typeof text==='string'&&text.length<=800000,'Printable text limit exceeded.');const e=text.replace(/[&<>]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;'}[c]));return '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="default-src \'none\'; style-src \'unsafe-inline\'; base-uri \'none\'; form-action \'none\'"><title>Ganana text review</title><style>body{margin:25px;font:15px/1.6 system-ui,sans-serif;color:#111}pre{font:inherit;white-space:pre-wrap;overflow-wrap:anywhere}</style></head><body><h1>Ganana extracted text</h1><p>Text-only approximation (not original page layout). Review before printing.</p><pre>'+e+'</pre></body></html>'}
