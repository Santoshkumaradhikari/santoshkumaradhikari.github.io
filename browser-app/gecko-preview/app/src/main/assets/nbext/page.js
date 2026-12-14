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
