'use strict';
(function(){
 const q=document.getElementById('atlasQuery'),g=document.getElementById('atlasGroup'),out=document.getElementById('atlasCount');
 if(!q||!g||!out)return;
 const groups=[...g.options].map(o=>document.getElementById(o.value)).filter(Boolean);
 function render(){const words=q.value.toLocaleLowerCase().trim().split(/\s+/).filter(Boolean);let visible=0,total=0;
 for(const sect of groups){const entries=[...sect.querySelectorAll('article.event, ul li')].filter(e=>!e.parentElement.closest('article.event,li'));let found=0;
  for(const entry of entries){total++;const str=(entry.textContent+' '+(entry.dataset.place||'')).normalize('NFC').toLocaleLowerCase();const yes=(g.value==='all'||g.value===sect.id)&&words.every(w=>str.includes(w.normalize('NFC')));entry.hidden=!yes;if(yes)found++;}
  sect.hidden=(words.length||g.value!=='all')&&!found;visible+=found;
 }out.textContent=visible+' of '+total+' listed entries · different traditions may share a festival name. This is a growing atlas, not an exhaustive national register.';}
 q.addEventListener('input',render);g.addEventListener('change',render);render();
})();
