"use strict";
// Nepal Browser GeckoView preview: Nepal Shield element hiding (isolated world, every frame, document_start).
// The app's adblock-rust engine gives the hiding rules for this document's address; the background page puts them
// in as a user style sheet for exactly this frame. Then the class and id names this document uses are sent in small
// batches so the engine can answer with the generic rules ("##.ad-banner") that apply to them. Procedural rules
// (":has-text()", ":upward()", ":matches-css()", ":matches-attr()", ":xpath()", ":remove()", ":style()" and the rest) run
// here on the elements they select.
// Only names of classes and ids leave the page, and only to the app.
(function () {
  if (window.__nbCosmetic) return;
  window.__nbCosmetic = true;
  if (!/^https?:$/.test(location.protocol)) return;

  const MAX_NAMES = 8000, MAX_BATCHES = 60, WATCH_MS = 90000;
  const seenC = new Set(), seenI = new Set();
  let pendC = [], pendI = [], exc = [], generic = false, batches = 0, timer = 0, started = Date.now();
  let rules = [], procTimer = 0, procWait = 400;

  const ask = m => { try { return browser.runtime.sendMessage(m); } catch (e) { return Promise.reject(e); } };

  ask({ op: "nb-cosmetic", url: location.href }).then(r => {
    if (!r || typeof r !== "object") return;
    exc = Array.isArray(r.exc) ? r.exc.slice(0, 4000) : [];
    generic = r.generichide !== true;
    rules = [];
    for (const p of Array.isArray(r.proc) ? r.proc.slice(0, 400) : []) { const x = parseRule(p); if (x) rules.push(x); }
    for (const s of Array.isArray(r.nested) ? r.nested.slice(0, 200) : []) { const x = nestedRule(s); if (x) rules.push(x); }
    if (generic) {
      if (document.documentElement) collect(document.documentElement);
      flush();
    }
    if (rules.length) runProcedural();
    watch();
    if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", () => { if (generic) { collect(document.documentElement); flush(); } if (rules.length) runProcedural(); }, { once: true });
  }, () => { });

  // ---------- generic class / id rules ----------
  function names(el) {
    if (!el || el.nodeType !== 1) return;
    const id = el.id;
    if (id && typeof id === "string" && id.length < 200 && !seenI.has(id) && seenI.size < MAX_NAMES) { seenI.add(id); pendI.push(id); }
    const cl = el.classList;
    if (cl) for (let i = 0; i < cl.length && i < 30; i++) {
      const c = cl[i];
      if (c.length < 200 && !seenC.has(c) && seenC.size < MAX_NAMES) { seenC.add(c); pendC.push(c); }
    }
  }
  function collect(root) {
    if (!root || root.nodeType !== 1) return;
    names(root);
    const all = root.querySelectorAll ? root.querySelectorAll("[id],[class]") : [];
    for (let i = 0; i < all.length && i < 20000; i++) names(all[i]);
  }
  function flush() {
    timer = 0;
    if (!generic || (!pendC.length && !pendI.length) || batches >= MAX_BATCHES) { pendC = []; pendI = []; return; }
    batches++;
    const m = { op: "nb-generic", classes: pendC.slice(0, 2000), ids: pendI.slice(0, 2000), exc: exc };
    pendC = []; pendI = [];
    ask(m).catch(() => { });
  }
  function later() { if (!timer) timer = setTimeout(flush, batches < 3 ? 150 : 500); }

  // ---------- text tests inside :has() and :not() ----------
  // "article:has(span:has-text(/Sponsored/))" looks like CSS, and the engine hands it over as CSS, but no browser knows
  // :has-text() and refuses the whole rule. Facebook's and Instagram's sponsored-post rules are written like this.
  // find() splits such a selector into the CSS the browser can do and the tests done here. Null: not understood, skipped.
  const TEXT_TEST = /:(?:has-text|contains|-abp-contains|-abp-has)\(/;
  function closing(s, from, css) {                    // from: just after "("; css: quotes and brackets have a meaning
    let depth = 1, quote = "";
    for (let i = from; i < s.length; i++) {
      const c = s[i];
      if (c === "\\") { i++; continue; }
      if (quote) { if (c === quote) quote = ""; continue; }
      if (css && (c === '"' || c === "'")) quote = c;
      else if (c === "(") depth++;
      else if (c === ")" && --depth === 0) return i;
    }
    return -1;
  }
  function commas(s) {
    const out = [];
    let start = 0, quote = "", square = 0;
    for (let i = 0; i < s.length; i++) {
      const c = s[i];
      if (c === "\\") { i++; continue; }
      if (quote) { if (c === quote) quote = ""; continue; }
      if (c === '"' || c === "'") quote = c;
      else if (c === "[") square++;
      else if (c === "]") square--;
      else if (c === "(") { const text = /:(?:has-text|contains|-abp-contains)$/.test(s.slice(0, i)); i = closing(s, i + 1, !text); if (i < 0) return null; }
      else if (c === "," && !square) { out.push(s.slice(start, i)); start = i + 1; }
    }
    out.push(s.slice(start));
    return out;
  }
  function find(selector) {                           // -> (root, relative) => elements
    const parts = commas(selector);
    if (!parts) return null;
    const all = parts.map(chain);
    if (all.some(x => !x)) return null;
    return (root, rel) => { const out = new Set(); for (const f of all) for (const el of f(root, rel)) out.add(el); return Array.from(out); };
  }
  function chain(sel) {
    sel = sel.trim();
    const steps = [];
    let css = "", quote = "", square = 0;
    const plain = () => { if (css.trim()) steps.push({ css: css }); css = ""; };
    for (let i = 0; i < sel.length; i++) {
      const c = sel[i];
      if (c === "\\") { css += c + (sel[++i] || ""); continue; }
      if (quote) { css += c; if (c === quote) quote = ""; continue; }
      if (c === '"' || c === "'") { quote = c; css += c; continue; }
      if (c === "[") square++; else if (c === "]") square--;
      const m = c === ":" && !square ? /^:([-a-z]+)\(/.exec(sel.slice(i)) : null;
      if (!m) { css += c; continue; }
      const from = i + m[0].length, text = /^(has-text|contains|-abp-contains)$/.test(m[1]);
      const end = closing(sel, from, !text);
      if (end < 0) return null;
      const arg = sel.slice(from, end), whole = sel.slice(i, end + 1);
      i = end;
      if (text) {
        const t = needle(arg);
        if (!t) return null;
        plain(); steps.push({ test: el => t(el.textContent || "") });
      } else if (!TEXT_TEST.test(whole)) css += whole;
      else if (m[1] === "has" || m[1] === "-abp-has") {
        if (/^\s*[+~]/.test(arg)) return null;
        const f = find(arg);
        if (!f) return null;
        plain(); steps.push({ test: el => f(el, true).length > 0 });
      } else if (m[1] === "not") {
        // :not(<this element's own tests>): the same element must not pass them.
        const f = chain(arg);
        if (!f || /^\s*[>+~]/.test(arg)) return null;
        plain(); steps.push({ test: el => !f.own(el) });
      } else return null;
    }
    plain();
    if (!steps.length) return null;
    const down = (el, css) => el.nodeType === 9 ? el.querySelectorAll(css) : el.querySelectorAll(commas(css).map(x => ":scope " + x.trim()).join(","));
    const run = (list, from) => {
      for (let i = from; i < steps.length && list.length; i++) {
        const s = steps[i];
        if (s.test) { list = list.filter(s.test); continue; }
        // CSS after a test: " > b" or " b" goes down from the element; ".x" or ":not(.y)" says more about it.
        if (/^\s*[+~]/.test(s.css)) {
          // "the one after it": mark the elements for a moment so that the browser can look for their neighbours.
          const mark = "data-nb-" + Math.random().toString(36).slice(2, 8);
          for (const el of list) el.setAttribute(mark, "");
          try { list = Array.from(document.querySelectorAll("[" + mark + "]" + s.css)); }
          finally { for (const el of document.querySelectorAll("[" + mark + "]")) el.removeAttribute(mark); }
          continue;
        }
        if (/^\s*>|^\s/.test(s.css)) list = Array.from(new Set(list.flatMap(el => Array.from(down(el, s.css)))));
        else list = list.filter(el => el.matches(s.css));
      }
      return list;
    };
    const f = (root, rel) => {
      const first = steps[0];
      if (first.css) return run(Array.from(rel ? down(root, first.css) : root.querySelectorAll(first.css)), 1);
      return run(Array.from(root.querySelectorAll("*")), 0);
    };
    f.own = el => { let l = [el]; for (const s of steps) { if (s.css && /^\s|^[>+~]/.test(s.css)) return false; l = l.filter(s.test || (x => x.matches(s.css))); } return l.length > 0; };
    return f;
  }
  function nestedRule(sel) {
    if (typeof sel !== "string" || sel.length > 4000) return null;
    const f = find(sel);
    return f && { steps: [() => f(document, false)], act: el => el.style.setProperty("display", "none", "important"), done: new WeakSet() };
  }

  // ---------- procedural rules ----------
  function needle(s) {
    s = String(s == null ? "" : s);
    const m = /^\/(.+)\/([imsu]*)$/.exec(s);
    if (m) { try { const re = new RegExp(m[1], m[2]); return t => re.test(t); } catch (e) { return null; } }
    return t => t.indexOf(s) >= 0;
  }
  function parseRule(json) {
    let o;
    try { o = JSON.parse(json); } catch (e) { return null; }
    if (!o || !Array.isArray(o.selector) || !o.selector.length || !/^(css-selector|xpath|matches-path)$/.test(o.selector[0].type) || (o.selector[0].type === "matches-path" && o.selector.length < 2)) return null;
    const steps = [];
    for (let i = 0; i < o.selector.length; i++) {
      const s = o.selector[i], arg = String(s.arg == null ? "" : s.arg);
      if (s.type === "css-selector") {
        if (TEXT_TEST.test(arg)) {
          const f = i === 0 || /^\s+[^\s>+~]/.test(arg) ? find(arg) : null;
          if (!f) return null;
          steps.push(i === 0 ? () => f(document, false) : list => list.flatMap(el => f(el, true)));
        } else if (i === 0) steps.push(list => document.querySelectorAll(arg));
        else if (/^\s*>/.test(arg) || /^\s+\S/.test(arg)) steps.push(list => { const out = []; for (const el of list) try { el.querySelectorAll(":scope" + arg).forEach(x => out.push(x)); } catch (e) { } return out; });
        else steps.push(list => list.filter(el => { try { return el.matches(arg); } catch (e) { return false; } }));
      } else if (s.type === "has-text") {
        const t = needle(arg); if (!t) return null;
        steps.push(list => list.filter(el => t(el.textContent || "")));
      } else if (s.type === "min-text-length") {
        const n = parseInt(arg, 10) || 0;
        steps.push(list => list.filter(el => (el.textContent || "").length >= n));
      } else if (s.type === "has") {
        steps.push(list => list.filter(el => { try { return !!el.querySelector(/^\s*[>+~]/.test(arg) ? ":scope" + arg : arg); } catch (e) { return false; } }));
      } else if (s.type === "matches-path") {
        const t = needle(arg); if (!t) return null;
        // ":matches-path(/x/) .ad" starts with the address: then it is the page itself that the next part looks inside.
        steps.push(list => t(location.pathname + location.search) ? (i === 0 ? [document.documentElement] : list) : []);
      } else if (s.type === "upward") {
        if (/^\d+$/.test(arg)) { const n = Math.min(+arg, 64); steps.push(list => list.map(el => { let x = el; for (let k = 0; x && k < n; k++) x = x.parentElement; return x; }).filter(Boolean)); }
        else steps.push(list => list.map(el => { try { return el.parentElement && el.parentElement.closest(arg); } catch (e) { return null; } }).filter(Boolean));
      } else if (s.type === "matches-attr") {
        // "name"="value" or name=value; either side may be /regex/flags. A bare name only checks that it exists.
        const m = /^\s*("?)(.+?)\1\s*(?:=\s*("?)(.*?)\3)?\s*$/.exec(arg);
        if (!m) return null;
        const nameTest = needle(m[2]), valueTest = m[4] === undefined ? null : needle(m[4]);
        if (!nameTest || (m[4] !== undefined && !valueTest)) return null;
        steps.push(list => list.filter(el => {
          for (const a of el.attributes || []) if (nameTest(a.name) && (!valueTest || valueTest(a.value))) return true;
          return false;
        }));
      } else if (s.type === "matches-css" || s.type === "matches-css-before" || s.type === "matches-css-after") {
        // property: value, where value may be /regex/flags. Compared with the computed style.
        const i = arg.indexOf(":");
        if (i <= 0) return null;
        const prop = arg.slice(0, i).trim().toLowerCase(), want = needle(arg.slice(i + 1).trim());
        if (!want || !/^[-a-z]+$/.test(prop)) return null;
        const pseudo = s.type === "matches-css-before" ? "::before" : s.type === "matches-css-after" ? "::after" : null;
        steps.push(list => list.filter(el => {
          try { return want(getComputedStyle(el, pseudo).getPropertyValue(prop)); } catch (e) { return false; }
        }));
      } else if (s.type === "xpath") {
        // An XPath expression: from the document when it starts the rule, otherwise from each element so far.
        steps.push(list => {
          const out = [], from = i === 0 ? [document] : list;
          for (const ctx of from) {
            try {
              const r = document.evaluate(arg, ctx, null, XPathResult.ORDERED_NODE_SNAPSHOT_TYPE, null);
              for (let k = 0; k < r.snapshotLength && out.length < 2000; k++) { const n = r.snapshotItem(k); if (n && n.nodeType === 1) out.push(n); }
            } catch (e) { }
          }
          return out;
        });
      } else return null;                            // anything newer is skipped, never guessed
    }
    const a = o.action || null;
    let act;
    if (!a) act = el => el.style.setProperty("display", "none", "important");
    else if (a.type === "remove") act = el => el.remove();
    else if (a.type === "style") {
      const css = String(a.arg || "");
      if (/url\(|expression|@import|\\/i.test(css)) return null;
      act = el => { el.style.cssText += ";" + css; };
    } else if (a.type === "remove-attr") { const n = String(a.arg || ""); act = el => { try { el.removeAttribute(n); } catch (e) { } }; }
    else if (a.type === "remove-class") { const n = String(a.arg || ""); act = el => el.classList.remove(n); }
    else return null;
    return { steps, act, done: new WeakSet() };
  }
  function runProcedural() {
    procTimer = 0;
    const began = performance.now();
    for (const r of rules) {
      let list;
      try {
        list = Array.from(r.steps[0]());
        for (let i = 1; i < r.steps.length && list.length; i++) list = Array.from(r.steps[i](list));
      } catch (e) { continue; }
      for (const el of list.slice(0, 500)) if (el && el !== document.documentElement && el !== document.body && !r.done.has(el)) { r.done.add(el); try { r.act(el); } catch (e) { } }
    }
    // Feeds such as Facebook's grow for as long as you scroll, so this never stops; it only slows down so that it
    // uses at most about 5% of the time on a slow phone.
    procWait = Math.min(5000, Math.max(Date.now() - started > WATCH_MS ? 700 : 400, (performance.now() - began) * 20));
  }

  // ---------- changes after load ----------
  function watch() {
    if ((!generic && !rules.length) || typeof MutationObserver !== "function") return;
    const mo = new MutationObserver(muts => {
      // After WATCH_MS, or when the name budget is used up, the class and id rules stop (they are the costly part).
      if (generic && (batches >= MAX_BATCHES || Date.now() - started > WATCH_MS)) {
        generic = false; pendC = []; pendI = [];
        mo.disconnect();
        if (rules.length) mo.observe(document.documentElement || document, { childList: true, subtree: true });
      }
      if (generic) {
        for (const m of muts) {
          if (m.type === "attributes") names(m.target);
          else for (const n of m.addedNodes) if (n.nodeType === 1) collect(n);
        }
        if (pendC.length || pendI.length) later();
      }
      if (rules.length && !procTimer) procTimer = setTimeout(runProcedural, procWait);
    });
    const root = document.documentElement || document;
    mo.observe(root, { childList: true, subtree: true, attributes: generic, attributeFilter: generic ? ["class", "id"] : undefined });
  }
})();
