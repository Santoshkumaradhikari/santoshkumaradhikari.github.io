import {LIMITS,extractOffice,printable} from './office-core.mjs';
const $=id=>document.getElementById(id);let result=null,urls=[];
function clear(){result=null;for(let u of urls)URL.revokeObjectURL(u);urls=[];$('office-preview').replaceChildren();$('office-download').replaceChildren();$('office-print').disabled=true;$('office-status').textContent=''}
const element=(tag,text)=>{const el=document.createElement(tag);el.textContent=text;return el};
function offer(name,content,mime){const a=element('a','Download '+name);const u=URL.createObjectURL(new Blob([content],{type:mime}));urls.push(u);a.href=u;a.download=name;a.className='button';$('office-download').append(a)}
function render(){for(let section of result.sections){const box=document.createElement('section');box.append(element('h3',section.title));for(let item of section.items){if(item.type==='text'){box.append(element('p',item.text));continue}const wrap=document.createElement('div');wrap.className='table-scroll';const t=document.createElement('table');for(let row of item.rows){const tr=t.insertRow();for(let text of row)tr.insertCell().textContent=text}wrap.append(t);box.append(wrap)}$('office-preview').append(box)}
 offer('ganana-office-review.html',printable(result),'text/html;charset=utf-8');offer('ganana-office-review.json',JSON.stringify(result,null,2),'application/json');$('office-print').disabled=false;
 $('office-status').textContent=result.kind.toUpperCase()+' · '+result.sections.length+' section(s), '+result.chars.toLocaleString()+' character units, '+result.cells.toLocaleString()+' extracted cells. Review before printing; stored content may be incomplete or hidden in the original.'}
$('office-file').addEventListener('change',clear);
$('office-open').onclick=async()=>{clear();let file=$('office-file').files[0];if(!file||!file.size||file.size>LIMITS.input){$('office-status').textContent='Choose one non-empty Office file up to 32 MiB.';return}
 const ext=/\.(docx|xlsx|pptx)$/i.exec(file.name)?.[1].toLowerCase();if(!ext){$('office-status').textContent='Choose DOCX, XLSX or PPTX. Legacy and macro-enabled files are not supported.';return}
 $('office-open').disabled=$('office-file').disabled=true;$('office-status').textContent='Reading locally…';try{result=await extractOffice(new Uint8Array(await file.arrayBuffer()),ext);render()}catch(e){clear();$('office-status').textContent=e.message||'Could not read this file.'}finally{$('office-open').disabled=$('office-file').disabled=false}};
$('office-print').onclick=()=>{if(result)window.print()};
