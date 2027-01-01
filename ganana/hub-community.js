'use strict';
(() => {
  const $=id=>document.getElementById(id), root=$('tools-studio');
  if(!root||!window.GananaToolkit||!window.GananaStudios)return;
  const el=(tag,text,cls)=>{let n=document.createElement(tag);if(text)n.textContent=text;if(cls)n.className=cls;return n};
  const groups=[
    {id:'nepal',title:'Nepal & language',np:'नेपाल तथा भाषा',icon:'अ',tone:'red',sub:'Calendar, exchange rates, Nepali typing',aliases:'nepal nepali patro calendar date bs ad rupee nrb preeti unicode नेपाली पात्रो मिति भाषा विनिमय दर',featured:['studio-18','studio-14','studio-2']},
    {id:'money',title:'Money & banking',np:'पैसा तथा बैंकिङ',icon:'रु',tone:'green',sub:'Loans, deposits, remittance, household budget',aliases:'loan finance emi mortgage interest savings money bank पैसा ऋण ब्याज बचत किस्ता रेमिट्यान्स',featured:['loan','compound','remittance']},
    {id:'land',title:'Land & measurement',np:'जग्गा तथा नापी',icon:'m²',tone:'gold',sub:'Ropani, bigha, valuation, map & survey',aliases:'jagga napi naapi area ropani aana bigha kattha land जग्गा नापी रोपनी आना बिघा कट्ठा धुर क्षेत्रफल',featured:['land-unit','studio-0','land-price']},
    {id:'documents',title:'PDF & documents',np:'कागजात तथा PDF',icon:'▤',tone:'violet',sub:'Scan, merge, convert, print, write',aliases:'pdf document file ocr scan print cv कागजात फोटो स्क्यान प्रिन्ट',featured:['studio-1','studio-8','studio-3']},
    {id:'math',title:'Math & science',np:'गणित तथा विज्ञान',icon:'∑',tone:'blue',sub:'Equations, statistics, chemistry, graphs',aliases:'math mathematics science formula statistics गणित विज्ञान सूत्र प्रतिशत तथ्याङ्क',featured:['studio-17','studio-statistics','studio-6']},
    {id:'engineering',title:'Engineering & construction',np:'इन्जिनियरिङ तथा निर्माण',icon:'⌂',tone:'gold',sub:'Building materials, quantities, energy',aliases:'engineering civil construction house brick concrete steel घर निर्माण इँटा सिमेन्ट इन्जिनियरिङ',featured:['house-cost','concrete','studio-10']},
    {id:'business',title:'Business & investment',np:'व्यवसाय तथा लगानी',icon:'↗',tone:'green',sub:'Profit, taxes, shares, project valuation',aliases:'investment finance business tax stock share nepse profit vat व्यवसाय लगानी सेयर शेयर कर नाफा',featured:['stock-trade','profit','vat']},
    {id:'media',title:'Media & digital',np:'मिडिया तथा डिजिटल',icon:'◇',tone:'cyan',sub:'Photos, video, audio, file utilities',aliases:'image media photo video digital text regex फोटो भिडियो डिजिटल',featured:['studio-9','studio-7','studio-16']},
    {id:'study',title:'Learning & productivity',np:'अध्ययन तथा योजना',icon:'✓',tone:'indigo',sub:'Grades, quizzes, planning, study tools',aliases:'learning education marks gpa quiz study school notes planning शिक्षा अध्ययन ग्रेड अंक परीक्षा योजना',featured:['marks','studio-practice','studio-productivity','studio-11']},
    {id:'health',title:'Health & fitness',np:'स्वास्थ्य तथा फिटनेस',icon:'+',tone:'rose',sub:'Educational estimates, fitness arithmetic',aliases:'health fitness bmi bmr running exercise स्वास्थ्य तौल फिटनेस',featured:['bmi','bmr','pace']}
  ];
  const groupBy=new Map(groups.map(g=>[g.id,g]));
  const moneyIds=new Set('loan compound simple-interest sip budget split-bill salary remittance gold-price utility-bill payoff dtiratio downpayment inflation annuities interest-rate fuel loan-eligibility refinance rent-v-buy apr debt-consolidation annuity-pv retirement-fund real-return salary-hike credit-use net-worth emergency-fund interest-only mortgage-recast apy home-sale rent-budget payroll-net employee-contrib bonus-scenario leave-scenario school-inflation emi-sip-compare debt-snowball lease-scenario biweekly-mortgage home-budget credit-interest-days remittance-compare rebate-vs-rate living-cost-compare moving-cost wedding-budget'.split(' '));
  const studyIds=new Set('marks attendance education-mcq marks-needed test-grade gpa-scale'.split(' '));
  const personalAliases={
    'loan':'EMI किस्ता ऋण कर्जा loan repayment',
    'land-unit':'जग्गा नापी रोपनी आना पैसा दाम बिघा कट्ठा धुर jamin jagga napi',
    'land-mixed':'जग्गा रोपनी बिघा', 'land-price':'जग्गा मूल्य price', 'land-partition':'जग्गा भागबन्डा',
    'compound':'fixed deposit FD ब्याज मुद्दती निक्षेप','simple-interest':'साधारण ब्याज', 'remittance':'रेमिट्यान्स पैसा पठाउने बिदेश',
    'stock-trade':'सेयर शेयर नेप्से नाफा share profit NEPSE','tax-brackets':'आयकर कर income tax','utility-bill':'बिजुली पानी बिल NEA',
    'percentage':'प्रतिशत percentage','percentage-of':'प्रतिशत','marks':'GPA SEE NEB ग्रेड अंक',
    'gpa-scale':'GPA SEE NEB ग्रेड','bmi':'BMI तौल उचाइ',
    'studio-18':'पात्रो मिति date converter bikram sambat bs ad बि सं',
    'studio-14':'विदेशी विनिमय दर NRB exchange rate postal code',
    'studio-2':'प्रीति युनिकोड नेपाली टाइप preeti unicode romanized',
    'studio-1':'pdf merge split कागजात जोड्ने',
    'studio-8':'OCR text recognition nepali scan अक्षर',
    'studio-17':'क्यालकुलेटर हिसाब गणना scientific calculator',
    'studio-0':'जग्गा नापी नक्सा map GPS'
  };
  function calcGroup(t){
    switch(t.category){
      case 'Land & measurement':return 'land';
      case 'Engineering & construction':return 'engineering';
      case 'Finance & business':return moneyIds.has(t.id)?'money':'business';
      case 'Math & science':return 'math';
      case 'Health & education':return studyIds.has(t.id)?'study':'health';
      case 'Digital utilities':return 'media';
      default:return 'math';
    }
  }
  const studioGroup={'Land & engineering':'land','PDF & documents':'documents','Nepal & language':'nepal','Media & digital':'media','Study & productivity':'study','Math & science':'math','Finance & business':'business'};
  const numeric=GananaToolkit.tools.map(t=>({id:t.id,title:t.title,group:calcGroup(t),badge:'Calculator',description:t.formula,aliases:t.aliases||[],href:'tools.html?v=20261231design16#'+encodeURIComponent(t.id),kind:'calculator'}));
  const studio=GananaStudios.map(t=>({...t,group:t.id==='studio-10'?'engineering':studioGroup[t.group],kind:'workspace'}));
  const all=[...studio,...numeric], known=new Map(all.map(t=>[t.id,t]));
  const read=k=>{try{let a=JSON.parse(localStorage.getItem(k)||'[]');return Array.isArray(a)?[...new Set(a.filter(x=>typeof x==='string'&&known.has(x)))].slice(0,100):[]}catch{return[]}};
  const save=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch{}};
  let saved=read('ganana-hub-pins-v1'), recent=read('ganana-hub-recent-v1'), group='all',mode='all',limit=30;
  const norm=s=>String(s||'').normalize('NFKC').toLowerCase().replace(/[०-९]/g,n=>String('०१२३४५६७८९'.indexOf(n))).trim();
  const byGroup=g=>all.filter(t=>t.group===g);
  const local=t=>personalAliases[t.id]||'';
  const itemText=t=>norm([t.title,t.badge,t.description,...(t.aliases||[]),local(t)].join(' '));
  const broad=t=>norm([groupBy.get(t.group)?.title,groupBy.get(t.group)?.np,groupBy.get(t.group)?.aliases].join(' '));
  const searchScore=(t,q)=>{let words=q.split(/\s+/),raw=itemText(t),wide=broad(t),title=norm(t.title),alias=norm(local(t));if(!words.every(w=>raw.includes(w)||wide.includes(w)))return -1;return words.reduce((sum,w)=>sum+(title.includes(w)?12:alias.includes(w)?10:raw.includes(w)?5:1),0)+(title.includes(q)?12:0)+(alias.includes(q)?4:0)};
  $('gh-count').textContent=numeric.length;$('gh-workspace-count').textContent=studio.length;$('gh-total').textContent=all.length;
  const buttons=new Map();
  function choose(id,focus=true){group=id;mode='all';$('gh-search').value='';limit=30;render();if(focus){$('gh-results-heading').focus({preventScroll:true});$('gh-results-heading').scrollIntoView({block:'start',behavior:'instant'})}}
  function categoryTile(g){const b=el('button','','gh-category');b.type='button';b.dataset.tone=g.tone;b.setAttribute('aria-pressed','false');const sym=el('span',g.icon,'gh-category-icon');sym.setAttribute('aria-hidden','true');const name=el('span','','gh-category-name');name.append(el('strong',g.title),el('small',g.np,'gh-nepali'));name.lastChild.lang='ne';const count=el('span',byGroup(g.id).length+' tools','gh-category-count');b.append(sym,name,count);const desc=el('span',g.sub,'gh-category-desc');b.append(desc);b.addEventListener('click',()=>choose(g.id));buttons.set(g.id,b);return b}
  groups.forEach(g=>$('gh-filters').append(categoryTile(g)));
  const quick=[['studio-17','Scientific calculator','वैज्ञानिक गणना'],['loan','Loan EMI','ऋणको किस्ता'],['land-unit','Ropani / bigha','जग्गाको क्षेत्रफल'],['studio-1','PDF tools','कागजात'],['studio-18','Nepali date','नेपाली मिति'],['studio-2','Preeti / Unicode','नेपाली टाइप']];
  function opened(t){recent=[t.id,...recent.filter(x=>x!==t.id)].slice(0,20);save('ganana-hub-recent-v1',recent)}
  quick.forEach(([id,title,np])=>{let t=known.get(id),g=groupBy.get(t.group);let a=el('a','','gh-quicklink');a.href=t.href;a.dataset.tone=g.tone;a.append(el('span',g.icon,'gh-quickicon'));let titleBox=el('span');titleBox.append(el('strong',title),el('small',np,'gh-nepali'));titleBox.lastChild.lang='ne';a.append(titleBox,el('span','↗','gh-quickarrow'));a.addEventListener('click',()=>opened(t));$('gh-quick').append(a)});
  function card(t){
    let g=groupBy.get(t.group),box=el('article','','gh-card');box.dataset.tone=g.tone;box.dataset.toolId=t.id;
    let a=el('a','','gh-cardlink');a.href=t.href;a.addEventListener('click',()=>opened(t));
    let sym=el('span',g.icon,'gh-icon');sym.setAttribute('aria-hidden','true');
    let body=el('div','','gh-cardbody');let badge=t.kind==='calculator'?'Formula & inputs':t.id==='studio-17'?'Exact & approximate modes':t.badge;
    let description=t.description||'Open the tool to see its inputs and limitations.';
    if(description.length>145)description=description.slice(0,142).replace(/\s+\S*$/,'')+'…';
    body.append(el('span',badge,'gh-tag'),el('strong',t.title),el('span',description,'gh-description'));
    a.append(sym,body);
    let pin=el('button',saved.includes(t.id)?'★':'☆','gh-pin');pin.type='button';
    pin.setAttribute('aria-pressed',String(saved.includes(t.id)));pin.setAttribute('aria-label',(saved.includes(t.id)?'Unsave ':'Save ')+t.title);
    pin.addEventListener('click',()=>{saved=saved.includes(t.id)?saved.filter(i=>i!==t.id):[t.id,...saved].slice(0,100);save('ganana-hub-pins-v1',saved);render();const next=$('gh-results').querySelector('[data-tool-id="'+t.id+'"] .gh-pin');(next||$('gh-fav')).focus()});
    box.append(a,pin);return box;
  }
  function section(g,items){let s=el('section','','gh-group'),h=el('div','','gh-group-head');h.append(el('h3',g.title),el('span',byGroup(g.id).length+' tools','gh-group-count'));let more=el('button','See all →','gh-group-more');more.type='button';more.setAttribute('aria-label','See all '+g.title+' tools');more.addEventListener('click',()=>choose(g.id));h.append(more);s.append(h);let grid=el('div','','gh-cardgrid');items.forEach(t=>grid.append(card(t)));s.append(grid);return s;}
  function render(){
    const q=norm($('gh-search').value), overview=!q&&group==='all'&&mode==='all';
    let base=mode==='saved'?saved.map(id=>known.get(id)):mode==='recent'?recent.map(id=>known.get(id)):all;
    let items=base.filter(t=>t&&(group==='all'||t.group===group)&&(!q||searchScore(t,q)>=0));
    if(q)items.sort((a,b)=>searchScore(b,q)-searchScore(a,q));
    for(const [id,b] of buttons)b.setAttribute('aria-pressed',String(id===group));
    $('gh-all').setAttribute('aria-pressed',String(group==='all'&&mode==='all'));
    $('gh-fav').setAttribute('aria-pressed',String(mode==='saved'));$('gh-recent').setAttribute('aria-pressed',String(mode==='recent'));
    $('gh-fav-count').textContent=saved.length;$('gh-recent-count').textContent=recent.length;
    $('gh-results-heading').textContent=overview?'Explore by category':mode==='saved'?'Your saved tools':mode==='recent'?'Recently opened':q?'Search results':groupBy.get(group)?.title||'All tools';
    $('gh-status').textContent=overview?all.length+' tools in '+groups.length+' groups. Choose a group to see its complete list.':items.length?'Showing '+Math.min(limit,items.length)+' of '+items.length+' tools':mode==='saved'?'Nothing saved yet. Save a tool using its star.':mode==='recent'?'Tools you open will appear here.':'No matching tool. Try a shorter English or Nepali term.';
    const results=$('gh-results');results.replaceChildren();results.classList.toggle('gh-grouped',overview);
    if(overview){for(const g of groups){let entries=byGroup(g.id),first=g.featured.map(id=>known.get(id)).filter(t=>t?.group===g.id);let tops=[...new Map([...first,...entries].map(t=>[t.id,t])).values()].slice(0,3);results.append(section(g,tops))}}
    else items.slice(0,limit).forEach(t=>results.append(card(t)));
    $('gh-more').hidden=overview||items.length<=limit;$('gh-clear').disabled=!q;
  }
  $('gh-all').addEventListener('click',()=>{group='all';mode='all';$('gh-search').value='';limit=30;render()});
  $('gh-search').addEventListener('input',()=>{group='all';mode='all';limit=30;render()});
  $('gh-clear').addEventListener('click',()=>{$('gh-search').value='';group='all';mode='all';limit=30;render();$('gh-search').focus()});
  $('gh-fav').addEventListener('click',()=>{mode=mode==='saved'?'all':'saved';group='all';$('gh-search').value='';limit=30;render()});
  $('gh-recent').addEventListener('click',()=>{mode=mode==='recent'?'all':'recent';group='all';$('gh-search').value='';limit=30;render()});
  $('gh-more').addEventListener('click',()=>{limit+=30;render()});render();
})();
