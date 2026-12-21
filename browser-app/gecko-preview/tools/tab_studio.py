"""Gecko-only tab studio. Keep regular WebView and its APK unchanged."""
CSS = """
#tabsV .studio-head{position:sticky;top:0;z-index:3;background:var(--bg);border-bottom:1px solid var(--line)}
#tabsV .top{position:static;border:0;max-width:760px;margin:auto}
#tabsV .wrap{max-width:760px;padding-top:12px}
.studio-tools{max-width:760px;margin:auto;padding:0 12px 12px;display:grid;gap:8px}
.studio-line,.studio-segment{display:flex;align-items:center;gap:6px;flex-wrap:wrap}
.studio-line>.studio-segment:first-child{margin-right:auto}
.studio-segment{padding:3px;border:1px solid var(--line);background:var(--card);border-radius:15px}
#tabsV .studio-tools button,#tabsV .studio-menu button,#tabsV .studio-confirm button{min-height:44px;border:1px solid transparent;border-radius:11px;color:var(--ink);font:inherit;font-size:.86rem;font-weight:680;padding:6px 10px;background:transparent}
#tabsV button[aria-pressed=true]{background:var(--line);border-color:var(--muted)}
#tabsV button:disabled{opacity:.45}
#tabsV :focus-visible{outline:2px solid var(--blue);outline-offset:-2px}
#tabsV .studio-search{display:flex;align-items:center;gap:6px;background:var(--card);border:1px solid var(--line);border-radius:15px;padding:0 5px 0 11px}
.studio-search input{min-width:0;flex:1;border:0;background:none;color:var(--ink);height:44px;font:inherit;padding:0 3px}
#tabsV .studio-menu,#tabsV .studio-confirm{display:flex;flex-wrap:wrap;gap:6px;background:var(--card);border:1px solid var(--line);border-radius:16px;padding:8px;margin-bottom:12px}
#tabsV .studio-menu button,#tabsV .studio-confirm button{border-color:var(--line)}
#tabsV .studio-danger{color:var(--red)!important}
.studio-confirm p{width:100%;margin:4px 6px;font-size:.88rem}
#tabsV .tabs{grid-template-columns:repeat(2,minmax(0,1fr))}
#tabsV .tabs.is-list{grid-template-columns:1fr}
@media(min-width:640px){#tabsV .tabs:not(.is-list){grid-template-columns:repeat(3,minmax(0,1fr))}}
#tabsV .studio-tab{padding:0;min-height:0;border-radius:18px;box-shadow:0 4px 14px #0001}
#tabsV .studio-tab.cur{border:2px solid var(--tab-accent,var(--blue))}
#tabsV .studio-tab .studio-open{display:block;width:100%;background:none;border:0;color:inherit;text-align:left;font:inherit;padding:0 0 10px}
.studio-art{display:grid;place-items:center;height:70px;color:#fff;background:linear-gradient(135deg,var(--tile-a),var(--tile-b));font-size:1.55rem;font-weight:820}
.studio-art.has-picture{height:auto;aspect-ratio:8/5;overflow:hidden}.studio-art.has-picture>span{display:none}.studio-art>img{display:block;width:100%;height:100%;object-fit:cover}.studio-art span{display:grid;place-items:center;width:43px;height:43px;border-radius:14px;border:1px solid #fff8;background:#0003}
#tabsV .studio-tab b,#tabsV .studio-tab small{margin:8px 9px 0}
#tabsV .studio-tab small{margin-top:3px}
#tabsV .studio-tab .x{width:44px;height:44px;top:4px;right:4px;color:#fff;background:#121521c9}
#tabsV .studio-tab .x::before{content:none}
#tabsV .is-list .studio-open{min-height:64px;display:grid;grid-template-columns:54px minmax(0,1fr);grid-template-rows:auto auto;column-gap:4px;padding:7px 48px 7px 7px;align-items:center}
.is-list .studio-art{grid-row:span 2;height:49px;border-radius:11px;font-size:1rem}
.is-list .studio-art span{width:32px;height:32px;border-radius:9px}
#tabsV .is-list .studio-tab b,#tabsV .is-list .studio-tab small{margin:0 4px}
.studio-active{color:var(--ink);border:1px solid var(--line);border-radius:10px;padding:2px 5px;font-size:.65rem}
#tabsV .tab.priv .studio-active{color:#f1ecff;border-color:#bfb3e6}
#tabsV .studio-tab.is-selected{outline:2px dashed var(--blue);outline-offset:-3px}
.studio-foot{margin:0 0 10px;color:var(--muted);font-size:.82rem}
"""
HTML = '''
<section class="view solid" id="tabsV" aria-labelledby="tabsTitle">
  <header class="studio-head">
    <div class="top">
      <button class="ib" data-close aria-label="Back to browser">‹</button>
      <h1 id="tabsTitle">Tabs</h1>
      <button class="ib" id="studioMore" aria-label="Tab actions" aria-controls="studioMenu" aria-expanded="false">⋯</button>
    </div>
    <div class="studio-tools">
      <div class="studio-line">
        <div class="studio-segment" role="group" aria-label="Tab privacy">
          <button id="studioNormal" aria-pressed="true">Tabs</button>
          <button id="studioPrivate" aria-pressed="false">Private</button>
        </div>
        <div class="studio-segment" role="group" aria-label="Tab layout">
          <button id="studioGrid" aria-pressed="true">Grid</button>
          <button id="studioList" aria-pressed="false">List</button>
        </div>
      </div>
      <div class="studio-search">
        <input id="studioSearch" type="search" placeholder="Search your tabs" aria-label="Search tabs" autocomplete="off" spellcheck="false">
        <button id="studioClear" aria-label="Clear tab search" hidden>Clear</button>
      </div>
      <div class="studio-line">
        <button class="pill" id="studioNew">+ New tab</button>
        <button class="pill ghost" id="studioSort" aria-pressed="false">Sort A–Z</button>
      </div>
    </div>
  </header>
  <div class="wrap">
    <div class="studio-menu" id="studioMenu" hidden>
      <button data-go="newtab">New tab</button><button data-go="newpriv">New private tab</button>
      <button id="studioPictures" aria-pressed="false">Page thumbnails</button><button id="studioSelect">Select tabs</button><button id="studioRecent">Recently closed</button>
      <button data-go="settings">Settings</button><button id="studioClosePane" class="studio-danger">Close this tab type</button>
    </div>
    <div class="studio-confirm" id="studioSelected" hidden>
      <p id="studioSelectedCount" role="status"></p><button id="studioSelectShown">Select shown</button>
      <button id="studioCloseSelected" class="studio-danger">Close selected</button><button id="studioDone">Done</button>
    </div>
    <div class="studio-confirm" id="studioConfirm" hidden>
      <p id="studioConfirmText"></p><button id="studioCancel">Cancel</button>
      <button id="studioApply" class="studio-danger">Confirm close</button>
    </div>
    <p class="studio-foot" id="studioStatus" role="status"></p>
    <div class="tabs" id="tabList"></div>
    <div id="closedBox" hidden></div>
  </div>
</section>
'''
JS = r"""
const studio = {priv:false,list:false,sort:false,pick:false,selected:new Set(),confirm:null,rows:[]};
const studioPalettes=[["#264c85","#173051"],["#5f3485","#32214d"],["#1d685d","#13443f"],["#87384d","#512334"],["#825322","#4d311b"]];
function studioButton(id,pressed){$(id).setAttribute("aria-pressed",String(pressed));}
function studioCloseMenu(){
  $("studioMenu").hidden=true;
  $("studioMore").setAttribute("aria-expanded","false");
}
function studioCancel(){
  studio.confirm=null;
  $("studioConfirm").hidden=true;
}
function studioReset(){
  studio.priv=!!S.priv; studio.pick=false;studio.selected.clear();
  $("studioSearch").value="";$("closedBox").hidden=true;
  studioCloseMenu();studioCancel();
}
function studioHost(url){
  try{const u=new URL(url);return u.protocol==="https:"||u.protocol==="http:"?u.hostname.replace(/^www\./i,""):"";}catch(e){return "";}
}
function studioVisible(rows){
  const q=$("studioSearch").value.trim().toLocaleLowerCase();
  const shown=rows.filter(x=>x.priv===studio.priv && (!q || (x.title+" "+x.host).toLocaleLowerCase().includes(q)));
  if(studio.sort) shown.sort((a,b)=>a.title.localeCompare(b.title)||a.key-b.key);
  return shown;
}
function studioClearPictures(){
  studio.rows.forEach(row=>{row.picture="";});
  document.querySelectorAll("#tabList .studio-art img").forEach(img=>{img.closest(".studio-art").classList.remove("has-picture");img.remove();});
}
function paintTabs(){
  const pictures=NB.studioPicturesEnabled()===true;
  const protectedMode=NB.studioPicturesProtected()===true;
  $("studioPictures").hidden=studio.priv;
  $("studioPictures").disabled=protectedMode;
  $("studioPictures").textContent=protectedMode?"Thumbnails unavailable · screenshot protection on":pictures?"Page thumbnails: On":"Page thumbnails: Off";
  studioButton("studioPictures",pictures);
  const visiblePictures=pictures&&!studio.priv&&!studio.list;
  let t=[];try{const a=JSON.parse(NB.studioTabs(visiblePictures));if(Array.isArray(a))t=a;}catch(e){}
  studio.rows=t.filter(x=>x && Number.isSafeInteger(x.key) && x.key>0 && typeof x.priv==="boolean")
    .map(x=>({key:x.key,priv:x.priv,cur:x.cur===true,picture:visiblePictures&&!x.priv&&typeof x.picture==="string"&&x.picture.length<=48000&&/^[A-Za-z0-9+/]+={0,2}$/.test(x.picture)?x.picture:"",title:String(x.title||"New tab"),host:studioHost(x.url)}));
  const rows=studio.rows, scoped=rows.filter(x=>x.priv===studio.priv), shown=studioVisible(rows);
  const scopeKeys=new Set(scoped.map(x=>x.key));
  studio.selected.forEach(key=>{if(!scopeKeys.has(key))studio.selected.delete(key);});
  const cur=$("tabList");
  $("tabsTitle").textContent=studio.priv?"Private tabs":"Tab switcher";
  $("studioNormal").textContent="Tabs · "+rows.filter(x=>!x.priv).length;
  $("studioPrivate").textContent="Private · "+rows.filter(x=>x.priv).length;
  studioButton("studioNormal",!studio.priv);studioButton("studioPrivate",studio.priv);
  studioButton("studioGrid",!studio.list);studioButton("studioList",studio.list);studioButton("studioSort",studio.sort);
  $("studioNew").textContent=studio.priv?"+ New private tab":"+ New tab";
  $("studioClear").hidden=!$("studioSearch").value;
  $("studioRecent").hidden=studio.priv;
  $("studioClosePane").disabled=!scoped.length;
  $("studioSelect").disabled=!scoped.length;
  $("studioStatus").textContent=scoped.length===shown.length ?
    scoped.length+(studio.priv?" private":" regular")+(scoped.length===1?" tab":" tabs") :
    shown.length+" of "+scoped.length+(studio.priv?" private tabs":" regular tabs");
  $("studioSelected").hidden=!studio.pick;
  $("studioSelectedCount").textContent=studio.selected.size+" selected";
  $("studioCloseSelected").disabled=!studio.selected.size;
  $("studioSelectShown").disabled=!shown.length;
  cur.classList.toggle("is-list",studio.list);
  const focused=document.activeElement, focusKey=focused && (focused.dataset.studioOpen||focused.dataset.studioClose);
  const focusClose=focused && focused.dataset.studioClose;
  cur.innerHTML=shown.map(x=>{
    const letter=(x.host || x.title).trim().match(/[\p{L}\p{N}]/u);
    const [a,b]=x.priv?["#62488c","#392b61"]:studioPalettes[[...x.host].reduce((n,c)=>(n+c.codePointAt(0))%studioPalettes.length,0)];
    const choice=studio.selected.has(x.key),title=esc(x.title),host=esc(x.host||"Browser tab");
    return `<article class="tab studio-tab${x.cur?" cur":""}${x.priv?" priv":""}${choice?" is-selected":""}" style="--tile-a:${a};--tile-b:${b}"><button class="studio-open" data-studio-open="${x.key}" ${studio.pick?'aria-pressed="'+choice+'"':x.cur?'aria-current="true"':''}><span class="studio-art${x.picture?" has-picture":""}" aria-hidden="true">${x.picture?`<img alt="" decoding="async" loading="lazy" src="data:image/jpeg;base64,${x.picture}">`:""}<span>${x.priv?"◆":esc(letter?letter[0].toUpperCase():"•")}</span></span><b>${title}${x.cur?' <span class="studio-active">Active</span>':''}</b><small>${host}</small></button>${studio.pick?"":`<button class="x" data-studio-close="${x.key}" aria-label="Close tab: ${title}">×</button>`}</article>`;
  }).join("") || '<p class="empty">'+(scoped.length?"No tabs match your search.":studio.priv?"No private tabs open.":"No regular tabs open.")+"</p>";
  if (focusKey && /^[0-9]+$/.test(focusKey)){
    const next=cur.querySelector((focusClose?"[data-studio-close=":"[data-studio-open=")+'"'+focusKey+'"]');
    if(next)next.focus({preventScroll:true});
  }
  if(studio.priv) {$("closedBox").hidden=true;$("closedBox").replaceChildren();}
  else if(!$("closedBox").hidden) paintClosed();
}
function studioPane(priv){
  if(studio.priv===priv)return;
  studio.priv=priv;studio.pick=false;studio.selected.clear();$("studioSearch").value="";
  $("closedBox").hidden=true;studioCancel();studioCloseMenu();paintTabs();
}
function studioAsk(keys){
  if(!keys.length)return;
  studioCloseMenu();
  studio.confirm={priv:studio.priv,keys:[...keys]};
  $("studioConfirmText").textContent="Close "+keys.length+(studio.priv?" private":" regular")+(keys.length===1?" tab?":" tabs?");
  $("studioConfirm").hidden=false;$("studioCancel").focus();
}
function bindStudio(){
  $("studioNormal").onclick=()=>studioPane(false);$("studioPrivate").onclick=()=>studioPane(true);
  $("studioList").onclick=()=>{studio.list=true;paintTabs();};$("studioGrid").onclick=()=>{studio.list=false;paintTabs();};
  $("studioSort").onclick=()=>{studio.sort=!studio.sort;paintTabs();};
  $("studioNew").onclick=()=>NB.newTab(studio.priv);
  $("studioSearch").oninput=()=>{studioCancel();paintTabs();};
  $("studioClear").onclick=()=>{$("studioSearch").value="";studioCancel();paintTabs();$("studioSearch").focus();};
  $("studioMore").onclick=()=>{const e=$("studioMenu");e.hidden=!e.hidden;$("studioMore").setAttribute("aria-expanded",String(!e.hidden));};
  $("studioRecent").onclick=()=>{if(studio.priv)return;studioCloseMenu();$("closedBox").hidden=false;paintClosed();if(!$("closedBox").textContent)$("closedBox").textContent="No recently closed tabs."; $("closedBox").scrollIntoView({block:"nearest"});};
  $("studioPictures").onclick=()=>{
    if(studio.priv||NB.studioPicturesProtected()===true)return;
    const enable=NB.studioPicturesEnabled()!==true;
    if(!enable)studioClearPictures();
    NB.studioSetPictures(enable);
  };
  $("studioSelect").onclick=()=>{studioCloseMenu();studio.pick=true;studio.selected.clear();paintTabs();$("studioDone").focus();};
  $("studioSelectShown").onclick=()=>{studioVisible(studio.rows).forEach(x=>studio.selected.add(x.key));paintTabs();};
  $("studioDone").onclick=()=>{studioCancel();studio.pick=false;studio.selected.clear();paintTabs();$("studioMore").focus();};
  $("studioClosePane").onclick=()=>studioAsk(studio.rows.filter(x=>x.priv===studio.priv).map(x=>x.key));
  $("studioCloseSelected").onclick=()=>studioAsk([...studio.selected]);
  $("studioCancel").onclick=()=>{studioCancel();$("studioMore").focus();};
  $("studioApply").onclick=()=>{
    const job=studio.confirm;studioCancel();if(!job||job.priv!==studio.priv)return;
    studio.pick=false;studio.selected.clear();NB.studioClose(job.keys.join(","),job.priv);
    $("studioMore").focus();paintTabs();
  };
  $("tabList").onclick=e=>{
    const close=e.target.closest("[data-studio-close]");
    if(close){NB.studioClose(close.dataset.studioClose,studio.priv);return;}
    const open=e.target.closest("[data-studio-open]");if(!open)return;
    const key=Number(open.dataset.studioOpen);
    if(studio.pick){if(studio.selected.has(key))studio.selected.delete(key);else studio.selected.add(key);paintTabs();}
    else NB.studioOpen(key,studio.priv);
  };
}
"""
def replace_one(text, old, new):
    if text.count(old) != 1:
        raise ValueError("unexpected tab studio integration point: " + old[:90])
    return text.replace(old, new)

def add_tab_studio(text):
    text=replace_one(text, "</style>\n</head>", CSS+"</style>\n</head>")
    a=text.index('<section class="view solid" id="tabsV">')
    b=text.index("</section>",a)+len("</section>")
    text=text[:a]+HTML.strip()+text[b:]
    a=text.index("function paintTabs(){")
    b=text.index("function paintList(",a)
    text=text[:a]+JS+"\n"+text[b:]
    text=replace_one(text,'    paint(m);\n    if (m === "find")','    if (m === "tabs") studioReset();\n    paint(m);\n    if (m === "find")')
    a=text.index('$("closeAll").onclick')
    b=text.index('$("clearHist").onclick',a)
    return text[:a]+"bindStudio();\n"+text[b:]
