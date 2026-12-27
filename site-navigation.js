(() => {
  "use strict";
  const bar = document.querySelector(".sna-bar");
  if (!bar) return;
  // Inside the Android apps the app has its own menu.
  if (new URLSearchParams(location.search).get("source") === "app") bar.hidden = true;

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
  box.hidden = false;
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
