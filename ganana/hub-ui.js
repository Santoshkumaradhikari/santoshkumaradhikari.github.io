'use strict';
(() => {
  const root=document.getElementById('tools-studio');
  if(!root || !window.GananaToolkit || !window.GananaStudios)return;
  const $=id=>document.getElementById(id), el=(tag,text,cls)=>{const n=document.createElement(tag);if(text)n.textContent=text;if(cls)n.className=cls;return n};
  const cats=['All tools','Math & science','Finance & business','Land & engineering','PDF & documents','Nepal & language','Media & digital','Study & productivity','Health & education'];
  const map={'Land & measurement':'Land & engineering','Engineering & construction':'Land & engineering','Finance & business':'Finance & business','Math & science':'Math & science','Health & education':'Health & education','Digital utilities':'Media & digital'};
  const glyph={'Math & science':'∑','Finance & business':'₨','Land & engineering':'◫','PDF & documents':'▤','Nepal & language':'अ','Media & digital':'◈','Study & productivity':'✓','Health & education':'+'};
  const tone=['blue','green','gold','rose','purple','cyan','indigo','green'];
  const studio=window.GananaStudios;
  const numeric=GananaToolkit.tools.map(t=>({id:t.id,title:t.title,group:map[t.category],badge:'Calculator',description:t.category,aliases:t.aliases,href:'tools.html?v=20261231design16#'+encodeURIComponent(t.id)}));
  const all=[...studio,...numeric], known=new Set(all.map(t=>t.id));
  const read=k=>{try {const a=JSON.parse(localStorage.getItem(k)||'[]');return Array.isArray(a)?[...new Set(a.filter(x=>typeof x==='string'&&known.has(x)))].slice(0,100):[]}catch{return[]}};
  const save=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch{}};
  let saved=read('ganana-hub-pins-v1'), recent=read('ganana-hub-recent-v1'), group='All tools',mode='all',limit=24;
  $('gh-count').textContent=numeric.length;
  const norm=s=>String(s).normalize('NFKC').toLowerCase().trim();
  const buttons=[];
  cats.forEach((c,i)=>{const b=el('button',c);b.type='button';b.setAttribute('aria-pressed',String(i===0));b.addEventListener('click',()=>{group=c;mode='all';limit=24;render()});buttons.push(b);$('gh-filters').append(b)});
  function match(t,q){const text=norm([t.title,t.group,t.description,t.badge,...(t.aliases||[])].join(' '));return q.split(/\s+/).every(w=>text.includes(w))}
  function render(){
    const q=norm($('gh-search').value);
    const base=mode==='saved'?saved.map(id=>all.find(t=>t.id===id)).filter(Boolean):mode==='recent'?recent.map(id=>all.find(t=>t.id===id)).filter(Boolean):all;
    const items=base.filter(t=>(group==='All tools'||t.group===group)&&(!q||match(t,q)));
    if(q&&mode==='all')items.sort((a,b)=>Number(norm(b.title).includes(q))-Number(norm(a.title).includes(q)));
    buttons.forEach((b,i)=>b.setAttribute('aria-pressed',String(cats[i]===group)));
    $('gh-fav').setAttribute('aria-pressed',String(mode==='saved'));$('gh-recent').setAttribute('aria-pressed',String(mode==='recent'));
    $('gh-status').textContent=items.length?('Showing '+Math.min(limit,items.length)+' of '+items.length+' '+(mode==='saved'?'saved tools':mode==='recent'?'recent tools':'matching entries')):(mode==='saved'?'No saved tools yet. Pin a tool using its star.':mode==='recent'?'No recently opened tools yet.':'No matching tool. Try another term or category.');
    $('gh-results').replaceChildren();
    for(const t of items.slice(0,limit)){
      const box=el('article','','gh-card');box.dataset.tone=tone[Math.max(0,cats.indexOf(t.group)-1)];
      const a=el('a','','gh-cardlink');a.href=t.href;
      const sym=el('span',glyph[t.group]||'◇','gh-icon');sym.setAttribute('aria-hidden','true');
      const body=el('div','','gh-cardbody');body.append(el('span',t.badge,'gh-tag'),el('strong',t.title),el('span',t.description,'gh-description'));
      a.append(sym,body);a.addEventListener('click',()=>{recent=[t.id,...recent.filter(i=>i!==t.id)].slice(0,20);save('ganana-hub-recent-v1',recent)});
      const pin=el('button',saved.includes(t.id)?'★':'☆','gh-pin');pin.type='button';pin.setAttribute('aria-pressed',String(saved.includes(t.id)));pin.setAttribute('aria-label',(saved.includes(t.id)?'Unsave ':'Save ')+t.title);
      pin.addEventListener('click',()=>{saved=saved.includes(t.id)?saved.filter(i=>i!==t.id):[t.id,...saved].slice(0,100);save('ganana-hub-pins-v1',saved);render();const next=[...$('gh-results').querySelectorAll('.gh-pin')].find(n=>n.getAttribute('aria-label')==='Save '+t.title||n.getAttribute('aria-label')==='Unsave '+t.title);(next||$('gh-fav')).focus()});
      box.append(a,pin);$('gh-results').append(box);
    }
    $('gh-more').hidden=items.length<=limit;$('gh-clear').disabled=!q;
  }
  $('gh-search').addEventListener('input',()=>{mode='all';group='All tools';limit=24;render()});
  $('gh-clear').addEventListener('click',()=>{$('gh-search').value='';group='All tools';mode='all';limit=24;render();$('gh-search').focus()});
  $('gh-fav').addEventListener('click',()=>{mode=mode==='saved'?'all':'saved';group='All tools';$('gh-search').value='';limit=24;render()});
  $('gh-recent').addEventListener('click',()=>{mode=mode==='recent'?'all':'recent';group='All tools';$('gh-search').value='';limit=24;render()});
  $('gh-more').addEventListener('click',()=>{limit+=24;render()});render();
})();
