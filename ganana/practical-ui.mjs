import {markdownTable,safeCsv,fieldNote} from './practical-core.mjs';
const $=id=>document.getElementById(id);
let table=null,note=null;
function download(name,text,type){let blob=new Blob([text],{type}),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),2000)}
function status(id,message,error=false){$(id).textContent=message;$(id).classList.toggle('warn',error)}
function invalidateTable(){table=null;$('csvSave').disabled=$('tableJson').disabled=true;$('tablePreview').replaceChildren();status('tableStatus','Input changed. Convert again.')}
$('md').addEventListener('input',invalidateTable);
$('convertMd').onclick=()=>{invalidateTable();try{table=markdownTable($('md').value);let fragment=document.createDocumentFragment();table.slice(0,25).forEach((row,i)=>{let tr=document.createElement('tr');row.forEach(c=>{let cell=document.createElement(i?'td':'th');cell.textContent=c;tr.append(cell)});fragment.append(tr)});$('tablePreview').append(fragment);$('csvSave').disabled=$('tableJson').disabled=false;status('tableStatus',table.length+' rows including header; preview up to 25. CSV formula-like cells are prefixed for safety.');}catch(e){status('tableStatus',e.message,true)}};
$('csvSave').onclick=()=>{if(table)download('ganana-table.csv',safeCsv(table),'text/csv;charset=utf-8')};
$('tableJson').onclick=()=>{if(table)download('ganana-table.json',JSON.stringify(table,null,2),'application/json')};
let ids=['site','date','observer','datum','instrument','conditions','observations','uncertainty','next'];
function invalidateNote(){note=null;$('noteSave').disabled=$('noteText').disabled=true;status('noteStatus','Input changed. Prepare note again.');$('notePreview').textContent=''}
ids.forEach(id=>$(id).addEventListener('input',invalidateNote));
$('prepare').onclick=()=>{invalidateNote();try{note=fieldNote(ids.map(id=>$(id).value));$('notePreview').textContent=Object.entries(note).map(([k,v])=>k+': '+v).join('\n\n');$('noteSave').disabled=$('noteText').disabled=false;status('noteStatus','Ready to download. No data saved to browser storage.')}catch(e){status('noteStatus',e.message,true)}};
$('noteSave').onclick=()=>{if(note)download('ganana-field-note.json',JSON.stringify(note,null,2),'application/json')};
$('noteText').onclick=()=>{if(note)download('ganana-field-note.txt',$('notePreview').textContent,'text/plain;charset=utf-8')};
function clock(){let d=new Date();$('clockNow').textContent='Device: '+d.toLocaleString()+'  ·  Nepal: '+new Intl.DateTimeFormat('en-GB',{timeZone:'Asia/Kathmandu',dateStyle:'medium',timeStyle:'medium'}).format(d)+'  ·  UTC: '+d.toISOString().slice(0,19).replace('T',' ')+' UTC'}
clock();let timer=setInterval(clock,1000);window.addEventListener('pagehide',()=>clearInterval(timer));
$('unicodeRun').onclick=()=>{$('unicodeResult').textContent=[...$('unicodeText').value].map(ch=>'U+'+ch.codePointAt(0).toString(16).toUpperCase().padStart(4,'0')+'  '+JSON.stringify(ch)).join('\n')};
$('unicodeText').oninput=()=>{$('unicodeResult').textContent=''};
