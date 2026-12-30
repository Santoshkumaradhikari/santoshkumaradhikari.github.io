"use strict";
// Nepal Browser GeckoView preview: site-scoped fingerprint randomisation ("farbling", as Brave calls it).
// Runs as an isolated content script in every frame at document_start, before the page's own scripts.
//
// Fingerprinting scripts read tiny details of how this phone draws a canvas, mixes audio or reports its hardware,
// and combine them into an ID that is the same on every site. Here each site sees slightly different, stable values:
// the same site gets the same answers for the whole session, so it keeps working, but two sites cannot match them.
//
// The per-site seed comes from a secret session key that only this isolated script sees (background.js registers
// it just before this file). The page never sees the key, so it cannot undo the noise or work out other sites' seeds.
// Every change is wrapped in try/catch: if anything fails, the page gets the browser's normal answer.
(function () {
  if (window.__nbFarble) return;
  try { Object.defineProperty(window, "__nbFarble", { value: true }); } catch (e) { return; }
  if (!/^https?:$/.test(location.protocol) && location.protocol !== "about:") return;
  const KEY = typeof __nbFarbleKey === "string" ? __nbFarbleKey : "";
  const OFF = typeof __nbFarbleOff === "object" && __nbFarbleOff ? __nbFarbleOff : [];
  const STRICT = typeof __nbFarbleStrict === "boolean" ? __nbFarbleStrict : false;
  if (!KEY) return;

  // ---------- the site the noise belongs to ----------
  // Brave keys farbling on the top-level site. A cross-site frame cannot read the top page's address, so it uses the
  // page that embedded it (document.referrer, usually the top page), and its own site only when that is empty.
  const TWO = /\.(co|com|net|org|gov|edu|ac|or|ne|go|mil|nic|ltd|plc|sch|info|biz|gen|ind|firm|res)\.[a-z]{2}$/;
  function site(host) {
    host = String(host || "").toLowerCase().replace(/\.$/, "");
    if (!host || /^[\d.]+$/.test(host) || host.indexOf(":") >= 0) return host;
    const parts = host.split(".");
    if (parts.length <= 2) return host;
    return parts.slice(TWO.test(host) ? -3 : -2).join(".");
  }
  function topHost() {
    try { if (window.top === window) return location.hostname; } catch (e) { }
    try { return window.top.location.hostname; } catch (e) { }
    try { if (document.referrer) return new URL(document.referrer).hostname; } catch (e) { }
    return location.hostname;
  }
  const SITE = site(topHost());
  if (!SITE || OFF.indexOf(SITE) >= 0) return;

  // ---------- deterministic randomness ----------
  // FNV-1a over key + site gives a 32-bit seed; mulberry32 turns a seed into a stream.
  function hash(s) {
    let h = 0x811c9dc5;
    for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 0x01000193); }
    return h >>> 0;
  }
  function stream(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6D2B79F5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }
  const SEED = hash(KEY + "|" + SITE);

  // ---------- Firefox's way of changing page objects from an isolated script ----------
  const W = window.wrappedJSObject || window;
  // In Firefox a page function's own .apply() cannot read a list that belongs to this script ("Permission denied to
  // access property length"), which broke canvas, WebGL and audio on pages. Reflect.apply hands over each argument.
  const call = Reflect.apply;
  // Arrays from the page arrive wrapped, and their numbers cannot be changed through the wrapper.
  const raw = x => (x && x.wrappedJSObject) || x;
  const exp = typeof exportFunction === "function"
    ? (fn, target, name) => exportFunction(fn, target, { defineAs: name })
    : (fn, target, name) => { target[name] = fn; return fn; };
  const expGetter = (fn) => (typeof exportFunction === "function" ? exportFunction(fn, W) : fn);
  function wrap(proto, name, make) {
    try {
      if (!proto) return;
      const orig = proto[name];
      if (typeof orig !== "function") return;
      exp(make(orig), proto, name);
    } catch (e) { }
  }
  function getter(proto, name, value) {
    try {
      if (!proto) return;
      Object.defineProperty(proto, name, { get: expGetter(function () { return value; }), configurable: true, enumerable: true });
    } catch (e) { }
  }

  // ---------- canvas ----------
  // A few pixels change by one step in one colour channel. Which pixels depends on the site and the canvas size,
  // so the same drawing gives the same result every time on one site and a different one on the next.
  const C2D = W.CanvasRenderingContext2D && W.CanvasRenderingContext2D.prototype;
  const CANVAS = W.HTMLCanvasElement && W.HTMLCanvasElement.prototype;
  const OFFSCREEN = W.OffscreenCanvas && W.OffscreenCanvas.prototype;
  const origGetImageData = C2D && C2D.getImageData;
  const origPutImageData = C2D && C2D.putImageData;
  const origGetContext = CANVAS && CANVAS.getContext;
  const origToDataURL = CANVAS && CANVAS.toDataURL;
  const origToBlob = CANVAS && CANVAS.toBlob;
  const origDrawImage = C2D && C2D.drawImage;

  function noisePixels(data, w, h) {
    if (!data || !w || !h) return;
    const total = w * h;
    const rnd = stream(SEED ^ Math.imul(w, 73856093) ^ Math.imul(h, 19349663));
    const count = Math.min(10, Math.max(1, Math.floor(total / 2000)));
    // Only pixels that are drawn (not fully transparent): a transparent pixel's colour is lost when it is exported.
    for (let i = 0, tries = 0; i < count && tries < count * 40; tries++) {
      const px = Math.floor(rnd() * total) * 4, ch = Math.floor(rnd() * 3), up = rnd() < 0.5;
      if (data[px + 3] === 0) continue;
      const v = data[px + ch];
      data[px + ch] = v >= 255 ? 254 : v <= 0 ? 1 : v + (up ? -1 : 1);
      i++;
    }
  }
  wrap(C2D, "getImageData", orig => function () {
    const img = call(orig, this, arguments);
    try { const m = raw(img); noisePixels(m.data, m.width, m.height); } catch (e) { }
    return img;
  });
  // toDataURL / toBlob: draw the canvas onto a copy, add the same noise there, export the copy.
  function noisyCopy(canvas) {
    const w = canvas.width, h = canvas.height;
    if (!w || !h || w * h > 4096 * 4096) return null;
    const copy = W.document.createElement("canvas");
    copy.width = w; copy.height = h;
    const ctx = origGetContext.call(copy, "2d");
    if (!ctx) return null;
    origDrawImage.call(ctx, canvas, 0, 0);
    const img = origGetImageData.call(ctx, 0, 0, w, h);
    noisePixels(img.data, w, h);
    origPutImageData.call(ctx, img, 0, 0);
    return copy;
  }
  wrap(CANVAS, "toDataURL", orig => function () {
    try { const copy = noisyCopy(this); if (copy) return call(orig, copy, arguments); } catch (e) { }
    return call(orig, this, arguments);
  });
  wrap(CANVAS, "toBlob", orig => function () {
    try { const copy = noisyCopy(this); if (copy) return call(orig, copy, arguments); } catch (e) { }
    return call(orig, this, arguments);
  });
  if (OFFSCREEN) wrap(OFFSCREEN, "convertToBlob", orig => function () {
    try {
      const ctx = this.getContext("2d");
      if (ctx && origGetImageData) {
        const img = origGetImageData.call(ctx, 0, 0, this.width, this.height);
        noisePixels(img.data, this.width, this.height);
        origPutImageData.call(ctx, img, 0, 0);
      }
    } catch (e) { }
    return call(orig, this, arguments);
  });

  // ---------- WebGL ----------
  function glReadPixels(orig) {
    return function (x, y, w, h, format, type, pixels) {
      const r = call(orig, this, arguments);
      try { const p = raw(pixels); if (p && p.length >= w * h * 4) noisePixels(p, w, h); } catch (e) { }
      return r;
    };
  }
  function glParameter(orig) {
    return function (p) {
      // Strict mode hides the graphics chip's name (UNMASKED_VENDOR_WEBGL / UNMASKED_RENDERER_WEBGL).
      if (STRICT && (p === 37445 || p === 37446)) return p === 37445 ? "Mozilla" : "Mozilla";
      return call(orig, this, arguments);
    };
  }
  for (const name of ["WebGLRenderingContext", "WebGL2RenderingContext"]) {
    const proto = W[name] && W[name].prototype;
    wrap(proto, "readPixels", glReadPixels);
    wrap(proto, "getParameter", glParameter);
  }

  // ---------- audio ----------
  // Every sample is scaled by a factor a hair below 1 that depends on the site, once per buffer.
  const AB = W.AudioBuffer && W.AudioBuffer.prototype;
  const AN = W.AnalyserNode && W.AnalyserNode.prototype;
  const factor = 1 - (stream(SEED ^ 0x5bd1e995)() * 1e-4 + 1e-6);
  const touched = new WeakSet();
  function scale(arr) { for (let i = 0; i < arr.length; i++) arr[i] = arr[i] * factor; }
  wrap(AB, "getChannelData", orig => function () {
    const data = call(orig, this, arguments);
    try { const d = raw(data); if (!touched.has(d)) { touched.add(d); scale(d); } } catch (e) { }
    return data;
  });
  wrap(AB, "copyFromChannel", orig => function (dest) {
    const r = call(orig, this, arguments);
    try { scale(raw(dest)); } catch (e) { }
    return r;
  });
  wrap(AN, "getFloatFrequencyData", orig => function (arr) {
    const r = call(orig, this, arguments);
    try { const a = raw(arr); for (let i = 0; i < a.length; i++) a[i] = a[i] + (factor - 1) * 10; } catch (e) { }
    return r;
  });
  wrap(AN, "getFloatTimeDomainData", orig => function (arr) {
    const r = call(orig, this, arguments);
    try { scale(raw(arr)); } catch (e) { }
    return r;
  });

  // ---------- hardware ----------
  // Like Brave: a number of processor cores between 2 and the real count, fixed per site.
  try {
    const NAV = W.Navigator && W.Navigator.prototype;
    const real = navigator.hardwareConcurrency | 0;
    if (real > 2) getter(NAV, "hardwareConcurrency", STRICT ? 2 : 2 + Math.floor(stream(SEED ^ 0x27d4eb2d)() * (real - 1)));
  } catch (e) { }
})();
