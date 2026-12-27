/* The Investor's Canon app. No libraries. The book itself stays in ../chapters/ and the other book pages;
   this file finds, shows, saves and remembers them. Everything the reader does is kept on their own device. */
(function () {
  "use strict";
  var BASE = "/investors-canon/", STORE = "canon-app", BOOK = "canon-book-verified-v2";
  var $ = function (id) { return document.getElementById(id); };
  var view = $("view"), bar = $("bar"), sheet = $("sheet"), toastBox = $("toast"), root = document.documentElement;
  var book, bySlug = {}, hash = {}, find, S;
  var N = window.CanonApp || null;   /* the Android app (canon-android/): it carries the book and answers page requests itself */
  var standalone = !!N || matchMedia("(display-mode: standalone)").matches || navigator.standalone === true;
  var installEvent = null, frameDoc = null, leave = null;

  /* ---------- what is remembered ---------- */
  function load() {
    var s = null;
    try { s = JSON.parse(localStorage.getItem(STORE)); } catch (e) {}
    S = Object.assign({ theme: "auto", size: 18, last: "", read: {}, pos: {}, marks: [], keep: false }, s || {});
  }
  function store() { try { localStorage.setItem(STORE, JSON.stringify(S)); } catch (e) {} }

  /* ---------- small helpers ---------- */
  function esc(s) { return String(s).replace(/[&<>"]/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]; }); }
  function plural(n, one, many) { return n + " " + (n === 1 ? one : many || one + "s"); }
  function mb(n) { return (n / 1e6).toFixed(n < 1e7 ? 1 : 0) + " MB"; }
  function name(c) { return "Chapter " + c.n; }
  function lessonName(t) { return t.replace(/^(?:Lesson\s+)?[\d.]+[A-Z]?(?:\.\d+)*\s*[—:-]\s*/, ""); }
  function toast(text, label, act) {
    toastBox.innerHTML = "<span></span>" + (label ? "<button type=button></button>" : "");
    toastBox.firstChild.textContent = text;
    if (label) { toastBox.lastChild.textContent = label; toastBox.lastChild.onclick = function () { toastBox.hidden = true; act(); }; }
    toastBox.hidden = false;
    clearTimeout(toast.t);
    if (!label || act.fades) toast.t = setTimeout(function () { toastBox.hidden = true; }, 6000);
  }
  function openSheet(html) {
    sheet.innerHTML = '<div class="sheet-in">' + html + "</div>";
    if (!sheet.open) sheet.showModal();
  }
  var CLOSE = '<button class="ib" type="button" data-act="close" aria-label="Close"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg></button>';
  sheet.addEventListener("click", function (e) { if (e.target === sheet) sheet.close(); });

  /* ---------- colours and text size ---------- */
  function look() {
    var dark = S.theme === "dark" || (S.theme === "auto" && matchMedia("(prefers-color-scheme: dark)").matches);
    var t = dark ? "dark" : S.theme === "paper" ? "paper" : "light";
    [root, frameDoc && frameDoc.documentElement].forEach(function (h) {
      if (!h) return;
      h.setAttribute("data-theme", t);
      h.toggleAttribute("data-dark", dark);
    });
    root.style.setProperty("--fs", S.size + "px");
    document.querySelector('meta[name="theme-color"]').content = dark ? "#18203a" : t === "paper" ? "#fbf4e4" : "#ffffff";
    if (frameDoc) frameColours(frameDoc, dark);
    edges();
  }
  /* Android only: match the strips behind the clock and the navigation keys */
  function edges() {
    if (!N) return;
    var c = getComputedStyle(root), card = c.getPropertyValue("--bg-card").trim();
    N.look(bar.hidden ? c.getPropertyValue("--bg").trim() : card, card, root.hasAttribute("data-dark"));
  }
  function outside(url) { if (N) N.open(url); else window.open(url, "_blank", "noopener"); }
  /* book pages choose dark colours from the device; inside the app they follow the app */
  function frameColours(doc, dark) {
    Array.prototype.forEach.call(doc.styleSheets, function (sh) {
      var rules; try { rules = sh.cssRules; } catch (e) { return; }
      Array.prototype.forEach.call(rules || [], function (r) {
        if (r.media && (r.canonDark || /prefers-color-scheme:\s*dark/.test(r.media.mediaText))) {
          r.canonDark = true; r.media.mediaText = dark ? "all" : "not all";
        }
      });
    });
  }
  matchMedia("(prefers-color-scheme: dark)").addEventListener("change", look);

  /* ---------- book files, from the device first ---------- */
  function cache() { return window.caches ? caches.open(BOOK) : Promise.resolve(null); }
  function key(path) { return path + "?h=" + hash[path]; }
  async function verified(r, mark) {
    if (!r || !r.ok || !/^[0-9a-f]{10}$/.test(mark || "") || !window.crypto || !crypto.subtle) return false;
    var bytes = await r.clone().arrayBuffer();
    var a = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
    var h = Array.from(a, function(x) { return ("0" + x.toString(16)).slice(-2); }).join("");
    return h.slice(0,10) === mark;
  }
  async function keep(c, path, res) {
    if (!await verified(res, hash[path])) throw new Error("Book fingerprint mismatch");
    await c.put(key(path), res);
    var old = await c.keys(path, { ignoreSearch: true });
    for (var i = 0; i < old.length; i++) if (old[i].url !== new URL(key(path), location.href).href) await c.delete(old[i]);
  }
  async function pageText(path) {
    if (N) { var n = await fetch(key(path)); if (!n.ok) throw new Error(n.status); return n.text(); }
    var c = await cache().catch(function () { return null; }), r = c && await c.match(key(path));
    if (r && await verified(r, hash[path])) return r.text();
    if (r && c) await c.delete(key(path));
    try {
      r = await fetch(key(path));
      if (!await verified(r, hash[path])) throw new Error("Book fingerprint mismatch");
      if (c) await keep(c, path, r.clone());
      return r.text();
    } catch (e) {
      // Never substitute an earlier hash for the exact version requested.
      throw e;
    }
  }

  /* ---------- saving the whole book ---------- */
  var save = { on: false, have: 0, need: 1, bytes: 0, error: "" };
  async function count() {
    save.have = 0; save.bytes = 0; save.need = book.files.length; save.missing = [];
    if (N) {
      var gone = {};
      N.missing(book.files.map(function (f) { return f[1] + " " + f[0]; }).join("\n")).split("\n").forEach(function (p) { gone[p] = 1; });
      book.files.forEach(function (f) { if (gone[f[0]]) save.missing.push(f); else { save.have++; save.bytes += f[2]; } });
      return;
    }
    var c = await cache().catch(function () { return null; });
    if (!c) { save.none = true; save.missing = book.files.slice(); return; }
    var got = {};
    (await c.keys()).forEach(function (r) { var u = new URL(r.url); got[u.pathname + u.search] = 1; });
    book.files.forEach(function (f) { if (got[key(f[0])]) { save.have++; save.bytes += f[2]; } else save.missing.push(f); });
  }
  function saved() { return save.have === save.need; }
  async function saveBook(quiet) {
    if (save.on) return;
    save.on = true; save.error = ""; paintSave();
    try {
      var c = N ? null : await cache(); await count();
      var queue = save.missing.slice(), changed = queue.length;
      if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(function () {});
      var one = async function () {
        while (queue.length && save.on) {
          var f = queue.shift(), r = await fetch(key(f[0]));
          if (!r.ok) throw new Error("http");
          if (N) await r.arrayBuffer(); else await keep(c, f[0], r);
          save.have++; save.bytes += f[2]; paintSave();
        }
      };
      await Promise.all([1, 2, 3, 4, 5, 6].map(one));
      if (save.on) {
        var want = {}; book.files.forEach(function (f) { want[f[0]] = 1; });
        if (c) (await c.keys()).forEach(function (r) { if (!want[new URL(r.url).pathname]) c.delete(r); });
        S.keep = true; store();
        if (changed) toast(quiet === "update" ? "Your saved book is up to date. " + plural(changed, "page") + " changed." : "The whole book is saved. You can read it without internet.");
      }
    } catch (e) {
      save.error = e && e.name === "QuotaExceededError"
        ? "This device has no space left for the book. Free about 15 MB, then save again."
        : "The download stopped because the internet connection failed. Save again to continue from where it stopped.";
    }
    save.on = false; await count(); paintSave();
  }
  async function dropBook() {
    S.keep = false; S.noauto = true; store();
    if (window.caches) await caches.delete(BOOK);
    await count(); paintSave(); toast("The saved book is removed from this device.");
  }
  function saveHtml(small) {
    if (save.none) return "<b>Saving is not available here</b><p>This browser blocks saved pages, often because it is a private window. Open the app in a normal window.</p>";
    if (N && !save.on) {
      if (N.version() >= 2) return small ? "" : '<b>Verified offline edition</b><p>The signed app contains this book snapshot (updated ' + esc(book.updated) + '). To receive corrections, open the official website and install a verified newer APK. It never executes downloaded book pages in the Android reader.</p><div class="btn-row"><a class="btn" href="' + BASE + 'android.html">Check official download</a></div>';
      if (saved()) return small ? "" : "<b>The whole book is inside this app</b><p>All chapters, the calculator, the checklist and the glossary open without internet. When the author changes a page, the new version downloads by itself the next time you are online.</p>";
      return "<b>" + plural(save.missing.length, "changed page") + " to download</b><p>" + (save.error ? "The download stopped because the internet connection failed. " : "") +
        'The earlier version still opens without internet.</p><div class="btn-row"><button class="btn" type="button" data-act="save">Download changes</button></div>';
    }
    var total = book.files.reduce(function (a, f) { return a + f[2]; }, 0);
    var meter = '<div class="meter" role="progressbar" aria-label="Book saved" aria-valuemin="0" aria-valuemax="100" aria-valuenow="' + Math.round(100 * save.bytes / total) + '"><i style="width:' + (100 * save.bytes / total) + '%"></i></div>';
    if (save.on) return "<b>Saving the book</b>" + meter + "<p>" + mb(save.bytes) + " of " + mb(total) + '. Keep the app open.</p><div class="btn-row"><button class="btn" type="button" data-act="stop">Stop</button></div>';
    if (saved()) return small ? "" : "<b>The whole book is saved on this device</b><p>" + mb(total) + ". All chapters, the calculator, the checklist and the glossary open without internet. Changed pages download by themselves when you are online.</p>" +
      '<div class="btn-row"><button class="btn" type="button" data-act="drop">Remove saved book</button></div>';
    return "<b>Read without internet</b><p>" + (save.have ? "Part of the book is saved. " : "") + "Save all 123 chapters and the tools on this device. The download is about 3 MB and takes " + mb(total) + " of space.</p>" +
      (save.error ? '<p role="alert"><strong>' + save.error + "</strong></p>" : "") +
      '<div class="btn-row"><button class="btn btn-main" type="button" data-act="save">' + (save.have > 20 ? "Finish saving the book" : "Save whole book") + "</button></div>";
  }
  function paintSave() {
    document.querySelectorAll("[data-save]").forEach(function (el) {
      var h = saveHtml(el.dataset.save === "small"); el.innerHTML = h; el.hidden = !h;
    });
  }

  /* ---------- installing ---------- */
  function installHtml(small) {
    if (standalone) return "";
    if (/Android/.test(navigator.userAgent)) return "<b>Get the Android app</b><p>It has the whole book inside, so it works without internet from the first time you open it.</p>" +
      '<div class="btn-row"><a class="btn btn-main" href="' + BASE + 'android.html">See the Android app</a>' + (installEvent ? '<button class="btn" type="button" data-act="install">Install from the browser instead</button>' : "") + "</div>";
    var ios = /iPhone|iPad|iPod/.test(navigator.userAgent) || (/Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1);
    var h = "<b>Put the app on your " + (ios || /Android/.test(navigator.userAgent) ? "home screen" : "computer or phone") + "</b>";
    if (installEvent) return h + '<p>It opens in its own window and works offline.</p><div class="btn-row"><button class="btn" type="button" data-act="install">Install app</button></div>';
    if (small && !ios) return "";
    if (ios) return h + '<ol class="steps"><li>Open this page in Safari.</li><li>Tap the Share button, then “Add to Home Screen”.</li><li>Tap “Add”.</li></ol><p>Then open the app from the new icon and save the book there: the icon keeps its own copy.</p>';
    return h + '<ol class="steps"><li>Android: open this page in Chrome, tap the menu (three dots), then “Install app” or “Add to Home screen”.</li>' +
      "<li>iPhone or iPad: open it in Safari, tap Share, then “Add to Home Screen”.</li><li>Computer: in Chrome or Edge, click the install icon at the right end of the address bar. In Safari on a Mac, choose File, then “Add to Dock”.</li></ol>";
  }
  function paintInstall() {
    document.querySelectorAll("[data-install]").forEach(function (el) {
      var h = installHtml(el.dataset.install === "small"); el.innerHTML = h; el.hidden = !h;
    });
  }
  window.addEventListener("beforeinstallprompt", function (e) { e.preventDefault(); installEvent = e; paintInstall(); });
  window.addEventListener("appinstalled", function () { installEvent = null; paintInstall(); toast("Installed. Open it from your home screen or app list."); if (!saved()) saveBook(); });

  /* ---------- shared pieces ---------- */
  function volOf(i) { for (var v = 0; v < 4; v++) { var p = book.volumes[v].p; if (i < p[p.length - 1].c[1]) return v + 1; } return 4; }
  function frac(c) { return S.read[c.s] ? 1 : (S.pos[c.s] || {}).f || 0; }
  function state(c) {
    var f = frac(c);
    if (S.read[c.s]) return '<svg class="state" viewBox="0 0 24 24" role="img" aria-label="Read"><circle class="done" cx="12" cy="12" r="9"/><path d="m8 12.3 2.8 2.7L16 9.5"/></svg>';
    return '<svg class="state" viewBox="0 0 24 24" role="img" aria-label="' + (f > 0.02 ? Math.round(f * 100) + "% read" : "Not started") + '"><circle cx="12" cy="12" r="9"/>' +
      (f > 0.02 ? '<circle class="arc" cx="12" cy="12" r="9" stroke-dasharray="' + (56.5 * f).toFixed(1) + ' 57" transform="rotate(-90 12 12)"/>' : "") + "</svg>";
  }
  function setBar(title, back, extra) {
    if (!title) { bar.hidden = true; bar.innerHTML = ""; return; }
    bar.innerHTML = '<a class="ib" href="' + back[0] + '" aria-label="Back to ' + back[1] + '"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M15 5l-7 7 7 7"/></svg></a><p class="bar-title">' + esc(title) + "</p>" + (extra || "");
    bar.hidden = false;
  }
  function toolRows(list) {
    return '<ul class="rows">' + list.map(function (t) { return '<li><a class="row" href="#/tool/' + t.id + '"><span><b>' + esc(t.t) + "</b><small>" + esc(t.d) + "</small></span></a></li>"; }).join("") + "</ul>";
  }

  /* ---------- home ---------- */
  function home() {
    setBar();
    var c = bySlug[S.last], done = Object.keys(S.read).filter(function (s) { return bySlug[s]; }).length, h;
    if (c && S.read[c.s] && book.chapters[c.i + 1]) c = book.chapters[c.i + 1];
    if (c) {
      var p = S.pos[c.s] || {}, f = frac(c), left = Math.max(1, Math.round(c.m * (1 - f))), le = c.l[p.l];
      h = '<section class="now"><p class="now-where">' + name(c) + ", " + (f > 0.02 && f < 1 ? left + " min left" : c.m + " min") + "</p><h1>" + esc(c.t) + "</h1>" +
        (le && f > 0.02 ? '<p class="now-lesson">You stopped at “' + esc(lessonName(le[1])) + "”.</p>" : "") +
        '<div class="btn-row"><a class="btn btn-main" href="#/c/' + c.s + '">' + (f > 0.02 ? "Continue reading" : "Read this chapter") + "</a></div></section>";
    } else {
      c = book.chapters[0];
      h = '<section class="now"><p class="now-where">Nepal Edition, by Santosh Kumar Adhikari</p><h1>The Investor’s Canon</h1><p class="now-lesson">How to invest in NEPSE shares over ten years, from Nepal Rastra Bank’s credit cycle to a single trade.</p>' +
        '<div class="btn-row"><a class="btn btn-main" href="#/c/' + c.s + '">Start with Chapter ' + c.n + '</a><a class="btn" href="#/tool/framework">See the framework</a></div></section>';
    }
    h += '<section class="map" aria-label="Map of the book"><div class="map-read" id="map-read"></div>' + bars() + '<p class="quiet map-note">' +
      (done ? plural(done, "chapter") + " of 123 read. " : "") + "Each bar is a chapter. Taller bars take longer to read, and a bar fills as you read it.</p></section>";
    h += '<div class="strip" data-save="small" hidden></div><div class="strip" data-install="small" hidden></div>';
    h += '<div class="two"><section><h2>Before you buy a share</h2>' + toolRows(book.tools.filter(function (t) { return /^(first-purchase|checklist|score)$/.test(t.id); })) + "</section>";
    h += '<section><h2>Get your bearings</h2>' + toolRows(book.tools.filter(function (t) { return /^(study-guide|glossary|proven)$/.test(t.id); })) + "</section></div>";
    view.innerHTML = '<div class="page">' + h + "</div>";
    mapReady(c.i); paintSave(); paintInstall();
  }
  var BW = 7, GAP = 2, VG = 12, H = 200;
  function barX(i) { return i * (BW + GAP) + (volOf(i) - 1) * VG; }
  function bars() {
    var n = book.chapters.length, W = barX(n - 1) + BW, max = Math.max.apply(null, book.chapters.map(function (c) { return c.m; }));
    var s = '<svg class="map-bars" id="map" viewBox="0 0 ' + W + " " + H + '" preserveAspectRatio="none" tabindex="0" role="slider" aria-label="Choose a chapter" aria-valuemin="1" aria-valuemax="' + n + '">', vols = "", start = 0;
    book.volumes.forEach(function (v, k) {
      var end = v.p[v.p.length - 1].c[1];
      s += '<g class="v' + (k + 1) + '">';
      for (var i = start; i < end; i++) {
        var c = book.chapters[i], hh = 14 + (H - 14) * c.m / max, f = frac(c), x = barX(i);
        s += '<rect class="b0" id="b' + i + '" x="' + x + '" y="' + (H - hh).toFixed(1) + '" width="' + BW + '" height="' + hh.toFixed(1) + '"/>';
        if (f > 0.02) s += '<rect x="' + x + '" y="' + (H - hh * f).toFixed(1) + '" width="' + BW + '" height="' + (hh * f).toFixed(1) + '"/>';
      }
      s += "</g>";
      var from = barX(start), to = end < n ? barX(end) : W;
      vols += '<a class="v' + (k + 1) + '" href="#/contents/' + (k + 1) + '" style="width:' + (100 * (to - from) / W).toFixed(2) + '%">' + esc(v.t) + "</a>";
      start = end;
    });
    return s + '</svg><div class="map-vols">' + vols + "</div>";
  }
  function mapReady(i) {
    var svg = $("map"), out = $("map-read"), at = -1;
    function pick(n) {
      n = Math.max(0, Math.min(book.chapters.length - 1, n));
      if (n === at) return;
      var old = $("b" + at); if (old) old.classList.remove("sel");
      at = n; $("b" + n).classList.add("sel");
      var c = book.chapters[n], f = frac(c), st = S.read[c.s] ? "read" : f > 0.02 ? Math.round(f * 100) + "% read" : "not started";
      out.innerHTML = "<div><small>" + name(c) + ", " + c.m + " min, " + st + "</small><b>" + esc(c.t) + '</b></div><a class="btn" href="#/c/' + c.s + '" aria-label="Open ' + name(c) + '">Open</a>';
      svg.setAttribute("aria-valuenow", n + 1); svg.setAttribute("aria-valuetext", name(c) + ", " + c.t);
    }
    function near(e) {
      var r = svg.getBoundingClientRect(), W = barX(book.chapters.length - 1) + BW, x = (e.clientX - r.left) / r.width * W, best = 0, d = 1e9;
      book.chapters.forEach(function (c, k) { var q = Math.abs(barX(k) + BW / 2 - x); if (q < d) { d = q; best = k; } });
      pick(best);
    }
    svg.addEventListener("pointerdown", function (e) { near(e); try { svg.setPointerCapture(e.pointerId); } catch (x) {} });
    svg.addEventListener("pointermove", function (e) { if (e.pointerType === "mouse" || e.buttons) near(e); });
    svg.addEventListener("dblclick", function () { location.hash = "#/c/" + book.chapters[at].s; });
    svg.addEventListener("keydown", function (e) {
      var d = { ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1, PageUp: 10, PageDown: -10 }[e.key];
      if (d) { e.preventDefault(); pick(at + d); }
      else if (e.key === "Home") { e.preventDefault(); pick(0); } else if (e.key === "End") { e.preventDefault(); pick(1e4); }
      else if (e.key === "Enter") location.hash = "#/c/" + book.chapters[at].s;
    });
    pick(i);
  }

  /* ---------- contents ---------- */
  function contents(vol) {
    setBar();
    var h = '<div class="page"><h1>Contents</h1><nav class="vols" aria-label="Volumes">' + book.volumes.map(function (v, k) {
      return '<a class="v' + (k + 1) + '" href="#/contents/' + (k + 1) + '">' + esc(v.t) + "</a>"; }).join("") + "</nav>";
    book.volumes.forEach(function (v, k) {
      h += '<section class="vol v' + (k + 1) + '" id="vol' + (k + 1) + '"><h2>' + esc(v.t) + "</h2>";
      v.p.forEach(function (p) {
        h += "<h3><span>" + esc(p.r) + "</span>" + esc(p.t) + '</h3><ul class="rows">';
        for (var i = p.c[0]; i < p.c[1]; i++) {
          var c = book.chapters[i];
          h += '<li><a class="row ch" href="#/c/' + c.s + '"><i class="no" style="font-style:normal">' + esc(c.n) + "</i><span><b>" + esc(c.t) + "</b><small>" + c.m + " min</small></span>" + state(c) + "</a></li>";
        }
        h += "</ul>";
      });
      h += "</section>";
    });
    view.innerHTML = h + "</div>";
    var links = view.querySelectorAll(".vols a"), secs = view.querySelectorAll(".vol");
    function mark() {
      var on = 0; secs.forEach(function (s, i) { if (s.getBoundingClientRect().top < 160) on = i; });
      links.forEach(function (a, i) { if (i === on) a.setAttribute("aria-current", "true"); else a.removeAttribute("aria-current"); });
    }
    addEventListener("scroll", mark, { passive: true }); leave = function () { removeEventListener("scroll", mark); };
    if (vol && $("vol" + vol)) { $("vol" + vol).scrollIntoView(); mark(); return true; }
    mark();
  }

  /* ---------- search ---------- */
  function getFind() {
    if (!getFind.p) getFind.p = fetch("find.json").then(function (r) { if (!r.ok) throw 0; return r.json(); }).then(async function (f) {
      if (N && f.version !== book.version) f = await fetch("find.json?fresh=1").then(function (r) { return r.json(); }).catch(function () { return f; });
      f.list = Object.keys(f.words); find = f; return f;
    }).catch(function (e) { getFind.p = null; throw e; });
    return getFind.p;
  }
  var STOP = /^(a|an|and|are|as|at|be|by|can|do|does|for|from|how|i|in|is|it|my|of|on|or|should|the|to|what|when|which|who|why|will|with|you|your)$/;
  function terms(q) {
    var w = q.toLowerCase().replace(/[’']/g, "").match(/[a-z]+|\d+(?:\.\d+)?|[\u0900-\u097f]+/g) || [];
    var t = w.filter(function (x) { return !STOP.test(x); });
    return (t.length ? t : w).map(function (x) { return /^[a-z]{4,}s$/.test(x) && !/ss$/.test(x) ? x.replace(/(?:ies|s)$/, function (m) { return m === "ies" ? "i" : ""; }) : x; });
  }
  function lookup(q) {
    var ts = terms(q), total = null;
    ts.forEach(function (t) {
      var got = new Map(), exact = /^\d/.test(t) || t.length < 2;
      find.list.forEach(function (w) {
        if (exact ? w !== t : w.indexOf(t) !== 0) return;
        var n = 0, near = w.length - t.length <= 2 ? 1 : 0.5;
        find.words[w].split(" ").forEach(function (x) {
          var v = parseInt(x, 36), lv = v & 7; n += v >> 3;
          var s = ((lv & 3) + 1 + (lv & 4 ? 7 : 0)) * near;
          if (s > (got.get(n) || 0)) got.set(n, s);
        });
      });
      if (!total) total = got;
      else { var both = new Map(); got.forEach(function (s, n) { if (total.has(n)) both.set(n, total.get(n) + s); }); total = both; }
    });
    return { terms: ts, hits: Array.from(total || []).sort(function (a, b) { return b[1] - a[1] || a[0] - b[0]; }) };
  }
  function marked(s, ts) {
    var re = new RegExp("(^|[^a-z\\u0900-\\u097f])(" + ts.map(function (t) { return t.replace(/\./g, "\\."); }).join("|") + ")([a-z\\u0900-\\u097f]*)", "gi"), out = "", i = 0, m;
    while ((m = re.exec(s))) { out += esc(s.slice(i, m.index) + m[1]) + "<mark>" + esc(m[2] + m[3]) + "</mark>"; i = re.lastIndex; }
    return out + esc(s.slice(i));
  }
  var plain = {};
  async function lessonText(c, i) {
    if (!plain[c.s]) {
      var art = new DOMParser().parseFromString(await pageText(BASE + "chapters/" + c.s + ".html"), "text/html").querySelector("article.chapter"), cur = "-1", o = { "-1": "" }, k = -1;
      Array.prototype.forEach.call(art.children, function (el) {
        if (el.tagName === "H2" && el.id) { cur = String(++k); o[cur] = ""; }
        else if (el.tagName !== "NAV" && el.tagName !== "H1") { el.querySelectorAll("script,style").forEach(function (x) { x.remove(); }); o[cur] += " " + el.textContent; }
      });
      plain[c.s] = o;
    }
    return (plain[c.s][i] || "").replace(/\s+/g, " ");
  }
  function snippet(t, ts) {
    var re = new RegExp("(^|[^a-z\\u0900-\\u097f])(" + ts.join("|").replace(/\./g, "\\.") + ")", "i"), at = t.search(re);
    if (at < 0) return t.slice(0, 150);
    var a = Math.max(0, t.lastIndexOf(" ", Math.max(0, at - 60))), b = t.indexOf(" ", at + 110);
    return (a ? "… " : "") + t.slice(a, b < 0 ? t.length : b).trim() + (b < 0 ? "" : " …");
  }
  function search(q) {
    setBar();
    view.innerHTML = '<div class="page"><h1>Search</h1><div class="find"><input id="q" type="search" enterkeyhint="search" autocomplete="off" autocapitalize="off" spellcheck="false" aria-label="Search the book" placeholder="Try right shares, NPL or लाभांश"></div><div id="hits" aria-live="polite"></div></div>';
    var input = $("q"), box = $("hits"), run = 0, limit = 20;
    input.value = q || "";
    async function go(more) {
      var me = ++run, text = input.value.trim();
      if (!more) limit = 20;
      history.replaceState(null, "", "#/search" + (text ? "/" + encodeURIComponent(text) : ""));
      if (!text) {
        box.innerHTML = '<p class="quiet">Searches every lesson and glossary term, in English or Nepali words. It works offline.</p><div class="chips">' +
          ["Dividend tax", "Hydropower", "Right shares", "Bad loans", "IPO", "Circuit breaker", "Margin of safety", "Position size"].map(function (t) { return '<button type="button" data-q="' + t + '">' + t + "</button>"; }).join("") + "</div>";
        return;
      }
      try { await getFind(); } catch (e) { box.innerHTML = '<p role="alert">The search list has not been downloaded yet. Connect to the internet and search again.</p>'; return; }
      if (me !== run) return;
      var r = lookup(text), gl = [], le = [];
      r.hits.forEach(function (h) { var d = find.docs[h[0]]; (d[0] < 0 ? gl : le).push(d); });
      if (!gl.length && !le.length) { box.innerHTML = "<p>Nothing in the book matches “" + esc(text) + "”. Try one word, a shorter word or the abbreviation.</p>"; return; }
      var h = "";
      if (gl.length) h += '<h2>Glossary</h2><ul class="rows">' + gl.slice(0, 3).map(function (d) {
        var g = find.gloss[d[1]]; return '<li><a class="row hit" href="#/tool/glossary/' + g[0] + '"><span><b>' + marked(g[1], r.terms) + (g[2] ? ' <span lang="ne" class="quiet">' + marked(g[2], r.terms) + "</span>" : "") + "</b><small>" + esc(g[3]) + "</small></span></a></li>";
      }).join("") + "</ul>";
      if (le.length) h += "<h2>" + plural(le.length, "lesson") + '</h2><ul class="rows">' + le.slice(0, limit).map(function (d, i) {
        var c = book.chapters[d[0]], l = c.l[d[1]];
        return '<li><a class="row hit" href="#/c/' + c.s + (l ? "/" + l[0] : "/top") + '"><span><small>' + name(c) + ", " + esc(c.t) + "</small><b>" + marked(l ? lessonName(l[1]) : "How the chapter opens", r.terms) + '</b><span class="snip" data-i="' + i + '"></span></span></a></li>';
      }).join("") + "</ul>" + (le.length > limit ? '<div class="btn-row"><button class="btn" type="button" data-more>Show more lessons</button></div>' : "");
      box.innerHTML = h;
      var m = box.querySelector("[data-more]"); if (m) m.onclick = function () { limit += 30; go(true); };
      if (!saved() && !navigator.onLine) return;
      for (var i = 0; i < Math.min(limit, le.length); i++) {
        var t = ""; try { t = await lessonText(book.chapters[le[i][0]], le[i][1]); } catch (e) {}
        if (me !== run) return;
        var el = box.querySelector('[data-i="' + i + '"]'); if (el && t) el.innerHTML = marked(snippet(t, r.terms), r.terms);
      }
    }
    var wait; input.addEventListener("input", function () { clearTimeout(wait); wait = setTimeout(go, 160); });
    box.addEventListener("click", function (e) { var b = e.target.closest("[data-q]"); if (b) { input.value = b.dataset.q; go(); } });
    leave = function () { run++; clearTimeout(wait); };
    getFind().catch(function () {});
    if (!q && matchMedia("(hover: hover)").matches) input.focus();
    return go();
  }

  /* ---------- tools ---------- */
  function tools() {
    setBar();
    var groups = []; book.tools.forEach(function (t) { if (groups.indexOf(t.g) < 0) groups.push(t.g); });
    view.innerHTML = '<div class="page"><h1>Tools</h1><div class="two">' + groups.map(function (g) {
      return '<section><h2 style="margin-top:10px">' + g + "</h2>" + toolRows(book.tools.filter(function (t) { return t.g === g; })) + "</section>"; }).join("") +
      '</div><p class="quiet" style="margin-top:28px">Educational material only. A score or a finished checklist is not advice to buy or sell.</p></div>';
  }
  function tool(id, anchor) {
    var t = book.tools.find(function (x) { return x.id === id; });
    if (!t) return tools();
    setBar(t.t, ["#/tools", "Tools"]);
    view.innerHTML = '<iframe class="frame" title="' + esc(t.t) + '"></iframe>';
    var f = view.firstChild, done = false;
    function dress() {
      var d = f.contentDocument;
      if (done || !d || !d.body || d.URL === "about:blank") return;
      done = true; clearInterval(poll); frameDoc = d;
      var l = d.createElement("link"); l.rel = "stylesheet"; l.href = BASE + "app/base.css";
      l.onload = l.onerror = function () {
        look(); f.classList.add("ready");
        var el = anchor && d.getElementById(anchor); if (el) el.style.scrollMarginTop = id === "glossary" ? "250px" : "20px"; if (el) [60, 350, 900].forEach(function (ms) { setTimeout(function () { if (!d.canonMoved) el.scrollIntoView({ behavior: "instant", block: "start" }); }, ms); });
      };
      d.head.appendChild(l); d.documentElement.classList.add("framed");
      d.addEventListener("click", links, true);
      if (N) androidFrame(f.contentWindow);
      ["wheel", "touchstart", "keydown", "pointerdown"].forEach(function (t) { d.addEventListener(t, function () { d.canonMoved = true; }, { passive: true }); });
      if (!d.querySelector("main")) { f.classList.add("ready"); }
    }
    var poll = setInterval(function () { try { if (f.contentDocument.readyState !== "loading") dress(); } catch (e) {} }, 60);
    f.addEventListener("load", dress);
    f.src = "../" + t.u + (anchor ? "#" + anchor : "");
    leave = function () { clearInterval(poll); frameDoc = null; };
  }

  /* an Android web view cannot print or save a file made by a page, so the app does the saving */
  function androidFrame(w) {
    var blobs = {}, make = w.URL.createObjectURL, click = w.HTMLAnchorElement.prototype.click;
    w.URL.createObjectURL = function (b) { var u = make.call(w.URL, b); blobs[u] = b; return u; };
    w.HTMLAnchorElement.prototype.click = function () {
      var b = this.download && blobs[this.href], name = this.download; if (!b) return click.call(this);
      var r = new FileReader(); r.onload = function () { N.save(name, b.type || "", String(r.result).split(",")[1] || ""); }; r.readAsDataURL(b);
    };
    w.print = function () { toast("Printing works from the website.", "Open website", function () { outside(w.location.href.split("?")[0]); }); };
  }

  /* links inside the book open inside the app when the app has the page */
  function links(e) {
    var a = e.target.closest && e.target.closest("a[href]");
    if (!a || e.defaultPrevented || e.ctrlKey || e.metaKey || e.shiftKey) return;
    var raw = a.getAttribute("href"), doc = a.ownerDocument, inFrame = doc !== document;
    if (!inFrame && raw.indexOf("#/") === 0) return;
    if (raw[0] === "#") {
      if (inFrame) return;
      e.preventDefault(); var id = decodeURIComponent(raw.slice(1)), el = id && $(id); if (el) el.scrollIntoView(); return;
    }
    var u = new URL(raw, inFrame ? doc.URL : new URL(BASE + "chapters/x.html", location.href)), to = "", m, h = u.hash.slice(1);
    if (u.origin === location.origin && u.pathname.indexOf(BASE) === 0) {
      var p = u.pathname.slice(BASE.length);
      if ((m = /^chapters\/(.+)\.html$/.exec(p)) && bySlug[m[1]]) to = "#/c/" + m[1] + (h ? "/" + h : "");
      else if (p === "" || p === "index.html") to = "#/contents";
      else { m = book.tools.find(function (t) { return t.u === p; }); if (m) { if (inFrame && u.pathname === doc.location.pathname && h) return; to = "#/tool/" + m.id + (h ? "/" + h : ""); } }
    }
    e.preventDefault();
    if (to) location.hash = to; else outside(u.href);
  }
  view.addEventListener("click", links);

  /* ---------- reader ---------- */
  var I_LIST = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01"/></svg>';
  var I_MARK = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6.5 3.5h11V21L12 16.8 6.5 21z"/></svg>';
  async function chapter(slug, anchor) {
    var c = bySlug[slug]; if (!c) return contents();
    var me = chapter.n = (chapter.n || 0) + 1, v = volOf(c.i);
    setBar(name(c) + ": " + c.t, ["#/contents", "Contents"],
      '<button class="ib ib-lessons" type="button" data-act="lessons" aria-label="Lessons in this chapter">' + I_LIST + '</button><button class="ib ib-aa" type="button" data-act="look" aria-label="Text size and colours">Aa</button>' +
      '<button class="ib" type="button" data-act="mark" aria-pressed="false" aria-label="Bookmark this place">' + I_MARK + '</button><div class="bar-line" id="line"></div>');
    var html;
    try { html = await pageText(BASE + "chapters/" + slug + ".html"); }
    catch (e) {
      if (me !== chapter.n || cur[0] !== "c") return;
      view.innerHTML = '<div class="page"><h1>' + esc(c.t) + "</h1><p>This chapter is not saved on this device, and there is no internet connection. Connect to the internet and open it again. To have every chapter offline, save the whole book in My copy.</p>" +
        '<div class="btn-row"><button class="btn btn-main" type="button" data-act="retry">Open again</button><a class="btn" href="#/contents">Contents</a></div></div>';
      return;
    }
    if (me !== chapter.n) return;
    var art = new DOMParser().parseFromString(html, "text/html").querySelector("article.chapter");
    art.querySelectorAll("script:not([type='application/json'])").forEach(function (x) { x.remove(); });
    root.setAttribute("data-volume", v);
    var prev = book.chapters[c.i - 1], next = book.chapters[c.i + 1];
    view.innerHTML = '<div class="reader"><div class="col"></div><nav class="outline" aria-label="Lessons in this chapter"><h2>Lessons</h2><ol>' +
      c.l.map(function (l) { return '<li><a href="#' + l[0] + '">' + esc(lessonName(l[1])) + "</a></li>"; }).join("") + "</ol></nav></div>";
    var col = view.querySelector(".col");
    col.appendChild(document.importNode(art, true));
    col.insertAdjacentHTML("beforeend", '<div class="after"><button class="btn" type="button" data-act="read"></button><div class="nexts">' +
      (prev ? '<a href="#/c/' + prev.s + '/top"><small>Previous, ' + name(prev) + "</small><b>" + esc(prev.t) + "</b></a>" : "") +
      (next ? '<a href="#/c/' + next.s + '/top"><small>Next, ' + name(next) + "</small><b>" + esc(next.t) + "</b></a>" : "") +
      '</div><p class="quiet">Educational material only. Nothing here is advice to buy or sell a share. <a href="' + BASE + "chapters/" + slug + '.html" data-web>Open this chapter on the website</a></p></div>');
    var web = col.querySelector("[data-web]"); web.addEventListener("click", function (e) { e.preventDefault(); e.stopPropagation(); outside(web.href); });
    /* on a phone the list of connected chapters pushes the text off the first screen; it belongs at the end */
    var near = col.querySelector(".chapter-links"); if (near) col.querySelector(".nexts").after(near);
    dispatchEvent(new Event("resize"));   /* charts.js draws the charts on resize */

    art = col.firstChild;
    var kids = Array.prototype.filter.call(art.children, function (k) { return k.offsetHeight; }), heads = c.l.map(function (l) { return $(l[0]); }), out = view.querySelectorAll(".outline a"), line = $("line"), timer, last = -2;
    S.last = slug; store();
    function top() { return bar.offsetHeight + 16; }
    function where() {
      var l = -1; heads.forEach(function (h, i) { if (h && h.getBoundingClientRect().top < top() + 40) l = i; });
      var r = art.getBoundingClientRect(), f = Math.min(1, Math.max(0, (innerHeight - r.top) / r.height));
      if (r.top > -40) f = Math.min(f, 0.01);
      return { l: l, f: f };
    }
    function paint() {
      var w = where(); line.style.transform = "scaleX(" + w.f + ")";
      if (w.l !== last) {
        last = w.l; out.forEach(function (a, i) { if (i === last) { a.setAttribute("aria-current", "true"); if (a.offsetParent) { var n = a.closest("nav"); if (a.offsetTop < n.scrollTop + 60 || a.offsetTop > n.scrollTop + n.clientHeight - 80) n.scrollTop = a.offsetTop - 120; } } else a.removeAttribute("aria-current"); });
        markPaint();
      }
      return w;
    }
    function note() {
      var w = where(), k = 0;
      for (; k < kids.length - 1; k++) if (kids[k].getBoundingClientRect().bottom > top()) break;
      var r = kids[k].getBoundingClientRect();
      S.pos[slug] = { k: k, o: +((top() - r.top) / (r.height || 1)).toFixed(3), f: +w.f.toFixed(3), l: w.l };
      if (w.f > 0.985 && !S.read[slug]) { S.read[slug] = Date.now(); readPaint(); }
      store();
    }
    function onScroll() { paint(); clearTimeout(timer); timer = setTimeout(note, 250); }
    function readPaint() { var b = view.querySelector('[data-act="read"]'); if (b) b.textContent = S.read[slug] ? "Mark as not read" : "Mark as read"; }
    chapter.here = function () { return { c: c, l: where().l, readPaint: readPaint }; };
    readPaint(); markPaint();
    art.querySelectorAll("div").forEach(function (d) {   /* wide tables: reachable by keyboard */
      if (d.scrollWidth > d.clientWidth + 1 && /auto|scroll/.test(getComputedStyle(d).overflowX)) { d.tabIndex = 0; d.setAttribute("role", "region"); d.setAttribute("aria-label", "Wide table: scroll sideways"); }
    });
    var p = S.pos[slug], el = anchor && anchor !== "top" && $(anchor);
    if (el) el.scrollIntoView();
    else if (!anchor && p && p.f > 0.02 && !S.read[slug] && kids[p.k]) { var r = kids[p.k].getBoundingClientRect(); scrollTo(0, scrollY + r.top + p.o * r.height - top()); }
    else scrollTo(0, 0);
    /* charts and typefaces can still change the height once; hold the asked-for place */
    if (el) setTimeout(function () { if (el.isConnected && Math.abs(el.getBoundingClientRect().top - top()) < 900) el.scrollIntoView(); }, 350);
    paint(); addEventListener("scroll", onScroll, { passive: true });
    leave = function () { removeEventListener("scroll", onScroll); clearTimeout(timer); root.removeAttribute("data-volume"); chapter.here = null; };
    document.title = name(c) + ": " + c.t;
    return true;
  }
  function markId(h) { return h.c.s + "/" + (h.l < 0 ? "top" : h.c.l[h.l][0]); }
  function markPaint() {
    var b = bar.querySelector('[data-act="mark"]'); if (!b || !chapter.here) return;
    var id = markId(chapter.here()), on = S.marks.some(function (m) { return m.id === id; });
    b.setAttribute("aria-pressed", on);
  }

  /* ---------- my copy ---------- */
  var LOOKS = [["auto", "Automatic"], ["light", "White"], ["paper", "Paper"], ["dark", "Dark"]];
  function lookHtml() {
    return "<p><b>Colours</b></p><div class=pick>" + LOOKS.map(function (l) { return '<button type="button" data-theme-to="' + l[0] + '" aria-pressed="' + (S.theme === l[0]) + '">' + l[1] + "</button>"; }).join("") + "</div>" +
      '<p><b>Text size</b></p><div class="sizes"><button class="btn" type="button" data-size="-1" aria-label="Smaller text">A−</button><output data-size-now>' + S.size + '</output><button class="btn" type="button" data-size="1" aria-label="Larger text">A+</button></div>';
  }
  function mine() {
    setBar();
    var marks = S.marks.filter(function (m) { return bySlug[m.id.split("/")[0]]; }).sort(function (a, b) { return b.at - a.at; });
    var done = Object.keys(S.read).filter(function (s) { return bySlug[s]; }), mins = done.reduce(function (a, s) { return a + bySlug[s].m; }, 0);
    view.innerHTML = '<div class="page"><h1>My copy</h1><div class="two"><section><h2 style="margin-top:10px">Bookmarks</h2>' + (marks.length ? '<ul class="rows">' + marks.map(function (m) {
      var q = m.id.split("/"), c = bySlug[q[0]], l = c.l.find(function (x) { return x[0] === q[1]; });
      return '<li style="display:flex;align-items:center"><a class="row" href="#/c/' + m.id + '"><span><b>' + esc(l ? lessonName(l[1]) : c.t) + "</b><small>" + name(c) + (l ? ", " + esc(c.t) : "") + '</small></span></a><button class="ib" type="button" data-unmark="' + esc(m.id) + '" aria-label="Remove bookmark"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg></button></li>';
    }).join("") + "</ul>" : '<p class="quiet">No bookmarks yet. While you read, tap the ribbon at the top to keep that lesson here.</p>') +
      "<h2>Reading record</h2><p>" + (done.length ? plural(done.length, "chapter") + " of 123 read, about " + (mins < 90 ? mins + " minutes" : Math.round(mins / 60) + " hours") + " of reading." : "No chapter finished yet.") + '</p><p class="quiet">Bookmarks and your record stay on this device. Nobody else can see them, and they do not move to another phone.</p>' +
      (done.length || marks.length || S.last ? '<div class="btn-row"><button class="btn" type="button" data-act="reset">Clear my record</button></div>' : "") +
      '</section><section><h2 style="margin-top:10px">Offline</h2><div class="strip" style="margin-top:0" data-save="full"></div><div class="strip" data-install="full"></div><h2>Reading</h2>' + lookHtml() +
      '<h2>About</h2><p class="quiet">The Investor’s Canon, Nepal Edition, by Santosh Kumar Adhikari. Book text last changed ' + esc(new Date(book.updated + "T00:00").toLocaleDateString("en-GB", { day: "numeric", month: "long", year: "numeric" })) +
      '. Educational material only, not investment advice. <a href="#/tool/proven">See what is proven and what is not</a>.</p></section></div></div>';
    paintSave(); paintInstall();
  }

  /* ---------- buttons ---------- */
  document.addEventListener("click", function (e) {
    var b = e.target.closest("[data-act],[data-theme-to],[data-size],[data-unmark],[data-go]"); if (!b) return;
    var d = b.dataset, h = chapter.here && chapter.here();
    if (d.themeTo) { S.theme = d.themeTo; store(); look(); document.querySelectorAll("[data-theme-to]").forEach(function (x) { x.setAttribute("aria-pressed", x.dataset.themeTo === S.theme); }); }
    else if (d.size) {
      var p0 = h && h.c.l[h.l] && $(h.c.l[h.l][0]), y = p0 && p0.getBoundingClientRect().top;
      S.size = Math.max(15, Math.min(26, S.size + Number(d.size))); store(); look();
      document.querySelectorAll("[data-size-now]").forEach(function (x) { x.textContent = S.size; });
      if (p0) scrollBy(0, p0.getBoundingClientRect().top - y);
    }
    else if (d.unmark) { S.marks = S.marks.filter(function (m) { return m.id !== d.unmark; }); store(); mine(); }
    else if (d.go) { sheet.close(); var el = $(d.go); if (el) el.scrollIntoView(); else scrollTo(0, 0); }
    else if (d.act === "close") sheet.close();
    else if (d.act === "save") saveBook();
    else if (d.act === "stop") { save.on = false; }
    else if (d.act === "drop") dropBook();
    else if (d.act === "retry") route();
    else if (d.act === "install" && installEvent) { installEvent.prompt(); installEvent.userChoice.then(function () { installEvent = null; paintInstall(); }); }
    else if (d.act === "look") openSheet('<div class="sheet-top"><h2>Text and colours</h2>' + CLOSE + "</div>" + lookHtml());
    else if (d.act === "lessons" && h) openSheet('<div class="sheet-top"><h2>Lessons in ' + name(h.c) + "</h2>" + CLOSE + '</div><ul class="rows"><li><button class="row" type="button" data-go="-top-"><span><b>Start of the chapter</b></span></button></li>' +
      h.c.l.map(function (l, i) { return '<li><button class="row" type="button" data-go="' + l[0] + '"' + (i === h.l ? ' aria-current="true"' : "") + "><span><b>" + esc(lessonName(l[1])) + "</b></span></button></li>"; }).join("") + "</ul>");
    else if (d.act === "mark" && h) {
      var id = markId(h), had = S.marks.some(function (m) { return m.id === id; });
      S.marks = had ? S.marks.filter(function (m) { return m.id !== id; }) : S.marks.concat({ id: id, at: Date.now() });
      store(); markPaint(); toast(had ? "Bookmark removed." : "Bookmarked: " + (h.l < 0 ? h.c.t : lessonName(h.c.l[h.l][1])) + ". Find it in My copy.");
    }
    else if (d.act === "read" && h) { if (S.read[h.c.s]) { delete S.read[h.c.s]; delete S.pos[h.c.s]; } else S.read[h.c.s] = Date.now(); store(); h.readPaint(); }
    else if (d.act === "reset") {
      openSheet('<div class="sheet-top"><h2>Clear my record?</h2>' + CLOSE + '</div><p>This removes your bookmarks, the chapters marked as read and your place in each chapter. It cannot be undone. The saved book stays.</p><div class="btn-row"><button class="btn btn-main" type="button" data-act="reset-yes">Clear my record</button><button class="btn" type="button" data-act="close">Keep it</button></div>');
    }
    else if (d.act === "reset-yes") { S.read = {}; S.pos = {}; S.marks = []; S.last = ""; store(); sheet.close(); mine(); toast("Your record is cleared."); }
  });
  window.canonBack = function () { if (!sheet.open) return false; sheet.close(); return true; };
  document.addEventListener("keydown", function (e) {
    if (e.key === "/" && !/INPUT|TEXTAREA/.test(document.activeElement.tagName) && !sheet.open) { e.preventDefault(); location.hash = "#/search"; }
  });

  /* ---------- moving between screens ---------- */
  var cur = [], spots = {}, shown = "", back = false;
  addEventListener("popstate", function () { back = true; });
  document.addEventListener("click", function () { back = false; }, true);
  if ("scrollRestoration" in history) history.scrollRestoration = "manual";
  addEventListener("scroll", function () { spots[shown] = scrollY; }, { passive: true });
  async function route() {
    var wasBack = back; back = false;
    var p = location.hash.replace(/^#\/?/, "").split("/").map(function (x) { try { return decodeURIComponent(x); } catch (e) { return x; } });
    if (p[0] === "continue") { p = S.last ? ["c", S.last] : ["home"]; history.replaceState(null, "", "#/" + p.join("/")); }
    if (sheet.open) sheet.close();
    if (leave) { leave(); leave = null; }
    chapter.n = (chapter.n || 0) + 1;
    var y = spots[location.hash] || 0;
    cur = p; shown = "";
    var tab = { c: "contents", contents: "contents", search: "search", tools: "tools", tool: "tools", mine: "mine" }[p[0]] || "home";
    document.querySelectorAll(".tab").forEach(function (a) { if (a.dataset.tab === tab) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current"); });
    document.title = { contents: "Contents", search: "Search", tools: "Tools", mine: "My copy" }[p[0]] || "The Investor’s Canon";
    var placed = await ({ c: chapter, contents: contents, search: search, tools: tools, tool: tool, mine: mine }[p[0]] || home)(p[1], p[2]);
    if (cur !== p) return;
    edges();
    if (!placed) scrollTo(0, wasBack ? y : 0);
    shown = location.hash;
    if (route.moved && p[0] !== "search") view.focus({ preventScroll: true });
    route.moved = true;
  }

  /* ---------- start ---------- */
  function worker() {
    if (N || !("serviceWorker" in navigator)) return;
    navigator.serviceWorker.register("../sw.js", { scope: "../" }).then(function (reg) {
      var asked = false;
      function offer() { toast("A new version of the app is ready.", "Update", function () { asked = true; (reg.waiting || reg.installing).postMessage("update"); }); }
      if (reg.waiting && navigator.serviceWorker.controller) offer();
      reg.addEventListener("updatefound", function () {
        var w = reg.installing; w.addEventListener("statechange", function () { if (w.state === "installed" && navigator.serviceWorker.controller) offer(); });
      });
      navigator.serviceWorker.addEventListener("controllerchange", function () { if (asked) location.reload(); });
      document.addEventListener("visibilitychange", function () { if (!document.hidden && navigator.onLine) reg.update().catch(function () {}); });
    }).catch(function () {});
  }
  function adopt(b) {
    if (!N) b.files = b.files.concat(b.web || []);   /* so the ordinary website pages open offline too */
    book = b;
    b.chapters.forEach(function (c, i) { c.i = i; bySlug[c.s] = c; });
    b.files.forEach(function (f) { hash[f[0]] = f[1]; });
  }
  /* Android: the book opened at once from the phone; now see whether the author has changed anything */
  async function refresh() {
    try {
      var r = await fetch("book.json?fresh=1"); if (!r.ok) return;
      var b = await r.json();
      if (b.version !== book.version) { adopt(b); getFind.p = null; await getFind().catch(function () {}); }
      await count(); if (!saved()) await saveBook("update");
      if (b.android > N.version()) toast("A new version of this app is on the website.", "Get it", function () { outside(location.origin + BASE + "android.html"); });
    } catch (e) {}
  }
  load(); look(); worker();
  fetch("book.json").then(function (r) { if (!r.ok) throw 0; return r.json(); }).then(async function (b) {
    adopt(b);
    await count().catch(function () {});
    addEventListener("hashchange", route);
    await route();
    if (N) { if (N.version() < 2 && navigator.onLine) refresh(); return; }
    var lean = navigator.connection && navigator.connection.saveData;
    if (navigator.onLine && !saved() && !save.none) {
      if (S.keep) saveBook("update");
      else if (standalone && !S.noauto && !lean) saveBook();
    }
  }).catch(function () {
    view.innerHTML = '<div class="page"><h1>The book did not open</h1><p>The app could not download its contents list. Check the internet connection, then try again.</p><div class="btn-row"><button class="btn btn-main" type="button" onclick="location.reload()">Try again</button></div></div>';
  });
})();
