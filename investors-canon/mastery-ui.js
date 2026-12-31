(function(){
'use strict';
const lessons=window.CanonMasteryLessons,$=id=>document.getElementById(id),key='canon-mastery-study-v1';
const q=[
[1,'7','A historical correlation between loan growth and future share prices is negative. What can the result establish by itself?',['The policy caused the price decline','An association in the defined sample','The next month’s return is certain'],1,'Correlation alone does not identify causation or a reliable forecast.'],
[1,'10','A displayed order book has 300 shares offered at Rs 100 and 200 at Rs 102. What gross cash buys 400 shares if those orders fill unchanged?',['Rs 40,200','Rs 40,000','Rs 40,800'],0,'300×100 + 100×102 = Rs 40,200; no actual fill is guaranteed.'],
[1,'15','Five shares originally trade at Rs 300. One new share is offered at Rs 100 for every five old shares. What is the theoretical ex-rights price under full subscription and unchanged total value?',['Rs 300','Rs 200','Rs 266.67'],2,'(5×300+100)/6 = Rs 266.67. This is a theoretical price, not observed execution.'],
[1,'16','A fund share is bought for Rs 10, pays Rs 1 cash and is sold for Rs 11. Ignore fees and taxes. Total return?',['20%','10%','2%'],0,'(11+1−10)/10 = 20%.'],
[1,'17','A bond promises Rs 110 at the end of one year. Under a 10% annual discount rate, what is its present value?',['Rs 121','Rs 100','Rs 99'],1,'110/1.10 = 100. Expected payment and discount rate are assumptions.'],
[1,'21','A broker identifier appears in an unusual trading-volume event. What is justified?',['The broker is the beneficial owner','The trade is definitively illegal','Investigate; broker-level evidence alone does not establish ownership or motive'],2,'Volume anomalies and broker IDs cannot by themselves prove manipulation.'],

[2,'25','A company has assets of Rs 500 and liabilities of Rs 320. What is total equity?',['Rs 820','Rs 180','Rs 320'],1,'Assets = liabilities + equity; 500−320=180.'],
[2,'26','Ordinary shareholders’ earnings total Rs 150m; weighted-average ordinary shares are 50m. What is basic EPS before other adjustments?',['Rs 3','Rs 0.33','Rs 150'],0,'150m/50m = Rs 3 per share.'],
[2,'27','Revenue and accounting profit rise, but operating cash flow falls. What is the best response?',['It proves fraud','Ignore cash flow','Reconcile working capital, noncash items and one-offs'],2,'A cash-profit bridge is required; the observation alone does not prove intent.'],
[2,'43','Available debt-service cash flow is Rs 120m and annual principal plus interest due is Rs 100m. DSCR?',['0.83×','1.20×','20×'],1,'120/100=1.20× under the stated cash-flow definition.'],
[2,'46','A perpetual cash flow next year is Rs 10, with constant growth 2% and discount rate 7%. What is the model’s present value?',['Rs 200','Rs 142.86','Rs 500'],0,'10/(0.07−0.02)=Rs 200, assuming a continuing stream and r>g.'],
[2,'48','Why is a Gordon growth dividend model invalid with discount rate 5% and perpetual growth 6%?',['It ignores all future dividends','Its valuation must be exactly Rs 0','The constant-growth series does not converge under these assumptions'],2,'The standard positive perpetual-growth formula requires r>g.'],

[3,'56','A planning rule permits a 0.5× average daily volume position. What follows?',['Guaranteed exit in five trading sessions','A ceiling for planning only; actual fills depend on liquidity','A guaranteed return'],1,'Historical simulations do not guarantee an executable exit.'],
[3,'59','Two equally weighted assets have volatilities 20% and 20%, with correlation zero. Portfolio volatility?',['20%','10%','Approximately 14.14%'],2,'Variance=.25×.04+.25×.04=.02; square root≈.1414.'],
[3,'61','If two risky assets are perfectly positively correlated, holding both alone guarantees what?',['No reduction below the weighted volatility in a long-only portfolio','A risk-free portfolio','A fixed positive return'],0,'For positive weights and correlation +1, volatility is the weighted sum; no covariance diversification benefit.'],
[3,'64','What does a Canon Score of 80 mean?',['An 80% probability of gain','A structured score under the rubric; not a calibrated probability','A lower-risk investment than every score of 79'],1,'The current score is not independently calibrated to probabilities or returns.'],
[3,'79','A researcher selects thresholds after looking at all evaluation outcomes. What is the central concern?',['The sample is too large','Diversification is impossible','Data mining and overfitting; the evaluation is not cleanly out-of-sample'],2,'A genuinely held-out or prospective test needs rules set before outcomes.'],
[3,'80','A complex score has no better after-cost performance than a simple equal-weight strategy in its independent evaluation. What should be reported?',['The negative result and uncertainty','Only the favorable subperiods','Change the archived predictions'],0,'A fair comparison preserves the protocol, failures and uncertainty.'],

[4,'83','A preliminary annual profit and the later audited profit disagree. What should be preserved?',['Only the higher figure','Both dated records, their definitions and reconciliation','Only the more favorable score'],1,'Point-in-time evidence and subsequent audited information must be labelled separately.'],
[4,'99','A fictional base valuation is Rs 100, bear Rs 60, bull Rs 140. A market price is Rs 90. What conclusion is justified?',['The share must rise to Rs 100','The loss cannot exceed Rs 30','The scenario range communicates sensitivity; outcomes remain uncertain'],2,'Model scenarios are conditional estimates, not guaranteed outcomes.'],
[4,'103','A Rs 100,000 illustrative portfolio has an entered 8% single-position ceiling. What ceiling is implied by arithmetic?',['Rs 8,000','Rs 80,000','Rs 800'],0,'0.08×100,000=8,000. The chosen ceiling is not proven optimal.'],
[4,'104','A price rises from Rs 100 to Rs 110 while paying Rs 5 cash per share; fees/tax ignored. Holding-period total return?',['10%','15%','5%'],1,'(110+5−100)/100=15%.'],
[4,'105','Which date must determine whether a company filing can enter a genuinely point-in-time model?',['The year in its filename','The date a later researcher downloaded it','The time the information was available to the model under the protocol'],2,'A financial period end is not necessarily the date investors could know the report.'],
[4,'117','Which result is sufficient to claim independent prospective validation of a scoring model?',['None of the listed software or historical checks alone','Correct arithmetic in a synthetic test','A retrospectively chosen winning case'],0,'Validation requires predefined independent outcome tests and appropriate benchmarks, not arithmetic alone.']
];
if(!Array.isArray(lessons)||lessons.length!==778){$('storeStatus').textContent='Lesson data unavailable. Use the study guide.';return}
let available=new Set(lessons.map(x=>x.id)),state={done:[],scores:{}},storage=true;
try{let v=JSON.parse(localStorage.getItem(key)||'null');if(v&&Array.isArray(v.done)){state.done=[...new Set(v.done.filter(x=>available.has(x)))];for(let i=1;i<=4;i++){let s=v.scores?.[i];if(Number.isInteger(s)&&s>=0&&s<=6)state.scores[i]=s}}}catch(e){storage=false}
function save(){try{localStorage.setItem(key,JSON.stringify(state));if(storage)$('storeStatus').textContent='Progress saved on this browser.';else storage=true}catch(e){storage=false;$('storeStatus').textContent='Browser storage is unavailable; download progress before closing.'}}
let page=0,size=15;
const done=()=>new Set(state.done);
function el(tag,text){let n=document.createElement(tag);if(text!==undefined)n.textContent=text;return n}
function link(text,href){let a=el('a',text);a.href=href;return a}
function download(name,txt,type){let url=URL.createObjectURL(new Blob([txt],{type})),a=el('a');a.href=url;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),1000)}
function chapterLink(ch){let match=lessons.find(x=>x.id.startsWith(ch+'.'));return match?match.link.split('#')[0]:'study-guide.html'}
function render(){
 let term=$('lessonQuery').value.trim().toLowerCase(),v=$('volumeFilter').value,t=$('topicFilter').value,d=done();
 let filtered=lessons.filter(x=>(!v||String(x.volume)===v)&&(!t||x.topic===t)&&(!$('unfinishedOnly').checked||!d.has(x.id))&&(!term||(x.id+' '+x.title+' '+x.outcome).toLowerCase().includes(term)));
 let total=filtered.length;page=Math.max(0,Math.min(page,Math.max(0,Math.ceil(total/size)-1)));
 $('progress').value=d.size;$('progressText').textContent=d.size+' of '+lessons.length+' lessons self-marked complete.';
 $('listStatus').textContent=total?'Showing '+(page*size+1)+'–'+Math.min(total,(page+1)*size)+' of '+total+' matching lessons.':'No matching lessons.';
 $('lessonList').replaceChildren();for(let row of filtered.slice(page*size,(page+1)*size)){
 let a=el('div');a.className='lesson';let h=el('h3');h.append(link(row.id+' · '+row.title,row.link));a.append(h,el('p','Volume '+row.volume+' · '+row.topic),el('p',row.outcome));
 let l=el('label'),c=el('input');c.type='checkbox';c.checked=d.has(row.id);c.id='done-'+row.id;l.htmlFor=c.id;l.append(c,document.createTextNode(' Self-mark lesson '+row.id+' complete'));c.onchange=()=>{let x=done();if(c.checked)x.add(row.id);else x.delete(row.id);state.done=[...x];save();if($('unfinishedOnly').checked)render();else{$('progressText').textContent=x.size+' of '+lessons.length+' lessons self-marked complete.';$('progress').value=x.size}};a.append(l);$('lessonList').append(a)}
 $('prevLesson').disabled=page===0;$('nextLesson').disabled=(page+1)*size>=total;
}
for(let t of [...new Set(lessons.map(x=>x.topic))].sort()){let o=el('option',t);o.value=t;$('topicFilter').append(o)}
for(let id of ['lessonQuery','volumeFilter','topicFilter','unfinishedOnly'])$(id).addEventListener(id==='lessonQuery'?'input':'change',()=>{page=0;render()})
$('prevLesson').onclick=()=>{page--;render()};$('nextLesson').onclick=()=>{page++;render()};
$('exportProgress').onclick=()=>download('canon-study-progress.json',JSON.stringify({schema:'canon-mastery-study-v1',done:state.done,scores:state.scores,notice:'Self-reported study; not independent assessment.'},null,2),'application/json');
let quiz=[],activeVolume=0,locked=false;
$('quizVolume').onchange=()=>{if(quiz.length)$('quizStatus').textContent='Current attempt unchanged. Start / restart to use selected volume.'}
$('startQuiz').onclick=()=>{activeVolume=Number($('quizVolume').value);quiz=q.filter(x=>x[0]===activeVolume);locked=false;$('quizArea').replaceChildren();
 quiz.forEach((x,i)=>{let fs=el('fieldset'),legend=el('legend',(i+1)+'. '+x[2]);fs.append(legend);
 x[3].forEach((o,j)=>{let l=el('label');l.className='answer';let inp=el('input');inp.type='radio';inp.name='cq-'+i;inp.value=j;l.append(inp,document.createTextNode(o));fs.append(l)});let fb=el('p');fb.id='feedback-'+i;fb.hidden=true;fs.append(fb);$('quizArea').append(fs)})
 $('gradeQuiz').disabled=false;$('quizStatus').textContent='Answer all six questions; unanswered questions count as incorrect. Previous score: '+(state.scores[activeVolume]??'not yet attempted')+'.';
};
$('gradeQuiz').onclick=()=>{if(locked||!quiz.length)return;locked=true;let total=0;quiz.forEach((x,i)=>{let sel=document.querySelector('input[name="cq-'+i+'"]:checked'),correct=sel&&Number(sel.value)===x[4];if(correct)total++;let fb=$('feedback-'+i);fb.hidden=false;fb.textContent=(correct?'Correct. ':sel?'Incorrect. ':'Not answered. ')+'Answer: '+x[3][x[4]]+'. '+x[5]+' ';fb.append(link('Review Chapter '+x[1],chapterLink(x[1])));document.querySelectorAll('input[name="cq-'+i+'"]').forEach(n=>n.disabled=true)});state.scores[activeVolume]=total;save();$('quizStatus').textContent='Volume '+activeVolume+': '+total+' / '+quiz.length+' correct. Review the feedback; repeat when ready.';$('gradeQuiz').disabled=true};
$('caseExport').onclick=()=>{let s=$('caseNotes').value.trim();if(!s){$('caseStatus').textContent='Enter notes before downloading.';return}if(s.length>30000){$('caseStatus').textContent='Limit case notes to 30,000 characters.';return}download('canon-capstone-notes.txt',s,'text/plain;charset=utf-8');$('caseStatus').textContent='Case notes prepared for local download. Not stored.'};
render();
if(!storage)$('storeStatus').textContent='Browser storage unavailable or invalid; study in this session and download progress.';
})();
