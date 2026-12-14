"use strict";
// Shows a page saved for offline reading. The app reads the file (scripts were removed when it was saved) and
// sends it in pieces; this page then shows it, with scripts blocked.
document.addEventListener("DOMContentLoaded", async () => {
  const id = new URLSearchParams(location.search).get("id") || "";
  const msg = document.getElementById("m");
  const fail = () => { msg.textContent = "Saved page unavailable"; };
  if (!/^[0-9]+$/.test(id)) return fail();
  let html = "", title = "Saved page";
  try {
    for (let n = 0; n < 200; n++) {
      const raw = await browser.runtime.sendNativeMessage("browser", { type: "offline", id: id, from: html.length });
      const r = typeof raw === "string" ? JSON.parse(raw) : null;
      if (!r || typeof r.part !== "string" || typeof r.total !== "number") return fail();
      title = r.title || title;
      html += r.part;
      if (html.length >= r.total || r.part.length === 0) break;
    }
  } catch (e) { return fail(); }
  // Replace this page with the saved one. It has no scripts, and both its own policy (script-src 'none') and
  // this extension's policy block any script; JavaScript is also off in the tab.
  document.open();
  document.write(html);
  document.close();
  if (!document.title) document.title = title;
});
