// Local plain-text table and field-note tools. No networking.
const max=100000;
function bounded(s,n,label){if(typeof s!=='string'||s.length>n)throw Error(label+' exceeds its text limit.');return s}
function splitRow(line){
  let s=line.trim(),fields=[],part='';
  if(s[0]==='|')s=s.slice(1);
  if(s.endsWith('|')&&!/(?:^|[^\\])(?:\\\\)*\\\|$/.test(s))s=s.slice(0,-1);
  for(let i=0;i<s.length;i++){let c=s[i];if(c==='\\'&&['|','\\'].includes(s[i+1])){part+=s[i+1];i++;}else if(c==='|'){fields.push(part.trim());part='';}else part+=c;}
  fields.push(part.trim());return fields;
}
export function markdownTable(text){
 let lines=bounded(text,max,'Table').trim().split(/\r?\n/);
 if(lines.length<2||lines.length>1002||lines.some(l=>!l.includes('|')||!l.trim()))throw Error('Enter one pipe-delimited table, with header and separator (up to 1,000 body rows).');
 let rows=lines.map(splitRow),n=rows[0].length;
 if(n<2||n>50||rows.some(r=>r.length!==n))throw Error('Every row must have the same 2–50 columns.');
 if(!rows[1].every(x=>/^:?-{3,}:?$/.test(x)))throw Error('Second row must contain Markdown alignment separators, such as --- or :---:.');
 return [rows[0],...rows.slice(2)];
}
// Prefix potential spreadsheet formulas, including leading whitespace/control chars.
// Data is deliberately text; this may alter cells on import. JSON preserves original content.
export function safeCsv(rows){return rows.map(row=>row.map(v=>{let s=String(v);if(/^[\s\u0000-\u0020]*[=+\-@]/u.test(s)||/^[\t\r\n]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"'}).join(',')).join('\r\n')+'\r\n'}
export function fieldNote(vals){
 let [site,date,observer,datum,instrument,conditions,observations,uncertainty,next]=vals;
 site=bounded(site,200,'Site').trim();date=bounded(date,10,'Date');
 if(!site||!/^\d{4}-\d{2}-\d{2}$/.test(date)||!Number.isFinite(Date.parse(date))||new Date(date).toISOString().slice(0,10)!==date)throw Error('Enter a site and actual Gregorian date.');
 let fields=[observer,datum,instrument,conditions,observations,uncertainty,next].map((s,i)=>bounded(s,i===4?20000:2000,'Note field').trim());
 if(!fields[4])throw Error('Record at least one observation.');
 return {schema:'ganana-field-note-v1',site,date,observer:fields[0],referenceDatum:fields[1],instrument:fields[2],conditions:fields[3],observations:fields[4],uncertainty:fields[5],nextActions:fields[6],notice:'User-entered notes; not a cadastral survey, legal certificate or verified measurement.'};
}
