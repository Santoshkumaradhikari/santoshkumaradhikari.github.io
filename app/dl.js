/* App downloads (APK files) inside the Nepal Radio & Patro app.
   The app's built-in web view (versions 1.3.0 and older) cannot download files, so a tap on an
   APK link did nothing. Inside an app, this sends APK links to the phone's own browser
   (Chrome or similar), which downloads them normally: the app opens links to other websites in
   the phone's browser, and the santoshkumaradhikari.github.io address forwards back to this site.
   App 1.3.1 and newer hand downloads to the phone's browser by themselves, so nothing changes there. */
(function () {
  var ua = navigator.userAgent;
  if (!/NepalRadioPatro\/|; wv\)/.test(ua)) return;               // only inside apps (Android web views)
  var m = ua.match(/NepalRadioPatro\/(\d+)\.(\d+)\.(\d+)/);
  if (m && (m[1] * 10000 + m[2] * 100 + +m[3]) >= 10301) return;   // app 1.3.1+ downloads by itself
  document.addEventListener("click", function (e) {
    var a = e.target.closest && e.target.closest("a[href]");
    if (!a) return;
    var u; try { u = new URL(a.getAttribute("href"), location.href); } catch (err) { return; }
    if (u.origin !== location.origin || !/\.apk$/i.test(u.pathname)) return;
    a.href = "https://santoshkumaradhikari.github.io" + u.pathname;
    a.target = "_top";
    a.removeAttribute("download");
  }, true);
})();
