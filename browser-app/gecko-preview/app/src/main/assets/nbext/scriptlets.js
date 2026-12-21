// Nepal Browser GeckoView preview: scriptlet runner (page world, document_start, every frame).
// Filter lists used by Brave and uBlock Origin fix ads that blocking addresses cannot reach with small page scripts
// ("scriptlets"): "example.com##+js(set-constant, adsEnabled, false)". Shields gives this runner the rules for the
// frame's site through nbext/scriptlet-rules (an isolated content script registered for that site, see
// background.js), and only the safe, well-known scriptlets below run. Rules named "trusted-..." never run.
// Each scriptlet is written from its documented behaviour (uBlock Origin wiki, AdGuard Scriptlets); no code is copied.
(function () {
  "use strict";
  // Once per document: a new tab's first page can reuse the blank page's window object.
  if (document.__nbScriptlets) return;
  try { Object.defineProperty(document, "__nbScriptlets", { value: true }); } catch (e) { return; }

  var MAGIC = "nb" + Math.random().toString(36).slice(2, 9);
  var noop = function () { };
  var applied = 0;

  // ---------- helpers ----------
  // A needle: "" matches everything, "/re/flags" is a regular expression, "!x" negates, anything else is plain text.
  function needle(s) {
    s = s == null ? "" : String(s);
    var not = false;
    if (s.charAt(0) === "!") { not = true; s = s.slice(1); }
    var re;
    if (s === "" || s === "*") re = /^/;
    else {
      var m = /^\/(.+)\/([gimsu]*)$/.exec(s);
      if (m) { try { re = new RegExp(m[1], m[2].replace("g", "")); } catch (e) { re = /(?!)/; } }
      else re = new RegExp(s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&"));
    }
    return { empty: s === "" || s === "*", test: function (t) { return re.test(String(t)) !== not; } };
  }
  function fnText(f) {
    try { return typeof f === "function" ? Function.prototype.toString.call(f) : String(f); } catch (e) { return ""; }
  }
  var VALUES = {
    "undefined": function () { return undefined; }, "false": function () { return false; }, "true": function () { return true; },
    "null": function () { return null; }, "''": function () { return ""; }, "emptyStr": function () { return ""; },
    "noopFunc": function () { return function () { }; }, "trueFunc": function () { return function () { return true; }; },
    "falseFunc": function () { return function () { return false; }; },
    "throwFunc": function () { return function () { throw new Error(); }; },
    "emptyArr": function () { return []; }, "emptyObj": function () { return {}; },
    "noopPromiseResolve": function () { return function () { return Promise.resolve(); }; },
    "yes": function () { return "yes"; }, "no": function () { return "no"; }, "on": function () { return "on"; }, "off": function () { return "off"; },
    "-1": function () { return -1; }, "0": function () { return 0; }, "1": function () { return 1; }
  };
  function value(raw) {
    if (raw === "") return { v: "" };
    if (Object.prototype.hasOwnProperty.call(VALUES, raw)) return { v: VALUES[raw]() };
    if (/^\d+$/.test(raw) && +raw <= 32767) return { v: +raw };
    return null;                                    // anything else is refused
  }
  // Define a property along a dotted chain, also when its parents only appear later.
  function onChain(owner, chain, makeDesc) {
    var dot = chain.indexOf(".");
    if (dot < 0) {
      var old = Object.getOwnPropertyDescriptor(owner, chain);
      if (old && !old.configurable) return;
      try { Object.defineProperty(owner, chain, makeDesc(old, owner)); applied++; } catch (e) { }
      return;
    }
    var prop = chain.slice(0, dot), rest = chain.slice(dot + 1);
    var cur;
    try { cur = owner[prop]; } catch (e) { return; }
    if (cur !== null && (typeof cur === "object" || typeof cur === "function")) { onChain(cur, rest, makeDesc); return; }
    var d = Object.getOwnPropertyDescriptor(owner, prop);
    if (d && !d.configurable) return;
    try {
      Object.defineProperty(owner, prop, {
        configurable: true, enumerable: true,
        get: function () { return cur; },
        set: function (v) { cur = v; if (v !== null && (typeof v === "object" || typeof v === "function")) onChain(v, rest, makeDesc); }
      });
    } catch (e) { }
  }
  function abort() { throw new ReferenceError(MAGIC); }
  window.addEventListener("error", function (e) {
    if (e && typeof e.message === "string" && e.message.indexOf(MAGIC) >= 0) e.preventDefault();
  }, true);
  function urlOf(r) { try { return typeof r === "string" ? r : r instanceof Request ? r.url : String(r); } catch (e) { return ""; } }
  // "url:x method:y" or just "x"; all given properties must match.
  function requestMatcher(spec) {
    spec = String(spec || "").trim();
    if (spec === "") return null;
    var parts = {};
    if (/^(url|method):/.test(spec)) spec.split(/\s+/).forEach(function (p) { var i = p.indexOf(":"); if (i > 0) parts[p.slice(0, i)] = needle(p.slice(i + 1)); });
    else parts.url = needle(spec);
    return function (url, method) {
      if (parts.url && !parts.url.test(url)) return false;
      if (parts.method && !parts.method.test(method || "GET")) return false;
      return true;
    };
  }
  function prune(obj, paths) {
    var hit = false;
    paths.forEach(function (path) {
      (function walk(o, segs) {
        if (!o || typeof o !== "object") return;
        var k = segs[0];
        if (segs.length === 1) {
          if (k === "[]") return;
          if (Object.prototype.hasOwnProperty.call(o, k)) { try { delete o[k]; hit = true; } catch (e) { } }
          return;
        }
        if (k === "[]") { for (var x in o) if (Object.prototype.hasOwnProperty.call(o, x)) walk(o[x], segs.slice(1)); return; }
        if (k === "[-]") {
          // Remove the list items in which the rest of the path exists (uBlock Origin's "[-]").
          if (!Array.isArray(o)) return;
          var rest = segs.slice(1).join(".");
          for (var i = o.length - 1; i >= 0; i--) if (has(o[i], rest)) { o.splice(i, 1); hit = true; }
          return;
        }
        if (Object.prototype.hasOwnProperty.call(o, k)) walk(o[k], segs.slice(1));
      })(obj, path.split("."));
    });
    return hit;
  }
  function has(obj, path) {
    if (path === "") return true;
    var segs = path.split("."), o = obj;
    for (var i = 0; i < segs.length; i++) {
      if (!o || typeof o !== "object") return false;
      if (segs[i] === "[]" || segs[i] === "[-]") return Object.keys(o).some(function (k) { return has(o[k], segs.slice(i + 1).join(".")); });
      if (!Object.prototype.hasOwnProperty.call(o, segs[i])) return false;
      o = o[segs[i]];
    }
    return true;
  }
  function pruner(props, required) {
    var paths = String(props || "").split(/\s+/).filter(Boolean);
    var needs = String(required || "").split(/\s+/).filter(Boolean);
    if (!paths.length) return null;
    return function (o) {
      if (!o || typeof o !== "object") return o;
      for (var i = 0; i < needs.length; i++) if (!has(o, needs[i])) return o;
      if (prune(o, paths)) applied++;
      return o;
    };
  }
  function whenReady(fn) {
    if (document.readyState !== "loading") fn();
    else document.addEventListener("DOMContentLoaded", fn, { once: true });
  }
  function watch(selector, fn, stay) {
    var run = function () { try { document.querySelectorAll(selector).forEach(fn); } catch (e) { } };
    run();
    whenReady(run);
    if (!window.MutationObserver) return;
    var timer = null;
    var mo = new MutationObserver(function () { if (timer === null) timer = setTimeout(function () { timer = null; run(); }, 50); });
    var start = function () { mo.observe(document.documentElement || document, { childList: true, subtree: true, attributes: true }); };
    if (document.documentElement) start(); else whenReady(start);
    if (!stay) setTimeout(function () { mo.disconnect(); }, 20000);
  }

  // ---------- shared wrappers (one wrapper each, many rules) ----------
  var jsonPruners = [], fetchPruners = [], timeoutRules = [], intervalRules = [], listenerRules = [], fetchBlocks = [],
      xhrBlocks = [], openRules = [], evalRules = [], timeoutBoosts = [], intervalBoosts = [];
  var wrapped = {};
  function wrapJson() {
    if (wrapped.json) return; wrapped.json = true;
    var parse = JSON.parse;
    JSON.parse = function (text, reviver) {
      var v = parse.apply(this, arguments);
      for (var i = 0; i < jsonPruners.length; i++) { try { jsonPruners[i](v); } catch (e) { } }
      return v;
    };
    if (window.Response && Response.prototype.json) {
      var json = Response.prototype.json;
      Response.prototype.json = function () {
        return json.apply(this, arguments).then(function (v) {
          for (var i = 0; i < jsonPruners.length; i++) { try { jsonPruners[i](v); } catch (e) { } }
          return v;
        });
      };
    }
  }
  function wrapFetch() {
    if (wrapped.fetch || !window.fetch) return; wrapped.fetch = true;
    var real = window.fetch;
    window.fetch = function (resource, init) {
      var url = urlOf(resource), method = (init && init.method) || (resource && resource.method) || "GET";
      for (var i = 0; i < fetchBlocks.length; i++) {
        if (fetchBlocks[i].match(url, method)) {
          applied++;
          return Promise.resolve(new Response(fetchBlocks[i].body, { status: 200, statusText: "OK" }));
        }
      }
      var p = real.apply(this, arguments);
      var rules = fetchPruners.filter(function (r) { return !r.match || r.match(url, method); });
      if (!rules.length) return p;
      return p.then(function (res) {
        return res.clone().text().then(function (t) {
          var o;
          try { o = JSON.parse(t); } catch (e) { return res; }
          rules.forEach(function (r) { r.prune(o); });
          return new Response(JSON.stringify(o), { status: res.status, statusText: res.statusText, headers: res.headers });
        }, function () { return res; });
      });
    };
  }
  function wrapTimer(name, rules, boosts) {
    if (wrapped[name]) return; wrapped[name] = true;
    var real = window[name];
    window[name] = function (fn, delay) {
      var text = fnText(fn), d = delay | 0;
      for (var i = 0; i < rules.length; i++) {
        var r = rules[i];
        if (r.fn.test(text) && (r.delay === null || (r.delayNot ? d !== r.delay : d === r.delay))) {
          applied++;
          arguments[0] = noop;
          break;
        }
      }
      for (var j = 0; j < boosts.length; j++) {
        var b = boosts[j];
        if (b.fn.test(text) && d === b.delay) { arguments[1] = Math.max(0, Math.round(d * b.boost)); applied++; break; }
      }
      return real.apply(this, arguments);
    };
  }
  function wrapListeners() {
    if (wrapped.listen) return; wrapped.listen = true;
    var real = EventTarget.prototype.addEventListener;
    EventTarget.prototype.addEventListener = function (type, handler) {
      var text = handler && typeof handler === "object" && handler.handleEvent ? fnText(handler.handleEvent) : fnText(handler);
      for (var i = 0; i < listenerRules.length; i++) {
        var r = listenerRules[i];
        if (r.type.test(type) && r.fn.test(text)) { applied++; return undefined; }
      }
      return real.apply(this, arguments);
    };
  }
  function wrapXhr() {
    if (wrapped.xhr || !window.XMLHttpRequest) return; wrapped.xhr = true;
    var P = XMLHttpRequest.prototype, open = P.open, send = P.send;
    P.open = function (method, url) {
      this.__nbBlocked = null;
      for (var i = 0; i < xhrBlocks.length; i++) if (xhrBlocks[i](String(url), String(method || "GET"))) { this.__nbBlocked = true; break; }
      return open.apply(this, arguments);
    };
    P.send = function () {
      if (!this.__nbBlocked) return send.apply(this, arguments);
      var x = this;
      applied++;
      try {
        Object.defineProperty(x, "readyState", { value: 4, configurable: true });
        Object.defineProperty(x, "status", { value: 200, configurable: true });
        Object.defineProperty(x, "statusText", { value: "OK", configurable: true });
        Object.defineProperty(x, "responseText", { value: "", configurable: true });
        Object.defineProperty(x, "response", { value: x.responseType === "json" ? null : "", configurable: true });
      } catch (e) { }
      setTimeout(function () {
        ["readystatechange", "load", "loadend"].forEach(function (t) { try { x.dispatchEvent(new Event(t)); } catch (e) { } });
      }, 1);
    };
  }
  function wrapOpen() {
    if (wrapped.open) return; wrapped.open = true;
    var real = window.open;
    window.open = function (url) {
      for (var i = 0; i < openRules.length; i++) if (openRules[i].test(url == null ? "" : String(url))) { applied++; return null; }
      return real.apply(this, arguments);
    };
  }
  function wrapEval() {
    if (wrapped.eval) return; wrapped.eval = true;
    var real = window.eval;
    window.eval = function (code) {
      for (var i = 0; i < evalRules.length; i++) if (evalRules[i].test(code)) { applied++; return undefined; }
      return real.call(window, code);
    };
  }

  // ---------- the scriptlets ----------
  var S = {
    "set-constant": function (chain, raw) {
      var v = value(String(raw === undefined ? "undefined" : raw));
      if (!chain || !v) return;
      onChain(window, chain, function () {
        return { configurable: true, enumerable: true, get: function () { return v.v; }, set: noop };
      });
    },
    "abort-on-property-read": function (chain) {
      if (!chain) return;
      onChain(window, chain, function () { return { configurable: true, get: abort, set: noop }; });
    },
    "abort-on-property-write": function (prop) {
      if (!prop || prop.indexOf(".") >= 0) return;
      var old = Object.getOwnPropertyDescriptor(window, prop);
      if (old && !old.configurable) return;
      try { Object.defineProperty(window, prop, { configurable: true, get: function () { return undefined; }, set: abort }); applied++; } catch (e) { }
    },
    "abort-current-script": function (chain, search) {
      if (!chain) return;
      var me = document.currentScript, n = needle(search);
      var check = function () {
        var s = document.currentScript;
        if (!s || s === me || !(s instanceof HTMLScriptElement)) return;
        var text = s.src ? s.src : s.textContent;
        if (n.empty || n.test(text) || (s.src && n.test(s.textContent))) abort();
      };
      onChain(window, chain, function (old, owner) {
        var store = old && "value" in old ? old.value : undefined, getter = old && old.get, setter = old && old.set;
        return {
          configurable: true, enumerable: old ? old.enumerable : true,
          get: function () { check(); return getter ? getter.call(this) : store; },
          set: function (v) { check(); if (setter) setter.call(this, v); else store = v; }
        };
      });
    },
    "json-prune": function (props, required) {
      var p = pruner(props, required);
      if (!p) return;
      jsonPruners.push(p); wrapJson();
    },
    "json-prune-fetch-response": function (props, required) {
      var p = pruner(props, required);
      if (!p) return;
      var rest = Array.prototype.slice.call(arguments, 2), match = null;
      for (var i = 0; i + 1 < rest.length; i += 2) if (rest[i] === "propsToMatch") match = requestMatcher(rest[i + 1]);
      fetchPruners.push({ prune: p, match: match }); wrapFetch();
    },
    "prevent-setTimeout": function (search, delay) {
      if (search === undefined && delay === undefined) return;
      timeoutRules.push(timerRule(search, delay)); wrapTimer("setTimeout", timeoutRules, timeoutBoosts);
    },
    "prevent-setInterval": function (search, delay) {
      if (search === undefined && delay === undefined) return;
      intervalRules.push(timerRule(search, delay)); wrapTimer("setInterval", intervalRules, intervalBoosts);
    },
    "nano-setTimeout-booster": function (search, delay, boost) {
      timeoutBoosts.push(boostRule(search, delay, boost)); wrapTimer("setTimeout", timeoutRules, timeoutBoosts);
    },
    "nano-setInterval-booster": function (search, delay, boost) {
      intervalBoosts.push(boostRule(search, delay, boost)); wrapTimer("setInterval", intervalRules, intervalBoosts);
    },
    "prevent-addEventListener": function (type, search) {
      if (type === undefined && search === undefined) return;
      listenerRules.push({ type: needle(type), fn: needle(search) }); wrapListeners();
    },
    "prevent-fetch": function (props, body) {
      var m = requestMatcher(props);
      if (!m) return;
      var b = body === "emptyObj" ? "{}" : body === "emptyArr" ? "[]" : "";
      fetchBlocks.push({ match: m, body: b }); wrapFetch();
    },
    "prevent-xhr": function (props) {
      var m = requestMatcher(props);
      if (!m) return;
      xhrBlocks.push(m); wrapXhr();
    },
    "remove-attr": function (attrs, selector, behavior) {
      var names = String(attrs || "").split(/\s*\|\s*/).filter(Boolean);
      if (!names.length) return;
      var sel = selector || names.map(function (a) { return "[" + a + "]"; }).join(",");
      watch(sel, function (el) { names.forEach(function (a) { if (el.hasAttribute(a)) { el.removeAttribute(a); applied++; } }); },
        String(behavior || "").indexOf("stay") >= 0);
    },
    "remove-class": function (classes, selector, behavior) {
      var names = String(classes || "").split(/\s*\|\s*/).filter(Boolean);
      if (!names.length) return;
      var sel = selector || names.map(function (c) { return "." + CSS.escape(c); }).join(",");
      watch(sel, function (el) { names.forEach(function (c) { if (el.classList.contains(c)) { el.classList.remove(c); applied++; } }); },
        String(behavior || "").indexOf("stay") >= 0);
    },
    "no-window-open-if": function (search) {
      openRules.push(needle(search)); wrapOpen();
    },
    "noeval-if": function (search) {
      evalRules.push(needle(search)); wrapEval();
    },
    "set-local-storage-item": function (key, raw) { storageItem("localStorage", key, raw); },
    "set-session-storage-item": function (key, raw) { storageItem("sessionStorage", key, raw); }
  };
  function timerRule(search, delay) {
    var d = String(delay == null ? "" : delay), not = d.charAt(0) === "!";
    if (not) d = d.slice(1);
    return { fn: needle(search), delay: /^\d+$/.test(d) ? +d : null, delayNot: not };
  }
  function boostRule(search, delay, boost) {
    var b = parseFloat(boost);
    if (!(b >= 0.001 && b <= 50)) b = 0.05;
    return { fn: needle(search), delay: /^\d+$/.test(String(delay)) ? +delay : 1000, boost: b };
  }
  function storageItem(where, key, raw) {
    if (!key) return;
    try {
      var store = window[where];
      if (raw === "$remove$") { store.removeItem(key); applied++; return; }
      var v = value(String(raw == null ? "" : raw));
      if (!v) return;
      store.setItem(key, v.v === undefined ? "undefined" : typeof v.v === "object" ? JSON.stringify(v.v) : String(v.v));
      applied++;
    } catch (e) { }
  }

  // ---------- rules for this frame ----------
  function run(json) {
    var rules;
    try { rules = JSON.parse.call(JSON, json); } catch (e) { return; }
    if (!Array.isArray(rules)) return;
    rules.forEach(function (r) {
      if (!Array.isArray(r) || typeof r[0] !== "string" || !Object.prototype.hasOwnProperty.call(S, r[0])) return;
      try { S[r[0]].apply(null, r.slice(1).map(String)); } catch (e) { }
    });
  }
  // The rules arrive from the isolated hand-over script as window.__nbPendingScriptlets (set through Firefox's
  // wrappedJSObject) and/or an "nb-scriptlets" event, whichever of the two scripts runs first.
  var done = false;
  var take = function (json) {
    if (done) return;
    if (typeof json !== "string") {
      try { json = window.__nbPendingScriptlets; } catch (e) { json = null; }
    }
    if (typeof json !== "string") return;
    done = true;
    try { delete window.__nbPendingScriptlets; } catch (e) { }
    window.removeEventListener("nb-scriptlets", onEvent, true);
    run(json);
  };
  var onEvent = function (e) { take(e && typeof e.detail === "string" ? e.detail : undefined); };
  window.addEventListener("nb-scriptlets", onEvent, true);
  take();
  try { Object.defineProperty(window, "__nbScriptletsApplied", { configurable: true, get: function () { return applied; } }); } catch (e) { }
})();
