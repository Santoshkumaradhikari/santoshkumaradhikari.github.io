import {htmlExtract,extractive,printableText} from './text-lab-core.mjs';
const $=id=>document.getElementById(id);let output='',mime='text/plain;charset=utf-8',filename='ganana-text.txt',worker=null,timer=null,urls=[];
function stop(){if(worker){worker.terminate();worker=null}clearTimeout(timer);timer=null;$('regex-cancel').disabled=true;$('regex-run').disabled=false}
function clear(){output='';$('lab-output').value='';$('lab-save').disabled=true;$('lab-print').disabled=true;for(let u of urls)URL.revokeObjectURL(u);urls=[]}
function say(t){$('lab-status').textContent=t}
function display(s,msg,name,type='text/plain;charset=utf-8'){clear();output=s;filename=name;mime=type;$('lab-output').value=s;$('lab-save').disabled=false;$('lab-print').disabled=type==='application/json';say(msg);$('lab-output').scrollIntoView({block:'nearest'})}
$('html-run').onclick=()=>{stop();clear();try{let mode=$('html-mode').value,r=htmlExtract($('html-source').value,mode);display(r.text,r.tokens+' markup tokens examined. '+r.limitations,mode==='markdown'?'ganana-source.md':'ganana-source.txt',mode==='markdown'?'text/markdown;charset=utf-8':'text/plain;charset=utf-8')}catch(e){say(e.message)}};
$('summarize-run').onclick=()=>{stop();clear();try{let r=extractive($('summary-source').value,Number($('summary-count').value));display(r.sentences.join('\n\n'),r.sentences.length+' of '+r.total+' sentences (source positions '+r.indices.join(', ')+'). '+r.method,'ganana-extract.txt')}catch(e){say(e.message)}};
$('regex-run').onclick=()=>{stop();clear();const pattern=$('regex-pattern').value,flags=$('regex-flags').value,text=$('regex-source').value;if(pattern.length>500||text.length>100000||!/^[gimsuy]*$/.test(flags)||new Set(flags).size!==flags.length){say('Check pattern/input limits and unique flags g i m s u y.');return}
 try{const w=new Worker(new URL('./regex-worker.mjs',import.meta.url),{type:'module'});worker=w;$('regex-run').disabled=false;$('regex-cancel').disabled=false;say('Testing in an isolated worker…');
  w.onmessage=e=>{if(worker!==w)return;stop();const r=e.data;if(!r.ok){say(r.error);return}display(JSON.stringify(r,null,2),r.matches.length+' match result(s). '+(r.truncated?'Output limit reached; results truncated. ':'')+'Indices count UTF-16 code units; null means unmatched capture.','ganana-regex.json','application/json')};
  w.onerror=()=>{if(worker===w){stop();say('Regex worker unavailable. Reload or use a supported browser.')}};
  timer=setTimeout(()=>{if(worker===w){stop();say('Regex exceeded the 750 ms worker budget and was stopped. Shorten the input or simplify the pattern.')}},750);
  w.postMessage({pattern,flags,text});
 }catch(e){stop();say('Regex worker unavailable. '+e.message)}};
$('regex-cancel').onclick=()=>{stop();clear();say('Regex stopped.')};
for(let id of ['html-source','html-mode','summary-source','summary-count','regex-pattern','regex-flags','regex-source'])$(id).addEventListener('input',()=>{stop();clear();say('Inputs changed. Run the selected tool again.')});
$('lab-save').onclick=()=>{let u=URL.createObjectURL(new Blob([output],{type:mime}));urls.push(u);let a=document.createElement('a');a.href=u;a.download=filename;a.click()};

$('lab-print').onclick=()=>{let u=URL.createObjectURL(new Blob([printableText(output)],{type:'text/html;charset=utf-8'}));urls.push(u);let a=document.createElement('a');a.href=u;a.download='ganana-extracted-print.html';a.click()};
