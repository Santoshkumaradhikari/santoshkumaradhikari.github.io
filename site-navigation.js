(() => {
  "use strict";
  const bar = document.querySelector(".sna-bar");
  if (bar && new URLSearchParams(location.search).get("source") === "app") bar.hidden = true;
  const groups = [...document.querySelectorAll(".sna details[data-sna-group]")];
  const closeOthers = (keep = null) => groups.forEach(d => { if (d !== keep) d.open = false; });
  for (const d of groups) {
    d.addEventListener("toggle", () => { if (d.open) closeOthers(d); });
    d.addEventListener("keydown", event => {
      if (event.key !== "Escape" || !d.open) return;
      event.preventDefault();
      event.stopPropagation();
      d.open = false;
      d.querySelector("summary").focus();
    });
    for (const a of d.querySelectorAll("a")) {
      a.addEventListener("click", () => { d.open = false; });
    }
  }
  document.addEventListener("click", event => {
    if (!groups.some(d => d.contains(event.target))) closeOthers();
  });
  const home = document.getElementById("siteNav");
  if (home && home.classList.contains("sna")) {
    const q = matchMedia("(min-width:1100px)");
    q.addEventListener("change", () => closeOthers());
    const toggle = document.getElementById("navToggle");
    if (toggle) new MutationObserver(() => {
      if (toggle.getAttribute("aria-expanded") === "false") closeOthers();
    }).observe(toggle, {attributes:true,attributeFilter:["aria-expanded"]});
  }
})();
