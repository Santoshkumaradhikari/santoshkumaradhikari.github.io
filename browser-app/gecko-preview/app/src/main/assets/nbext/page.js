// Nepal Browser GeckoView preview: page-world bridge. Runs just before the release's media.js and gives it the same
// window.NBMedia.state(...) the WebView edition gives it, then carries the app's calls to window.__nbMedia.
(function () {
  if (window.NBMedia) return;
  var up = function (type, data) {
    try { window.dispatchEvent(new CustomEvent("nb-up", { detail: JSON.stringify({ type: type, data: data }) })); } catch (e) { }
  };
  var bridge = { state: function (s, title) { up("media", [String(s), String(title || "")]); } };
  try { Object.defineProperty(window, "NBMedia", { value: bridge, configurable: false, writable: false, enumerable: false }); }
  catch (e) { window.NBMedia = bridge; }

  // Floating window: sites such as YouTube compare outerWidth x outerHeight with the largest size they have seen and
  // pause on every progress tick once the window is "too small" (they treat it as picture-in-picture). WebView keeps
  // reporting the full size there; Gecko reports the real 229x129 window. While the window is under half of its
  // normal area, the page keeps seeing the last normal size. Inner sizes stay real, so the layout still fits.
  (function () {
    var desc = function (name) {
      return Object.getOwnPropertyDescriptor(window, name) || Object.getOwnPropertyDescriptor(Window.prototype, name);
    };
    var dw = desc("outerWidth"), dh = desc("outerHeight");
    if (!dw || !dh || !dw.get || !dh.get) return;
    var realW = function () { return dw.get.call(window); }, realH = function () { return dh.get.call(window); };
    var full = { w: realW(), h: realH() }, most = full.w * full.h;
    var small = function () {
      var w = realW(), h = realH(), a = w * h;
      if (a > most) most = a;
      if (a >= most * 0.5) { full = { w: w, h: h }; return false; }
      return true;
    };
    try {
      Object.defineProperty(window, "outerWidth", { configurable: true, enumerable: true,
        get: function () { return small() ? full.w : realW(); }, set: function () { } });
      Object.defineProperty(window, "outerHeight", { configurable: true, enumerable: true,
        get: function () { return small() ? full.h : realH(); }, set: function () { } });
    } catch (e) { }
  })();

  // Calls with more than one step (WebView ran them as one script).
  var steps = {
    directAt: function (x, url) { var m = x.best(); return m && x.direct() === url ? Math.floor(m.currentTime * 1000) : -1; },
    handoff: function (x) {
      var m = x.best();
      if (!m || m.ended || m.error || m.closest(".ad-showing,.ad-interrupting")) return "";
      return JSON.stringify([x.direct(), Math.floor(m.currentTime * 1000)]);
    },
    fitNow: function (x, mode, factor, full) {
      x.fit(mode, factor, full);
      var v = x.best();
      return !!(v && v.videoWidth && (factor === 1 || (window.CSS && CSS.supports("scale", "1"))));
    },
    has: function (x, name) { return !!(x[name] && x[name]()); }
  };

  window.addEventListener("nb-down", function (e) {
    if (typeof e.detail !== "string") return;
    var m;
    try { m = JSON.parse(e.detail); } catch (x) { return; }
    var r = null, x = window.__nbMedia;
    try {
      if (x && steps.hasOwnProperty(m.method)) r = steps[m.method].apply(null, [x].concat(m.args || []));
      else if (x && typeof x[m.method] === "function") r = x[m.method].apply(x, m.args || []);
    } catch (err) { r = null; }
    if (r === undefined) r = null;
    up("reply", [m.id, r]);
  }, true);

  var ready = function () { up("ready", []); };
  if (window.__nbMedia) ready(); else setTimeout(ready, 0);
})();
