// Nepal Browser GeckoView preview: scriptlet runner (page world, document_start, every frame).
// Filter lists used by Brave and uBlock Origin fix ads that blocking addresses cannot reach with small page scripts
// ("scriptlets"): "example.com##+js(set-constant, adsEnabled, false)". Shields gives this runner the rules for the
// frame's site through nbext/scriptlet-rules (an isolated content script registered for that site, see
// background.js), and only the safe, well-known scriptlets below run. Rules named "trusted-..." never run, with one
// exception: "trusted-prevent-dom-bypass" takes no code and no values from the list. It only gives a page's own blank
// frames the same cleaned functions the page has, so a site cannot fetch an uncleaned copy from an empty frame.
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
  // Some sites refuse to work (or put their ads back) when a built-in function no longer prints as "[native code]".
  // Wrapped functions therefore print as the function they wrap.
  var printed = new WeakMap(), printReal = Function.prototype.toString, printOn = false;
  function mask(fn, orig) {
    try {
      printed.set(fn, orig);
      Object.defineProperty(fn, "name", { value: orig.name, configurable: true });
      Object.defineProperty(fn, "length", { value: orig.length, configurable: true });
      if (!printOn) {
        printOn = true;
        var f = function toString() { return printReal.call(printed.has(this) ? printed.get(this) : this); };
        printed.set(f, printReal);
        Object.defineProperty(Function.prototype, "toString", { value: f, configurable: true, writable: true, enumerable: false });
      }
    } catch (e) { }
    return fn;
  }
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
  // The real property, also when it is inherited (document.write lives on Document.prototype, not on document).
  function realProp(owner, chain) {
    var k = chain.slice(chain.lastIndexOf(".") + 1), d;
    for (var o = owner; o; o = Object.getPrototypeOf(o)) { try { d = Object.getOwnPropertyDescriptor(o, k); } catch (e) { return undefined; } if (d) return d; }
    return undefined;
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
        if (k === "[]" || k === "*") { for (var x in o) if (Object.prototype.hasOwnProperty.call(o, x)) walk(o[x], segs.slice(1)); return; }
        if (k === "[-]") {
          // Remove the list items in which the rest of the path exists (uBlock Origin's "[-]").
          if (!Array.isArray(o)) return;
          var rest = segs.slice(1).join(".");
          for (var i = o.length - 1; i >= 0; i--) if (has(o[i], rest)) { o.splice(i, 1); hit = true; }
          return;
        }
        if (k === "{-}") {
          // The same for the properties of an object.
          var left = segs.slice(1).join(".");
          Object.keys(o).forEach(function (n) { if (has(o[n], left)) { try { delete o[n]; hit = true; } catch (e) { } } });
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
      if (segs[i] === "[]" || segs[i] === "[-]" || segs[i] === "{-}" || segs[i] === "*") return Object.keys(o).some(function (k) { return has(o[k], segs.slice(i + 1).join(".")); });
      if (!Object.prototype.hasOwnProperty.call(o, segs[i])) return false;
      o = o[segs[i]];
    }
    return true;
  }
  function pruner(props, required) {
    if (/^\$/.test(String(props || ""))) return editor(props);          // AdGuard: a JSONPath instead of a list of names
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
  // ---------- JSONPath, to find and remove parts of a site's data ----------
  // Two dialects. uBlock Origin: "..node[?.*.__typename=="SponsoredData"]", where a filter tests the value itself.
  // AdGuard: "$.data[?(@.is_promoted==true || @.ad)]", where a filter tests each child. Only removal is supported:
  // a path that would write a value ("=...", "+=...") is refused.
  var KEEP = {};
  function jsonPath(text) {
    var i = 0, ag = false, keys = [];
    text = String(text || "").trim();
    function fail() { throw new Error("path"); }
    function name() {
      var m = /^[\w$-]+/.exec(text.slice(i));
      if (!m) fail();
      i += m[0].length;
      return m[0];
    }
    function quoted() {
      var q = text.charAt(i), b = "";
      for (i++; i < text.length && text.charAt(i) !== q; i++) { if (text.charAt(i) === "\\") i++; b += text.charAt(i); }
      if (text.charAt(i) !== q) fail();
      i++;
      return b;
    }
    function literal() {
      var c = text.charAt(i), m;
      if (c === "'" || c === '"') return quoted();
      m = /^(true|false|null|-?\d+(?:\.\d+)?)/.exec(text.slice(i));
      if (!m) fail();
      i += m[0].length;
      return m[0] === "true" ? true : m[0] === "false" ? false : m[0] === "null" ? null : +m[0];
    }
    function test() {                                    // path, then optionally an operator and a value
      var not = false, steps, op, want, m;
      while (text.charAt(i) === " ") i++;
      if (text.charAt(i) === "!") { not = true; i++; }
      if (text.charAt(i) === "@") i++;
      steps = path(true, not);
      while (text.charAt(i) === " ") i++;
      m = /^(==|!=|\^=|\$=|\*=|>=|<=|>|<|=(?=\/))/.exec(text.slice(i));
      if (m) {
        op = m[0]; i += op.length;
        while (text.charAt(i) === " ") i++;
        if (op === "=") {
          m = /^\/((?:[^\/\\]|\\.)+)\/([imsu]*)/.exec(text.slice(i));
          if (!m) fail();
          i += m[0].length; want = new RegExp(m[1], m[2]);
        } else want = literal();
      }
      while (text.charAt(i) === " ") i++;
      return function (v) {
        var got = [], ok;
        walk({ r: v }, "r", steps, 0, function (o, k) { got.push(o[k]); }, { n: 20000 });
        ok = got.some(function (x) {
          if (!op) return ag ? x !== undefined && x !== null && x !== false : x !== undefined;
          if (op === "==") return x === want;
          if (op === "!=") return x !== want;
          if (op === "=") return want.test(String(x));
          if (op === ">") return x > want;
          if (op === "<") return x < want;
          if (op === ">=") return x >= want;
          if (op === "<=") return x <= want;
          if (typeof x !== "string") return false;
          return op === "^=" ? x.indexOf(want) === 0 : op === "*=" ? x.indexOf(want) >= 0 : x.slice(-String(want).length) === want;
        });
        return ok !== not;
      };
    }
    function group() {                                   // tests joined with && and ||, with parentheses
      function one() {
        var g;
        while (text.charAt(i) === " ") i++;
        if (text.charAt(i) !== "(") return test();
        i++; g = any();
        if (text.charAt(i) !== ")") fail();
        i++;
        while (text.charAt(i) === " ") i++;
        return g;
      }
      function all() {
        var l = [one()];
        while (text.substr(i, 2) === "&&") { i += 2; l.push(one()); }
        return function (v) { return l.every(function (t) { return t(v); }); };
      }
      function any() {
        var l = [all()];
        while (text.substr(i, 2) === "||") { i += 2; l.push(all()); }
        return function (v) { return l.some(function (t) { return t(v); }); };
      }
      return any();
    }
    function path(inner, quiet) {
      var steps = [], deep = false, c, t;
      for (;;) {
        c = text.charAt(i);
        if (c === ".") {
          i++;
          deep = false;
          if (text.charAt(i) === ".") { deep = true; i++; }
          if (text.charAt(i) === "[") { if (!deep) fail(); }
          else if (text.charAt(i) === "*") { i++; steps.push({ any: true, deep: deep }); deep = false; continue; }
          else { t = name(); if (!quiet && !ag) keys.push(t); steps.push({ key: t, deep: deep }); deep = false; continue; }
          c = "[";
        }
        if (c !== "[") break;
        i++;
        if (text.charAt(i) === "?") {
          i++;
          if (text.charAt(i) === "(") ag = true;
          t = group();
          steps.push({ test: t, child: ag, deep: deep });
        } else if (text.charAt(i) === "*") { i++; steps.push({ any: true, deep: deep }); }
        else if (text.charAt(i) === "'" || text.charAt(i) === '"') steps.push({ key: quoted(), deep: deep });
        else { t = /^\d+/.exec(text.slice(i)); if (!t) fail(); i += t[0].length; steps.push({ key: t[0], deep: deep }); }
        if (text.charAt(i) !== "]") fail();
        i++;
        deep = false;
      }
      if (!steps.length && !inner) fail();
      return steps;
    }
    if (text.charAt(0) === "$") { i = 1; if (/\[\?\(/.test(text)) ag = true; }
    var steps = path(false, false);
    if (i !== text.length) fail();                       // "=value", "+=value" and anything else that is not a path
    return { steps: steps, keys: keys };
  }
  function own(o, k) { return Object.prototype.hasOwnProperty.call(o, k); }
  function walk(o, k, steps, at, found, budget) {
    if (budget.n-- <= 0) return;
    if (at === steps.length) { found(o, k); return; }
    var s = steps[at], v = o[k], names, j;
    var obj = v !== null && typeof v === "object";
    if (s.test && !s.child) {
      if (s.test(v)) walk(o, k, steps, at + 1, found, budget);
    } else if (obj) {
      if (s.key !== undefined) { if (own(v, s.key)) walk(v, s.key, steps, at + 1, found, budget); }
      else {
        names = Object.keys(v);
        for (j = 0; j < names.length; j++) if (s.any || s.test(v[names[j]])) walk(v, names[j], steps, at + 1, found, budget);
      }
    }
    if (s.deep && obj) { names = Object.keys(v); for (j = 0; j < names.length; j++) if (v[names[j]] !== null && typeof v[names[j]] === "object") walk(v, names[j], steps, at, found, budget); }
  }
  // A function that removes everything the path finds from a parsed value. text, if known, is a quick way out.
  function editor(spec) {
    var p;
    try { p = jsonPath(spec); } catch (e) { return null; }
    return function (v, text) {
      if (v === null || typeof v !== "object") return v;
      if (typeof text === "string") for (var i = 0; i < p.keys.length; i++) if (text.indexOf(p.keys[i]) < 0) return v;
      var hits = [], lists = [];
      walk({ r: v }, "r", p.steps, 0, function (o, k) { if (o.r !== v || k !== "r") hits.push([o, k]); }, { n: 400000 });
      hits.forEach(function (h) {
        if (Array.isArray(h[0])) { h[0][h[1]] = KEEP; if (lists.indexOf(h[0]) < 0) lists.push(h[0]); }
        else { try { delete h[0][h[1]]; } catch (e) { } }
      });
      lists.forEach(function (l) { for (var i = l.length - 1; i >= 0; i--) if (l[i] === KEEP) l.splice(i, 1); });
      if (hits.length) applied++;
      return v;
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
  var jsonPruners = [], timeoutRules = [], intervalRules = [], listenerRules = [], fetchBlocks = [], xhrBlocks = [],
      openRules = [], evalRules = [], timeoutBoosts = [], intervalBoosts = [], fetchEdits = [], xhrEdits = [];
  var wrapped = {}, parseReal = JSON.parse, printJson = JSON.stringify;
  function cleanParsed(v, text) {
    if (v !== null && typeof v === "object") for (var i = 0; i < jsonPruners.length; i++) { try { jsonPruners[i](v, text); } catch (e) { } }
    return v;
  }
  function wrapJson() {
    if (wrapped.json) return; wrapped.json = true;
    var parse = JSON.parse;
    JSON.parse = mask(function (text, reviver) { return cleanParsed(parse.apply(this, arguments), typeof text === "string" ? text : undefined); }, parse);
    if (window.Response && Response.prototype.json) {
      var json = Response.prototype.json;
      Response.prototype.json = mask(function () { return json.apply(this, arguments).then(function (v) { return cleanParsed(v); }); }, json);
    }
  }
  // ---- answers from the server, changed before the page reads them (JSON, lines of JSON, video playlists) ----
  // Each rule is { match(url, method) or null, edit(text, finished) -> text }. A text that does not fit is left alone.
  function jsonEdit(fix) {
    return function (text) {
      var o, before = applied;
      if (!/^\s*[[{]/.test(text)) return text;
      try { o = parseReal(text); } catch (e) { return text; }
      fix(o, text);
      return applied === before ? text : printJson(o);
    };
  }
  // One JSON value on each line (Facebook sends its feed like this while it is still loading). Until the answer has
  // finished, the unfinished last line is held back, so what the page has already read never changes under it.
  function jsonlEdit(fix) {
    var one = jsonEdit(fix);
    return function (text, finished) {
      var end = finished ? text.length : text.lastIndexOf("\n") + 1;
      return text.slice(0, end).split("\n").map(function (l) { return l.length < 2 ? l : one(l); }).join("\n");
    };
  }
  function editAll(rules, text, finished) {
    for (var i = 0; i < rules.length; i++) { try { text = rules[i].edit(text, finished); } catch (e) { } }
    return text;
  }
  function wrapFetch() {
    if (wrapped.fetch || !window.fetch) return; wrapped.fetch = true;
    var real = window.fetch;
    window.fetch = mask(function (resource, init) {
      var url = urlOf(resource), method = (init && init.method) || (resource && resource.method) || "GET";
      for (var i = 0; i < fetchBlocks.length; i++) {
        if (fetchBlocks[i].match(url, method)) {
          applied++;
          return Promise.resolve(new Response(fetchBlocks[i].body, { status: 200, statusText: "OK" }));
        }
      }
      var p = real.apply(this, arguments);
      var rules = fetchEdits.filter(function (r) { return !r.match || r.match(url, method); });
      if (!rules.length) return p;
      return p.then(function (res) {
        if (!res.ok || res.type === "opaque" || res.status === 204) return res;
        return res.clone().text().then(function (t) {
          var out = editAll(rules, t, true);
          if (out === t) return res;
          var made = new Response(out, { status: res.status, statusText: res.statusText, headers: res.headers });
          ["url", "type", "redirected"].forEach(function (k) { try { Object.defineProperty(made, k, { value: res[k] }); } catch (e) { } });
          return made;
        }, function () { return res; });
      });
    }, real);
  }
  function wrapTimer(name, rules, boosts) {
    if (wrapped[name]) return; wrapped[name] = true;
    var real = window[name];
    window[name] = mask(function (fn, delay) {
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
    }, real);
  }
  function wrapListeners() {
    if (wrapped.listen) return; wrapped.listen = true;
    var real = EventTarget.prototype.addEventListener;
    EventTarget.prototype.addEventListener = mask(function (type, handler) {
      var text = handler && typeof handler === "object" && handler.handleEvent ? fnText(handler.handleEvent) : fnText(handler);
      for (var i = 0; i < listenerRules.length; i++) {
        var r = listenerRules[i];
        if (r.type.test(type) && r.fn.test(text)) { applied++; return undefined; }
      }
      return real.apply(this, arguments);
    }, real);
  }
  function wrapXhr() {
    if (wrapped.xhr || !window.XMLHttpRequest) return; wrapped.xhr = true;
    var P = XMLHttpRequest.prototype, open = P.open, send = P.send;
    var rulesOf = new WeakMap();
    P.open = mask(function (method, url) {
      this.__nbBlocked = null;
      var u = String(url), m = String(method || "GET");
      try { u = new URL(u, document.baseURI).href; } catch (e) { }
      var edits = xhrEdits.filter(function (r) { return !r.match || r.match(u, m); });
      if (edits.length) rulesOf.set(this, { rules: edits, from: null, done: false, text: "" }); else rulesOf.delete(this);
      for (var i = 0; i < xhrBlocks.length; i++) if (xhrBlocks[i](String(url), String(method || "GET"))) { this.__nbBlocked = true; break; }
      return open.apply(this, arguments);
    }, open);
    // The answer, as the page reads it.
    var textOf = Object.getOwnPropertyDescriptor(P, "responseText"), valueOf = Object.getOwnPropertyDescriptor(P, "response"),
        xmlOf = Object.getOwnPropertyDescriptor(P, "responseXML");
    function edited(x, raw) {
      var c = rulesOf.get(x), done = x.readyState === 4;
      if (!c || typeof raw !== "string" || raw === "" || x.readyState < 3) return raw;
      if (c.from !== raw || c.done !== done) { c.from = raw; c.done = done; c.text = editAll(c.rules, raw, done); }
      return c.text;
    }
    if (textOf && textOf.get && valueOf && valueOf.get) {
      Object.defineProperty(P, "responseText", { configurable: true, enumerable: true, get: mask(function () { return edited(this, textOf.get.call(this)); }, textOf.get) });
      Object.defineProperty(P, "response", { configurable: true, enumerable: true, get: mask(function () {
        var v = valueOf.get.call(this), c = rulesOf.get(this);
        if (typeof v === "string") return edited(this, v);
        if (!c || !v || this.readyState !== 4) return v;
        if (c.from === v) return c.text;
        if (this.responseType === "json") {
          c.from = v;
          try { c.text = parseReal(editAll(c.rules, printJson(v), true)); } catch (e) { c.text = v; }
          return c.text;
        }
        if (this.responseType === "arraybuffer" && v.byteLength < 8000000) {
          // Video players often ask for a playlist as bytes. Only text that a rule really changes is replaced.
          c.from = v; c.text = v;
          try {
            var t = new TextDecoder("utf-8", { fatal: true }).decode(v), out = editAll(c.rules, t, true);
            if (out !== t) c.text = new TextEncoder().encode(out).buffer;
          } catch (e) { }
          return c.text;
        }
        return v;
      }, valueOf.get) });
      if (xmlOf && xmlOf.get) Object.defineProperty(P, "responseXML", { configurable: true, enumerable: true, get: mask(function () {
        var v = xmlOf.get.call(this), c = rulesOf.get(this);
        if (!v || !c || this.readyState !== 4) return v;
        if (c.xmlFrom === v) return c.xml;
        c.xmlFrom = v; c.xml = v;
        try {
          var t = new XMLSerializer().serializeToString(v), out = editAll(c.rules, t, true);
          if (out !== t) c.xml = new DOMParser().parseFromString(out, "text/xml");
        } catch (e) { }
        return c.xml;
      }, xmlOf.get) });
    }
    P.send = mask(function () {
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
    }, send);
  }
  function wrapOpen() {
    if (wrapped.open) return; wrapped.open = true;
    var real = window.open;
    window.open = mask(function (url) {
      for (var i = 0; i < openRules.length; i++) if (openRules[i].test(url == null ? "" : String(url))) { applied++; return null; }
      return real.apply(this, arguments);
    }, real);
  }
  function wrapEval() {
    if (wrapped.eval) return; wrapped.eval = true;
    var real = window.eval;
    window.eval = mask(function (code) {
      for (var i = 0; i < evalRules.length; i++) if (evalRules[i].test(code)) { applied++; return undefined; }
      return real.call(window, code);
    }, real);
  }

  // ---------- video playlists ----------
  // HLS (.m3u8): drop the pieces of video whose lines match, with the lines that describe them.
  function m3uEdit(what) {
    var m = /^\/([\s\S]+)\/([gimsu]*)$/.exec(String(what || "")), n = needle(what);
    var block = null;
    if (m && /m|s/.test(m[2])) { try { block = new RegExp(m[1], m[2].indexOf("g") < 0 ? m[2] + "g" : m[2]); } catch (e) { return null; } }
    return function (text) {
      if (!/^\s*#EXTM3U/.test(text)) return text;
      var out;
      if (block) out = text.replace(block, "");
      else {
        var lines = text.split(/\r?\n/), keep = [], tags = [], cut = 0;
        lines.forEach(function (l) {
          if (l === "" || l.charAt(0) === "#") {
            // Lines about the whole list, and marks between pieces, never go away with a piece.
            if (/^#(EXTINF|EXT-X-BYTERANGE|EXT-X-PROGRAM-DATE-TIME|EXT-X-CUE|EXT-X-DATERANGE|UPLYNK|EXT-X-ASSET|EXT-X-SCTE)/.test(l)) tags.push(l);
            else { if (tags.length) { keep = keep.concat(tags); tags = []; } keep.push(l); }
            return;
          }
          if (n.test(l) || tags.some(function (t) { return n.test(t); })) { cut++; tags = []; return; }
          keep = keep.concat(tags, [l]); tags = [];
        });
        out = cut ? keep.concat(tags).join("\n") : text;
      }
      // A list with nothing left to play would only show an error: keep the original then.
      if (out === text || !/^(?!#)\S/m.test(out)) return text;
      applied++;
      return out;
    };
  }
  // DASH (.mpd) and VAST / VMAP ad lists: drop the parts a selector or an XPath finds.
  function xmlEdit(selector, needs) {
    var x = /^xpath\(([\s\S]+)\)$/.exec(String(selector || "").trim());
    if (!selector) return null;
    return function (text) {
      if (!/^\s*</.test(text)) return text;
      var d = new DOMParser().parseFromString(text, "text/xml"), hits = [];
      if (!d || d.querySelector("parsererror")) return text;
      if (needs && !d.querySelector(needs)) return text;
      if (x) { var r = d.evaluate(x[1], d, null, XPathResult.ORDERED_NODE_SNAPSHOT_TYPE, null); for (var i = 0; i < r.snapshotLength; i++) hits.push(r.snapshotItem(i)); }
      else hits = Array.prototype.slice.call(d.querySelectorAll(selector));
      if (!hits.length) return text;
      hits.forEach(function (n) { if (n.nodeType === 2) n.ownerElement.removeAttributeNode(n); else if (n.parentNode && n !== d.documentElement) n.parentNode.removeChild(n); });
      applied++;
      return new XMLSerializer().serializeToString(d);
    };
  }
  // "propsToMatch, url:/x" anywhere after the first arguments.
  function matcherIn(args, from) {
    for (var i = from; i + 1 < args.length; i++) if (args[i] === "propsToMatch") return requestMatcher(args[i + 1]);
    return null;
  }
  function onFetch(edit, match) { if (edit) { fetchEdits.push({ edit: edit, match: match }); wrapFetch(); } }
  function onXhr(edit, match) { if (edit) { xhrEdits.push({ edit: edit, match: match }); wrapXhr(); } }

  // ---------- cookies ----------
  function safeCookie(v) {
    return /^(true|t|false|f|yes|y|no|n|ok|on|off|accept|accepted|notaccepted|reject|rejected|allow|allowed|disallow|deny|denied|enable|enabled|disable|disabled|necessary|required|essential|hide|hidden|closed|dismiss|dismissed|done|set|granted)$/i.test(v)
        || (/^\d{1,5}$/.test(v) && +v <= 32767);
  }
  function cookieNames() {
    try { return document.cookie.split(";").map(function (c) { return c.split("=")[0].trim(); }).filter(Boolean); } catch (e) { return []; }
  }
  function dropCookies(n) {
    cookieNames().forEach(function (name) {
      if (!n.test(name)) return;
      var gone = "=; expires=Thu, 01 Jan 1970 00:00:00 GMT", host = location.hostname, parts = host.split(".");
      ["", "; path=/"].forEach(function (path) {
        document.cookie = name + gone + path;
        for (var i = 0; i < parts.length - 1; i++) document.cookie = name + gone + path + "; domain=." + parts.slice(i).join(".");
      });
      applied++;
    });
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
        old = old || realProp(owner, chain);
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
    "json-prune-fetch-response": function (props, required, a, b) {
      var p = pruner(props, required);
      // AdGuard gives the address as the third argument, uBlock Origin after "propsToMatch".
      if (p) onFetch(jsonEdit(p), a && a !== "propsToMatch" ? requestMatcher(a) : matcherIn(arguments, 2));
    },
    "json-prune-xhr-response": function (props, required, a) {
      var p = pruner(props, required);
      if (p) onXhr(jsonEdit(p), a && a !== "propsToMatch" ? requestMatcher(a) : matcherIn(arguments, 2));
    },
    "json-edit": function (path) {
      var e = editor(path), min = null;
      if (!e) return;
      for (var i = 1; i + 1 < arguments.length; i++) if (arguments[i] === "matches") min = needle(arguments[i + 1]);
      jsonPruners.push(function (v, text) { if (!min || text === undefined || min.test(text)) e(v, text); }); wrapJson();
    },
    "json-edit-fetch-response": function (path) { var e = editor(path); if (e) onFetch(jsonEdit(e), matcherIn(arguments, 1)); },
    "json-edit-xhr-response": function (path) { var e = editor(path); if (e) onXhr(jsonEdit(e), matcherIn(arguments, 1)); },
    "jsonl-edit-fetch-response": function (path) { var e = editor(path); if (e) onFetch(jsonlEdit(e), matcherIn(arguments, 1)); },
    "jsonl-edit-xhr-response": function (path) { var e = editor(path); if (e) onXhr(jsonlEdit(e), matcherIn(arguments, 1)); },
    "m3u-prune": function (what, url) {
      var e = what ? m3uEdit(what) : null, m = requestMatcher(url);
      if (e) { onFetch(e, m); onXhr(e, m); }
    },
    "xml-prune": function (selector, needs, url) {
      var e = xmlEdit(selector, needs), m = requestMatcher(url);
      if (e) { onFetch(e, m); onXhr(e, m); }
    },
    "remove-node-text": function (kind, what) {
      // Empties an inline script (or another node) with this text before the browser runs it.
      if (!kind || !what || !window.MutationObserver) return;
      var name = String(kind).toLowerCase(), n = needle(what), more = [], less = [], parent = null, me = document.currentScript;
      for (var i = 2; i < arguments.length; i++) {
        if ((arguments[i] === "condition" || arguments[i] === "includes") && arguments[i + 1]) more.push(needle(arguments[++i]));
        else if (arguments[i] === "excludes" && arguments[i + 1]) less.push(needle(arguments[++i]));
        else if (arguments[i] === "sedCount") i++;
        else if (i === 2) parent = arguments[i];
      }
      var check = function (node) {
        if (node === me || node.nodeName.toLowerCase() !== name) return;
        var t = node.textContent;
        if (!t || !n.test(t) || !more.every(function (x) { return x.test(t); }) || less.some(function (x) { return x.test(t); })) return;
        if (parent) { try { if (!node.parentElement || !node.parentElement.closest(parent)) return; } catch (e) { return; } }
        node.textContent = ""; applied++;
      };
      nodeRules.push(check); wrapNodes();
    },
    "abort-on-stack-trace": function (chain, stack) {
      if (!chain || !stack) return;
      var n = needle(stack), special = stack === "inlineScript" || stack === "injectedScript";
      var bad = function () {
        var t = String(new Error().stack || "");
        // The first lines are this check itself.
        t = t.split("\n").filter(function (l) { return l && !/^Error/.test(l); }).slice(2).join("\n");
        return special ? t.indexOf(location.href.split("#")[0]) >= 0 : n.test(t);
      };
      onChain(window, chain, function (old, owner) {
        old = old || realProp(owner, chain);
        var store = old && "value" in old ? old.value : undefined, g = old && old.get, st = old && old.set;
        return {
          configurable: true, enumerable: old ? old.enumerable : true,
          get: function () { if (bad()) { applied++; abort(); } return g ? g.call(this) : store; },
          set: function (v) { if (bad()) { applied++; abort(); } if (st) st.call(this, v); else store = v; }
        };
      });
    },
    "set-cookie": function (name, raw, path) {
      raw = String(raw == null ? "" : raw);
      if (!name || !/^[\w.$!%&'*+^`|~#-]+$/.test(name) || !safeCookie(raw)) return;
      if (cookieNames().indexOf(name) >= 0 && document.cookie.split(/;\s*/).indexOf(name + "=" + raw) >= 0) return;
      document.cookie = name + "=" + raw + (path === "none" ? "" : "; path=/") + (location.protocol === "https:" ? "; Secure" : ""); applied++;
    },
    "remove-cookie": function (name, when, events) {
      var n = needle(name), run = function () { dropCookies(n); };
      run();
      window.addEventListener("beforeunload", run);
      if (when === "when" && events) String(events).split(/\s+/).forEach(function (t) { document.addEventListener(t, run, { passive: true }); });
    },
    "nowebrtc": function () {
      ["RTCPeerConnection", "webkitRTCPeerConnection", "mozRTCPeerConnection"].forEach(function (k) {
        if (!window[k]) return;
        var real = window[k], none = function () { };
        var Fake = mask(function () { applied++; }, real);
        ["close", "addEventListener", "removeEventListener"].forEach(function (m) { Fake.prototype[m] = none; });
        Fake.prototype.createDataChannel = function () { return { close: none, send: none }; };
        ["createOffer", "createAnswer", "setLocalDescription", "setRemoteDescription"].forEach(function (m) { Fake.prototype[m] = function () { return Promise.reject(new Error("blocked")); }; });
        try { Object.defineProperty(window, k, { value: Fake, configurable: true, writable: true }); } catch (e) { }
      });
    },
    "href-sanitizer": function (selector, from) {
      // Links that go through a tracking or advertising address first: put the real address back.
      if (!selector) return;
      from = String(from || "text").trim();
      if (!/^(text|\?[\w-]+|\[[\w-]+\])$/.test(from)) return;
      watch(selector, function (el) {
        if (!el.hasAttribute("href")) return;
        var to = "";
        try {
          if (from === "text") to = String(el.textContent || "").trim().replace(/^[^\x21-\x7e]+/, "");
          else if (from.charAt(0) === "?") to = new URL(el.href).searchParams.get(from.slice(1)) || "";
          else to = el.getAttribute(from.slice(1, -1)) || "";
          var u = new URL(to, from.charAt(0) === "[" ? document.baseURI : undefined);
          if (!/^https?:$/.test(u.protocol) || u.href === el.href) return;
          el.setAttribute("href", u.href); applied++;
        } catch (e) { }
      }, true);
    },
    "set-attr": function (selector, attr, raw) {
      raw = String(raw == null ? "" : raw);
      if (!selector || !attr || /^on|^(srcdoc|style|action|formaction)$/i.test(attr)) return;
      var copy = /^\[([\w-]+)\]$/.exec(raw);
      if (!copy && !/^(|true|false)$/.test(raw) && !(/^\d+$/.test(raw) && +raw <= 32767)) return;
      watch(selector, function (el) {
        var v = copy ? el.getAttribute(copy[1]) : raw;
        if (v === null || el.getAttribute(attr) === v) return;
        if (/^(src|href|data|xlink:href)$/i.test(attr)) { try { if (!/^https?:$/.test(new URL(v, document.baseURI).protocol)) return; } catch (e) { return; } }
        el.setAttribute(attr, v); applied++;
      }, true);
    },
    "prevent-element-src-loading": function (tag, what) {
      var T = { script: window.HTMLScriptElement, img: window.HTMLImageElement, iframe: window.HTMLIFrameElement }[String(tag).toLowerCase()];
      var blank = { script: "data:text/javascript,", img: "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7", iframe: "about:blank" }[String(tag).toLowerCase()];
      if (!T || !what) return;
      var n = needle(what), d = Object.getOwnPropertyDescriptor(T.prototype, "src"), set = Element.prototype.setAttribute;
      if (!d || !d.set) return;
      Object.defineProperty(T.prototype, "src", { configurable: true, enumerable: true,
        get: d.get, set: mask(function (v) { if (n.test(v)) { applied++; v = blank; } return d.set.call(this, v); }, d.set) });
      Element.prototype.setAttribute = mask(function (k, v) {
        if (this instanceof T && String(k).toLowerCase() === "src" && n.test(v)) { applied++; return set.call(this, k, blank); }
        return set.apply(this, arguments);
      }, set);
    },
    "prevent-innerHTML": function (selector, what) {
      var d = Object.getOwnPropertyDescriptor(Element.prototype, "innerHTML"), n = needle(what);
      if (!d || !d.set || (!selector && !what)) return;
      Object.defineProperty(Element.prototype, "innerHTML", { configurable: true, enumerable: true, get: d.get, set: mask(function (v) {
        try { if ((!selector || this.matches(selector)) && n.test(v)) { applied++; return; } } catch (e) { }
        d.set.call(this, v);
      }, d.set) });
    },
    "hide-in-shadow-dom": function (selector) {
      var real = Element.prototype.attachShadow;
      if (!selector || !real || /[{}]/.test(selector)) return;
      Element.prototype.attachShadow = mask(function () {
        var root = real.apply(this, arguments);
        try { var st = document.createElement("style"); st.textContent = selector + "{display:none!important}"; root.appendChild(st);
          // Sites often fill the root with innerHTML, which throws the style away: put it back.
          new MutationObserver(function () { if (st.parentNode !== root) root.appendChild(st); }).observe(root, { childList: true }); applied++; } catch (e) { }
        return root;
      }, real);
    },
    "refresh-defuser": function (delay) {
      whenReady(function () {
        var m = document.querySelector('meta[http-equiv="refresh" i][content]');
        if (!m) return;
        var s = parseFloat(delay || m.getAttribute("content"));
        if (s >= 0) setTimeout(function () { applied++; window.stop(); }, Math.max(0, s * 1000 - 100));
      });
    },
    "noeval": function () { evalRules.push(needle("")); wrapEval(); },
    "nofab": function () {
      // The two well-known "ad blocker found" checkers: always answer "not found".
      var none = function () { };
      var Fab = function () { };
      Fab.prototype = { check: function () { return false; }, clearEvent: none, emitEvent: none, setOption: none,
        on: function (found, fn) { if (!found && typeof fn === "function") setTimeout(fn, 1); return this; },
        onDetected: function () { return this; }, onNotDetected: function (fn) { if (typeof fn === "function") setTimeout(fn, 1); return this; } };
      var one = new Fab();
      ["FuckAdBlock", "BlockAdBlock", "SniffAdBlock"].forEach(function (k) { fixed(k, Fab); });
      ["fuckAdBlock", "blockAdBlock", "sniffAdBlock"].forEach(function (k) { fixed(k, one); });
      applied++;
    },
    "popads-dummy": function () { ["PopAds", "popns"].forEach(function (k) { fixed(k, {}); }); applied++; },
    "prevent-dom-bypass": function (method, target) {
      // A page can take an untouched JSON.parse or XMLHttpRequest out of an empty frame it makes itself. Frames that
      // go in through this method get the page's own (cleaned) version instead. Nothing from the list runs here.
      var m = /^(Node|Element|Document|HTMLElement)\.prototype\.(\w+)$/.exec(String(method || ""));
      if (!m || !window[m[1]] || (target && !/^[\w$]+(\.[\w$]+){0,3}$/.test(target))) return;
      var owner = window[m[1]].prototype, key = m[1] + "." + m[2];
      if (typeof owner[m[2]] !== "function") return;
      if (bypass[key]) { bypass[key].push(target); return; }
      var list = bypass[key] = [target], real = owner[m[2]];
      owner[m[2]] = mask(function () {
        var r = real.apply(this, arguments);
        for (var i = 0; i < arguments.length; i++) {
          var n = arguments[i];
          if (n instanceof HTMLIFrameElement) giveOurs(n, list);
          else if (n && n.nodeType === 1 && n.firstElementChild) { try { n.querySelectorAll("iframe").forEach(function (f) { giveOurs(f, list); }); } catch (e) { } }
        }
        return r;
      }, real);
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
  function fixed(k, v) { try { delete window[k]; Object.defineProperty(window, k, { get: function () { return v; }, set: noop, configurable: true }); } catch (e) { } }
  var nodeRules = [], bypass = {};
  function wrapNodes() {
    var look = function (n) { for (var i = 0; i < nodeRules.length; i++) { try { nodeRules[i](n); } catch (e) { } } };
    // Rules that arrive after the first one also look at what is already there.
    (function all(n) { look(n); for (var c = n.firstChild; c; c = c.nextSibling) all(c); })(document);
    if (wrapped.nodes) return; wrapped.nodes = true;
    var mo = new MutationObserver(function (list) {
      for (var i = 0; i < list.length; i++) for (var j = 0; j < list[i].addedNodes.length; j++) {
        var n = list[i].addedNodes[j];
        look(n);
        if (n.nodeType === 1 && n.firstChild && n.nodeName !== "SCRIPT") { var w = document.createTreeWalker(n), x; while ((x = w.nextNode())) look(x); }
      }
    });
    mo.observe(document, { childList: true, subtree: true });
    // These scripts belong to the page as it loads; feeds that grow for hours need no further checking.
    whenReady(function () { setTimeout(function () { mo.disconnect(); wrapped.nodes = false; }, 20000); });
  }
  function giveOurs(frame, targets) {
    var w;
    try { w = frame.contentWindow; if (!w || !w.document) return; } catch (e) { return; }      // another site's frame
    targets.forEach(function (t) {
      if (!t) return;
      try {
        var segs = t.split("."), last = segs.pop(), from = window, to = w;
        segs.forEach(function (k) { from = from[k]; to = to[k]; });
        if (last !== "prototype") { to[last] = from[last]; return; }
        from = from.prototype; to = to.prototype;
        Object.getOwnPropertyNames(from).forEach(function (k) {
          var d = Object.getOwnPropertyDescriptor(from, k), o = Object.getOwnPropertyDescriptor(to, k);
          if (k !== "constructor" && o && o.configurable) Object.defineProperty(to, k, d);
        });
      } catch (e) { }
    });
  }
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
    try { rules = parseReal(json); } catch (e) { return; }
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
