(() => {
  "use strict";
  const bar = document.querySelector(".sna-bar");
  if (!bar) return;
  // Inside the Android apps the app has its own menu.
  if (new URLSearchParams(location.search).get("source") === "app") bar.hidden = true;

  // A link to something inside a folded "Earlier versions" box opens the box first.
  const unfold = () => {
    let t = null; try { t = document.getElementById(decodeURIComponent(location.hash.slice(1))); } catch (e) { return; }
    if (!t) return;
    let closed = false;
    for (let d = t.closest("details"); d; d = d.parentElement && d.parentElement.closest("details")) if (!d.open) d.open = closed = true;
    if (closed) t.scrollIntoView();
  };
  addEventListener("hashchange", unfold);
  if (location.hash.length > 1) unfold();

  // The search box (site-search.js) is fetched when it is first needed, or a moment after the page is ready.
  const find = bar.querySelector(".sna-search-open");
  let engine = null;
  const fetchSearch = () => engine ||= new Promise((ok, no) => {
    if (window.SiteSearch) return ok(window.SiteSearch);
    const s = document.createElement("script");
    s.src = "/site-search.js?v=1";
    s.onload = () => window.SiteSearch && window.SiteSearch.open ? ok(window.SiteSearch) : no();
    s.onerror = no;
    document.head.append(s);
  });
  // Pages that refuse outside files, or a lost connection: use the menu and its filter instead.
  const useMenu = () => { engine = null; const d = bar.querySelector("details"); if (!d) return; d.open = true; const f = d.querySelector(".sna-find"); if (f) { f.hidden = false; f.querySelector("input").focus(); } };
  const openSearch = (text, from) => fetchSearch().then(s => s.open(text, from || find)).catch(() => setTimeout(useMenu, 60));
  if (find && "showModal" in HTMLDialogElement.prototype) {
    find.hidden = false;
    find.addEventListener("click", () => openSearch("", find));
    find.addEventListener("pointerdown", () => { fetchSearch().catch(() => {}); }, { once: true });
    document.addEventListener("keydown", e => {
      if ((e.ctrlKey || e.metaKey) && !e.altKey && !e.shiftKey && e.key.toLowerCase() === "k" && !e.defaultPrevented && !bar.hidden) { e.preventDefault(); openSearch("", document.activeElement); }
    });
    const idle = window.requestIdleCallback || (f => setTimeout(f, 1200));
    if (!(navigator.connection && navigator.connection.saveData) && !bar.hidden) addEventListener("load", () => idle(() => fetchSearch().catch(() => { engine = null; })), { once: true });
    // Any element with data-search opens the box, with its text already filled in.
    document.addEventListener("click", e => {
      const t = e.target.closest && e.target.closest("[data-search]");
      if (t) { e.preventDefault(); openSearch(t.dataset.search, t); }
    });
  }

  // A page's own light and dark switch moves into the bar, so it is always in the same place.
  const theme = document.querySelector("[data-sna-theme]") || document.querySelector(".site-header .theme-toggle");
  if (theme && !bar.hidden) {
    const root = document.documentElement, dark = () => root.getAttribute("data-theme") === "dark";
    const b = document.createElement("button");
    b.type = "button"; b.className = "sna-theme theme-toggle";
    const label = () => { b.setAttribute("aria-label", dark() ? "Switch to light theme" : "Switch to dark theme"); b.classList.toggle("is-dark", dark()); };
    b.addEventListener("click", () => { const next = dark() ? "light" : "dark"; root.setAttribute("data-theme", next); try { localStorage.setItem("theme", next); } catch (e) { /* storage off */ } label(); });
    label();
    bar.querySelector("details").before(b);
    theme.remove();
  }

  // Remember the last chapter, for "Continue" on the home page.
  const chapter = location.pathname.match(/^\/investors-canon\/chapters\/ch-([\da-z]+(?:-\d(?=-))?)-[\w-]+\.html$/);
  if (chapter) try { localStorage.setItem("canon-last", JSON.stringify([chapter[1].replace(/^0(?=\d)/, "").replace("-", ".").toUpperCase(), location.pathname])); } catch (e) { /* storage off */ }

  // Long pages get a "Contents" button (site-contents.js). Short pages never fetch it.
  const long = () => {
    if (window.SiteContents || document.documentElement.scrollHeight < innerHeight * 7 || document.querySelector("[data-no-contents]")) return;
    window.SiteContents = {};
    const s = document.createElement("script");
    s.src = "/site-contents.js?v=1";
    document.head.append(s);
  };
  if (document.readyState === "complete") setTimeout(long, 300); else addEventListener("load", () => setTimeout(long, 300), { once: true });

  const menu = bar.querySelector("details");
  if (!menu) return;
  const button = menu.querySelector("summary");
  const links = [...menu.querySelectorAll("a")];

  const close = refocus => { menu.open = false; if (refocus) button.focus(); };
  document.addEventListener("click", e => { if (menu.open && !menu.contains(e.target)) close(); });
  menu.addEventListener("keydown", e => {
    if (e.key !== "Escape" || !menu.open) return;
    e.preventDefault();
    e.stopPropagation();
    close(true);
  });
  links.forEach(a => a.addEventListener("click", () => close()));

  // "All pages" links in sticky page headers: go to the top and open the menu.
  document.querySelectorAll("[data-sna-open]").forEach(a => a.addEventListener("click", e => {
    e.preventDefault();
    e.stopPropagation();
    window.scrollTo({ top: 0, behavior: "instant" });
    menu.open = true;
    button.focus({ preventScroll: true });
  }));

  // Find a page.
  const box = menu.querySelector(".sna-find");
  if (!box) return;
  const input = box.querySelector("input");
  const none = menu.querySelector(".sna-none");
  box.hidden = Boolean(find && !find.hidden);
  const filter = () => {
    const words = input.value.toLowerCase().split(/\s+/).filter(Boolean);
    let shown = 0;
    menu.querySelectorAll("section").forEach(s => {
      const title = s.querySelector("h2").textContent.toLowerCase();
      let here = 0;
      s.querySelectorAll("li").forEach(li => {
        const hit = words.every(w => (title + " " + li.textContent.toLowerCase()).includes(w));
        li.hidden = !hit;
        if (hit) here++;
      });
      s.hidden = !here;
      shown += here;
    });
    none.hidden = shown > 0;
  };
  input.addEventListener("input", filter);
  input.addEventListener("keydown", e => {
    if (e.key !== "Enter") return;
    const first = links.find(a => a.getClientRects().length);
    if (input.value.trim() && first) first.click();
  });
  menu.addEventListener("toggle", () => { if (!menu.open && input.value) { input.value = ""; filter(); } });
})();
