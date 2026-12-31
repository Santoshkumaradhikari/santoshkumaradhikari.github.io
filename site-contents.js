/* The "Contents" button on long pages: a list of the page's sections with the current one marked,
   and a way back to the top. site-navigation.js fetches this only when a page is longer than seven
   screens. Looks live in site-navigation.css (.sna-toc). A page can opt out with data-no-contents. */
(() => {
  "use strict";
  const root = document.documentElement, ne = root.lang.startsWith("ne");
  const words = ne ? { open: "विषयसूची", top: "माथि", title: "यो पृष्ठमा", close: "बन्द", find: "खण्ड खोज्नुहोस्" }
                   : { open: "Contents", top: "Top", title: "On this page", close: "Close", find: "Find a section" };
  const OUT = ".sna,.sna-toc,dialog,nav,header,footer,[hidden],[aria-hidden=true],details:not([open]) > :not(summary)";
  const seen = e => e.getClientRects().length > 0 && !e.closest(OUT);
  const name = e => (e.dataset.contents || e.textContent).replace(/\s+/g, " ").trim();

  // The main headings; the next level down as well when there are only a few of them.
  const list = () => {
    const pick = q => [...document.querySelectorAll(q)].filter(e => seen(e) && name(e));
    const own = pick("[data-contents]");
    if (own.length) return own;
    const h2 = pick("h2");
    if (h2.length >= 4) return h2;
    const both = pick("h2,h3");
    return both.length >= 4 ? both : [];
  };

  const make = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text) e.textContent = text; return e; };
  const box = make("div", "sna-toc"), button = make("button", "sna-toc-open");
  button.type = "button";
  box.hidden = true;
  box.append(button);

  // How much of the top of the screen a fixed page header covers, and how much of the bottom a player or tab row covers.
  const held = (x, y) => {
    for (const e of document.elementsFromPoint(x, y)) for (let n = e; n && n !== root; n = n.parentElement) {
      if (box.contains(n)) break;
      const p = getComputedStyle(n).position;
      if (p === "fixed" || p === "sticky") return n.getBoundingClientRect();
    }
    return null;
  };
  const cover = () => {   // a header, and a search row that sticks below it
    let y = 0;
    for (let i = 0; i < 3; i++) { const r = held(innerWidth / 2, y + 6); if (!r || r.top > y + 6 || r.bottom <= y || r.height > innerHeight / 3) break; y = r.bottom; }
    return y;
  };
  const lift = () => {
    let up = 0;
    for (const x of [innerWidth - 60, innerWidth / 2]) { const r = held(x, innerHeight - 6); if (r && r.height < innerHeight / 2 && r.width > innerWidth / 3) up = Math.max(up, innerHeight - r.top); }
    box.style.setProperty("--up", Math.round(up) + "px");
  };

  const go = e => {
    const to = () => scrollTo({ top: Math.max(0, e.getBoundingClientRect().top + scrollY - cover() - 14), behavior: "instant" });
    to();
    // Parts that are drawn only when they come near can change height: settle on the heading.
    let n = 0; const settle = () => { to(); if (++n < 5) requestAnimationFrame(settle); };
    requestAnimationFrame(settle);
    if (e.id) try { history.replaceState(history.state, "", "#" + e.id); } catch (x) { /* not allowed here */ }
    if (!e.hasAttribute("tabindex")) e.setAttribute("tabindex", "-1");
    e.focus({ preventScroll: true });
  };
  const toTop = () => { scrollTo({ top: 0, behavior: scrollY < innerHeight * 6 && !matchMedia("(prefers-reduced-motion:reduce)").matches ? "smooth" : "instant" }); };

  let sheet = null, parts = list();
  const canList = parts.length > 0 && "showModal" in HTMLDialogElement.prototype;
  button.textContent = canList ? words.open : words.top;
  button.classList.toggle("is-top", !canList);

  const current = () => { const y = cover() + 40; let c = -1; parts.forEach((e, i) => { if (e.getBoundingClientRect().top <= y) c = i; }); return c; };
  const open = () => {
    parts = list();
    if (sheet) sheet.remove();
    sheet = make("dialog", "sna-toc sna-toc-sheet");
    sheet.setAttribute("aria-label", words.title);
    const head = make("div", "sna-toc-head"), close = make("button", "", words.close), body = make("div", "sna-toc-list");
    close.type = "button";
    head.append(make("strong", "", words.title), close);
    sheet.append(head);
    const here = current(), rows = [];
    const row = (text, act, cls) => { const b = make("button", cls, text); b.type = "button"; b.addEventListener("click", () => { sheet.close(); act(); }); body.append(b); return b; };
    row(ne ? "पृष्ठको सुरु" : "Top of the page", toTop, "is-top");
    const mixed = parts.some(e => e.tagName === "H2");
    parts.forEach((e, i) => {
      const b = row(name(e), () => go(e), mixed && e.tagName === "H3" ? "is-sub" : "");
      if (i === here) b.setAttribute("aria-current", "true");
      rows.push(b);
    });
    if (parts.length > 24) {
      const f = make("input"); f.type = "search"; f.placeholder = words.find; f.setAttribute("aria-label", words.find);
      f.addEventListener("input", () => { const w = f.value.toLowerCase().split(/\s+/).filter(Boolean); rows.forEach(b => { b.hidden = !w.every(x => b.textContent.toLowerCase().includes(x)); }); });
      sheet.append(f);
    }
    sheet.append(body);
    close.addEventListener("click", () => sheet.close());
    sheet.addEventListener("click", e => { if (e.target === sheet) sheet.close(); });
    document.body.append(sheet);
    sheet.showModal();
    const at = rows[here];
    if (at) { body.scrollTop = at.offsetTop - body.offsetTop - body.clientHeight / 3; at.focus({ preventScroll: true }); } else close.focus();
  };
  button.addEventListener("click", () => canList ? open() : toTop());

  // Shown after the first screen and a half. The work is done when scrolling rests, not on every frame.
  let timer = 0;
  const update = () => { timer = 0; const show = scrollY > innerHeight * 1.5; if (box.hidden === show) box.hidden = !show; if (show) lift(); };
  addEventListener("scroll", () => { if (!timer) timer = setTimeout(update, 180); }, { passive: true });
  addEventListener("resize", () => { if (!timer) timer = setTimeout(update, 180); });
  document.body.append(box);
  update();
  Object.assign(window.SiteContents ||= {}, { open });
})();
