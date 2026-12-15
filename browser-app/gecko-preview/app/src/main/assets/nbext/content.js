"use strict";
// Nepal Browser GeckoView preview: content script (isolated world) of the top page.
// It is the bridge between the app and the page, like WebView's evaluateJavascript and addJavascriptInterface
// in Nepal Browser 1.9.0-beta.28. The page-world part (page.js + the release's media.js) talks to it with events.
(function () {
  if (window.top !== window || window.__nbContent) return;
  window.__nbContent = true;
  const doc = Math.random().toString(36).slice(2, 10) + Date.now().toString(36);
  let port;
  try { port = browser.runtime.connectNative("browser"); } catch (e) { return; }

  const post = m => { try { port.postMessage(m); } catch (e) { } };
  // GeckoView drops one very large message without an error (a saved page with its pictures is several MB),
  // so a long answer goes in pieces of 256 K characters that the app joins again.
  const PART = 262144;
  const reply = (id, value) => {
    if (typeof value === "string" && value.length > PART) {
      const n = Math.ceil(value.length / PART);
      for (let i = 0; i < n; i++) post({ type: "reply-part", id: id, i: i, n: n, data: value.slice(i * PART, (i + 1) * PART) });
      return;
    }
    post({ type: "reply", id: id, value: value === undefined ? null : value });
  };
  // The page world (where page.js and media.js run) is shared with the site's own scripts, so anything it sends may
  // come from the site. It may answer only the calls the app sent there ("page"), once each; the answers to exec,
  // css and save come from this isolated script alone.
  const toPage = new Set();

  post({ type: "hello", doc: doc, url: location.href });
  browser.runtime.sendMessage({ type: "hello" }).then(r => { if (r) post({ type: "tab", doc: doc, tabId: r.tabId }); }, () => { });

  // From the page world: media state (media.js) and answers to calls.
  window.addEventListener("nb-up", e => {
    if (typeof e.detail !== "string" || e.detail.length > 200000) return;
    let m;
    try { m = JSON.parse(e.detail); } catch (x) { return; }
    if (!m || !Array.isArray(m.data)) return;
    if (m.type === "media") post({ type: "media", doc: doc, s: String(m.data[0]).slice(0, 100), title: String(m.data[1] || "").slice(0, 256) });
    else if (m.type === "reply") { const id = String(m.data[0]); if (toPage.delete(id)) reply(id, m.data[1]); }
    else if (m.type === "ready") post({ type: "ready", doc: doc });
  }, true);

  port.onMessage.addListener(m => {
    if (!m || typeof m.op !== "string") return;
    if (m.op === "page") {
      if (toPage.size > 500) toPage.clear();
      toPage.add(String(m.id));
      window.dispatchEvent(new CustomEvent("nb-down", { detail: JSON.stringify({ id: m.id, method: m.method, args: m.args || [] }) }));
      return;
    }
    if (m.op === "exec" || m.op === "css" || m.op === "uncss") {
      browser.runtime.sendMessage(m).then(v => reply(m.id, v), () => reply(m.id, null));
      return;
    }
    if (m.op === "save") { savePage(m.limit || 20000000).then(v => reply(m.id, v), () => reply(m.id, null)); }
  });

  // ---- Save for offline reading: one HTML file, scripts removed, pictures and styles kept inside it. ----
  function dataUrl(blob) {
    return new Promise((ok, fail) => { const r = new FileReader(); r.onload = () => ok(r.result); r.onerror = fail; r.readAsDataURL(blob); });
  }
  async function fetchBlob(u, budget) {
    try {
      const res = await fetch(u, { credentials: "omit", cache: "force-cache" });
      if (!res.ok) return null;
      const b = await res.blob();
      if (b.size > Math.min(budget.left, 3000000)) return null;
      budget.left -= b.size;
      return b;
    } catch (e) { return null; }
  }
  async function savePage(limit) {
    const budget = { left: limit };
    const clone = document.documentElement.cloneNode(true);
    clone.querySelectorAll("script,noscript,iframe,frame,object,embed,template,link[rel=preload],link[rel=modulepreload],link[rel=prefetch]").forEach(n => n.remove());
    clone.querySelectorAll("*").forEach(n => {
      for (const a of Array.from(n.attributes)) if (/^on/i.test(a.name) || (/^(href|src|action|formaction)$/i.test(a.name) && /^\s*javascript:/i.test(a.value))) n.removeAttribute(a.name);
    });
    // Styles: inline every stylesheet the page uses.
    const links = Array.from(clone.querySelectorAll('link[rel~="stylesheet"]'));
    for (const l of links) {
      const href = l.href ? new URL(l.getAttribute("href"), location.href).href : "";
      let css = "";
      if (href) { const b = await fetchBlob(href, budget); if (b) css = await b.text(); }
      const s = document.createElement("style");
      s.textContent = css.replace(/url\(\s*(['"]?)(?!data:|https?:|#)([^'")]+)\1\s*\)/g, (all, q, rel) => {
        try { return "url(" + q + new URL(rel, href).href + q + ")"; } catch (e) { return all; }
      });
      l.replaceWith(s);
    }
    // Pictures: the ones on screen now, as data inside the file.
    const live = Array.from(document.images);
    const copies = Array.from(clone.querySelectorAll("img"));
    for (let i = 0; i < copies.length && i < live.length; i++) {
      const src = live[i].currentSrc || live[i].src;
      copies[i].removeAttribute("srcset"); copies[i].removeAttribute("loading");
      if (!src || src.startsWith("data:")) continue;
      const b = await fetchBlob(src, budget);
      if (b) copies[i].src = await dataUrl(b); else copies[i].src = src;
    }
    clone.querySelectorAll("picture source").forEach(n => n.remove());
    let head = clone.querySelector("head");
    if (!head) { head = document.createElement("head"); clone.prepend(head); }
    head.querySelectorAll("base,meta[http-equiv]").forEach(n => n.remove());
    const base = document.createElement("base"); base.href = location.href; head.prepend(base);
    const meta = document.createElement("meta"); meta.setAttribute("charset", "utf-8"); head.prepend(meta);
    const csp = document.createElement("meta"); csp.setAttribute("http-equiv", "Content-Security-Policy");
    csp.setAttribute("content", "script-src 'none'; object-src 'none'; frame-src 'none'"); head.prepend(csp);
    const html = "<!DOCTYPE html>\n" + clone.outerHTML;
    return html.length > limit ? null : JSON.stringify({ title: document.title || location.href, url: location.href, html: html });
  }
})();
