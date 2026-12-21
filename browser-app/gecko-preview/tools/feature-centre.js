document.addEventListener("DOMContentLoaded", function () {
  "use strict";
  const groups = /*FC_CATALOG*/[];
  const root = document.getElementById("feature-centre");
  const settings = document.getElementById("settings");
  if (!root || !settings || !groups.length) return;
  const search = document.getElementById("fc-search");
  const clear = document.getElementById("fc-clear");
  const categories = document.getElementById("fc-categories");
  const results = document.getElementById("fc-results");
  const status = document.getElementById("fc-status");
  let active = groups[0][0];
  let last = null;
  const storageKey = "nb.feature-favourites.v1";
  const allowed = new Set(groups.flatMap(g=>g[3].map(r=>r[1])));
  let favourites = new Set();
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) || "[]");
    if (Array.isArray(saved)) favourites = new Set(saved.filter(k=>allowed.has(k)));
  } catch (_) { /* Private, disabled or unavailable storage: keep pins in memory. */ }
  function pin(selector, button, label) {
    const wasPinned = favourites.delete(selector);
    if (!wasPinned) favourites.add(selector);
    let inMemory = false;
    try { localStorage.setItem(storageKey, JSON.stringify([...favourites])); }
    catch (_) { inMemory = true; }
    if (active === "favourites" && !norm(search.value) && wasPinned) {
      render();
      buttons.find(x=>x[0] === "favourites")[1].focus();
    } else {
      updatePin(button, selector, label);
    }
    const badge = buttons.find(x=>x[0] === "favourites")[1].querySelector(".fcNumber");
    badge.textContent = String(favourites.size);
    status.textContent = (wasPinned ? "Removed from favourites: " : "Added to favourites: ") + label + (inMemory ? " · This session only." : ".");
  }
  function updatePin(button, selector, label) {
    const pinned = favourites.has(selector);
    button.textContent = pinned ? "★" : "☆";
    button.setAttribute("aria-pressed", String(pinned));
    button.setAttribute("aria-label", (pinned ? "Remove favourite: " : "Add favourite: ") + label);
  }
  const total = groups.reduce((n, group) => n + group[3].length, 0);
  const buttons = [];
  const make = (tag, name, content) => {
    const el = document.createElement(tag);
    if (name) el.className = name;
    if (content !== undefined) el.textContent = content;
    return el;
  };
  const norm = str => String(str).toLowerCase().normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, " ").trim();
  function clearHighlight() {
    if (last) last.classList.remove("fcTarget");
    last = null;
  }
  function reveal(selector) {
    const target = settings.querySelector(selector.replace(/^#settings /,""));
    if (!target) { status.textContent = "This setting is not available in this build."; return; }
    let outer = target.parentElement;
    while (outer && outer !== settings) {
      if (outer.tagName === "DETAILS") outer.open = true;
      outer = outer.parentElement;
    }
    clearHighlight();
    // Focus the real control or heading, but never click it. This is important
    // for permission prompts, downloads, resets and data removal.
    const row = target.closest(".row, h2") || target;
    if (!target.matches("button,input,select,textarea,a[href],[tabindex]"))
      target.setAttribute("tabindex","-1");
    row.classList.add("fcTarget");
    last = row;
    row.scrollIntoView({block:"center"});
    const focus = target.disabled ? row : target;
    if (focus === row && !focus.matches("[tabindex],button,a[href],input,select,textarea"))
      focus.setAttribute("tabindex","-1");
    focus.focus({preventScroll:true});
  }
  function choose(key) {
    active = key;
    search.value = "";
    render();
  }
  for (const [key,title,desc,rows] of [["all","All features","Browse the complete list",new Array(total)], ["favourites","Favourites","Pin shortcuts on this device",new Array(favourites.size)], ...groups]) {
    const btn = make("button","fcCategory");
    btn.type = "button";
    const span = make("span","fcCategoryText");
    span.append(make("b","",title),make("small","",desc));
    btn.append(span,make("span","fcNumber",String(rows.length)));
    btn.addEventListener("click",()=>choose(key));
    buttons.push([key,btn]);
    categories.append(btn);
  }
  function render() {
    const q = norm(search.value);
    const words = q ? q.split(" ") : [];
    const selected = words.length ? "all" : active;
    clear.hidden = !search.value;
    for (const [key,btn] of buttons) btn.setAttribute("aria-pressed",String(selected===key));
    results.textContent = "";
    const out = document.createDocumentFragment();
    let count = 0;
    for (const [key,title,desc,rows] of groups) {
      if (selected !== "all" && selected !== "favourites" && selected !== key) continue;
      for (const [label,selector,info,tags] of rows) {
        if (selected === "favourites" && !favourites.has(selector)) continue;
        const text = norm([label,title,info,tags].join(" "));
        if (words.some(word=>!text.includes(word))) continue;
        const li = make("li","");
        const btn = make("button","fcRow");
        btn.type = "button";
        const copy = make("span","fcCopy");
        copy.append(make("b","",label),make("small","",info));
        const arrow = make("span","fcArrow","›");
        arrow.setAttribute("aria-hidden","true");
        btn.append(copy,arrow);
        btn.addEventListener("click",()=>reveal(selector));
        li.className = "fcEntry";
        const star = make("button", "fcPin");
        star.type = "button";
        updatePin(star, selector, label);
        star.addEventListener("click",()=>pin(selector,star,label));
        li.append(btn,star);
        out.append(li);
        ++count;
      }
    }
    results.append(out);
    status.textContent = count ? count + " of " + total + " features"  : selected === "favourites" ? "No favourites yet. Tap the star next to a setting to pin it." : "No matching features. Try HTTPS, tracker or video.";
  }
  search.addEventListener("input",render);
  search.addEventListener("keydown",e=>{
    if (e.key === "Escape" && search.value) {
      e.preventDefault();
      e.stopPropagation();
      search.value = "";
      render();
    }
  });
  clear.addEventListener("click",()=>{search.value="";render();search.focus();});
  document.getElementById("fc-top").addEventListener("click",()=>{
    clearHighlight();
    document.getElementById("fc-title").scrollIntoView({block:"start"});
    document.getElementById("fc-title").focus({preventScroll:true});
  });
  render();
}, {once:true});
