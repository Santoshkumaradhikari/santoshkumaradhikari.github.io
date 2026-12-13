/* Helper for pages shown inside the Nepal Radio & Patro Android app (/app/).
   - hides "download the app" boxes inside the app
   - Radio and Patro links switch the app's tabs instead of leaving the page, so the radio keeps playing
   - links to other websites open in the phone's browser */
(function () {
  var inApp = /[?&]source=app/.test(location.search) || (window.matchMedia && matchMedia("(display-mode: standalone)").matches);
  if (!inApp) return;
  var root = document.documentElement;
  root.classList.add("in-app");
  var inFrame = window.parent !== window;
  function post(msg) { try { parent.postMessage(msg, location.origin); } catch (e) {} }
  document.addEventListener("click", function (e) {
    var a = e.target.closest && e.target.closest("a[href]");
    if (!a || a.hasAttribute("download")) return;
    var u; try { u = new URL(a.getAttribute("href"), location.href); } catch (err) { return; }
    if (u.origin !== location.origin) { a.target = "_top"; return; }
    if (!inFrame || u.hash && u.pathname === location.pathname) return;
    var here = location.pathname.indexOf("/radio") === 0 ? "radio" : location.pathname.indexOf("/patro") === 0 ? "patro" : "";
    if (u.pathname.indexOf("/patro") === 0 && here !== "patro") { e.preventDefault(); post({tab: "patro"}); return; }
    if (u.pathname.indexOf("/radio") === 0 && here !== "radio") { e.preventDefault(); post({tab: "radio"}); return; }
    if (here === "radio") { e.preventDefault(); post({open: u.pathname + u.search + u.hash}); }   // keep the radio page (and its sound) alive
  }, true);
  if (inFrame) {
    var au = document.getElementById("audio");
    if (au) {
      ["playing", "pause", "emptied", "ended", "error"].forEach(function (ev) {
        au.addEventListener(ev, function () { post({playing: !au.paused && au.readyState > 2}); });
      });
    }
  }
})();
